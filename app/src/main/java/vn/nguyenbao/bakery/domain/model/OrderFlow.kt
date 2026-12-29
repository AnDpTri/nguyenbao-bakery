package vn.nguyenbao.bakery.domain.model

/*
 * LUỒNG ĐƠN HÀNG HAI PHÍA
 *
 * Mỗi đơn có một sổ ghi (Order.log) chỉ thêm, không sửa, không xoá: ai làm gì, lúc nào, số tiền bao nhiêu.
 * Mọi thay đổi trạng thái, phiếu chốt, tiền và lời nhắn đều đi qua OrderFlow.apply(), dùng chung cho bản demo và Firestore.
 * Luật Firestore kiểm lại các bước này ở máy chủ (firebase/firestore.rules).
 */

/** Phía thực hiện thao tác. */
enum class Side(val key: String, val label: String) { CUSTOMER("customer", "Khách"), SHOP("shop", "Tiệm") }

data class Actor(val uid: String, val name: String, val side: Side, val isAdmin: Boolean = false) {
    companion object {
        fun of(u: UserProfile) = Actor(u.uid, u.name.ifBlank { if (u.isStaff) "Tiệm" else "Khách" }, if (u.isStaff) Side.SHOP else Side.CUSTOMER, u.isAdmin)
    }
}

enum class LogType(val title: String) {
    PLACED("Khách gửi đơn"),
    SHOP_OPENED("Tiệm lập đơn từ cuộc nhắn tin"),
    CONFIRMED("Tiệm nhận đơn"),
    TALK_NOTE("Tiệm ghi lại cuộc trao đổi"),
    TALK_OK("Khách xác nhận đúng nội dung trao đổi"),
    QUOTE_SENT("Tiệm gửi phiếu chốt"),
    QUOTE_ACCEPTED("Khách đồng ý phiếu chốt"),
    QUOTE_CHANGE("Khách đề nghị sửa phiếu"),
    QUOTE_DECLINED("Khách không chốt"),
    CHANGE_SENT("Tiệm đề nghị đổi phiếu đã chốt"),
    CHANGE_ACCEPTED("Khách đồng ý đổi phiếu"),
    CHANGE_REJECTED("Khách giữ phiếu cũ"),
    CHANGE_WITHDRAWN("Tiệm rút đề nghị đổi"),
    TRANSFER_REPORTED("Khách báo đã chuyển khoản"),
    TRANSFER_NOT_FOUND("Tiệm chưa thấy tiền về"),
    MONEY_IN("Tiệm xác nhận đã nhận tiền"),
    MONEY_FIX("Tiệm sửa khoản ghi nhầm"),
    REFUND_OUT("Tiệm đã hoàn tiền"),
    REFUND_SEEN("Khách xác nhận đã nhận tiền hoàn"),
    STARTED("Tiệm bắt đầu làm bánh"),
    READY("Bánh đã làm xong"),
    DELIVERING("Bánh đang được giao"),
    DELIVERY_FAILED("Giao chưa thành công"),
    DONE("Đã bàn giao bánh"),
    RECEIVED_OK("Khách xác nhận đã nhận bánh"),
    CANCEL_REQUEST("Khách xin hủy đơn"),
    CANCELLED("Đơn bị hủy"),
    ISSUE("Khách báo bánh có vấn đề"),
    ISSUE_RESOLVED("Tiệm trả lời khiếu nại"),
    MESSAGE("Lời nhắn"),
}

/** Một dòng trong sổ ghi của đơn. */
data class LogEntry(
    val at: Long,
    val type: LogType,
    val side: Side,
    val uid: String,
    val name: String,
    val text: String = "",
    /** Số tiền của dòng này; dòng sửa nhầm mang dấu âm */
    val amount: Long = 0,
    val method: MoneyMethod? = null,
    /** Mã giao dịch ngân hàng hoặc số phiếu thu */
    val ref: String = "",
)

enum class MoneyMethod(val label: String) { TRANSFER("Chuyển khoản"), CASH("Tiền mặt") }

/** Một khoản tiền trong phiếu chốt. */
data class QuoteItem(val label: String, val amount: Long)

