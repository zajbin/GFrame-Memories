# GWeb Memories Relay Worker

`worker.js` là Cloudflare Worker miễn phí đọc trang album Google Photos chia sẻ và trả HTML kèm CORS cho GWeb Memories. Đã ghép Worker này thì trang GWeb Memories dùng nó trước để đọc album; relay công cộng chỉ dự phòng khi Worker lỗi. Chưa ghép thì trang dùng relay công cộng.

Cách tạo chi tiết nằm ngay trong trang GWeb Memories: Cài đặt → Relay dự phòng → Hướng dẫn tạo Worker. Tóm tắt: dash.cloudflare.com → Workers & Pages → Create application → Start with Hello World! → Deploy → Edit code, dán toàn bộ `worker.js` → Deploy → Settings → Variables and Secrets → thêm Secret `DEVICE_TOKEN` (≥16 ký tự) → Deploy → ghép địa chỉ `workers.dev` + token vào trang GWeb Memories.

Route: `GET /health` (kiểm tra ghép nối), `GET /album?url=<link album đã mã hoá>` kèm header `X-GFrame-Token`. Chỉ host `photos.app.goo.gl`, `photos.google.com`, `goo.gl/photos` được phép. Hai route này còn hỗ trợ JSONP dự phòng `&callback=<tên hàm hợp lệ>` (trả `application/javascript`, album nằm trong trường `html`) cho trình duyệt cũ lỗi CORS/status 0; callback sai bị từ chối, `/exif` và `/geocode` không hỗ trợ JSONP.


Token chính gửi qua header `X-GFrame-Token`. Dự phòng cho trình duyệt cũ không qua được CORS: trang tự thử token qua URL query khi header lỗi status 0, rồi JSONP nếu XHR vẫn status 0; URL query có thể xuất hiện trong log Cloudflare, nên chỉ dùng làm dự phòng. Sau khi cập nhật `worker.js`, cần Deploy lại Worker.
