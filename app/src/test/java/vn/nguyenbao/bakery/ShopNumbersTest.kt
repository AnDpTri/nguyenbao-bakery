package vn.nguyenbao.bakery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.seed.SeedData
import vn.nguyenbao.bakery.data.seed.TestData
import vn.nguyenbao.bakery.domain.model.*
import vn.nguyenbao.bakery.util.TimeUtil

/** Con số ở trang Tổng quan phải cộng lại được từ sổ ghi của từng đơn. */
class ShopNumbersTest {
    private val now = TimeUtil.now()
    private val today = TimeUtil.today()
    private val orders = SeedData.orders() + TestData.orders()

    @Test fun orderMoneyEqualsItsOwnLog() = orders.forEach { o ->
        assertEquals(o.id, o.received, o.log.filter { it.type == LogType.MONEY_IN || it.type == LogType.MONEY_FIX }.sumOf { it.amount })
        assertEquals(o.id, o.refunded, o.log.filter { it.type == LogType.REFUND_OUT }.sumOf { it.amount })
        if (o.status == OrderStatus.DONE) assertTrue("${o.id} xong mà chưa thu đủ", o.received >= o.total)
        assertEquals(o.id, o.log.sortedBy { it.at }, o.log)
    }

    @Test fun reportEqualsLedger() = (0..3).forEach { i ->
        val p = Period.of(i, today)
        val r = ShopReport.report(orders, p)
        assertEquals(r.net, r.rows.sumOf { it.amount })
        assertEquals(r.net, r.moneyIn - r.refunds)
        assertEquals(r.net, r.cash + r.transfer + r.other)
        assertEquals(r.net, r.byDay.sumOf { it.second })
        assertEquals(p.from.minusDays(1), p.previous.to)
    }

    @Test fun insightsPointToRealOrders() {
        val s = SalesInsights.build(SeedData.orders(), SeedData.products, SeedData.costs,
            listOf(UserProfile("c-thao", "Lý Phương Thảo", "", remindOk = true), UserProfile("c-son", "Đinh Công Sơn", "")), now)
        assertEquals(listOf("DH1030"), s.check.map { it.id })
        assertTrue("YC0155" in s.expiring.map { it.id })
        assertTrue("YC0157" in s.quote.map { it.id } && "DH1031" in s.talk.map { it.id } && "DH1032" in s.confirm.map { it.id })
        assertEquals(listOf("DH0712"), s.remind.map { it.order.id })   // chỉ khách đã cho phép
        assertEquals(9, s.remind.single().daysLeft); assertEquals(1, s.remindBlocked)
        assertEquals(setOf("Chờ lâu chưa thấy tiệm xác nhận", "Ngày này tiệm đã kín lịch"), s.lost.map { it.reason }.toSet())
        assertEquals(0, s.lost.sumOf { it.value })   // hai bánh kem mất trước khi báo giá: không bịa số tiền
        assertEquals("Noel giảm 30.000đ", s.vouchers.single().title)
        assertEquals("pizza", s.thin.first().first.id)
    }

    @Test fun tooFewOrdersGivesNoAverage() {
        val s = SalesInsights.build(emptyList(), SeedData.products, emptyMap(), emptyList(), now)
        assertNull(s.replyTime); assertEquals(SeedData.products.count { !it.needsTalk }, s.noCost); assertTrue(s.remind.isEmpty())
    }

    @Test fun productCannotSellWithoutBasics() {
        val cake = SeedData.products.first { it.needsTalk }; val p = SeedData.products.first { !it.needsTalk }
        assertEquals(0, cake.price); assertTrue(ProductRules.blockers(cake).isEmpty())   // bánh kem giá liên hệ, bày được
        assertTrue(ProductRules.blockers(p).isEmpty())
        assertTrue(ProductRules.blockers(p.copy(price = 0)).isNotEmpty())
        assertEquals(55, ProductRules.margin(100_000, 45_000)); assertNull(ProductRules.margin(100_000, 0))
        assertEquals(336_000, ProductRules.percent(320_000, 5))
        val ch = ProductRules.changes(ProductEdit(p, p.copy(price = 350_000), 0, 0, "", ""), "Chủ tiệm", now, "Bơ tăng giá")
        assertEquals("Bơ tăng giá", ch.single().reason)
    }

    /** Bánh kem không có giá niêm yết: doanh số lấy từ phiếu chốt, trừ phần món có giá rồi chia theo số lượng */
    @Test fun cakeSalesComeFromTheQuote() {
        val cake = OrderLine("bow", "Bánh kem", "18cm", 2, 0); val bread = OrderLine("pizza", "Pizza", "cái", 4, 25_000)
        val o = Order("x", "u", "Khách", lines = listOf(cake, bread), brief = Brief(), subtotal = 900_000, total = 900_000)
        assertEquals(800_000, o.lineSales(cake)); assertEquals(100_000, o.lineSales(bread))
        SeedData.orders().filter { it.needsQuote && it.total > 0 && it.lines.isNotEmpty() }.forEach { q -> assertTrue(q.id, q.subtotal - q.lines.sumOf { q.lineSales(it) } in 0L until q.lines.size) }  // lệch tối đa vài đồng do chia lẻ
        assertTrue(SeedData.orders().flatMap { it.lines }.none { l -> l.unitPrice > 0 && SeedData.products.first { it.id == l.productId }.needsTalk })
    }

    @Test fun hiddenCategoryHidesItsProducts() {
        val cats = SeedData.categories.map { if (it.id == "kem") it.copy(hidden = true) else it }
        assertTrue(SeedData.products.shownTo(cats).none { it.categoryId == "kem" })
        assertTrue(SeedData.products.map { it.copy(status = ProductStatus.DRAFT) }.shownTo(SeedData.categories).isEmpty())
    }

    @Test fun longLeadTimePushesPickup() = assertTrue(TimeUtil.pickupSlots(now, 48).first() >= now + 48 * 3_600_000L)
}
