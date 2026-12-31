# AI adaptive questions — design (draft, not deployed)

TV (no provider key) → parent Cloudflare Worker → Workers AI binding.
Chosen 2026-12-31 over the VPS: always online, no VPS RAM, no provider
key anywhere; the only secret is the revocable `DEVICE_TOKEN`.
the parent configures it. Provider keys never enter the APK/repo.

- Off by default. Parent pairs endpoint + revocable device token
  (QR/phone handoff preferred); token stored encrypted via Android
  Keystore (`AiQuiz.configure`, reusing `AiEnglish` storage).
- Sent: subject, target level (half-year), recent-accuracy bucket,
  streak bucket, hashes of used AI concepts, locale. Never sent:
  child name, DOB, photos, album links, device IDs, free text.
- Adaptive: per-subject target level on TV; correct +0.12…+0.28
  (streak-scaled), wrong −0.18, clamped 4–18 (`AiQuiz.adapt`).
  Existing age+1 / half-year run difficulty still applies; AI rows
  merge into the same bank and never-repeat store.
- Prefetch foreground-only, cancelled on pause/cover; ≤1 batch/6h,
  ≤4/day on TV, proxy rate-limits too. Batch = 4 IQ + 4 EQ (low quota).
- Validation both sides: schema v1, subject allowlist, level within
  ±1.5 of target, 3 distinct wrong options, `ai-` concept,
  source/license fixed, no diagnosis or IQ/EQ score claims, size caps.
- Cache on TV (`ai-quiz-cache.json`, ≤200/subject); proxy may cache
  validated batches in KV. Any failure/quota/timeout → built-in 68
  + open online pack fallback; minutes never depend on AI.
- Deploy pending parent: `wrangler deploy` + `wrangler secret put
  DEVICE_TOKEN` (see ai-proxy/README.md), then pair on TV via
  Kids mode → AI questions (Cloudflare) QR. No deploy done yet.