sealed interface OrderAction {
    // ----- Tiệm
    data class Confirm(val note: String = "") : OrderAction
    /** Ghi lại điều đã thống nhất qua điện thoại, Zalo hoặc tại tiệm; khách xác nhận thì mới tính là đã trao đổi */
    data class NoteTalk(val channel: String, val text: String) : OrderAction
    /** Gửi phiếu chốt. Đơn đã chốt rồi thì đây là đề nghị đổi, phiếu cũ giữ nguyên tới khi khách đồng ý.
     *  [deal] trống thì lấy theo yêu cầu của khách, [receiveAt] = 0 và [address] trống thì giữ như đơn */
    data class SendQuote(val items: List<QuoteItem>, val shippingFee: Long, val note: String, val validUntil: Long,
                         val deal: CakeDeal? = null, val receiveAt: Long = 0, val address: String = "") : OrderAction
    data object WithdrawChange : OrderAction
    data class RecordMoney(val amount: Long, val method: MoneyMethod, val ref: String = "", val note: String = "") : OrderAction
    data class TransferNotFound(val note: String) : OrderAction
    /** Trừ bớt khoản ghi nhầm (chỉ quản trị) */
    data class FixMoney(val amount: Long, val reason: String) : OrderAction
    data class Refund(val amount: Long, val method: MoneyMethod, val ref: String) : OrderAction
    data object Advance : OrderAction
    data class DeliveryFailed(val reason: String) : OrderAction
    data class ShopCancel(val reason: String, val refund: Long) : OrderAction
    data class ResolveIssue(val text: String, val refund: Long) : OrderAction
    // ----- Khách
    /** [quoteNo]: đúng lần gửi phiếu khách đang xem, để không chốt nhầm giá vừa bị đổi */
    data class AcceptQuote(val quoteNo: Int) : OrderAction
    data object ConfirmTalk : OrderAction
    data class AcceptChange(val no: Int) : OrderAction
    data class RejectChange(val reason: String) : OrderAction
    data class AskQuoteChange(val text: String) : OrderAction
    data class DeclineQuote(val reason: String) : OrderAction
    data class ReportTransfer(val amount: Long, val ref: String) : OrderAction
    data class CustomerCancel(val reason: String) : OrderAction
    data class RequestCancel(val reason: String) : OrderAction
    data object ConfirmReceived : OrderAction
    data class ReportIssue(val text: String) : OrderAction
    data object ConfirmRefund : OrderAction
    // ----- Cả hai
    data class Message(val text: String) : OrderAction
}

/** Việc tiếp theo của đơn: đang chờ bên nào và mỗi bên cần làm gì. */
data class Turn(val waitingOn: Side?, val forCustomer: String, val forShop: String)

/** Phần bánh soạn sẵn cho phiếu chốt, lấy từ đúng điều khách đã chọn và kể. */
fun dealOf(o: Order): CakeDeal = o.deal ?: CakeDeal(
    cake = listOfNotNull(
        o.lines.joinToString("; ") { l -> l.name + (if (o.custom == null) ", ${l.option.replace(" · ", ", ")}" else "") + if (l.quantity > 1) " ×${l.quantity}" else "" }.takeIf { it.isNotBlank() },
        o.custom?.let { "Bánh ${it.tiers} ${it.size}, cốt ${it.base}, nhân ${it.filling}, màu ${it.color}" },
    ).joinToString(". "),
    cakeText = o.custom?.cakeText?.takeIf { it != "Không" } ?: o.lines.map { it.cakeText }.filter { it.isNotBlank() }.joinToString("; "),
    avoid = o.brief?.allergy.orEmpty(),
)

/** Nháp cho người của tiệm: điều còn thiếu (mã tự tính), lời nhắn và phần bánh soạn sẵn. Không có giá, không tự gửi. */
data class ShopDraft(val missing: List<String>, val message: String, val deal: CakeDeal?, val source: String)

