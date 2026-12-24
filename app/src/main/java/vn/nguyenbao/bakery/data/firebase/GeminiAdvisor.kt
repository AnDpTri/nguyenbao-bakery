package vn.nguyenbao.bakery.data.firebase

import vn.nguyenbao.bakery.domain.model.Shop
import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import vn.nguyenbao.bakery.data.advisor.AdvisorGuards
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.data.ai.CakeImagePrompt
import vn.nguyenbao.bakery.data.ai.FreeCakeImage
import vn.nguyenbao.bakery.domain.model.ChatMessage
import vn.nguyenbao.bakery.domain.model.CustomAgentReply
import vn.nguyenbao.bakery.domain.model.CustomDraft
import vn.nguyenbao.bakery.domain.model.CustomForm
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ProductSuggestion
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.domain.repository.AdvisorRepository
import vn.nguyenbao.bakery.util.TimeUtil

/**
 * Trợ lý tư vấn dùng Gemini qua Firebase AI Logic.
 * Khóa API nằm ở phía Firebase, không nằm trong APK.
 *
 * Gemini chỉ được chọn mã sản phẩm trong thực đơn gửi kèm. Tên và giá hiển thị do app
 * tra lại từ dữ liệu thật, nên mô hình không thể "bịa" giá. Lỗi mạng hoặc trả lời sai
 * định dạng thì chuyển sang [MenuAdvisor].
 */
