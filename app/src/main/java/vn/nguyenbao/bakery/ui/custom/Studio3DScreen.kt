package vn.nguyenbao.bakery.ui.custom

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.SeasonGarland
import vn.nguyenbao.bakery.ui.components.TapedFrame
import vn.nguyenbao.bakery.ui.components.TapedPhoto
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.Ticket
import vn.nguyenbao.bakery.ui.components.TicketButton
import vn.nguyenbao.bakery.ui.components.TicketHead
import vn.nguyenbao.bakery.ui.components.TicketLine
import vn.nguyenbao.bakery.ui.components.TicketRule
import vn.nguyenbao.bakery.ui.components.gingham
import vn.nguyenbao.bakery.ui.components.ticketInk
import vn.nguyenbao.bakery.ui.contact.rememberPhotoSource
import vn.nguyenbao.bakery.ui.theme.Bakery

/**
 * Bánh 3D: khách đưa ảnh hoặc tả bằng lời, nhận lại mô hình 3D để xoay xem.
 * Có mô tả thì tạo ảnh trước cho khách duyệt, vì mỗi lần dựng 3D đều tốn phí của tiệm.
 */
@Composable
fun Studio3DScreen(contentPadding: PaddingValues, order: @Composable (CustomOrderViewModel, () -> Unit) -> Unit) {
    val vm = appViewModel { CustomOrderViewModel(it.auth, it.orders, it.advisor, it.model3d) }
    val c = Bakery.colors
    val ctx = LocalContext.current
    var words by rememberSaveable { mutableStateOf("") }
    var ordering by rememberSaveable { mutableStateOf(false) }
    val photo = rememberPhotoSource({ vm.pickPhoto(it, ctx.contentResolver) }, { vm.pastePhoto(it, ctx.contentResolver, ctx.cacheDir) })
    val pick = photo.open
    LaunchedEffect(Unit) { vm.useCache(ctx.cacheDir, ctx.assets); vm.checkTrial() }

    // Ưng chiếc bánh thì đặt luôn, ảnh vừa dùng đi kèm phiếu
    if (ordering) {
        BackHandler { ordering = false }
        val under = PaddingValues(bottom = contentPadding.calculateBottomPadding())
        Box(Modifier.padding(under).consumeWindowInsets(under)) { order(vm) { ordering = false } }
        return
    }

    val model = vm.model3d
    val picture = vm.userPhoto ?: vm.aiImage
    Box(Modifier.fillMaxSize().gingham().padding(bottom = contentPadding.calculateBottomPadding())) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 22.dp).padding(top = 14.dp, bottom = 24.dp)) {
            if (model != null) Done(model, vm.trial, { vm.dropSample(); ordering = true }) { words = ""; vm.clearCake() }
            else Ticket(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 22.dp).padding(top = 26.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    TicketHead("Phiếu bánh 3D")
                    Spacer(Modifier.height(26.dp))
                    when {
                        picture != null -> TapedPhoto(picture, if (vm.userPhoto != null) "Ảnh bánh bạn chọn" else "Ảnh bánh vẽ theo lời tả")
                        vm.aiImageLoading -> Slot("Đang vẽ bánh theo lời tả", busy = true)
                        else -> Slot("Dán ảnh mẫu vào đây", onClick = pick)
                    }
                    Spacer(Modifier.height(24.dp))
                    when {
                        vm.modelBusy -> { Steps(vm.userPhoto != null, vm.modelProgress); Quiet("Huỷ phiếu", vm::clearCake) }
                        picture != null -> {
                            (vm.modelError ?: vm.aiImageError)?.let { Problem(it) }
                            TicketButton(if (vm.modelError == null) "Dựng bánh 3D" else "Dựng lại", { vm.buildModel(fromPhoto = vm.userPhoto != null) }, enabled = !vm.aiImageLoading)
                            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                                if (vm.userPhoto != null) Quiet("Đổi ảnh", pick) else Quiet(if (vm.aiImageLoading) "Đang vẽ…" else "Vẽ lại") { vm.imageFromWords(words) }
                                Quiet("Làm lại từ đầu", vm::clearCake)
                            }
                        }
                        else -> {
                            Words(words, { words = it.take(300) }, photo.pasteKeys)
                            vm.aiImageError?.let { Problem(it) }
                            Spacer(Modifier.height(20.dp))
                            TicketButton("Vẽ bánh theo lời tả", { vm.imageFromWords(words) }, enabled = words.trim().length >= 6, loading = vm.aiImageLoading)
                        }
                    }
                }
            }
            if (model == null && picture == null) {
                Text("Có ảnh thì khỏi tả, có lời tả thì khỏi cần ảnh.", style = Bakery.type.body, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 20.dp))
                ShopModelsStrip()
            }
        }
        SeasonGarland()
    }
}

