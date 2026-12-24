package vn.nguyenbao.bakery.data.advisor

import vn.nguyenbao.bakery.domain.model.Shop
import android.graphics.Bitmap
import java.text.Normalizer
import kotlinx.coroutines.delay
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
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.AdvisorRepository
import vn.nguyenbao.bakery.util.TimeUtil

/**
 * Trợ lý gợi ý theo luật, chỉ dựa trên thực đơn đang bán.
 * Dùng trong chế độ demo và làm phương án dự phòng khi Gemini lỗi hoặc mất mạng.
 */
class MenuAdvisor : AdvisorRepository {
    override val sourceName = "Gợi ý theo thực đơn"

    override suspend fun reply(history: List<ChatMessage>, question: String, menu: List<Product>, customerName: String): ChatMessage {
        delay(500)
        return answer(question, menu)
    }

    fun answer(question: String, menu: List<Product>): ChatMessage {
        val t = normalize(question)
        fun msg(text: String, s: List<ProductSuggestion> = emptyList(), custom: Boolean = false) =
            ChatMessage(false, text, s, custom, sourceName)

        // Dị ứng: máy không chắc được, không gợi ý món nào, mời khách hỏi thẳng tiệm
        if (AdvisorGuards.mentionsAllergy(question)) return msg(
            "Bạn xem mục Thành phần chính trong trang của từng bánh, và gọi ${Shop.settings.phone} để tiệm xác nhận trước khi đặt giúp em nhé.")
        if ("giao" in t || "ship" in t) return msg(
            "Tiệm giao nội thành Thái Nguyên, phí ${Shop.settings.shippingFee.vnd()}, miễn phí cho đơn từ ${Shop.settings.freeShipFrom.vnd()}. Nhận tại tiệm thì không mất phí.")
        if (Regex("\\bcoc\\b").containsMatchIn(t)) return msg(
            "Bánh đặt riêng cần cọc 30% sau khi bạn chốt giá. Bánh có sẵn thì trả khi nhận cũng được.")
        if (Regex("\\bhuy\\b").containsMatchIn(t)) return msg(
            "Bạn tự hủy được trong mục Đơn hàng khi tiệm chưa xác nhận. Tiệm đã nhận làm thì bạn gọi ${Shop.settings.phone} giúp tiệm nhé.")
        if ("gio" in t.split(' ') || "mo cua" in t) return msg(
            "Tiệm mở cửa ${Shop.settings.openHours} mỗi ngày. Bánh đặt riêng cần đặt trước ít nhất ${ShopConfig.CUSTOM_LEAD_DAYS} ngày.")
        if ("dat" in t && ("rieng" in t || "yeu cau" in t || "thiet ke" in t)) return msg(
            "Bạn vào mục Đặt riêng và mô tả chiếc bánh mong muốn, tiệm sẽ báo giá trong 30 phút.", custom = true)

        val budget = AdvisorGuards.maxBudget(question)
        val people = Regex("""(\d+)\s*(nguoi|ng\b)""").find(t)?.groupValues?.get(1)?.toIntOrNull()
        val sizeIndex = when { people == null -> 0; people <= 8 -> 0; people <= 10 -> 1; else -> 2 }
        val keywords = listOf(
            "no hong" to "bow", "xoai" to "mango", "nho" to "mango", "bento" to "bento", "tuoi 20" to "twenty", "nguoi que" to "twenty",
            "cap doi" to "couple", "nguoi yeu" to "couple", "burger" to "burger", "pizza" to "pizza", "xuc xich" to "pizza",
            "ruoc" to "floss", "cha bong" to "floss", "hoa cuc" to "brioche", "hanh nhan" to "brioche",
            // Vị khách hay hỏi mà tủ bánh chưa có: không gợi ý bừa, mời đặt riêng
            "socola" to "-", "chocolate" to "-", "so co la" to "-", "tra xanh" to "-", "matcha" to "-", "tiramisu" to "-", "dau tay" to "-",
        )
        val words = keywords.filter { (k, _) -> k in t }
        val hits = words.map { it.second }.toSet()
        val catHits = buildSet {
            if ("banh man" in t || "an sang" in t) add("man"); if ("banh kem" in t || "sinh nhat" in t) add("kem")
        }

        if (budget == null && hits.isEmpty() && catHits.isEmpty() && people == null) return msg(
            "Em chưa rõ lắm. Bạn cho em biết dịp, số người, vị và tầm giá, hoặc bấm gợi ý bên dưới nhé.")

        var list = menu.filter { it.available }
        if (hits.isNotEmpty()) list = list.filter { p -> p.id in hits || normalize(p.name).let { n -> words.any { (k, _) -> k in n } } }
        else if (catHits.isNotEmpty()) list = list.filter { it.categoryId in catHits }
        if (people != null) list = list.filter { it.sized }
        if (budget != null) list = list.filter { priceFor(it, sizeIndex) <= budget }

        if (list.isEmpty()) return msg(
            "Hiện tủ bánh chưa có mẫu đúng ý bạn. Bạn có thể nới tầm giá, hoặc vào Đặt riêng để tiệm làm theo yêu cầu.", custom = true)

        val ranked = list.sortedWith(compareByDescending<Product> { it.sized }.thenByDescending { it.sold })
        val picks = ranked.take(2)
        val intro = buildString {
            if (people != null) append("Bánh ${ShopConfig.sizes[sizeIndex].label} đủ cho ${ShopConfig.sizes[sizeIndex].people}. ")
            append(if (ranked.size > picks.size) "Có ${ranked.size} mẫu phù hợp${if (budget != null) " trong tầm giá" else ""}. Đây là ${picks.size} mẫu được đặt nhiều nhất:"
                   else if (picks.size == 1) "Mẫu này hợp với bạn:" else "Hai mẫu này hợp với bạn:")
        }
        return msg(intro, picks.map { ProductSuggestion(it.id, if (it.sized) sizeIndex else 0) })
    }

