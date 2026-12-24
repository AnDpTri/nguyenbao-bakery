package vn.nguyenbao.bakery.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.ui.common.UiMessages
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.Chip
import vn.nguyenbao.bakery.ui.components.ChipFlow
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.StatusBadge
import vn.nguyenbao.bakery.ui.components.Thumb
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

class AdminOrdersViewModel(private val orders: OrderRepository) : ViewModel() {
    val all = orders.allOrders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    var tab by mutableIntStateOf(0)
    val quoteDrafts = mutableStateMapOf<String, String>()
    val quoteNotes = mutableStateMapOf<String, String>()
    var busy by mutableStateOf<String?>(null); private set
    var rejecting by mutableStateOf<Order?>(null)
    /** Tìm đơn theo mã, tên hoặc số điện thoại khách (tìm trên mọi tab) */
    var query by mutableStateOf("")

    fun matches(o: Order): Boolean {
        val q = query.trim().lowercase().removePrefix("#")
        if (q.isEmpty()) return true
        val digits = q.filter(Char::isDigit)
        return o.id.lowercase().contains(q) || o.customerName.lowercase().contains(q) ||
            (digits.length >= 3 && o.customerPhone.filter(Char::isDigit).contains(digits))
    }

    /** Đánh dấu tiền: đã nhận cọc / đã thu đủ (bỏ chọn được nếu bấm nhầm) */
    fun setPaid(o: Order, deposit: Boolean, paid: Boolean) =
        act(o.id, when { paid -> "${o.id}: đã thu đủ tiền"; deposit -> "${o.id}: đã nhận cọc"; else -> "${o.id}: bỏ đánh dấu tiền" }) {
            orders.setPaid(o.id, deposit, paid)
        }
    val messages = UiMessages()

    fun sendQuote(o: Order) {
        val price = quoteDrafts[o.id].orEmpty().filter(Char::isDigit).toLongOrNull() ?: 0
        if (price < 50_000) { messages.show("Nhập giá báo hợp lệ (từ 50.000đ)"); return }
        act(o.id, "Đã gửi báo giá ${price.vnd()} cho ${o.customerName}") { orders.sendQuote(o.id, price, quoteNotes[o.id].orEmpty()) }
    }

    fun advance(o: Order) {
        val next = when (o.status) { OrderStatus.WAITING -> "Đã nhận đơn, bắt đầu làm"; OrderStatus.IN_PROGRESS -> "Đã báo làm xong"
            OrderStatus.READY -> if (o.delivery == DeliveryMethod.SHIP) "Đang giao cho khách" else "Đã hoàn thành"; else -> "Đã hoàn thành" }
        act(o.id, "${o.id}: $next") { orders.advance(o.id) }
    }

    fun reject(o: Order, reason: String) {
        rejecting = null
        act(o.id, "${o.id}: đã từ chối") { orders.reject(o.id, reason.ifBlank { "Tiệm không nhận được đơn này" }) }
    }

    private fun act(id: String, ok: String, block: suspend () -> Result<Unit>) {
        busy = id
        viewModelScope.launch {
            block().onSuccess { messages.show(ok) }.onFailure { messages.show(it.message ?: "Có lỗi xảy ra") }
            busy = null
        }
    }

    companion object {
        val tabs = listOf("Chờ xử lý", "Đang làm", "Sẵn sàng", "Đang giao", "Đã xong")
        fun inTab(o: Order, tab: Int) = when (tab) {
            0 -> o.status == OrderStatus.WAITING || o.status == OrderStatus.QUOTED
            1 -> o.status == OrderStatus.IN_PROGRESS
            2 -> o.status == OrderStatus.READY
            3 -> o.status == OrderStatus.DELIVERING
            else -> !o.status.isActive
        }
    }
}
