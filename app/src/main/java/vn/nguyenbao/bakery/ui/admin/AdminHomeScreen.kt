package vn.nguyenbao.bakery.ui.admin

import java.time.LocalDate
import java.time.YearMonth
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.remember

import vn.nguyenbao.bakery.ui.components.ChipGroup

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
import vn.nguyenbao.bakery.ui.components.rememberReducedMotion
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

data class DayRevenue(val label: String, val amount: Long, val isToday: Boolean)
data class TopItem(val name: String, val quantity: Int, val revenue: Long)

data class DashboardState(
    val revenueToday: Long = 0,
    val revenueYesterday: Long = 0,
    val waiting: Int = 0,
    val needQuote: Int = 0,
    val ready: Int = 0,
    val inProgress: Int = 0,
    val week: List<DayRevenue> = emptyList(),
    val todayDeliveries: List<Order> = emptyList(),
    /** Số đơn hoàn thành hôm nay và giá trị trung bình mỗi đơn */
    val ordersToday: Int = 0,
    val avgOrder: Long = 0,
    /** 3 món bán nhiều nhất trong 7 ngày */
    val topWeek: List<TopItem> = emptyList(),
    val catalogEmpty: Boolean = false,
    /** Còn món của thực đơn mẫu cũ (ảnh minh hoạ) */
    val catalogOutdated: Boolean = false,
)

@Composable
fun AdminHeader(title: String, sub: String, onAccount: (() -> Unit)? = null) {
    val c = Bakery.colors
    // Cùng khung viền mùa như phía khách, nhưng nền nâu đậm để nhận ra ngay đây là phía quản trị của tiệm
    SeasonFrame(Modifier.statusBarsPadding(), background = c.primary) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).border(1.5.dp, c.heroGold, CircleShape).padding(2.dp)) { Logo(40.dp) }
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(sub, style = Bakery.type.muted, color = c.heroGold)
            Text(title, style = Bakery.type.h1, color = c.onPrimary)
        }
        if (onAccount != null) Box(Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .12f))
            .clickable(onClickLabel = "Tài khoản", onClick = onAccount), contentAlignment = Alignment.Center) {
            BIcon(Ico.User, size = 20.dp, tint = c.onPrimary, contentDescription = "Tài khoản")
        }
    }
    }
}

