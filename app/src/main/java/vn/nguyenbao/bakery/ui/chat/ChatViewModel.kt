package vn.nguyenbao.bakery.ui.chat

import vn.nguyenbao.bakery.domain.model.Side
import kotlinx.coroutines.flow.map
import vn.nguyenbao.bakery.data.advisor.AdvisorGuards
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.domain.repository.ContactRepository
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.ContactFlow
import vn.nguyenbao.bakery.domain.model.Contact
import vn.nguyenbao.bakery.domain.model.shownTo
import kotlinx.coroutines.flow.combine
import android.util.Log
import java.util.UUID
import kotlinx.coroutines.flow.flowOf
import vn.nguyenbao.bakery.domain.model.ChatSession
import vn.nguyenbao.bakery.domain.repository.ChatHistoryRepository
import vn.nguyenbao.bakery.util.TimeUtil
import androidx.compose.animation.core.animateFloat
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
import vn.nguyenbao.bakery.ui.common.CopyPool
import vn.nguyenbao.bakery.ui.custom.CustomOrderViewModel
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.Chip
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.components.Price
import vn.nguyenbao.bakery.ui.components.ProductImage
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

class ChatViewModel(private val advisor: AdvisorRepository, private val catalog: CatalogRepository, private val auth: AuthRepository,
                    private val chats: ChatHistoryRepository, private val contacts: ContactRepository, orders: OrderRepository) : ViewModel() {
    val messages = mutableStateListOf<ChatMessage>()
    var draft by mutableStateOf("")
    var typing by mutableStateOf(false); private set
    val products = combine(catalog.products, catalog.categories) { ps, cs -> ps.shownTo(cs) }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sourceName get() = advisor.sourceName

    private val uid = auth.currentUser.value?.uid
    /** Các cuộc tư vấn đã lưu của khách, mới nhất trước */
    val sessions = (if (uid == null) flowOf(emptyList()) else chats.sessions(uid))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    var historyOpen by mutableStateOf(false)
    var sessionId by mutableStateOf(newId()); private set
    private var startedAt = 0L

    // ---- Người của tiệm: cuộc nói chuyện riêng, trợ lý tự động không chen vào
    val me get() = auth.currentUser.value
    val contact = (if (uid == null) flowOf(null) else contacts.of(uid)).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    /** Yêu cầu bánh đang trao đổi: nói chuyện ngay trong đơn để gắn với phiếu chốt */
    val talks = (if (uid == null) flowOf(emptyList()) else orders.ordersOf(uid)).map { l -> l.filter { it.needsQuote && (it.status == OrderStatus.WAITING || it.status == OrderStatus.QUOTED) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private var picked by mutableStateOf<Boolean?>(null)
    /** Một khung nhắn: trợ lý đỡ trước, tiệm chưa bị báo. Khách gọi người của tiệm (hoặc cuộc với tiệm còn mở) thì trợ lý im. */
    fun human(c: Contact?) = !ordering && (c?.open == true || picked == true)

    // ---- Đặt bánh riêng: vẫn khung chat này, trợ lý chuyển sang hỏi và ghi phiếu
    var ordering by mutableStateOf(false); private set
    /** [withPhoto]: khách vừa gửi ảnh mẫu nên nói rõ ảnh đã nằm trong phiếu */
    fun startOrder(withPhoto: Boolean = false) {
        if (typing) return
        val hello = !ordering
        ordering = true
        if (!asked) messages.clear() // chưa nói gì thì khỏi chào hai lần
        if (withPhoto) messages += ChatMessage(false, "Em đã kẹp ảnh vào phiếu đặt bánh, người của tiệm sẽ xem ảnh này." + if (hello) " Bánh dành cho dịp nào và khoảng mấy người ăn ạ?" else "")
        else if (hello) messages += ChatMessage(false, CopyPool.agentHello)
    }
    /** Khách đã kể với trợ lý hoặc với tiệm trong hai ngày qua thì phiếu nhặt sẵn, khỏi hỏi lại từ đầu. */
    fun startOrderFrom(slip: CustomOrderViewModel) {
        if (typing || ordering) return
        val fresh = contact.value?.messages.orEmpty().filter { it.at > TimeUtil.now() - 2 * 86_400_000L }.map { ChatMessage(it.side == Side.CUSTOMER, it.text) }
        val told = (fresh + messages.dropWhile { !it.fromUser }).takeLast(12)
        if (told.none { it.fromUser }) return startOrder()
        ordering = true; typing = true
        viewModelScope.launch { messages += slip.ask(told, "Mình muốn đặt bánh riêng. Bạn ghi vào phiếu những điều mình đã nói ở trên rồi hỏi tiếp mục còn thiếu."); typing = false; persist() }
    }
    fun stopOrder(slip: CustomOrderViewModel) { if (typing) return; ordering = false; slip.resetSlip(); messages += ChatMessage(false, "Em đã bỏ phiếu đặt bánh. Bạn cần hỏi gì thêm cứ nhắn em ạ.") }
    fun backToAdvisor() { picked = null; cakeId = ""; say = "" }
    /** Số tin với tiệm đã có trước đoạn hỏi trợ lý lần này, để xếp đúng thứ tự trong khung nhắn */
    var before by mutableStateOf(0); private set
    var say by mutableStateOf("")
    /** Bánh khách đang hỏi, gửi kèm tin nhắn kế tiếp */
    var cakeId by mutableStateOf(""); private set
    fun askAbout(id: String) { picked = true; cakeId = id; if (say.isBlank()) say = "Mình muốn hỏi bánh này ạ." }
    fun dropCake() { cakeId = "" }
    var sending by mutableStateOf(false); private set
    var contactError by mutableStateOf<String?>(null); private set
    val asked get() = messages.any { it.fromUser }

    private fun transcript() = messages.dropWhile { !it.fromUser }.filter { it.text.isNotBlank() }.joinToString("\n") { (if (it.fromUser) "Khách: " else "Trợ lý tự động: ") + it.text }.takeLast(ContactFlow.AI_MAX)

    /** Khách yêu cầu gặp tiệm: lúc này chủ tiệm mới được báo, kèm đoạn vừa hỏi để khách khỏi kể lại. Chưa hỏi gì thì để khách tự viết câu đầu. */
    fun callShop(words: String = "") {
        if (typing || sending) return
        val last = messages.lastOrNull { it.fromUser }?.text
        when {
            words.isNotBlank() -> toShop(words)
            last == null -> { before = contact.value?.messages.orEmpty().size; picked = true; ordering = false }
            else -> toShop("Mình cần người của tiệm trả lời giúp: “${last.take(300)}”")
        }
    }

    fun sayToShop() = toShop(say)

    private fun toShop(words: String) {
        val u = me ?: return
        val text = words.trim()
        if (text.isEmpty() || sending) return
        val had = contact.value
        if (had?.open != true && picked != true) before = had?.messages.orEmpty().size
        sending = true; contactError = null
        viewModelScope.launch {
            contacts.send(u, u.uid, text, if (asked) transcript() else "", product = cakeId).onSuccess { say = ""; draft = ""; cakeId = ""; picked = true; ordering = false }.onFailure { contactError = it.message }
            sending = false
        }
    }

    init { startNew() }

    private fun newId() = UUID.randomUUID().toString()

    fun startNew() {
        if (typing) return
        sessionId = newId(); startedAt = 0; historyOpen = false; ordering = false
        val name = auth.currentUser.value?.shortName?.takeIf { it.isNotBlank() }
        messages.clear()
        messages += ChatMessage(false, CopyPool.chatHelloFor(name))
    }

    /** Mở lại cuộc tư vấn cũ, hỏi tiếp được ngay trong đó. */
    fun open(s: ChatSession) {
        if (typing) return
        sessionId = s.id; startedAt = s.createdAt; historyOpen = false; ordering = false
        messages.clear(); messages.addAll(s.messages)
    }

    fun delete(s: ChatSession) {
        val u = uid ?: return
        if (typing && s.id == sessionId) return // đang chờ trả lời thì lưu lại ngay sau đó, xoá sẽ không có tác dụng
        viewModelScope.launch { chats.delete(u, s.id) }
        if (s.id == sessionId) { val keep = historyOpen; startNew(); historyOpen = keep }
    }

    /** Lưu sau mỗi lượt. Chỉ lưu khi khách đã hỏi; lỗi mạng thì Firestore tự gửi lại khi có mạng. */
    private fun persist() {
        val u = uid ?: return
        val first = messages.firstOrNull { it.fromUser } ?: return
        val now = TimeUtil.now()
        if (startedAt == 0L) startedAt = now
        val s = ChatSession(sessionId, first.text.take(ChatSession.TITLE_MAX), startedAt, now, messages.toList())
        viewModelScope.launch { chats.save(u, s).onFailure { Log.w("Chat", "Chưa lưu được lịch sử tư vấn", it) } }
    }

    fun send(text: String = draft, slip: CustomOrderViewModel) {
        val q = text.trim()
        if (q.isEmpty() || typing || sending) return
        if (AdvisorGuards.asksForShop(q)) { callShop(q); return }
        contactError = null
        messages += ChatMessage(true, q)
        draft = ""
        typing = true
        persist()
        viewModelScope.launch {
            if (ordering) { messages += slip.ask(messages.toList(), q); typing = false; persist(); return@launch }
            val menu = products.value.ifEmpty { catalog.products.first() }
            val reply = advisor.reply(messages.toList(), q, menu, auth.currentUser.value?.name.orEmpty())
            messages += if (AdvisorGuards.needsHuman(q)) reply.copy(suggestHuman = true) else reply
            typing = false
            persist()
        }
    }
}
