package vn.nguyenbao.bakery.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import vn.nguyenbao.bakery.di.AppContainer
import vn.nguyenbao.bakery.BakeryApplication

/** Tạo ViewModel có truyền Repository từ AppContainer (không cần thư viện DI). */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = (LocalContext.current.applicationContext as BakeryApplication).container
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as BakeryApplication).container

/** Thông báo ngắn một lần (snackbar) phát từ ViewModel. */
class UiMessages {
    private val channel = Channel<String>(Channel.BUFFERED)
    val flow = channel.receiveAsFlow()
    fun show(text: String) { channel.trySend(text) }
}
