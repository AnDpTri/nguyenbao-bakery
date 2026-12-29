package vn.nguyenbao.bakery.ui.custom

import vn.nguyenbao.bakery.ui.orders.BriefForm
import vn.nguyenbao.bakery.domain.model.Shop
import androidx.compose.ui.platform.LocalContext

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import java.time.LocalTime
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.model.ChatMessage
import vn.nguyenbao.bakery.domain.model.CustomDraft
import vn.nguyenbao.bakery.domain.model.CustomForm
import vn.nguyenbao.bakery.domain.model.CustomSpec
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.AdvisorRepository
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.NewCustomRequest
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.ActionBar
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OptionItem
import vn.nguyenbao.bakery.ui.components.OptionList
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SectionCard
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

@Composable
fun CustomOrderScreen(onBack: () -> Unit, onSubmitted: (String) -> Unit) {
    val vm = appViewModel { CustomOrderViewModel(it.auth, it.orders, it.advisor, it.model3d) }
    val c = Bakery.colors
    val scroll = rememberScrollState()
    LaunchedEffect(vm.step) { scroll.scrollTo(0) }

    if (vm.agentMode) { AgentOrderScreen(vm, onBack, onSubmitted); return }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        TopNav("Đặt bánh riêng", onBack = { if (vm.step > 0) vm.back() else onBack() }, modifier = Modifier.statusBarsPadding(),
            trailing = { TextLink("Chat với trợ lý", { vm.agentMode = true }) })
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 18.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            StepHeader(vm.steps, vm.step)
            if (vm.step == 0) {
                ShopCakeGalleryEntry(vm)
                ShopModelsStrip()
            }
            when (vm.step) {
                0 -> DesignStep(vm)
                1 -> { ReceiveStep(vm); SectionCard("Kể cho tiệm về dịp này") { BriefForm(vm.brief, story = false) } }
                else -> ConfirmStep(vm)
            }
        }
        // Lỗi hiển thị ngay trên nút để khách luôn nhìn thấy
        vm.error?.let {
            Text(it, color = c.bad, style = Bakery.type.body,
                modifier = Modifier.fillMaxWidth().background(c.badSoft).padding(horizontal = 18.dp, vertical = 10.dp))
        }
        ActionBar(Modifier.navigationBarsPadding()) {
            when (vm.step) {
                0 -> PrimaryButton("Tiếp tục", vm::next, Modifier.weight(1f))
                1 -> { OutlineButton("Quay lại", vm::back); PrimaryButton("Tiếp tục", vm::next, Modifier.weight(1f)) }
                else -> {
                    OutlineButton("Sửa", { vm.goTo(0) })
                    PrimaryButton("Gửi yêu cầu", { vm.submit(onSubmitted) }, Modifier.weight(1f), loading = vm.submitting)
                }
            }
        }
    }
}

