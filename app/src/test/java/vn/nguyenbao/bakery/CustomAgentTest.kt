package vn.nguyenbao.bakery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.domain.model.ContactWay
import vn.nguyenbao.bakery.domain.model.CustomForm
import vn.nguyenbao.bakery.domain.model.DeliveryMethod

/** Kiểm thử agent đặt bánh riêng (bản luật dự phòng): hiểu câu khách, hỏi tiếp, chỉ đủ khi đủ mục bắt buộc. */
class CustomAgentTest {
    private val agent = MenuAdvisor()

    @Test fun firstMessageFillsWhatItCanAndAsksNext() {
        val r = agent.agentStep("Bánh mừng thọ bà, 20 người, màu hồng, cốt socola", CustomForm(), null)
        assertEquals(3, r.form.size)          // 20 người -> 24cm
        assertEquals(1, r.form.base)          // socola
        assertEquals(0, r.form.color)         // hồng phấn
        assertEquals("Mừng thọ Bà", r.form.cakeText)
        assertFalse(r.form.ready)
        assertEquals("Mừng thọ", r.form.occasion); assertEquals("20 người", r.form.people)
    }

    @Test fun answersToTheAskedFieldAreUsed() {
        var f = CustomForm(size = 1, tiers = 0, base = 0, filling = 0, color = 1)
        val r1 = agent.agentStep("Chúc mừng 20 năm", f, "cakeText"); f = r1.form
        assertEquals("Chúc mừng 20 năm", f.cakeText)
        f = agent.agentStep("14:00", f.copy(date = 0), "time").form
        assertEquals(1, f.time)
        f = agent.agentStep("Giao tận nơi", f, "delivery").form
        assertEquals(DeliveryMethod.SHIP, f.delivery)
        assertFalse(f.ready)                  // giao hàng thì cần địa chỉ
        f = agent.agentStep("25 Lương Ngọc Quyến, TP Thái Nguyên", f, "address").form
        assertFalse(f.ready)                  // tiệm còn cần biết dịp, dị ứng và cách liên lạc
        f = agent.agentStep("Sinh nhật", f, "occasion").form
        f = agent.agentStep("Bé dị ứng đậu phộng", f, "allergy").form
        f = agent.agentStep("Gọi điện", f, "contact").form
        assertTrue(f.ready); assertTrue("đậu phộng" in f.allergy.orEmpty()); assertEquals(ContactWay.CALL, f.contact)
    }

    @Test fun noTextOnCakeIsAccepted() {
        val f = agent.agentStep("Không", CustomForm(size = 0, base = 0, color = 0), "cakeText").form
        assertEquals("", f.cakeText)
        assertFalse("cakeText" in f.missing())
    }

    @Test fun phieuTrongThieuDuMuoiMuc() {
        assertEquals(10, CustomForm().missing().size)
        assertFalse(CustomForm().ready)
    }
}
