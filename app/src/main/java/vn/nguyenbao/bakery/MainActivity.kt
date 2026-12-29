package vn.nguyenbao.bakery

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import vn.nguyenbao.bakery.ui.navigation.AppRoot
import vn.nguyenbao.bakery.ui.theme.NguyenBaoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openFrom(intent, savedInstanceState != null)
        // Nền sáng: biểu tượng thanh trạng thái màu tối
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContent { NguyenBaoTheme { AppRoot() } }
        // Android 13 trở lên: xin quyền hiện thông báo một lần (tin nhắn, bánh đã xong, đơn mới cho tiệm)
        if (android.os.Build.VERSION.SDK_INT >= 33 && savedInstanceState == null &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
                .launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); openFrom(intent, false) }

    /** Chạm thông báo thì mở đúng đơn hoặc đúng cuộc liên hệ. Chỉ nhận các đường dẫn app tự tạo. */
    private fun openFrom(i: android.content.Intent?, restored: Boolean) {
        val route = i?.getStringExtra("open") ?: return
        i.removeExtra("open")
        if (!restored && (route == "chat" || Regex("(order|admin/contact)/[A-Za-z0-9_-]+").matches(route))) vn.nguyenbao.bakery.ui.navigation.OpenRequest.route.value = route
    }
}
