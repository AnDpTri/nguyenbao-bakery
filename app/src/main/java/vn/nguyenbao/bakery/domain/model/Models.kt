package vn.nguyenbao.bakery.domain.model

/** Vai trò người dùng. Quyền thật được kiểm tra ở Firestore Security Rules. */
/** Vai trò: khách hàng, nhân viên (chỉ xử lý đơn), quản trị (toàn quyền). */
enum class Role(val label: String) { CUSTOMER("Khách hàng"), STAFF("Nhân viên"), ADMIN("Quản trị") }

/** Một địa chỉ trong sổ địa chỉ giao hàng của khách. */
data class SavedAddress(val label: String, val receiver: String, val phone: String, val address: String) {
    val oneLine get() = listOf(receiver, phone, address).filter { it.isNotBlank() }.joinToString(" · ")
}

data class UserProfile(
    val uid: String,
    val name: String,
    val email: String,
    val phone: String = "",
    val address: String = "",
    val role: Role = Role.CUSTOMER,
    /** Sổ địa chỉ giao hàng, địa chỉ đầu tiên là mặc định */
    val addresses: List<SavedAddress> = emptyList(),
    /** Đang dùng chế độ khách (chưa có tài khoản): đơn vẫn lưu, có thể lưu thành tài khoản sau */
    val isGuest: Boolean = false,
    /** Bị tiệm chặn (bom hàng nhiều lần): vẫn xem được thực đơn nhưng không đặt được đơn */
    val blocked: Boolean = false,
    val createdAt: Long = 0,
    /** Bản điều khoản khách đã đồng ý khi đăng ký, và lúc đồng ý */
    val termsVersion: String = "",
    val termsAt: Long = 0,
    /** Khách đồng ý để tiệm nhắn nhắc khi gần tới dịp đã đặt bánh năm trước */
    val remindOk: Boolean = false,
    /** Vào bằng nút dùng thử, không có hồ sơ riêng trên máy chủ */
    val isDemo: Boolean = false,
) {
    val isAdmin get() = role == Role.ADMIN
    /** Vào được phía quản trị (quản trị hoặc nhân viên) */
    val isStaff get() = role == Role.ADMIN || role == Role.STAFF
    /** Tên gọi thân mật trên trang chủ: lấy từ cuối của họ tên. */
    val shortName get() = name.trim().substringAfterLast(' ').ifBlank { name }
}

data class Category(
    val id: String,
    val label: String,
    val imageKey: String,
    val order: Int = 0,
    val description: String = "",
    /** Ẩn cả nhóm khỏi thực đơn khách, ví dụ bánh Trung thu ngoài mùa */
    val hidden: Boolean = false,
)

/** Cỡ bánh kem: giá cộng thêm so với giá cỡ nhỏ nhất. */
data class SizeOption(val label: String, val people: String, val extra: Long)

data class Addon(val id: String, val label: String, val price: Long)

data class Product(
    val id: String,
    val name: String,
    val categoryId: String,
    /** Giá cỡ nhỏ nhất (bánh kem) hoặc giá một đơn vị bán. */
    val price: Long,
    /** true: bánh kem chọn được cỡ, cốt, chữ trên bánh. */
    val sized: Boolean,
    /** Đơn vị bán với món không chọn cỡ, ví dụ "miếng", "hộp 4 cái". */
    val unit: String = "",
    val description: String = "",
    /** Tiệm tự chọn để giới thiệu (hiện "Tiệm gợi ý"), không phải số liệu bán */
    val bestSeller: Boolean = false,
    /** Ảnh có sẵn trong app (demo) */
    val imageKey: String = "",
    /** Ảnh trên Firebase Storage (bản thật) */
    val imageUrl: String = "",
    val status: ProductStatus = ProductStatus.SELLING,
    /** Thành phần chính, để khách dị ứng biết trước khi đặt */
    val ingredients: String = "",
    /** Lúc thêm vào thực đơn, dùng khi sắp xếp "Mới nhất" (món cũ chưa có thì bằng 0) */
    val createdAt: Long = 0,
    /** Mã hàng nội bộ, ví dụ BK-001 */
    val sku: String = "",
    /** Chất dễ gây dị ứng; [allergensChecked] = tiệm đã khai báo (danh sách rỗng nghĩa là không có) */
    val allergens: List<String> = emptyList(),
    val allergensChecked: Boolean = false,
    /** Cách bảo quản và hạn dùng, ví dụ "Ngăn mát 2–6°C, dùng trong 2 ngày" */
    val storage: String = "",
    /** Cần đặt trước ít nhất chừng này giờ */
    val leadHours: Int = 0,
    /** Số lượng làm được mỗi ngày, 0 = không giới hạn */
    val dailyLimit: Int = 0,
    val updatedAt: Long = 0,
) {
    /** Khách đặt được */
    val available get() = status == ProductStatus.SELLING
    /** Khách nhìn thấy trong thực đơn */
    val visible get() = status == ProductStatus.SELLING || status == ProductStatus.SOLD_OUT
}

