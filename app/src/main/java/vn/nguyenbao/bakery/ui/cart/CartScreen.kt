package vn.nguyenbao.bakery.ui.cart

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.nguyenbao.bakery.domain.model.ASK_PRICE
import vn.nguyenbao.bakery.domain.model.CartItem
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.PaymentMethod
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.domain.model.Voucher
import vn.nguyenbao.bakery.domain.model.needsTalk
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.ActionBar
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.CakeThumb
import vn.nguyenbao.bakery.ui.components.Chip
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.PhotoEmpty
import vn.nguyenbao.bakery.ui.components.PickTile
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.PriceLabel
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SectionCard
import vn.nguyenbao.bakery.ui.components.Stepper
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.orders.BriefForm
import vn.nguyenbao.bakery.ui.orders.FormDialog
import vn.nguyenbao.bakery.ui.promo.VoucherAction
import vn.nguyenbao.bakery.ui.promo.VoucherCard
import vn.nguyenbao.bakery.ui.promo.actionColor
import vn.nguyenbao.bakery.ui.promo.style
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
fun CartScreen(onBrowse: () -> Unit, onPlaced: (String) -> Unit, onPolicy: (String) -> Unit, contentPadding: PaddingValues) {
    val vm = appViewModel { CartViewModel(it.cart, it.catalog, it.orders, it.auth, it.promos) }
    val lines by vm.lines.collectAsStateWithLifecycle()
    val c = Bakery.colors
    val wallet by vm.wallet.collectAsStateWithLifecycle()
    val bill = vm.bill(lines, wallet)
    val sub = bill.sub
    val ship = bill.ship
    val total = bill.total
    val asks = vm.asks(lines)
    var pickVoucher by remember { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(vm.address.isBlank()) }
    // Giữ qua lúc khách mở chính sách rồi quay lại
    var review by rememberSaveable { mutableStateOf(false) }
    if (review && lines.isNotEmpty()) ReviewOrderDialog(vm, lines, bill, onPolicy, { review = false }) { vm.checkout(lines) { id -> review = false; onPlaced(id) } }
    if (pickVoucher) VoucherPicker(wallet, sub - bill.early - bill.combo, ship, vm.voucherId, { vm.voucherId = it; pickVoucher = false }, { pickVoucher = false })

    Column(Modifier.fillMaxSize().background(c.background)) {
        TopNav("Giỏ hàng", modifier = Modifier.padding(top = contentPadding.calculateTopPadding()), trailing = { Text("${lines.sumOf { it.item.quantity }} món", style = Bakery.type.muted, color = c.muted) })
        if (lines.isEmpty()) {
            PhotoEmpty("brioche", "Giỏ hàng còn trống", "Bánh mì, bánh mặn đặt sớm nhất trước 2 giờ là có.", "Xem tủ bánh", onBrowse)
            return
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (asks) item {
                BakeryCard(background = c.accentSoft) {
                    Text("Bánh kem cần trao đổi trước", style = Bakery.type.title)
                    Text("Bạn gửi yêu cầu, tiệm liên lạc để hỏi thêm rồi gửi phiếu chốt. Bạn đồng ý phiếu thì mới đặt cọc. Gửi yêu cầu chưa phải là mua.",
                        style = Bakery.type.body, modifier = Modifier.padding(top = 4.dp))
                }
            }
            item { FreeShipProgress(sub, vm.delivery) }
            itemsIndexed(lines, key = { _, l -> l.item.key }) { i, l ->
                Box(Modifier.appearIn(i)) { CartRow(l, { vm.changeQty(l.item.key, it) }, { vm.remove(l.item.key) }) }
            }
            item {
                Heading("Nhận bánh thế nào?")
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PickTile(Ico.Truck, "Giao tận nơi", if (sub >= Shop.settings.freeShipFrom) "Miễn phí" else Shop.settings.shippingFee.vnd(), vm.delivery == DeliveryMethod.SHIP) { vm.delivery = DeliveryMethod.SHIP }
                    PickTile(Ico.Store, "Tới tiệm lấy", "Miễn phí", vm.delivery == DeliveryMethod.PICKUP) { vm.delivery = DeliveryMethod.PICKUP }
                }
                if (vm.delivery == DeliveryMethod.PICKUP) Text(Shop.settings.address, style = Bakery.type.body, color = c.muted, modifier = Modifier.padding(top = 10.dp))
                // Đã có địa chỉ thì gọn một dòng, bấm Đổi mới mở ô nhập
                if (vm.delivery == DeliveryMethod.SHIP && !editing && vm.address.isNotBlank()) Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    BIcon(Ico.Truck, size = 20.dp, tint = c.accentInk)
                    Text(vm.address, style = Bakery.type.title, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                    TextLink("Đổi", { editing = true })
                } else if (vm.delivery == DeliveryMethod.SHIP) {
                    // Địa chỉ đã lưu: chạm để điền; gõ địa chỉ mới thì có thể lưu luôn vào sổ
                    val saved = vm.savedAddresses
                    if (saved.isNotEmpty()) Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        saved.forEach { a -> Chip(a.label + " · " + a.address.take(22) + if (a.address.length > 22) "…" else "",
                            selected = vm.address.trim().equals(a.address, true), onClick = { vm.pickAddress(a) }) }
                    }
                    BakeryTextField(vm.address, { vm.address = it }, Modifier.padding(top = 10.dp),
                        label = "Địa chỉ giao", placeholder = "Số nhà, đường, phường")
                    if (vm.address.isNotBlank() && saved.none { it.address.equals(vm.address.trim(), true) })
                        Row(Modifier.clickable { vm.saveNewAddress = !vm.saveNewAddress }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(vm.saveNewAddress, { vm.saveNewAddress = it })
                            Text("Lưu vào sổ địa chỉ", style = Bakery.type.body)
                        }
                }
                // Chưa có số điện thoại trong hồ sơ (chế độ khách): hỏi người nhận để tiệm liên hệ
                if (vm.needsContact) {
                    BakeryTextField(vm.contactName, { vm.contactName = it }, Modifier.padding(top = 6.dp), label = "Tên người nhận", maxLength = 50)
                    BakeryTextField(vm.contactPhone, { vm.contactPhone = it }, label = "Số điện thoại", keyboardType = KeyboardType.Phone, maxLength = 15)
                }
            }
            item {
                Heading("Lúc nào?")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { vm.slots.forEachIndexed { i, t -> Chip(TimeUtil.receiveLabel(t).replace(" · ", ", "), i == vm.slot, { vm.slot = i }) } }
                Text((if (vm.leadHours > 2) "Giỏ có món cần đặt trước ${vm.leadHours} giờ. " else "") + if (asks) "Giờ này sẽ được chốt trong phiếu." else "Giờ nhận chắc chắn sau khi tiệm xác nhận đơn.", style = Bakery.type.muted.copy(fontSize = 12.sp),
                    color = Bakery.colors.muted, modifier = Modifier.padding(top = 6.dp))
            }
            if (asks) item { SectionCard("Kể cho tiệm về dịp này") { BriefForm(vm.brief) } }
            if (!asks) item {
                Heading("Trả tiền")
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PickTile(Ico.Wallet, "Khi nhận bánh", "Tiền mặt hoặc chuyển khoản", vm.payment == PaymentMethod.COD) { vm.payment = PaymentMethod.COD }
                    if (Shop.settings.canTakeDeposit) PickTile(Ico.Money, "Đặt cọc 30%", "${Pricing.deposit(total).vnd()} để giữ lịch", vm.payment == PaymentMethod.DEPOSIT) { vm.payment = PaymentMethod.DEPOSIT }
                }
            }
            item { BakeryTextField(vm.note, { vm.note = it }, label = "Ghi chú", placeholder = "Ví dụ: gọi trước khi giao", maxLength = 200) }
            item {
                BakeryCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        KeyValue(if (asks) "Giá bánh" else "Tạm tính", if (asks) "Tiệm báo sau khi trao đổi" else sub.vnd())
                        if (!asks) KeyValue("Phí giao hàng", if (ship > 0) ship.vnd() else "Miễn phí")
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
                        if (!asks) KeyValue("Tổng cộng", total.vnd(), emphasize = true)
                        else Text((if (bill.voucherPicked != null) "Tiệm trừ voucher khi báo giá. " else "") + "Từng khoản ghi rõ trong phiếu chốt. Đồng ý phiếu rồi bạn cọc ${(ShopConfig.DEPOSIT_RATE * 100).toInt()}%.", style = Bakery.type.muted, color = c.muted)
                    }
                }
            }
        }
        androidx.compose.runtime.LaunchedEffect(vm.brief.problem, vm.address, vm.delivery, vm.slot, lines) { vm.clearError() }
        // Báo ngay trên nút: để cuối trang thì khách bấm mà không thấy gì xảy ra
        vm.error?.let { Text(it, Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 18.dp, vertical = 8.dp), color = c.bad, style = Bakery.type.body) }
        ActionBar(Modifier.padding(bottom = contentPadding.calculateBottomPadding())) {
            Column { Text(if (asks) "Giá" else "Tổng cộng", style = Bakery.type.muted, color = c.muted); if (asks) Text(ASK_PRICE, style = Bakery.type.price.copy(fontSize = 17.sp), color = c.primary) else Price(total, 17f) }
            PrimaryButton(if (asks) "Xem lại yêu cầu" else "Xem lại đơn", { review = vm.check(lines) }, Modifier.weight(1f), loading = vm.placing)
        }
    }
}

