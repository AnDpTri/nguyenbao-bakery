package vn.nguyenbao.bakery.ui.cart

import vn.nguyenbao.bakery.ui.orders.BriefState
import vn.nguyenbao.bakery.domain.model.needsTalk
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.model.SavedAddress

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.local.CartRepository
import vn.nguyenbao.bakery.domain.model.CartItem
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.OrderLine
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.PaymentMethod
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.domain.model.Voucher
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.domain.repository.NewOrder
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.domain.repository.PromoRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.ActionBar
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.FieldLabel
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OptionItem
import vn.nguyenbao.bakery.ui.components.OptionList
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.ProductImage
import vn.nguyenbao.bakery.ui.components.Stepper
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.season.Season
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes
import vn.nguyenbao.bakery.util.TimeUtil

class CartViewModel(
    private val cart: CartRepository, catalog: CatalogRepository, private val orders: OrderRepository, private val auth: AuthRepository,
    private val promos: PromoRepository,
) : ViewModel() {
    private val christmas = Season.offer() == Season.CHRISTMAS
    @OptIn(ExperimentalCoroutinesApi::class)
    private val myOrders = auth.currentUser.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else orders.ordersOf(u.uid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    /** Voucher dùng được trong ví (gồm cả phần thưởng tích dấu, sinh nhật, giới thiệu) */
    val wallet = combine(promos.profile, promos.credits, myOrders) { p, cr, os ->
        Promos.wallet(p, os.count { it.status == OrderStatus.DONE }, cr, TimeUtil.today())
            .filter { it.usable(TimeUtil.now()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    var voucherId by mutableStateOf<String?>(null)

    fun bill(lines: List<CartLine>, wallet: List<Voucher>): Bill {
        val P = Promos
        val sub = subtotal(lines)
        // Bánh kem chưa có giá nên chưa tính được khoản giảm: ghi ưu đãi vào yêu cầu, tiệm trừ khi báo giá
        if (asks(lines)) return Bill(0, 0, 0, 0, 0, wallet.firstOrNull { it.id == voucherId })
        val ship = Pricing.shipping(sub, delivery)
        val early = P.earlyBirdOff(sub, lines.any { it.product.sized }, christmas, slots.getOrElse(slot) { 0L }, TimeUtil.now())
        val combo = P.comboOff(lines.filter { it.product.sized && "card" in it.item.addonIds && "candle" in it.item.addonIds }.sumOf { it.item.quantity }, christmas)
        val v = wallet.firstOrNull { it.id == voucherId }
        val off = v?.let { P.voucherOff(it, (sub - early - combo).coerceAtLeast(0), ship) } ?: 0
        return Bill(sub, ship, early, combo, off, v?.takeIf { off > 0 })
    }
    /** Yêu cầu bánh kem có được ưu đãi Noel không (số tiền do tiệm trừ trong phiếu chốt) */
    private fun askPromo(lines: List<CartLine>, which: String): Boolean = asks(lines) && lines.filter { it.product.sized }.let { cakes ->
        if (which == "early") Promos.earlyBirdOff(1_000_000, cakes.isNotEmpty(), christmas, slots.getOrElse(slot) { 0L }, TimeUtil.now()) > 0
        else Promos.comboOff(cakes.filter { "card" in it.item.addonIds && "candle" in it.item.addonIds }.sumOf { it.item.quantity }, christmas) > 0
    }
    val lines = combine(cart.items, catalog.products) { items, products ->
        items.mapNotNull { it -> products.firstOrNull { p -> p.id == it.productId }?.let { p -> CartLine(it, p, Pricing.unitPrice(p, it.sizeIndex, it.addonIds)) } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Giao/nhận và địa chỉ lấy theo lựa chọn ở đầu trang chủ, sửa ở đây cũng cập nhật ngược lại
    private var _delivery by mutableStateOf(cart.delivery.value)
    var delivery: DeliveryMethod
        get() = _delivery
        set(v) { _delivery = v; cart.setDelivery(v) }
    /** Sổ địa chỉ của khách (địa chỉ đầu là mặc định) */
    val savedAddresses get() = auth.currentUser.value?.addresses.orEmpty()
    private var _address by mutableStateOf(cart.address.value.ifBlank {
        savedAddresses.firstOrNull()?.address ?: auth.currentUser.value?.address.orEmpty()
    })
    var address: String
        get() = _address
        set(v) { _address = v; cart.setAddress(v) }
    /** Khung giờ nhận, tính theo món cần đặt trước lâu nhất trong giỏ */
    var slots by mutableStateOf(TimeUtil.pickupSlots()); private set
    var slot by mutableIntStateOf(0)
    var leadHours by mutableIntStateOf(2); private set
    init {
        viewModelScope.launch { lines.collect { l -> refreshSlots(l.maxOfOrNull { it.product.leadHours } ?: 0) } }
    }
    private fun refreshSlots(lead: Int) {
        val chosen = slots.getOrNull(slot)
        leadHours = maxOf(lead, 2); slots = TimeUtil.pickupSlots(leadHours = leadHours)
        slot = slots.indexOf(chosen).coerceAtLeast(0)
    }
    /** Khách cho tiệm nhắn nhắc dịp này năm sau; chỉ hỏi khi chưa bật */
    var remind by mutableStateOf(false)
    val canAskRemind get() = auth.currentUser.value?.let { !it.remindOk && !it.isGuest } ?: false
    /** Giỏ có bánh kem: gửi yêu cầu để trao đổi, chưa phải mua */
    fun asks(lines: List<CartLine>) = lines.any { it.product.needsTalk }
    val brief = BriefState()
    var payment by mutableStateOf(PaymentMethod.COD)
    var note by mutableStateOf("")
    var placing by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    fun clearError() { error = null }

    fun changeQty(key: String, d: Int) = cart.changeQuantity(key, d)
    fun remove(key: String) = cart.remove(key)

    fun subtotal(lines: List<CartLine>) = lines.sumOf { it.total }

    /** Lưu địa chỉ vừa gõ vào sổ địa chỉ khi đặt xong */
    var saveNewAddress by mutableStateOf(true)
    /** Người nhận và số điện thoại: bắt buộc khi hồ sơ chưa có số (ví dụ đang dùng chế độ khách) */
    val needsContact get() = auth.currentUser.value?.phone.isNullOrBlank()
    var contactName by mutableStateOf(auth.currentUser.value?.name?.takeIf { it != "Khách" }.orEmpty())
    var contactPhone by mutableStateOf("")

    fun pickAddress(a: SavedAddress) {
        address = a.address
        if (needsContact) { if (a.receiver.isNotBlank()) contactName = a.receiver; if (a.phone.isNotBlank()) contactPhone = a.phone }
    }

    /** Kiểm tra đủ thông tin chưa, đủ thì mới mở bảng xem lại đơn */
    fun check(lines: List<CartLine>): Boolean {
        val profile = auth.currentUser.value ?: return false
        error = problem(profile, lines)
        return error == null
    }

    private fun problem(profile: UserProfile, lines: List<CartLine>): String? {
        if (profile.blocked) return "Tài khoản đang tạm khoá đặt hàng. Bạn gọi tiệm ${Shop.settings.phone} để được hỗ trợ."
        if (!Shop.settings.acceptingOrders) return Shop.settings.notice.ifBlank { "Tiệm đang tạm ngừng nhận đơn, bạn quay lại sau nhé." }
        if (lines.size > MAX_LINES) return "Mỗi đơn tối đa $MAX_LINES món khác nhau, bạn tách thành hai đơn giúp tiệm."
        if (needsContact && (contactName.trim().length < 2 || contactPhone.filter(Char::isDigit).length < 9)) return "Nhập tên và số điện thoại người nhận để tiệm gọi khi giao bánh."
        if (lines.isEmpty()) return "Giỏ hàng đang trống."
        if (lines.any { !it.product.available }) return "Giỏ có món tạm hết hoặc đã ngừng bán. Bạn xóa món đó để tiếp tục đặt hàng."
        if (delivery == DeliveryMethod.SHIP && address.trim().length < 6) return "Nhập địa chỉ giao bánh."
        if (asks(lines)) brief.problem?.let { return it }
        val late = slots[slot] < TimeUtil.now() + leadHours * 3_600_000L
        if (late) { refreshSlots(leadHours); return "Giờ nhận vừa chọn không còn kịp làm, bạn chọn lại giờ nhé." }
        return null
    }

    fun checkout(lines: List<CartLine>, onDone: (String) -> Unit) {
        val profile = auth.currentUser.value ?: return
        if (!check(lines)) return
        val user = if (needsContact) profile.copy(name = contactName.trim(), phone = contactPhone.trim()) else profile
        val b = bill(lines, wallet.value)
        val sub = b.sub
        val firstOrder = myOrders.value.isEmpty()
        val promoNote = listOfNotNull(b.voucherPicked?.let { "Voucher: ${it.title}" }, "Đặt sớm Noel".takeIf { b.early > 0 || askPromo(lines, "early") }, "Combo Noel".takeIf { b.combo > 0 || askPromo(lines, "combo") })
            .joinToString(" · ")
        placing = true
        viewModelScope.launch {
            orders.placeOrder(user, NewOrder(
                lines = lines.map { OrderLine(it.product.id, it.product.name, it.optionText, it.item.quantity, it.unitPrice, it.item.cakeText,
                    if (it.product.sized) it.item.sizeIndex else 0, it.item.addonIds) },
                subtotal = sub, shippingFee = b.ship, discount = b.discount, promoNote = promoNote, delivery = delivery,
                address = if (delivery == DeliveryMethod.SHIP) address.trim() else Shop.settings.address,
                brief = if (asks(lines)) brief.toBrief() else null,
                payment = payment, receiveAt = slots[slot], note = note.trim(), imageKey = lines.first().product.imageKey,
            )).onSuccess { id ->
                // lần sau khỏi gõ lại: lưu số điện thoại vào hồ sơ, địa chỉ mới vào sổ địa chỉ
                if (needsContact) auth.updateProfile(user.name, user.phone, profile.address)
                if (delivery == DeliveryMethod.SHIP && saveNewAddress && savedAddresses.none { it.address.equals(address.trim(), true) })
                    auth.saveAddresses(savedAddresses + SavedAddress(if (savedAddresses.isEmpty()) "Nhà" else "Khác", user.name, user.phone, address.trim()))
                if (remind) auth.setRemindOk(true)
                cart.clear(); voucherId = null
                b.voucherPicked?.let { promos.markUsed(it, TimeUtil.today().year) }
                if (firstOrder) promos.recordFirstOrder(user, id)
                onDone(id)
            }.onFailure { error = it.message }
            placing = false
        }
    }
}

/** Số dòng món tối đa trong một đơn (luật Firestore kiểm giá từng dòng, giới hạn số lần đọc) */
const val MAX_LINES = 6
