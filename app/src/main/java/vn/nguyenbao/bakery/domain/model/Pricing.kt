package vn.nguyenbao.bakery.domain.model

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

/** Quy định giá và tùy chọn của tiệm, dùng chung cho mọi màn hình. */
object ShopConfig {
    const val SHOP_ADDRESS = "12 Hoàng Văn Thụ, TP Thái Nguyên"
    /** Số điện thoại/Zalo của tiệm (số thử nghiệm trong đồ án, đổi thành số thật khi đưa vào dùng) */
    const val SHOP_PHONE = "0912000999"
    const val SHIPPING_FEE = 20_000L
    const val FREE_SHIP_FROM = 500_000L
    const val DEPOSIT_RATE = 0.3
    const val CAKE_TEXT_MAX = 30
    /** Bánh đặt riêng cần đặt trước ít nhất 2 ngày */
    const val CUSTOM_LEAD_DAYS = 2L

    val sizes = listOf(
        SizeOption("16cm", "6–8 người", 0),
        SizeOption("18cm", "8–10 người", 60_000),
        SizeOption("20cm", "12–14 người", 120_000),
    )
    val flavors = listOf("Vani", "Socola", "Trà xanh")
    val addons = listOf(
        Addon("candle", "Nến số", 10_000),
        Addon("card", "Thiệp chúc mừng", 15_000),
        Addon("knife", "Dao, đĩa, nĩa", 0),
    )

    // Đặt bánh theo yêu cầu: giá tham khảo để ước tính
    val customSizes = listOf("16cm" to 300_000L, "18cm" to 380_000L, "20cm" to 460_000L, "24cm" to 620_000L)
    val customTiers = listOf("1 tầng" to 0L, "2 tầng" to 180_000L, "3 tầng" to 380_000L)
    val customBases = listOf("Vani", "Socola", "Trà xanh", "Red velvet")
    val customFillings = listOf("Kem tươi", "Kem phô mai", "Mứt dâu")
    val customColors = listOf(
        "Hồng phấn" to 0xFFF6C8CF, "Trắng kem" to 0xFFFFF8EE, "Xanh bạc hà" to 0xFFCDE6D3,
        "Xanh trời" to 0xFFC7DDF5, "Nâu socola" to 0xFF6B4430, "Vàng bơ" to 0xFFF3D98B,
    )
    val customTimes = listOf("09:00", "14:00", "16:00", "19:00")
    val customBudgets = listOf("Dưới 400k", "400–600k", "600k–1tr", "Trên 1tr")
}

object Pricing {
    fun unitPrice(product: Product, sizeIndex: Int, addonIds: List<String>): Long {
        val sizeExtra = if (product.sized) ShopConfig.sizes.getOrNull(sizeIndex)?.extra ?: 0 else 0
        val addons = addonIds.sumOf { id -> ShopConfig.addons.firstOrNull { it.id == id }?.price ?: 0 }
        return product.price + sizeExtra + addons
    }

    fun shipping(subtotal: Long, delivery: DeliveryMethod, s: ShopSettings = Shop.settings): Long = when {
        delivery == DeliveryMethod.PICKUP -> 0
        subtotal == 0L || subtotal >= s.freeShipFrom -> 0
        else -> s.shippingFee
    }

    /** Tiền cọc 30%, làm tròn đến nghìn đồng. */
    fun deposit(total: Long): Long = (total * ShopConfig.DEPOSIT_RATE / 1000).roundToLong() * 1000

    /** Khoảng giá dự kiến ±10% cho đơn đặt riêng, làm tròn đến 10.000đ. */
    fun customEstimate(sizeIndex: Int, tierIndex: Int): Pair<Long, Long> {
        val base = ShopConfig.customSizes[sizeIndex].second + ShopConfig.customTiers[tierIndex].second
        fun r(x: Double) = (x / 10_000).roundToLong() * 10_000
        return r(base * 0.9) to r(base * 1.1)
    }
}

private val vnNumber: NumberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"))

/** 250000 -> "250.000đ" */
fun Long.vnd(): String = vnNumber.format(this) + "đ"
fun Int.vnd(): String = toLong().vnd()
