package vn.nguyenbao.bakery.ui.orders

import vn.nguyenbao.bakery.domain.model.dealOf
import vn.nguyenbao.bakery.domain.model.Proposal
import vn.nguyenbao.bakery.domain.model.ContactWay
import vn.nguyenbao.bakery.domain.model.Brief
import vn.nguyenbao.bakery.domain.model.CakeDeal
import vn.nguyenbao.bakery.domain.model.Product
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.LogEntry
import vn.nguyenbao.bakery.domain.model.LogType
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderAction
import vn.nguyenbao.bakery.domain.model.OrderFlow
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.ui.contact.holdToCopy
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.ChipFlow
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SectionCard
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.StatusBadge
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.Thumb
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.LocalFlat
import vn.nguyenbao.bakery.ui.theme.LocalPlain
import vn.nguyenbao.bakery.util.TimeUtil

/** Hộp thoại đang mở trên trang đơn */
internal enum class Ask { QUOTE, CONFIRM, MONEY, NOT_FOUND, FIX, REFUND, SHOP_CANCEL, RESOLVE, DELIVERY_FAILED, FINISH,
    ACCEPT, CHANGE, DECLINE, PAY, REPORT, CANCEL, ISSUE, REVIEW, PHOTO, AI_PHOTO, KEEP,
    TALK, HELP, TALK_OK, TALK_WRONG, SEE_CHANGE, KEEP_OLD, WITHDRAW }

/**
 * Trang một đơn hàng, khách và tiệm nhìn cùng một nội dung: đang chờ ai, tiền tới đâu, đã nói gì với nhau.
 * Chỉ các nút là khác nhau theo người đang đăng nhập.
 */
@Composable
fun OrderDetailScreen(orderId: String, onBack: () -> Unit, onMessage: (String) -> Unit, onPolicy: (String) -> Unit, openMain: Boolean = false, onReordered: () -> Unit = {}) {
    val vm = appViewModel(key = "order-$orderId") { OrderDetailViewModel(orderId, it.auth, it.orders, it.catalog, it.reviews, it.cart, it.advisor) }
    val st by vm.state.collectAsStateWithLifecycle()
    val c = Bakery.colors
    LaunchedEffect(Unit) { vm.messages.flow.collect(onMessage) }
    var ask by remember { mutableStateOf<Ask?>(null) }
    val o = st.order
    val me = st.me
    // Bấm nút việc ngay trên thẻ đơn thì mở luôn hộp thoại của việc đó
    var opened by rememberSaveable { mutableStateOf(!openMain) }
    LaunchedEffect(o == null || me == null) {
        if (!opened && o != null && me != null) { opened = true; ask = (if (me.isStaff) shopMain(o, me.isAdmin) else customerMain(o))?.second }
    }
    val flat = LocalPlain.current
    CompositionLocalProvider(LocalFlat provides flat) { Column(Modifier.fillMaxSize().background(if (flat) c.surface else c.background).imePadding()) {
        TopNav("Đơn #$orderId", onBack, Modifier.statusBarsPadding(), trailing = { if (o != null) StatusBadge(o.status, o.needsQuote) })
        if (o == null || me == null) {
            EmptyState(Ico.Receipt, if (st.loading) "Đang tải đơn…" else "Không tìm thấy đơn này. Có thể đơn thuộc tài khoản khác hoặc quá cũ.")
            return@Column
        }
        val shop = me.isStaff
        LazyColumn(Modifier.weight(1f), contentPadding = if (flat) PaddingValues(bottom = 16.dp) else PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(if (flat) 0.dp else 12.dp)) {
            item { TurnCard(o, shop, me.isAdmin, vm.busy, st.overLimit) { ask = it } }
            // Tiệm cần biết ngay khách là ai, hẹn giờ nào và gọi được luôn
            if (shop) item { ReceiveCard(o, shop) }
            o.proposal?.let { p -> item { ProposalCard(o, p) } }
            // Đang trao đổi thì lời hai bên là quan trọng nhất, đặt ngay dưới việc cần làm
            val talking = o.needsQuote && o.status == OrderStatus.WAITING
            val rows = o.log.asReversed()
            fun log() {
                item { LogHeader(o, talking) }
                itemsIndexed(rows, key = { i, _ -> "log-${o.log.size - i}" }) { _, it ->
                    Box(if (flat) Modifier.padding(horizontal = 18.dp, vertical = 6.dp) else Modifier) { LogRow(it, if (shop) Side.SHOP else Side.CUSTOMER, me.uid) }
                }
                if (talking && flat) item { Divider(Modifier.padding(top = 10.dp)) }
            }
            if (talking) log()
            if (o.quoteItems.isNotEmpty()) item { QuoteCard(o) }
            // Đơn tiệm lập từ cuộc nhắn thì khách không điền phiếu, khỏi bày một thẻ toàn "Chưa nói"
            o.brief?.takeIf { b -> listOf(b.occasion, b.people, b.allergy, b.story).any(String::isNotBlank) }?.let { b -> item { BriefCard(o, b, shop) } }
            item { ItemsCard(o, shop, st.products) { ask = it } }
            if (!shop) item { SectionCard("Tiến độ") { Timeline(o) } }
            if (o.total > 0) item { MoneyCard(o, shop, me.isAdmin) { ask = it } }
            if (shop) item { SectionCard("Tiến độ") { Timeline(o) } }
            else item { ReceiveCard(o, shop) }
            if (!talking) log()
            item { Column(Modifier.padding(horizontal = if (flat) 18.dp else 0.dp, vertical = if (flat) 8.dp else 0.dp)) {
                ChipFlow {
                    if (!shop && !o.isCustom && o.lines.isNotEmpty() && !o.status.isActive) SoftButton("Đặt lại đơn này", { vm.reorder(o, onReordered) }, icon = Ico.Cart)
                    if (!shop && o.status == OrderStatus.DONE && !st.reviewed && !o.isCustom) SoftButton("Đánh giá bánh", { ask = Ask.REVIEW }, icon = Ico.Star)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    TextLink("Hủy và hoàn tiền", { onPolicy("refund") })
                    TextLink("Khiếu nại", { onPolicy("complaint") })
                }
            } }
        }
        Composer(vm, if (shop) "Nhắn cho khách" else "Nhắn cho tiệm")
    } }
    if (o != null && me != null) Dialogs(o, me.isAdmin, ask, vm, st.overLimit, onMessage) { ask = it }
}

