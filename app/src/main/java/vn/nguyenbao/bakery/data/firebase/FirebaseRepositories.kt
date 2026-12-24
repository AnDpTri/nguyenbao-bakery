package vn.nguyenbao.bakery.data.firebase

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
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

/** Đổi lỗi Firebase sang câu tiếng Việt dễ hiểu cho người dùng. */
internal fun Throwable.friendly(): Throwable = IllegalStateException(
    when (this) {
        is FirebaseAuthInvalidUserException -> "Tài khoản không tồn tại hoặc đã bị khóa."
        is FirebaseAuthInvalidCredentialsException -> "Email hoặc mật khẩu chưa đúng."
        is FirebaseAuthUserCollisionException -> "Email này đã được đăng ký."
        is FirebaseAuthWeakPasswordException -> "Mật khẩu cần ít nhất 6 ký tự."
        is FirebaseFirestoreException -> when (code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Bạn không có quyền thực hiện thao tác này."
            FirebaseFirestoreException.Code.UNAVAILABLE -> "Mất kết nối mạng, vui lòng thử lại."
            else -> "Lỗi máy chủ: ${code.name}"
        }
        else -> message ?: "Đã có lỗi xảy ra, vui lòng thử lại."
    }, this,
)

private inline fun <T> attempt(block: () -> T): Result<T> =
    try { Result.success(block()) } catch (e: Exception) { Result.failure(e.friendly()) }

// ======================================================================
// Firebase Authentication + hồ sơ trong users/{uid}
// ======================================================================
class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : AuthRepository {
    private val _current = MutableStateFlow<UserProfile?>(null)
    private val _restoring = MutableStateFlow(true)
    override val currentUser: StateFlow<UserProfile?> = _current.asStateFlow()
    override val restoring: StateFlow<Boolean> = _restoring.asStateFlow()
    private var profileListener: ListenerRegistration? = null

    init {
        auth.addAuthStateListener { a ->
            profileListener?.remove(); profileListener = null
            val fu = a.currentUser
            if (fu == null) { _current.value = null; _restoring.value = false; return@addAuthStateListener }
            // Lắng nghe hồ sơ để vai trò (role) cập nhật ngay khi quản trị đổi trên Firestore
            profileListener = db.collection(Col.USERS).document(fu.uid).addSnapshotListener { snap, _ ->
                _current.value = if (snap != null && snap.exists()) snap.toUser()
                    else UserProfile(fu.uid, fu.displayName.orEmpty(), fu.email.orEmpty())
                _restoring.value = false
            }
        }
    }

    override suspend fun signIn(email: String, password: String): Result<UserProfile> = attempt {
        val r = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val snap = db.collection(Col.USERS).document(r.user!!.uid).get().await()
        snap.toUser().also { _current.value = it }
    }

