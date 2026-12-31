# Memories OTA

Dùng [Actions → Memories OTA](https://github.com/zajbin/GFrame-Memories/actions/workflows/memories-ota.yml) trên main. Các workflow mang số phiên bản thuộc các lần dựng trước. Không dùng lại nhánh phát hành cũ.

| App | APK đã kiểm tra | Chứng chỉ SHA-256 phải khớp | GitHub Actions secrets |
|---|---|---|---|
| android | GFrame 2.37 (48) | 63d945d97469b948908f970ecb7d678c7a0696dcae2b57936bfce7ea49f8d09f | GFRAME_KEYSTORE_BASE64, GFRAME_KEYSTORE_PASSWORD |
| wear | GWatch và mặt 1.42 (43) | 5a6e595c8e3a6797eba722e2fc96804bd87293d4e9a3ca0bb5ba02ab97af46ea | MEMORIES_KEYSTORE_BASE64, MEMORIES_KEYSTORE_PASSWORD |

[Kiểm tra APK gốc](https://github.com/zajbin/GFrame-Memories/actions/runs/51502116359). Mỗi kho khóa phải có một khóa riêng phù hợp, với mật khẩu khóa trùng mật khẩu kho. Chủ kho nhập trực tiếp trong Settings → Secrets and variables → Actions. Không đưa dữ liệu khóa vào repo, chat hay gói bàn giao. Nếu thiếu khóa gốc GFrame, giữ nguyên OTA Android. Không thay bằng khóa Wear.

1. Chọn app và check trước. Chế độ này kiểm thử, đối chiếu APK đã phát hành với JSON và kiểm tra chữ ký. Nếu thiếu secret, cảnh báo Build only nghĩa là chưa ký được. Tìm dòng Verified kèm tên APK mới để xác nhận bước ký thành công.
2. Chuẩn bị bản mới trên main sau khi được duyệt. Tăng versionName và versionCode. Android sửa android/AndroidManifest.xml và nhãn android/Main.java. Wear sửa cả wear/sync và wear/face, đồng bộ nhãn, tên xuất, kiểm tra phiên bản trong Install, FaceUpdate, LegacyFace và bài thử. Giữ mã gói và chứng chỉ, không tăng ngưỡng nhận diện mặt cũ v1.36. Không sửa JSON trước.
3. Sau check thành công, chạy publish trên main với confirm đúng tag mới, chẳng hạn v2.38 hoặc wear-v1.43, cùng notes mô tả thay đổi. Workflow cần quyền ghi contents và được phép đẩy commit lên main. Quyền chạy workflow không yêu cầu nhận file khóa.
4. Kiểm tra Release, tải lại APK, xác minh SHA-256 với updates/android.json hoặc updates/wear-2026.json rồi thử OTA trên máy đã cài bản trước. Cập nhật liên kết README, wear/README và docs/index.html theo phiên bản mới. Website và tài liệu không tự đổi qua workflow này.
5. Nếu Release đã tạo nhưng cập nhật main thất bại, không ghi đè tag. Kiểm tra lại mã nguồn, mã gói, chữ ký, versionCode và hash tệp tải lại. Khi đạt, gửi riêng JSON qua pull request nếu nhánh được bảo vệ. Không hạ versionCode để sửa lỗi trên máy đã nâng cấp.
