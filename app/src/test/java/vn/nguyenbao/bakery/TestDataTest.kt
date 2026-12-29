package vn.nguyenbao.bakery

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.demo.DemoCatalogRepository
import vn.nguyenbao.bakery.data.demo.DemoChatHistoryRepository
import vn.nguyenbao.bakery.data.demo.DemoOrderRepository
import vn.nguyenbao.bakery.data.demo.DemoTestDataRepository
import vn.nguyenbao.bakery.data.demo.DemoUserAdminRepository
import vn.nguyenbao.bakery.data.seed.SeedData
import vn.nguyenbao.bakery.data.seed.TestData
import vn.nguyenbao.bakery.domain.model.Category
import vn.nguyenbao.bakery.domain.model.ChatMessage
import vn.nguyenbao.bakery.domain.model.ChatSession
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.OrderStatus

/** Bộ dữ liệu thử đạt số lượng đề cương yêu cầu và tự khớp; quản lý danh mục; lịch sử tư vấn. */
class TestDataTest {
    @Test fun meetsOutlineCounts() {
        assertTrue(SeedData.products.size + TestData.products.size >= 100)
        assertTrue(SeedData.categories.size + TestData.categories.size >= 10)
        assertEquals(50, TestData.orders().size)
    }

    @Test fun idsAreUniqueAndMarkedAsTest() {
        assertEquals(TestData.products.size, TestData.products.map { it.id }.toSet().size)
        assertEquals(TestData.products.size, TestData.products.map { it.name }.toSet().size)
        assertTrue((TestData.products.map { it.id } + TestData.categories.map { it.id } + TestData.customers.map { it.uid }).all { it.startsWith(TestData.PREFIX) })
        assertTrue(TestData.orders().all { Regex("TN[0-9]{3}").matches(it.id) })
        assertTrue(TestData.customers.all { Regex("tn-khach-[0-9]{2}").matches(it.uid) })
    }

    @Test fun referencesAndTotalsAreConsistent() {
        val cats = TestData.categories.map { it.id }.toSet()
        assertTrue(TestData.products.all { it.categoryId in cats && it.ingredients.isNotBlank() && it.name.length <= 45 })
        val products = TestData.products.map { it.id }.toSet()
        val users = TestData.customers.map { it.uid }.toSet()
        TestData.orders().forEach { o ->
            assertTrue(o.userId in users)
            assertTrue(o.lines.all { it.productId in products })
            assertTrue("${o.id} tạo sau khi nhận", o.createdAt < o.receiveAt)
            if (!o.needsQuote) assertEquals(o.lines.sumOf { it.unitPrice * it.quantity } + o.shippingFee, o.total)
        }
    }

    @Test fun ordersCoverEveryStatus() =
        assertEquals(OrderStatus.entries.toSet(), TestData.orders().map { it.status }.toSet())

    @Test fun pickupOrdersSkipDelivering() {
        assertEquals(OrderStatus.DONE, OrderStatus.READY.next(DeliveryMethod.PICKUP))
        assertEquals(OrderStatus.DELIVERING, OrderStatus.READY.next(DeliveryMethod.SHIP))
        assertEquals(null, OrderStatus.QUOTED.next(DeliveryMethod.SHIP))
    }

    @Test fun categoryWithProductsCannotBeDeleted() = runBlocking {
        val r = DemoCatalogRepository()
        assertTrue(r.deleteCategory("kem").isFailure)
        r.saveCategories(listOf(Category("moi", "Danh mục mới", "bow", 9))).getOrThrow()
        assertTrue(r.categories.first().any { it.id == "moi" })
        r.deleteCategory("moi").getOrThrow()
        assertTrue(r.categories.first().none { it.id == "moi" })
    }

    @Test fun chatHistoryIsPerUserAndNewestFirst() = runBlocking {
        val r = DemoChatHistoryRepository()
        fun s(id: String, t: Long) = ChatSession(id, "Hỏi $id", t, t, listOf(ChatMessage(true, "Hỏi $id")))
        r.save("a", s("1", 10)); r.save("a", s("2", 20)); r.save("b", s("3", 30)); r.save("a", s("1", 40))
        assertEquals(listOf("1", "2"), r.sessions("a").first().map { it.id })
        r.delete("a", "1")
        assertEquals(listOf("2"), r.sessions("a").first().map { it.id })
        assertEquals(1, r.sessions("b").first().size)
    }

    @Test fun loadingTwiceDoesNotDuplicateAndClearKeepsRealData() = runBlocking {
        val catalog = DemoCatalogRepository(); val orders = DemoOrderRepository(); val users = DemoUserAdminRepository(emptyList())
        val r = DemoTestDataRepository(catalog, orders, users)
        val before = orders.allOrders().first().map { it.id }
        r.load(); val n = r.load().getOrThrow()
        assertEquals(50, n.orders)
        assertEquals(TestData.products.size, n.products)
        r.clear().getOrThrow()
        assertEquals(SeedData.products.size + SeedData.shopCakes.size, catalog.products.first().size)
        assertEquals(before, orders.allOrders().first().map { it.id })
    }
}
