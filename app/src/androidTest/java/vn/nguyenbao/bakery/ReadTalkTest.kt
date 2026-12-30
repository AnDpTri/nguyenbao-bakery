package vn.nguyenbao.bakery

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.firebase.GeminiAdvisor
import vn.nguyenbao.bakery.domain.model.*
import vn.nguyenbao.bakery.util.TimeUtil

/** Gọi Gemini thật để đọc vài cuộc trao đổi mẫu. Không ghi gì vào Firestore. Chạy tay khi sửa lời dặn SLIP_PROMPT. */
class ReadTalkTest {
    private val now = TimeUtil.now()
    private fun read(cake: String, vararg said: String): SlipReady {
        InstrumentationRegistry.getInstrumentation().targetContext
        val c = Contact("lan", "Lan", messages = said.map { ContactMessage(now, if (it.startsWith("T: ")) Side.SHOP else Side.CUSTOMER, "x", "", it.drop(3)) })
        val o = orderFromContact("mới", c, null, DeliveryMethod.PICKUP, Actor("nv", "NV", Side.SHOP), now).getOrThrow()
        val talk = SlipReader.talkOf(c)
        val r = SlipReader.fill(o, runBlocking { GeminiAdvisor().readTalk(talk, cake) }, talk, now)
        Log.i("ReadTalk", "${r.order.deal} ${r.order.delivery} ${r.order.address} ${TimeUtil.toDateTime(r.order.receiveAt)} ${r.order.quoteItems} phí ${r.order.shippingFee} '${r.order.quoteNote}' thiếu ${r.missing}")
        assertTrue("Gemini phải đọc được", r.read)
        return r
    }

    @Test fun duMuc() {
        val r = read("", "K: shop oi minh dat banh sinh nhat me 60 tuoi", "T: Dạ bạn cần cỡ nào, mấy người ăn ạ?", "K: 10 nguoi, cot vani mau hong phan it ngot nha", "T: Dạ bánh 18cm 450k, hoa tươi trên mặt thêm 50k ạ",
            "K: ok. ghi \"Mừng sinh nhật Mẹ\" nha, chiều mai 5h mình qua lấy", "T: Có ai dị ứng gì không ạ?", "K: không ai hết")
        assertEquals(500_000L, r.order.quoteItems.sumOf { it.amount }); assertEquals("Mừng sinh nhật Mẹ", r.order.deal!!.cakeText); assertEquals(emptyList<String>(), r.missing)
        assertEquals(TimeUtil.toMillis(TimeUtil.dateOf(now).plusDays(1), java.time.LocalTime.of(17, 0)), r.order.receiveAt)
    }

    @Test fun doiYVaGiao() {
        val r = read("", "K: Cho mình bánh 20cm socola thứ bảy này", "T: Dạ 20cm 1tr2 ạ", "K: thôi lấy 16cm thôi, giao 12 Lương Ngọc Quyến lúc 9h sáng", "T: Dạ 16cm 380k, phí giao 20k ạ", "K: ok, bé nhà mình dị ứng đậu phộng nha, khỏi viết chữ")
        assertEquals(380_000L, r.order.quoteItems.sumOf { it.amount }); assertEquals(20_000L, r.order.shippingFee); assertEquals(DeliveryMethod.SHIP, r.order.delivery)
        assertTrue("đậu phộng" in r.order.deal!!.avoid.lowercase()); assertTrue("16cm" in r.order.deal!!.cake); assertEquals(java.time.DayOfWeek.SATURDAY, TimeUtil.dateOf(r.order.receiveAt).dayOfWeek)
    }

    @Test fun traGia() {
        val r = read("Bánh kem nơ hồng", "K: bánh nơ hồng giá sao shop", "T: Dạ mẫu này 420k bánh 18cm ạ", "K: 350k được không", "T: Dạ tiệm bớt còn 400k ạ", "K: để mình hỏi vợ")
        assertEquals(400_000L, r.order.quoteItems.sumOf { it.amount }); assertTrue("Ngày giờ nhận" in r.missing); assertTrue("Dị ứng, kiêng" in r.missing)
    }
}
