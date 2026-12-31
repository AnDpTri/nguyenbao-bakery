package vn.nguyenbao.bakery.ui.account

import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Switch
import vn.nguyenbao.bakery.ui.admin.shareText
import vn.nguyenbao.bakery.ui.policy.ShopIdentityCard
import vn.nguyenbao.bakery.ui.policy.PolicyLinks
import androidx.compose.runtime.remember

import androidx.compose.material3.TextButton

import androidx.compose.material3.AlertDialog

import vn.nguyenbao.bakery.ui.components.TextLink

import vn.nguyenbao.bakery.domain.model.Shop

import android.net.Uri

import android.content.Intent

import vn.nguyenbao.bakery.ui.auth.SocialSignIn

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.local.CartRepository
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.Logo
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery

@Composable
fun AccountScreen(onBack: (() -> Unit)?, onMessage: (String) -> Unit, onPromos: () -> Unit = {}, onPolicy: (String) -> Unit, contentPadding: PaddingValues? = null, onOrders: () -> Unit = {}, onPolicies: () -> Unit = {}) {
    val vm = appViewModel { AccountViewModel(it.auth, it.cart, it.orders) }
    val who by vm.profile.collectAsStateWithLifecycle()
    if (who?.isStaff != true && contentPadding != null) { CustomerAccount(vm, onMessage, onPromos, onPolicies, onOrders, contentPadding); return }
    val c = Bakery.colors
    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        // Mở như một tab ở thanh dưới: lấy khoảng chừa từ Scaffold; mở riêng (quản trị cũ): tự chừa thanh hệ thống
        TopNav("Tài khoản", onBack, if (contentPadding != null) Modifier.padding(top = contentPadding.calculateTopPadding()) else Modifier.statusBarsPadding())
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
            .then(if (contentPadding != null) Modifier.padding(bottom = contentPadding.calculateBottomPadding() + 16.dp) else Modifier.navigationBarsPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Logo(64.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(vm.name.ifBlank { "Chưa có tên" }, style = Bakery.type.h2)
                    Text(listOf(vm.roleLabel, vm.email).filter { it.isNotBlank() }.joinToString(" · "), style = Bakery.type.muted, color = c.muted)
                }
            }
            val profile by vm.profile.collectAsStateWithLifecycle()
            // Lối vào ví ưu đãi: voucher, Lịch Mùa Vọng, thẻ tích dấu, quà sinh nhật, mã giới thiệu
            if (profile?.isStaff != true) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.accentSoft)
                .clickable(onClick = onPromos).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                BIcon(Ico.Tag, size = 20.dp, tint = c.accentInk)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text("Ưu đãi của bạn", style = Bakery.type.title)
                    Text(if (vn.nguyenbao.bakery.domain.model.Promos.adventToday(vn.nguyenbao.bakery.util.TimeUtil.today()) > 0) "Voucher, Lịch Mùa Vọng, thẻ tích dấu, quà sinh nhật" else "Voucher, thẻ tích dấu, quà sinh nhật", style = Bakery.type.muted, color = c.muted)
                }
                Text("›", style = Bakery.type.h2, color = c.accentInk)
            }
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var confirmDelete by remember { mutableStateOf(false) }
            // Chế độ khách: mời lưu thành tài khoản (email hoặc Google/Facebook) để không mất đơn khi đổi máy
            if (profile?.isGuest == true) BakeryCard(background = c.accentSoft, bordered = false) {
                Text("Bạn đang dùng chế độ khách", style = Bakery.type.title, color = c.accentInk)
                Text("Đơn đã đặt vẫn được giữ. Lưu thành tài khoản để xem lại đơn khi đổi máy hoặc cài lại app.",
                    style = Bakery.type.muted, color = c.text, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                BakeryTextField(vm.name, { vm.name = it }, label = "Họ và tên", maxLength = 50)
                BakeryTextField(vm.phone, { vm.phone = it }, label = "Số điện thoại", keyboardType = KeyboardType.Phone, maxLength = 15)
                BakeryTextField(vm.upEmail, { vm.upEmail = it }, label = "Email", keyboardType = KeyboardType.Email)
                BakeryTextField(vm.upPassword, { vm.upPassword = it }, label = "Mật khẩu", password = true)
                PrimaryButton("Lưu tài khoản", { vm.upgrade(onMessage) }, Modifier.fillMaxWidth().padding(top = 6.dp), loading = vm.upgrading)
                SocialSignIn(onGoogle = { vm.linkGoogle(it, onMessage) }, onFacebook = { vm.linkFacebook(it, onMessage) },
                    onGuest = null, onError = onMessage)
            } else {
                BakeryTextField(vm.name, { vm.name = it }, label = "Họ và tên", maxLength = 50)
                BakeryTextField(vm.phone, { vm.phone = it }, label = "Số điện thoại", keyboardType = KeyboardType.Phone, maxLength = 15)
                PrimaryButton("Lưu thông tin", { vm.save(onMessage) }, Modifier.fillMaxWidth(), loading = vm.saving)
                if (vm.hasPassword) OutlineButton("Đổi mật khẩu", { vm.passwordOpen = true }, Modifier.fillMaxWidth())
            }
            // Sổ địa chỉ: nhiều địa chỉ, chọn mặc định; giỏ hàng tự điền địa chỉ mặc định
            if (profile?.isStaff != true) AddressBook(profile?.addresses.orEmpty(), vm.name, vm.phone) { vm.saveAddresses(it, onMessage) }
            if (vm.hasPassword && !vm.emailVerified) BakeryCard {
                Text("Email chưa xác minh", style = Bakery.type.title)
                Text("Xác minh để lấy lại được tài khoản khi quên mật khẩu.", style = Bakery.type.muted, color = c.muted)
                TextLink("Gửi thư xác minh", { vm.verifyEmail(onMessage) }, Modifier.padding(top = 4.dp))
            }
            if (profile?.isStaff != true) BakeryCard {
                Text("Dữ liệu của tôi", style = Bakery.type.title)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Cho tiệm nhắn nhắc khi gần tới dịp đã đặt bánh năm trước", style = Bakery.type.body, modifier = Modifier.weight(1f).padding(end = 10.dp))
                    Switch(profile?.remindOk == true, { vm.setRemind(it, onMessage) }, enabled = profile?.isGuest != true, colors = SwitchDefaults.colors(checkedThumbColor = c.onPrimary,
                        checkedTrackColor = c.primary, uncheckedTrackColor = c.soft, uncheckedBorderColor = c.border))
                }
                TextLink("Lấy bản sao dữ liệu", { vm.exportData { shareText(ctx, "du-lieu-cua-toi.txt", "Dữ liệu của tôi", it, "text/plain") } }, Modifier.padding(top = 4.dp))
            }
            ShopIdentityCard()
            PolicyLinks(onPolicy)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                TextLink("Gọi tiệm", { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Shop.settings.phone}"))) })
                TextLink("Bản web quyền riêng tư", { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) })
                Text("Bản ${vn.nguyenbao.bakery.BuildConfig.VERSION_NAME}", style = Bakery.type.muted, color = c.muted)
            }
            // Khách thoát ra là mất tài khoản tạm (và đơn đã đặt): nói rõ trước khi bấm
            if (profile?.isGuest == true) Text("Thoát chế độ khách sẽ không xem lại được đơn đã đặt trên máy này. Hãy lưu tài khoản trước.",
                style = Bakery.type.muted, color = c.muted)
            OutlineButton(if (profile?.isGuest == true) "Thoát chế độ khách" else "Đăng xuất", vm::signOut, Modifier.fillMaxWidth())
            // Xoá tài khoản (yêu cầu của Google Play): hỏi lại trước khi xoá
            if (profile?.isGuest != true && profile?.isAdmin != true && profile?.isDemo != true)
                TextLink("Xoá tài khoản", { confirmDelete = true }, Modifier.align(Alignment.CenterHorizontally))
            PasswordDialog(vm, onMessage)
            if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, containerColor = c.surface,
                title = { Text("Xoá tài khoản?", style = Bakery.type.h2) },
                text = { Text("Hồ sơ, sổ địa chỉ, ví ưu đãi và lịch sử tư vấn sẽ bị xoá, không khôi phục được. Đơn đã đặt vẫn lưu ở tiệm cho sổ sách.",
                    style = Bakery.type.body, color = c.text) },
                confirmButton = { TextButton({ confirmDelete = false; vm.deleteAccount(onMessage) }, enabled = !vm.deleting) {
                    Text("Xoá vĩnh viễn", color = c.bad, style = Bakery.type.label) } },
                dismissButton = { TextButton({ confirmDelete = false }) { Text("Giữ tài khoản", color = c.text, style = Bakery.type.label) } })
        }
    }
}