@Composable
private fun StepHeader(steps: List<String>, step: Int) {
    val c = Bakery.colors
    Column {
        // Chừa chỗ cho nhành trang trí vắt qua mép đầu trang
        Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp)) {
            Text("Bước ${step + 1}/3 · ${steps[step]}", style = Bakery.type.title, color = c.primary, modifier = Modifier.weight(1f))
            if (step < 2) Text("Tiếp: ${steps[step + 1]}", style = Bakery.type.muted, color = c.muted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            steps.indices.forEach { i ->
                Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (i <= step) c.accent else c.border))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesignStep(vm: CustomOrderViewModel) {
    val c = Bakery.colors
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.pickPhoto(uri, ctx.contentResolver) }
    AiFillCard(vm)
    SectionCard("Kích thước & số tầng", "Bắt buộc") {
        ChipGroup(ShopConfig.customSizes.map { it.first }, vm.size, { vm.size = it })
        Spacer(Modifier.height(8.dp))
        ChipGroup(ShopConfig.customTiers.map { it.first }, vm.tiers, { vm.tiers = it })
    }
    SectionCard("Hương vị") {
        Text("Cốt bánh", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(bottom = 6.dp))
        ChipGroup(ShopConfig.customBases, vm.base, { vm.base = it })
        Text("Nhân", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
        ChipGroup(ShopConfig.customFillings, vm.filling, { vm.filling = it })
    }
    SectionCard("Màu chủ đạo") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShopConfig.customColors.forEachIndexed { i, (name, argb) ->
                val on = i == vm.color
                Box(
                    Modifier.size(40.dp).clip(CircleShape).border(if (on) 3.dp else 1.dp, if (on) c.primary else c.border, CircleShape)
                        .padding(if (on) 4.dp else 0.dp).clip(CircleShape).background(Color(argb))
                        .clickable { vm.color = i }.semantics { contentDescription = name },
                )
            }
        }
        Text("Đang chọn: ${ShopConfig.customColors[vm.color].first}", style = Bakery.type.muted, color = c.muted, modifier = Modifier.padding(top = 8.dp))
    }
    SectionCard("Trang trí") {
        BakeryTextField(vm.cakeText, { vm.cakeText = it }, label = "Chữ trên bánh", placeholder = "Ví dụ: Mừng sinh nhật Mẹ", maxLength = ShopConfig.CAKE_TEXT_MAX)
        Spacer(Modifier.height(6.dp))
        val img = vm.referenceImage
        Box(
            Modifier.fillMaxWidth().height(if (img == null) 64.dp else 150.dp).clip(RoundedCornerShape(14.dp))
                .border(1.5.dp, c.border, RoundedCornerShape(14.dp))
                .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            contentAlignment = Alignment.Center,
        ) {
            if (img == null) Row(verticalAlignment = Alignment.CenterVertically) {
                BIcon(Ico.Image, tint = c.muted); Spacer(Modifier.width(8.dp))
                Text("Tải ảnh mẫu (không bắt buộc)", style = Bakery.type.body, color = c.muted)
            } else {
                AsyncImage(img, "Ảnh mẫu đã chọn", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Text("Đổi ảnh", style = Bakery.type.label, color = c.onPrimary,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(8.dp)).background(c.primary.copy(alpha = .8f)).padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }
    }
    SectionCard("Xem trước chiếc bánh", "Không bắt buộc") {
        Text("Chọn xong các mục trên, bạn có thể tạo ảnh minh hoạ và dựng mô hình 3D để xoay xem trước.",
            style = Bakery.type.muted, color = c.muted)
        if (vm.aiImage != null || vm.model3d != null || vm.userPhoto != null)
            PreviewSwitcher(vm.color, if (vm.model3d != null) 240.dp else 200.dp, vm.aiImage, vm.model3d, vm.userPhoto)
        CakeAiSteps(vm)
    }
}

/** Thẻ "Mô tả bánh, trợ lý điền giúp": khách viết bằng lời, trợ lý chọn sẵn cỡ, tầng, vị, màu, chữ. */
@Composable
private fun AiFillCard(vm: CustomOrderViewModel) {
    val c = Bakery.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.primary).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                BIcon(Ico.Spark, size = 18.dp, tint = c.onPrimary)
            }
            Column(Modifier.padding(start = 10.dp)) {
                Text("Mô tả bánh, trợ lý điền giúp", style = Bakery.type.title, color = c.onPrimary)
                Text("Viết ngắn gọn như nhắn tin, trợ lý sẽ điền sẵn các mục bên dưới", style = Bakery.type.muted, color = c.onPrimary.copy(alpha = .8f))
            }
        }
        OutlinedTextField(
            vm.aiPrompt, { vm.aiPrompt = it.take(300) }, Modifier.fillMaxWidth(), minLines = 2,
            placeholder = { Text("Ví dụ: bánh mừng thọ bà 80 tuổi, khoảng 20 người, tông hồng phấn, ít ngọt, tầm 600k", style = Bakery.type.body, color = c.muted) },
            textStyle = Bakery.type.body.copy(color = c.text), shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.surface, unfocusedContainerColor = c.surface, focusedBorderColor = c.accent,
                unfocusedBorderColor = Color.Transparent, cursorColor = c.primary),
        )
        Surface(onClick = vm::fillWithAi, enabled = !vm.aiLoading, shape = RoundedCornerShape(14.dp), color = c.accent) {
            Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                if (vm.aiLoading) CircularProgressIndicator(Modifier.size(16.dp), color = c.text, strokeWidth = 2.dp)
                else BIcon(Ico.Spark, size = 16.dp, tint = c.text)
                Spacer(Modifier.width(8.dp))
                Text(if (vm.aiLoading) "Đang đọc mô tả…" else "Điền vào phiếu", style = Bakery.type.label, color = c.text)
            }
        }
        vm.aiResult?.let { r ->
            Text(r.explanation, style = Bakery.type.muted, color = c.heroGold)
        }
    }
}

