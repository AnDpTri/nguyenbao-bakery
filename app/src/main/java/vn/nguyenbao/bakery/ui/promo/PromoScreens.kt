package vn.nguyenbao.bakery.ui.promo

import vn.nguyenbao.bakery.ui.components.Ico

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
    val vm = appViewModel { PromoViewModel(it.promos, it.orders, it.auth, it.campaigns) }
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
                item { PromoSection("Voucher đang chờ bạn") }
                claimable.forEachIndexed { i, v -> item(key = "c" + v.id) { Box(Modifier.appearIn(i)) { VoucherCard(v) { VoucherAction("Nhận", v.style().actionColor()) { vm.claim(v) } } } } }
            }

            item { PromoSection("Ví của bạn", "${wallet.size} voucher") }
            if (wallet.isEmpty()) item { Text("Ví đang trống. Nhận voucher ở trên hoặc mở quà trong Lịch Mùa Vọng.", style = Bakery.type.body, color = c.muted) }
            wallet.forEachIndexed { i, v -> item(key = "w" + v.id) { Box(Modifier.appearIn(i)) { VoucherCard(v) } } }

            // Nhập mã voucher tiệm phát (tờ rơi, fanpage, tin nhắn)
            item { PromoSection("Nhập mã voucher") }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BakeryTextField(vm.codeDraft, { vm.codeDraft = it.uppercase().take(16) }, Modifier.weight(1f), placeholder = "Ví dụ: NOEL2026")
                    SoftButton("Nhận", vm::redeemCode, icon = Ico.Tag)
                }
            }
            item { PromoSection("Thẻ tích dấu") }
            item { LoyaltyStampCard(done) }

            item { PromoSection("Quà sinh nhật") }
            item {
                BirthdayCard(profile.birthday, vm.birthdayDraft, { vm.birthdayDraft = it.filter { ch -> ch.isDigit() || ch == '/' }.take(5) }, vm::saveBirthday)
            }

            item { PromoSection("Giới thiệu bạn bè") }
            item {
                ReferralCard(vm.myCode, credits.size, profile.referredBy.isBlank() && !vm.hasOrders, vm.referralDraft,
                    { vm.referralDraft = it.uppercase().take(8) }, vm::applyReferral) {
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, "Mình hay đặt bánh ở Nguyên Bảo Bakery. Nhập mã ${vm.myCode} khi đăng ký để nhận 20.000đ nhé."), "Chia sẻ mã"))
                }
            }
        }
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