    override suspend fun draftCustomCake(description: String): CustomDraft { delay(400); return draft(description) }

    /** Điền đơn đặt riêng theo luật đơn giản (dùng khi chưa có hoặc lỗi Gemini). */
    fun draft(description: String): CustomDraft {
        val t = normalize(description)
        val people = Regex("""(\d+)\s*(nguoi|ng\b|khach)""").find(t)?.groupValues?.get(1)?.toIntOrNull()
        val sizeFromCm = Regex("""(16|18|20|24)\s*cm""").find(t)?.groupValues?.get(1)
        val size = when {
            sizeFromCm != null -> ShopConfig.customSizes.indexOfFirst { it.first == "${sizeFromCm}cm" }
            people == null -> null
            people <= 8 -> 0; people <= 10 -> 1; people <= 14 -> 2; else -> 3
        }
        val tiers = Regex("""([123])\s*tang""").find(t)?.groupValues?.get(1)?.toInt()?.minus(1)
            ?: if (people != null && people > 25) 1 else null
        val base = when {
            "red velvet" in t -> 3; "tra xanh" in t || "matcha" in t -> 2
            "socola" in t || "chocolate" in t || "so co la" in t -> 1; "vani" in t || "vanilla" in t -> 0; else -> null
        }
        val filling = when { "pho mai" in t || "cheese" in t -> 1; "mut dau" in t || "nhan dau" in t -> 2; "kem tuoi" in t -> 0; else -> null }
        val color = when {
            "hong" in t -> 0; "trang" in t -> 1; "bac ha" in t || "mint" in t || "xanh la" in t -> 2
            "xanh troi" in t || "xanh duong" in t || "xanh bien" in t -> 3; "nau" in t -> 4; "vang" in t -> 5; else -> null
        }
        // Chữ trên bánh: lấy phần trong ngoặc kép, nếu không có thì đoán theo dịp
        val quoted = Regex("[\"“”']([^\"“”']{2,30})[\"“”']").find(description)?.groupValues?.get(1)?.trim()
        val text = quoted ?: when {
            "tho" in t && ("ba" in t || "ong" in t) -> "Mừng thọ " + if ("ong" in t.split(' ')) "Ông" else "Bà"
            "sinh nhat" in t && "me" in t.split(' ') -> "Mừng sinh nhật Mẹ"
            "sinh nhat" in t && "bo" in t.split(' ') -> "Mừng sinh nhật Bố"
            "sinh nhat" in t -> "Happy Birthday"
            "ky niem" in t || "cuoi" in t -> "Happy Anniversary"
            else -> null
        }
        val budgetValue = parseBudget(t)
        val budget = budgetValue?.let { v -> when { v < 400_000 -> 0; v <= 600_000 -> 1; v <= 1_000_000 -> 2; else -> 3 } }
        val filled = listOf(size, tiers, base, filling, color, text, budget).count { it != null }
        return CustomDraft(
            sizeIndex = size, tierIndex = tiers, baseIndex = base, fillingIndex = filling, colorIndex = color,
            cakeText = text, budgetIndex = budget, note = description.trim().take(300),
            explanation = if (filled == 0) "Em chưa hiểu rõ kiểu bánh bạn tả. Bạn chọn giúp em các mục bên dưới nhé."
                          else "Em đã điền $filled mục theo mô tả. Bạn xem lại và sửa nếu cần.",
            source = sourceName,
        )
    }

