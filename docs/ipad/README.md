# GFrame Memories Web — iPad 2 / iOS 9

Bản nháp một file `index.html`, JavaScript ES5, không thư viện ngoài. Giao diện/chức năng sao chép từ GFrame (máy tính bảng) trong khả năng Safari iOS 9.

## Đã dựng (khả thi)

- Cài đặt giống GFrame: tiêu đề + “Phát triển bởi Terry”, ô link album + ▾ lịch sử 20 album (tên album, ✓ album hiện tại, ✕ xoá), Dán/Xoá, ghi chú chia sẻ, chuyển Tiếng Việt/English, 3 chế độ phát (Chỉ hình / Hình và video ngẫu nhiên / Chỉ video), công tắc Giờ & thời tiết, nút Khóa trình chiếu, Hướng dẫn, Kiểm tra cập nhật, Ủng hộ Terry.
- Trình chiếu: ảnh ngẫu nhiên không lặp (túi shuffle), 30 giây/ảnh, crossfade 1,1 giây, pan/zoom chậm (Ken Burns), tải trước 3 ảnh, tự đọc lại album mỗi giờ, tự phát album gần nhất khi mở.
- Thao tác: chạm/vuốt trái = tiếp, chạm đúp/vuốt phải = quay lại (có lịch sử quay lại), nhấn giữ = cài đặt.
- Cụm giờ/ngày/thời tiết/địa điểm góc phải, tự co giãn theo chiều rộng màn hình ngang/dọc, giờ không bị cắt; GPS tối đa mỗi giờ, thời tiết Open-Meteo (mưa phùn ≤0,1 mm hiện Nhiều mây), tên địa điểm lưu cache.
- Khóa trình chiếu: PIN 4–8 số nhập 2 lần, mã khôi phục 8 ký tự hiện một lần, sai 10 lần tạm khóa 5 phút, đổi/xoá PIN cần PIN hiện tại; khi khóa vuốt bị bỏ qua, chạm = sau, chạm đúp = trước, nhấn giữ đòi PIN. Hướng dẫn HHMM chỉ ở màn hình đặt PIN, trang Quên PIN chỉ ghi nhập mã khôi phục.
- Video: thử phát muted/playsinline tối đa 40 giây (chế độ kết hợp sau ≥10 ảnh), lỗi thì quay về ảnh. **Chưa chắc chắn trên iOS 9** (xem dưới).

## Không khả thi trên iPad 2 / Safari iOS 9 — cần Terry nghĩ cách khác

| Chức năng GFrame | Vì sao không làm được | Cách thay thế hiện tại |
|---|---|---|
| Chặn vuốt/nút Home tuyệt đối (ghim màn hình Android) | Trang web không chặn được nút Home/đa nhiệm của iOS | Guided Access của iOS (hướng dẫn trong app): bấm Home 3 lần |
| Tự giữ màn hình luôn sáng | iOS 9 không có Wake Lock cho web | Cài đặt → Tự động khóa = Không bao giờ |
| Quét QR ghép album | Safari iOS 9 không có camera API (getUserMedia) | Dán link thủ công |
| Đọc toàn bộ album lớn (phân trang) | CORS: phải đọc HTML qua relay công cộng, chỉ lấy ảnh ở trang đầu; relay có thể chậm/chết và thấy link album | Chỉ dùng link sẵn sàng chia sẻ; muốn chắc chắn cần server relay riêng |
| Caption ngày chụp + địa điểm từng ảnh/video (EXIF/GPS) | HTML album qua relay không cho metadata đáng tin cậy; tải file gốc để đọc EXIF quá nặng cho iPad 2 | Hiện tên album; bỏ caption từng ảnh |
| Video chắc chắn phát tự động tắt tiếng, cắt 40 giây, cache 3 clip | iOS 9 thường đòi chạm để phát video, không hỗ trợ autoplay muted (iOS 10+ mới có); URL video Google không ổn định; bộ nhớ iPad 2 chỉ 512 MB | Thử phát, lỗi thì về ảnh; chế độ Chỉ hình là chính |
| Cache 10 ảnh + 3 video bền vững, chạy nền | localStorage ~5 MB, không có Service Worker trên iOS 9, tab nền bị đóng băng | Tải trước 3 ảnh trong RAM; mở lại tự phát tiếp |
| OTA/tự cập nhật, kiểm tra phiên bản | Web không cài APK; trang tự mới khi tải lại | Link Kiểm tra cập nhật mở trang GFrame |
| Bảo mật PIN mạnh (Keystore, hash chuẩn) | Web chỉ lưu localStorage, ai mở được máy/trang đều đọc được hash; không có Secure Enclave cho web | Hash lặp + salt + tạm khóa; khóa thật dựa vào Guided Access + mật mã máy |
| Nhận diện khuôn mặt/zoom mặt, địa danh lân cận chi tiết | Cần xử lý ảnh/metadata nặng, iPad 2 không kham nổi | Pan/zoom đều |
| Chạy 24/24 như khung ảnh chuyên dụng | Safari có thể bị iOS giết khi hết RAM, pin/màn hình iPad 2 đã cũ | Cắm sạc, Guided Access, Tự động khóa = Không bao giờ |

## Dùng thử

Đưa `index.html` lên GitHub Pages (ví dụ thư mục `docs/ipad/`), mở bằng Safari trên iPad, Chia sẻ → Thêm vào Màn hình chính. Chưa kiểm chứng trên iPad 2 thật.
