package vn.nguyenbao.bakery.ui.orders

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import android.util.Base64
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import vn.nguyenbao.bakery.domain.model.CancelReasons
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.payment.VietQr
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.theme.Bakery

/** Ảnh mã QR đen trắng từ chuỗi (zxing), lề 1 ô */
fun qrBitmap(text: String, size: Int = 640): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
    val px = IntArray(size * size) { i -> if (m.get(i % size, i / size)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
}

private fun copy(ctx: Context, label: String, text: String) =
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))

/** Mã QR chuyển khoản (tiền cọc, hoặc phần còn lại): quét bằng app ngân hàng, số tiền và nội dung điền sẵn. */
@Composable
fun PayDialog(o: Order, onClose: () -> Unit, onMessage: (String) -> Unit, onSent: () -> Unit) {
    val amount = o.depositMissing.takeIf { it > 0 } ?: o.due
    val s = Shop.settings
    val c = Bakery.colors
    val ctx = LocalContext.current
    val info = "NB ${o.id}"
    val qr = remember(o.id, amount) { qrBitmap(VietQr.payload(s.bankBin, s.bankAccount, amount, info)).asImageBitmap() }
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.clip(RoundedCornerShape(20.dp)).background(c.surface).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (o.depositMissing > 0) "Chuyển cọc cho đơn #${o.id}" else "Chuyển khoản đơn #${o.id}", style = Bakery.type.title)
            Text("Quét mã bằng app ngân hàng hoặc MoMo.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
            Image(qr, "Mã QR chuyển khoản", Modifier.size(230.dp).clip(RoundedCornerShape(12.dp)))
            Text(amount.vnd(), style = Bakery.type.h2.copy(fontWeight = FontWeight.Bold), modifier = Modifier.padding(top = 10.dp))
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                KeyValue("Ngân hàng", s.bankName)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KeyValue("Số tài khoản", s.bankAccount, Modifier.weight(1f))
                    TextLink("Chép", { copy(ctx, "Số tài khoản", s.bankAccount); onMessage("Đã chép số tài khoản") }, Modifier.padding(start = 8.dp))
                }
                if (s.bankOwner.isNotBlank()) KeyValue("Chủ tài khoản", s.bankOwner)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KeyValue("Nội dung", info, Modifier.weight(1f))
                    TextLink("Chép", { copy(ctx, "Nội dung", info); onMessage("Đã chép nội dung chuyển khoản") }, Modifier.padding(start = 8.dp))
                }
            }
            Text("Chuyển xong bạn báo mã giao dịch để tiệm đối chiếu (giờ mở cửa ${s.openHours}). Tiệm thấy tiền về thì đơn mới ghi đã nhận.",
                style = Bakery.type.muted.copy(fontSize = 12.sp), color = c.muted, modifier = Modifier.padding(top = 10.dp))
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlineButton("Để sau", onClose, Modifier.weight(1f), small = true)
                PrimaryButton("Tôi đã chuyển", onSent, Modifier.weight(1.3f), small = true)
            }
        }
    }
}

/** Đánh giá sau khi nhận bánh: chọn sao và viết vài dòng. */
@Composable
fun ReviewDialog(o: Order, onDismiss: () -> Unit, onSubmit: (Int, String) -> Unit) {
    val c = Bakery.colors
    var stars by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(20.dp)).background(c.surface).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Bánh của đơn #${o.id} thế nào?", style = Bakery.type.title)
            Text(o.summary, style = Bakery.type.muted, color = c.muted, maxLines = 2, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..5).forEach { i ->
                    Text(if (i <= stars) "★" else "☆", fontSize = 34.sp, color = if (i <= stars) c.accent else c.border,
                        modifier = Modifier.clickable(onClickLabel = "$i sao") { stars = i })
                }
            }
            BakeryTextField(text, { text = it }, Modifier.padding(top = 8.dp), label = "Cảm nhận của bạn (không bắt buộc)", maxLength = 300)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlineButton("Để sau", onDismiss, Modifier.weight(1f), small = true)
                PrimaryButton("Gửi đánh giá", { onSubmit(stars, text) }, Modifier.weight(1f), small = true, enabled = stars > 0)
            }
        }
    }
}

/** Ảnh mẫu khách gửi kèm yêu cầu đặt riêng, xem to. */
@Composable
fun ReferencePhotoDialog(orderId: String, url: String, onClose: () -> Unit) {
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
