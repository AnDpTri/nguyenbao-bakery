package vn.nguyenbao.bakery.ui.account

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
fun AccountScreen(onBack: (() -> Unit)?, onMessage: (String) -> Unit, onPromos: () -> Unit = {}, contentPadding: PaddingValues? = null) {
    val vm = appViewModel { AccountViewModel(it.auth, it.cart, it.usesFirebase) }
    val c = Bakery.colors
    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        // Mở như một tab ở thanh dưới: lấy khoảng chừa từ Scaffold; mở riêng (quản trị cũ): tự chừa thanh hệ thống
        TopNav("Tài khoản", onBack, if (contentPadding != null) Modifier.padding(top = contentPadding.calculateTopPadding()) else Modifier.statusBarsPadding())
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
            .then(if (contentPadding != null) Modifier.padding(bottom = contentPadding.calculateBottomPadding() + 16.dp) else Modifier.navigationBarsPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Logo(56.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(vm.name.ifBlank { "Chưa có tên" }, style = Bakery.type.h2)
                    Text("${vm.roleLabel} · ${vm.email}", style = Bakery.type.muted, color = c.muted)
                }
            }
            // Lối vào ví ưu đãi: voucher, Lịch Mùa Vọng, thẻ tích dấu, quà sinh nhật, mã giới thiệu
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.accentSoft)
                .clickable(onClick = onPromos).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                BIcon(Ico.Tag, size = 20.dp, tint = c.accentInk)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text("Ưu đãi của bạn", style = Bakery.type.title)
                    Text("Voucher, Lịch Mùa Vọng, thẻ tích dấu, quà sinh nhật", style = Bakery.type.muted, color = c.muted)
                }
                Text("›", style = Bakery.type.h2, color = c.accentInk)
            }
            BakeryTextField(vm.name, { vm.name = it }, label = "Họ và tên", maxLength = 50)
            BakeryTextField(vm.phone, { vm.phone = it }, label = "Số điện thoại", keyboardType = KeyboardType.Phone, maxLength = 15)
            BakeryTextField(vm.address, { vm.address = it }, label = "Địa chỉ giao mặc định", placeholder = "Số nhà, đường, phường", maxLength = 120)
            PrimaryButton("Lưu thông tin", { vm.save(onMessage) }, Modifier.fillMaxWidth(), loading = vm.saving)
            BakeryCard {
                KeyValue("Nguồn dữ liệu", if (vm.usesFirebase) "Firebase" else "Demo trong máy")
                KeyValue("Phiên bản", "1.0.0", Modifier.padding(top = 6.dp))
            }
            OutlineButton("Đăng xuất", vm::signOut, Modifier.fillMaxWidth())
        }
    }
}
