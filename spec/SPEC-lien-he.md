# Đặc tả `lien-he`: nhắn tin với tiệm

**Mục tiêu:** khách hỏi là có người đáp, tiệm chỉ bị gọi khi thật sự cần.

**Giữ nguyên cách đang chạy:** một khung chat duy nhất, không tab. Trợ lý đáp trước. Khách bấm "Gặp người của tiệm" hoặc nói muốn gặp thì tiệm mới được báo, và trợ lý im. Bấm "Liên hệ" từ một chiếc bánh thì vào thẳng tiệm, kèm ảnh bánh, không bắt điền gì.

**Sẽ có trên web khách**
- Cùng cuộc nói chuyện với app: nhắn ở web, mở app thấy, và ngược lại.
- Chưa đăng nhập vẫn nhắn được sau khi cho biết tên và số điện thoại.
- Trợ lý AI trên web cần một mã reCAPTCHA Enterprise do chủ dự án Firebase tạo, vì Google bắt buộc App Check. Chưa có mã thì khách nhắn thẳng tới tiệm, và trang không nói là có trợ lý.

**Xong khi**
- Khách nhắn từ web, trang quản trị thấy kèm ảnh bánh. Tiệm đáp, web hiện không cần tải lại.
- Trợ lý không nói giá bánh kem, không hứa thay tiệm. Chạy lại 24 tình huống thử và ghi kết quả thật.
