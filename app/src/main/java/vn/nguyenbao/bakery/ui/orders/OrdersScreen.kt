package vn.nguyenbao.bakery.ui.orders

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.nguyenbao.bakery.R
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.LogType
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderFlow
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.CakeThumb
import vn.nguyenbao.bakery.ui.components.Ellipsis
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.PhotoEmpty
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.Progress
import vn.nguyenbao.bakery.ui.components.Segments
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.TicketButton
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.components.ticketInk
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.LocalPlain
import vn.nguyenbao.bakery.util.TimeUtil

/** Đơn của tôi: mỗi thẻ nói đang chờ ai và việc của khách; chạm vào thẻ để mở trang đơn. */
@Composable
fun OrdersScreen(contentPadding: PaddingValues, onMessage: (String) -> Unit, onOpen: (String, Boolean) -> Unit, onReordered: () -> Unit = {}, onBrowse: () -> Unit = {}, onContact: () -> Unit = {}) {
    val vm = appViewModel { OrdersViewModel(it.auth, it.orders, it.cart, it.reviews) }
    val reviewed by vm.reviewed.collectAsStateWithLifecycle()
    val all by vm.list.collectAsStateWithLifecycle()
    val c = Bakery.colors
    LaunchedEffect(Unit) { vm.messages.flow.collect(onMessage) }

    val active = all.filter { it.status.isActive }
    val past = all.filterNot { it.status.isActive }
    // Việc đang chờ khách lên trước
    val shown = if (vm.tab == 0) active.sortedByDescending { OrderFlow.turn(it, TimeUtil.now()).waitingOn == Side.CUSTOMER } else past

    Column(Modifier.fillMaxSize().background(c.background)) {
        TopNav("Đơn của tôi", modifier = Modifier.padding(top = contentPadding.calculateTopPadding()))
        Segments(listOf("Đang làm ${active.size}", "Đã xong ${past.size}"), vm.tab, { vm.tab = it }, Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp))
        if (shown.isEmpty()) {
            if (vm.tab == 0) PhotoEmpty("mango", "Chưa có bánh nào đang làm", "Chọn một chiếc trong tủ, hoặc kể cho tiệm chiếc bánh bạn đang nghĩ tới.", "Xem tủ bánh", onBrowse, "Nhắn cho tiệm", onContact)
            else PhotoEmpty("couple", "Chưa có đơn nào xong", "Bánh đã nhận sẽ nằm ở đây để bạn đặt lại chỉ với một chạm.", "Xem tủ bánh", onBrowse)
            return
        }
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(shown, key = { _, o -> o.id }) { i, o ->
                Box(Modifier.appearIn(i)) {
                    OrderCard(o, { onOpen(o.id, it) }, { vm.reorder(o, onReordered) }, o.id in reviewed) { st, cm -> vm.review(o, st, cm) }
                }
            }
        }
    }
}

@Composable
private fun OrderCard(o: Order, onOpen: (Boolean) -> Unit, onReorder: () -> Unit, reviewed: Boolean, onReview: (Int, String) -> Unit) {
    val ctx = LocalContext.current
    val c = Bakery.colors
    var reviewing by remember { mutableStateOf(false) }
    if (reviewing) ReviewDialog(o, { reviewing = false }) { st, cm -> reviewing = false; onReview(st, cm) }
    val turn = OrderFlow.turn(o, TimeUtil.now())
    val ink = ticketInk()
    val how = o.delivery.label.lowercase()
    val mine = turn.waitingOn == Side.CUSTOMER
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface).clickable { onOpen(false) }.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CakeThumb(o.imageKey, o.photoUrl, faded = o.status == OrderStatus.CANCELLED)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(o.cakeName, style = Bakery.type.title.copy(fontSize = 15.5.sp))
                Text(if (o.status.isActive) TimeUtil.receiveLabel(o.receiveAt).replace(" · ", ", ") + ", " + how else (if (o.status == OrderStatus.CANCELLED) "Đã hủy" else "Đã nhận") + ", đơn ${o.id}", style = Bakery.type.body, color = c.muted)
            }
            if (o.total > 0) Price(o.total, 15f)
        }
        Column {
            if (o.status.isActive) {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(o.stage, style = Bakery.type.title, color = if (mine) ink else c.text, modifier = Modifier.weight(1f))
                    if (o.total <= 0) Text("Chưa chốt giá", style = Bakery.type.muted, color = c.muted)
                }
                Progress(o.progress, o.stage)
            }
            if (o.status.isActive || turn.waitingOn != null) Text(turn.forCustomer, style = Bakery.type.body, color = c.muted, modifier = Modifier.padding(top = 8.dp))
            if (o.received > 0 && o.status.isActive) Text("Đã trả ${o.received.vnd()}, còn ${o.due.vnd()}. Đơn ${o.id}", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 2.dp))
            else if (o.status.isActive) Text("Đơn ${o.id}" + (o.custom?.budget?.takeIf { o.total <= 0 }?.let { ", ngân sách $it" } ?: ""), style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 2.dp))
            if (o.status == OrderStatus.CANCELLED && o.cancelReason.isNotBlank()) Text("Lý do: ${o.cancelReason}", style = Bakery.type.body, color = c.muted, modifier = Modifier.padding(top = 8.dp))
            o.log.lastOrNull()?.takeIf { it.type == LogType.MESSAGE && it.side == Side.SHOP }?.let { Text("Tiệm nhắn: “${it.text}”", style = Bakery.type.body, maxLines = 2, modifier = Modifier.padding(top = 6.dp)) }
            customerMain(o)?.let { (label, _) -> TicketButton(label, { onOpen(true) }, Modifier.padding(top = 12.dp)) }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                if (o.status.isActive) {
                    TextLink("Gọi tiệm", { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Shop.settings.phone}"))) })
                    TextLink("Nhắn Zalo", { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://zalo.me/${Shop.settings.phone.filter(Char::isDigit)}"))) })
                }
                if (o.status == OrderStatus.DONE && !reviewed && !o.isCustom) TextLink("Đánh giá bánh", { reviewing = true })
                // Đơn bánh có sẵn đã xong hoặc đã huỷ: một chạm đặt lại y như cũ
                if (!o.isCustom && o.lines.isNotEmpty() && !o.status.isActive) TextLink("Đặt lại", onReorder)
            }
        }
    }
}

