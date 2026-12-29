package vn.nguyenbao.bakery.ui.admin

import androidx.compose.foundation.layout.navigationBarsPadding

import androidx.compose.foundation.layout.statusBarsPadding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.model.Campaign
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Review
import vn.nguyenbao.bakery.domain.model.Role
import vn.nguyenbao.bakery.domain.model.ShopSettings
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.model.VoucherKind
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CampaignRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.domain.repository.ReviewRepository
import vn.nguyenbao.bakery.domain.repository.SettingsRepository
import vn.nguyenbao.bakery.domain.repository.UserAdminRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.orders.FormDialog
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

/* PHÍA QUẢN TRỊ, TAB "CỬA HÀNG": cài đặt tiệm, khách hàng, voucher theo mã, đánh giá. */

@Composable
fun ShopHubScreen(contentPadding: PaddingValues, onOpen: (String) -> Unit) {
    val c = Bakery.colors
    Column(Modifier.fillMaxSize().background(c.surface)) {
        AdminHeader("Cửa hàng", "Cài đặt và chăm sóc khách")
        Column(Modifier.weight(1f).background(c.surface).verticalScroll(rememberScrollState()).padding(bottom = contentPadding.calculateBottomPadding())) {
            HubItem(Ico.Store, "Cài đặt tiệm", "Liên hệ, thông tin pháp lý, phí giao, tài khoản nhận cọc, tạm nghỉ") { onOpen("settings") }
            HubItem(Ico.Wallet, "Kết nối ngân hàng", "Tiền chuyển khoản tự vào đơn, khoản nào chưa rõ của đơn nào") { onOpen("bank") }
            HubItem(Ico.Grid, "Danh mục bánh", "Thêm, sửa, ẩn theo mùa, sắp thứ tự, xoá danh mục trống") { onOpen("categories") }
            HubItem(Ico.Users, "Khách hàng", "Lịch sử mua, khách hủy nhiều, chặn đặt hàng, thêm nhân viên") { onOpen("customers") }
            HubItem(Ico.Tag, "Voucher theo mã", "Tạo mã giảm giá để khách nhập và nhận vào ví") { onOpen("campaigns") }
            HubItem(Ico.Star, "Đánh giá của khách", "Xem cảm nhận sau khi nhận bánh, ẩn đánh giá spam") { onOpen("reviews") }
            HubItem(Ico.Receipt, "Dữ liệu thử nghiệm", "Nạp hoặc gỡ bộ bánh, đơn, khách giả để kiểm thử") { onOpen("testdata") }
        }
    }
}

@Composable
private fun HubItem(icon: Ico, title: String, sub: String, onClick: () -> Unit) {
    val c = Bakery.colors
    BakeryCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BIcon(icon, size = 22.dp, tint = c.text)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, style = Bakery.type.title)
                Text(sub, style = Bakery.type.muted, color = c.muted)
            }
            BIcon(Ico.Chevron, size = 18.dp, tint = c.muted)
        }
    }
}

// ======================================================================
// Cài đặt tiệm
// ======================================================================
class ShopSettingsViewModel(private val repo: SettingsRepository) : ViewModel() {
    private val s = repo.settings.value
    var phone by mutableStateOf(s.phone); var address by mutableStateOf(s.address); var hours by mutableStateOf(s.openHours)
    var fee by mutableStateOf(s.shippingFee.toString()); var freeFrom by mutableStateOf(s.freeShipFrom.toString())
    var bankName by mutableStateOf(s.bankName); var bankBin by mutableStateOf(s.bankBin)
    var account by mutableStateOf(s.bankAccount); var owner by mutableStateOf(s.bankOwner)
    var accepting by mutableStateOf(s.acceptingOrders); var notice by mutableStateOf(s.notice)
    var legalName by mutableStateOf(s.legalName); var ownerName by mutableStateOf(s.ownerName); var businessNo by mutableStateOf(s.businessNo)
    var foodCert by mutableStateOf(s.foodCert); var email by mutableStateOf(s.email)
    var saving by mutableStateOf(false); private set

