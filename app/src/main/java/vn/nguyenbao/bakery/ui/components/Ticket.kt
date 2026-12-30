package vn.nguyenbao.bakery.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nguyenbao.bakery.ui.season.Season
import vn.nguyenbao.bakery.ui.season.garlandRes
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

/* Tờ phiếu của tiệm: dùng cho màn Bánh 3D và phiếu đặt bánh trong khung Liên hệ. */

/** Màu nhấn của phiếu theo mùa: đỏ rượu dịp Noel, nâu ngày thường */
@Composable
fun ticketInk(): Color = remember { Season.of().gradient.first() }

/** Khăn bàn kẻ ô nhạt, nền cho các màn có tờ phiếu */
fun Modifier.gingham(): Modifier = background(Color(0xFFF3E8D6)).drawBehind {
    val step = 18.dp.toPx(); val stripe = Color(0x38D9B99B)
    var x = step; while (x < size.width) { drawRect(stripe, Offset(x, 0f), Size(step, size.height)); x += step * 2 }
    var y = step; while (y < size.height) { drawRect(stripe, Offset(0f, y), Size(size.width, step)); y += step * 2 }
}

/** Mép giấy xé hình vỏ sò. [bottom] = false: phiếu nằm sát ô nhắn, chỉ xé mép trên. */
class TicketShape(private val bottom: Boolean = true) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val want = with(density) { 24.dp.toPx() }
        val n = (size.width / want).toInt().coerceAtLeast(1)
        val w = size.width / n; val r = w * 0.36f; val flat = (w - 2 * r) / 2
        val p = Path().apply {
            moveTo(0f, 0f)
            repeat(n) { i -> lineTo(i * w + flat, 0f); arcTo(Rect(i * w + flat, -r, i * w + flat + 2 * r, r), 180f, -180f, false); lineTo((i + 1) * w, 0f) }
            lineTo(size.width, size.height)
            if (bottom) for (i in n - 1 downTo 0) { lineTo((i + 1) * w - flat, size.height); arcTo(Rect(i * w + flat, size.height - r, i * w + flat + 2 * r, size.height + r), 0f, -180f, false); lineTo(i * w, size.height) }
            else lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(p)
    }
}

@Composable
fun Ticket(modifier: Modifier = Modifier, bottom: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val shape = remember(bottom) { TicketShape(bottom) }
    Column(modifier.shadow(8.dp, shape, ambientColor = Color(0x803B2A20), spotColor = Color(0x803B2A20)).background(Bakery.colors.surface, shape), content = content)
}

/** Nét đứt ngang trên phiếu */
@Composable
fun TicketRule(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(2.dp).drawBehind {
    drawLine(Color(0xFFCDB898), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
})

@Composable
fun TicketHead(title: String) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("NGUYÊN BẢO BAKERY", style = Bakery.type.label.copy(fontSize = 12.sp, letterSpacing = 1.sp), color = ticketInk())
    Text(title, style = Bakery.type.display, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() }.padding(top = 2.dp, bottom = 12.dp))
    TicketRule()
}

/** Dòng "mục ......... giá trị" trên phiếu */
@Composable
fun TicketLine(label: String, value: String?, empty: String = "Chưa có") {
    val c = Bakery.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = Bakery.type.body, color = c.muted, modifier = Modifier.width(104.dp))
        Text(value ?: empty, style = Bakery.type.title, color = if (value != null) c.text else c.accentInk, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable
fun TicketButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, loading: Boolean = false) {
    val c = Bakery.colors
    Surface(onClick = onClick, enabled = enabled && !loading, shape = BakeryShapes.button, color = if (enabled) ticketInk() else c.soft, contentColor = if (enabled) c.onPrimary else c.muted,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Box(contentAlignment = Alignment.Center) {
            if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = c.onPrimary, strokeWidth = 2.5.dp)
            else Text(text, style = Bakery.type.title.copy(fontSize = 16.sp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
        }
    }
}

/** Khung ảnh dán lên phiếu bằng miếng băng dính, hơi lệch như dán tay */
@Composable
fun TapedFrame(modifier: Modifier = Modifier, tilt: Float = -2f, tape: Boolean = true, content: @Composable BoxScope.() -> Unit) = Box(modifier.rotate(tilt), contentAlignment = Alignment.TopCenter) {
    Box(Modifier.shadow(5.dp, RoundedCornerShape(2.dp)).background(Color.White).padding(if (tape) 9.dp else 4.dp), content = content)
    if (tape) Box(Modifier.offset(y = (-13).dp).rotate(-tilt).size(88.dp, 25.dp).background(Color(0xD9E6C998)))
}

/** Tấm ảnh khách đưa: giữ đúng tỉ lệ để thấy trọn chiếc bánh sẽ được dựng */
@Composable
fun TapedPhoto(b: Bitmap, description: String, modifier: Modifier = Modifier, height: Dp = 200.dp) {
    val ratio = (b.width.toFloat() / b.height).coerceIn(0.75f, 1.3f)
    TapedFrame(modifier) { Image(b.asImageBitmap(), description, Modifier.size(height * ratio, height), contentScale = ContentScale.Fit) }
}

/** Nhành trang trí của mùa ở góc trên, ngày thường thì không có */
@Composable
fun BoxScope.SeasonGarland() {
    val res = remember { Season.of().garlandRes() } ?: return
    Image(painterResource(res), null, Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-4).dp).size(170.dp, 104.dp), contentScale = ContentScale.Fit, alignment = Alignment.TopEnd)
}