/** Bánh kem phải trao đổi với tiệm trước khi chốt; món ăn nhanh đặt là được. Luật Firestore kiểm lại cùng điều kiện này. */
val Product.needsTalk get() = sized || categoryId == "kem"

/** Bánh kem không niêm yết giá: chỗ nào cũng hiện "Liên hệ", tiệm báo giá trong phiếu chốt sau khi trao đổi */
const val ASK_PRICE = "Liên hệ"

data class CartItem(
    val key: String,
    val productId: String,
    val sizeIndex: Int = 0,
    val flavorIndex: Int = 0,
    val addonIds: List<String> = emptyList(),
    val quantity: Int = 1,
    val cakeText: String = "",
    /** Số/chữ trên nến khi chọn phụ kiện "Nến số", ví dụ "18" */
    val candleNumber: String = "",
)

enum class OrderStatus(val label: String) {
    WAITING("Chờ tiệm xác nhận"),
    QUOTED("Chờ khách chốt"),
    AWAITING_DEPOSIT("Chờ đặt cọc"),
    CONFIRMED("Đã nhận đơn"),
    IN_PROGRESS("Đang làm"),
    READY("Đã làm xong"),
    DELIVERING("Đang giao"),
    DONE("Hoàn thành"),
    CANCELLED("Đã hủy");

    val isActive get() = this != DONE && this != CANCELLED

    /** Hai bên đã chốt đơn, tiệm có trách nhiệm làm */
    val isAgreed get() = this in setOf(AWAITING_DEPOSIT, CONFIRMED, IN_PROGRESS, READY, DELIVERING)

    /** Bước tiếp theo khi tiệm bấm chuyển; null nếu đang chờ xác nhận, báo giá, đặt cọc hoặc đơn đã kết thúc. */
    fun next(delivery: DeliveryMethod): OrderStatus? = when (this) {
        CONFIRMED -> IN_PROGRESS
        IN_PROGRESS -> READY
        READY -> if (delivery == DeliveryMethod.SHIP) DELIVERING else DONE
        DELIVERING -> DONE
        WAITING, QUOTED, AWAITING_DEPOSIT, DONE, CANCELLED -> null
    }
}

enum class DeliveryMethod(val label: String) { SHIP("Giao tận nơi"), PICKUP("Nhận tại tiệm") }

enum class PaymentMethod(val label: String) { COD("Thanh toán khi nhận"), DEPOSIT("Đặt cọc 30%") }

data class OrderLine(
    val productId: String,
    val name: String,
    val option: String,
    val quantity: Int,
    val unitPrice: Long,
    val cakeText: String = "",
    /** Cỡ và phụ kiện đã chọn: lưu kèm để luật Firestore kiểm lại đúng giá */
    val sizeIndex: Int = 0,
    val addonIds: List<String> = emptyList(),
)

/** Khách muốn tiệm liên lạc bằng cách nào. */
enum class ContactWay(val label: String, val doing: String) {
    APP("Nhắn trong app", "nhắn trong đơn này"), CALL("Gọi điện", "gọi điện cho khách"), ZALO("Zalo", "nhắn Zalo cho khách")
}

/** Điều thợ cần biết để trao đổi: dịp gì, mấy người ăn, ai dị ứng, liên lạc thế nào, khách kể gì. */
data class Brief(
    val occasion: String = "",
    val people: String = "",
    /** Chất cần tránh; để trống nghĩa là khách chưa trả lời, "Không có" nghĩa là đã trả lời không */
    val allergy: String = "",
    val contact: ContactWay = ContactWay.APP,
    val story: String = "",
)

/** Phần bánh hai bên chốt trong phiếu. */
data class CakeDeal(val cake: String, val cakeText: String = "", val avoid: String = "")

/** Đề nghị đổi phiếu đã chốt: chỉ có hiệu lực khi khách đồng ý, trước đó phiếu cũ giữ nguyên. */
data class Proposal(
    val no: Int, val deal: CakeDeal, val receiveAt: Long, val address: String,
    val items: List<QuoteItem>, val subtotal: Long, val shippingFee: Long, val total: Long, val note: String,
)

