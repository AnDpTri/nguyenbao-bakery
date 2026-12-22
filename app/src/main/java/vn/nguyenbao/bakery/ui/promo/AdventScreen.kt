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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.nguyenbao.bakery.R
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.domain.model.Voucher
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val WineDeep = Color(0xFF4A1418)
private val Wine = Color(0xFF6E1F23)
private val Gold = Color(0xFFD9B878)
private val Cream = Color(0xFFF6EDE4)
private val Paper = Color(0xFFFBF4EA)

/** Cửa mái vòm (như lồng kính trong logo): bo tròn lớn ở trên, góc nhỏ ở dưới. */
private val DoorShape = RoundedCornerShape(topStart = 50.dp, topEnd = 50.dp, bottomStart = 10.dp, bottomEnd = 10.dp)

/**
 * Lịch Mùa Vọng: một "bức tranh" đỏ rượu vang có 24 ô cửa giấy mái vòm, mỗi ngày mở một cửa.
 * Cửa hôm nay sáng viền vàng có nơ; cửa đã mở để lộ món quà bên trong; cửa đã qua khép mờ.
 */
@Composable
fun AdventScreen(onBack: () -> Unit, onWallet: () -> Unit) {
    val vm = appViewModel { PromoViewModel(it.promos, it.orders, it.auth) }
    val c = Bakery.colors
    val profile by vm.profile.collectAsStateWithLifecycle()
    val today = Promos.adventToday(TimeUtil.today())
    var gift by remember { mutableStateOf<Voucher?>(null) }
    gift?.let { g ->
        AlertDialog(onDismissRequest = { gift = null }, containerColor = c.surface,
            title = { Text("Quà ngày $today/12", style = Bakery.type.h2) },
            text = { Column { VoucherCard(g); Text("Đã thêm vào ví của bạn.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 10.dp)) } },
            confirmButton = { TextLink("Xem ví", { gift = null; onWallet() }) }, dismissButton = { TextLink("Đóng", { gift = null }) })
    }
    Box(Modifier.fillMaxSize().background(WineDeep)) {
        SnowWallpaper(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconCircleButton(Ico.Back, "Quay lại", onBack, background = Color.White.copy(alpha = .12f), tint = Cream, border = false)
            }
            // Tiêu đề kiểu thiệp: dòng nhỏ giãn chữ, tên lịch serif lớn, gạch vàng
            Text("NGUYÊN BẢO · GIÁNG SINH ${TimeUtil.today().year}", style = Bakery.type.muted.copy(fontSize = 11.sp, letterSpacing = 3.sp),
                color = Gold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text("Lịch Mùa Vọng", style = Bakery.type.display.copy(fontSize = 32.sp, lineHeight = 38.sp), color = Cream,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp).size(40.dp, 2.dp).background(Gold))
            Text(if (today > 0 && today !in profile.adventOpened) "Hôm nay có một cánh cửa đang chờ bạn mở." else "Mỗi ngày từ 1 đến 24/12, mở một cánh cửa nhận quà.",
                style = Bakery.type.body.copy(fontSize = 14.sp), color = Cream.copy(alpha = .85f), textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = 30.dp, end = 30.dp, top = 12.dp, bottom = 20.dp))

            // Khung tranh viền vàng chứa 24 cửa
            Box(Modifier.padding(horizontal = 16.dp).border(1.dp, Gold.copy(alpha = .55f), RoundedCornerShape(22.dp)).padding(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (row in 0 until 6) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (col in 0 until 4) {
                            val day = row * 4 + col + 1
                            Door(day, day in profile.adventOpened, day == today, today > 0 && day < today, Modifier.weight(1f)) {
                                vm.openToday { gift = it }
                            }
                        }
                    }
                }
            }
            Text("Quà mở trong ngày vào ví và dùng được đến hết năm.", style = Bakery.type.muted.copy(fontSize = 12.sp),
                color = Cream.copy(alpha = .6f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 24.dp))
        }
        // Nhành Noel vẽ tay quàng hai góc trên
        Image(painterResource(R.drawable.noel_garland), null, Modifier.align(Alignment.TopEnd).statusBarsPadding().offset(x = 30.dp, y = (-6).dp)
            .size(170.dp, 85.dp).graphicsLayer { scaleX = -1f; scaleY = -1f })
    }
}

@Composable
private fun Door(day: Int, opened: Boolean, isToday: Boolean, past: Boolean, modifier: Modifier, onOpen: () -> Unit) {
    val g = Promos.adventGift(day, TimeUtil.today().year)
    val closedFuture = !opened && !isToday && !past
    Box(modifier.aspectRatio(.78f)) {
        Box(Modifier.fillMaxSize()
            .then(if (isToday && !opened) Modifier.shadow(10.dp, DoorShape, ambientColor = Gold, spotColor = Gold) else Modifier)
            .clip(DoorShape)
            .background(when { opened -> Wine; past -> Paper.copy(alpha = .16f); else -> Paper })
            .border(if (isToday && !opened) 2.dp else 1.dp, if (opened || isToday) Gold else Gold.copy(alpha = .45f), DoorShape)
            .clickable(enabled = isToday && !opened, onClick = onOpen),
            contentAlignment = Alignment.Center) {
            // viền vàng trong như khung cửa
            if (!past || opened) Box(Modifier.fillMaxSize().padding(4.dp).border(.6.dp, Gold.copy(alpha = .5f), DoorShape))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$day", style = Bakery.type.display.copy(fontSize = 24.sp, lineHeight = 26.sp),
                    color = when { opened -> Gold; past -> Cream.copy(alpha = .45f); else -> Wine })
                Text(when { opened -> g.badge(); isToday -> "Mở cửa"; past -> "đã khép"; else -> "" },
                    style = Bakery.type.muted.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .5.sp),
                    color = when { opened -> Cream; isToday -> Wine; else -> Cream.copy(alpha = .45f) })
            }
            // núm cửa nhỏ
            if (closedFuture || (isToday && !opened)) Box(Modifier.align(Alignment.CenterEnd).padding(end = 7.dp).size(4.dp).clip(CircleShape).background(Gold))
        }
        // nơ trên cửa hôm nay, nhành nhỏ trên cửa 24
        if (isToday && !opened) Image(painterResource(R.drawable.deco_title_noel), null, Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).size(56.dp, 19.dp))
        if (day == 24 && !opened) Image(painterResource(R.drawable.noel_sprig), null, Modifier.align(Alignment.TopCenter).offset(y = (-4).dp).size(60.dp, 20.dp))
    }
}

/** Hoa văn tuyết chìm trên nền đỏ. */
@Composable
private fun SnowWallpaper(modifier: Modifier) {
    Canvas(modifier) {
        val step = 46.dp.toPx(); val r = 5.dp.toPx(); val col = Gold.copy(alpha = .07f)
        var y = step / 2; var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) step / 2 else step
            while (x < size.width) {
                for (k in 0 until 3) {
                    val a = k * PI.toFloat() / 3
                    drawLine(col, Offset(x - r * cos(a), y - r * sin(a)), Offset(x + r * cos(a), y + r * sin(a)), strokeWidth = 1.dp.toPx())
                }
                x += step
            }
            y += step * .86f; row++
        }
    }
}
