package vn.nguyenbao.bakery.ui.admin

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import vn.nguyenbao.bakery.domain.model.LedgerRow
import vn.nguyenbao.bakery.domain.model.LogType
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.Period
import vn.nguyenbao.bakery.util.TimeUtil

/** Bọc ô và chặn công thức: ô bắt đầu bằng = + - @ do khách nhập có thể chạy lệnh khi mở bằng Excel. */
private fun cell(v: Any): String {
    val s = v.toString()
    val safe = if (v is String && s.firstOrNull() in setOf('=', '+', '-', '@')) "'$s" else s
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

private fun share(ctx: Context, name: String, title: String, header: List<String>, rows: List<List<Any>>) {
    val csv = buildString {
        append('\uFEFF') // BOM để Excel đọc đúng tiếng Việt
        appendLine(header.joinToString(",") { cell(it) })
        rows.forEach { r -> appendLine(r.joinToString(",") { cell(it) }) }
    }
    shareText(ctx, name, title, csv, "text/csv")
}

/** Ghi chuỗi ra file tạm rồi mở bảng chia sẻ của máy. */
fun shareText(ctx: Context, name: String, title: String, text: String, type: String) {
    val dir = File(ctx.cacheDir, "reports").apply { mkdirs() }
    val file = File(dir, name).apply { writeText(text, Charsets.UTF_8) }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        this.type = type; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }, title))
}

/** Xuất các đơn đặt trong khoảng ngày (mở bằng Excel/Google Sheets). */
fun shareOrdersCsv(ctx: Context, orders: List<Order>, p: Period) = share(ctx, "don-hang-${p.from}-${p.to}.csv", "Đơn hàng ${p.text}",
    listOf("Mã đơn", "Ngày đặt", "Giờ nhận", "Khách", "Số điện thoại", "Món", "Trạng thái", "Tiền bánh", "Phí giao", "Giảm", "Tổng", "Thanh toán", "Đã nhận", "Còn thu", "Phải hoàn", "Đã hoàn", "Lý do hủy"),
    orders.filter { it.createdAt in p }.sortedBy { it.createdAt }.map { o ->
        listOf(o.id, TimeUtil.receiveLabel(o.createdAt), TimeUtil.receiveLabel(o.receiveAt), o.customerName, o.customerPhone, o.summary, o.status.label,
            o.subtotal, o.shippingFee, o.discount, o.total, o.payment.label, o.received, o.due, o.refundDue, o.refunded, o.cancelReason)
    })

/** Xuất sổ thu chi trong khoảng ngày. */
fun shareLedgerCsv(ctx: Context, rows: List<LedgerRow>, p: Period) = share(ctx, "so-thu-chi-${p.from}-${p.to}.csv", "Sổ thu chi ${p.text}",
    listOf("Thời gian", "Mã đơn", "Khách", "Loại", "Số tiền", "Hình thức", "Mã giao dịch", "Người ghi", "Ghi chú"),
    rows.sortedBy { it.at }.map { r ->
        listOf(TimeUtil.receiveLabel(r.at), r.order.id, r.order.customerName, ledgerKind(r.type), r.amount, r.method?.label.orEmpty(), r.ref, r.by, r.note)
    })

fun ledgerKind(t: LogType) = when (t) { LogType.REFUND_OUT -> "Hoàn tiền"; LogType.MONEY_FIX -> "Sửa ghi nhầm"; else -> "Thu tiền" }