    fun save(onDone: (String) -> Unit) {
        val f = fee.toLongOrNull(); val ff = freeFrom.toLongOrNull()
        if (phone.filter(Char::isDigit).length < 9) { onDone("Số điện thoại chưa đúng"); return }
        if (f == null || f !in 0..200_000 || ff == null || ff < 0) { onDone("Phí giao và ngưỡng miễn phí phải là số tiền hợp lệ"); return }
        if (account.isNotBlank() && bankBin.filter(Char::isDigit).length != 6) { onDone("Mã BIN ngân hàng gồm 6 chữ số"); return }
        saving = true
        viewModelScope.launch {
            repo.save(ShopSettings(phone.trim(), address.trim(), f, ff, hours.trim(), bankBin.trim(), bankName.trim(),
                account.filter(Char::isDigit), owner.trim().uppercase(), accepting, notice.trim(),
                legalName.trim(), ownerName.trim(), businessNo.trim(), foodCert.trim(), email.trim()))
                .onSuccess { onDone("Đã lưu cài đặt tiệm") }.onFailure { onDone(it.message ?: "Chưa lưu được") }
            saving = false
        }
    }
}

/** Mã BIN một số ngân hàng phổ biến (chuẩn VietQR của NAPAS) */
private val Banks = listOf("Vietcombank" to "970436", "VietinBank" to "970415", "BIDV" to "970418", "Agribank" to "970405",
    "Techcombank" to "970407", "MB" to "970422", "ACB" to "970416", "VPBank" to "970432", "TPBank" to "970423")

@Composable
fun ShopSettingsScreen(onBack: () -> Unit, onMessage: (String) -> Unit) {
    val vm = appViewModel { ShopSettingsViewModel(it.settings) }
    val c = Bakery.colors
    Column(Modifier.fillMaxSize().background(c.surface).imePadding()) {
        TopNav("Cài đặt tiệm", onBack, Modifier.statusBarsPadding())
        Column(Modifier.weight(1f).background(c.surface).verticalScroll(rememberScrollState())) {
            BakeryCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Đang nhận đơn", style = Bakery.type.title)
                        Text(if (vm.accepting) "Khách đặt bánh bình thường" else "Khách chỉ xem thực đơn, không đặt được", style = Bakery.type.muted, color = c.muted)
                    }
                    Switch(vm.accepting, { vm.accepting = it }, colors = SwitchDefaults.colors(checkedThumbColor = c.onPrimary,
                        checkedTrackColor = c.primary, uncheckedTrackColor = c.soft, uncheckedBorderColor = c.border))
                }
                BakeryTextField(vm.notice, { vm.notice = it }, Modifier.padding(top = 8.dp), label = "Thông báo cho khách (không bắt buộc)",
                    placeholder = "Ví dụ: Tiệm nghỉ Tết từ 28/1 đến 3/2", maxLength = 120)
            }
            BakeryCard {
                Text("Liên hệ", style = Bakery.type.h2, modifier = Modifier.padding(bottom = 6.dp))
                BakeryTextField(vm.phone, { vm.phone = it }, label = "Số điện thoại / Zalo", keyboardType = KeyboardType.Phone, maxLength = 15)
                BakeryTextField(vm.address, { vm.address = it }, label = "Địa chỉ tiệm", maxLength = 120)
                BakeryTextField(vm.hours, { vm.hours = it }, label = "Giờ mở cửa", maxLength = 40)
            }
            BakeryCard {
                Text("Thông tin pháp lý", style = Bakery.type.h2, modifier = Modifier.padding(bottom = 6.dp))
                Text("Khách thấy đúng những gì bạn điền. Chỉ điền theo giấy tờ thật, chưa có thì để trống.", style = Bakery.type.muted, color = c.muted)
                BakeryTextField(vm.legalName, { vm.legalName = it }, Modifier.padding(top = 8.dp), label = "Tên đăng ký kinh doanh", maxLength = 100)
                BakeryTextField(vm.ownerName, { vm.ownerName = it }, label = "Người đại diện", maxLength = 60)
                BakeryTextField(vm.businessNo, { vm.businessNo = it }, label = "Mã số hộ kinh doanh / thuế", maxLength = 30)
                BakeryTextField(vm.foodCert, { vm.foodCert = it }, label = "Số giấy an toàn thực phẩm", maxLength = 60)
                BakeryTextField(vm.email, { vm.email = it }, label = "Email liên hệ", keyboardType = KeyboardType.Email, maxLength = 80)
            }
            BakeryCard {
                Text("Giao hàng", style = Bakery.type.h2, modifier = Modifier.padding(bottom = 6.dp))
                BakeryTextField(vm.fee, { vm.fee = it.filter(Char::isDigit) }, label = "Phí giao nội thành (đồng)", keyboardType = KeyboardType.Number, maxLength = 7)
                BakeryTextField(vm.freeFrom, { vm.freeFrom = it.filter(Char::isDigit) }, label = "Miễn phí giao cho đơn từ (đồng)", keyboardType = KeyboardType.Number, maxLength = 9)
            }
            BakeryCard {
                Text("Tài khoản nhận cọc", style = Bakery.type.h2, modifier = Modifier.padding(bottom = 6.dp))
                Text("Khách quét mã QR để chuyển cọc 30%. Để trống thì app ẩn nút chuyển cọc.", style = Bakery.type.muted, color = c.muted)
                ChipGroup(Banks.map { it.first }, Banks.indexOfFirst { it.second == vm.bankBin }, { i -> vm.bankName = Banks[i].first; vm.bankBin = Banks[i].second },
                    Modifier.padding(top = 8.dp))
                BakeryTextField(vm.account, { vm.account = it.filter(Char::isDigit) }, label = "Số tài khoản", keyboardType = KeyboardType.Number, maxLength = 19)
                BakeryTextField(vm.owner, { vm.owner = it }, label = "Tên chủ tài khoản", maxLength = 50)
            }
        }
        Divider()
        Box(Modifier.background(c.surface).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)) {
            PrimaryButton("Lưu cài đặt", { vm.save(onMessage) }, Modifier.fillMaxWidth(), loading = vm.saving)
        }
    }
}

