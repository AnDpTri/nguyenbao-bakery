package vn.nguyenbao.bakery.ui.orders

import vn.nguyenbao.bakery.domain.model.SlipReady
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.LaunchedEffect
import vn.nguyenbao.bakery.ui.components.ChipFlow
import vn.nguyenbao.bakery.domain.model.dealOf
import vn.nguyenbao.bakery.domain.model.ContactWay
import vn.nguyenbao.bakery.domain.model.CakeDeal
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import vn.nguyenbao.bakery.domain.model.CancelReasons
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.MoneyMethod
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderAction
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.QuoteItem
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.FieldLabel
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

/** Khung hộp thoại có tiêu đề, giải thích hệ quả và hai nút. Mọi bước liên quan tới tiền đều đi qua đây trước khi ghi. */
@Composable
fun FormDialog(title: String, hint: String, confirm: String, enabled: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit,
               dismiss: String = "Đóng", content: @Composable () -> Unit = {}) {
    val c = Bakery.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.imePadding().heightIn(max = 620.dp).clip(RoundedCornerShape(20.dp)).background(c.surface).padding(20.dp)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Text(title, style = Bakery.type.h2)
                if (hint.isNotBlank()) Text(hint, style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                content()
            }
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlineButton(dismiss, onDismiss, Modifier.weight(1f), small = true)
                PrimaryButton(confirm, onConfirm, Modifier.weight(1.3f), small = true, enabled = enabled)
            }
        }
    }
}

/** Ô nhập tiền: chỉ nhận số, hiện lại số đã tách nghìn để không gõ thừa thiếu số 0. */
@Composable
fun MoneyField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, placeholder: String = "0") {
    val n = value.toLongOrNull() ?: 0
    BakeryTextField(value, { onChange(it.filter(Char::isDigit).trimStart('0').take(9)) }, modifier,
        label = if (n > 0) "$label: ${n.vnd()}" else label, placeholder = placeholder, keyboardType = KeyboardType.Number)
}

@Composable
private fun MethodPicker(method: MoneyMethod, onPick: (MoneyMethod) -> Unit) {
    FieldLabel("Hình thức")
    ChipGroup(MoneyMethod.entries.map { it.label }, method.ordinal, { onPick(MoneyMethod.entries[it]) }, Modifier.padding(bottom = 12.dp))
}

@Composable
private fun RefField(value: String, onChange: (String) -> Unit, required: Boolean = true) =
    BakeryTextField(value, onChange, label = if (required) "Mã giao dịch" else "Số phiếu thu (không bắt buộc)", placeholder = "Xem trong app ngân hàng".takeIf { required }.orEmpty(), maxLength = 40)

// ---------------------------------------------------------------- Tiệm

/** Yêu cầu bánh kem chưa có giá nên ưu đãi chỉ được ghi trong ghi chú, tiệm tự trừ khi báo giá */
private fun promosIn(note: String) = listOf("Voucher: ", "Đặt sớm Noel", "Combo Noel").any { it in note }

private class QuoteRow(label: String, amount: String) {
    var label by mutableStateOf(label)
    var amount by mutableStateOf(amount)
}

