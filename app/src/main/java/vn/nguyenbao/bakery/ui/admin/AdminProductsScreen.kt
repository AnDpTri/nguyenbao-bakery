package vn.nguyenbao.bakery.ui.admin

import androidx.compose.ui.unit.sp
import vn.nguyenbao.bakery.ui.components.Ellipsis
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Checkbox
import vn.nguyenbao.bakery.util.TimeUtil
import vn.nguyenbao.bakery.ui.orders.MoneyField
import vn.nguyenbao.bakery.ui.orders.FormDialog
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.SectionCard
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.model.SalesInsights
import vn.nguyenbao.bakery.domain.model.ProductStatus
import vn.nguyenbao.bakery.domain.model.ProductRules
import vn.nguyenbao.bakery.domain.model.Allergens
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
import vn.nguyenbao.bakery.domain.model.ASK_PRICE
import vn.nguyenbao.bakery.domain.model.needsTalk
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

/** Quản lý sản phẩm: tìm, lọc, sắp xếp, thấy ngay món nào lãi mỏng, bán chậm, thiếu thông tin; chọn nhiều món để sửa một lượt. */
@Composable
fun AdminProductsScreen(contentPadding: PaddingValues, onMessage: (String) -> Unit, onEdit: (String) -> Unit, onCategories: () -> Unit) {
    val vm = appViewModel { AdminProductsViewModel(it.catalog, it.orders, it.auth) }
    val s by vm.state.collectAsStateWithLifecycle()
    val c = Bakery.colors
    LaunchedEffect(Unit) { vm.messages.flow.collect(onMessage) }
    var action by remember { mutableStateOf<BulkAction?>(null) }
    var target by remember { mutableStateOf<List<ProductRow>>(emptyList()) }
    val picking = vm.selected.isNotEmpty()

    val key = MenuAdvisor.normalize(vm.query.trim())
    val shown = s.rows.filter { vm.category == null || it.product.categoryId == vm.category }
        .filter { vm.status == null || it.product.status == vm.status }
        .filter { !vm.incomplete || it.blockers.isNotEmpty() || it.warnings.isNotEmpty() }
        .filter { key.isEmpty() || key in MenuAdvisor.normalize(it.product.name + " " + it.product.sku) }
        .sortedWith(when (vm.sort) {
            ProductSort.NAME -> compareBy { MenuAdvisor.normalize(it.product.name) }
            ProductSort.SOLD -> compareByDescending { it.sold }
            ProductSort.UNSOLD -> compareBy { it.sold }
            ProductSort.MARGIN -> compareBy { it.margin ?: Int.MAX_VALUE }
            ProductSort.PRICE -> compareByDescending { it.product.price }
            ProductSort.UPDATED -> compareByDescending { maxOf(it.product.updatedAt, it.product.createdAt) }
        })
    Column(Modifier.fillMaxSize().background(c.surface)) {
        fun n(st: ProductStatus) = s.rows.count { it.product.status == st }
        AdminHeader("Sản phẩm", "${n(ProductStatus.SELLING)} đang bán, ${n(ProductStatus.SOLD_OUT)} tạm hết, ${n(ProductStatus.DRAFT)} bản nháp", line = false)
        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            BakeryTextField(vm.query, { vm.query = it }, Modifier.weight(1f), placeholder = "Tên hoặc mã hàng", leading = Ico.Search, filled = true)
            Spacer(Modifier.width(10.dp))
            PrimaryButton("Thêm", { onEdit("") }, icon = Ico.Plus, small = true)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 2.dp)) {
            FilterTab("Tất cả", s.rows.size, vm.status == null && !vm.incomplete) { vm.status = null; vm.incomplete = false }
            ProductStatus.entries.forEach { st -> FilterTab(st.label, n(st), vm.status == st) { vm.status = if (vm.status == st) null else st } }
            FilterTab("Thiếu thông tin", s.rows.count { it.blockers.isNotEmpty() || it.warnings.isNotEmpty() }, vm.incomplete) { vm.incomplete = !vm.incomplete }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            var sorting by remember { mutableStateOf(false) }
            var grouping by remember { mutableStateOf(false) }
            Box {
                TextLink((s.categories.firstOrNull { it.id == vm.category }?.label ?: "Mọi danh mục") + " ▾", { grouping = true })
                DropdownMenu(grouping, { grouping = false }, containerColor = c.surface) {
                    DropdownMenuItem({ Text("Mọi danh mục", style = Bakery.type.body) }, { vm.category = null; grouping = false })
                    s.categories.forEach { cat -> DropdownMenuItem({ Text(cat.label, style = Bakery.type.body) }, { vm.category = cat.id; grouping = false }) }
                    Divider()
                    DropdownMenuItem({ Text("Quản lý danh mục", style = Bakery.type.label) }, { grouping = false; onCategories() })
                }
            }
            Box(Modifier.weight(1f)) {
                TextLink("${vm.sort.label} ▾", { sorting = true })
                DropdownMenu(sorting, { sorting = false }, containerColor = c.surface) {
                    ProductSort.entries.forEach { so -> DropdownMenuItem({ Text(so.label, style = Bakery.type.body) }, { vm.sort = so; sorting = false }) }
                }
            }
            val ids = shown.map { it.product.id }
            if (shown.isNotEmpty()) TextLink(if (picking) "Bỏ chọn" else "Chọn nhiều", { if (picking) vm.selected.clear() else vm.selected.addAll(ids) })
        }
        Divider()
        if (shown.isEmpty()) {
            when {
                s.loading -> EmptyState(Ico.Cake, "Đang tải thực đơn…")
                s.rows.isEmpty() -> EmptyState(Ico.Cake, "Thực đơn chưa có món nào.", "Thêm món đầu tiên") { onEdit("") }
                else -> EmptyState(Ico.Cake, "Không có món nào khớp bộ lọc.", "Xoá bộ lọc") { vm.query = ""; vm.category = null; vm.status = null; vm.incomplete = false }
            }
            return@Column
        }
        LazyColumn(Modifier.weight(1f), state = remember(vm.category, vm.status, vm.sort) { LazyListState() },
            contentPadding = PaddingValues(bottom = if (picking) 12.dp else contentPadding.calculateBottomPadding() + 16.dp)) {
            items(shown, key = { it.product.id }) { r ->
                ProductRowCard(r, s.categories.firstOrNull { it.id == r.product.categoryId }?.label ?: "Chưa có danh mục", picking, r.product.id in vm.selected,
                    onClick = { if (picking) vm.toggle(r.product.id) else onEdit(r.product.id) }, onSelect = { vm.toggle(r.product.id) },
                    onStatus = { target = listOf(r); action = BulkAction.Status(r.product.status) })
            }
        }
        if (picking) Column(Modifier.fillMaxWidth().background(c.surface).padding(bottom = contentPadding.calculateBottomPadding())) {
            Divider()
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val rows = s.rows.filter { it.product.id in vm.selected }
                fun ask(a: BulkAction) { target = rows; action = a }
                Text("${rows.size} món", style = Bakery.type.title)
                SoftButton("Đổi trạng thái", { ask(BulkAction.Status(ProductStatus.SOLD_OUT)) })
                SoftButton("Đổi giá", { ask(BulkAction.Price(5)) })
                SoftButton("Chuyển danh mục", { ask(BulkAction.Move(s.categories.firstOrNull()?.id.orEmpty())) })
            }
        }
    }
    action?.let { a -> BulkDialog(target, a, s.categories, vm, { action = null }) { x, why -> action = null; vm.apply(target, x, why) } }
}

