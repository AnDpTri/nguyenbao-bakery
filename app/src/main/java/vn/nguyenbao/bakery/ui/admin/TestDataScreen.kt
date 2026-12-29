package vn.nguyenbao.bakery.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.repository.TestDataCount
import vn.nguyenbao.bakery.domain.repository.TestDataRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.Boxed

class TestDataViewModel(private val repo: TestDataRepository) : ViewModel() {
    var count by mutableStateOf<TestDataCount?>(null); private set
    var error by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set
    var confirmClear by mutableStateOf(false)

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        error = ""
        repo.count().onSuccess { count = it }.onFailure { error = it.message ?: "Lỗi" }
    }

    fun load(onDone: (String) -> Unit) = act(onDone) {
        repo.load().map { count = it; "Đã nạp ${it.products} bánh, ${it.categories} danh mục, ${it.orders} đơn" }
    }

    fun clear(onDone: (String) -> Unit) { confirmClear = false; act(onDone) { repo.clear().map { "Đã gỡ dữ liệu thử nghiệm" } } }

    private fun act(onDone: (String) -> Unit, block: suspend () -> Result<String>) {
        busy = true
        viewModelScope.launch {
            onDone(block().getOrElse { it.message ?: "Lỗi" })
            repo.count().onSuccess { count = it }
            busy = false
        }
    }
}

/** Nạp/gỡ bộ dữ liệu thử nghiệm để kiểm thử và chạy thử khi bảo vệ. */
@Composable
fun TestDataScreen(onBack: () -> Unit, onMessage: (String) -> Unit) {
    val vm = appViewModel { TestDataViewModel(it.testData) }
    val c = Bakery.colors
    Column(Modifier.fillMaxSize().background(c.surface)) {
        TopNav("Dữ liệu thử nghiệm", onBack, Modifier.statusBarsPadding())
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Bánh, đơn và khách giả để kiểm thử. Khách mở app sẽ thấy các bánh thử này, và doanh thu có tính đơn thử. Gỡ ra khi tiệm bán thật.",
                style = Bakery.type.body, color = c.muted)
            Boxed { BakeryCard {
                Text("Đang có", style = Bakery.type.title, modifier = Modifier.padding(bottom = 6.dp))
                val n = vm.count
                if (vm.error.isNotBlank()) {
                    Text(vm.error, style = Bakery.type.body, color = c.bad)
                    OutlineButton("Thử lại", { vm.refresh() }, Modifier.padding(top = 8.dp), small = true)
                } else {
                    fun show(v: Int?) = v?.toString() ?: "…"
                    KeyValue("Bánh thử", show(n?.products))
                    KeyValue("Danh mục thử", show(n?.categories))
                    KeyValue("Đơn thử", show(n?.orders))
                    KeyValue("Khách thử", show(n?.customers))
                }
            } }
            PrimaryButton(if (vm.count?.any == true) "Nạp lại từ đầu" else "Nạp dữ liệu thử", { vm.load(onMessage) }, Modifier.fillMaxWidth(), loading = vm.busy)
            if (vm.count?.any == true) OutlineButton("Gỡ dữ liệu thử", { vm.confirmClear = true }, Modifier.fillMaxWidth(), enabled = !vm.busy)
            Text("Thực đơn, đơn hàng và khách thật giữ nguyên.", style = Bakery.type.muted, color = c.muted)
        }
    }
    if (vm.confirmClear) AlertDialog(onDismissRequest = { vm.confirmClear = false }, containerColor = c.surface,
        title = { Text("Gỡ dữ liệu thử?", style = Bakery.type.h2) },
        text = { Text("Các bánh, danh mục, đơn và khách thử sẽ bị xoá. Bạn nạp lại được bất cứ lúc nào.", style = Bakery.type.body, color = c.text) },
        confirmButton = { TextButton({ vm.clear(onMessage) }) { Text("Gỡ", color = c.bad, style = Bakery.type.label) } },
        dismissButton = { TextButton({ vm.confirmClear = false }) { Text("Hủy", color = c.text, style = Bakery.type.label) } })
}
