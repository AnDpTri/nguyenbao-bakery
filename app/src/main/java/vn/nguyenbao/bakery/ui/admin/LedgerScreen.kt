package vn.nguyenbao.bakery.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.nguyenbao.bakery.domain.model.LogType
import vn.nguyenbao.bakery.domain.model.MoneyMethod
import vn.nguyenbao.bakery.domain.model.Period
import vn.nguyenbao.bakery.domain.model.ShopReport
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

/** Sổ thu chi: từng khoản tiền đã ghi trong các đơn. Tổng ở đây chính là số "Thực nhận" ở Tổng quan. */
@Composable
fun LedgerScreen(initialRange: Int, onBack: () -> Unit, onOpenOrder: (String) -> Unit) {
    val vm = appViewModel { AdminHomeViewModel(it.orders, it.catalog, it.users, it.contacts) }
    val s by vm.state.collectAsStateWithLifecycle()
    var range by rememberSaveable { mutableIntStateOf(initialRange) }
    var kind by rememberSaveable { mutableIntStateOf(0) }
    val c = Bakery.colors
    val ctx = LocalContext.current
    val period = Period.of(range, TimeUtil.today())
    val rep = remember(s.orders, range) { ShopReport.report(s.orders, period, s.ledger) }
    val rows = rep.rows.filter {
        when (kind) { 1 -> it.method == MoneyMethod.CASH; 2 -> it.method == MoneyMethod.TRANSFER; 3 -> it.type == LogType.REFUND_OUT; else -> true }
    }
    Column(Modifier.fillMaxSize().background(c.surface)) {
        TopNav("Sổ thu chi", onBack, Modifier.statusBarsPadding(), trailing = { if (rows.isNotEmpty()) TextLink("Xuất CSV", { shareLedgerCsv(ctx, rows, period) }) })
        LazyColumn(Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                ChipGroup(Period.labels, range, { range = it }, Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp))
                BakeryCard {
                    KeyValue("Đã thu", rep.moneyIn.vnd())
                    KeyValue("Đã hoàn khách", if (rep.refunds > 0) "−" + rep.refunds.vnd() else "0đ")
                    Divider(Modifier.padding(vertical = 8.dp))
                    KeyValue("Thực nhận", rep.net.vnd(), emphasize = true)
                    KeyValue("Tiền mặt", rep.cash.vnd(), Modifier.padding(top = 6.dp))
                    KeyValue("Chuyển khoản", rep.transfer.vnd())
                    if (rep.other != 0L) KeyValue("Sửa ghi nhầm, đơn bản cũ", rep.other.vnd())
                    Text("Tính theo lúc tiệm ghi nhận tiền, không theo ngày giao bánh. So tiền mặt với két và chuyển khoản với sao kê cuối ngày.",
                        style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 8.dp))
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    listOf("Tất cả", "Tiền mặt", "Chuyển khoản", "Hoàn tiền").forEachIndexed { i, t -> FilterTab(t, 0, kind == i) { kind = i } }
                }
                Divider()
            }
            if (rows.isEmpty()) item { EmptyState(Ico.Wallet, "Chưa có khoản nào trong ${period.text}.") }
            itemsIndexed(rows, key = { i, _ -> i }) { _, r ->
                BakeryCard(onClick = { onOpenOrder(r.order.id) }) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("${ledgerKind(r.type)}, đơn #${r.order.id}", style = Bakery.type.body.copy(fontWeight = FontWeight.SemiBold))
                            Text(listOfNotNull(r.order.customerName, r.method?.label, r.ref.takeIf { it.isNotBlank() }?.let { "mã $it" }).joinToString(", "), style = Bakery.type.muted, color = c.muted)
                            Text("${TimeUtil.receiveLabel(r.at)}, ${r.by} ghi", style = Bakery.type.muted, color = c.muted)
                            if (r.note.isNotBlank()) Text(r.note, style = Bakery.type.muted, color = c.text)
                        }
                        Text((if (r.amount > 0) "+" else "") + r.amount.vnd(), style = Bakery.type.title, color = if (r.amount >= 0) c.text else c.bad)
                    }
                }
            }
        }
    }
}
