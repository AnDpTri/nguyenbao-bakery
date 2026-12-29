package vn.nguyenbao.bakery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.data.seed.SeedData

/** Kiểm thử trợ lý gợi ý theo thực đơn (bản dự phòng khi không có Gemini). */
class MenuAdvisorTest {
    private val advisor = MenuAdvisor()
    private val menu = SeedData.products

    @Test fun parsesBudget() {
        assertEquals(300_000L, MenuAdvisor.parseBudget("banh duoi 300k"))
        assertEquals(1_000_000L, MenuAdvisor.parseBudget("khoang duoi 1tr").let { it!! - it / 11 }) // "khoảng" cộng 10%
        assertEquals(500_000L, MenuAdvisor.parseBudget("toi co 500000"))
        assertEquals(null, MenuAdvisor.parseBudget("10 nguoi"))
    }

    @Test fun budgetFilterNeverSuggestsMoreExpensiveCakes() {
        val r = advisor.answer("Bánh dưới 300k", menu)
        assertTrue(r.suggestions.isNotEmpty())
        r.suggestions.forEach { s -> assertTrue(menu.first { it.id == s.productId }.price <= 300_000) }
    }

    /** Bánh kem chưa có giá thì không được nói là vừa tầm tiền */
    @Test fun neverClaimsUnpricedCakeFitsBudget() {
        advisor.answer("Bánh dưới 300k", menu).suggestions.forEach { s -> assertTrue(!menu.first { it.id == s.productId }.sized) }
        val r = advisor.answer("Bánh cho 10 người, tầm 400k", menu)
        assertTrue(r.suggestHuman && r.suggestions.isNotEmpty() && "phù hợp" !in r.text && "trong tầm giá" !in r.text)
    }

    @Test fun picksSizeByNumberOfPeople() {
        val r = advisor.answer("Sinh nhật 10 người, thích xoài, tầm 400k", menu)
        assertEquals("mango", r.suggestions.single().productId)
        assertEquals(1, r.suggestions.single().sizeIndex) // 18cm cho 8–10 người
    }

    @Test fun hiddenProductsAreNotSuggested() {
        val hidden = menu.map { if (it.id == "pizza") it.copy(status = vn.nguyenbao.bakery.domain.model.ProductStatus.SOLD_OUT) else it }
        val r = advisor.answer("có pizza không", hidden)
        assertTrue(r.suggestions.isEmpty())
        assertTrue(r.suggestCustomOrder)
    }

    @Test fun flavourNotInMenuLeadsToCustomOrder() {
        val r = advisor.answer("có bánh socola không", menu)
        assertTrue(r.suggestions.isEmpty())
        assertTrue(r.suggestCustomOrder)
    }

    @Test fun answersShopQuestions() {
        assertTrue(advisor.answer("Phí giao hàng?", menu).text.contains("20.000đ"))
        assertTrue(advisor.answer("Giờ mở cửa?", menu).text.contains(vn.nguyenbao.bakery.domain.model.Shop.settings.openHours))
        assertTrue(advisor.answer("Muốn đặt riêng", menu).suggestCustomOrder)
        assertTrue(advisor.answer("Có cần đặt cọc không?", menu).text.contains("30%"))
        assertTrue(advisor.answer("Muốn hủy đơn thì làm sao", menu).text.contains("Đơn hàng"))
    }

    @Test fun normalizesVietnamese() {
        assertEquals("banh kem dau tay duoi 300k", MenuAdvisor.normalize("Bánh kem DÂU TÂY dưới 300K"))
    }
}
