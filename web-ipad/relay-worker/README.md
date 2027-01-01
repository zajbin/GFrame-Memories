# GWeb Memories Relay Worker

`worker.js` là Cloudflare Worker miễn phí đọc trang album Google Photos chia sẻ và trả HTML kèm CORS cho GWeb Memories. Đã ghép Worker này thì trang GWeb Memories dùng nó trước để đọc album; relay công cộng chỉ dự phòng khi Worker lỗi. Chưa ghép thì trang dùng relay công cộng.

Cách tạo chi tiết nằm ngay trong trang GWeb Memories: Cài đặt → Relay dự phòng → Hướng dẫn tạo Worker. Tóm tắt: dash.cloudflare.com → Workers & Pages → Create application → Start with Hello World! → Deploy → Edit code, dán toàn bộ `worker.js` → Deploy → Settings → Variables and Secrets → thêm Secret `DEVICE_TOKEN` (≥16 ký tự) → Deploy → ghép địa chỉ `workers.dev` + token vào trang GWeb Memories.

Route: `GET /health` (kiểm tra ghép nối), `GET /album?url=<link album đã mã hoá>` kèm header `X-GFrame-Token`. Chỉ host `photos.app.goo.gl`, `photos.google.com`, `goo.gl/photos` được phép.


Token chính gửi qua header `X-GFrame-Token`. Dự phòng cho trình duyệt cũ không qua được CORS preflight: trang tự thử `?token=...` khi header lỗi status 0; URL query có thể xuất hiện trong log Cloudflare, nên chỉ dùng làm dự phòng. Sau khi cập nhật `worker.js`, cần Deploy lại Worker.
