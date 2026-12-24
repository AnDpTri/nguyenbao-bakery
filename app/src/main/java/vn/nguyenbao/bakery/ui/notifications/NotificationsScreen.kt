package vn.nguyenbao.bakery.ui.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

/** Màn Thông báo (tab ở thanh dưới): cập nhật đơn hàng, bấm vào để mở đúng đơn. */
@Composable
fun NotificationsScreen(contentPadding: PaddingValues, onOpenOrder: (String) -> Unit) {
    val vm = appViewModel { NotificationsViewModel(it.auth, it.orders) }
    val list by vm.notices.collectAsStateWithLifecycle()
    val c = Bakery.colors
    Column(Modifier.fillMaxSize().background(c.background)) {
        TopNav("Thông báo", modifier = Modifier.padding(top = contentPadding.calculateTopPadding()))
        if (list.isEmpty()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyState(Ico.Bell, "Chưa có thông báo nào.\nKhi bạn đặt bánh, tiệm báo tiến độ đơn ở đây.")
            }
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(list, key = { _, n -> n.orderId }) { i, n ->
                Row(
                    Modifier.fillMaxWidth().appearIn(i).clip(RoundedCornerShape(16.dp))
                        .background(if (n.needsAction) c.accentSoft else c.surface)
                        .clickable { onOpenOrder(n.orderId) }.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(if (n.needsAction) c.accent else c.background), contentAlignment = Alignment.Center) {
                        BIcon(if (n.needsAction) Ico.Money else Ico.Receipt, size = 18.dp, tint = if (n.needsAction) c.onPrimary else c.text)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(n.title, style = Bakery.type.label, color = c.text)
                        Text(n.body, style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 2.dp))
                        if (n.time > 0) Text("${TimeUtil.shortDate(n.time)} · ${TimeUtil.timeLabel(n.time)}",
                            style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.muted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}
