package vn.nguyenbao.bakery.data.notify

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import vn.nguyenbao.bakery.BuildConfig
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.util.TimeUtil

/**
 * Báo tức thì cho máy của bên kia (cloudflare/src/notify.js). Tín hiệu không mang nội dung, chỉ đánh thức app để tự đọc Firestore.
 * Máy chủ chưa bật hoặc mất mạng thì bỏ qua: app vẫn tự nghe khi đang mở và tự kiểm tra 15 phút một lần khi đã tắt.
 */
object Push {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Ghi máy này là của ai, để máy chủ biết gửi về đâu */
    fun register(user: UserProfile) {
        if (user.isDemo) return
        scope.launch {
            runCatching {
                val token = FirebaseMessaging.getInstance().token.await()
                FirebaseFirestore.getInstance().collection("pushTokens").document(token)
                    .set(mapOf("uid" to user.uid, "staff" to user.isStaff, "at" to TimeUtil.now())).await()
            }.onFailure { Log.w("Push", "chưa đăng ký nhận thông báo", it) }
        }
    }

    fun order(id: String) = ring("order", id)
    fun contact(uid: String) = ring("contact", uid)

    private fun ring(kind: String, id: String) {
        val base = BuildConfig.MODEL3D_URL.trimEnd('/')
        if (base.isBlank()) return
        scope.launch {
            runCatching {
                val token = FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token ?: return@launch
                val con = (URL("$base/notify").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000; readTimeout = 15_000; requestMethod = "POST"; doOutput = true
                    setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Content-Type", "application/json")
                }
                try { con.outputStream.use { it.write(JSONObject().put(kind, id).toString().toByteArray()) }; Log.i("Push", "báo $kind: ${con.responseCode}") } finally { con.disconnect() }
            }.onFailure { Log.w("Push", "chưa báo được cho bên kia", it) }
        }
    }
}

class PushService : FirebaseMessagingService() {
    // Hệ thống cho khoảng 20 giây để xử lý một tín hiệu
    override fun onMessageReceived(message: RemoteMessage) { runBlocking { withTimeoutOrNull(18_000) { Notifier.checkOnce(applicationContext) } } }
}
