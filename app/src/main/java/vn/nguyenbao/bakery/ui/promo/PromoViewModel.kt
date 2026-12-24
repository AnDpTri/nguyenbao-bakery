package vn.nguyenbao.bakery.ui.promo

import vn.nguyenbao.bakery.domain.repository.CampaignRepository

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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

class PromoViewModel(private val promos: PromoRepository, orders: OrderRepository, private val auth: AuthRepository,
                     private val campaigns: CampaignRepository? = null) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    private val myOrders = auth.currentUser.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else orders.ordersOf(u.uid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val profile = promos.profile
    val credits = promos.credits
    val doneOrders = combine(myOrders, promos.profile) { os, _ -> os.count { it.status == OrderStatus.DONE } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val wallet = combine(promos.profile, promos.credits, myOrders) { p, cr, os ->
        Promos.wallet(p, os.count { it.status == OrderStatus.DONE }, cr, TimeUtil.today()).filter { it.usable(TimeUtil.now()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val claimable = combine(promos.profile, myOrders) { p, os ->
        Promos.claimable(TimeUtil.today(), os.isNotEmpty()).filter { c -> p.vouchers.none { it.id == c.id } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val hasOrders get() = myOrders.value.isNotEmpty()
    val myCode get() = auth.currentUser.value?.uid?.let(Promos::referralCode).orEmpty()

    var message by mutableStateOf<String?>(null)
    var birthdayDraft by mutableStateOf("")
    var referralDraft by mutableStateOf("")

    private fun run(ok: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch { block().onSuccess { message = ok }.onFailure { message = it.message } }
    }
    fun claim(v: Voucher) = run("Đã thêm \"${v.title}\" vào ví") { promos.claim(v) }
    fun saveBirthday() {
        val d = birthdayDraft.trim()
        val ok = Regex("^(0?[1-9]|[12][0-9]|3[01])/(0?[1-9]|1[0-2])$").matches(d)
        if (!ok) { message = "Nhập ngày sinh dạng ngày/tháng, ví dụ 05/12"; return }
        run("Đã lưu ngày sinh. Bạn sẽ nhận quà vào tháng sinh nhật.") { promos.setBirthday(d) }
    }
    /** Mã voucher tiệm phát (tờ rơi, fanpage): nhập mã để nhận voucher vào ví */
    var codeDraft by mutableStateOf("")
    fun redeemCode() {
        val code = codeDraft.trim()
        if (code.length < 4) { message = "Nhập mã voucher tiệm gửi bạn"; return }
        viewModelScope.launch {
            val repo = campaigns ?: return@launch
            repo.redeem(code, TimeUtil.now()).onSuccess { v ->
                if (profile.value.vouchers.any { it.id == v.id }) message = "Bạn đã nhận mã này rồi"
                else promos.claim(v).onSuccess { message = "Đã thêm \"${v.title}\" vào ví"; codeDraft = "" }.onFailure { message = it.message }
            }.onFailure { message = it.message }
        }
    }
    fun applyReferral() = run("Đã nhận quà chào bạn mới 20.000đ") { promos.applyReferral(referralDraft, myCode) }
    fun openToday(onGift: (Voucher) -> Unit) {
        val day = Promos.adventToday(TimeUtil.today())
        if (day == 0 || day in profile.value.adventOpened) return
        val gift = Promos.adventGift(day, TimeUtil.today().year)
        viewModelScope.launch { promos.openAdvent(day, gift).onSuccess { onGift(gift) }.onFailure { message = it.message } }
    }
}
