package vn.nguyenbao.bakery.domain.model

import java.time.LocalDate
import java.time.LocalTime
import vn.nguyenbao.bakery.util.TimeUtil

/* TỰ ĐIỀN PHIẾU CHỐT TỪ CUỘC TRAO ĐỔI. AI chỉ đọc và chép lại; luật ở đây quyết định điều gì được vào phiếu.
   Bản song song cho web: web-shared/slip.ts, đối chiếu bằng WebParityExport. */

data class TalkLine(val shop: Boolean, val text: String)

/** Điều AI đọc được, chưa kiểm. Mục nào cuộc trao đổi không nói tới thì để trống. */
data class SlipFacts(
    val cake: String = "", val cakeText: String = "", val noText: Boolean = false, val avoid: String = "", val delivery: String = "", val address: String = "",
    /** "2026-12-31" và "17:00" */
    val date: String = "", val time: String = "", val items: List<QuoteItem> = emptyList(), val note: String = "",
)

/** Phiếu điền sẵn: [order] để mở ngay hộp phiếu chốt, [missing] là mục tiệm phải hỏi hoặc tự ghi, [read] = false khi AI không đọc được. */
data class SlipReady(val order: Order, val missing: List<String>, val read: Boolean)

object SlipReader {
    const val MAX_LINES = 40
    const val MAX_CHARS = 6_000

    /** Phần trao đổi cho bánh lần này: sau phiếu gần nhất đã lập từ cuộc nhắn, đã hỏi trợ lý thì kèm lời của khách */
    fun talkOf(c: Contact): List<TalkLine> {
        val from = c.messages.indexOfLast { it.order.isNotBlank() } + 1
        val before = if (from > 0) emptyList() else c.aiPart.lines().filter { it.startsWith("Khách: ") }.map { TalkLine(false, it.removePrefix("Khách: ")) }
        return trim(before + c.messages.drop(from).filter { !it.invite }.map { TalkLine(it.side == Side.SHOP, it.text) })
    }

    fun talkOf(o: Order): List<TalkLine> {
        val b = o.brief
        val told = listOfNotNull(dealOf(o).cake.takeIf { it.isNotBlank() }, b?.occasion?.takeIf { it.isNotBlank() }?.let { "Dịp: $it" }, b?.people?.takeIf { it.isNotBlank() }?.let { "Số người: $it" },
            b?.allergy?.takeIf { it.isNotBlank() }?.let { "Dị ứng: $it" }, b?.story?.takeIf { it.isNotBlank() }, o.note.takeIf { it.isNotBlank() }).map { TalkLine(false, it) }
        return trim(told + o.log.filter { it.text.isNotBlank() && (it.type == LogType.MESSAGE || it.type == LogType.TALK_NOTE || it.type == LogType.QUOTE_CHANGE) }.map { TalkLine(it.side == Side.SHOP, it.text) })
    }

    private fun trim(all: List<TalkLine>): List<TalkLine> {
        var room = MAX_CHARS
        return all.takeLast(MAX_LINES).reversed().takeWhile { room -= it.text.length; room >= 0 }.reversed()
    }

    private val grouped = Regex("""(?<!\d)\d{1,3}(?:[.,]\d{3})+(?!\d)""")
    private val million = Regex("""(?<![\d.,])(\d+)(?:[.,](\d+))?\s*(?:triệu|trieu|tr|củ)\s*(rưỡi|ruoi|\d{1,3})?(?![\d\p{L}])""")
    private val thousand = Regex("""(?<![\d.,])(\d+)(?:[.,](\d))?\s*(?:k|nghìn|nghin|ngàn|ngan)(?!\p{L})""")
    private val plain = Regex("""(?<![\d.,])\d{5,9}(?![\d.,]*\d)""")

    /** Mọi số tiền có trong một câu: "450k", "1tr2", "1 triệu rưỡi", "450.000đ" */
    fun moneyIn(text: String): Set<Long> {
        val t = text.lowercase()
        val out = mutableSetOf<Long>()
        grouped.findAll(t).forEach { out += it.value.filter(Char::isDigit).toLongOrNull() ?: 0 }
        million.findAll(t).forEach { m ->
            val (whole, part, tail) = m.destructured
            fun tenths(s: String) = s.padEnd(6, '0').take(6).toLong()
            out += whole.toLong() * 1_000_000 + (if (part.isNotEmpty()) tenths(part) else 0) + when { tail.isEmpty() -> 0; tail[0].isDigit() -> tenths(tail); else -> 500_000 }
        }
        thousand.findAll(t).forEach { m -> out += m.groupValues[1].toLong() * 1_000 + (m.groupValues[2].toLongOrNull() ?: 0) * 100 }
        plain.findAll(t).forEach { out += it.value.toLong() }
        return out
    }

