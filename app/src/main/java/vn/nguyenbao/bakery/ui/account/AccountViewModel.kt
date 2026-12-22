package vn.nguyenbao.bakery.ui.account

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

class AccountViewModel(private val auth: AuthRepository, private val cart: CartRepository, val usesFirebase: Boolean) : ViewModel() {
    private val user = auth.currentUser.value
    var name by mutableStateOf(user?.name.orEmpty())
    var phone by mutableStateOf(user?.phone.orEmpty())
    var address by mutableStateOf(user?.address.orEmpty())
    val email = user?.email.orEmpty()
    val roleLabel = if (user?.isAdmin == true) "Quản trị viên" else "Khách hàng"
    var saving by mutableStateOf(false); private set

    fun save(onDone: (String) -> Unit) {
        if (name.trim().length < 2) { onDone("Nhập họ tên"); return }
        saving = true
        viewModelScope.launch {
            auth.updateProfile(name, phone, address).onSuccess { onDone("Đã lưu thông tin") }.onFailure { onDone(it.message ?: "Lỗi") }
            saving = false
        }
    }

    fun signOut() { cart.clear(); auth.signOut() }
}
