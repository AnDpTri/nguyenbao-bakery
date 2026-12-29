package vn.nguyenbao.bakery.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Phương án A · "Espresso & Vàng"
 * Màu lấy đúng từ trang so sánh (docs/phuong_an_giao_dien/style.css, [data-v="A"]),
 * đã kiểm tra độ tương phản chữ/nền đạt WCAG AA (≥ 4,5:1).
 */
@Immutable
data class BakeryColors(
    val background: Color = Color(0xFFF7F1E8),
    val surface: Color = Color(0xFFFFFDF9),
    val text: Color = Color(0xFF2B2019),
    val muted: Color = Color(0xFF75655A),
    val border: Color = Color(0xFFE8DDCF),
    val primary: Color = Color(0xFF3B2A20),
    val onPrimary: Color = Color(0xFFFFF8EE),
    val soft: Color = Color(0xFFEFE4D5),
    val accent: Color = Color(0xFFB8925A),
    val accentSoft: Color = Color(0xFFF3E6CF),
    val accentInk: Color = Color(0xFF765826),
    val heroGold: Color = Color(0xFFE6C998),
    val ok: Color = Color(0xFF366E45),
    val okSoft: Color = Color(0xFFE3F0E5),
    val warn: Color = Color(0xFF94600F),
    val warnSoft: Color = Color(0xFFFAEED8),
    val bad: Color = Color(0xFFA23A2E),
    val badSoft: Color = Color(0xFFF7E1DD),
    val info: Color = Color(0xFF335F87),
    val infoSoft: Color = Color(0xFFE2ECF6),
)

/**
 * Font: tiêu đề chữ có chân, nội dung không chân.
 * Bản thiết kế dùng Playfair Display + Be Vietnam Pro. Khi thêm file .ttf vào res/font,
 * chỉ cần đổi hai dòng dưới (xem README). Hiện dùng font hệ thống tương đương.
 */
val HeadingFont: FontFamily = FontFamily.Serif
val BodyFont: FontFamily = FontFamily.SansSerif

@Immutable
data class BakeryType(
    val display: TextStyle = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 31.sp),
    val h1: TextStyle = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 26.sp),
    val h2: TextStyle = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
    val title: TextStyle = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, lineHeight = 20.sp),
    val body: TextStyle = TextStyle(fontFamily = BodyFont, fontSize = 14.sp, lineHeight = 20.sp),
    val muted: TextStyle = TextStyle(fontFamily = BodyFont, fontSize = 12.5.sp, lineHeight = 17.sp),
    val label: TextStyle = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    val price: TextStyle = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    val eyebrow: TextStyle = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.5.sp),
)

object BakeryShapes {
    val card = RoundedCornerShape(18.dp)
    val button = RoundedCornerShape(14.dp)
    val input = RoundedCornerShape(14.dp)
    val thumb = RoundedCornerShape(14.dp)
    val hero = RoundedCornerShape(22.dp)
    val pill = RoundedCornerShape(50)
}

val LocalBakeryColors = staticCompositionLocalOf { BakeryColors() }
val LocalBakeryType = staticCompositionLocalOf { BakeryType() }

/** true ở phía quản trị: không hoạ tiết mùa, không hình vẽ, không chuyển động trang trí */
val LocalPlain = staticCompositionLocalOf { false }

/** true trong trang trải phẳng của quản trị: thẻ thành mục liền mép, ngăn nhau bằng đường kẻ, không hộp trong hộp */
val LocalFlat = staticCompositionLocalOf { false }

/** Màu và chữ cho phía quản trị: nền xám nhạt, thẻ trắng, chữ không chân, số thẳng cột. */
private val AdminColors = BakeryColors(background = Color(0xFFF5F5F4), surface = Color.White, text = Color(0xFF1F1C1A), muted = Color(0xFF66605B),
    border = Color(0xFFE2E0DD), soft = Color(0xFFECEAE8))
private val AdminType = BakeryType().let { t ->
    fun TextStyle.plain() = copy(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    t.copy(display = t.display.plain().copy(fontSize = 22.sp), h1 = t.h1.plain().copy(fontSize = 20.sp), h2 = t.h2.plain().copy(fontSize = 16.sp),
        title = t.title.copy(fontFeatureSettings = "tnum"), body = t.body.copy(fontFeatureSettings = "tnum"), price = t.price.copy(fontFeatureSettings = "tnum"))
}

/** Trang dùng chung với phía khách (tài khoản, chính sách) vẫn giữ thẻ khi mở từ quản trị */
@Composable
fun Boxed(content: @Composable () -> Unit) = CompositionLocalProvider(LocalFlat provides false, content = content)

@Composable
fun AdminTheme(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalPlain provides true, LocalFlat provides true, LocalBakeryColors provides AdminColors, LocalBakeryType provides AdminType, content = content)

/** Truy cập nhanh: Bakery.colors.primary, Bakery.type.h1 */
object Bakery {
    val colors: BakeryColors @Composable get() = LocalBakeryColors.current
    val type: BakeryType @Composable get() = LocalBakeryType.current
}

@Composable
fun NguyenBaoTheme(content: @Composable () -> Unit) {
    val c = BakeryColors()
    val t = BakeryType()
    val scheme = lightColorScheme(
        primary = c.primary, onPrimary = c.onPrimary, primaryContainer = c.soft, onPrimaryContainer = c.primary,
        secondary = c.accent, onSecondary = c.text, secondaryContainer = c.accentSoft, onSecondaryContainer = c.accentInk,
        background = c.background, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.soft, onSurfaceVariant = c.muted, outline = c.border, outlineVariant = c.border,
        error = c.bad, onError = Color.White, errorContainer = c.badSoft, onErrorContainer = c.bad,
    )
    val typography = Typography(
        headlineMedium = t.display, titleLarge = t.h1, titleMedium = t.h2, titleSmall = t.title,
        bodyLarge = t.body, bodyMedium = t.body, bodySmall = t.muted, labelLarge = t.label,
    )
    val shapes = Shapes(small = BakeryShapes.input, medium = BakeryShapes.card, large = BakeryShapes.hero)
    CompositionLocalProvider(LocalBakeryColors provides c, LocalBakeryType provides t) {
        MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
    }
}
