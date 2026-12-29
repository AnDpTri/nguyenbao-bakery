package vn.nguyenbao.bakery.ui.home

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.animateContentSize

import androidx.compose.runtime.derivedStateOf

import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.data.local.FavoritesRepository
import vn.nguyenbao.bakery.domain.model.Category
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.ui.common.CopyPool
import vn.nguyenbao.bakery.ui.common.appContainer
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.CakeImage
import vn.nguyenbao.bakery.ui.components.Chip
import vn.nguyenbao.bakery.ui.components.Ellipsis
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.components.Logo
import vn.nguyenbao.bakery.ui.components.PriceLabel
import vn.nguyenbao.bakery.ui.components.ProductImage
import vn.nguyenbao.bakery.ui.components.Rating
import vn.nguyenbao.bakery.ui.components.ShimmerBox
import vn.nguyenbao.bakery.ui.components.UnderlineTabs
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.components.popOnChange
import vn.nguyenbao.bakery.ui.components.pressBounce
import vn.nguyenbao.bakery.ui.season.ParticleKind
import vn.nguyenbao.bakery.ui.season.Season
import vn.nguyenbao.bakery.ui.season.SeasonEdge
import vn.nguyenbao.bakery.ui.season.SeasonalParticles
import vn.nguyenbao.bakery.ui.season.sprigRes
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

/** Lọc nhanh trên trang chủ (giống mục "Chọn nhanh" của các trang bán bánh). */
enum class QuickFilter(val label: String) { BEST("Tiệm gợi ý"), UNDER_300("Dưới 300k"), FAVORITE("Đã lưu") }

/** Thứ tự danh sách bánh. */
enum class SortBy(val label: String) { PICK("Tiệm gợi ý"), NEW("Mới nhất"), PRICE_UP("Giá thấp đến cao"), PRICE_DOWN("Giá cao đến thấp") }

/** Khoảng giá (tính theo giá thấp nhất của món), [max] không tính vào khoảng. */
enum class PriceRange(val label: String, val min: Long, val max: Long) {
    ANY("Mọi mức giá", 0, Long.MAX_VALUE),
    LOW("Dưới 100k", 0, 100_000),
    MID("100k đến 300k", 100_000, 300_001),
    HIGH("Trên 300k", 300_001, Long.MAX_VALUE),
}

data class HomeUiState(
    val greetingName: String = "",
    val categories: List<Category> = emptyList(),
    val selectedCategory: String = ALL,
    val query: String = "",
    val quick: QuickFilter? = null,
    val sort: SortBy = SortBy.PICK,
    val price: PriceRange = PriceRange.ANY,
    val favorites: Set<String> = emptySet(),
    /** Điểm trung bình và số lượt từ đánh giá thật của khách; món chưa có đánh giá thì không có trong bảng */
    val ratings: Map<String, Pair<Double, Int>> = emptyMap(),
    val products: List<Product> = emptyList(),
    /** true cho tới khi nhận được dữ liệu lần đầu (hiện khung chờ nhấp nháy) */
    val loading: Boolean = false,
) {
    companion object { const val ALL = "all" }
}

