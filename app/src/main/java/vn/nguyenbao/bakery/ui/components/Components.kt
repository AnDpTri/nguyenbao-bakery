@file:OptIn(ExperimentalLayoutApi::class)

package vn.nguyenbao.bakery.ui.components

import vn.nguyenbao.bakery.ui.theme.LocalFlat
import vn.nguyenbao.bakery.ui.theme.LocalPlain
import android.util.Base64

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import vn.nguyenbao.bakery.R
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ASK_PRICE
import vn.nguyenbao.bakery.domain.model.needsTalk
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.ui.season.ParticleKind
import vn.nguyenbao.bakery.ui.season.Season
import vn.nguyenbao.bakery.ui.season.SeasonEdge
import vn.nguyenbao.bakery.ui.season.sprigRes
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

// ---------------------------------------------------------------- Biểu tượng & ảnh

/** Bộ biểu tượng nét 24px, cùng bộ với trang so sánh (res/drawable/ic_*.xml). */
enum class Ico(@DrawableRes val res: Int) {
    Home(R.drawable.ic_home), Cake(R.drawable.ic_cake), Chat(R.drawable.ic_chat), Spark(R.drawable.ic_spark),
    Cart(R.drawable.ic_cart), Receipt(R.drawable.ic_receipt), Bell(R.drawable.ic_bell), Search(R.drawable.ic_search),
    Back(R.drawable.ic_back), Heart(R.drawable.ic_heart), Plus(R.drawable.ic_plus), Minus(R.drawable.ic_minus),
    Trash(R.drawable.ic_trash), Send(R.drawable.ic_send), Check(R.drawable.ic_check), Chevron(R.drawable.ic_chev),
    Truck(R.drawable.ic_truck), Store(R.drawable.ic_store), Image(R.drawable.ic_image), Clock(R.drawable.ic_clock),
    User(R.drawable.ic_user), Users(R.drawable.ic_users), Grid(R.drawable.ic_grid), Money(R.drawable.ic_money),
    Swap(R.drawable.ic_swap), Tag(R.drawable.ic_tag), Wallet(R.drawable.ic_wallet), Calendar(R.drawable.ic_calendar),
    Star(R.drawable.ic_star), Candle(R.drawable.ic_candle), Card(R.drawable.ic_card), Cutlery(R.drawable.ic_cutlery),
    Phone(R.drawable.ic_phone),
}

@Composable
fun BIcon(icon: Ico, modifier: Modifier = Modifier, size: Dp = 22.dp, tint: Color = Bakery.colors.text, contentDescription: String? = null) {
    Icon(painterResource(icon.res), contentDescription, modifier.size(size), tint = tint)
}

@DrawableRes
fun cakeDrawable(key: String): Int = when (key) {
    "bow" -> R.drawable.cake_bow
    "mango" -> R.drawable.cake_mango
    "bento" -> R.drawable.cake_bento
    "twenty" -> R.drawable.cake_twenty
    "couple" -> R.drawable.cake_couple
    "burger" -> R.drawable.cake_burger
    "pizza" -> R.drawable.cake_pizza
    "floss" -> R.drawable.cake_floss
    "brioche" -> R.drawable.cake_brioche
    // Bánh tham khảo trong dải mẫu 3D, không có trong thực đơn
    "fruit" -> R.drawable.cake_fruit
    "balloon" -> R.drawable.cake_balloon
    "grandpa" -> R.drawable.cake_grandpa
    "baby" -> R.drawable.cake_baby
    "money" -> R.drawable.cake_money
    "car" -> R.drawable.cake_car
    "funny" -> R.drawable.cake_funny
    // Bánh tiệm đã làm (SeedData.shopCakes)
    "shop_18" -> R.drawable.shop_cake_18
    "shop_19" -> R.drawable.shop_cake_19
    "shop_20" -> R.drawable.shop_cake_20
    "shop_21" -> R.drawable.shop_cake_21
    "shop_23" -> R.drawable.shop_cake_23
    "shop_26" -> R.drawable.shop_cake_26
    "shop_27" -> R.drawable.shop_cake_27
    "shop_29" -> R.drawable.shop_cake_29
    "shop_30" -> R.drawable.shop_cake_30
    "shop_31" -> R.drawable.shop_cake_31
    "shop_32" -> R.drawable.shop_cake_32
    "shop_33" -> R.drawable.shop_cake_33
    "shop_35" -> R.drawable.shop_cake_35
    "shop_36" -> R.drawable.shop_cake_36
    "shop_37" -> R.drawable.shop_cake_37
    "shop_38" -> R.drawable.shop_cake_38
    "shop_39" -> R.drawable.shop_cake_39
    "shop_40" -> R.drawable.shop_cake_40
    "shop_41" -> R.drawable.shop_cake_41
    "shop_42" -> R.drawable.shop_cake_42
    "shop_43" -> R.drawable.shop_cake_43
    "shop_44" -> R.drawable.shop_cake_44
    "shop_45" -> R.drawable.shop_cake_45
    else -> R.drawable.cake_bow // gồm cả mã ảnh của thực đơn cũ còn trong đơn hàng
}

