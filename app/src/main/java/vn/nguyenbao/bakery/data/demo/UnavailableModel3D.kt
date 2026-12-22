package vn.nguyenbao.bakery.data.demo

import android.graphics.Bitmap
import java.io.File
import vn.nguyenbao.bakery.domain.repository.Model3DJob
import vn.nguyenbao.bakery.domain.repository.Model3DRepository

/** Bản chạy không có Firebase: chưa dựng được 3D. */
class UnavailableModel3D : Model3DRepository {
    override val available = false
    private fun no() = Result.failure<Nothing>(IllegalStateException("Dựng mô hình 3D cần kết nối máy chủ của tiệm."))
    override suspend fun start(image: Bitmap): Result<String> = no()
    override suspend fun status(taskId: String): Result<Model3DJob> = no()
    override suspend fun download(path: String, dest: File): Result<File> = no()
}
