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

# Nhận tin tiền về từ ngân hàng (SePay)

Khách chuyển khoản với nội dung `NB <mã đơn>`, SePay báo cho Worker, Worker ghi vào đúng đơn. Khoản nào không rõ của đơn nào thì nằm ở trang "Kết nối ngân hàng" để chủ tiệm gắn tay. App và Worker không giữ mật khẩu ngân hàng.

Chủ tiệm tự làm một lần:

1. Đăng ký ở sepay.vn, liên kết tài khoản ngân hàng của tiệm (đúng số đang ghi trong Cài đặt tiệm).
2. Tạo webhook, địa chỉ `https://<địa chỉ Worker>/bank/webhook`, kiểu xác thực chữ ký HMAC-SHA256, chép khoá bí mật.
3. Trong Google Cloud của dự án Firebase, tạo tài khoản dịch vụ có hai vai trò `Cloud Datastore User` và `Firebase Cloud Messaging API Admin` (vai trò sau dùng cho thông báo tức thì), tạo khoá JSON.
4. Dán hai khoá khi được hỏi, không lưu vào git hay gửi cho ai:

```powershell
npx wrangler secret put SEPAY_SECRET
cmd /c "npx wrangler secret put FIREBASE_SERVICE_ACCOUNT < C:\đường-dẫn\khoá.json"
```

Khoá JSON có nhiều dòng nên nạp từ file, xong thì xoá file. SePay có Test mode cho tạo tài khoản ngân hàng giả, chưa cần liên kết ngân hàng thật.

Mặc định `BANK_MODE = "test"`: tiền về chỉ ghi vào đơn thử nghiệm (mã TNxxx). Dùng "Mô phỏng giao dịch" của SePay để thử, đúng rồi mới đổi thành `"live"` trong `wrangler.toml` và deploy lại. Đã chạy thật thì không mô phỏng giao dịch với mã đơn thật, vì tin mô phỏng cũng có chữ ký đúng.

`npm test` đã gồm phần này với Firestore giả. Thử với bộ giả lập của Google (cần Java 25, chạy trong thư mục `firebase/`):

```powershell
firebase emulators:exec --only firestore --project demo-nguyenbao "node --test ../cloudflare/test/bank.test.mjs"
```

# Thông báo tức thì

App và trang quản trị gọi `POST /notify` ngay sau khi ghi đơn hoặc nhắn tin, Worker gửi tín hiệu qua Firebase Cloud Messaging (miễn phí) tới máy của bên kia, kể cả khi app đã tắt. Tín hiệu không mang nội dung, app tự đọc Firestore rồi mới hiện.

Chỉ cần bí mật `FIREBASE_SERVICE_ACCOUNT` ở trên. Chưa có bí mật này thì mọi thứ vẫn chạy, chỉ là app đã tắt hẳn sẽ báo chậm tối đa 15 phút.
