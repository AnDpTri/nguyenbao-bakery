package vn.nguyenbao.bakery.ui.promo

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.R
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.domain.model.Voucher
import vn.nguyenbao.bakery.domain.model.VoucherKind
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.domain.repository.PromoRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Nhãn ngắn trên cuống vé: −10%, −15k, Freeship. */
fun Voucher.badge(): String = when (kind) {
    VoucherKind.PERCENT -> "−$value%"
    VoucherKind.AMOUNT -> "−${value / 1000}k"
    VoucherKind.FREESHIP -> "Freeship"
}

// ---------------------------------------------------------------- Ví ưu đãi

@Composable
fun PromoScreen(onBack: () -> Unit, onAdvent: () -> Unit) {
    val vm = appViewModel { PromoViewModel(it.promos, it.orders, it.auth) }
    val c = Bakery.colors
    val profile by vm.profile.collectAsStateWithLifecycle()
    val wallet by vm.wallet.collectAsStateWithLifecycle()
    val claimable by vm.claimable.collectAsStateWithLifecycle()
    val done by vm.doneOrders.collectAsStateWithLifecycle()
    val credits by vm.credits.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    vm.message?.let { m ->
        AlertDialog(onDismissRequest = { vm.message = null }, containerColor = c.surface,
            text = { Text(m, style = Bakery.type.body) }, confirmButton = { TextLink("Đóng", { vm.message = null }) })
    }
    Column(Modifier.fillMaxSize().background(c.background)) {
        TopNav("Ưu đãi của bạn", onBack, Modifier.statusBarsPadding())
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Lịch Mùa Vọng: mở quà mỗi ngày 1–24/12
            val today = Promos.adventToday(TimeUtil.today())
            if (today > 0) item { AdventTeaser(today, today in profile.adventOpened, onAdvent) }

            if (claimable.isNotEmpty()) {
                item { Section("Voucher đang chờ bạn") }
                claimable.forEachIndexed { i, v -> item(key = "c" + v.id) { Box(Modifier.appearIn(i)) { Ticket(v) { SoftButton("Nhận", { vm.claim(v) }) } } } }
            }

            item { Section("Ví của bạn", "${wallet.size} voucher") }
            if (wallet.isEmpty()) item { Text("Ví đang trống. Nhận voucher ở trên hoặc mở quà trong Lịch Mùa Vọng.", style = Bakery.type.body, color = c.muted) }
            wallet.forEachIndexed { i, v -> item(key = "w" + v.id) { Box(Modifier.appearIn(i)) { Ticket(v, trailing = null) } } }

            item { Section("Thẻ tích dấu") }
            item { StampCard(done) }

            item { Section("Quà sinh nhật") }
            item {
                BakeryCard {
                    if (profile.birthday.isBlank()) {
                        Text("Lưu ngày sinh, tháng sinh nhật bạn nhận voucher giảm 15% (tối đa 60.000đ).", style = Bakery.type.body, color = c.text)
                        BakeryTextField(vm.birthdayDraft, { vm.birthdayDraft = it.filter { ch -> ch.isDigit() || ch == '/' }.take(5) },
                            Modifier.padding(top = 10.dp), placeholder = "Ngày/tháng, ví dụ 05/12")
                        PrimaryButton("Lưu ngày sinh", vm::saveBirthday, Modifier.padding(top = 8.dp), small = true)
                    } else {
                        Text("Sinh nhật ${profile.birthday}", style = Bakery.type.title)
                        Text("Trong tháng sinh nhật, voucher quà sinh nhật tự vào ví của bạn.", style = Bakery.type.muted, color = c.muted,
                            modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }

            item { Section("Giới thiệu bạn bè") }
            item {
                BakeryCard {
                    Text("Bạn bè nhập mã của bạn khi đăng ký sẽ nhận 20.000đ. Khi họ đặt đơn đầu, bạn cũng nhận 20.000đ.",
                        style = Bakery.type.body, color = c.text)
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(vm.myCode, style = Bakery.type.h1.copy(letterSpacing = 2.sp), color = c.accentInk,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).border(1.dp, c.accent, RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp))
                        Spacer(Modifier.width(10.dp))
                        SoftButton("Chia sẻ", {
                            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "Mình hay đặt bánh ở Nguyên Bảo Bakery. Nhập mã ${vm.myCode} khi đăng ký để nhận 20.000đ nhé."), "Chia sẻ mã"))
                        })
                    }
                    if (credits.isNotEmpty()) Text("${credits.size} bạn đã đặt đơn đầu nhờ mã của bạn", style = Bakery.type.muted, color = c.ok,
                        modifier = Modifier.padding(top = 8.dp))
                    if (profile.referredBy.isBlank() && !vm.hasOrders) {
                        BakeryTextField(vm.referralDraft, { vm.referralDraft = it.uppercase().take(8) }, Modifier.padding(top = 12.dp),
                            label = "Bạn có mã giới thiệu?", placeholder = "Ví dụ: NBA1B2C3")
                        SoftButton("Áp dụng mã", vm::applyReferral, Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, hint: String? = null) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 6.dp)) {
        Text(title, style = Bakery.type.h2)
        if (hint != null) Text("  $hint", style = Bakery.type.muted, color = Bakery.colors.muted, modifier = Modifier.padding(bottom = 2.dp))
    }
}

