# GWeb Memories — chạy trên trình duyệt, mọi thiết bị có web

GWeb Memories không phải app riêng cho một máy nào: nó chạy ngay trên trình duyệt của **mọi thiết bị có web** — máy tính bảng đời thấp, iPad/iPhone iOS đời thấp (kể cả iPad 2 / iOS 9), điện thoại/máy tính bảng Android, máy tính và TV có trình duyệt. Không cần cài app: mở link, dán link album là trình chiếu.

Bản nháp `index.html` + `pair.html` + `pair-lib.js` + `manifest.webmanifest` + `service-worker.js` + `icons/`, JavaScript ES5, không thư viện ngoài (QR/mã hoá/MQTT tự viết trong `pair-lib.js`) để trình duyệt cũ cũng chạy được. Giao diện/chức năng sao chép từ GFrame (máy tính bảng) trong khả năng của trình duyệt; thiết bị càng cũ thì các giới hạn ở bảng dưới càng rõ.

## Đã dựng (khả thi)

- Cài đặt giống GFrame: tiêu đề + “Phát triển bởi Terry”, ô album hiện **tên album** thay link như các app còn lại (chạm vào ô hoặc bấm Dán để hiện/sửa link thật; chưa biết tên thì hiện link) + ▾ lịch sử 20 album (tên album, ✓ album hiện tại, ✕ xoá), Xoá/Dán cùng hàng bên phải (không còn nút Phát), ghi chú chia sẻ, chuyển Tiếng Việt/English, 3 chế độ phát (Chỉ hình / Hình và video ngẫu nhiên / Chỉ video), công tắc Giờ & thời tiết, nút Khóa trình chiếu, Hướng dẫn, Xoá bộ nhớ đệm (cache) kèm ghi chú giới hạn cache, Kiểm tra cập nhật, Ủng hộ Terry.
- Trình chiếu: ảnh ngẫu nhiên không lặp (túi shuffle), 30 giây/ảnh, crossfade 1,1 giây (cosine), Pan/Zoom đúng thông số GFrame Android/GFrameTV (`Pan.java`): crop phủ kín màn hình, đứng yên 1,5 giây rồi pan một trục (ngang/dọc tuỳ tỉ lệ ảnh-màn hình, hướng ngẫu nhiên) tới cuối ở ~15,25 giây rồi quay lại điểm đầu ở 29 giây, easing ramp 0,08; trình duyệt có FaceDetector thì từ 21,5 giây zoom 6,5 giây (smoothstep) vào nhóm khuôn mặt như bản native, không có thì pan thuần đúng nhánh không-mặt của bản native, ảnh tải theo bề ngang màn hình (1024–1920px) để zoom không mờ, tải trước 3 ảnh, tự đọc lại album mỗi giờ, tự phát album gần nhất khi mở.
- Thao tác: chạm số Giờ:Phút góc trên bên phải = cài đặt (nhấn giữ màn hình cũng vào cài đặt; tắt Giờ & thời tiết thì nhấn giữ); nút ✕ góc trên bên phải của menu = lưu mọi cài đặt (album, chế độ phát, Giờ & thời tiết, ngôn ngữ, Worker dự phòng), thoát menu và bắt đầu trình chiếu — link album/Worker sai định dạng thì báo lỗi và ở lại menu; chọn chế độ phát hay album trong lịch sử chỉ chọn, chưa thoát menu, chạm 1 lần = tiếp, chạm đúp = quay lại (có lịch sử quay lại). Không dùng vuốt. Không còn nút menu riêng.
- Cụm giờ/ngày/thời tiết/địa điểm góc phải, tự co giãn theo chiều rộng màn hình ngang/dọc, giờ không bị cắt; GPS tối đa mỗi giờ, thời tiết Open-Meteo (mưa phùn ≤0,1 mm hiện Nhiều mây), tên địa điểm lưu cache.
- Khóa trình chiếu: PIN 4–8 số nhập 2 lần, mã khôi phục 8 ký tự hiện một lần, sai 10 lần tạm khóa 5 phút, đổi/xoá PIN cần PIN hiện tại; khi khóa chạm = sau, chạm đúp = trước, chạm Giờ:Phút hoặc nhấn giữ đòi PIN. Hướng dẫn HHMM chỉ ở màn hình đặt PIN, trang Quên PIN chỉ ghi nhập mã khôi phục.
- Video: thử phát muted/playsinline tối đa 40 giây (chế độ kết hợp sau ≥10 ảnh), lỗi thì quay về ảnh. **Chưa chắc chắn trên trình duyệt cũ như iOS 9** (xem dưới).
- Giữ màn hình sáng: tự xin Screen Wake Lock khi mở trang/chạm/quay lại trang (tự xin lại sau khi ẩn/hiện, nhả khi ẩn); trạng thái hiện trong Cài đặt. Máy cũ không hỗ trợ (iOS 9) thì hướng dẫn đặt Tự động khóa = Không bao giờ + cắm sạc.
- Toàn màn hình/cài như app: tự vào toàn màn hình khi mở trang/chạm lần đầu (Fullscreen API, có tiền tố webkit/moz/ms; trình duyệt thường đòi một lần chạm, lỗi thì im lặng không báo; thoát bằng Esc/vuốt cạnh thì chạm tiếp theo tự vào lại); không còn nút toàn màn hình nào (kể cả trong Cài đặt); nút **Cài GWeb như ứng dụng** nằm ở cuối cùng của menu cài đặt; PWA manifest (`display: fullscreen`, icon 192/512 nền trong suốt, `background_color`/`theme_color: transparent`, file icon đổi tên `gweb-*-v3.png` để phá cache shortcut cũ) + service worker chỉ cache app shell (network-first, không cache album/ảnh/relay) + nút **Cài GWeb như ứng dụng** dùng `beforeinstallprompt` trên trình duyệt hiện đại, không có prompt thì mở hướng dẫn theo nền tảng. iOS/iOS cũ: meta `apple-mobile-web-app-capable` + apple-touch-icon 180/152/120 + hướng dẫn Safari → Chia sẻ → Thêm vào Màn hình chính; mở từ biểu tượng GWeb thì không còn thanh địa chỉ.

