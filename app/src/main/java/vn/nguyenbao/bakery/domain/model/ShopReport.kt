package vn.nguyenbao.bakery.domain.model

import java.time.LocalDate
import vn.nguyenbao.bakery.util.TimeUtil

/** Một dòng thu/chi, lấy thẳng từ sổ ghi của đơn. [amount] âm là tiền ra. */
data class LedgerRow(val at: Long, val order: Order, val type: LogType, val amount: Long, val method: MoneyMethod?, val ref: String, val by: String, val note: String = "")

data class Period(val label: String, val from: LocalDate, val to: LocalDate) {
    val days get() = (to.toEpochDay() - from.toEpochDay() + 1).toInt()
    operator fun contains(at: Long) = at > 0 && TimeUtil.dateOf(at).let { it in from..to }
    val previous get() = Period("kỳ trước", from.minusDays(days.toLong()), from.minusDays(1))
    val text get() = if (from == to) TimeUtil.shortDate(from) else "${TimeUtil.shortDate(from)} – ${TimeUtil.shortDate(to)}"

    companion object {
        val labels = listOf("Hôm nay", "7 ngày", "30 ngày", "Tháng")
        fun of(i: Int, today: LocalDate): Period = when (i) {
            0 -> Period(labels[0], today, today); 1 -> Period(labels[1], today.minusDays(6), today)
            2 -> Period(labels[2], today.minusDays(29), today); else -> Period(labels[3], today.withDayOfMonth(1), today)
        }
    }
}

data class SoldItem(val name: String, val quantity: Int, val value: Long)

/** Số liệu một kỳ. Mọi con số đều kèm danh sách nguồn để bấm vào kiểm tra lại. */
data class PeriodReport(
    val period: Period,
    val rows: List<LedgerRow>,
    val done: List<Order>,
    val placed: List<Order>,
    val cancelled: List<Order>,
    val top: List<SoldItem>,
    val byDay: List<Pair<LocalDate, Long>>,
) {
    /** Thực nhận = tiền vào − sửa nhầm − tiền hoàn */
    val net get() = rows.sumOf { it.amount }
    val moneyIn get() = rows.filter { it.type != LogType.REFUND_OUT }.sumOf { it.amount }
    val refunds get() = -rows.filter { it.type == LogType.REFUND_OUT }.sumOf { it.amount }
    val cash get() = rows.filter { it.method == MoneyMethod.CASH }.sumOf { it.amount }
    val transfer get() = rows.filter { it.method == MoneyMethod.TRANSFER }.sumOf { it.amount }
    /** Dòng không ghi hình thức: sửa nhầm hoặc đơn từ bản cũ */
    val other get() = net - cash - transfer
    val doneValue get() = done.sumOf { it.total }
}

/** Nhóm việc cần làm. [key] cũng là bộ lọc ở trang Đơn hàng. */
enum class OrderFilter(val label: String) {
    TODO("Cần xử lý"), CONFIRM("Chờ xác nhận"), TALK("Cần trao đổi"), QUOTE("Cần gửi phiếu chốt"), CHECK_MONEY("Cần đối chiếu tiền"), REPLY("Khách chờ trả lời"),
    REFUND("Cần hoàn tiền"), LATE("Quá giờ hẹn"), WAIT_CUSTOMER("Chờ khách"), DEPOSIT("Chờ đặt cọc"), EXPIRING("Phiếu sắp hết hạn"), AGREED("Đã nhận đơn"), MAKING("Đang làm"),
    HANDOVER("Chờ giao"), DEBT("Còn phải thu"), DONE("Hoàn thành"), CANCELLED("Đã hủy"), ALL("Tất cả");