/** Phiếu chốt: bánh, giờ, chỗ và từng khoản tiền. Đơn đã chốt rồi thì đây là đề nghị đổi. */
@Composable
fun QuoteDialog(o: Order, draft: CakeDeal?, onDismiss: () -> Unit, onDelivery: ((DeliveryMethod) -> Unit)? = null, help: SlipReady? = null, onSend: (OrderAction.SendQuote) -> Unit) {
    val c = Bakery.colors
    val change = o.status.isAgreed
    val start = remember { o.deal ?: draft ?: dealOf(o) }
    var cake by remember { mutableStateOf(start.cake) }
    var words by remember { mutableStateOf(start.cakeText) }
    var avoid by remember { mutableStateOf(start.avoid) }
    var at by remember { mutableLongStateOf(o.receiveAt) }
    val ship = o.delivery == DeliveryMethod.SHIP
    var address by remember { mutableStateOf(o.address) }
    val rows = remember {
        mutableStateListOf<QuoteRow>().apply {
            when {
                o.quoteItems.isNotEmpty() -> o.quoteItems.forEach { add(QuoteRow(it.label, it.amount.toString())) }
                // Bánh kem không niêm yết giá: để trống cho tiệm tự ghi theo điều đã trao đổi
                o.lines.isNotEmpty() -> o.lines.forEach { add(QuoteRow(it.name.take(50) + if (it.quantity > 1) " ×${it.quantity}" else "", (it.unitPrice * it.quantity).takeIf { n -> n > 0 }?.toString().orEmpty())) }
                else -> { add(QuoteRow(listOfNotNull("Bánh", o.custom?.tiers, o.custom?.size).joinToString(" "), "")) }
            }
        }
    }
    var fee by remember(ship) { mutableStateOf(if (!ship) "" else (if (o.quoteNo > 0 || o.shippingFee > 0) o.shippingFee else Shop.settings.shippingFee).toString()) }
    var note by remember { mutableStateOf(if (change) "" else o.quoteNote) }
    var valid by remember { mutableIntStateOf(1) }
    val hours = listOf(6, 24, 48)
    val items = rows.filter { it.label.isNotBlank() || it.amount.isNotBlank() }.map { QuoteItem(it.label, it.amount.toLongOrNull() ?: 0) }
    val sub = items.sumOf { it.amount }
    val total = sub + (fee.toLongOrNull() ?: 0) - o.discount
    val wrong = when {
        cake.trim().length < 3 -> "Ghi rõ mẫu, cỡ, vị bánh."
        ship && address.trim().length < 6 -> "Ghi địa chỉ giao."
        at <= TimeUtil.now() -> "Giờ nhận đã qua."
        items.isEmpty() || items.any { it.label.isBlank() || it.amount <= 0 } -> "Mỗi khoản cần tên và số tiền."
        sub < 50_000 || total <= 0 -> "Tổng tiền bánh từ 50.000đ."
        else -> null
    }
    FormDialog(if (change) "Đề nghị đổi phiếu" else if (o.quoteNo > 0) "Phiếu chốt lần ${o.quoteNo + 1}" else "Phiếu chốt",
        if (change) "Phiếu đang có hiệu lực giữ nguyên tới khi khách đồng ý đề nghị này." else "Khách đọc đúng từng dòng dưới đây. Khách đồng ý thì phiếu được chốt, không bên nào tự đổi được.",
        if (change) "Gửi đề nghị" else "Gửi phiếu", wrong == null, onDismiss, {
            onSend(OrderAction.SendQuote(items, fee.toLongOrNull() ?: 0, note, TimeUtil.now() + hours[valid] * 3_600_000L, CakeDeal(cake, words, avoid), at, address))
        }) {
        if (help != null) Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(10.dp)).background(if (help.read && help.missing.isEmpty()) c.okSoft else c.warnSoft).padding(12.dp)) {
            Text(if (help.read) "Trợ lý đã điền từ cuộc trao đổi, bạn đọc lại từng dòng rồi sửa." else "Trợ lý chưa đọc được cuộc trao đổi, bạn điền tay giúp.", style = Bakery.type.body)
            if (help.missing.isNotEmpty()) Text("Chưa thấy nói tới: " + help.missing.joinToString(", ") { it.replaceFirstChar(Char::lowercase) } + ".", style = Bakery.type.title, color = c.warn, modifier = Modifier.padding(top = 4.dp))
        }
        BakeryTextField(cake, { cake = it }, label = "Bánh gồm mẫu, cỡ, vị, trang trí", maxLength = 400, singleLine = false, minLines = 2)
        BakeryTextField(words, { words = it }, label = "Chữ trên bánh", placeholder = "Để trống nếu không viết", maxLength = 60)
        BakeryTextField(avoid, { avoid = it }, label = "Dị ứng, kiêng", placeholder = "Chưa hỏi thì hỏi khách trước", maxLength = 200)
        if (onDelivery != null) { FieldLabel("Nhận bánh"); ChipGroup(DeliveryMethod.entries.map { it.label }, o.delivery.ordinal, { onDelivery(DeliveryMethod.entries[it]) }, Modifier.padding(bottom = 10.dp)) }
        FieldLabel(if (ship) "Giao lúc" else "Khách nhận lúc")
        Text(TimeUtil.receiveLabel(at), style = Bakery.type.title, color = if (at <= TimeUtil.now()) c.bad else c.text)
        ChipFlow { listOf("−1 ngày" to -1_440, "+1 ngày" to 1_440, "−30 phút" to -30, "+30 phút" to 30).forEach { (t, m) -> SoftButton(t, { at += m * 60_000L }) } }
        if (ship) BakeryTextField(address, { address = it }, Modifier.padding(top = 10.dp), label = "Địa chỉ giao", maxLength = 200)
        FieldLabel("Từng khoản tiền", Modifier.padding(top = 10.dp))
        if (promosIn(o.note)) Text("Khách có ưu đãi, nhớ trừ vào giá: ${o.note}", style = Bakery.type.muted, color = c.warn, modifier = Modifier.padding(bottom = 6.dp))
        rows.forEachIndexed { i, r ->
            Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BakeryTextField(r.label, { r.label = it.take(60) }, Modifier.weight(1.4f), placeholder = "Khoản")
                BakeryTextField(r.amount, { r.amount = it.filter(Char::isDigit).trimStart('0').take(9) }, Modifier.weight(1f), placeholder = "Số tiền", keyboardType = KeyboardType.Number)
                if (rows.size > 1) IconCircleButton(Ico.Trash, "Bỏ khoản này", { rows.removeAt(i) }, border = false)
            }
        }
        if (rows.size < 8) SoftButton("Thêm khoản", { rows.add(QuoteRow("", "")) }, Modifier.padding(bottom = 10.dp), icon = Ico.Plus)
        if (ship) MoneyField(fee, { fee = it }, "Phí giao", Modifier.padding(bottom = 10.dp))
        BakeryTextField(note, { note = it }, label = if (change) "Vì sao đổi" else "Lời nhắn cho khách", placeholder = if (change) "Ví dụ: khách đổi sang bánh 20cm" else "Ví dụ: hoa kem thay hoa tươi", maxLength = 300, singleLine = false, minLines = 2)
        if (!change) { FieldLabel("Khách trả lời trong"); ChipGroup(hours.map { "$it giờ" }, valid, { valid = it }) }
        Divider(Modifier.padding(vertical = 12.dp))
        if (o.discount > 0) KeyValue("Giảm giá đã hứa với khách", "−" + o.discount.vnd())
        KeyValue("Tổng khách trả", total.vnd(), emphasize = true)
        if (change) KeyValue("Phiếu cũ", o.total.vnd()) else KeyValue("Cọc trước khi làm", Pricing.deposit(total).vnd())
        if (wrong != null) Text(wrong, style = Bakery.type.muted, color = c.warn, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Mở phiếu chốt sau khi trợ lý đọc xong cuộc trao đổi. Chờ lâu thì bỏ qua để tự điền. */
@Composable
fun QuoteFromTalk(o: Order, onDismiss: () -> Unit, read: suspend () -> SlipReady, onDelivery: ((DeliveryMethod) -> Unit)? = null, onSend: (OrderAction.SendQuote) -> Unit) {
    var ready by remember { mutableStateOf<SlipReady?>(null) }
    var skip by remember { mutableStateOf(false) }
    var how by remember { mutableStateOf<DeliveryMethod?>(null) }
    LaunchedEffect(Unit) { val r = read(); if (!skip) ready = r }
    val r = ready
    if (r == null && !skip) FormDialog("Phiếu chốt", "Trợ lý đang đọc cuộc trao đổi để điền sẵn phiếu.", "Tự điền luôn", true, onDismiss, { skip = true }) { LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 14.dp), color = Bakery.colors.accent) }
    else {
        val filled = r?.order ?: o
        QuoteDialog(filled.copy(delivery = how ?: filled.delivery), null, onDismiss, if (onDelivery == null) null else { d -> how = d; onDelivery(d) }, r, onSend)
    }
}

