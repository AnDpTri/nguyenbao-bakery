package vn.nguyenbao.bakery

import org.junit.Assert.assertEquals
import org.junit.Test
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.data.seed.SeedData

/** Kiểm thử quy tắc giá: cỡ bánh, phụ kiện, phí giao, tiền cọc, ước tính đặt riêng. */
class PricingTest {
    private val strawberry = SeedData.products.first { it.id == "strawberry" } // 250.000đ, chọn cỡ
    private val tiramisu = SeedData.products.first { it.id == "tiramisu" }     // 65.000đ/miếng

    @Test fun sizeAndAddonsAreAdded() {
        assertEquals(250_000, Pricing.unitPrice(strawberry, 0, emptyList()))
        assertEquals(370_000, Pricing.unitPrice(strawberry, 2, emptyList()))            // 20cm +120k
        assertEquals(395_000, Pricing.unitPrice(strawberry, 2, listOf("candle", "card"))) // +10k +15k
        assertEquals(395_000, Pricing.unitPrice(strawberry, 2, listOf("candle", "card", "knife"))) // dao đĩa 0đ
    }

    @Test fun sizeIsIgnoredForUnitProducts() {
        assertEquals(65_000, Pricing.unitPrice(tiramisu, 2, emptyList()))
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

    @Test fun customEstimateIsPlusMinus10Percent() {
        // 24cm (620k) + 2 tầng (180k) = 800k -> 720k–880k
        assertEquals(720_000L to 880_000L, Pricing.customEstimate(3, 1))
        // 18cm (380k) + 1 tầng -> 340k–420k (làm tròn 10.000đ)
        assertEquals(340_000L to 420_000L, Pricing.customEstimate(1, 0))
    }

    @Test fun vietnameseMoneyFormat() {
        assertEquals("1.890.000đ", 1_890_000L.vnd())
    }
}
