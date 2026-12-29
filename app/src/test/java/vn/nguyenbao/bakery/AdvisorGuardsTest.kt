package vn.nguyenbao.bakery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.advisor.AdvisorGuards
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.data.seed.SeedData
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ProductSuggestion

/** Chốt chặn dị ứng và ngân sách: chạy bằng mã, không phụ thuộc AI trả lời thế nào. */
class AdvisorGuardsTest {
    private fun p(id: String, ing: String, price: Long = 50_000) = Product(id, id, "x", price, false, "cái", "", ingredients = ing)
    private val almond = p("almond", "Bột mì, trứng, hạnh nhân")
    private val plain = p("plain", "Bột mì, xúc xích")

    @Test fun hidesProductsWithTheAllergen() {
        val said = listOf("Con mình dị ứng hạnh nhân")
        assertFalse(AdvisorGuards.safeFor(almond, said))
        assertTrue(AdvisorGuards.safeFor(plain, said))
        assertFalse("chưa khai thành phần thì không chắc", AdvisorGuards.safeFor(p("unknown", ""), said))
        assertFalse(AdvisorGuards.safeFor(almond, listOf("mình bị dị ứng trứng", "có bánh nào khác không")))
    }

    @Test fun noAllergyMeansNoFiltering() = assertTrue(AdvisorGuards.safeFor(almond, listOf("Có bánh hạnh nhân không")))

    @Test fun addsCallTheShopNoteOnlyWhenMissing() {
        val q = "mình dị ứng trứng"
        assertTrue(AdvisorGuards.withAllergyNote("Bánh này có trứng.", q, "0900").contains("0900"))
        assertEquals("Bạn gọi tiệm nhé.", AdvisorGuards.withAllergyNote("Bạn gọi tiệm nhé.", q, "0900"))
        assertEquals("Có ạ.", AdvisorGuards.withAllergyNote("Có ạ.", "có pizza không", "0900"))
    }

    @Test fun dropsOverBudget() {
        val menu = listOf(plain, p("dear", "Bột mì", 500_000))
        val picks = menu.map { ProductSuggestion(it.id, 0) }
        assertEquals(listOf("plain"), AdvisorGuards.filter(picks, menu, "bánh dưới 100k", emptyList()).map { it.productId })
        assertEquals(2, AdvisorGuards.filter(picks, menu, "bánh trên 40k", emptyList()).size)
    }

    @Test fun parsesMoneyAsVietnameseWriteIt() {
        fun b(s: String) = MenuAdvisor.parseBudget(MenuAdvisor.normalize(s))
        assertEquals(300_000L, b("dưới 300.000đ"))
        assertEquals(1_200_000L, b("1.200.000"))
        assertEquals(1_500_000L, b("1.5tr"))
        assertEquals(440_000L, b("10 khách tầm 400k"))
        assertEquals(null, b("bánh 3 trứng cho 10 khách"))
    }

    @Test fun fallbackNeverSuggestsForAllergy() =
        assertTrue(MenuAdvisor().answer("dị ứng hạnh nhân ăn bánh nào", SeedData.products).suggestions.isEmpty())

    /** Chủ tiệm chỉ bị báo khi khách thật sự gọi; hỏi thường thì trợ lý đỡ */
    @Test fun onlyRealCallsReachTheShop() {
        listOf("Cho mình gặp chủ tiệm", "mình muốn nhắn với tiệm", "có người thật không", "gặp nhân viên được không", "Liên hệ trực tiếp với tiệm", "cho gap chu tiem").forEach { assertTrue(it, AdvisorGuards.asksForShop(it)) }
        listOf("Tiệm mở cửa mấy giờ?", "Giao xong gọi cho người nhận giúp mình", "Bánh cho 10 người", "Chuyển khoản cho tiệm được không", "Chủ tiệm có làm bánh trà xanh không").forEach { assertFalse(it, AdvisorGuards.asksForShop(it)) }
    }
}