// ======================================================================
// Khách hàng
// ======================================================================
data class CustomerRow(val user: UserProfile, val orders: Int, val spent: Long, val cancelled: Int, val lastOrder: Long)

class CustomersViewModel(private val users: UserAdminRepository, orders: OrderRepository, private val auth: AuthRepository) : ViewModel() {
    val me get() = auth.currentUser.value?.uid
    var query by mutableStateOf("")
    var filter by mutableIntStateOf(0)
    val rows = combine(users.allUsers(), orders.allOrders()) { us, os ->
        val byUser = os.groupBy { it.userId }
        us.map { u ->
            val mine = byUser[u.uid].orEmpty()
            CustomerRow(u, mine.size, mine.filter { it.status == OrderStatus.DONE }.sumOf { it.total },
                mine.count { it.status == OrderStatus.CANCELLED }, mine.maxOfOrNull { it.createdAt } ?: 0)
        }.sortedByDescending { it.spent }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun block(u: UserProfile, onDone: (String) -> Unit) = viewModelScope.launch {
        users.setBlocked(u.uid, !u.blocked).onSuccess { onDone(if (u.blocked) "Đã bỏ chặn ${u.name}" else "Đã chặn ${u.name} đặt hàng") }
            .onFailure { onDone(it.message ?: "Lỗi") }
    }
    fun toggleStaff(u: UserProfile, onDone: (String) -> Unit) = viewModelScope.launch {
        val r = if (u.role == Role.STAFF) Role.CUSTOMER else Role.STAFF
        users.setRole(u.uid, r).onSuccess { onDone("${u.name} giờ là ${r.label.lowercase()}") }.onFailure { onDone(it.message ?: "Lỗi") }
    }
}

@Composable
fun CustomersScreen(onBack: () -> Unit, onMessage: (String) -> Unit) {
    val vm = appViewModel { CustomersViewModel(it.users, it.orders, it.auth) }
    val all by vm.rows.collectAsStateWithLifecycle()
    val c = Bakery.colors
    val q = vm.query.trim().lowercase()
    val shown = all.filter { r ->
        (q.isEmpty() || r.user.name.lowercase().contains(q) || r.user.phone.filter(Char::isDigit).contains(q.filter(Char::isDigit).ifEmpty { "\u0000" }) ||
            r.user.email.lowercase().contains(q)) &&
        when (vm.filter) { 1 -> r.cancelled >= 2 || r.user.blocked; 2 -> r.user.isStaff; else -> true }
    }
    Column(Modifier.fillMaxSize().background(c.surface)) {
        TopNav("Khách hàng", onBack, Modifier.statusBarsPadding(), trailing = { Text("${all.count { it.user.role == Role.CUSTOMER }} khách", style = Bakery.type.muted, color = c.muted) })
        Column(Modifier.padding(horizontal = 18.dp)) {
            BakeryTextField(vm.query, { vm.query = it }, Modifier.padding(top = 10.dp), placeholder = "Tên, số điện thoại, email", leading = Ico.Search, filled = true)
        }
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            FilterTab("Tất cả", all.size, vm.filter == 0) { vm.filter = 0 }
            FilterTab("Cần lưu ý", all.count { it.cancelled >= 2 || it.user.blocked }, vm.filter == 1) { vm.filter = 1 }
            FilterTab("Nhân viên", all.count { it.user.isStaff }, vm.filter == 2) { vm.filter = 2 }
        }
        Divider()
        if (shown.isEmpty()) { EmptyState(Ico.Users, "Không có khách phù hợp"); return }
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(shown, key = { it.user.uid }) { r -> CustomerCard(r, r.user.uid == vm.me, { vm.block(r.user, onMessage) }, { vm.toggleStaff(r.user, onMessage) }) }
        }
    }
}

