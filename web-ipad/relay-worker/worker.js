// GWeb Memories — album relay riêng trên Cloudflare Worker (miễn phí).
// Chỉ đọc trang album Google Photos chia sẻ và trả HTML kèm CORS cho trang GWeb Memories.
// Đã ghép Worker riêng thì trang dùng Worker này trước; relay công cộng chỉ
// dự phòng khi Worker lỗi.
//
// Secret bắt buộc đặt trong Dashboard: DEVICE_TOKEN (>= 16 ký tự ngẫu nhiên).
// Trang GWeb Memories gửi token qua header X-GFrame-Token khi ghép nối.
// Dự phòng trình duyệt cũ không qua được CORS: token qua query, rồi JSONP
// (?callback=tenHam) cho /health và /album khi XHR vẫn lỗi status 0.
// Chỉ dùng dự phòng; URL query có thể xuất hiện trong log Cloudflare.

const ALLOWED_HOSTS = {
  "photos.app.goo.gl": true,
  "photos.google.com": true,
  "goo.gl": true
};
const MAX_BYTES = 10 * 1024 * 1024;
const hits = new Map(); // giới hạn mềm theo IP trong isolate (best effort)

function cors(extra) {
  const h = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, OPTIONS",
    "Access-Control-Allow-Headers": "X-GFrame-Token, Content-Type, Range",
    "Access-Control-Max-Age": "86400",
    "Cache-Control": "no-store"
  };
  if (extra) for (const k in extra) h[k] = extra[k];
  return h;
}
function json(obj, status) {
  return new Response(JSON.stringify(obj), {
    status: status || 200,
    headers: cors({ "Content-Type": "application/json; charset=utf-8" })
  });
}
function jsonpCallback(url) {
  if (!url.searchParams.has("callback")) return "";
  const cb = url.searchParams.get("callback") || "";
  return /^[A-Za-z_$][A-Za-z0-9_$]*(\.[A-Za-z_$][A-Za-z0-9_$]*)*$/.test(cb) && cb.length <= 128 ? cb : null;
}
function jsonp(cb, obj) {
  const body = JSON.stringify(obj)
    .replace(/</g, "\\u003c").replace(/>/g, "\\u003e").replace(/&/g, "\\u0026")
    .replace(/\u2028/g, "\\u2028").replace(/\u2029/g, "\\u2029");
  return new Response(cb + "(" + body + ");", {
    status: 200,
    headers: cors({
      "Content-Type": "application/javascript; charset=utf-8",
      "X-Content-Type-Options": "nosniff"
    })
  });
}
function respond(cb, obj, status) {
  if (cb) return jsonp(cb, Object.assign({ status: status || 200 }, obj));
  return json(obj, status);
}
function tokenOk(request, env, url) {
  const want = env && env.DEVICE_TOKEN ? String(env.DEVICE_TOKEN) : "";
  if (!want) return null; // chưa đặt secret
  const got = request.headers.get("X-GFrame-Token") || (url ? url.searchParams.get("token") || "" : "");
  if (got.length !== want.length) return false;
  let diff = 0;
  for (let i = 0; i < want.length; i++) diff |= got.charCodeAt(i) ^ want.charCodeAt(i);
  return diff === 0;
}
function rateLimited(request) {
  const ip = request.headers.get("CF-Connecting-IP") || "unknown";
  const now = Date.now();
  const rec = hits.get(ip);
  if (!rec || now - rec.at > 60000) { hits.set(ip, { at: now, n: 1 }); return false; }
  rec.n++;
  return rec.n > 30;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: cors() });
    if (request.method !== "GET") return json({ error: "method_not_allowed" }, 405);

    const cb = jsonpCallback(url);
    if (cb === null) return json({ ok: false, error: "bad_callback" }, 400);
    if (cb && url.pathname !== "/health" && url.pathname !== "/album")
      return json({ ok: false, error: "jsonp_not_supported" }, 400);
    const auth = tokenOk(request, env, url);
    if (url.pathname === "/health") {
      if (auth === false) return respond(cb, { ok: false, error: "bad_token" }, 401);
      return respond(cb, { ok: true, service: "gframe-relay", tokenSet: auth === true });
    }
    if (url.pathname !== "/album" && url.pathname !== "/exif" && url.pathname !== "/geocode") return json({ error: "not_found" }, 404);
    if (auth === false) return respond(cb, { ok: false, error: "bad_token" }, 401);
    if (rateLimited(request)) return respond(cb, { ok: false, error: "rate_limited" }, 429);

    if (url.pathname === "/geocode") {
      const lat = parseFloat(url.searchParams.get("lat")), lon = parseFloat(url.searchParams.get("lon"));
      if (!isFinite(lat) || !isFinite(lon) || Math.abs(lat) > 90 || Math.abs(lon) > 180)
        return json({ error: "bad_coords" }, 400);
      const lang = url.searchParams.get("lang") === "en" ? "en" : "vi";
      try {
        const r = await fetch("https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=14&accept-language=" +
          lang + "&lat=" + lat + "&lon=" + lon,
          { headers: { "User-Agent": "GWeb-Memories relay (personal photo frame)", "Accept": "application/json" } });
        if (!r.ok) return json({ error: "upstream_" + r.status }, 502);
        return new Response(await r.text(), { status: 200, headers: cors({ "Content-Type": "application/json; charset=utf-8" }) });
      } catch (e) { return json({ error: "fetch_failed" }, 502); }
    }
    let target;
    try { target = new URL(url.searchParams.get("url") || ""); }
    catch (e) { return respond(cb, { ok: false, error: "bad_url" }, 400); }
    const isExif = url.pathname === "/exif";
    const photoHost = /^lh[0-9]+\.googleusercontent\.com$/.test(target.hostname);
    if (target.protocol !== "https:" ||
        (isExif ? !photoHost
                : (!ALLOWED_HOSTS[target.hostname] ||
                   (target.hostname === "goo.gl" && target.pathname.indexOf("/photos") !== 0)))) {
      return respond(cb, { ok: false, error: "host_not_allowed" }, 403);
    }

    const ctl = new AbortController();
    const timer = setTimeout(() => ctl.abort(), 15000);
    let resp;
    try {
      resp = await fetch(target.toString(), {
        redirect: "follow",
        signal: ctl.signal,
        headers: isExif ? { "Range": "bytes=0-65535", "Accept-Encoding": "identity" } : {
          "User-Agent": "Mozilla/5.0 (iPad; CPU OS 9_3_5 like Mac OS X) AppleWebKit/601.1.46 (KHTML, like Gecko) Version/9.0 Mobile/13G36 Safari/601.1",
          "Accept": "text/html,application/xhtml+xml",
          "Accept-Language": "vi,en;q=0.8"
        }
      });
    } catch (e) {
      clearTimeout(timer);
      return respond(cb, { ok: false, error: "fetch_failed" }, 502);
    }
    clearTimeout(timer);
    if (!resp.ok) return respond(cb, { ok: false, error: "upstream_" + resp.status }, 502);

    let buf = await resp.arrayBuffer();
    if (isExif && buf.byteLength > 65536) buf = buf.slice(0, 65536);
    if (buf.byteLength > MAX_BYTES) return respond(cb, { ok: false, error: "too_large" }, 502);
    if (cb) {
      const html = new TextDecoder("utf-8").decode(buf);
      const out = jsonp(cb, { ok: true, status: 200, html: html });
      if (auth === null) out.headers.set("X-GFrame-Warning", "DEVICE_TOKEN not set");
      return out;
    }
    const headers = cors({ "Content-Type": isExif ? "application/octet-stream" : "text/html; charset=utf-8" });
    if (auth === null) headers["X-GFrame-Warning"] = "DEVICE_TOKEN not set";
    return new Response(buf, { status: 200, headers });
  }
};