    fun match(o: Order, now: Long): Boolean = when (this) {
        TODO -> listOf(CONFIRM, TALK, QUOTE, CHECK_MONEY, REPLY, REFUND, LATE).any { it.match(o, now) }
        CONFIRM -> o.status == OrderStatus.WAITING && !o.needsQuote
        TALK -> o.shopTalks && o.talk < 2
        QUOTE -> o.needsQuote && (o.shopTalks && o.talk >= 2 || o.status == OrderStatus.QUOTED && o.quoteUntil in 1 until now)
        CHECK_MONEY -> o.openTransfer != null
        REPLY -> o.unanswered != null && !o.shopTalks || o.openIssue != null || o.openCancelRequest != null
        REFUND -> o.refundLeft > 0
        LATE -> o.status.isAgreed && o.receiveAt in 1 until now
        WAIT_CUSTOMER -> o.customerTalks || o.proposal != null || o.status == OrderStatus.QUOTED && !QUOTE.match(o, now) || o.status == OrderStatus.AWAITING_DEPOSIT && o.openTransfer == null
        DEPOSIT -> o.status == OrderStatus.AWAITING_DEPOSIT && o.openTransfer == null
        EXPIRING -> o.status == OrderStatus.QUOTED && o.quoteUntil in now..now + SalesInsights.EXPIRING_HOURS * 3_600_000
        AGREED -> o.status == OrderStatus.CONFIRMED
        MAKING -> o.status == OrderStatus.IN_PROGRESS
        HANDOVER -> o.status == OrderStatus.READY || o.status == OrderStatus.DELIVERING
        DEBT -> o.status.isAgreed && o.due > 0
        DONE -> o.status == OrderStatus.DONE
        CANCELLED -> o.status == OrderStatus.CANCELLED
        ALL -> true
    }

    companion object {
        /** Các nhóm hiện ở đầu trang tổng quan, việc gấp trước */
        val tasks = listOf(LATE, REPLY, CHECK_MONEY, REFUND, TALK, QUOTE, CONFIRM)
        val tabs = listOf(TODO, WAIT_CUSTOMER, AGREED, MAKING, HANDOVER, DONE, CANCELLED, ALL)
    }
}

object ShopReport {
    /** Sổ thu chi của mọi đơn, mới nhất trước. Đơn từ bản cũ chỉ có số tổng thì lấy thời điểm hoàn thành. */
    fun ledger(orders: List<Order>): List<LedgerRow> = orders.flatMap { o ->
        val rows = o.log.mapNotNull { e ->
            when (e.type) {
                LogType.MONEY_IN, LogType.MONEY_FIX -> LedgerRow(e.at, o, e.type, e.amount, e.method, e.ref, e.name, e.text)
                LogType.REFUND_OUT -> LedgerRow(e.at, o, e.type, -e.amount, e.method, e.ref, e.name, e.text)
                else -> null
            }
        }
        val old = o.received - rows.filter { it.type != LogType.REFUND_OUT }.sumOf { it.amount }
        if (old == 0L) rows else rows + LedgerRow(if (o.completedAt > 0) o.completedAt else o.createdAt, o, LogType.MONEY_IN, old, null, "", "Bản cũ", "Ghi từ trước khi có sổ thu chi")
    }.sortedByDescending { it.at }

    fun report(orders: List<Order>, p: Period, ledger: List<LedgerRow> = ledger(orders)): PeriodReport {
        val rows = ledger.filter { it.at in p }
        val done = orders.filter { it.status == OrderStatus.DONE && it.completedAt in p }
        val perDay = rows.groupBy { TimeUtil.dateOf(it.at) }.mapValues { (_, r) -> r.sumOf { it.amount } }
        val top = done.flatMap { o -> o.lines.map { o to it } }.groupBy { it.second.name }
            .map { (n, l) -> SoldItem(n, l.sumOf { it.second.quantity }, l.sumOf { (o, line) -> o.lineSales(line) }) }
            .sortedWith(compareByDescending<SoldItem> { it.quantity }.thenByDescending { it.value }).take(5)
        val placed = orders.filter { it.createdAt in p }
        return PeriodReport(p, rows, done, placed, placed.filter { it.status == OrderStatus.CANCELLED }, top,
            (0 until p.days).map { p.from.plusDays(it.toLong()) }.map { it to (perDay[it] ?: 0L) })
    }

    /** Số đã bán của từng món từ đơn hoàn thành trong [days] ngày gần đây */
    fun sold(orders: List<Order>, days: Long, today: LocalDate = TimeUtil.today()): Map<String, Int> =
        orders.filter { it.status == OrderStatus.DONE && it.completedAt in Period("", today.minusDays(days - 1), today) }
            .flatMap { it.lines }.groupBy { it.productId }.mapValues { (_, l) -> l.sumOf { it.quantity } }
}
