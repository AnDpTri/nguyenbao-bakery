package vn.nguyenbao.bakery.ui.detail

import vn.nguyenbao.bakery.domain.model.needsTalk
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.BakeryCard
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import vn.nguyenbao.bakery.R
import vn.nguyenbao.bakery.data.local.CartRepository
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.domain.model.ASK_PRICE
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.ActionBar
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.Chip
import vn.nguyenbao.bakery.ui.components.ChipFlow
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.FieldLabel
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.PriceLabel
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.ProductImage
import vn.nguyenbao.bakery.ui.components.Rating
import vn.nguyenbao.bakery.ui.components.Stepper
import vn.nguyenbao.bakery.ui.components.popOnChange
import vn.nguyenbao.bakery.ui.custom.Model3DDialog
import vn.nguyenbao.bakery.ui.custom.ProductModels
import vn.nguyenbao.bakery.ui.season.Season
import vn.nguyenbao.bakery.ui.season.SeasonEdge
import vn.nguyenbao.bakery.ui.season.sprigRes
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

@Composable
fun ProductDetailScreen(productId: String, initialSize: Int, onBack: () -> Unit, onAdded: (String) -> Unit,
                        onBuyNow: (String) -> Unit = onAdded, onOpenProduct: (String) -> Unit = {}, onAsk: (String) -> Unit = {}) {
    val vm = appViewModel(key = "detail-$productId-$initialSize") { ProductDetailViewModel(productId, initialSize, it.catalog, it.cart, it.favorites, it.reviews) }
    val reviews by vm.reviews.collectAsStateWithLifecycle()
    val data by vm.product.collectAsStateWithLifecycle()
    val related by vm.related.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val scroll = rememberScrollState()
    val c = Bakery.colors
    val pair = data
    if (pair == null) {
        Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().padding(18.dp)) {
            IconCircleButton(Ico.Back, "Quay lại", onBack)
            EmptyState(Ico.Cake, "Không tìm thấy sản phẩm")
        }
        return
    }
    val (p, categoryLabel) = pair
    val unit = vm.unitPrice(p)
    val ctx = LocalContext.current
    val model3d = remember(p.id) { ProductModels.levels(ctx, p.id) }
    var show3d by remember { mutableStateOf(false) }
    // Bánh kem: mặc định chỉ có nút Liên hệ, không bắt khách chọn gì. Khách muốn đặt luôn thì tự mở phần chọn.
    var filling by rememberSaveable(p.id) { mutableStateOf(false) }
    val choosing = !p.needsTalk || filling

    if (show3d && model3d != null) Model3DDialog(p.name, model3d) { show3d = false }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        Box(Modifier.weight(1f)) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Box(Modifier.fillMaxWidth().height(330.dp)) {
                ProductImage(p, Modifier.fillMaxSize())
                // Bánh có mô hình 3D: nút xem xoay 360°
                if (model3d != null) Row(
                    Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 34.dp)
                        .clip(BakeryShapes.pill).background(c.primary).clickable { show3d = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Xem 3D · xoay 360°", style = Bakery.type.label, color = c.onPrimary)
                }
            }
            // Tấm nội dung bo góc trên, phủ nhẹ lên ảnh; mùa lễ có nhành nhỏ vẽ tay vắt ở mép
            Box {
            Column(
                Modifier.offset(y = (-22).dp).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(c.background)
                    .padding(start = 18.dp, end = 18.dp, top = 22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(categoryLabel.uppercase(), style = Bakery.type.eyebrow, color = c.accentInk, modifier = Modifier.weight(1f))
                        if (reviews.isNotEmpty()) {
                            Rating(Math.round(reviews.map { it.stars }.average() * 10) / 10.0)
                            Text(" (${reviews.size} đánh giá)", style = Bakery.type.muted, color = c.muted)
                        } else Text("Chưa có đánh giá", style = Bakery.type.muted, color = c.muted)
                    }
                    Text(p.name, style = Bakery.type.display, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (p.needsTalk) Text(ASK_PRICE, style = Bakery.type.price.copy(fontSize = 26.sp), color = c.accentInk) else Price(unit, 26f, color = c.accentInk)
                        if (choosing) Text(if (p.sized) "  · ${ShopConfig.sizes[vm.sizeIndex].label}, ${ShopConfig.sizes[vm.sizeIndex].people}" else "  / ${p.unit}",
                            style = Bakery.type.muted, color = c.muted)
                    }
                    Text(p.description, style = Bakery.type.body.copy(fontSize = 13.5.sp, lineHeight = 21.sp), color = c.muted,
                        modifier = Modifier.padding(top = 10.dp))
                }
                // Điều khách cần biết trước khi mua; mục nào tiệm chưa khai thì không hiện, khách hỏi khi trao đổi
                BakeryCard {
                    Text("Trước khi đặt", style = Bakery.type.title, modifier = Modifier.padding(bottom = 6.dp))
                    if (p.needsTalk) {
                        KeyValue("Cách đặt", "Nhắn tiệm, chốt phiếu, rồi cọc")
                        KeyValue("Giá", "Tiệm báo sau khi trao đổi", Modifier.padding(top = 4.dp, bottom = 4.dp))
                    }
                    if (p.ingredients.isNotBlank()) KeyValue("Thành phần chính", p.ingredients)
                    if (p.allergensChecked) KeyValue("Chất dễ gây dị ứng", p.allergens.joinToString(", ").ifBlank { "Không có trong nhóm thường gặp" }, Modifier.padding(top = 4.dp))
                    if (p.storage.isNotBlank()) KeyValue("Bảo quản", p.storage, Modifier.padding(top = 4.dp))
                    KeyValue("Đặt trước", "${maxOf(p.leadHours, 2)} giờ", Modifier.padding(top = 4.dp))
                    Text(if (p.needsTalk) "Bánh làm riêng theo ý bạn nên giá ghi rõ từng khoản trong phiếu chốt, đồng ý rồi mới cọc. Có ai dị ứng, bạn ghi trong yêu cầu nhé." else "Bạn bị dị ứng thì hỏi tiệm trước khi đặt nhé.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 6.dp))
                }
                if (!p.available) Text(if (p.visible) "Món này tạm hết, bạn quay lại sau nhé." else "Mẫu này đang ngừng bán.", style = Bakery.type.title, color = c.bad)

                if (choosing && p.sized) {
                    Column {
                        FieldLabel("Kích thước")
                        ChipFlow {
                            ShopConfig.sizes.forEachIndexed { i, z ->
                                Chip(z.label, i == vm.sizeIndex, { vm.sizeIndex = i }, Modifier.widthIn(min = 100.dp),
                                    sub = z.people)
                            }
                        }
                    }
                    Column { FieldLabel("Cốt bánh"); ChipGroup(ShopConfig.flavors, vm.flavorIndex, { vm.flavorIndex = it }) }
                    BakeryTextField(vm.cakeText, { vm.cakeText = it }, label = "Chữ trên bánh · miễn phí",
                        placeholder = "Ví dụ: Mừng sinh nhật Mẹ", maxLength = ShopConfig.CAKE_TEXT_MAX)
                }
                if (choosing) Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("Phụ kiện thêm", style = Bakery.type.h2)
                        Text("  tùy chọn · đã chọn ${vm.addons.size}", style = Bakery.type.muted, color = c.muted)
                    }
                    Row(Modifier.padding(top = 10.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShopConfig.addons.forEach { a ->
                            AddonCard(a.label, if (a.price == 0L) "Miễn phí" else if (p.needsTalk) "Tính trong phiếu" else "+" + a.price.vnd(),
                                when (a.id) { "candle" -> Ico.Candle; "card" -> Ico.Card; else -> Ico.Cutlery },
                                a.id in vm.addons, Modifier.weight(1f)) { vm.toggleAddon(a.id) }
                        }
                    }
                    // Combo Noel: bánh kem có cả thiệp và nến được giảm 10.000đ khi thanh toán
                    if (p.sized && Season.offer() == Season.CHRISTMAS) {
                        val combo = "card" in vm.addons && "candle" in vm.addons
                        Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (combo) c.okSoft else c.accentSoft)
                            .clickable(enabled = !combo) { if ("card" !in vm.addons) vm.toggleAddon("card"); if ("candle" !in vm.addons) vm.toggleAddon("candle") }
                            .padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Image(painterResource(R.drawable.step_box), null, Modifier.size(22.dp))
                            Text(if (combo) "  Đã chọn Combo Noel · tiệm giảm 10.000đ trong phiếu chốt" else "  Combo Noel: thêm thiệp và nến, giảm 10.000đ",
                                style = Bakery.type.body.copy(fontSize = 13.sp), color = if (combo) c.ok else c.accentInk, modifier = Modifier.weight(1f))
                            if (!combo) Text("Chọn", style = Bakery.type.label, color = c.accentInk)
                        }
                    }
                    if ("candle" in vm.addons) BakeryTextField(vm.candleNumber, { vm.candleNumber = it.filter(Char::isDigit).take(3) },
                        Modifier.padding(top = 10.dp), label = "Số trên nến", placeholder = "Ví dụ: 18",
                        keyboardType = KeyboardType.Number)
                }
                if (choosing) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Số lượng", style = Bakery.type.label, modifier = Modifier.weight(1f))
                    Stepper(vm.quantity, { vm.quantity = (vm.quantity - 1).coerceAtLeast(1) }, { vm.quantity = (vm.quantity + 1).coerceAtMost(50) })
                }
                if (reviews.isNotEmpty()) Column {
                    Text("Khách nói gì (${reviews.size})", style = Bakery.type.h2, modifier = Modifier.padding(bottom = 8.dp))
                    reviews.take(3).forEach { r ->
                        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("★".repeat(r.stars) + "☆".repeat(5 - r.stars), color = c.accent, style = Bakery.type.body, modifier = Modifier.weight(1f))
                                Text(r.name, style = Bakery.type.muted, color = c.muted)
                            }
                            if (r.comment.isNotBlank()) Text(r.comment, style = Bakery.type.body, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                if (related.isNotEmpty()) Column(Modifier.padding(bottom = 8.dp)) {
                    Text("Bánh khác của tiệm", style = Bakery.type.h2, modifier = Modifier.padding(bottom = 10.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        related.forEach { r ->
                            Column(Modifier.width(132.dp).clip(RoundedCornerShape(14.dp)).background(c.surface)
                                .border(1.dp, c.border, RoundedCornerShape(14.dp)).clickable { onOpenProduct(r.id) }) {
                                ProductImage(r, Modifier.fillMaxWidth().height(96.dp))
                                Column(Modifier.padding(8.dp)) {
                                    Text(r.name, style = Bakery.type.title.copy(fontSize = 13.sp), maxLines = 1)
                                    PriceLabel(r, 12.5f, color = c.accentInk)
                                }
                            }
                        }
                    }
                }
            }
            val sprig = Season.of().sprigRes()
            if (sprig != null) Image(painterResource(sprig), null,
                Modifier.align(Alignment.TopEnd).offset(x = (-14).dp, y = (-40).dp).size(104.dp, 35.dp))
            }
        }
        // Thanh trên cố định: nền kem hiện dần khi cuộn qua ảnh, để nội dung không đè lên giờ, pin
        val solid = (scroll.value / 600f).coerceIn(0f, 1f)
        // Cuộn qua ảnh thì thanh trên thành khung chung của app (nền trắng + dải viền mùa), hiện dần
        Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().background(c.surface.copy(alpha = solid)).statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconCircleButton(Ico.Back, "Quay lại", onBack, background = c.surface.copy(alpha = .92f), border = solid > 0.5f)
            Text(p.name, style = Bakery.type.h2, color = c.text.copy(alpha = solid), maxLines = 1,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
            val fav = productId in favs
            Box(Modifier.popOnChange(fav)) {
                IconCircleButton(Ico.Heart, if (fav) "Bỏ lưu" else "Lưu", vm::toggleFavorite,
                    background = if (fav) c.badSoft else c.surface.copy(alpha = .92f), tint = if (fav) c.bad else c.text, border = solid > 0.5f)
            }
        }
        if (solid > 0f) SeasonEdge(Season.of(),
            Modifier.fillMaxWidth().height(12.dp).graphicsLayer { alpha = solid })
        }
        }
        ActionBar(Modifier.navigationBarsPadding()) {
            if (choosing) OutlineButton("Thêm giỏ", { onAdded(vm.addToCart(p)) }, icon = Ico.Cart, enabled = p.available)
            else OutlineButton("Đặt luôn", { filling = true }, enabled = p.available)
            Surface(onClick = { if (choosing) onBuyNow(vm.addToCart(p)) else onAsk(p.id) }, enabled = p.available, shape = BakeryShapes.button,
                color = if (p.available) c.accent else c.border, contentColor = c.text, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Row(Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (!choosing) "Liên hệ tiệm" else if (p.needsTalk) "Tiếp tục đặt" else "Đặt ngay · " + (unit * vm.quantity).vnd(), style = Bakery.type.label.copy(fontSize = 15.sp), color = c.text, maxLines = 1)
                }
            }
        }
    }
}


/** Thẻ phụ kiện có biểu tượng, tên, giá; bấm để chọn/bỏ (dấu tích ở góc). */
@Composable
private fun AddonCard(label: String, price: String, icon: Ico, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = Bakery.colors
    Box(modifier.fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(if (selected) c.accentSoft else c.surface)
        .border(if (selected) 1.5.dp else 1.dp, if (selected) c.accent else c.border, RoundedCornerShape(14.dp))
        .clickable(role = Role.Checkbox, onClick = onClick).padding(10.dp)) {
        Column {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.soft), contentAlignment = Alignment.Center) {
                BIcon(icon, size = 18.dp, tint = c.accentInk)
            }
            Text(label, style = Bakery.type.muted.copy(fontSize = 12.sp), color = c.text, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
            Text(price, style = Bakery.type.label.copy(fontSize = 12.sp), color = if (price == "Miễn phí") c.ok else c.accentInk)
        }
        if (selected) Box(Modifier.align(Alignment.TopEnd).size(20.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
            BIcon(Ico.Check, size = 12.dp, tint = c.text)
        }
    }
}