/** Bước cuối trước khi gửi: khách soát lại món, tiền, chỗ và giờ nhận, rồi mới gửi đề nghị đặt bánh. */
@Composable
private fun ReviewOrderDialog(vm: CartViewModel, lines: List<CartLine>, bill: Bill, onPolicy: (String) -> Unit, onDismiss: () -> Unit, onSend: () -> Unit) {
    val c = Bakery.colors
    val asks = vm.asks(lines)
    FormDialog(if (asks) "Kiểm tra lại yêu cầu" else "Kiểm tra lại đơn",
        if (asks) "Gửi xong tiệm sẽ liên lạc để trao đổi. Chưa chốt phiếu thì bạn chưa mất khoản nào, hủy lúc nào cũng được." else "Gửi xong tiệm mới xem và xác nhận. Chưa xác nhận thì bạn hủy lúc nào cũng được.",
        if (vm.placing) "Đang gửi…" else if (asks) "Gửi yêu cầu" else "Gửi đơn", !vm.placing, onDismiss, onSend, dismiss = "Sửa lại") {
        lines.forEach { l ->
            KeyValue("${l.item.quantity} × ${l.product.name}", if (l.product.needsTalk) ASK_PRICE else l.total.vnd())
            Text(l.optionText.replace(" · ", ", ") + if (l.item.cakeText.isNotBlank()) ", chữ “${l.item.cakeText}”" else "", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(bottom = 6.dp))
        }
        Divider(Modifier.padding(vertical = 6.dp))
        if (!asks) KeyValue("Phí giao", if (bill.ship > 0) bill.ship.vnd() else "0đ")
        bill.voucherPicked?.takeIf { asks }?.let { KeyValue("Voucher", it.title) }
        if (bill.discount > 0) KeyValue("Giảm", "−" + bill.discount.vnd(), Modifier.padding(top = 4.dp))
        KeyValue(if (asks) "Giá" else "Tổng cộng", if (asks) "Tiệm báo sau khi trao đổi" else bill.total.vnd(), Modifier.padding(top = 4.dp), emphasize = true)
        Divider(Modifier.padding(vertical = 8.dp))
        KeyValue("Nhận bánh", if (vm.delivery == DeliveryMethod.SHIP) "Giao tận nơi" else "Tại tiệm")
        Text(if (vm.delivery == DeliveryMethod.SHIP) vm.address.trim() else Shop.settings.address, style = Bakery.type.muted, color = c.muted)
        KeyValue("Thời gian", TimeUtil.receiveLabel(vm.slots[vm.slot]), Modifier.padding(top = 4.dp))
        if (asks) vm.brief.toBrief().let { b ->
            KeyValue("Dịp", "${b.occasion}, ${b.people}", Modifier.padding(top = 4.dp))
            KeyValue("Dị ứng, kiêng", b.allergy, Modifier.padding(top = 4.dp))
            KeyValue("Tiệm liên lạc", b.contact.label, Modifier.padding(top = 4.dp))
        }
        KeyValue("Trả tiền", if (asks) "Cọc sau khi đồng ý phiếu" else if (vm.payment == PaymentMethod.DEPOSIT) "Cọc ${Pricing.deposit(bill.total).vnd()} sau khi tiệm nhận đơn" else "Khi nhận bánh", Modifier.padding(top = 4.dp))
        if (vm.note.isNotBlank()) KeyValue("Ghi chú", vm.note.trim(), Modifier.padding(top = 4.dp))
        if (vm.canAskRemind) Row(Modifier.padding(top = 8.dp).clickable { vm.remind = !vm.remind }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(vm.remind, { vm.remind = it })
            Text("Cho tiệm nhắn nhắc tôi khi gần tới dịp này năm sau", style = Bakery.type.body)
        }
        Text("${if (asks) "Gửi yêu cầu" else "Gửi đơn"} là bạn đồng ý với các quy định:", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TextLink("Đặt bánh", { onPolicy("terms") }); TextLink("Đặt cọc", { onPolicy("payment") }); TextLink("Hủy và hoàn tiền", { onPolicy("refund") })
        }
        vm.error?.let { Text(it, color = c.bad, style = Bakery.type.body, modifier = Modifier.padding(top = 6.dp)) }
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
private fun Heading(text: String) = Text(text, style = Bakery.type.h2, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp).semantics { heading() })

/** Một món: ảnh nhỏ để nhận ra, giá và số lượng một hàng */
@Composable
private fun CartRow(l: CartLine, onQty: (Int) -> Unit, onRemove: () -> Unit) {
    val c = Bakery.colors
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).padding(12.dp), verticalAlignment = Alignment.Top) {
        CakeThumb(l.product.imageKey, l.product.imageUrl)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(l.product.name, style = Bakery.type.title, modifier = Modifier.weight(1f))
                Box(Modifier.clip(CircleShape).clickable(onClickLabel = "Xóa", onClick = onRemove).padding(4.dp)) { BIcon(Ico.Trash, size = 17.dp, tint = c.muted, contentDescription = "Xóa ${l.product.name}") }
            }
            Text((if (l.product.sized || l.product.needsTalk) l.optionText.replace(" · ", ", ") else "${l.unitPrice.vnd()} một ${l.product.unit.ifBlank { "cái" }.lowercase()}") + if (l.item.cakeText.isNotBlank()) ", chữ “${l.item.cakeText}”" else "",
                style = Bakery.type.muted, color = c.muted)
            if (!l.product.available) Text(if (l.product.visible) "Tạm hết" else "Đã ngừng bán", style = Bakery.type.label, color = c.bad)
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { if (l.product.needsTalk) PriceLabel(l.product, 15f) else Price(l.total, 15f) }
                Stepper(l.item.quantity, { onQty(-1) }, { onQty(1) }, small = true)
            }
        }
    }
}

/** Thanh tiến độ miễn phí giao hàng: khuyến khích khách thêm món (kiểu các app bán hàng). */
@Composable
private fun FreeShipProgress(subtotal: Long, delivery: DeliveryMethod) {
    if (delivery != DeliveryMethod.SHIP) return
    val c = Bakery.colors
    val left = Shop.settings.freeShipFrom - subtotal
    val p by animateFloatAsState((subtotal.toFloat() / Shop.settings.freeShipFrom).coerceIn(0f, 1f), label = "ship")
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
