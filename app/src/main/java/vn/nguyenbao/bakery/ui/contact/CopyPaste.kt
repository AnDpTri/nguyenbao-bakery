package vn.nguyenbao.bakery.ui.contact

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.theme.Bakery

private val Context.clipboard get() = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

/** Nhấn giữ một tin để chép, như các app nhắn tin khác. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.holdToCopy(text: String): Modifier {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    return combinedClickable(interactionSource = null, indication = null, onLongClickLabel = "Chép tin nhắn", onClick = {}, onLongClick = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        ctx.clipboard.setPrimaryClip(ClipData.newPlainText("Tin nhắn", text))
        // Từ Android 13 hệ thống tự báo đã chép
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(ctx, "Đã chép tin nhắn", Toast.LENGTH_SHORT).show()
    })
}

/** Ảnh đang nằm trong bộ nhớ tạm, nếu có */
private fun Context.copiedImage(): Uri? = clipboard.takeIf { it.primaryClipDescription?.let { d -> (0 until d.mimeTypeCount).any { i -> ClipDescription.compareMimeTypes(d.getMimeType(i), "image/*") } } == true }
    ?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri

/** [open]: chọn ảnh từ máy, hoặc dùng ảnh vừa chép nếu có. [pasteKeys]: Ctrl+V trong ô nhập, chữ thì vẫn dán như thường. */
class PhotoSource(val open: () -> Unit, val pasteKeys: Modifier)

@Composable
fun rememberPhotoSource(onPick: (Uri) -> Unit, onPaste: (Uri) -> Unit): PhotoSource {
    val ctx = LocalContext.current
    var copied by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onPick(uri) }
    val gallery = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    copied?.let { uri ->
        AlertDialog(onDismissRequest = { copied = null }, containerColor = Bakery.colors.surface,
            title = { Text("Bạn muốn dùng ảnh nào?", style = Bakery.type.h2) },
            confirmButton = { TextLink("Dán ảnh vừa chép", { copied = null; onPaste(uri) }) },
            dismissButton = { TextLink("Chọn từ máy", { copied = null; gallery() }) })
    }
    return PhotoSource(
        open = { val c = ctx.copiedImage(); if (c != null) copied = c else gallery() },
        pasteKeys = Modifier.onPreviewKeyEvent { e ->
            val image = if (e.type == KeyEventType.KeyDown && e.isCtrlPressed && e.key == Key.V) ctx.copiedImage() else null
            if (image != null) onPaste(image)
            image != null
        },
    )
}
