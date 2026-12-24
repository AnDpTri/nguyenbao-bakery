# Nguyên Bảo Bakery · Ứng dụng Android (đồ án H01)

Ứng dụng bán bánh cho tiệm Nguyên Bảo Bakery: khách xem thực đơn, đặt bánh có sẵn, đặt bánh theo yêu cầu, hỏi trợ lý AI. Quản trị viên xử lý đơn, báo giá và quản lý sản phẩm ngay trong app.

- Ngôn ngữ và giao diện: Kotlin, Jetpack Compose, Material 3
- Kiến trúc: MVVM (Compose → ViewModel → Repository → Firebase)
- Máy chủ: Firebase Authentication, Cloud Firestore, Cloud Storage, Firebase AI Logic (Gemini)
- Giao diện: phương án A "Espresso & Vàng" (xem `../docs/design/ui-options`)

## Chạy thử nhanh (chế độ demo)

Chưa cần Firebase. Khi chưa có file `app/google-services.json`, app tự chạy **chế độ demo**: dữ liệu mẫu nằm trong bộ nhớ máy, màn đăng nhập có nút chọn nhanh vai trò **Khách hàng** hoặc **Quản trị**. Đóng hẳn app thì dữ liệu về như ban đầu.

```powershell
cd D:\DoAn_TiemBanh\NguyenBaoBakery
.\gradlew.bat assembleDebug
```

File APK nằm ở `app\build\outputs\apk\debug\app-debug.apk`. Cần JDK 17 và Android SDK 35 (đường dẫn SDK ghi trong `local.properties`).

Kiểm thử đơn vị (giá, trợ lý, luồng trạng thái đơn):

```powershell
.\gradlew.bat testDebugUnitTest
```

## Kết nối Firebase (bản thật)

1. Vào https://console.firebase.google.com, tạo project (ví dụ `nguyenbao-bakery`).
2. Thêm ứng dụng Android với package name `vn.nguyenbao.bakery`, tải file `google-services.json` và đặt vào thư mục `app/`.
3. **Authentication** → Sign-in method → bật **Email/Password**.
4. **Firestore Database** → tạo database (chọn vùng `asia-southeast1`) → tab Rules: dán nội dung `firebase/firestore.rules` → Publish. Tab Indexes: tạo chỉ mục theo `firebase/firestore.indexes.json` (collection `orders`: `userId` tăng dần, `createdAt` giảm dần). Nếu quên, lần đầu mở "Đơn của tôi" Logcat sẽ in sẵn đường link tạo chỉ mục.
5. **Storage** → bắt đầu → tab Rules: dán `firebase/storage.rules`. Lưu ý: Firebase hiện yêu cầu gói Blaze (trả theo mức dùng, vẫn có hạn mức miễn phí) để tạo bucket Storage mới. Nếu chưa nâng gói, mọi chức năng khác vẫn chạy, chỉ phần tải ảnh lên báo lỗi.
6. **AI Logic** (Build → AI Logic) → Get started → chọn **Gemini Developer API**. Khóa API được Firebase giữ, không nằm trong APK. Firebase bật kèm App Check: vào **App Check → Apps → Manage debug tokens** thêm mã debug in trong Logcat (tag `DebugAppCheckProvider`) cho máy ảo/máy dev. Model đang dùng: `gemini-3.5-flash-lite` (đổi trong `GeminiAdvisor.MODEL`).
7. Build lại app. Màn Tài khoản sẽ hiện "Nguồn dữ liệu: Firebase".
8. Tạo quản trị viên đầu tiên: đăng ký một tài khoản trong app, rồi vào Firestore → `users/{uid}` → đổi trường `role` từ `CUSTOMER` thành `ADMIN`. Đăng nhập lại.
9. Lần đầu vào Tổng quan, quản trị bấm **Nạp thực đơn mẫu** để tạo 9 sản phẩm, 4 danh mục và bộ đếm mã đơn.

## Cấu trúc mã nguồn

Kiến trúc nhiều lớp (Clean Architecture rút gọn) + MVVM. Chi tiết, sơ đồ phụ thuộc và quy ước: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

```
app/src/main/java/vn/nguyenbao/bakery/
├── BakeryApplication.kt     Khởi tạo app, App Check
├── MainActivity.kt
├── di/AppContainer.kt       Lắp ráp phụ thuộc: chọn bản Firebase hay demo
├── domain/                  Không phụ thuộc Android/Firebase
│   ├── model/               Product, Order, CustomForm, Promo... và quy tắc giá
│   └── repository/          Hợp đồng (interface) Auth/Catalog/Order/Advisor/Promo/Model3D
├── data/                    Các bản triển khai hợp đồng
│   ├── firebase/            Auth, Firestore, Storage, Gemini, Cloud Functions (3D)
│   ├── demo/                Bản demo trong bộ nhớ (chạy không cần Firebase)
│   ├── local/               Giỏ hàng, bánh đã lưu
│   ├── advisor/             Trợ lý theo luật (dự phòng) và chốt chặn dị ứng, ngân sách
│   ├── ai/                  Sinh ảnh bánh (Gemini hoặc bản miễn phí)
│   └── seed/                Dữ liệu mẫu
├── ui/                      Mỗi tính năng: XxxScreen.kt (giao diện) + XxxViewModel.kt
│   ├── home, detail, custom, chat, cart, orders, account, promo, auth
│   ├── admin/               Tổng quan, Đơn & báo giá, Sản phẩm
│   ├── components/, common/ Thành phần và câu chữ dùng chung
│   ├── season/, theme/      Hiệu ứng mùa, màu chữ bo góc
│   └── navigation/          Điều hướng theo vai trò
└── util/                    Giờ Việt Nam, khung giờ nhận bánh
app/src/main/assets/         Trình xem 3D (model-viewer) và mô hình bánh mẫu
app/src/test/                Kiểm thử đơn vị
cloudflare/                  Máy chủ dựng 3D (Worker giữ khoá Tripo), xem cloudflare/README.md
firebase/                    Rules, chỉ mục, Cloud Functions (functions/), Hosting (hosting/)
docs/                        Tài liệu kỹ thuật của mã nguồn
```