/** Điều tiệm chưa biết mà không biết thì không làm đúng bánh được. */
fun missingFor(o: Order): List<String> = buildList {
    val b = o.brief
    if (b == null || b.allergy.isBlank()) add("Có ai dị ứng hay kiêng gì không")
    if (b == null || b.people.isBlank()) add("Khoảng mấy người ăn")
    if (b == null || b.occasion.isBlank()) add("Bánh dùng dịp gì")
    if (dealOf(o).cakeText.isBlank() && o.custom?.cakeText != "Không") add("Có viết chữ lên bánh không")
    if (o.delivery == DeliveryMethod.SHIP && o.address.trim().length < 10) add("Địa chỉ giao cụ thể")
}

object OrderFlow {
    /** Khách báo bánh có vấn đề trong 24 giờ sau khi nhận */
    const val ISSUE_HOURS = 24L
    const val MAX_LOG = 200
    const val TEXT_MAX = 500

    private class Refuse(msg: String) : IllegalStateException(msg)
    private fun no(msg: String): Nothing = throw Refuse(msg)

    /** Kiểm tra và áp một thao tác. Sai bước, sai phía hoặc sai tiền thì trả lỗi có câu giải thích, đơn giữ nguyên. */
    fun apply(o: Order, action: OrderAction, by: Actor, now: Long): Result<Order> = try {
        if (by.side == Side.CUSTOMER && by.uid != o.userId) no("Đơn này không phải của bạn.")
        // Khách dừng ở 150 dòng (khớp luật Firestore) để tiệm luôn còn chỗ làm nốt đơn
        if (o.log.size >= (if (by.side == Side.SHOP) MAX_LOG else MAX_LOG - 50)) no("Đơn đã quá nhiều ghi chép, hai bên liên hệ qua điện thoại giúp nhé.")
        Result.success(step(o, action, by, now))
    } catch (e: Refuse) { Result.failure(e) }