@Composable
private fun CustomerCard(r: CustomerRow, isMe: Boolean, onBlock: () -> Unit, onStaff: () -> Unit) {
    val c = Bakery.colors
    val u = r.user
    // Chặn và phân quyền là việc hiếm, chạm vào khách mới hiện nút
    var open by remember(u.uid) { mutableStateOf(false) }
    var ask by remember(u.uid) { mutableIntStateOf(0) }
    BakeryCard(onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(u.name.ifBlank { "(chưa có tên)" } + if (u.isGuest) ", khách vãng lai" else "", style = Bakery.type.title)
                Text(listOf(u.phone, u.email).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Chưa có liên hệ" },
                    style = Bakery.type.muted, color = c.muted)
            }
            Text(when { u.blocked -> "Đã chặn"; u.role == Role.ADMIN -> "Quản trị"; u.role == Role.STAFF -> "Nhân viên"; else -> "" }, style = Bakery.type.label, color = if (u.blocked) c.bad else c.text)
        }
        Text("${r.orders} đơn, đã mua ${r.spent.vnd()}" + (if (r.cancelled > 0) ", hủy ${r.cancelled}" else "") +
            (if (r.lastOrder > 0) ", gần nhất ${TimeUtil.receiveLabel(r.lastOrder)}" else ""),
            style = Bakery.type.body.copy(fontSize = 13.sp), color = if (r.cancelled >= 2) c.bad else c.text, modifier = Modifier.padding(top = 6.dp))
        if (open && !isMe && u.role != Role.ADMIN) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton(if (u.blocked) "Bỏ chặn" else "Chặn đặt hàng", { ask = 1 })
            if (!u.isGuest) SoftButton(if (u.role == Role.STAFF) "Thôi làm nhân viên" else "Đặt làm nhân viên", { ask = 2 }, icon = Ico.User)
        }
        val who = u.name.ifBlank { "khách này" }
        if (ask == 1) FormDialog(if (u.blocked) "Bỏ chặn $who?" else "Chặn $who đặt hàng?", if (u.blocked) "Khách đặt đơn và nhắn tiệm lại được ngay."
            else "Khách vẫn xem được thực đơn nhưng không đặt đơn mới và không nhắn vào mục Liên hệ được. Đơn đang có vẫn làm tiếp.", if (u.blocked) "Bỏ chặn" else "Chặn", true, { ask = 0 }, { ask = 0; onBlock() }) {}
        if (ask == 2) FormDialog(if (u.role == Role.STAFF) "Thôi để $who làm nhân viên?" else "Đặt $who làm nhân viên?", if (u.role == Role.STAFF) "Người này trở lại là khách, không còn xem được đơn của người khác."
            else "Nhân viên xem mọi đơn, số điện thoại và địa chỉ của khách, trả lời khách và ghi nhận tiền. Không hoàn tiền, không sửa thực đơn và cài đặt.", "Đồng ý", true, { ask = 0 }, { ask = 0; onStaff() }) {}
    }
}

