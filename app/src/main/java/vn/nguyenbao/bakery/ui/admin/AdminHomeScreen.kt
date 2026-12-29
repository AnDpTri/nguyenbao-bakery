package vn.nguyenbao.bakery.ui.admin

import vn.nguyenbao.bakery.domain.model.ASK_PRICE
import vn.nguyenbao.bakery.domain.model.needsTalk
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
import android.content.Intent
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.orders.FormDialog
import vn.nguyenbao.bakery.domain.model.ShopReport
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.model.SalesInsights
import vn.nguyenbao.bakery.domain.model.SalesInsight
import vn.nguyenbao.bakery.domain.model.Remind
import vn.nguyenbao.bakery.domain.model.PeriodReport
import vn.nguyenbao.bakery.domain.model.Period
import vn.nguyenbao.bakery.domain.model.OrderFilter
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

/** Đầu trang phía quản trị: tên màn và một dòng số liệu, không trang trí. */
@Composable
fun AdminHeader(title: String, sub: String, line: Boolean = true) {
    val c = Bakery.colors
    Column(Modifier.fillMaxWidth().background(c.surface).statusBarsPadding()) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text(title, style = Bakery.type.h1)
            Text(sub, style = Bakery.type.muted, color = c.muted)
        }
        if (line) Divider()
    }
}

/**
 * Tổng quan trả lời ba câu hỏi của chủ tiệm: đơn nào sắp mất, tiền ở đâu, bán thêm được cho ai.
 * Con số nào cũng bấm vào được để xem các đơn đã cộng thành số đó.
 */
