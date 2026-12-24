package vn.nguyenbao.bakery.data.seed

import vn.nguyenbao.bakery.domain.model.Category
import vn.nguyenbao.bakery.domain.model.CustomSpec
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderLine
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.PaymentMethod
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.Role
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.util.TimeUtil
import java.time.LocalTime

/**
 * Dữ liệu mẫu: dùng cho chế độ demo và để nạp lần đầu vào Firestore.
 * Tên khách là tên giả, không phải người thật.
 */
object SeedData {
    val categories = listOf(
        Category("kem", "Bánh kem", "bow", 1),
        Category("man", "Bánh mặn", "burger", 2),
        Category("ngot", "Bánh mì", "brioche", 3),
    )

    /** Thực đơn theo ảnh bánh thật; tên và mô tả do Gemini viết từ ảnh. Giá, điểm và số đã bán là số mẫu. */
    val products = listOf(
        Product("bow", "Bánh kem nơ hồng", "kem", 320_000, true, description = "Bánh kem trắng viền sò nổi, điểm nơ hồng, hạt bi nhỏ và cây nến ở giữa.", rating = 4.9, sold = 320, bestSeller = true, imageKey = "bow"),
        Product("mango", "Bánh kem xoài nho xanh", "kem", 290_000, true, description = "Bánh kem trắng phủ sốt vàng chảy, bày xoài, nho xanh và bánh quy xoắn.", rating = 4.8, sold = 210, imageKey = "mango"),
        Product("bento", "Bánh bento nơ hồng", "kem", 120_000, false, unit = "hộp", description = "Bánh nhỏ gọn trong hộp, viền kem sò, chữ hồng kèm tim nhỏ và bốn nơ ruy băng.", rating = 4.9, sold = 410, bestSeller = true, imageKey = "bento"),
        Product("twenty", "Bánh kem tuổi 20", "kem", 280_000, true, description = "Bánh kem trắng ngà, vẽ người que vui nhộn kèm dòng chữ 20 Kicking out 19.", rating = 4.8, sold = 160, imageKey = "twenty"),
        Product("couple", "Bánh kem cặp đôi", "kem", 250_000, true, description = "Bánh kem trắng mịn, vẽ đôi nhân vật vui nhộn, tim đỏ cùng lời chúc sinh nhật.", rating = 4.7, sold = 180, imageKey = "couple"),
        Product("burger", "Bánh burger vừng", "man", 25_000, false, unit = "cái", description = "Vỏ bánh vàng rắc vừng trắng, kẹp xà lách tươi và sốt phủ trên nhân.", rating = 4.7, sold = 260, imageKey = "burger"),
        Product("pizza", "Pizza mini xúc xích", "man", 25_000, false, unit = "cái", description = "Pizza mini phủ phô mai tan chảy cùng xúc xích thái lát và hạt ngô.", rating = 4.8, sold = 380, bestSeller = true, imageKey = "pizza"),
        Product("floss", "Bánh mì ruốc hành", "man", 30_000, false, unit = "cái", description = "Bánh mì mềm phết sốt vàng, rắc hành lá và phủ ruốc dày hai đầu.", rating = 4.8, sold = 240, imageKey = "floss"),
        Product("brioche", "Bánh mì hoa cúc", "ngot", 45_000, false, unit = "ổ", description = "Bánh mì thắt bím nướng vàng đều, rắc hạnh nhân lát và vừng trắng.", rating = 4.6, sold = 140, imageKey = "brioche"),
    )

    /** Món và danh mục của thực đơn cũ (ảnh minh hoạ), gỡ khỏi Firestore khi quản trị bấm cập nhật thực đơn. */
    val legacyProducts = setOf("strawberry", "chocolate", "floral", "redvelvet", "matcha", "passion", "tiramisu", "cupcakes", "pastry")
    val legacyCategories = setOf("mousse", "cupcake")

    // ---- Tài khoản demo (chỉ dùng trong chế độ demo, không có trên Firebase) ----
    val demoCustomer = UserProfile("demo-customer", "Nguyễn Thị Lan", "khach@nguyenbao.demo", "0912 000 111", "25 Lương Ngọc Quyến, TP Thái Nguyên", Role.CUSTOMER)
    val demoAdmin = UserProfile("demo-admin", "Chủ tiệm Nguyên Bảo", "quantri@nguyenbao.demo", "0912 000 999", "", Role.ADMIN)

