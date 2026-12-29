package vn.nguyenbao.bakery.domain.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import vn.nguyenbao.bakery.domain.model.PromoProfile
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.domain.model.ReferralCredit
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.model.Voucher
import vn.nguyenbao.bakery.domain.model.VoucherKind

/**
 * Ưu đãi của khách: ví voucher, Lịch Mùa Vọng, thẻ tích dấu, quà sinh nhật, giới thiệu bạn bè.
 * Bản thật lưu ở Firestore (promos/{uid}, referralCredits/{uid}); bản demo lưu trong bộ nhớ.
 * Lưu ý khi đưa vào kinh doanh thật: việc trừ tiền voucher nên được máy chủ kiểm tra lại (Cloud Functions).
 */
interface PromoRepository {
    val profile: StateFlow<PromoProfile>
    /** Bạn bè đã đặt đơn đầu nhờ mã giới thiệu của mình */
    val credits: StateFlow<List<ReferralCredit>>
    suspend fun claim(v: Voucher): Result<Unit>
    suspend fun openAdvent(day: Int, gift: Voucher): Result<Unit>
    suspend fun setBirthday(ddMM: String): Result<Unit>
    /** Nhập mã giới thiệu (một lần): khách mới nhận voucher 20.000đ */
    suspend fun applyReferral(code: String, myCode: String): Result<Unit>
    /** Đánh dấu voucher đã dùng sau khi đặt đơn thành công */
    suspend fun markUsed(v: Voucher, year: Int): Result<Unit>
    /** Gọi sau đơn đầu tiên: ghi nhận cho người đã giới thiệu */
    suspend fun recordFirstOrder(user: UserProfile, orderId: String): Result<Unit>
}

internal fun referralWelcome(code: String) = Voucher("WELCOME", "Quà chào bạn mới", "Từ mã giới thiệu $code · giảm 20.000đ",
    VoucherKind.AMOUNT, Promos.REFERRAL_VALUE, source = "welcome")

/** Áp việc "đã dùng" vào hồ sơ ưu đãi (dùng chung cho bản demo và Firestore). */
internal fun PromoProfile.afterUse(v: Voucher, year: Int): PromoProfile = when (v.source) {
    "stamp" -> copy(stampRewardsUsed = stampRewardsUsed + 1)
    "birthday" -> copy(birthdayUsedYear = year)
    "referral" -> copy(referralRewardsUsed = referralRewardsUsed + v.id.removePrefix("REF"))
    else -> copy(vouchers = vouchers.map { if (it.id == v.id) it.copy(used = true) else it })
}

