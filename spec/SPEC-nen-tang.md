# Đặc tả `nen-tang`: luật đơn, giá, phân quyền

**Mục tiêu:** một luật, dùng ở mọi nơi. Web khách làm được việc của khách mà không chép luật lần thứ ba.

**Hiện có:** `OrderFlow.kt` đủ cả hai phía. `web-admin/src/lib/flow.ts` mới có phía tiệm. Luật Firestore kiểm lại cả hai phía.

**Sẽ có**
- Chuyển `flow.ts`, `products.ts`, `shop.ts`, `types.ts` sang `web-shared/`. Web quản trị đổi đường dẫn, không đổi cách chạy.
- Bổ sung phía khách: đồng ý phiếu, xin sửa phiếu, từ chối, đồng ý hoặc từ chối đổi phiếu, báo đã chuyển khoản, hủy, xin hủy, xác nhận đã nhận, báo vấn đề, nhắn tin, xác nhận tiền hoàn.
- Bổ sung tính giá giỏ hàng: giá món, phụ kiện, phí giao, trần giảm giá.
- Bỏ nhánh Cloud Functions không còn dùng, sau khi chắc không chỗ nào gọi.

**Xong khi**
- Mọi thao tác phía khách cho kết quả giống hệt Kotlin trên cùng dữ liệu, kể cả câu báo lỗi.
- Các ca thử luật Firestore hiện có vẫn đạt đủ. Web quản trị chạy như cũ.

**Không đổi:** hình dạng dữ liệu trên Firestore. App cũ vẫn dùng được.
