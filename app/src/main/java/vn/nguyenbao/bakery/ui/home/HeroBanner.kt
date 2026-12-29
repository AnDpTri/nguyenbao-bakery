package vn.nguyenbao.bakery.ui.home

import androidx.compose.runtime.setValue

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import vn.nguyenbao.bakery.ui.common.CopyPool
import vn.nguyenbao.bakery.ui.components.CakeImage
import vn.nguyenbao.bakery.ui.components.rememberReducedMotion
import vn.nguyenbao.bakery.ui.season.ParticleKind
import vn.nguyenbao.bakery.ui.season.Season
import vn.nguyenbao.bakery.ui.season.SeasonFx
import vn.nguyenbao.bakery.ui.season.SeasonalParticles
import vn.nguyenbao.bakery.ui.season.garlandRes
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

/*
 * BANNER ĐẦU TRANG CHỦ
 *
 * Để làm gì: trả lời câu hỏi đầu tiên của khách khi mở app, "hôm nay tiệm có gì mình cần biết?".
 * Ba trang ứng với ba lý do thật khiến khách mở app:
 *   1. Bánh theo mùa, có hạn đặt  → không lỡ hạn (Noel: đặt trước 23/12).
 *   2. Bánh làm theo mẫu riêng   → điểm khác của tiệm: thấy mẫu 3D trước khi tiệm làm.
 *   3. Bánh mì, bánh mặn          → mua ngay, nhận sớm nhất sau 2 giờ.
 * Mỗi trang chỉ có: ảnh bánh thật, câu dẫn, tên chiếc bánh trong ảnh (dòng nhỏ), một nút đi thẳng tới việc cần làm.
 *
 * Phần chung (nhận diện của tiệm, giống nhau ở mọi trang):
 *   - thẻ màu đậm, đường chỉ vàng viền trong: như nhãn hộp bánh của tiệm;
 *   - ảnh bánh tròn, quanh là chuỗi hạt kem: dấu hiệu bánh kem bắt tay, tiệm nhà làm;
 *   - gạch vàng ngắn tách tên bánh với thông tin; nút vàng là thứ duy nhất để bấm.
 * Phần riêng (mỗi trang một ý, không trang trí cho có):
 *   - trang mùa: hoa văn bông tuyết, tuyết rơi, lấp lánh → báo "đây là việc theo mùa, có hạn";
 *   - trang mẫu riêng: mũi tên vòng chạy quanh bánh → gợi "xoay xem 3D được";
 *   - trang tủ bánh: hơi nóng bốc lên → bánh mới làm trong ngày.
 * Chuyển động: tự sang trang sau 6 giây để khách thấy đủ ba ý mà không phải vuốt;
 * chữ hiện lần lượt tên → thông tin → nút đúng thứ tự mắt đọc; nút loé sáng một lần để chỉ chỗ bấm.
 */

enum class SlideKind { SEASON, CUSTOM, FRESH }

data class HeroSlide(
    val kind: SlideKind, val title: String, val info: String, val cta: String, val imageKey: String,
    val base: Color, val accent: Color, val season: Season?, val onClick: () -> Unit,
    /** Các bánh có thể thay nhau xuất hiện ở trang này (mã ảnh to tên món); trống thì giữ bánh cố định. */
    val pool: List<Pair<String, String>> = emptyList(),
)

// Bánh thay phiên trên banner, mỗi trang một nhóm hợp ý của trang đó
private val SeasonPool = listOf("bow" to "Bánh kem nơ hồng", "bento" to "Bánh bento nơ hồng", "couple" to "Bánh kem cặp đôi")
private val CustomPool = listOf("twenty" to "Bánh kem tuổi 20", "couple" to "Bánh kem cặp đôi", "bow" to "Bánh kem nơ hồng", "bento" to "Bánh bento nơ hồng")
// Chỉ bánh mua ngay được; bánh kem phải trao đổi trước nên không hứa "2 giờ"
private val FreshPool = listOf("pizza" to "Pizza mini xúc xích", "burger" to "Bánh burger vừng",
    "floss" to "Bánh mì ruốc hành", "brioche" to "Bánh mì hoa cúc")

private val Gold = Color(0xFFE6C998)

