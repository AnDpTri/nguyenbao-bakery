package vn.nguyenbao.bakery.data.seed

import vn.nguyenbao.bakery.domain.model.needsTalk
import vn.nguyenbao.bakery.domain.model.dealOf
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.PaymentMethod
import vn.nguyenbao.bakery.domain.model.ContactWay
import vn.nguyenbao.bakery.domain.model.Brief
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.LogEntry
import vn.nguyenbao.bakery.domain.model.LogType
import vn.nguyenbao.bakery.domain.model.MoneyMethod
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Policies
import vn.nguyenbao.bakery.domain.model.QuoteItem
import vn.nguyenbao.bakery.domain.model.Side

/**
 * Dựng sổ ghi khớp với trạng thái cho đơn mẫu và đơn thử nghiệm: tiền, phiếu chốt, từng bước đều có dòng ghi,
 * để số ở trang tổng quan cộng lại đúng bằng số trong đơn. Tên người ghi là "Dữ liệu mẫu", không giả làm người thật.
 */
internal fun Order.withSampleLog(): Order {
    val hour = 3_600_000L
    val log = mutableListOf<LogEntry>()
    val end = if (completedAt > 0) completedAt else minOf(receiveAt - hour, vn.nguyenbao.bakery.util.TimeUtil.now() - 5 * 60_000).coerceAtLeast(createdAt + 1_000)
    val steps = 20
    fun t(i: Int) = createdAt + (end - createdAt) * i / steps
    fun add(i: Int, type: LogType, side: Side, amount: Long = 0, method: MoneyMethod? = null, ref: String = "", text: String = "") {
        log += LogEntry(t(i), type, side, if (side == Side.CUSTOMER) userId else "sample", if (side == Side.CUSTOMER) customerName else "Dữ liệu mẫu", text, amount, method, ref)
    }
    fun ref(k: Int) = "MAU" + (id.filter(Char::isDigit).ifBlank { "0" }.toLong() * 7 + k).toString().padStart(6, '0')
    add(0, LogType.PLACED, Side.CUSTOMER, total.takeIf { !needsQuote } ?: 0, text = "Đồng ý điều khoản bản ${Policies.VERSION}")
    var got = 0L
    val reached = { s: OrderStatus -> status != OrderStatus.CANCELLED && status.ordinal >= s.ordinal }
    val talked = needsQuote && reached(OrderStatus.QUOTED)
    if (talked) {
        add(1, LogType.MESSAGE, Side.SHOP, text = "Bánh dùng dịp gì, mấy người ăn và có ai dị ứng gì không ạ?")
        add(2, LogType.MESSAGE, Side.CUSTOMER, text = "${brief?.occasion.orEmpty()}, ${brief?.people.orEmpty()}, không ai dị ứng.")
        add(3, LogType.QUOTE_SENT, Side.SHOP, total, text = "Lần 1. $quoteNote".trim())
    }
    if (needsQuote && reached(OrderStatus.AWAITING_DEPOSIT)) add(4, LogType.QUOTE_ACCEPTED, Side.CUSTOMER, total)
    if (!needsQuote && reached(OrderStatus.AWAITING_DEPOSIT)) add(4, LogType.CONFIRMED, Side.SHOP, total)
    if (reached(OrderStatus.CONFIRMED) && needsDeposit) {
        add(6, LogType.TRANSFER_REPORTED, Side.CUSTOMER, deposit, MoneyMethod.TRANSFER, ref(1))
        add(8, LogType.MONEY_IN, Side.SHOP, deposit, MoneyMethod.TRANSFER, ref(1)); got += deposit
    }
    if (reached(OrderStatus.IN_PROGRESS)) add(10, LogType.STARTED, Side.SHOP)
    if (reached(OrderStatus.READY)) add(14, LogType.READY, Side.SHOP)
    if (reached(OrderStatus.DELIVERING) && delivery == DeliveryMethod.SHIP) add(16, LogType.DELIVERING, Side.SHOP)
    if (status == OrderStatus.DONE) {
        // Khoảng một phần ba đơn trả nốt bằng chuyển khoản, còn lại tiền mặt
        val bank = id.hashCode() % 3 == 0
        add(18, LogType.MONEY_IN, Side.SHOP, total - got, if (bank) MoneyMethod.TRANSFER else MoneyMethod.CASH, if (bank) ref(2) else ""); got = total
        add(20, LogType.DONE, Side.SHOP)
    }
    if (status == OrderStatus.CANCELLED) add(8, LogType.CANCELLED, if (cancelledBy == Side.SHOP.key) Side.SHOP else Side.CUSTOMER, text = cancelReason)
    val quoted = talked && total > 0
    return copy(log = log, received = got, quoteNo = if (quoted) 1 else 0, talk = if (talked) 2 else 0, deal = if (quoted) dealOf(this) else null,
        quoteItems = when {
            !quoted || quoteItems.isNotEmpty() -> quoteItems
            lines.isNotEmpty() -> lines.map { QuoteItem(it.name + if (it.quantity > 1) " ×${it.quantity}" else "", it.unitPrice * it.quantity) }
            else -> listOf(QuoteItem("Bánh ${custom?.tiers.orEmpty()} ${custom?.size.orEmpty()}", subtotal))
        },
        quoteUntil = if (status == OrderStatus.QUOTED && quoteUntil == 0L) receiveAt - 24 * hour else quoteUntil)
}

/** Đơn mẫu có bánh kem đi theo luồng trao đổi như đơn thật: có phần khách kể; chưa có phiếu chốt thì chưa có giá. */
internal fun Order.asTalk(products: List<Product>): Order {
    val cake = lines.firstOrNull { l -> products.any { it.id == l.productId && it.needsTalk } }
    if (!isCustom && cake == null) return this
    val size = custom?.size ?: cake?.option.orEmpty()
    val text = custom?.cakeText ?: cake?.cakeText.orEmpty()
    val brief = brief ?: Brief(
        occasion = when { "thọ" in text -> "Mừng thọ"; "tân gia" in text -> "Tân gia"; "Kỷ niệm" in text -> "Kỷ niệm"; "Khai trương" in text -> "Khai trương"; else -> "Sinh nhật" },
        people = when { "16" in size -> "6–8 người"; "18" in size -> "8–10 người"; "20" in size || "24" in size -> "12–14 người"; else -> "2–4 người" },
        allergy = "Không có", contact = ContactWay.entries[(id.lastOrNull()?.digitToIntOrNull() ?: 0) % 3])
    val open = status == OrderStatus.WAITING || status == OrderStatus.CANCELLED
    return copy(brief = brief, payment = PaymentMethod.DEPOSIT, subtotal = if (open) 0 else subtotal, shippingFee = if (open) 0 else shippingFee, total = if (open) 0 else total)
}

/** Bánh kem không niêm yết giá: món trong thực đơn và dòng món trong đơn đều không mang giá, chỉ phiếu chốt có. */
internal fun Product.withoutAskPrice() = if (needsTalk) copy(price = 0) else this
internal fun Order.withoutAskPrice(products: List<Product>) = copy(lines = lines.map { l -> if (products.any { it.id == l.productId && it.needsTalk }) l.copy(unitPrice = 0) else l })
