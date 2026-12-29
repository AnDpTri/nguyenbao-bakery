package vn.nguyenbao.bakery.ui.account

import kotlinx.coroutines.flow.first
import vn.nguyenbao.bakery.util.TimeUtil
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.domain.model.SavedAddress

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.clickable

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.data.local.CartRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.Logo
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery

class AccountViewModel(private val auth: AuthRepository, private val cart: CartRepository, private val orders: OrderRepository) : ViewModel() {
    private val user = auth.currentUser.value
    var name by mutableStateOf(user?.name.orEmpty().takeUnless { user?.isGuest == true && it == "Khách" }.orEmpty())
    var phone by mutableStateOf(user?.phone.orEmpty())
    var address by mutableStateOf(user?.address.orEmpty())
    val email = user?.email.orEmpty()
    val roleLabel = if (user?.isAdmin == true) "Quản trị viên" else if (user?.isStaff == true) "Nhân viên" else if (user?.isGuest == true) "Chế độ khách" else "Khách hàng"
    var saving by mutableStateOf(false); private set

    fun save(onDone: (String) -> Unit) {
        if (name.trim().length < 2) { onDone("Nhập họ tên"); return }
        saving = true
        viewModelScope.launch {
            auth.updateProfile(name, phone, address).onSuccess { onDone("Đã lưu thông tin") }.onFailure { onDone(it.message ?: "Lỗi") }
            saving = false
        }
    }

    /** Hồ sơ hiện tại (sổ địa chỉ, cờ khách) cập nhật theo Firestore */
    val profile = auth.currentUser

    fun saveAddresses(list: List<SavedAddress>, onDone: (String) -> Unit) {
        viewModelScope.launch {
            auth.saveAddresses(list).onFailure { onDone(it.message ?: "Chưa lưu được sổ địa chỉ") }
            // địa chỉ mặc định cũng là địa chỉ trong hồ sơ (dùng ở các màn cũ)
            list.firstOrNull()?.let { auth.updateProfile(name, phone, it.address) }
        }
    }

    // ----- Quyền với dữ liệu của mình
    val emailVerified get() = auth.emailVerified
    fun verifyEmail(onDone: (String) -> Unit) = viewModelScope.launch {
        auth.sendEmailVerification().onSuccess { onDone(if (auth.emailVerified) "Email đã được xác minh" else "Đã gửi thư xác minh tới $email") }.onFailure { onDone(it.message ?: "Chưa gửi được thư") }
    }
    fun setRemind(ok: Boolean, onDone: (String) -> Unit) = viewModelScope.launch {
        auth.setRemindOk(ok).onSuccess { onDone(if (ok) "Tiệm được nhắn nhắc bạn khi gần tới dịp" else "Tiệm sẽ không nhắn nhắc bạn nữa") }.onFailure { onDone(it.message ?: "Chưa lưu được") }
    }
    /** Bản sao dữ liệu tiệm đang giữ về khách: hồ sơ, địa chỉ, đơn hàng kèm sổ ghi */
    fun exportData(onReady: (String) -> Unit) = viewModelScope.launch {
        val u = profile.value ?: return@launch
        val list = orders.ordersOf(u.uid).first()
        onReady(buildString {
            appendLine("DỮ LIỆU CỦA BẠN TẠI NGUYÊN BẢO BAKERY"); appendLine("Xuất lúc ${TimeUtil.receiveLabel(TimeUtil.now())}"); appendLine()
            appendLine("Họ tên: ${u.name}"); appendLine("Email: ${u.email}"); appendLine("Điện thoại: ${u.phone}")
            u.addresses.forEach { appendLine("Địa chỉ (${it.label}): ${it.address}") }
            appendLine("Đồng ý chính sách bản: ${u.termsVersion.ifBlank { "chưa ghi" }}"); appendLine("Cho tiệm nhắc dịp: ${if (u.remindOk) "có" else "không"}")
            list.forEach { o ->
                appendLine(); appendLine("Đơn ${o.id}, ${o.status.label}, đặt ${TimeUtil.receiveLabel(o.createdAt)}")
                appendLine("  ${o.summary}"); appendLine("  Tổng ${o.total.vnd()}, đã trả ${o.received.vnd()}, đã hoàn ${o.refunded.vnd()}")
                o.log.forEach { appendLine("  ${TimeUtil.receiveLabel(it.at)} ${it.name}: ${it.type.title}" + (if (it.amount != 0L) " ${it.amount.vnd()}" else "") + if (it.text.isNotBlank()) ". ${it.text}" else "") }
            }
        })
    }

