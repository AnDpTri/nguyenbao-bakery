package vn.nguyenbao.bakery.ui.common

/**
 * Kho câu chữ của app (giọng chuyên nghiệp, niềm nở; viết cùng Gemini, xem docs/reviews/DE_XUAT_COPY4.md ở thư mục đồ án).
 * Mỗi lần mở app chọn ngẫu nhiên một câu cho mỗi chỗ rồi GIỮ NGUYÊN trong suốt lần dùng đó,
 * để chữ không nhảy giữa chừng khi khách đang đọc. Muốn bỏ câu nào thì xoá khỏi danh sách.
 */
object CopyPool {
    /** Một câu có tiêu đề, dòng phụ và chữ trên nút. Tiêu đề banner xuống dòng bằng \n. */
    data class Line(val title: String, val info: String, val cta: String)

    val noelBanner = listOf(
        Line("Sẵn sàng cho\ntối Giáng sinh", "Giao trước tối 24/12", "Đặt bánh Noel"),
        Line("Chuẩn bị sớm\ncho đêm Noel", "Nhận đặt đến hết 23/12", "Đặt trước"),
        Line("Quà Noel\ngửi người thân", "Giao trước tối 24/12", "Xem mẫu Noel"),
        Line("Cùng gia đình\nđón mùa lễ", "Bánh kem nơ hồng", "Xem bánh Noel"),
        Line("Giáng sinh này\ntiệm lo phần bánh", "Giao trước tối 24/12", "Đặt bánh Noel"),
        Line("Điểm nhấn cho\nbàn tiệc Noel", "Bánh kem trắng điểm nơ hồng", "Xem chi tiết"),
    )
    val customBanner = listOf(
        Line("Làm đúng theo\ný tưởng của bạn", "Xem trước mô hình 3D", "Gửi ý tưởng"),
        Line("Bạn nghĩ ra,\ntiệm làm thành bánh", "Trao đổi trước, chốt bằng phiếu", "Gửi yêu cầu"),
        Line("Dấu ấn riêng\ncho buổi tiệc", "Nhận làm theo yêu cầu", "Đặt bánh riêng"),
    )
    val freshBanner = listOf(
        Line("Kịp chuẩn bị\ncho buổi hẹn", "Nhận sớm nhất sau 2 giờ", "Xem tủ bánh"),
        Line("Bánh mì, pizza\nngay trong ngày", "Nhận sớm nhất sau 2 giờ", "Đặt bánh sẵn"),
        Line("Sẵn sàng đãi\nkhách đến chơi", "Bánh có sẵn tại quầy", "Chọn bánh ngay"),
        Line("Chọn vài chạm,\ngiao tận nhà", "Giao quanh TP Thái Nguyên", "Xem tủ bánh"),
    )
    val listTitle = listOf(
        "Bánh của tiệm",
    )
    val customCard = listOf(
        Line("Đặt bánh theo ý bạn", "Gửi mô tả hoặc mẫu tham khảo, người của tiệm trao đổi với bạn trong giờ mở cửa.", "Đặt riêng ›"),
        Line("Xem trước khi đặt", "Tạo ảnh và xoay mô hình 3D chiếc bánh ngay trong app trước khi gửi yêu cầu.", "Thử ngay ›"),
        Line("Bánh riêng để tặng người thân", "Kể ý tưởng của bạn, xem trước mẫu 3D rồi mới gửi tiệm.", "Bắt đầu ›"),
        Line("Chỉn chu cho dịp quan trọng", "Gửi ý tưởng của bạn, tiệm trao đổi và gửi phiếu ghi từng khoản.", "Đặt riêng ›"),
        Line("Cần mẫu khác ngoài danh sách", "Mô tả vài dòng, tiệm tư vấn rồi mới chốt.", "Nhắn tiệm ›"),
    )
    val advisorCard = listOf(
        Line("Gợi ý nhanh mẫu bánh phù hợp", "Nhắn dịp và số người ăn, trợ lý lọc mẫu hợp trong thực đơn.", ""),
        Line("Cần gợi ý cho buổi tiệc", "Cho biết dịp và số người, trợ lý gợi ý mẫu tiệm đang nhận làm.", ""),
        Line("Chưa biết chọn bánh nào", "Kể vài lời về buổi tiệc, trợ lý chọn giúp vài mẫu để bạn xem.", ""),
        Line("Chọn cỡ bánh vừa đủ dùng", "Cho biết số người ăn, trợ lý gợi ý cỡ bánh vừa đủ.", ""),
        Line("Dễ chọn khi cần bánh gấp", "Cho biết dịp và số người, trợ lý tìm mẫu nhận được sớm nhất.", ""),
        Line("Trợ lý chọn bánh cùng bạn", "Cho biết dịp và số người để nhận gợi ý ngay.", ""),
    )
    /** Câu chào của trợ lý tư vấn; {tên} thay bằng tên khách. */
    val chatGreeting = listOf(
        "Chào {tên}, em là trợ lý tư vấn của Nguyên Bảo Bakery. Bạn cho em biết dịp mua và số người ăn, em gợi ý mẫu trong thực đơn ạ.",
        "Chào {tên}, bánh mì và bánh mặn nhận sớm nhất sau 2 giờ đặt, bánh kem thì tiệm trao đổi với bạn trước. Bạn mua cho dịp gì và khoảng mấy người ăn ạ?",
        "Chào {tên}, em giúp bạn chọn nhanh một chiếc bánh. Bạn định mua cho mấy người và dịp gì ạ?",
        "Chào {tên}, bạn đang chuẩn bị cho dịp nào ạ? Cho em biết thêm số người ăn, em gợi ý mẫu phù hợp.",
        "Chào {tên}, bạn cần bánh cho dịp gì, khoảng bao nhiêu người ạ? Em chọn giúp từ thực đơn của tiệm.",
        "Chào {tên}, em đang có thực đơn của tiệm đây ạ. Bạn cho em biết dịp mua và số người ăn để em gợi ý ngay ạ.",
    )
    val agentGreeting = listOf(
        "Chào bạn, em ghi nhận yêu cầu đặt bánh riêng của tiệm Nguyên Bảo. Bạn cho em biết dịp dùng, số người ăn và kiểu bánh mong muốn, người của tiệm sẽ trao đổi thêm trong giờ mở cửa ạ.",
        "Chào bạn, bạn có thể xem trước ảnh và mô hình 3D chiếc bánh ngay tại đây trước khi gửi. Trước hết, bánh dành cho dịp nào và bạn hình dung ra sao ạ?",
        "Chào bạn, bạn chỉ cần cho em biết dịp, số người ăn và kiểu bánh dự kiến. Em tổng hợp lại để người của tiệm trao đổi với bạn trong giờ mở cửa ạ.",
        "Chào bạn, bánh đặt riêng được làm đúng theo phiếu bạn duyệt. Bạn cho em biết số người ăn và mô tả sơ bộ để em ghi đủ thông tin ạ.",
        "Chào bạn, tiệm sẽ xem yêu cầu và trao đổi với bạn trong giờ mở cửa. Bạn cho em biết dịp dùng, cỡ bánh và kiểu dáng mong muốn ạ.",
        "Chào bạn, bạn có thể gửi ảnh tham khảo hoặc mô tả ngắn chiếc bánh cần đặt. Em ghi lại để người của tiệm trao đổi với bạn trong giờ mở cửa ạ.",
    )
    val loginLine = listOf(
        "Tiệm bánh nhà làm tại TP Thái Nguyên",
        "Giao tận nơi trong TP Thái Nguyên",
        "Đặt bánh riêng, xem trước mẫu 3D",
        "Phiếu chốt ghi rõ từng khoản trước khi bạn trả tiền",
    )

