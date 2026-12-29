package vn.nguyenbao.bakery.data.firebase

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import vn.nguyenbao.bakery.data.notify.Push
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import vn.nguyenbao.bakery.domain.model.Contact
import vn.nguyenbao.bakery.domain.model.ContactFlow
import vn.nguyenbao.bakery.domain.model.ContactMessage
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.repository.ContactRepository
import vn.nguyenbao.bakery.util.TimeUtil

/** contacts/{uid của khách}: khách và nhân viên cùng đọc; lời đã nói chỉ được thêm, không sửa, không xoá. */
class FirestoreContactRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : ContactRepository {
    private val col get() = db.collection("contacts")

    override fun of(uid: String): Flow<Contact?> = callbackFlow {
        val reg = col.document(uid).addSnapshotListener { s, _ -> if (s != null) trySend(if (s.exists()) s.toContact() else null) }
        awaitClose { reg.remove() }
    }

    override fun all(): Flow<List<Contact>> = if (DemoLogin.role != null) of(DemoLogin.CUSTOMER).map { listOfNotNull(it) } else callbackFlow {
        val reg = col.orderBy("updatedAt", Query.Direction.DESCENDING).limit(100).addSnapshotListener { s, _ -> if (s != null) trySend(s.documents.map { it.toContact() }) }
        awaitClose { reg.remove() }
    }

    override suspend fun send(by: UserProfile, customerUid: String, text: String, aiPart: String, invite: Boolean, product: String, order: String): Result<Unit> = attempt {
        val ref = col.document(customerUid)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val next = ContactFlow.send(if (snap.exists()) snap.toContact() else null, by, customerUid, text, TimeUtil.now(), aiPart, invite, product, order).getOrThrow()
            tx.set(ref, next.toMap())
            Unit
        }.await()
        Push.contact(customerUid)
    }

    override suspend fun close(by: UserProfile, customerUid: String): Result<Unit> = attempt { col.document(customerUid).update("open", false).await(); Unit }
}

private fun Contact.toMap(): Map<String, Any> = mapOf("name" to name, "phone" to phone, "open" to open, "aiPart" to aiPart, "updatedAt" to updatedAt,
    "messages" to messages.map { mapOf("at" to it.at, "side" to it.side.key, "uid" to it.uid, "name" to it.name, "text" to it.text, "invite" to it.invite, "product" to it.product, "order" to it.order) })

fun DocumentSnapshot.toContact() = Contact(id, getString("name").orEmpty(), getString("phone").orEmpty(), getBoolean("open") ?: false, getString("aiPart").orEmpty(),
    (get("messages") as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }.map { m ->
        ContactMessage((m["at"] as? Number)?.toLong() ?: 0, if (m["side"] == Side.SHOP.key) Side.SHOP else Side.CUSTOMER,
            m["uid"] as? String ?: "", m["name"] as? String ?: "", m["text"] as? String ?: "", m["invite"] == true, m["product"] as? String ?: "", m["order"] as? String ?: "")
    })
