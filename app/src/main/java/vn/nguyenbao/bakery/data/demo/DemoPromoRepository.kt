package vn.nguyenbao.bakery.data.demo

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.domain.model.PromoProfile
import vn.nguyenbao.bakery.domain.model.ReferralCredit
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.model.Voucher

import vn.nguyenbao.bakery.domain.repository.PromoRepository
import vn.nguyenbao.bakery.domain.repository.afterUse
import vn.nguyenbao.bakery.domain.repository.referralWelcome

class DemoPromoRepository : PromoRepository {
    private val _profile = MutableStateFlow(PromoProfile())
    override val profile: StateFlow<PromoProfile> = _profile.asStateFlow()
    override val credits: StateFlow<List<ReferralCredit>> = MutableStateFlow(listOf(ReferralCredit("demo-friend", "Lan"))).asStateFlow()

    override suspend fun claim(v: Voucher): Result<Unit> {
        _profile.update { p -> if (p.vouchers.any { it.id == v.id }) p else p.copy(vouchers = p.vouchers + v) }
        return Result.success(Unit)
    }
    override suspend fun openAdvent(day: Int, gift: Voucher): Result<Unit> {
        _profile.update { p -> if (day in p.adventOpened) p else p.copy(adventOpened = p.adventOpened + day, vouchers = p.vouchers + gift) }
        return Result.success(Unit)
    }
    override suspend fun setBirthday(ddMM: String): Result<Unit> { _profile.update { it.copy(birthday = ddMM) }; return Result.success(Unit) }
    override suspend fun applyReferral(code: String, myCode: String): Result<Unit> {
        val c = code.trim().uppercase()
        if (!Promos.isValidReferral(c) || c == myCode) return Result.failure(IllegalArgumentException("Mã giới thiệu không hợp lệ."))
        if (_profile.value.referredBy.isNotBlank()) return Result.failure(IllegalStateException("Bạn đã nhập mã giới thiệu rồi."))
        _profile.update { it.copy(referredBy = c, vouchers = it.vouchers + referralWelcome(c)) }
        return Result.success(Unit)
    }
    override suspend fun markUsed(v: Voucher, year: Int): Result<Unit> { _profile.update { it.afterUse(v, year) }; return Result.success(Unit) }
    override suspend fun recordFirstOrder(user: UserProfile, orderId: String): Result<Unit> = Result.success(Unit)
}