@Composable
fun AdminHomeScreen(onOpenOrders: (Int) -> Unit, onAccount: () -> Unit, onMessage: (String) -> Unit, contentPadding: PaddingValues) {
    val vm = appViewModel { AdminHomeViewModel(it.orders, it.catalog) }
    val s by vm.state.collectAsStateWithLifecycle()
    val c = Bakery.colors
    val change = if (s.revenueYesterday > 0) ((s.revenueToday - s.revenueYesterday) * 100 / s.revenueYesterday) else null

    Column(Modifier.fillMaxSize().background(c.background)) {
        AdminHeader("Tổng quan", TimeUtil.longToday())
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
            .padding(top = 16.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (s.catalogOutdated) BakeryCard(background = c.accentSoft, bordered = false) {
                Text("Có thực đơn mới với ảnh bánh thật", style = Bakery.type.title, color = c.accentInk)
                Text("Thay 9 món mẫu cũ bằng 9 món mới. Giá, ảnh bạn đã sửa trên món mẫu cũ sẽ mất; món bạn tự thêm và đơn hàng giữ nguyên.",
                    style = Bakery.type.muted, color = c.text, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
                PrimaryButton("Cập nhật thực đơn", { vm.seed(onMessage) }, small = true, loading = vm.seeding)
            }
            if (s.catalogEmpty) BakeryCard(background = c.accentSoft, bordered = false) {
                Text("Thực đơn đang trống", style = Bakery.type.title, color = c.accentInk)
                Text("Nạp 9 mẫu bánh có sẵn để bắt đầu, sau đó sửa giá và ảnh trong mục Sản phẩm.", style = Bakery.type.muted,
                    color = c.text, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
                PrimaryButton("Nạp thực đơn mẫu", { vm.seed(onMessage) }, small = true, loading = vm.seeding)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Ico.Money, "Doanh thu hôm nay", s.revenueToday.vnd(),
                    change?.let { (if (it >= 0) "▲ " else "▼ ") + "${kotlin.math.abs(it)}% so với hôm qua" } ?: "Chưa có số hôm qua",
                    c.primary, c.soft, Modifier.weight(1f),
                    subColor = when { change == null -> c.muted; change >= 0 -> c.ok; else -> c.bad }, onClick = null)
                StatCard(Ico.Receipt, "Đơn chờ xác nhận", s.waiting.toString(), "Bấm để xử lý", c.warn, c.warnSoft, Modifier.weight(1f)) { onOpenOrders(0) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Ico.Spark, "Yêu cầu cần báo giá", s.needQuote.toString(), "Đặt riêng", c.accentInk, c.accentSoft, Modifier.weight(1f)) { onOpenOrders(0) }
                StatCard(Ico.Truck, "Sẵn sàng giao", s.ready.toString(), "${s.inProgress} đơn đang làm", c.ok, c.okSoft, Modifier.weight(1f)) { onOpenOrders(2) }
            }
            BakeryCard {
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Text("Doanh thu 7 ngày", style = Bakery.type.title, modifier = Modifier.weight(1f))
                    Text("Hôm nay ${millions(s.revenueToday)} triệu", style = Bakery.type.muted, color = c.muted)
                }
                RevenueBars(s.week)
                Divider(Modifier.padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    KeyValueCol("Đơn xong hôm nay", s.ordersToday.toString(), Modifier.weight(1f))
                    KeyValueCol("Trung bình mỗi đơn", if (s.avgOrder > 0) s.avgOrder.vnd() else "—", Modifier.weight(1f))
                }
            }
            // Báo cáo theo khoảng ngày: doanh thu, số đơn, tỉ lệ hủy, món bán chạy; xuất file CSV
            val allOrders by vm.allOrders.collectAsStateWithLifecycle()
            val rs = remember(allOrders, vm.range) { rangeStats(allOrders, vm.range) }
            val ctx = androidx.compose.ui.platform.LocalContext.current
            BakeryCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Báo cáo", style = Bakery.type.title, modifier = Modifier.weight(1f))
                    TextLink("Xuất file CSV", { shareCsv(ctx, allOrders, rs) })
                }
                ChipGroup(RangeLabels, vm.range, { vm.range = it }, Modifier.padding(vertical = 8.dp))
                Row(Modifier.fillMaxWidth()) {
                    KeyValueCol("Doanh thu", rs.revenue.vnd(), Modifier.weight(1f))
                    KeyValueCol("Đơn hoàn thành", rs.done.toString(), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    KeyValueCol("Trung bình mỗi đơn", if (rs.avg > 0) rs.avg.vnd() else "—", Modifier.weight(1f))
                    KeyValueCol("Tỉ lệ hủy", "${rs.cancelRate}% (${rs.cancelled}/${rs.total})", Modifier.weight(1f))
                }
                val byStatus = remember(allOrders) { allOrders.groupingBy { it.status }.eachCount() }
                val most = (byStatus.values.maxOrNull() ?: 0).coerceAtLeast(1)
                Text("Đơn theo trạng thái", style = Bakery.type.label, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
                OrderStatus.entries.forEach { st ->
                    val n = byStatus[st] ?: 0
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(st.label, style = Bakery.type.muted, color = c.muted, modifier = Modifier.width(104.dp), maxLines = 1)
                        Box(Modifier.weight(1f).height(8.dp)) {
                            if (n > 0) Box(Modifier.fillMaxWidth(n.toFloat() / most).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(c.accent))
                        }
                        Text("$n", style = Bakery.type.label, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
                    }
                }
                if (rs.top.isNotEmpty()) {
                    Text("Bán chạy ${rs.label}", style = Bakery.type.label, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
                    rs.top.forEachIndexed { i, t ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text("${i + 1}. ${t.name}", style = Bakery.type.body, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("${t.quantity} · ${t.revenue.vnd()}", style = Bakery.type.muted, color = c.muted)
                        }
                    }
                }
            }
            BakeryCard {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Lịch giao hôm nay", style = Bakery.type.title, modifier = Modifier.weight(1f))
                    TextLink("Tất cả ›", { onOpenOrders(1) })
                }
                if (s.todayDeliveries.isEmpty()) Text("Không có đơn giao hôm nay.", style = Bakery.type.muted, color = c.muted)
                s.todayDeliveries.forEach { o ->
                    Divider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(TimeUtil.timeLabel(o.receiveAt), style = Bakery.type.title.copy(fontWeight = FontWeight.Bold), color = c.primary, modifier = Modifier.width(52.dp))
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Ellipsis(o.summary, Bakery.type.body.copy(fontSize = 13.5.sp))
                            Ellipsis("${o.customerName} · ${o.delivery.label}", Bakery.type.muted, c.muted)
                        }
                        StatusBadge(o.status, o.isCustom)
                    }
                }
            }
            MonthCalendar(allOrders)
        }
    }
}

