package vn.nguyenbao.bakery.ui.orders

import vn.nguyenbao.bakery.util.TimeUtil
import vn.nguyenbao.bakery.domain.model.ShopDraft
import vn.nguyenbao.bakery.domain.model.SlipReader
import vn.nguyenbao.bakery.domain.model.SlipReady
import vn.nguyenbao.bakery.domain.repository.AdvisorRepository
import vn.nguyenbao.bakery.domain.model.Product
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.local.CartRepository
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderAction
import vn.nguyenbao.bakery.domain.model.ProductRules
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.domain.repository.ReviewRepository
import vn.nguyenbao.bakery.ui.common.UiMessages

data class OrderDetailState(val loading: Boolean = true, val order: Order? = null, val me: UserProfile? = null,
                            val reviewed: Boolean = true, val overLimit: List<String> = emptyList(), val products: List<Product> = emptyList())

/** Chi tiết một đơn, dùng chung cho khách và tiệm. Quyền và bước đi do OrderFlow quyết định theo người đang đăng nhập. */
@OptIn(ExperimentalCoroutinesApi::class)
class OrderDetailViewModel(private val orderId: String, private val auth: AuthRepository, private val orders: OrderRepository,
                           catalog: CatalogRepository, private val reviews: ReviewRepository, private val cart: CartRepository, private val advisor: AdvisorRepository) : ViewModel() {
    val state = auth.currentUser.flatMapLatest { u ->
        when {
            u == null -> flowOf(OrderDetailState(loading = false))
            // Tiệm cần cả danh sách để biết ngày đó đã nhận bao nhiêu, có vượt sức làm không
            u.isStaff -> combine(orders.allOrders(), catalog.products) { list, products ->
                val o = list.firstOrNull { it.id == orderId }
                OrderDetailState(false, o, u, true, if (o == null) emptyList() else ProductRules.overLimit(o, products, list), products)
            }
            else -> combine(orders.ordersOf(u.uid), reviews.reviewedBy(u.uid), catalog.products) { list, done, products ->
                OrderDetailState(false, list.firstOrNull { it.id == orderId }, u, orderId in done, products = products)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OrderDetailState())

    var busy by mutableStateOf(false); private set
    var draft by mutableStateOf("")
    val messages = UiMessages()

    fun act(action: OrderAction, ok: String, onDone: () -> Unit = {}) {
        val me = auth.currentUser.value ?: return
        run(ok, onDone) { orders.act(orderId, me, action) }
    }

    fun send() {
        if (draft.isBlank()) return
        act(OrderAction.Message(draft), "Đã gửi lời nhắn") { draft = "" }
    }

    suspend fun readSlip(o: Order): SlipReady { val talk = SlipReader.talkOf(o); return SlipReader.fill(o, advisor.readTalk(talk, o.summary), talk, TimeUtil.now()) }

    /** Trợ lý soạn nháp cho tiệm, chỉ chạy khi bấm. Người của tiệm đọc, sửa rồi mới gửi. */
    var assist by mutableStateOf<ShopDraft?>(null); private set
    var assisting by mutableStateOf(false); private set
    fun help(o: Order) {
        if (assisting) return
        assisting = true
        viewModelScope.launch { assist = advisor.draftForShop(o); assisting = false }
    }

    fun review(o: Order, stars: Int, comment: String) {
        val me = auth.currentUser.value ?: return
        run("Cảm ơn bạn đã đánh giá") { reviews.submit(o, me, stars, comment) }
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
        messages.show("Đã thêm ${o.lines.sumOf { it.quantity }} món vào giỏ, giá tính theo thực đơn hôm nay")
        onDone()
    }

    private fun run(ok: String, onDone: () -> Unit = {}, block: suspend () -> Result<Unit>) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            block().onSuccess { messages.show(ok); onDone() }.onFailure { messages.show(it.message ?: "Chưa làm được, bạn thử lại nhé") }
            busy = false
        }
    }
}
