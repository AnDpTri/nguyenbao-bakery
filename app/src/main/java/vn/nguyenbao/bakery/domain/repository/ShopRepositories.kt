package vn.nguyenbao.bakery.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import vn.nguyenbao.bakery.domain.model.Campaign
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.Review
import vn.nguyenbao.bakery.domain.model.Role
import vn.nguyenbao.bakery.domain.model.ShopSettings
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.model.Voucher

/** Cài đặt tiệm: ai cũng đọc, chỉ quản trị sửa. */
interface SettingsRepository {
    val settings: StateFlow<ShopSettings>
    suspend fun save(s: ShopSettings): Result<Unit>
}

/** Quản lý người dùng phía quản trị: xem danh sách, chặn, đổi vai trò. */
interface UserAdminRepository {
    fun allUsers(): Flow<List<UserProfile>>
    suspend fun setBlocked(uid: String, blocked: Boolean): Result<Unit>
    suspend fun setRole(uid: String, role: Role): Result<Unit>
}

/** Đánh giá sau khi nhận bánh. */
interface ReviewRepository {
    /** Đánh giá đang hiện của một món */
    fun forProduct(productId: String): Flow<List<Review>>
    /** Mã các đơn khách này đã đánh giá */
    fun reviewedBy(uid: String): Flow<Set<String>>
    /** Mọi đánh giá (quản trị xem và ẩn đánh giá xấu/spam) */
    fun all(): Flow<List<Review>>
    suspend fun submit(order: Order, user: UserProfile, stars: Int, comment: String): Result<Unit>
    suspend fun setHidden(orderId: String, hidden: Boolean): Result<Unit>
}

/** Chiến dịch voucher: quản trị tạo mã, khách nhập mã để nhận voucher vào ví. */
interface CampaignRepository {
    fun all(): Flow<List<Campaign>>
    suspend fun save(c: Campaign): Result<Unit>
    suspend fun delete(code: String): Result<Unit>
    /** Tìm mã còn hiệu lực, trả về voucher tương ứng */
    suspend fun redeem(code: String, now: Long): Result<Voucher>
}
