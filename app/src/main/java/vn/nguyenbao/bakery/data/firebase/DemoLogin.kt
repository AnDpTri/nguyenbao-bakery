package vn.nguyenbao.bakery.data.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import vn.nguyenbao.bakery.domain.model.Role
import vn.nguyenbao.bakery.domain.model.UserProfile

/**
 * Nút dùng thử: vào thẳng bằng tài khoản Firebase ẩn danh, không mật khẩu, làm việc trên dữ liệu thật của đúng một khách thử (Chi Lan).
 * Trang quản trị web (?demo=quan-tri) dùng chung khách này nên hai bên nhắn và làm đơn qua lại được. Luật Firestore (hàm desk) chặn mọi khách khác.
 */
object DemoLogin {
    const val CUSTOMER = "H5MO6ClrVcg4FbieSwoF4cc1wkm1"
    private val prefs get() = FirebaseApp.getInstance().applicationContext.getSharedPreferences("demo_login", Context.MODE_PRIVATE)

    /** Vai đang thử, nhớ qua lần mở app sau; null là không ở chế độ dùng thử */
    var role: Role?
        get() = prefs.getString("role", null)?.let { r -> Role.entries.firstOrNull { it.name == r } }
        set(v) { prefs.edit().putString("role", v?.name).commit() }

    fun profile(role: Role, authUid: String) =
        if (role == Role.CUSTOMER) UserProfile(CUSTOMER, "Chi Lan", "", "0987654321", isDemo = true)
        else UserProfile(authUid, "Tiệm (dùng thử)", "", role = role, isDemo = true)
}