/** Ảnh bánh: ưu tiên ảnh trên Firebase Storage, không có thì dùng ảnh trong app. */
@Composable
fun CakeImage(imageKey: String, modifier: Modifier = Modifier, imageUrl: String = "", contentDescription: String? = null) {
    if (imageUrl.isNotBlank()) {
        // Ảnh mẫu khách gửi khi chưa có Cloud Storage được lưu dạng data URI: giải mã thành byte cho Coil
        val model: Any = remember(imageUrl) {
            if (imageUrl.startsWith("data:image")) Base64.decode(imageUrl.substringAfter(","), Base64.DEFAULT) else imageUrl
        }
        AsyncImage(
            model = model, contentDescription = contentDescription, contentScale = ContentScale.Crop,
            placeholder = painterResource(cakeDrawable(imageKey)), error = painterResource(cakeDrawable(imageKey)),
            modifier = modifier.background(Bakery.colors.soft),
        )
    } else {
        Image(painterResource(cakeDrawable(imageKey)), contentDescription, modifier.background(Bakery.colors.soft), contentScale = ContentScale.Crop)
    }
}

@Composable
fun ProductImage(product: Product, modifier: Modifier = Modifier) =
    CakeImage(product.imageKey, modifier, product.imageUrl, product.name)

@Composable
fun Logo(size: Dp = 40.dp) {
    Image(painterResource(R.drawable.logo_mark), "Logo Nguyên Bảo Bakery",
        Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
}

// ---------------------------------------------------------------- Chữ

/** "Liên hệ" cho bánh kem, "65.000đ/miếng" cho món bán theo đơn vị. */
@Composable
fun PriceLabel(product: Product, fontSizeSp: Float = 13.5f, color: Color = Bakery.colors.primary) {
    val c = Bakery.colors
    Text(
        buildAnnotatedString {
            append(if (product.needsTalk) ASK_PRICE else product.price.vnd())
            if (!product.needsTalk && product.unit.isNotBlank()) {
                withStyle(SpanStyle(color = c.muted, fontWeight = FontWeight.Medium, fontSize = (fontSizeSp * 0.82f).sp)) { append("/" + product.unit) }
            }
        },
        style = Bakery.type.price.copy(fontSize = fontSizeSp.sp, color = color), maxLines = 1, softWrap = false,
    )
}

@Composable
fun Price(amount: Long, fontSizeSp: Float = 14f, color: Color = Bakery.colors.primary) =
    Text(amount.vnd(), style = Bakery.type.price.copy(fontSize = fontSizeSp.sp, color = color), maxLines = 1, softWrap = false)

@Composable
fun Rating(value: Double) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(Icons.Filled.Star, null, Modifier.size(14.dp), tint = Bakery.colors.accent)
        Text(value.toString(), style = Bakery.type.muted.copy(fontWeight = FontWeight.Bold, color = Bakery.colors.text))
    }
}

