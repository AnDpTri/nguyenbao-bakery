package vn.nguyenbao.bakery.ui.orders

import vn.nguyenbao.bakery.domain.repository.ReviewRepository

import vn.nguyenbao.bakery.domain.model.ShopConfig

import vn.nguyenbao.bakery.data.local.CartRepository

import androidx.compose.foundation.lazy.itemsIndexed
import vn.nguyenbao.bakery.ui.components.appearIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.ui.common.UiMessages
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ellipsis
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.StatusBadge
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.Thumb
import vn.nguyenbao.bakery.ui.components.UnderlineTabs
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

@OptIn(ExperimentalCoroutinesApi::class)
class OrdersViewModel(private val auth: AuthRepository, private val orders: OrderRepository, private val cart: CartRepository,
                      private val reviews: ReviewRepository) : ViewModel() {
    val list = auth.currentUser.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else orders.ordersOf(u.uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    var tab by mutableIntStateOf(0)
    var expanded by mutableStateOf<String?>(null)
    var busy by mutableStateOf<String?>(null); private set
    val messages = UiMessages()

    fun respond(id: String, accept: Boolean) = act(id, if (accept) "Đã chốt giá · tiệm bắt đầu làm bánh" else "Đã từ chối báo giá") {
        orders.respondToQuote(id, accept)
    }

    fun cancel(id: String, reason: String) = act(id, "Đã hủy đơn $id") { orders.cancelByCustomer(id, reason) }

    /** Mã các đơn đã đánh giá (ẩn nút Đánh giá) */
    val reviewed = auth.currentUser.flatMapLatest { u -> if (u == null) flowOf(emptySet()) else reviews.reviewedBy(u.uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    fun review(o: Order, stars: Int, comment: String) {
        val u = auth.currentUser.value ?: return
        act(o.id, "Cảm ơn bạn đã đánh giá") { reviews.submit(o, u, stars, comment) }
    }

    /** Đặt lại đơn cũ: đưa các món (đúng cỡ, số lượng, chữ trên bánh) vào giỏ, khách xem lại rồi đặt. */
    fun reorder(o: Order, onDone: () -> Unit) {
        o.lines.forEach { l ->
            // đơn mới lưu sẵn cỡ và phụ kiện; đơn cũ thì đoán cỡ từ chữ tùy chọn
            val size = if (l.sizeIndex > 0 || l.addonIds.isNotEmpty()) l.sizeIndex
                else ShopConfig.sizes.indexOfFirst { l.option.contains(it.label) }.coerceAtLeast(0)
            val flavor = ShopConfig.flavors.indexOfFirst { l.option.contains(it) }.coerceAtLeast(0)
            cart.add(l.productId, size, flavor, l.addonIds, l.quantity, l.cakeText)
        }
        messages.show("Đã thêm ${o.lines.sumOf { it.quantity }} món vào giỏ")
        onDone()
    }

    private fun act(id: String, ok: String, block: suspend () -> Result<Unit>) {
        busy = id
        viewModelScope.launch {
            block().onSuccess { messages.show(ok) }.onFailure { messages.show(it.message ?: "Có lỗi xảy ra") }
            busy = null
        }
    }
}
