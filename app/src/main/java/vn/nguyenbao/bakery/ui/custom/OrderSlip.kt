package vn.nguyenbao.bakery.ui.custom

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.time.LocalDate
import vn.nguyenbao.bakery.domain.model.CustomForm
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.CakeImage
import vn.nguyenbao.bakery.ui.components.Chip
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.TapedFrame
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.Ticket
import vn.nguyenbao.bakery.ui.components.TicketButton
import vn.nguyenbao.bakery.ui.components.TicketHead
import vn.nguyenbao.bakery.ui.components.TicketLine
import vn.nguyenbao.bakery.ui.components.TicketRule
import vn.nguyenbao.bakery.ui.components.ticketInk
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes
import vn.nguyenbao.bakery.util.TimeUtil

private val asks = mapOf("occasion" to "Dịp", "size" to "Cỡ bánh", "base" to "Cốt bánh", "color" to "Màu kem", "cakeText" to "Chữ trên bánh", "date" to "Ngày nhận", "time" to "Giờ nhận",
    "delivery" to "Cách nhận", "address" to "Địa chỉ giao", "allergy" to "Dị ứng", "contact" to "Cách liên lạc")

private fun CustomForm.lines(dates: List<LocalDate>) = listOf(
    "Dịp" to occasion,
    "Cỡ" to size?.let { ShopConfig.customSizes[it].first + (tiers?.let { t -> ", " + ShopConfig.customTiers[t].first } ?: "") },
    "Cốt" to base?.let { ShopConfig.customBases[it] + (filling?.let { x -> ", " + ShopConfig.customFillings[x] } ?: "") },
    "Màu" to color?.let { ShopConfig.customColors[it].first },
    "Chữ" to cakeText?.let { if (it.isBlank()) "Không viết chữ" else "“$it”" },
    "Ngày" to date?.let { TimeUtil.dayLabel(dates[it]) + (time?.let { t -> ", " + ShopConfig.customTimes[t] } ?: "") },
    "Nhận" to delivery?.let { if (it == DeliveryMethod.SHIP) "Giao: " + (address ?: "chưa có địa chỉ") else "Tại tiệm" },
    "Dị ứng" to allergy, "Liên lạc" to contact?.label,
    "Ngân sách" to budget?.let { ShopConfig.customBudgets[it] },
)

/**
 * Tờ phiếu đặt bánh riêng nằm sát ô nhắn, tự điền theo lời khách. Mục đang hỏi để trống như chỗ chờ viết,
 * câu trả lời nhanh nằm ngay dưới. Chạm vào phiếu để xem đủ và tự sửa.
 */
@Composable
fun OrderSlip(vm: CustomOrderViewModel, busy: Boolean, onSay: (String) -> Unit, onManual: () -> Unit, onStop: () -> Unit, onSubmitted: (String) -> Unit) {
    val f = vm.form
    val c = Bakery.colors
    val ink = ticketInk()
    var open by rememberSaveable { mutableStateOf(false) }
    val dates = remember { TimeUtil.customDates() }
    // Đếm đúng những mục khách nhìn thấy; ngân sách không bắt buộc
    val lines = f.lines(dates)
    val needed = lines.filter { it.first != "Ngân sách" }
    val filled = needed.mapNotNull { it.second }
    val photo = vm.userPhoto ?: vm.aiImage
    if (open) FullSlip(vm, lines, { open = false }, onManual, onStop)
    Ticket(Modifier.fillMaxWidth().padding(horizontal = 14.dp), bottom = false) {
        Column(Modifier.clickable(onClickLabel = "Xem đủ phiếu") { open = true }.padding(horizontal = 16.dp).padding(top = 18.dp)) {
            Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Phiếu đặt bánh", style = Bakery.type.h2, modifier = Modifier.weight(1f))
                Text(if (f.ready) "Đủ rồi" else "${filled.size}/${needed.size}", style = Bakery.type.title, color = if (f.ready) c.ok else ink)
                BIcon(Ico.Chevron, size = 18.dp, tint = c.muted, modifier = Modifier.padding(start = 6.dp).rotate(-90f))
            }
            TicketRule()
            Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (photo != null) TapedFrame(tilt = -3f, tape = false) { Image(photo.asImageBitmap(), "Ảnh mẫu đã kẹp", Modifier.size(56.dp), contentScale = ContentScale.Crop) }
                Column(Modifier.weight(1f)) {
                    Text(if (filled.isEmpty()) "Bạn cứ trả lời, phiếu tự điền" else filled.joinToString(", "), style = Bakery.type.body, color = if (filled.isEmpty()) c.muted else c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    (vm.lastAsked ?: f.missing().firstOrNull())?.let { Text("${asks[it]}: ____________", style = Bakery.type.title, color = ink, maxLines = 1, modifier = Modifier.padding(top = 2.dp)) }
                }
            }
        }
        if (vm.quick.isNotEmpty() && !busy) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            vm.quick.forEach { q -> Chip(q, false, { onSay(q) }) }
        }
        vm.error?.let { Text(it, color = c.bad, style = Bakery.type.body, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) }
        if (f.ready) TicketButton("Gửi phiếu cho tiệm", { vm.submit(onSubmitted) }, Modifier.padding(horizontal = 16.dp), loading = vm.submitting)
        Spacer(Modifier.height(12.dp))
    }
}

