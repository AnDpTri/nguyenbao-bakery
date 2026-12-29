package vn.nguyenbao.bakery.ui.admin

import vn.nguyenbao.bakery.domain.model.needsTalk
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.model.Category
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ProductEdit
import vn.nguyenbao.bakery.domain.model.ProductPrivate
import vn.nguyenbao.bakery.domain.model.ProductRules
import vn.nguyenbao.bakery.domain.model.ProductStatus
import vn.nguyenbao.bakery.domain.model.ShopReport
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.ui.common.UiMessages

/** Một món kèm số liệu để quyết định: giá vốn, lãi gộp, đã bán 30 ngày, còn thiếu gì. */
data class ProductRow(val product: Product, val info: ProductPrivate, val sold: Int) {
    val cost get() = info.cost
    val margin get() = ProductRules.margin(product.price, cost)
    val blockers get() = ProductRules.blockers(product)
    val warnings get() = ProductRules.warnings(product, cost)
}

data class ProductsState(val loading: Boolean = true, val rows: List<ProductRow> = emptyList(), val categories: List<Category> = emptyList())

enum class ProductSort(val label: String) { NAME("Tên A–Z"), SOLD("Bán nhiều"), UNSOLD("Bán ít"), MARGIN("Lãi mỏng trước"), PRICE("Giá cao trước"), UPDATED("Mới sửa") }

/** Thao tác hàng loạt trên các món đang chọn */
sealed interface BulkAction {
    data class Status(val to: ProductStatus) : BulkAction
    data class Price(val percent: Int) : BulkAction
    data class Move(val categoryId: String) : BulkAction
}

class AdminProductsViewModel(private val catalog: CatalogRepository, orders: OrderRepository, private val auth: AuthRepository) : ViewModel() {
    var query by mutableStateOf("")
    /** Danh mục đang lọc, null = tất cả */
    var category by mutableStateOf<String?>(null)
    var status by mutableStateOf<ProductStatus?>(null)
    /** Chỉ hiện món còn thiếu thông tin */
    var incomplete by mutableStateOf(false)
    var sort by mutableStateOf(ProductSort.NAME)
    val selected = mutableStateListOf<String>()
    var busy by mutableStateOf(false); private set
    val messages = UiMessages()

    val state = combine(catalog.products, catalog.categories, catalog.privates, orders.allOrders()) { ps, cats, priv, os ->
        val sold = ShopReport.sold(os, 30)
        ProductsState(false, ps.map { ProductRow(it, priv[it.id] ?: ProductPrivate(it.id), sold[it.id] ?: 0) }, cats)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProductsState())

    fun toggle(id: String) { if (!selected.remove(id)) selected.add(id) }

    /** Món sẽ thành thế nào sau thao tác; null = món này không áp được (thiếu thông tin nên chưa mở bán) */
    fun preview(r: ProductRow, a: BulkAction): Product? = when (a) {
        is BulkAction.Status -> r.product.copy(status = a.to).takeIf { a.to != ProductStatus.SELLING && a.to != ProductStatus.SOLD_OUT || r.blockers.isEmpty() }
        is BulkAction.Price -> if (r.product.needsTalk) r.product else r.product.copy(price = ProductRules.percent(r.product.price, a.percent))
        is BulkAction.Move -> r.product.copy(categoryId = a.categoryId)
    }

    fun apply(rows: List<ProductRow>, a: BulkAction, reason: String) {
        val me = auth.currentUser.value ?: return
        val edits = rows.mapNotNull { r -> preview(r, a)?.takeIf { it != r.product }?.let { ProductEdit(r.product, it, r.cost, r.cost, r.info.note, r.info.note) } }
        if (edits.isEmpty()) { messages.show("Không có món nào thay đổi"); return }
        busy = true
        viewModelScope.launch {
            catalog.saveProducts(edits, me, reason.trim()).onSuccess {
                val skipped = rows.size - edits.size
                messages.show("Đã sửa ${edits.size} món" + if (skipped > 0) ", bỏ qua $skipped món" else ""); selected.clear()
            }.onFailure { messages.show(it.message ?: "Chưa lưu được") }
            busy = false
        }
    }
}
