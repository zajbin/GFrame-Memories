[English](README.md) · **Tiếng Việt**

[![GFrame Memories — Máy tính bảng cũ. Kỷ niệm còn đây.](assets/vi.jpg)](https://raw.githubusercontent.com/zajbin/GFrame-Memories/main/assets/demo-vi.mp4)

[![Tải APK](https://img.shields.io/badge/TẢI_APK-v2.15-60EACF?style=for-the-badge&labelColor=063239)](https://github.com/zajbin/GFrame-Memories/releases/download/v2.15/GFrame-Memories-2.15.apk) [![Xem video](https://img.shields.io/badge/VIDEO_TIẾNG_VIỆT-24s-FFAE59?style=for-the-badge&labelColor=063239)](https://raw.githubusercontent.com/zajbin/GFrame-Memories/main/assets/demo-vi.mp4)

[GWatch Memories v1.29 · APK](https://github.com/zajbin/GFrame-Memories/releases/download/wear-v1.29/GWatch-Memories-1.29.apk) · [Wear OS](wear/README.md)

**Cập nhật qua GitHub** — Cài đè bản hỗ trợ OTA một lần. Trên Android, nhấn giữ ảnh rồi chọn **Kiểm tra cập nhật**. Trên đồng hồ, mở GWatch Memories và chọn cùng mục. Ứng dụng kiểm tra phiên bản trên GitHub khi mở Android hoặc khi đồng hồ tải thêm ảnh qua Wi-Fi, tối đa mỗi ngày một lần nếu kiểm tra thành công. Bạn xác nhận trước khi cài. Một số đồng hồ có thể chặn cài APK.

# GFrame Memories

Đặt chiếc máy tính bảng cũ lên kệ, chọn một album gia đình và để mỗi lần đi ngang qua là một dịp xem lại ảnh cũ. GFrame Memories chạy trên điện thoại và máy tính bảng Android 6.0 trở lên, miễn phí, không quảng cáo và không cần đăng nhập Google.

[Các bản phát hành](https://github.com/zajbin/GFrame-Memories/releases) · [Góp ý hoặc báo lỗi](https://github.com/zajbin/GFrame-Memories/issues) · [Logo dạng vector](assets/GFrame.svg)

## Bắt đầu trong 3 bước

1. Tải và cài tệp APK ở đầu trang trên thiết bị Android.
2. Mở album trong Google Photos, chọn **Chia sẻ** rồi tạo hoặc sao chép liên kết.
3. Dán liên kết vào GFrame Memories và chọn **Phát ngẫu nhiên**. Nhấn giữ ảnh để đổi album.

> Video dùng ảnh minh họa do AI tạo và rút ngắn thời gian trình chiếu. Mỗi ảnh trong ứng dụng được chiếu khoảng 30 giây.

## Cách sử dụng

Mỗi ảnh hiện khoảng 30 giây. Khung hình di chuyển từ mép này sang mép kia rồi quay về. Nếu có thể giữ đủ các gương mặt phát hiện được, ứng dụng phóng gần vào những giây cuối. Việc phát hiện khuôn mặt chạy trên máy và có thể bỏ sót. Ngày và địa điểm hiện khi có dữ liệu.

| Thao tác | Chức năng |
| --- | --- |
| Chạm hoặc vuốt trái | Ảnh tiếp theo |
| Chạm đúp hoặc vuốt phải | Ảnh trước |
| Nhấn giữ | Đổi hoặc quên album, chọn tiếng Anh hoặc tiếng Việt |

Màn hình luôn sáng khi ứng dụng đang hiển thị. Ảnh cũ được thêm vào danh sách phát ngẫu nhiên khi ứng dụng đọc các trang tiếp theo. Ở giây thứ 10, ứng dụng bắt đầu tải ảnh kế tiếp. Khi mạng yếu, máy có thể phát lại tối đa 10 ảnh đã lưu tạm.

## Quyền riêng tư

Ai có liên kết chia sẻ cũng có thể xem album. Hãy che liên kết khi gửi ảnh chụp màn hình. Ứng dụng lưu liên kết trong cài đặt riêng và lưu tạm ảnh, URL cùng ngày chụp. Khi quên hoặc đổi album, bộ nhớ đệm của album cũ được xóa. Android cũng có thể tự dọn bộ nhớ đệm.

Ứng dụng dùng Internet và có thể yêu cầu bạn cho phép cài bản cập nhật. Cách đọc trang chia sẻ Google Photos không chính thức và có thể thay đổi. Khi bản thu nhỏ thiếu GPS, ứng dụng đọc tối đa 64 KiB đầu ảnh gốc. Nếu ảnh chứa GPS, dịch vụ tra cứu địa danh của Android có thể gửi tọa độ đã làm tròn của ảnh đến nhà cung cấp. Ứng dụng không xin vị trí thiết bị. Dự án độc lập với Google.

## Biên dịch

Trên Linux x86-64, cài Java 21, curl, Android SDK Platform 34 và Build Tools 34.0.0. Đặt ANDROID_HOME tới thư mục SDK rồi chạy `bash build.sh`. Script tải và kiểm tra ECJ 3.38.0, kiểm thử chuyển động và cache, sau đó tạo `build/GFrame-Memories-debug.apk`. Bản thử dùng khóa riêng do máy tạo. Giữ kín khóa phát hành.

© 2026 Terry. Bảo lưu mọi quyền.
