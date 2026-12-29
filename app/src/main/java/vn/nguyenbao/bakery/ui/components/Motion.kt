package vn.nguyenbao.bakery.ui.components

import vn.nguyenbao.bakery.ui.theme.LocalPlain
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import vn.nguyenbao.bakery.ui.theme.Bakery

/*
 * Các hiệu ứng chuyển động nhỏ cho app sinh động hơn.
 * Tất cả tự tắt khi người dùng bật "Xóa ảnh động / giảm chuyển động" trong cài đặt trợ năng của máy.
 */

/** true nếu máy đang tắt hiệu ứng chuyển động (Animator duration scale = 0). */
@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalPlain.current) return true // phía quản trị: không chuyển động trang trí
    val ctx = LocalContext.current
    return remember {
        runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}

/** Nút hơi lún xuống khi đang nhấn rồi nảy lại khi thả. */
fun Modifier.pressBounce(interaction: MutableInteractionSource, pressedScale: Float = 0.95f): Modifier = composed {
    val reduced = rememberReducedMotion()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && !reduced) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "press",
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Phần tử hiện dần và trượt nhẹ lên khi xuất hiện lần đầu (thẻ bánh khi cuộn tới). */
fun Modifier.appearIn(index: Int = 0): Modifier = composed {
    val reduced = rememberReducedMotion()
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) progress.animateTo(1f, tween(durationMillis = 380, delayMillis = (index % 6) * 45, easing = FastOutSlowInEasing))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 36f
    }
}

/** Phóng to rồi thu lại mỗi khi [trigger] đổi (tim yêu thích, số trên giỏ hàng). */
fun Modifier.popOnChange(trigger: Any?): Modifier = composed {
    val reduced = rememberReducedMotion()
    val scale = remember { Animatable(1f) }
    // Bỏ qua lần đầu (khi phần tử mới hiện), chỉ nảy khi giá trị thật sự đổi
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(trigger) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        if (reduced) return@LaunchedEffect
        scale.snapTo(1.35f)
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** Khung xám nhấp nháy chờ trong lúc tải dữ liệu. */
@Composable
fun ShimmerBox(modifier: Modifier, shape: Shape) {
    val c = Bakery.colors
    val reduced = rememberReducedMotion()
    val x = if (reduced) 0.5f else {
        val t = rememberInfiniteTransition(label = "shimmer")
        val v by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "x")
        v
    }
    Box(
        modifier.clip(shape).background(
            Brush.linearGradient(
                0f to c.soft, ((x - 0.3f).coerceIn(0f, 1f)) to c.soft, x.coerceIn(0f, 1f) to Color.White.copy(alpha = .7f),
                ((x + 0.3f).coerceIn(0f, 1f)) to c.soft, 1f to c.soft,
            ),
        ),
    )
}