/** Đủ các mục của phiếu, ảnh mẫu, và lối sang tự điền tay */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullSlip(vm: CustomOrderViewModel, lines: List<Pair<String, String?>>, onClose: () -> Unit, onManual: () -> Unit, onStop: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Bakery.colors.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 22.dp)) {
            TicketHead("Phiếu đặt bánh")
            if (vm.model3d != null || vm.aiImage != null || vm.userPhoto != null) PreviewSwitcher(vm.form.color, 200.dp, vm.aiImage, vm.model3d, vm.userPhoto)
            lines.forEach { (k, v) -> TicketLine(k, v, if (k == "Ngân sách") "Không bắt buộc" else "Chưa có"); TicketRule() }
            Text("Giá do tiệm báo sau khi trao đổi, bạn đồng ý rồi mới đặt cọc.", style = Bakery.type.muted, color = Bakery.colors.muted, modifier = Modifier.padding(vertical = 12.dp))
            ShopCakeGalleryEntry(vm)
            OutlineButton("Tự điền phiếu", { onClose(); onManual() }, Modifier.fillMaxWidth().padding(top = 6.dp))
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) { TextLink("Thôi không đặt nữa", { onClose(); onStop() }) }
        }
    }
}

/** Ảnh bánh thật gần với màu khách chọn, để đối chiếu cạnh bản 3D. */
fun referencePhotoFor(colorIndex: Int?): String = when (colorIndex) {
    0 -> "bento"; 1 -> "twenty"; 5 -> "mango"; else -> "bow"
}

/**
 * Xem bánh theo đúng quy trình hỏi ý → sinh ảnh → dựng 3D:
 * mô hình 3D thật (GLB) nếu đã có, ảnh do AI sinh nếu đã có, còn không thì ảnh bánh thật gần giống của tiệm.
 */
@Composable
fun PreviewSwitcher(colorIndex: Int?, height: Dp,
                    aiImage: Bitmap? = null, model: List<File>? = null, userPhoto: Bitmap? = null) {
    val c = Bakery.colors
    // 0 = mô hình 3D, 1 = ảnh AI, 3 = ảnh của khách, 2 = ảnh tham khảo
    var tab by remember(aiImage, model, userPhoto) {
        mutableStateOf(if (model != null) 0 else if (userPhoto != null) 3 else if (aiImage != null) 1 else 2)
    }
    Column(Modifier.padding(top = 6.dp)) {
        Box(Modifier.fillMaxWidth().height(height)) {
            when {
                tab == 0 && model != null -> Model3DViewer(model, Modifier.fillMaxSize()) // WebView không bọc clip (dễ bị trống)
                tab == 1 && aiImage != null -> Image(aiImage.asImageBitmap(), "Ảnh bánh do AI tạo",
                    Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
                tab == 3 && userPhoto != null -> Image(userPhoto.asImageBitmap(), "Ảnh bánh bạn gửi",
                    Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
                else -> CakeImage(referencePhotoFor(colorIndex),
                    Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)), contentDescription = "Ảnh bánh tham khảo")
            }
            val tabs = buildList {
                if (model != null) add(0 to "Mô hình 3D"); if (userPhoto != null) add(3 to "Ảnh của bạn")
                if (aiImage != null) add(1 to "Ảnh AI"); add(2 to "Ảnh tham khảo")
            }
            if (tabs.size > 1) Row(Modifier.align(Alignment.TopEnd).padding(6.dp).clip(BakeryShapes.pill).background(c.background.copy(alpha = .92f)).padding(2.dp)) {
                tabs.forEach { (id, label) ->
                    val on = tab == id
                    Text(label, style = Bakery.type.muted.copy(fontSize = 11.sp), color = if (on) c.onPrimary else c.text,
                        modifier = Modifier.clip(BakeryShapes.pill).background(if (on) c.primary else Color.Transparent)
                            .clickable { tab = id }.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
        }
        if (tab == 2) Text("Ảnh bánh thật để tham khảo kiểu dáng", style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.muted, modifier = Modifier.padding(top = 4.dp))
    }
}
