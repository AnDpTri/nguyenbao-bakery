package vn.nguyenbao.bakery.ui.admin

import androidx.compose.runtime.mutableIntStateOf

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.seed.SeedData
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ellipsis
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.Logo
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SeasonFrame
import vn.nguyenbao.bakery.ui.components.StatusBadge
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

class AdminHomeViewModel(orders: OrderRepository, private val catalog: CatalogRepository) : ViewModel() {
    val state = combine(orders.allOrders(), catalog.products) { list, products ->
        val today = TimeUtil.today()
        fun doneOn(d: LocalDate) = list.filter { it.status == OrderStatus.DONE && it.completedAt > 0 && TimeUtil.dateOf(it.completedAt) == d }
        fun revenueOn(d: LocalDate) = doneOn(d).sumOf { it.total }
        val doneToday = doneOn(today)
        // Món bán chạy 7 ngày: cộng số lượng theo tên món trong các đơn đã hoàn thành
        val weekLines = (0..6).flatMap { doneOn(today.minusDays(it.toLong())) }.flatMap { it.lines }
        val top = weekLines.groupBy { it.name }.map { (name, ls) -> TopItem(name, ls.sumOf { it.quantity }, ls.sumOf { it.unitPrice * it.quantity }) }
            .sortedByDescending { it.quantity }.take(3)
        DashboardState(
            revenueToday = revenueOn(today),
            revenueYesterday = revenueOn(today.minusDays(1)),
            waiting = list.count { it.status == OrderStatus.WAITING && !it.isCustom },
            needQuote = list.count { it.status == OrderStatus.WAITING && it.isCustom },
            ready = list.count { it.status == OrderStatus.READY },
            inProgress = list.count { it.status == OrderStatus.IN_PROGRESS },
            week = (6 downTo 0).map { back -> today.minusDays(back.toLong()).let { d -> DayRevenue(TimeUtil.shortWeekday(d), revenueOn(d), back == 0) } },
            todayDeliveries = list.filter { it.status.isActive && it.receiveAt > 0 && TimeUtil.dateOf(it.receiveAt) == today }.sortedBy { it.receiveAt },
            ordersToday = doneToday.size,
            avgOrder = if (doneToday.isEmpty()) 0 else doneToday.sumOf { it.total } / doneToday.size,
            topWeek = top,
            catalogEmpty = products.isEmpty(),
            catalogOutdated = products.any { it.id in SeedData.legacyProducts },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())

    /** Toàn bộ đơn (300 đơn gần nhất) để tính thống kê theo khoảng ngày và xuất file */
    val allOrders = orders.allOrders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    var range by mutableIntStateOf(0)

    var seeding by mutableStateOf(false); private set
    fun seed(onDone: (String) -> Unit) {
        seeding = true
        viewModelScope.launch {
            catalog.seedSampleMenu().onSuccess { onDone("Đã nạp $it sản phẩm mẫu") }.onFailure { onDone(it.message ?: "Lỗi") }
            seeding = false
        }
    }
}
