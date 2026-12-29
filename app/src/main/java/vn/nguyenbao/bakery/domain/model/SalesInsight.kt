package vn.nguyenbao.bakery.domain.model

import java.time.LocalDate
import vn.nguyenbao.bakery.util.TimeUtil

/** Lý do mất đơn: bao nhiêu đơn, tổng tiền không thu được. */
data class LostReason(val reason: String, val byShop: Boolean, val count: Int, val value: Long)

/** Khách đã đặt bánh vào dịp này năm trước và đồng ý được nhắc. */
data class Remind(val order: Order, val date: LocalDate, val daysLeft: Int, val user: UserProfile)

data class VoucherUse(val title: String, val orders: Int, val value: Long)

/** Lãi gộp ước tính của một món từ đơn hoàn thành. */
data class ProductProfit(val product: Product, val quantity: Int, val sales: Long, val profit: Long)

/** Ngày sắp tới có món gần hoặc đã đủ sức làm. */
data class DayLoad(val product: Product, val date: LocalDate, val booked: Int)

/**
 * Ba câu hỏi của chủ tiệm: đơn nào sắp mất, tiền đang kẹt ở đâu, bán thêm được cho ai.
 * Mỗi nhóm giữ nguyên danh sách nguồn để bấm vào là tới đúng đơn, đúng món. Không có đủ dữ liệu thì để null, không đoán.
 */
data class SalesInsight(
    val confirm: List<Order> = emptyList(),
    /** Bánh kem mới hỏi, tiệm chưa liên lạc */
    val talk: List<Order> = emptyList(),
    val quote: List<Order> = emptyList(),
    val reply: List<Order> = emptyList(),
    val late: List<Order> = emptyList(),
    /** Phiếu chốt đang chờ khách, còn dưới [SalesInsights.EXPIRING_HOURS] giờ là hết hạn */
    val expiring: List<Order> = emptyList(),
    /** Phiếu chốt gửi trong 30 ngày: đã gửi, khách đồng ý, đã mất */
    val quotesSent: Int = 0, val quotesWon: Int = 0, val quotesLost: Int = 0,
    /** Khách chờ bao lâu từ lúc gửi tới lúc tiệm trả lời lần đầu (trung vị, mili giây); null khi dưới 5 đơn */
    val replyTime: Long? = null, val replyCount: Int = 0,
    val lost: List<LostReason> = emptyList(),
    // Tiền kẹt
    val deposit: List<Order> = emptyList(),
    val check: List<Order> = emptyList(),
    val refund: List<Order> = emptyList(),
    val debt: List<Order> = emptyList(),
    val thin: List<Pair<Product, Int>> = emptyList(),
    val noCost: Int = 0,
    // Bán thêm
    val remind: List<Remind> = emptyList(),
    val remindBlocked: Int = 0,
    val vouchers: List<VoucherUse> = emptyList(),
    val profit: List<ProductProfit> = emptyList(),
    val unsold: List<Product> = emptyList(),
    val load: List<DayLoad> = emptyList(),
)

object SalesInsights {
    const val EXPIRING_HOURS = 6L
    /** Dưới mức này coi là lãi mỏng (%), tiệm tự đánh giá lại theo chi phí thật */
    const val THIN_MARGIN = 30
    const val REMIND_DAYS = 21L
    private const val HOUR = 3_600_000L

    /** Khách bắt đầu chờ tiệm từ lúc nào */
    fun waitingSince(o: Order): Long = when {
        o.status == OrderStatus.QUOTED && o.quoteUntil > 0 -> o.quoteUntil
        else -> o.log.lastOrNull { it.side == Side.CUSTOMER }?.at ?: o.createdAt
    }

