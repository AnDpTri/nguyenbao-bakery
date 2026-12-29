package vn.nguyenbao.bakery.ui.season

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.MonthDay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import vn.nguyenbao.bakery.ui.components.rememberReducedMotion
import vn.nguyenbao.bakery.util.TimeUtil

/** Kiểu hạt trang trí rơi trên màn hình. */
enum class ParticleKind { SNOW, PETAL, HEART, LEAF, NONE }

/**
 * Mùa lễ của tiệm, tự chọn theo ngày (giờ Việt Nam).
 * Mỗi mùa có lời chào, màu banner và hiệu ứng rơi riêng.
 */
enum class Season(
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val cta: String,
    val gradient: List<Color>,
    val accent: Color,
    val particle: ParticleKind,
    val particleColors: List<Color>,
    val imageKey: String,
) {
    CHRISTMAS(
        "NOEL Ở NGUYÊN BẢO", "Noel này, để tiệm nướng giúp", "Bánh kem cho bàn tiệc Noel. Đặt trước 23/12, giao trước 18:00 ngày 24.", "Đặt bánh Noel",
        listOf(Color(0xFF6E1F23), Color(0xFF8E2A2A)), Color(0xFFE6C998), ParticleKind.SNOW,
        listOf(Color.White, Color(0xFFDCE6F0), Color(0xFFEFF4F8)), "bow",
    ),
    NEW_YEAR(
        "TIỆC CUỐI NĂM", "Tiệc cuối năm\ncó bánh nhà làm", "Nhắn tiệm số người và ngày cần, tiệm tư vấn cỡ bánh.", "Hỏi bánh tiệc",
        listOf(Color(0xFF2B2019), Color(0xFF4A3426)), Color(0xFFE6C998), ParticleKind.SNOW,
        listOf(Color(0xFFE6C998), Color(0xFFF3E6CF), Color.White), "bento",
    ),
    TET(
        "TẾT ĐINH MÙI", "Tết này thêm\nmột chiếc bánh", "Nhắn sớm để tiệm giữ lịch trước ngày nghỉ.", "Hỏi bánh Tết",
        listOf(Color(0xFF8A1C1C), Color(0xFFA8322A)), Color(0xFFF3D98B), ParticleKind.PETAL,
        listOf(Color(0xFFF3C845), Color(0xFFF7D96B), Color(0xFFEDB82E)), "mango",
    ),
    VALENTINE(
        "VALENTINE 14/2", "Một chiếc bánh\ncho hai người", "Bánh kem vẽ theo ý bạn.", "Hỏi bánh Valentine",
        listOf(Color(0xFF8C2443), Color(0xFFB33A5A)), Color(0xFFF6C8CF), ParticleKind.HEART,
        listOf(Color(0xFFF6C8CF), Color(0xFFFFE3E8), Color(0xFFE891A6)), "couple",
    ),
    MID_AUTUMN(
        "TRUNG THU", "Trung thu\ncùng cả nhà", "Kể ý tưởng cho bé, tiệm vẽ lên bánh.", "Hỏi bánh Trung thu",
        listOf(Color(0xFF3B2A20), Color(0xFF5C3B22)), Color(0xFFF3D98B), ParticleKind.LEAF,
        listOf(Color(0xFFE0A84B), Color(0xFFC9772F), Color(0xFFF3D98B)), "mango",
    ),
    REGULAR(
        "ĐẶT RIÊNG", "Nhắn kiểu bánh bạn cần", "Tiệm xem yêu cầu và báo giá trong giờ mở cửa.", "Bắt đầu đặt",
        listOf(Color(0xFF2B2019), Color(0xFF3B2A20)), Color(0xFFE6C998), ParticleKind.NONE, emptyList(), "twenty",
    );

    companion object {
        /** Mùa theo ngày. Tết dùng ngày dương lịch của năm 2027 (Tết Đinh Mùi rơi vào 06/02/2027). */
        /**
         * Chủ đề cố định đang dùng cho cả app. Đặt null để tự đổi theo ngày (bộ trang trí 4 mùa kia đã có sẵn).
         * Hiện giữ cố định chủ đề Noel theo yêu cầu.
         */
        val FIXED: Season? = CHRISTMAS

        fun of(date: LocalDate = TimeUtil.today()): Season = FIXED ?: byDate(date)

        /**
         * Mùa để tính ưu đãi: luôn theo ngày thật, dù giao diện đang giữ cố định. Hết 23/12 thì thôi giảm giá Noel.
         */
        fun offer(date: LocalDate = TimeUtil.today()): Season = byDate(date).let { if (it == CHRISTMAS && date.dayOfMonth > 23) NEW_YEAR else it }

        /** Mùa theo ngày (dùng khi FIXED = null). */
        fun byDate(date: LocalDate = TimeUtil.today()): Season {
            val md = MonthDay.from(date)
            fun inRange(from: String, to: String) = !md.isBefore(MonthDay.parse("--$from")) && !md.isAfter(MonthDay.parse("--$to"))
            return when {
                inRange("12-10", "12-26") -> CHRISTMAS
                inRange("12-27", "12-31") || inRange("01-01", "01-05") -> NEW_YEAR
                inRange("01-20", "02-13") -> TET
                inRange("02-14", "02-15") -> VALENTINE
                inRange("09-01", "09-30") -> MID_AUTUMN
                else -> REGULAR
            }
        }
    }
}

