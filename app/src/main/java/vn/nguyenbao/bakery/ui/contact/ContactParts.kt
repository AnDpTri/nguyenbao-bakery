package vn.nguyenbao.bakery.ui.contact

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nguyenbao.bakery.domain.model.ContactFlow
import vn.nguyenbao.bakery.domain.model.ContactMessage
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.ui.components.PriceLabel
import vn.nguyenbao.bakery.ui.components.ProductImage
import androidx.compose.foundation.layout.size
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.LocalPlain
import vn.nguyenbao.bakery.util.TimeUtil

/* Phần dùng chung cho cuộc nói chuyện giữa khách và người của tiệm, cả hai phía. */

private fun Context.go(action: String, uri: String) { runCatching { startActivity(Intent(action, Uri.parse(uri))) } }

/** Gọi và Zalo: ghi rõ số để khách biết mình sắp gọi đâu. */
@Composable
fun PhoneButtons(phone: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    if (phone.any(Char::isDigit)) Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SoftButton("Gọi $phone", { ctx.go(Intent.ACTION_DIAL, "tel:" + phone.filter { it.isDigit() || it == '+' }) }, icon = Ico.Phone)
        SoftButton("Zalo", { ctx.go(Intent.ACTION_VIEW, "https://zalo.me/" + phone.filter(Char::isDigit)) }, icon = Ico.Chat)
    }
}

@Composable
fun ContactBubble(m: ContactMessage, me: Side, myUid: String, onInvite: (() -> Unit)? = null, cake: Product? = null, onOrder: ((String) -> Unit)? = null) {
    val c = Bakery.colors
    val own = m.side == me
    val who = if (m.uid == myUid) "Bạn" else if (m.side == Side.SHOP) "Tiệm, ${m.name}" else m.name
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (own) Alignment.End else Alignment.Start) {
        if (cake != null) AskedCake(cake, Modifier.widthIn(max = 290.dp).padding(bottom = 4.dp))
        Text(m.text, style = Bakery.type.body, color = if (own) c.onPrimary else c.text,
            modifier = Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(14.dp)).background(if (own) c.primary else if (LocalPlain.current) c.soft else c.surface).holdToCopy(m.text).padding(horizontal = 12.dp, vertical = 8.dp))
        Text("$who, ${TimeUtil.receiveLabel(m.at)}", style = Bakery.type.muted.copy(fontSize = 11.5.sp), color = c.muted, modifier = Modifier.padding(top = 2.dp))
        if (m.order.isNotBlank() && onOrder != null) SoftButton(if (me == Side.CUSTOMER) "Xem phiếu chốt #${m.order} ›" else "Mở đơn #${m.order} ›", { onOrder(m.order) })
        if (m.invite && onInvite != null) SoftButton("Mở phiếu đặt bánh ›", onInvite)
    }
}

/** Chiếc bánh khách đang hỏi: ảnh và tên, để hai bên nói về cùng một bánh. */
@Composable
fun AskedCake(p: Product, modifier: Modifier = Modifier, onDrop: (() -> Unit)? = null) {
    val c = Bakery.colors
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(if (LocalPlain.current) c.soft else c.surface).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        ProductImage(p, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f, fill = false).padding(horizontal = 10.dp)) { Text(p.name, style = Bakery.type.title, maxLines = 2); PriceLabel(p, 12.5f, c.muted) }
        if (onDrop != null) TextLink("Bỏ", onDrop)
    }
}

/** Đoạn khách đã hỏi trợ lý và cho gửi kèm. Gập lại cho gọn. */
@Composable
fun AiPartCard(text: String) {
    if (text.isBlank()) return
    var open by rememberSaveable(text) { mutableStateOf(false) }
    BakeryCard {
        Text("Đoạn đã hỏi trợ lý tự động", style = Bakery.type.title)
        if (LocalPlain.current) Text("Câu trả lời trong đoạn này do trợ lý viết, tiệm chưa kiểm lại.", style = Bakery.type.muted, color = Bakery.colors.muted)
        Text(if (open) text else text.lineSequence().first(), style = Bakery.type.body, maxLines = if (open) Int.MAX_VALUE else 2, modifier = Modifier.padding(top = 4.dp))
        TextLink(if (open) "Thu gọn" else "Xem cả đoạn", { open = !open })
    }
}

@Composable
fun ContactComposer(draft: String, onDraft: (String) -> Unit, hint: String, sending: Boolean, photo: PhotoSource? = null, onSend: () -> Unit) {
    val c = Bakery.colors
    val ready = draft.isNotBlank() && !sending
    Column(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding()) {
        Divider()
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (photo != null) { IconCircleButton(Ico.Image, "Gửi ảnh mẫu bánh", photo.open); Spacer(Modifier.width(8.dp)) }
            BakeryTextField(draft, { onDraft(it.take(ContactFlow.TEXT_MAX)) }, Modifier.weight(1f).then(photo?.pasteKeys ?: Modifier), placeholder = hint, singleLine = false)
            Spacer(Modifier.width(8.dp))
            IconCircleButton(Ico.Send, "Gửi lời nhắn", { if (ready) onSend() }, background = if (ready) c.primary else c.soft, tint = if (ready) c.onPrimary else c.muted, border = false)
        }
    }
}