fun heroSlides(season: Season, onSeason: () -> Unit, onCustom: () -> Unit, onShop: () -> Unit): List<HeroSlide> {
    val first = when (val now = season) {
        Season.CHRISTMAS -> HeroSlide(SlideKind.SEASON, CopyPool.noel.title, "Bánh kem nơ hồng", CopyPool.noel.cta,
            "bow", Color(0xFF5E1A1E), Gold, season, onSeason, SeasonPool)
        Season.REGULAR -> null
        else -> HeroSlide(SlideKind.SEASON, now.title, "", now.cta, now.imageKey, now.gradient.first(), now.accent, now, onSeason, SeasonPool)
    }
    return listOfNotNull(
        first,
        HeroSlide(SlideKind.CUSTOM, CopyPool.custom.title, "Bánh kem tuổi 20", CopyPool.custom.cta,
            "twenty", Color(0xFF2B2019), Gold, null, onCustom, CustomPool),
        HeroSlide(SlideKind.FRESH, CopyPool.fresh.title, "Bánh mì hoa cúc", CopyPool.fresh.cta,
            "brioche", Color(0xFF4A2128), Color(0xFFF2C4C9), null, onShop, FreshPool),
    )
}

@Composable
fun HeroBanner(slides: List<HeroSlide>) {
    val pager = rememberPagerState { slides.size }
    val reduced = rememberReducedMotion()
    // Bánh đang hiện ở từng trang. Mỗi khi rời một trang (đã khuất), đổi trang đó sang bánh khác ngẫu nhiên,
    // để vòng sau khách thấy chiếc khác; không đổi khi đang nhìn nên không bị giật.
    val picks = remember(slides) {
        // chọn lần lượt từng trang, tránh bánh đã có ở trang trước để không trùng nhau
        val chosen = mutableListOf<Pair<String, String>>()
        slides.forEach { sl -> chosen += sl.pool.filter { p -> chosen.none { it.first == p.first } }.randomOrNull() ?: sl.pool.randomOrNull() ?: (sl.imageKey to sl.info) }
        androidx.compose.runtime.mutableStateListOf(*chosen.toTypedArray())
    }
    var lastPage by remember(slides) { androidx.compose.runtime.mutableIntStateOf(pager.settledPage) }
    LaunchedEffect(pager.settledPage) {
        val left = lastPage; lastPage = pager.settledPage
        if (left == pager.settledPage) return@LaunchedEffect
        val pool = slides.getOrNull(left)?.pool.orEmpty()
        // bánh mới: khác bánh vừa hiện ở trang này và khác bánh đang ở các trang còn lại
        pool.filter { p -> picks.none { it.first == p.first } }.randomOrNull()?.let { picks[left] = it }
    }
    // Chỉ đặt lại hẹn giờ khi trang đã dừng hẳn, để lần trượt trang không tự huỷ chính nó.
    LaunchedEffect(pager.settledPage, reduced) {
        if (reduced || slides.size < 2) return@LaunchedEffect
        delay(6_000)
        if (!pager.isScrollInProgress) pager.animateScrollToPage((pager.settledPage + 1) % slides.size, animationSpec = tween(700))
    }
    val decoIndex = slides.indexOfFirst { it.kind == SlideKind.SEASON && it.season?.let { s -> s.garlandRes() } != null }
    val garland = slides.getOrNull(decoIndex)?.season?.let { it.garlandRes() }
    Column {
      Box {
        HorizontalPager(pager, Modifier.fillMaxWidth().height(214.dp), pageSpacing = 10.dp) { i ->
            val motion = SlideMotion(pager.settledPage == i, { (pager.currentPage - i) + pager.currentPageOffsetFraction }, reduced || SeasonFx.paused)
            CompositionLocalProvider(LocalSlideMotion provides motion) {
                Box(Modifier.graphicsLayer {
                    val f = abs(motion.offset()).coerceIn(0f, 1f)
                    scaleX = 1f - .05f * f; scaleY = 1f - .05f * f
                }) { CardSlide(slides[i].let { sl -> if (sl.pool.isEmpty()) sl else sl.copy(imageKey = picks[i].first, info = picks[i].second) }) }
            }
        }
        // Nhành thông Noel quàng qua góc dưới trái, tràn ra ngoài mép banner; mờ dần khi vuốt sang trang khác
        if (garland != null) Image(painterResource(garland), null,
            Modifier.align(Alignment.BottomStart).offset(x = (-32).dp, y = 25.dp).size(220.dp, 110.dp)
            .graphicsLayer { alpha = 1f - abs((pager.currentPage - decoIndex) + pager.currentPageOffsetFraction).coerceIn(0f, 1f) })
      }
        // Chấm trang: cho biết còn trang khác và đang ở trang nào
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
            repeat(slides.size) { i ->
                val w by animateDpAsState(if (pager.currentPage == i) 18.dp else 6.dp, label = "dot")
                Box(Modifier.padding(horizontal = 3.dp).width(w).height(6.dp).clip(CircleShape)
                    .background(if (pager.currentPage == i) Bakery.colors.primary else Bakery.colors.border))
            }
        }
    }
}

