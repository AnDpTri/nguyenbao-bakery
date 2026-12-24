package vn.nguyenbao.bakery.data.firebase

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import vn.nguyenbao.bakery.domain.model.ChatSession
import vn.nguyenbao.bakery.domain.repository.ChatHistoryRepository

/** Lịch sử tư vấn ở chats/{uid}/sessions/{id}. */
class FirestoreChatHistoryRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : ChatHistoryRepository {
    private fun col(uid: String) = db.collection(Col.CHATS).document(uid).collection(Col.SESSIONS)

    override fun sessions(userId: String): Flow<List<ChatSession>> = callbackFlow {
        val reg = col(userId).orderBy("updatedAt", Query.Direction.DESCENDING).limit(30).addSnapshotListener { s, _ ->
            if (s != null) trySend(s.documents.map { it.toChatSession() })
        }
        awaitClose { reg.remove() }
    }

    override suspend fun save(userId: String, session: ChatSession): Result<Unit> = tryRun {
        col(userId).document(session.id).set(session.toMap()).await(); Unit
    }

    override suspend fun delete(userId: String, sessionId: String): Result<Unit> = tryRun {
        col(userId).document(sessionId).delete().await(); Unit
    }
}