    override suspend fun customOrderAgent(history: List<ChatMessage>, userText: String, form: CustomForm, lastAsked: String?): CustomAgentReply {
        delay(450); return agentStep(userText, form, lastAsked)
    }

    /**
     * Agent đặt bánh theo luật: hiểu câu khách (dựa vào [draft]), trả lời cho mục vừa hỏi,
     * rồi hỏi tiếp mục bắt buộc còn thiếu kèm gợi ý trả lời nhanh.
     */
    fun agentStep(userText: String, form: CustomForm, lastAsked: String?): CustomAgentReply {
        val t = normalize(userText)
        val d = draft(userText)
        val dates = TimeUtil.customDates()
        val dateLabels = dates.map { TimeUtil.dayLabel(it) }
        var parsed = CustomForm(
            size = d.sizeIndex, tiers = d.tierIndex, base = d.baseIndex, filling = d.fillingIndex, color = d.colorIndex,
            budget = d.budgetIndex,
            date = dateLabels.indexOfFirst { normalize(it) in t || TimeUtil.shortDate(dates[dateLabels.indexOf(it)]) in t }.takeIf { it >= 0 },
            time = ShopConfig.customTimes.indexOfFirst { tm -> tm in t || (tm.substringBefore(':').trimStart('0') + "h") in t.replace(" ", "") }.takeIf { it >= 0 },
            delivery = when { "giao" in t || "ship" in t -> DeliveryMethod.SHIP; "tai tiem" in t || "den lay" in t || "toi lay" in t || "qua lay" in t -> DeliveryMethod.PICKUP; else -> null },
        )
        // Câu trả lời tự do cho mục vừa hỏi
        when (lastAsked) {
            "cakeText" -> parsed = parsed.copy(cakeText = if (t.trim() in setOf("khong", "ko", "khong can")) "" else userText.trim().take(ShopConfig.CAKE_TEXT_MAX))
            "address" -> parsed = parsed.copy(address = userText.trim().take(120))
            else -> if (d.cakeText != null && Regex("[\"“”]").containsMatchIn(userText)) parsed = parsed.copy(cakeText = d.cakeText)
        }
        if (lastAsked == null && d.cakeText != null) parsed = parsed.copy(cakeText = d.cakeText)
        val merged = form.merge(parsed).let { f -> if (f.tiers == null && f.size != null) f.copy(tiers = 0) else f }
            .let { f -> if (f.filling == null && f.base != null) f.copy(filling = 0) else f }
        val next = merged.missing().firstOrNull()
        val (question, quick) = questionFor(next, dateLabels)
        val ack = if (merged != form) "Em đã ghi lại. " else ""
        return CustomAgentReply(
            text = if (next == null) "Phiếu đã đủ thông tin. Bạn xem lại phía trên, nếu ổn thì bấm \"Gửi yêu cầu báo giá\", tiệm sẽ báo giá trong 30 phút."
                   else ack + question,
            form = merged, quickReplies = quick, source = sourceName,
        )
    }

