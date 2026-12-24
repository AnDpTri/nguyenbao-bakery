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
    val rating: Double = 5.0,
    val sold: Int = 0,
    val bestSeller: Boolean = false,
    /** Ảnh có sẵn trong app (demo) */
    val imageKey: String = "",
    /** Ảnh trên Firebase Storage (bản thật) */
    val imageUrl: String = "",
    val available: Boolean = true,
    /** Thành phần chính, để khách dị ứng biết trước khi đặt */
    val ingredients: String = "",
    /** Lúc thêm vào thực đơn, dùng khi sắp xếp "Mới nhất" (món cũ chưa có thì bằng 0) */
    val createdAt: Long = 0,
)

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
    WAITING("Chờ xác nhận"),
    QUOTED("Đã báo giá"),
    IN_PROGRESS("Đang làm"),
    READY("Đã làm xong"),
    DELIVERING("Đang giao"),
    DONE("Hoàn thành"),
    CANCELLED("Đã hủy");

    val isActive get() = this != DONE && this != CANCELLED

    /** Bước tiếp theo khi quản trị bấm chuyển; null nếu đơn đã kết thúc hoặc đang chờ khách chốt giá. */
    fun next(delivery: DeliveryMethod): OrderStatus? = when (this) {
        WAITING -> IN_PROGRESS
        IN_PROGRESS -> READY
        READY -> if (delivery == DeliveryMethod.SHIP) DELIVERING else DONE
        DELIVERING -> DONE
        QUOTED, DONE, CANCELLED -> null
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
) {
    val summary get() = "Bánh $tiers $size · $base · $color"
}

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
    /** Tiệm đã nhận cọc / đã thu đủ tiền */
    val depositPaid: Boolean = false,
    val paid: Boolean = false,
    /** Lý do hủy (khách chọn khi hủy, hoặc tiệm ghi khi từ chối) */
    val cancelReason: String = "",
    /** Ai hủy: "customer" hoặc "shop" */
    val cancelledBy: String = "",
) {
    /** Đơn đã cọc mà bị hủy: tiệm cần hoàn cọc cho khách */
    val needsRefund get() = status == OrderStatus.CANCELLED && depositPaid && !paid
    val summary: String
        get() = custom?.summary ?: lines.joinToString(", ") { l ->
            buildString {
                append(l.name)
                // Bánh kem: thêm cỡ (phần đầu của tùy chọn, ví dụ "20cm · Socola" -> "20cm")
                l.option.substringBefore(" · ").takeIf { it.endsWith("cm") }?.let { append(' ').append(it) }
                if (l.quantity > 1) append(" ×").append(l.quantity)
            }
        }
    val deposit get() = Pricing.deposit(total)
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
) {
    /** Các mục bắt buộc còn thiếu, theo thứ tự agent sẽ hỏi. */
    fun missing(): List<String> = buildList {
        if (size == null) add("size")
        if (base == null) add("base")
        if (color == null) add("color")
        if (cakeText == null) add("cakeText")
        if (date == null) add("date")
        if (time == null) add("time")
        if (delivery == null) add("delivery")
        if (delivery == DeliveryMethod.SHIP && address.isNullOrBlank()) add("address")
    }
    val ready get() = missing().isEmpty()

    /** Ghép thông tin mới vào phiếu: trường nào bản mới có thì lấy bản mới. */
    fun merge(o: CustomForm) = CustomForm(
        o.size ?: size, o.tiers ?: tiers, o.base ?: base, o.filling ?: filling, o.color ?: color,
        o.cakeText ?: cakeText, o.date ?: date, o.time ?: time, o.delivery ?: delivery,
        o.address ?: address, o.budget ?: budget, o.note ?: note,
    )
}

/** Một lượt trả lời của AI agent đặt bánh. */
data class CustomAgentReply(
    val text: String,
    val form: CustomForm,
    /** Gợi ý trả lời nhanh cho câu hỏi tiếp theo */
    val quickReplies: List<String> = emptyList(),
    val source: String = "",
)

data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
    val suggestions: List<ProductSuggestion> = emptyList(),
    /** Gợi ý mở màn Đặt theo yêu cầu */
    val suggestCustomOrder: Boolean = false,
    /** Nguồn trả lời, hiển thị nhỏ dưới tin nhắn: "Gemini" hoặc "Gợi ý theo thực đơn" */
    val source: String = "",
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