// ======================================================================
// Voucher theo mã
// ======================================================================
class CampaignsViewModel(private val repo: CampaignRepository) : ViewModel() {
    val list = repo.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    var code by mutableStateOf(""); var title by mutableStateOf(""); var kind by mutableIntStateOf(1)
    var value by mutableStateOf(""); var minOrder by mutableStateOf("0"); var maxOff by mutableStateOf("0"); var days by mutableStateOf("30")
    var adding by mutableStateOf(false)

    fun create(onDone: (String) -> Unit) {
        val k = listOf(VoucherKind.PERCENT, VoucherKind.AMOUNT, VoucherKind.FREESHIP)[kind]
        val v = value.toLongOrNull() ?: 0; val min = minOrder.toLongOrNull() ?: 0; val mx = maxOff.toLongOrNull() ?: 0; val d = days.toLongOrNull() ?: 0
        val cd = code.trim().uppercase()
        // Giới hạn để tổng ưu đãi luôn nằm trong trần giảm giá của luật Firestore
        when {
            !cd.matches(Regex("[A-Z0-9]{4,16}")) -> { onDone("Mã gồm 4–16 chữ cái hoặc số, không dấu"); return }
            title.isBlank() -> { onDone("Nhập tên voucher"); return }
            k == VoucherKind.PERCENT && v !in 1..50 -> { onDone("Giảm theo phần trăm: 1–50%"); return }
            k == VoucherKind.AMOUNT && v !in 1_000..150_000 -> { onDone("Giảm theo tiền: 1.000–150.000đ"); return }
        }
        val detail = buildString {
            append(when (k) { VoucherKind.PERCENT -> "Giảm $v%" + (if (mx > 0) ", tối đa ${mx.vnd()}" else ""); VoucherKind.AMOUNT -> "Giảm ${v.vnd()}"; else -> "Miễn phí giao" })
            if (min > 0) append(" · đơn từ ${min.vnd()}")
        }
        viewModelScope.launch {
            repo.save(Campaign(cd, title.trim(), detail, k, if (k == VoucherKind.FREESHIP) 0 else v, mx, min,
                if (d > 0) TimeUtil.now() + d * 86_400_000 else 0))
                .onSuccess { onDone("Đã tạo mã $cd"); adding = false; code = ""; title = ""; value = "" }.onFailure { onDone(it.message ?: "Lỗi") }
        }
    }
    fun toggle(c: Campaign) = viewModelScope.launch { repo.save(c.copy(active = !c.active)) }
    fun delete(c: Campaign, onDone: (String) -> Unit) = viewModelScope.launch { repo.delete(c.code).onSuccess { onDone("Đã xoá mã ${c.code}") } }
}

