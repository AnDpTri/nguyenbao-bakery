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
        Line("Bạn nghĩ ra,\ntiệm làm thành bánh", "Báo giá trong 30 phút", "Gửi yêu cầu"),
        Line("Dấu ấn riêng\ncho buổi tiệc", "Nhận làm theo yêu cầu", "Đặt bánh riêng"),
    )
    val freshBanner = listOf(
        Line("Kịp chuẩn bị\ncho buổi hẹn", "Giao trong 2 giờ quanh TP", "Xem tủ bánh"),
        Line("Chọn và nhận\nngay trong ngày", "Giao trong 2 giờ quanh TP", "Đặt bánh sẵn"),
        Line("Sẵn sàng đãi\nkhách đến chơi", "Bánh có sẵn tại quầy", "Chọn bánh ngay"),
        Line("Chọn vài chạm,\ngiao tận nhà", "Giao quanh TP Thái Nguyên", "Xem tủ bánh"),
        Line("Thêm sắc màu\ncho bàn tiệc", "Bánh kem xoài nho xanh", "Xem mẫu sẵn"),
    )
    val listTitle = listOf(
        "Bánh có sẵn hôm nay",
        "Sẵn sàng giao ngay",
        "Mẻ bánh sáng nay",
        "Lựa chọn tại quầy",
    )
    val customCard = listOf(
        Line("Đặt bánh theo ý bạn", "Gửi mô tả hoặc mẫu tham khảo, tiệm báo giá trong 30 phút.", "Đặt riêng ›"),
        Line("Xem trước khi đặt", "Tạo ảnh và xoay mô hình 3D chiếc bánh ngay trong app trước khi gửi yêu cầu.", "Thử ngay ›"),
        Line("Bánh riêng để tặng người thân", "Kể ý tưởng của bạn, xem trước mẫu 3D rồi mới gửi tiệm báo giá.", "Bắt đầu ›"),
        Line("Chỉn chu cho dịp quan trọng", "Gửi ý tưởng của bạn, tiệm báo giá trong 30 phút để bạn kịp sắp xếp.", "Đặt riêng ›"),
        Line("Cần mẫu khác ngoài danh sách", "Mô tả vài dòng, tiệm tư vấn và báo giá riêng cho bạn.", "Nhắn tiệm ›"),
    )
    val advisorCard = listOf(
        Line("Gợi ý nhanh mẫu bánh phù hợp", "Nhắn dịp và số người ăn, trợ lý lọc mẫu sẵn có hôm nay.", ""),
        Line("Cần gợi ý cho buổi tiệc", "Cho biết số người và tầm giá, trợ lý gợi ý mẫu đang có.", ""),
        Line("Xem đúng bánh đang có sẵn", "Cho biết dịp và ngân sách, trợ lý chỉ ra mẫu đang có tại quầy.", ""),
        Line("Chọn cỡ bánh vừa đủ dùng", "Cho biết số người ăn, trợ lý gợi ý cỡ bánh vừa đủ.", ""),
        Line("Dễ chọn khi cần bánh gấp", "Cho biết dịp và số người, trợ lý tìm mẫu giao được trong 2 giờ.", ""),
        Line("Trợ lý chọn bánh cùng bạn", "Cho biết dịp, số người và tầm giá để nhận gợi ý ngay.", ""),
    )
    /** Câu chào của trợ lý tư vấn; {tên} thay bằng tên khách. */
    val chatGreeting = listOf(
        "Chào {tên}, em là trợ lý tư vấn của Nguyên Bảo Bakery. Bạn cho em biết dịp mua, số người ăn và tầm giá, em gợi ý mẫu có sẵn hôm nay ạ.",
        "Chào {tên}, bánh có sẵn hôm nay đều giao được trong 2 giờ quanh thành phố. Bạn mua cho dịp gì và khoảng mấy người ăn ạ?",
        "Chào {tên}, em giúp bạn chọn nhanh một chiếc bánh trong tủ hôm nay. Bạn định mua cho mấy người và tầm giá bao nhiêu ạ?",
        "Chào {tên}, bạn đang chuẩn bị cho dịp nào ạ? Cho em biết thêm số người ăn, em gợi ý mẫu có sẵn phù hợp.",
        "Chào {tên}, bạn cần bánh cho dịp gì, khoảng bao nhiêu người và tầm giá nào ạ? Em chọn giúp từ tủ bánh hôm nay.",
        "Chào {tên}, mẻ bánh hôm nay ra lò từ 5 giờ sáng. Bạn cho em biết dịp mua và số người ăn để em gợi ý ngay ạ.",
    )
    val agentGreeting = listOf(
        "Chào bạn, em ghi nhận yêu cầu đặt bánh riêng của tiệm Nguyên Bảo. Bạn cho em biết dịp dùng, số người ăn và kiểu bánh mong muốn, tiệm sẽ báo giá trong 30 phút ạ.",
        "Chào bạn, bạn có thể xem trước ảnh và mô hình 3D chiếc bánh ngay tại đây trước khi gửi. Trước hết, bánh dành cho dịp nào và bạn hình dung ra sao ạ?",
        "Chào bạn, bạn chỉ cần cho em biết dịp, số người ăn và kiểu bánh dự kiến. Em tổng hợp lại để thợ bánh báo giá trong 30 phút ạ.",
        "Chào bạn, bánh đặt riêng được làm đúng theo phiếu bạn duyệt. Bạn cho em biết số người ăn và mô tả sơ bộ để em ghi đủ thông tin ạ.",
        "Chào bạn, tiệm sẽ xem yêu cầu và báo giá trong 30 phút. Bạn cho em biết dịp dùng, cỡ bánh và kiểu dáng mong muốn ạ.",
        "Chào bạn, bạn có thể gửi ảnh tham khảo hoặc mô tả ngắn chiếc bánh cần đặt. Em ghi lại để thợ bánh báo giá trong 30 phút ạ.",
    )
    val loginLine = listOf(
        "Tiệm bánh nhà làm tại TP Thái Nguyên",
        "Mẻ đầu ra lò lúc 5 giờ sáng",
        "Giao trong 2 giờ quanh thành phố",
        "Đặt bánh riêng, xem trước mẫu 3D",
        "Bánh nhà làm, ra lò từ 5 giờ sáng",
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
    val homeWish = listOf(
        "Chúc {tên} một mùa Giáng sinh an lành",
        "Chúc {tên} một mùa lễ hội vui vẻ",
        "Chúc {tên} Giáng sinh ấm áp bên gia đình",
        "Chúc {tên} một mùa Noel thật vui",
        "Chúc {tên} những ngày cuối năm thật ấm áp",
    )
    val wish by lazy { homeWish.random() }
    // khách chưa có tên (chế độ khách) thì gọi "bạn"
    fun wishFor(name: String?) = if (name.isNullOrBlank() || name == "Khách") wish.replace("{tên} ", "bạn ") else wish.replace("{tên}", name)

    fun chatHelloFor(name: String?) = chatHello.replace("{tên}", name?.takeIf { it.isNotBlank() && it != "Khách" } ?: "bạn")
}
