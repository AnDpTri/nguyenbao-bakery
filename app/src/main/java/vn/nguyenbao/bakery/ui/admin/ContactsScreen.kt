package vn.nguyenbao.bakery.ui.admin

import vn.nguyenbao.bakery.domain.model.SlipReady
import vn.nguyenbao.bakery.domain.model.SlipReader
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.ui.orders.QuoteFromTalk
import vn.nguyenbao.bakery.domain.model.orderFromContact
import vn.nguyenbao.bakery.domain.model.askedCake
import vn.nguyenbao.bakery.domain.model.Actor
import vn.nguyenbao.bakery.domain.model.OrderAction
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.model.Contact
import vn.nguyenbao.bakery.domain.model.Waiting
import vn.nguyenbao.bakery.domain.model.inbox
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.repository.AdvisorRepository
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.domain.repository.ContactRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.ChipFlow
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ellipsis
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.contact.AiPartCard
import vn.nguyenbao.bakery.ui.contact.ContactBubble
import vn.nguyenbao.bakery.ui.contact.ContactComposer
import vn.nguyenbao.bakery.ui.contact.PhoneButtons
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.LocalFlat
import vn.nguyenbao.bakery.util.TimeUtil

/* PHÍA TIỆM, TAB "LIÊN HỆ": ai đang chờ tiệm trả lời, chờ lâu nhất đứng đầu. */

class ContactsViewModel(contacts: ContactRepository, orders: OrderRepository) : ViewModel() {
    val state = combine(contacts.all(), orders.allOrders()) { c, o -> inbox(c, o) to c.filter { it.waitingSince == 0L }.sortedByDescending { it.updatedAt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun ContactsScreen(padding: PaddingValues, onContact: (String) -> Unit, onOrder: (String) -> Unit) {
    val vm = appViewModel { ContactsViewModel(it.contacts, it.orders) }
    val st by vm.state.collectAsStateWithLifecycle()
    val c = Bakery.colors
    CompositionLocalProvider(LocalFlat provides true) { Column(Modifier.fillMaxSize().background(c.surface)) {
        AdminHeader("Khách liên hệ", "Chờ lâu nhất ở trên cùng")
        val (waiting, rest) = st ?: run { EmptyState(Ico.Chat, "Đang tải tin nhắn…"); return@Column }
        if (waiting.isEmpty() && rest.isEmpty()) { EmptyState(Ico.Chat, "Chưa có khách nào nhắn tiệm."); return@Column }
        LazyColumn(contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 14.dp)) {
            item { GroupLabel(if (waiting.isNotEmpty()) "Đang chờ tiệm (${waiting.size})" else "Không có ai đang chờ tiệm") }
            items(waiting, key = { it.key }) { w -> WaitingRow(w) { if (w.orderId.isNotBlank()) onOrder(w.orderId) else onContact(w.uid) } }
            if (rest.isNotEmpty()) item { GroupLabel("Đã trả lời") }
            items(rest, key = { "c-" + it.uid }) { k ->
                BakeryCard(onClick = { onContact(k.uid) }) {
                    Row { Text(k.name, style = Bakery.type.title, modifier = Modifier.weight(1f)); Text(if (k.open) "Chờ khách" else "Đã khép", style = Bakery.type.muted, color = c.muted) }
                    Ellipsis(k.last?.text.orEmpty(), Bakery.type.body)
                    Text(TimeUtil.receiveLabel(k.updatedAt), style = Bakery.type.muted, color = c.muted)
                }
            }
        }
    } }
}

/** Tên nhóm: dải nền xám chạy suốt chiều ngang, thay cho việc bọc từng nhóm trong thẻ. */
@Composable
private fun GroupLabel(text: String) {
    val c = Bakery.colors
    Text(text, style = Bakery.type.label, color = c.muted, modifier = Modifier.fillMaxWidth().background(c.background).padding(horizontal = 18.dp, vertical = 8.dp))
    Divider()
}

@Composable
private fun WaitingRow(w: Waiting, onClick: () -> Unit) {
    val c = Bakery.colors
    val mins = ((TimeUtil.now() - w.since) / 60_000).coerceAtLeast(0)
    BakeryCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(w.name, style = Bakery.type.title, modifier = Modifier.weight(1f))
            Text("Chờ " + when { mins < 1 -> "dưới 1 phút"; mins < 60 -> "$mins phút"; mins < 1_440 -> "${mins / 60} giờ"; else -> "${mins / 1_440} ngày" }, style = Bakery.type.muted, color = if (mins >= 60) c.bad else c.muted)
        }
        Ellipsis(w.text, Bakery.type.body)
        Text(if (w.orderId.isNotBlank()) "Yêu cầu bánh #${w.orderId}" else "Hỏi chung", style = Bakery.type.muted, color = c.muted)
    }
}

class ContactViewModel(private val uid: String, private val contacts: ContactRepository, private val auth: AuthRepository, private val advisor: AdvisorRepository, catalog: CatalogRepository, private val orders: OrderRepository) : ViewModel() {
    val menu = catalog.products.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val contact = contacts.of(uid).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val me get() = auth.currentUser.value
    var draft by mutableStateOf("")
    var busy by mutableStateOf(false); private set
    var drafting by mutableStateOf(false); private set