@Composable
private fun CardSlide(s: HeroSlide) {
    val dark = s.base.copy(red = s.base.red * .7f, green = s.base.green * .7f, blue = s.base.blue * .7f)
    Box(Modifier.fillMaxSize().clip(BakeryShapes.hero).background(Brush.linearGradient(listOf(s.base, dark)))
        .clickable(onClick = s.onClick)) {
        if (s.kind == SlideKind.SEASON && s.season?.particle == ParticleKind.SNOW) SnowPattern(s.accent, Modifier.matchParentSize())
        // Đường chỉ vàng viền trong
        Canvas(Modifier.matchParentSize()) {
            val inset = 7.dp.toPx()
            drawRoundRect(s.accent.copy(alpha = .35f), Offset(inset, inset), size.copy(size.width - 2 * inset, size.height - 2 * inset),
                CornerRadius(16.dp.toPx()), style = Stroke(1.dp.toPx()))
        }
        // Ảnh bánh tròn trên nền vòng sáng, viền chuỗi hạt kem
        Box(Modifier.align(Alignment.BottomEnd).offset(x = 70.dp, y = 70.dp).size(270.dp).clip(CircleShape).background(s.accent.copy(alpha = .12f)))
        Box(Modifier.align(Alignment.BottomEnd).offset(x = 30.dp, y = 28.dp).size(206.dp), contentAlignment = Alignment.Center) {
            PipingRing(s.accent, Modifier.size(196.dp))
            if (s.kind == SlideKind.CUSTOM) OrbitArrow(s.accent, Modifier.matchParentSize())
            Box(Modifier.size(176.dp).shadow(16.dp, CircleShape).clip(CircleShape)) {
                CakeImage(s.imageKey, Modifier.fillMaxSize().kenBurns(), contentDescription = s.title.replace('\n', ' '))
            }
            if (s.kind == SlideKind.FRESH) Steam(Modifier.align(Alignment.TopStart).offset(x = 6.dp, y = (-34).dp).size(84.dp, 60.dp))
        }
        if (s.kind == SlideKind.SEASON) {
            Sparkles(s.accent, Modifier.matchParentSize(), count = 10)
            s.season?.let { SeasonalParticles(it, Modifier.matchParentSize(), count = 14, scale = 0.7f) }
        }
        // Chữ và nút cùng một cột: nút luôn nằm dưới chữ, không bao giờ đè lên nhau
        val noel = s.kind == SlideKind.SEASON && s.season?.let { it.garlandRes() } != null
        Column(Modifier.fillMaxSize().padding(start = 20.dp, top = 18.dp, end = 136.dp, bottom = if (noel) 40.dp else 18.dp)) {
            Text(s.title, style = Bakery.type.display.copy(fontSize = 22.sp, lineHeight = 26.sp), color = Color.White, modifier = Modifier.enter(0))
            Box(Modifier.enter(1).padding(top = 8.dp).width(28.dp).height(2.dp).background(s.accent))
            if (s.info.isNotBlank()) Text(s.info, style = Bakery.type.body.copy(fontSize = 14.sp), color = Color.White.copy(alpha = .9f),
                modifier = Modifier.enter(1).padding(top = 7.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f).height(8.dp))
            Cta(s.cta, s.accent, Bakery.colors.text, s.onClick, Modifier.enter(2))
        }
    }
}