@Composable
private fun ProductRowCard(r: ProductRow, category: String, picking: Boolean, selected: Boolean, onClick: () -> Unit, onSelect: () -> Unit, onStatus: () -> Unit) {
    val c = Bakery.colors
    val p = r.product
    Column(Modifier.fillMaxWidth().background(if (selected) c.soft else c.surface).clickable(onClick = onClick)) {
        Row(Modifier.padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.Top) {
            if (picking) Checkbox(selected, { onSelect() }, Modifier.size(32.dp).padding(end = 4.dp))
            ProductImage(p, Modifier.size(56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).alpha(if (p.available) 1f else .45f))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ellipsis(p.name, Bakery.type.title, modifier = Modifier.weight(1f).padding(end = 8.dp))
                    Text(if (p.needsTalk) ASK_PRICE else p.price.vnd(), style = Bakery.type.label, modifier = Modifier.padding(end = 10.dp))
                }
                Ellipsis(listOf(p.sku, category).filter { it.isNotBlank() }.joinToString(", "), Bakery.type.muted, c.muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bán ${r.sold} trong 30 ngày" + if (p.needsTalk) "" else ", " + (r.margin?.let { "lãi gộp $it%" } ?: "chưa có giá vốn"), style = Bakery.type.muted,
                        color = if ((r.margin ?: 100) < SalesInsights.THIN_MARGIN) c.warn else c.muted, modifier = Modifier.weight(1f))
                    Row(Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)).clickable(onClickLabel = "Đổi trạng thái", onClick = onStatus).heightIn(min = 36.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(when (p.status) { ProductStatus.SELLING -> c.ok; ProductStatus.SOLD_OUT -> c.warn; else -> c.border }))
                        Text(" ${p.status.label} ▾", style = Bakery.type.muted, color = c.text)
                    }
                }
                val miss = r.blockers + r.warnings.filter { it != "Giá vốn" }
                if (r.blockers.isNotEmpty()) Text("Thiếu: ${miss.joinToString(", ").lowercase()}", style = Bakery.type.muted, color = c.warn, maxLines = 2, modifier = Modifier.padding(end = 10.dp))
            }
        }
        Divider()
    }
}

