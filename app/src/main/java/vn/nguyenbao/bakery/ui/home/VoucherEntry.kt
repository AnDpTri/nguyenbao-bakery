package vn.nguyenbao.bakery.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nguyenbao.bakery.ui.components.rememberReducedMotion
import vn.nguyenbao.bakery.ui.theme.Bakery

private val Wine = Color(0xFF7E1F2A)
private val Gold = Color(0xFFE7C98F)
private val Cream = Color(0xFFFBEFD8)

/**
 * Lối vào ví ưu đãi (voucher, Lịch Mùa Vọng): tấm phiếu giảm giá bấm lỗ hai bên,
 * thỉnh thoảng lắc nhẹ như phiếu treo. Khách bấm × để ẩn trong lần mở app này.
 * @param compact đang cuộn danh sách: phiếu thu nhỏ để không che tên bánh, giá.
 */
@Composable
fun BoxScope.VoucherEntry(compact: Boolean, bottomPadding: Dp, onClick: () -> Unit) {
    var hidden by rememberSaveable { mutableStateOf(false) }
    AnimatedVisibility(!hidden, Modifier.align(Alignment.BottomEnd), exit = fadeOut() + scaleOut()) {
        VoucherTicket(compact, bottomPadding, onClick) { hidden = true }
    }
}

/** Hình phiếu: chữ nhật bo góc, khuyết nửa hình tròn ở giữa hai cạnh bên. */
private class TicketShape(private val corner: Dp = 10.dp, private val notch: Dp = 7.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { corner.toPx() }
        val n = with(density) { notch.toPx() }
        val body = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, r, r)) }
        val holes = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(Offset(0f, size.height / 2), n))
            addOval(androidx.compose.ui.geometry.Rect(Offset(size.width, size.height / 2), n))
        }
        return Outline.Generic(Path().apply { op(body, holes, PathOperation.Difference) })
    }
}

@Composable
private fun CloseDot(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Text("×", style = Bakery.type.muted.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = Color(0xFF5A4A40),
        modifier = modifier.size(20.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(Color.White)
            .clickable(onClick = onClose).semantics { contentDescription = "Ẩn ưu đãi" }.wrapContentSize(Alignment.Center))
}

@Composable
private fun VoucherTicket(compact: Boolean, bottomPadding: Dp, onClick: () -> Unit, onClose: () -> Unit) {
    val reduced = rememberReducedMotion()
    // Đứng nghiêng nhẹ, mỗi 4 giây lắc một nhịp như phiếu treo trước gió
    val angle by rememberInfiniteTransition(label = "ticket").animateFloat(
        initialValue = -6f, targetValue = -6f, label = "wobble",
        animationSpec = infiniteRepeatable(keyframes {
            durationMillis = 4000
            -6f at 3100; 4f at 3350; -10f at 3600; 2f at 3800; -6f at 4000
        }),
    )
    val shape = TicketShape()
    Box(Modifier.padding(end = 14.dp, bottom = bottomPadding + 16.dp)) {
        Column(
            Modifier.graphicsLayer { rotationZ = if (reduced) -6f else angle }
                .shadow(8.dp, shape).clip(shape).background(Wine).clickable(onClick = onClick)
                .semantics { contentDescription = "Nhận voucher giảm 10% đơn đầu" }
                .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = if (compact) 6.dp else 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!compact) Text("VOUCHER", style = Bakery.type.muted.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp), color = Gold)
            Text("−10%", style = Bakery.type.h2.copy(fontSize = if (compact) 15.sp else 20.sp, fontWeight = FontWeight.ExtraBold), color = Cream)
        }
        if (!compact) CloseDot(onClose, Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-8).dp))
    }
}
