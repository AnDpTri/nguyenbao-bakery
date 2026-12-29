package vn.nguyenbao.bakery.data.firebase

import vn.nguyenbao.bakery.domain.model.orderFromContact
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Contact
import vn.nguyenbao.bakery.domain.repository.toOrder
import vn.nguyenbao.bakery.data.notify.Push
import com.google.firebase.firestore.FieldValue
import vn.nguyenbao.bakery.domain.model.Actor
import vn.nguyenbao.bakery.domain.model.OrderAction
import vn.nguyenbao.bakery.domain.model.OrderFlow
import vn.nguyenbao.bakery.domain.model.Policies
import vn.nguyenbao.bakery.domain.model.ProductEdit
import vn.nguyenbao.bakery.domain.model.ProductPrivate
import vn.nguyenbao.bakery.domain.model.ProductRules
import vn.nguyenbao.bakery.domain.model.ProductStatus
import vn.nguyenbao.bakery.domain.model.placedEntry

import com.google.firebase.firestore.Source
import vn.nguyenbao.bakery.domain.model.SavedAddress

import com.google.firebase.auth.GoogleAuthProvider

import com.google.firebase.auth.FirebaseUser
import com.google.firebase.messaging.FirebaseMessaging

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

internal inline fun <T> attempt(block: () -> T): Result<T> =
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
            val demo = DemoLogin.role
            if (demo != null && fu.isAnonymous) { _current.value = DemoLogin.profile(demo, fu.uid); _restoring.value = false; return@addAuthStateListener }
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
                "address" to "", "role" to Role.CUSTOMER.name, "createdAt" to TimeUtil.now(),
                "termsVersion" to Policies.VERSION, "termsAt" to TimeUtil.now()),
        ).await()
        profile.also { _current.value = it }
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> = attempt {
        auth.setLanguageCode("vi"); auth.sendPasswordResetEmail(email.trim()).await(); Unit
    }

    override suspend fun updateProfile(name: String, phone: String, address: String): Result<Unit> = attempt {
        val uid = ownUid()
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

    override suspend fun signInDemo(role: Role): Result<UserProfile> = attempt {
        DemoLogin.role = role
        try { DemoLogin.profile(role, auth.signInAnonymously().await().user!!.uid).also { _current.value = it } }
        catch (e: Exception) { DemoLogin.role = null; throw e }
    }

    /** Tài khoản dùng thử là của chung, không sửa hồ sơ được */
    private fun ownUid(): String {
        if (_current.value?.isDemo == true) error("Đang dùng thử nên không sửa được hồ sơ.")
        return auth.currentUser?.uid ?: error("Bạn chưa đăng nhập.")
    }

    override suspend fun signInAsGuest(): Result<UserProfile> = attempt {
        DemoLogin.role = null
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
        val uid = ownUid()
        db.collection(Col.USERS).document(uid).set(mapOf("addresses" to list.map { it.toMap() }), SetOptions.merge()).await()
        Unit
    }

    override suspend fun setRemindOk(ok: Boolean): Result<Unit> = attempt {
        val uid = ownUid()
        db.collection(Col.USERS).document(uid).update("remindOk", ok).await(); Unit
    }

    /** Tạo hồ sơ Firestore lần đầu đăng nhập bằng Google/Facebook/khách; đã có thì cập nhật cờ khách. */
    private suspend fun ensureProfile(fu: FirebaseUser, fromGuest: Boolean = false): UserProfile {
        val ref = db.collection(Col.USERS).document(fu.uid)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(mapOf("name" to (fu.displayName ?: if (fu.isAnonymous) "Khách" else ""), "email" to fu.email.orEmpty(),
                "phone" to fu.phoneNumber.orEmpty(), "address" to "", "role" to Role.CUSTOMER.name,
                "isGuest" to fu.isAnonymous, "createdAt" to TimeUtil.now(),
                "termsVersion" to Policies.VERSION, "termsAt" to TimeUtil.now())).await()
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
        ownUid(); val fu = auth.currentUser!!
        // Dữ liệu phải xoá khi còn đăng nhập (xoá tài khoản xong thì luật Firestore không cho xoá nữa).
        // Firebase chỉ cho xoá tài khoản khi vừa đăng nhập, nên kiểm tra trước để không xoá dở dang.
        val relogin = "Vì an toàn, bạn đăng xuất rồi đăng nhập lại, sau đó xoá tài khoản ngay."
        if (TimeUtil.now() - (fu.metadata?.lastSignInTimestamp ?: 0) > 4 * 60_000) error(relogin)
        val userRef = db.collection(Col.USERS).document(fu.uid)
        val profile = userRef.get().await().data
        if (profile?.get("blocked") == true) error("Tài khoản đang bị tiệm tạm chặn. Bạn liên hệ tiệm để được xoá.")
        val chats = db.collection(Col.CHATS).document(fu.uid).collection(Col.SESSIONS)
        chats.get().await().documents.forEach { it.reference.delete().await() }
        profileListener?.remove(); profileListener = null
        // Hồ sơ, ví ưu đãi và cuộc nhắn với tiệm phải xoá cùng một lần: luật không cho xoá riêng cuộc nhắn
        db.batch().delete(db.collection("promos").document(fu.uid)).delete(db.collection("contacts").document(fu.uid)).delete(userRef).commit().await()
        try { fu.delete().await() } catch (e: Exception) {
            if (profile != null) runCatching { userRef.set(profile).await() } // chưa xoá được tài khoản thì trả lại hồ sơ
            if (e is com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) error(relogin) else throw e
        }
        Unit
    }

    override val hasPassword: Boolean
        get() = auth.currentUser?.providerData.orEmpty().any { it.providerId == EmailAuthProvider.PROVIDER_ID }

    override val emailVerified: Boolean get() = auth.currentUser?.isEmailVerified == true

    override suspend fun sendEmailVerification(): Result<Unit> = attempt {
        val fu = auth.currentUser ?: error("Bạn chưa đăng nhập.")
        fu.reload().await()
        if (!fu.isEmailVerified) { auth.setLanguageCode("vi"); fu.sendEmailVerification().await() }
        Unit
    }

    override suspend fun changePassword(current: String, new: String): Result<Unit> = attempt {
        val fu = auth.currentUser ?: error("Bạn chưa đăng nhập.")
        val email = fu.email ?: error("Tài khoản này không dùng mật khẩu.")
        try { fu.reauthenticate(EmailAuthProvider.getCredential(email, current)).await() }
        catch (e: FirebaseAuthInvalidCredentialsException) { error("Mật khẩu hiện tại chưa đúng.") }
        fu.updatePassword(new).await()
        Unit
    }

    override fun signOut() {
        // Gỡ máy này khỏi danh sách nhận thông báo của tài khoản, phải làm trước khi mất quyền ghi
        FirebaseMessaging.getInstance().deleteToken()
        auth.signOut()
        DemoLogin.role = null
    }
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
            if (s != null) trySend(s.documents.map { it.toProduct() }.sortedBy { it.name })
        }
        awaitClose { reg.remove() }
    }

    override val privates: Flow<Map<String, ProductPrivate>> = callbackFlow {
        val reg = db.collection(Col.PRODUCT_PRIVATE).addSnapshotListener { s, _ ->
            if (s != null) trySend(s.documents.associate { it.id to it.toProductPrivate() })
        }
        awaitClose { reg.remove() }
    }

    override suspend fun saveProducts(edits: List<ProductEdit>, by: UserProfile, reason: String): Result<Unit> = attempt {
        val now = TimeUtil.now()
        // Mỗi món 2 lần ghi, một lô Firestore tối đa 500 lần ghi
        edits.chunked(200).forEach { part ->
            val batch = db.batch()
            part.forEach { e ->
                batch.set(db.collection(Col.PRODUCTS).document(e.after.id), e.after.copy(updatedAt = now).toMap())
                val changes = ProductRules.changes(e, by.name.ifBlank { "Quản trị" }, now, reason).map { it.toMap() }
                val fields = mutableMapOf<String, Any>("cost" to e.costAfter, "note" to e.noteAfter)
                if (changes.isNotEmpty()) fields["history"] = FieldValue.arrayUnion(*changes.toTypedArray())
                batch.set(db.collection(Col.PRODUCT_PRIVATE).document(e.after.id), fields, SetOptions.merge())
            }
            batch.commit().await()
        }
    }

    override suspend fun deleteProduct(product: Product): Result<Unit> = attempt {
        if (product.status != ProductStatus.DRAFT) error("Chỉ xoá được bản nháp. Hãy chuyển món sang Ngừng bán.")
        val batch = db.batch()
        batch.delete(db.collection(Col.PRODUCTS).document(product.id))
        batch.delete(db.collection(Col.PRODUCT_PRIVATE).document(product.id))
        batch.commit().await(); Unit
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

    override fun allOrders(): Flow<List<Order>> = if (DemoLogin.role != null) ordersOf(DemoLogin.CUSTOMER) else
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
        }.await().also(Push::order)
    }

    override suspend fun openFromContact(by: UserProfile, contact: Contact, cake: Product?, delivery: DeliveryMethod, quote: OrderAction.SendQuote): Result<String> = attempt {
        val who = Actor.of(by)
        // Thử phiếu trước khi tạo đơn, để phiếu sai không để lại đơn trống
        OrderFlow.apply(orderFromContact("DH", contact, cake, delivery, who, TimeUtil.now()).getOrThrow(), quote, who, TimeUtil.now()).getOrThrow()
        val id = create("DH", "nextOrder") { id -> orderFromContact(id, contact, cake, delivery, who, TimeUtil.now()).getOrThrow() }
        act(id, by, quote).getOrThrow()
        id
    }

    override suspend fun placeOrder(user: UserProfile, order: NewOrder): Result<String> = attempt {
        create("DH", "nextOrder") { id -> order.toOrder(id, user, TimeUtil.now()) }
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
        val aiUrl = request.aiImage?.let { jpegUri(it, 200_000) }.orEmpty()
        create("YC0", "nextCustom") { id -> request.toOrder(id, user, TimeUtil.now(), imageUrl, aiUrl) }
    }

    /** Nén JPEG tới dưới [max] byte rồi thành chuỗi data URI. */
    private fun jpegUri(src: Bitmap, max: Int): String {
        val bmp = if (maxOf(src.width, src.height) <= 900) src else (900f / maxOf(src.width, src.height)).let { Bitmap.createScaledBitmap(src, (src.width * it).toInt(), (src.height * it).toInt(), true) }
        var quality = 80
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, quality, out); bytes = out.toByteArray(); quality -= 15
        } while (bytes.size > max && quality > 20)
        return "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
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
        jpegUri(bmp, 300_000)
    }.getOrDefault("")

    /** Đọc đơn, áp quy tắc rồi ghi phần thay đổi trong cùng transaction, nên hai bên bấm cùng lúc cũng không đè nhau. */
    override suspend fun act(orderId: String, by: UserProfile, action: OrderAction): Result<Unit> = attempt {
        val ref = db.collection(Col.ORDERS).document(orderId)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (!snap.exists()) throw IllegalStateException("Không tìm thấy đơn $orderId")
            val before = snap.toOrder()
            val after = OrderFlow.apply(before, action, Actor.of(by), TimeUtil.now()).getOrThrow()
            val old = before.toMap()
            tx.update(ref, after.toMap().filter { (k, v) -> old[k] != v })
        }.await()
        Push.order(orderId)
    }
}