/** Ghi lại điều đã nói qua điện thoại, Zalo hay tại tiệm. Khách xác nhận thì mới tính là đã trao đổi. */
@Composable
fun TalkNoteDialog(o: Order, onDismiss: () -> Unit, onSend: (OrderAction.NoteTalk) -> Unit) {
    val ways = listOf("Gọi điện", "Zalo", "Tại tiệm")
    var way by remember { mutableIntStateOf(if (o.brief?.contact == ContactWay.ZALO) 1 else 0) }
    var text by remember { mutableStateOf("") }
    FormDialog("Ghi lại cuộc trao đổi", "Gọi hoặc nhắn khách trước, rồi ghi điều hai bên đã thống nhất. Khách đọc và xác nhận đúng thì mới gửi được phiếu chốt.",
        "Gửi khách xác nhận", text.trim().length >= 10, onDismiss, { onSend(OrderAction.NoteTalk(ways[way], text)) }) {
        FieldLabel("Đã trao đổi qua")
        ChipGroup(ways, way, { way = it }, Modifier.padding(bottom = 12.dp))
        BakeryTextField(text, { text = it }, label = "Hai bên đã thống nhất gì", placeholder = "Ví dụ: bánh 20cm cốt vani, ít ngọt, chữ Mừng thọ Bà 80, giao 10:00 thứ bảy", maxLength = 400, singleLine = false, minLines = 3)
    }
}