/** Thông tin riêng của đơn đặt bánh theo yêu cầu. */
data class CustomSpec(
    val size: String,
    val tiers: String,
    val base: String,
    val filling: String,
    val color: String,
    val cakeText: String,
    val budget: String,
    val referenceImageUrl: String = "",
    /** Ảnh do AI vẽ theo phiếu, chỉ để hình dung */
    val aiImageUrl: String = "",
) {
    val summary get() = "Bánh $tiers $size · $base · $color"
}

private val talkTypes = setOf(LogType.PLACED, LogType.MESSAGE, LogType.TALK_NOTE, LogType.TALK_OK, LogType.QUOTE_CHANGE)

data class Order(
    val id: String,
    val userId: String,
    val customerName: String,
    val customerPhone: String = "",
    val isCustom: Boolean = false,
    val lines: List<OrderLine> = emptyList(),
    val custom: CustomSpec? = null,
    val imageKey: String = "",
    val status: OrderStatus = OrderStatus.WAITING,
    val subtotal: Long = 0,
    val shippingFee: Long = 0,
    /** Tiền được giảm (voucher, đặt sớm Noel, combo Noel) */
    val discount: Long = 0,
    /** Tổng tiền; với đơn đặt riêng = giá tiệm báo, 0 khi chưa báo giá. */
    val total: Long = 0,
    val delivery: DeliveryMethod = DeliveryMethod.PICKUP,
    val address: String = "",
    val payment: PaymentMethod = PaymentMethod.COD,
    val receiveAt: Long = 0,
    val createdAt: Long = 0,
    val completedAt: Long = 0,
    val note: String = "",
    val quoteNote: String = "",
    /** Lý do hủy (khách chọn khi hủy, hoặc tiệm ghi khi từ chối) */
    val cancelReason: String = "",
    /** Ai hủy: "customer" hoặc "shop" */
    val cancelledBy: String = "",
    /** Báo giá từng khoản của đơn đặt riêng, hạn trả lời và số lần đã báo */
    val quoteItems: List<QuoteItem> = emptyList(),
    val quoteUntil: Long = 0,
    val quoteNo: Int = 0,
    /** Phần khách kể khi hỏi đặt; có [brief] nghĩa là đơn phải trao đổi rồi chốt bằng phiếu */
    val brief: Brief? = null,
    /** Bánh ghi trong phiếu chốt */
    val deal: CakeDeal? = null,
    /** Trao đổi tới đâu: 0 chưa, 1 tiệm đã nói, 2 khách đã đáp lại. Chỉ tính người thật, không tính trợ lý AI */
    val talk: Int = 0,
    val proposal: Proposal? = null,
    /** Tiền tiệm đã xác nhận nhận được, tiền phải hoàn và đã hoàn (đồng) */
    val received: Long = 0,
    val refundDue: Long = 0,
    val refunded: Long = 0,
    /** Sổ ghi của đơn: chỉ thêm, không sửa */
    val log: List<LogEntry> = emptyList(),
) {
    val deposit get() = Pricing.deposit(total)
    /** Bánh kem và bánh đặt riêng: trao đổi, gửi phiếu chốt, khách đồng ý, cọc rồi mới làm */
    val needsQuote get() = isCustom || brief != null
    /** Đơn cần phiếu chốt luôn cần cọc; món ăn nhanh cần cọc khi khách chọn */
    val needsDeposit get() = needsQuote || payment == PaymentMethod.DEPOSIT
    val depositMissing get() = if (needsDeposit) (deposit - received).coerceAtLeast(0) else 0
    /** Còn phải thu của khách */
    val due get() = if (status == OrderStatus.CANCELLED) 0 else (total - received).coerceAtLeast(0)
    val paid get() = total > 0 && received >= total
    /** Còn phải hoàn cho khách */
    val refundLeft get() = (refundDue - refunded).coerceAtLeast(0)

    /** Dòng gần nhất thuộc [open] mà chưa có dòng nào thuộc [close] sau nó */
    private fun pending(open: LogType, vararg close: LogType): LogEntry? =
        log.lastOrNull { it.type == open || it.type in close }?.takeIf { it.type == open }

    /** Giá thực đơn của các món đã chọn; bánh kem không niêm yết giá nên tính là 0 */
    val linesTotal get() = lines.sumOf { it.unitPrice * it.quantity }
    /** Giá trị đơn để thống kê: giá đã chốt, chưa chốt thì chỉ biết phần món có niêm yết giá */
    val worth get() = if (total > 0) total else linesTotal
    /** Doanh số của một dòng món theo giá thật đã chốt (phiếu chốt có thể khác giá thực đơn) */
    fun lineSales(l: OrderLine): Long {
        val listed = l.unitPrice * l.quantity
        if (!needsQuote || subtotal == 0L) return listed
        // Món không niêm yết giá chia nhau phần còn lại của phiếu chốt theo số lượng
        val open = lines.filter { it.unitPrice == 0L }.sumOf { it.quantity }
        return if (open == 0) listed * subtotal / linesTotal.coerceAtLeast(1) else if (l.unitPrice > 0) listed else (subtotal - linesTotal).coerceAtLeast(0) * l.quantity / open
    }

    /** Tiệm vừa ghi lại nội dung cuộc gọi, chờ khách xác nhận đúng chưa */
    val openTalkNote get() = pending(LogType.TALK_NOTE, LogType.TALK_OK, LogType.MESSAGE, LogType.QUOTE_SENT)
    /** Đang trao đổi thì tới lượt bên nào nói: bên không phải người nói sau cùng */
    val talkTurn: Side get() = log.lastOrNull { it.type in talkTypes }?.side?.let { if (it == Side.SHOP) Side.CUSTOMER else Side.SHOP } ?: Side.SHOP
    /** Bánh cần trao đổi, tới lượt tiệm nói */
    val shopTalks get() = needsQuote && status == OrderStatus.WAITING && talkTurn == Side.SHOP
    /** Bánh cần trao đổi, tiệm đã nói và đang chờ khách */
    val customerTalks get() = needsQuote && status == OrderStatus.WAITING && talkTurn == Side.CUSTOMER
    /** Giờ đổi phiếu được: đã chốt mà bánh chưa giao đi */
    val canPropose get() = needsQuote && refunded == 0L && status in setOf(OrderStatus.AWAITING_DEPOSIT, OrderStatus.CONFIRMED, OrderStatus.IN_PROGRESS, OrderStatus.READY)

    val openTransfer get() = pending(LogType.TRANSFER_REPORTED, LogType.MONEY_IN, LogType.TRANSFER_NOT_FOUND)
    val openIssue get() = pending(LogType.ISSUE, LogType.ISSUE_RESOLVED)
    /** Yêu cầu hủy chỉ đóng khi tiệm nhắn trả lời hoặc hủy đơn; ghi tiền hay việc khác không tính là trả lời */
    val openCancelRequest get() = if (!status.isActive) null else log.indexOfLast { it.type == LogType.CANCEL_REQUEST }.takeIf { it >= 0 }
        ?.let { i -> log[i].takeIf { log.drop(i + 1).none { e -> e.side == Side.SHOP && e.type == LogType.MESSAGE } } }
    val refundUnseen get() = refunded > 0 && pending(LogType.REFUND_OUT, LogType.REFUND_SEEN) != null
    /** Lời nhắn cuối cùng của khách mà tiệm chưa có động thái nào sau đó */
    val unanswered get() = log.lastOrNull()?.takeIf { it.type == LogType.MESSAGE && it.side == Side.CUSTOMER }
    /** Khách tự hủy được, hoàn đủ tiền: khi tiệm chưa bắt đầu làm */
    val freeCancel get() = status in setOf(OrderStatus.WAITING, OrderStatus.QUOTED, OrderStatus.AWAITING_DEPOSIT, OrderStatus.CONFIRMED)
    fun canReportIssue(now: Long) = status == OrderStatus.DONE && now - completedAt <= OrderFlow.ISSUE_HOURS * 3_600_000
    val updatedAt get() = maxOf(createdAt, completedAt, log.lastOrNull()?.at ?: 0)

    val summary: String
        get() = custom?.let { (lines.firstOrNull()?.let { l -> "Theo mẫu ${l.name}: " } ?: "") + it.summary } ?: lines.joinToString(", ") { l ->
            buildString {
                append(l.name)
                // Bánh kem: thêm cỡ (phần đầu của tùy chọn, ví dụ "20cm · Socola" -> "20cm")
                l.option.substringBefore(" · ").takeIf { it.endsWith("cm") }?.let { append(' ').append(it) }
                if (l.quantity > 1) append(" ×").append(l.quantity)
            }
        }
}

