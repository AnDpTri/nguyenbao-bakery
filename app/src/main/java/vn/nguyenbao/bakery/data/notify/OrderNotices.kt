package vn.nguyenbao.bakery.data.notify

import vn.nguyenbao.bakery.domain.model.Contact
import vn.nguyenbao.bakery.domain.model.ContactWay
import vn.nguyenbao.bakery.util.TimeUtil
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.OrderFlow
import vn.nguyenbao.bakery.domain.model.LogType
import vn.nguyenbao.bakery.domain.model.LogEntry
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.vnd

/** Một thông báo cần hiện: [key] để gộp/không lặp, [orderId] để mở đúng đơn. */
data class Notice(val key: String, val orderId: String, val title: String, val body: String,
                  /** Màn cần mở khi chạm; rỗng là mở đơn */
                  val route: String = "")

/**
 * So đơn lần trước ([prev]: mã đơn → dấu của đơn, xem [mark]) với bây giờ, sinh thông báo cho phần thay đổi.
 * Lần đầu ([firstRun]) chỉ ghi nhận, không báo, để không dội hàng loạt thông báo cũ.
 * Hàm thuần, không phụ thuộc Android: kiểm thử được.
 */
object OrderNotices {
    /** Dấu để nhận ra đơn vừa đổi: trạng thái và số dòng trong sổ ghi */
    fun mark(o: Order) = "${o.status.name}#${o.log.size}"

    fun diff(prev: Map<String, String>, now: List<Order>, forStaff: Boolean, firstRun: Boolean = false): List<Notice> {
        if (firstRun) return emptyList()
        return now.mapNotNull { o ->
            val before = prev[o.id]
            val status = before?.substringBefore('#')
            if (status != o.status.name) (if (forStaff) staffNotice(o, status) else customerNotice(o, status))?.let { return@mapNotNull it }
            // Cùng trạng thái nhưng sổ ghi có dòng mới của bên kia: tiền, lời nhắn, khiếu nại
            val seen = before?.substringAfter('#', "")?.toIntOrNull() ?: return@mapNotNull null
            val other = if (forStaff) Side.CUSTOMER else Side.SHOP
            o.log.drop(seen).lastOrNull { it.side == other }?.let { e -> logNotice(o, e, o.log.size) }
        }
    }

    private fun logNotice(o: Order, e: LogEntry, no: Int): Notice? {
        val key = "log-${o.id}-$no"
        fun n(title: String, body: String) = Notice(key, o.id, title, body)
        return when (e.type) {
            LogType.MESSAGE -> n(if (e.side == Side.SHOP) "Tiệm nhắn về đơn #${o.id}" else "${o.customerName} nhắn về đơn #${o.id}", e.text)
            LogType.TALK_NOTE -> n("Tiệm ghi lại điều đã trao đổi, đơn #${o.id}", "Bạn xem đúng chưa rồi xác nhận: ${e.text}")
            LogType.TALK_OK -> n("${o.customerName} xác nhận nội dung trao đổi", "Đơn #${o.id}, gửi phiếu chốt được rồi")
            LogType.CHANGE_SENT -> n("Tiệm đề nghị đổi phiếu đơn #${o.id}", "Tổng mới ${e.amount.vnd()}. Phiếu cũ giữ nguyên tới khi bạn đồng ý")
            LogType.CHANGE_WITHDRAWN -> n("Tiệm rút đề nghị đổi phiếu", "Đơn #${o.id} giữ nguyên như đã chốt")
            LogType.CHANGE_ACCEPTED -> n("Khách đồng ý đổi phiếu #${o.id}", "Tổng mới ${e.amount.vnd()}")
            LogType.CHANGE_REJECTED -> n("Khách giữ phiếu cũ #${o.id}", e.text.ifBlank { "Làm theo phiếu đã chốt" })
            LogType.MONEY_IN -> n("Tiệm đã nhận ${e.amount.vnd()}", "Đơn #${o.id}" + if (o.due > 0) ", còn ${o.due.vnd()}" else ", đã trả đủ")
            LogType.TRANSFER_NOT_FOUND -> n("Tiệm chưa thấy tiền về, đơn #${o.id}", e.text)
            LogType.REFUND_OUT -> n("Tiệm báo đã hoàn ${e.amount.vnd()}", "Đơn #${o.id}, bạn kiểm tra rồi xác nhận giúp nhé")
            LogType.ISSUE_RESOLVED -> n("Tiệm trả lời khiếu nại đơn #${o.id}", e.text)
            LogType.MONEY_FIX -> n("Tiệm sửa khoản tiền ghi nhầm, đơn #${o.id}", e.text)
            LogType.TRANSFER_REPORTED -> n("Khách báo đã chuyển ${e.amount.vnd()}", "Đơn #${o.id}, mã ${e.ref}. Đối chiếu sao kê rồi ghi nhận")
            LogType.CANCEL_REQUEST -> n("Khách xin hủy đơn #${o.id}", e.text)
            LogType.ISSUE -> n("Khách báo bánh có vấn đề, đơn #${o.id}", e.text)
            else -> null
        }
    }

