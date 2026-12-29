package vn.nguyenbao.bakery.domain.model

data class ContactMessage(val at: Long, val side: Side, val uid: String, val name: String, val text: String,
                          /** Tiệm mời khách mở phiếu đặt bánh */
                          val invite: Boolean = false,
                          /** Mã bánh khách đang hỏi, để tiệm thấy ngay ảnh và tên */
                          val product: String = "",
                          /** Đơn tiệm vừa lập từ cuộc nhắn này, khách bấm để xem phiếu chốt */
                          val order: String = "")

/** Cuộc nói chuyện giữa một khách và người của tiệm. Mỗi khách một cuộc, đóng rồi mở lại thì nối tiếp. */
data class Contact(
    val uid: String, val name: String, val phone: String = "",
    /** Đang mở thì trợ lý tự động im, chỉ người của tiệm trả lời */
    val open: Boolean = true,
    /** Đoạn hỏi trợ lý khách đã đồng ý gửi kèm */
    val aiPart: String = "",
    val messages: List<ContactMessage> = emptyList(),
) {
    val last get() = messages.lastOrNull()
    val updatedAt get() = last?.at ?: 0
    /** Khách chờ từ câu đầu tiên chưa được trả lời; 0 là không ai chờ */
    val waitingSince: Long get() {
        if (!open) return 0
        val from = messages.indexOfLast { it.side == Side.SHOP } + 1
        return messages.getOrNull(from)?.at ?: 0
    }
}

/** Quy tắc của cuộc liên hệ, dùng chung cho bản demo và Firestore. Luật Firestore kiểm lại: chỉ thêm, không sửa lời đã nói. */
object ContactFlow {
    const val TEXT_MAX = 500
    const val KEEP = 300
    const val AI_MAX = 6_000

    fun send(c: Contact?, by: UserProfile, customerUid: String, text: String, now: Long, aiPart: String = "", invite: Boolean = false, product: String = "", order: String = ""): Result<Contact> = runCatching {
        val said = text.trim().take(TEXT_MAX)
        check(said.isNotEmpty()) { "Bạn chưa nhập lời nhắn." }
        val shop = by.isStaff
        check(shop || by.uid == customerUid) { "Cuộc trò chuyện này không thuộc tài khoản của bạn." }
        check(!by.blocked) { "Tài khoản đang tạm khoá, bạn gọi tiệm để được hỗ trợ." }
        check(c != null || !shop) { "Khách chưa mở cuộc liên hệ nào." }
        check((c?.messages?.size ?: 0) < KEEP) { "Cuộc trò chuyện đã quá dài. Bạn gọi điện để nói tiếp giúp tiệm nhé." }
        val base = c ?: Contact(by.uid, by.name, by.phone)
        val fresh = !shop && (c == null || !c.open)
        base.copy(name = if (shop) base.name else by.name, phone = if (shop) base.phone else by.phone, open = true,
            aiPart = if (fresh) aiPart.take(AI_MAX) else base.aiPart,
            messages = base.messages + ContactMessage(now, if (shop) Side.SHOP else Side.CUSTOMER, by.uid, by.name, said, shop && invite, product.take(80), if (shop) order else ""))
    }
}

/**
 * Đơn tiệm lập ngay từ cuộc nhắn, để khách không phải điền lại phiếu. Hai bên đã nói chuyện thật nên gửi phiếu chốt được luôn;
 * khách vẫn phải tự đồng ý phiếu rồi mới có hiệu lực. Bánh lấy theo mẫu khách hỏi gần nhất.
 */
fun orderFromContact(id: String, k: Contact, cake: Product?, delivery: DeliveryMethod, by: Actor, now: Long): Result<Order> = runCatching {
    check(by.side == Side.SHOP) { "Chỉ tiệm lập được đơn từ cuộc nhắn." }
    check(k.messages.any { it.side == Side.SHOP } && k.messages.any { it.side == Side.CUSTOMER }) { "Trả lời khách trước đã, hai bên thống nhất rồi hãy lập phiếu." }
    Order(id = id, userId = k.uid, customerName = k.name, customerPhone = k.phone, imageKey = cake?.imageKey ?: "bow", delivery = delivery, payment = PaymentMethod.DEPOSIT,
        lines = listOfNotNull(cake?.let { OrderLine(it.id, it.name, "theo trao đổi", 1, 0) }), brief = Brief(contact = ContactWay.APP), talk = 2, receiveAt = vn.nguyenbao.bakery.util.TimeUtil.run { toMillis(dateOf(now).plusDays(1), java.time.LocalTime.of(10, 0)) }, createdAt = now,
        log = listOf(LogEntry(now, LogType.SHOP_OPENED, Side.SHOP, by.uid, by.name)))
}
/** Mẫu khách hỏi gần nhất trong cuộc nhắn */
fun Contact.askedCake(menu: List<Product>) = messages.lastOrNull { it.product.isNotBlank() }?.let { m -> menu.firstOrNull { it.id == m.product } }

/** Một người đang chờ tiệm: từ mục Liên hệ hoặc từ yêu cầu bánh đang trao đổi. */
data class Waiting(val key: String, val uid: String, val orderId: String, val name: String, val text: String, val since: Long)

/** Gộp mọi người đang chờ tiệm vào một danh sách, chờ lâu nhất đứng đầu. */
fun inbox(contacts: List<Contact>, orders: List<Order>): List<Waiting> =
    (contacts.filter { it.waitingSince > 0 }.map { Waiting("k-" + it.uid, it.uid, "", it.name, it.last?.text.orEmpty(), it.waitingSince) } +
        orders.filter { it.shopTalks }.map { o ->
            val after = o.log.indexOfLast { it.side == Side.SHOP } + 1
            Waiting("o-" + o.id, o.userId, o.id, o.customerName, o.log.lastOrNull { it.side == Side.CUSTOMER && it.type != LogType.PLACED && it.text.isNotBlank() }?.text ?: o.summary, o.log.getOrNull(after)?.at ?: o.createdAt)
        }).sortedBy { it.since }