    // ----- Khách lưu thành tài khoản (giữ nguyên đơn đã đặt)
    var upEmail by mutableStateOf("")
    var upPassword by mutableStateOf("")
    var upgrading by mutableStateOf(false); private set
    fun upgrade(onDone: (String) -> Unit) {
        if (name.trim().length < 2 || name.trim() == "Khách") { onDone("Nhập họ tên của bạn"); return }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(upEmail.trim()).matches()) { onDone("Email chưa đúng"); return }
        if (upPassword.length < 6) { onDone("Mật khẩu ít nhất 6 ký tự"); return }
        upgrading = true
        viewModelScope.launch {
            auth.upgradeGuest(name, upEmail, phone, upPassword)
                .onSuccess { upPassword = ""; onDone("Đã lưu tài khoản, đơn cũ vẫn giữ nguyên") }
                .onFailure { onDone(if ("already" in (it.message ?: "")) "Email này đã có tài khoản, bạn đăng nhập bằng email đó nhé." else it.message ?: "Chưa lưu được") }
            upgrading = false
        }
    }
    fun linkGoogle(idToken: String, onDone: (String) -> Unit) = viewModelScope.launch {
        auth.signInWithGoogle(idToken).onSuccess { onDone("Đã nối tài khoản Google") }.onFailure { onDone(it.message ?: "Chưa nối được Google") }
    }
    fun linkFacebook(token: String, onDone: (String) -> Unit) = viewModelScope.launch {
        auth.signInWithFacebook(token).onSuccess { onDone("Đã nối tài khoản Facebook") }.onFailure { onDone(it.message ?: "Chưa nối được Facebook") }
    }

    // ----- Đổi mật khẩu (chỉ tài khoản đăng ký bằng email)
    val hasPassword get() = auth.hasPassword
    var passwordOpen by mutableStateOf(false)
    var oldPassword by mutableStateOf("")
    var newPassword by mutableStateOf("")
    var newPassword2 by mutableStateOf("")
    var passwordError by mutableStateOf("")
    var changing by mutableStateOf(false); private set

    fun closePassword() { passwordOpen = false; oldPassword = ""; newPassword = ""; newPassword2 = ""; passwordError = "" }

    fun changePassword(onDone: (String) -> Unit) {
        passwordError = when {
            oldPassword.isEmpty() -> "Nhập mật khẩu hiện tại"
            newPassword.length < 6 -> "Mật khẩu mới cần ít nhất 6 ký tự"
            newPassword == oldPassword -> "Mật khẩu mới phải khác mật khẩu cũ"
            newPassword != newPassword2 -> "Hai lần nhập mật khẩu mới chưa giống nhau"
            else -> ""
        }
        if (passwordError.isNotEmpty() || changing) return
        changing = true
        viewModelScope.launch {
            auth.changePassword(oldPassword, newPassword)
                .onSuccess { closePassword(); onDone("Đã đổi mật khẩu") }
                .onFailure { passwordError = it.message ?: "Chưa đổi được mật khẩu" }
            changing = false
        }
    }

    var deleting by mutableStateOf(false); private set
    fun deleteAccount(onDone: (String) -> Unit) {
        deleting = true
        viewModelScope.launch {
            auth.deleteAccount().onSuccess { cart.clear(); onDone("Đã xoá tài khoản") }.onFailure { onDone(it.message ?: "Chưa xoá được") }
            deleting = false
        }
    }

    fun signOut() { cart.clear(); auth.signOut() }
}
