# Quản trị Nguyên Bảo Bakery, bản web

React, TypeScript, Vite, Tailwind, shadcn/ui. Đọc ghi cùng Firestore và cùng luật bảo vệ với app Android.

| Lệnh | Việc |
| --- | --- |
| `npm run dev` | Chạy thử trên máy bằng dữ liệu mẫu: http://localhost:5178/quan-tri/ |
| `npm test` | Đối chiếu luật đơn với app, kiểm tra màu |
| `npm run test:live` | Chạy lớp dữ liệu thật với Firestore giả lập và `firestore.rules` (cần Java 21 trở lên) |
| `npm run build` | Build vào `firebase/hosting/public/quan-tri` |

- `../web-shared` là luật dùng chung với web khách, mã trong `src` gọi qua `@shared/...`; tệp mà kiểm thử Node chạy tới thì dùng đường dẫn tương đối vì Node không hiểu bí danh.
- `../web-shared/flow.ts` chép luật từ `OrderFlow.kt`. Sửa luật trong app thì sửa ở đây rồi xuất lại tình huống (cách làm ghi ở `WebParityExport.kt`) và chạy `npm test`.
- Trang thật: https://nguyenbao-bakery.web.app/quan-tri/. Đưa bản mới lên: `npm run build`, rồi trong `firebase/` chạy `firebase deploy --only hosting`. Trang lấy cấu hình từ `/__/firebase/init.json` của Hosting, không để khoá trong mã nguồn.
- Chỉ tài khoản có vai trò Quản trị hoặc Nhân viên vào được. Quyền thật do `firestore.rules` quyết định, trang web chỉ ẩn hiện nút cho gọn.
- Bản xem thử không cần đăng nhập: thêm `?demo`, ví dụ https://nguyenbao-bakery.web.app/quan-tri/?demo. Dữ liệu mẫu nằm trong bộ nhớ, không nối Firestore.