    private fun staffNotice(o: Order, before: String?): Notice? = when {
        before == null && o.log.firstOrNull()?.type == LogType.SHOP_OPENED -> null // tiệm vừa tự lập
        before == null && o.status == OrderStatus.WAITING -> Notice("new-${o.id}", o.id,
            if (o.needsQuote) "Khách hỏi đặt bánh #${o.id}" else "Đơn mới #${o.id}",
            "${o.customerName}: ${o.summary}" + if (o.total > 0) ", ${o.total.vnd()}" else "." + when (o.brief?.contact) { ContactWay.CALL -> " Khách muốn tiệm gọi điện"; ContactWay.ZALO -> " Khách muốn nhắn Zalo"; else -> " Khách chờ tiệm nhắn trong app" })
        before == OrderStatus.QUOTED.name && o.status == OrderStatus.WAITING -> Notice("change-${o.id}-${o.quoteNo}", o.id,
            "Khách muốn sửa phiếu #${o.id}", o.log.lastOrNull { it.type == LogType.QUOTE_CHANGE }?.text.orEmpty())
        before == OrderStatus.QUOTED.name && o.status.isAgreed -> Notice("accepted-${o.id}", o.id,
            "Khách đã đồng ý phiếu chốt #${o.id}", "${o.customerName} đồng ý ${o.total.vnd()}, chờ cọc ${o.deposit.vnd()}")
        o.status == OrderStatus.CANCELLED && o.cancelledBy == "customer" ->
            Notice("cancel-${o.id}", o.id, "Khách hủy đơn #${o.id}", o.cancelReason.ifBlank { "Không ghi lý do" })
        else -> null
    }

    private fun customerNotice(o: Order, before: String?): Notice? {
        // Đơn mới do chính khách đặt thì thôi; tiệm lập từ cuộc nhắn thì đơn hiện ra cùng phiếu chốt, phải báo
        if (before == null && o.status != OrderStatus.QUOTED) return null
        return when (o.status) {
            OrderStatus.QUOTED -> Notice("quote-${o.id}", o.id, "Phiếu chốt cho đơn #${o.id}", "${o.total.vnd()}, chạm để xem từng khoản và trả lời")
            OrderStatus.AWAITING_DEPOSIT -> if (before == OrderStatus.QUOTED.name) null // khách vừa tự đồng ý
                else Notice("deposit-${o.id}", o.id, "Tiệm nhận đơn #${o.id}, chờ bạn đặt cọc", "Cọc ${o.depositMissing.vnd()} để tiệm giữ lịch làm bánh")
            OrderStatus.CONFIRMED -> Notice("confirmed-${o.id}", o.id, "Tiệm đã nhận đơn #${o.id}",
                (if (o.received > 0) "Đã nhận ${o.received.vnd()}. " else "") + "Hẹn ${TimeUtil.receiveLabel(o.receiveAt)}")
            OrderStatus.IN_PROGRESS -> Notice("making-${o.id}", o.id, "Tiệm đang làm bánh cho bạn", "Đơn #${o.id}: ${o.summary}")
            OrderStatus.READY -> if (before == OrderStatus.DELIVERING.name) Notice("failed-${o.id}", o.id, "Chưa giao được bánh đơn #${o.id}",
                    o.log.lastOrNull { it.type == LogType.DELIVERY_FAILED }?.text.orEmpty().ifBlank { "Tiệm sẽ liên hệ để hẹn lại" })
                else Notice("ready-${o.id}", o.id, "Bánh đơn #${o.id} đã xong",
                    if (o.delivery == DeliveryMethod.SHIP) "Tiệm đang chuẩn bị giao tới bạn" else "Mời bạn qua tiệm nhận bánh")
            OrderStatus.DELIVERING -> Notice("shipping-${o.id}", o.id, "Bánh đang trên đường tới bạn", "Đơn #${o.id}, giữ điện thoại để nhận bánh nhé")
            OrderStatus.DONE -> Notice("done-${o.id}", o.id, "Đơn #${o.id} đã bàn giao", "Bạn xác nhận đã nhận đúng bánh, hoặc báo vấn đề trong ${OrderFlow.ISSUE_HOURS} giờ")
            OrderStatus.CANCELLED -> if (o.cancelledBy == "customer") null // khách tự hủy
                else Notice("rejected-${o.id}", o.id, "Tiệm hủy đơn #${o.id}", o.cancelReason.ifBlank { o.quoteNote }.ifBlank { "Bạn liên hệ tiệm để biết thêm" })
            else -> null
        }
    }
}

/** Tin mới trong mục Liên hệ. Dấu là số tin đã thấy của từng cuộc. */
object ContactNotices {
    fun mark(c: Contact) = c.messages.size.toString()
    fun diff(prev: Map<String, String>, now: List<Contact>, forStaff: Boolean, firstRun: Boolean = false): List<Notice> {
        // Lần đầu mở không dội tin cũ, nhưng người của tiệm phải biết ngay có ai đang chờ
        if (firstRun) return now.filter { forStaff && it.waitingSince > 0 }.sortedBy { it.waitingSince }.let { w ->
            if (w.isEmpty()) emptyList() else listOf(Notice("contact-wait", "", "${w.size} khách đang chờ tiệm trả lời", w.joinToString(", ") { it.name }, "admin/contact/${w[0].uid}"))
        }
        val other = if (forStaff) Side.CUSTOMER else Side.SHOP
        return now.mapNotNull { c ->
            c.messages.drop(prev[c.uid]?.toIntOrNull() ?: 0).lastOrNull { it.side == other }?.let {
                Notice("contact-${c.uid}-${c.messages.size}", "", if (forStaff) "${c.name} nhắn tiệm" else "Tiệm trả lời bạn", it.text, if (forStaff) "admin/contact/${c.uid}" else "chat") }
        }
    }
}
