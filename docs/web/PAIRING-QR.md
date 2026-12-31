# GWeb Memories — ghép nối QR ngược (đã triển khai trong bản nháp)

Mục tiêu: thiết bị khung ảnh (kể cả máy đời thấp như iPad 2 / iOS 9) không phải gõ/dán link album, địa chỉ Worker và
`DEVICE_TOKEN`. Thiết bị hiện mã QR, điện thoại quét, dán thông tin trên điện
thoại, thiết bị tự nhận và lưu. Không cần hai máy cùng Wi-Fi.

## Luồng người dùng

1. Trên thiết bị: Cài đặt → **Ghép bằng điện thoại** → hiện QR + đếm ngược 5 phút.
2. Điện thoại quét QR → mở trang `pair.html` trên GitHub Pages.
3. Trên điện thoại dán: link album Google Photos, địa chỉ Worker
   `workers.dev`, `DEVICE_TOKEN` (album/Worker đều tuỳ chọn, gửi phần nào
   thiết bị cập nhật phần đó) → bấm **Gửi sang thiết bị**.
4. Thiết bị nhận, hiện màn hình xác nhận (tên miền album, host Worker, token
   che `••••1234`) → bấm **Chấp nhận** mới lưu vào `localStorage`
   (`gf_album`, `gf_worker_url`, `gf_worker_token`), kiểm tra Worker
   `/health` rồi tải album như hiện tại.
5. Hết 5 phút hoặc đã ghép xong: mã hết hiệu lực, muốn ghép lại tạo QR mới.

## Kênh truyền (miễn phí)

Trang web tĩnh không có máy chủ riêng nên cần một "hộp thư" trung gian:

- **Phương án chính — MQTT công cộng qua WebSocket bảo mật (WSS):**
  thiết bị đăng ký (subscribe) một topic ngẫu nhiên, điện thoại đăng
  (publish) gói tin đã mã hoá vào topic đó. Broker miễn phí, không cần
  tài khoản: EMQX `wss://broker.emqx.io:8084/mqtt`, HiveMQ
  `wss://broker.hivemq.com:8884/mqtt`, Mosquitto
  `wss://test.mosquitto.org:8081/` — thử lần lượt, broker nào nối được
  dùng broker đó. Cần viết client MQTT 3.1.1 tối thiểu (CONNECT /
  SUBSCRIBE / PUBLISH QoS 0) bằng JavaScript ES5, không thư viện ngoài.
- Điện thoại publish dạng **retained** để thiết bị lỡ mất kết nối vẫn nhận
  được khi nối lại; thiết bị nhận xong gửi gói **ack** cùng topic, điện
  thoại hiện "Đã gửi thành công" và xoá retained (publish payload rỗng).
- **Phương án dự phòng nếu WSS không chạy trên trình duyệt cũ (iOS 9):** một Cloudflare
  Worker ghép nối dùng chung (chỉ lưu gói mã hoá, tự xoá sau 5 phút,
  giới hạn lượt/IP). Ổn định hơn nhưng tốn quota của chủ Worker và cần
  chống lạm dụng. Worker riêng của từng nhà **không** dùng làm hộp thư
  được vì lúc ghép thiết bị chưa biết địa chỉ Worker — đó chính là thứ đang
  cần truyền.

## Bảo mật

- Thiết bị sinh ngẫu nhiên: `sessionId` 64-bit (làm tên topic) và `secret`
  128-bit bằng `crypto.getRandomValues` (iOS 9 có). QR chứa URL dạng
  `.../web/pair.html#s=<sessionId>.<secret>` — phần sau dấu `#`
  (fragment) không gửi lên máy chủ GitHub Pages.
- Điện thoại mã hoá JSON `{album, workerUrl, token, sessionId, exp}`
  bằng **XSalsa20-Poly1305** (TweetNaCl.js, public domain, chạy ES5)
  với khoá suy từ `secret`; nonce ngẫu nhiên gửi kèm. Broker chỉ thấy
  topic, địa chỉ IP, thời điểm và **bản mã** — không thấy link album
  hay token.
- Thiết bị chỉ chấp nhận gói giải mã đúng MAC, đúng `sessionId`, chưa quá
  hạn 5 phút, và chỉ **một lần**; gói rác/spam trên topic bị bỏ qua.
- Ai quét được QR trong 5 phút đều gửi được thông tin ghép nối — coi QR
  như mật khẩu tạm thời; màn hình xác nhận trên thiết bị là chốt chặn cuối.
- Không dùng mã số ngắn gõ tay thay QR: mã ngắn không đủ entropy để làm
  khoá mã hoá an toàn. Không quét được QR thì quay về dán tay như hiện tại.

## Tương thích trình duyệt cũ (ví dụ iOS 9 / iPad 2)

- Được: WebSocket, canvas vẽ QR (qrcodegen bản JS của Nayuki, MIT),
  `getRandomValues`, TweetNaCl.js thuần JS, `localStorage`.
- Không dùng: camera quét QR trên thiết bị (Safari iOS 9 không có API camera
  — chính vì vậy mới làm QR ngược), WebRTC (Safari 11+ mới có),
  `crypto.subtle` (Safari 9 chưa ổn định → dùng TweetNaCl thuần JS),
  fetch/Promise/async (giữ ES5 như trang hiện tại).
- **Rủi ro lớn nhất — chứng chỉ TLS:** iPad 2 dừng ở iOS 9.3.5/9.3.6,
  kho chứng chỉ gốc cũ; broker WSS dùng chuỗi Let's Encrypt có thể bị
  Safari từ chối. Phải test thật trên iPad 2 với cả 3 broker trước khi
  chốt; nếu cả 3 đều lỗi chứng chỉ thì chuyển sang Worker ghép nối dùng
  chung (chứng chỉ Cloudflare) hoặc hộp thư HTTPS khác.
- Broker công cộng không có cam kết uptime, topic là công khai (ai biết
  topic đều đọc được bản mã và gửi rác vào được), retained xoá là
  best-effort. Cả hai máy đều cần Internet.
- Payload chỉ vài trăm byte nên không lo giới hạn kích thước của broker.

## Việc cần làm khi triển khai

1. `pair.html` (trang điện thoại, ES5, dùng chung TweetNaCl + MQTT client).
2. Thêm vào `index.html`: nút ghép, màn hình QR + đếm ngược, subscribe,
   giải mã, màn hình xác nhận, lưu + kiểm tra Worker + tải album.
3. Nhúng qrcodegen (MIT) + TweetNaCl (public domain) — ghi nguồn trong README.
4. Test: PC ↔ điện thoại trước, rồi iPad 2 thật (chứng chỉ WSS, tốc độ
   giải mã, QR đủ lớn để quét, hết hạn 5 phút, gửi sai token, spam topic).

## Trạng thái triển khai

Đã làm: `pair-lib.js` (QR byte-mode ECC M v1–10 tự viết, XSalsa20-Poly1305 +
SHA-256 dẫn khoá, MQTT 3.1.1 tối thiểu CONNECT/SUBSCRIBE/PUBLISH QoS 0 +
retained + ping), `pair.html` cho điện thoại (VI/EN), nút/màn hình QR/đếm
ngược/xác nhận trong `index.html`. QR ghi kèm chỉ số broker đã nối được để
hai máy dùng cùng broker. Kiểm chứng tại máy như README; còn thiếu test thật
iPad 2 (chứng chỉ WSS, quét QR, hết hạn) và PC↔điện thoại qua broker thật
trước khi phát hành.