    private fun step(o: Order, a: OrderAction, by: Actor, now: Long): Order {
        fun entry(type: LogType, text: String = "", amount: Long = 0, method: MoneyMethod? = null, ref: String = "") =
            LogEntry(now, type, by.side, by.uid, by.name, text.trim().take(TEXT_MAX), amount, method, ref.trim().take(40))
        fun Order.plus(e: LogEntry) = copy(log = log + e)
        /** Đánh dấu có trao đổi: tiệm nói trước, khách đáp lại */
        fun Order.spoken(side: Side) = if (!needsQuote) this else copy(talk = if (side == Side.SHOP) maxOf(talk, 1) else if (talk >= 1) 2 else 0)
        fun shop() { if (by.side != Side.SHOP) no("Chỉ tiệm làm được bước này.") }
        fun admin() { if (!by.isAdmin) no("Bước này cần tài khoản quản trị.") }
        fun customer() { if (by.side != Side.CUSTOMER) no("Bước này phải do khách tự xác nhận.") }
        fun need(vararg s: OrderStatus) { if (o.status !in s) no("Đơn ${o.id} đang ở bước “${o.status.label}” nên chưa làm được việc này.") }
        fun words(t: String, what: String, min: Int = 3) { if (t.trim().length < min) no("Bạn ghi $what giúp nhé.") }

        return when (a) {
            // ---------------------------------------------------------------- Tiệm
            is OrderAction.Confirm -> {
                shop(); need(OrderStatus.WAITING)
                if (o.needsQuote) no("Bánh này cần trao đổi với khách rồi gửi phiếu chốt trước.")
                o.copy(status = if (o.depositMissing > 0) OrderStatus.AWAITING_DEPOSIT else OrderStatus.CONFIRMED)
                    .plus(entry(LogType.CONFIRMED, a.note, o.total))
            }
            is OrderAction.SendQuote -> {
                shop(); if (!o.needsQuote) no("Chỉ bánh kem và bánh đặt riêng mới cần phiếu chốt.")
                val change = o.status.isAgreed
                if (change) { if (!o.canPropose) no("Đơn ${o.id} đang ở bước “${o.status.label}” hoặc đã có khoản hoàn nên không đổi phiếu được nữa.") }
                else need(OrderStatus.WAITING, OrderStatus.QUOTED)
                // Phiếu chốt phải là kết quả của cuộc trao đổi thật: tiệm đã nói và khách đã đáp lại
                if (!change && o.talk < 2 && o.quoteNo == 0) no("Hai bên chưa trao đổi. Nhắn hoặc gọi khách trước, khách đáp lại rồi mới gửi được phiếu.")
                val items = a.items.filter { it.label.isNotBlank() || it.amount != 0L }
                if (items.isEmpty()) no("Phiếu cần ít nhất một khoản tiền.")
                if (items.any { it.label.isBlank() || it.amount <= 0 }) no("Mỗi khoản cần có tên và số tiền lớn hơn 0.")
                if (a.shippingFee < 0) no("Phí giao chưa đúng.")
                val sub = items.sumOf { it.amount }
                if (sub !in 50_000L..50_000_000L) no("Tổng tiền bánh phải từ 50.000đ đến 50.000.000đ.")
                if (!change && a.validUntil <= now) no("Hạn trả lời phải ở phía sau.")
                val deal = (a.deal ?: dealOf(o)).let { CakeDeal(it.cake.trim().take(TEXT_MAX), it.cakeText.trim().take(60), it.avoid.trim().take(200)) }
                words(deal.cake, "bánh gồm mẫu, cỡ, vị")
                val at = if (a.receiveAt == 0L) o.receiveAt else a.receiveAt
                if (a.receiveAt in 1..now) no("Giờ nhận bánh đã qua, chọn lại giờ.")
                val place = a.address.trim().ifBlank { o.address }.take(200)
                if (o.delivery == DeliveryMethod.SHIP && a.deal != null) words(place, "địa chỉ giao", 6)
                val fee = if (o.delivery == DeliveryMethod.PICKUP) 0 else a.shippingFee
                // Khoản giảm khách đã được hứa lúc gửi yêu cầu thì giữ nguyên trong phiếu
                val total = sub + fee - o.discount
                if (total <= 0) no("Tổng sau giảm giá phải lớn hơn 0.")
                val clean = items.map { it.copy(label = it.label.trim().take(60)) }
                val note = a.note.trim().take(TEXT_MAX)
                val no = maxOf(o.quoteNo, o.proposal?.no ?: 0) + 1
                val line = "Lần $no" + if (note.isBlank()) "" else ". $note"
                if (change) o.copy(proposal = Proposal(no, deal, at, place, clean, sub, fee, total, note)).plus(entry(LogType.CHANGE_SENT, line, total))
                else o.copy(status = OrderStatus.QUOTED, quoteItems = clean, subtotal = sub, shippingFee = fee, total = total, quoteNote = note,
                    quoteUntil = a.validUntil, quoteNo = no, deal = deal, receiveAt = at, address = place).plus(entry(LogType.QUOTE_SENT, line, total))
            }
            is OrderAction.RecordMoney -> {
                shop()
                if (o.total <= 0 || o.status == OrderStatus.WAITING || o.status == OrderStatus.QUOTED) no("Hai bên chưa chốt đơn nên chưa thu tiền được.")
                if (a.amount <= 0) no("Nhập số tiền thực nhận.")
                if (a.method == MoneyMethod.TRANSFER) words(a.ref, "mã giao dịch hoặc 4 số cuối tài khoản chuyển", 4)
                val fixed = o.log.indexOfLast { it.type == LogType.MONEY_FIX }
                if (a.method == MoneyMethod.TRANSFER && o.log.drop(fixed + 1).any { it.type == LogType.MONEY_IN && it.method == MoneyMethod.TRANSFER && it.ref.equals(a.ref.trim(), true) })
                    no("Khoản có mã ${a.ref.trim()} đã ghi vào đơn này rồi.")
                val cancelled = o.status == OrderStatus.CANCELLED
                // Tiền về sau khi đơn hủy, hoặc khách chuyển thừa: cộng vào khoản phải hoàn
                val owed = if (cancelled) a.amount else (o.received + a.amount - o.total).coerceAtLeast(0) - (o.received - o.total).coerceAtLeast(0)
                val got = o.copy(received = o.received + a.amount, refundDue = o.refundDue + owed)
                got.copy(status = if (o.status == OrderStatus.AWAITING_DEPOSIT && got.depositMissing == 0L) OrderStatus.CONFIRMED else o.status)
                    .plus(entry(LogType.MONEY_IN, a.note, a.amount, a.method, a.ref))
            }
            is OrderAction.TransferNotFound -> {
                shop(); if (o.openTransfer == null) no("Khách chưa báo khoản chuyển nào đang chờ kiểm tra.")
                words(a.note, "điều khách cần kiểm tra lại")
                o.plus(entry(LogType.TRANSFER_NOT_FOUND, a.note))
            }
            is OrderAction.FixMoney -> {
                shop(); admin(); words(a.reason, "lý do sửa", 5)
                if (a.amount !in 1..(o.received - o.refunded)) no("Số tiền sửa phải từ 1đ đến ${(o.received - o.refunded).vnd()}.")
                val left = o.received - a.amount
                // Giảm số đã nhận thì khoản phải hoàn không thể lớn hơn tiền đang giữ
                val fixed = o.copy(received = left, refundDue = o.refundDue.coerceAtMost(left))
                fixed.copy(status = if (o.status == OrderStatus.CONFIRMED && fixed.depositMissing > 0) OrderStatus.AWAITING_DEPOSIT else o.status)
                    .plus(entry(LogType.MONEY_FIX, a.reason, -a.amount))
            }
            is OrderAction.Refund -> {
                shop(); admin()
                if (o.refundLeft <= 0) no("Đơn này không có khoản nào phải hoàn.")
                if (a.amount !in 1..o.refundLeft) no("Số tiền hoàn phải từ 1đ đến ${o.refundLeft.vnd()}.")
                if (a.method == MoneyMethod.TRANSFER) words(a.ref, "mã giao dịch hoàn tiền", 4)
                o.copy(refunded = o.refunded + a.amount).plus(entry(LogType.REFUND_OUT, "", a.amount, a.method, a.ref))
            }
            OrderAction.Advance -> {
                shop()
                if (o.openCancelRequest != null) no("Khách đang xin hủy. Trả lời khách trước rồi hãy làm tiếp.")
                val next = o.status.next(o.delivery) ?: no(when (o.status) {
                    OrderStatus.WAITING -> if (o.needsQuote) "Bánh này cần trao đổi với khách rồi gửi phiếu chốt trước." else "Hãy xác nhận nhận đơn trước."
                    OrderStatus.QUOTED -> "Đang chờ khách trả lời phiếu chốt."
                    OrderStatus.AWAITING_DEPOSIT -> "Chưa nhận đủ cọc nên chưa làm bánh được."
                    else -> "Đơn ${o.id} đã kết thúc."
                })
                if (o.proposal != null) no("Đang chờ khách trả lời đề nghị đổi phiếu. Chờ khách hoặc rút đề nghị rồi hãy làm tiếp.")
                if (next == OrderStatus.IN_PROGRESS && o.depositMissing > 0) no("Còn thiếu ${o.depositMissing.vnd()} tiền cọc nên chưa làm bánh được.")
                if (next == OrderStatus.DONE && o.due > 0) no("Còn ${o.due.vnd()} chưa thu. Ghi nhận tiền trước rồi mới hoàn tất đơn.")
                o.copy(status = next, completedAt = if (next == OrderStatus.DONE) now else o.completedAt)
                    .plus(entry(when (next) {
                        OrderStatus.IN_PROGRESS -> LogType.STARTED; OrderStatus.READY -> LogType.READY
                        OrderStatus.DELIVERING -> LogType.DELIVERING; else -> LogType.DONE
                    }))
            }
            is OrderAction.DeliveryFailed -> {
                shop(); need(OrderStatus.DELIVERING); words(a.reason, "lý do giao chưa được")
                o.copy(status = OrderStatus.READY).plus(entry(LogType.DELIVERY_FAILED, a.reason))
            }
            is OrderAction.ShopCancel -> {
                shop(); if (!o.status.isActive) no("Đơn ${o.id} đã kết thúc."); words(a.reason, "lý do để khách hiểu", 5)
                val held = o.received - o.refunded
                if (a.refund !in 0..held) no("Số tiền hoàn phải từ 0đ đến ${held.vnd()}.")
                if (a.refund < held) admin()
                o.copy(status = OrderStatus.CANCELLED, cancelReason = a.reason.trim().take(TEXT_MAX), cancelledBy = Side.SHOP.key, proposal = null, refundDue = o.refunded + a.refund)
                    .plus(entry(LogType.CANCELLED, a.reason, a.refund))
            }
            is OrderAction.ResolveIssue -> {
                shop(); if (o.openIssue == null) no("Đơn không có khiếu nại nào đang mở."); words(a.text, "cách tiệm xử lý", 5)
                val held = (o.received - o.refunded - o.refundLeft).coerceAtLeast(0)
                if (a.refund !in 0..held) no("Số tiền hoàn phải từ 0đ đến ${held.vnd()}.")
                if (a.refund > 0) admin()
                o.copy(refundDue = o.refundDue + a.refund).plus(entry(LogType.ISSUE_RESOLVED, a.text, a.refund))
            }
            // ---------------------------------------------------------------- Khách
            is OrderAction.AcceptQuote -> {
                customer(); need(OrderStatus.QUOTED)
                if (a.quoteNo != o.quoteNo) no("Tiệm vừa gửi phiếu mới. Bạn xem lại rồi hãy đồng ý.")
                if (o.quoteUntil in 1 until now) no("Phiếu đã hết hạn. Bạn nhắn tiệm gửi lại nhé.")
                if (o.receiveAt in 1..now) no("Giờ nhận trong phiếu đã qua. Bạn nhắn tiệm hẹn lại giờ nhé.")
                o.copy(status = OrderStatus.AWAITING_DEPOSIT).plus(entry(LogType.QUOTE_ACCEPTED, "Lần ${o.quoteNo}, đồng ý điều khoản bản ${Policies.VERSION}", o.total))
            }
            is OrderAction.AskQuoteChange -> {
                customer(); need(OrderStatus.QUOTED); words(a.text, "phần muốn sửa")
                o.copy(status = OrderStatus.WAITING).plus(entry(LogType.QUOTE_CHANGE, a.text))
            }
            is OrderAction.DeclineQuote -> {
                customer(); need(OrderStatus.QUOTED)
                o.copy(status = OrderStatus.CANCELLED, cancelReason = a.reason.trim().ifBlank { "Khách không chốt phiếu" }.take(TEXT_MAX),
                    cancelledBy = Side.CUSTOMER.key).plus(entry(LogType.QUOTE_DECLINED, a.reason))
            }
            is OrderAction.ReportTransfer -> {
                customer()
                if (o.due <= 0) no("Đơn này không còn khoản nào phải trả.")
                need(OrderStatus.AWAITING_DEPOSIT, OrderStatus.CONFIRMED, OrderStatus.IN_PROGRESS, OrderStatus.READY, OrderStatus.DELIVERING)
                if (o.openTransfer != null) no("Tiệm đang kiểm tra khoản bạn báo trước đó.")
                if (a.amount !in 1_000..o.due) no("Số tiền phải từ 1.000đ đến ${o.due.vnd()}.")
                words(a.ref, "mã giao dịch hoặc 4 số cuối tài khoản chuyển", 4)
                o.plus(entry(LogType.TRANSFER_REPORTED, "", a.amount, MoneyMethod.TRANSFER, a.ref))
            }
            is OrderAction.CustomerCancel -> {
                customer()
                if (!o.freeCancel) no("Tiệm đã bắt đầu làm bánh. Bạn gửi yêu cầu hủy để tiệm trả lời.")
                words(a.reason, "lý do hủy")
                o.copy(status = OrderStatus.CANCELLED, cancelReason = a.reason.trim().take(TEXT_MAX), cancelledBy = Side.CUSTOMER.key, proposal = null, refundDue = o.received)
                    .plus(entry(LogType.CANCELLED, a.reason, o.received))
            }
            is OrderAction.RequestCancel -> {
                customer(); need(OrderStatus.IN_PROGRESS, OrderStatus.READY, OrderStatus.DELIVERING)
                if (o.openCancelRequest != null) no("Tiệm đang xem yêu cầu hủy của bạn.")
                words(a.reason, "lý do hủy")
                o.plus(entry(LogType.CANCEL_REQUEST, a.reason))
            }
            OrderAction.ConfirmReceived -> {
                customer(); need(OrderStatus.DONE)
                if (o.log.any { it.type == LogType.RECEIVED_OK }) no("Bạn đã xác nhận rồi.")
                o.plus(entry(LogType.RECEIVED_OK))
            }
            is OrderAction.ReportIssue -> {
                customer(); need(OrderStatus.DONE)
                if (o.openIssue != null) no("Tiệm đang xử lý khiếu nại trước của bạn.")
                if (!o.canReportIssue(now)) no("Đã quá $ISSUE_HOURS giờ kể từ khi nhận bánh. Bạn gọi tiệm để được hỗ trợ.")
                words(a.text, "vấn đề của bánh", 5)
                o.plus(entry(LogType.ISSUE, a.text))
            }
            OrderAction.ConfirmRefund -> {
                customer()
                if (!o.refundUnseen) no("Chưa có khoản hoàn nào cần xác nhận.")
                o.plus(entry(LogType.REFUND_SEEN, "", o.refunded))
            }
            is OrderAction.Message -> { words(a.text, "lời nhắn", 1); o.spoken(by.side).plus(entry(LogType.MESSAGE, a.text)) }
            is OrderAction.NoteTalk -> {
                shop(); if (!o.needsQuote) no("Đơn này không cần ghi cuộc trao đổi."); need(OrderStatus.WAITING, OrderStatus.QUOTED)
                words(a.text, "điều hai bên đã thống nhất", 10)
                o.spoken(Side.SHOP).plus(entry(LogType.TALK_NOTE, "${a.channel}: ${a.text.trim()}"))
            }
            OrderAction.ConfirmTalk -> {
                customer(); if (o.openTalkNote == null) no("Không có nội dung nào cần xác nhận.")
                o.spoken(Side.CUSTOMER).plus(entry(LogType.TALK_OK))
            }
            OrderAction.WithdrawChange -> {
                shop(); if (o.proposal == null) no("Không có đề nghị đổi nào đang chờ.")
                o.copy(proposal = null).plus(entry(LogType.CHANGE_WITHDRAWN))
            }
            is OrderAction.RejectChange -> {
                customer(); if (o.proposal == null) no("Tiệm không có đề nghị đổi nào đang chờ.")
                o.copy(proposal = null).plus(entry(LogType.CHANGE_REJECTED, a.reason))
            }
            is OrderAction.AcceptChange -> {
                customer(); val p = o.proposal ?: no("Tiệm đã rút đề nghị này.")
                if (a.no != p.no) no("Tiệm vừa sửa đề nghị. Bạn xem lại rồi hãy đồng ý.")
                if (!o.canPropose) no("Đơn ${o.id} đang ở bước “${o.status.label}” nên không đổi phiếu được nữa.")
                val changed = o.copy(deal = p.deal, receiveAt = p.receiveAt, address = p.address, quoteItems = p.items, subtotal = p.subtotal,
                    shippingFee = p.shippingFee, total = p.total, quoteNote = p.note, quoteNo = p.no, proposal = null,
                    refundDue = (o.received - p.total).coerceAtLeast(0))
                val early = o.status == OrderStatus.AWAITING_DEPOSIT || o.status == OrderStatus.CONFIRMED
                changed.copy(status = if (!early) o.status else if (changed.depositMissing > 0) OrderStatus.AWAITING_DEPOSIT else OrderStatus.CONFIRMED)
                    .plus(entry(LogType.CHANGE_ACCEPTED, "Lần ${p.no}", p.total))
            }
        }
    }

