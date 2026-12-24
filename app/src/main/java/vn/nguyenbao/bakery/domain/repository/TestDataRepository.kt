package vn.nguyenbao.bakery.domain.repository

data class TestDataCount(val products: Int, val categories: Int, val orders: Int, val customers: Int) {
    val any get() = products + categories + orders + customers > 0
}

/**
 * Bộ dữ liệu thử nghiệm (đề cương mục 4.2: từ 100 bánh, 10 danh mục, 50 đơn).
 * Mọi bản ghi thử có mã riêng ("tn-…" hoặc "TN…") nên gỡ được sạch mà không đụng dữ liệu thật.
 */
interface TestDataRepository {
    suspend fun count(): Result<TestDataCount>
    suspend fun load(): Result<TestDataCount>
    suspend fun clear(): Result<Unit>
}
