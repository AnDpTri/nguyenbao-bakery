# Đặc tả `thuc-don`: bánh, danh mục, tìm kiếm

**Mục tiêu:** khách tìm ra bánh hợp dịp nhanh, thực đơn đúng với bánh tiệm đang bán.

**Hiện có:** 32 món, 3 danh mục trên dữ liệu thật. Có nút nạp dữ liệu thử lên đủ 107 món, 10 danh mục, 50 đơn.

**Sẽ có**
- Lọc theo dịp (sinh nhật, thôi nôi, mừng thọ, kỷ niệm) và theo loại. Tìm được cả khi gõ không dấu.
- Mỗi bánh nối với bộ hình của `bo-3d` nếu có, không có thì dùng ảnh chụp.
- Web lưu tạm thực đơn trên máy khách 10 phút. Firestore miễn phí 50.000 lượt đọc mỗi ngày, 107 món thì đủ khoảng 460 lượt khách mới mỗi ngày.
- Dữ liệu thử đánh dấu rõ là dữ liệu thử, gỡ được bằng một nút.

**Xong khi**
- Gõ "no hong" ra bánh nơ hồng. Bánh ẩn không hiện ở đâu.
- Bánh kem luôn hiện "Liên hệ", không chỗ nào lộ giá.
- Trên dữ liệu thật có đủ 100 bánh, 10 danh mục, 50 đơn. **Nạp chỉ khi bạn đồng ý.**
