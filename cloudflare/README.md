# Máy chủ dựng 3D

App gửi ảnh và mã đăng nhập Firebase, Worker kiểm tra rồi gọi Tripo bằng khoá để trên máy chủ. Chạy được trên gói miễn phí của Cloudflare.

```powershell
npm install
npm test                                  # Tripo giả, không tốn tiền
npx wrangler login
npx wrangler deploy
npx wrangler secret put TRIPO_API_KEY     # dán khoá khi được hỏi
```

Sau đó điền địa chỉ Worker vào `model3d.url` trong `gradle.properties` rồi build lại app.

Thử không tốn tiền:
- Mở `https://<địa chỉ Worker>/check`: `{"ok":true}` là khoá đúng và gọi được Tripo.
- Thử trọn vòng trong app: `npx wrangler deploy --var TEST_TASK_ID:<mã việc đã xong>`; nút dựng 3D sẽ trả mô hình cũ, không dựng mới. Deploy lại không kèm `--var` để về chế độ thật.

Hạn mức mỗi ngày và bản mô hình Tripo chỉnh trong `wrangler.toml`. Tripo tính khoảng 0,30 USD mỗi mô hình.
