package vn.nguyenbao.bakery.ui.cart

import androidx.compose.ui.draw.alpha
import vn.nguyenbao.bakery.ui.promo.actionColor
import vn.nguyenbao.bakery.ui.promo.style
import vn.nguyenbao.bakery.ui.promo.VoucherAction
import vn.nguyenbao.bakery.ui.promo.VoucherCard
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.local.CartRepository
import vn.nguyenbao.bakery.domain.model.CartItem
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.OrderLine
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
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes
import vn.nguyenbao.bakery.util.TimeUtil

data class CartLine(val item: CartItem, val product: Product, val unitPrice: Long) {
    val total get() = unitPrice * item.quantity
    val optionText: String get() = buildList {
        add(if (product.sized) ShopConfig.sizes[item.sizeIndex].label + " · " + ShopConfig.flavors[item.flavorIndex] else product.unit)
        item.addonIds.forEach { id -> ShopConfig.addons.firstOrNull { it.id == id }?.let {
            add(if (id == "candle" && item.candleNumber.isNotBlank()) "${it.label} ${item.candleNumber}" else it.label) } }
    }.joinToString(" · ")
}

/** Hoá đơn của giỏ: tiền bánh, phí giao và từng khoản giảm. */
data class Bill(val sub: Long, val ship: Long, val early: Long, val combo: Long, val voucher: Long, val voucherPicked: Voucher?) {
    val discount get() = early + combo + voucher
    val total get() = (sub + ship - discount).coerceAtLeast(0)
}

@Composable
fun CartScreen(onBrowse: () -> Unit, onPlaced: (String) -> Unit, contentPadding: PaddingValues) {
    val vm = appViewModel { CartViewModel(it.cart, it.catalog, it.orders, it.auth, it.promos) }
    val lines by vm.lines.collectAsStateWithLifecycle()
    val c = Bakery.colors
    val wallet by vm.wallet.collectAsStateWithLifecycle()
    val bill = vm.bill(lines, wallet)
    val sub = bill.sub
    val ship = bill.ship
    val total = bill.total
    var pickVoucher by remember { mutableStateOf(false) }
    if (pickVoucher) VoucherPicker(wallet, sub - bill.early - bill.combo, ship, vm.voucherId, { vm.voucherId = it; pickVoucher = false }, { pickVoucher = false })

    Column(Modifier.fillMaxSize().background(c.background)) {
        TopNav("Giỏ hàng", modifier = Modifier.padding(top = contentPadding.calculateTopPadding()), trailing = { Text("${lines.sumOf { it.item.quantity }} món", style = Bakery.type.muted, color = c.muted) })
        if (lines.isEmpty()) {
            EmptyState(Ico.Cart, "Giỏ hàng đang trống", "Xem thực đơn", onBrowse)
            return
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { FreeShipProgress(sub, vm.delivery) }
            itemsIndexed(lines, key = { _, l -> l.item.key }) { i, l ->
                Box(Modifier.appearIn(i)) { CartRow(l, { vm.changeQty(l.item.key, it) }, { vm.remove(l.item.key) }) }
            }
            item {
                FieldLabel("Hình thức nhận")
                OptionList(listOf(
                    OptionItem(DeliveryMethod.SHIP.name, "Giao tận nơi", "Nội thành Thái Nguyên · miễn phí từ ${ShopConfig.FREE_SHIP_FROM.vnd()}",
                        if (sub >= ShopConfig.FREE_SHIP_FROM) "Miễn phí" else ShopConfig.SHIPPING_FEE.vnd(), Ico.Truck),
                    OptionItem(DeliveryMethod.PICKUP.name, "Nhận tại tiệm", ShopConfig.SHOP_ADDRESS, "Miễn phí", Ico.Store),
                ), vm.delivery.name) { vm.delivery = DeliveryMethod.valueOf(it) }
                if (vm.delivery == DeliveryMethod.SHIP) BakeryTextField(vm.address, { vm.address = it }, Modifier.padding(top = 10.dp),
                    label = "Địa chỉ giao", placeholder = "Số nhà, đường, phường")
            }
            item {
                FieldLabel("Thời gian nhận")
                ChipGroup(vm.slots.map(TimeUtil::receiveLabel), vm.slot, { vm.slot = it })
                Text("Tiệm giao trong 2 giờ quanh TP Thái Nguyên (mẻ đầu ra lò 5 giờ sáng).", style = Bakery.type.muted.copy(fontSize = 12.sp),
                    color = Bakery.colors.muted, modifier = Modifier.padding(top = 6.dp))
            }
            item {
                FieldLabel("Thanh toán")
                OptionList(listOf(
                    OptionItem(PaymentMethod.COD.name, "Thanh toán khi nhận bánh", "Tiền mặt hoặc chuyển khoản khi nhận", icon = Ico.Wallet),
                    OptionItem(PaymentMethod.DEPOSIT.name, "Đặt cọc 30%", "Chuyển khoản ${Pricing.deposit(total).vnd()} để tiệm giữ lịch", icon = Ico.Money),
                ), vm.payment.name) { vm.payment = PaymentMethod.valueOf(it) }
            }
            item { BakeryTextField(vm.note, { vm.note = it }, label = "Ghi chú", placeholder = "Ví dụ: gọi trước khi giao", maxLength = 200) }
            item {
                BakeryCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        KeyValue("Tạm tính", sub.vnd())
                        KeyValue("Phí giao hàng", if (ship > 0) ship.vnd() else "Miễn phí")
                        if (bill.early > 0) KeyValue("Đặt sớm Noel (−5%)", "−" + bill.early.vnd())
                        if (bill.combo > 0) KeyValue("Combo Noel", "−" + bill.combo.vnd())
                        // Chọn voucher trong ví
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { pickVoucher = true }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            BIcon(Ico.Tag, size = 16.dp, tint = c.accentInk)
                            Text(bill.voucherPicked?.title ?: if (wallet.isEmpty()) "  Chưa có voucher" else "  Chọn voucher (${wallet.size})",
                                style = Bakery.type.body, color = if (bill.voucherPicked != null) c.text else c.accentInk, modifier = Modifier.weight(1f).padding(start = 6.dp))
                            if (bill.voucher > 0) Text("−" + bill.voucher.vnd(), style = Bakery.type.body, color = c.ok)
                            else Text("›", style = Bakery.type.title, color = c.muted)
                        }
                        Divider()
                        KeyValue("Tổng cộng", total.vnd(), emphasize = true)
                    }
                }
            }
            vm.error?.let { e -> item { Text(e, color = c.bad, style = Bakery.type.body) } }
        }
        ActionBar(Modifier.padding(bottom = contentPadding.calculateBottomPadding())) {
            Column { Text("Tổng cộng", style = Bakery.type.muted, color = c.muted); Price(total, 17f) }
            PrimaryButton("Đặt hàng", { vm.checkout(lines, onPlaced) }, Modifier.weight(1f), loading = vm.placing)
        }
    }
}

