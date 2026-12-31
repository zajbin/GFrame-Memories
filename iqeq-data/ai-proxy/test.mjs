// Local tests with a mocked Workers AI binding: no network,
// no quota, no secrets. Run: node test.mjs
import worker from './worker.js';

const TOKEN = 'test-token-1234567890';
const batch = { version: 1, questions: [
  { subject: 'IQ', age: 10, question: 'Dãy 2, 4, 8, 16, số tiếp theo?',
    correct: '32', wrong: ['20', '24', '30'], concept: 'ai-iq-seq1',
    why: 'Mỗi số gấp đôi số trước.', source: 'AI-generated original',
    license: 'original-generated' },
  { subject: 'EQ', age: 10,
    question: 'Bạn buồn vì thua trò chơi, em nên làm gì?',
    correct: 'An ủi và rủ bạn chơi lại',
    wrong: ['Cười bạn', 'Bỏ đi', 'Giành đồ chơi'],
    concept: 'ai-eq-kind1', why: 'An ủi giúp bạn đỡ buồn.',
    source: 'AI-generated original', license: 'original-generated' }] };
let aiCalls = 0;
const env = { DEVICE_TOKEN: TOKEN, MAX_BATCHES_PER_DAY: '4',
  AI: { run: async () => { aiCalls++;
    return { response: JSON.stringify(batch) }; } } };
const req = (path, method = 'GET', body, token = TOKEN) =>
  new Request('https://example.workers.dev' + path, { method,
    headers: { 'x-device-token': token,
      'content-type': 'application/json' },
    body: body ? JSON.stringify(body) : undefined });
const goodBody = { task: 'generate_adaptive_questions', subjects: [
  { subject: 'IQ', target_level: 10 }, { subject: 'EQ', target_level: 10 }] };
let fails = 0;
const ok = (name, cond) => { console.log((cond ? 'ok ' : 'FAIL ') + name);
  if (!cond) fails++; };

let r = await worker.fetch(req('/health'), env);
ok('health 200, no AI call', r.status === 200 && aiCalls === 0);
r = await worker.fetch(req('/health', 'GET', null, 'wrong-token-123456'), env);
ok('bad token 401', r.status === 401);
r = await worker.fetch(req('/questions', 'POST', goodBody), env);
const got = await r.json();
ok('questions 200 + valid batch', r.status === 200
  && got.questions.length === 2 && aiCalls === 1);
r = await worker.fetch(req('/questions', 'POST',
  { task: 'chat', subjects: [] }), env);
ok('non-question task rejected, no AI call',
  r.status === 400 && aiCalls === 1);
r = await worker.fetch(req('/other', 'POST', goodBody), env);
ok('unknown path 404, no AI call', r.status === 404 && aiCalls === 1);

// Daily cap with KV mock.
const store = new Map();
const envKv = { ...env, MAX_BATCHES_PER_DAY: '1',
  AI_CACHE: { get: async k => store.get(k) ?? null,
    put: async (k, v) => store.set(k, v) } };
r = await worker.fetch(req('/questions', 'POST', goodBody), envKv);
ok('kv first batch ok', r.status === 200);
const before = aiCalls;
r = await worker.fetch(req('/questions', 'POST', goodBody), envKv);
ok('kv daily cap 429, no AI call', r.status === 429 && aiCalls === before);

// Invalid model output -> 502, no retry.
const envBad = { ...env, AI: { run: async () => { aiCalls++;
  return { response: 'not json' }; } } };
const beforeBad = aiCalls;
r = await worker.fetch(req('/questions', 'POST', goodBody), envBad);
ok('invalid batch 502, single call',
  r.status === 502 && aiCalls === beforeBad + 1);

console.log(fails ? `FAILURES: ${fails}` : 'ALL PASS');
process.exit(fails ? 1 : 0);
