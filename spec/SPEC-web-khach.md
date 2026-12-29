# Đặc tả `web-khach`: web cho khách

**Mục tiêu:** mở ra là muốn xem tiếp, và từ lúc thấy bánh tới lúc nhắn được tiệm chỉ một lần chạm.

**Trang**

| Trang | Khách làm gì |
|---|---|
| Trang chủ | Xem bánh chính xoay theo cuộn trang, bộ sưu tập, bánh mì và bánh mặn, địa chỉ tiệm |
| Thực đơn | Lọc, tìm |
| Chi tiết bánh | Xem ảnh, chạm để xoay 3D, "Liên hệ" hoặc "Thêm vào giỏ" |
| Liên hệ | Nhắn tin |
| Giỏ, Đơn của tôi, Tài khoản | Đặt, theo dõi, đăng nhập bằng Google hoặc email |
| Chính sách | Dùng chung nội dung với app |

**Học từ LayerZ:** một chiếc bánh lớn mỗi màn hình, ít chữ, cuộn trang thì bánh chuyển động, tiêu đề chữ có chân.
**Tránh lỗi của họ:** trang chủ tải 22 MB mô hình 3D dù khách chưa bấm, bánh che chữ trên điện thoại, trang mua hàng đầy banner và mẩu nổi.

**Chọn giao diện trước khi làm tiếp:** dựng 3 trang chủ chạy được trên máy, dùng hình bánh thật: **kem sáng**, **đêm Noel đỏ ấm**, **tươi sáng**. An chọn một, rồi mới làm các trang còn lại.

**Địa chỉ:** `nguyenbao-bakery.web.app`. Trang quản trị giữ nguyên ở `/quan-tri/`, trang quyền riêng tư giữ nguyên địa chỉ.

**Xong khi**
- Màn hình đầu tải không quá 1,5 MB, nội dung chính hiện trong 2,5 giây ở mạng 4G giả lập.
- Ở bề ngang 360 không tràn ngang, bánh không che chữ, nút bấm cao từ 44 điểm ảnh.
- Dùng được chỉ với bàn phím, chữ đủ tương phản theo WCAG AA, bật "giảm chuyển động" thì trang vẫn đủ nội dung.
- Mỗi bánh có địa chỉ riêng để gửi cho bạn bè.
- Tắt 3D hoặc máy không chạy được 3D thì vẫn xem và đặt được.
- Không có đánh giá, số lượt mua hay lời khen nào không có thật.

## Ý chính của giao diện (bổ sung 29/12/2026)

**Một chiếc bánh làm cho ngày của một người.** Dịp gì, chữ viết trên bánh, ngày giờ nhận phải nhìn thấy trong thiết kế.

- **Tờ phiếu đặt bánh** xuyên suốt chi tiết, liên hệ, phiếu chốt, đơn. Càng đi càng được điền thêm. Chỉ hiện ô có dữ liệu thật.
- **Dịp** là cách duyệt chính, đứng trước loại bánh.
- Chữ kiểu viết trên bánh chỉ dùng cho đúng nội dung chữ trên bánh.
- Ảnh `mau-banh/` là phần chính của bộ sưu tập. Bánh 3D chỉ lo phần "xoay xem được".

| | A. Kem sáng | B. Đêm Noel đỏ ấm | C. Tươi sáng |
|---|---|---|---|
| Bố cục | Một bánh lớn, chữ một bên | Bánh giữa nền đỏ, chữ trên và dưới | Lưới ảnh bánh tiệm đã làm, chia theo dịp |
| Cách kể | Máy quay lại gần từng chi tiết | Đèn sáng dần, lộ chiếc bánh | Chọn dịp thì cả màn đổi |
| Nền | Màu kem của chính bánh đang xem | `#5A1220` | `#FFFFFF` |
| Chữ / nhấn | `#2B1A14` / `#8C2B42` | `#FFF4E6` / `#F2C46D` | `#1E1B18` / cam lấy từ logo |

## Luật giao diện

- **Chữ:** Be Vietnam Pro và tối đa một phông tiêu đề đủ dấu, tự lưu. Thân từ 16px, dòng cao từ 1,6, không chữ nào dưới 12px, tối đa 7 cỡ. Thử bằng `Ưỡn Ễ Ộ Ặ thôi nôi, mừng thọ`.
- **Màu:** mọi mã màu ở một file token. Màu nhấn chỉ cho nút chính và trạng thái cần khách làm gì. Mỗi màn một nút chính. Chữ 4,5:1, nút và icon 3:1, kể cả trên ảnh.
- **Không dùng:** gradient trang trí, kính mờ, phát sáng, thẻ lồng thẻ, ba thẻ tính năng giống nhau, nhãn VIẾT HOA nhỏ trên mọi tiêu đề, emoji làm icon, mọi khối trượt lên khi cuộn, số liệu hay lời khen không có thật.
- **Khoảng cách:** 4, 8, 12, 16, 24, 32, 48, 64, 96. Vùng chạm từ 44px. Trên điện thoại nút chính nằm trong tầm ngón cái.
- **Chuyển động** chỉ để trả lời thao tác: 100 / 200 / 320 ms.
- **Câu chữ:** lời chủ tiệm niềm nở, bình thường. Dòng đầu gợi dịp, ngày giờ và cỡ để bước sau. Một thứ một tên: "Liên hệ", "Phiếu chốt", "Tiền cọc".
- **Mỗi vùng dữ liệu** có đang tải, trống, lỗi, có dữ liệu. Chat và đơn có thêm mất mạng.