## Giới hạn của bản web (rõ nhất trên thiết bị/trình duyệt cũ như iPad 2 / iOS 9)

| Chức năng GFrame | Vì sao không làm được | Cách thay thế hiện tại |
|---|---|---|
| Chặn vuốt/nút Home tuyệt đối (ghim màn hình Android) | Trang web không chặn được nút Home/đa nhiệm của hệ điều hành | iOS: Guided Access (bấm Home 3 lần); Android: Ghim màn hình; máy tính/TV: toàn màn hình trình duyệt |
| Tự giữ màn hình luôn sáng | Đã dùng Screen Wake Lock trên trình duyệt hỗ trợ; trình duyệt cũ (iOS 9) không có Wake Lock cho web | Máy cũ: đặt Tự động khóa = Không bao giờ / tắt trình tiết kiệm màn hình + cắm sạc |
| Quét QR ghép album bằng camera của thiết bị | Trình duyệt cũ (Safari iOS 9) không có camera API (getUserMedia) | Ghép QR ngược: thiết bị hiện QR, điện thoại quét và gửi (xem dưới) |
| Đọc toàn bộ album lớn (phân trang) | CORS: phải đọc HTML qua relay công cộng, chỉ lấy ảnh ở trang đầu; relay có thể chậm/chết và thấy link album | Chỉ dùng link sẵn sàng chia sẻ; muốn chắc chắn cần server relay riêng |
| Caption ngày chụp + địa điểm từng ảnh | Ngày lấy từ dữ liệu cấu trúc album (ds:1, như bản Android/TV); địa điểm đọc GPS EXIF từ 64 KB đầu file gốc — trình duyệt bị Google chặn CORS khi đọc trực tiếp nên trang thử Worker riêng `/exif` trước → trực tiếp → relay công cộng (không gửi header Range qua relay/Worker vì CORS preflight bị chặn; Worker tự lấy 64 KB đầu ở phía server); dòng chẩn đoán “Địa điểm ảnh: …” trong Cài đặt cho biết đường nào lỗi/không có GPS/OK — rồi tra tên địa điểm qua BigDataCloud → Photon → Nominatim → Worker `/geocode` (cache theo toạ độ; dòng chẩn đoán ghi rõ nguồn nào lỗi HTTP/mạng). Worker đã tạo từ trước cần dán lại code mới trong hướng dẫn (có thêm `/exif`) rồi Deploy lại | Không có ngày/GPS hoặc lỗi mạng/CORS thì ẩn dòng đó; không hiện tên album/trạng thái relay trên ảnh. Video không đọc GPS |
| Video chắc chắn phát tự động tắt tiếng, cắt 40 giây, cache 3 clip | Trình duyệt cũ (iOS 9) thường đòi chạm để phát video, không hỗ trợ autoplay muted (iOS 10+ mới có); URL video Google không ổn định; máy đời thấp RAM ít (iPad 2 chỉ 512 MB) | Thử phát, lỗi thì về ảnh; chế độ Chỉ hình là chính |
| Cache 10 ảnh + 3 video bền vững, chạy nền | localStorage ~5 MB, trình duyệt cũ không có Service Worker, tab nền bị đóng băng | Không cache ảnh bền vững: chỉ tải trước 3 ảnh kế tiếp trong RAM (1024–1920px theo màn hình), video phát trực tiếp không tải trước, cache ảnh do trình duyệt tự quản lý theo hạn mức máy. Trang tự lưu chỉ gồm app shell ~0,3 MB (service worker, network-first, trình duyệt hiện đại) + tên địa điểm/thời tiết/trạng thái relay trong localStorage. Nút **Xoá bộ nhớ đệm (cache)** trong Cài đặt xoá app shell + đăng ký service worker + cache địa điểm/thời tiết/relay rồi tải lại trang bản mới, giữ nguyên album/lịch sử/cài đặt/PIN/Worker; trang web không xoá được cache HTTP ảnh của trình duyệt |
| OTA/tự cập nhật, kiểm tra phiên bản | Web không cài APK; trang tự mới khi tải lại | Link Kiểm tra cập nhật mở trang GFrame |
| Bảo mật PIN mạnh (Keystore, hash chuẩn) | Web chỉ lưu localStorage, ai mở được máy/trang đều đọc được hash; không có Secure Enclave/Keystore cho web | Hash lặp + salt + tạm khóa; khóa thật dựa vào Guided Access/Ghim màn hình + mật mã máy |
| Nhận diện khuôn mặt/zoom mặt, địa danh lân cận chi tiết | Chỉ trình duyệt hiện đại có FaceDetector mới nhận diện được; iOS 9/thiết bị cũ không có | Có FaceDetector: zoom mặt đúng thông số native; không có: pan thuần đúng nhánh không-mặt của `Pan.java` |
| Chạy 24/24 như khung ảnh chuyên dụng | Trình duyệt có thể bị hệ điều hành giết khi hết RAM, pin/màn hình máy cũ đã yếu | Cắm sạc, Guided Access/Ghim màn hình, tự động khóa = Không bao giờ |

