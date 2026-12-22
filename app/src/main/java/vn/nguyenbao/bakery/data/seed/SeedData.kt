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
        Category("kem", "Bánh kem", "strawberry", 1),
        Category("mousse", "Mousse", "passion", 2),
        Category("cupcake", "Cupcake", "cupcakes", 3),
        Category("ngot", "Bánh ngọt", "pastry", 4),
    )

    val products = listOf(
        Product("strawberry", "Bánh kem dâu tây", "kem", 250_000, true, description = "Bông lan vani, kem tươi ít ngọt, dâu tây Đà Lạt cắt mới mỗi sáng.", rating = 4.9, sold = 320, bestSeller = true, imageKey = "strawberry"),
        Product("chocolate", "Socola việt quất", "kem", 280_000, true, description = "Ganache socola đen 55%, cốt socola ẩm và việt quất tươi phía trên.", rating = 4.8, sold = 210, bestSeller = true, imageKey = "chocolate"),
        Product("floral", "Bánh hoa kem bơ", "kem", 320_000, true, description = "Hoa kem bơ bắt tay, màu pastel. Đổi được màu hoa khi đặt riêng.", rating = 4.9, sold = 140, imageKey = "floral"),
        Product("redvelvet", "Red velvet", "kem", 290_000, true, description = "Cốt red velvet vị cacao nhẹ, kem phô mai mịn, viền vụn bánh đỏ.", rating = 4.7, sold = 180, imageKey = "redvelvet"),
        Product("matcha", "Bánh kem trà xanh", "mousse", 260_000, true, description = "Mousse trà xanh Thái Nguyên, bông lan mềm, chát nhẹ và ít ngọt.", rating = 4.8, sold = 160, bestSeller = true, imageKey = "matcha"),
        Product("passion", "Mousse chanh dây", "mousse", 230_000, true, description = "Lớp thạch chanh dây chua ngọt trên mousse kem tươi mát lạnh.", rating = 4.8, sold = 240, imageKey = "passion"),
        Product("tiramisu", "Tiramisu", "mousse", 65_000, false, unit = "miếng", description = "Bánh quy ngâm cà phê, kem mascarpone, phủ bột cacao.", rating = 4.9, sold = 410, imageKey = "tiramisu"),
        Product("cupcakes", "Cupcake 4 vị", "cupcake", 120_000, false, unit = "hộp 4 cái", description = "Vani, socola, dâu và trà xanh trong một hộp, hợp làm quà.", rating = 4.7, sold = 260, imageKey = "cupcakes"),
        Product("pastry", "Croissant & cookie", "ngot", 45_000, false, unit = "phần", description = "Croissant bơ Pháp nướng mỗi sáng kèm hai cookie hạnh nhân.", rating = 4.6, sold = 380, imageKey = "pastry"),
    )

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
                imageKey = "floral", status = OrderStatus.QUOTED, total = 520_000, receiveAt = at(2, 16), createdAt = at(-2, 9),
                quoteNote = "Tiệm thêm hoa kem hồng phấn quanh tầng dưới, tặng kèm nến."),
            Order("DH1024", lan.uid, lan.name, lan.phone,
                lines = listOf(line("strawberry", "18cm · Vani", 1, 310_000, "Mừng sinh nhật"), line("cupcakes", "hộp 4 cái", 2, 120_000)),
                imageKey = "strawberry", status = OrderStatus.IN_PROGRESS, subtotal = 550_000, total = 550_000,
                delivery = DeliveryMethod.SHIP, address = lan.address, receiveAt = at(0, 17), createdAt = at(-1, 20)),
            Order("DH1017", lan.uid, lan.name, lan.phone, lines = listOf(line("passion", "16cm · Vani", 1, 230_000)),
                imageKey = "passion", status = OrderStatus.DONE, subtotal = 230_000, total = 230_000,
                receiveAt = at(-7, 10), createdAt = at(-8, 15), completedAt = at(-7, 10)),
            Order("DH1031", "c-ha", "Trần Thu Hà", "0987 111 222", lines = listOf(line("passion", "18cm · Vani", 1, 290_000)),
                imageKey = "passion", status = OrderStatus.WAITING, subtotal = 290_000, shippingFee = 20_000, total = 310_000,
                delivery = DeliveryMethod.SHIP, address = "Phường Tân Thịnh", receiveAt = at(0, 16), createdAt = at(0, 8, 15)),
            Order("YC0157", "c-minh", "Lê Văn Minh", "0978 333 444", isCustom = true,
                custom = CustomSpec("20cm", "2 tầng", "Vani", "Kem tươi", "Hồng phấn", "Mừng thọ Bà 80", "400–600k"),
                imageKey = "floral", status = OrderStatus.WAITING, receiveAt = at(2, 10), createdAt = at(0, 7, 40), note = "Ít ngọt."),
            Order("DH1029", "c-toan", "Phạm Quốc Toàn", "0966 555 666", lines = listOf(line("redvelvet", "18cm · Vani", 1, 350_000)),
                imageKey = "redvelvet", status = OrderStatus.READY, subtotal = 350_000, total = 350_000,
                receiveAt = at(0, 14, 30), createdAt = at(-1, 11)),
            Order("DH1026", "c-anh", "Đỗ Mai Anh", "0955 777 888", lines = listOf(line("tiramisu", "miếng", 4, 65_000)),
                imageKey = "tiramisu", status = OrderStatus.IN_PROGRESS, subtotal = 260_000, total = 260_000,
                delivery = DeliveryMethod.SHIP, address = "Phường Quang Trung", receiveAt = at(0, 18), createdAt = at(0, 9)),
        )
        // Đơn đã hoàn thành trong 7 ngày gần nhất, để có số liệu doanh thu
        val daily = listOf(1_800_000L, 2_300_000, 1_600_000, 3_100_000, 3_400_000, 2_200_000, 1_890_000)
        val sample = listOf("strawberry", "chocolate", "matcha", "floral", "redvelvet", "passion", "cupcakes")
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
