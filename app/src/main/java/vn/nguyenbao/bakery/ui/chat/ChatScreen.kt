package vn.nguyenbao.bakery.ui.chat

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.Color
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ellipsis
import vn.nguyenbao.bakery.util.TimeUtil
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.model.ChatMessage
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ProductSuggestion
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.domain.repository.AdvisorRepository
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.Chip
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.ProductImage
import vn.nguyenbao.bakery.ui.components.SeasonFrame
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

private val quickQuestions = listOf("Bánh cho 10 người, tầm 400k", "Bánh dưới 300k", "Có bánh trà xanh không?", "Phí giao hàng?", "Giờ mở cửa?", "Đặt riêng")

@Composable
fun ChatScreen(onBack: () -> Unit, onOpenProduct: (String, Int) -> Unit, onCustomOrder: () -> Unit) {
    val vm = appViewModel { ChatViewModel(it.advisor, it.catalog, it.auth, it.chats) }
    val products by vm.products.collectAsStateWithLifecycle()
    val c = Bakery.colors
    val list = rememberLazyListState()
    LaunchedEffect(vm.messages.size, vm.typing) { list.animateScrollToItem((vm.messages.size + if (vm.typing) 1 else 0).coerceAtLeast(1) - 1) }

    if (vm.historyOpen) HistorySheet(vm)
    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        SeasonFrame(Modifier.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconCircleButton(Ico.Back, "Quay lại", onBack)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                BIcon(Ico.Spark, size = 20.dp, tint = c.onPrimary)
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("Tư vấn chọn bánh", style = Bakery.type.title)
                Text("● Gợi ý từ tủ bánh hôm nay", style = Bakery.type.muted.copy(fontSize = 12.sp), color = c.ok)
            }
            IconCircleButton(Ico.Clock, "Lịch sử tư vấn", { vm.historyOpen = true })
            Spacer(Modifier.width(8.dp))
            IconCircleButton(Ico.Plus, "Cuộc trò chuyện mới", vm::startNew)
        }
        }
        LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(vm.messages) { _, m -> Box(Modifier.appearIn()) { MessageItem(m, products, onOpenProduct, onCustomOrder) } }
            if (vm.typing) item { Bubble(false) { TypingDots() } }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            quickQuestions.forEach { q -> Chip(q, false, { if (q == "Đặt riêng") onCustomOrder() else vm.send(q) }) }
        }
        Row(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                vm.draft, { vm.draft = it.take(300) }, Modifier.weight(1f), singleLine = true,
                placeholder = { Text("Hỏi về bánh, giá, giao hàng…", style = Bakery.type.body, color = c.muted) },
                shape = BakeryShapes.pill, textStyle = Bakery.type.body.copy(color = c.text),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { vm.send() }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.primary, unfocusedBorderColor = c.border,
                    focusedContainerColor = c.background, unfocusedContainerColor = c.background, cursorColor = c.primary),
            )
            Spacer(Modifier.width(10.dp))
            IconCircleButton(Ico.Send, "Gửi", { vm.send() }, background = c.primary, tint = c.onPrimary, border = false)
        }
    }
}

/** Danh sách các cuộc tư vấn đã lưu: chạm để xem lại và hỏi tiếp. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistorySheet(vm: ChatViewModel) {
    val c = Bakery.colors
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = { vm.historyOpen = false }, containerColor = c.background) {
        Text("Lịch sử tư vấn", style = Bakery.type.h1, modifier = Modifier.padding(horizontal = 18.dp))
        if (sessions.isEmpty()) EmptyState(Ico.Chat, "Bạn chưa có cuộc tư vấn nào. Hỏi trợ lý một câu, cuộc trò chuyện sẽ được lưu ở đây.")
        LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sessions, key = { it.id }) { s ->
                BakeryCard(padding = PaddingValues(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), onClick = { vm.open(s) },
                    background = if (s.id == vm.sessionId) c.accentSoft else c.surface) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Ellipsis(s.title, Bakery.type.title)
                            Text("${TimeUtil.receiveLabel(s.updatedAt)} · ${s.messages.count { it.fromUser }} câu hỏi", style = Bakery.type.muted, color = c.muted)
                        }
                        IconCircleButton(Ico.Trash, "Xoá cuộc tư vấn ${s.title}", { vm.delete(s) }, border = false, background = Color.Transparent, tint = c.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun Bubble(fromUser: Boolean, content: @Composable () -> Unit) {
    val c = Bakery.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start) {
        Box(
            Modifier.widthIn(max = 290.dp)
                .clip(RoundedCornerShape(18.dp, 18.dp, if (fromUser) 4.dp else 18.dp, if (fromUser) 18.dp else 4.dp))
                .background(if (fromUser) c.primary else c.surface).padding(horizontal = 14.dp, vertical = 10.dp),
        ) { content() }
    }
}

@Composable
private fun MessageItem(m: ChatMessage, products: List<Product>, onOpenProduct: (String, Int) -> Unit, onCustomOrder: () -> Unit) {
    val c = Bakery.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Bubble(m.fromUser) { Text(m.text, style = Bakery.type.body, color = if (m.fromUser) c.onPrimary else c.text) }
        if (m.suggestions.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            m.suggestions.forEach { s -> products.firstOrNull { it.id == s.productId }?.let { SuggestionCard(it, s, onOpenProduct) } }
        }
        if (m.suggestCustomOrder) SoftButton("Mở mục Đặt riêng ›", onCustomOrder)
    }
}

@Composable
private fun SuggestionCard(p: Product, s: ProductSuggestion, onOpen: (String, Int) -> Unit) {
    val c = Bakery.colors
    val price = p.price + if (p.sized) ShopConfig.sizes[s.sizeIndex].extra else 0
    Column(Modifier.width(150.dp).clip(BakeryShapes.card).background(c.surface).clickable { onOpen(p.id, s.sizeIndex) }.padding(8.dp)) {
        ProductImage(p, Modifier.fillMaxWidth().height(96.dp).clip(BakeryShapes.thumb))
        Text(p.name, style = Bakery.type.title.copy(fontSize = 13.5.sp), maxLines = 1, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Price(price, 13f) }
            Text(if (p.sized) ShopConfig.sizes[s.sizeIndex].label else p.unit, style = Bakery.type.muted, color = c.muted, textAlign = TextAlign.End, maxLines = 1)
        }
    }
}

/** Ba chấm nhấp nháy thay cho chữ "đang gõ…". */
@Composable
private fun TypingDots() {
    val c = Bakery.colors
    val t = rememberInfiniteTransition(label = "typing")
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        repeat(3) { i ->
            val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(
                tween(500, delayMillis = i * 150), RepeatMode.Reverse), label = "d$i")
            Box(Modifier.size(7.dp).clip(CircleShape).background(c.muted.copy(alpha = a)))
        }
    }
}
