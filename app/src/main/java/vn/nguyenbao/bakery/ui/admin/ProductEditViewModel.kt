package vn.nguyenbao.bakery.ui.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.domain.model.Category
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.ui.common.UiMessages
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.ActionBar
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.CakeImage
import vn.nguyenbao.bakery.ui.components.Chip
import vn.nguyenbao.bakery.ui.components.ChipFlow
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.FieldLabel
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PriceLabel
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.ProductImage
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

/** Màn thêm/sửa một sản phẩm (route riêng, không có thanh tab). productId rỗng = thêm mới. */
class ProductEditViewModel(private val productId: String, private val catalog: CatalogRepository) : ViewModel() {
    val isNew = productId.isBlank()
    var saving by mutableStateOf(false); private set
    var deleting by mutableStateOf(false)
    val messages = UiMessages()

    val data = combine(catalog.products, catalog.categories) { ps, cats ->
        val p = if (isNew) Product(id = "", name = "", categoryId = cats.firstOrNull()?.id.orEmpty(), price = 0, sized = true, imageKey = "bow")
                else ps.firstOrNull { it.id == productId }
        p to cats
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(p: Product, pickedImage: String?, onDone: (String) -> Unit) {
        val err = when {
            p.name.trim().length < 2 -> "Nhập tên bánh"
            p.price < 1_000 -> "Nhập giá hợp lệ"
            !p.sized && p.unit.isBlank() -> "Nhập đơn vị bán (ví dụ: miếng, hộp 4 cái)"
            p.categoryId.isBlank() -> "Chọn danh mục"
            else -> null
        }
        if (err != null) { messages.show(err); return }
        saving = true
        viewModelScope.launch {
            val id = p.id.ifBlank { slug(p.name) + "-" + (System.currentTimeMillis() % 100_000) }
            var product = p.copy(id = id, name = p.name.trim(), description = p.description.trim(), unit = if (p.sized) "" else p.unit.trim(),
                ingredients = p.ingredients.trim(), createdAt = if (isNew) System.currentTimeMillis() else p.createdAt)
            if (pickedImage != null) {
                catalog.uploadProductImage(id, pickedImage).onSuccess { product = product.copy(imageUrl = it) }
                    .onFailure { messages.show("Không tải được ảnh: ${it.message}"); saving = false; return@launch }
            }
            catalog.saveProduct(product).onSuccess { onDone("Đã lưu “${product.name}”") }.onFailure { messages.show(it.message ?: "Lỗi") }
            saving = false
        }
    }

    fun delete(p: Product, onDone: (String) -> Unit) {
        deleting = false
        viewModelScope.launch {
            catalog.deleteProduct(p.id).onSuccess { onDone("Đã xóa “${p.name}”") }.onFailure { messages.show(it.message ?: "Lỗi") }
        }
    }

    private fun slug(s: String) = MenuAdvisor.normalize(s).replace(Regex("[^a-z0-9]+"), "-").trim('-').take(24).ifBlank { "banh" }
}
