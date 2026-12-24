package vn.nguyenbao.bakery.ui.admin

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyListState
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

@Composable
fun AdminProductsScreen(contentPadding: PaddingValues, onMessage: (String) -> Unit, onEdit: (String) -> Unit, onCategories: () -> Unit) {
    val vm = appViewModel { AdminProductsViewModel(it.catalog) }
    val (products, categories) = vm.state.collectAsStateWithLifecycle().value
    val c = Bakery.colors
    LaunchedEffect(Unit) { vm.messages.flow.collect(onMessage) }

    val key = MenuAdvisor.normalize(vm.query.trim())
    val shown = products.filter { vm.category == null || it.categoryId == vm.category }.filter { key.isEmpty() || key in MenuAdvisor.normalize(it.name) }
    Column(Modifier.fillMaxSize().background(c.background)) {
        AdminHeader("Sản phẩm", "${products.count { it.available }} đang bán · ${products.count { !it.available }} đang ẩn")
        Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            BakeryTextField(vm.query, { vm.query = it }, Modifier.weight(1f), placeholder = "Tìm sản phẩm", leading = Ico.Search)
            Spacer(Modifier.width(10.dp))
            PrimaryButton("Thêm", { onEdit("") }, icon = Ico.Plus, small = true)
        }
        // Lọc theo danh mục, và lối vào màn quản lý danh mục
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton("Quản lý danh mục", onCategories, icon = Ico.Grid)
            Chip("Tất cả", vm.category == null, { vm.category = null })
            categories.forEach { cat -> Chip(cat.label, vm.category == cat.id, { vm.category = cat.id }) }
        }
        if (shown.isEmpty()) { EmptyState(Ico.Cake, "Chưa có sản phẩm"); return }
        LazyColumn(state = remember(vm.category) { LazyListState() }, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown, key = { it.id }) { p ->
                BakeryCard(padding = PaddingValues(10.dp), onClick = { onEdit(p.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProductImage(p, Modifier.size(60.dp).clip(BakeryShapes.thumb).alpha(if (p.available) 1f else .45f))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(p.name, style = Bakery.type.title, maxLines = 1)
                            Text((categories.firstOrNull { it.id == p.categoryId }?.label ?: "") + " · Đã bán ${p.sold}", style = Bakery.type.muted, color = c.muted)
                            PriceLabel(p, 13f)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Switch(p.available, { vm.toggleAvailable(p) }, colors = SwitchDefaults.colors(
                                checkedThumbColor = c.onPrimary, checkedTrackColor = c.primary, uncheckedTrackColor = c.soft, uncheckedBorderColor = c.border))
                            Text(if (p.available) "Đang bán" else "Đang ẩn", style = Bakery.type.muted, color = if (p.available) c.ok else c.muted)
                        }
                    }
                }
            }
        }
    }
}

private val builtInImages = listOf("bow", "mango", "bento", "twenty", "couple", "burger", "pizza", "floss", "brioche")

@Composable
fun ProductEditScreen(productId: String, onClose: () -> Unit, onMessage: (String) -> Unit) {
    val vm = appViewModel(key = "edit-$productId") { ProductEditViewModel(productId, it.catalog) }
    val data = vm.data.collectAsStateWithLifecycle().value
    val c = Bakery.colors
    LaunchedEffect(Unit) { vm.messages.flow.collect(onMessage) }
    val product = data?.first
    if (data == null) return
    if (product == null) {
        Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
            TopNav("Sửa sản phẩm", onClose); EmptyState(Ico.Cake, "Sản phẩm không còn tồn tại")
        }
        return
    }
    ProductEditor(product, vm.isNew, data.second, vm.saving,
        onCancel = onClose,
        onSave = { p, img -> vm.save(p, img) { msg -> onMessage(msg); onClose() } },
        onDelete = { vm.deleting = true })
    if (vm.deleting) AlertDialog(onDismissRequest = { vm.deleting = false }, containerColor = c.surface,
        title = { Text("Xóa “${product.name}”?", style = Bakery.type.h2) },
        text = { Text("Sản phẩm bị xóa khỏi thực đơn. Đơn cũ vẫn giữ tên và giá lúc đặt. Nên dùng “Ẩn” nếu chỉ tạm ngừng bán.", style = Bakery.type.body, color = c.muted) },
        confirmButton = { TextButton({ vm.delete(product) { msg -> onMessage(msg); onClose() } }) { Text("Xóa", color = c.bad, style = Bakery.type.label) } },
        dismissButton = { TextButton({ vm.deleting = false }) { Text("Hủy", color = c.text, style = Bakery.type.label) } })
}

