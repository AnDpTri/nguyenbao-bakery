package vn.nguyenbao.bakery.ui.auth

import vn.nguyenbao.bakery.ui.policy.PolicyScreen
import vn.nguyenbao.bakery.ui.policy.PolicyListScreen
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import android.util.Patterns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.demo.DemoAuthRepository
import vn.nguyenbao.bakery.domain.model.Role
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.ui.common.CopyPool
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.Logo
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SeasonFrame
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.UnderlineTabs
import vn.nguyenbao.bakery.ui.season.Season
import vn.nguyenbao.bakery.ui.season.garlandRes
import vn.nguyenbao.bakery.ui.theme.Bakery

@Composable
fun LoginScreen() {
    val vm = appViewModel { LoginViewModel(it.auth, !it.usesFirebase, it.promos) }
    val c = Bakery.colors
    // Chính sách đọc được trước khi đăng nhập: "" là danh sách, còn lại là từng mục
    var policy by rememberSaveable { mutableStateOf<String?>(null) }
    var fromList by rememberSaveable { mutableStateOf(false) }
    policy?.let { k ->
        val back = { policy = if (k.isNotEmpty() && fromList) "" else null }
        BackHandler(onBack = back)
        if (k.isEmpty()) PolicyListScreen(back) { fromList = true; policy = it } else PolicyScreen(k, back)
        return
    }
    fun open(k: String) { fromList = false; policy = k }
    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        // Đầu màn: cùng khung viền mùa với cả app, logo bản ngang của tiệm
        SeasonFrame(Modifier.statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 16.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(vn.nguyenbao.bakery.R.drawable.logo_full),
                    "Nguyên Bảo Bakery", Modifier.height(72.dp))
            }
        }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Text(CopyPool.login, style = Bakery.type.h2.copy(fontSize = 17.sp), color = c.text, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 22.dp))
        // Form trong một thẻ trắng; nhành Noel vẽ tay quàng qua góc như vòng hoa treo cửa đón khách
        Box(Modifier.padding(bottom = 30.dp)) {
          Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)
              .border(1.dp, c.border, RoundedCornerShape(20.dp)).padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 30.dp)) {
                UnderlineTabs(listOf("Đăng nhập", "Đăng ký"), if (vm.registerMode) 1 else 0, { vm.switchMode(it == 1) })
                Spacer(Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (vm.registerMode) {
                        BakeryTextField(vm.name, { vm.name = it }, label = "Họ và tên", placeholder = "Ví dụ: Nguyễn Thị Lan", error = vm.fieldErrors["name"], leading = Ico.User)
                        BakeryTextField(vm.phone, { vm.phone = it }, label = "Số điện thoại", placeholder = "09xx xxx xxx",
                            keyboardType = KeyboardType.Phone, error = vm.fieldErrors["phone"])
                        BakeryTextField(vm.referral, { vm.referral = it.uppercase().take(8) }, label = "Mã giới thiệu (nếu có)",
                            placeholder = "Ví dụ: NBA1B2C3")
                    }
                    BakeryTextField(vm.email, { vm.email = it }, label = "Email", placeholder = "ban@email.com",
                        keyboardType = KeyboardType.Email, error = vm.fieldErrors["email"])
                    BakeryTextField(vm.password, { vm.password = it }, label = "Mật khẩu", password = true, error = vm.fieldErrors["password"])
                }
                if (vm.registerMode) {
                    Row(Modifier.clickable { vm.agreed = !vm.agreed }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(vm.agreed, { vm.agreed = it })
                        Text("Tôi đã đọc và đồng ý với điều khoản, chính sách của tiệm", style = Bakery.type.body)
                    }
                    Row(Modifier.padding(start = 48.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        TextLink("Điều khoản", { open("terms") }); TextLink("Quyền riêng tư", { open("privacy") })
                    }
                    vm.fieldErrors["terms"]?.let { Text(it, color = c.bad, style = Bakery.type.muted, modifier = Modifier.padding(top = 4.dp)) }
                }
                vm.error?.let { Text(it, color = c.bad, style = Bakery.type.body, modifier = Modifier.padding(top = 4.dp)) }
                vm.info?.let { Text(it, color = c.ok, style = Bakery.type.body, modifier = Modifier.padding(top = 4.dp)) }

                PrimaryButton(if (vm.registerMode) "Tạo tài khoản" else "Đăng nhập", vm::submit,
                    Modifier.fillMaxWidth().padding(top = 14.dp), loading = vm.loading)
                if (!vm.registerMode) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextLink("Quên mật khẩu?", vm::forgotPassword, Modifier.padding(top = 6.dp))
                }
                // Vào nhanh: Google, Facebook, hoặc xem tiệm trước bằng chế độ khách (đơn vẫn lưu, lưu thành tài khoản sau)
                SocialSignIn(onGoogle = vm::google, onFacebook = vm::facebook,
                    onGuest = if (vm.demoMode) null else vm::guest, onError = vm::showError)
                if (!vm.registerMode) Text("Vào bằng Google, Facebook hoặc xem thử là bạn đồng ý với điều khoản và quyền riêng tư của tiệm.",
                    style = Bakery.type.muted, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))

          }
          val garland = Season.of().garlandRes()
          if (garland != null) Image(painterResource(garland), null,
              Modifier.align(Alignment.BottomStart).offset(x = (-34).dp, y = 34.dp).size(200.dp, 100.dp))
        }
        if (!vm.demoMode && vm.quick.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            vm.quick.forEach { (label, account) -> OutlineButton("Vào: $label", { vm.quickSignIn(account) }, Modifier.weight(1f), small = true) }
        }
        // Chỉ có ở bản thử (debug): bản phát hành trên cửa hàng ứng dụng không hiện
        if (!vm.demoMode && vn.nguyenbao.bakery.BuildConfig.DEBUG && !vm.registerMode) BakeryCard(background = c.accentSoft, bordered = false) {
            Text("Dùng thử, không cần mật khẩu", style = Bakery.type.title, color = c.accentInk)
            Text("Hai vai này nhắn và làm đơn được với nhau, và với trang quản trị web.", style = Bakery.type.muted, color = c.text, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Khách hàng", { vm.tryAs(Role.CUSTOMER) }, Modifier.weight(1f), icon = Ico.User, small = true)
                OutlineButton("Quản trị", { vm.tryAs(Role.STAFF) }, Modifier.weight(1f), icon = Ico.Grid, small = true)
            }
        }
        if (vm.demoMode) {
            Spacer(Modifier.height(18.dp))
            BakeryCard(background = c.accentSoft, bordered = false) {
                Text("Chế độ demo", style = Bakery.type.title, color = c.accentInk)
                Text("Bản dùng thử chạy bằng dữ liệu mẫu trên máy. Chọn vai trò để bắt đầu:",
                    style = Bakery.type.muted, color = c.text, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("Khách hàng", { vm.demoSignIn(Role.CUSTOMER) }, Modifier.weight(1f), icon = Ico.User, small = true)
                    OutlineButton("Quản trị", { vm.demoSignIn(Role.ADMIN) }, Modifier.weight(1f), icon = Ico.Grid, small = true)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) { TextLink("Về tiệm và chính sách", { open("") }) }
        Spacer(Modifier.height(28.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
    }
}