## Dùng thử

Mở https://zajbin.github.io/GFrame-Memories/web/ bằng trình duyệt của bất kỳ thiết bị nào có web (máy tính bảng đời thấp, iOS đời thấp, Android, máy tính, TV có trình duyệt), dán link album rồi bấm ✕ góc trên bên phải menu để lưu và phát. Trang tự vào toàn màn hình khi mở/chạm lần đầu; hoặc Cài đặt → **Cài GWeb như ứng dụng** (trình duyệt hiện đại hiện hộp thoại cài; iOS dùng Safari → Chia sẻ → Thêm vào Màn hình chính) rồi mở từ biểu tượng GWeb để không còn thanh địa chỉ. Chưa kiểm chứng trên iPad 2 thật.

## Relay CORS (kiểm chứng 31/12/2026 bằng album ví dụ công khai)

Nguyên nhân lỗi “Không đọc được album” trên PC: hai relay cũ đều chết — `api.allorigins.win` trả 408/500/520/522 (timeout ~10–20 giây), `corsproxy.io` trả 401 (nay bắt API key, bản free chỉ cho localhost/dev). Parser không lỗi: đọc HTML trực tiếp thấy đủ ảnh.

Thứ tự relay hiện tại trong `index.html`: `corsproxy.link` → `corsproxy.site` (cả hai kiểm chứng 2 lần: HTTP 200, `Access-Control-Allow-Origin: *`, ~2 giây, parser thấy 40/40 ảnh của album ví dụ) → `allorigins` raw → `allorigins` get (JSON `contents`) → `codetabs`. Relay thành công gần nhất được nhớ (`gf_relay_ok`) và thử đầu tiên lần sau; dòng trạng thái hiện tên relay + thứ tự đang thử. Các relay đã thử và loại: cors.lol/corsfix (bắt key/đăng ký domain), codetabs (521), cors.eu.org (429), whateverorigin (500/trang lạ), corsproxy.org (chuyển sang trang VPN), thingproxy/jsonp.afeld/yacdn/proxy.cors.sh (không kết nối), r.jina.ai (401), Microlink (chỉ lấy được metadata, không trích được danh sách ảnh).

