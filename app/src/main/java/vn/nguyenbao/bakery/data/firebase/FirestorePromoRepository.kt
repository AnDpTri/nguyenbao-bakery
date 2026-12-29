package vn.nguyenbao.bakery.data.firebase

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import vn.nguyenbao.bakery.domain.model.PromoProfile
import vn.nguyenbao.bakery.domain.model.Promos
import vn.nguyenbao.bakery.domain.model.ReferralCredit
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.model.Voucher
import vn.nguyenbao.bakery.domain.model.VoucherKind
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.PromoRepository
import vn.nguyenbao.bakery.domain.repository.afterUse
import vn.nguyenbao.bakery.domain.repository.referralWelcome

/**
 * Ưu đãi lưu ở Firestore:
 *  - promos/{uid}: ví voucher, ngày đã mở Lịch Mùa Vọng, ngày sinh, mã người giới thiệu, phần thưởng đã dùng.
 *  - referralCredits/{uid bạn mới}: bạn mới đặt đơn đầu → người giới thiệu nhận voucher.
 */
class FirestorePromoRepository(
    private val auth: AuthRepository,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : PromoRepository {
    private val _profile = MutableStateFlow(PromoProfile())
    override val profile: StateFlow<PromoProfile> = _profile.asStateFlow()
    private val _credits = MutableStateFlow<List<ReferralCredit>>(emptyList())
    override val credits: StateFlow<List<ReferralCredit>> = _credits.asStateFlow()
    private var listeners = listOf<ListenerRegistration>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    init {
        scope.launch {
            auth.currentUser.map { it?.uid }.distinctUntilChanged().collect { uid ->
                listeners.forEach { it.remove() }; listeners = emptyList()
                _profile.value = PromoProfile(); _credits.value = emptyList()
                if (uid == null) return@collect
                listeners = listOf(
                    doc(uid).addSnapshotListener { s, _ -> if (s != null) _profile.value = parse(s.data.orEmpty()) },
                    db.collection("referralCredits").whereEqualTo("referrerCode", Promos.referralCode(uid))
                        .addSnapshotListener { q, _ ->
                            _credits.value = q?.documents?.map { ReferralCredit(it.id, it.getString("friendName").orEmpty()) }.orEmpty()
                        },
                )
            }
        }
    }

    private fun uid() = auth.currentUser.value?.uid ?: error("Bạn cần đăng nhập.")
    private fun doc(uid: String) = db.collection("promos").document(uid)

    private suspend fun save(p: PromoProfile) = doc(uid()).set(encode(p), SetOptions.merge()).await()

    private suspend fun attempt(block: suspend () -> Unit): Result<Unit> = try { block(); Result.success(Unit) }
        catch (e: Exception) { Result.failure(IllegalStateException(e.message ?: "Không lưu được ưu đãi.")) }

    override suspend fun claim(v: Voucher) = attempt {
        val p = _profile.value
        if (p.vouchers.none { it.id == v.id }) save(p.copy(vouchers = p.vouchers + v))
    }

    override suspend fun openAdvent(day: Int, gift: Voucher) = attempt {
        val p = _profile.value
        if (day !in p.adventOpened) save(p.copy(adventOpened = p.adventOpened + day, vouchers = p.vouchers + gift))
    }

    override suspend fun setBirthday(ddMM: String) = attempt { save(_profile.value.copy(birthday = ddMM)) }

    override suspend fun applyReferral(code: String, myCode: String): Result<Unit> {
        val c = code.trim().uppercase()
        if (!Promos.isValidReferral(c) || c == myCode) return Result.failure(IllegalArgumentException("Mã giới thiệu không hợp lệ."))
        if (_profile.value.referredBy.isNotBlank()) return Result.failure(IllegalStateException("Bạn đã nhập mã giới thiệu rồi."))
        return attempt { val p = _profile.value; save(p.copy(referredBy = c, vouchers = p.vouchers + referralWelcome(c))) }
    }

    override suspend fun markUsed(v: Voucher, year: Int) = attempt { save(_profile.value.afterUse(v, year)) }

    override suspend fun recordFirstOrder(user: UserProfile, orderId: String) = attempt {
        val ref = _profile.value.referredBy
        if (ref.isNotBlank()) db.collection("referralCredits").document(user.uid)
            .set(mapOf("referrerCode" to ref, "friendName" to user.shortName, "orderId" to orderId, "createdAt" to FieldValue.serverTimestamp())).await()
    }

    private fun encode(p: PromoProfile): Map<String, Any> = mapOf(
        "vouchers" to p.vouchers.map { v ->
            mapOf("id" to v.id, "title" to v.title, "detail" to v.detail, "kind" to v.kind.name, "value" to v.value, "maxOff" to v.maxOff,
                "minOrder" to v.minOrder, "expiresAt" to v.expiresAt, "source" to v.source, "used" to v.used)
        },
        "adventOpened" to p.adventOpened.sorted(),
        "birthday" to p.birthday, "birthdayUsedYear" to p.birthdayUsedYear, "referredBy" to p.referredBy,
        "stampRewardsUsed" to p.stampRewardsUsed, "referralRewardsUsed" to p.referralRewardsUsed.toList(),
    )

    @Suppress("UNCHECKED_CAST")
    private fun parse(m: Map<String, Any?>): PromoProfile {
        fun num(x: Any?) = (x as? Number)?.toLong() ?: 0L
        val vouchers = (m["vouchers"] as? List<Map<String, Any?>>).orEmpty().map { v ->
            Voucher(v["id"] as? String ?: "", v["title"] as? String ?: "", v["detail"] as? String ?: "",
                runCatching { VoucherKind.valueOf(v["kind"] as String) }.getOrDefault(VoucherKind.AMOUNT),
                num(v["value"]), num(v["maxOff"]), num(v["minOrder"]), num(v["expiresAt"]), v["source"] as? String ?: "", v["used"] as? Boolean ?: false)
        }
        return PromoProfile(
            vouchers = vouchers,
            adventOpened = (m["adventOpened"] as? List<Any?>).orEmpty().map { num(it).toInt() }.toSet(),
            birthday = m["birthday"] as? String ?: "",
            birthdayUsedYear = num(m["birthdayUsedYear"]).toInt(),
            referredBy = m["referredBy"] as? String ?: "",
            stampRewardsUsed = num(m["stampRewardsUsed"]).toInt(),
            referralRewardsUsed = (m["referralRewardsUsed"] as? List<String>).orEmpty().toSet(),
        )
    }
}
