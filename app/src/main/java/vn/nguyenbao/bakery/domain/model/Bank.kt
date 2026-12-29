package vn.nguyenbao.bakery.domain.model

enum class BankState(val label: String) { MATCHED("Đã vào đơn"), UNMATCHED("Chưa rõ của đơn nào"), ASSIGNED("Chủ tiệm gắn vào đơn"), IGNORED("Không phải tiền đơn") }

/** Một khoản tiền ngân hàng báo về, do máy chủ ghi. */
data class BankTx(val id: String, val at: Long, val amount: Long, val gateway: String, val content: String, val ref: String,
                  val state: BankState, val orderId: String = "", val reason: String = "", val by: String = "", val test: Boolean = false)

/** Kết quả bấm "Kiểm tra kết nối". */
data class BankLink(val secret: Boolean, val live: Boolean, val lastAt: Long)

/** Đọc mã đơn trong nội dung chuyển khoản. Phải khớp orderCodes trong cloudflare/src/bank.js. */
object BankMatch {
    val UID = "bank"
    val bank = UserProfile(UID, "Hệ thống ngân hàng", "", role = Role.STAFF)
    private val code = Regex("NB[^A-Z0-9]{0,3}((?:DH|YC|TN)\\d{3,6})(?!\\d)")
    fun codes(text: String) = code.findAll(text.uppercase()).map { it.groupValues[1] }.distinct().toList()
}