    private val allergy = Regex("dị ứng|di ung|kiêng|kieng|không ăn được|khong an duoc|ăn chay|tiểu đường")
    private val plainTop = Regex("(không|ko|khong|k|khỏi|khoi|đừng|dung) (cần |can )?(viết|viet|ghi|chữ|chu)")
    private val size = Regex("""\d{2} ?cm""")
    private val shipping = Regex("phí giao|phi giao|tiền ship|phí ship|giao hàng|^ship")

    /**
     * Ghép điều AI đọc được vào đơn nháp.
     * - Số tiền chỉ được điền khi chính tiệm đã nói đúng số đó; không thì giữ tên khoản, để trống tiền.
     * - Dị ứng khách đã khai luôn được giữ; AI không được tự ghi khi không ai nhắc tới.
     * - Giờ nhận phải ở phía trước, trong 60 ngày.
     */
    fun fill(o: Order, f: SlipFacts?, talk: List<TalkLine>, now: Long): SlipReady {
        val base = dealOf(o)
        if (f == null) return SlipReady(o, emptyList(), false)
        val said = talk.filter { it.shop }.flatMap { moneyIn(it.text) }.toSet()
        fun head(s: String) = s.replaceFirstChar(Char::uppercaseChar)
        val cake = f.cake.trim().take(400).takeIf { it.length > 3 && moneyIn(it).isEmpty() }?.let(::head)
            // Cỡ chỉ thấy ở khoản tiền thì đưa cả vào mô tả, thợ làm theo dòng này
            ?.let { c -> if (size.containsMatchIn(c.lowercase())) c else (c + (f.items.firstNotNullOfOrNull { size.find(it.label.lowercase()) }?.let { ", " + it.value } ?: "")).take(400) } ?: base.cake
        // "Không viết chữ" phải do chính lời nhắn nói ra, AI không được tự kết luận
        val noText = f.noText && talk.any { plainTop.containsMatchIn(it.text.lowercase()) }
        val words = if (noText) "" else f.cakeText.trim().take(60).ifBlank { base.cakeText }
        val spoke = talk.any { allergy.containsMatchIn(it.text.lowercase()) }
        val read = f.avoid.trim().take(200).takeIf { spoke }.orEmpty()
        val avoid = if (base.avoid.isBlank() || base.avoid in read) read.ifBlank { base.avoid } else if (read.isBlank() || base.avoid != "Không có") base.avoid else read
        val ship = when (f.delivery) { "SHIP" -> true; "PICKUP" -> false; else -> o.delivery == DeliveryMethod.SHIP }
        val address = f.address.trim().take(200).ifBlank { o.address }
        val day = runCatching { LocalDate.parse(f.date) }.getOrNull()
        val hour = runCatching { LocalTime.parse(f.time) }.getOrNull()
        val at = day?.let { TimeUtil.toMillis(it, hour ?: LocalTime.of(10, 0)) }?.takeIf { it > now && it < now + 60 * 86_400_000L }
        val named = f.items.map { QuoteItem(head(it.label.trim().take(60)), if (it.amount in said) it.amount else 0) }.filter { it.label.isNotBlank() }.take(8)
        val fee = named.firstOrNull { shipping.containsMatchIn(it.label.lowercase()) && it.amount > 0 }?.amount
        val items = named.filterNot { shipping.containsMatchIn(it.label.lowercase()) }
        val missing = buildList {
            if (cake.length < 4) add("Mẫu, cỡ, vị bánh")
            if (at == null) add("Ngày giờ nhận") else if (hour == null) add("Giờ nhận")
            if (ship && address.length < 6) add("Địa chỉ giao")
            if (items.none { it.amount > 0 } && o.quoteItems.isEmpty()) add("Giá") else if (items.any { it.amount == 0L }) add("Tiền của vài khoản")
            if (words.isBlank() && !noText) add("Chữ trên bánh")
            if (avoid.isBlank()) add("Dị ứng, kiêng")
        }
        return SlipReady(o.copy(deal = CakeDeal(cake, words, avoid), delivery = if (ship) DeliveryMethod.SHIP else DeliveryMethod.PICKUP, address = address, receiveAt = at ?: o.receiveAt,
            quoteItems = items.ifEmpty { o.quoteItems }, quoteNote = f.note.trim().take(300).takeIf { moneyIn(it).isEmpty() } ?: o.quoteNote, shippingFee = if (ship) fee ?: o.shippingFee else 0), missing, true)
    }
}
