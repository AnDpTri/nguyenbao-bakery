package vn.nguyenbao.bakery.ui.admin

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

data class DashboardState(
    val revenueToday: Long = 0,
    val revenueYesterday: Long = 0,
    val waiting: Int = 0,
    val needQuote: Int = 0,
    val ready: Int = 0,
    val inProgress: Int = 0,
    val week: List<DayRevenue> = emptyList(),
    val todayDeliveries: List<Order> = emptyList(),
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
        AdminHeader("Tổng quan", TimeUtil.longToday(), onAccount)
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
                    change?.let { (if (it >= 0) "+" else "") + "$it% so với hôm qua" } ?: "Đơn đã hoàn thành", c.primary, c.soft, Modifier.weight(1f), null)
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
        }
    }
}

private fun millions(v: Long): String =
    NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).apply { maximumFractionDigits = 2 }.format(v / 1_000_000.0)

@Composable
private fun StatCard(icon: Ico, label: String, value: String, sub: String, fg: Color, bg: Color, modifier: Modifier, onClick: (() -> Unit)?) {
    val c = Bakery.colors
    BakeryCard(modifier.appearIn(), onClick = onClick) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(bg), contentAlignment = Alignment.Center) { BIcon(icon, size = 18.dp, tint = fg) }
        Text(label, style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 8.dp), maxLines = 1)
        CountUpText(value, Bakery.type.title.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), Modifier.padding(vertical = 2.dp))
        Text(sub, style = Bakery.type.muted.copy(fontSize = 12.sp), color = fg, maxLines = 1)
    }
}

@Composable
private fun RevenueBars(days: List<DayRevenue>) {
    val c = Bakery.colors
    val max = (days.maxOfOrNull { it.amount } ?: 0L).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        days.forEach { d ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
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
