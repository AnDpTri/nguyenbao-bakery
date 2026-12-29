package vn.nguyenbao.bakery.ui.promo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nguyenbao.bakery.R
import vn.nguyenbao.bakery.domain.model.Voucher
import vn.nguyenbao.bakery.domain.model.VoucherKind
import vn.nguyenbao.bakery.ui.theme.Bakery
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ba kiểu voucher, mỗi kiểu cho một loại có ý nghĩa riêng:
 *  - TICKET (phiếu quà cuống đỏ, nhành Noel): quà Lịch Mùa Vọng, quà theo mùa;
 *  - GIFT_CARD (thẻ quà nâu viền vàng): quà dành riêng cho khách — sinh nhật, tích dấu, giới thiệu, chào bạn mới;
 *  - RECEIPT (biên nhận có dấu mộc tiệm): voucher tiệm phát chung — đơn đầu, freeship.
 */
enum class VoucherStyle { TICKET, GIFT_CARD, RECEIPT }

fun Voucher.style(): VoucherStyle = when (source) {
    "advent" -> VoucherStyle.TICKET
    "birthday", "stamp", "referral", "welcome" -> VoucherStyle.GIFT_CARD
    else -> VoucherStyle.RECEIPT
}

/** Màu chữ cho nút trên từng kiểu voucher. */
fun VoucherStyle.actionColor(): Color = if (this == VoucherStyle.GIFT_CARD) Gold else Wine

private val Wine = Color(0xFF6E1F23)
private val Espresso = Color(0xFF2B2019)
private val Gold = Color(0xFFC9A86A)
private val Paper = Color(0xFFFBF4EA)

/** Mức giảm: số lớn + chữ nhỏ đi kèm. */
private fun Voucher.bigValue(): Pair<String, String> = when (kind) {
    VoucherKind.PERCENT -> "$value%" to "GIẢM"
    VoucherKind.AMOUNT -> "${value / 1000}K" to "GIẢM"
    VoucherKind.FREESHIP -> "0đ" to "PHÍ GIAO"
}

private fun Voucher.expiryText() = if (expiresAt > 0) "HSD " + SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(expiresAt)) else "Không thời hạn"

/**
 * Hình phiếu có hai vết khuyết bán nguyệt ở chỗ xé (như vé thật).
 * [notchX] là vị trí đường xé tính từ trái.
 */
class NotchedTicketShape(private val notchX: Dp, private val radius: Dp = 11.dp, private val corner: Dp = 14.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }
        val x = with(density) { notchX.toPx() }
        val c = with(density) { corner.toPx() }
        val body = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(c))) }
        val cuts = Path().apply {
            addOval(Rect(Offset(x, 0f), r)); addOval(Rect(Offset(x, size.height), r))
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, body, cuts))
    }
}

/** Mép răng cưa như tem thư ở cạnh phải. */
class ScallopShape(private val bite: Dp = 7.dp, private val corner: Dp = 16.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val b = with(density) { bite.toPx() }
        val c = with(density) { corner.toPx() }
        val body = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(c))) }
        val cuts = Path()
        val step = b * 2.6f
        var y = step / 2
        while (y < size.height) { cuts.addOval(Rect(Offset(size.width, y), b)); y += step }
        return Outline.Generic(Path.combine(PathOperation.Difference, body, cuts))
    }
}

/** Mép xé răng cưa trên và dưới như biên nhận. */
class ReceiptShape(private val tooth: Dp = 7.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val t = with(density) { tooth.toPx() }
        val p = Path()
        val n = (size.width / (t * 2)).toInt().coerceAtLeast(1)
        val w = size.width / n
        p.moveTo(0f, t)
        for (i in 0 until n) { p.lineTo(i * w + w / 2, 0f); p.lineTo((i + 1) * w, t) }
        p.lineTo(size.width, size.height - t)
        for (i in n downTo 1) { p.lineTo(i * w - w / 2, size.height); p.lineTo((i - 1) * w, size.height - t) }
        p.close()
        return Outline.Generic(p)
    }
}

@Composable
fun VoucherCard(v: Voucher, style: VoucherStyle = v.style(), action: (@Composable () -> Unit)? = null) {
    when (style) {
        VoucherStyle.TICKET -> TicketVoucher(v, action)
        VoucherStyle.GIFT_CARD -> GiftCardVoucher(v, action)
        VoucherStyle.RECEIPT -> ReceiptVoucher(v, action)
    }
}

