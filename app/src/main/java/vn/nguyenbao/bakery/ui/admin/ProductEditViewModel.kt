package vn.nguyenbao.bakery.ui.admin

import vn.nguyenbao.bakery.domain.model.needsTalk
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.domain.model.Category
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ProductEdit
import vn.nguyenbao.bakery.domain.model.ProductPrivate
import vn.nguyenbao.bakery.domain.model.ProductRules
import vn.nguyenbao.bakery.domain.model.ProductStatus
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.ui.common.UiMessages
import vn.nguyenbao.bakery.util.TimeUtil

data class ProductEditData(val product: Product?, val info: ProductPrivate, val categories: List<Category>)

/** Màn thêm/sửa một sản phẩm (route riêng, không có thanh tab). productId rỗng = thêm mới, bắt đầu là bản nháp. */
class ProductEditViewModel(private val productId: String, private val catalog: CatalogRepository, private val auth: AuthRepository) : ViewModel() {
    val isNew = productId.isBlank()
    var saving by mutableStateOf(false); private set
    var deleting by mutableStateOf(false)
    val messages = UiMessages()

    val data = combine(catalog.products, catalog.categories, catalog.privates) { ps, cats, priv ->
        val p = if (isNew) Product(id = "", name = "", categoryId = cats.firstOrNull()?.id.orEmpty(), price = 0, sized = true, imageKey = "bow", status = ProductStatus.DRAFT)
                else ps.firstOrNull { it.id == productId }
        ProductEditData(p, priv[productId] ?: ProductPrivate(productId), cats)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(before: ProductEditData, p: Product, cost: Long, note: String, pickedImage: String?, reason: String, onDone: (String) -> Unit) {
        val me = auth.currentUser.value ?: return
        if (p.name.trim().length < 2) { messages.show("Nhập tên bánh"); return }
        val missing = ProductRules.blockers(p.copy(imageUrl = pickedImage ?: p.imageUrl))
        if (missing.isNotEmpty() && p.visible) { messages.show("Chưa mở bán được, còn thiếu: ${missing.joinToString(", ").lowercase()}. Hãy lưu bản nháp."); return }
        saving = true
        viewModelScope.launch {
            val now = TimeUtil.now()
            val id = p.id.ifBlank { slug(p.name) + "-" + (now % 100_000) }
            var after = p.copy(id = id, name = p.name.trim(), sku = p.sku.trim().uppercase(), description = p.description.trim(), unit = if (p.sized) "" else p.unit.trim(), price = if (p.needsTalk) 0 else p.price,
                ingredients = p.ingredients.trim(), storage = p.storage.trim(), createdAt = if (isNew) now else p.createdAt)
            if (pickedImage != null) {
                catalog.uploadProductImage(id, pickedImage).onSuccess { after = after.copy(imageUrl = it) }
                    .onFailure { messages.show("Không tải được ảnh: ${it.message}"); saving = false; return@launch }
            }
            val edit = ProductEdit(if (isNew) null else before.product, after, before.info.cost, cost, before.info.note, note.trim())
            catalog.saveProducts(listOf(edit), me, reason.trim()).onSuccess { onDone("Đã lưu “${after.name}”, ${after.status.label.lowercase()}") }
                .onFailure { messages.show(it.message ?: "Chưa lưu được") }
            saving = false
        }
    }

    fun delete(p: Product, onDone: (String) -> Unit) {
        deleting = false
        viewModelScope.launch {
            catalog.deleteProduct(p).onSuccess { onDone("Đã xóa bản nháp “${p.name}”") }.onFailure { messages.show(it.message ?: "Lỗi") }
        }
    }

    private fun slug(s: String) = MenuAdvisor.normalize(s).replace(Regex("[^a-z0-9]+"), "-").trim('-').take(24).ifBlank { "banh" }
}
