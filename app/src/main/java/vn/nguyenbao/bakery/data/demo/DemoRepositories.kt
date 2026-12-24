package vn.nguyenbao.bakery.data.demo

import vn.nguyenbao.bakery.domain.model.SavedAddress

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import vn.nguyenbao.bakery.domain.model.Category
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.Role
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.domain.repository.NewCustomRequest
import vn.nguyenbao.bakery.domain.repository.NewOrder
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.data.seed.SeedData
import vn.nguyenbao.bakery.util.TimeUtil

/*
 * Bản demo chạy hoàn toàn trong bộ nhớ, dùng khi chưa cấu hình Firebase.
 * Cùng interface với bản Firebase nên giao diện và ViewModel không đổi.
 * Dữ liệu trở về ban đầu khi đóng hẳn app.
 */

class DemoAuthRepository : AuthRepository {
    private val users = mutableListOf(SeedData.demoCustomer, SeedData.demoAdmin)
    private val _current = MutableStateFlow<UserProfile?>(null)
    override val currentUser: StateFlow<UserProfile?> = _current.asStateFlow()
    override val restoring: StateFlow<Boolean> = MutableStateFlow(false)

    /** Chế độ demo: đăng nhập nhanh bằng vai trò, không cần mật khẩu. */
    fun signInAs(role: Role) {
        _current.value = if (role == Role.ADMIN) SeedData.demoAdmin else SeedData.demoCustomer
    }

    override suspend fun signIn(email: String, password: String): Result<UserProfile> {
        delay(300)
        val u = users.firstOrNull { it.email.equals(email.trim(), ignoreCase = true) }
            ?: return Result.failure(IllegalArgumentException("Không tìm thấy tài khoản demo với email này."))
        _current.value = u
        return Result.success(u)
    }

    override suspend fun register(name: String, email: String, phone: String, password: String): Result<UserProfile> {
        delay(300)
        if (users.any { it.email.equals(email.trim(), ignoreCase = true) })
            return Result.failure(IllegalArgumentException("Email này đã được đăng ký."))
        val u = UserProfile("demo-" + System.nanoTime(), name.trim(), email.trim(), phone.trim())
        users += u
        _current.value = u
        return Result.success(u)
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> = Result.success(Unit)

    override suspend fun updateProfile(name: String, phone: String, address: String): Result<Unit> {
        _current.update { it?.copy(name = name.trim(), phone = phone.trim(), address = address.trim()) }
        return Result.success(Unit)
    }

    override suspend fun signInWithGoogle(idToken: String): Result<UserProfile> =
        Result.failure(IllegalStateException("Bản demo chưa kết nối máy chủ nên chưa đăng nhập bằng Google được."))

    override suspend fun signInWithFacebook(accessToken: String): Result<UserProfile> =
        Result.failure(IllegalStateException("Bản demo chưa kết nối máy chủ nên chưa đăng nhập bằng Facebook được."))

    override suspend fun signInAsGuest(): Result<UserProfile> {
        val u = UserProfile("demo-guest", "Khách", "", role = Role.CUSTOMER, isGuest = true)
        _current.value = u
        return Result.success(u)
    }

    override suspend fun upgradeGuest(name: String, email: String, phone: String, password: String): Result<UserProfile> {
        val u = (_current.value ?: return Result.failure(IllegalStateException("Bạn chưa đăng nhập.")))
            .copy(name = name.trim(), email = email.trim(), phone = phone.trim(), isGuest = false)
        users += u; _current.value = u
        return Result.success(u)
    }

    override suspend fun saveAddresses(list: List<SavedAddress>): Result<Unit> {
        _current.update { it?.copy(addresses = list) }
        return Result.success(Unit)
    }

    override suspend fun deleteAccount(): Result<Unit> { _current.value = null; return Result.success(Unit) }

    /** Danh sách người dùng mẫu cho màn quản lý khách hàng (bản demo) */
    fun demoUsers(): List<UserProfile> = users.toList()

    override fun signOut() { _current.value = null }
}

class DemoCatalogRepository : CatalogRepository {
    private val _products = MutableStateFlow(SeedData.products)
    override val categories: Flow<List<Category>> = MutableStateFlow(SeedData.categories)
    override val products: Flow<List<Product>> = _products.asStateFlow()

    override suspend fun saveProduct(product: Product): Result<Unit> {
        _products.update { list ->
            if (list.any { it.id == product.id }) list.map { if (it.id == product.id) product else it } else list + product
        }
        return Result.success(Unit)
    }

    override suspend fun setAvailable(productId: String, available: Boolean): Result<Unit> {
        _products.update { list -> list.map { if (it.id == productId) it.copy(available = available) else it } }
        return Result.success(Unit)
    }

    override suspend fun deleteProduct(productId: String): Result<Unit> {
        _products.update { list -> list.filterNot { it.id == productId } }
        return Result.success(Unit)
    }

    override suspend fun seedSampleMenu(): Result<Int> = Result.success(0)

