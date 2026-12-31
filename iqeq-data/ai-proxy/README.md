# Câu hỏi AI qua Cloudflare Worker (bản nháp — chưa deploy)

Worker này **chỉ** tạo câu hỏi IQ/EQ cho GFrameTV. Không có API key
của nhà cung cấp AI ở bất cứ đâu: suy luận dùng Workers AI binding
(`env.AI`) của chính tài khoản Cloudflare. Secret duy nhất là
`DEVICE_TOKEN` (mã ghép nối TV ↔ Worker) do phụ huynh tự đặt.

## Quota dự kiến (thấp)

- TV chỉ xin câu mới khi cache IQ/EQ sắp hết: tối đa **1 lượt/6 giờ,
  4 lượt/ngày**, mỗi lượt 4 câu IQ + 4 câu EQ, cache tối đa 200 câu/môn.
- Worker giới hạn `max_tokens`, không retry khi model lỗi, và có trần
  cứng `MAX_BATCHES_PER_DAY=4` lượt gọi model/ngày (cần KV, xem dưới).
- `GET /health` (kiểm tra ghép nối) không gọi model, không tốn quota.
- Workers AI free hiện có 10.000 Neurons/ngày cho cả tài khoản; một
  lượt tạo 8 câu bằng model 8B fast chỉ tốn một phần nhỏ. Hết quota
  thì Worker trả lỗi và TV tự dùng câu hỏi offline/nguồn mở như cũ —
  không phát sinh hoá đơn trên gói Free.

## Deploy (phụ huynh làm một lần, ~5 phút)

Cần tài khoản Cloudflare miễn phí và Node.js trên máy tính.

```bash
cd iqeq-data/ai-proxy
npx wrangler login
# (khuyến nghị) trần cứng theo ngày:
npx wrangler kv namespace create AI_CACHE
# -> mở wrangler.toml, bỏ dấu # ở khối [[kv_namespaces]] và dán id vừa in ra
npx wrangler deploy
# đặt mã ghép nối (tự nghĩ một chuỗi dài >=16 ký tự, hoặc tạo bằng
# openssl rand -hex 24) — nhập tại terminal, không gửi qua chat:
npx wrangler secret put DEVICE_TOKEN
```

`wrangler deploy` in ra địa chỉ dạng
`https://gframetv-ai-questions.<subdomain>.workers.dev`.

Kiểm tra nhanh (không tốn quota AI):

```bash
curl -H "X-Device-Token: <DEVICE_TOKEN>" \
  https://gframetv-ai-questions.<subdomain>.workers.dev/health
# -> {"ok":true,"service":"gframetv-ai-questions"}
```

## Ghép nối TV

1. Trên TV: Cài đặt → **Chế độ trẻ em** (nhập mật khẩu admin) →
   **Câu hỏi AI (Cloudflare)** → TV hiện mã QR.
2. Điện thoại cùng Wi-Fi quét QR, dán địa chỉ Worker + `DEVICE_TOKEN`,
   bấm **Ghép nối với TV**. Không nhập API key AI.
3. TV tự kiểm tra `/health`; đúng mới lưu (mã hoá bằng Android
   Keystore) và bật. Sai thì không lưu gì.
4. Tắt/đổi mã: cùng hàng đó trên TV chọn **Tắt** hoặc **Ghép lại**;
   đổi `DEVICE_TOKEN` trên Cloudflare là mã cũ hết hiệu lực ngay.

## Dữ liệu gửi đi

TV chỉ gửi dữ liệu tổng hợp: môn (IQ/EQ), trình độ mục tiêu, nhóm độ
chính xác/chuỗi đúng, hash các khái niệm AI đã dùng. Không gửi tên,
ngày sinh, ảnh, link album hay mã thiết bị. Câu trả về được kiểm tra
chặt cả ở Worker lẫn TV (schema, trình độ lệch ≤1,5 tuổi, 4 đáp án
khác nhau, cấm chẩn đoán/khẳng định điểm IQ/EQ); sai là bỏ cả lượt.

## Test local (không mạng, không quota)

```bash
node test.mjs   # mock Workers AI: health/auth/cap/invalid batch
```

Trạng thái: bản nháp, **chưa deploy, chưa phát hành APK**. Sau khi
deploy và ghép nối, cần thử trên TV thật: ghép QR thành công, câu
IQ/EQ mới xuất hiện, tắt Worker thì TV vẫn dùng câu offline.
