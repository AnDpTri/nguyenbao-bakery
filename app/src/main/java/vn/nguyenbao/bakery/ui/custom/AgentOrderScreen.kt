package vn.nguyenbao.bakery.ui.custom

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.io.File
import vn.nguyenbao.bakery.domain.model.CustomForm
import vn.nguyenbao.bakery.domain.model.ASK_PRICE
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.ui.components.ActionBar
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.CakeImage
import vn.nguyenbao.bakery.ui.components.Chip
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SeasonFrame
import vn.nguyenbao.bakery.ui.components.SoftButton
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.appearIn
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes
import vn.nguyenbao.bakery.util.TimeUtil

/**
 * Đặt bánh riêng bằng AI agent: khách trò chuyện, agent hỏi dần và điền phiếu.
 * Phiếu hiện ngay đầu màn hình, đủ thông tin thì hiện nút gửi (khách bấm xác nhận, AI không tự gửi).
 */
@Composable
fun AgentOrderScreen(vm: CustomOrderViewModel, onBack: () -> Unit, onSubmitted: (String) -> Unit) {
    val c = Bakery.colors
    val list = rememberLazyListState()
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { vm.refreshModel(ctx.cacheDir, ctx.filesDir) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.pickPhoto(uri, ctx.contentResolver) }
    LaunchedEffect(vm.agentMessages.size, vm.agentTyping) {
        list.animateScrollToItem((vm.agentMessages.size + if (vm.agentTyping) 1 else 0).coerceAtLeast(1) - 1)
    }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        SeasonFrame(Modifier.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconCircleButton(Ico.Back, "Quay lại", onBack)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Chat đặt bánh riêng", style = Bakery.type.h1)
                Text("Trợ lý ghi giúp, tiệm trao đổi sau", style = Bakery.type.muted.copy(fontSize = 12.sp), color = c.muted)
            }
            TextLink("Tự chọn", { vm.agentMode = false })
        }
        }
        FormCard(vm.form, vm.referenceImage != null, vm)
        Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShopCakeGalleryEntry(vm)
                    ShopModelsStrip(Modifier.padding(bottom = 4.dp))
                }
            }
            items(vm.agentMessages) { m ->
                Column(Modifier.appearIn()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
                        Text(m.text, style = Bakery.type.body, color = if (m.fromUser) c.onPrimary else c.text,
                            modifier = Modifier.widthIn(max = 290.dp)
                                .clip(RoundedCornerShape(18.dp, 18.dp, if (m.fromUser) 4.dp else 18.dp, if (m.fromUser) 18.dp else 4.dp))
                                .background(if (m.fromUser) c.primary else c.surface).padding(horizontal = 14.dp, vertical = 10.dp))
                    }
                }
            }
            if (vm.agentTyping) item { TypingDots() }
        }
        // Mép trên mờ dần: tin nhắn cuộn lên trôi vào nền thay vì bị cắt ngang dưới phiếu
        Box(Modifier.fillMaxWidth().height(22.dp).background(Brush.verticalGradient(listOf(c.background, c.background.copy(alpha = 0f)))))
        }
        if (vm.agentQuick.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            vm.agentQuick.forEach { q -> Chip(q, false, { vm.sendToAgent(q) }) }
        }
        vm.error?.let { Text(it, color = c.bad, style = Bakery.type.body, modifier = Modifier.fillMaxWidth().background(c.badSoft).padding(horizontal = 18.dp, vertical = 8.dp)) }
        // Đủ thông tin: hiện thanh gửi phía trên, ô nhắn vẫn còn để khách bổ sung (ngân sách, ghi chú...)
        if (vm.form.ready) {
            ActionBar {
                Column {
                    Text("Giá", style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.muted)
                    Text(ASK_PRICE, style = Bakery.type.price.copy(fontSize = 16.sp), color = c.accentInk)
                }
                PrimaryButton("Gửi yêu cầu", { vm.submit(onSubmitted) }, Modifier.weight(1f), loading = vm.submitting)
            }
        }
        run {
            Row(Modifier.fillMaxWidth().background(c.surface).navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconCircleButton(Ico.Image, "Gửi ảnh mẫu", { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    background = if (vm.referenceImage != null) c.accentSoft else c.surface)
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    vm.agentDraft, { vm.agentDraft = it.take(300) }, Modifier.weight(1f), singleLine = true,
                    placeholder = { Text("Trả lời trợ lý…", style = Bakery.type.body, color = c.muted) },
                    shape = BakeryShapes.pill, textStyle = Bakery.type.body.copy(color = c.text),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { vm.sendToAgent() }),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.primary, unfocusedBorderColor = c.border,
                        focusedContainerColor = c.background, unfocusedContainerColor = c.background, cursorColor = c.primary),
                )
                Spacer(Modifier.width(8.dp))
                IconCircleButton(Ico.Send, "Gửi", { vm.sendToAgent() }, background = c.primary, tint = c.onPrimary, border = false)
            }
        }
    }
}

