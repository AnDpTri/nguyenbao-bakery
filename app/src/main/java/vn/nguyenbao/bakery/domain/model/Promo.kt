package vn.nguyenbao.bakery.domain.model

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.min

/** Loại giảm giá của voucher. */
enum class VoucherKind { PERCENT, AMOUNT, FREESHIP }

/** Voucher trong ví của khách. Mỗi voucher chỉ dùng được một lần. */
data class Voucher(
    val id: String,
    val title: String,
    val detail: String,
    val kind: VoucherKind,
    /** PERCENT: số phần trăm · AMOUNT: số tiền · FREESHIP: bỏ qua */
    val value: Long = 0,
    /** Mức giảm tối đa (PERCENT); 0 = không giới hạn */
    val maxOff: Long = 0,
    /** Đơn tối thiểu (tính trên tiền bánh) để dùng được */
    val minOrder: Long = 0,
    /** Hết hạn lúc (mili giây); 0 = không hết hạn */
    val expiresAt: Long = 0,
    val source: String = "",
    val used: Boolean = false,
) {
    fun expired(now: Long) = expiresAt in 1 until now
    fun usable(now: Long) = !used && !expired(now)
}

/** Dữ liệu ưu đãi lưu theo từng khách (Firestore: promos/{uid}). */
data class PromoProfile(
    val vouchers: List<Voucher> = emptyList(),
    /** Các ngày đã mở trong Lịch Mùa Vọng (1–24) */
    val adventOpened: Set<Int> = emptySet(),
    /** Ngày sinh "dd/MM" */
    val birthday: String = "",
    /** Năm đã dùng quà sinh nhật */
    val birthdayUsedYear: Int = 0,
    /** Mã giới thiệu đã nhập khi đăng ký (của người giới thiệu) */
    val referredBy: String = "",
    /** Số phần thưởng thẻ tích dấu đã dùng */
    val stampRewardsUsed: Int = 0,
    /** Các bạn đã giới thiệu mà phần thưởng đã dùng (uid của bạn) */
    val referralRewardsUsed: Set<String> = emptySet(),
)

/** Một lượt bạn bè đặt đơn đầu nhờ mã giới thiệu (Firestore: referralCredits/{uid của bạn}). */
data class ReferralCredit(val friendUid: String, val friendName: String)

/** Quy định các chương trình ưu đãi của tiệm. */
object Promos {
    private val zone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
    const val STAMPS_PER_REWARD = 6
    const val STAMP_REWARD_VALUE = 65_000L
    const val REFERRAL_VALUE = 20_000L
    const val BIRTHDAY_PERCENT = 15L
    const val BIRTHDAY_MAX = 60_000L
    /** Đặt sớm Noel: nhận bánh sau ít nhất 48 giờ được giảm 5%, tối đa 30.000đ */
    const val EARLY_HOURS = 48L
    const val EARLY_PERCENT = 5L
    const val EARLY_MAX = 30_000L
    /** Combo Noel: bánh kem có cả thiệp và nến được giảm 10.000đ */
    const val COMBO_OFF = 10_000L

    private fun endOfYear(year: Int) = LocalDate.of(year, 12, 31).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    private fun endOfMonth(d: LocalDate) = d.withDayOfMonth(d.lengthOfMonth()).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

    /** Voucher khách tự bấm nhận trong ví. */
    fun claimable(today: LocalDate, hasOrders: Boolean): List<Voucher> = buildList {
        if (!hasOrders) add(Voucher("FIRST10", "Giảm 10% đơn đầu", "Tối đa 30.000đ cho đơn đầu tiên", VoucherKind.PERCENT, 10, 30_000, source = "first"))
        add(Voucher("SHIP300", "Miễn phí giao hàng", "Cho đơn từ 300.000đ", VoucherKind.FREESHIP, minOrder = 300_000,
            expiresAt = endOfMonth(today), source = "ship"))
    }