/**
 * Công tắc tạm dừng hiệu ứng trang trí (tuyết, banner chuyển động).
 * Trình xem 3D bật nó khi đang mở để GPU dành cho mô hình, đóng là chạy lại.
 */
object SeasonFx {
    var pauseCount by mutableIntStateOf(0)
    val paused get() = pauseCount > 0
}

private class Particle(var x: Float, var y: Float, val size: Float, val speed: Float, val drift: Float, val phase: Float, val color: Int, var angle: Float)

/**
 * Lớp hạt rơi trang trí (tuyết, cánh mai, tim, lá). Chỉ vẽ, không nhận chạm,
 * nên đặt chồng lên nội dung mà không cản thao tác.
 */
@Composable
fun SeasonalParticles(season: Season, modifier: Modifier = Modifier, count: Int = 36, colorsOverride: List<Color>? = null, alpha: Float = 1f, scale: Float = 1f) {
    if (season.particle == ParticleKind.NONE || rememberReducedMotion()) return
    val colors = colorsOverride ?: season.particleColors
    val particles = remember(season, count) {
        val r = Random(42)
        List(count) {
            Particle(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 1.4f, 0.035f + r.nextFloat() * 0.06f,
                0.01f + r.nextFloat() * 0.025f, r.nextFloat() * 6.28f, it % colors.size, r.nextFloat() * 360f)
        }
    }
    var frame by remember { mutableLongStateOf(0L) }
    val paused = SeasonFx.paused
    LaunchedEffect(season, paused) {
        if (paused) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            withFrameMillis { now ->
                val dt = ((now - last).coerceIn(0, 64)) / 1000f
                last = now
                particles.forEach { p ->
                    p.y += p.speed * dt
                    p.angle += 40f * dt * (if (p.color % 2 == 0) 1 else -1)
                    if (p.y > 1.05f) { p.y = -0.05f; p.x = Random.nextFloat() }
                }
                frame = now
            }
        }
    }
    Canvas(modifier.graphicsLayer { this.alpha = alpha }) {
        val t = frame / 1000f // đọc frame để vẽ lại mỗi khung hình
        particles.forEach { p ->
            val cx = (p.x + sin(t * 0.8f + p.phase) * p.drift) * size.width
            val cy = p.y * size.height
            val c = colors[p.color % colors.size]
            when (season.particle) {
                ParticleKind.SNOW -> drawSnow(cx, cy, p.size * 3.2f * scale, c)
                ParticleKind.PETAL -> drawPetal(cx, cy, p.size * 5f * scale, p.angle, c)
                ParticleKind.HEART -> drawHeart(cx, cy, p.size * 5f * scale, p.angle / 6f, c)
                ParticleKind.LEAF -> drawPetal(cx, cy, p.size * 6f * scale, p.angle, c)
                ParticleKind.NONE -> Unit
            }
        }
    }
}

private fun DrawScope.drawSnow(x: Float, y: Float, r: Float, c: Color) {
    drawCircle(c.copy(alpha = .35f), r * 1.8f, Offset(x, y))
    drawCircle(c.copy(alpha = .95f), r, Offset(x, y))
}