@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier, hint: String? = null) {
    Text(
        buildAnnotatedString {
            append(text)
            if (hint != null) withStyle(SpanStyle(color = Bakery.colors.muted, fontWeight = FontWeight.Normal)) { append(" · $hint") }
        },
        style = Bakery.type.label, color = Bakery.colors.text, modifier = modifier.padding(bottom = 6.dp),
    )
}

// ---------------------------------------------------------------- Nút

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ico? = null, enabled: Boolean = true, loading: Boolean = false, small: Boolean = false) {
    val c = Bakery.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(interactionSource = interaction, 
        onClick = onClick, enabled = enabled && !loading, shape = if (LocalPlain.current) RoundedCornerShape(8.dp) else BakeryShapes.button,
        color = if (enabled) c.primary else c.muted, contentColor = c.onPrimary,
        modifier = modifier.pressBounce(interaction).heightIn(min = if (small) 38.dp else 48.dp),
    ) { ButtonContent(text, icon, loading, small, c.onPrimary) }
}

@Composable
fun OutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ico? = null, small: Boolean = false, enabled: Boolean = true) {
    val c = Bakery.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(interactionSource = interaction, 
        onClick = onClick, enabled = enabled, shape = if (LocalPlain.current) RoundedCornerShape(8.dp) else BakeryShapes.button, color = Color.Transparent, contentColor = c.primary,
        border = BorderStroke(1.5.dp, c.primary), modifier = modifier.pressBounce(interaction).heightIn(min = if (small) 38.dp else 48.dp),
    ) { ButtonContent(text, icon, false, small, c.primary) }
}

@Composable
fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ico? = null, small: Boolean = true) {
    val c = Bakery.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(interactionSource = interaction, onClick = onClick, shape = if (LocalPlain.current) RoundedCornerShape(8.dp) else BakeryShapes.button, color = c.soft, contentColor = c.primary,
        modifier = modifier.pressBounce(interaction).heightIn(min = if (small) 38.dp else 48.dp)) { ButtonContent(text, icon, false, small, c.primary) }
}

@Composable
private fun ButtonContent(text: String, icon: Ico?, loading: Boolean, small: Boolean, tint: Color) {
    Row(
        Modifier.padding(horizontal = if (small) 14.dp else 20.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = tint, strokeWidth = 2.dp)
        else if (icon != null) BIcon(icon, size = if (small) 16.dp else 20.dp, tint = tint)
        if (loading || icon != null) Spacer(Modifier.width(8.dp))
        Text(text, style = Bakery.type.label.copy(fontSize = if (small) 13.sp else 15.sp), color = tint, maxLines = 1)
    }
}

@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(text, style = Bakery.type.label, color = Bakery.colors.accentInk,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 2.dp))
}

@Composable
fun IconCircleButton(icon: Ico, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier,
                     background: Color = Bakery.colors.surface, tint: Color = Bakery.colors.text, border: Boolean = true) {
    val c = Bakery.colors
    Box(
        modifier.size(40.dp).clip(CircleShape).background(background)
            .then(if (border) Modifier.border(1.dp, c.border, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { BIcon(icon, size = 20.dp, tint = tint, contentDescription = contentDescription) }
}

// ---------------------------------------------------------------- Chip, lựa chọn

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Ico? = null, sub: String? = null) {
    val c = Bakery.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(interactionSource = interaction, 
        onClick = onClick, shape = if (LocalPlain.current) RoundedCornerShape(8.dp) else if (sub == null) BakeryShapes.pill else RoundedCornerShape(16.dp),
        color = if (selected) c.primary else c.surface, contentColor = if (selected) c.onPrimary else c.text,
        border = BorderStroke(1.dp, if (selected) c.primary else c.border), modifier = modifier.pressBounce(interaction).heightIn(min = 36.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = if (sub == null) 0.dp else 7.dp).heightIn(min = 36.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { BIcon(icon, size = 16.dp, tint = if (selected) c.onPrimary else c.text); Spacer(Modifier.width(6.dp)) }
            if (sub == null) Text(text, style = Bakery.type.label.copy(fontWeight = FontWeight.Medium), maxLines = 1)
            else Column {
                Text(text, style = Bakery.type.label.copy(fontWeight = FontWeight.Bold))
                Text(sub, style = Bakery.type.muted.copy(fontSize = 11.sp, color = if (selected) c.onPrimary.copy(alpha = .85f) else c.muted))
            }
        }
    }
}

@Composable
fun ChipGroup(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    // Mỗi nút đã có vùng chạm 48dp nên các hàng không cần cách thêm
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, s -> Chip(s, i == selected, { onSelect(i) }) }
    }
}