    /** Quà của từng ngày trong Lịch Mùa Vọng (1–24/12). */
    fun adventGift(day: Int, year: Int): Voucher {
        val exp = endOfYear(year)
        val id = "ADVENT$day"
        return when {
            day == 24 -> Voucher(id, "Quà đêm Giáng sinh", "Giảm 10%, tối đa 50.000đ", VoucherKind.PERCENT, 10, 50_000, expiresAt = exp, source = "advent")
            day % 4 == 1 -> Voucher(id, "Giảm 10.000đ", "Cho đơn từ 100.000đ", VoucherKind.AMOUNT, 10_000, minOrder = 100_000, expiresAt = exp, source = "advent")
            day % 4 == 2 -> Voucher(id, "Miễn phí giao hàng", "Cho mọi đơn giao tận nơi", VoucherKind.FREESHIP, expiresAt = exp, source = "advent")
            day % 4 == 3 -> Voucher(id, "Giảm 5%", "Tối đa 20.000đ", VoucherKind.PERCENT, 5, 20_000, expiresAt = exp, source = "advent")
            else -> Voucher(id, "Giảm 15.000đ", "Cho đơn từ 200.000đ", VoucherKind.AMOUNT, 15_000, minOrder = 200_000, expiresAt = exp, source = "advent")
        }
    }

    /** Ngày hôm nay mở được trong Lịch Mùa Vọng (0 nếu ngoài 1–24/12). */
    fun adventToday(today: LocalDate): Int = if (today.monthValue == 12 && today.dayOfMonth <= 24) today.dayOfMonth else 0

    /** Mã giới thiệu của một khách: "NB" + 6 ký tự từ uid. */
    fun referralCode(uid: String): String = "NB" + uid.filter { it.isLetterOrDigit() }.take(6).uppercase().padEnd(6, '0')

    fun isValidReferral(code: String) = Regex("^NB[A-Z0-9]{6}$").matches(code.trim().uppercase())

    fun birthdayMonth(birthday: String): Int? = birthday.split('/').getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 }

    /**
     * Ví đầy đủ = voucher đã lưu + voucher sinh ra từ thẻ tích dấu, sinh nhật, giới thiệu bạn bè.
     * [doneOrders] = số đơn đã hoàn thành (mỗi đơn một dấu).
     */
    fun wallet(p: PromoProfile, doneOrders: Int, credits: List<ReferralCredit>, today: LocalDate): List<Voucher> = buildList {
        addAll(p.vouchers)
        val rewards = doneOrders / STAMPS_PER_REWARD - p.stampRewardsUsed
        repeat(rewards.coerceAtLeast(0)) { i ->
            add(Voucher("STAMP${p.stampRewardsUsed + i}", "Bánh miếng miễn phí", "Phần thưởng thẻ tích dấu, tối đa 65.000đ",
                VoucherKind.AMOUNT, STAMP_REWARD_VALUE, source = "stamp"))
        }
        if (birthdayMonth(p.birthday) == today.monthValue && p.birthdayUsedYear != today.year)
            add(Voucher("BDAY${today.year}", "Quà sinh nhật", "Giảm 15%, tối đa 60.000đ trong tháng sinh nhật",
                VoucherKind.PERCENT, BIRTHDAY_PERCENT, BIRTHDAY_MAX, expiresAt = endOfMonth(today), source = "birthday"))
        credits.filter { it.friendUid !in p.referralRewardsUsed }.forEach { c ->
            add(Voucher("REF${c.friendUid}", "Cảm ơn bạn đã giới thiệu", "${c.friendName} vừa đặt đơn đầu · giảm 20.000đ",
                VoucherKind.AMOUNT, REFERRAL_VALUE, source = "referral"))
        }
    }

    /** Số tiền một voucher giảm cho đơn (0 nếu chưa đủ điều kiện). */
    fun voucherOff(v: Voucher, subtotal: Long, shipping: Long): Long {
        if (subtotal < v.minOrder) return 0
        return when (v.kind) {
            VoucherKind.PERCENT -> (subtotal * v.value / 100).let { if (v.maxOff > 0) min(it, v.maxOff) else it }
            VoucherKind.AMOUNT -> min(v.value, subtotal)
            VoucherKind.FREESHIP -> shipping
        }
    }

    /** Giảm đặt sớm Noel: mùa Noel, đơn có bánh kem, nhận bánh sau ≥ 48 giờ. */
    fun earlyBirdOff(subtotal: Long, hasCake: Boolean, christmas: Boolean, receiveAt: Long, now: Long): Long =
        if (christmas && hasCake && receiveAt - now >= EARLY_HOURS * 3_600_000L) min(subtotal * EARLY_PERCENT / 100, EARLY_MAX) else 0

    /** Giảm combo Noel: mỗi bánh kem có cả thiệp và nến giảm 10.000đ. */
    fun comboOff(comboCount: Int, christmas: Boolean): Long = if (christmas) comboCount * COMBO_OFF else 0
}
