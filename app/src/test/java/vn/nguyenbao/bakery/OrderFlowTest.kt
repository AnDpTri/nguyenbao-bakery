package vn.nguyenbao.bakery

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.demo.DemoOrderRepository
import vn.nguyenbao.bakery.domain.model.CustomSpec
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.OrderLine
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.PaymentMethod
import vn.nguyenbao.bakery.domain.repository.NewCustomRequest
import vn.nguyenbao.bakery.domain.repository.NewOrder
import vn.nguyenbao.bakery.data.seed.SeedData

/** Kiểm thử luồng trạng thái đơn hàng và đơn đặt riêng (báo giá → chấp nhận). */
class OrderFlowTest {
    private val lan = SeedData.demoCustomer

    private fun repo() = DemoOrderRepository()

    @Test fun placeOrderThenAdvanceToDone() = runBlocking {
        val r = repo()
        val id = r.placeOrder(lan, NewOrder(listOf(OrderLine("tiramisu", "Tiramisu", "miếng", 2, 65_000)), 130_000, 20_000,
            DeliveryMethod.SHIP, "Địa chỉ", PaymentMethod.COD, 0, "", "tiramisu")).getOrThrow()
        assertEquals("DH${SeedData.NEXT_ORDER_NUMBER}", id)
        fun status() = runBlocking { r.allOrders().first().first { it.id == id } }
        assertEquals(150_000, status().total)
        listOf(OrderStatus.IN_PROGRESS, OrderStatus.READY, OrderStatus.DELIVERING, OrderStatus.DONE).forEach { expected ->
            r.advance(id).getOrThrow(); assertEquals(expected, status().status)
        }
        assertTrue(status().completedAt > 0)
        assertTrue(r.advance(id).isFailure) // đã hoàn thành thì không chuyển tiếp nữa
    }

    @Test fun customRequestNeedsQuoteBeforeWork() = runBlocking {
        val r = repo()
        val id = r.submitCustomRequest(lan, NewCustomRequest(CustomSpec("18cm", "1 tầng", "Vani", "Kem tươi", "Hồng phấn", "Chúc mừng", "400–600k"),
            DeliveryMethod.PICKUP, "", 0, "")).getOrThrow()
        assertTrue(id.startsWith("YC0"))
        assertTrue(r.advance(id).isFailure)               // chưa báo giá thì chưa làm
        assertTrue(r.respondToQuote(id, true).isFailure)  // chưa có giá thì chưa chấp nhận được
        r.sendQuote(id, 450_000, "Tặng nến").getOrThrow()
        r.respondToQuote(id, true).getOrThrow()
        val o = r.ordersOf(lan.uid).first().first { it.id == id }
        assertEquals(OrderStatus.IN_PROGRESS, o.status)
        assertEquals(450_000, o.total)
        assertEquals(135_000, o.deposit)
    }

    @Test fun customerCanOnlyCancelWaitingOrders() = runBlocking {
        val r = repo()
        assertTrue(r.cancelByCustomer("DH1024").isFailure) // đang làm
        r.cancelByCustomer("DH1031").getOrThrow()          // chờ xác nhận
        assertEquals(OrderStatus.CANCELLED, r.allOrders().first().first { it.id == "DH1031" }.status)
    }

    @Test fun customersSeeOnlyTheirOwnOrders() = runBlocking {
        assertTrue(repo().ordersOf(lan.uid).first().all { it.userId == lan.uid })
    }
}
