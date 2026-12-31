package vn.nguyenbao.bakery.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.nguyenbao.bakery.domain.model.SavedAddress
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.theme.Bakery

private val LABELS = listOf("Nhà", "Công ty", "Khác")

/**
 * Sổ địa chỉ giao hàng: địa chỉ đầu tiên là mặc định (tự điền khi đặt bánh giao tận nơi).
 * Thêm, xoá, chọn làm mặc định; mọi thay đổi lưu ngay qua [onChange].
 */
@Composable
fun AddressBook(list: List<SavedAddress>, defaultName: String, defaultPhone: String, bare: Boolean = false, onChange: (List<SavedAddress>) -> Unit) {
    val c = Bakery.colors
    var adding by remember { mutableStateOf(false) }
    // [bare]: tấm trượt đã có tiêu đề, không bọc thêm thẻ
    val box: @Composable (@Composable () -> Unit) -> Unit = { inside -> if (bare) Column { inside() } else BakeryCard { inside() } }
    box {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (bare) "Địa chỉ đầu tiên tự điền khi đặt bánh" else "Sổ địa chỉ giao hàng", style = if (bare) Bakery.type.body else Bakery.type.title, modifier = Modifier.weight(1f))
            if (!adding) TextLink("+ Thêm", { adding = true })
        }
        if (list.isEmpty() && !adding)
            Text("Chưa có địa chỉ nào. Lưu sẵn địa chỉ để lần sau đặt bánh nhanh hơn.", style = Bakery.type.muted, color = c.muted,
                modifier = Modifier.padding(top = 4.dp))
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            list.forEachIndexed { i, a ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (i == 0) c.accentSoft else c.background).padding(12.dp),
                    verticalAlignment = Alignment.Top) {
                    BIcon(if (a.label == "Công ty") Ico.Store else Ico.Truck, size = 18.dp, tint = c.accentInk)
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(a.label + if (i == 0) " · Mặc định" else "", style = Bakery.type.label, color = c.text)
                        Text(a.oneLine, style = Bakery.type.muted, color = c.muted)
                        if (i != 0) Text("Đặt làm mặc định", style = Bakery.type.muted.copy(fontSize = 12.sp), color = c.accentInk,
                            modifier = Modifier.padding(top = 4.dp).clickable { onChange(listOf(a) + list.filterIndexed { j, _ -> j != i }) })
                    }
                    Text("Xoá", style = Bakery.type.muted.copy(fontSize = 12.sp), color = c.bad,
                        modifier = Modifier.clickable { onChange(list.filterIndexed { j, _ -> j != i }) }.padding(start = 8.dp))
                }
            }
        }
        if (adding) AddressForm(defaultName, defaultPhone, onCancel = { adding = false }) { onChange(list + it); adding = false }
    }
}

@Composable
private fun AddressForm(defaultName: String, defaultPhone: String, onCancel: () -> Unit, onSave: (SavedAddress) -> Unit) {
    var label by remember { mutableStateOf(0) }
    var receiver by remember { mutableStateOf(defaultName) }
    var phone by remember { mutableStateOf(defaultPhone) }
    var address by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ChipGroup(LABELS, label, { label = it })
        BakeryTextField(receiver, { receiver = it }, label = "Người nhận", maxLength = 50)
        BakeryTextField(phone, { phone = it }, label = "Số điện thoại", keyboardType = KeyboardType.Phone, maxLength = 15)
        BakeryTextField(address, { address = it }, label = "Địa chỉ", placeholder = "Số nhà, đường, phường, TP Thái Nguyên", maxLength = 160, error = err)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SoftButton("Lưu địa chỉ", {
                if (address.trim().length < 6) err = "Nhập địa chỉ cụ thể" else onSave(SavedAddress(LABELS[label], receiver.trim(), phone.trim(), address.trim()))
            }, icon = Ico.Check)
            TextLink("Huỷ", onCancel, Modifier.padding(start = 12.dp))
        }
    }
}
