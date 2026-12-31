package vn.nguyenbao.bakery.ui.account

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.domain.repository.PromoRepository
import vn.nguyenbao.bakery.ui.admin.shareText
import vn.nguyenbao.bakery.ui.auth.SocialSignIn
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.Logo
import vn.nguyenbao.bakery.ui.components.MenuRow
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

/** Những con số trên đầu trang Tài khoản, lấy từ đơn và ví thật của khách */
class AccountGlanceViewModel(auth: AuthRepository, orders: OrderRepository, promos: PromoRepository) : ViewModel() {
    data class Glance(val vouchers: Int = 0, val orders: Int = 0)
    @OptIn(ExperimentalCoroutinesApi::class)
    val glance = combine(auth.currentUser.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else orders.ordersOf(u.uid) }, promos.profile, promos.credits) { os, p, cr ->
        Glance(Promos.wallet(p, os.count { it.status == OrderStatus.DONE }, cr, TimeUtil.today()).size, os.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Glance())
}

private enum class Panel { SAVE, INFO, ADDRESS, DATA }

/** Tài khoản của khách. Người của tiệm vẫn dùng [AccountScreen] như trước. */
@Composable
internal fun CustomerAccount(vm: AccountViewModel, onMessage: (String) -> Unit, onPromos: () -> Unit, onPolicy: () -> Unit, onOrders: () -> Unit, contentPadding: PaddingValues) {
    val g by appViewModel { AccountGlanceViewModel(it.auth, it.orders, it.promos) }.glance.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val c = Bakery.colors
    val ctx = LocalContext.current
    val guest = profile?.isGuest == true
    var panel by rememberSaveable { mutableStateOf<Panel?>(null) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.background)) {
      TopNav("Tài khoản", modifier = Modifier.padding(top = contentPadding.calculateTopPadding()))
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 18.dp, bottom = contentPadding.calculateBottomPadding() + 18.dp)) {
        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Logo(54.dp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(vm.name.ifBlank { "Chào bạn" }, style = Bakery.type.h1, modifier = Modifier.semantics { heading() })
                Text(listOf(profile?.phone.orEmpty(), vm.email).filter { it.isNotBlank() }.joinToString(", ").ifBlank { vm.roleLabel }, style = Bakery.type.body, color = c.muted)
            }
        }
        Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp).fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Figure(g.vouchers, "voucher", Modifier.weight(1f), onPromos); Rule(); Figure(g.orders, "đơn đã đặt", Modifier.weight(1f), onOrders); Rule()
            Figure(profile?.addresses.orEmpty().size, "địa chỉ", Modifier.weight(1f)) { panel = Panel.ADDRESS }
        }

        Column(Modifier.padding(horizontal = 18.dp)) {
            // Một dòng nhắc là đủ, biểu mẫu mở ở tấm trượt
            if (guest) Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(c.accentSoft).padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("Bạn đang dùng chế độ khách", style = Bakery.type.title)
                    Text("Lưu tài khoản để đổi máy vẫn xem lại được đơn.", style = Bakery.type.muted, color = c.muted)
                }
                PrimaryButton("Lưu", { panel = Panel.SAVE }, small = true)
            }
            else {
                MenuRow(Ico.User, "Thông tin của tôi", if (vm.hasPassword && !vm.emailVerified) "Email chưa xác minh" else "Tên, số điện thoại" + if (vm.hasPassword) ", mật khẩu" else "") { panel = Panel.INFO }; Divider()
            }
            MenuRow(Ico.Tag, "Ưu đãi của bạn", if (Promos.adventToday(TimeUtil.today()) > 0) "Voucher, Lịch Mùa Vọng, thẻ tích dấu" else "Voucher, thẻ tích dấu, quà sinh nhật", onClick = onPromos); Divider()
            MenuRow(Ico.Truck, "Sổ địa chỉ", profile?.addresses?.firstOrNull()?.address.orEmpty()) { panel = Panel.ADDRESS }; Divider()
            MenuRow(Ico.Calendar, "Nhắc dịp và dữ liệu của tôi", value = if (profile?.remindOk == true) "Đang nhắc" else "") { panel = Panel.DATA }; Divider()
            MenuRow(Ico.Phone, "Gọi tiệm", value = Shop.settings.phone) { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Shop.settings.phone}"))) }; Divider()
            MenuRow(Ico.Store, "Về tiệm và các quy định", "Địa chỉ, đặt cọc, hủy và hoàn tiền", onClick = onPolicy)
            OutlineButton(if (guest) "Thoát chế độ khách" else "Đăng xuất", { if (guest) leaving = true else vm.signOut() }, Modifier.fillMaxWidth().padding(top = 14.dp))
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                Text("Bản ${vn.nguyenbao.bakery.BuildConfig.VERSION_NAME}", style = Bakery.type.muted, color = c.muted)
                // Yêu cầu của Google Play: khách tự xoá được tài khoản
                if (!guest && profile?.isDemo != true) TextLink("Xoá tài khoản", { deleting = true })
            }
        }
      }
    }

    when (panel) {
        Panel.SAVE -> Sheet("Lưu tài khoản", { panel = null }) {
            Text("Đơn đã đặt vẫn giữ nguyên.", style = Bakery.type.body, color = c.muted)
            BakeryTextField(vm.name, { vm.name = it }, label = "Họ và tên", maxLength = 50)
            BakeryTextField(vm.phone, { vm.phone = it }, label = "Số điện thoại", keyboardType = KeyboardType.Phone, maxLength = 15)
            BakeryTextField(vm.upEmail, { vm.upEmail = it }, label = "Email", keyboardType = KeyboardType.Email)
            BakeryTextField(vm.upPassword, { vm.upPassword = it }, label = "Mật khẩu (từ 6 ký tự)", password = true)
            PrimaryButton("Lưu tài khoản", { vm.upgrade { onMessage(it); if (it.startsWith("Đã lưu")) panel = null } }, Modifier.fillMaxWidth(), loading = vm.upgrading)
            SocialSignIn(onGoogle = { vm.linkGoogle(it, onMessage) }, onFacebook = { vm.linkFacebook(it, onMessage) }, onGuest = null, onError = onMessage)
        }
        Panel.INFO -> Sheet("Thông tin của tôi", { panel = null }) {
            BakeryTextField(vm.name, { vm.name = it }, label = "Họ và tên", maxLength = 50)
            BakeryTextField(vm.phone, { vm.phone = it }, label = "Số điện thoại", keyboardType = KeyboardType.Phone, maxLength = 15)
            PrimaryButton("Lưu thông tin", { vm.save { onMessage(it); if (it.startsWith("Đã lưu")) panel = null } }, Modifier.fillMaxWidth(), loading = vm.saving)
            if (vm.hasPassword) OutlineButton("Đổi mật khẩu", { panel = null; vm.passwordOpen = true }, Modifier.fillMaxWidth())
            if (vm.hasPassword && !vm.emailVerified) { Text("Email chưa xác minh. Xác minh để lấy lại được tài khoản khi quên mật khẩu.", style = Bakery.type.body, color = c.muted); TextLink("Gửi thư xác minh", { vm.verifyEmail(onMessage) }) }
        }
        Panel.ADDRESS -> Sheet("Sổ địa chỉ", { panel = null }) { AddressBook(profile?.addresses.orEmpty(), vm.name, vm.phone, bare = true) { vm.saveAddresses(it, onMessage) } }
        Panel.DATA -> Sheet("Nhắc dịp và dữ liệu", { panel = null }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Nhắc tôi khi gần tới dịp", style = Bakery.type.title)
                    Text(if (guest) "Lưu tài khoản rồi mới bật được." else "Tiệm nhắn khi gần tới dịp bạn đã đặt bánh năm trước.", style = Bakery.type.body, color = c.muted)
                }
                Switch(profile?.remindOk == true, { vm.setRemind(it, onMessage) }, enabled = !guest, colors = SwitchDefaults.colors(checkedThumbColor = c.onPrimary, checkedTrackColor = c.primary, uncheckedTrackColor = c.soft, uncheckedBorderColor = c.border))
            }
            OutlineButton("Lấy bản sao dữ liệu của tôi", { vm.exportData { shareText(ctx, "du-lieu-cua-toi.txt", "Dữ liệu của tôi", it, "text/plain") } }, Modifier.fillMaxWidth())
            TextLink("Quyền riêng tư (bản web)", { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) })
        }
        null -> Unit
    }
    PasswordDialog(vm, onMessage)
    if (leaving) Confirm("Thoát chế độ khách?", "Bạn sẽ không xem lại được đơn đã đặt trên máy này. Lưu tài khoản trước thì đơn vẫn còn.", "Vẫn thoát", { leaving = false; vm.signOut() }, "Ở lại") { leaving = false }
    if (deleting) Confirm("Xoá tài khoản?", "Hồ sơ, sổ địa chỉ, ví ưu đãi và lịch sử tư vấn sẽ bị xoá, không khôi phục được. Đơn đã đặt vẫn lưu ở tiệm cho sổ sách.", "Xoá vĩnh viễn", { deleting = false; vm.deleteAccount(onMessage) }, "Giữ tài khoản") { deleting = false }
}

@Composable
private fun Figure(n: Int, label: String, modifier: Modifier, onClick: () -> Unit) = Column(modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("$n", style = Bakery.type.h1); Text(label, style = Bakery.type.muted, color = Bakery.colors.muted)
}

@Composable
private fun Rule() = Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 6.dp).background(Bakery.colors.border))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Bakery.colors.background, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = Bakery.type.h1, modifier = Modifier.semantics { heading() }); content()
        }
    }

@Composable
private fun Confirm(title: String, text: String, yes: String, onYes: () -> Unit, no: String, onNo: () -> Unit) = AlertDialog(onDismissRequest = onNo, containerColor = Bakery.colors.surface,
    title = { Text(title, style = Bakery.type.h2) }, text = { Text(text, style = Bakery.type.body, color = Bakery.colors.text) },
    confirmButton = { androidx.compose.material3.TextButton(onYes) { Text(yes, color = Bakery.colors.bad, style = Bakery.type.label) } },
    dismissButton = { androidx.compose.material3.TextButton(onNo) { Text(no, color = Bakery.colors.text, style = Bakery.type.label) } })
