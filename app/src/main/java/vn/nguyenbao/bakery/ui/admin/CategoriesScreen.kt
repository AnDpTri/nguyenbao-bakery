package vn.nguyenbao.bakery.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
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
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.ui.common.UiMessages
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.Thumb
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery

data class CategoryRow(val category: Category, val products: Int, val selling: Int)

/** Quản lý danh mục: thêm, đổi tên, đổi thứ tự, xoá (chỉ xoá được danh mục trống). */
class CategoriesViewModel(private val catalog: CatalogRepository) : ViewModel() {
    val messages = UiMessages()
    val rows = combine(catalog.categories, catalog.products) { cats, ps ->
        cats.map { c -> CategoryRow(c, ps.count { it.categoryId == c.id }, ps.count { it.categoryId == c.id && it.available }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Danh mục đang sửa; id rỗng = thêm mới; null = không mở hộp thoại */
    var editing by mutableStateOf<Category?>(null)
    var deleting by mutableStateOf<Category?>(null)
    var name by mutableStateOf("")
    var description by mutableStateOf("")
    var hidden by mutableStateOf(false)
    var busy by mutableStateOf(false); private set

    fun add() { name = ""; description = ""; hidden = false; editing = Category("", "", "bow", (rows.value.orEmpty().maxOfOrNull { it.category.order } ?: 0) + 1) }
    fun edit(c: Category) { name = c.label; description = c.description; hidden = c.hidden; editing = c }

    fun save() {
        val c = editing ?: return
        val label = name.trim()
        if (label.length < 2) { messages.show("Nhập tên danh mục"); return }
        val key = MenuAdvisor.normalize(label)
        if (rows.value.orEmpty().any { it.category.id != c.id && MenuAdvisor.normalize(it.category.label) == key }) {
            messages.show("Đã có danh mục “$label”"); return
        }
        val id = c.id.ifBlank { key.replace(Regex("[^a-z0-9]+"), "-").trim('-').take(24).ifBlank { "dm" } + "-" + (System.currentTimeMillis() % 100_000) }
        run("Đã lưu danh mục “$label”") { catalog.saveCategories(listOf(c.copy(id = id, label = label, description = description.trim(), hidden = hidden))) }
        editing = null
    }

    /** Đổi chỗ với danh mục ngay trên; đánh lại số thứ tự để không bị trùng số. */
    fun moveUp(index: Int) {
        val list = rows.value.orEmpty().map { it.category }.toMutableList()
        if (index !in 1..list.lastIndex) return
        list.add(index - 1, list.removeAt(index))
        run(null) { catalog.saveCategories(list.mapIndexed { i, c -> c.copy(order = i + 1) }) }
    }

    fun delete() {
        val c = deleting ?: return
        deleting = null
        run("Đã xoá danh mục “${c.label}”") { catalog.deleteCategory(c.id) }
    }

    private fun run(ok: String?, block: suspend () -> Result<Unit>) {
        busy = true
        viewModelScope.launch {
            block().onSuccess { if (ok != null) messages.show(ok) }.onFailure { messages.show(it.message ?: "Lỗi") }
            busy = false
        }
    }
}

@Composable
fun CategoriesScreen(onBack: () -> Unit, onMessage: (String) -> Unit) {
    val vm = appViewModel { CategoriesViewModel(it.catalog) }
    val rows by vm.rows.collectAsStateWithLifecycle()
    val c = Bakery.colors
    LaunchedEffect(Unit) { vm.messages.flow.collect(onMessage) }

    Column(Modifier.fillMaxSize().background(c.surface).imePadding()) {
        TopNav("Danh mục bánh", onBack, Modifier.statusBarsPadding(), trailing = {
            PrimaryButton("Thêm", vm::add, icon = Ico.Plus, small = true, enabled = !vm.busy)
        })
        val list = rows ?: return
        if (list.isEmpty()) { EmptyState(Ico.Grid, "Chưa có danh mục nào", "Thêm danh mục", vm::add) }
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            itemsIndexed(list, key = { _, r -> r.category.id }) { i, r ->
                BakeryCard(Modifier.animateItem(), padding = PaddingValues(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.weight(1f).clickable(onClickLabel = "Sửa danh mục") { vm.edit(r.category) }, verticalAlignment = Alignment.CenterVertically) {
                            Thumb(r.category.imageKey, 48.dp)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(r.category.label, style = Bakery.type.title)
                                Text((if (r.products == 0) "Chưa có món" else "${r.products} món, ${r.selling} đang bán") + if (r.category.hidden) ". Đang ẩn với khách" else "",
                                    style = Bakery.type.muted, color = if (r.category.hidden) c.warn else c.muted)
                                if (r.category.description.isNotBlank()) Text(r.category.description, style = Bakery.type.muted, color = c.muted, maxLines = 2)
                            }
                        }
                        if (i > 0) IconCircleButton(Ico.Chevron, "Đưa ${r.category.label} lên trên", { if (!vm.busy) vm.moveUp(i) }, Modifier.rotate(-90f))
                        // Còn món thì không xoá được, nên không bày nút ra
                        if (r.products == 0) IconCircleButton(Ico.Trash, "Xoá ${r.category.label}", { vm.deleting = r.category }, tint = c.bad)
                    }
                }
            }
        }
    }
    vm.editing?.let { e ->
        AlertDialog(onDismissRequest = { vm.editing = null }, containerColor = c.surface,
            title = { Text(if (e.id.isBlank()) "Thêm danh mục" else "Sửa danh mục", style = Bakery.type.h2) },
            text = {
                Column {
                    BakeryTextField(vm.name, { vm.name = it }, label = "Tên danh mục", placeholder = "Bánh kem", maxLength = 30)
                    BakeryTextField(vm.description, { vm.description = it }, label = "Mô tả ngắn cho khách", placeholder = "Đặt trước 2 giờ, chọn được cỡ và cốt", maxLength = 80)
                    vn.nguyenbao.bakery.ui.components.ChipGroup(listOf("Hiện với khách", "Ẩn cả nhóm"), if (vm.hidden) 1 else 0, { vm.hidden = it == 1 }, Modifier.padding(top = 6.dp))
                    if (vm.hidden) Text("Các món trong nhóm cũng ẩn theo. Dùng khi hết mùa.", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 4.dp))
                }
            },
            confirmButton = { TextButton(vm::save) { Text("Lưu", color = c.primary, style = Bakery.type.label) } },
            dismissButton = { TextButton({ vm.editing = null }) { Text("Hủy", color = c.text, style = Bakery.type.label) } })
    }
    vm.deleting?.let { d ->
        AlertDialog(onDismissRequest = { vm.deleting = null }, containerColor = c.surface,
            title = { Text("Xoá danh mục “${d.label}”?", style = Bakery.type.h2) },
            text = { Text("Danh mục này không có món nào nên xoá không ảnh hưởng thực đơn.", style = Bakery.type.body, color = c.muted) },
            confirmButton = { TextButton(vm::delete) { Text("Xoá", color = c.bad, style = Bakery.type.label) } },
            dismissButton = { TextButton({ vm.deleting = null }) { Text("Hủy", color = c.text, style = Bakery.type.label) } })
    }
}
