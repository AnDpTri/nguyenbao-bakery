package vn.nguyenbao.bakery.ui.orders

import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.dealOf
import vn.nguyenbao.bakery.util.TimeUtil

/* Đơn trông thế nào với khách: tên bánh, tấm ảnh, đi tới đâu. */

/** Tên bánh để khách nhận ra ngay, thay cho mã đơn */
val Order.cakeName: String get() = when {
    lines.isNotEmpty() -> lines.first().let { it.name + if (it.quantity > 1) " ×${it.quantity}" else "" } + if (lines.size > 1) " và ${lines.size - 1} món khác" else ""
    custom != null -> "Bánh đặt riêng ${custom.size}"
    else -> dealOf(this).cake.ifBlank { "Bánh theo phiếu" }.let { if (it.length > 60) it.take(58).trimEnd(',', ' ') + "…" else it }
}
/** Ảnh khách gửi hoặc ảnh khách tạo thì hiện đúng tấm đó, không thì ảnh món */
val Order.photoUrl: String get() = custom?.let { it.referenceImageUrl.ifBlank { it.aiImageUrl } }.orEmpty()

/** Trạng thái nói theo phía khách */
val Order.stage: String get() = when (status) {
    OrderStatus.WAITING -> if (needsQuote) "Đang trao đổi với tiệm" else "Chờ tiệm xác nhận"
    OrderStatus.QUOTED -> "Phiếu chốt đang chờ bạn"; OrderStatus.AWAITING_DEPOSIT -> "Chờ bạn đặt cọc"; OrderStatus.CONFIRMED -> "Tiệm đã nhận đơn"
    OrderStatus.IN_PROGRESS -> "Tiệm đang làm bánh"; OrderStatus.READY -> "Bánh đã làm xong"; else -> status.label
}

val Order.progress: Float get() = when (status) {
    OrderStatus.WAITING -> if (talk >= 2) 0.6f else 0.35f
    OrderStatus.QUOTED -> 0.7f; OrderStatus.AWAITING_DEPOSIT -> 0.85f; OrderStatus.CONFIRMED -> 1f; OrderStatus.IN_PROGRESS -> 1.5f
    OrderStatus.READY -> 2f; OrderStatus.DELIVERING -> 2.5f; OrderStatus.DONE -> 3f; OrderStatus.CANCELLED -> 0f
}

/** "Vừa xong", "5 phút trước", "Hôm qua", "24/12" */
fun ago(at: Long, now: Long = TimeUtil.now()): String {
    val mins = (now - at) / 60_000; val days = java.time.temporal.ChronoUnit.DAYS.between(TimeUtil.dateOf(at), TimeUtil.dateOf(now))
    return when { mins < 1 -> "Vừa xong"; mins < 60 -> "$mins phút trước"; days == 0L -> "${mins / 60} giờ trước"; days == 1L -> "Hôm qua, ${TimeUtil.timeLabel(at)}"; else -> TimeUtil.shortDate(at) }
}
