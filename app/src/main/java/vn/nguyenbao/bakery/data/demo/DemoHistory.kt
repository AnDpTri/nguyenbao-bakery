package vn.nguyenbao.bakery.data.demo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import vn.nguyenbao.bakery.domain.model.ChatSession
import vn.nguyenbao.bakery.domain.repository.ChatHistoryRepository
import vn.nguyenbao.bakery.domain.repository.TestDataCount
import vn.nguyenbao.bakery.domain.repository.TestDataRepository

/** Lịch sử tư vấn trong bộ nhớ (chế độ demo). */
class DemoChatHistoryRepository : ChatHistoryRepository {
    private val all = MutableStateFlow<Map<String, List<ChatSession>>>(emptyMap())
    override fun sessions(userId: String): Flow<List<ChatSession>> =
        all.map { m -> m[userId].orEmpty().sortedByDescending { it.updatedAt } }
    override suspend fun save(userId: String, session: ChatSession): Result<Unit> {
        all.update { m -> m + (userId to (m[userId].orEmpty().filterNot { it.id == session.id } + session)) }
        return Result.success(Unit)
    }
    override suspend fun delete(userId: String, sessionId: String): Result<Unit> {
        all.update { m -> m + (userId to m[userId].orEmpty().filterNot { it.id == sessionId }) }
        return Result.success(Unit)
    }
}

/** Nạp/gỡ bộ dữ liệu thử vào bộ nhớ: đóng app là mất. */
class DemoTestDataRepository(private val catalog: DemoCatalogRepository, private val orders: DemoOrderRepository,
                             private val users: DemoUserAdminRepository) : TestDataRepository {
    override suspend fun count(): Result<TestDataCount> {
        val (p, c) = catalog.testCount()
        return Result.success(TestDataCount(p, c, orders.testCount(), users.testCount()))
    }
    private fun set(on: Boolean) { catalog.setTestData(on); orders.setTestData(on); users.setTestData(on) }
    override suspend fun load(): Result<TestDataCount> { set(true); return count() }
    override suspend fun clear(): Result<Unit> { set(false); return Result.success(Unit) }
}
