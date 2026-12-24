package vn.nguyenbao.bakery.data.firebase

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import vn.nguyenbao.bakery.data.seed.TestData
import vn.nguyenbao.bakery.domain.repository.TestDataCount
import vn.nguyenbao.bakery.domain.repository.TestDataRepository
import vn.nguyenbao.bakery.util.TimeUtil

/** Nạp và gỡ bộ dữ liệu thử nghiệm trên Firestore (luật chỉ cho quản trị). */
class FirestoreTestDataRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : TestDataRepository {
    /** Các tài liệu có mã bắt đầu bằng [prefix]; hỏi thẳng máy chủ để số đếm luôn đúng. */
    private suspend fun ids(col: String, prefix: String): List<DocumentReference> =
        db.collection(col).whereGreaterThanOrEqualTo(FieldPath.documentId(), prefix)
            .whereLessThan(FieldPath.documentId(), prefix + "\uf8ff").get(Source.SERVER).await().documents.map { it.reference }

    private suspend fun all() = listOf(
        ids(Col.PRODUCTS, TestData.PREFIX), ids(Col.CATEGORIES, TestData.PREFIX),
        ids(Col.ORDERS, TestData.ORDER_PREFIX), ids(Col.USERS, TestData.PREFIX),
    )

    override suspend fun count(): Result<TestDataCount> = tryRun {
        all().let { (p, c, o, u) -> TestDataCount(p.size, c.size, o.size, u.size) }
    }

    override suspend fun load(): Result<TestDataCount> = tryRun {
        val docs: List<Pair<DocumentReference, Map<String, Any>>> =
            TestData.categories.map { db.collection(Col.CATEGORIES).document(it.id) to it.toMap() } +
            TestData.products.map { db.collection(Col.PRODUCTS).document(it.id) to it.toMap() } +
            TestData.customers.map {
                db.collection(Col.USERS).document(it.uid) to mapOf("name" to it.name, "email" to it.email, "phone" to it.phone,
                    "address" to it.address, "role" to it.role.name, "createdAt" to TimeUtil.now(), "isTest" to true)
            } +
            TestData.orders().map { db.collection(Col.ORDERS).document(it.id) to (it.toMap() + ("isTest" to true)) }
        docs.chunked(100).forEach { part -> db.batch().apply { part.forEach { (ref, data) -> set(ref, data) } }.commit().await() }
        count().getOrThrow()
    }

    override suspend fun clear(): Result<Unit> = tryRun {
        all().flatten().chunked(100).forEach { part -> db.batch().apply { part.forEach { delete(it) } }.commit().await() }
    }
}
