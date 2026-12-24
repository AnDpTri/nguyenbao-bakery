package vn.nguyenbao.bakery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.notify.OrderNotices
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderStatus

class OrderNoticesTest {
    private fun o(id: String, s: OrderStatus, by: String = "", total: Long = 300_000) =
        Order(id, "u1", "Lan", status = s, total = total, cancelledBy = by)

    @Test fun firstRunIsSilent() {
        assertTrue(OrderNotices.diff(emptyMap(), listOf(o("DH1", OrderStatus.QUOTED)), forStaff = false, firstRun = true).isEmpty())
    }

    @Test fun customerHearsQuoteAndReady() {
        val prev = mapOf("YC1" to "WAITING", "DH2" to "IN_PROGRESS")
        val n = OrderNotices.diff(prev, listOf(o("YC1", OrderStatus.QUOTED), o("DH2", OrderStatus.READY)), forStaff = false)
        assertEquals(listOf("quote-YC1", "ready-DH2"), n.map { it.key })
    }

    @Test fun customerNotToldAboutOwnCancel() {
        val n = OrderNotices.diff(mapOf("DH1" to "WAITING"), listOf(o("DH1", OrderStatus.CANCELLED, "customer")), forStaff = false)
        assertTrue(n.isEmpty())
    }

    @Test fun staffHearsNewOrderAndCustomerCancel() {
        val prev = mapOf("DH1" to "WAITING")
        val n = OrderNotices.diff(prev, listOf(o("DH1", OrderStatus.CANCELLED, "customer"), o("DH2", OrderStatus.WAITING)), forStaff = true)
        assertEquals(setOf("cancel-DH1", "new-DH2"), n.map { it.key }.toSet())
    }

    @Test fun staffNewOrderWhenNothingBefore() {
        val n = OrderNotices.diff(emptyMap(), listOf(o("DH9", OrderStatus.WAITING)), forStaff = true)
        assertEquals(listOf("new-DH9"), n.map { it.key })
    }
}
