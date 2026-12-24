package vn.nguyenbao.bakery.data.notify

import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.vnd

/** Một thông báo cần hiện: [key] để gộp/không lặp, [orderId] để mở đúng đơn. */
data class Notice(val key: String, val orderId: String, val title: String, val body: String)

/**
 * So trạng thái đơn lần trước ([prev]: mã đơn → trạng thái) với bây giờ, sinh thông báo cho phần thay đổi.
 * Lần đầu ([firstRun]) chỉ ghi nhận, không báo, để không dội hàng loạt thông báo cũ.
 * Hàm thuần, không phụ thuộc Android: kiểm thử được.
 */
object OrderNotices {
    fun diff(prev: Map<String, String>, now: List<Order>, forStaff: Boolean, firstRun: Boolean = false): List<Notice> {
        if (firstRun) return emptyList()
        return now.mapNotNull { o ->
            val before = prev[o.id]
            if (before == o.status.name) return@mapNotNull null
            if (forStaff) staffNotice(o, before) else customerNotice(o, before)
        }
    }

    private fun staffNotice(o: Order, before: String?): Notice? = when {
        before == null && o.status == OrderStatus.WAITING -> Notice("new-${o.id}", o.id,
            if (o.isCustom) "Yêu cầu đặt riêng mới #${o.id}" else "Đơn mới #${o.id}",
            "${o.customerName} · ${o.summary}" + if (o.total > 0) " · ${o.total.vnd()}" else " · cần báo giá")
        before == OrderStatus.QUOTED.name && o.status == OrderStatus.IN_PROGRESS -> Notice("accepted-${o.id}", o.id,
            "Khách đã chốt giá #${o.id}", "${o.customerName} đồng ý ${o.total.vnd()}, bắt đầu làm bánh nhé")
        o.status == OrderStatus.CANCELLED && o.cancelledBy == "customer" ->
            Notice("cancel-${o.id}", o.id, "Khách hủy đơn #${o.id}", o.cancelReason.ifBlank { "Không ghi lý do" })
        else -> null
    }

    private fun customerNotice(o: Order, before: String?): Notice? {
        if (before == null) return null // đơn mới do chính khách đặt
        return when (o.status) {
            OrderStatus.QUOTED -> Notice("quote-${o.id}", o.id, "Tiệm đã báo giá đơn #${o.id}", "${o.total.vnd()} · chạm để xem và chốt giá")
            OrderStatus.IN_PROGRESS -> Notice("making-${o.id}", o.id, "Tiệm đang làm bánh cho bạn", "Đơn #${o.id} · ${o.summary}")
            OrderStatus.READY -> Notice("ready-${o.id}", o.id, "Bánh đơn #${o.id} đã xong",
                if (o.delivery == DeliveryMethod.SHIP) "Tiệm đang chuẩn bị giao tới bạn" else "Mời bạn qua tiệm nhận bánh")
            OrderStatus.DELIVERING -> Notice("shipping-${o.id}", o.id, "Bánh đang trên đường tới bạn", "Đơn #${o.id} · giữ điện thoại để nhận bánh nhé")
            OrderStatus.DONE -> Notice("done-${o.id}", o.id, "Cảm ơn bạn đã đặt bánh", "Đánh giá bánh đơn #${o.id} giúp tiệm nhé")
            OrderStatus.CANCELLED -> if (o.cancelledBy == "customer") null // khách tự hủy
                else Notice("rejected-${o.id}", o.id, "Tiệm không nhận được đơn #${o.id}", o.cancelReason.ifBlank { o.quoteNote }.ifBlank { "Bạn liên hệ tiệm để biết thêm" })
            else -> null
        }
    }
}