/** Đổi trạng thái, giá hoặc danh mục cho một hay nhiều món: xem trước kết quả, ghi lý do vào lịch sử. */
@Composable
private fun BulkDialog(rows: List<ProductRow>, start: BulkAction, categories: List<Category>, vm: AdminProductsViewModel, onDismiss: () -> Unit, onApply: (BulkAction, String) -> Unit) {
    val c = Bakery.colors
    var a by remember(start) { mutableStateOf(start) }
    var pct by remember { mutableStateOf((start as? BulkAction.Price)?.percent?.toString().orEmpty()) }
    var down by remember { mutableStateOf(false) }
    var why by remember { mutableStateOf("") }
    val changed = rows.mapNotNull { r -> vm.preview(r, a)?.takeIf { it != r.product }?.let { r to it } }
    val blocked = rows.filter { vm.preview(it, a) == null }
    FormDialog(when (start) { is BulkAction.Status -> "Đổi trạng thái"; is BulkAction.Price -> "Đổi giá bán"; is BulkAction.Move -> "Chuyển danh mục" },
        if (rows.size == 1) rows[0].product.name else "${rows.size} món đang chọn", if (changed.isEmpty()) "Chưa có thay đổi" else "Áp dụng ${changed.size} món", changed.isNotEmpty(), onDismiss, { onApply(a, why) }) {
        when (val x = a) {
            is BulkAction.Status -> {
                ChipGroup(ProductStatus.entries.map { it.label }, x.to.ordinal, { a = BulkAction.Status(ProductStatus.entries[it]) })
                Text(x.to.hint + ".", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 6.dp))
            }
            is BulkAction.Price -> {
                ChipGroup(listOf("Tăng", "Giảm"), if (down) 1 else 0, { down = it == 1; a = BulkAction.Price((pct.toIntOrNull() ?: 0) * if (down) -1 else 1) })
                BakeryTextField(pct, { pct = it.filter(Char::isDigit).take(2); a = BulkAction.Price((pct.toIntOrNull() ?: 0).coerceAtMost(90) * if (down) -1 else 1) }, Modifier.padding(top = 8.dp),
                    label = "Phần trăm", keyboardType = KeyboardType.Number)
                Text("Làm tròn đến nghìn đồng. Đơn đã đặt giữ giá cũ.", style = Bakery.type.muted, color = c.muted)
                changed.take(6).forEach { (r, p) ->
                    val loss = r.cost > 0 && p.price <= r.cost
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(p.name, style = Bakery.type.body, maxLines = 1, modifier = Modifier.weight(1f))
                        Text("${r.product.price.vnd()} → ${p.price.vnd()}" + if (loss) ", lỗ" else "", style = Bakery.type.body, color = if (loss) c.bad else c.text)
                    }
                }
                if (changed.size > 6) Text("và ${changed.size - 6} món nữa", style = Bakery.type.muted, color = c.muted)
            }
            is BulkAction.Move -> ChipGroup(categories.map { it.label }, categories.indexOfFirst { it.id == x.categoryId }, { a = BulkAction.Move(categories[it].id) })
        }
        if (blocked.isNotEmpty()) Text("Bỏ qua ${blocked.size} món còn thiếu thông tin: ${blocked.take(3).joinToString(", ") { it.product.name }}.", style = Bakery.type.muted, color = c.warn, modifier = Modifier.padding(top = 8.dp))
        BakeryTextField(why, { why = it }, Modifier.padding(top = 10.dp), label = "Lý do (lưu vào lịch sử món)", placeholder = "Ví dụ: hết xoài, giá bơ tăng", maxLength = 120)
    }
}

