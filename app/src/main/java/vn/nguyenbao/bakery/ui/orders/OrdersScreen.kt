@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package vn.nguyenbao.bakery.ui.orders

import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.PaymentMethod

import androidx.compose.runtime.remember

import androidx.compose.foundation.layout.FlowRow

import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.ui.components.SoftButton

import vn.nguyenbao.bakery.domain.model.ShopConfig

import androidx.compose.ui.platform.LocalContext

import android.net.Uri

import android.content.Intent

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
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
import vn.nguyenbao.bakery.ui.components.Ellipsis
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.StatusBadge
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.Thumb
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.components.UnderlineTabs
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

@Composable
fun OrdersScreen(highlightId: String?, contentPadding: PaddingValues, onMessage: (String) -> Unit, onReordered: () -> Unit = {}) {
    val vm = appViewModel { OrdersViewModel(it.auth, it.orders, it.cart, it.reviews) }
    val reviewed by vm.reviewed.collectAsStateWithLifecycle()
    val all by vm.list.collectAsStateWithLifecycle()
    val c = Bakery.colors
    LaunchedEffect(Unit) { vm.messages.flow.collect(onMessage) }
    LaunchedEffect(highlightId) { if (highlightId != null) { vm.tab = 0; vm.expanded = highlightId } }

    val active = all.filter { it.status.isActive }
    val past = all.filterNot { it.status.isActive }
    val shown = if (vm.tab == 0) active else past

    Column(Modifier.fillMaxSize().background(c.background)) {
        TopNav("Đơn của tôi", modifier = Modifier.padding(top = contentPadding.calculateTopPadding()))
        Spacer(Modifier.height(10.dp))
        UnderlineTabs(listOf("Đang xử lý (${active.size})", "Đã xong (${past.size})"), vm.tab, { vm.tab = it }, Modifier.padding(horizontal = 18.dp))
        if (shown.isEmpty()) { EmptyState(Ico.Receipt, if (vm.tab == 0) "Chưa có đơn đang xử lý.\nBánh có sẵn ở Trang chủ, hoặc vào Đặt riêng để tiệm báo giá trong 30 phút." else "Chưa có đơn đã xong"); return }
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(shown, key = { _, o -> o.id }) { i, o ->
                Box(Modifier.appearIn(i)) { OrderCard(o, vm.expanded == o.id, vm.busy == o.id,
                    onToggle = { vm.expanded = if (vm.expanded == o.id) null else o.id },
                    onAccept = { vm.respond(o.id, true) }, onDecline = { vm.respond(o.id, false) }, onCancel = { r -> vm.cancel(o.id, r) },
                    onReorder = { vm.reorder(o, onReordered) }, reviewed = o.id in reviewed,
                    onReview = { st, cm -> vm.review(o, st, cm) }, onMessage = onMessage) }
            }
        }
    }
}