    fun send(onMessage: (String) -> Unit, invite: Boolean = false) {
        val u = me ?: return
        val text = if (invite) "Mời bạn điền phiếu đặt bánh, tiệm xem rồi trao đổi tiếp ngay trong đơn." else draft
        if (busy || text.isBlank()) return
        busy = true
        viewModelScope.launch {
            contacts.send(u, uid, text, invite = invite).onSuccess { if (!invite) draft = "" }.onFailure { onMessage(it.message ?: "Chưa gửi được") }
            busy = false
        }
    }
    suspend fun readSlip(o: Order, k: Contact): SlipReady { val talk = SlipReader.talkOf(k); return SlipReader.fill(o, advisor.readTalk(talk, k.askedCake(menu.value)?.name.orEmpty()), talk, TimeUtil.now()) }
    /** Lập phiếu chốt ngay từ cuộc nhắn: khách nhận phiếu trong cuộc nhắn này và chỉ việc đồng ý */
    fun quote(k: Contact, how: DeliveryMethod, q: OrderAction.SendQuote, onMessage: (String) -> Unit) {
        val u = me ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            orders.openFromContact(u, k, k.askedCake(menu.value), how, q).onSuccess { id ->
                contacts.send(u, uid, "Tiệm gửi bạn phiếu chốt. Bạn xem từng khoản, đúng rồi thì bấm đồng ý nhé.", order = id)
                onMessage("Đã gửi phiếu chốt $id cho khách")
            }.onFailure { onMessage(it.message ?: "Chưa lập được phiếu") }
            busy = false
        }
    }
    /** Nháp chỉ điền vào ô soạn. Người của tiệm sửa rồi tự bấm gửi. */
    fun help(c: Contact) {
        if (drafting) return
        drafting = true
        viewModelScope.launch { val d = advisor.draftContactReply(c); if (draft.isBlank()) draft = d; drafting = false }
    }
    fun close(done: (String) -> Unit) { val u = me ?: return; viewModelScope.launch { contacts.close(u, uid).onSuccess { done("Đã khép. Khách nhắn lại thì tự mở") }.onFailure { done(it.message ?: "Chưa khép được") } } }
}

@Composable
fun ContactScreen(uid: String, onBack: () -> Unit, onMessage: (String) -> Unit, onOrder: (String) -> Unit) {
    val vm = appViewModel(uid) { ContactViewModel(uid, it.contacts, it.auth, it.advisor, it.catalog, it.orders) }
    val k = vm.contact.collectAsStateWithLifecycle().value
    val c = Bakery.colors
    val menu by vm.menu.collectAsStateWithLifecycle()
    var quoting by remember { mutableStateOf<DeliveryMethod?>(null) }
    val list = rememberLazyListState()
    LaunchedEffect(k?.messages?.size) { if (k != null) list.scrollToItem(list.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1) }
    Column(Modifier.fillMaxSize().background(c.surface).imePadding()) {
        TopNav(k?.name ?: "Khách liên hệ", onBack = onBack, modifier = Modifier.statusBarsPadding(), trailing = { if (k?.open == true) TextLink("Khép lại", { vm.close(onMessage) }) })
        val me = vm.me
        quoting?.let { how -> if (k != null && me != null) {
            val start = remember(k.messages.size) { TimeUtil.now() }
            orderFromContact("mới", k, k.askedCake(menu), how, Actor.of(me), start).getOrNull()?.let { o ->
                QuoteFromTalk(o, { quoting = null }, { vm.readSlip(o, k).also { r -> if (quoting != null) quoting = r.order.delivery } }, { quoting = it }) { q -> val by = quoting ?: how; quoting = null; vm.quote(k, by, q, onMessage) }
            }
        } }
        if (k == null) { EmptyState(Ico.Chat, "Đang tải tin nhắn…"); return@Column }
        LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { PhoneButtons(k.phone) }
            if (k.aiPart.isNotBlank()) item { AiPartCard(k.aiPart) }
            items(k.messages) { m -> ContactBubble(m, Side.SHOP, vm.me?.uid.orEmpty(), cake = menu.firstOrNull { it.id == m.product }, onOrder = onOrder) }
        }
        Row(Modifier.padding(horizontal = 14.dp)) {
            ChipFlow {
                SoftButton(if (vm.drafting) "Đang soạn…" else "Trợ lý soạn nháp", { vm.help(k) })
                SoftButton("Lập phiếu chốt", { if (k.messages.any { it.side == Side.SHOP }) quoting = DeliveryMethod.PICKUP else onMessage("Trả lời khách trước đã, thống nhất rồi hãy lập phiếu") }, icon = Ico.Receipt)
            }
        }
        ContactComposer(vm.draft, { vm.draft = it }, "Trả lời khách", vm.busy) { vm.send(onMessage) }
    }
}