/** Đầu trang: đang chờ ai, việc cần làm và nút chính của bên đang xem. */
@Composable
private fun TurnCard(o: Order, shop: Boolean, isAdmin: Boolean, busy: Boolean, overLimit: List<String>, open: (Ask) -> Unit) {
    val c = Bakery.colors
    val turn = OrderFlow.turn(o, TimeUtil.now())
    val mine = turn.waitingOn == if (shop) Side.SHOP else Side.CUSTOMER
    val late = o.status.isAgreed && o.receiveAt in 1 until TimeUtil.now()
    BakeryCard(background = if (mine) c.accentSoft else c.surface) {
        if (turn.waitingOn != null) Text(if (mine) "Đến lượt bạn" else if (shop) "Đang chờ khách" else "Đang chờ tiệm", style = if (shop) Bakery.type.muted else Bakery.type.eyebrow, color = if (shop) c.muted else c.accentInk)
        Text(if (shop) turn.forShop else turn.forCustomer, style = Bakery.type.title, modifier = Modifier.padding(top = 2.dp))
        if (late) Text("Đã quá giờ hẹn ${TimeUtil.receiveLabel(o.receiveAt)}.", style = Bakery.type.body, color = c.bad, modifier = Modifier.padding(top = 4.dp))
        if (o.status == OrderStatus.CANCELLED && o.cancelReason.isNotBlank())
            Text("${if (o.cancelledBy == Side.SHOP.key) "Tiệm" else "Khách"} hủy: ${o.cancelReason}", style = Bakery.type.body, color = c.muted, modifier = Modifier.padding(top = 4.dp))
        if (shop && o.status == OrderStatus.WAITING) overLimit.forEach { Text("Vượt sức làm. $it", style = Bakery.type.body, color = c.warn, modifier = Modifier.padding(top = 4.dp)) }
        val main: Pair<String, Ask>? = if (shop) shopMain(o, isAdmin) else customerMain(o)
        val others = if (shop) shopOthers(o) else customerOthers(o)
        if (main != null) PrimaryButton(main.first, { open(main.second) }, Modifier.fillMaxWidth().padding(top = 12.dp), loading = busy)
        if (others.isNotEmpty()) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Phía tiệm chỉ một nút đậm là bước tiếp theo; việc phụ là nút xám, từ chối và hủy chỉ là chữ đỏ
            others.forEach { (t, a) ->
                if (!shop) OutlineButton(t, { open(a) }, Modifier.weight(1f), small = true, enabled = !busy)
                else if (a == Ask.SHOP_CANCEL) TextButton({ open(a) }, enabled = !busy, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(t, style = Bakery.type.label, color = c.bad) }
                else SoftButton(t, { if (!busy) open(a) })
            }
        }
    }
}

internal fun shopMain(o: Order, isAdmin: Boolean): Pair<String, Ask>? = when {
    o.openIssue != null -> "Trả lời khiếu nại" to Ask.RESOLVE
    o.openCancelRequest != null -> "Đồng ý hủy, chốt tiền hoàn" to Ask.SHOP_CANCEL
    o.refundLeft > 0 -> if (isAdmin) "Ghi đã hoàn tiền" to Ask.REFUND else null
    o.openTransfer != null -> "Đã thấy tiền về" to Ask.MONEY
    o.proposal != null -> null
    o.status == OrderStatus.WAITING -> when {
        !o.needsQuote -> "Xem lại và nhận đơn" to Ask.CONFIRM
        o.talk >= 2 || o.quoteNo > 0 -> (if (o.shopTalks) "Gửi phiếu chốt" else "Gửi phiếu chốt luôn") to Ask.QUOTE
        o.customerTalks -> null
        o.brief == null || o.brief.contact == ContactWay.APP -> "Soạn câu hỏi cho khách" to Ask.HELP
        else -> "Ghi lại cuộc trao đổi" to Ask.TALK
    }
    o.status == OrderStatus.QUOTED -> "Sửa và gửi lại phiếu" to Ask.QUOTE
    o.status == OrderStatus.AWAITING_DEPOSIT -> "Ghi nhận tiền cọc" to Ask.MONEY
    o.status == OrderStatus.CONFIRMED -> "Bắt đầu làm bánh" to Ask.FINISH
    o.status == OrderStatus.IN_PROGRESS -> "Báo bánh đã xong" to Ask.FINISH
    o.status == OrderStatus.READY && o.delivery == DeliveryMethod.SHIP -> "Bắt đầu giao" to Ask.FINISH
    o.status == OrderStatus.READY || o.status == OrderStatus.DELIVERING ->
        if (o.due > 0) "Thu ${o.due.vnd()} còn lại" to Ask.MONEY else "Hoàn tất đơn" to Ask.FINISH
    else -> null
}