    /** Đang chờ bên nào, mỗi bên cần làm gì. Dùng cho đầu trang đơn ở cả hai phía. */
    fun turn(o: Order, now: Long): Turn {
        fun shop(c: String, s: String) = Turn(Side.SHOP, c, s)
        fun cust(c: String, s: String) = Turn(Side.CUSTOMER, c, s)
        if (o.openIssue != null) return shop("Tiệm đang xem vấn đề bạn báo.", "Khách báo bánh có vấn đề, cần trả lời.")
        if (o.openCancelRequest != null) return shop("Tiệm đang xem yêu cầu hủy của bạn.", "Khách xin hủy đơn, cần trả lời.")
        if (o.refundLeft > 0) return shop("Tiệm cần hoàn cho bạn ${o.refundLeft.vnd()}.", "Cần hoàn cho khách ${o.refundLeft.vnd()}.")
        o.openTransfer?.let { t ->
            return shop("Tiệm đang đối chiếu khoản ${t.amount.vnd()} bạn đã chuyển.", "Khách báo đã chuyển ${t.amount.vnd()}, cần đối chiếu sao kê.")
        }
        o.proposal?.let { p -> return cust("Tiệm đề nghị đổi phiếu đã chốt, tổng mới ${p.total.vnd()}. Bạn đồng ý hoặc giữ phiếu cũ.", "Chờ khách trả lời đề nghị đổi phiếu.") }
        return when (o.status) {
            OrderStatus.WAITING -> when {
                !o.needsQuote -> shop("Tiệm chưa xác nhận. Đơn chỉ chắc chắn khi tiệm nhận đơn.", "Cần xem và xác nhận nhận đơn.")
                o.openTalkNote != null -> cust("Tiệm ghi lại điều đã trao đổi. Bạn xem đúng chưa rồi xác nhận.", "Chờ khách xác nhận nội dung đã trao đổi.")
                o.talkTurn == Side.CUSTOMER -> cust("Tiệm đang chờ bạn trả lời ở phần trao đổi bên dưới.", "Chờ khách trả lời.")
                o.talk < 2 -> shop(when (o.brief?.contact) {
                    ContactWay.CALL -> "Chờ tiệm gọi cho bạn để trao đổi về bánh."
                    ContactWay.ZALO -> "Chờ tiệm nhắn Zalo để trao đổi về bánh."
                    else -> "Chờ tiệm nhắn trong đơn này để trao đổi về bánh."
                }, "Cần ${o.brief?.contact?.doing ?: "liên lạc với khách"} để trao đổi trước khi gửi phiếu chốt.")
                else -> shop("Đã trao đổi. Chờ tiệm gửi phiếu chốt.", "Đã trao đổi. Gửi phiếu chốt để khách đồng ý.")
            }
            OrderStatus.QUOTED -> if (o.quoteUntil in 1 until now) shop("Phiếu chốt đã hết hạn, chờ tiệm gửi lại.", "Phiếu đã hết hạn, cần gửi lại nếu còn nhận làm.")
                else cust("Bạn xem phiếu chốt rồi đồng ý, đề nghị sửa hoặc từ chối.", "Đang chờ khách trả lời phiếu chốt.")
            OrderStatus.AWAITING_DEPOSIT -> cust("Bạn đặt cọc ${o.depositMissing.vnd()} để tiệm giữ lịch làm bánh.", "Chờ khách đặt cọc ${o.depositMissing.vnd()}.")
            OrderStatus.CONFIRMED -> shop("Tiệm đã nhận đơn và sẽ làm bánh kịp giờ hẹn.", "Đã chốt. Bấm bắt đầu khi thợ vào làm.")
            OrderStatus.IN_PROGRESS -> shop("Thợ bánh đang làm bánh của bạn.", "Đang làm. Báo xong khi bánh hoàn thiện.")
            OrderStatus.READY -> if (o.delivery == DeliveryMethod.SHIP) shop("Bánh đã xong, tiệm chuẩn bị giao.", "Bánh đã xong, cần giao đi.")
                else cust("Bánh đã xong, mời bạn qua tiệm nhận.", "Chờ khách qua lấy bánh.")
            OrderStatus.DELIVERING -> shop("Bánh đang trên đường tới bạn.", "Đang giao. Thu đủ tiền rồi hoàn tất đơn.")
            OrderStatus.DONE -> Turn(null, "Đơn đã hoàn thành.", "Đơn đã hoàn thành.")
            OrderStatus.CANCELLED -> Turn(null, "Đơn đã hủy.", "Đơn đã hủy.")
        }
    }
}

/** Dòng đầu tiên trong sổ ghi: khách gửi đơn và đồng ý điều khoản hiện hành. */
fun placedEntry(u: UserProfile, total: Long, now: Long = vn.nguyenbao.bakery.util.TimeUtil.now()) =
    LogEntry(now, LogType.PLACED, Side.CUSTOMER, u.uid, u.name.ifBlank { "Khách" }, "Đồng ý điều khoản bản ${Policies.VERSION}", total)
