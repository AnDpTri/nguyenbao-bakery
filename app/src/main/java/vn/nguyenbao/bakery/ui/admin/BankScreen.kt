package vn.nguyenbao.bakery.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.model.BankLink
import vn.nguyenbao.bakery.domain.model.BankState
import vn.nguyenbao.bakery.domain.model.BankTx
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.payment.VietQr
import vn.nguyenbao.bakery.domain.repository.BankRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.ChipFlow
import vn.nguyenbao.bakery.ui.components.Chip
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SectionCard
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.orders.FormDialog
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

/* TRANG KẾT NỐI NGÂN HÀNG: kênh có thông không, khoản nào chưa biết của đơn nào. */

class BankViewModel(private val bank: BankRepository, orders: OrderRepository) : ViewModel() {
    val available = bank.available
    val canSimulate = bank.canSimulate
    val list = bank.recent().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    /** Đơn còn phải thu: gợi ý khi gắn tay */
    val owing = orders.allOrders().map { l -> l.filter { it.due > 0 && it.total > 0 && it.status != OrderStatus.WAITING && it.status != OrderStatus.QUOTED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    var link by mutableStateOf<BankLink?>(null); private set
    var problem by mutableStateOf<String?>(null); private set
    var busy by mutableStateOf(false); private set

    fun check() = run({ bank.check().map { link = it; problem = null } }) { it?.let { m -> link = null; problem = m } }
    fun run(work: suspend () -> Result<Unit>, done: (String?) -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch { val r = work(); busy = false; done(r.exceptionOrNull()?.let { it.message ?: "Chưa làm được" }) }
    }
    fun assign(t: BankTx, order: String, done: (String?) -> Unit) = run({ bank.assign(t.id, order.trim().uppercase()) }, done)
    fun ignore(t: BankTx, why: String, done: (String?) -> Unit) = run({ bank.ignore(t.id, why) }, done)
    fun simulate(n: Long, text: String, done: (String?) -> Unit) = run({ bank.simulate(n, text) }, done)
}

private sealed interface BankAsk { data class Assign(val t: BankTx) : BankAsk; data class Ignore(val t: BankTx) : BankAsk; data object Fake : BankAsk }

@Composable
fun BankScreen(onBack: () -> Unit, onMessage: (String) -> Unit, onOrder: (String) -> Unit) {
    val vm = appViewModel { BankViewModel(it.bank, it.orders) }
    val all by vm.list.collectAsStateWithLifecycle()
    val owing by vm.owing.collectAsStateWithLifecycle()
    var ask by remember { mutableStateOf<BankAsk?>(null) }
    val c = Bakery.colors
    val s = Shop.settings
    val lost = all.orEmpty().filter { it.state == BankState.UNMATCHED }
    val rest = all.orEmpty().filter { it.state != BankState.UNMATCHED }
    Column(Modifier.fillMaxSize().background(c.surface)) {
        TopNav("Kết nối ngân hàng", onBack, Modifier.statusBarsPadding())
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                SectionCard("Tình trạng") {
                    val l = vm.link
                    val last = maxOf(l?.lastAt ?: 0, all.orEmpty().maxOfOrNull { it.at } ?: 0)
                    KeyValue("Tài khoản nhận", if (s.bankAccount.isBlank()) "Chưa ghi trong Cài đặt tiệm" else "${s.bankName} ${s.bankAccount}")
                    KeyValue("Tin gần nhất", if (last > 0) TimeUtil.receiveLabel(last) else "Chưa có tin nào", Modifier.padding(top = 4.dp))
                    KeyValue("Máy chủ", when { !vm.available -> "Chưa cài"; vm.canSimulate -> "Bản demo, không nối ngân hàng thật"; l == null -> if (vm.problem != null) "Có vấn đề" else "Chưa kiểm tra"; !l.secret -> "Thiếu khoá SePay"; l.live -> "Đang chạy thật"; else -> "Đang ở chế độ thử" }, Modifier.padding(top = 4.dp))
                    vm.problem?.let { Text(it, style = Bakery.type.body, color = c.bad, modifier = Modifier.padding(top = 6.dp)) }
                    if (l != null && !l.live && !vm.canSimulate) Text("Chế độ thử: tiền về chỉ ghi vào đơn thử nghiệm, đơn thật không đổi.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 6.dp))
                    Text("Khách chuyển đúng nội dung “NB mã đơn” thì tiền tự vào đơn kèm mã giao dịch. Kênh này trục trặc thì ghi tay trong đơn vẫn dùng được như cũ.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 6.dp))
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton("Kiểm tra kết nối", { vm.check() }, loading = vm.busy && ask == null, small = true, enabled = vm.available)
                        if (vm.canSimulate) SoftButton("Giả một khoản chuyển", { ask = BankAsk.Fake })
                    }
                }
            }
            if (all?.isEmpty() == true && !vm.canSimulate) item {
                SectionCard("Cài lần đầu") {
                    listOf("Đăng ký ở sepay.vn và liên kết đúng tài khoản nhận cọc của tiệm.", "Tạo webhook có chữ ký HMAC-SHA256, trỏ về địa chỉ máy chủ, đuôi /bank/webhook.",
                        "Dán khoá bí mật vào máy chủ theo file cloudflare/README.md. Không gửi khoá cho ai.", "Mô phỏng một giao dịch cho đơn thử, thấy khoản hiện ở đây rồi mới bật chạy thật.")
                        .forEachIndexed { i, t -> Text("${i + 1}. $t", style = Bakery.type.body, modifier = Modifier.padding(bottom = 4.dp)) }
                }
            }
            if (lost.isNotEmpty()) item { Text("Tiền chưa rõ của đơn nào (${lost.size})", style = Bakery.type.h2, modifier = Modifier.padding(start = 18.dp, top = 16.dp)) }
            else if (all != null) item { Text("Không có khoản nào chưa rõ.", style = Bakery.type.body, color = c.muted, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) }
            items(lost, key = { it.id }) { t ->
                TxCard(t) {
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton("Gắn vào đơn", { ask = BankAsk.Assign(t) }); SoftButton("Không phải tiền đơn", { ask = BankAsk.Ignore(t) })
                    }
                }
            }
            if (rest.isNotEmpty()) item { Text("Đã xử lý", style = Bakery.type.h2, modifier = Modifier.padding(start = 18.dp, top = 16.dp)) }
            items(rest, key = { it.id }) { t -> TxCard(t, if (t.orderId.isNotBlank()) ({ onOrder(t.orderId) }) else null) }
        }
    }
    fun end(ok: String): (String?) -> Unit = { e -> if (e == null) ask = null; onMessage(e ?: ok) }
    when (val a = ask) {
        null -> {}
        is BankAsk.Assign -> AssignDialog(a.t, owing, { ask = null }) { vm.assign(a.t, it, end("Đã ghi ${a.t.amount.vnd()} vào đơn")) }
        is BankAsk.Ignore -> {
            var why by remember { mutableStateOf("") }
            FormDialog("Không phải tiền đơn?", "Khoản này vẫn được lưu lại, chỉ không cộng vào đơn nào.", "Xác nhận", why.trim().length >= 3 && !vm.busy, { ask = null }, { vm.ignore(a.t, why.trim(), end("Đã xếp khoản này sang một bên")) }) {
                BakeryTextField(why, { why = it }, label = "Khoản này là gì", placeholder = "Ví dụ: người nhà chuyển, tiền hàng nhà cung cấp", maxLength = 200)
            }
        }
        BankAsk.Fake -> {
            var n by remember { mutableStateOf("") }
            var text by remember { mutableStateOf("NB ") }
            FormDialog("Giả một khoản chuyển", "Chỉ có trong bản demo, để xem tiền tự vào đơn thế nào. Không có tiền thật.", "Gửi thử", (n.toLongOrNull() ?: 0) > 0 && !vm.busy, { ask = null }, { vm.simulate(n.toLongOrNull() ?: 0, text, end("Đã nhận tin giả")) }) {
                BakeryTextField(n, { n = it.filter(Char::isDigit).take(9) }, label = "Số tiền", keyboardType = KeyboardType.Number)
                BakeryTextField(text, { text = it }, Modifier.padding(top = 10.dp), label = "Nội dung chuyển khoản", maxLength = 100)
            }
        }
    }
}