    /** Câu hỏi và gợi ý trả lời nhanh cho từng mục còn thiếu. */
    fun questionFor(field: String?, dateLabels: List<String>): Pair<String, List<String>> = when (field) {
        "size" -> "Bánh cho khoảng bao nhiêu người?" to listOf("6–8 người", "10 người", "14 người", "Trên 20 người")
        "base" -> "Bạn chọn cốt bánh vị gì?" to ShopConfig.customBases
        "color" -> "Bạn muốn bánh tông màu gì?" to ShopConfig.customColors.map { it.first }.take(4)
        "cakeText" -> "Viết chữ gì lên bánh? (gõ \"Không\" nếu không cần)" to listOf("Happy Birthday", "Mừng sinh nhật Mẹ", "Không")
        "date" -> "Bạn nhận bánh ngày nào? Bánh đặt riêng cần đặt trước ít nhất ${ShopConfig.CUSTOM_LEAD_DAYS} ngày." to dateLabels
        "time" -> "Nhận lúc mấy giờ?" to ShopConfig.customTimes
        "delivery" -> "Bạn nhận tại tiệm hay giao tận nơi? (giao nội thành ${Shop.settings.shippingFee.vnd()})" to listOf("Nhận tại tiệm", "Giao tận nơi")
        "address" -> "Cho em xin địa chỉ giao bánh." to emptyList()
        else -> "" to emptyList()
    }

    override suspend fun generateCakeImage(form: CustomForm): Result<Bitmap> =
        FreeCakeImage.generate(CakeImagePrompt.of(form))
            .onSuccess { lastImageSource = "free" }

    override var lastImageSource: String = ""
        private set

    private fun priceFor(p: Product, sizeIndex: Int) = p.price + if (p.sized) ShopConfig.sizes[sizeIndex].extra else 0

    companion object {
        /** Bỏ dấu tiếng Việt, chữ thường: "Dưới 300K" -> "duoi 300k" */
        fun normalize(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "").replace('đ', 'd')

        /** "dưới 300k", "tầm 400k", "400 nghìn", "1tr", "500000" -> số tiền tối đa */
        fun parseBudget(t: String): Long? {
            // "300.000đ", "1.200.000": dấu chấm ngăn hàng nghìn, khác với "1.5tr"
            Regex("""\d{1,3}(?:[.,]\d{3})+""").find(t)?.let { g ->
                return flexible(t, g.value.filter(Char::isDigit).toLong())
            }
            // Đơn vị phải đứng riêng: "10 khach" không phải 10k, "3 trung" không phải 3 triệu
            val m = Regex("""(\d+(?:[.,]\d+)?)\s*(k|nghin|ngan|trieu|tr|d)?(?![a-z])""")
                .findAll(t).firstOrNull { it.groupValues[2].isNotEmpty() || (it.groupValues[1].toDoubleOrNull() ?: 0.0) >= 1000 }
                ?: return null
            val n = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
            val v = when (m.groupValues[2]) {
                "k", "nghin", "ngan" -> n * 1_000
                "tr", "trieu" -> n * 1_000_000
                else -> n
            }.toLong()
            return flexible(t, v)
        }

        /** "tầm 400k" coi như tối đa 400k + 10% cho linh hoạt */
        private fun flexible(t: String, v: Long) = if ("tam" in t || "khoang" in t) v + v / 10 else v
    }
}