data class ProductSuggestion(val productId: String, val sizeIndex: Int = 0)

/**
 * Bản nháp đơn đặt riêng do AI điền từ mô tả của khách.
 * Mỗi trường là chỉ số trong danh sách lựa chọn của [ShopConfig]; null = AI không chắc, giữ nguyên lựa chọn hiện tại.
 */
data class CustomDraft(
    val sizeIndex: Int? = null,
    val tierIndex: Int? = null,
    val baseIndex: Int? = null,
    val fillingIndex: Int? = null,
    val colorIndex: Int? = null,
    val cakeText: String? = null,
    val budgetIndex: Int? = null,
    val note: String? = null,
    /** Một câu giải thích ngắn cho khách */
    val explanation: String = "",
    val source: String = "",
)

/**
 * Phiếu đặt bánh riêng mà AI agent điền dần qua hội thoại.
 * Các trường là chỉ số trong danh sách lựa chọn của [ShopConfig] (ngày là chỉ số trong TimeUtil.customDates()).
 * null = chưa chốt.
 */
data class CustomForm(
    val size: Int? = null,
    val tiers: Int? = null,
    val base: Int? = null,
    val filling: Int? = null,
    val color: Int? = null,
    val cakeText: String? = null,
    val date: Int? = null,
    val time: Int? = null,
    val delivery: DeliveryMethod? = null,
    val address: String? = null,
    val budget: Int? = null,
    val note: String? = null,
    val occasion: String? = null,
    val people: String? = null,
    val allergy: String? = null,
    val contact: ContactWay? = null,
) {
    /** Các mục bắt buộc còn thiếu, theo thứ tự agent sẽ hỏi. */
    fun missing(): List<String> = buildList {
        if (occasion == null) add("occasion")
        if (this@CustomForm.size == null) add("size") // size trần ở đây là độ dài danh sách đang dựng
        if (base == null) add("base")
        if (color == null) add("color")
        if (cakeText == null) add("cakeText")
        if (date == null) add("date")
        if (time == null) add("time")
        if (delivery == null) add("delivery")
        if (delivery == DeliveryMethod.SHIP && address.isNullOrBlank()) add("address")
        if (allergy == null) add("allergy")
        if (contact == null) add("contact")
    }
    val ready get() = missing().isEmpty()

    /** Ghép thông tin mới vào phiếu: trường nào bản mới có thì lấy bản mới. */
    fun merge(o: CustomForm) = CustomForm(
        o.size ?: size, o.tiers ?: tiers, o.base ?: base, o.filling ?: filling, o.color ?: color,
        o.cakeText ?: cakeText, o.date ?: date, o.time ?: time, o.delivery ?: delivery,
        o.address ?: address, o.budget ?: budget, o.note ?: note,
        o.occasion ?: occasion, o.people ?: people, o.allergy ?: allergy, o.contact ?: contact,
    )
}

