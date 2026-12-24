package vn.nguyenbao.bakery.domain.repository

import kotlinx.coroutines.flow.Flow
import vn.nguyenbao.bakery.domain.model.ChatSession

/** Lịch sử tư vấn: mỗi khách chỉ đọc và ghi được các cuộc trò chuyện của mình. */
interface ChatHistoryRepository {
    /** Các cuộc trò chuyện gần đây, mới nhất trước */
    fun sessions(userId: String): Flow<List<ChatSession>>
    suspend fun save(userId: String, session: ChatSession): Result<Unit>
    suspend fun delete(userId: String, sessionId: String): Result<Unit>
}