@Composable
private fun OrderCard(o: Order, open: Boolean, busy: Boolean, onToggle: () -> Unit, onAccept: () -> Unit, onDecline: () -> Unit,
                      onCancel: (String) -> Unit, onReorder: () -> Unit = {}, reviewed: Boolean = true,
                      onReview: (Int, String) -> Unit = { _, _ -> }, onMessage: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    var dialog by remember { mutableStateOf<String?>(null) }
    when (dialog) {
        "qr" -> DepositQrDialog(o, { dialog = null }, onMessage)
        "cancel" -> CancelDialog(o.id, { dialog = null }) { r -> dialog = null; onCancel(r) }
        "review" -> ReviewDialog(o, { dialog = null }) { st, cm -> dialog = null; onReview(st, cm) }
    }
    // Cần chuyển cọc: đơn chọn đặt cọc (chờ xác nhận/đang làm), hoặc đơn đặt riêng sau khi khách chốt giá; tiệm đã khai báo tài khoản nhận
    val needDeposit = (o.payment == PaymentMethod.DEPOSIT || o.isCustom) && o.total > 0 && !o.depositPaid &&
        (o.status == OrderStatus.IN_PROGRESS || (o.status == OrderStatus.WAITING && !o.isCustom)) && Shop.settings.canTakeDeposit
    val c = Bakery.colors
    BakeryCard {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.Top) {
            Thumb(o.imageKey, 52.dp)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text("#${o.id}", style = Bakery.type.title, maxLines = 1)
                Text((if (o.isCustom) "Đặt riêng · " else "") + "Nhận " + TimeUtil.receiveLabel(o.receiveAt) + " · " + o.delivery.label,
                    style = Bakery.type.muted, color = c.muted)
            }
            StatusBadge(o.status, o.isCustom)
        }
        Text(o.summary, style = Bakery.type.body.copy(fontSize = 13.5.sp), modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (o.total > 0) "Tổng tiền" else "Ngân sách ${o.custom?.budget.orEmpty()}", style = Bakery.type.muted, color = c.muted, modifier = Modifier.weight(1f))
            if (o.total > 0) Price(o.total) else Text("Chờ báo giá", style = Bakery.type.price, color = c.accentInk)
        }
        if (o.status == OrderStatus.QUOTED) {
            Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.accentSoft).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Báo giá từ tiệm", style = Bakery.type.title, color = c.accentInk, modifier = Modifier.weight(1f))
                    Text(o.total.vnd(), style = Bakery.type.title.copy(fontWeight = FontWeight.Bold))
                }
                KeyValue("Đặt cọc 30%", o.deposit.vnd(), Modifier.padding(top = 4.dp))
                if (o.quoteNote.isNotBlank()) Text("“${o.quoteNote}”", style = Bakery.type.muted, color = c.text, modifier = Modifier.padding(top = 6.dp))
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineButton("Từ chối", onDecline, Modifier.weight(1f), small = true, enabled = !busy)
                    PrimaryButton("Chốt giá", onAccept, Modifier.weight(1f), small = true, loading = busy)
                }
            }
        }
        if (o.status == OrderStatus.CANCELLED && (o.cancelReason.isNotBlank() || (o.quoteNote.isNotBlank() && o.total == 0L)))
            Text("Lý do: ${o.cancelReason.ifBlank { o.quoteNote }}", style = Bakery.type.muted, color = c.bad, modifier = Modifier.padding(top = 6.dp))
        // Tình trạng tiền: đã cọc / đã thanh toán / tiệm sẽ hoàn cọc
        when {
            o.needsRefund -> Text("Tiệm sẽ hoàn ${o.deposit.vnd()} tiền cọc cho bạn", style = Bakery.type.muted, color = c.accentInk, modifier = Modifier.padding(top = 4.dp))
            o.paid -> Text("Đã thanh toán đủ", style = Bakery.type.muted, color = c.ok, modifier = Modifier.padding(top = 4.dp))
            o.depositPaid -> Text("Tiệm đã nhận cọc ${o.deposit.vnd()}", style = Bakery.type.muted, color = c.ok, modifier = Modifier.padding(top = 4.dp))
        }
        if (needDeposit) PrimaryButton("Chuyển cọc ${o.deposit.vnd()}", { dialog = "qr" }, Modifier.fillMaxWidth().padding(top = 10.dp), small = true, icon = Ico.Money)
        if (o.status == OrderStatus.DONE && !reviewed && !o.isCustom)
            SoftButton("Đánh giá bánh", { dialog = "review" }, Modifier.padding(top = 10.dp), icon = Ico.Star)
        if (open) {
            Divider(Modifier.padding(vertical = 12.dp))
            Timeline(o)
            o.lines.takeIf { it.isNotEmpty() }?.let { lines ->
                Spacer(Modifier.height(10.dp))
                lines.forEach { l -> KeyValue("${l.name} ×${l.quantity}", (l.unitPrice * l.quantity).vnd()) }
                if (o.shippingFee > 0) KeyValue("Phí giao hàng", o.shippingFee.vnd())
            }
            // Hỏi nhanh tiệm về đơn: gọi điện hoặc nhắn Zalo (mở app gọi/Zalo của máy)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (o.status == OrderStatus.WAITING) OutlineButton("Hủy đơn", { dialog = "cancel" }, small = true, enabled = !busy)
                SoftButton("Gọi tiệm", { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Shop.settings.phone}"))) }, icon = Ico.Phone)
                SoftButton("Nhắn Zalo", { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://zalo.me/${Shop.settings.phone}"))) }, icon = Ico.Chat)
                // Đơn bánh có sẵn đã xong hoặc đã huỷ: một chạm đặt lại y như cũ
                if (!o.isCustom && o.lines.isNotEmpty() && !o.status.isActive) SoftButton("Đặt lại", onReorder, icon = Ico.Cart)
            }
        } else TextLink("Xem trạng thái ›", onToggle, Modifier.padding(top = 6.dp))
    }
}

@Composable
fun Timeline(o: Order) {
    val c = Bakery.colors
    if (o.status == OrderStatus.CANCELLED) { Text("Đơn đã hủy.", style = Bakery.type.muted, color = c.muted); return }
    val ship = o.delivery == DeliveryMethod.SHIP
    val steps = (if (o.isCustom) listOf("Đã gửi yêu cầu", "Tiệm báo giá") else listOf("Đã đặt hàng", "Tiệm xác nhận")) +
        listOfNotNull("Đang làm bánh", "Đã làm xong", "Đang giao".takeIf { ship }, "Hoàn thành")
    val idx = when (o.status) {
        OrderStatus.WAITING -> 0; OrderStatus.QUOTED -> 1; OrderStatus.IN_PROGRESS -> 2
        OrderStatus.READY -> 3; OrderStatus.DELIVERING -> 4; OrderStatus.DONE -> steps.lastIndex; OrderStatus.CANCELLED -> -1
    }
    val finished = o.status == OrderStatus.DONE
    Column {
        steps.forEachIndexed { i, label ->
            val done = i < idx || finished
            val cur = i == idx && !finished
            Row(verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Mỗi bước một hình vẽ tay (phiếu, túi bắt kem, hộp nơ, nến); bước chưa tới thì mờ
                    val art = when (i) { 0 -> vn.nguyenbao.bakery.R.drawable.step_note; 2 -> vn.nguyenbao.bakery.R.drawable.step_piping; 3 -> vn.nguyenbao.bakery.R.drawable.step_box; steps.lastIndex -> vn.nguyenbao.bakery.R.drawable.step_candle; else -> null }
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        if (art != null) Image(painterResource(art), null, Modifier.size(22.dp).graphicsLayer { alpha = if (i > idx && !finished) .3f else 1f })
                        else Box(Modifier.size(18.dp).clip(CircleShape).background(when { done -> c.ok; cur -> c.accent; else -> c.border }),
                            contentAlignment = Alignment.Center) { if (done) BIcon(Ico.Check, size = 12.dp, tint = c.onPrimary) }
                    }
                    if (i < steps.lastIndex) Box(Modifier.width(2.dp).height(18.dp).background(if (done) c.ok else c.border))
                }
                Spacer(Modifier.width(10.dp))
                Ellipsis(label + if (cur) " · hiện tại" else "",
                    Bakery.type.body.copy(fontSize = 13.5.sp, fontWeight = if (i > idx) FontWeight.Normal else FontWeight.SemiBold),
                    color = if (i > idx) c.muted else c.text)
            }
        }
    }
}