/** Một lượt trả lời của AI agent đặt bánh. */
data class CustomAgentReply(
    val text: String,
    val form: CustomForm,
    /** Gợi ý trả lời nhanh cho câu hỏi tiếp theo */
    val quickReplies: List<String> = emptyList(),
    val source: String = "",
    /** Mục trợ lý đang hỏi, để phiếu trỏ đúng chỗ đó; null thì là mục còn thiếu đầu tiên */
    val asking: String? = null,
)

data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
    val suggestions: List<ProductSuggestion> = emptyList(),
    /** Gợi ý mở màn Đặt theo yêu cầu */
    val suggestCustomOrder: Boolean = false,
    /** Nguồn trả lời, hiển thị nhỏ dưới tin nhắn: "Gemini" hoặc "Gợi ý theo thực đơn" */
    val source: String = "",
    /** Việc máy không nên trả lời một mình: mời khách gặp người của tiệm */
    val suggestHuman: Boolean = false,
)

/** Một cuộc trò chuyện với trợ lý tư vấn đã lưu (lịch sử tư vấn). */
data class ChatSession(
    val id: String,
    /** Câu hỏi đầu tiên của khách, dùng làm tên cuộc trò chuyện */
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messages: List<ChatMessage>,
) {
    companion object {
        /** Mỗi cuộc trò chuyện lưu tối đa chừng này tin gần nhất (khớp với luật Firestore) */
        const val MAX_MESSAGES = 80
        const val TITLE_MAX = 60
    }
}

/** Món khách được thấy: đang bán hoặc tạm hết, và danh mục không bị ẩn. */
fun List<Product>.shownTo(categories: List<Category>): List<Product> {
    val hidden = categories.filter { it.hidden }.map { it.id }.toSet()
    return filter { it.visible && it.categoryId !in hidden }
}