@Composable
private fun TxCard(t: BankTx, onClick: (() -> Unit)? = null, more: @Composable () -> Unit = {}) {
    val c = Bakery.colors
    BakeryCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("+" + t.amount.vnd(), style = Bakery.type.title, modifier = Modifier.weight(1f))
            Text(TimeUtil.receiveLabel(t.at), style = Bakery.type.muted, color = c.muted)
        }
        Text(t.content.ifBlank { "Không có nội dung" }, style = Bakery.type.body)
        Text(listOf(t.gateway, "mã ${t.ref}", if (t.test) "chế độ thử" else "").filter { it.isNotBlank() }.joinToString(", "), style = Bakery.type.muted, color = c.muted)
        Text(t.state.label + (if (t.orderId.isNotBlank()) " #${t.orderId}" else "") + if (t.reason.isNotBlank()) ". ${t.reason}" else "", style = Bakery.type.label, color = if (t.state == BankState.UNMATCHED) c.warn else c.text, modifier = Modifier.padding(top = 2.dp))
        more()
    }
}

@Composable
private fun AssignDialog(t: BankTx, owing: List<Order>, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var id by remember { mutableStateOf("") }
    // Đơn trùng tên người chuyển hoặc đúng số còn thiếu xếp trước
    val said = VietQr.plain(t.content).uppercase()
    val near = owing.sortedByDescending { o ->
        val name = VietQr.plain(o.customerName).uppercase()
        (if (name.isNotBlank() && name in said) 2 else 0) + (if (o.depositMissing == t.amount || o.due == t.amount) 1 else 0)
    }.take(6)
    FormDialog("Gắn ${t.amount.vnd()} vào đơn", "Hỏi khách cho chắc rồi mới gắn. Khoản này được ghi vào sổ của đơn, khách cũng thấy.", "Ghi vào đơn", id.trim().length >= 5, onDismiss, { onSend(id) }) {
        Text("Nội dung khách ghi: ${t.content.ifBlank { "không có" }}", style = Bakery.type.body, modifier = Modifier.padding(bottom = 10.dp))
        BakeryTextField(id, { id = it.uppercase().filter(Char::isLetterOrDigit).take(8) }, label = "Mã đơn", placeholder = "Ví dụ: DH1031")
        if (near.isNotEmpty()) {
            Text("Đơn còn phải thu", style = Bakery.type.label, modifier = Modifier.padding(top = 10.dp))
            ChipFlow { near.forEach { o -> Chip("${o.id}, ${o.customerName}, còn ${(o.depositMissing.takeIf { it > 0 } ?: o.due).vnd()}", id == o.id, { id = o.id }) } }
        }
    }
}
