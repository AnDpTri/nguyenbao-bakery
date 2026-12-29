package vn.nguyenbao.bakery.ui.policy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.nguyenbao.bakery.domain.model.Policies
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.EmptyState
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery

/** Ai đang bán bánh cho bạn. Mục nào tiệm chưa điền thì nói thẳng là chưa cung cấp. */
@Composable
fun ShopIdentityCard() {
    val s = Shop.settings
    fun String.orMissing() = ifBlank { "Tiệm chưa cung cấp" }
    BakeryCard {
        Text("Nguyên Bảo Bakery", style = Bakery.type.title, modifier = Modifier.padding(bottom = 6.dp))
        listOf("Tên đăng ký" to s.legalName.orMissing(), "Người đại diện" to s.ownerName.orMissing(), "Mã số hộ kinh doanh / thuế" to s.businessNo.orMissing(),
            "An toàn thực phẩm" to s.foodCert.orMissing(), "Địa chỉ" to s.address, "Điện thoại" to s.phone, "Email" to s.email.orMissing(), "Giờ mở cửa" to s.openHours)
            .forEach { (k, v) -> KeyValue(k, v, Modifier.padding(vertical = 2.dp)) }
        Text("Ứng dụng này là sản phẩm của đồ án tốt nghiệp.", style = Bakery.type.muted, color = Bakery.colors.muted, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Danh sách chính sách, dùng ở mục Tài khoản và trước khi đăng nhập. */
@Composable
fun PolicyLinks(onOpen: (String) -> Unit) {
    val c = Bakery.colors
    BakeryCard {
        Policies.all().forEachIndexed { i, p ->
            if (i > 0) Divider()
            Row(Modifier.fillMaxWidth().clickable { onOpen(p.key) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.title, style = Bakery.type.title)
                    Text(p.summary, style = Bakery.type.muted, color = c.muted)
                }
                Text("›", style = Bakery.type.h2, color = c.muted)
            }
        }
    }
}

@Composable
fun PolicyListScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(Bakery.colors.background)) {
        TopNav("Về tiệm và chính sách", onBack, Modifier.statusBarsPadding())
        Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShopIdentityCard()
            PolicyLinks(onOpen)
        }
    }
}

@Composable
fun PolicyScreen(key: String, onBack: () -> Unit) {
    val c = Bakery.colors
    val p = Policies.byKey(key)
    Column(Modifier.fillMaxSize().background(c.background)) {
        TopNav(p?.title ?: "Chính sách", onBack, Modifier.statusBarsPadding())
        if (p == null) { EmptyState(Ico.Receipt, "Không tìm thấy chính sách này"); return@Column }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            p.sections.forEach { (h, t) ->
                Column {
                    Text(h, style = Bakery.type.title)
                    Text(t, style = Bakery.type.body, modifier = Modifier.padding(top = 3.dp))
                }
            }
            Text("Áp dụng từ ${Policies.VERSION}.", style = Bakery.type.muted, color = c.muted)
        }
    }
}
