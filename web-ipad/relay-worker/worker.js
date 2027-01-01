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
//
// Cùng miền (same-origin): mở địa chỉ gốc của Worker (https://...workers.dev/)
// là thấy chính trang GWeb Memories — Worker lấy trang + file phụ từ GitHub
// Pages rồi trả lại, không cần token. Nhờ vậy thiết bị cũ (iPad 2/iOS 9) bị
// chặn mọi request chéo miền vẫn gọi /health, /album... cùng miền được.
// Trang/file phụ không cần token; /health, /album, /exif, /geocode, /video vẫn bắt
// buộc DEVICE_TOKEN như cũ.

const ALLOWED_HOSTS = {
  "photos.app.goo.gl": true,
  "photos.google.com": true,
  "goo.gl": true
};
const MAX_BYTES = 10 * 1024 * 1024;
const PAGE_BASE = "https://zajbin.github.io/GFrame-Memories/web/";
const PAGE_FILES = {
  "/": ["index.html", "text/html; charset=utf-8"],
  "/index.html": ["index.html", "text/html; charset=utf-8"],
  "/pair.html": ["pair.html", "text/html; charset=utf-8"],
  "/pair-lib.js": ["pair-lib.js", "application/javascript; charset=utf-8"],
  "/manifest.webmanifest": ["manifest.webmanifest", "application/manifest+json; charset=utf-8"],
  "/service-worker.js": ["service-worker.js", "application/javascript; charset=utf-8"]
};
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

function pageFile(pathname) {
  if (PAGE_FILES[pathname]) return PAGE_FILES[pathname];
  // Chỉ icon .png trong /icons/, tên file đơn giản (chống ../ và đường dẫn lạ).
  if (/^\/icons\/[A-Za-z0-9._-]+\.png$/.test(pathname) && pathname.indexOf("..") < 0)
    return [pathname.slice(1), "image/png"];
  return null;
}
async function servePage(file) {
  let resp;
  try { resp = await fetch(PAGE_BASE + file[0], { redirect: "follow" }); }
  catch (e) { return json({ ok: false, error: "page_fetch_failed" }, 502); }
  if (!resp.ok) return json({ ok: false, error: "page_upstream_" + resp.status }, 502);
  const buf = await resp.arrayBuffer();
  if (buf.byteLength > MAX_BYTES) return json({ ok: false, error: "too_large" }, 502);
  return new Response(buf, {
    status: 200,
    headers: {
      "Content-Type": file[1],
      "Cache-Control": file[1] === "image/png" ? "public, max-age=86400" : "no-cache",
      "X-Content-Type-Options": "nosniff"
    }
  });
}


