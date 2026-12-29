# Bản đồ các phần: Nguyên Bảo Bakery, bản làm lại (V2)

Trạng thái: **đã duyệt 29/12/2026**. Lập theo bước 0 của `spec-driven-development` (github.com/addyosmani/agent-skills).
Đặc tả chung ở `SPEC.md`, từng phần ở `spec/SPEC-<mã>.md`.

## Mục tiêu

Làm lại đồ án sao cho đẹp và chắc hơn hẳn, giữ những phần đã chạy đúng.

- **Khách** thấy bánh đẹp, xoay xem được, muốn đặt thì nói chuyện được với tiệm ngay, trên cả app và web.
- **Tiệm** không sót khách nhắn, không nhầm giá, không nhầm tiền cọc.
- **Hoàn** bảo vệ được: đủ các mục trong đề cương, có quyển báo cáo và số liệu kiểm thử thật.

## Các phần

| Mã | Lo việc gì | Cần có trước | Đang có gì | Làm gì |
|---|---|---|---|---|
| `nen-tang` | Quy trình đơn, giá, phân quyền, luật Firestore | không | Chạy thật, 217 ca thử luật | **Giữ**, dọn lại |
| `bo-3d` | Mô hình bánh, ánh sáng, ảnh dựng, trình xem | không | 12 bánh 3D, đế vuông, ánh sáng phẳng | **Làm lại phần hình**, giữ mô hình |
| `thuc-don` | Bánh, danh mục, ảnh, tìm kiếm | `nen-tang` | 32 món, 3 danh mục trên dữ liệu thật | **Giữ**, bổ sung dữ liệu |
| `lien-he` | Trợ lý trả lời trước, tiệm vào khi khách cần | `nen-tang`, `thuc-don` | Chạy thật trên app và web quản trị | **Giữ**, đưa lên web khách |
| `don-hang` | Giỏ, phiếu chốt, đặt cọc, theo dõi, đánh giá | `nen-tang`, `thuc-don` | Chạy thật | **Giữ luật, làm lại màn hình** |
| `web-khach` | Web cho khách xem và đặt | `bo-3d`, `thuc-don`, `lien-he`, `don-hang` | Chưa có | **Làm mới** |
| `app-khach` | App Android cho khách | như `web-khach` | Đủ chức năng, giao diện Noel | **Làm lại giao diện** cùng kiểu với web |
| `quan-tri` | Web và app cho chủ tiệm | `thuc-don`, `lien-he`, `don-hang` | Đủ trang, kiểu phẳng nền trắng | **Giữ**, chỉ sửa lỗi |
| `trien-khai` | Đưa lên mạng, APK, kiểm thử tự động | mọi phần trên | Đưa lên bằng tay, APK 105 MB | **Làm gọn lại** |
| `bao-cao` | Quyển báo cáo 4 chương, sơ đồ, slide | mọi phần trên | 9 sơ đồ cũ, bản nháp | **Viết mới** |

Thứ tự (An thay ngày 29/12/2026):

1. `bo-3d` cho 3 bánh `bow`, `bento`, `mango` và 3 trang chủ để chọn.
2. `nen-tang` (`web-shared`), rồi web khách theo một đường trọn vẹn: xem bánh → chi tiết → liên hệ. Chạy được mới làm giỏ và đơn.
3. `bao-cao` viết song song: phần nào xong thì viết ngay mục đó, chụp ảnh, ghi số kiểm thử và ngày chạy.
4. 3 bánh còn lại, nạp dữ liệu đủ đề cương (hỏi trước), `trien-khai`, thử trên điện thoại thật.
5. `app-khach`: trước mắt chỉ giảm APK. Đổi giao diện app để sau cùng, chỉ khi tới 10/01 các mục trên đã xong.

Trễ thì cắt từ dưới lên: giao diện app → giỏ và đơn trên web → bộ khung hình 3 bánh còn lại. Không cắt báo cáo, luật đơn, kiểm thử.

## Vì sao không đập hết

Phần khó nhất là quy trình đơn hai phía và luật chặn gian lận đã chạy thật và có kiểm thử. Viết lại từ đầu dễ sinh lỗi mà khách không thấy khác gì. Thứ cần khác là **hình ảnh, trải nghiệm và độ gọn của mã**.

## Những chỗ yếu tìm thấy khi soát

1. APK nặng 105 MB, trong đó 87 MB là mô hình 3D. Nên tải khi cần.
2. Luật đơn hàng viết hai lần, Kotlin cho app và TypeScript cho web. Thêm web khách phải dùng chung bản TypeScript, không chép lần ba.
3. Còn một nhánh dựng 3D qua Cloud Functions không dùng nữa, bên cạnh máy chủ Cloudflare đang chạy.
4. 18 file dài hơn 300 dòng, hơn 1.100 dòng mã dài quá 160 ký tự, khó đọc khi thầy hỏi mã.
5. 39 chỗ trong app dùng chữ từ 11sp trở xuống.
6. Chưa có kiểm thử chạy tự động khi đẩy mã.

## Đề cương còn thiếu

- 100 bánh, 10 danh mục, 50 đơn: có sẵn nút nạp, chưa nạp lên dữ liệu thật.
- Firebase Storage: đã viết mã, chưa bật vì cần gói trả phí. Cần hỏi thầy hoặc đổi cách lưu ảnh.
- Bản thiết kế giao diện các màn hình chính.
- Khảo sát tiệm và thử trên điện thoại thật: Hoàn phải tự làm.
- 24 tình huống thử trợ lý AI cần chạy lại, vì lần chạy cuối là trước khi bánh kem bỏ giá.

## Điều đang giả định

1. Giữ Kotlin, Compose và Firebase đúng đề cương. Web khách là phần cộng thêm.
2. Bánh kem không ghi giá, phải liên hệ. Bánh mì và bánh mặn đặt ngay được.
3. App và web khách dùng chung tài khoản, đơn và tin nhắn.
4. Web khách có kiểu giao diện mới. App giữ kiểu Noel, chỉ đổi theo web nếu kịp (mục 5 ở trên). Phần quản trị giữ nguyên kiểu phẳng nền trắng.
5. Không tốn thêm tiền: không gói trả phí, không dựng 3D mới bằng dịch vụ trả tiền.
6. Bản đang chạy vẫn dùng được trong suốt lúc làm lại. Mốc quay lui là `3dd128d`.
7. Ngừng thêm tính năng từ 10/01/2027, để dành thời gian cho báo cáo và thử trên máy thật trước hạn 21/01/2027.

## Để sau (không làm trong V2)

- Tự ghép từng tầng bánh kiểu xưởng 3D: bánh hiện là khối liền, cần dựng bộ mẫu riêng.
- Bản iPhone, giao diện tối.
- Nhiều chi nhánh.
