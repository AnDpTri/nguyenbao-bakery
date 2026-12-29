package vn.nguyenbao.bakery.ui.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderFilter
import vn.nguyenbao.bakery.domain.model.OrderFlow
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ellipsis
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.StatusBadge
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.Thumb
import vn.nguyenbao.bakery.ui.orders.ReferencePhotoDialog
import vn.nguyenbao.bakery.ui.orders.shopMain
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

/** Đơn hàng phía tiệm: lọc theo việc cần làm. Mọi thay đổi trạng thái và tiền đều làm trong trang đơn, có hộp thoại xác nhận. */
@Composable
fun AdminOrdersScreen(initialFilter: String, contentPadding: PaddingValues, onMessage: (String) -> Unit, onOpen: (String, Boolean) -> Unit) {
    val vm = appViewModel { AdminOrdersViewModel(it.orders, it.auth) }
    val loaded by vm.all.collectAsStateWithLifecycle()
    val me by vm.me.collectAsStateWithLifecycle()
    val c = Bakery.colors
    LaunchedEffect(initialFilter) { OrderFilter.entries.firstOrNull { it.name == initialFilter }?.let { vm.filter = it } }
    LaunchedEffect(Unit) { vm.messages.flow.collect(onMessage) }
    val all = loaded.orEmpty()
    val now = TimeUtil.now()
    val searching = vm.query.isNotBlank()
    val shown = all.filter { if (searching) vm.matches(it) else vm.filter.match(it, now) }
        .let { l -> if (searching || vm.filter in setOf(OrderFilter.DONE, OrderFilter.CANCELLED, OrderFilter.ALL)) l else l.sortedBy { it.receiveAt } }

    Column(Modifier.fillMaxSize().background(c.surface)) {
        AdminHeader("Đơn hàng", if (loaded == null) "Đang tải đơn…" else "${all.count { it.status.isActive }} đơn đang xử lý, ${all.count { OrderFilter.TODO.match(it, now) }} đơn chờ tiệm", line = false)
        BakeryTextField(vm.query, { vm.query = it }, Modifier.padding(horizontal = 18.dp),
            placeholder = "Mã đơn, tên hoặc số điện thoại", leading = Ico.Search, filled = true)
        if (!searching) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp)) {
            // Mở từ Tổng quan với nhóm hẹp (ví dụ Cần đối chiếu tiền) thì nhóm đó đứng đầu
            (listOfNotNull(vm.filter.takeIf { it !in OrderFilter.tabs }) + OrderFilter.tabs).forEach { f ->
                FilterTab(f.label, all.count { f.match(it, now) }, vm.filter == f) { vm.filter = f }
            }
        } else Box(Modifier.padding(top = 12.dp))
        Divider()
        if (shown.isEmpty()) {
            // Chưa tải xong, tiệm chưa có đơn, không khớp ô tìm và nhóm đang trống là bốn chuyện khác nhau
            when {
                loaded == null -> EmptyState(Ico.Receipt, "Đang tải đơn…")
                all.isEmpty() -> EmptyState(Ico.Receipt, "Tiệm chưa có đơn nào. Khách đặt là hiện ở đây.")
                searching -> EmptyState(Ico.Search, "Không có đơn nào khớp “${vm.query.trim()}”.", "Xoá ô tìm") { vm.query = "" }
                else -> EmptyState(Ico.Receipt, "Mục “${vm.filter.label}” đang trống.", "Xem tất cả đơn") { vm.filter = OrderFilter.ALL }
            }
            return
        }
        LazyColumn(state = remember(vm.filter) { LazyListState() }, contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp)) {
            items(shown, key = { it.id }) { o -> AdminOrderRow(o, me?.isAdmin == true, now) { onOpen(o.id, it) } }
        }
    }
}

/** Nhóm lọc: mục đang chọn là mảng xám và chữ đậm; nhóm trống thì chữ nhạt. */
@Composable
internal fun FilterTab(label: String, count: Int, on: Boolean, onClick: () -> Unit) {
    val c = Bakery.colors
    Box(Modifier.clickable(role = Role.Tab, onClick = onClick).heightIn(min = 48.dp).semantics { selected = on }, contentAlignment = Alignment.Center) {
        Text(if (count > 0) "$label  $count" else label, style = if (on) Bakery.type.label else Bakery.type.label.copy(fontWeight = FontWeight.Normal),
            color = if (on || count > 0) c.text else c.muted, maxLines = 1,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (on) c.soft else Color.Transparent).padding(horizontal = 10.dp, vertical = 7.dp))
    }
}

