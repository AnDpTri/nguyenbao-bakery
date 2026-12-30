package vn.nguyenbao.bakery.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.nguyenbao.bakery.domain.model.CustomForm
import vn.nguyenbao.bakery.domain.model.ShopConfig
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Sinh ảnh bánh từ phiếu đặt riêng (bước 2 của quy trình chọn → sinh ảnh → dựng 3D).
 *
 * - Mô tả tiếng Anh dùng chung cho mọi mô hình sinh ảnh (cho kết quả tốt hơn tiếng Việt).
 * - [FreeCakeImage]: dịch vụ sinh ảnh miễn phí, không cần khoá (Pollinations). Dùng khi Gemini tạo ảnh chưa bật
 *   (gói miễn phí của Firebase có hạn mức tạo ảnh bằng 0). Giới hạn: 1 ảnh mỗi 45 giây cho mỗi mạng, có logo nhỏ ở góc.
 */
object CakeImagePrompt {
    private val colorsEn = listOf("blush pink", "ivory cream", "mint green", "pastel sky blue", "chocolate brown", "butter yellow")
    private val basesEn = listOf("vanilla", "chocolate", "matcha green tea", "red velvet")
    private val fillingsEn = listOf("fresh whipped cream", "cream cheese", "strawberry jam")

    /** Lời tả của khách khi phiếu chưa có lựa chọn nào khác (màn Bánh 3D) */
    fun wordsOnly(f: CustomForm): String? = f.note?.takeIf { it.isNotBlank() && f == CustomForm(note = it) }

    fun of(f: CustomForm): String {
        // Chỉ có lời tả: theo đúng lời khách, không tự thêm màu, tầng hay cốt bánh mặc định
        wordsOnly(f)?.let { return "Photorealistic product photo of one celebration cake: $it. " +
            "Handmade cream cake on a plain round board, soft natural light, plain light background, 45-degree view showing the whole cake, centered, no people, no extra text, high detail." }
        val tiers = (f.tiers ?: 0) + 1
        val size = ShopConfig.customSizes[(f.size ?: 1).coerceIn(0, ShopConfig.customSizes.lastIndex)].first
        val color = colorsEn[(f.color ?: 1).coerceIn(0, colorsEn.lastIndex)]
        val text = f.cakeText?.takeIf { it.isNotBlank() && !it.equals("Không", true) }
        return buildString {
            append("Photorealistic professional product photo of a handmade ")
            append(if (tiers == 1) "single-tier" else "$tiers-tier stacked")
            append(" round celebration cake, $size diameter, smooth $color buttercream frosting with delicate piped borders, ")
            append("${basesEn[(f.base ?: 0).coerceIn(0, basesEn.lastIndex)]} sponge with ${fillingsEn[(f.filling ?: 0).coerceIn(0, fillingsEn.lastIndex)]}, ")
            if (text != null) append("the words \"$text\" neatly piped in script on the top, ")
            f.note?.takeIf { it.isNotBlank() }?.let { append("details: $it, ") }
            append("Vietnamese artisan bakery style, on a white cake stand, soft natural light, plain light background, ")
            append("45-degree view showing the whole cake, single cake centered, no people, no extra text, high detail.")
        }
    }
}

object FreeCakeImage {
    private const val TAG = "FreeCakeImage"

    suspend fun generate(prompt: String, seed: Int = (System.currentTimeMillis() % 100000).toInt()): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://image.pollinations.ai/prompt/" + URLEncoder.encode(prompt, "UTF-8").replace("+", "%20") +
                    "?width=768&height=768&nologo=true&seed=$seed")
                val con = (url.openConnection() as HttpURLConnection).apply { connectTimeout = 15_000; readTimeout = 90_000 }
                try {
                    when (con.responseCode) {
                        200 -> BitmapFactory.decodeStream(con.inputStream)?.let { Result.success(it) }
                            ?: Result.failure(IllegalStateException("Ảnh trả về bị lỗi, bạn thử lại nhé."))
                        402, 429 -> Result.failure(IllegalStateException("Bản tạo ảnh miễn phí giới hạn 1 ảnh mỗi 45 giây. Bạn đợi một chút rồi thử lại."))
                        else -> Result.failure(IllegalStateException("Chưa tạo được ảnh (mã ${con.responseCode}), thử lại sau ít phút."))
                    }
                } finally { con.disconnect() }
            } catch (e: Exception) {
                Log.w(TAG, "free image", e)
                Result.failure(IllegalStateException("Kết nối mạng không ổn định, chưa tạo được ảnh."))
            }
        }
}