@Composable
fun AdminHomeScreen(onOpenOrders: (OrderFilter) -> Unit, onOpenOrder: (String) -> Unit, onLedger: (Int) -> Unit, onProduct: (String) -> Unit, onContact: (String) -> Unit,
                    onSettings: () -> Unit, onMessage: (String) -> Unit, contentPadding: PaddingValues) {
    val vm = appViewModel { AdminHomeViewModel(it.orders, it.catalog, it.users, it.contacts) }
    val asking by vm.asking.collectAsStateWithLifecycle()
    val s by vm.state.collectAsStateWithLifecycle()
    val c = Bakery.colors
    val ctx = LocalContext.current
    var remind by remember { mutableStateOf<Remind?>(null) }
    remind?.let { RemindDialog(it, { remind = null }, onMessage) }
    Column(Modifier.fillMaxSize().background(c.background)) {
        AdminHeader("Tổng quan", TimeUtil.longToday())
        if (s.loading) { EmptyState(Ico.Grid, "Đang tải số liệu…"); return@Column }
        val now = s.updatedAt
        val period = Period.of(vm.range, TimeUtil.today())
        val rep = remember(s.orders, vm.range) { ShopReport.report(s.orders, period, s.ledger) }
        val before = remember(s.orders, vm.range) { ShopReport.report(s.orders, period.previous, s.ledger) }
        Column(Modifier.weight(1f).background(c.surface).verticalScroll(rememberScrollState()).padding(bottom = contentPadding.calculateBottomPadding() + 16.dp)) {
            // Khách nhắn hỏi là việc gấp nhất, để trên cùng
            if (asking.isNotEmpty()) BakeryCard {
                Text("Khách nhắn, chờ tiệm trả lời", style = Bakery.type.h2)
                asking.take(3).forEach { k -> Divider(); TaskRow(k.name, k.last?.text.orEmpty(), "Chờ " + SalesInsights.span(now - k.waitingSince), if (now - k.waitingSince >= 3_600_000) c.bad else c.text) { onContact(k.uid) } }
                if (asking.size > 3) Text("và ${asking.size - 3} khách nữa ở mục Liên hệ", style = Bakery.type.muted, color = c.muted)
            }
            if (s.sample > 0) { Text("Số liệu dưới đây có ${s.sample} đơn mẫu, không phải doanh số thật.", style = Bakery.type.body, color = c.warn, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)); Divider() }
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
            LosingCard(s.insight, now, onOpenOrders)
            TodayCard(s.today, onOpenOrder) { onOpenOrders(OrderFilter.AGREED) }
            MoneyCard(s, vm.range, { vm.range = it }, rep, before, onLedger, onOpenOrders, onProduct)
            SellMoreCard(s.insight, { remind = it }, onProduct)
            // Báo cáo theo kỳ đang chọn ở trên: số đơn, hủy, bán chạy; xuất file CSV
            BakeryCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Báo cáo ${period.label.lowercase()}", style = Bakery.type.h2, modifier = Modifier.weight(1f))
                    TextLink("Xuất file CSV", { shareOrdersCsv(ctx, s.orders, period) })
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    KeyValueCol("Đơn đã giao xong", "${rep.done.size}", Modifier.weight(1f))
                    KeyValueCol("Giá trị các đơn đó", rep.doneValue.vnd(), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    KeyValueCol("Trung bình mỗi đơn", if (rep.done.isEmpty()) "Chưa có đơn" else (rep.doneValue / rep.done.size).vnd(), Modifier.weight(1f))
                    KeyValueCol("Đơn hủy", "${rep.cancelled.size} trong ${rep.placed.size} đơn đặt", Modifier.weight(1f))
                }
                val byStatus = remember(s.orders) { s.orders.groupingBy { it.status }.eachCount() }
                val most = (byStatus.values.maxOrNull() ?: 0).coerceAtLeast(1)
                Text("Mọi đơn theo trạng thái", style = Bakery.type.label, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
                OrderStatus.entries.forEach { st ->
                    val n = byStatus[st] ?: 0
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(st.label, style = Bakery.type.muted, color = c.muted, modifier = Modifier.width(128.dp), maxLines = 1)
                        Box(Modifier.weight(1f).height(8.dp)) {
                            if (n > 0) Box(Modifier.fillMaxWidth(n.toFloat() / most).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(c.muted.copy(alpha = .45f)))
                        }
                        Text("$n", style = Bakery.type.label, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
                    }
                }
                if (rep.top.isNotEmpty()) {
                    Text("Bán chạy", style = Bakery.type.label, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
                    rep.top.forEachIndexed { i, t ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text("${i + 1}. ${t.name}", style = Bakery.type.body, modifier = Modifier.weight(1f), maxLines = 1)
                            Text("${t.quantity} cái, ${t.value.vnd()}", style = Bakery.type.muted, color = c.muted)
                        }
                    }
                }
            }
            MonthCalendar(s.orders, onOpenOrder)
            val missing = Shop.settings.missingLegal
            if (missing.isNotEmpty() || !Shop.settings.canTakeDeposit) BakeryCard(onClick = onSettings) {
                Text("Khách cần thấy để tin tiệm", style = Bakery.type.h2)
                Text((missing + listOfNotNull("Tài khoản nhận tiền".takeIf { !Shop.settings.canTakeDeposit })).joinToString(", ") + " còn trống. Khách đang thấy “Tiệm chưa cung cấp”.",
                    style = Bakery.type.body, color = c.muted, modifier = Modifier.padding(top = 2.dp))
                Text("Điền trong Cài đặt tiệm ›", style = Bakery.type.label, color = c.accentInk, modifier = Modifier.padding(top = 6.dp))
            }
            Text("Chỉ tính đơn đặt qua ứng dụng, tối đa 300 đơn gần nhất. Tính lúc ${TimeUtil.timeLabel(now)}.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp))
        }
    }
}

/** Một dòng việc: số lượng, mô tả, bấm để mở đúng danh sách. */
@Composable
private fun TaskRow(title: String, sub: String, value: String, tone: Color, onClick: (() -> Unit)?) {
    val c = Bakery.colors
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = Bakery.type.body.copy(fontWeight = FontWeight.SemiBold))
            if (sub.isNotBlank()) Text(sub, style = Bakery.type.muted, color = c.muted)
        }
        Text(value, style = Bakery.type.title.copy(fontWeight = FontWeight.Bold), color = tone)
        if (onClick != null) Text(" ›", style = Bakery.type.title, color = c.muted)
    }
}

