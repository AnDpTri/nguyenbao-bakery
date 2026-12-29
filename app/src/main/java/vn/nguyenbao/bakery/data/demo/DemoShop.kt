package vn.nguyenbao.bakery.data.demo

import vn.nguyenbao.bakery.data.seed.TestData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import vn.nguyenbao.bakery.data.seed.SeedData
import vn.nguyenbao.bakery.domain.model.Campaign
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.Review
import vn.nguyenbao.bakery.domain.model.Role
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.model.ShopSettings
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.model.Voucher
import vn.nguyenbao.bakery.domain.model.VoucherKind
import vn.nguyenbao.bakery.domain.repository.CampaignRepository
import vn.nguyenbao.bakery.domain.repository.ReviewRepository
import vn.nguyenbao.bakery.domain.repository.SettingsRepository
import vn.nguyenbao.bakery.domain.repository.UserAdminRepository
import vn.nguyenbao.bakery.util.TimeUtil

/* Bản demo (không có Firebase): giữ dữ liệu trong bộ nhớ để thử đủ các màn quản trị. */

class DemoSettingsRepository : SettingsRepository {
    private val _s = MutableStateFlow(ShopSettings(bankAccount = "0123456789", bankOwner = "NGUYEN BAO BAKERY"))
    override val settings: StateFlow<ShopSettings> = _s.asStateFlow()
    init { Shop.settings = _s.value }
    override suspend fun save(s: ShopSettings): Result<Unit> { _s.value = s; Shop.settings = s; return Result.success(Unit) }
}

class DemoUserAdminRepository(seed: List<UserProfile>) : UserAdminRepository {
    internal fun setTestData(on: Boolean) =
        users.update { l -> l.filterNot { it.uid.startsWith(TestData.PREFIX) } + if (on) TestData.customers else emptyList() }
    internal fun testCount() = users.value.count { it.uid.startsWith(TestData.PREFIX) }
    private val users = MutableStateFlow(seed + listOf(
        UserProfile("c-ha", "Trần Thu Hà", "ha@example.com", "0987 111 222", createdAt = TimeUtil.now() - 40L * 86_400_000),
        UserProfile("c-minh", "Lê Văn Minh", "minh@example.com", "0978 333 444", createdAt = TimeUtil.now() - 12L * 86_400_000),
        UserProfile("c-thao", "Lý Phương Thảo", "thao@example.com", "0944 121 212", createdAt = TimeUtil.now() - 380L * 86_400_000, remindOk = true),
        UserProfile("c-son", "Đinh Công Sơn", "son@example.com", "0933 454 545", createdAt = TimeUtil.now() - 370L * 86_400_000),
        UserProfile("demo-u4", "Khách", "", isGuest = true, createdAt = TimeUtil.now() - 86_400_000),
    ))
    override fun allUsers(): Flow<List<UserProfile>> = users
    override suspend fun setBlocked(uid: String, blocked: Boolean): Result<Unit> {
        users.update { l -> l.map { if (it.uid == uid) it.copy(blocked = blocked) else it } }; return Result.success(Unit)
    }
    override suspend fun setRole(uid: String, role: Role): Result<Unit> {
        users.update { l -> l.map { if (it.uid == uid) it.copy(role = role) else it } }; return Result.success(Unit)
    }
}

class DemoReviewRepository : ReviewRepository {
    private val reviews = MutableStateFlow(listOf(
        Review("DH1001", "c-ha", "Hà", 5, "Bánh mềm, kem không ngấy, giao đúng giờ.", listOf("bow"), TimeUtil.now() - 3L * 86_400_000),
        Review("DH1002", "c-minh", "Minh", 4, "Pizza ngon, nên thêm tương ớt.", listOf("pizza"), TimeUtil.now() - 86_400_000),
    ))
    override fun forProduct(productId: String) = reviews.map { l -> l.filter { productId in it.productIds && !it.hidden } }
    override fun reviewedBy(uid: String) = reviews.map { l -> l.filter { it.userId == uid }.map { it.orderId }.toSet() }
    override fun all(): Flow<List<Review>> = reviews
    override suspend fun submit(order: Order, user: UserProfile, stars: Int, comment: String): Result<Unit> {
        reviews.update { it + Review(order.id, user.uid, user.shortName, stars, comment.trim(), order.lines.map { l -> l.productId }, TimeUtil.now()) }
        return Result.success(Unit)
    }
    override suspend fun setHidden(orderId: String, hidden: Boolean): Result<Unit> {
        reviews.update { l -> l.map { if (it.orderId == orderId) it.copy(hidden = hidden) else it } }; return Result.success(Unit)
    }
}

class DemoCampaignRepository : CampaignRepository {
    private val list = MutableStateFlow(listOf(Campaign("NOEL2026", "Noel giảm 30.000đ", "Cho đơn từ 250.000đ", VoucherKind.AMOUNT, 30_000, minOrder = 250_000)))
    override fun all(): Flow<List<Campaign>> = list
    override suspend fun save(c: Campaign): Result<Unit> {
        val code = c.code.trim().uppercase()
        list.update { l -> l.filterNot { it.code == code } + c.copy(code = code) }; return Result.success(Unit)
    }
    override suspend fun delete(code: String): Result<Unit> { list.update { l -> l.filterNot { it.code == code } }; return Result.success(Unit) }
    override suspend fun redeem(code: String, now: Long): Result<Voucher> {
        val c = list.value.firstOrNull { it.code == code.trim().uppercase() } ?: return Result.failure(IllegalStateException("Mã này không đúng, bạn kiểm tra lại giúp tiệm."))
        if (!c.active || c.expiresAt in 1 until now) return Result.failure(IllegalStateException("Mã này đã hết hạn."))
        return Result.success(c.toVoucher())
    }
}