data class OptionItem(val id: String, val title: String, val sub: String, val trailing: String = "", val icon: Ico? = null)

/** Danh sách lựa chọn dạng thẻ có nút tròn (hình thức nhận, thanh toán). */
@Composable
fun OptionList(items: List<OptionItem>, selectedId: String, onSelect: (String) -> Unit) {
    val c = Bakery.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { it ->
            val on = it.id == selectedId
            Row(
                Modifier.fillMaxWidth().clip(BakeryShapes.input)
                    .background(if (on) c.accentSoft else c.surface)
                    .border(if (on) 1.5.dp else 1.dp, if (on) c.accent else c.border, BakeryShapes.input)
                    .clickable(role = Role.RadioButton) { onSelect(it.id) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(20.dp).clip(CircleShape).border(2.dp, if (on) c.accentInk else c.border, CircleShape), contentAlignment = Alignment.Center) {
                    if (on) Box(Modifier.size(10.dp).clip(CircleShape).background(c.accentInk))
                }
                Spacer(Modifier.width(12.dp))
                if (it.icon != null) { BIcon(it.icon, size = 20.dp, tint = c.primary); Spacer(Modifier.width(10.dp)) }
                Column(Modifier.weight(1f)) {
                    Text(it.title, style = Bakery.type.title)
                    Text(it.sub, style = Bakery.type.muted, color = c.muted)
                }
                if (it.trailing.isNotBlank()) Text(it.trailing, style = Bakery.type.label, color = c.text)
            }
        }
    }
}

@Composable
fun Stepper(value: Int, onMinus: () -> Unit, onPlus: () -> Unit, small: Boolean = false) {
    val c = Bakery.colors
    val s = if (small) 30.dp else 34.dp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(s).clip(CircleShape).border(1.dp, c.border, CircleShape).clickable(onClickLabel = "Bớt", onClick = onMinus),
            contentAlignment = Alignment.Center) { BIcon(Ico.Minus, size = 15.dp, contentDescription = "Bớt") }
        Text(value.toString(), style = Bakery.type.title, modifier = Modifier.widthIn(min = 18.dp))
        Box(Modifier.size(s).clip(CircleShape).background(c.primary).clickable(onClickLabel = "Thêm", onClick = onPlus),
            contentAlignment = Alignment.Center) { BIcon(Ico.Plus, size = 15.dp, tint = c.onPrimary, contentDescription = "Thêm") }
    }
}

// ---------------------------------------------------------------- Thẻ, nhãn, khung

@Composable
fun BakeryCard(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(14.dp), background: Color = Bakery.colors.surface,
               bordered: Boolean = true, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val c = Bakery.colors
    if (LocalFlat.current) {
        Column(modifier.fillMaxWidth().background(c.surface).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) { content() }
            Divider()
        }
        return
    }
    val shape = if (LocalPlain.current) RoundedCornerShape(10.dp) else BakeryShapes.card
    Box(
        modifier.fillMaxWidth().clip(shape).background(background)
            .then(if (bordered) Modifier.border(1.dp, c.border, shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
    ) { Column { content() } }
}

@Composable
fun SectionCard(title: String, hint: String? = null, content: @Composable () -> Unit) {
    BakeryCard {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = if (LocalFlat.current) Bakery.type.h2 else Bakery.type.title, modifier = Modifier.weight(1f))
            if (hint != null) Text(hint, style = Bakery.type.muted, color = Bakery.colors.muted)
        }
        content()
    }
}