@Composable
fun Timeline(o: Order) {
    val c = Bakery.colors
    if (o.status == OrderStatus.CANCELLED) { Text("Đơn đã hủy.", style = Bakery.type.muted, color = c.muted); return }
    val ship = o.delivery == DeliveryMethod.SHIP
    // Bước đặt cọc chỉ hiện với đơn cần cọc; [step] là vị trí hiện tại
    val steps = listOfNotNull(
        (if (o.needsQuote) "Đã gửi yêu cầu" else "Đã gửi đơn") to R.drawable.step_note,
        ("Trao đổi với tiệm" to null).takeIf { o.needsQuote },
        (if (o.needsQuote) "Đồng ý phiếu chốt" else "Tiệm nhận đơn") to null,
        ("Đặt cọc" to null).takeIf { o.needsDeposit },
        "Đang làm bánh" to R.drawable.step_piping, "Đã làm xong" to R.drawable.step_box,
        ("Đang giao" to null).takeIf { ship }, "Hoàn thành" to R.drawable.step_candle)
    val quoted = if (o.needsQuote) 2 else 1
    val making = if (o.needsDeposit) quoted + 2 else quoted + 1
    val idx = when (o.status) {
        OrderStatus.WAITING -> if (o.talk >= 2) quoted else 1; OrderStatus.QUOTED -> quoted; OrderStatus.AWAITING_DEPOSIT -> quoted + 1
        OrderStatus.CONFIRMED, OrderStatus.IN_PROGRESS -> making; OrderStatus.READY -> making + 1; OrderStatus.DELIVERING -> making + 2
        OrderStatus.DONE -> steps.lastIndex; OrderStatus.CANCELLED -> -1
    }
    val finished = o.status == OrderStatus.DONE
    Column {
        steps.forEachIndexed { i, (label, art) ->
            val done = i < idx || finished
            val cur = i == idx && !finished
            Row(verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Mỗi bước một hình vẽ tay (phiếu, túi bắt kem, hộp nơ, nến); bước chưa tới thì mờ
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        if (art != null && !LocalPlain.current) Image(painterResource(art), null, Modifier.size(22.dp).graphicsLayer { alpha = if (i > idx && !finished) .3f else 1f })
                        else Box(Modifier.size(18.dp).clip(CircleShape).background(when { done -> c.ok; cur -> c.accent; else -> c.border }),
                            contentAlignment = Alignment.Center) { if (done) BIcon(Ico.Check, size = 12.dp, tint = c.onPrimary) }
                    }
                    if (i < steps.lastIndex) Box(Modifier.width(2.dp).height(18.dp).background(if (done) c.ok else c.border))
                }
                Spacer(Modifier.width(10.dp))
                Ellipsis(label + if (cur) when (o.status) {
                    OrderStatus.WAITING, OrderStatus.QUOTED, OrderStatus.AWAITING_DEPOSIT -> ", đang chờ"; OrderStatus.CONFIRMED -> ", sắp tới"; else -> ", hiện tại"
                } else "",
                    Bakery.type.body.copy(fontSize = 13.5.sp, fontWeight = if (i > idx) FontWeight.Normal else FontWeight.SemiBold),
                    color = if (i > idx) c.muted else c.text)
            }
        }
    }
}
