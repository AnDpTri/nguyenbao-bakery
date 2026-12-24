package vn.nguyenbao.bakery.ui.chat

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
                    private val chats: ChatHistoryRepository) : ViewModel() {
    val messages = mutableStateListOf<ChatMessage>()
    var draft by mutableStateOf("")
    var typing by mutableStateOf(false); private set
    val products = catalog.products.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sourceName get() = advisor.sourceName

    private val uid = auth.currentUser.value?.uid
    /** Các cuộc tư vấn đã lưu của khách, mới nhất trước */
    val sessions = (if (uid == null) flowOf(emptyList()) else chats.sessions(uid))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    var historyOpen by mutableStateOf(false)
    var sessionId by mutableStateOf(newId()); private set
    private var startedAt = 0L

    init { startNew() }

    private fun newId() = UUID.randomUUID().toString()

    fun startNew() {
        if (typing) return
        sessionId = newId(); startedAt = 0; historyOpen = false
        val name = auth.currentUser.value?.shortName?.takeIf { it.isNotBlank() }
        messages.clear()
        messages += ChatMessage(false, CopyPool.chatHelloFor(name))
    }

    /** Mở lại cuộc tư vấn cũ, hỏi tiếp được ngay trong đó. */
    fun open(s: ChatSession) {
        if (typing) return
        sessionId = s.id; startedAt = s.createdAt; historyOpen = false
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

    fun send(text: String = draft) {
        val q = text.trim()
        if (q.isEmpty() || typing) return
        messages += ChatMessage(true, q)
        draft = ""
        typing = true
        persist()
        viewModelScope.launch {
            val menu = products.value.ifEmpty { catalog.products.first() }
            val reply = advisor.reply(messages.toList(), q, menu, auth.currentUser.value?.name.orEmpty())
            messages += reply
            typing = false
            persist()
        }
    }
}
