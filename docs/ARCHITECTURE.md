# Kiến trúc · Nguyên Bảo Bakery

## 1. Tổng quan

App Android một module (`app`), viết bằng Kotlin + Jetpack Compose, kiến trúc **MVVM** trên nền **phân lớp domain / data / ui**. Backend là Firebase (Auth, Firestore, Storage, AI Logic, Cloud Functions, Hosting).

```
┌──────────── ui (Compose) ────────────┐
│  XxxScreen.kt  ──state/event──▶  XxxViewModel.kt
└───────────────────────────────┬──────┘
                                │ gọi qua interface
┌──────────── domain ───────────▼──────┐
│  model/ (dữ liệu, quy tắc giá)       │
│  repository/ (interface: Auth, Catalog, Order,
│               Advisor, ChatHistory, Promo…)│
└───────────────────────────────▲──────┘
                                │ triển khai
┌──────────── data ─────────────┴──────┐
│  firebase/  demo/  local/  advisor/  ai/  seed/
└──────────────────────────────────────┘
        di/AppContainer.kt chọn bản triển khai lúc khởi động
```

**Quy tắc phụ thuộc:** `ui → domain ← data`. Lớp `domain` không import Android SDK hay Firebase; `ui` chỉ biết interface trong `domain/repository`, không gọi thẳng Firebase.

## 2. Các lớp

| Lớp | Gói | Vai trò |
|---|---|---|
| Domain | `domain.model` | Kiểu dữ liệu (Product, Order, CustomForm, Voucher…) và quy tắc nghiệp vụ thuần (Pricing, ShopConfig, trạng thái đơn). Kiểm thử đơn vị trực tiếp. |
| Domain | `domain.repository` | Hợp đồng truy cập dữ liệu. Mỗi interface có ít nhất hai bản: Firebase và demo. |
| Data | `data.firebase` | Bản thật: Firebase Auth, Firestore (transaction cho mã đơn), Storage, Gemini qua Firebase AI Logic, Cloud Functions dựng 3D. |
| Data | `data.demo` | Bản chạy trong bộ nhớ: app chạy được khi không có `google-services.json`, dùng để demo và kiểm thử. |
| Data | `data.local` | Trạng thái phía máy: giỏ hàng, bánh đã lưu. |
| Data | `data.advisor`, `data.ai` | Trợ lý theo luật (dự phòng khi Gemini lỗi), sinh ảnh bánh (Gemini → bản miễn phí). |
| DI | `di.AppContainer` | Tạo các repository một lần (manual DI), chọn Firebase hay demo. ViewModel lấy phụ thuộc qua `appViewModel { … }`. |
| UI | `ui.<tính năng>` | Mỗi tính năng có `XxxScreen.kt` (Composable, không giữ logic) và `XxxViewModel.kt` (trạng thái `StateFlow`/`mutableStateOf`, gọi repository trong `viewModelScope`). |

## 3. Luồng chính

- **Đặt bánh có sẵn:** Home → Detail → Cart → `OrderRepository.placeOrder` (Firestore transaction tăng `counters/orders`) → Orders.
- **Đặt bánh riêng:** Chat với trợ lý (`AdvisorRepository.customOrderAgent`, Gemini JSON) điền `CustomForm` → tạo ảnh (`generateCakeImage`) → khách bấm "Dựng 3D" (`Model3DRepository` → Cloudflare Worker → Tripo → GLB 3 mức chi tiết) → gửi yêu cầu → quản trị báo giá.
- **Trình xem 3D:** `ui.custom.Model3DViewer` (WebView + model-viewer đóng gói trong `assets/viewer`), tự chọn mức chi tiết theo FPS; mô hình mẫu trong `assets/models` + bản gốc trên Firebase Hosting; mô hình khách dựng lưu ở `cacheDir/models` (Android tự dọn).
- **Tư vấn AI:** `GeminiAdvisor` gửi thực đơn đang bán + câu hỏi, nhận JSON mã món; `AdvisorGuards` bỏ món vượt ngân sách hoặc có chất khách dị ứng; `ChatHistoryRepository` lưu vào `chats/{uid}/sessions`.

## 4. Bảo mật

- Khoá AI (Gemini, Tripo) không nằm trong APK: Gemini đi qua Firebase AI Logic + App Check; Tripo chỉ gọi từ máy chủ `cloudflare/` (khoá nằm trong Worker secret; Worker kiểm tra mã đăng nhập Firebase và giới hạn số lần dựng mỗi ngày). `firebase/functions` là phương án thay thế khi dùng gói Blaze.
- Firestore/Storage Rules (`firebase/*.rules`): khách chỉ đọc/ghi dữ liệu của mình; quản trị theo `users/{uid}.role == ADMIN`.
- Bản debug dùng mã App Check debug đặt trong `local.properties` (không đưa lên git); bản release dùng Play Integrity.

## 5. Quy ước mã

- Mỗi file một trách nhiệm chính; ViewModel tách file riêng với Screen.
- Dùng `import`, không viết tên gói đầy đủ trong thân mã (trừ khi trùng tên lớp, ví dụ `android.graphics.Color`).
- Chú thích bằng tiếng Việt, giải thích *vì sao* chứ không lặp lại *cái gì*.
- Định dạng theo `.editorconfig` (4 dấu cách, dòng ≤ 140 ký tự).

## 6. Build và kiểm thử

```powershell
.\gradlew.bat testDebugUnitTest   # kiểm thử đơn vị
.\gradlew.bat assembleDebug       # APK: app/build/outputs/apk/debug/
```
Backend: `firebase/` (deploy bằng Firebase CLI, xem `../docs/proposals/bat_3D_tra_phi.md` ở thư mục đồ án).