    // Chọn một lần cho mỗi lần mở app (đối tượng được tạo lại khi tiến trình app khởi động lại)
    val noel by lazy { noelBanner.random() }
    val custom by lazy { customBanner.random() }
    val fresh by lazy { freshBanner.random() }
    val title by lazy { listTitle.random() }
    val customPromo by lazy { customCard.random() }
    val advisorPromo by lazy { advisorCard.random() }
    val chatHello by lazy { chatGreeting.random() }
    val agentHello by lazy { agentGreeting.random() }
    val login by lazy { loginLine.random() }

    /** Lời chúc ngắn đầu trang chủ, gọi tên khách, theo mùa (kiểu lời chào của Gemini). */
    val homeWish = when (vn.nguyenbao.bakery.ui.season.Season.of()) {
        vn.nguyenbao.bakery.ui.season.Season.CHRISTMAS -> listOf("Chúc {tên} một mùa Giáng sinh an lành", "Chúc {tên} Giáng sinh ấm áp bên gia đình", "Chúc {tên} một mùa Noel thật vui")
        vn.nguyenbao.bakery.ui.season.Season.NEW_YEAR -> listOf("Chúc {tên} cuối năm thật ấm áp", "Chúc {tên} năm mới nhiều niềm vui")
        vn.nguyenbao.bakery.ui.season.Season.TET -> listOf("Chúc {tên} đón Tết đủ đầy", "Chúc {tên} năm mới bình an")
        else -> listOf("Chào {tên}, hôm nay mình ăn bánh gì?", "Chúc {tên} một ngày thật ngọt")
    }
    val wish by lazy { homeWish.random() }
    // khách chưa có tên (chế độ khách) thì gọi "bạn"
    fun wishFor(name: String?) = if (name.isNullOrBlank() || name == "Khách") wish.replace("{tên} ", "bạn ") else wish.replace("{tên}", name)

    fun chatHelloFor(name: String?) = chatHello.replace("{tên}", name?.takeIf { it.isNotBlank() && it != "Khách" } ?: "bạn")
}