    fun build(orders: List<Order>, products: List<Product>, costs: Map<String, Long>, users: List<UserProfile>, now: Long): SalesInsight {
        val today = TimeUtil.dateOf(now)
        val month = Period("", today.minusDays(29), today)
        fun pick(f: OrderFilter) = orders.filter { f.match(it, now) }

        val quoted = orders.filter { o -> o.log.any { it.type == LogType.QUOTE_SENT && it.at in month } }
        val won = quoted.count { o -> o.log.any { it.type == LogType.QUOTE_ACCEPTED } }
        val replies = orders.filter { it.createdAt in month }.mapNotNull { o ->
            o.log.firstOrNull { it.side == Side.SHOP }?.let { it.at - o.createdAt }
        }.sorted()
        val lost = orders.filter { o -> o.status == OrderStatus.CANCELLED && (o.log.lastOrNull { it.type == LogType.CANCELLED || it.type == LogType.QUOTE_DECLINED }?.at ?: o.createdAt) in month }
            .groupBy { (it.cancelledBy == Side.SHOP.key) to it.cancelReason.trim().ifBlank { "Không ghi lý do" } }
            .map { (k, l) -> LostReason(k.second, k.first, l.size, l.sumOf { it.worth }) }
            .sortedWith(compareByDescending<LostReason> { it.count }.thenByDescending { it.value })

        val selling = products.filter { it.status == ProductStatus.SELLING }
        val thin = selling.mapNotNull { p -> ProductRules.margin(p.price, costs[p.id] ?: 0)?.takeIf { it < THIN_MARGIN }?.let { p to it } }.sortedBy { it.second }

        // Dịp năm trước rơi vào 3 tuần tới; khách đang có đơn thì khỏi nhắc
        val busy = orders.filter { it.status.isActive }.map { it.userId }.toSet()
        val byUid = users.associateBy { it.uid }
        val due = orders.filter { it.status == OrderStatus.DONE && it.receiveAt > 0 && it.userId !in busy }
            .map { it to TimeUtil.dateOf(it.receiveAt).plusYears(1) }
            .filter { (_, d) -> !d.isBefore(today) && !d.isAfter(today.plusDays(REMIND_DAYS)) }
            .groupBy { it.first.userId }.values.map { l -> l.minBy { it.second } }.sortedBy { it.second }
        val remind = due.mapNotNull { (o, d) ->
            byUid[o.userId]?.takeIf { it.remindOk && !it.blocked }?.let { Remind(o, d, (d.toEpochDay() - today.toEpochDay()).toInt(), it) }
        }

        val done = orders.filter { it.status == OrderStatus.DONE && it.completedAt in month }
        val vouchers = done.mapNotNull { o -> o.note.substringAfterLast("Voucher: ", "").substringBefore(" · ").trim().takeIf { it.isNotBlank() && (o.discount > 0 || o.needsQuote) }?.let { it to o } }
            .groupBy({ it.first }, { it.second }).map { (t, l) -> VoucherUse(t, l.size, l.sumOf { it.total }) }.sortedByDescending { it.orders }
        val lines = done.flatMap { o -> o.lines.map { o to it } }.groupBy { it.second.productId }
        val profit = products.mapNotNull { p ->
            val cost = costs[p.id] ?: 0; val ls = lines[p.id]
            if (cost <= 0 || p.price <= 0 || ls == null) null
            else {
                val sales = ls.sumOf { (o, l) -> o.lineSales(l) }
                // Bánh cỡ lớn tốn hơn: coi giá vốn tăng cùng tỉ lệ với giá bán
                ProductProfit(p, ls.sumOf { it.second.quantity }, sales, sales - sales * cost / p.price)
            }
        }.sortedByDescending { it.profit }
        val old = now - 30 * 24 * HOUR
        val load = products.filter { it.dailyLimit > 0 && it.status == ProductStatus.SELLING }.flatMap { p ->
            (0L..6L).map { today.plusDays(it) }.map { DayLoad(p, it, ProductRules.booked(orders, p.id, it)) }
        }.filter { it.booked * 10 >= it.product.dailyLimit * 8 }.sortedBy { it.date }

        return SalesInsight(
            confirm = pick(OrderFilter.CONFIRM), talk = pick(OrderFilter.TALK), quote = pick(OrderFilter.QUOTE), reply = pick(OrderFilter.REPLY), late = pick(OrderFilter.LATE),
            expiring = orders.filter { it.status == OrderStatus.QUOTED && it.quoteUntil in now..now + EXPIRING_HOURS * HOUR },
            quotesSent = quoted.size, quotesWon = won, quotesLost = quoted.count { o -> o.status == OrderStatus.CANCELLED && o.log.none { it.type == LogType.QUOTE_ACCEPTED } },
            replyTime = if (replies.size < 5) null else replies[replies.size / 2], replyCount = replies.size, lost = lost,
            deposit = orders.filter { it.status == OrderStatus.AWAITING_DEPOSIT && it.openTransfer == null }, check = pick(OrderFilter.CHECK_MONEY), refund = pick(OrderFilter.REFUND),
            debt = pick(OrderFilter.DEBT), thin = thin, noCost = selling.count { !it.needsTalk && (costs[it.id] ?: 0) <= 0 },
            remind = remind, remindBlocked = due.size - remind.size, vouchers = vouchers, profit = profit,
            unsold = selling.filter { it.id !in lines && it.createdAt < old }, load = load,
        )
    }

    /** Lời nhắn soạn sẵn, chủ tiệm sửa trước khi gửi */
    fun remindText(r: Remind) = "Chào ${r.user.shortName}, ngày ${TimeUtil.shortDate(TimeUtil.dateOf(r.order.receiveAt))} năm ngoái tiệm Nguyên Bảo có làm ${r.order.summary} cho mình. " +
        "Năm nay cần bánh cho dịp này, mình nhắn tiệm để giữ lịch nhé."

    fun span(ms: Long): String { val m = (ms / 60_000).coerceAtLeast(0); return when { m < 60 -> "$m phút"; m < 48 * 60 -> "${m / 60} giờ"; else -> "${m / 1440} ngày" } }
}
