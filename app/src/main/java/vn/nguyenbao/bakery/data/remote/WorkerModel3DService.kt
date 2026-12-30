package vn.nguyenbao.bakery.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vn.nguyenbao.bakery.domain.repository.Model3DJob
import vn.nguyenbao.bakery.domain.repository.Model3DRepository

/**
 * Dựng mô hình 3D qua máy chủ Cloudflare Worker của tiệm (mã ở thư mục cloudflare/).
 * App chỉ gửi ảnh và mã đăng nhập Firebase; khoá Tripo nằm trên máy chủ, không có trong APK.
 */
class WorkerModel3DService(
    baseUrl: String,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) : Model3DRepository {
    private val base = baseUrl.trimEnd('/')
    override val available = true

    override suspend fun trial(): Boolean = call("/check") { JSONObject(it.text()).optBoolean("testMode") }.getOrDefault(false)

    override suspend fun start(image: Bitmap): Result<String> = call("/start", { con ->
        // Thu về tối đa 1024px, JPEG 90: đủ nét cho Tripo, gọn để gửi
        val scale = minOf(1f, 1024f / maxOf(image.width, image.height))
        val img = if (scale < 1f) Bitmap.createScaledBitmap(image, (image.width * scale).toInt(), (image.height * scale).toInt(), true) else image
        val bytes = ByteArrayOutputStream().also { img.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        con.requestMethod = "POST"
        con.doOutput = true
        con.setRequestProperty("Content-Type", "image/jpeg")
        con.setFixedLengthStreamingMode(bytes.size)
        con.outputStream.use { it.write(bytes) }
    }) { JSONObject(it.text()).getString("taskId") }

    override suspend fun status(taskId: String): Result<Model3DJob> = call("/status?job=" + enc(taskId)) {
        val j = JSONObject(it.text())
        val state = j.optString("status", "running")
        Model3DJob(state, j.optInt("progress"), path = taskId.takeIf { state == "success" }, message = j.optString("message").ifBlank { null })
    }

    /** [path] là mã việc; tải ra file tạm rồi mới đổi tên để không bao giờ mở phải file dở dang. */
    override suspend fun download(path: String, dest: File): Result<File> = call("/model?job=" + enc(path)) { con ->
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, dest.name + ".part")
        try {
            con.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            if (!tmp.renameTo(dest)) throw IOException("Không lưu được ${dest.name}")
        } finally {
            tmp.delete()
        }
        dest
    }

    private suspend fun <T> call(path: String, send: (HttpURLConnection) -> Unit = {}, read: (HttpURLConnection) -> T): Result<T> = try {
        val token = auth.currentUser?.getIdToken(false)?.await()?.token ?: throw ServerMessage("Bạn cần đăng nhập để dựng mô hình 3D.")
        withContext(Dispatchers.IO) {
            val con = (URL(base + path).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                send(con)
                if (con.responseCode != 200) {
                    val msg = runCatching { JSONObject(con.errorStream.bufferedReader().readText()).getString("error") }.getOrNull()
                    throw ServerMessage(msg ?: "Máy chủ dựng 3D đang gặp lỗi, bạn thử lại sau.")
                }
                Result.success(read(con))
            } finally {
                con.disconnect()
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: ServerMessage) {
        Result.failure(e)
    } catch (e: Exception) {
        Log.w("Model3D", path.substringBefore('?'), e)
        Result.failure(IllegalStateException("Kết nối mạng không ổn định, chưa dựng được mô hình 3D."))
    }

    private class ServerMessage(message: String) : Exception(message)

    private fun HttpURLConnection.text() = inputStream.bufferedReader().use { it.readText() }
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
