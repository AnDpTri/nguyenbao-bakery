package vn.nguyenbao.bakery.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.Role.Companion.RadioButton
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.nguyenbao.bakery.ui.theme.Bakery

/* Mảnh giao diện dùng chung cho Giỏ hàng, Đơn hàng, Thông báo và Tài khoản của khách: ảnh nhỏ để nhận ra bánh, chữ và việc cần làm đi trước. */

/** Ảnh bánh nhỏ đứng đầu mỗi dòng: đủ để nhận ra chiếc nào, không lấn phần chữ */
@Composable
fun CakeThumb(imageKey: String, imageUrl: String = "", size: Dp = 60.dp, faded: Boolean = false) =
    CakeImage(imageKey, Modifier.size(size).clip(RoundedCornerShape(14.dp)).graphicsLayer { alpha = if (faded) .55f else 1f }, imageUrl)

/** Trang trống: một chiếc bánh và lối đi tiếp, thay cho biểu tượng xám */
@Composable
fun PhotoEmpty(imageKey: String, title: String, text: String, action: String, onAction: () -> Unit, second: String? = null, onSecond: () -> Unit = {}) =
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CakeImage(imageKey, Modifier.size(104.dp).clip(CircleShape))
        Text(title, style = Bakery.type.h1, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp).semantics { heading() })
        Text(text, style = Bakery.type.body, color = Bakery.colors.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
        PrimaryButton(action, onAction, Modifier.fillMaxWidth())
        if (second != null) TextLink(second, onSecond, Modifier.padding(top = 10.dp))
    }

/** Hai nửa nền kem, nửa đang chọn nổi lên */
@Composable
fun Segments(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Bakery.colors
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.soft).padding(4.dp)) {
        tabs.forEachIndexed { i, t ->
            val on = i == selected
            Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (on) c.surface else Color.Transparent).clickable(role = Role.Tab) { onSelect(i) }.semantics { this.selected = on }.heightIn(min = 42.dp), contentAlignment = Alignment.Center) {
                Text(t, style = Bakery.type.title, color = if (on) c.text else c.muted)
            }
        }
    }
}

/** Ô chọn có hình: cách nhận bánh, cách trả tiền */
@Composable
fun RowScope.PickTile(icon: Ico, title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    val c = Bakery.colors; val shape = RoundedCornerShape(14.dp)
    Column(Modifier.weight(1f).fillMaxHeight().clip(shape).background(c.surface).border(2.dp, if (on) c.primary else Color.Transparent, shape).clickable(role = RadioButton, onClick = onClick).semantics { selected = on }.padding(horizontal = 12.dp, vertical = 11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { BIcon(icon, size = 19.dp, tint = if (on) c.primary else c.muted); Text(title, style = Bakery.type.title) }
        Text(sub, style = Bakery.type.muted, color = c.muted)
    }
}

/** Đơn đi tới đâu: chốt đơn, làm bánh, giao tới tay */
@Composable
fun Progress(done: Float, label: String) {
    val c = Bakery.colors; val ink = ticketInk()
    Row(Modifier.fillMaxWidth().semantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) { i ->
            Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(c.border)) { Box(Modifier.fillMaxWidth((done - i).coerceIn(0f, 1f)).height(5.dp).background(ink)) }
        }
    }
}

/** Dòng có biểu tượng, chạm để mở */
@Composable
fun MenuRow(icon: Ico, title: String, sub: String = "", value: String = "", onClick: () -> Unit) {
    val c = Bakery.colors
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 54.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        BIcon(icon, size = 21.dp, tint = c.accentInk)
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Text(title, style = Bakery.type.title)
            if (sub.isNotBlank()) Text(sub, style = Bakery.type.muted, color = c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (value.isNotBlank()) Text(value, style = Bakery.type.body, color = c.muted, modifier = Modifier.padding(end = 6.dp))
        BIcon(Ico.Chevron, size = 16.dp, tint = c.muted)
    }
}