@Composable
fun HomeScreen(
    onOpenProduct: (String) -> Unit, onCustomOrder: () -> Unit, onAdvisor: () -> Unit, onOpenCart: () -> Unit, onOpenOrders: () -> Unit = {},
    onPromos: () -> Unit = {}, // lối vào màn Ưu đãi (nút nổi "Nhận voucher")
    contentPadding: PaddingValues,
) {
    val vm = appViewModel { HomeViewModel(it.catalog, it.auth, it.favorites, it.cart, it.orders, it.reviews) }
    val s by vm.state.collectAsStateWithLifecycle()
    val c = Bakery.colors
    val season = remember { Season.of() }
    val tabs = listOf(HomeUiState.ALL to "Tất cả") + s.categories.map { it.id to it.label }
    val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(c.background)) {
    val quotes by vm.pendingQuotes.collectAsStateWithLifecycle()
    val cartCount = appContainer().cart.items.collectAsStateWithLifecycle().value.sumOf { it.quantity }
    HomeTopBar(season, cartCount, quotes, onOpenCart, onOpenOrders, Modifier.padding(top = contentPadding.calculateTopPadding()))
    Box(Modifier.weight(1f)) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2), modifier = Modifier.fillMaxSize(), state = grid,
        // chừa thêm chỗ dưới cùng để hàng cuối cuộn lên được, không bị nút nổi "Nhận voucher" che
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = contentPadding.calculateBottomPadding() + 84.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Lời chúc ngắn gọi tên khách: ấm áp, không bán gì
        item(span = full) {
            Text(CopyPool.wishFor(s.greetingName.ifBlank { null }),
                style = Bakery.type.h2.copy(fontSize = 17.sp), color = c.text, maxLines = 2, modifier = Modifier.appearIn(0).padding(top = 2.dp))
        }
        item(span = full) { SearchBox(s.query, vm::search) }
        item(span = full) {
            HeroBanner(remember(season) { heroSlides(season, onCustomOrder, onCustomOrder) { scope.launch { grid.animateScrollToItem(4) } } })
        }
        item(span = full) {
            Column {
                Text("Chọn nhanh", style = Bakery.type.label, color = c.text, modifier = Modifier.padding(bottom = 8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickFilter.entries.forEach { f ->
                        Chip(f.label + if (f == QuickFilter.FAVORITE && s.favorites.isNotEmpty()) " (${s.favorites.size})" else "",
                            s.quick == f, { vm.toggleQuick(f); scope.launch { grid.animateScrollToItem(5) } },
                            icon = when (f) { QuickFilter.BEST -> Ico.Star; QuickFilter.UNDER_300 -> Ico.Tag; QuickFilter.FAVORITE -> Ico.Heart })
                    }
                }
            }
        }
        item(span = full) {
            UnderlineTabs(tabs.map { it.second }, tabs.indexOfFirst { it.first == s.selectedCategory }.coerceAtLeast(0),
                { vm.selectCategory(tabs[it].first) })
        }
        item(span = full) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(if (s.quick == QuickFilter.FAVORITE) "Bánh bạn đã lưu" else CopyPool.title, style = Bakery.type.h1)
                Text("  ${s.products.size} mẫu", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(bottom = 3.dp))
                if (season == Season.CHRISTMAS && s.quick != QuickFilter.FAVORITE)
                    Image(painterResource(vn.nguyenbao.bakery.R.drawable.deco_title_noel), null, Modifier.padding(start = 8.dp, bottom = 4.dp).height(20.dp))
            }
        }
        item(span = full) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PickerChip("Sắp xếp", s.sort.label, s.sort != SortBy.PICK, SortBy.entries.map { it.label }, s.sort.ordinal) { vm.setSort(SortBy.entries[it]) }
                PickerChip("Khoảng giá", s.price.label, s.price != PriceRange.ANY, PriceRange.entries.map { it.label }, s.price.ordinal) { vm.setPrice(PriceRange.entries[it]) }
            }
        }
        if (s.loading) items(4) { ShimmerCard() }
        else if (s.products.isEmpty()) item(span = full) {
            EmptyState(if (s.quick == QuickFilter.FAVORITE) Ico.Heart else Ico.Search, when {
                s.quick == QuickFilter.FAVORITE -> "Bạn chưa lưu mẫu bánh nào. Bấm biểu tượng trái tim ở mẫu bạn thích để lưu lại tại đây."
                s.query.isNotBlank() -> "Không tìm thấy “${s.query.trim()}”"
                s.price != PriceRange.ANY || s.quick != null -> "Chưa có bánh khớp bộ lọc, bạn thử nới khoảng giá"
                else -> "Chưa có bánh trong mục này"
            })
        }
        itemsIndexed(s.products, key = { _, p -> p.id }) { i, p ->
            ProductCard(i, p, s.categories.firstOrNull { it.id == p.categoryId }?.label.orEmpty(), p.id in s.favorites, s.ratings[p.id],
                onFavorite = { vm.toggleFavorite(p.id) }) { onOpenProduct(p.id) }
        }
        // Số mẫu lẻ: lấp ô trống cuối lưới bằng thẻ mời đặt riêng
        if (!s.loading && s.products.size % 2 == 1) item { CustomPromoCard(onCustomOrder) }
        item(span = full) { AdvisorBanner(onAdvisor) }
    }
    // Nút nổi "Nhận voucher": lối vào ví ưu đãi, Lịch Mùa Vọng (giống cách LayerZ đặt ở cạnh phải).
    // Ở đầu trang thì hiện đủ chữ; cuộn xuống thì thu thành nút tròn nhỏ để không che tên bánh, giá.
    val compact by remember { derivedStateOf { grid.firstVisibleItemIndex > 0 || grid.isScrollInProgress } }
    VoucherEntry(compact, contentPadding.calculateBottomPadding(), onPromos)
    }
    // Dải nền sau thanh trạng thái để nội dung cuộn không đè lên giờ, pin
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(c.background))
    }
}