@Composable
private fun ProductEditor(initial: Product, isNew: Boolean, categories: List<Category>, saving: Boolean,
                          onCancel: () -> Unit, onSave: (Product, String?) -> Unit, onDelete: () -> Unit) {
    val c = Bakery.colors
    var p by remember(initial) { mutableStateOf(initial) }
    var priceText by remember(initial) { mutableStateOf(if (initial.price > 0) initial.price.toString() else "") }
    var picked by remember(initial) { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) picked = uri.toString() }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        TopNav(if (isNew) "Thêm sản phẩm" else "Sửa sản phẩm", onCancel, Modifier.statusBarsPadding())
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth().height(170.dp).clip(BakeryShapes.card)) {
                CakeImage(p.imageKey, Modifier.fillMaxSize(), picked ?: p.imageUrl)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("Chọn ảnh từ máy", { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, icon = Ico.Image)
                if (picked != null || p.imageUrl.isNotBlank()) OutlineButton("Dùng ảnh có sẵn", { picked = null; p = p.copy(imageUrl = "") }, small = true)
            }
            if (picked == null && p.imageUrl.isBlank()) {
                FieldLabel("Hoặc chọn ảnh có sẵn")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    builtInImages.forEach { k ->
                        CakeImage(k, Modifier.weight(1f).height(36.dp).clip(BakeryShapes.thumb).alpha(if (k == p.imageKey) 1f else .5f)
                            .clickable { p = p.copy(imageKey = k) }, contentDescription = k)
                    }
                }
            }
            BakeryTextField(p.name, { p = p.copy(name = it) }, label = "Tên bánh", maxLength = 40)
            Column { FieldLabel("Danh mục"); ChipGroup(categories.map { it.label }, categories.indexOfFirst { it.id == p.categoryId }, { p = p.copy(categoryId = categories[it].id) }) }
            Column {
                FieldLabel("Cách bán")
                ChipFlow {
                    Chip("Bánh kem (chọn cỡ)", p.sized, { p = p.copy(sized = true) })
                    Chip("Bán theo đơn vị", !p.sized, { p = p.copy(sized = false) })
                }
            }
            BakeryTextField(priceText, { priceText = it.filter(Char::isDigit).take(9); p = p.copy(price = priceText.toLongOrNull() ?: 0) },
                label = if (p.sized) "Giá cỡ 16cm (đồng)" else "Giá mỗi đơn vị (đồng)", keyboardType = KeyboardType.Number)
            if (!p.sized) BakeryTextField(p.unit, { p = p.copy(unit = it) }, label = "Đơn vị bán", placeholder = "miếng, hộp 4 cái…", maxLength = 20)
            BakeryTextField(p.description, { p = p.copy(description = it) }, label = "Mô tả", singleLine = false, minLines = 3, maxLength = 300)
            BakeryTextField(p.ingredients, { p = p.copy(ingredients = it) }, label = "Thành phần chính", placeholder = "Bột mì, trứng, sữa, bơ…",
                singleLine = false, minLines = 2, maxLength = 200)
            ChipFlow {
                Chip("Đang bán", p.available, { p = p.copy(available = !p.available) }, icon = if (p.available) Ico.Check else Ico.Plus)
                Chip("Gắn nhãn Bán chạy", p.bestSeller, { p = p.copy(bestSeller = !p.bestSeller) }, icon = if (p.bestSeller) Ico.Check else Ico.Plus)
            }
            if (!isNew) OutlineButton("Xóa sản phẩm", onDelete, icon = Ico.Trash, small = true)
            Spacer(Modifier.height(8.dp))
        }
        ActionBar(Modifier.navigationBarsPadding()) {
            OutlineButton("Hủy", onCancel)
            PrimaryButton("Lưu", { onSave(p, picked) }, Modifier.weight(1f), loading = saving)
        }
    }
}