    override suspend fun register(name: String, email: String, phone: String, password: String): Result<UserProfile> = attempt {
        val r = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = r.user!!.uid
        // Khách tự đăng ký luôn là CUSTOMER; Security Rules chặn tự gán ADMIN.
        val profile = UserProfile(uid, name.trim(), email.trim(), phone.trim(), role = Role.CUSTOMER)
        db.collection(Col.USERS).document(uid).set(
            mapOf("name" to profile.name, "email" to profile.email, "phone" to profile.phone,
                "address" to "", "role" to Role.CUSTOMER.name, "createdAt" to TimeUtil.now()),
        ).await()
        profile.also { _current.value = it }
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> = attempt {
        auth.setLanguageCode("vi"); auth.sendPasswordResetEmail(email.trim()).await(); Unit
    }

    override suspend fun updateProfile(name: String, phone: String, address: String): Result<Unit> = attempt {
        val uid = auth.currentUser?.uid ?: error("Bạn chưa đăng nhập.")
        db.collection(Col.USERS).document(uid)
            .set(mapOf("name" to name.trim(), "phone" to phone.trim(), "address" to address.trim()), SetOptions.merge()).await()
        Unit
    }

    override fun signOut() { auth.signOut() }
}

// ======================================================================
// Cloud Firestore: danh mục và sản phẩm
// ======================================================================
class FirestoreCatalogRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
) : CatalogRepository {
    override val categories: Flow<List<Category>> = callbackFlow {
        val reg = db.collection(Col.CATEGORIES).orderBy("order").addSnapshotListener { s, _ ->
            if (s != null) trySend(s.documents.map { it.toCategory() })
        }
        awaitClose { reg.remove() }
    }

    override val products: Flow<List<Product>> = callbackFlow {
        val reg = db.collection(Col.PRODUCTS).addSnapshotListener { s, _ ->
            if (s != null) trySend(s.documents.map { it.toProduct() }.sortedByDescending { it.sold })
        }
        awaitClose { reg.remove() }
    }

    override suspend fun saveProduct(product: Product): Result<Unit> = attempt {
        db.collection(Col.PRODUCTS).document(product.id).set(product.toMap()).await(); Unit
    }

    override suspend fun setAvailable(productId: String, available: Boolean): Result<Unit> = attempt {
        db.collection(Col.PRODUCTS).document(productId).update("available", available).await(); Unit
    }

    override suspend fun deleteProduct(productId: String): Result<Unit> = attempt {
        db.collection(Col.PRODUCTS).document(productId).delete().await(); Unit
    }

    override suspend fun uploadProductImage(productId: String, localUri: String): Result<String> = attempt {
        val ref = storage.reference.child("products/$productId-${TimeUtil.now()}.jpg")
        ref.putFile(Uri.parse(localUri)).await()
        ref.downloadUrl.await().toString()
    }

    /**
     * Nạp thực đơn mẫu khi Firestore còn trống, hoặc thay thực đơn mẫu cũ bằng bản mới (chỉ quản trị có quyền ghi).
     * Chỉ gỡ đúng các món mẫu cũ; món quản trị tự thêm và bộ đếm mã đơn giữ nguyên.
     */
    override suspend fun seedSampleMenu(): Result<Int> = attempt {
        val ids = db.collection(Col.PRODUCTS).get().await().documents.map { it.id }.toSet()
        val legacy = ids intersect SeedData.legacyProducts
        if (ids.isNotEmpty() && legacy.isEmpty()) return@attempt 0
        val batch = db.batch()
        legacy.forEach { batch.delete(db.collection(Col.PRODUCTS).document(it)) }
        SeedData.legacyCategories.forEach { batch.delete(db.collection(Col.CATEGORIES).document(it)) }
        SeedData.categories.forEach { batch.set(db.collection(Col.CATEGORIES).document(it.id), it.toMap()) }
        SeedData.products.forEach { batch.set(db.collection(Col.PRODUCTS).document(it.id), it.toMap()) }
        val counters = db.collection(Col.COUNTERS).document("orders")
        if (!counters.get().await().exists())
            batch.set(counters, mapOf("nextOrder" to SeedData.NEXT_ORDER_NUMBER, "nextCustom" to SeedData.NEXT_CUSTOM_NUMBER))
        batch.commit().await()
        SeedData.products.size
    }
}