@Composable
private fun ReceiveStep(vm: CustomOrderViewModel) {
    SectionCard("Ngày nhận", "Đặt trước từ ${ShopConfig.CUSTOM_LEAD_DAYS} ngày") {
        ChipGroup(vm.dates.map { TimeUtil.dayLabel(it) }, vm.date, { vm.date = it })
    }
    SectionCard("Giờ nhận") { ChipGroup(ShopConfig.customTimes, vm.time, { vm.time = it }) }
    SectionCard("Hình thức nhận") {
        OptionList(listOf(
            OptionItem(DeliveryMethod.PICKUP.name, "Nhận tại tiệm", Shop.settings.address, "Miễn phí", Ico.Store),
            OptionItem(DeliveryMethod.SHIP.name, "Giao tận nơi", "Phí ${Shop.settings.shippingFee.vnd()}, miễn phí từ ${Shop.settings.freeShipFrom.vnd()}", Shop.settings.shippingFee.vnd(), Ico.Truck),
        ), vm.delivery.name) { vm.delivery = DeliveryMethod.valueOf(it) }
        if (vm.delivery == DeliveryMethod.SHIP) {
            Spacer(Modifier.height(10.dp))
            BakeryTextField(vm.address, { vm.address = it }, label = "Địa chỉ giao", placeholder = "Số nhà, đường, phường")
        }
    }
    SectionCard("Ngân sách dự kiến") { ChipGroup(ShopConfig.customBudgets, vm.budget, { vm.budget = it }) }
    SectionCard("Ghi chú cho tiệm") {
        BakeryTextField(vm.note, { vm.note = it }, placeholder = "Ví dụ: ít ngọt, thêm hoa kem quanh tầng dưới", singleLine = false, minLines = 3, maxLength = 300)
    }
}

@Composable
private fun ConfirmStep(vm: CustomOrderViewModel) {
    val c = Bakery.colors
    val s = vm.spec()
    SectionCard("Tóm tắt yêu cầu") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KeyValue("Kích thước", "${s.size} · ${s.tiers}")
            KeyValue("Hương vị", "${s.base} · ${s.filling}")
            KeyValue("Màu", s.color)
            KeyValue("Chữ trên bánh", s.cakeText.ifBlank { "—" })
            KeyValue("Ảnh mẫu", if (vm.referenceImage != null) "Đã đính kèm" else "Không")
            KeyValue("Nhận bánh", "${TimeUtil.dayLabel(vm.dates[vm.date])} · ${ShopConfig.customTimes[vm.time]}")
            KeyValue("Hình thức", vm.delivery.label)
            if (vm.delivery == DeliveryMethod.SHIP) KeyValue("Địa chỉ", vm.address.trim())
            vm.brief.toBrief().let { b -> KeyValue("Dịp", "${b.occasion}, ${b.people}"); KeyValue("Dị ứng, kiêng", b.allergy); KeyValue("Tiệm liên lạc", b.contact.label) }
            KeyValue("Ngân sách", s.budget)
            if (vm.note.isNotBlank()) KeyValue("Ghi chú", vm.note.trim())
        }
    }
    BakeryCard(background = c.accentSoft, bordered = false) {
        Text("Giá: tiệm báo sau khi trao đổi", style = Bakery.type.title, color = c.accentInk)
        Text("Người của tiệm trao đổi với bạn rồi gửi phiếu chốt ghi từng khoản. Đồng ý phiếu rồi bạn mới đặt cọc 30%.",
            style = Bakery.type.muted, color = c.text, modifier = Modifier.padding(top = 4.dp), textAlign = TextAlign.Start)
    }
}