internal fun shopOthers(o: Order): List<Pair<String, Ask>> = buildList {
    if (o.needsQuote && o.status == OrderStatus.WAITING) {
        if (shopMain(o, true)?.second != Ask.TALK) add("Ghi cuộc gọi" to Ask.TALK)
        if (shopMain(o, true)?.second != Ask.HELP) add("Trợ lý soạn nháp" to Ask.HELP)
    }
    if (o.proposal != null) add("Rút đề nghị đổi" to Ask.WITHDRAW)
    else if (o.canPropose) add("Đổi phiếu" to Ask.QUOTE)
    if (o.openTransfer != null && o.openIssue == null && o.openCancelRequest == null && o.refundLeft == 0L) add("Chưa thấy tiền" to Ask.NOT_FOUND)
    if (o.openCancelRequest != null) add("Trả lời, chưa đồng ý hủy" to Ask.KEEP)
    if (o.status == OrderStatus.DELIVERING) add("Giao chưa được" to Ask.DELIVERY_FAILED)
    if (o.status.isActive && o.openCancelRequest == null) add((if (o.status == OrderStatus.WAITING) "Từ chối" else "Hủy đơn") to Ask.SHOP_CANCEL)
}

internal fun customerMain(o: Order): Pair<String, Ask>? = when {
    o.refundUnseen -> "Tôi đã nhận tiền hoàn" to Ask.FINISH
    o.status == OrderStatus.QUOTED && !(o.quoteUntil in 1 until TimeUtil.now()) -> "Xem và đồng ý phiếu chốt" to Ask.ACCEPT
    o.proposal != null -> "Xem đề nghị đổi" to Ask.SEE_CHANGE
    o.openTalkNote != null && o.status == OrderStatus.WAITING -> "Đúng như đã trao đổi" to Ask.TALK_OK
    o.status == OrderStatus.AWAITING_DEPOSIT && o.openTransfer == null -> "Đặt cọc ${o.depositMissing.vnd()}" to Ask.PAY
    o.status == OrderStatus.DONE && o.openIssue == null && o.log.none { it.type == LogType.RECEIVED_OK } && o.log.isNotEmpty() -> "Tôi đã nhận bánh, đúng đơn" to Ask.FINISH
    else -> null
}

private fun customerOthers(o: Order): List<Pair<String, Ask>> = buildList {
    if (o.proposal != null) { add("Giữ phiếu cũ" to Ask.KEEP_OLD); return@buildList }
    if (o.openTalkNote != null && o.status == OrderStatus.WAITING) add("Chưa đúng" to Ask.TALK_WRONG)
    if (o.status == OrderStatus.QUOTED) { add("Đề nghị sửa" to Ask.CHANGE); add("Không đặt nữa" to Ask.DECLINE) }
    else if (o.freeCancel) add("Hủy đơn" to Ask.CANCEL)
    else if (o.status.isActive && o.openCancelRequest == null) add("Xin hủy đơn" to Ask.CANCEL)
    if (o.canReportIssue(TimeUtil.now()) && o.openIssue == null) add("Bánh có vấn đề" to Ask.ISSUE)
}

