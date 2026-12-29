package vn.nguyenbao.bakery.ui.custom

import android.content.ContentResolver
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import vn.nguyenbao.bakery.R
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SectionCard
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery

private data class ShopCakePhoto(@DrawableRes val image: Int, val name: String)

/** Bánh do tiệm làm: ảnh có nhãn, quầy hoặc nét chữ của tiệm. */
private val madeHere = listOf(
    ShopCakePhoto(R.drawable.shop_cake_18, "Người Nhện xanh biển"),
    ShopCakePhoto(R.drawable.shop_cake_19, "Vòng trái cây nơ dây"),
    ShopCakePhoto(R.drawable.shop_cake_20, "Cầu vồng hồng bé gái"),
    ShopCakePhoto(R.drawable.shop_cake_21, "Nhóm thú vẽ nét"),
    ShopCakePhoto(R.drawable.shop_cake_22, "Công chúa băng tuyết"),
    ShopCakePhoto(R.drawable.shop_cake_23, "Cặp đôi vẽ nét tim đỏ"),
    ShopCakePhoto(R.drawable.shop_cake_26, "Mèo cam tạo hình"),
    ShopCakePhoto(R.drawable.shop_cake_27, "Kỳ lân xù đang ngủ"),
    ShopCakePhoto(R.drawable.shop_cake_28, "Doraemon nằm tạo hình"),
    ShopCakePhoto(R.drawable.shop_cake_29, "Bò xanh tạo hình"),
    ShopCakePhoto(R.drawable.shop_cake_30, "Cầu vồng hồng chữ Love"),
    ShopCakePhoto(R.drawable.shop_cake_31, "Mèo xanh vẽ nét"),
    ShopCakePhoto(R.drawable.shop_cake_32, "Vòng nhân vật nhiều màu"),
    ShopCakePhoto(R.drawable.shop_cake_33, "Bó hoa hồng phấn"),
    ShopCakePhoto(R.drawable.shop_cake_35, "Túi lộc đỏ thỏi vàng"),
    ShopCakePhoto(R.drawable.shop_cake_36, "Mèo thần tài thỏi vàng"),
    ShopCakePhoto(R.drawable.shop_cake_37, "Làng Giáng sinh chữ nhật"),
    ShopCakePhoto(R.drawable.shop_cake_38, "Hoa hồng cam và bướm"),
    ShopCakePhoto(R.drawable.shop_cake_39, "Mặt heo hồng vẽ nét"),
    ShopCakePhoto(R.drawable.shop_cake_40, "Hồng viền hoa nhỏ"),
    ShopCakePhoto(R.drawable.shop_cake_41, "Hai tầng ren hồng"),
    ShopCakePhoto(R.drawable.shop_cake_42, "Mặt gấu nâu vẽ nét"),
    ShopCakePhoto(R.drawable.shop_cake_43, "Tim trắng vòng hoa màu"),
    ShopCakePhoto(R.drawable.shop_cake_44, "Hồng viền ren vương miện"),
    ShopCakePhoto(R.drawable.shop_cake_45, "Lịch vuông và hoa hồng"),
)

/**
 * Ảnh có trên trang của tiệm nhưng chưa chắc do tiệm làm, nên không nhận là bánh của tiệm.
 * Ảnh mang nhãn tiệm khác đã bỏ hẳn. Chủ tiệm xác nhận ảnh nào thì chuyển ảnh đó lên madeHere.
 */
private val ideas = listOf(
    ShopCakePhoto(R.drawable.shop_cake_02, "Bánh mini lát vàng cam"),
    ShopCakePhoto(R.drawable.shop_cake_03, "Trái cây vàng nơ trắng"),
    ShopCakePhoto(R.drawable.shop_cake_04, "Bánh miếng ghép chữ"),
    ShopCakePhoto(R.drawable.shop_cake_08, "Bánh miếng hoa hồng"),
    ShopCakePhoto(R.drawable.shop_cake_11, "Chữ nổi pastel kèm gấu"),
    ShopCakePhoto(R.drawable.shop_cake_13, "Gấu thỏ và nơ hồng"),
    ShopCakePhoto(R.drawable.shop_cake_24, "Mèo xanh đội nón"),
    ShopCakePhoto(R.drawable.shop_cake_25, "Nơ hồng quanh viền"),
)

private val shopCakePhotos = madeHere + ideas

private fun ShopCakePhoto.uri(packageName: String): Uri =
    Uri.Builder()
        .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        .authority(packageName)
        .appendPath(image.toString())
        .build()

@Composable
internal fun ShopCakeGalleryEntry(vm: CustomOrderViewModel) {
    val resolver = LocalContext.current.contentResolver
    var visible by rememberSaveable { mutableStateOf(false) }
    SectionCard("Mẫu bánh") {
        OutlineButton("Xem ${shopCakePhotos.size} mẫu bánh", { visible = true }, Modifier.fillMaxWidth())
    }
    if (visible) {
        ShopCakeGallery(onDismiss = { visible = false }) { uri ->
            vm.pickPhoto(uri, resolver)
            visible = false
        }
    }
}

@Composable
private fun ShopCakeGallery(onDismiss: () -> Unit, onPick: (Uri) -> Unit) {
    val packageName = LocalContext.current.packageName
    val colors = Bakery.colors
    val shape = RoundedCornerShape(14.dp)
    val gridState = rememberLazyGridState()
    var previewImage by rememberSaveable { mutableIntStateOf(0) }
    val preview = shopCakePhotos.firstOrNull { it.image == previewImage }
    val goBack = { if (preview == null) onDismiss() else previewImage = 0 }

    Dialog(onDismissRequest = goBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            containerColor = colors.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column {
                    TopNav(preview?.name ?: "Mẫu bánh", onBack = goBack)
                    if (preview != null) {
                        PrimaryButton(
                            "Dùng ảnh này", { onPick(preview.uri(packageName)) },
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            },
        ) { padding ->
            if (preview == null) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(104.dp),
                    state = gridState,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf("Bánh tiệm đã làm" to madeHere, "Mẫu tham khảo, tiệm làm theo ý bạn" to ideas).forEach { (title, photos) ->
                    item(key = title, span = { GridItemSpan(maxLineSpan) }, contentType = "title") {
                        Text(title, style = Bakery.type.title, color = colors.text, modifier = Modifier.padding(top = 4.dp))
                    }
                    items(photos, key = { it.image }, contentType = { "photo" }) { photo ->
                        Column(
                            Modifier.clip(shape).clickable(onClickLabel = "Xem ảnh") { previewImage = photo.image },
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            AsyncImage(
                                photo.uri(packageName), null,
                                Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(colors.soft),
                                contentScale = ContentScale.Crop,
                            )
                            Text(photo.name, style = Bakery.type.label, color = colors.text,
                                modifier = Modifier.padding(horizontal = 5.dp))
                        }
                    }
                    }
                }
            } else {
                AsyncImage(
                    preview.uri(packageName), preview.name,
                    Modifier.fillMaxSize().padding(padding).padding(16.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}
