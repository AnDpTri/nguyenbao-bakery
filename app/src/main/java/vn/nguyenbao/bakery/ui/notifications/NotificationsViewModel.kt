package vn.nguyenbao.bakery.ui.notifications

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
data class OrderNotice(val orderId: String, val title: String, val body: String, val time: Long, val needsAction: Boolean)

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
        val code = "#${o.id}"
        val time = if (o.completedAt > 0) o.completedAt else o.createdAt
        return when (o.status) {
            OrderStatus.WAITING -> OrderNotice(o.id, "Tiệm đã nhận đơn $code",
                if (o.isCustom) "Thợ bánh đang xem yêu cầu và sẽ báo giá trong 30 phút." else "Tiệm đang xác nhận đơn của bạn.", time, false)
            OrderStatus.QUOTED -> OrderNotice(o.id, "Tiệm đã báo giá $code: ${o.total.vnd()}",
                "Bấm để xem và chốt giá, tiệm bắt đầu làm ngay sau khi bạn đồng ý.", time, true)
            OrderStatus.IN_PROGRESS -> OrderNotice(o.id, "Đơn $code đang được làm", "Thợ bánh đã bắt đầu làm bánh cho bạn.", time, false)
            OrderStatus.READY -> OrderNotice(o.id, "Đơn $code đã làm xong",
                if (o.delivery == DeliveryMethod.SHIP) "Bánh sẽ được giao tới địa chỉ của bạn." else "Bánh đã sẵn sàng, mời bạn ghé tiệm nhận.", time, false)
            OrderStatus.DELIVERING -> OrderNotice(o.id, "Đơn $code đang được giao", "Bánh đang trên đường tới bạn, giữ điện thoại để nhận bánh nhé.", time, false)
            OrderStatus.DONE -> OrderNotice(o.id, "Đơn $code đã hoàn thành", "Cảm ơn bạn đã đặt bánh ở Nguyên Bảo.", time, false)
            OrderStatus.CANCELLED -> OrderNotice(o.id, "Đơn $code đã hủy", o.note.ifBlank { "Đơn không còn hiệu lực." }, time, false)
        }
    }
}
