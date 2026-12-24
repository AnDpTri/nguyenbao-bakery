package vn.nguyenbao.bakery.ui.admin

import vn.nguyenbao.bakery.ui.components.TextLink

import androidx.compose.runtime.remember

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.clickable

import androidx.compose.foundation.layout.heightIn

import androidx.compose.ui.layout.ContentScale

import coil.compose.AsyncImage

import androidx.compose.ui.window.Dialog

import android.util.Base64

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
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
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.StatusBadge
import vn.nguyenbao.bakery.ui.components.Thumb
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

@Composable
fun AdminOrdersScreen(initialTab: Int, contentPadding: PaddingValues, onMessage: (String) -> Unit) {
    val vm = appViewModel { AdminOrdersViewModel(it.orders) }
    val all by vm.all.collectAsStateWithLifecycle()
    val c = Bakery.colors
    LaunchedEffect(initialTab) { vm.tab = initialTab }
    LaunchedEffect(Unit) { vm.messages.flow.collect(onMessage) }

    val searching = vm.query.isNotBlank()
    val shown = all.filter { if (searching) vm.matches(it) else AdminOrdersViewModel.inTab(it, vm.tab) }
        .let { l -> if (vm.tab == 4 || searching) l else l.sortedBy { it.receiveAt } }

    Column(Modifier.fillMaxSize().background(c.background)) {
        AdminHeader("Đơn hàng & báo giá", "${all.count { it.status.isActive }} đơn đang xử lý")
        BakeryTextField(vm.query, { vm.query = it }, Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp),
            placeholder = "Tìm mã đơn, tên hoặc số điện thoại khách")
        if (!searching) ChipFlowPadded {
            AdminOrdersViewModel.tabs.forEachIndexed { i, t ->
                Chip("$t (${all.count { AdminOrdersViewModel.inTab(it, i) }})", vm.tab == i, { vm.tab = i })
            }
        }
        if (shown.isEmpty()) { EmptyState(Ico.Receipt, if (searching) "Không tìm thấy đơn phù hợp" else "Không có đơn trong mục này"); return }
        LazyColumn(state = remember(vm.tab) { LazyListState() }, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(shown, key = { it.id }) { o -> AdminOrderCard(o, vm) }
        }
    }
    vm.rejecting?.let { o -> RejectDialog(o, onDismiss = { vm.rejecting = null }, onConfirm = { vm.reject(o, it) }) }
}

