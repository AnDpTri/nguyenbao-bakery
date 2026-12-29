package vn.nguyenbao.bakery.ui.auth

import android.util.Patterns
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.demo.DemoAuthRepository
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.domain.model.Role
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.PromoRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.Logo
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.UnderlineTabs
import vn.nguyenbao.bakery.ui.season.garlandRes
import vn.nguyenbao.bakery.ui.theme.Bakery

class LoginViewModel(private val auth: AuthRepository, val demoMode: Boolean,
                     private val promos: PromoRepository? = null) : ViewModel() {
    var referral by mutableStateOf("")
    var registerMode by mutableStateOf(false); private set
    var name by mutableStateOf("")
    var phone by mutableStateOf("")
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var agreed by mutableStateOf(false)
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var info by mutableStateOf<String?>(null); private set
    var fieldErrors by mutableStateOf<Map<String, String>>(emptyMap()); private set

    fun switchMode(register: Boolean) { registerMode = register; error = null; info = null; fieldErrors = emptyMap() }

    private fun validate(): Boolean {
        val e = mutableMapOf<String, String>()
        if (registerMode && name.trim().length < 2) e["name"] = "Nhập họ tên"
        if (registerMode && phone.filter(Char::isDigit).length !in 9..11) e["phone"] = "Số điện thoại chưa đúng"
        if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) e["email"] = "Email chưa đúng định dạng"
        if (password.length < 6) e["password"] = "Mật khẩu cần ít nhất 6 ký tự"
        if (registerMode && !agreed) e["terms"] = "Bạn cần đồng ý điều khoản để tạo tài khoản"
        fieldErrors = e
        return e.isEmpty()
    }

    fun submit() {
        if (!validate()) return
        loading = true; error = null
        viewModelScope.launch {
            val r = if (registerMode) auth.register(name, email, phone, password) else auth.signIn(email, password)
            loading = false
            // Không giữ mật khẩu trong bộ nhớ sau khi đăng nhập/đăng ký thành công
            r.onSuccess { u ->
                password = ""; name = ""; phone = ""
                // Mã giới thiệu (nếu có) chỉ áp khi đăng ký
                if (registerMode && referral.isNotBlank()) promos?.applyReferral(referral, Promos.referralCode(u.uid))
                referral = ""
            }.onFailure { error = it.message }
        }
    }

    fun forgotPassword() {
        if (!Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) { fieldErrors = mapOf("email" to "Nhập email để nhận liên kết đặt lại"); return }
        viewModelScope.launch {
            auth.sendPasswordReset(email).onSuccess { info = "Đã gửi email đặt lại mật khẩu tới ${email.trim()}." }
                .onFailure { error = it.message }
        }
    }

    /** Đăng nhập Google/Facebook/khách: cùng một luồng tải và báo lỗi */
    private fun social(block: suspend () -> Result<*>) {
        if (loading) return
        loading = true; error = null
        viewModelScope.launch { block().onFailure { error = friendly(it) }; loading = false }
    }
    fun google(idToken: String) = social { auth.signInWithGoogle(idToken) }
    fun facebook(token: String) = social { auth.signInWithFacebook(token) }
    fun tryAs(role: Role) = social { auth.signInDemo(role) }
    fun guest() = social { auth.signInAsGuest() }
    fun showError(msg: String) { error = msg }

    private fun friendly(e: Throwable): String {
        val m = e.message.orEmpty()
        return when {
            "ADMIN_ONLY_OPERATION" in m || "OPERATION_NOT_ALLOWED" in m || "not enabled" in m -> "Phương thức đăng nhập này hiện chưa được hỗ trợ."
            "network" in m.lowercase() -> "Kết nối mạng không ổn định, bạn thử lại sau."
            "already" in m && "credential" in m -> "Tài khoản này đã liên kết với phương thức đăng nhập khác. Bạn thử đăng nhập bằng email và mật khẩu."
            else -> m.ifBlank { "Chưa đăng nhập được, bạn thử lại nhé." }
        }
    }

    /** Tài khoản đăng nhập một chạm (email|mật khẩu), chỉ có khi build bằng -Pquick trên máy của mình */
    val quick = listOf("Khách hàng" to vn.nguyenbao.bakery.BuildConfig.QUICK_CUSTOMER, "Quản trị" to vn.nguyenbao.bakery.BuildConfig.QUICK_ADMIN).filter { '|' in it.second }
    fun quickSignIn(account: String) = social { auth.signIn(account.substringBefore('|'), account.substringAfter('|')) }
    fun demoSignIn(role: Role) { password = ""; (auth as? DemoAuthRepository)?.signInAs(role) }
}
