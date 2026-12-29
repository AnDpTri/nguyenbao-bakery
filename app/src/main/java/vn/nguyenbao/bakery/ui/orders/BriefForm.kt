package vn.nguyenbao.bakery.ui.orders

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.nguyenbao.bakery.domain.model.Brief
import vn.nguyenbao.bakery.domain.model.ContactWay
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.FieldLabel
import vn.nguyenbao.bakery.ui.theme.Bakery

/** Điều khách kể cho tiệm trước khi trao đổi, dùng chung cho giỏ hàng và đặt riêng. */
class BriefState {
    var occasion by mutableStateOf("")
    var people by mutableStateOf("")
    /** -1 chưa trả lời, 0 không ai dị ứng, 1 có */
    var allergic by mutableIntStateOf(-1)
    var avoid by mutableStateOf("")
    var contact by mutableStateOf(ContactWay.APP)
    var story by mutableStateOf("")

    /** Điều còn thiếu, null là đủ */
    val problem: String? get() = when {
        occasion.isBlank() -> "Chọn dịp dùng bánh để tiệm biết cách tư vấn."
        people.isBlank() -> "Chọn số người ăn để tiệm tính cỡ bánh."
        allergic < 0 -> "Cho tiệm biết có ai dị ứng không."
        allergic == 1 && avoid.trim().length < 2 -> "Ghi giúp tiệm chất cần tránh."
        else -> null
    }

    fun toBrief() = Brief(occasion.trim(), people.trim(), when (allergic) { 0 -> NONE; 1 -> avoid.trim(); else -> "" }, contact, story.trim())

    companion object {
        const val NONE = "Không có"
        val occasions = listOf("Sinh nhật", "Mừng thọ", "Kỷ niệm", "Đầy tháng, thôi nôi", "Tân gia, khai trương", "Dịp khác")
        val sizes = listOf("2–4 người", "6–8 người", "8–10 người", "12–14 người", "Trên 15 người")
    }
}

@Composable
fun BriefForm(b: BriefState, modifier: Modifier = Modifier, story: Boolean = true) {
    Column(modifier) {
        FieldLabel("Dịp dùng bánh")
        ChipGroup(BriefState.occasions, BriefState.occasions.indexOf(b.occasion), { b.occasion = BriefState.occasions[it] }, Modifier.padding(bottom = 12.dp))
        FieldLabel("Khoảng mấy người ăn")
        ChipGroup(BriefState.sizes, BriefState.sizes.indexOf(b.people), { b.people = BriefState.sizes[it] }, Modifier.padding(bottom = 12.dp))
        FieldLabel("Có ai dị ứng hay phải kiêng gì không")
        ChipGroup(listOf("Không ai", "Có"), b.allergic, { b.allergic = it }, Modifier.padding(bottom = 12.dp))
        if (b.allergic == 1) BakeryTextField(b.avoid, { b.avoid = it }, Modifier.padding(bottom = 12.dp), placeholder = "Ví dụ: đậu phộng, sữa bò", maxLength = 200)
        FieldLabel("Tiệm liên lạc với bạn bằng")
        ChipGroup(ContactWay.entries.map { it.label }, b.contact.ordinal, { b.contact = ContactWay.entries[it] })
        Text("Tiệm trả lời trong giờ mở cửa ${Shop.settings.openHours}." + if (b.contact == ContactWay.APP) " App đang tắt hẳn thì có thể báo chậm; cần gấp bạn gọi ${Shop.settings.phone}." else "",
            style = Bakery.type.muted, color = Bakery.colors.muted, modifier = Modifier.padding(top = 6.dp))
        if (story) BakeryTextField(b.story, { b.story = it }, Modifier.padding(top = 12.dp), label = "Kể thêm cho tiệm (không bắt buộc)",
            placeholder = "Ví dụ: bà thích hoa cúc, ăn ít ngọt", maxLength = 500, singleLine = false, minLines = 2)
    }
}