/** Voucher dạng vé: cuống màu bên trái ghi mức giảm, đường răng cưa, phần thông tin bên phải. */
@Composable
fun Ticket(v: Voucher, trailing: (@Composable () -> Unit)? = null) {
    val c = Bakery.colors
    val stub = when (v.source) { "advent" -> Color(0xFF6E1F23); "birthday", "referral", "welcome" -> c.accentInk; "stamp" -> c.ok; else -> c.primary }
    Row(Modifier.fillMaxWidth().height(86.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).border(1.dp, c.border, RoundedCornerShape(14.dp))) {
        Box(Modifier.width(92.dp).fillMaxHeight().background(stub), contentAlignment = Alignment.Center) {
            Text(v.badge(), style = Bakery.type.h2.copy(fontSize = if (v.kind == VoucherKind.FREESHIP) 15.sp else 20.sp), color = Color.White)
        }
        // đường răng cưa giữa cuống và thân vé
        Canvas(Modifier.width(2.dp).fillMaxHeight()) {
            drawLine(c.border, Offset(size.width / 2, 6f), Offset(size.width / 2, size.height - 6f), strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp).align(Alignment.CenterVertically)) {
            Text(v.title, style = Bakery.type.title, maxLines = 1)
            Text(v.detail, style = Bakery.type.muted, color = c.muted, maxLines = 2)
            if (v.expiresAt > 0) Text("HSD " + SimpleDateFormat("dd/MM", Locale.US).format(Date(v.expiresAt)),
                style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.accentInk)
        }
        if (trailing != null) Box(Modifier.align(Alignment.CenterVertically).padding(end = 10.dp)) { trailing() }
    }
}