@Composable
private fun ChipFlowPadded(content: @Composable () -> Unit) {
    // Một hàng cuộn ngang để danh sách đơn có nhiều chỗ hơn
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun AdminOrderCard(o: Order, vm: AdminOrdersViewModel) {
    val c = Bakery.colors
    val busy = vm.busy == o.id
    val refUrl = o.custom?.referenceImageUrl.orEmpty()
    var showRef by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    if (showRef) ReferencePhotoDialog(o.id, refUrl) { showRef = false }
    BakeryCard {
        Row(verticalAlignment = Alignment.Top) {
            // Có ảnh mẫu khách gửi thì bấm vào ảnh nhỏ để xem to
            Box(if (refUrl.isNotBlank()) Modifier.clickable { showRef = true } else Modifier) { Thumb(o.imageKey, 52.dp, refUrl) }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text("#${o.id}", style = Bakery.type.title, maxLines = 1)
                // Số điện thoại dùng khoảng trắng không ngắt để không bị xuống dòng giữa số
                Text(o.customerName, style = Bakery.type.body, color = c.text)
                // Bấm số để gọi khách (mở trình gọi của máy, không tự gọi)
                if (o.customerPhone.isNotBlank()) Row(Modifier.clickable(onClickLabel = "Gọi khách") {
                        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + o.customerPhone.filter { it.isDigit() || it == '+' })))
                    }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    BIcon(Ico.Phone, size = 15.dp, tint = c.accentInk)
                    Text(o.customerPhone.replace(' ', '\u00A0'), style = Bakery.type.body, color = c.accentInk, modifier = Modifier.padding(start = 6.dp))
                }
                Text("Nhận ${TimeUtil.receiveLabel(o.receiveAt)} · ${o.delivery.label}", style = Bakery.type.muted, color = c.muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                StatusBadge(o.status, o.isCustom)
                val step = when (o.status) {
                    OrderStatus.WAITING, OrderStatus.QUOTED -> vn.nguyenbao.bakery.R.drawable.step_note
                    OrderStatus.IN_PROGRESS -> vn.nguyenbao.bakery.R.drawable.step_piping
                    OrderStatus.READY, OrderStatus.DELIVERING -> vn.nguyenbao.bakery.R.drawable.step_box
                    OrderStatus.DONE -> vn.nguyenbao.bakery.R.drawable.step_candle
                    OrderStatus.CANCELLED -> null
                }
                if (step != null) Image(painterResource(step), null,
                    Modifier.padding(top = 6.dp).size(26.dp))
            }
        }
        Text(o.summary, style = Bakery.type.body.copy(fontSize = 13.5.sp), modifier = Modifier.padding(top = 10.dp))
        o.custom?.let { s ->
            Text("Nhân ${s.filling} · Chữ “${s.cakeText}” · Ngân sách ${s.budget}", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 2.dp))
            if (s.referenceImageUrl.isNotBlank()) TextLink("Xem ảnh mẫu khách gửi ›", { showRef = true })
        }
        if (o.note.isNotBlank()) Text("Ghi chú: ${o.note}", style = Bakery.type.muted, color = c.text, modifier = Modifier.padding(top = 4.dp))
        if (o.delivery == DeliveryMethod.SHIP && o.address.isNotBlank())
            Text("Giao: ${o.address}", style = Bakery.type.muted, color = c.text, modifier = Modifier.padding(top = 2.dp))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (o.total > 0) "${o.payment.label}" else "Chưa báo giá", style = Bakery.type.muted, color = c.muted, modifier = Modifier.weight(1f))
            if (o.total > 0) Price(o.total)
        }

        when {
            o.isCustom && (o.status == OrderStatus.WAITING || o.status == OrderStatus.QUOTED) -> {
                Divider(Modifier.padding(vertical = 12.dp))
                if (o.status == OrderStatus.QUOTED) Text("Đã báo ${o.total.vnd()}, đang chờ khách phản hồi. Muốn điều chỉnh, gửi lại giá mới:",
                    style = Bakery.type.muted, color = c.accentInk, modifier = Modifier.padding(bottom = 8.dp))
                BakeryTextField(vm.quoteDrafts[o.id] ?: if (o.total > 0) o.total.toString() else "", { vm.quoteDrafts[o.id] = it.filter(Char::isDigit).take(9) },
                    label = "Giá báo (đồng)", placeholder = "Ví dụ: 520000", keyboardType = KeyboardType.Number)
                BakeryTextField(vm.quoteNotes[o.id] ?: o.quoteNote, { vm.quoteNotes[o.id] = it }, placeholder = "Lời nhắn cho khách (không bắt buộc)", maxLength = 200)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineButton("Từ chối", { vm.rejecting = o }, Modifier.weight(1f), small = true, enabled = !busy)
                    PrimaryButton("Gửi báo giá", { vm.sendQuote(o) }, Modifier.weight(1f), small = true, loading = busy)
                }
            }
            o.status == OrderStatus.WAITING -> ActionRow(busy, "Từ chối", { vm.rejecting = o }, "Xác nhận đơn") { vm.advance(o) }
            o.status == OrderStatus.IN_PROGRESS -> ActionRow(busy, null, {}, "Báo làm xong") { vm.advance(o) }
            o.status == OrderStatus.READY && o.delivery == DeliveryMethod.SHIP -> ActionRow(busy, null, {}, "Bắt đầu giao") { vm.advance(o) }
            o.status == OrderStatus.READY || o.status == OrderStatus.DELIVERING -> ActionRow(busy, null, {}, "Hoàn tất đơn") { vm.advance(o) }
            o.status == OrderStatus.CANCELLED && (o.cancelReason.isNotBlank() || o.quoteNote.isNotBlank()) ->
                Text("Lý do hủy: ${o.cancelReason.ifBlank { o.quoteNote }}", style = Bakery.type.muted, color = c.bad, modifier = Modifier.padding(top = 6.dp))
        }
        // Tiền: theo dõi cọc và thu đủ; đơn đã cọc mà hủy thì nhắc hoàn cọc
        if (o.total > 0) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (o.needsRefund) Text("Cần hoàn cọc ${o.deposit.vnd()}", style = Bakery.type.label, color = c.bad, modifier = Modifier.weight(1f))
            else Text(when { o.paid -> "Đã thu đủ"; o.depositPaid -> "Đã nhận cọc ${o.deposit.vnd()}"; o.payment.name == "DEPOSIT" || o.isCustom -> "Chưa nhận cọc"; else -> "Thu khi giao" },
                style = Bakery.type.muted, color = if (o.paid || o.depositPaid) c.ok else c.muted, modifier = Modifier.weight(1f))
            if (o.needsRefund) Chip("Đã hoàn", false, { vm.setPaid(o, false, false) })
            else if (o.status != OrderStatus.CANCELLED) {
                if (!o.paid) Chip("Đã nhận cọc", o.depositPaid, { vm.setPaid(o, !o.depositPaid, false) })
                Chip("Đã thu đủ", o.paid, { vm.setPaid(o, o.depositPaid, !o.paid) })
            }
        }
        if (o.lines.isNotEmpty() && o.status.isActive) {
            Column(Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(c.background).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                o.lines.forEach { l -> KeyValue("${l.name} · ${l.option}" + if (l.cakeText.isNotBlank()) " · “${l.cakeText}”" else "", "×${l.quantity}") }
            }
        }
    }
}

