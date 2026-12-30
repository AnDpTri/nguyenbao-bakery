package vn.nguyenbao.bakery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.domain.model.*
import vn.nguyenbao.bakery.util.TimeUtil

class SlipReaderTest {
    private val now = TimeUtil.now()
    private val tomorrow = TimeUtil.dateOf(now).plusDays(1).toString()
    private fun said(shop: Boolean, text: String, at: Long = now, order: String = "") = ContactMessage(at, if (shop) Side.SHOP else Side.CUSTOMER, if (shop) "nv" else "lan", "", text, order = order)
    private val chat = Contact("lan", "Lan", messages = listOf(said(false, "Mình đặt bánh 18cm cốt vani, mai 5h chiều qua lấy"), said(true, "Dạ bánh 18cm 450k ạ"), said(false, "Bớt còn 400k nha, viết Mừng sinh nhật Mẹ")))
    private val draft = orderFromContact("mới", chat, null, DeliveryMethod.PICKUP, Actor("nv", "NV", Side.SHOP), now).getOrThrow()
    private fun fill(f: SlipFacts?, c: Contact = chat) = SlipReader.fill(draft, f, SlipReader.talkOf(c), now)

    @Test fun docTienTrongCau() {
        assertEquals(setOf(450_000L), SlipReader.moneyIn("bánh 18cm 450k ạ"))
        assertEquals(setOf(1_200_000L), SlipReader.moneyIn("1tr2"))
        assertEquals(setOf(1_500_000L), SlipReader.moneyIn("1 triệu rưỡi"))
        assertEquals(setOf(450_000L), SlipReader.moneyIn("450.000đ"))
        assertEquals(emptySet<Long>(), SlipReader.moneyIn("gọi 0981273882, 10 người, 5h chiều"))
    }

    @Test fun chiLayGiaTiemDaNoi() {
        val ok = fill(SlipFacts(cake = "Bánh 18cm cốt vani", items = listOf(QuoteItem("Bánh 18cm", 450_000)))).order.quoteItems
        assertEquals(450_000L, ok.single().amount)
        // 400k là lời khách trả giá, 600k không ai nói: đều không được vào phiếu
        assertEquals(0L, fill(SlipFacts(items = listOf(QuoteItem("Bánh", 400_000)))).order.quoteItems.single().amount)
        assertEquals(0L, fill(SlipFacts(items = listOf(QuoteItem("Bánh", 600_000)))).order.quoteItems.single().amount)
    }

    @Test fun mucChuaNoiThiBaoThieu() {
        val r = fill(SlipFacts(cake = "Bánh 18cm cốt vani", cakeText = "Mừng sinh nhật Mẹ", date = tomorrow, time = "17:00", avoid = "đậu phộng", items = listOf(QuoteItem("Bánh 18cm", 450_000))))
        // Không ai nhắc dị ứng thì AI không được tự ghi
        assertEquals("", r.order.deal!!.avoid)
        assertEquals(listOf("Dị ứng, kiêng"), r.missing)
        assertEquals(TimeUtil.toMillis(TimeUtil.dateOf(now).plusDays(1), java.time.LocalTime.of(17, 0)), r.order.receiveAt)
    }

    @Test fun khongTuKetLuanKhongVietChu() {
        assertTrue("Chữ trên bánh" in fill(SlipFacts(noText = true)).missing)
        assertFalse("Chữ trên bánh" in fill(SlipFacts(noText = true), chat.copy(messages = chat.messages + said(false, "khỏi viết chữ nha"))).missing)
    }

    @Test fun aiKhongDocDuocThiGiuNguyen() { val r = fill(null); assertFalse(r.read); assertEquals(draft, r.order) }

    @Test fun chiDocPhanSauPhieuTruoc() {
        val c = chat.copy(messages = chat.messages + said(true, "Tiệm gửi phiếu", order = "DH1") + said(false, "Mình đặt thêm một bánh nữa"))
        assertEquals(listOf("Mình đặt thêm một bánh nữa"), SlipReader.talkOf(c).map { it.text })
        assertTrue(SlipReader.talkOf(chat).size == 3)
    }
}