/** Thẻ tích dấu: mỗi đơn hoàn thành đóng một dấu bánh, đủ 6 dấu tặng một bánh miếng. */
@Composable
private fun StampCard(doneOrders: Int) {
    val c = Bakery.colors
    val n = doneOrders % Promos.STAMPS_PER_REWARD
    BakeryCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(Promos.STAMPS_PER_REWARD) { i ->
                val on = i < n
                Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(if (on) c.accentSoft else c.background)
                    .border(1.5.dp, if (on) c.accent else c.border, CircleShape), contentAlignment = Alignment.Center) {
                    if (on) Image(painterResource(R.drawable.step_candle), null, Modifier.size(22.dp))
                    else Text("${i + 1}", style = Bakery.type.muted, color = c.muted)
                }
            }
        }
        Text(if (n == 0 && doneOrders > 0) "Bạn vừa đủ 6 dấu, phần thưởng đã vào ví." else "Còn ${Promos.STAMPS_PER_REWARD - n} đơn nữa, tiệm tặng bạn một bánh miếng.",
            style = Bakery.type.muted, color = c.text, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun AdventTeaser(day: Int, opened: Boolean, onOpen: () -> Unit) {
    val c = Bakery.colors
    Box(Modifier.padding(bottom = 18.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF5E1A1E)).clickable(onClick = onOpen).padding(18.dp)) {
            Text("Lịch Mùa Vọng", style = Bakery.type.h1, color = Color.White)
            Text(if (opened) "Hôm nay bạn đã mở quà, mai quay lại nhé." else "Hôm nay, ngày $day/12, có một món quà đang chờ bạn mở.",
                style = Bakery.type.body, color = Color.White.copy(alpha = .9f), modifier = Modifier.padding(top = 4.dp, end = 70.dp))
            Spacer(Modifier.height(12.dp))
            Text(if (opened) "Xem lịch  ›" else "Mở quà hôm nay  ›", style = Bakery.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFE6C998)).padding(horizontal = 16.dp, vertical = 9.dp))
        }
        Image(painterResource(R.drawable.noel_garland), null, Modifier.align(Alignment.BottomEnd).offset(x = 22.dp, y = 26.dp).size(170.dp, 85.dp)
            .graphicsLayer { scaleX = -1f }) // lật ngang để nhành quàng góc phải
    }
}

// ---------------------------------------------------------------- Lịch Mùa Vọng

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
            text = { Column { Ticket(g); Text("Đã thêm vào ví của bạn.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 10.dp)) } },
            confirmButton = { TextLink("Xem ví", { gift = null; onWallet() }) }, dismissButton = { TextLink("Đóng", { gift = null }) })
    }
    Column(Modifier.fillMaxSize().background(c.background)) {
        TopNav("Lịch Mùa Vọng", onBack, Modifier.statusBarsPadding())
        Column(Modifier.padding(18.dp)) {
            Text("Từ 1 đến 24/12, mỗi ngày tiệm để một món quà nhỏ. Mở trong ngày, quà vào ví và dùng được đến hết năm.",
                style = Bakery.type.body, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            for (row in 0 until 6) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 0 until 4) {
                        val day = row * 4 + col + 1
                        AdventCell(day, day in profile.adventOpened, day == today, today > 0 && day < today, Modifier.weight(1f)) {
                            vm.openToday { gift = it }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdventCell(day: Int, opened: Boolean, isToday: Boolean, past: Boolean, modifier: Modifier, onOpen: () -> Unit) {
    val c = Bakery.colors
    val red = Color(0xFF5E1A1E)
    val gold = Color(0xFFE6C998)
    val gift = Promos.adventGift(day, TimeUtil.today().year)
    val bg = when { opened -> c.surface; isToday -> red; past -> c.background; else -> red.copy(alpha = .85f) }
    Box(modifier.aspectRatio(.82f).clip(RoundedCornerShape(12.dp)).background(bg)
        .border(if (isToday && !opened) 2.dp else 1.dp, if (isToday) gold else c.border, RoundedCornerShape(12.dp))
        .clickable(enabled = isToday && !opened, onClick = onOpen), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$day", style = Bakery.type.h1.copy(fontSize = 22.sp), color = when { opened -> c.accentInk; past -> c.muted; else -> Color.White })
            Text(when { opened -> gift.badge(); isToday -> "Mở"; past -> "Đã qua"; else -> "" },
                style = Bakery.type.muted.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = when { opened -> c.ok; isToday -> gold; else -> c.muted })
        }
        if (day == 24 && !opened) Image(painterResource(R.drawable.noel_sprig), null, Modifier.align(Alignment.TopCenter).size(48.dp, 16.dp))
    }
}
