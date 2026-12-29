package vn.nguyenbao.bakery.data.advisor

import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ProductSuggestion

/**
 * Chốt chặn bằng mã cho gợi ý của AI. Mô hình ngôn ngữ có thể quên lời dặn, nên hai điều này không giao cho nó:
 * không đưa thẻ món chứa chất khách nói dị ứng, và không đưa món vượt ngân sách khách nêu.
 */
object AdvisorGuards {
    private val allergyWords = listOf("dị ứng", "di ung", "không ăn được", "khong an duoc", "ăn kiêng", "kiêng")

    /** Từ khách dùng → các từ cần tìm trong thành phần */
    private val allergens = listOf(
        listOf("hạnh nhân", "hanh nhan", "các loại hạt") to listOf("hạnh nhân"),
        listOf("trứng", "trung ga") to listOf("trứng"),
        listOf("sữa", "lactose") to listOf("sữa", "bơ", "kem", "phô mai"),
        listOf("phô mai", "pho mai") to listOf("phô mai"),
        listOf("vừng", "mè") to listOf("vừng"),
        listOf("hải sản", "hai san", "tôm", "mực") to listOf("tôm", "mực"),
        listOf("gluten", "bột mì", "bot mi") to listOf("bột mì"),
        listOf("ca cao", "socola", "chocolate") to listOf("ca cao", "socola"),
    )
    private val anyNut = listOf("đậu phộng", "dau phong", "lạc")

    private val humanWords = listOf("dị ứng", "di ung", "khiếu nại", "khieu nai", "hoàn tiền", "hoan tien", "hỏng", "sai chữ", "giao trễ", "giao muộn", "chuyển khoản", "chuyen khoan",
        "đặt cọc", "dat coc", "chốt đơn", "chot don", "gặp người", "gap nguoi", "người thật", "nguoi that", "nhân viên", "nhan vien", "chủ tiệm", "gọi cho tôi")
    /** Việc liên quan sức khoẻ, tiền, khiếu nại hay chốt đơn: máy mời khách gặp người của tiệm */
    fun needsHuman(text: String) = text.lowercase().let { t -> humanWords.any { it in t } }

    private val callShop = Regex("(gặp|nhắn|nói chuyện|trao đổi|liên hệ|kết nối|gọi)( (với|cho|được|trực tiếp|thẳng|tới|đến|anh|chị|bạn))* (người thật|người của tiệm|người tiệm|người bán|nhân viên|chủ tiệm|chủ quán|chủ shop|tiệm|shop)(?![\\p{L}])" +
        "|gặp người(?! nhận)|người thật|(gap|nhan|lien he|noi chuyen|goi)( (voi|cho|duoc|truc tiep))* (nguoi that|nguoi cua tiem|nhan vien|chu tiem|tiem|shop)\\b")
    /** Khách nói thẳng là muốn gặp người của tiệm: chuyển luôn, máy không trả lời nữa */
    fun asksForShop(text: String) = callShop.containsMatchIn(text.lowercase())

    private val money = Regex("\\d[\\d.,]*\\s*(đ|đồng|k|nghìn|ngàn|triệu|tr)(?![\\p{L}])", RegexOption.IGNORE_CASE)
    /** Nháp cho tiệm không được nói giá: giá do người của tiệm quyết */
    fun mentionsMoney(text: String) = money.containsMatchIn(text)

    fun mentionsAllergy(text: String) = text.lowercase().let { t -> allergyWords.any { it in t } }

    /** Món an toàn để hiện thẻ. Món chưa khai thành phần thì coi là chưa rõ, không hiện. */
    fun safeFor(p: Product, customerTexts: List<String>): Boolean {
        val texts = customerTexts.filter { mentionsAllergy(it) }.map { it.lowercase() }
        if (texts.isEmpty()) return true
        if (p.ingredients.isBlank()) return false
        val inside = p.ingredients.lowercase()
        // Từ đơn (mè, lạc, sữa) phải đứng riêng, tránh khớp nhầm giữa một từ khác
        fun said(w: String) = texts.any { Regex("(?<![\\p{L}])" + Regex.escape(w) + "(?![\\p{L}])").containsMatchIn(it) }
        if (anyNut.any { said(it) } && "hạnh nhân" in inside) return false
        return allergens.none { (words, found) -> words.any { said(it) } && found.any { it in inside } }
    }

    /** Ngân sách tối đa khách nêu; "trên 300k", "từ 300k" là mức tối thiểu nên không tính. */
    fun maxBudget(question: String): Long? {
        val t = MenuAdvisor.normalize(question)
        if (Regex("\\b(tren|hon|tu|toi thieu|it nhat)\\s+\\d").containsMatchIn(t)) return null
        return MenuAdvisor.parseBudget(t)
    }

    /** Khách nhắc dị ứng mà AI quên dặn gọi tiệm thì tự thêm câu dặn. */
    fun withAllergyNote(text: String, question: String, phone: String): String =
        if (!mentionsAllergy(question) || Regex("gọi|liên hệ|xác nhận").containsMatchIn(text.lowercase())) text
        else "${text.trimEnd()} Bạn gọi $phone để tiệm xác nhận thành phần trước khi đặt nhé."

    fun filter(picks: List<ProductSuggestion>, menu: List<Product>, question: String, customerTexts: List<String>): List<ProductSuggestion> {
        val byId = menu.associateBy { it.id }
        val max = maxBudget(question)
        return picks.filter { s ->
            val p = byId[s.productId] ?: return@filter false
            safeFor(p, customerTexts) && (max == null || Pricing.unitPrice(p, s.sizeIndex, emptyList()) <= max)
        }
    }
}