// ======================================================================
// Cloud Firestore + Storage: đơn hàng và yêu cầu đặt riêng
// ======================================================================
class FirestoreOrderRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
) : OrderRepository {
    private fun listen(query: Query): Flow<List<Order>> = callbackFlow {
        val reg = query.addSnapshotListener { s, _ -> if (s != null) trySend(s.documents.map { it.toOrder() }) }
        awaitClose { reg.remove() }
    }

    override fun ordersOf(userId: String): Flow<List<Order>> =
        listen(db.collection(Col.ORDERS).whereEqualTo("userId", userId).orderBy("createdAt", Query.Direction.DESCENDING))

    override fun allOrders(): Flow<List<Order>> =
        listen(db.collection(Col.ORDERS).orderBy("createdAt", Query.Direction.DESCENDING).limit(300))

    /** Cấp mã đơn và ghi đơn trong cùng một transaction để không trùng mã. */
    private suspend fun create(prefix: String, counterField: String, build: (String) -> Order): String {
        val counterRef = db.collection(Col.COUNTERS).document("orders")
        return db.runTransaction { tx ->
            val snap = tx.get(counterRef)
            val n = snap.getLong(counterField) ?: if (prefix == "DH") SeedData.NEXT_ORDER_NUMBER.toLong() else SeedData.NEXT_CUSTOM_NUMBER.toLong()
            val id = prefix + n
            tx.set(counterRef, mapOf(counterField to n + 1), SetOptions.merge())
            tx.set(db.collection(Col.ORDERS).document(id), build(id).toMap())
            id
        }.await()
    }

    override suspend fun placeOrder(user: UserProfile, order: NewOrder): Result<String> = attempt {
        create("DH", "nextOrder") { id ->
            Order(id = id, userId = user.uid, customerName = user.name, customerPhone = user.phone,
                lines = order.lines, imageKey = order.imageKey, status = OrderStatus.WAITING,
                subtotal = order.subtotal, shippingFee = order.shippingFee, discount = order.discount,
                total = order.subtotal + order.shippingFee - order.discount,
                delivery = order.delivery, address = order.address, payment = order.payment,
                receiveAt = order.receiveAt, createdAt = TimeUtil.now(),
                note = listOf(order.note, order.promoNote).filter { it.isNotBlank() }.joinToString(" · "))
        }
    }

    override suspend fun submitCustomRequest(user: UserProfile, request: NewCustomRequest): Result<String> = attempt {
        // Tải ảnh mẫu lên Cloud Storage trước (nếu khách có chọn)
        val imageUrl = request.referenceImageUri?.let { uri ->
            val ref = storage.reference.child("custom_refs/${user.uid}/${TimeUtil.now()}.jpg")
            ref.putFile(Uri.parse(uri)).await()
            ref.downloadUrl.await().toString()
        }.orEmpty()
        create("YC0", "nextCustom") { id ->
            Order(id = id, userId = user.uid, customerName = user.name, customerPhone = user.phone, isCustom = true,
                custom = request.spec.copy(referenceImageUrl = imageUrl), imageKey = "bow",
                status = OrderStatus.WAITING, delivery = request.delivery, address = request.address,
                receiveAt = request.receiveAt, createdAt = TimeUtil.now(), note = request.note)
        }
    }

    private suspend fun update(orderId: String, fields: Map<String, Any>): Unit {
        db.collection(Col.ORDERS).document(orderId).update(fields).await()
    }

    override suspend fun respondToQuote(orderId: String, accept: Boolean): Result<Unit> = attempt {
        update(orderId, mapOf("status" to (if (accept) OrderStatus.IN_PROGRESS else OrderStatus.CANCELLED).name))
    }

    override suspend fun cancelByCustomer(orderId: String): Result<Unit> = attempt {
        update(orderId, mapOf("status" to OrderStatus.CANCELLED.name))
    }

    override suspend fun sendQuote(orderId: String, price: Long, note: String): Result<Unit> = attempt {
        update(orderId, mapOf("status" to OrderStatus.QUOTED.name, "total" to price, "subtotal" to price, "quoteNote" to note.trim()))
    }

    override suspend fun advance(orderId: String): Result<Unit> = attempt {
        val ref = db.collection(Col.ORDERS).document(orderId)
        db.runTransaction { tx ->
            val o = tx.get(ref).toOrder()
            if (o.isCustom && o.status == OrderStatus.WAITING) throw IllegalStateException("Đơn đặt riêng cần gửi báo giá trước")
            val next = when (o.status) {
                OrderStatus.WAITING -> OrderStatus.IN_PROGRESS
                OrderStatus.IN_PROGRESS -> OrderStatus.READY
                OrderStatus.READY -> OrderStatus.DONE
                else -> throw IllegalStateException("Đơn $orderId đang ở trạng thái ${o.status.label}")
            }
            val fields = mutableMapOf<String, Any>("status" to next.name)
            if (next == OrderStatus.DONE) fields["completedAt"] = TimeUtil.now()
            tx.update(ref, fields)
        }.await()
        Unit
    }

    override suspend fun reject(orderId: String, reason: String): Result<Unit> = attempt {
        update(orderId, mapOf("status" to OrderStatus.CANCELLED.name, "quoteNote" to reason.trim()))
    }
}