Relay công cộng có thể chết bất cứ lúc nào và thấy link album; đã ghép relay riêng (Cloudflare Worker, chỉ cho phép host Google Photos + CORS `*`) thì trang dùng relay riêng trước.

## Hai phương án relay (31/12/2026)

1. **Đã ghép Worker riêng — dùng Worker trước** (`relay-worker/worker.js`): đọc album qua Cloudflare Worker của từng nhà; relay công cộng chỉ dự phòng khi Worker lỗi. Nếu XHR header/query lỗi status 0 trên trình duyệt cũ (iOS 9), trang thử tiếp JSONP cho `/health` và `/album`. Dòng trạng thái/chẩn đoán trong Cài đặt ghi rõ đường nào OK/lỗi (HTTP/status 0/timeout/không thấy ảnh).
2. **Chưa ghép Worker — relay công cộng miễn phí** (`corsproxy.link` → `corsproxy.site` → allorigins → codetabs): không tốn quota của ai. Nhược: có thể chậm/chết, thấy link album.

**Thiết bị cũ bị chặn chéo miền (iPad 2/iOS 9):** mở địa chỉ gốc của Worker riêng (`https://<worker>.workers.dev/`) làm địa chỉ GWeb Memories — Worker phục vụ chính trang này cùng miền với relay (`/`, `pair.html`, `pair-lib.js`, `manifest.webmanifest`, `service-worker.js`, `icons/*.png` lấy từ GitHub Pages, không cần token), nên `/health`/`/album` không còn là request chéo miền. Cài đặt (album/Worker/token) lưu riêng theo địa chỉ trang, phải nhập lại một lần ở địa chỉ mới. Worker tạo từ trước cần dán lại code mới rồi Deploy lại.

Ghép nối ngay trong trang: Cài đặt → “Relay dự phòng (Cloudflare Worker riêng)” → **Hướng dẫn tạo Worker** (5 bước chi tiết VI/EN, kèm ô code để sao chép) → dán địa chỉ `https://…workers.dev` + `DEVICE_TOKEN` → **Lưu & kiểm tra** (trang gọi `/health` kèm header `X-GFrame-Token` trước khi lưu; lỗi status 0 thì thử token query rồi JSONP). Worker chỉ cho phép host album Google Photos, bắt buộc token ≥16 ký tự (so sánh hằng-thời-gian), giới hạn mềm 30 lượt/phút/IP, timeout 15 giây, trần 10 MB. Token lưu localStorage trên thiết bị. Mỗi nhà tự tạo Worker riêng, không dùng chung.

## Ghép nối QR ngược (đã triển khai trong bản nháp, chưa test máy thật)

Cài đặt → **Ghép bằng điện thoại (quét QR)** → thiết bị hiện QR + đếm ngược 5 phút →
điện thoại quét mở `pair.html`, dán link album và/hoặc địa chỉ Worker +
`DEVICE_TOKEN` → Gửi. Dữ liệu mã hoá đầu-cuối XSalsa20-Poly1305 (khoá nằm
trong QR, fragment `#` không gửi lên GitHub Pages), truyền qua MQTT công cộng
WSS (EMQX → HiveMQ → Mosquitto, broker nào nối được thì QR ghi broker đó để
điện thoại dùng đúng broker), publish retained + ack mã hoá + xoá retained.
Thiết bị hiện màn hình xác nhận (album, host Worker, token che `••••1234`) rồi mới
lưu `gf_album`/`gf_worker_url`/`gf_worker_token` và tải album. Không cần cùng
Wi-Fi, không tốn quota Cloudflare. QR là mật khẩu tạm 5 phút, dùng một lần.

Rủi ro chưa kiểm chứng: chứng chỉ TLS của broker WSS trên trình duyệt cũ
(iOS 9.3.5) có thể bị Safari từ chối — phải test thật trên máy cũ; nếu cả 3 broker lỗi thì cần
Worker ghép nối dùng chung làm hộp thư (chỉ lưu bản mã). Broker công cộng
không cam kết uptime; topic công khai nhưng chỉ lộ bản mã.

Kiểm chứng tại máy: SHA-256 vector `abc`, Poly1305 RFC 8439 vector + đối
chiếu 0–256 byte với bản tham chiếu, seal/unseal + sửa gói/sai khoá bị loại,
QR giải mã ngược + syndrome Reed-Solomon = 0 ở version 1/7/10, luồng MQTT
giả lập thiết bị↔điện thoại (spam bị bỏ, ack, xoá retained) PASS, HTTP local 200
cả 3 file, không arrow/`let`/`const`/`fetch`/template string.
