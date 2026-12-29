package vn.nguyenbao.bakery.domain.model

/** Một mục chính sách: tiêu đề và các đoạn, mỗi đoạn có tên và nội dung. */
data class Policy(val key: String, val title: String, val summary: String, val sections: List<Pair<String, String>>)

/**
 * Chính sách của tiệm, đọc được ngay trong app kể cả khi chưa đăng nhập.
 * Nội dung phải khớp với cách app chạy thật ([OrderFlow], [Pricing], cài đặt tiệm). Đổi quy tắc thì đổi cả ở đây và tăng [VERSION].
 */
object Policies {
    const val VERSION = "29/12/2026"

    fun all(s: ShopSettings = Shop.settings): List<Policy> {
        val rate = (ShopConfig.DEPOSIT_RATE * 100).toInt()
        val contact = listOf("điện thoại ${s.phone}", s.email.takeIf { it.isNotBlank() }?.let { "email $it" }).filterNotNull().joinToString(", ")
        return listOf(
            Policy("terms", "Điều khoản đặt bánh", "Khi nào đơn có hiệu lực, trách nhiệm mỗi bên", listOf(
                "Khi nào đơn có hiệu lực" to "Bánh mì, pizza, burger: đơn có hiệu lực khi tiệm bấm nhận đơn. Bánh kem và bánh đặt riêng: hai bên trao đổi trước, tiệm gửi phiếu chốt, bạn đồng ý rồi đặt cọc; tiệm giữ lịch làm bánh từ lúc nhận được tiền cọc.",
                "Giá" to "Bánh mì, pizza, burger: giá, phí giao và khoản giảm hiện đủ trước khi bạn gửi đơn, gửi rồi tiệm không tự đổi được. Bánh kem và bánh đặt riêng: không niêm yết giá, tiệm báo giá sau khi trao đổi; giá phải trả là giá trong phiếu chốt bạn đã đồng ý. Muốn đổi phiếu đã chốt thì hai bên cùng phải đồng ý.",
                "Tiệm có trách nhiệm" to "Làm đúng món, cỡ, chữ trên bánh và giờ hẹn đã chốt. Báo sớm khi không làm được. Hoàn tiền khi lỗi thuộc về tiệm.",
                "Bạn có trách nhiệm" to "Ghi đúng tên, số điện thoại, địa chỉ, giờ nhận. Báo tiệm trước nếu có dị ứng thực phẩm. Nhận bánh và trả đủ tiền đúng hẹn.",
                "Ghi chép" to "Nội dung trao đổi, phiếu chốt, lần đồng ý, khoản tiền và lời nhắn đều lưu trong đơn kèm người làm và thời gian. Hai bên cùng xem được, không bên nào sửa hay xoá được trong ứng dụng.",
            )),
            Policy("payment", "Thanh toán và đặt cọc", "Cách trả tiền, đặt cọc $rate%, khi nào tính là đã trả", listOf(
                "Cách trả" to "Tiền mặt khi nhận bánh, hoặc chuyển khoản vào tài khoản hiện trong đơn. Tiệm không yêu cầu mã OTP, mật khẩu hay thông tin thẻ của bạn.",
                "Đặt cọc" to "Bánh kem và bánh đặt riêng cần cọc $rate% tổng tiền sau khi bạn đồng ý phiếu chốt. Món khác thì bạn tự chọn đặt cọc hoặc trả khi nhận. Tiền cọc được trừ vào tổng tiền.",
                "Khi nào tính là đã trả" to "Sau khi chuyển, bạn nhập mã giao dịch để báo tiệm. Tiệm đối chiếu sao kê rồi mới ghi đã nhận. Chưa thấy tiền về, tiệm sẽ nhắn lý do ngay trong đơn.",
                "Chuyển thừa" to "Phần thừa được ghi thành khoản tiệm phải hoàn cho bạn.",
            )),
            Policy("refund", "Hủy đơn và hoàn tiền", "Hủy miễn phí khi tiệm chưa bắt đầu làm", listOf(
                "Trước khi tiệm bắt đầu làm" to "Bạn tự hủy trong đơn, được hoàn đủ số tiền đã trả.",
                "Khi tiệm đang làm" to "Bạn gửi yêu cầu hủy. Tiệm có thể giữ một phần tiền tương ứng nguyên liệu và công đã làm, và phải ghi rõ số tiền hoàn cùng lý do trong đơn.",
                "Khi tiệm hủy" to "Tiệm ghi lý do và hoàn đủ số tiền bạn đã trả, trừ khi hủy theo yêu cầu của bạn như mục trên.",
                "Cách hoàn" to "Hoàn bằng chuyển khoản hoặc tiền mặt. Đơn hiện số tiền, mã giao dịch và nút để bạn xác nhận đã nhận.",
            )),
            Policy("delivery", "Giao và nhận bánh", "Khu vực, phí giao, khi giao không thành công", listOf(
                "Khu vực và phí" to "Giao trong TP Thái Nguyên, phí ${s.shippingFee.vnd()}, miễn phí cho đơn từ ${s.freeShipFrom.vnd()}. Bánh kem và bánh đặt riêng theo phí giao ghi trong phiếu chốt.",
                "Nhận tại tiệm" to "${s.address}. Giờ mở cửa ${s.openHours}.",
                "Khi nhận" to "Mở hộp kiểm tra bánh trước mặt người giao. Bánh sai hoặc hỏng thì chụp ảnh và báo ngay.",
                "Giao không thành công" to "Nếu không liên lạc được với bạn, tiệm mang bánh về và nhắn trong đơn để hẹn lại. Bánh kem để lâu sẽ giảm chất lượng.",
            )),
            Policy("complaint", "Khiếu nại", "Báo trong ${OrderFlow.ISSUE_HOURS} giờ, tiệm trả lời trong đơn", listOf(
                "Cách gửi" to "Mở đơn đã nhận và chọn “Bánh có vấn đề” trong ${OrderFlow.ISSUE_HOURS} giờ. Quá thời gian này bạn liên hệ $contact.",
                "Tiệm xử lý" to "Tiệm trả lời ngay trong đơn: làm lại, hoàn một phần hoặc hoàn toàn bộ, tùy lỗi. Khoản hoàn được ghi thành số tiền tiệm phải trả.",
                "Nếu chưa thống nhất" to "Bạn có thể liên hệ cơ quan bảo vệ quyền lợi người tiêu dùng tại địa phương. Ghi chép trong đơn dùng làm căn cứ cho cả hai bên.",
            )),
            Policy("privacy", "Quyền riêng tư", "Tiệm lưu gì, dùng làm gì, bạn xem và xoá ra sao", listOf(
                "Thông tin tiệm lưu" to "Họ tên, email, số điện thoại, sổ địa chỉ, đơn hàng và lời nhắn trong đơn, ưu đãi, đánh giá, cuộc hỏi trợ lý tự động, tin nhắn với người của tiệm, ảnh mẫu bạn gửi.",
                "Dùng để" to "Nhận, làm, giao bánh, đối chiếu tiền và giải quyết khiếu nại. Tiệm không bán thông tin của bạn cho bên quảng cáo. Tiệm chỉ nhắn nhắc dịp đặt bánh khi bạn bật mục này trong Tài khoản, tắt lúc nào cũng được.",
                "Ai xem được" to "Chủ tiệm và nhân viên xem đơn, tên, số điện thoại, địa chỉ để phục vụ đơn. Tin bạn nhắn người của tiệm thì chủ tiệm và nhân viên đọc được. Cuộc hỏi trợ lý tự động chỉ mở được bằng tài khoản của bạn. Khi bạn yêu cầu gặp người của tiệm, đoạn vừa hỏi được gửi kèm để tiệm nắm chuyện. Đánh giá hiện công khai cùng tên gọi ngắn.",
                "Dịch vụ bên ngoài" to "Dữ liệu lưu trên Google Firebase. Câu hỏi gửi trợ lý tự động được xử lý bởi Google Gemini. Khi người của tiệm bấm “Soạn giúp”, nội dung trao đổi của đơn hoặc cuộc liên hệ cũng được gửi Gemini để viết nháp. Ảnh bánh chỉ gửi tới dịch vụ dựng 3D khi bạn bấm dựng.",
                "Quyền của bạn" to "Trong mục Tài khoản bạn xem và lấy bản sao dữ liệu, sửa thông tin, xoá tài khoản. Khi xoá, hồ sơ, địa chỉ, ưu đãi và lịch sử tư vấn mất hẳn. Đơn hàng được giữ lại làm sổ sách bán hàng.",
                "Liên hệ" to "Hỏi về dữ liệu cá nhân qua $contact.",
            )),
        )
    }

    fun byKey(key: String) = all().firstOrNull { it.key == key }
}