private val builtInImages = listOf("bow", "mango", "bento", "twenty", "couple", "burger", "pizza", "floss", "brioche")

@Composable
fun ProductEditScreen(productId: String, onClose: () -> Unit, onMessage: (String) -> Unit) {
    val vm = appViewModel(key = "edit-$productId") { ProductEditViewModel(productId, it.catalog, it.auth) }
    val data = vm.data.collectAsStateWithLifecycle().value ?: return
    val c = Bakery.colors
    LaunchedEffect(Unit) { vm.messages.flow.collect(onMessage) }
    val product = data.product
    if (product == null) {
        Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
            TopNav("Sửa sản phẩm", onClose); EmptyState(Ico.Cake, "Sản phẩm không còn tồn tại")
        }
        return
    }
    ProductEditor(data, product, vm.isNew, vm.saving, onCancel = onClose,
        onSave = { p, cost, note, img, why -> vm.save(data, p, cost, note, img, why) { msg -> onMessage(msg); onClose() } },
        onDelete = { vm.deleting = true })
    if (vm.deleting) AlertDialog(onDismissRequest = { vm.deleting = false }, containerColor = c.surface,
        title = { Text("Xóa bản nháp “${product.name}”?", style = Bakery.type.h2) },
        text = { Text("Bản nháp chưa từng bán nên xóa không ảnh hưởng đơn nào. Không khôi phục được.", style = Bakery.type.body, color = c.muted) },
        confirmButton = { TextButton({ vm.delete(product) { msg -> onMessage(msg); onClose() } }) { Text("Xóa", color = c.bad, style = Bakery.type.label) } },
        dismissButton = { TextButton({ vm.deleting = false }) { Text("Hủy", color = c.text, style = Bakery.type.label) } })
}

