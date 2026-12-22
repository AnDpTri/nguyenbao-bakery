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
        // Nền sáng: biểu tượng thanh trạng thái màu tối
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContent { NguyenBaoTheme { AppRoot() } }
    }
}