@Composable
private fun Cta(text: String, bg: Color, fg: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, shape = BakeryShapes.pill, color = bg, contentColor = fg, modifier = modifier) {
        Text("$text  ›", style = Bakery.type.label.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.shineOnce().padding(horizontal = 16.dp, vertical = 10.dp), maxLines = 1)
    }
}

// ---------- Trang trí ----------

/** Chuỗi hạt kem quanh ảnh bánh (hạt to xen hạt nhỏ), như đường bắt kem trên bánh thật. */
@Composable
private fun PipingRing(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2 - 4.dp.toPx()
        val n = 36
        for (k in 0 until n) {
            val a = k * 2 * PI.toFloat() / n
            val big = k % 2 == 0
            drawCircle(if (big) color else color.copy(alpha = .65f), radius = (if (big) 4f else 2.4f).dp.toPx(),
                center = Offset(center.x + r * cos(a), center.y + r * sin(a)))
        }
    }
}

/** Trang mẫu riêng: mũi tên vòng chạy quanh bánh, gợi ý mẫu xoay xem 3D được. */
@Composable
private fun OrbitArrow(color: Color, modifier: Modifier) {
    val m = LocalSlideMotion.current
    val t = rememberInfiniteTransition(label = "orbit")
    val turn by t.animateFloat(0f, 360f, infiniteRepeatable(tween(5_000, easing = LinearEasing)), label = "turn")
    Canvas(modifier) {
        val r = size.minDimension / 2
        val start = if (m.reduced) 200f else turn + 200f
        val sweep = 70f
        val stroke = 2.dp.toPx()
        drawArc(color, start, sweep, false, topLeft = Offset(center.x - r + stroke, center.y - r + stroke),
            size = size.copy(2 * r - 2 * stroke, 2 * r - 2 * stroke), style = Stroke(stroke, cap = StrokeCap.Round))
        // đầu mũi tên ở cuối cung
        val end = Math.toRadians((start + sweep).toDouble())
        val tip = Offset(center.x + (r - stroke) * cos(end).toFloat(), center.y + (r - stroke) * sin(end).toFloat())
        val dir = end + PI / 2
        val back = 7.dp.toPx()
        val p = Path().apply {
            moveTo(tip.x + back * .6f * cos(dir).toFloat(), tip.y + back * .6f * sin(dir).toFloat())
            lineTo(tip.x - back * cos(dir - .5).toFloat(), tip.y - back * sin(dir - .5).toFloat())
            lineTo(tip.x - back * cos(dir + .5).toFloat(), tip.y - back * sin(dir + .5).toFloat())
            close()
        }
        drawPath(p, color)
    }
}