/** Lịch tháng: mỗi ngày hiện số đơn cần giao/nhận; chạm vào ngày để xem các đơn đó. Không tính đơn đã huỷ. */
@Composable
private fun MonthCalendar(orders: List<Order>) {
    val c = Bakery.colors
    val today = remember { TimeUtil.today() }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var picked by remember { mutableStateOf(today) }
    val byDay = remember(orders) { orders.filter { it.receiveAt > 0 && it.status != OrderStatus.CANCELLED }.groupBy { TimeUtil.dateOf(it.receiveAt) } }
    BakeryCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Lịch đơn tháng ${month.monthValue}/${month.year}", style = Bakery.type.title, modifier = Modifier.weight(1f))
            TextLink("‹ Trước", { month = month.minusMonths(1) }); Text("   ")
            TextLink("Sau ›", { month = month.plusMonths(1) })
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEach {
                Text(it, style = Bakery.type.muted, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        val lead = month.atDay(1).dayOfWeek.value - 1
        val cells = List<LocalDate?>(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (week + List(7 - week.size) { null }).forEach { d ->
                    val n = d?.let { byDay[it]?.size } ?: 0
                    val on = d != null && d == picked
                    Column(Modifier.weight(1f).height(44.dp).padding(2.dp).clip(RoundedCornerShape(10.dp))
                        .background(when { on -> c.primary; d == today -> c.accentSoft; else -> Color.Transparent })
                        .then(if (d != null) Modifier.clickable(onClickLabel = "Ngày ${d.dayOfMonth}, $n đơn") { picked = d } else Modifier),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        if (d != null) {
                            Text("${d.dayOfMonth}", style = Bakery.type.body, color = if (on) c.onPrimary else c.text)
                            Text(if (n > 0) "$n đơn" else "", style = Bakery.type.muted.copy(fontSize = 10.sp, lineHeight = 12.sp),
                                color = if (on) c.heroGold else c.accentInk, maxLines = 1)
                        }
                    }
                }
            }
        }
        Text("Ngày ${TimeUtil.shortDate(picked)}", style = Bakery.type.label, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
        val list = byDay[picked].orEmpty().sortedBy { it.receiveAt }
        if (list.isEmpty()) Text("Không có đơn trong ngày này.", style = Bakery.type.muted, color = c.muted)
        list.forEach { o ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(TimeUtil.timeLabel(o.receiveAt), style = Bakery.type.label, color = c.primary, modifier = Modifier.width(48.dp))
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Ellipsis("${o.id} · ${o.summary}", Bakery.type.body.copy(fontSize = 13.sp))
                    Ellipsis(o.customerName, Bakery.type.muted, c.muted)
                }
                StatusBadge(o.status, o.isCustom)
            }
        }
    }
}

/** 1.890.000 → "1,9tr", 450.000 → "450k" cho nhãn trên cột */
private fun shortMoney(v: Long): String = if (v >= 1_000_000) millions((v + 50_000) / 100_000 * 100_000).let { "${it}tr" } else "${v / 1000}k"

private fun millions(v: Long): String =
    NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).apply { maximumFractionDigits = 2 }.format(v / 1_000_000.0)

@Composable
private fun KeyValueCol(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = Bakery.type.muted.copy(fontSize = 12.sp), color = Bakery.colors.muted)
        Text(value, style = Bakery.type.title.copy(fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun StatCard(icon: Ico, label: String, value: String, sub: String, fg: Color, bg: Color, modifier: Modifier,
                     subColor: Color = fg, onClick: (() -> Unit)?) {
    val c = Bakery.colors
    BakeryCard(modifier.appearIn(), onClick = onClick) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(bg), contentAlignment = Alignment.Center) { BIcon(icon, size = 18.dp, tint = fg) }
        Text(label, style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 8.dp), maxLines = 1)
        CountUpText(value, Bakery.type.title.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), Modifier.padding(vertical = 2.dp))
        Text(sub, style = Bakery.type.muted.copy(fontSize = 12.sp), color = subColor, maxLines = 1)
    }
}

@Composable
private fun RevenueBars(days: List<DayRevenue>) {
    val c = Bakery.colors
    val max = (days.maxOfOrNull { it.amount } ?: 0L).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        days.forEach { d ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (d.amount > 0) Text(shortMoney(d.amount), style = Bakery.type.muted.copy(fontSize = 10.sp),
                    color = if (d.isToday) c.text else c.muted, maxLines = 1)
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight((d.amount.toFloat() / max).coerceIn(0.03f, 1f))
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(if (d.isToday) c.accent else c.soft))
                }
                Text(d.label, style = Bakery.type.muted.copy(fontSize = 11.sp), color = if (d.isToday) c.text else c.muted, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}


/** Số liệu "đếm lên" khi mở tổng quan (chỉ với số; chuỗi khác hiện nguyên). */
@Composable
private fun CountUpText(value: String, style: TextStyle, modifier: Modifier) {
    val digits = value.filter(Char::isDigit)
    val target = digits.toLongOrNull()
    if (target == null || digits.length > 12) { Text(value, style = style, maxLines = 1, modifier = modifier); return }
    val reduced = rememberReducedMotion()
    val anim = androidx.compose.runtime.remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(target) { if (!reduced) { anim.snapTo(0f); anim.animateTo(1f, tween(700)) } }
    val shown = (target * anim.value).toLong()
    val text = if (value.endsWith("đ")) shown.vnd() else shown.toString()
    Text(text, style = style, maxLines = 1, modifier = modifier)
}