/** Phiếu đặt bánh tóm tắt, cập nhật trực tiếp theo hội thoại; bấm để mở rộng/thu gọn. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormCard(f: CustomForm, hasImage: Boolean, vm: CustomOrderViewModel) {
    val c = Bakery.colors
    var open by remember { mutableStateOf(true) }
    val dates = remember { TimeUtil.customDates() }
    val items = listOf(
        "Dịp" to f.occasion,
        "Cỡ" to f.size?.let { ShopConfig.customSizes[it].first + (f.tiers?.let { t -> " · " + ShopConfig.customTiers[t].first } ?: "") },
        "Cốt" to f.base?.let { ShopConfig.customBases[it] + (f.filling?.let { x -> " · " + ShopConfig.customFillings[x] } ?: "") },
        "Màu" to f.color?.let { ShopConfig.customColors[it].first },
        "Chữ" to f.cakeText?.let { if (it.isBlank()) "Không viết chữ" else "“$it”" },
        "Ngày" to f.date?.let { TimeUtil.dayLabel(dates[it]) + (f.time?.let { t -> " · " + ShopConfig.customTimes[t] } ?: "") },
        "Nhận" to f.delivery?.let { if (it == DeliveryMethod.SHIP) "Giao: " + (f.address ?: "chưa có địa chỉ") else "Tại tiệm" },
        "Dị ứng" to f.allergy, "Liên lạc" to f.contact?.label,
        "Ngân sách" to f.budget?.let { ShopConfig.customBudgets[it] },
    )
    val required = 10
    val done = required - f.missing().size.coerceAtMost(required)
    Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surface)
        .border(1.dp, c.border, RoundedCornerShape(18.dp)).clickable { open = !open }.padding(14.dp).animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            f.color?.let { Box(Modifier.size(14.dp).clip(CircleShape).background(Color(ShopConfig.customColors[it].second)).border(1.dp, c.border, CircleShape)) }
            Text(if (f.color != null) "  Phiếu đặt bánh" else "Phiếu đặt bánh", style = Bakery.type.title, modifier = Modifier.weight(1f))
            Text(if (f.ready) "Đủ thông tin" else "$done/$required mục", style = Bakery.type.label, color = if (f.ready) c.ok else c.accentInk)
        }
        // Thanh tiến độ điền phiếu
        Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.border)) {
            Box(Modifier.fillMaxWidth(done / required.toFloat()).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.accent))
        }
        if (open) {
            // Bánh 3D cập nhật theo phiếu (có cỡ thì mới vẽ)
            if (f.size != null || vm.model3d != null || vm.aiImage != null || vm.userPhoto != null)
                PreviewSwitcher(f.color, if (vm.model3d != null) 240.dp else 150.dp, vm.aiImage, vm.model3d, vm.userPhoto)
            // Bước 2–3: đủ thông tin chính (hoặc đã gửi ảnh bánh có sẵn) thì cho tạo ảnh / dựng 3D
            if ((f.size != null && f.color != null) || vm.userPhoto != null) CakeAiSteps(vm)
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { (k, v) ->
                    Text("$k: ${v ?: "…"}", style = Bakery.type.muted.copy(fontSize = 12.sp), color = if (v != null) c.text else c.muted,
                        modifier = Modifier.clip(BakeryShapes.pill).background(if (v != null) c.accentSoft else c.background).padding(horizontal = 10.dp, vertical = 4.dp))
                }
                if (hasImage) Text("Ảnh mẫu: đã gửi", style = Bakery.type.muted.copy(fontSize = 12.sp), color = c.text,
                    modifier = Modifier.clip(BakeryShapes.pill).background(c.accentSoft).padding(horizontal = 10.dp, vertical = 4.dp))
            }
        }
    }
}

/** Ba chấm nhấp nháy "đang gõ…". */
@Composable
private fun TypingDots() {
    val c = Bakery.colors
    val t = rememberInfiniteTransition(label = "typing")
    Row(Modifier.clip(RoundedCornerShape(18.dp)).background(c.surface).padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) { i ->
            val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(
                tween(500, delayMillis = i * 150), RepeatMode.Reverse), label = "d$i")
            Box(Modifier.size(7.dp).clip(CircleShape).background(c.muted.copy(alpha = a)))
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

/**
 * Bước 2 (sinh ảnh) và bước 3 (dựng 3D từ ảnh) dùng chung cho chế độ chat và chọn tay.
 * Dựng 3D tốn phí và mất 1–3 phút nên chỉ chạy khi khách bấm.
 */
@Composable
fun CakeAiSteps(vm: CustomOrderViewModel) {
    val c = Bakery.colors
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SoftButton(
                if (vm.aiImageLoading) "Đang tạo ảnh…" else if (vm.aiImage != null) "Tạo ảnh khác" else "Tạo ảnh bánh",
                vm::generateImage, icon = Ico.Spark)
            if (vm.aiImage != null && !vm.modelBusy && vm.model3d == null) {
                Spacer(Modifier.width(8.dp))
                SoftButton("Dựng 3D từ ảnh AI", { vm.buildModel() }, icon = Ico.Cake)
            }
        }
        // Ảnh bánh có sẵn của khách (ảnh thật thường cho mô hình giống bánh hơn ảnh AI)
        if (vm.userPhoto != null && !vm.modelBusy && vm.model3d == null)
            SoftButton("Dựng 3D từ ảnh của bạn", { vm.buildModel(fromPhoto = true) }, icon = Ico.Image, modifier = Modifier.padding(top = 8.dp))
        vm.aiImageError?.let { Text(it, style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.bad, maxLines = 2, modifier = Modifier.padding(top = 4.dp)) }
        if (vm.aiImage != null && vm.aiImageFree && !vm.aiImageLoading)
            Text("Ảnh minh hoạ tạo bằng bản miễn phí, chỉ để bạn hình dung. Bánh được làm theo phiếu đặt, không theo ảnh.",
                style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.muted, modifier = Modifier.padding(top = 4.dp))
        if (vm.modelBusy) Column(Modifier.padding(top = 8.dp)) {
            Text(if (vm.modelProgress > 0) "Đang dựng mô hình 3D · ${vm.modelProgress}%" else "Đang gửi ảnh để dựng 3D…",
                style = Bakery.type.muted.copy(fontSize = 12.sp), color = c.text)
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.border)) {
                Box(Modifier.fillMaxWidth((vm.modelProgress.coerceAtLeast(4)) / 100f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.accent))
            }
            Text("Thường mất 1–3 phút. Bạn có thể tiếp tục trò chuyện, mô hình sẽ tự hiện khi xong.", style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.muted,
                modifier = Modifier.padding(top = 2.dp))
        } else if (vm.modelError != null && (vm.aiImage != null || vm.userPhoto != null)) Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(vm.modelError!!, style = Bakery.type.muted.copy(fontSize = 11.sp), color = c.bad, modifier = Modifier.weight(1f), maxLines = 2)
            TextLink("Thử lại", { vm.buildModel(fromPhoto = vm.aiImage == null) })
        }
    }
}
