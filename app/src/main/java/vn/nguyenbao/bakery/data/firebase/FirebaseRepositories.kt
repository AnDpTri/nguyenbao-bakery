package vn.nguyenbao.bakery.data.firebase

import com.google.firebase.firestore.Source
import vn.nguyenbao.bakery.domain.model.SavedAddress

import com.google.firebase.auth.GoogleAuthProvider

import com.google.firebase.auth.FirebaseUser

import com.google.firebase.auth.FacebookAuthProvider

import com.google.firebase.auth.EmailAuthProvider

import com.google.firebase.auth.AuthCredential

import java.io.ByteArrayOutputStream

import com.google.firebase.FirebaseApp

import android.util.Base64

import android.graphics.BitmapFactory

import android.graphics.Bitmap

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

    override suspend fun signInWithGoogle(idToken: String): Result<UserProfile> =
        signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))

    override suspend fun signInWithFacebook(accessToken: String): Result<UserProfile> =
        signInWithCredential(FacebookAuthProvider.getCredential(accessToken))

    /** Đăng nhập bằng tài khoản mạng xã hội; đang là khách thì nối vào tài khoản khách để giữ đơn đã đặt. */
    private suspend fun signInWithCredential(cred: AuthCredential): Result<UserProfile> = attempt {
        val guest = auth.currentUser?.takeIf { it.isAnonymous }
        val user = if (guest != null) {
            runCatching { guest.linkWithCredential(cred).await().user!! }
                .getOrElse { auth.signInWithCredential(cred).await().user!! } // tài khoản đã có sẵn: đăng nhập thẳng
        } else auth.signInWithCredential(cred).await().user!!
        ensureProfile(user, fromGuest = guest != null && guest.uid == user.uid)
    }

    override suspend fun signInAsGuest(): Result<UserProfile> = attempt {
        ensureProfile(auth.signInAnonymously().await().user!!)
    }

    override suspend fun upgradeGuest(name: String, email: String, phone: String, password: String): Result<UserProfile> = attempt {
        val guest = auth.currentUser?.takeIf { it.isAnonymous } ?: error("Bạn đang không ở chế độ khách.")
        guest.linkWithCredential(EmailAuthProvider.getCredential(email.trim(), password)).await()
        db.collection(Col.USERS).document(guest.uid).set(
            mapOf("name" to name.trim(), "email" to email.trim(), "phone" to phone.trim(), "isGuest" to false), SetOptions.merge(),
        ).await()
        db.collection(Col.USERS).document(guest.uid).get().await().toUser().also { _current.value = it }
    }

    override suspend fun saveAddresses(list: List<SavedAddress>): Result<Unit> = attempt {
        val uid = auth.currentUser?.uid ?: error("Bạn chưa đăng nhập.")
        db.collection(Col.USERS).document(uid).set(mapOf("addresses" to list.map { it.toMap() }), SetOptions.merge()).await()
        Unit
    }

    /** Tạo hồ sơ Firestore lần đầu đăng nhập bằng Google/Facebook/khách; đã có thì cập nhật cờ khách. */
    private suspend fun ensureProfile(fu: FirebaseUser, fromGuest: Boolean = false): UserProfile {
        val ref = db.collection(Col.USERS).document(fu.uid)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(mapOf("name" to (fu.displayName ?: if (fu.isAnonymous) "Khách" else ""), "email" to fu.email.orEmpty(),
                "phone" to fu.phoneNumber.orEmpty(), "address" to "", "role" to Role.CUSTOMER.name,
                "isGuest" to fu.isAnonymous, "createdAt" to TimeUtil.now())).await()
        } else if (fromGuest || (snap.getBoolean("isGuest") == true && !fu.isAnonymous)) {
            // khách vừa nối Google/Facebook: điền tên, email từ tài khoản đó nếu đang trống
            val patch = mutableMapOf<String, Any>("isGuest" to false)
            if (snap.getString("name").isNullOrBlank() || snap.getString("name") == "Khách") fu.displayName?.let { patch["name"] = it }
            if (snap.getString("email").isNullOrBlank()) fu.email?.let { patch["email"] = it }
            ref.set(patch, SetOptions.merge()).await()
        }
        return ref.get().await().toUser().also { _current.value = it }
    }

    override suspend fun deleteAccount(): Result<Unit> = attempt {
        val fu = auth.currentUser ?: error("Bạn chưa đăng nhập.")
        // Dữ liệu phải xoá khi còn đăng nhập (xoá tài khoản xong thì luật Firestore không cho xoá nữa).
        // Firebase chỉ cho xoá tài khoản khi vừa đăng nhập, nên kiểm tra trước để không xoá dở dang.
        val relogin = "Vì an toàn, bạn đăng xuất rồi đăng nhập lại, sau đó xoá tài khoản ngay."
        if (TimeUtil.now() - (fu.metadata?.lastSignInTimestamp ?: 0) > 4 * 60_000) error(relogin)
        val userRef = db.collection(Col.USERS).document(fu.uid)
        val profile = userRef.get().await().data
        val chats = db.collection(Col.CHATS).document(fu.uid).collection(Col.SESSIONS)
        chats.get().await().documents.forEach { it.reference.delete().await() }
        db.collection("promos").document(fu.uid).delete().await()
        profileListener?.remove(); profileListener = null
        userRef.delete().await()
        try { fu.delete().await() } catch (e: Exception) {
            if (profile != null) runCatching { userRef.set(profile).await() } // chưa xoá được tài khoản thì trả lại hồ sơ
            if (e is com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) error(relogin) else throw e
        }
        Unit
    }

    override val hasPassword: Boolean
        get() = auth.currentUser?.providerData.orEmpty().any { it.providerId == EmailAuthProvider.PROVIDER_ID }

    override suspend fun changePassword(current: String, new: String): Result<Unit> = attempt {
        val fu = auth.currentUser ?: error("Bạn chưa đăng nhập.")
        val email = fu.email ?: error("Tài khoản này không dùng mật khẩu.")
        try { fu.reauthenticate(EmailAuthProvider.getCredential(email, current)).await() }
        catch (e: FirebaseAuthInvalidCredentialsException) { error("Mật khẩu hiện tại chưa đúng.") }
        fu.updatePassword(new).await()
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

    override suspend fun saveCategories(list: List<Category>): Result<Unit> = attempt {
        val batch = db.batch()
        list.forEach { batch.set(db.collection(Col.CATEGORIES).document(it.id), it.toMap()) }
        batch.commit().await(); Unit
    }

    override suspend fun deleteCategory(categoryId: String): Result<Unit> = attempt {
        // Hỏi thẳng máy chủ, không tin số đếm đang hiện trên màn hình
        val left = db.collection(Col.PRODUCTS).whereEqualTo("categoryId", categoryId).limit(1).get(Source.SERVER).await()
        if (!left.isEmpty) error("Danh mục còn sản phẩm, chuyển hoặc xoá các món đó trước.")
        db.collection(Col.CATEGORIES).document(categoryId).delete().await(); Unit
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
        // Ảnh mẫu: ưu tiên Cloud Storage; dự án chưa bật Storage (cần gói Blaze) thì nén nhỏ và lưu thẳng vào phiếu,
        // để khách vẫn gửi được phiếu và quản trị vẫn xem được ảnh.
        val imageUrl = request.referenceImageUri?.let { uri ->
            runCatching {
                val ref = storage.reference.child("custom_refs/${user.uid}/${TimeUtil.now()}.jpg")
                ref.putFile(Uri.parse(uri)).await()
                ref.downloadUrl.await().toString()
            }.getOrElse { inlinePhoto(Uri.parse(uri)) }
        }.orEmpty()
        create("YC0", "nextCustom") { id ->
            Order(id = id, userId = user.uid, customerName = user.name, customerPhone = user.phone, isCustom = true,
                custom = request.spec.copy(referenceImageUrl = imageUrl), imageKey = "bow",
                status = OrderStatus.WAITING, delivery = request.delivery, address = request.address,
                receiveAt = request.receiveAt, createdAt = TimeUtil.now(), note = request.note)
        }
    }

    /** Ảnh nén thành chuỗi data URI (cạnh dài ≤ 900px, ≤ 300 KB) để lưu trong tài liệu Firestore (giới hạn 1 MB). */
    private fun inlinePhoto(uri: Uri): String = runCatching {
        val resolver = FirebaseApp.getInstance().applicationContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 900) sample *= 2
        val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: return ""
        var quality = 80
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, quality, out); bytes = out.toByteArray(); quality -= 15
        } while (bytes.size > 300_000 && quality > 20)
        "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }.getOrDefault("")

    private suspend fun update(orderId: String, fields: Map<String, Any>): Unit {
        db.collection(Col.ORDERS).document(orderId).update(fields).await()
    }

    override suspend fun respondToQuote(orderId: String, accept: Boolean): Result<Unit> = attempt {
        update(orderId, mapOf("status" to (if (accept) OrderStatus.IN_PROGRESS else OrderStatus.CANCELLED).name))
    }

    override suspend fun cancelByCustomer(orderId: String, reason: String): Result<Unit> = attempt {
        update(orderId, mapOf("status" to OrderStatus.CANCELLED.name, "cancelReason" to reason.trim(), "cancelledBy" to "customer"))
    }

    override suspend fun setPaid(orderId: String, depositPaid: Boolean, paid: Boolean): Result<Unit> = attempt {
        update(orderId, mapOf("depositPaid" to (depositPaid || paid), "paid" to paid))
    }

    override suspend fun sendQuote(orderId: String, price: Long, note: String): Result<Unit> = attempt {
        update(orderId, mapOf("status" to OrderStatus.QUOTED.name, "total" to price, "subtotal" to price, "quoteNote" to note.trim()))
    }

    override suspend fun advance(orderId: String): Result<Unit> = attempt {
        val ref = db.collection(Col.ORDERS).document(orderId)
        db.runTransaction { tx ->
            val o = tx.get(ref).toOrder()
            if (o.isCustom && o.status == OrderStatus.WAITING) throw IllegalStateException("Đơn đặt riêng cần gửi báo giá trước")
            val next = o.status.next(o.delivery)
                ?: throw IllegalStateException("Đơn $orderId đang ở trạng thái ${o.status.label}")
            val fields = mutableMapOf<String, Any>("status" to next.name)
            if (next == OrderStatus.DONE) fields["completedAt"] = TimeUtil.now()
            tx.update(ref, fields)
        }.await()
        Unit
    }

    override suspend fun reject(orderId: String, reason: String): Result<Unit> = attempt {
        update(orderId, mapOf("status" to OrderStatus.CANCELLED.name, "quoteNote" to reason.trim(), "cancelReason" to reason.trim(), "cancelledBy" to "shop"))
    }
}
