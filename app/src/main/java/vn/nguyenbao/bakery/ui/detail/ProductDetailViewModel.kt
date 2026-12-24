package vn.nguyenbao.bakery.ui.detail

import vn.nguyenbao.bakery.domain.repository.ReviewRepository

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import vn.nguyenbao.bakery.data.local.CartRepository
import vn.nguyenbao.bakery.data.local.FavoritesRepository
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ShopConfig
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
import vn.nguyenbao.bakery.ui.season.sprigRes
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

class ProductDetailViewModel(
    private val productId: String, initialSize: Int, catalog: CatalogRepository, private val cart: CartRepository,
    private val favoritesRepo: FavoritesRepository,
    reviewsRepo: ReviewRepository,
) : ViewModel() {
    /** Đánh giá thật của khách đã nhận món này */
    val reviews = reviewsRepo.forProduct(productId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val favorites = favoritesRepo.ids
    fun toggleFavorite() = favoritesRepo.toggle(productId)
    var sizeIndex by mutableIntStateOf(initialSize.coerceIn(0, ShopConfig.sizes.lastIndex))
    var flavorIndex by mutableIntStateOf(0)
    var addons by mutableStateOf(setOf<String>())
    var quantity by mutableIntStateOf(1)
    var cakeText by mutableStateOf("")
    var candleNumber by mutableStateOf("")

    val product = combine(catalog.products, catalog.categories) { ps, cats ->
        ps.firstOrNull { it.id == productId }?.let { p -> p to (cats.firstOrNull { it.id == p.categoryId }?.label ?: "") }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Thường mua kèm": ưu tiên món khác loại (bánh nhỏ, bánh ngọt) để gợi ý đa dạng, rồi tới món cùng loại bán chạy. */
    val related = catalog.products.map { ps ->
        val me = ps.firstOrNull { it.id == productId }
        val others = ps.filter { it.available && it.id != productId }
        val diff = others.filter { it.categoryId != me?.categoryId }.sortedByDescending { it.sold }
        val same = others.filter { it.categoryId == me?.categoryId }.sortedByDescending { it.sold }
        (diff.take(4) + same.take(2)).take(6)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggleAddon(id: String) { addons = if (id in addons) addons - id else addons + id }
    fun unitPrice(p: Product) = Pricing.unitPrice(p, sizeIndex, addons.toList())

    /** Thêm vào giỏ, trả về tên bánh để báo cho khách. */
    fun addToCart(p: Product): String {
        cart.add(p.id, if (p.sized) sizeIndex else 0, if (p.sized) flavorIndex else 0, addons.toList(), quantity,
            if (p.sized) cakeText.trim() else "", if ("candle" in addons) candleNumber.trim() else "")
        return p.name
    }
}