private fun DrawScope.drawPetal(x: Float, y: Float, s: Float, angle: Float, c: Color) {
    rotate(angle, Offset(x, y)) {
        // 5 cánh hoa mai nhỏ
        for (i in 0 until 5) {
            val a = (i * 72f) * (PI / 180f).toFloat()
            drawOval(c, Offset(x + kotlin.math.cos(a) * s * 0.55f - s * 0.35f, y + sin(a) * s * 0.55f - s * 0.35f), Size(s * 0.7f, s * 0.7f))
        }
        drawCircle(Color(0xFFB5651D), s * 0.18f, Offset(x, y))
    }
}

private fun DrawScope.drawHeart(x: Float, y: Float, s: Float, angle: Float, c: Color) {
    val path = Path().apply {
        moveTo(x, y + s * 0.35f)
        cubicTo(x - s, y - s * 0.3f, x - s * 0.35f, y - s * 0.95f, x, y - s * 0.4f)
        cubicTo(x + s * 0.35f, y - s * 0.95f, x + s, y - s * 0.3f, x, y + s * 0.35f)
        close()
    }
    rotate(angle, Offset(x, y)) { drawPath(path, c) }
}

/**
 * Viền trang trí theo mùa đặt ở mép trên thanh điều hướng dưới:
 * Noel là lớp tuyết đọng gợn sóng, Tết là hàng hoa mai, Valentine là hàng tim nhỏ.
 */
@Composable
fun SeasonEdge(season: Season, modifier: Modifier = Modifier) {
    if (season.particle == ParticleKind.NONE) return
    Canvas(modifier) {
        val w = size.width
        when (season.particle) {
            ParticleKind.SNOW -> {
                // Dải màu mùa (đỏ Noel) làm "mái", tuyết trắng đọng gợn sóng phía trên
                drawRect(Brush.horizontalGradient(season.gradient))
                val path = Path().apply {
                    moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, size.height * 0.35f)
                    var x = w
                    var i = 0
                    while (x > 0f) {
                        val step = 28f + (i % 3) * 10f
                        val depth = size.height * (if (i % 2 == 0) 0.95f else 0.6f)
                        quadraticTo(x - step / 2, depth, x - step, size.height * 0.35f)
                        x -= step; i++
                    }
                    lineTo(0f, 0f); close()
                }
                drawPath(path, Color.White)
                drawPath(path, Color(0xFFD5DFE8), style = Stroke(1.2f))
            }
            ParticleKind.PETAL, ParticleKind.LEAF -> {
                var x = 18f; var i = 0
                while (x < w) { drawPetal(x, size.height * 0.5f, size.height * 0.55f, i * 37f, season.particleColors[i % season.particleColors.size]); x += 54f; i++ }
            }
            ParticleKind.HEART -> {
                var x = 18f; var i = 0
                while (x < w) { drawHeart(x, size.height * 0.55f, size.height * 0.45f, 0f, season.particleColors[i % season.particleColors.size]); x += 48f; i++ }
            }
            ParticleKind.NONE -> Unit
        }
    }
}


/** Nhành quàng góc banner của mùa (vẽ tay), null nếu ngày thường. */
fun Season.garlandRes(): Int? = when (this) {
    Season.CHRISTMAS -> vn.nguyenbao.bakery.R.drawable.noel_garland
    Season.NEW_YEAR -> vn.nguyenbao.bakery.R.drawable.newyear_garland
    Season.TET -> vn.nguyenbao.bakery.R.drawable.tet_garland
    Season.VALENTINE -> vn.nguyenbao.bakery.R.drawable.valentine_garland
    Season.MID_AUTUMN -> vn.nguyenbao.bakery.R.drawable.midautumn_garland
    Season.REGULAR -> null
}

/** Nhành nhỏ vắt qua mép thanh đầu trang của mùa, null nếu ngày thường. */
fun Season.sprigRes(): Int? = when (this) {
    Season.CHRISTMAS -> vn.nguyenbao.bakery.R.drawable.noel_sprig
    Season.NEW_YEAR -> vn.nguyenbao.bakery.R.drawable.newyear_sprig
    Season.TET -> vn.nguyenbao.bakery.R.drawable.tet_sprig
    Season.VALENTINE -> vn.nguyenbao.bakery.R.drawable.valentine_sprig
    Season.MID_AUTUMN -> vn.nguyenbao.bakery.R.drawable.midautumn_sprig
    Season.REGULAR -> null
}