    /** Đơn mẫu, thời gian tính tương đối theo ngày chạy app để màn hình luôn có dữ liệu "hôm nay". */
    fun orders(): List<Order> {
        val today = TimeUtil.today()
        fun at(daysFromToday: Long, h: Int, m: Int = 0) = TimeUtil.toMillis(today.plusDays(daysFromToday), LocalTime.of(h, m))
        val lan = demoCustomer
        fun line(p: String, opt: String, qty: Int, price: Long, text: String = "") =
            OrderLine(p, products.first { it.id == p }.name, opt, qty, price, text)

        val list = mutableListOf(
            Order("YC0153", lan.uid, lan.name, lan.phone, isCustom = true,
                custom = CustomSpec("20cm", "2 tầng", "Socola", "Kem tươi", "Hồng phấn", "Mừng sinh nhật Mẹ", "400–600k"),
                imageKey = "bow", status = OrderStatus.QUOTED, total = 520_000, receiveAt = at(2, 16), createdAt = at(-2, 9),
                quoteNote = "Tiệm thêm hoa kem hồng phấn quanh tầng dưới, tặng kèm nến."),
            Order("DH1024", lan.uid, lan.name, lan.phone,
                lines = listOf(line("bow", "18cm · Vani", 1, 380_000, "Mừng sinh nhật"), line("bento", "hộp", 2, 120_000)),
                imageKey = "bow", status = OrderStatus.IN_PROGRESS, subtotal = 620_000, total = 620_000,
                delivery = DeliveryMethod.SHIP, address = lan.address, receiveAt = at(0, 17), createdAt = at(-1, 20)),
            Order("DH1017", lan.uid, lan.name, lan.phone, lines = listOf(line("couple", "16cm · Vani", 1, 250_000)),
                imageKey = "couple", status = OrderStatus.DONE, subtotal = 250_000, total = 250_000,
                receiveAt = at(-7, 10), createdAt = at(-8, 15), completedAt = at(-7, 10)),
            Order("DH1031", "c-ha", "Trần Thu Hà", "0987 111 222", lines = listOf(line("couple", "18cm · Vani", 1, 310_000)),
                imageKey = "couple", status = OrderStatus.WAITING, subtotal = 310_000, shippingFee = 20_000, total = 330_000,
                delivery = DeliveryMethod.SHIP, address = "Phường Tân Thịnh", receiveAt = at(0, 16), createdAt = at(0, 8, 15)),
            Order("YC0157", "c-minh", "Lê Văn Minh", "0978 333 444", isCustom = true,
                custom = CustomSpec("20cm", "2 tầng", "Vani", "Kem tươi", "Hồng phấn", "Mừng thọ Bà 80", "400–600k"),
                imageKey = "bow", status = OrderStatus.WAITING, receiveAt = at(2, 10), createdAt = at(0, 7, 40), note = "Ít ngọt."),
            Order("DH1029", "c-toan", "Phạm Quốc Toàn", "0966 555 666", lines = listOf(line("mango", "18cm · Vani", 1, 350_000)),
                imageKey = "mango", status = OrderStatus.READY, subtotal = 350_000, total = 350_000,
                receiveAt = at(0, 14, 30), createdAt = at(-1, 11)),
            Order("DH1026", "c-anh", "Đỗ Mai Anh", "0955 777 888", lines = listOf(line("pizza", "cái", 10, 25_000)),
                imageKey = "pizza", status = OrderStatus.IN_PROGRESS, subtotal = 250_000, total = 250_000,
                delivery = DeliveryMethod.SHIP, address = "Phường Quang Trung", receiveAt = at(0, 18), createdAt = at(0, 9)),
        )
        // Đơn đã hoàn thành trong 7 ngày gần nhất, để có số liệu doanh thu
        val daily = listOf(1_800_000L, 2_300_000, 1_600_000, 3_100_000, 3_400_000, 2_200_000, 1_890_000)
        val sample = listOf("bow", "mango", "bento", "twenty", "couple", "pizza", "brioche")
        daily.forEachIndexed { i, amount ->
            val day = (i - 6).toLong() // -6 .. 0 (hôm nay)
            val p = sample[i]
            Order("DH09${50 + i}", "c-walkin", "Khách tại tiệm", lines = listOf(line(p, "nhiều món", 1, amount)),
                imageKey = p, status = OrderStatus.DONE, subtotal = amount, total = amount,
                payment = PaymentMethod.COD, receiveAt = at(day, 11), createdAt = at(day, 8), completedAt = at(day, 11)).let(list::add)
        }
        return list
    }

    const val NEXT_ORDER_NUMBER = 1032
    const val NEXT_CUSTOM_NUMBER = 158
}