@Composable
private fun ActionRow(busy: Boolean, secondary: String?, onSecondary: () -> Unit, primary: String, onPrimary: () -> Unit) {
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (secondary != null) OutlineButton(secondary, onSecondary, Modifier.weight(1f), small = true, enabled = !busy)
        PrimaryButton(primary, onPrimary, Modifier.weight(1f), small = true, loading = busy)
    }
}

@Composable
private fun RejectDialog(o: Order, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var reason by androidx.compose.runtime.remember { mutableStateOf("") }
    val c = Bakery.colors
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface,
        title = { Text("Từ chối đơn #${o.id}?", style = Bakery.type.h2) },
        text = {
            Column {
                Text("Khách sẽ thấy đơn bị hủy kèm lý do.", style = Bakery.type.body, color = c.muted)
                BakeryTextField(reason, { reason = it }, Modifier.padding(top = 10.dp), placeholder = "Ví dụ: Tiệm đã kín lịch ngày này", maxLength = 150)
            }
        },
        confirmButton = { TextButton({ onConfirm(reason) }) { Text("Từ chối đơn", color = c.bad, style = Bakery.type.label) } },
        dismissButton = { TextButton(onDismiss) { Text("Đóng", color = c.text, style = Bakery.type.label) } },
    )
}

/** Ảnh mẫu khách gửi kèm yêu cầu đặt riêng, xem to để báo giá cho sát. */
@Composable
private fun ReferencePhotoDialog(orderId: String, url: String, onClose: () -> Unit) {
    val c = Bakery.colors
    val model: Any = remember(url) { if (url.startsWith("data:image")) Base64.decode(url.substringAfter(","), Base64.DEFAULT) else url }
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ảnh mẫu · #$orderId", style = Bakery.type.title, modifier = Modifier.weight(1f))
                TextLink("Đóng", onClose)
            }
            AsyncImage(model, "Ảnh mẫu khách gửi", Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(max = 520.dp)
                .clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Fit)
        }
    }
}
