package vn.nguyenbao.bakery

import kotlinx.coroutines.flow.first
import vn.nguyenbao.bakery.data.notify.OrderNotices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.advisor.AdvisorGuards
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.data.notify.ContactNotices
import vn.nguyenbao.bakery.data.seed.SeedData
import vn.nguyenbao.bakery.domain.model.*
import vn.nguyenbao.bakery.util.TimeUtil

/** Khách nói chuyện với người của tiệm: đúng phía, đúng riêng tư, chờ lâu nhất đứng đầu. */
class ContactFlowTest {
    private val lan = SeedData.demoCustomer
    private val shop = SeedData.demoAdmin
    private fun say(c: Contact?, by: UserProfile, t: String, at: Long, ai: String = "") = ContactFlow.send(c, by, lan.uid, t, at, ai)

    @Test fun waitingCountsFromFirstUnansweredWord() {
        var c = say(null, lan, "Tiệm ơi", 100, "Khách: hỏi trợ lý").getOrThrow()
        c = say(c, lan, "Còn đó không?", 200).getOrThrow()
        assertEquals(100, c.waitingSince); assertEquals("Khách: hỏi trợ lý", c.aiPart)
        c = say(c, shop, "Tiệm đây", 300).getOrThrow(); assertEquals(0, c.waitingSince)
        c = say(c, lan, "Cho hỏi", 400, "đoạn khác").getOrThrow()
        assertEquals(400, c.waitingSince); assertEquals("Khách: hỏi trợ lý", c.aiPart)   // đang mở thì không gửi thêm đoạn hỏi trợ lý
        val again = say(c.copy(open = false), lan, "Hỏi tiếp", 500).getOrThrow()
        assertTrue(again.open); assertEquals("", again.aiPart); assertEquals(5, again.messages.size)
    }

    @Test fun nobodySpeaksForSomeoneElse() {
        assertTrue(say(null, shop, "Chào bạn", 1).isFailure)
        assertTrue(ContactFlow.send(null, lan, "khach-khac", "hi", 1).isFailure)
        assertTrue(say(null, lan.copy(blocked = true), "hi", 1).isFailure); assertTrue(say(null, lan, "  ", 1).isFailure)
    }

    @Test fun inboxPutsLongestWaitingFirst() {
        val c = say(null, lan, "Tiệm ơi", TimeUtil.now()).getOrThrow()
        val box = inbox(listOf(c), SeedData.orders())
        assertEquals(box.sortedBy { it.since }, box); assertTrue(box.any { it.orderId == "DH1031" }); assertTrue(box.any { it.uid == lan.uid && it.orderId.isBlank() })
    }

    @Test fun noticeOnlyForTheOtherSide() {
        val a = say(null, lan, "Tiệm ơi", 1).getOrThrow(); val b = say(a, shop, "Tiệm đây", 2).getOrThrow()
        assertEquals("admin/contact/${lan.uid}", ContactNotices.diff(emptyMap(), listOf(a), true).single().route)
        assertTrue(ContactNotices.diff(mapOf(lan.uid to "1"), listOf(b), true).isEmpty())
        assertEquals("Tiệm đây", ContactNotices.diff(mapOf(lan.uid to "1"), listOf(b), false).single().body)
    }

    @Test fun assistantHandsOverAndNeverPrices() {
        listOf("Bé dị ứng trứng", "Bánh bị hỏng rồi", "Cho gặp người thật", "Tôi chuyển khoản rồi").forEach { assertTrue(it, AdvisorGuards.needsHuman(it)) }
        assertFalse(AdvisorGuards.needsHuman("Có bánh trà xanh không?"))
        listOf("giá 400.000đ nhé", "khoảng 400k", "tầm 1,2 triệu").forEach { assertTrue(it, AdvisorGuards.mentionsMoney(it)) }
        assertFalse(AdvisorGuards.mentionsMoney("Bánh 20cm cho 10 người, nhận 14:00"))
        val o = SeedData.orders().first { it.id == "DH1031" }.copy(brief = Brief())
        val d = MenuAdvisor().shopDraft(o)
        assertTrue(d.missing.any { "dị ứng" in it }); assertFalse(AdvisorGuards.mentionsMoney(d.message))
    }

    /** Khách hỏi bánh, tiệm trả lời, tiệm lập phiếu, khách đồng ý: khách không phải điền gì */
    @Test fun chatEndsInAnOrder() = kotlinx.coroutines.runBlocking {
        val lan = vn.nguyenbao.bakery.data.seed.SeedData.demoCustomer; val boss = vn.nguyenbao.bakery.data.seed.SeedData.demoAdmin
        val cake = vn.nguyenbao.bakery.data.seed.SeedData.products.first { it.needsTalk }; val now = vn.nguyenbao.bakery.util.TimeUtil.now()
        val orders = vn.nguyenbao.bakery.data.demo.DemoOrderRepository()
        val q = OrderAction.SendQuote(listOf(QuoteItem("Bánh 18cm", 420_000)), 0, "", now + 86_400_000, CakeDeal("Bánh kem 18cm vani"), now + 2 * 86_400_000)
        var k = ContactFlow.send(null, lan, lan.uid, "Mình hỏi bánh này", now, product = cake.id).getOrThrow()
        assertTrue(orders.openFromContact(boss, k, cake, DeliveryMethod.PICKUP, q).isFailure)   // tiệm chưa nói gì với khách
        k = ContactFlow.send(k, boss, lan.uid, "Dạ bánh này 18cm giá 420.000đ ạ", now + 1).getOrThrow()
        assertEquals(cake, k.askedCake(listOf(cake)))
        assertTrue(orders.openFromContact(lan, k, cake, DeliveryMethod.PICKUP, q).isFailure)    // khách không tự lập được
        val id = orders.openFromContact(boss, k, k.askedCake(listOf(cake)), DeliveryMethod.PICKUP, q).getOrThrow()
        suspend fun get() = orders.allOrders().first().first { it.id == id }
        assertEquals(OrderStatus.QUOTED, get().status); assertEquals(lan.uid, get().userId); assertEquals(420_000, get().total)
        assertEquals("Phiếu chốt cho đơn #$id", OrderNotices.diff(emptyMap(), listOf(get()), forStaff = false).single().title)
        assertTrue(OrderNotices.diff(emptyMap(), listOf(get()), forStaff = true).isEmpty())
        orders.act(id, lan, OrderAction.AcceptQuote(get().quoteNo)).getOrThrow()
        assertEquals(OrderStatus.AWAITING_DEPOSIT, get().status)
    }

    /** Mở app lần đầu vẫn phải báo người của tiệm biết có khách đang chờ */
    @Test fun staffIsToldAboutWaitingCustomers() {
        val lan = vn.nguyenbao.bakery.data.seed.SeedData.demoCustomer
        val k = ContactFlow.send(null, lan, lan.uid, "Tiệm ơi", 1_000).getOrThrow()
        assertEquals("1 khách đang chờ tiệm trả lời", vn.nguyenbao.bakery.data.notify.ContactNotices.diff(emptyMap(), listOf(k), forStaff = true, firstRun = true).single().title)
        assertTrue(vn.nguyenbao.bakery.data.notify.ContactNotices.diff(emptyMap(), listOf(k), forStaff = false, firstRun = true).isEmpty())
        assertEquals("${lan.name} nhắn tiệm", vn.nguyenbao.bakery.data.notify.ContactNotices.diff(emptyMap(), listOf(k), forStaff = true).single().title)
    }
}
