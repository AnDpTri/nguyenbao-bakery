package vn.nguyenbao.bakery

import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.LogType
import vn.nguyenbao.bakery.domain.model.LogEntry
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

    private fun said(side: Side, type: LogType, text: String = "", amount: Long = 0) = LogEntry(1, type, side, "x", "X", text, amount)

    @Test fun newLogLineFromOtherSideIsAnnouncedOnce() {
        val a = o("DH1", OrderStatus.CONFIRMED)
        val b = a.copy(log = listOf(said(Side.SHOP, LogType.MONEY_IN, amount = 90_000)), received = 90_000)
        val prev = mapOf("DH1" to OrderNotices.mark(a))
        assertEquals(listOf("log-DH1-1"), OrderNotices.diff(prev, listOf(b), forStaff = false).map { it.key })
        assertTrue(OrderNotices.diff(prev, listOf(b), forStaff = true).isEmpty())                       // tiệm không báo cho chính mình
        assertTrue(OrderNotices.diff(mapOf("DH1" to OrderNotices.mark(b)), listOf(b), forStaff = false).isEmpty())
    }

    @Test fun staffHearsTransferAndAcceptedQuote() {
        val q = o("YC1", OrderStatus.QUOTED)
        assertEquals("accepted-YC1", OrderNotices.diff(mapOf("YC1" to OrderNotices.mark(q)), listOf(q.copy(status = OrderStatus.AWAITING_DEPOSIT)), forStaff = true).single().key)
        val d = o("DH2", OrderStatus.AWAITING_DEPOSIT)
        val n = OrderNotices.diff(mapOf("DH2" to OrderNotices.mark(d)), listOf(d.copy(log = listOf(said(Side.CUSTOMER, LogType.TRANSFER_REPORTED, amount = 90_000)))), forStaff = true)
        assertTrue(n.single().title.contains("90.000"))
    }
}