@Composable
fun StatusBadge(status: OrderStatus, needsQuote: Boolean = false) {
    val c = Bakery.colors
    val (bg, fg) = when (status) {
        OrderStatus.WAITING -> c.warnSoft to c.warn
        OrderStatus.QUOTED, OrderStatus.AWAITING_DEPOSIT -> c.accentSoft to c.accentInk
        OrderStatus.CONFIRMED, OrderStatus.IN_PROGRESS -> c.soft to c.primary
        OrderStatus.READY, OrderStatus.DELIVERING -> c.infoSoft to c.info
        OrderStatus.DONE -> c.okSoft to c.ok
        OrderStatus.CANCELLED -> c.badSoft to c.bad
    }
    val label = when {
        // Khách đọc thì nói với khách, không gọi khách là "khách"
        status == OrderStatus.QUOTED && !LocalPlain.current -> "Chờ bạn chốt"
        status != OrderStatus.WAITING -> status.label
        needsQuote -> "Đang trao đổi"
        else -> "Chờ xác nhận"
    }
    // Phía tiệm: chấm màu và chữ thường, để cả danh sách yên và chỉ việc bất thường nổi lên
    if (LocalPlain.current) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(when (status) {
                OrderStatus.WAITING -> c.warn; OrderStatus.DONE -> c.ok; OrderStatus.CANCELLED -> c.border; else -> c.muted }))
            Text(label, style = Bakery.type.muted, color = c.text, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
        }
        return
    }
    Text(label, style = Bakery.type.muted.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp), color = fg,
        maxLines = 1, modifier = Modifier.clip(if (LocalPlain.current) RoundedCornerShape(4.dp) else BakeryShapes.pill).background(bg).padding(horizontal = 8.dp, vertical = 3.dp))
}

@Composable
fun KeyValue(key: String, value: String, modifier: Modifier = Modifier, emphasize: Boolean = false) {
    // Giá trị dài (địa chỉ) thì để giá trị xuống dòng, không ép nhãn hẹp tới mức mất chữ
    val longValue = value.length > 24 && value.length > key.length
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(key, style = if (emphasize) Bakery.type.title else Bakery.type.body, color = if (emphasize) Bakery.colors.text else Bakery.colors.muted,
            modifier = if (longValue) Modifier else Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(12.dp))
        Text(value, style = if (emphasize) Bakery.type.price.copy(fontSize = 17.sp, color = Bakery.colors.primary) else Bakery.type.body,
            textAlign = TextAlign.End, modifier = if (longValue) Modifier.weight(1f) else Modifier)
    }
}

@Composable
fun Divider(modifier: Modifier = Modifier) = HorizontalDivider(modifier, thickness = 1.dp, color = Bakery.colors.border)

/** Tab gạch chân màu vàng (đặc trưng phương án A). */
@Composable
fun UnderlineTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Bakery.colors
    Column(modifier) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            tabs.forEachIndexed { i, t ->
                val on = i == selected
                Column(Modifier.width(IntrinsicSize.Max).clickable(role = Role.Tab) { onSelect(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t, style = Bakery.type.body.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (on) c.primary else c.muted, maxLines = 1, modifier = Modifier.padding(vertical = 10.dp))
                    Box(Modifier.height(2.dp).fillMaxWidth().background(if (on) c.accent else Color.Transparent))
                }
            }
        }
        Divider()
    }
}

@Composable
fun EmptyState(icon: Ico, text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BIcon(icon, size = 40.dp, tint = Bakery.colors.muted)
        Text(text, style = Bakery.type.body, color = Bakery.colors.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        if (action != null) SoftButton(action, onAction, Modifier.padding(top = 12.dp))
    }
}

