package vn.nguyenbao.bakery.data.firebase

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import vn.nguyenbao.bakery.domain.repository.Model3DJob
import vn.nguyenbao.bakery.domain.repository.Model3DRepository
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Gọi Cloud Functions startCake3D / cake3DStatus (vùng asia-southeast1).
 * Máy chủ tải ảnh lên Tripo, chờ dựng xong, nén GLB rồi lưu vào Storage models/{uid}/{taskId}.glb.
 */
class FirebaseModel3DService(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("asia-southeast1"),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
) : Model3DRepository {
    override val available = true

    override suspend fun start(image: Bitmap): Result<String> = call {
        val b64 = withContext(Dispatchers.Default) {
            // Thu về tối đa 1024px, JPEG 90: đủ nét cho Tripo, gọn để gửi
            val scale = minOf(1f, 1024f / maxOf(image.width, image.height))
            val img = if (scale < 1f) Bitmap.createScaledBitmap(image, (image.width * scale).toInt(), (image.height * scale).toInt(), true) else image
            val out = ByteArrayOutputStream(); img.compress(Bitmap.CompressFormat.JPEG, 90, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }
        val r = functions.getHttpsCallable("startCake3D").call(mapOf("imageBase64" to b64)).await()
        (r.getData() as Map<*, *>)["taskId"] as String
    }

    override suspend fun status(taskId: String): Result<Model3DJob> = call {
        val r = functions.getHttpsCallable("cake3DStatus").call(mapOf("taskId" to taskId)).await()
        val m = r.getData() as Map<*, *>
        Model3DJob(
            status = m["status"] as? String ?: "running",
            progress = (m["progress"] as? Number)?.toInt() ?: 0,
            path = m["path"] as? String,
            message = m["message"] as? String,
            levels = (m["paths"] as? Map<*, *>)?.let { p ->
                listOf("lo", "md", "hi").mapNotNull { k -> (p[k] as? String)?.let { k to it } }
            } ?: emptyList(),
        )
    }

    override suspend fun download(path: String, dest: File): Result<File> = call {
        dest.parentFile?.mkdirs()
        storage.reference.child(path).getFile(dest).await()
        dest
    }

    private suspend fun <T> call(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: FirebaseFunctionsException) {
        Log.w(TAG, "functions ${e.code}", e)
        Result.failure(IllegalStateException(when (e.code) {
            FirebaseFunctionsException.Code.NOT_FOUND, FirebaseFunctionsException.Code.UNIMPLEMENTED ->
                "Máy chủ dựng 3D chưa được bật."
            else -> e.message ?: "Không dựng được mô hình 3D."
        }))
    } catch (e: Exception) {
        Log.w(TAG, "model3d", e)
        Result.failure(IllegalStateException("Kết nối mạng không ổn định, chưa dựng được mô hình 3D."))
    }

    private companion object { const val TAG = "Model3D" }
}
