# Đặc tả: Nguyên Bảo Bakery, V2

Trạng thái: **đã duyệt 29/12/2026**, kèm bổ sung của An cùng ngày. Phần chung cho mọi phần trong [bản đồ](spec/capability-map.md). Đặc tả từng phần chỉ ghi điều riêng của phần đó.

## Mục tiêu

Khách xem bánh đẹp như thật, hỏi được tiệm ngay và chốt đơn rõ ràng, trên cả web lẫn app. Tiệm không sót khách, không nhầm giá, không nhầm cọc. Hoàn có sản phẩm và số liệu đủ để bảo vệ.

## Công nghệ

- App: Kotlin, Jetpack Compose (BOM 2024.12.01), MVVM, Firebase BoM 33.16.0, Android 8.0 trở lên.
- Web: React 19, TypeScript, Vite 8, Tailwind 4. Web khách và web quản trị dùng chung luật trong `web-shared/`.
- 3D: three.js. Dữ liệu: Firestore. AI: Gemini qua Firebase AI Logic. Máy chủ phụ: Cloudflare Worker.

## Lệnh

```bash
./gradlew.bat testDebugUnitTest                         # kiểm thử app
./gradlew.bat assembleDebug                             # APK
npm --prefix web-khach run dev | build | test           # web khách
npm --prefix web-admin run dev | build | test           # web quản trị
npm --prefix cloudflare test                            # máy chủ phụ
cd firebase && firebase emulators:exec --only firestore --project demo-nguyenbao "node tests/rules.test.mjs"
```

Bộ giả lập Firestore cần Java 25 (JBR của Android Studio). Gradle cần JDK 17.

## Cấu trúc

```
app/          app Android (domain, data, ui)
web-shared/   luật đơn, bánh, tiệm viết bằng TypeScript, hai web cùng dùng
web-khach/    web cho khách
web-admin/    web cho tiệm
bo-3d/        phim trường dựng ảnh bánh
cloudflare/   máy chủ phụ và kho hình
firebase/     luật Firestore, hosting, kiểm thử luật
spec/, tasks/ đặc tả và việc cần làm
```

## Cách viết mã

Tên hàm và biến bằng tiếng Anh, chú thích bằng tiếng Việt và nói **vì sao**. Dòng không quá 140 ký tự, file mới không quá 300 dòng.

```ts
/** Bánh kem phải trao đổi trước nên không có giá; giá thật chỉ nằm trong phiếu chốt. */
export const needsTalk = (p: Pick<Product, 'sized' | 'categoryId'>) => p.sized || p.categoryId === 'kem'
```

## Kiểm thử

- Luật (tiền, trạng thái đơn, quyền) viết ca kiểm thử trước rồi mới viết mã.
- Bản Kotlin và bản TypeScript của cùng một luật phải cho cùng kết quả trên cùng bộ dữ liệu.
- Mỗi luật Firestore có cả ca được phép và ca bị chặn.
- Mỗi màn hình được mở lên xem thật ở 360, 768 và 1366 điểm ảnh trước khi báo xong.

## Ranh giới

- **Luôn làm:** chạy kiểm thử trước khi commit, mỗi việc một commit nhỏ, giữ bản đang chạy dùng được.
- **Hỏi trước:** đưa lên mạng, đẩy GitHub, đổi luật Firestore đang chạy, nạp hay xoá dữ liệu thật, thêm thư viện lớn, mọi thứ tốn tiền.
- **Không bao giờ:** đưa khoá hay mật khẩu vào mã, bịa giá bánh, bịa đánh giá hay số liệu, sửa kiểm thử cho qua, chép hình và chữ của trang khác.

## Cách làm việc

- Mỗi lượt một việc có thứ để xem. Đưa ảnh chụp thật trước, giải thích ngắn sau.
- Bị chê thì tìm nguyên nhân chung, sửa ở token hoặc luật, soi các màn khác cùng lỗi. Bị chê hai lần cùng một chỗ thì đổi hẳn cách làm.
- Không tự thêm tính năng, thư viện, hiệu ứng ngoài đặc tả.
- Quyết định ghi ở `docs/nhat-ky-quyet-dinh.md`: ngày thật, chọn gì, thay cho gì, vì sao, ai quyết. Không ghi Hoàn đã quyết khi Hoàn chưa xem.
- Luật chính (quy trình đơn, đặt cọc, phân quyền, cấu trúc dữ liệu) đánh dấu "Hoàn cần chốt", mỗi luật một trang dễ hiểu có ví dụ chạy tay.

## Cổng kiểm trước khi báo xong một màn

Tự chạy, chưa đạt thì sửa rồi mới báo. Báo kèm số đo thật, chưa đo thì nói chưa đo.

1. Ảnh ở 360, 768, 1366: không tràn ngang, bánh không che chữ, chữ dài nhất không vỡ khung.
2. Dung lượng và thời gian hiện theo mức của `SPEC-web-khach` và `SPEC-bo-3d`, đo ở 4G giả lập, chưa có bộ nhớ đệm.
3. Chưa chạm vào bánh thì không có yêu cầu nào tới `.glb` hay gói three.js.
4. Chỉ bằng bàn phím đi được từ trang chủ tới lúc gửi tin nhắn, thấy rõ ô đang chọn.
5. Tắt WebGL, bật giảm chuyển động, ngắt mạng giữa chừng: vẫn xem được bánh và biết làm gì tiếp.
6. Không lộ giá bánh kem. Không hứa điều hệ thống chưa làm được.
7. Trả lời được: thay logo bằng tiệm khác thì chi tiết nào không còn đúng.
8. Web quản trị, app cũ và mọi kiểm thử hiện có vẫn chạy.

## Xong khi

1. Mọi tiêu chí trong từng đặc tả phần đạt, có bằng chứng đo hoặc ảnh chụp.
2. Một khách mới đi trọn vòng trên web: xem bánh, nhắn tiệm, nhận phiếu chốt, đồng ý, báo cọc. Mở app thấy đúng đơn đó.
3. Mọi bộ kiểm thử đạt.
4. Bảng đối chiếu 12 mục PI của đề cương không còn mục trống, trừ phần Hoàn phải tự làm.

## Để sau

Ghép từng tầng bánh kiểu xưởng 3D, iPhone, giao diện tối, nhiều chi nhánh.