@Composable
private fun Question(title: String, sub: String) {
    Text(title, style = Bakery.type.h2)
    Text(sub, style = Bakery.type.muted, color = Bakery.colors.muted, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun LosingCard(i: SalesInsight, now: Long, open: (OrderFilter) -> Unit) {
    val c = Bakery.colors
    fun oldest(l: List<Order>) = l.minOfOrNull(SalesInsights::waitingSince)?.let { "Lâu nhất đã chờ ${SalesInsights.span(now - it)}" }.orEmpty()
    BakeryCard {
        Question("Đơn nào sắp mất?", "Khách đang chờ tiệm trả lời")
        val rows = listOf(
            Triple(i.late, OrderFilter.LATE, "Quá giờ hẹn" to "Gọi khách trước khi khách gọi"),
            Triple(i.reply, OrderFilter.REPLY, "Khách chờ trả lời" to "Lời nhắn, khiếu nại hoặc xin hủy"),
            Triple(i.talk, OrderFilter.TALK, "Khách hỏi bánh, chưa ai liên lạc" to oldest(i.talk)),
            Triple(i.quote, OrderFilter.QUOTE, "Đã trao đổi, cần gửi phiếu chốt" to oldest(i.quote)),
            Triple(i.confirm, OrderFilter.CONFIRM, "Chờ xác nhận" to oldest(i.confirm)),
            Triple(i.expiring, OrderFilter.EXPIRING, "Phiếu chốt sắp hết hạn" to "Khách chưa trả lời, còn dưới ${SalesInsights.EXPIRING_HOURS} giờ"),
        ).filter { it.first.isNotEmpty() }
        if (rows.isEmpty()) Text("Không có đơn nào đang chờ tiệm.", style = Bakery.type.body, color = c.ok, modifier = Modifier.padding(vertical = 8.dp))
        rows.forEach { (l, f, t) -> Divider(); TaskRow(t.first, t.second, "${l.size} đơn", if (f == OrderFilter.LATE) c.bad else c.text) { open(f) } }
        Divider(Modifier.padding(bottom = 8.dp))
        Text("30 ngày qua", style = Bakery.type.label)
        KeyValue("Phiếu chốt được khách đồng ý", if (i.quotesSent == 0) "Chưa gửi phiếu nào" else "${i.quotesWon} trong ${i.quotesSent}", Modifier.padding(top = 4.dp))
        KeyValue("Khách thường chờ tiệm trả lời", i.replyTime?.let { SalesInsights.span(it) } ?: "Chưa đủ 5 đơn để tính", Modifier.padding(top = 4.dp))
        if (i.lost.isEmpty()) KeyValue("Đơn đã mất", "Không có", Modifier.padding(top = 4.dp))
        else {
            Row(Modifier.fillMaxWidth().clickable { open(OrderFilter.CANCELLED) }.padding(top = 4.dp)) {
                Text("Đơn đã mất và lý do", style = Bakery.type.body, color = c.muted, modifier = Modifier.weight(1f))
                Text("${i.lost.sumOf { it.count }} đơn ›", style = Bakery.type.body)
            }
            i.lost.take(4).forEach { l ->
                Row(Modifier.fillMaxWidth().padding(start = 10.dp, top = 3.dp)) {
                    Text("${if (l.byShop) "Tiệm" else "Khách"}: ${l.reason}", style = Bakery.type.muted, maxLines = 2, modifier = Modifier.weight(1f).padding(end = 8.dp))
                    Text("${l.count} đơn" + if (l.value > 0) ", ${l.value.vnd()}" else "", style = Bakery.type.muted, color = c.muted)
                }
            }
        }
    }
}

@Composable
private fun MoneyCard(s: DashboardState, range: Int, onRange: (Int) -> Unit, rep: PeriodReport, before: PeriodReport,
                      onLedger: (Int) -> Unit, open: (OrderFilter) -> Unit, onProduct: (String) -> Unit) {
    val c = Bakery.colors
    val i = s.insight
    BakeryCard {
        Question("Tiền đang ở đâu?", "Chỉ tính tiền đã ghi trong sổ của từng đơn")
        ChipGroup(Period.labels, range, onRange, Modifier.padding(vertical = 6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Mở sổ thu chi") { onLedger(range) }.padding(vertical = 6.dp)) {
            Text("Thực nhận ${rep.period.text}", style = Bakery.type.muted, color = c.muted)
            Text(rep.net.vnd(), style = Bakery.type.display)
            Text("Tiền mặt ${rep.cash.vnd()}, chuyển khoản ${rep.transfer.vnd()}" + if (rep.other != 0L) ", khác ${rep.other.vnd()}" else "", style = Bakery.type.muted, color = c.muted)
            val prev = before.rows
            Text(if (prev.isEmpty()) "Kỳ trước (${before.period.text}) chưa có khoản thu nào để so." else "Kỳ trước (${before.period.text}): ${before.net.vnd()}",
                style = Bakery.type.muted, color = c.muted)
            Text("Xem ${rep.rows.size} khoản thu chi ›", style = Bakery.type.label, color = c.accentInk, modifier = Modifier.padding(top = 4.dp))
        }
        if (rep.byDay.size > 1) RevenueBars(rep.byDay)
        val stuck = listOf(
            Triple(i.check, OrderFilter.CHECK_MONEY, "Khách báo đã chuyển, chưa đối chiếu") to i.check.sumOf { it.openTransfer?.amount ?: 0 },
            Triple(i.deposit, OrderFilter.DEPOSIT, "Chờ khách đặt cọc") to i.deposit.sumOf { it.depositMissing },
            Triple(i.debt, OrderFilter.DEBT, "Đơn đang làm, còn phải thu") to i.debt.sumOf { it.due },
            Triple(i.refund, OrderFilter.REFUND, "Tiệm phải hoàn cho khách") to i.refund.sumOf { it.refundLeft },
        ).filter { it.first.first.isNotEmpty() }
        Text("Chưa về hoặc phải trả, tính đến lúc này", style = Bakery.type.label, modifier = Modifier.padding(top = 12.dp))
        if (stuck.isEmpty()) Text("Không có khoản nào.", style = Bakery.type.body, color = c.muted, modifier = Modifier.padding(vertical = 6.dp))
        stuck.forEachIndexed { n, (t, sum) ->
            if (n > 0) Divider()
            TaskRow(t.third, "${t.first.size} đơn", sum.vnd(), if (t.second == OrderFilter.REFUND) c.bad else c.text) { open(t.second) }
        }
        if (i.thin.isNotEmpty()) {
            Text("Món lãi mỏng, dưới ${SalesInsights.THIN_MARGIN}% giá bán", style = Bakery.type.label, modifier = Modifier.padding(top = 10.dp))
            i.thin.take(3).forEach { (p, m) -> TaskRow(p.name, "Giá bán ${p.price.vnd()}", "$m%", c.warn) { onProduct(p.id) } }
        }
        if (i.noCost > 0) Text("${i.noCost} món đang bán chưa có giá vốn nên chưa biết lãi bao nhiêu.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun SellMoreCard(i: SalesInsight, onRemind: (Remind) -> Unit, onProduct: (String) -> Unit) {
    val c = Bakery.colors
    BakeryCard {
        Question("Bán thêm được cho ai?", "Từ đơn đã giao trong app")
        Text("Khách sắp tới dịp đã đặt năm ngoái", style = Bakery.type.label, modifier = Modifier.padding(top = 4.dp))
        if (i.remind.isEmpty()) Text("Chưa có khách nào trong ${SalesInsights.REMIND_DAYS} ngày tới.", style = Bakery.type.body, color = c.muted, modifier = Modifier.padding(vertical = 4.dp))
        i.remind.take(5).forEach { r ->
            TaskRow(r.user.name, "${r.order.summary}, ${TimeUtil.shortDate(TimeUtil.dateOf(r.order.receiveAt))}", if (r.daysLeft == 0) "Hôm nay" else "Còn ${r.daysLeft} ngày", c.accentInk) { onRemind(r) }
        }
        if (i.remindBlocked > 0) Text("${i.remindBlocked} khách khác cũng tới dịp nhưng chưa cho phép tiệm nhắn.", style = Bakery.type.muted, color = c.muted)
        if (i.load.isNotEmpty()) {
            Text("Ngày gần kín lịch", style = Bakery.type.label, modifier = Modifier.padding(top = 12.dp))
            i.load.take(4).forEach { l ->
                TaskRow(l.product.name, "Ngày ${TimeUtil.shortDate(l.date)}", "${l.booked} / ${l.product.dailyLimit}", if (l.booked >= l.product.dailyLimit) c.bad else c.warn) { onProduct(l.product.id) }
            }
        }
        if (i.profit.isNotEmpty()) {
            Text("Món đem lại lãi nhiều nhất, 30 ngày", style = Bakery.type.label, modifier = Modifier.padding(top = 12.dp))
            i.profit.take(3).forEach { p -> TaskRow(p.product.name, "${p.quantity} cái, bán được ${p.sales.vnd()}", "≈ ${p.profit.vnd()}", c.ok) { onProduct(p.product.id) } }
            Text("Lãi ước tính theo giá vốn tiệm nhập, chưa trừ công thợ, mặt bằng, khuyến mãi.", style = Bakery.type.muted, color = c.muted)
        }
        if (i.unsold.isNotEmpty()) {
            Text("Đang bán nhưng 30 ngày chưa ai mua", style = Bakery.type.label, modifier = Modifier.padding(top = 12.dp))
            i.unsold.take(3).forEach { p -> TaskRow(p.name, "Đổi ảnh, đổi mô tả hoặc ngừng bán", if (p.needsTalk) ASK_PRICE else p.price.vnd(), c.muted) { onProduct(p.id) } }
        }
        Text("Voucher đã kéo về đơn, 30 ngày", style = Bakery.type.label, modifier = Modifier.padding(top = 12.dp))
        if (i.vouchers.isEmpty()) Text("Chưa có đơn giao xong nào dùng voucher.", style = Bakery.type.body, color = c.muted, modifier = Modifier.padding(top = 4.dp))
        i.vouchers.take(3).forEach { v -> TaskRow(v.title, "${v.orders} đơn", v.value.vnd(), c.text, null) }
    }
}

@Composable
private fun TodayCard(list: List<Order>, onOpenOrder: (String) -> Unit, onAll: () -> Unit) {
    val c = Bakery.colors
    BakeryCard {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Lịch giao hôm nay", style = Bakery.type.h2, modifier = Modifier.weight(1f))
            TextLink("Tất cả ›", onAll)
        }
        if (list.isEmpty()) Text("Không có đơn giao hôm nay.", style = Bakery.type.muted, color = c.muted)
        list.forEach { o ->
            Divider()
            Row(Modifier.fillMaxWidth().clickable { onOpenOrder(o.id) }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(TimeUtil.timeLabel(o.receiveAt), style = Bakery.type.title.copy(fontWeight = FontWeight.Bold), color = c.primary, modifier = Modifier.width(52.dp))
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Ellipsis(o.summary, Bakery.type.body.copy(fontSize = 13.5.sp))
                    Ellipsis("${o.customerName}, ${o.delivery.label.lowercase()}", Bakery.type.muted, c.muted)
                }
                StatusBadge(o.status, o.needsQuote)
            }
        }
    }
}

/** Soạn lời nhắn nhắc dịp. App không tự gửi: chủ tiệm sửa rồi gửi bằng Zalo hoặc tin nhắn của máy. */
@Composable
private fun RemindDialog(r: Remind, onDismiss: () -> Unit, onMessage: (String) -> Unit) {
    val ctx = LocalContext.current
    var text by remember(r) { mutableStateOf(SalesInsights.remindText(r)) }
    val phone = r.user.phone.ifBlank { r.order.customerPhone }.filter { it.isDigit() || it == '+' }
    fun go(action: String, uri: String, extra: Intent.() -> Unit = {}) { runCatching { ctx.startActivity(Intent(action, Uri.parse(uri)).apply(extra)) }.onFailure { onMessage("Máy chưa có ứng dụng phù hợp") } }
    FormDialog("Nhắn ${r.user.name}", "Khách đã cho phép tiệm nhắc. Sửa lời nhắn trước khi gửi, app không tự gửi.", "Chép và mở Zalo", text.isNotBlank() && phone.isNotBlank(), onDismiss, {
        (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("Lời nhắn", text))
        onMessage("Đã chép lời nhắn, dán vào Zalo để gửi"); onDismiss()
        go(Intent.ACTION_VIEW, "https://zalo.me/$phone")
    }) {
        BakeryTextField(text, { text = it }, label = "Lời nhắn", singleLine = false, minLines = 4, maxLength = 400)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton("Gửi SMS", { go(Intent.ACTION_SENDTO, "smsto:$phone") { putExtra("sms_body", text) } }, icon = Ico.Send)
            SoftButton("Gọi", { go(Intent.ACTION_DIAL, "tel:$phone") }, icon = Ico.Phone)
        }
    }
}

/** Lịch tháng: mỗi ngày hiện số đơn cần giao/nhận; chạm vào ngày để xem các đơn đó. Không tính đơn đã huỷ. */
@Composable
private fun MonthCalendar(orders: List<Order>, onOpenOrder: (String) -> Unit) {
    val c = Bakery.colors
    val today = remember { TimeUtil.today() }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var picked by remember { mutableStateOf(today) }
    val byDay = remember(orders) { orders.filter { it.receiveAt > 0 && it.status != OrderStatus.CANCELLED }.groupBy { TimeUtil.dateOf(it.receiveAt) } }
    BakeryCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Lịch đơn tháng ${month.monthValue}/${month.year}", style = Bakery.type.h2, modifier = Modifier.weight(1f))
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
                        .background(when { on -> c.primary; d == today -> c.soft; else -> Color.Transparent })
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
            Row(Modifier.fillMaxWidth().clickable { onOpenOrder(o.id) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(TimeUtil.timeLabel(o.receiveAt), style = Bakery.type.label, color = c.primary, modifier = Modifier.width(48.dp))
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Ellipsis("${o.id} · ${o.summary}", Bakery.type.body.copy(fontSize = 13.sp))
                    Ellipsis(o.customerName, Bakery.type.muted, c.muted)
                }
                StatusBadge(o.status, o.needsQuote)
            }
        }
    }
}