// ---------- A. Phiếu quà: cuống đỏ rượu vang, khuyết bán nguyệt, đường đục lỗ, giấy kem viền vàng ----------
@Composable
private fun TicketVoucher(v: Voucher, action: (@Composable () -> Unit)?) {
    val stub = 104.dp
    val shape = NotchedTicketShape(stub)
    val (big, small) = v.bigValue()
    Box(Modifier.fillMaxWidth().height(112.dp).shadow(3.dp, shape).clip(shape).background(Paper).border(1.dp, Gold.copy(alpha = .55f), shape)) {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(stub).fillMaxHeight().background(Wine), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(small, style = Bakery.type.muted.copy(fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold), color = Gold)
                    Text(big, style = Bakery.type.display.copy(fontSize = 30.sp, lineHeight = 32.sp), color = Color.White)
                }
                Image(painterResource(R.drawable.deco_title_noel), null, Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).size(54.dp, 18.dp))
            }
            // đường đục lỗ
            Canvas(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 14.dp)) {
                drawLine(Gold, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 7f)))
            }
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 12.dp).align(Alignment.CenterVertically)) {
                Text("NGUYÊN BẢO · PHIẾU QUÀ", style = Bakery.type.muted.copy(fontSize = 9.5.sp, letterSpacing = 1.5.sp), color = Wine)
                Text(v.title, style = Bakery.type.h2.copy(fontSize = 16.sp), color = Espresso, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                Text(v.detail, style = Bakery.type.muted.copy(fontSize = 12.sp), color = Bakery.colors.muted, maxLines = 1)
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(v.expiryText(), style = Bakery.type.muted.copy(fontSize = 11.sp), color = Bakery.colors.accentInk, modifier = Modifier.weight(1f))
                    action?.invoke()
                }
            }
        }
    }
}

// ---------- B. Thẻ quà: nền espresso, viền vàng mạ, mép răng cưa như tem, logo chìm ----------
@Composable
private fun GiftCardVoucher(v: Voucher, action: (@Composable () -> Unit)?) {
    val shape = ScallopShape()
    val (big, small) = v.bigValue()
    Box(Modifier.fillMaxWidth().height(116.dp).shadow(4.dp, shape).clip(shape).background(Espresso)) {
        // viền vàng trong
        Canvas(Modifier.fillMaxSize().padding(7.dp)) {
            drawRoundRect(Gold, cornerRadius = CornerRadius(10.dp.toPx()), style = Stroke(1.dp.toPx()))
        }
        // logo chìm góc phải
        Image(painterResource(R.drawable.logo_fg), null, Modifier.align(Alignment.CenterEnd).offset(x = 30.dp).size(108.dp)
            .rotate(-12f), alpha = .07f)
        Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(92.dp)) {
                Text(small, style = Bakery.type.muted.copy(fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold), color = Gold)
                Text(big, style = Bakery.type.display.copy(fontSize = 34.sp, lineHeight = 36.sp), color = Color(0xFFF6EDE4))
            }
            Box(Modifier.width(1.dp).height(56.dp).background(Gold.copy(alpha = .5f)))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(v.title, style = Bakery.type.h2.copy(fontSize = 16.sp), color = Color(0xFFF6EDE4), maxLines = 1)
                Text(v.detail, style = Bakery.type.muted.copy(fontSize = 12.sp), color = Color(0xFFF6EDE4).copy(alpha = .75f), maxLines = 1)
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(v.expiryText(), style = Bakery.type.muted.copy(fontSize = 11.sp), color = Gold, modifier = Modifier.weight(1f))
                    action?.invoke()
                }
            }
        }
    }
}

// ---------- C. Biên nhận: giấy kem mép xé, dấu mộc tròn đỏ, chữ in ----------
@Composable
private fun ReceiptVoucher(v: Voucher, action: (@Composable () -> Unit)?) {
    val (big, small) = v.bigValue()
    Box(Modifier.fillMaxWidth().height(124.dp).shadow(3.dp, ReceiptShape()).clip(ReceiptShape()).background(Color(0xFFFFFDF9))) {
        Row(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            // dấu mộc tròn
            Box(Modifier.size(84.dp).rotate(-10f).border(2.dp, Wine, CircleShape).padding(4.dp).border(1.dp, Wine.copy(alpha = .6f), CircleShape),
                contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(small, style = Bakery.type.muted.copy(fontSize = 8.5.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold), color = Wine)
                    Text(big, style = Bakery.type.display.copy(fontSize = 24.sp, lineHeight = 26.sp), color = Wine)
                    Text("NGUYÊN BẢO", style = Bakery.type.muted.copy(fontSize = 7.5.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold), color = Wine)
                }
            }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(v.title.uppercase(), style = Bakery.type.title.copy(fontSize = 14.sp, letterSpacing = 1.sp), color = Espresso, maxLines = 1)
                Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    drawLine(Espresso.copy(alpha = .35f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 5f)))
                }
                Text(v.detail, style = Bakery.type.muted.copy(fontSize = 12.sp), color = Espresso.copy(alpha = .75f), maxLines = 2)
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(v.expiryText(), style = Bakery.type.muted.copy(fontSize = 11.sp), color = Wine, modifier = Modifier.weight(1f))
                    action?.invoke()
                }
            }
        }
    }
}

/** Nút nhỏ trên voucher: chữ có mũi tên, không chiếm chỗ như nút to. */
@Composable
fun VoucherAction(text: String, color: Color = Wine, onClick: () -> Unit) {
    Text("$text ›", style = Bakery.type.label.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = color,
        modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, color.copy(alpha = .5f), RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 5.dp))
}
