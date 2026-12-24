package vn.nguyenbao.bakery.ui.promo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nguyenbao.bakery.R
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.theme.Bakery

private val Wine = Color(0xFF6E1F23)
private val Espresso = Color(0xFF2B2019)
private val Gold = Color(0xFFC9A86A)
private val Paper = Color(0xFFFBF4EA)
private val Cream = Color(0xFFF6EDE4)

/** Tiêu đề mục kiểu thiệp: gạch vàng ngắn + chữ serif. */
@Composable
fun PromoSection(title: String, hint: String? = null) {
    Column(Modifier.padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(title, style = Bakery.type.h2, color = Espresso)
            if (hint != null) Text("  $hint", style = Bakery.type.muted, color = Bakery.colors.muted, modifier = Modifier.padding(bottom = 2.dp))
        }
        Box(Modifier.padding(top = 5.dp).size(26.dp, 2.dp).background(Gold))
    }
}

/** Khung giấy kem viền vàng đôi, có bóng nhẹ: nền chung cho các thẻ trong ví ưu đãi. */
@Composable
private fun PaperFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.fillMaxWidth().shadow(3.dp, shape).clip(shape).background(Paper)) {
        Canvas(Modifier.matchParentSize().padding(6.dp)) {
            drawRoundRect(Gold.copy(alpha = .6f), cornerRadius = CornerRadius(11.dp.toPx()), style = Stroke(1.dp.toPx()))
        }
        Box(Modifier.padding(18.dp)) { content() }
    }
}

/**
 * Thẻ khách quen: tấm thẻ giấy có 6 ô; mỗi đơn hoàn thành đóng một dấu mộc đỏ (nghiêng ngẫu nhiên như đóng tay),
 * ô thứ 6 là ô quà. Đủ 6 dấu tặng một bánh miếng.
 */
@Composable
fun LoyaltyStampCard(doneOrders: Int) {
    val n = doneOrders % Promos.STAMPS_PER_REWARD
    val tilts = listOf(-14f, 9f, -6f, 13f, -10f, 7f)
    PaperFrame {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("THẺ KHÁCH QUEN", style = Bakery.type.muted.copy(fontSize = 10.sp, letterSpacing = 2.5.sp, fontWeight = FontWeight.SemiBold), color = Wine)
                    Text("Nguyên Bảo Bakery", style = Bakery.type.h2.copy(fontSize = 17.sp), color = Espresso)
                }
                Text("$n/${Promos.STAMPS_PER_REWARD}", style = Bakery.type.display.copy(fontSize = 22.sp), color = Wine)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(Promos.STAMPS_PER_REWARD) { i ->
                    val stamped = i < n
                    val gift = i == Promos.STAMPS_PER_REWARD - 1
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        // ô trống: vòng nét đứt vàng
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(Gold.copy(alpha = .8f), style = Stroke(1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))))
                        }
                        if (stamped) InkStamp(tilts[i], Modifier.fillMaxSize().padding(2.dp))
                        else if (gift) Image(painterResource(R.drawable.step_box), "Ô quà", Modifier.size(24.dp))
                        else Text("${i + 1}", style = Bakery.type.muted.copy(fontSize = 12.sp), color = Gold)
                    }
                }
            }
            // đường đục lỗ ngăn phần ghi chú
            Canvas(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(1.dp)) {
                drawLine(Gold.copy(alpha = .7f), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }
            Text(if (n == 0 && doneOrders > 0) "Bạn đã đủ 6 dấu, phần quà bánh miếng đã được thêm vào ví."
                else "Mỗi đơn hoàn thành, tiệm đóng một dấu. Còn ${Promos.STAMPS_PER_REWARD - n} dấu nữa là có bánh miếng tặng bạn.",
                style = Bakery.type.muted.copy(fontSize = 12.5.sp), color = Espresso.copy(alpha = .8f))
        }
    }
}

/** Dấu mộc tròn "NB" màu mực đỏ, nghiêng như đóng tay. */
@Composable
private fun InkStamp(tilt: Float, modifier: Modifier) {
    Box(modifier.rotate(tilt).border(2.dp, Wine.copy(alpha = .85f), CircleShape).padding(3.dp)
        .border(.8.dp, Wine.copy(alpha = .6f), CircleShape), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("NB", style = Bakery.type.display.copy(fontSize = 14.sp, lineHeight = 15.sp), color = Wine.copy(alpha = .9f))
            Text("✓", style = Bakery.type.muted.copy(fontSize = 9.sp, lineHeight = 9.sp), color = Wine.copy(alpha = .8f))
        }
    }
}