/** Trợ lý soạn giúp: liệt kê điều chưa biết và viết sẵn lời nhắn, người của tiệm sửa rồi tự gửi. */
@Composable
internal fun AssistDialog(o: Order, vm: OrderDetailViewModel, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    val c = Bakery.colors
    LaunchedEffect(o.id, o.log.size) { vm.help(o) }
    val d = vm.assist
    var text by remember(d) { mutableStateOf(d?.message.orEmpty()) }
    FormDialog("Soạn câu hỏi cho khách", "Lời nhắn soạn sẵn từ những gì khách đã kể. Bạn đọc và sửa trước, app không tự gửi.", "Gửi khách", !vm.assisting && text.isNotBlank(), onDismiss, { onSend(text) }) {
        if (vm.assisting || d == null) Text("Đang đọc yêu cầu của khách…", style = Bakery.type.body, color = c.muted)
        else {
            if (d.missing.isEmpty()) Text("Đã đủ thông tin để lập phiếu chốt.", style = Bakery.type.body, color = c.ok, modifier = Modifier.padding(bottom = 10.dp))
            else { Text("Còn chưa rõ", style = Bakery.type.label); d.missing.forEach { Text("• $it", style = Bakery.type.body) } }
            BakeryTextField(text, { text = it }, Modifier.padding(top = 10.dp), label = "Lời nhắn", maxLength = 500, singleLine = false, minLines = 4)
            Text("Soạn bởi: ${d.source}", style = Bakery.type.muted, color = c.muted)
        }
    }
}