/** Chip mở danh sách lựa chọn; đang khác mặc định thì tô đậm và hiện lựa chọn hiện tại. */
@Composable
private fun PickerChip(title: String, current: String, active: Boolean, options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    val c = Bakery.colors
    var open by remember { mutableStateOf(false) }
    Box {
        Chip((if (active) current else title) + "  ▾", active, { open = true })
        DropdownMenu(open, { open = false }, containerColor = c.surface) {
            options.forEachIndexed { i, o ->
                DropdownMenuItem(
                    text = { Text(o, style = Bakery.type.body.copy(fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal), color = c.text) },
                    onClick = { open = false; onPick(i) },
                    trailingIcon = { if (i == selected) BIcon(Ico.Check, size = 16.dp, tint = c.accentInk) })
            }
        }
    }
}

/** Nút tròn trên đầu trang, có chấm số đỏ khi [count] > 0. */
@Composable
private fun TopBarIcon(icon: Ico, label: String, count: Int, onClick: () -> Unit) {
    Box {
        IconCircleButton(icon, label, onClick)
        if (count > 0) Text(if (count > 99) "99+" else "$count", style = Bakery.type.muted.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = Color.White, modifier = Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp).popOnChange(count)
                .size(18.dp).clip(CircleShape).background(Color(0xFFC8323A)).wrapContentSize(Alignment.Center))
    }
}

/**
 * Thanh đầu trang: nền trắng riêng, đứng yên khi cuộn, mép dưới là dải viền mùa giống thanh điều hướng dưới
 * (đối xứng trên–dưới). Ô tìm kiếm nằm dưới dải viền, trong phần nội dung. Mùa Noel: nhành thông vắt qua mép dải viền.
 */
@Composable
private fun HomeTopBar(season: Season, cartCount: Int, pendingQuotes: Int, onOpenCart: () -> Unit, onOpenOrders: () -> Unit, modifier: Modifier = Modifier) {
    val c = Bakery.colors
    Box(Modifier.fillMaxWidth().background(c.surface).then(modifier)) {
        Column {
            Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(vn.nguyenbao.bakery.R.drawable.logo_full), "Nguyên Bảo Bakery",
                    Modifier.height(48.dp))
                Spacer(Modifier.weight(1f))
                // Giỏ hàng (số món đang có) và Đơn hàng (số báo giá chờ chốt) ngay trên đầu trang
                TopBarIcon(Ico.Cart, if (cartCount > 0) "Giỏ hàng, $cartCount món" else "Giỏ hàng", cartCount, onOpenCart)
                Spacer(Modifier.width(8.dp))
                TopBarIcon(Ico.Receipt, if (pendingQuotes > 0) "Đơn hàng, $pendingQuotes đơn chờ bạn" else "Đơn hàng", pendingQuotes, onOpenOrders)
            }
            SeasonEdge(season, Modifier.fillMaxWidth().height(12.dp))
        }
        val sprig = season.sprigRes()
        if (sprig != null) Image(
            painterResource(sprig), null,
            Modifier.align(Alignment.BottomEnd).offset(x = (-14).dp, y = 14.dp).size(108.dp, 36.dp))
    }
}

@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit, bg: Color = Bakery.colors.surface) {
    val c = Bakery.colors
    Row(
        Modifier.fillMaxWidth().height(46.dp).clip(BakeryShapes.input).background(bg)
            .border(1.dp, c.border, BakeryShapes.input).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BIcon(Ico.Search, size = 20.dp, tint = c.muted)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value, onChange, singleLine = true, textStyle = Bakery.type.body.copy(color = c.text),
            cursorBrush = SolidColor(c.primary), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            // Nhãn cho trình đọc màn hình (TalkBack)
            modifier = Modifier.weight(1f).semantics { contentDescription = "Tìm bánh" },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text("Tìm: nơ hồng, bento, pizza…", style = Bakery.type.body, color = c.muted)
                    inner()
                }
            },
        )
        if (value.isNotEmpty()) Text("Xóa", style = Bakery.type.label, color = c.accentInk,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onChange("") }.padding(6.dp))
    }
}

