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
        Line("An tâm chuẩn bị\ndịp cuối năm", "Nhận đặt đến hết 23/12", "Đặt trước"),
        Line("Quà chu đáo\ngửi người thân", "Giao trước tối 24/12", "Xem mẫu Noel"),
        Line("Cùng gia đình\nđón mùa lễ", "Bánh kem dâu tây Noel", "Xem bánh Noel"),
        Line("Thảnh thơi đón\ntối Giáng sinh", "Giao trước tối 24/12", "Đặt bánh Noel"),
        Line("Điểm nhấn cho\nbàn tiệc Noel", "Bánh dâu tây phủ kem trắng", "Xem chi tiết"),
    )
    val customBanner = listOf(
        Line("Làm đúng theo\ný tưởng của bạn", "Xem trước mô hình 3D", "Gửi ý tưởng"),
        Line("Tiệm đồng hành\ntừ ý tưởng đầu", "Báo giá trong 30 phút", "Gửi yêu cầu"),
        Line("Dấu ấn riêng\ncho buổi tiệc", "Nhận làm theo yêu cầu", "Đặt bánh riêng"),
    )
    val freshBanner = listOf(
        Line("Kịp chuẩn bị\ncho buổi hẹn", "Giao trong 2 giờ quanh TP", "Xem tủ bánh"),
        Line("Chọn và nhận\nngay trong ngày", "Giao trong 2 giờ quanh TP", "Đặt bánh sẵn"),
        Line("Sẵn sàng đãi\nkhách đến chơi", "Bánh có sẵn tại quầy", "Chọn bánh ngay"),
        Line("Chọn nhanh gọn\ngiao tận nơi", "Giao quanh TP Thái Nguyên", "Xem tủ bánh"),
        Line("Nổi bật hơn\ntrên bàn tiệc", "Bánh kem red velvet có sẵn", "Xem mẫu sẵn"),
    )
    val listTitle = listOf(
        "Bánh có sẵn hôm nay",
        "Sẵn sàng giao ngay",
        "Mẻ bánh sáng nay",
        "Lựa chọn tại quầy",
    )
    val customCard = listOf(
        Line("Đặt bánh theo ý bạn", "Gửi mô tả hoặc mẫu tham khảo, tiệm báo giá trong 30 phút.", "Đặt riêng ›"),
        Line("Xem trước khi tiệm làm", "Tiệm dựng ảnh và mô hình 3D để bạn duyệt trước khi bắt tay làm.", "Gửi ý tưởng ›"),
        Line("Bánh riêng cho người bạn tặng", "Chia sẻ kiểu bạn mong muốn, tiệm gửi mẫu 3D để bạn xem trước.", "Đặt theo mẫu ›"),
        Line("Chỉn chu cho dịp quan trọng", "Gửi ý tưởng bạn thích, tiệm báo giá trong 30 phút để bạn chủ động.", "Đặt riêng ›"),
        Line("Cần mẫu khác ngoài danh sách", "Gửi vài dòng mô tả, tiệm sẽ tư vấn và dựng mẫu 3D cho bạn.", "Nhắn tiệm ›"),
    )
    val advisorCard = listOf(
        Line("Gợi ý nhanh mẫu bánh phù hợp", "Nhắn dịp và số người ăn, trợ lý lọc mẫu sẵn có hôm nay.", ""),
        Line("Cần gợi ý cho buổi tiệc", "Chia sẻ số người và tầm giá, trợ lý chọn mẫu sẵn hợp ý.", ""),
        Line("Xem đúng bánh đang có sẵn", "Nêu dịp mua và ngân sách để xem ngay các mẫu tại quầy.", ""),
        Line("Chọn cỡ bánh vừa đủ dùng", "Nhắn số người ăn cùng, trợ lý gợi ý mẫu sẵn phù hợp.", ""),
        Line("Dễ chọn khi cần bánh gấp", "Nêu dịp và số người ăn để lọc mẫu sẵn giao trong 2 giờ.", ""),
        Line("Trợ lý chọn bánh cùng bạn", "Cho biết dịp, số người và tầm giá để nhận gợi ý ngay.", ""),
    )
    /** Câu chào của trợ lý tư vấn; {tên} thay bằng tên khách. */
    val chatGreeting = listOf(
        "Chào {tên}, em là trợ lý tư vấn của Nguyên Bảo Bakery. Bạn cho em biết dịp mua, số người ăn và tầm giá để em lọc mẫu có sẵn hôm nay ạ.",
        "Chào {tên}, các mẫu sẵn hôm nay đều giao được trong 2 giờ quanh thành phố. Bạn chia sẻ dịp dùng và số người ăn để em gợi ý mẫu phù hợp ạ.",
        "Chào {tên}, em hỗ trợ bạn chọn nhanh chiếc bánh phù hợp trong tủ hôm nay. Bạn dự định mua cho mấy người ăn và trong tầm giá nào ạ?",
        "Chào {tên}, em rất vui được hỗ trợ bạn chuẩn bị cho buổi gặp sắp tới. Bạn mua bánh cho dịp gì và khoảng mấy người dùng để em lọc mẫu sẵn ạ?",
        "Chào {tên}, em sẵn sàng hỗ trợ bạn tìm mẫu bánh phù hợp nhất hôm nay. Bạn cần bánh cho dịp gì, bao nhiêu người và tầm giá nào ạ?",
        "Chào {tên}, mẻ bánh hôm nay đã sẵn sàng từ 5 giờ sáng để giao tận nơi. Bạn cho em biết dịp mua và số người ăn để em gợi ý ngay ạ.",
    )
    val agentGreeting = listOf(
        "Chào bạn, em hỗ trợ ghi nhận yêu cầu đặt bánh riêng cho tiệm Nguyên Bảo. Bạn chia sẻ dịp dùng, số người ăn và kiểu bánh mong muốn để tiệm báo giá trong 30 phút ạ.",
        "Chào bạn, với đơn đặt riêng, tiệm luôn gửi ảnh và mô hình 3D để bạn duyệt trước khi làm. Bạn cho em biết dịp tặng và ý tưởng chiếc bánh bạn mong muốn ạ.",
        "Chào bạn, bạn chỉ cần chia sẻ dịp mua, số người ăn và kiểu bánh dự kiến. Em sẽ tổng hợp rõ ràng để thợ xem và phản hồi báo giá trong 30 phút ạ.",
        "Chào bạn, tiệm sẽ gửi bản xem trước ảnh và mô hình 3D trước khi bắt đầu làm bánh. Bạn chia sẻ số người ăn và mô tả sơ bộ để em ghi nhận đầy đủ ạ.",
        "Chào bạn, yêu cầu đặt riêng của bạn sẽ được tiệm xem và báo giá trong 30 phút. Bạn gửi giúp em dịp dùng, cỡ bánh và vài nét về kiểu dáng bạn chọn ạ.",
        "Chào bạn, bạn có thể gửi ảnh tham khảo hoặc mô tả ngắn về chiếc bánh cần đặt. Em sẽ ghi nhận gửi thợ báo giá trong 30 phút để bạn chủ động kế hoạch ạ.",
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
    fun wishFor(name: String?) = if (name.isNullOrBlank()) wish.replace("{tên} ", "bạn ") else wish.replace("{tên}", name)

    fun chatHelloFor(name: String?) = chatHello.replace("{tên}", name ?: "bạn")
}
