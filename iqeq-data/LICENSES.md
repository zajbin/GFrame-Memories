# IQ/EQ online pack — sources and licences

`questions.json` is fetched by GFrameTV (foreground only, cached,
6-hour throttle) so new questions ship without an APK. The built-in
68 questions in `tv-m/KidsQuiz.java` remain the offline fallback.

## Rule for adding rows
Every row MUST carry `source` and `license`, and only verified
open/free sources may be used. No copied commercial IQ/EQ tests
(Mensa, Raven, TEIQue, MSCEIT, EQ-i, WLEIS, SSEIT, ICAR materials —
ICAR is academic-use only), no unattributed web scraping.

## Verified open sources
- **IPIP — International Personality Item Pool** (EQ components,
  Barchard 2001): public domain, any use incl. commercial, citation
  requested. https://ipip.ori.org/newEmotionalIntelligenceKey.htm
  Note: IPIP items are Likert self-report statements, not right/wrong
  quiz questions; adapt into age-appropriate scenarios, do not present
  as a normed EQ score.
- **Open Trivia Database** (IQ-adjacent mathematics/logic trivia):
  CC BY-SA 4.0, attribution + share-alike, free JSON API, 1 req/5s/IP.
  https://opentdb.com/api_config.php
  Note: English trivia, not a validated IQ test; translate/curate and
  keep attribution in each row.
- **Original rows** written for GFrameTV: mark source
  "GFrameTV original", license "Original".

## Checked 2026-12-31
No verified Vietnamese IQ/EQ question API with an open licence was
found, so upstream items are curated into this pack (with licence
metadata) instead of being scraped live by the TV.