/** Băng chủ đề theo mùa lễ: nền màu mùa, ảnh bánh, hạt rơi (tuyết Noel, mai Tết...). */
/** Thẻ lấp ô trống cuối lưới: mời khách thiết kế bánh riêng. */
@Composable
private fun CustomPromoCard(onClick: () -> Unit) {
    val c = Bakery.colors
    Column(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(16.dp)).background(c.accentSoft).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.Center) {
        BIcon(Ico.Cake, size = 28.dp, tint = c.accentInk)
        Text(CopyPool.customPromo.title, style = Bakery.type.h2, modifier = Modifier.padding(top = 10.dp))
        Text(CopyPool.customPromo.info, style = Bakery.type.muted, color = c.text, modifier = Modifier.padding(top = 4.dp))
        Text(CopyPool.customPromo.cta.removeSuffix(" ›") + " ›", style = Bakery.type.label, color = c.accentInk, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun ProductCard(index: Int, p: Product, categoryLabel: String, favorite: Boolean, rating: Pair<Double, Int>?, onFavorite: () -> Unit, onClick: () -> Unit) {
    val c = Bakery.colors
    // Góc dưới bo nhỏ để vùng bấm không cắt mất chữ giá/điểm ở hai góc dưới
    val interaction = remember { MutableInteractionSource() }
    Column(Modifier.appearIn(index).pressBounce(interaction, 0.97f).clip(RoundedCornerShape(16.dp, 16.dp, 6.dp, 6.dp)).background(c.surface)
        .border(1.dp, c.border, RoundedCornerShape(16.dp, 16.dp, 6.dp, 6.dp))
        .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(160.dp)) {
            ProductImage(p, Modifier.fillMaxSize().alpha(if (p.available) 1f else .55f))
            // Nhãn hashtag kiểu LayerZ
            // Nhãn "Tiệm gợi ý" trên dải ruy băng vẽ tay: quản trị chọn, không phải số liệu bán
            if (p.bestSeller && p.available) Box(Modifier.padding(top = 8.dp, start = 4.dp).size(92.dp, 28.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(vn.nguyenbao.bakery.R.drawable.deco_ribbon), null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
                Text("Tiệm gợi ý", style = Bakery.type.muted.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = Color.White,
                    modifier = Modifier.padding(bottom = 2.dp))
            }
            Box(
                Modifier.align(Alignment.TopEnd).padding(8.dp).popOnChange(favorite).size(32.dp).clip(CircleShape).background(c.surface.copy(alpha = .92f))
                    .clickable(onClickLabel = if (favorite) "Bỏ yêu thích" else "Yêu thích", onClick = onFavorite),
                contentAlignment = Alignment.Center,
            ) {
                if (favorite) Icon(Icons.Filled.Favorite, "Đã lưu", Modifier.size(17.dp), tint = c.bad)
                else BIcon(Ico.Heart, size = 17.dp, tint = c.text, contentDescription = "Lưu")
            }
        }
        Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp)) {
            Text(p.name, style = Bakery.type.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Chỉ hiện điểm khi có đánh giá thật
            Row(Modifier.fillMaxWidth().padding(top = 2.dp).heightIn(min = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    !p.available -> Text("Tạm hết", style = Bakery.type.muted.copy(fontWeight = FontWeight.SemiBold), color = c.warn)
                    rating != null -> { Rating(rating.first); Text(" (${rating.second})", style = Bakery.type.muted, color = c.muted) }
                    p.leadHours > 2 -> Text("Đặt trước ${p.leadHours} giờ", style = Bakery.type.muted, color = c.muted)
                    else -> Ellipsis(categoryLabel, Bakery.type.muted, c.muted)
                }
            }
            Box(Modifier.padding(top = 6.dp)) { PriceLabel(p, 14f, color = c.accentInk) }
        }
    }
}

@Composable
private fun AdvisorBanner(onClick: () -> Unit) {
    val c = Bakery.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.primary).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
            BIcon(Ico.Spark, size = 20.dp, tint = c.onPrimary)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(CopyPool.advisorPromo.title, style = Bakery.type.title, color = c.onPrimary)
            Text(CopyPool.advisorPromo.info, style = Bakery.type.muted, color = c.onPrimary.copy(alpha = .8f))
        }
        BIcon(Ico.Chevron, size = 20.dp, tint = c.onPrimary)
    }
}

/** Thẻ chờ nhấp nháy trong lúc tải thực đơn lần đầu. */
@Composable
private fun ShimmerCard() {
    Column {
        ShimmerBox(Modifier.fillMaxWidth().height(160.dp), RoundedCornerShape(16.dp))
        ShimmerBox(Modifier.padding(top = 10.dp).fillMaxWidth(0.8f).height(14.dp), RoundedCornerShape(6.dp))
        ShimmerBox(Modifier.padding(top = 8.dp).fillMaxWidth(0.5f).height(14.dp), RoundedCornerShape(6.dp))
    }
}
