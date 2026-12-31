package vn.nguyenbao.bakery.ui.notifications

import vn.nguyenbao.bakery.ui.orders.cakeName
import vn.nguyenbao.bakery.ui.orders.photoUrl
import vn.nguyenbao.bakery.util.TimeUtil
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.OrderFlow
import vn.nguyenbao.bakery.domain.model.LogType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository

/** Một dòng thông báo, dựng từ trạng thái hiện tại của một đơn. */
data class OrderNotice(val orderId: String, val title: String, val body: String, val time: Long, val needsAction: Boolean, val imageKey: String = "", val imageUrl: String = "")

/**
 * Thông báo của khách: mỗi đơn cho một dòng theo trạng thái mới nhất.
 * Việc cần khách làm (tiệm đã báo giá, chờ chốt) lên đầu, còn lại xếp mới nhất trước.
 */
class NotificationsViewModel(auth: AuthRepository, orders: OrderRepository) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    val notices: StateFlow<List<OrderNotice>> = auth.currentUser.flatMapLatest { u ->
        if (u == null) flowOf(emptyList()) else orders.ordersOf(u.uid).map { list -> list.map(::toNotice) }
    }.map { list -> list.sortedWith(compareByDescending<OrderNotice> { it.needsAction }.thenByDescending { it.time }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun toNotice(o: Order): OrderNotice {
        val name = o.cakeName
        val turn = OrderFlow.turn(o, TimeUtil.now())
        // Tiệm vừa nhắn thì hiện ngay lời nhắn; không thì nói đơn đang ở đâu và ai cần làm gì
        val said = o.log.lastOrNull()?.takeIf { it.type == LogType.MESSAGE && it.side == Side.SHOP }
        val title = when (o.status) {
            OrderStatus.WAITING -> if (o.needsQuote) "$name đang trao đổi" else "$name chờ tiệm xác nhận"
            OrderStatus.QUOTED -> "Phiếu chốt ${o.total.vnd()} đang chờ bạn"
            OrderStatus.AWAITING_DEPOSIT -> "$name chờ đặt cọc"
            OrderStatus.CONFIRMED -> "Tiệm đã nhận đơn $name"
            OrderStatus.IN_PROGRESS -> "$name đang được làm"
            OrderStatus.READY -> "$name đã làm xong"
            OrderStatus.DELIVERING -> "$name đang được giao"
            OrderStatus.DONE -> "$name đã tới tay bạn"
            OrderStatus.CANCELLED -> "$name đã hủy"
        }
        val body = when {
            said != null -> "Tiệm nhắn: ${said.text}"
            o.status == OrderStatus.CANCELLED && turn.waitingOn == null && o.cancelReason.isNotBlank() -> "Lý do: ${o.cancelReason}"
            turn.waitingOn != null || o.status.isActive -> turn.forCustomer
            // Xong hẳn rồi thì tiêu đề đã nói đủ, không lặp lại
            o.status == OrderStatus.DONE -> "Cảm ơn bạn đã đặt bánh ở tiệm."
            else -> ""
        }
        return OrderNotice(o.id, title, body, o.updatedAt, turn.waitingOn == Side.CUSTOMER || o.refundUnseen, o.imageKey, o.photoUrl)
    }
}
