package vn.nguyenbao.bakery

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Bản debug (máy ảo, điện thoại thử): dùng "debug token" của App Check.
 *
 * Nếu local.properties có appcheck.debugToken (mã đã thêm ở Firebase Console → App Check → Manage debug tokens),
 * app ghi sẵn mã đó trước khi bật App Check, nên cài lên máy nào cũng gọi được Gemini.
 * Không có thì như mặc định: lần chạy đầu Logcat in ra mã mới (tag DebugAppCheckProvider) để đăng ký.
 */
object AppCheckSetup {
    fun install() {
        val token = BuildConfig.APPCHECK_DEBUG_TOKEN
        if (token.isNotBlank()) {
            val app = FirebaseApp.getInstance()
            app.applicationContext
                .getSharedPreferences("com.google.firebase.appcheck.debug.store." + app.persistenceKey, Context.MODE_PRIVATE)
                .edit().putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", token).apply()
        }
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        FirebaseAppCheck.getInstance().getAppCheckToken(false)
    }
}
