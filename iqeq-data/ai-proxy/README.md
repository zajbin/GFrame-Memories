# Câu hỏi AI qua Cloudflare Worker / AI questions via Cloudflare Worker

Mỗi gia đình tự tạo Worker trong tài khoản Cloudflare miễn phí của
mình và dùng quota riêng. GFrameTV **không** gắn sẵn khóa dùng chung
và không cần API key của nhà cung cấp AI: suy luận dùng Workers AI
binding (`env.AI`). Secret duy nhất là `DEVICE_TOKEN`, mã ghép nối
TV ↔ Worker do phụ huynh tự đặt.

Each family creates the Worker in its own free Cloudflare account and
uses its own quota. GFrameTV embeds **no** shared key and needs no AI
provider API key: inference uses the Workers AI binding (`env.AI`).
The only secret is `DEVICE_TOKEN`, a TV ↔ Worker pairing code chosen
by the parent.

## Tạo Worker trên Cloudflare Dashboard (không cần cài gì)

1. Mở <https://dash.cloudflare.com> → **Workers & Pages** →
   **Create application** → **Start with Hello World!**
2. Đặt tên `gframetv-ai-questions`, bấm **Deploy**.
3. Mở **Edit code**, chọn tất cả (`Ctrl+A`), xoá code mẫu và dán
   toàn bộ nội dung file [`worker.js`](worker.js) trong thư mục này,
   rồi bấm **Deploy**.
4. Quay lại trang Worker → **Settings** → **Bindings** →
   **Add binding** → **Workers AI**. Đặt tên biến đúng là `AI`,
   lưu/deploy.
5. **Settings** → **Runtime variables and secrets** →
   **Add variable** → chọn **Secret**, đặt tên `DEVICE_TOKEN`, tự
   nghĩ một mã riêng dài ít nhất 16 ký tự rồi lưu/deploy. Không chia
   sẻ mã này, không đưa vào chat/GitHub.
6. Copy địa chỉ Worker dạng
   `https://gframetv-ai-questions.<subdomain-của-bạn>.workers.dev`.

## Create the Worker in the Cloudflare Dashboard (nothing to install)

1. Open <https://dash.cloudflare.com> → **Workers & Pages** →
   **Create application** → **Start with Hello World!**
2. Name it `gframetv-ai-questions` and click **Deploy**.
3. Open **Edit code**, select all (`Ctrl+A`), delete the sample and
   paste the whole [`worker.js`](worker.js) file from this folder,
   then click **Deploy**.
4. Back on the Worker page: **Settings** → **Bindings** →
   **Add binding** → **Workers AI**. Set the variable name exactly
   to `AI`, then save/deploy.
5. **Settings** → **Runtime variables and secrets** →
   **Add variable** → choose **Secret**, name it `DEVICE_TOKEN`,
   invent a private code of at least 16 characters, then save/deploy.
   Never share this code or put it in chat/GitHub.
6. Copy the Worker address:
   `https://gframetv-ai-questions.<your-subdomain>.workers.dev`.

## Ghép nối GFrameTV / Pair GFrameTV

1. Trên TV: **Cài đặt → Chế độ trẻ em** (nhập mật khẩu admin) →
   **Câu hỏi AI (Cloudflare)** → TV hiện mã QR.
   On TV: **Settings → Kids mode** (admin PIN) →
   **AI questions (Cloudflare)** → the TV shows a QR code.
2. Điện thoại cùng Wi-Fi quét QR, dán địa chỉ Worker +
   `DEVICE_TOKEN`, bấm **Ghép nối với TV**. Không nhập API key AI.
   Scan the QR with a phone on the same Wi-Fi, paste the Worker
   address + `DEVICE_TOKEN`, and pair. Do not enter any AI API key.
3. TV tự kiểm tra `/health`; đúng mới lưu mã hoá bằng Android
   Keystore và bật. Sai thì không lưu gì.
   The TV checks `/health` first and only saves (encrypted with
   Android Keystore) and enables AI when it passes.
4. Tắt/đổi mã: cùng hàng đó trên TV chọn **Tắt** hoặc **Ghép lại**;
   đổi `DEVICE_TOKEN` trên Cloudflare là mã cũ hết hiệu lực ngay.
   To turn off/rotate: use **Off** or **Re-pair** on the same TV row;
   changing `DEVICE_TOKEN` on Cloudflare invalidates the old code.

## Quota thấp / Low quota

- TV chỉ xin câu mới khi cache IQ/EQ sắp hết: tối đa **1 lượt/6 giờ,
  4 lượt/ngày**, mỗi lượt 4 câu IQ + 4 câu EQ, cache tối đa
  200 câu/môn. `GET /health` không gọi model, không tốn quota AI.
- Worker giới hạn `max_tokens`, không retry khi model lỗi. Trần cứng
  `MAX_BATCHES_PER_DAY=4` lượt gọi model/ngày áp dụng khi gắn thêm KV
  `AI_CACHE` (tuỳ chọn, xem `wrangler.toml`).
- Hết quota/lỗi mạng thì TV tự dùng câu hỏi offline/nguồn mở như cũ;
  trên gói Free không phát sinh hoá đơn.

## Dữ liệu gửi đi / Data sent

TV chỉ gửi dữ liệu tổng hợp: môn (IQ/EQ), trình độ mục tiêu, nhóm độ
chính xác/chuỗi đúng, hash các khái niệm AI đã dùng. Không gửi tên,
ngày sinh, ảnh, link album hay mã thiết bị. Câu trả về được kiểm tra
chặt cả ở Worker lẫn TV (schema, trình độ lệch ≤1,5 tuổi, 4 đáp án
khác nhau, cấm chẩn đoán/khẳng định điểm IQ/EQ); sai là bỏ cả lượt.

The TV sends only aggregate data: subject (IQ/EQ), target level,
accuracy/streak buckets and hashes of used AI concepts — never a
name, birth date, photo, album link or device ID. Returned questions
are strictly validated in both Worker and TV; an invalid batch is
discarded.

## Cách khác: Wrangler CLI (tuỳ chọn) / Alternative: Wrangler CLI

```bash
cd iqeq-data/ai-proxy
npx wrangler login
npx wrangler deploy
npx wrangler secret put DEVICE_TOKEN   # nhập tại terminal, không qua chat
```

Kiểm tra nhanh, không tốn quota AI / Quick check, no AI quota used:

```bash
curl -H "X-Device-Token: <DEVICE_TOKEN>" \
  https://gframetv-ai-questions.<subdomain>.workers.dev/health
# -> {"ok":true,"service":"gframetv-ai-questions"}
```

## Test local (không mạng, không quota)

```bash
node test.mjs   # mock Workers AI: health/auth/cap/invalid batch
```