/** Ô trống chờ ảnh, dán trên phiếu */
@Composable
private fun Slot(label: String, busy: Boolean = false, onClick: () -> Unit = {}) {
    val c = Bakery.colors
    TapedFrame {
        Column(Modifier.size(244.dp, 188.dp).background(c.background).drawBehind {
            drawRect(c.accent, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))))
        }.clickable(enabled = !busy, onClick = onClick), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (busy) CircularProgressIndicator(Modifier.size(32.dp), color = ticketInk(), strokeWidth = 3.dp) else BIcon(Ico.Image, size = 34.dp, tint = c.accentInk)
            Text(label, style = Bakery.type.title, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

/** Phần viết tay trên phiếu: mỗi dòng chữ nằm trên một dòng kẻ */
@Composable
private fun Words(value: String, onChange: (String) -> Unit, keys: Modifier) {
    val c = Bakery.colors
    val style = Bakery.type.body.copy(fontSize = 16.sp, lineHeight = 32.sp, color = c.text, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))
    Column(Modifier.fillMaxWidth()) {
        Text("Hoặc tả chiếc bánh", style = Bakery.type.label, color = ticketInk())
        BasicTextField(value, onChange, keys.fillMaxWidth(), textStyle = style, minLines = 2, maxLines = 5, cursorBrush = SolidColor(c.primary), decorationBox = { field ->
            Box(Modifier.drawBehind {
                val step = 32.sp.toPx(); var y = step
                while (y <= size.height + 1f) { drawLine(Color(0xFFDCCBB2), Offset(0f, y - 1f), Offset(size.width, y - 1f), 1.dp.toPx()); y += step }
            }) {
                if (value.isEmpty()) Text("Hai tầng, hồng phấn, trên có hoa hồng và một cây nến", style = style, color = c.muted)
                field()
            }
        })
    }
}

/** Ba chặng của phiếu, chặng đang chạy có số phần trăm */
@Composable
private fun Steps(own: Boolean, progress: Int) {
    val c = Bakery.colors
    val ink = ticketInk()
    val rows = listOf((if (own) "Đã nhận ảnh" else "Đã vẽ xong ảnh") to 2, "Đang dựng bánh 3D" to 1, "Bánh của bạn" to 0)
    Column(Modifier.fillMaxWidth()) {
        rows.forEachIndexed { i, (label, state) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).drawBehind {
                if (i < rows.lastIndex) drawLine(Color(0xFFCDB898), Offset(14.dp.toPx(), 28.dp.toPx()), Offset(14.dp.toPx(), size.height), 2.dp.toPx())
            }, verticalAlignment = Alignment.Top) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(if (state == 2) c.ok else c.surface).border(if (state == 1) 3.dp else 2.dp, when (state) { 2 -> c.ok; 1 -> ink; else -> Color(0xFFCDB898) }, CircleShape), contentAlignment = Alignment.Center) {
                    if (state == 2) BIcon(Ico.Check, size = 16.dp, tint = c.onPrimary)
                }
                Column(Modifier.weight(1f).padding(start = 14.dp, top = 3.dp, bottom = 14.dp)) {
                    Text(label, style = Bakery.type.title, color = if (state == 1) c.text else c.muted)
                    if (state == 1) Text("Thường mất 1 đến 3 phút", style = Bakery.type.muted, color = c.muted)
                }
                if (state == 1 && progress > 0) Text("$progress%", style = Bakery.type.h1, color = ink)
            }
        }
    }
}

/** Xong: chiếc bánh đứng nhô lên khỏi tờ phiếu */
@Composable
private fun Done(model: List<File>, trial: Boolean, onOrder: () -> Unit, onAgain: () -> Unit) {
    val c = Bakery.colors
    Box {
        Ticket(Modifier.fillMaxWidth().padding(top = 168.dp)) {
            Column(Modifier.padding(horizontal = 22.dp).padding(top = 134.dp, bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TicketHead("Bánh của bạn đây")
                Text(if (trial) "Đang chạy thử: đây là mô hình mẫu, chưa dựng theo ảnh của bạn." else "Kéo bánh để xoay, chụm hai ngón để phóng to.", style = Bakery.type.body,
                    color = if (trial) ticketInk() else c.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                TicketLine("Theo mẫu", "Ảnh bạn gửi")
                TicketRule()
                TicketLine("Giá", "Tiệm báo sau khi trao đổi")
                Spacer(Modifier.height(14.dp))
                TicketButton("Đặt bánh này", onOrder)
                Quiet("Viết phiếu khác", onAgain)
            }
        }
        Model3DViewer(model, Modifier.fillMaxWidth().offset(y = (-42).dp).height(340.dp), CLEAR)
    }
}

@Composable
private fun Quiet(text: String, onClick: () -> Unit) = Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) { TextLink(text, onClick) }

@Composable
private fun Problem(text: String) = Text(text, style = Bakery.type.body, color = Bakery.colors.bad, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
