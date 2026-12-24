package vn.nguyenbao.bakery.data.firebase

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import vn.nguyenbao.bakery.domain.model.Campaign
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.Review
import vn.nguyenbao.bakery.domain.model.Role
import vn.nguyenbao.bakery.domain.model.Shop
import vn.nguyenbao.bakery.domain.model.ShopSettings
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.model.Voucher
import vn.nguyenbao.bakery.domain.repository.CampaignRepository
import vn.nguyenbao.bakery.domain.repository.ReviewRepository
import vn.nguyenbao.bakery.domain.repository.SettingsRepository
import vn.nguyenbao.bakery.domain.repository.UserAdminRepository
import vn.nguyenbao.bakery.util.TimeUtil

internal suspend fun <T> tryRun(block: suspend () -> T): Result<T> =
    try { Result.success(block()) } catch (e: Exception) { Result.failure(e.friendly()) }

/** Cài đặt tiệm ở settings/shop; lắng nghe liên tục để mọi máy nhận cài đặt mới ngay. */
class FirestoreSettingsRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : SettingsRepository {
    private val _settings = MutableStateFlow(ShopSettings())
    override val settings: StateFlow<ShopSettings> = _settings.asStateFlow()

    init {
        db.collection(Col.SETTINGS).document("shop").addSnapshotListener { s, _ ->
            if (s != null && s.exists()) s.toSettings().let { _settings.value = it; Shop.settings = it }
        }
    }

    override suspend fun save(s: ShopSettings): Result<Unit> = tryRun {
        db.collection(Col.SETTINGS).document("shop").set(s.toMap()).await(); Unit
    }
}

class FirestoreUserAdminRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : UserAdminRepository {
    override fun allUsers(): Flow<List<UserProfile>> = callbackFlow {
        val reg = db.collection(Col.USERS).limit(500).addSnapshotListener { s, _ -> if (s != null) trySend(s.documents.map { it.toUser() }) }
        awaitClose { reg.remove() }
    }
    override suspend fun setBlocked(uid: String, blocked: Boolean) = tryRun {
        db.collection(Col.USERS).document(uid).update("blocked", blocked).await(); Unit
    }
    override suspend fun setRole(uid: String, role: Role) = tryRun {
        db.collection(Col.USERS).document(uid).update("role", role.name).await(); Unit
    }
}

class FirestoreReviewRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : ReviewRepository {
    private val col get() = db.collection(Col.REVIEWS)

    override fun forProduct(productId: String): Flow<List<Review>> = callbackFlow {
        val reg = col.whereArrayContains("productIds", productId).limit(50).addSnapshotListener { s, _ ->
            if (s != null) trySend(s.documents.map { it.toReview() }.filterNot { it.hidden }.sortedByDescending { it.createdAt })
        }
        awaitClose { reg.remove() }
    }
    override fun reviewedBy(uid: String): Flow<Set<String>> = callbackFlow {
        val reg = col.whereEqualTo("userId", uid).addSnapshotListener { s, _ -> if (s != null) trySend(s.documents.map { it.id }.toSet()) }
        awaitClose { reg.remove() }
    }
    override fun all(): Flow<List<Review>> = callbackFlow {
        val reg = col.limit(300).addSnapshotListener { s, _ -> if (s != null) trySend(s.documents.map { it.toReview() }.sortedByDescending { it.createdAt }) }
        awaitClose { reg.remove() }
    }
    override suspend fun submit(order: Order, user: UserProfile, stars: Int, comment: String) = tryRun {
        val r = Review(order.id, user.uid, user.shortName.ifBlank { "Khách" }, stars.coerceIn(1, 5), comment.trim().take(300),
            order.lines.map { it.productId }.distinct(), TimeUtil.now())
        col.document(order.id).set(r.toMap()).await(); Unit
    }
    override suspend fun setHidden(orderId: String, hidden: Boolean) = tryRun {
        col.document(orderId).update("hidden", hidden).await(); Unit
    }
}

class FirestoreCampaignRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : CampaignRepository {
    private val col get() = db.collection(Col.CAMPAIGNS)

    override fun all(): Flow<List<Campaign>> = callbackFlow {
        val reg = col.addSnapshotListener { s, _ -> if (s != null) trySend(s.documents.map { it.toCampaign() }.sortedBy { it.code }) }
        awaitClose { reg.remove() }
    }
    override suspend fun save(c: Campaign) = tryRun {
        col.document(c.code.trim().uppercase()).set(c.toMap(), SetOptions.merge()).await(); Unit
    }
    override suspend fun delete(code: String) = tryRun { col.document(code).delete().await(); Unit }
    override suspend fun redeem(code: String, now: Long): Result<Voucher> = tryRun {
        val snap = col.document(code.trim().uppercase()).get().await()
        val c = if (snap.exists()) snap.toCampaign() else error("Mã này không đúng, bạn kiểm tra lại giúp tiệm.")
        if (!c.active || c.expiresAt in 1 until now) error("Mã này đã hết hạn.")
        c.toVoucher()
    }
}
