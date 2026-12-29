package vn.nguyenbao.bakery.ui.admin

import kotlinx.coroutines.flow.map
import vn.nguyenbao.bakery.domain.repository.ContactRepository
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.seed.SeedData
import vn.nguyenbao.bakery.domain.model.LedgerRow
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.SalesInsight
import vn.nguyenbao.bakery.domain.model.SalesInsights
import vn.nguyenbao.bakery.domain.model.ShopReport
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.domain.repository.UserAdminRepository
import vn.nguyenbao.bakery.util.TimeUtil

data class DashboardState(
    val loading: Boolean = true,
    val orders: List<Order> = emptyList(),
    val ledger: List<LedgerRow> = emptyList(),
    val insight: SalesInsight = SalesInsight(),
    /** Đơn hẹn nhận hôm nay, chưa giao xong */
    val today: List<Order> = emptyList(),
    /** Số đơn mẫu, đơn thử đang lẫn trong số liệu */
    val sample: Int = 0,
    val catalogEmpty: Boolean = false,
    /** Còn món của thực đơn mẫu cũ (ảnh minh hoạ) */
    val catalogOutdated: Boolean = false,
    val updatedAt: Long = 0,
)

class AdminHomeViewModel(orders: OrderRepository, private val catalog: CatalogRepository, users: UserAdminRepository, contacts: ContactRepository) : ViewModel() {
    /** Khách nhắn ở mục Liên hệ mà tiệm chưa trả lời, lâu nhất trước */
    val asking = contacts.all().map { l -> l.filter { it.waitingSince > 0 }.sortedBy { it.waitingSince } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val state = combine(orders.allOrders(), catalog.products, catalog.privates, users.allUsers()) { list, products, privates, people ->
        val now = TimeUtil.now(); val today = TimeUtil.today()
        DashboardState(
            loading = false, orders = list, ledger = ShopReport.ledger(list),
            insight = SalesInsights.build(list, products, privates.mapValues { it.value.cost }, people, now),
            today = list.filter { it.status.isAgreed && it.receiveAt > 0 && TimeUtil.dateOf(it.receiveAt) == today }.sortedBy { it.receiveAt },
            sample = list.count { o -> o.id.startsWith("TN") || o.log.any { it.uid == "sample" } },
            catalogEmpty = products.isEmpty(), catalogOutdated = products.any { it.id in SeedData.legacyProducts }, updatedAt = now,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())

    /** Kỳ đang xem: 0 hôm nay, 1 bảy ngày, 2 ba mươi ngày, 3 tháng này */
    var range by mutableIntStateOf(1)

    var seeding by mutableStateOf(false); private set
    fun seed(onDone: (String) -> Unit) {
        seeding = true
        viewModelScope.launch {
            catalog.seedSampleMenu().onSuccess { onDone("Đã nạp $it sản phẩm mẫu") }.onFailure { onDone(it.message ?: "Lỗi") }
            seeding = false
        }
    }
}