## Chức năng đã có

Khách hàng: đăng ký, đăng nhập, quên mật khẩu; xem và tìm bánh theo danh mục; chi tiết bánh chọn cỡ, cốt, chữ trên bánh, phụ kiện; giỏ hàng; thanh toán khi nhận hoặc cọc 30%; giao tận nơi (miễn phí từ 500.000đ) hoặc nhận tại tiệm; đặt bánh theo yêu cầu 3 bước có ảnh mẫu và giá dự kiến; nhận, chấp nhận hoặc từ chối báo giá; theo dõi tiến trình đơn; hủy đơn khi tiệm chưa xác nhận; trợ lý AI gợi ý theo dịp, số người, ngân sách, dị ứng và lưu lịch sử tư vấn; sắp xếp, lọc theo giá; sửa hồ sơ, đổi mật khẩu.

Quản trị: tổng quan doanh thu hôm nay, biểu đồ 7 ngày, lịch giao trong ngày; xử lý đơn theo trạng thái, xác nhận, từ chối kèm lý do; báo giá đơn đặt riêng; thêm, sửa, ẩn, xóa sản phẩm; quản lý danh mục (thêm, đổi tên, đổi thứ tự, xoá); lịch đơn theo tháng; đơn theo trạng thái.

## Điểm nổi bật mới

- **Đặt bánh riêng bằng AI agent:** khách trò chuyện, trợ lý (Gemini, dự phòng bằng luật khi mất mạng) hỏi dần số người, vị, màu, chữ, ngày giờ, cách nhận và tự điền phiếu. Phiếu và bánh 3D cập nhật ngay đầu màn hình. Khách bấm "Gửi yêu cầu báo giá" để xác nhận, AI không tự gửi đơn. Vẫn có nút "Tự chọn" để chọn tay.
- **Xem trước bánh 3D:** dựng từ thông số (số tầng, cỡ, màu kem, chữ trên bánh), tự xoay chậm, kéo ngang để xoay (`ui/custom/CakePreview3D.kt`).
- **Hiệu ứng theo mùa:** tự đổi theo ngày (Giáng sinh tuyết rơi, Năm mới, Tết hoa mai, Valentine tim, Trung thu lá). Hạt rơi phủ cả đầu trang và thanh điều hướng, viền tuyết đọng trên thanh điều hướng (`ui/season/Season.kt`).
- **Chuyển động:** thẻ hiện dần khi cuộn, nút nảy khi bấm, tim yêu thích "bật", số trên giỏ nhún, chuyển màn trượt mượt, khung chờ nhấp nháy, số liệu quản trị đếm lên. Tất cả tự tắt khi máy bật giảm chuyển động.
- **App Check:** chỉ app thật mới gọi được Gemini. Bản debug cần thêm debug token trong Firebase Console → App Check.

## Việc còn lại

- Bật Cloud Storage để tải ảnh bánh từ điện thoại (mã đã có, cần gói Blaze)
- Thông báo đẩy qua máy chủ (FCM): hiện app tự kiểm tra đơn ở nền nên có thể báo chậm
- Tiệm điền thành phần thật cho 9 món trong thực đơn (trợ lý không gợi ý món chưa khai thành phần cho khách dị ứng)
- Thử trên nhiều điện thoại thật, đo thời gian phản hồi

## Dữ liệu thử nghiệm

Quản trị vào **Cửa hàng → Dữ liệu thử nghiệm → Nạp**: thêm 98 bánh, 7 danh mục, 50 đơn, 10 khách giả (mã `tn-…`, `TN…`). Cộng với thực đơn mẫu là 107 bánh, 10 danh mục. Bấm **Gỡ** để xoá sạch, dữ liệu thật giữ nguyên. Bản demo cũng nạp được (vào bộ nhớ).

## Kịch bản trợ lý AI

24 câu hỏi thử trên Gemini thật: `app/src/androidTest/.../AdvisorScenariosTest.kt`. Chạy với tham số `-e gemini true`, kết quả ghi ra `advisor.json` trong thư mục riêng của app.

## Ghi chú

Thư mục `android/` cạnh đây là bản thử trước (SQLite + mô hình AI chạy trên máy), không dùng Firebase. Bản này (`NguyenBaoBakery/`) thay thế bản đó để đúng yêu cầu đề cương. Hai bản dùng chung package name, cài bản này sẽ ghi đè bản cũ trên cùng máy.
