package vn.nguyenbao.bakery.ui.custom

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import vn.nguyenbao.bakery.ui.components.CakeImage
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.IconCircleButton
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.ui.theme.BakeryShapes

/**
 * Mô hình 3D của từng sản phẩm trong tủ bánh (dựng từ ảnh thật bằng Tripo/Hunyuan/Meshy).
 *
 * - Mức nhẹ ({id}_lo.glb) và vừa ({id}_md.glb) đóng gói sẵn trong app: assets/models, xem được khi không có mạng.
 * - Bản gốc không bỏ chi tiết ({id}_hi.glb, 13–15 MB) để trên Firebase Hosting, trình xem tự tải khi máy đủ khoẻ.
 *   Chưa đưa lên Hosting thì trình xem báo lỗi nạp mức đó và tự ở lại mức vừa.
 */
object ProductModels {
    /** Thư mục mô hình trên Firebase Hosting (firebase/hosting/public/models). */
    const val HOSTING = "https://nguyenbao-bakery.web.app/models/"

    /** Tăng số này mỗi khi đăng lại bản gốc, để máy đã xem không giữ file cũ trong bộ nhớ đệm. */
    private const val HI_VERSION = 5

    private var cache: Set<String>? = null

    private fun bundled(ctx: Context): Set<String> =
        cache ?: (ctx.assets.list("models")?.toSet() ?: emptySet()).also { cache = it }

    /** Các mức chi tiết (nhẹ → bản gốc) của sản phẩm; null nếu sản phẩm chưa có mô hình. */
    fun levels(ctx: Context, productId: String): List<String>? {
        val files = bundled(ctx)
        val local = listOf("lo", "md").map { "${productId}_$it.glb" }.filter { it in files }
        if (local.isEmpty()) return null
        return local.map { assetModelUrl(it) } + (HOSTING + "${productId}_hi.glb?v=$HI_VERSION")
    }
}

/** Bánh đã có mô hình 3D, theo thứ tự hiện trong dải mẫu (mã sản phẩm = tên ảnh = tên file mô hình). */
private val SHOWCASE = listOf(
    "bento" to "Bánh bento nơ hồng", "bow" to "Bánh kem nơ hồng", "twenty" to "Bánh kem tuổi 20",
    "mango" to "Bánh kem xoài nho xanh", "fruit" to "Bánh kem dâu xoài", "balloon" to "Bánh bóng bay HBD",
    "grandpa" to "Bánh kem tặng ông", "baby" to "Bánh kem bé trai",
    "couple" to "Bánh kem cặp đôi", "money" to "Bánh kem phát tài", "car" to "Bánh kem xế hộp", "funny" to "Bánh kem hội bạn",
)

/**
 * Dải mẫu bánh 3D của tiệm (dùng ở màn Đặt riêng): khách lướt ngang, thích mẫu nào bấm vào để xoay xem toàn màn hình.
 */
@Composable
fun ShopModelsStrip(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val items = androidx.compose.runtime.remember { SHOWCASE.mapNotNull { (id, name) -> ProductModels.levels(ctx, id)?.let { Triple(id, name, it) } } }
    if (items.isEmpty()) return
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Triple<String, String, List<String>>?>(null) }
    val c = Bakery.colors
    Column(modifier) {
        Text("Mẫu bánh tham khảo · bấm để xoay 3D",
            style = Bakery.type.label, color = c.text,
            modifier = Modifier.padding(bottom = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items.size) { i ->
                val (id, name, _) = items[i]
                Column(
                    Modifier.width(112.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surface)
                        .clickable { open = items[i] }
                ) {
                    Box {
                        CakeImage(id,
                            Modifier.fillMaxWidth().height(96.dp), contentDescription = name)
                        Text("3D",
                            style = Bakery.type.muted.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = c.onPrimary,
                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                .clip(BakeryShapes.pill).background(c.primary)
                                .padding(horizontal = 7.dp, vertical = 2.dp))
                    }
                    Text(name, style = Bakery.type.muted.copy(fontSize = 12.sp),
                        color = c.text, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                }
            }
        }
    }
    open?.let { (_, name, levels) -> Model3DDialog(name, levels) { open = null } }
}

/** Trình xem 3D toàn màn hình (dùng ở trang chi tiết bánh và dải mẫu bánh). */
@Composable
fun Model3DDialog(title: String, levels: List<String>, onClose: () -> Unit) {
    val c = Bakery.colors
    Dialog(onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(c.background)) {
            Model3DViewerUrls(levels, Modifier.fillMaxSize())
            Column(Modifier.statusBarsPadding().padding(16.dp)) {
                IconCircleButton(Ico.Back, "Đóng", onClose)
                Text(title, style = Bakery.type.h2,
                    modifier = Modifier.padding(top = 10.dp))
                Text("Mô hình dựng từ ảnh bánh thật",
                    style = Bakery.type.muted, color = c.muted)
            }
        }
    }
}