/** 1.890.000 → "1,9tr", 450.000 → "450k" cho nhãn trên cột */
private fun shortMoney(v: Long): String = if (v >= 1_000_000)
    NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).apply { maximumFractionDigits = 1 }.format(v / 1_000_000.0) + "tr" else "${v / 1000}k"

@Composable
private fun KeyValueCol(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = Bakery.type.muted.copy(fontSize = 12.sp), color = Bakery.colors.muted)
        Text(value, style = Bakery.type.title.copy(fontWeight = FontWeight.Bold))
    }
}

/** Thực nhận từng ngày. Ngày không có tiền để trống, ngày hoàn nhiều hơn thu cũng coi là 0 trên cột (số đúng nằm trong sổ). */
@Composable
private fun RevenueBars(days: List<Pair<LocalDate, Long>>) {
    val c = Bakery.colors
    val today = TimeUtil.today()
    val max = days.maxOf { it.second }.coerceAtLeast(1)
    val wide = days.size <= 7
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).height(120.dp), horizontalArrangement = Arrangement.spacedBy(if (wide) 8.dp else 2.dp), verticalAlignment = Alignment.Bottom) {
        days.forEach { (d, v) ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (wide && v > 0) Text(shortMoney(v), style = Bakery.type.muted.copy(fontSize = 10.sp), color = if (d == today) c.text else c.muted, maxLines = 1)
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                    if (v > 0) Box(Modifier.fillMaxWidth().fillMaxHeight((v.toFloat() / max).coerceIn(0.03f, 1f))
                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(if (d == today) c.primary else c.muted.copy(alpha = .45f)))
                }
                if (wide) Text(TimeUtil.shortWeekday(d), style = Bakery.type.muted.copy(fontSize = 11.sp), color = if (d == today) c.text else c.muted, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    Divider()
    if (!wide) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(TimeUtil.shortDate(days.first().first), style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.muted, modifier = Modifier.weight(1f))
        Text(TimeUtil.shortDate(days.last().first), style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.muted)
    }
}
