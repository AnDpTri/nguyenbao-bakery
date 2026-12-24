package vn.nguyenbao.bakery.ui.admin

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.util.TimeUtil

/** Thống kê trong một khoảng ngày: doanh thu (đơn hoàn thành), số đơn, tỉ lệ hủy, món bán chạy. */
data class RangeStats(
    val label: String, val from: LocalDate, val to: LocalDate,
    val revenue: Long, val done: Int, val cancelled: Int, val total: Int, val top: List<TopItem>,
) {
    val avg get() = if (done == 0) 0 else revenue / done
    val cancelRate get() = if (total == 0) 0 else cancelled * 100 / total
}

val RangeLabels = listOf("7 ngày", "30 ngày", "Tháng này")

fun rangeStats(orders: List<Order>, range: Int, today: LocalDate = TimeUtil.today()): RangeStats {
    val from = when (range) { 0 -> today.minusDays(6); 1 -> today.minusDays(29); else -> today.withDayOfMonth(1) }
    fun inRange(t: Long) = t > 0 && TimeUtil.dateOf(t).let { !it.isBefore(from) && !it.isAfter(today) }
    val created = orders.filter { inRange(it.createdAt) }
    val done = orders.filter { it.status == OrderStatus.DONE && inRange(it.completedAt) }
    val top = done.flatMap { it.lines }.groupBy { it.name }
        .map { (n, ls) -> TopItem(n, ls.sumOf { it.quantity }, ls.sumOf { it.unitPrice * it.quantity }) }
        .sortedByDescending { it.quantity }.take(5)
    return RangeStats(RangeLabels[range], from, today, done.sumOf { it.total }, done.size,
        created.count { it.status == OrderStatus.CANCELLED }, created.size, top)
}

/** Xuất các đơn trong khoảng ngày ra file CSV (mở bằng Excel/Google Sheets) rồi mở bảng chia sẻ của máy. */
fun shareCsv(ctx: Context, orders: List<Order>, s: RangeStats) {
    fun esc(v: Any) = "\"" + v.toString().replace("\"", "\"\"") + "\""
    val rows = orders.filter { it.createdAt > 0 && TimeUtil.dateOf(it.createdAt).let { d -> !d.isBefore(s.from) && !d.isAfter(s.to) } }
        .sortedBy { it.createdAt }
    val csv = buildString {
        append('\uFEFF') // BOM để Excel đọc đúng tiếng Việt
        appendLine(listOf("Mã đơn", "Ngày đặt", "Khách", "Số điện thoại", "Món", "Trạng thái", "Tiền bánh", "Phí giao", "Giảm", "Tổng", "Thanh toán", "Đã cọc", "Đã thu đủ", "Lý do hủy").joinToString(",") { esc(it) })
        rows.forEach { o ->
            appendLine(listOf(o.id, TimeUtil.receiveLabel(o.createdAt), o.customerName, o.customerPhone, o.summary, o.status.label,
                o.subtotal, o.shippingFee, o.discount, o.total, o.payment.label, if (o.depositPaid) "Có" else "", if (o.paid) "Có" else "", o.cancelReason)
                .joinToString(",") { esc(it) })
        }
    }
    val dir = File(ctx.cacheDir, "reports").apply { mkdirs() }
    val file = File(dir, "don-hang-${s.from}-${s.to}.csv").apply { writeText(csv, Charsets.UTF_8) }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_SUBJECT, "Đơn hàng ${s.label}")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }, "Gửi file đơn hàng"))
}