/** Trang tủ bánh: ba làn hơi nóng bốc lên, bánh mới làm trong ngày. */
@Composable
private fun Steam(modifier: Modifier) {
    val m = LocalSlideMotion.current
    val t = rememberInfiniteTransition(label = "steam")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2_800, easing = LinearEasing)), label = "p")
    Canvas(modifier) {
        for (k in 0 until 3) {
            val ph = if (m.reduced) .5f else (p + k / 3f) % 1f
            val x = size.width * (.25f + .25f * k)
            val y0 = size.height * (1f - ph)
            val alpha = sin(ph * PI).toFloat() * .75f
            val path = Path().apply {
                moveTo(x, y0 + 18.dp.toPx())
                cubicTo(x - 6.dp.toPx(), y0 + 12.dp.toPx(), x + 6.dp.toPx(), y0 + 6.dp.toPx(), x, y0)
            }
            drawPath(path, Color.White.copy(alpha = alpha), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** Trang mùa: hoa văn bông tuyết chìm trên nền. */
@Composable
private fun SnowPattern(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val step = 34.dp.toPx()
        val c = color.copy(alpha = .09f)
        var row = 0
        var y = step / 2
        while (y < size.height) {
            var x = if (row % 2 == 0) step / 2 else step
            while (x < size.width) { snowflake(Offset(x, y), 5.dp.toPx(), c); x += step }
            y += step * .86f; row++
        }
    }
}

private fun DrawScope.snowflake(at: Offset, r: Float, c: Color) {
    for (k in 0 until 3) {
        val a = k * PI.toFloat() / 3
        val dx = r * cos(a); val dy = r * sin(a)
        drawLine(c, Offset(at.x - dx, at.y - dy), Offset(at.x + dx, at.y + dy), strokeWidth = 1.dp.toPx())
    }
}

/** Trang mùa: đốm sáng bốn cánh lấp lánh. */
@Composable
private fun Sparkles(color: Color, modifier: Modifier, count: Int) {
    val m = LocalSlideMotion.current
    val seeds = remember(count) { List(count) { i -> val r = Random(i * 7919L + 13); floatArrayOf(r.nextFloat() * .6f, r.nextFloat(), r.nextFloat(), .5f + r.nextFloat()) } }
    val t = rememberInfiniteTransition(label = "spark")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3_200, easing = LinearEasing)), label = "p")
    Canvas(modifier) {
        seeds.forEach { (sx, sy, sp, sz) ->
            val tw = if (m.reduced) .6f else sin(((phase + sp) % 1f) * 2 * PI).toFloat() * .5f + .5f
            if (tw < .15f) return@forEach
            val c = Offset(sx * size.width, sy * size.height)
            val r = 5.dp.toPx() * sz * tw
            val p = Path().apply {
                moveTo(c.x, c.y - r); quadraticTo(c.x, c.y, c.x + r, c.y); quadraticTo(c.x, c.y, c.x, c.y + r)
                quadraticTo(c.x, c.y, c.x - r, c.y); quadraticTo(c.x, c.y, c.x, c.y - r); close()
            }
            drawPath(p, color.copy(alpha = tw.coerceIn(0f, 1f)))
        }
    }
}

// ---------- Chuyển động ----------

class SlideMotion(val active: Boolean, val offset: () -> Float, val reduced: Boolean)
val LocalSlideMotion = staticCompositionLocalOf { SlideMotion(true, { 0f }, false) }

/** Ảnh bánh phóng to rất chậm khi trang đang hiện, lệch nhẹ theo tay khi vuốt. */
@Composable
private fun Modifier.kenBurns(): Modifier {
    val m = LocalSlideMotion.current
    val zoom = remember { Animatable(1f) }
    LaunchedEffect(m.active, m.reduced) {
        if (m.reduced) { zoom.snapTo(1.04f); return@LaunchedEffect }
        if (m.active) { zoom.snapTo(1f); zoom.animateTo(1.12f, tween(7_000, easing = LinearEasing)) } else zoom.snapTo(1f)
    }
    return graphicsLayer { scaleX = zoom.value; scaleY = zoom.value; translationX = m.offset() * size.width * .22f }
}

/** Chữ và nút hiện lần lượt theo thứ tự đọc mỗi khi trang được chọn. */
@Composable
private fun Modifier.enter(order: Int): Modifier {
    val m = LocalSlideMotion.current
    val a = remember { Animatable(if (m.active) 0f else 1f) }
    LaunchedEffect(m.active, m.reduced) {
        if (m.reduced) { a.snapTo(1f); return@LaunchedEffect }
        if (m.active) { a.snapTo(0f); delay(140L + order * 120L); a.animateTo(1f, spring(dampingRatio = .8f, stiffness = 260f)) }
    }
    return graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = (1f - a.value) * 18.dp.toPx() }
}

/** Nút loé sáng một lần sau khi trang hiện: chỉ cho khách chỗ bấm, rồi đứng yên. */
@Composable
private fun Modifier.shineOnce(): Modifier {
    val m = LocalSlideMotion.current
    val x = remember { Animatable(-1f) }
    LaunchedEffect(m.active, m.reduced) {
        if (m.reduced || !m.active) { x.snapTo(-1f); return@LaunchedEffect }
        x.snapTo(-1f); delay(900); x.animateTo(2f, tween(900, easing = LinearEasing))
    }
    return drawWithContent {
        drawContent()
        val v = x.value
        if (v in -.5f..1.5f) {
            val cx = v * size.width
            drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .5f), Color.Transparent),
                start = Offset(cx - 40f, 0f), end = Offset(cx + 40f, size.height)))
        }
    }
}

@Suppress("unused") private val keepRect: Rect? = null