/** Ghi nhận tiền đã nhận, đối chiếu với khoản khách báo. */
@Composable
fun MoneyInDialog(o: Order, onDismiss: () -> Unit, onSave: (OrderAction.RecordMoney) -> Unit) {
    val told = o.openTransfer
    var amount by remember { mutableStateOf((told?.amount ?: o.depositMissing.takeIf { it > 0 } ?: o.due).takeIf { it > 0 }?.toString().orEmpty()) }
    var method by remember { mutableStateOf(if (told != null || o.depositMissing > 0) MoneyMethod.TRANSFER else MoneyMethod.CASH) }
    var ref by remember { mutableStateOf(told?.ref.orEmpty()) }
    var note by remember { mutableStateOf("") }
    val n = amount.toLongOrNull() ?: 0
    FormDialog("Ghi nhận tiền đơn #${o.id}",
        if (told != null) "Khách báo đã chuyển ${told.amount.vnd()}, mã ${told.ref}. Mở sao kê ngân hàng, thấy đúng khoản này rồi hãy ghi."
        else "Chỉ ghi khi tiền đã nằm trong tay hoặc đã vào tài khoản. Khách sẽ thấy khoản này ngay.",
        "Đã nhận ${n.vnd()}", n > 0 && (method == MoneyMethod.CASH || ref.trim().length >= 4), onDismiss,
        { onSave(OrderAction.RecordMoney(n, method, ref, note)) }) {
        KeyValue("Còn phải thu", o.due.vnd(), Modifier.padding(bottom = 10.dp))
        MethodPicker(method) { method = it }
        MoneyField(amount, { amount = it }, "Số tiền thực nhận", Modifier.padding(bottom = 10.dp))
        RefField(ref, { ref = it }, method == MoneyMethod.TRANSFER)
        BakeryTextField(note, { note = it }, label = "Ghi chú (không bắt buộc)", maxLength = 120)
        if (n > o.due) Text("Nhiều hơn số còn phải thu ${(n - o.due).vnd()}. Phần thừa sẽ thành khoản cần hoàn khách.",
            style = Bakery.type.muted, color = Bakery.colors.warn, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun RefundDialog(o: Order, onDismiss: () -> Unit, onSave: (OrderAction.Refund) -> Unit) {
    var amount by remember { mutableStateOf(o.refundLeft.toString()) }
    var method by remember { mutableStateOf(MoneyMethod.TRANSFER) }
    var ref by remember { mutableStateOf("") }
    val n = amount.toLongOrNull() ?: 0
    FormDialog("Hoàn tiền đơn #${o.id}", "App không tự chuyển tiền. Bạn chuyển cho khách trước, rồi ghi lại ở đây. Khách sẽ được hỏi đã nhận chưa.",
        "Đã hoàn ${n.vnd()}", n in 1..o.refundLeft && (method == MoneyMethod.CASH || ref.trim().length >= 4), onDismiss,
        { onSave(OrderAction.Refund(n, method, ref)) }) {
        KeyValue("Còn phải hoàn", o.refundLeft.vnd(), Modifier.padding(bottom = 10.dp))
        MethodPicker(method) { method = it }
        MoneyField(amount, { amount = it }, "Số tiền hoàn", Modifier.padding(bottom = 10.dp))
        RefField(ref, { ref = it }, method == MoneyMethod.TRANSFER)
    }
}

/** Sửa khoản đã ghi nhầm: thêm dòng trừ kèm lý do, dòng cũ vẫn giữ nguyên. */
@Composable
fun FixMoneyDialog(o: Order, onDismiss: () -> Unit, onSave: (OrderAction.FixMoney) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var why by remember { mutableStateOf("") }
    val n = amount.toLongOrNull() ?: 0
    FormDialog("Sửa khoản ghi nhầm", "Dòng cũ không bị xoá. Sổ thêm một dòng trừ kèm lý do, khách cũng thấy.",
        "Trừ ${n.vnd()}", n in 1..(o.received - o.refunded) && why.trim().length >= 5, onDismiss, { onSave(OrderAction.FixMoney(n, why)) }) {
        KeyValue("Đang ghi đã nhận", o.received.vnd(), Modifier.padding(bottom = 10.dp))
        MoneyField(amount, { amount = it }, "Số tiền cần trừ bớt", Modifier.padding(bottom = 10.dp))
        BakeryTextField(why, { why = it }, label = "Lý do", placeholder = "Ví dụ: ghi nhầm đơn khác", maxLength = 150)
    }
}

/** Tiệm hủy đơn. Mặc định hoàn đủ; giữ lại một phần thì phải là quản trị và khách thấy rõ con số. */
@Composable
fun ShopCancelDialog(o: Order, isAdmin: Boolean, onDismiss: () -> Unit, onSave: (OrderAction.ShopCancel) -> Unit) {
    val held = o.received - o.refunded
    var why by remember { mutableStateOf("") }
    var refund by remember { mutableStateOf(held.toString()) }
    val n = if (isAdmin) refund.toLongOrNull() ?: 0 else held
    val asked = o.openCancelRequest
    FormDialog(if (o.log.none { it.side.name == "SHOP" }) "Từ chối đơn #${o.id}" else "Hủy đơn #${o.id}",
        if (asked != null) "Khách xin hủy: “${asked.text}”" else "Khách sẽ thấy nguyên văn lý do bạn ghi.",
        "Hủy đơn", why.trim().length >= 5 && n in 0..held, onDismiss, { onSave(OrderAction.ShopCancel(why, n)) }) {
        BakeryTextField(why, { why = it }, label = "Lý do", placeholder = "Ví dụ: tiệm đã kín lịch ngày này", maxLength = 300, singleLine = false, minLines = 2)
        if (held > 0) {
            KeyValue("Tiệm đang giữ của khách", held.vnd(), Modifier.padding(vertical = 8.dp))
            if (isAdmin) MoneyField(refund, { refund = it }, "Sẽ hoàn khách")
            else Text("Sẽ hoàn đủ ${held.vnd()}. Muốn giữ lại một phần cần tài khoản quản trị.", style = Bakery.type.muted, color = Bakery.colors.muted)
            if (n < held) Text("Giữ lại ${(held - n).vnd()}. Ghi rõ trong lý do: phần này trả cho nguyên liệu, công nào.",
                style = Bakery.type.muted, color = Bakery.colors.warn, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
fun ResolveIssueDialog(o: Order, isAdmin: Boolean, onDismiss: () -> Unit, onSave: (OrderAction.ResolveIssue) -> Unit) {
    var text by remember { mutableStateOf("") }
    var refund by remember { mutableStateOf("") }
    val held = o.received - o.refunded - o.refundLeft
    val n = refund.toLongOrNull() ?: 0
    FormDialog("Trả lời khiếu nại", "Khách báo: “${o.openIssue?.text.orEmpty()}”", "Gửi trả lời", text.trim().length >= 5 && n in 0..held, onDismiss,
        { onSave(OrderAction.ResolveIssue(text, n)) }) {
        BakeryTextField(text, { text = it }, label = "Tiệm xử lý thế nào", placeholder = "Ví dụ: làm lại bánh, giao trước 18:00 hôm nay", maxLength = 400, singleLine = false, minLines = 3)
        if (isAdmin) MoneyField(refund, { refund = it }, "Hoàn cho khách (nếu có, tối đa ${held.vnd()})")
        else Text("Cần hoàn tiền thì nhờ tài khoản quản trị trả lời.", style = Bakery.type.muted, color = Bakery.colors.muted)
    }
}

// ---------------------------------------------------------------- Khách

/** Khách nhập khoản vừa chuyển để tiệm đối chiếu. */
@Composable
fun ReportTransferDialog(o: Order, onDismiss: () -> Unit, onSend: (OrderAction.ReportTransfer) -> Unit) {
    var amount by remember { mutableStateOf((o.depositMissing.takeIf { it > 0 } ?: o.due).toString()) }
    var ref by remember { mutableStateOf("") }
    val n = amount.toLongOrNull() ?: 0
    FormDialog("Báo đã chuyển khoản", "Tiệm đối chiếu sao kê rồi mới ghi đã nhận. Bạn sẽ thấy kết quả ngay trong đơn này.",
        "Báo tiệm", n in 1_000..o.due && ref.trim().length >= 4, onDismiss, { onSend(OrderAction.ReportTransfer(n, ref)) }) {
        MoneyField(amount, { amount = it }, "Số tiền đã chuyển", Modifier.padding(bottom = 10.dp))
        BakeryTextField(ref, { ref = it }, label = "Mã giao dịch hoặc 4 số cuối tài khoản của bạn", maxLength = 40)
        Text("Tiệm không bao giờ hỏi mật khẩu hay mã OTP.", style = Bakery.type.muted, color = Bakery.colors.muted)
    }
}

/** Khách hủy đơn hoặc xin hủy, chọn nhanh lý do. */
@Composable
fun CustomerCancelDialog(o: Order, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var pick by remember { mutableIntStateOf(-1) }
    var other by remember { mutableStateOf("") }
    val last = pick == CancelReasons.lastIndex
    val hint = when {
        !o.freeCancel -> "Tiệm đã bắt đầu làm bánh nên cần tiệm đồng ý. Tiệm có thể giữ một phần tiền cho nguyên liệu và công đã làm, và phải ghi rõ con số."
        o.received > 0 -> "Tiệm chưa bắt đầu làm nên bạn được hoàn đủ ${o.received.vnd()}."
        else -> "Tiệm chưa bắt đầu làm nên bạn hủy không mất phí."
    }
    FormDialog(if (o.freeCancel) "Hủy đơn #${o.id}?" else "Xin hủy đơn #${o.id}", hint, if (o.freeCancel) "Hủy đơn" else "Gửi yêu cầu",
        pick >= 0 && (!last || other.trim().length >= 3), onDismiss, { onConfirm(if (last) other else CancelReasons[pick]) }, dismiss = "Giữ đơn") {
        FieldLabel("Lý do")
        ChipGroup(CancelReasons, pick, { pick = it })
        if (last) BakeryTextField(other, { other = it }, Modifier.padding(top = 10.dp), placeholder = "Bạn ghi lý do", maxLength = 200)
    }
}

/** Một ô chữ dài: đề nghị sửa phiếu, báo bánh có vấn đề, lý do giao chưa được… */
@Composable
fun TextDialog(title: String, hint: String, label: String, placeholder: String, confirm: String, min: Int, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    FormDialog(title, hint, confirm, text.trim().length >= min, onDismiss, { onSend(text) }) {
        BakeryTextField(text, { text = it }, label = label, placeholder = placeholder, maxLength = 400, singleLine = false, minLines = 3)
    }
}