/** Quà sinh nhật: dải đỏ có nến vẽ tay và mép răng cưa, phần dưới là giấy để nhập ngày sinh. */
@Composable
fun BirthdayCard(birthday: String, draft: String, onDraft: (String) -> Unit, onSave: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().shadow(3.dp, shape).clip(shape).background(Paper)) {
        Box(Modifier.fillMaxWidth().height(86.dp).background(Wine)) {
            // mép răng cưa ở đáy dải đỏ
            Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(8.dp)) {
                val r = 5.dp.toPx(); var x = r
                while (x < size.width) { drawCircle(Paper, r, Offset(x, size.height)); x += r * 2.4f }
            }
            Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("QUÀ SINH NHẬT", style = Bakery.type.muted.copy(fontSize = 10.sp, letterSpacing = 2.5.sp, fontWeight = FontWeight.SemiBold), color = Gold)
                    Text("Giảm 15% cả tháng sinh nhật", style = Bakery.type.h2.copy(fontSize = 16.sp), color = Cream)
                }
                Image(painterResource(R.drawable.step_candle), null, Modifier.size(30.dp, 52.dp))
            }
        }
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp)) {
            if (birthday.isBlank()) {
                Text("Lưu ngày sinh để nhận voucher quà sinh nhật (tối đa 60.000đ), tự động vào ví đúng tháng sinh nhật.",
                    style = Bakery.type.body.copy(fontSize = 13.5.sp), color = Espresso.copy(alpha = .85f))
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    BakeryTextField(draft, onDraft, Modifier.weight(1f), placeholder = "Ngày/tháng, ví dụ 05/12")
                    Spacer(Modifier.width(10.dp))
                    VoucherAction("Lưu", Wine, onSave)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(birthday, style = Bakery.type.display.copy(fontSize = 26.sp), color = Wine)
                    Text("   Đúng tháng này, quà tự vào ví của bạn.", style = Bakery.type.muted, color = Espresso.copy(alpha = .8f))
                }
            }
        }
    }
}

/** Giới thiệu bạn bè: phiếu chia đôi "phần bạn bè / phần bạn" với vết khuyết ở giữa, bên dưới là mã có khung dấu. */
@Composable
fun ReferralCard(code: String, friendsDone: Int, canEnterCode: Boolean, draft: String, onDraft: (String) -> Unit,
                 onApply: () -> Unit, onShare: () -> Unit) {
    PaperFrame {
        Column {
            Text("GIỚI THIỆU BẠN BÈ", style = Bakery.type.muted.copy(fontSize = 10.sp, letterSpacing = 2.5.sp, fontWeight = FontWeight.SemiBold), color = Wine)
            Spacer(Modifier.height(10.dp))
            // phiếu chia đôi
            Row(Modifier.fillMaxWidth().height(70.dp).clip(MidNotchShape)) {
                HalfTicket("Bạn bè nhận", "20K", Wine, Cream, Modifier.weight(1f))
                Canvas(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 10.dp)) {
                    drawLine(Gold, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f)))
                }
                HalfTicket("Bạn nhận", "20K", Espresso, Gold, Modifier.weight(1f))
            }
            Text("Bạn bè nhập mã khi đăng ký sẽ nhận ngay 20.000đ. Khi họ đặt đơn đầu tiên, bạn cũng nhận 20.000đ.",
                style = Bakery.type.muted.copy(fontSize = 12.5.sp), color = Espresso.copy(alpha = .8f), modifier = Modifier.padding(top = 10.dp))
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Cream)
                    .border(1.dp, Gold, RoundedCornerShape(10.dp)).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text(code, style = Bakery.type.display.copy(fontSize = 20.sp, letterSpacing = 3.sp), color = Wine, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.width(10.dp))
                VoucherAction("Chia sẻ", Wine, onShare)
            }
            if (friendsDone > 0) Text("$friendsDone bạn đã đặt đơn đầu nhờ mã của bạn", style = Bakery.type.muted, color = Bakery.colors.ok,
                modifier = Modifier.padding(top = 8.dp))
            if (canEnterCode) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                BakeryTextField(draft, onDraft, Modifier.weight(1f), placeholder = "Có mã của bạn bè? Ví dụ NBA1B2C3")
                Spacer(Modifier.width(10.dp))
                VoucherAction("Áp dụng", Espresso, onApply)
            }
        }
    }
}

@Composable
private fun HalfTicket(label: String, value: String, bg: Color, fg: Color, modifier: Modifier) {
    Column(modifier.fillMaxHeight().background(bg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(label.uppercase(), style = Bakery.type.muted.copy(fontSize = 9.5.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold), color = fg.copy(alpha = .8f))
        Text(value, style = Bakery.type.display.copy(fontSize = 26.sp, lineHeight = 28.sp), color = fg)
    }
}

/** Phiếu có hai vết khuyết bán nguyệt ở giữa (chia đôi phiếu). */
private val MidNotchShape = object : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                               density: androidx.compose.ui.unit.Density): androidx.compose.ui.graphics.Outline {
        val r = with(density) { 9.dp.toPx() }; val c = with(density) { 12.dp.toPx() }; val x = size.width / 2
        val body = androidx.compose.ui.graphics.Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size), CornerRadius(c)))
        }
        val cuts = androidx.compose.ui.graphics.Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(Offset(x, 0f), r)); addOval(androidx.compose.ui.geometry.Rect(Offset(x, size.height), r))
        }
        return androidx.compose.ui.graphics.Outline.Generic(
            androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, body, cuts))
    }
}
