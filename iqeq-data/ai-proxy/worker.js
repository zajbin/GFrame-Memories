// GFrameTV AI-question proxy — Cloudflare Worker only.
// Purpose: generate a small batch of original IQ/EQ questions
// for the TV quiz. Nothing else is proxied.
//
// No AI provider API key anywhere: inference uses the Workers
// AI binding (env.AI). The only secret is DEVICE_TOKEN, set by
// the parent with `wrangler secret put DEVICE_TOKEN`; the TV
// sends it as X-Device-Token after QR pairing. Rotate/revoke
// by changing the secret and re-pairing the TV.
//
// Quota guards (low usage by design):
// - TV asks at most 1 batch/6h and 4 batches/day, only when
//   its IQ/EQ cache runs low; 4 questions per subject.
// - This Worker caps output tokens, never retries a failed
//   model call, and (with the optional KV binding AI_CACHE)
//   allows at most MAX_BATCHES_PER_DAY model calls per UTC day.
// - GET /health never calls the model (pairing check only).
// Any failure returns an error and the TV silently uses its
// built-in/open question packs.
const SUBJECTS = new Set(['IQ', 'EQ']);
const MAX_QUESTIONS = 8; // 4 IQ + 4 EQ
const BANNED = ['official test', 'đề thi chính thức', 'chẩn đoán',
  'diagnosis', 'điểm iq', 'điểm eq', 'chỉ số iq của bé',
  'số điện thoại', 'địa chỉ nhà', 'ngày sinh của'];

function json(o, s = 200) {
  return new Response(JSON.stringify(o), {
    status: s,
    headers: { 'content-type': 'application/json',
      'cache-control': 'no-store' } });
}
function tokenOk(req, env) {
  const want = env.DEVICE_TOKEN || '';
  const got = req.headers.get('x-device-token') || '';
  if (want.length < 16 || got.length !== want.length) return false;
  let diff = 0;
  for (let i = 0; i < want.length; i++)
    diff |= want.charCodeAt(i) ^ got.charCodeAt(i);
  return diff === 0;
}
function banned(s) {
  const a = String(s).toLowerCase();
  return BANNED.some(x => a.includes(x));
}
function valid(root, want) {
  if (!root || root.version !== 1 || !Array.isArray(root.questions)
      || root.questions.length === 0
      || root.questions.length > MAX_QUESTIONS) return false;
  const seen = new Set(), perSubject = {};
  for (const q of root.questions) {
    if (!q || !SUBJECTS.has(q.subject)) return false;
    perSubject[q.subject] = (perSubject[q.subject] || 0) + 1;
    if (perSubject[q.subject] > 4) return false;
    if (!(q.age >= 4 && q.age <= 18)) return false;
    if (Math.abs(q.age - want[q.subject]) > 1.5) return false;
    if (typeof q.question !== 'string' || q.question.length < 8
        || q.question.length > 300) return false;
    if (typeof q.correct !== 'string' || !q.correct.trim()
        || q.correct.length > 160) return false;
    if (!Array.isArray(q.wrong) || q.wrong.length !== 3) return false;
    const opts = [q.correct, ...q.wrong]
      .map(x => String(x).trim().toLowerCase());
    if (opts.some(x => !x || x.length > 160)
        || new Set(opts).size !== 4) return false;
    if (typeof q.concept !== 'string' || !q.concept.startsWith('ai-')
        || q.concept.length > 80 || seen.has(q.concept)) return false;
    seen.add(q.concept);
    if (typeof q.why !== 'string' || q.why.length > 600) return false;
    if (q.source !== 'AI-generated original'
        || q.license !== 'original-generated') return false;
    if (banned(q.question + ' ' + q.correct + ' ' + q.why)) return false;
  }
  return true;
}
function parseModel(out) {
  // Workers AI shapes vary by model: {response}, OpenAI-style
  // choices, or an already-parsed object in JSON mode.
  let text = null;
  if (out && typeof out === 'object') {
    if (Array.isArray(out.questions)) return out;
    if (typeof out.response === 'string') text = out.response;
    else if (out.response && Array.isArray(out.response.questions))
      return out.response;
    else text = out.choices?.[0]?.message?.content ?? null;
  }
  if (typeof text !== 'string') return null;
  const start = text.indexOf('{'), end = text.lastIndexOf('}');
  if (start < 0 || end <= start) return null;
  try { return JSON.parse(text.slice(start, end + 1)); }
  catch { return null; }
}