/** Thanh hành động cố định đáy màn hình (tạm tính + nút chính). */
@Composable
fun ActionBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = Bakery.colors
    Column(modifier.fillMaxWidth().background(c.surface)) {
        Divider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable
fun BakeryTextField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, label: String? = null,
    placeholder: String = "", singleLine: Boolean = true, minLines: Int = 1, maxLength: Int? = null,
    keyboardType: KeyboardType = KeyboardType.Text, password: Boolean = false, error: String? = null,
    leading: Ico? = null, filled: Boolean = false,
) {
    val c = Bakery.colors
    Column(modifier) {
        if (label != null) FieldLabel(label)
        OutlinedTextField(
            value = value, onValueChange = { v -> onValueChange(if (maxLength != null) v.take(maxLength) else v) },
            modifier = Modifier.fillMaxWidth(), singleLine = singleLine, minLines = minLines,
            placeholder = { Text(placeholder, style = Bakery.type.body, color = c.muted) },
            textStyle = Bakery.type.body.copy(color = c.text), shape = if (LocalPlain.current) RoundedCornerShape(8.dp) else BakeryShapes.input, isError = error != null,
            leadingIcon = leading?.let { { BIcon(it, size = 20.dp, tint = c.muted) } },
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.primary, unfocusedBorderColor = if (filled) Color.Transparent else c.border, focusedContainerColor = c.surface,
                unfocusedContainerColor = if (filled) c.soft else c.surface, cursorColor = c.primary, errorBorderColor = c.bad,
            ),
            supportingText = when {
                error != null -> { { Text(error, color = c.bad, style = Bakery.type.muted) } }
                // Số ký tự chỉ hiện khi sắp hết chỗ
                maxLength != null && value.length * 10 >= maxLength * 8 && maxLength > 20 -> { { Text("${value.length}/$maxLength", style = Bakery.type.muted, color = c.muted, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End) } }
                else -> null
            },
        )
    }
}

@Composable
fun BottomPad() = Spacer(Modifier.navigationBarsPadding())

@Composable
fun Ellipsis(text: String, style: TextStyle, color: Color = Bakery.colors.text, modifier: Modifier = Modifier) =
    Text(text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)

@Composable
fun Thumb(imageKey: String, size: Dp, imageUrl: String = "") =
    CakeImage(imageKey, Modifier.size(size).clip(BakeryShapes.thumb), imageUrl)

@Composable
fun ChipFlow(content: @Composable () -> Unit) =
    // Mỗi nút đã có vùng chạm 48dp nên các hàng không cần cách thêm
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }

/** Thanh tiêu đề màn hình con: nút quay lại + tiêu đề + phần bên phải (tùy chọn). */
@Composable
fun TopNav(title: String, onBack: (() -> Unit)? = null, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    SeasonFrame(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) { IconCircleButton(Ico.Back, "Quay lại", onBack); Spacer(Modifier.width(12.dp)) }
            Text(title, style = Bakery.type.h1, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            trailing?.invoke()
        }
    }
}

/**
 * Khung đầu màn hình dùng chung cho cả app (giống trang chủ và thanh điều hướng dưới):
 * nền trắng tách khỏi nội dung, mép dưới là dải viền theo mùa, mùa lễ thì có nhành vẽ tay vắt qua mép.
 * Truyền statusBarsPadding()/padding(top = …) qua [modifier] để nền trắng phủ cả vùng thanh giờ.
 */
@Composable
fun SeasonFrame(modifier: Modifier = Modifier, background: Color = Bakery.colors.surface, content: @Composable () -> Unit) {
    val season = remember { Season.of() }
    Box(Modifier.fillMaxWidth().background(background).then(modifier)) {
        Column {
            content()
            if (LocalPlain.current || season.particle == ParticleKind.NONE) Divider()
            else SeasonEdge(season, Modifier.fillMaxWidth().height(12.dp))
        }
        val sprig = season.sprigRes()
        if (sprig != null && !LocalPlain.current) Image(painterResource(sprig), null, Modifier.align(Alignment.BottomEnd).offset(x = (-14).dp, y = 14.dp).size(96.dp, 32.dp))
    }
}