@Composable
private fun QuoteCard(o: Order) {
    val c = Bakery.colors
    val expired = o.status == OrderStatus.QUOTED && o.quoteUntil in 1 until TimeUtil.now()
    SectionCard("Phiếu chốt lần ${o.quoteNo}", when {
        o.status == OrderStatus.WAITING -> "khách muốn sửa"
        o.status != OrderStatus.QUOTED -> if (o.log.any { it.type == LogType.QUOTE_ACCEPTED }) "đã chốt" else null
        expired -> "đã hết hạn"
        o.quoteUntil > 0 -> "đến ${TimeUtil.receiveLabel(o.quoteUntil)}"
        else -> null
    }) {
        DealRows(o.deal, o.receiveAt, o.delivery, o.address)
        o.quoteItems.forEach { KeyValue(it.label, it.amount.vnd(), Modifier.padding(top = 4.dp)) }
        if (o.shippingFee > 0) KeyValue("Phí giao", o.shippingFee.vnd(), Modifier.padding(top = 4.dp))
        if (o.discount > 0) KeyValue("Giảm giá đã hứa", "−" + o.discount.vnd(), Modifier.padding(top = 4.dp))
        Divider(Modifier.padding(vertical = 8.dp))
        KeyValue("Tổng cộng", o.total.vnd(), emphasize = true)
        KeyValue("Cọc trước khi làm", o.deposit.vnd())
        if (o.quoteNote.isNotBlank()) Text("Lời nhắn của tiệm: ${o.quoteNote}", style = Bakery.type.body, color = c.text, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Phần bánh trong phiếu: làm gì, viết gì, tránh gì, giao lúc nào, ở đâu. */
@Composable
internal fun DealRows(d: CakeDeal?, at: Long, how: DeliveryMethod, address: String) {
    if (d != null) {
        Text(d.cake, style = Bakery.type.body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(bottom = 6.dp))
        KeyValue("Chữ trên bánh", d.cakeText.ifBlank { "Không viết chữ" })
        KeyValue("Cần tránh", d.avoid.ifBlank { "Chưa ghi" }, Modifier.padding(top = 4.dp))
    }
    KeyValue(if (how == DeliveryMethod.SHIP) "Giao lúc" else "Nhận lúc", TimeUtil.receiveLabel(at), Modifier.padding(top = 4.dp))
    KeyValue("Tại", if (how == DeliveryMethod.SHIP) address.ifBlank { "Chưa có địa chỉ" } else Shop.settings.address, Modifier.padding(top = 4.dp))
    Divider(Modifier.padding(vertical = 8.dp))
}

/** Đề nghị đổi: chỉ ra đúng chỗ khác so với phiếu đang có hiệu lực. */
internal fun changesOf(o: Order, p: Proposal): List<Triple<String, String, String>> = buildList {
    val d = o.deal ?: dealOf(o)
    fun row(name: String, a: String, b: String) { if (a != b) add(Triple(name, a.ifBlank { "không có" }, b.ifBlank { "không có" })) }
    row("Bánh", d.cake, p.deal.cake); row("Chữ trên bánh", d.cakeText, p.deal.cakeText); row("Cần tránh", d.avoid, p.deal.avoid)
    row("Giờ nhận", TimeUtil.receiveLabel(o.receiveAt), TimeUtil.receiveLabel(p.receiveAt)); row("Địa chỉ", o.address, p.address)
    row("Tiền bánh", o.subtotal.vnd(), p.subtotal.vnd()); row("Phí giao", o.shippingFee.vnd(), p.shippingFee.vnd()); row("Tổng cộng", o.total.vnd(), p.total.vnd())
}

@Composable
internal fun ChangeRows(o: Order, p: Proposal) {
    val c = Bakery.colors
    val rows = changesOf(o, p)
    if (rows.isEmpty()) Text("Các khoản tiền được chia lại, tổng không đổi.", style = Bakery.type.body)
    rows.forEach { (name, a, b) ->
        Text(name, style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 6.dp))
        Text(b, style = Bakery.type.body.copy(fontWeight = FontWeight.SemiBold))
        Text("Phiếu cũ: $a", style = Bakery.type.muted, color = c.muted)
    }
    val back = o.received - p.total
    if (back > 0) Text("Bạn đã trả ${o.received.vnd()}, tiệm phải hoàn lại ${back.vnd()}.", style = Bakery.type.body, color = c.warn, modifier = Modifier.padding(top = 8.dp))
    if (p.note.isNotBlank()) Text("Lời nhắn của tiệm: ${p.note}", style = Bakery.type.body, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ProposalCard(o: Order, p: Proposal) = SectionCard("Đề nghị đổi phiếu", "chờ khách đồng ý") {
    ChangeRows(o, p)
    Text("Phiếu đã chốt vẫn giữ nguyên tới khi khách đồng ý.", style = Bakery.type.muted, color = Bakery.colors.muted, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun BriefCard(o: Order, b: Brief, shop: Boolean) = SectionCard(if (shop) "Khách kể" else "Bạn đã kể cho tiệm") {
    fun String.shown() = ifBlank { "Chưa nói" }
    KeyValue("Dịp", b.occasion.shown())
    KeyValue("Số người ăn", b.people.shown(), Modifier.padding(top = 4.dp))
    KeyValue("Dị ứng, kiêng", b.allergy.shown(), Modifier.padding(top = 4.dp))
    KeyValue("Muốn liên lạc qua", b.contact.label, Modifier.padding(top = 4.dp))
    if (b.story.isNotBlank()) Text(b.story, style = Bakery.type.body, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ItemsCard(o: Order, shop: Boolean, products: List<Product>, open: (Ask) -> Unit) {
    val c = Bakery.colors
    SectionCard(if (o.isCustom) "Bánh đặt riêng" else if (o.needsQuote) "Mẫu khách chọn" else "Món đã đặt", if (o.needsQuote && o.total <= 0) "giá liên hệ" else null) {
        o.custom?.let { s ->
            Row {
                Thumb(o.imageKey, 64.dp, s.referenceImageUrl)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    KeyValue("Cỡ", "${s.size}, ${s.tiers}")
                    KeyValue("Cốt, nhân", "${s.base}, ${s.filling}")
                    KeyValue("Màu", s.color)
                    if (s.cakeText.isNotBlank()) KeyValue("Chữ trên bánh", "“${s.cakeText}”")
                    KeyValue("Ngân sách", s.budget)
                }
            }
            if (s.referenceImageUrl.isNotBlank()) TextLink("Xem ảnh mẫu ›", { open(Ask.PHOTO) })
            if (s.aiImageUrl.isNotBlank()) TextLink("Ảnh AI vẽ theo mô tả, chỉ để hình dung ›", { open(Ask.AI_PHOTO) })
        }
        o.lines.forEach { l ->
            Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                val p = products.firstOrNull { it.id == l.productId }
                Thumb(p?.imageKey ?: o.imageKey, 44.dp, p?.imageUrl.orEmpty())
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(l.name, style = Bakery.type.body.copy(fontWeight = FontWeight.SemiBold))
                    Text(listOf(l.option, l.cakeText.takeIf { it.isNotBlank() }?.let { "chữ “$it”" }).filterNotNull().joinToString(", "), style = Bakery.type.muted, color = c.muted)
                    Text(if (l.unitPrice > 0) "${l.unitPrice.vnd()} × ${l.quantity}" else "Số lượng ${l.quantity}", style = Bakery.type.muted, color = c.muted)
                }
                if (l.unitPrice > 0) Text((l.unitPrice * l.quantity).vnd(), style = Bakery.type.body.copy(fontWeight = FontWeight.SemiBold))
            }
        }
        if (o.lines.isNotEmpty() && !o.needsQuote) {
            Divider(Modifier.padding(bottom = 8.dp))
            KeyValue("Tiền bánh", o.subtotal.vnd())
            KeyValue("Phí giao", if (o.shippingFee > 0) o.shippingFee.vnd() else if (o.delivery == DeliveryMethod.SHIP) "Miễn phí" else "Không có")
            if (o.discount > 0) KeyValue("Giảm giá", "−" + o.discount.vnd())
            KeyValue("Tổng cộng", o.total.vnd(), Modifier.padding(top = 4.dp), emphasize = true)
        }
        if (o.note.isNotBlank()) Text("${if (shop) "Khách ghi chú" else "Bạn ghi chú"}: ${o.note}", style = Bakery.type.body, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Tiền của đơn: số nào cũng cộng được từ các dòng trong sổ ghi bên dưới. */
@Composable
private fun MoneyCard(o: Order, shop: Boolean, isAdmin: Boolean, open: (Ask) -> Unit) {
    val c = Bakery.colors
    SectionCard("Tiền", o.payment.label.takeIf { !o.needsQuote }) {
        KeyValue("Tổng đơn", o.total.vnd())
        KeyValue("Tiệm đã nhận", o.received.vnd())
        o.log.filter { it.type == LogType.MONEY_IN || it.type == LogType.MONEY_FIX || it.type == LogType.REFUND_OUT }.forEach {
            val sign = if (it.type == LogType.REFUND_OUT) "Hoàn " else ""
            Text("$sign${it.amount.vnd()}  ${it.method?.label ?: "Sửa ghi nhầm"}${if (it.ref.isNotBlank()) ", mã ${it.ref}" else ""}, ${TimeUtil.receiveLabel(it.at)}",
                style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(start = 10.dp))
        }
        if (o.status != OrderStatus.CANCELLED) KeyValue("Còn phải trả", o.due.vnd(), Modifier.padding(top = 4.dp), emphasize = true)
        if (o.refundDue > 0) {
            KeyValue("Tiệm phải hoàn", o.refundDue.vnd())
            KeyValue("Đã hoàn", o.refunded.vnd())
        }
        if (o.received == 0L && o.log.isEmpty()) Text("Đơn từ bản cũ, chưa có sổ ghi tiền.", style = Bakery.type.muted, color = c.muted)
        val row = buildList {
            if (shop) {
                if (o.status.isAgreed && o.due > 0 && o.openTransfer == null) add("Ghi nhận tiền" to Ask.MONEY)
                if (o.status == OrderStatus.CANCELLED) add("Tiền về muộn" to Ask.MONEY)
                if (isAdmin && o.received > o.refunded) add("Sửa ghi nhầm" to Ask.FIX)
            } else if (o.status.isAgreed && o.due > 0 && o.openTransfer == null) {
                if (Shop.settings.canTakeDeposit) add("Chuyển khoản" to Ask.PAY)
                add("Tôi đã chuyển" to Ask.REPORT)
            }
        }
        if (row.isNotEmpty()) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { (t, a) -> SoftButton(t, { open(a) }) } }
    }
}

@Composable
private fun ReceiveCard(o: Order, shop: Boolean) {
    val ctx = LocalContext.current
    SectionCard(if (o.delivery == DeliveryMethod.SHIP) "Giao tận nơi" else "Nhận tại tiệm") {
        KeyValue("Hẹn", TimeUtil.receiveLabel(o.receiveAt))
        KeyValue("Địa chỉ", if (o.delivery == DeliveryMethod.SHIP) o.address.ifBlank { "Chưa có" } else Shop.settings.address)
        KeyValue("Người nhận", o.customerName)
        KeyValue("Điện thoại", o.customerPhone.ifBlank { "Chưa có" }.replace(' ', '\u00A0'))
        val phone = if (shop) o.customerPhone else Shop.settings.phone
        if (phone.isNotBlank()) Box(Modifier.padding(top = 10.dp)) { ChipFlow {
            SoftButton(if (shop) "Gọi khách" else "Gọi tiệm", { ctx.open(Intent.ACTION_DIAL, "tel:" + phone.filter { it.isDigit() || it == '+' }) }, icon = Ico.Phone)
            SoftButton("Nhắn Zalo", { ctx.open(Intent.ACTION_VIEW, "https://zalo.me/" + phone.filter(Char::isDigit)) }, icon = Ico.Chat)
            if (shop && o.delivery == DeliveryMethod.SHIP && o.address.isNotBlank())
                SoftButton("Mở bản đồ", { ctx.open(Intent.ACTION_VIEW, "geo:0,0?q=" + Uri.encode(o.address)) }, icon = Ico.Truck)
        } }
    }
}

private fun Context.open(action: String, uri: String) { runCatching { startActivity(Intent(action, Uri.parse(uri))) } }

@Composable
private fun LogHeader(o: Order, talking: Boolean) {
    Column(if (LocalFlat.current) Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 4.dp) else Modifier.padding(top = 6.dp)) {
        Text(if (talking) "Trao đổi" else "Sổ ghi của đơn", style = Bakery.type.h2)
        Text(if (o.log.isEmpty()) "Đơn đặt từ bản cũ nên chưa có sổ ghi." else if (talking) "Mới nhất ở trên. Viết ở ô dưới cùng, hai bên cùng thấy và không xoá được." else "Hai bên cùng thấy. Đã ghi thì không sửa, không xoá được.",
            style = Bakery.type.muted, color = Bakery.colors.muted)
    }
}

/** Một dòng sổ ghi: lời nhắn hiện dạng bong bóng, việc và tiền hiện dạng dòng có mốc giờ. */
@Composable
private fun LogRow(e: LogEntry, me: Side, myUid: String) {
    val c = Bakery.colors
    val own = e.side == me
    // Tiệm có nhiều người: chỉ ghi "Bạn" khi đúng là mình làm
    val who = if (e.uid == myUid) "Bạn" else if (e.side == Side.SHOP) "Tiệm, ${e.name}" else e.name
    if (e.type == LogType.MESSAGE) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (own) Alignment.End else Alignment.Start) {
            Text(e.text, style = Bakery.type.body, color = if (own) c.onPrimary else c.text,
                modifier = Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(14.dp)).background(if (own) c.primary else if (LocalPlain.current) c.soft else c.surface).holdToCopy(e.text).padding(horizontal = 12.dp, vertical = 8.dp))
            Text("$who, ${TimeUtil.receiveLabel(e.at)}", style = Bakery.type.muted.copy(fontSize = 11.5.sp), color = c.muted, modifier = Modifier.padding(top = 2.dp))
        }
        return
    }
    val tone = when (e.type) {
        LogType.MONEY_IN, LogType.REFUND_OUT, LogType.REFUND_SEEN, LogType.RECEIVED_OK, LogType.DONE, LogType.TALK_OK, LogType.QUOTE_ACCEPTED, LogType.CHANGE_ACCEPTED -> c.ok
        LogType.CANCELLED, LogType.CANCEL_REQUEST, LogType.ISSUE, LogType.QUOTE_DECLINED, LogType.DELIVERY_FAILED -> c.bad
        LogType.TRANSFER_NOT_FOUND, LogType.MONEY_FIX, LogType.QUOTE_CHANGE, LogType.CHANGE_SENT, LogType.CHANGE_REJECTED -> c.warn
        else -> c.primary
    }
    Row(Modifier.fillMaxWidth()) {
        Box(Modifier.padding(top = 6.dp).size(9.dp).clip(CircleShape).background(tone))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text(e.type.title, style = Bakery.type.body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                if (e.amount != 0L) Text(e.amount.vnd(), style = Bakery.type.body.copy(fontWeight = FontWeight.SemiBold), color = tone)
            }
            val detail = listOfNotNull(e.method?.label, e.ref.takeIf { it.isNotBlank() }?.let { "mã $it" }).joinToString(", ")
            if (detail.isNotBlank()) Text(detail, style = Bakery.type.muted, color = c.text)
            if (e.text.isNotBlank()) Text(e.text, style = Bakery.type.body, color = c.text)
            Text("$who, ${TimeUtil.receiveLabel(e.at)}", style = Bakery.type.muted.copy(fontSize = 11.5.sp), color = c.muted)
        }
    }
}

@Composable
private fun Composer(vm: OrderDetailViewModel, hint: String) {
    val c = Bakery.colors
    Column(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding()) {
        Divider()
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BakeryTextField(vm.draft, { vm.draft = it.take(OrderFlow.TEXT_MAX) }, Modifier.weight(1f), placeholder = hint)
            Spacer(Modifier.width(8.dp))
            IconCircleButton(Ico.Send, "Gửi lời nhắn", vm::send, background = if (vm.draft.isBlank()) c.soft else c.primary,
                tint = if (vm.draft.isBlank()) c.muted else c.onPrimary, border = false)
        }
    }
}

@Composable
private fun Dialogs(o: Order, isAdmin: Boolean, ask: Ask?, vm: OrderDetailViewModel, overLimit: List<String>, onMessage: (String) -> Unit, set: (Ask?) -> Unit) {
    val close = { set(null) }
    fun go(a: OrderAction, ok: String) { set(null); vm.act(a, ok) }
    val c = Bakery.colors
    when (ask) {
        null -> Unit
        // Phiếu đang có hiệu lực thì chỉ đề nghị đổi, giữ nguyên nội dung cũ để tiệm tự sửa
        Ask.QUOTE -> if (o.status.isAgreed) QuoteDialog(o, vm.assist?.deal, close) { go(it, "Đã gửi đề nghị đổi, chờ khách đồng ý") }
            else QuoteFromTalk(o, close, { vm.readSlip(o) }) { go(it, "Đã gửi phiếu chốt cho khách") }
        Ask.CONFIRM -> FormDialog("Nhận đơn #${o.id}?", "Nhận đơn là cam kết làm đúng món, đúng giờ, đúng giá này.", "Nhận đơn", true, close, { go(OrderAction.Confirm(), "Đã nhận đơn, khách thấy trong đơn của mình") }) {
            o.lines.forEach { KeyValue("${it.name}, ${it.option}", "×${it.quantity}") }
            KeyValue("Giờ nhận", TimeUtil.receiveLabel(o.receiveAt))
            KeyValue("Khách trả", o.total.vnd())
            KeyValue("Trước khi làm", if (o.needsDeposit) "chờ cọc ${o.deposit.vnd()}" else "không cần cọc")
            overLimit.forEach { Text("Vượt sức làm. $it", style = Bakery.type.body, color = c.warn, modifier = Modifier.padding(top = 6.dp)) }
        }
        Ask.MONEY -> MoneyInDialog(o, close) { go(it, "Đã ghi ${it.amount.vnd()} vào sổ của đơn") }
        Ask.NOT_FOUND -> TextDialog("Chưa thấy tiền về", "Khách báo chuyển ${o.openTransfer?.amount?.vnd().orEmpty()}, mã ${o.openTransfer?.ref.orEmpty()}.", "Nhắn khách kiểm tra gì",
            "Ví dụ: sao kê đến 10:30 chưa có khoản này, bạn xem lại số tài khoản nhận", "Gửi khách", 3, close) { go(OrderAction.TransferNotFound(it), "Đã báo khách kiểm tra lại") }
        Ask.FIX -> FixMoneyDialog(o, close) { go(it, "Đã thêm dòng sửa vào sổ") }
        Ask.REFUND -> RefundDialog(o, close) { go(it, "Đã ghi khoản hoàn, chờ khách xác nhận") }
        Ask.SHOP_CANCEL -> ShopCancelDialog(o, isAdmin, close) { go(it, "Đã hủy đơn ${o.id}") }
        Ask.KEEP -> TextDialog("Trả lời yêu cầu hủy", "Khách viết: “${o.openCancelRequest?.text.orEmpty()}”. Gửi xong đơn làm tiếp, khách vẫn nhắn lại được.", "Lời nhắn cho khách",
            "Ví dụ: bánh đã nướng xong cốt, tiệm đổi giờ giao được không?", "Gửi khách", 5, close) { go(OrderAction.Message(it), "Đã trả lời khách") }
        Ask.RESOLVE -> ResolveIssueDialog(o, isAdmin, close) { go(it, "Đã trả lời khách") }
        Ask.DELIVERY_FAILED -> TextDialog("Giao chưa được", "Đơn quay về bước đã làm xong để hẹn giao lại.", "Lý do", "Ví dụ: gọi 3 lần khách không nghe máy", "Ghi lại", 3, close) {
            go(OrderAction.DeliveryFailed(it), "Đã ghi, hẹn khách giao lại nhé") }
        // Bước chỉ cần xác nhận một câu: chuyển trạng thái (tiệm), đã nhận bánh hoặc tiền hoàn (khách)
        Ask.FINISH -> {
            val staff = vm.state.value.me?.isStaff == true
            val (title, hint, action) = when {
                !staff && o.refundUnseen -> Triple("Đã nhận ${o.refunded.vnd()}?", "Chỉ bấm khi tiền đã vào tài khoản hoặc đã cầm trên tay.", OrderAction.ConfirmRefund)
                !staff -> Triple("Đã nhận đúng bánh?", "Bánh sai hoặc hỏng thì chọn “Bánh có vấn đề” thay vì nút này.", OrderAction.ConfirmReceived)
                else -> Triple(shopMain(o, isAdmin)?.first.orEmpty() + "?", when (o.status) {
                    OrderStatus.CONFIRMED -> "Từ lúc này khách không tự hủy được nữa, chỉ gửi yêu cầu."
                    OrderStatus.IN_PROGRESS -> "Đơn bên khách chuyển sang “Đã làm xong”."
                    OrderStatus.READY -> if (o.delivery == DeliveryMethod.SHIP) "Đơn bên khách chuyển sang “Đang giao”." else "Đã thu đủ ${o.total.vnd()} và giao bánh cho khách."
                    else -> "Đã thu đủ ${o.total.vnd()} và giao bánh cho khách."
                }, OrderAction.Advance)
            }
            FormDialog(title, hint, "Xác nhận", true, close, { go(action, "Đã ghi vào sổ của đơn") })
        }
        Ask.TALK -> TalkNoteDialog(o, close) { go(it, "Đã ghi, chờ khách xác nhận") }
        Ask.HELP -> AssistDialog(o, vm, close) { go(OrderAction.Message(it), "Đã gửi khách") }
        Ask.TALK_OK -> FormDialog("Xác nhận nội dung trao đổi?", "Bấm xác nhận nếu đúng như bạn và tiệm đã nói. Chưa đúng thì chọn “Chưa đúng” để nhắn lại.", "Đúng rồi", true, close,
            { go(OrderAction.ConfirmTalk, "Đã xác nhận, chờ tiệm gửi phiếu chốt") }) { Text(o.openTalkNote?.text.orEmpty(), style = Bakery.type.body) }
        Ask.TALK_WRONG -> TextDialog("Chưa đúng chỗ nào", "Tiệm ghi: “${o.openTalkNote?.text.orEmpty()}”", "Bạn sửa lại giúp tiệm", "Ví dụ: bánh 20cm chứ không phải 18cm", "Gửi tiệm", 3, close) {
            go(OrderAction.Message("Chưa đúng: $it"), "Đã gửi tiệm") }
        Ask.SEE_CHANGE -> { val p = o.proposal; if (p == null) close() else FormDialog("Tiệm đề nghị đổi", "Bạn đồng ý thì phiếu mới thay phiếu cũ. Không đồng ý thì tiệm vẫn phải làm đúng phiếu đã chốt.", "Đồng ý đổi", true, close,
            { go(OrderAction.AcceptChange(p.no), "Đã đổi phiếu theo đề nghị") }) { ChangeRows(o, p) } }
        Ask.KEEP_OLD -> TextDialog("Giữ phiếu cũ", "Tiệm làm đúng theo phiếu đã chốt.", "Nhắn tiệm (không bắt buộc)", "", "Giữ phiếu cũ", 0, close) { go(OrderAction.RejectChange(it), "Phiếu cũ giữ nguyên") }
        Ask.WITHDRAW -> FormDialog("Rút đề nghị đổi?", "Phiếu đã chốt giữ nguyên, đơn làm tiếp như cũ.", "Rút đề nghị", true, close, { go(OrderAction.WithdrawChange, "Đã rút đề nghị") })
        Ask.ACCEPT -> FormDialog("Đồng ý phiếu chốt?", "Đọc kỹ từng dòng. Đồng ý xong phiếu được chốt, muốn đổi phải hai bên cùng đồng ý. Tiệm giữ lịch làm bánh khi nhận được cọc.", "Đồng ý", true, close, { go(OrderAction.AcceptQuote(o.quoteNo), "Đã chốt phiếu, bạn đặt cọc để tiệm giữ lịch") }, dismiss = "Xem lại") {
            DealRows(o.deal, o.receiveAt, o.delivery, o.address)
            o.quoteItems.forEach { KeyValue(it.label, it.amount.vnd()) }
            if (o.shippingFee > 0) KeyValue("Phí giao", o.shippingFee.vnd())
            if (o.discount > 0) KeyValue("Giảm giá đã hứa", "−" + o.discount.vnd())
            KeyValue("Tổng cộng", o.total.vnd(), emphasize = true)
            KeyValue("Cọc trước", o.deposit.vnd())
            KeyValue("Trả khi nhận bánh", (o.total - o.deposit).vnd())
            Text("Hủy trước khi tiệm bắt đầu làm: hoàn đủ. Sau đó: hai bên thỏa thuận trong đơn.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 8.dp))
        }
        Ask.CHANGE -> TextDialog("Đề nghị sửa phiếu", "Hai bên trao đổi tiếp, tiệm gửi phiếu mới. Phiếu này hết hiệu lực.", "Bạn muốn sửa gì", "Ví dụ: bỏ hoa kem, giữ trong khoảng 450.000đ", "Gửi tiệm", 3, close) {
            go(OrderAction.AskQuoteChange(it), "Đã gửi đề nghị cho tiệm") }
        Ask.DECLINE -> TextDialog("Không đặt nữa", "Yêu cầu sẽ kết thúc, bạn không mất phí.", "Lý do (không bắt buộc)", "", "Không đặt nữa", 0, close) { go(OrderAction.DeclineQuote(it), "Đã báo tiệm") }
        Ask.PAY -> if (Shop.settings.canTakeDeposit) PayDialog(o, close, onMessage) { set(Ask.REPORT) }
            else FormDialog("Tiệm chưa có tài khoản nhận tiền", "Bạn gọi ${Shop.settings.phone} hoặc đặt cọc tiền mặt tại tiệm. Đừng chuyển vào số tài khoản nhận được từ nơi khác.", "Đã hiểu", true, close, close)
        Ask.REPORT -> ReportTransferDialog(o, close) { go(it, "Đã báo tiệm, chờ tiệm đối chiếu") }
        Ask.CANCEL -> CustomerCancelDialog(o, close) { r -> if (o.freeCancel) go(OrderAction.CustomerCancel(r), "Đã hủy đơn ${o.id}") else go(OrderAction.RequestCancel(r), "Đã gửi yêu cầu, chờ tiệm trả lời") }
        Ask.ISSUE -> TextDialog("Bánh có vấn đề", "Tiệm trả lời ngay trong đơn. Bạn giữ lại ảnh chụp bánh để đối chiếu.", "Vấn đề là gì", "Ví dụ: chữ trên bánh sai tên", "Gửi tiệm", 5, close) {
            go(OrderAction.ReportIssue(it), "Đã gửi, chờ tiệm trả lời") }
        Ask.REVIEW -> ReviewDialog(o, close) { s, t -> set(null); vm.review(o, s, t) }
        Ask.PHOTO -> ReferencePhotoDialog(o.id, o.custom?.referenceImageUrl.orEmpty(), close)
        Ask.AI_PHOTO -> ReferencePhotoDialog(o.id, o.custom?.aiImageUrl.orEmpty(), close)
    }
}