class GeminiAdvisor(private val fallback: MenuAdvisor = MenuAdvisor()) : AdvisorRepository {
    override val sourceName = "Gemini"

    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL,
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
            },
            systemInstruction = content { text(SYSTEM_PROMPT) },
        )
    }

    override suspend fun reply(history: List<ChatMessage>, question: String, menu: List<Product>, customerName: String): ChatMessage {
        val available = menu.filter { it.available }
        return try {
            val prompt = buildPrompt(history, question, available, customerName)
            val raw = withTimeout(20_000) { model.generateContent(prompt).text }.orEmpty().nfc()
            parse(raw, available)?.let { m ->
                val said = (history.filter { it.fromUser }.map { it.text } + question)
                m.copy(text = AdvisorGuards.withAllergyNote(m.text, question, Shop.settings.phone),
                    suggestions = AdvisorGuards.filter(m.suggestions, available, question, said))
            } ?: run {
                Log.w(TAG, "Gemini trả về sai định dạng: ${raw.take(300)}")
                fallback.answer(question, available)
            }
        } catch (e: Exception) {
            // Ghi lại lỗi để dễ tìm nguyên nhân (mạng, App Check, hạn mức...), khách vẫn nhận gợi ý dự phòng
            Log.w(TAG, "Gemini lỗi, dùng gợi ý theo thực đơn", e)
            fallback.answer(question, available)
        }
    }

    /** Model riêng cho việc điền đơn đặt riêng: luôn trả JSON theo các chỉ số lựa chọn. */
    private val draftModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL,
            generationConfig = generationConfig { temperature = 0.2f; responseMimeType = "application/json" },
            systemInstruction = content { text(DRAFT_PROMPT) },
        )
    }

    override suspend fun draftCustomCake(description: String): CustomDraft {
        fun list(items: List<String>) = items.mapIndexed { i, s -> "$i=$s" }.joinToString(", ")
        val prompt = """
            Cỡ (size): ${list(ShopConfig.customSizes.map { it.first })} (16cm 6–8 người, 18cm 8–10, 20cm 12–14, 24cm 20+)
            Số tầng (tiers): ${list(ShopConfig.customTiers.map { it.first })}
            Cốt (base): ${list(ShopConfig.customBases)}
            Nhân (filling): ${list(ShopConfig.customFillings)}
            Màu (color): ${list(ShopConfig.customColors.map { it.first })}
            Ngân sách (budget): ${list(ShopConfig.customBudgets)}
            Mô tả của khách: $description
        """.trimIndent()
        return try {
            val raw = withTimeout(20_000) { draftModel.generateContent(prompt).text }.orEmpty().nfc()
            val j = JSONObject(raw.trim().removePrefix("```json").removeSuffix("```").trim())
            fun idx(key: String, size: Int) = if (j.isNull(key) || !j.has(key)) null else j.optInt(key, -1).takeIf { it in 0 until size }
            fun str(key: String, max: Int) = if (j.isNull(key)) null else j.optString(key).trim().take(max).ifBlank { null }
            CustomDraft(
                sizeIndex = idx("size", ShopConfig.customSizes.size), tierIndex = idx("tiers", ShopConfig.customTiers.size),
                baseIndex = idx("base", ShopConfig.customBases.size), fillingIndex = idx("filling", ShopConfig.customFillings.size),
                colorIndex = idx("color", ShopConfig.customColors.size), budgetIndex = idx("budget", ShopConfig.customBudgets.size),
                cakeText = str("cakeText", ShopConfig.CAKE_TEXT_MAX), note = str("note", 300),
                explanation = str("explanation", 200) ?: "Em điền sẵn theo mô tả rồi, bạn xem lại nhé.", source = sourceName,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Gemini lỗi khi điền đơn đặt riêng, dùng luật dự phòng", e)
            fallback.draft(description)
        }
    }

    private val agentModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL,
            generationConfig = generationConfig { temperature = 0.5f; responseMimeType = "application/json" },
            systemInstruction = content { text(AGENT_PROMPT) },
        )
    }

    override suspend fun customOrderAgent(history: List<ChatMessage>, userText: String, form: CustomForm, lastAsked: String?): CustomAgentReply {
        fun list(items: List<String>) = items.mapIndexed { i, s -> "$i=$s" }.joinToString(", ")
        val dates = TimeUtil.customDates().map { TimeUtil.dayLabel(it) }
        val formJson = JSONObject().apply {
            put("size", form.size ?: JSONObject.NULL); put("tiers", form.tiers ?: JSONObject.NULL); put("base", form.base ?: JSONObject.NULL)
            put("filling", form.filling ?: JSONObject.NULL); put("color", form.color ?: JSONObject.NULL); put("cakeText", form.cakeText ?: JSONObject.NULL)
            put("date", form.date ?: JSONObject.NULL); put("time", form.time ?: JSONObject.NULL); put("delivery", form.delivery?.name ?: JSONObject.NULL)
            put("address", form.address ?: JSONObject.NULL); put("budget", form.budget ?: JSONObject.NULL); put("note", form.note ?: JSONObject.NULL)
        }
        val prompt = """
            Lựa chọn (chỉ số=giá trị):
            size: ${list(ShopConfig.customSizes.map { it.first })} (16cm 6–8 người, 18cm 8–10, 20cm 12–14, 24cm 20+)
            tiers: ${list(ShopConfig.customTiers.map { it.first })}
            base: ${list(ShopConfig.customBases)}
            filling: ${list(ShopConfig.customFillings)}
            color: ${list(ShopConfig.customColors.map { it.first })}
            date: ${list(dates)} (bánh đặt riêng phải đặt trước ít nhất ${ShopConfig.CUSTOM_LEAD_DAYS} ngày, chỉ có các ngày này)
            time: ${list(ShopConfig.customTimes)}
            delivery: PICKUP=nhận tại tiệm ${Shop.settings.address}, SHIP=giao nội thành phí ${Shop.settings.shippingFee}đ
            budget: ${list(ShopConfig.customBudgets)}
            Phiếu hiện tại (JSON): $formJson
            Mục bắt buộc còn thiếu: ${form.missing().joinToString(", ").ifBlank { "không" }}
            Hội thoại gần đây:
            ${history.takeLast(10).joinToString("\n") { (if (it.fromUser) "Khách: " else "Trợ lý: ") + it.text }}
            Khách vừa nói: $userText
        """.trimIndent()
        return try {
            val raw = withTimeout(20_000) { agentModel.generateContent(prompt).text }.orEmpty().nfc()
            val j = JSONObject(raw.trim().removePrefix("```json").removeSuffix("```").trim())
            val f = j.optJSONObject("form") ?: JSONObject()
            fun idx(key: String, size: Int) = if (!f.has(key) || f.isNull(key)) null else f.optInt(key, -1).takeIf { it in 0 until size }
            fun str(key: String, max: Int) = if (!f.has(key) || f.isNull(key)) null else f.optString(key).trim().take(max)
            val update = CustomForm(
                size = idx("size", ShopConfig.customSizes.size), tiers = idx("tiers", ShopConfig.customTiers.size),
                base = idx("base", ShopConfig.customBases.size), filling = idx("filling", ShopConfig.customFillings.size),
                color = idx("color", ShopConfig.customColors.size), cakeText = str("cakeText", ShopConfig.CAKE_TEXT_MAX),
                date = idx("date", dates.size), time = idx("time", ShopConfig.customTimes.size),
                delivery = runCatching { DeliveryMethod.valueOf(f.optString("delivery")) }.getOrNull(),
                address = str("address", 120)?.ifBlank { null }, budget = idx("budget", ShopConfig.customBudgets.size),
                note = str("note", 300)?.ifBlank { null },
            )
            val merged = form.merge(update)
            val quick = j.optJSONArray("quickReplies")?.let { arr -> (0 until arr.length()).map { arr.optString(it).take(30) }.filter { it.isNotBlank() } }.orEmpty().take(4)
            val text = j.optString("reply").trim().take(500).ifBlank { fallback.agentStep(userText, form, lastAsked).text }
            CustomAgentReply(text, merged, if (merged.ready) emptyList() else quick, sourceName)
        } catch (e: Exception) {
            Log.w(TAG, "Gemini lỗi ở agent đặt bánh, dùng luật dự phòng", e)
            fallback.agentStep(userText, form, lastAsked)
        }
    }

    /** Model sinh ảnh (trả về cả chữ và ảnh). */
    private val imageModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig { responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE) },
        )
    }

    /** Gemini tạo ảnh (đẹp nhất, cần gói Blaze); chưa bật thì tự dùng bản tạo ảnh miễn phí. */
    override suspend fun generateCakeImage(form: CustomForm): Result<Bitmap> {
        val prompt = CakeImagePrompt.of(form)
        return try {
            val res = withTimeout(60_000) { imageModel.generateContent(prompt) }
            val img = res.candidates.firstOrNull()?.content?.parts?.filterIsInstance<ImagePart>()?.firstOrNull()?.image
            if (img != null) { lastImageSource = "Gemini"; Result.success(img) }
            else throw IllegalStateException("no image")
        } catch (e: Exception) {
            Log.w(TAG, "Gemini tạo ảnh chưa dùng được, chuyển sang bản miễn phí", e)
            FreeCakeImage.generate(prompt).onSuccess { lastImageSource = "free" }
        }
    }

    override var lastImageSource: String = ""
        private set

    private fun buildPrompt(history: List<ChatMessage>, question: String, menu: List<Product>, customerName: String): String {
        val menuJson = JSONArray().apply {
            menu.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("ten", p.name); put("loai", p.categoryId); if (p.sized) put("giaTheoCo", JSONArray(ShopConfig.sizes.map { p.price + it.extra })) else put("gia", p.price)
                    put("chonCo", p.sized); if (!p.sized) put("donVi", p.unit)
                    put("moTa", p.description); put("daBan", p.sold)
                    if (p.ingredients.isNotBlank()) put("thanhPhan", p.ingredients)
                })
            }
        }
        val sizes = ShopConfig.sizes.mapIndexed { i, s -> "$i: ${s.label} (${s.people}, +${s.extra}đ)" }.joinToString("; ")
        val recent = history.takeLast(6).joinToString("\n") { (if (it.fromUser) "Khách: " else "Trợ lý: ") + it.text }
        return """
            Tên khách: $customerName
            Cỡ bánh kem (chỉ số size): $sizes
            Phí giao ${Shop.settings.shippingFee}đ, miễn phí từ ${Shop.settings.freeShipFrom}đ. Mở cửa ${Shop.settings.openHours}. Địa chỉ ${Shop.settings.address}, điện thoại ${Shop.settings.phone}.
            Đặt cọc 30% với bánh đặt riêng sau khi chốt giá. Khách tự hủy được khi tiệm chưa xác nhận đơn; tiệm đã xác nhận thì gọi tiệm. Đặt riêng cần trước ${ShopConfig.CUSTOM_LEAD_DAYS} ngày.
            Thực đơn đang bán (JSON): $menuJson
            ${AdvisorGuards.maxBudget(question)?.let { "Ngân sách khách nêu tối đa ${it}đ: chỉ chọn món và cỡ có giá không quá mức này; không có món nào thì nói thật và để products rỗng." }.orEmpty()}
            Hội thoại gần đây:
            $recent
            Câu hỏi mới của khách: $question
        """.trimIndent()
    }

    private fun parse(raw: String, menu: List<Product>): ChatMessage? = runCatching {
        val json = JSONObject(raw.trim().removePrefix("```json").removeSuffix("```").trim())
        val text = json.optString("text").trim().take(600)
        if (text.isEmpty()) return null
        val ids = menu.associateBy { it.id }
        val picks = json.optJSONArray("products")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val p = ids[o.optString("id")] ?: return@mapNotNull null
                ProductSuggestion(p.id, if (p.sized) o.optInt("size", 0).coerceIn(0, ShopConfig.sizes.lastIndex) else 0)
            }
        }.orEmpty().distinctBy { it.productId }.take(3)
        ChatMessage(false, text, picks, json.optBoolean("customOrder", false), sourceName)
    }.getOrNull()

    /** Gemini đôi khi trả chữ có dấu tách rời; gộp lại để hiển thị và so khớp từ khoá đúng. */
    private fun String.nfc(): String = Normalizer.normalize(this, Normalizer.Form.NFC)

    companion object {
        const val MODEL = "gemini-3.5-flash-lite"
        /** Model sinh ảnh của Gemini, đổi tại đây nếu Google ngừng hỗ trợ tên cũ */
        const val IMAGE_MODEL = "gemini-2.5-flash-image"
        private const val TAG = "GeminiAdvisor"
        private val AGENT_PROMPT = """
            Bạn là nhân viên nhận đặt bánh theo yêu cầu của tiệm Nguyên Bảo Bakery (Thái Nguyên). Nói tiếng Việt.
            Giọng văn: như nhân viên tiệm nhắn Zalo cho khách, tự nhiên, ngắn (1–2 câu). Xưng "em", gọi khách là "bạn" (không gọi "mình").
            Không mở đầu bằng "Dạ em đã ghi nhận", không lặp cùng một kiểu mở đầu hai lượt liền. Không dùng tính từ sến (ngọt ngào, xinh xắn, tinh tế, người thương...), không dùng biểu tượng cảm xúc.
                        Nhiệm vụ: trò chuyện để điền đủ phiếu đặt bánh. Mỗi lượt cập nhật các mục khách vừa nói (kể cả suy ra hợp lý, ví dụ 20 người thì size 24cm), rồi hỏi MỘT mục bắt buộc còn thiếu tiếp theo.
            Có thể gợi ý nhẹ (ví dụ mừng thọ hợp tông vàng hoặc đỏ, sinh nhật bé hợp màu pastel) nhưng không tự chốt thay khách những mục khách chưa đồng ý, trừ khi suy ra rõ ràng.
            Không báo giá cụ thể, nói tiệm sẽ báo giá sau khi nhận phiếu. Không nhận đơn ngoài các ngày/giờ có trong danh sách.
            Khi phiếu đã đủ, tóm tắt ngắn và mời khách bấm nút "Gửi yêu cầu báo giá" bên dưới. Bạn không tự gửi đơn.
            Câu hỏi ngoài việc đặt bánh thì trả lời ngắn rồi quay lại phiếu.
            Chỉ trả về JSON: {"reply":"...","form":{"size":null,"tiers":null,"base":null,"filling":null,"color":null,"cakeText":null,"date":null,"time":null,"delivery":null,"address":null,"budget":null,"note":null},"quickReplies":["..."]}
            Trong form chỉ ghi các mục cần đặt giá trị mới (chỉ số hoặc chuỗi), mục không đổi để null. quickReplies: tối đa 4 câu trả lời ngắn khách có thể bấm cho câu hỏi tiếp theo.
        """.trimIndent()
        private val DRAFT_PROMPT = """
            Bạn giúp tiệm Nguyên Bảo Bakery điền phiếu đặt bánh theo yêu cầu từ mô tả bằng lời của khách.
            Chọn chỉ số phù hợp nhất cho từng mục trong danh sách được cho. Mục nào khách không nhắc và không suy ra được thì để null.
            Chọn cỡ theo số người. Khách đông (trên 25 người) thì có thể chọn 2 tầng.
            cakeText: chữ ngắn tiếng Việt viết trên bánh (tối đa 30 ký tự), có dấu, suy theo dịp nếu khách không ghi rõ.
            note: ghi chú ngắn cho thợ làm bánh (ví dụ ít ngọt, kiểu trang trí), tiếng Việt.
            explanation: một câu ngắn xưng "em", gọi khách là "bạn", nói em đã chọn gì, không sến.
            Chỉ trả về một JSON: {"size":0,"tiers":0,"base":0,"filling":0,"color":0,"budget":0,"cakeText":"...","note":"...","explanation":"..."}
        """.trimIndent()
        private val SYSTEM_PROMPT = """
            Bạn là trợ lý tư vấn của tiệm Nguyên Bảo Bakery ở Thái Nguyên. Trả lời tiếng Việt, tối đa 3 câu ngắn.
            Giọng văn: như nhân viên tiệm nhắn Zalo cho khách, tự nhiên, ngắn (1–2 câu). Xưng "em", gọi khách là "bạn" (không gọi "mình").
            Không mở đầu bằng "Dạ em đã ghi nhận", không lặp cùng một kiểu mở đầu hai lượt liền. Không dùng tính từ sến (ngọt ngào, xinh xắn, tinh tế, người thương...), không dùng biểu tượng cảm xúc.
                        Chỉ tư vấn về bánh, giá, giao hàng, giờ mở cửa và đặt bánh theo yêu cầu của tiệm. Câu hỏi ngoài phạm vi thì từ chối nhẹ nhàng.
            Chỉ gợi ý sản phẩm có trong thực đơn được cung cấp, theo đúng id. Không tự đặt ra giá hay sản phẩm mới.
            Chọn cỡ bánh theo số người. Lọc theo ngân sách nếu khách nói. Không nêu giá bánh trong text, app sẽ hiển thị giá trên thẻ.
            Khách hỏi cỡ bánh thì nêu rõ cỡ. Mọi con số khác (phí giao, giờ, cỡ bánh, số ngày, phần trăm) viết bằng chữ số, ví dụ 20.000đ, 18cm, 2 ngày, 30%, 6:00.
            Khách hỏi thành phần hoặc dị ứng: chỉ dựa vào trường thanhPhan; món thiếu trường này thì nói chưa rõ. Món có chất khách dị ứng thì nói thẳng là không ăn được và không đưa vào products. Khi đó nhắc khách gọi tiệm xác nhận trước khi đặt. Khách không nói tới dị ứng thì không nhắc chuyện dị ứng.
            Nếu không có mẫu phù hợp hoặc khách muốn mẫu riêng, đặt customOrder = true.
            Tiệm CÓ nhận bánh nhiều tầng, bánh tạo hình, màu và chữ theo ý khách qua mục đặt bánh riêng. Đừng nói tiệm không làm được; mời khách đặt riêng.
            Luôn trả về đúng một JSON: {"text": "...", "products": [{"id": "...", "size": 0}], "customOrder": false}
            products có tối đa 3 phần tử, có thể rỗng.
        """.trimIndent()
    }
}
