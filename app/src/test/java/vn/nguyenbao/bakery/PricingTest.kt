package vn.nguyenbao.bakery

import org.junit.Assert.assertEquals
import org.junit.Test
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.data.seed.SeedData

/** Kiểm thử quy tắc giá: cỡ bánh, phụ kiện, phí giao, tiền cọc, ước tính đặt riêng. */
class PricingTest {
    private val cake = SeedData.products.first { it.id == "couple" }   // 250.000đ, chọn cỡ
    private val pizza = SeedData.products.first { it.id == "pizza" }   // 25.000đ/cái

    @Test fun sizeAndAddonsAreAdded() {
        // Bánh kem không niêm yết giá, chọn cỡ hay phụ kiện gì cũng không ra số
        for (size in 0..2) assertEquals(0, Pricing.unitPrice(cake, size, listOf("candle", "card")))
        assertEquals(35_000, Pricing.unitPrice(pizza, 0, listOf("candle")))
    }

    @Test fun sizeIsIgnoredForUnitProducts() {
        assertEquals(25_000, Pricing.unitPrice(pizza, 2, emptyList()))
    }

    @Test fun shippingIsFreeFrom500kOrPickup() {
        assertEquals(20_000, Pricing.shipping(499_000, DeliveryMethod.SHIP))
        assertEquals(0, Pricing.shipping(500_000, DeliveryMethod.SHIP))
        assertEquals(0, Pricing.shipping(100_000, DeliveryMethod.PICKUP))
        assertEquals(0, Pricing.shipping(0, DeliveryMethod.SHIP))
    }

    @Test fun depositIs30PercentRoundedToThousand() {
        assertEquals(237_000, Pricing.deposit(790_000))
        assertEquals(156_000, Pricing.deposit(520_000))
        assertEquals(100_000, Pricing.deposit(333_333))
    }


    @Test fun vietnameseMoneyFormat() {
        assertEquals("1.890.000đ", 1_890_000L.vnd())
    }
}