export default {
  async fetch(req, env) {
    const url = new URL(req.url);
    if (!tokenOk(req, env)) return json({ error: 'unauthorized' }, 401);
    if (url.pathname === '/health' && req.method === 'GET')
      return json({ ok: true, service: 'gframetv-ai-questions' });
    if (url.pathname !== '/questions' || req.method !== 'POST')
      return json({ error: 'POST /questions only' }, 404);
    if (!env.AI) return json({ error: 'ai binding missing' }, 503);

    let body;
    try { body = await req.json(); }
    catch { return json({ error: 'bad json' }, 400); }
    if (JSON.stringify(body).length > 8000)
      return json({ error: 'too large' }, 413);
    if (body.task !== 'generate_adaptive_questions'
        || !Array.isArray(body.subjects)
        || body.subjects.length === 0 || body.subjects.length > 2)
      return json({ error: 'bad task' }, 400);
    const want = {}, brief = [];
    for (const s of body.subjects) {
      if (!s || !SUBJECTS.has(s.subject) || want[s.subject] !== undefined
          || !(s.target_level >= 4 && s.target_level <= 18))
        return json({ error: 'bad subject/level' }, 400);
      want[s.subject] = s.target_level;
      // Only aggregate buckets + concept hashes reach the model.
      brief.push({ subject: s.subject, target_level: s.target_level,
        recent_accuracy_bucket: String(s.recent_accuracy_bucket || 'mid')
          .slice(0, 8),
        streak_bucket: String(s.streak_bucket || '0').slice(0, 8),
        avoid_concept_hashes: Array.isArray(s.avoid_concept_hashes)
          ? s.avoid_concept_hashes.slice(0, 200).map(String) : [] });
    }

    // Optional hard daily cap (KV binding AI_CACHE). Without KV
    // the TV-side 4/day cap still applies; see README.
    const cap = Math.max(1, Math.min(20,
      parseInt(env.MAX_BATCHES_PER_DAY || '4', 10) || 4));
    if (env.AI_CACHE) {
      const k = 'batches:' + new Date().toISOString().slice(0, 10);
      const n = parseInt(await env.AI_CACHE.get(k) || '0', 10);
      if (n >= cap)
        return json({ error: 'daily cap, use offline pack' }, 429);
      await env.AI_CACHE.put(k, String(n + 1), { expirationTtl: 90000 });
    }

    const prompt =
      'Tạo câu hỏi trắc nghiệm tiếng Việt gốc cho trẻ em, đúng 4 câu '
      + 'cho mỗi môn trong danh sách sau (target_level = trình độ tuổi, '
      + 'age của mỗi câu lệch tối đa 1.5; tránh các concept hash đã dùng): '
      + JSON.stringify(brief)
      + '. IQ: dãy số/hình, loại trừ, suy luận, tương tự, không gian. '
      + 'EQ: nhận biết cảm xúc, đồng cảm, tự kiềm chế, giải quyết mâu '
      + 'thuẫn, tình huống xã hội. Không sao chép đề thi, không dữ liệu '
      + 'cá nhân, không chẩn đoán y tế/tâm lý, không khẳng định điểm '
      + 'IQ/EQ. Chỉ trả JSON: {"version":1,"questions":[{"subject":"IQ",'
      + '"age":10,"question":"...","correct":"...","wrong":["...","...",'
      + '"..."],"concept":"ai-...","why":"...","source":"AI-generated '
      + 'original","license":"original-generated"}]}';
    let out;
    try {
      out = await env.AI.run(
        env.AI_MODEL || '@cf/meta/llama-3.1-8b-instruct-fp8-fast', {
          messages: [
            { role: 'system',
              content: 'You output only valid JSON, no markdown.' },
            { role: 'user', content: prompt }],
          max_tokens: 1600, temperature: 0.6 });
    } catch {
      return json({ error: 'ai quota/error, use offline pack' }, 503);
    }
    const item = parseModel(out);
    if (!valid(item, want))
      return json({ error: 'invalid ai batch, use offline pack' }, 502);
    return json(item);
  }
};