/** Một đơn trên danh sách: ai, giờ nào, bánh gì, đang ở đâu; dưới cùng là việc tiệm phải làm. Chi tiết nằm trong trang đơn. */
@Composable
private fun AdminOrderRow(o: Order, isAdmin: Boolean, now: Long, onOpen: (Boolean) -> Unit) {
    val c = Bakery.colors
    val refUrl = o.custom?.referenceImageUrl.orEmpty()
    var showRef by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    if (showRef) ReferencePhotoDialog(o.id, refUrl) { showRef = false }
    val turn = OrderFlow.turn(o, now)
    val late = OrderFilter.LATE.match(o, now)
    val ours = turn.waitingOn == Side.SHOP
    Column(Modifier.fillMaxWidth().clickable { onOpen(false) }) {
        Row(Modifier.padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
            // Có ảnh mẫu khách gửi thì bấm vào ảnh nhỏ để xem to
            Box(if (refUrl.isNotBlank()) Modifier.clickable(onClickLabel = "Xem ảnh mẫu khách gửi") { showRef = true } else Modifier) { Thumb(o.imageKey, 48.dp, refUrl) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(Modifier.padding(end = 12.dp)) {
                    Ellipsis(o.customerName, Bakery.type.title, modifier = Modifier.weight(1f).padding(end = 8.dp))
                    Text(if (late) "Quá hẹn ${TimeUtil.receiveLabel(o.receiveAt)}" else TimeUtil.receiveLabel(o.receiveAt), style = Bakery.type.label,
                        color = if (late) c.bad else c.text, maxLines = 1)
                }
                Text(o.lines.joinToString(", ") { "${it.quantity} ${it.name}, ${it.option}" }.ifBlank { o.summary } +
                    (o.lines.mapNotNull { it.cakeText.takeIf(String::isNotBlank) } + listOfNotNull(o.custom?.cakeText?.takeIf(String::isNotBlank))).joinToString("") { ", chữ “$it”" },
                    style = Bakery.type.body, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 12.dp, top = 2.dp))
                if (o.note.isNotBlank()) Ellipsis("Ghi chú: ${o.note}", Bakery.type.muted, c.text, Modifier.padding(end = 12.dp, top = 2.dp))
                Row(Modifier.padding(end = 12.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(o.status, o.needsQuote)
                    Ellipsis("  #${o.id}, ${if (o.delivery == DeliveryMethod.SHIP) "giao" else "lấy tại tiệm"}${if (o.total > 0 && o.paid && o.refundLeft == 0L && o.status.isActive) ", đã trả đủ" else ""}", Bakery.type.muted, c.muted, Modifier.weight(1f))
                    if (o.total > 0) Price(o.total)
                }
                val money = when {
                    o.status == OrderStatus.CANCELLED -> listOfNotNull(
                        o.cancelReason.takeIf { it.isNotBlank() }?.let { "${if (o.cancelledBy == Side.SHOP.key) "Tiệm" else "Khách"} hủy: $it" },
                        when { o.refundLeft > 0 -> null; o.refunded > 0 -> "Đã hoàn ${o.refunded.vnd()}"; else -> "Không thu tiền" }).joinToString(". ")
                    o.refundLeft > 0 -> null // việc cần hoàn đã nói ở dòng dưới
                    o.total <= 0 -> o.custom?.budget?.takeIf { it.isNotBlank() }?.let { "Chưa báo giá, khách dự tính $it" } ?: "Chưa báo giá"
                    o.paid -> null
                    o.received > 0 -> "Đã nhận ${o.received.vnd()}, còn ${o.due.vnd()}"
                    o.needsDeposit -> "Chưa nhận cọc ${o.deposit.vnd()}"
                    else -> null // thu khi giao là chuyện bình thường, không cần nhắc
                }
                if (!money.isNullOrBlank()) Text(money, style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(end = 12.dp, top = 2.dp))
                o.unanswered?.let { Text("Khách nhắn: “${it.text}”", style = Bakery.type.body, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 12.dp, top = 6.dp)) }
                if (turn.waitingOn != null) Text(turn.forShop, style = Bakery.type.body.copy(fontWeight = if (ours) FontWeight.Medium else FontWeight.Normal),
                    color = if (ours) c.text else c.muted, modifier = Modifier.padding(end = 12.dp, top = 6.dp))
                val main = shopMain(o, isAdmin)
                if (main != null || o.customerPhone.isNotBlank() && o.status.isActive) Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Đang chờ khách thì việc của tiệm chỉ là chữ
                    if (main != null) { if (ours) SoftButton(main.first, { onOpen(true) }) else TextLink(main.first, { onOpen(true) }) }
                    Box(Modifier.weight(1f))
                    // Mở trình gọi của máy, không tự gọi
                    if (o.customerPhone.isNotBlank() && o.status.isActive) Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Gọi khách") {
                        ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + o.customerPhone.filter { it.isDigit() || it == '+' })))
                    }, contentAlignment = Alignment.Center) { BIcon(Ico.Phone, size = 20.dp, tint = c.text, contentDescription = "Gọi ${o.customerName}, ${o.customerPhone}") }
                }
            }
        }
        Divider()
    }
}