@Composable
internal fun PasswordDialog(vm: AccountViewModel, onMessage: (String) -> Unit) {
    val c = Bakery.colors
    if (vm.passwordOpen) AlertDialog(onDismissRequest = vm::closePassword, containerColor = c.surface,
        title = { Text("Đổi mật khẩu", style = Bakery.type.h2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BakeryTextField(vm.oldPassword, { vm.oldPassword = it }, label = "Mật khẩu hiện tại", password = true)
                BakeryTextField(vm.newPassword, { vm.newPassword = it }, label = "Mật khẩu mới (từ 6 ký tự)", password = true)
                BakeryTextField(vm.newPassword2, { vm.newPassword2 = it }, label = "Nhập lại mật khẩu mới", password = true,
                    error = vm.passwordError.ifBlank { null })
            }
        },
        confirmButton = { TextButton({ vm.changePassword(onMessage) }, enabled = !vm.changing) {
            Text(if (vm.changing) "Đang đổi…" else "Đổi mật khẩu", color = c.primary, style = Bakery.type.label) } },
        dismissButton = { TextButton(vm::closePassword) { Text("Hủy", color = c.text, style = Bakery.type.label) } })
}

/** Trang chính sách quyền riêng tư (Firebase Hosting) */
const val PRIVACY_URL = "https://nguyenbao-bakery.web.app/privacy.html"
