package vn.nguyenbao.bakery.ui.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.CakeThumb
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.PhotoEmpty
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.components.ticketInk
import vn.nguyenbao.bakery.ui.orders.ago
import vn.nguyenbao.bakery.ui.theme.Bakery

/** Màn Thông báo (tab ở thanh dưới): cập nhật đơn hàng, bấm vào để mở đúng đơn. */
@Composable
fun NotificationsScreen(contentPadding: PaddingValues, onOpenOrder: (String) -> Unit, onBrowse: () -> Unit) {
    val vm = appViewModel { NotificationsViewModel(it.auth, it.orders) }
    val list by vm.notices.collectAsStateWithLifecycle()
    val c = Bakery.colors
    Column(Modifier.fillMaxSize().background(c.background)) {
        TopNav("Thông báo", modifier = Modifier.padding(top = contentPadding.calculateTopPadding()))
        if (list.isEmpty()) {
            PhotoEmpty("bento", "Chưa có tin nào", "Khi bạn đặt bánh, tiệm báo từng bước ở đây.", "Xem tủ bánh", onBrowse)
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(list, key = { _, n -> n.orderId }) { i, n ->
                // Việc đang chờ khách có nền riêng, còn lại là dòng phẳng
                Row(Modifier.fillMaxWidth().appearIn(i).clip(RoundedCornerShape(16.dp)).background(if (n.needsAction) c.accentSoft else Color.Transparent).clickable { onOpenOrder(n.orderId) }.padding(if (n.needsAction) 12.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    CakeThumb(n.imageKey, n.imageUrl, 52.dp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(n.title, style = Bakery.type.title, color = if (n.needsAction) ticketInk() else c.text)
                        if (n.body.isNotBlank()) Text(n.body, style = Bakery.type.body, color = if (n.needsAction) c.text else c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("Đơn ${n.orderId}" + if (n.time > 0) ", ${ago(n.time).replaceFirstChar(Char::lowercase)}" else "", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                if (!n.needsAction && i < list.lastIndex) Divider(Modifier.padding(top = 12.dp))
            }
        }
    }
}
