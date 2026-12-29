package vn.nguyenbao.bakery.data.demo

import vn.nguyenbao.bakery.domain.model.orderFromContact
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Contact
import vn.nguyenbao.bakery.domain.repository.toOrder
import vn.nguyenbao.bakery.domain.model.Actor
import vn.nguyenbao.bakery.domain.model.OrderAction
import vn.nguyenbao.bakery.domain.model.OrderFlow
import vn.nguyenbao.bakery.domain.model.Policies
import vn.nguyenbao.bakery.domain.model.ProductEdit
import vn.nguyenbao.bakery.domain.model.ProductPrivate
import vn.nguyenbao.bakery.domain.model.ProductRules
import vn.nguyenbao.bakery.domain.model.ProductStatus
import vn.nguyenbao.bakery.domain.model.placedEntry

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
import vn.nguyenbao.bakery.data.seed.TestData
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
        _current.value = if (role == Role.ADMIN) SeedData.demoAdmin else users.first { it.uid == SeedData.demoCustomer.uid }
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
        val u = UserProfile("demo-" + System.nanoTime(), name.trim(), email.trim(), phone.trim(), createdAt = TimeUtil.now(),
            termsVersion = Policies.VERSION, termsAt = TimeUtil.now())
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

    override suspend fun signInDemo(role: Role): Result<UserProfile> { signInAs(role); return Result.success(_current.value!!) }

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

    override suspend fun setRemindOk(ok: Boolean): Result<Unit> {
        _current.update { it?.copy(remindOk = ok) }
        _current.value?.let { u -> users.replaceAll { if (it.uid == u.uid) u else it } }
        return Result.success(Unit)
    }

    override suspend fun deleteAccount(): Result<Unit> { _current.value = null; return Result.success(Unit) }
    override val hasPassword: Boolean get() = false
    override val emailVerified: Boolean get() = true
    override suspend fun sendEmailVerification(): Result<Unit> = Result.success(Unit)
    override suspend fun changePassword(current: String, new: String): Result<Unit> =
        Result.failure(IllegalStateException("Bản demo không có mật khẩu."))

    /** Danh sách người dùng mẫu cho màn quản lý khách hàng (bản demo) */
    fun demoUsers(): List<UserProfile> = users.toList()

    override fun signOut() { _current.value = null }
}

class DemoCatalogRepository : CatalogRepository {
    private val _products = MutableStateFlow(SeedData.products + SeedData.shopCakes)
    private val _categories = MutableStateFlow(SeedData.categories)
    internal fun setTestData(on: Boolean) {
        _products.update { l -> l.filterNot { it.id.startsWith(TestData.PREFIX) } + if (on) TestData.products else emptyList() }
        _categories.update { l -> l.filterNot { it.id.startsWith(TestData.PREFIX) } + if (on) TestData.categories else emptyList() }
    }
    internal fun testCount() = _products.value.count { it.id.startsWith(TestData.PREFIX) } to _categories.value.count { it.id.startsWith(TestData.PREFIX) }
    override val categories: Flow<List<Category>> = _categories.map { l -> l.sortedBy { it.order } }
    override val products: Flow<List<Product>> = _products.asStateFlow()

    private val _privates = MutableStateFlow(SeedData.costs.mapValues { (id, cost) -> ProductPrivate(id, cost) })
    override val privates: Flow<Map<String, ProductPrivate>> = _privates.asStateFlow()

    override suspend fun saveProducts(edits: List<ProductEdit>, by: UserProfile, reason: String): Result<Unit> {
        if (!by.isAdmin) return Result.failure(IllegalStateException("Chỉ quản trị sửa được thực đơn."))
        val now = TimeUtil.now()
        edits.forEach { e ->
            val after = e.after.copy(updatedAt = now)
            _products.update { l -> if (l.any { it.id == after.id }) l.map { if (it.id == after.id) after else it } else l + after }
            _privates.update { m ->
                val old = m[after.id] ?: ProductPrivate(after.id)
                m + (after.id to old.copy(cost = e.costAfter, note = e.noteAfter, history = old.history + ProductRules.changes(e, by.name, now, reason)))
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteProduct(product: Product): Result<Unit> {
        if (product.status != ProductStatus.DRAFT) return Result.failure(IllegalStateException("Chỉ xoá được bản nháp. Hãy chuyển món sang Ngừng bán."))
        _products.update { list -> list.filterNot { it.id == product.id } }
        _privates.update { it - product.id }
        return Result.success(Unit)
    }

    override suspend fun saveCategories(list: List<Category>): Result<Unit> {
        val ids = list.map { it.id }.toSet()
        _categories.update { old -> old.filterNot { it.id in ids } + list }
        return Result.success(Unit)
    }
    override suspend fun deleteCategory(categoryId: String): Result<Unit> {
        if (_products.value.any { it.categoryId == categoryId })
            return Result.failure(IllegalStateException("Danh mục còn sản phẩm, chuyển hoặc xoá các món đó trước."))
        _categories.update { l -> l.filterNot { it.id == categoryId } }
        return Result.success(Unit)
    }

    override suspend fun seedSampleMenu(): Result<Int> = Result.success(0)

    /** Demo: dùng luôn ảnh trong máy, không tải lên đâu cả. */
    override suspend fun uploadProductImage(productId: String, localUri: String): Result<String> = Result.success(localUri)
}

class DemoOrderRepository : OrderRepository {
    private val orders = MutableStateFlow(SeedData.orders())
    internal fun setTestData(on: Boolean) =
        orders.update { l -> l.filterNot { it.id.startsWith(TestData.ORDER_PREFIX) } + if (on) TestData.orders() else emptyList() }
    internal fun testCount() = orders.value.count { it.id.startsWith(TestData.ORDER_PREFIX) }
    private var nextOrder = SeedData.NEXT_ORDER_NUMBER
    private var nextCustom = SeedData.NEXT_CUSTOM_NUMBER

    private fun sorted(list: List<Order>) = list.sortedByDescending { it.createdAt }

    override fun ordersOf(userId: String): Flow<List<Order>> = orders.map { l -> sorted(l.filter { it.userId == userId }) }
    override fun allOrders(): Flow<List<Order>> = orders.map(::sorted)

    override suspend fun placeOrder(user: UserProfile, order: NewOrder): Result<String> {
        delay(250)
        val id = "DH" + nextOrder++
        orders.update { it + order.toOrder(id, user, TimeUtil.now()) }
        return Result.success(id)
    }

    override suspend fun submitCustomRequest(user: UserProfile, request: NewCustomRequest): Result<String> {
        delay(250)
        val id = "YC0" + nextCustom++
        orders.update { it + request.toOrder(id, user, TimeUtil.now()) }
        return Result.success(id)
    }

    override suspend fun openFromContact(by: UserProfile, contact: Contact, cake: Product?, delivery: DeliveryMethod, quote: OrderAction.SendQuote): Result<String> {
        val id = "DH" + nextOrder; val now = TimeUtil.now()
        return orderFromContact(id, contact, cake, delivery, Actor.of(by), now).mapCatching { OrderFlow.apply(it, quote, Actor.of(by), now).getOrThrow() }.map { o -> nextOrder++; orders.update { it + o }; id }
    }

    override suspend fun act(orderId: String, by: UserProfile, action: OrderAction): Result<Unit> {
        val o = orders.value.firstOrNull { it.id == orderId } ?: return Result.failure(IllegalStateException("Không tìm thấy đơn $orderId"))
        return OrderFlow.apply(o, action, Actor.of(by), TimeUtil.now()).map { next -> orders.update { l -> l.map { if (it.id == orderId) next else it } } }
    }
}