// --- Album pagination (port of native Album.java, Terry 2027-01-01) ---
// First page: AF_initDataCallback ds:1 data array; page[1]=rows,
// page[2]=continuation token, page[3]=info (album id [0], share key
// [19], total [21]). Further pages: POST batchexecute rpcids=snAcKc
// with args [album, token, null, key]. Caps keep a huge album from
// running forever; on any mid-pagination failure the items gathered
// so far are returned with complete:false instead of failing.
const ALBUM_MAX_PAGES = 50;
const ALBUM_MAX_ITEMS = 10000;
const ALBUM_BUDGET_MS = 45000;
const PHOTO_RE = /^https:\/\/lh[0-9]+\.googleusercontent\.com\/[A-Za-z0-9_\/-]+$/;
function pad2(n) { return (n < 10 ? "0" : "") + n; }
function fmtDay(ts, offset) {
  if (!ts) return "";
  const d = new Date(ts + (offset || 0));
  if (isNaN(d.getTime())) return "";
  return pad2(d.getUTCHours()) + ":" + pad2(d.getUTCMinutes()) + " - " +
    pad2(d.getUTCDate()) + "/" + pad2(d.getUTCMonth() + 1) + "/" + d.getUTCFullYear();
}
function parseTitle(html) {
  let t = "";
  let m = html.match(/<meta[^>]+(?:property|name)=["']og:title["'][^>]+content=["']([^"']*)["']/i) ||
          html.match(/<meta[^>]+content=["']([^"']*)["'][^>]+(?:property|name)=["']og:title["']/i) ||
          html.match(/<title[^>]*>([^<]*)<\/title>/i);
  if (m) t = m[1];
  t = t.replace(/&quot;/g, '"').replace(/&#39;/g, "'").replace(/&apos;/g, "'")
       .replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&amp;/g, "&").trim();
  for (const suf of [" - Google Photos", " \u2013 Google Photos", " | Google Photos"])
    if (t.endsWith(suf)) t = t.slice(0, t.length - suf.length).trim();
  if (t.toLowerCase() === "google photos") t = "";
  return t.slice(0, 120).trim();
}
// Extract the balanced JSON array starting at html[start] === '['.
function extractArray(html, start) {
  let depth = 0, inStr = false, esc = false;
  for (let i = start; i < html.length; i++) {
    const c = html[i];
    if (inStr) { if (esc) esc = false; else if (c === "\\") esc = true; else if (c === '"') inStr = false; }
    else if (c === '"') inStr = true;
    else if (c === "[") depth++;
    else if (c === "]") { depth--; if (!depth) return html.slice(start, i + 1); }
  }
  return null;
}
function firstPageData(html) {
  const ds = /['"]?key['"]?\s*:\s*(['"])ds:1\1/.exec(html);
  if (!ds) return null;
  const rest = html.slice(ds.index + ds[0].length);
  const dm = /['"]?data['"]?\s*:\s*(?=\[)/.exec(rest);
  if (!dm) return null;
  const end = rest.indexOf("AF_initDataCallback");
  if (end >= 0 && dm.index > end) return null;
  const raw = extractArray(rest, dm.index + dm[0].length);
  if (!raw) return null;
  let page;
  try { page = JSON.parse(raw); } catch (e) { return null; }
  if (!Array.isArray(page) || !Array.isArray(page[1]) || page.length <= 2) return null;
  const info = Array.isArray(page[3]) ? page[3] : [];
  if (typeof info[0] !== "string" || !info[0]) return null;
  return { page, album: info[0], key: typeof info[19] === "string" ? info[19] : "",
           total: typeof info[21] === "number" ? info[21] : 0 };
}
function acceptPage(state, page) {
  if (!Array.isArray(page) || !Array.isArray(page[1]) || page.length <= 2)
    throw new Error("bad_page");
  const cursor = page[2];
  if (cursor !== null && typeof cursor !== "string") throw new Error("bad_cursor");
  const next = cursor ? cursor : null;
  if (next && state.cursors.has(next)) throw new Error("repeated_token");
  let added = 0;
  for (const row of page[1]) {
    if (state.items.length >= ALBUM_MAX_ITEMS) break;
    if (!Array.isArray(row) || !Array.isArray(row[1])) continue;
    const u = row[1][0];
    if (typeof u !== "string" || !PHOTO_RE.test(u)) continue;
    const id = typeof row[0] === "string" ? row[0] : "";
    if (!id || state.ids.has(id) || state.urls.has(u)) continue;
    state.ids.add(id); state.urls.add(u);
    state.items.push(u);let isVid=false;for(let j=9;j<row.length;j++){const f=row[j];if(f&&typeof f==='object'&&Array.isArray(f['76647426'])){isVid=true;break}}state.videos.push(isVid?1:0);
    state.days.push(fmtDay(typeof row[2] === "number" ? row[2] : 0,
                           typeof row[4] === "number" ? row[4] : 0));
    added++;
  }
  if (next) state.cursors.add(next);
  state.token = next;
  return added;
}
async function fetchText(url, opts, ms) {
  const ctl = new AbortController();
  const timer = setTimeout(() => ctl.abort(), ms);
  try {
    const r = await fetch(url, Object.assign({ signal: ctl.signal }, opts || {}));
    if (!r.ok) throw new Error("upstream_" + r.status);
    const buf = await r.arrayBuffer();
    if (buf.byteLength > MAX_BYTES) throw new Error("too_large");
    return new TextDecoder("utf-8").decode(buf);
  } finally { clearTimeout(timer); }
}
async function nextPage(state) {
  const args = JSON.stringify([state.album, state.token, null, state.key]);
  const req = JSON.stringify([[["snAcKc", args, null, "generic"]]]);
  const raw = await fetchText(
    "https://photos.google.com/_/PhotosUi/data/batchexecute?rpcids=snAcKc",
    { method: "POST", redirect: "manual",
      headers: { "Content-Type": "application/x-www-form-urlencoded",
                 "User-Agent": "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/130.0.0.0 Safari/537.36" },
      body: "f.req=" + encodeURIComponent(req) },
    20000);
  const at = raw.indexOf("[[");
  if (at < 0) throw new Error("bad_batch");
  const outer = JSON.parse(raw.slice(at));
  for (const r of outer) {
    if (Array.isArray(r) && r[1] === "snAcKc") return JSON.parse(r[2]);
  }
  throw new Error("no_snackc");
}
async function readAlbum(target) {
  const html = await fetchText(target.toString(), {
    redirect: "follow",
    headers: {
      "User-Agent": "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/130.0.0.0 Safari/537.36",
      "Accept": "text/html,application/xhtml+xml",
      "Accept-Language": "vi,en;q=0.8"
    }
  }, 15000);
  const first = firstPageData(html);
  if (!first) return { html }; // caller falls back to raw HTML (old behaviour)
  const state = { album: first.album, key: first.key, total: first.total,
                  items: [], days: [], videos: [], ids: new Set(), urls: new Set(),
                  cursors: new Set(), token: null };
  acceptPage(state, first.page);
  if (!state.items.length) return { html };
  const deadline = Date.now() + ALBUM_BUDGET_MS;
  let pages = 1, emptyStreak = 0;
  while (state.token && pages < ALBUM_MAX_PAGES &&
         state.items.length < ALBUM_MAX_ITEMS && Date.now() < deadline) {
    let page;
    try { page = await nextPage(state); }
    catch (e) { break; } // partial result beats failing the whole album
    let added;
    try { added = acceptPage(state, page); }
    catch (e) { break; }
    pages++;
    emptyStreak = added ? 0 : emptyStreak + 1;
    if (emptyStreak >= 2) break;
  }
  return { name: parseTitle(html), items: state.items, days: state.days, videos: state.videos,
           total: state.total, complete: !state.token };
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: cors() });
    if (request.method !== "GET") return json({ error: "method_not_allowed" }, 405);

    // Trang GWeb + file phụ: công khai, không token, cùng miền với relay.
    const page = pageFile(url.pathname);
    if (page) return servePage(page);

    const cb = jsonpCallback(url);
    if (cb === null) return json({ ok: false, error: "bad_callback" }, 400);
    if (cb && url.pathname !== "/health" && url.pathname !== "/album")
      return json({ ok: false, error: "jsonp_not_supported" }, 400);
    const auth = tokenOk(request, env, url);
    if (url.pathname === "/health") {
      if (auth === false) return respond(cb, { ok: false, error: "bad_token" }, 401);
      return respond(cb, { ok: true, service: "gframe-relay", tokenSet: auth === true });
    }
    if (url.pathname !== "/album" && url.pathname !== "/exif" && url.pathname !== "/geocode" &&
        url.pathname !== "/place" && url.pathname !== "/weather" &&
        url.pathname !== "/video") return json({ error: "not_found" }, 404);
    if (auth === false) return respond(cb, { ok: false, error: "bad_token" }, 401);
    if (url.pathname !== "/video" && rateLimited(request)) return respond(cb, { ok: false, error: "rate_limited" }, 429);


    if (url.pathname === "/video") {
      // Proxy video Google Photos cho iPad cũ: iOS 9 trả lỗi 4
      // (MEDIA_ERR_SRC_NOT_SUPPORTED) với response trực tiếp từ lh3.
      // Qua Worker: ép Content-Type video/mp4, passthrough Range để
      // Safari tua/đọc từng đoạn được. Token bắt buộc như các route khác
      // (qua query vì thẻ <video> không gửi header được).
      let target;
      try { target = new URL(url.searchParams.get("url") || ""); }
      catch (e) { return json({ ok: false, error: "bad_url" }, 400); }
      if (target.protocol !== "https:" ||
          !/^lh[0-9]+\.googleusercontent\.com$/.test(target.hostname))
        return json({ ok: false, error: "host_not_allowed" }, 403);
      const range = request.headers.get("Range");
      let resp;
      try {
        resp = await fetch(target.toString(), {
          redirect: "follow",
          headers: Object.assign(
            { "User-Agent": "Mozilla/5.0 (iPad; CPU OS 9_3_5 like Mac OS X) AppleWebKit/601.1.46 (KHTML, like Gecko) Version/9.0 Mobile/13G36 Safari/601.1",
              "Accept-Encoding": "identity" },
            range ? { "Range": range } : {})
        });
      } catch (e) { return json({ ok: false, error: "fetch_failed" }, 502); }
      if (!resp.ok && resp.status !== 206)
        return json({ ok: false, error: "upstream_" + resp.status }, 502);
      const headers = cors({ "Content-Type": "video/mp4", "Accept-Ranges": "bytes" });
      for (const h of ["Content-Range", "Content-Length", "ETag", "Last-Modified"]) {
        const val = resp.headers.get(h);
        if (val) headers[h] = val;
      }
      if (auth === null) headers["X-GFrame-Warning"] = "DEVICE_TOKEN not set";
      return new Response(resp.body, { status: resp.status, headers });
    }
    if (url.pathname === "/place") {
      const q = (url.searchParams.get("q") || "").slice(0, 80);
      if (q.length < 2) return json({ error: "bad_query" }, 400);
      const lang = url.searchParams.get("lang") === "en" ? "en" : "vi";
      try {
        const r = await fetch("https://geocoding-api.open-meteo.com/v1/search?count=5&language=" + lang +
          "&format=json&name=" + encodeURIComponent(q), { headers: { "Accept": "application/json" } });
        if (!r.ok) return json({ error: "upstream_" + r.status }, 502);
        return new Response(await r.text(), { status: 200, headers: cors({ "Content-Type": "application/json; charset=utf-8" }) });
      } catch (e) { return json({ error: "fetch_failed" }, 502); }
    }
    if (url.pathname === "/weather") {
      const lat = parseFloat(url.searchParams.get("lat")), lon = parseFloat(url.searchParams.get("lon"));
      if (!isFinite(lat) || !isFinite(lon) || Math.abs(lat) > 90 || Math.abs(lon) > 180)
        return json({ error: "bad_coords" }, 400);
      try {
        const r = await fetch("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon +
          "&current=temperature_2m,weather_code,precipitation", { headers: { "Accept": "application/json" } });
        if (!r.ok) return json({ error: "upstream_" + r.status }, 502);
        return new Response(await r.text(), { status: 200, headers: cors({ "Content-Type": "application/json; charset=utf-8" }) });
      } catch (e) { return json({ error: "fetch_failed" }, 502); }
    }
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
    if (url.pathname === "/album") {
      let albumTarget;
      try { albumTarget = new URL(url.searchParams.get("url") || ""); }
      catch (e) { return respond(cb, { ok: false, error: "bad_url" }, 400); }
      if (albumTarget.protocol !== "https:" || !ALLOWED_HOSTS[albumTarget.hostname] ||
          (albumTarget.hostname === "goo.gl" && albumTarget.pathname.indexOf("/photos") !== 0))
        return respond(cb, { ok: false, error: "host_not_allowed" }, 403);
      let result;
      try { result = await readAlbum(albumTarget); }
      catch (e) { return respond(cb, { ok: false, error: "fetch_failed" }, 502); }
      if (result.items) {
        const out = respond(cb, { ok: true, name: result.name, items: result.items,
                                  days: result.days, videos: result.videos, total: result.total,
                                  complete: result.complete });
        if (auth === null) out.headers.set("X-GFrame-Warning", "DEVICE_TOKEN not set");
        return out;
      }
      // Structured parse failed: raw HTML exactly as before.
      if (cb) {
        const out = jsonp(cb, { ok: true, status: 200, html: result.html });
        if (auth === null) out.headers.set("X-GFrame-Warning", "DEVICE_TOKEN not set");
        return out;
      }
      const headers = cors({ "Content-Type": "text/html; charset=utf-8" });
      if (auth === null) headers["X-GFrame-Warning"] = "DEVICE_TOKEN not set";
      return new Response(result.html, { status: 200, headers });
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