    /** Demo: dùng luôn ảnh trong máy, không tải lên đâu cả. */
    override suspend fun uploadProductImage(productId: String, localUri: String): Result<String> = Result.success(localUri)
}

class DemoOrderRepository : OrderRepository {
    private val orders = MutableStateFlow(SeedData.orders())
    private var nextOrder = SeedData.NEXT_ORDER_NUMBER
    private var nextCustom = SeedData.NEXT_CUSTOM_NUMBER

    private fun sorted(list: List<Order>) = list.sortedByDescending { it.createdAt }

    override fun ordersOf(userId: String): Flow<List<Order>> = orders.map { l -> sorted(l.filter { it.userId == userId }) }
    override fun allOrders(): Flow<List<Order>> = orders.map(::sorted)

    override suspend fun placeOrder(user: UserProfile, order: NewOrder): Result<String> {
        delay(250)
        val id = "DH" + nextOrder++
        orders.update {
            it + Order(
                id = id, userId = user.uid, customerName = user.name, customerPhone = user.phone,
                lines = order.lines, imageKey = order.imageKey, status = OrderStatus.WAITING,
                subtotal = order.subtotal, shippingFee = order.shippingFee, discount = order.discount,
                total = order.subtotal + order.shippingFee - order.discount,
                delivery = order.delivery, address = order.address, payment = order.payment,
                receiveAt = order.receiveAt, createdAt = TimeUtil.now(),
                note = listOf(order.note, order.promoNote).filter { it.isNotBlank() }.joinToString(" · "),
            )
        }
        return Result.success(id)
    }

    override suspend fun submitCustomRequest(user: UserProfile, request: NewCustomRequest): Result<String> {
        delay(250)
        val id = "YC0" + nextCustom++
        orders.update {
            it + Order(
                id = id, userId = user.uid, customerName = user.name, customerPhone = user.phone, isCustom = true,
                custom = request.spec.copy(referenceImageUrl = request.referenceImageUri.orEmpty()),
                imageKey = "bow", status = OrderStatus.WAITING, delivery = request.delivery, address = request.address,
                receiveAt = request.receiveAt, createdAt = TimeUtil.now(), note = request.note,
            )
        }
        return Result.success(id)
    }

    private fun change(orderId: String, allowed: Set<OrderStatus>, block: (Order) -> Order): Result<Unit> {
        val o = orders.value.firstOrNull { it.id == orderId } ?: return Result.failure(IllegalStateException("Không tìm thấy đơn $orderId"))
        if (o.status !in allowed) return Result.failure(IllegalStateException("Đơn $orderId đang ở trạng thái ${o.status.label}"))
        orders.update { l -> l.map { if (it.id == orderId) block(it) else it } }
        return Result.success(Unit)
    }

    override suspend fun respondToQuote(orderId: String, accept: Boolean) =
        change(orderId, setOf(OrderStatus.QUOTED)) { it.copy(status = if (accept) OrderStatus.IN_PROGRESS else OrderStatus.CANCELLED) }

    override suspend fun cancelByCustomer(orderId: String, reason: String) =
        change(orderId, setOf(OrderStatus.WAITING)) { it.copy(status = OrderStatus.CANCELLED, cancelReason = reason.trim(), cancelledBy = "customer") }

    override suspend fun setPaid(orderId: String, depositPaid: Boolean, paid: Boolean) =
        change(orderId, OrderStatus.entries.toSet()) { it.copy(depositPaid = depositPaid || paid, paid = paid) }

    override suspend fun sendQuote(orderId: String, price: Long, note: String) =
        change(orderId, setOf(OrderStatus.WAITING, OrderStatus.QUOTED)) {
            it.copy(status = OrderStatus.QUOTED, total = price, subtotal = price, quoteNote = note.trim())
        }

    override suspend fun advance(orderId: String): Result<Unit> {
        val o = orders.value.firstOrNull { it.id == orderId }
        if (o != null && o.isCustom && o.status == OrderStatus.WAITING)
            return Result.failure(IllegalStateException("Đơn đặt riêng cần gửi báo giá trước"))
        return change(orderId, setOf(OrderStatus.WAITING, OrderStatus.IN_PROGRESS, OrderStatus.READY)) {
            val next = nextStatus(it.status)
            it.copy(status = next, completedAt = if (next == OrderStatus.DONE) TimeUtil.now() else it.completedAt)
        }
    }

    override suspend fun reject(orderId: String, reason: String) =
        change(orderId, setOf(OrderStatus.WAITING, OrderStatus.QUOTED)) { it.copy(status = OrderStatus.CANCELLED, quoteNote = reason.trim(), cancelReason = reason.trim(), cancelledBy = "shop") }

    companion object {
        fun nextStatus(s: OrderStatus) = when (s) {
            OrderStatus.WAITING -> OrderStatus.IN_PROGRESS
            OrderStatus.IN_PROGRESS -> OrderStatus.READY
            OrderStatus.READY -> OrderStatus.DONE
            else -> s
        }
    }
}