@Composable
fun CampaignsScreen(onBack: () -> Unit, onMessage: (String) -> Unit) {
    val vm = appViewModel { CampaignsViewModel(it.campaigns) }
    var drop by remember { mutableStateOf<Campaign?>(null) }
    drop?.let { d -> FormDialog("Xoá mã ${d.code}?", "Khách không nhập mã này được nữa. Ai đã nhận vào ví thì vẫn dùng được.", "Xoá mã", true, { drop = null }, { drop = null; vm.delete(d, onMessage) }) {} }
    val list by vm.list.collectAsStateWithLifecycle()
    val c = Bakery.colors
    Column(Modifier.fillMaxSize().background(c.surface).imePadding()) {
        TopNav("Voucher theo mã", onBack, Modifier.statusBarsPadding(), trailing = { if (!vm.adding) TextLink("+ Tạo mã", { vm.adding = true }) })
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (vm.adding) item {
                BakeryCard {
                    Text("Mã mới", style = Bakery.type.h2, modifier = Modifier.padding(bottom = 6.dp))
                    BakeryTextField(vm.code, { vm.code = it.uppercase() }, label = "Mã khách nhập", placeholder = "NOEL2026", maxLength = 16)
                    BakeryTextField(vm.title, { vm.title = it }, label = "Tên voucher", placeholder = "Noel giảm 30.000đ", maxLength = 40)
                    ChipGroup(listOf("Giảm %", "Giảm tiền", "Miễn phí giao"), vm.kind, { vm.kind = it }, Modifier.padding(vertical = 6.dp))
                    if (vm.kind != 2) BakeryTextField(vm.value, { vm.value = it.filter(Char::isDigit) }, label = if (vm.kind == 0) "Số phần trăm (1–50)" else "Số tiền giảm (đồng)",
                        keyboardType = KeyboardType.Number, maxLength = 7)
                    if (vm.kind == 0) BakeryTextField(vm.maxOff, { vm.maxOff = it.filter(Char::isDigit) }, label = "Giảm tối đa (đồng, 0 = không giới hạn)", keyboardType = KeyboardType.Number, maxLength = 7)
                    BakeryTextField(vm.minOrder, { vm.minOrder = it.filter(Char::isDigit) }, label = "Đơn tối thiểu (đồng)", keyboardType = KeyboardType.Number, maxLength = 8)
                    BakeryTextField(vm.days, { vm.days = it.filter(Char::isDigit) }, label = "Hiệu lực (ngày, 0 = không hết hạn)", keyboardType = KeyboardType.Number, maxLength = 3)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineButton("Huỷ", { vm.adding = false }, Modifier.weight(1f), small = true)
                        PrimaryButton("Tạo mã", { vm.create(onMessage) }, Modifier.weight(1f), small = true)
                    }
                }
            }
            if (list.isEmpty() && !vm.adding) item { EmptyState(Ico.Tag, "Chưa có mã nào.\nTạo mã để khách nhập trong mục Ưu đãi.") }
            items(list, key = { it.code }) { cp ->
                val expired = cp.expiresAt in 1 until TimeUtil.now()
                BakeryCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(cp.code, style = Bakery.type.title.copy(letterSpacing = 1.sp))
                            Text(cp.title, style = Bakery.type.body)
                            Text(cp.detail + if (cp.expiresAt > 0) " · đến ${TimeUtil.receiveLabel(cp.expiresAt)}" else "", style = Bakery.type.muted, color = c.muted)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Switch(cp.active && !expired, { vm.toggle(cp) }, enabled = !expired, colors = SwitchDefaults.colors(checkedThumbColor = c.onPrimary,
                                checkedTrackColor = c.primary, uncheckedTrackColor = c.soft, uncheckedBorderColor = c.border))
                            Text(when { expired -> "Hết hạn"; cp.active -> "Đang chạy"; else -> "Tạm dừng" }, style = Bakery.type.muted.copy(fontSize = 12.sp), color = c.muted)
                        }
                    }
                    TextLink("Xoá mã", { drop = cp }, Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

// ======================================================================
// Đánh giá
// ======================================================================
class ReviewsAdminViewModel(private val repo: ReviewRepository, catalog: CatalogRepository) : ViewModel() {
    val list = combine(repo.all(), catalog.products) { rs, ps -> rs.map { r -> r to r.productIds.mapNotNull { id -> ps.firstOrNull { it.id == id }?.name } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun toggle(r: Review) = viewModelScope.launch { repo.setHidden(r.orderId, !r.hidden) }
}

@Composable
fun ReviewsAdminScreen(onBack: () -> Unit) {
    val vm = appViewModel { ReviewsAdminViewModel(it.reviews, it.catalog) }
    val list by vm.list.collectAsStateWithLifecycle()
    val c = Bakery.colors
    val avg = list.filterNot { it.first.hidden }.map { it.first.stars }.average().takeIf { !it.isNaN() }
    Column(Modifier.fillMaxSize().background(c.surface)) {
        TopNav("Đánh giá của khách", onBack, Modifier.statusBarsPadding(), trailing = { if (avg != null) Text("★ %.1f · %d".format(avg, list.size), style = Bakery.type.muted, color = c.muted) })
        if (list.isEmpty()) { EmptyState(Ico.Star, "Chưa có đánh giá.\nKhách đánh giá được sau khi đơn hoàn thành."); return }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(list, key = { it.first.orderId }) { (r, names) ->
                BakeryCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("★".repeat(r.stars) + "☆".repeat(5 - r.stars), color = c.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text("${r.name}, #${r.orderId}", style = Bakery.type.muted, color = c.muted)
                    }
                    if (names.isNotEmpty()) Text(names.joinToString(", "), style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 2.dp))
                    if (r.comment.isNotBlank()) Text(r.comment, style = Bakery.type.body, color = if (r.hidden) c.muted else c.text, modifier = Modifier.padding(top = 6.dp))
                    TextLink(if (r.hidden) "Hiện lại" else "Ẩn đánh giá này", { vm.toggle(r) }, Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}
