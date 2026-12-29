# Đặc tả `bo-3d`: bánh đẹp như chụp

**Mục tiêu:** khách nhìn là thèm, và biết đó là bánh của tiệm.

**Số đo ngày 29/12/2026** (máy tính có card RTX 3050, khung 1000×700)

| Cách | Kết quả |
|---|---|
| Ảnh dựng sẵn, cộng 48 lần chiếu sáng | đẹp nhất, 23 đến 34 KB một khung hình |
| 3D trực tiếp, bản gốc 7,9 MB | 29 hình/giây |
| 3D trực tiếp, bản nhẹ 2,3 MB | 47 hình/giây, nhìn gần như bản gốc |

Kết luận: cảnh chính dùng **ảnh dựng sẵn chạy theo cuộn trang**, khách chạm vào mới tải **3D trực tiếp**. Trang More Nutrition (giải trang của ngày trên Awwwards) cũng vẽ khung hình dựng sẵn lên canvas theo cuộn trang.

**Sẽ có**
- Phim trường `bo-3d/`: bệ tròn, ánh sáng mềm, bỏ đế vuông khi đế không có chữ, 3 phông màu. Chạy một lệnh ra đủ hình cho một bánh.
- Mỗi bánh trong 6 bánh được dùng: 1 ảnh đại diện, 1 ảnh nền trong suốt, 1 bộ 24 khung xoay tròn.
- Bánh chính của trang chủ: 60 khung theo đường máy quay.
- Trình xem trực tiếp: mở bản nhẹ trước, máy khoẻ thì đổi lên bản gốc. Dùng cùng ánh sáng với ảnh dựng sẵn.
- Kho hình đặt ở Cloudflare. Firebase Hosting miễn phí 10 GB mỗi tháng, vượt là **khoá luôn cả trang quản trị**, nên không để hình nặng ở đó. Cloudflare không tính lượt tải file tĩnh, mỗi file tối đa 25 MiB.

**Xong khi**
- 6 bánh có đủ hình, xem từng cái: không vỡ, không mất chi tiết, không lộ vết cắt đế.
- Bộ 60 khung của trang chủ không quá 2 MB ở máy tính, 1 MB ở điện thoại.
- Chạm vào bánh tới lúc xoay được: không quá 3 giây ở mạng 4G giả lập.
- Người xem bật "giảm chuyển động" thì thấy ảnh đứng yên.

**Ranh giới:** không dựng mô hình mới bằng dịch vụ trả tiền. Giữ nguyên bản gốc đủ chi tiết.

## Luật 3D (bổ sung 29/12/2026)

- **Ba tầng, tầng sau thay tầng trước đúng vị trí, cỡ, góc:** ảnh tĩnh → khung dựng sẵn → 3D trực tiếp khi khách **chạm**. Tầng sau lỗi thì tầng trước vẫn còn. Ánh sáng, nền, bệ của ba tầng phải khớp.
- **Màn đầu:** khung đầu tiên là thẻ `<img>` ưu tiên tải. Khung còn lại tải sau khi trang đã hiện. Đoạn cuộn theo bánh tối đa 2 màn hình, không chặn cuộn của trình duyệt.
- **Kéo:** ngang để xoay, dọc vẫn cuộn (`touch-action: pan-y`). Lăn chuột luôn cuộn trang, chỉ Ctrl + lăn hoặc chụm hai ngón mới phóng. Có nút phóng, thu, đặt lại góc. Bàn phím: mũi tên xoay, `+` `-` phóng.
- **Thả tay** thì trôi nhẹ rồi dừng tại chỗ. Bánh không tự xoay. Đứng yên thì không vẽ lại khung nào.
- three.js là gói riêng, chỉ tải khi chạm. Một canvas 3D sống tại một lúc, rời màn thì dừng, đóng thì giải phóng.
- Mất WebGL, máy yếu, tiết kiệm dữ liệu: dừng ở khung dựng sẵn, không hiện lỗi kỹ thuật. Giảm chuyển động: ảnh đứng yên, vẫn xoay khi khách chủ động kéo.
- Không đổi hình dáng bánh, không thêm chi tiết bánh thật không có.

## Bánh được dùng

- Dùng: `bow`, `mango`, `bento`, `twenty`, `couple`, `money`. `money` có nhãn rượu nên không lên trang chủ. Tất cả ghi "mẫu tham khảo" cho tới khi An xác nhận.
- Không dùng trên web khách: `fruit`, `grandpa`, `balloon`, `baby`, `funny`, `car`, vì ảnh nguồn mang tên hoặc logo tiệm khác. Không xoá hay che tên để dùng tiếp.
- Bảng nguồn: `docs/nguon-anh-banh-3d.md`.