@Composable
private fun ProductEditor(data: ProductEditData, initial: Product, isNew: Boolean, saving: Boolean,
                          onCancel: () -> Unit, onSave: (Product, Long, String, String?, String) -> Unit, onDelete: () -> Unit) {
    val c = Bakery.colors
    val categories = data.categories
    // Theo mã món, không theo cả đối tượng: dữ liệu máy chủ đổi giữa chừng không xoá phần đang gõ
    var p by remember(initial.id) { mutableStateOf(initial) }
    var priceText by remember(initial.id) { mutableStateOf(if (initial.price > 0) initial.price.toString() else "") }
    var costText by remember(initial.id) { mutableStateOf(if (data.info.cost > 0) data.info.cost.toString() else "") }
    var note by remember(initial.id) { mutableStateOf(data.info.note) }
    var why by remember(initial.id) { mutableStateOf("") }
    var picked by remember(initial.id) { mutableStateOf<String?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    val cost = costText.toLongOrNull() ?: 0
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) picked = uri.toString() }
    val blockers = ProductRules.blockers(p.copy(imageUrl = picked ?: p.imageUrl))
    val warnings = ProductRules.warnings(p, cost)

    Column(Modifier.fillMaxSize().background(c.surface).imePadding()) {
        TopNav(if (isNew) "Thêm sản phẩm" else "Sửa sản phẩm", onCancel, Modifier.statusBarsPadding())
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            BakeryCard {
                Text("Trạng thái", style = Bakery.type.title, modifier = Modifier.padding(bottom = 8.dp))
                ChipGroup(ProductStatus.entries.map { it.label }, p.status.ordinal, { p = p.copy(status = ProductStatus.entries[it]) })
                Text(p.status.hint + ".", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 6.dp))
                if (blockers.isNotEmpty()) Text("Phải có trước khi bán: ${blockers.joinToString(", ").lowercase()}.", style = Bakery.type.body, color = c.bad, modifier = Modifier.padding(top = 4.dp))
                if (warnings.isNotEmpty()) Text("Nên bổ sung: ${warnings.joinToString(", ").lowercase()}.", style = Bakery.type.body, color = c.warn, modifier = Modifier.padding(top = 4.dp))
                if (blockers.isEmpty() && warnings.isEmpty()) Text("Đủ thông tin.", style = Bakery.type.body, color = c.ok, modifier = Modifier.padding(top = 4.dp))
            }
            SectionCard("Hình và tên") {
                Box(Modifier.fillMaxWidth().height(170.dp).clip(BakeryShapes.card)) { CakeImage(p.imageKey, Modifier.fillMaxSize(), picked ?: p.imageUrl) }
                Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton("Chọn ảnh từ máy", { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, icon = Ico.Image)
                    if (picked != null || p.imageUrl.isNotBlank()) OutlineButton("Dùng ảnh có sẵn", { picked = null; p = p.copy(imageUrl = "") }, small = true)
                }
                if (picked == null && p.imageUrl.isBlank()) {
                    FieldLabel("Hoặc chọn ảnh có sẵn")
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        builtInImages.forEach { k ->
                            CakeImage(k, Modifier.weight(1f).height(36.dp).clip(BakeryShapes.thumb).alpha(if (k == p.imageKey) 1f else .5f)
                                .clickable { p = p.copy(imageKey = k) }, contentDescription = k)
                        }
                    }
                }
                BakeryTextField(p.name, { p = p.copy(name = it) }, label = "Tên bánh", maxLength = 40)
                BakeryTextField(p.sku, { p = p.copy(sku = it) }, label = "Mã hàng (nội bộ)", placeholder = "Ví dụ: BK-001", maxLength = 20)
                FieldLabel("Danh mục")
                ChipGroup(categories.map { it.label + if (it.hidden) " (đang ẩn)" else "" }, categories.indexOfFirst { it.id == p.categoryId }, { p = p.copy(categoryId = categories[it].id) }, Modifier.padding(bottom = 10.dp))
                BakeryTextField(p.description, { p = p.copy(description = it) }, label = "Mô tả", singleLine = false, minLines = 3, maxLength = 300)
                Chip("Tiệm gợi ý", p.bestSeller, { p = p.copy(bestSeller = !p.bestSeller) }, icon = if (p.bestSeller) Ico.Check else Ico.Plus)
            }
            SectionCard("Giá và lãi") {
                FieldLabel("Cách bán")
                Box(Modifier.padding(bottom = 10.dp)) { ChipFlow {
                    Chip("Bánh kem (chọn cỡ)", p.sized, { p = p.copy(sized = true) })
                    Chip("Bán theo đơn vị", !p.sized, { p = p.copy(sized = false) })
                } }
                if (!p.sized) BakeryTextField(p.unit, { p = p.copy(unit = it) }, label = "Đơn vị bán", placeholder = "miếng, hộp 4 cái…", maxLength = 20)
                if (p.needsTalk) Text("Bánh kem không niêm yết giá: khách thấy “$ASK_PRICE”, tiệm báo giá trong phiếu chốt sau khi trao đổi.", style = Bakery.type.muted, color = c.muted)
                else {
                    MoneyField(priceText, { priceText = it; p = p.copy(price = it.toLongOrNull() ?: 0) }, "Giá mỗi đơn vị", Modifier.padding(bottom = 8.dp))
                    MoneyField(costText, { costText = it }, "Giá vốn mỗi đơn vị", Modifier.padding(bottom = 6.dp))
                    val m = ProductRules.margin(p.price, cost)
                    Text(if (m == null) "Nhập tiền nguyên liệu và hộp để biết lãi. Chỉ quản trị thấy giá vốn." else "Lãi gộp ${(p.price - cost).vnd()}, bằng $m% giá bán. Chỉ quản trị thấy giá vốn.",
                        style = Bakery.type.muted, color = if (m != null && m < SalesInsights.THIN_MARGIN) c.warn else c.muted)
                    if (!isNew && p.price != initial.price) Text("Giá mới áp cho đơn đặt từ bây giờ, đơn cũ giữ ${initial.price.vnd()}.", style = Bakery.type.muted, color = c.muted)
                }
            }
            SectionCard("Khách cần biết") {
                BakeryTextField(p.ingredients, { p = p.copy(ingredients = it) }, label = "Thành phần chính", placeholder = "Bột mì, trứng, sữa, bơ…", singleLine = false, minLines = 2, maxLength = 200)
                FieldLabel("Có chất dễ gây dị ứng")
                Box(Modifier.padding(bottom = 10.dp)) { ChipFlow {
                    Allergens.forEach { a -> Chip(a, a in p.allergens, { p = p.copy(allergens = if (a in p.allergens) p.allergens - a else p.allergens + a, allergensChecked = true) }) }
                    Chip("Không có chất nào", p.allergensChecked && p.allergens.isEmpty(), { p = p.copy(allergens = emptyList(), allergensChecked = true) })
                } }
                if (!p.allergensChecked) Text("Chưa khai báo thì trang bánh không hiện mục này với khách.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(bottom = 8.dp))
                BakeryTextField(p.storage, { p = p.copy(storage = it) }, label = "Bảo quản, hạn dùng", placeholder = "Ngăn mát 2–6°C, dùng trong 2 ngày", maxLength = 120)
            }
            SectionCard("Sức làm") {
                BakeryTextField(if (p.leadHours > 0) p.leadHours.toString() else "", { p = p.copy(leadHours = (it.filter(Char::isDigit).take(3).toIntOrNull() ?: 0).coerceAtMost(168)) },
                    label = "Khách phải đặt trước (giờ)", placeholder = "0 = không cần", keyboardType = KeyboardType.Number)
                BakeryTextField(if (p.dailyLimit > 0) p.dailyLimit.toString() else "", { p = p.copy(dailyLimit = it.filter(Char::isDigit).take(4).toIntOrNull() ?: 0) },
                    label = "Làm được tối đa mỗi ngày", placeholder = "0 = không giới hạn", keyboardType = KeyboardType.Number)
                Text("Đơn vượt mức vẫn gửi được, tiệm được cảnh báo trước khi nhận.", style = Bakery.type.muted, color = c.muted)
            }
            SectionCard("Nội bộ") {
                BakeryTextField(note, { note = it }, label = "Ghi chú, khách không thấy", placeholder = "Công thức, nơi lấy nguyên liệu…", singleLine = false, minLines = 2, maxLength = 300)
                if (!isNew) BakeryTextField(why, { why = it }, label = "Lý do sửa lần này", placeholder = "Ví dụ: giá bơ tăng", maxLength = 120)
                val h = data.info.history
                if (h.isNotEmpty()) TextLink(if (showHistory) "Ẩn lịch sử" else "Lịch sử sửa (${h.size}) ›", { showHistory = !showHistory })
                if (showHistory) h.asReversed().take(30).forEach { x ->
                    Divider(Modifier.padding(vertical = 6.dp))
                    Text(if (x.from.isBlank() && x.to.isBlank()) x.field else "${x.field}: ${x.from.ifBlank { "trống" }} → ${x.to.ifBlank { "trống" }}", style = Bakery.type.body)
                    Text("${x.by}, ${TimeUtil.receiveLabel(x.at)}" + if (x.reason.isNotBlank()) ". ${x.reason}" else "", style = Bakery.type.muted, color = c.muted)
                }
            }
            if (!isNew && initial.status == ProductStatus.DRAFT) OutlineButton("Xóa bản nháp", onDelete, Modifier.padding(18.dp), icon = Ico.Trash, small = true)
            else if (!isNew) Text("Món đã từng bán thì không xóa được, chuyển sang Ngừng bán để giữ lịch sử đơn.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(18.dp))
            Spacer(Modifier.height(8.dp))
        }
        ActionBar(Modifier.navigationBarsPadding()) {
            OutlineButton("Hủy", onCancel)
            PrimaryButton(if (p.status == ProductStatus.DRAFT) "Lưu bản nháp" else "Lưu", { onSave(p, cost, note, picked, why) }, Modifier.weight(1f), loading = saving)
        }
    }
}