/** Hộp chọn voucher: hiện số tiền giảm của từng voucher với giỏ hiện tại. */
@Composable
private fun VoucherPicker(wallet: List<Voucher>, base: Long, ship: Long, current: String?,
                          onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    val c = Bakery.colors
    AlertDialog(onDismissRequest = onDismiss, containerColor = c.surface,
        title = { Text("Chọn voucher", style = Bakery.type.h2) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (wallet.isEmpty()) Text("Ví đang trống. Vào mục Ưu đãi để nhận voucher.", style = Bakery.type.body, color = c.muted)
                wallet.forEach { v ->
                    val off = Promos.voucherOff(v, base, ship)
                    val on = v.id == current
                    // Voucher đúng kiểu như trong ví; chưa đủ điều kiện thì mờ đi
                    Box(Modifier.alpha(if (off > 0) 1f else .45f)) {
                        VoucherCard(v) {
                            if (off > 0) VoucherAction(if (on) "Đang dùng · −" + off.vnd() else "Dùng · −" + off.vnd(), v.style().actionColor()) { onPick(v.id) }
                            else Text("Chưa đủ điều kiện", style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.muted)
                        }
                    }
                }
            }
        },
        confirmButton = { TextLink("Không dùng", { onPick(null) }) },
    )
}

@Composable
private fun CartRow(l: CartLine, onQty: (Int) -> Unit, onRemove: () -> Unit) {
    val c = Bakery.colors
    BakeryCard(padding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            ProductImage(l.product, Modifier.width(72.dp).height(72.dp).clip(BakeryShapes.thumb))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(l.product.name, style = Bakery.type.title, modifier = Modifier.weight(1f))
                    Box(Modifier.clip(CircleShape).clickable(onClickLabel = "Xóa", onClick = onRemove).padding(4.dp)) {
                        BIcon(Ico.Trash, size = 18.dp, tint = c.muted, contentDescription = "Xóa ${l.product.name}")
                    }
                }
                Text(l.optionText + if (l.item.cakeText.isNotBlank()) " · “${l.item.cakeText}”" else "",
                    style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                if (!l.product.available) Text("Đã ngừng bán", style = Bakery.type.label, color = c.bad, modifier = Modifier.padding(bottom = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Price(l.total) }
                    Spacer(Modifier.width(8.dp))
                    Stepper(l.item.quantity, { onQty(-1) }, { onQty(1) }, small = true)
                }
            }
        }
    }
}

/** Thanh tiến độ miễn phí giao hàng: khuyến khích khách thêm món (kiểu các app bán hàng). */
@Composable
private fun FreeShipProgress(subtotal: Long, delivery: DeliveryMethod) {
    if (delivery != DeliveryMethod.SHIP) return
    val c = Bakery.colors
    val left = ShopConfig.FREE_SHIP_FROM - subtotal
    val p by animateFloatAsState((subtotal.toFloat() / ShopConfig.FREE_SHIP_FROM).coerceIn(0f, 1f), label = "ship")
    Column(Modifier.fillMaxWidth().clip(BakeryShapes.card).background(if (left <= 0) c.okSoft else c.accentSoft).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BIcon(Ico.Truck, size = 18.dp, tint = if (left <= 0) c.ok else c.accentInk)
            Spacer(Modifier.width(8.dp))
            Text(if (left <= 0) "Đơn của bạn được miễn phí giao hàng" else "Thêm ${left.vnd()} để được miễn phí giao",
                style = Bakery.type.label, color = if (left <= 0) c.ok else c.accentInk)
        }
        // Xe đạp chở bánh chạy theo thanh: cho thấy còn bao xa thì được miễn phí giao
        BoxWithConstraints(Modifier.padding(top = 4.dp).fillMaxWidth().height(30.dp)) {
            val track = maxWidth
            Box(Modifier.align(Alignment.BottomStart).padding(bottom = 4.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.surface)) {
                Box(Modifier.fillMaxWidth(p).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (left <= 0) c.ok else c.accent))
            }
            Image(painterResource(vn.nguyenbao.bakery.R.drawable.deco_bike), null,
                Modifier.offset(x = ((track - 34.dp) * p).coerceAtLeast(0.dp)).size(34.dp, 26.dp))
        }
    }
}
