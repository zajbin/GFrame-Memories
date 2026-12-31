# GWeb Memories Relay Worker (dự phòng)

`worker.js` là Cloudflare Worker miễn phí đọc trang album Google Photos chia sẻ và trả HTML kèm CORS cho GWeb Memories. Trang GWeb Memories mặc định dùng relay công cộng; Worker này chỉ chạy khi relay công cộng chết.

Cách tạo chi tiết nằm ngay trong trang GWeb Memories: Cài đặt → Relay dự phòng → Hướng dẫn tạo Worker. Tóm tắt: dash.cloudflare.com → Workers & Pages → Create application → Start with Hello World! → Deploy → Edit code, dán toàn bộ `worker.js` → Deploy → Settings → Variables and Secrets → thêm Secret `DEVICE_TOKEN` (≥16 ký tự) → Deploy → ghép địa chỉ `workers.dev` + token vào trang GWeb Memories.

Route: `GET /health` (kiểm tra ghép nối), `GET /album?url=<link album đã mã hoá>` kèm header `X-GFrame-Token`. Chỉ host `photos.app.goo.gl`, `photos.google.com`, `goo.gl/photos` được phép.
