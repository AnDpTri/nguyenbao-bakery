package vn.nguyenbao.bakery.ui.home

import vn.nguyenbao.bakery.util.TimeUtil
import vn.nguyenbao.bakery.domain.repository.ReviewRepository
import vn.nguyenbao.bakery.domain.model.needsTalk
import vn.nguyenbao.bakery.domain.model.shownTo
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.OrderFlow
import kotlinx.coroutines.flow.update
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.data.local.CartRepository
import vn.nguyenbao.bakery.data.local.FavoritesRepository
import vn.nguyenbao.bakery.domain.model.Category
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.CakeImage
import vn.nguyenbao.bakery.ui.components.Chip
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
import vn.nguyenbao.bakery.ui.season.SeasonalParticles
import vn.nguyenbao.bakery.ui.season.sprigRes
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

class HomeViewModel(catalog: CatalogRepository, private val auth: AuthRepository, private val favoritesRepo: FavoritesRepository,
                    private val cart: CartRepository,
                    orders: OrderRepository, reviews: ReviewRepository) : ViewModel() {
    /** Số đơn đang chờ khách làm gì đó: trả lời báo giá, đặt cọc, xác nhận hoàn tiền. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val pendingQuotes = auth.currentUser.flatMapLatest { u ->
        if (u == null) flowOf(0)
        else orders.ordersOf(u.uid).map { list -> list.count { OrderFlow.turn(it, TimeUtil.now()).waitingOn == Side.CUSTOMER } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private data class Filters(val category: String = HomeUiState.ALL, val query: String = "", val quick: QuickFilter? = null,
                               val sort: SortBy = SortBy.PICK, val price: PriceRange = PriceRange.ANY)
    private val filters = MutableStateFlow(Filters())

    val state = combine(catalog.categories, catalog.products, filters, auth.currentUser, combine(favoritesRepo.ids, reviews.all()) { f, l -> f to l }) { cats, products, (cat, q, qf, sort, price), user, (favs, reviewList) ->
        val key = MenuAdvisor.normalize(q.trim())
        val ratings = reviewList.filterNot { it.hidden }.flatMap { rv -> rv.productIds.map { it to rv.stars } }.groupBy({ it.first }, { it.second })
            .mapValues { (_, stars) -> Math.round(stars.average() * 10) / 10.0 to stars.size }
        HomeUiState(ratings = ratings,
            greetingName = user?.shortName.orEmpty(),
            categories = cats.filterNot { it.hidden }, selectedCategory = cat, query = q, quick = qf, sort = sort, price = price, favorites = favs,
            products = products.shownTo(cats)
                .filter { cat == HomeUiState.ALL || it.categoryId == cat }
                .filter { key.isEmpty() || key in MenuAdvisor.normalize(it.name + " " + it.description) }
                .filter {
                    when (qf) {
                        QuickFilter.BEST -> it.bestSeller
                        QuickFilter.UNDER_300 -> !it.needsTalk && it.price <= 300_000
                        QuickFilter.FAVORITE -> it.id in favs
                        null -> true
                    }
                }
                .filter { price == PriceRange.ANY || !it.needsTalk && it.price >= price.min && it.price < price.max }
                .sortedWith(when (sort) {
                    SortBy.PICK -> compareByDescending<Product> { it.bestSeller }.thenBy { it.name }
                    SortBy.NEW -> compareByDescending { it.createdAt }
                    // Bánh kem giá liên hệ, luôn xếp sau món có giá
                    SortBy.PRICE_UP -> compareBy<Product> { it.needsTalk }.thenBy { it.price }
                    SortBy.PRICE_DOWN -> compareBy<Product> { it.needsTalk }.thenByDescending { it.price }
                }).sortedByDescending { it.available }, // món tạm hết xuống cuối
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState(loading = true))

    fun selectCategory(id: String) = filters.update { it.copy(category = id) }
    fun search(q: String) = filters.update { it.copy(query = q) }
    fun toggleQuick(f: QuickFilter) = filters.update { it.copy(quick = if (it.quick == f) null else f) }
    fun setSort(s: SortBy) = filters.update { it.copy(sort = s) }
    fun setPrice(p: PriceRange) = filters.update { it.copy(price = p) }
    fun toggleFavorite(id: String) = favoritesRepo.toggle(id)
}
