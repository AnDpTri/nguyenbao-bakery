package vn.nguyenbao.bakery.data.seed

import vn.nguyenbao.bakery.domain.model.MoneyMethod
import vn.nguyenbao.bakery.domain.model.LogEntry
import vn.nguyenbao.bakery.domain.model.LogType
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.QuoteItem
import vn.nguyenbao.bakery.domain.model.ShopConfig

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
import vn.nguyenbao.bakery.domain.model.needsTalk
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

    /** Thực đơn theo ảnh bánh thật; tên và mô tả do Gemini viết từ ảnh. Thành phần để trống tới khi tiệm khai báo.
     *  Giá bánh kem ở đây chỉ để dựng phiếu chốt của đơn mẫu; thực đơn khách thấy là [products], bánh kem không có giá. */
    private val menu = listOf(
        Product("bow", "Bánh kem nơ hồng", "kem", 320_000, true, description = "Bánh kem trắng viền sò nổi, điểm nơ hồng, hạt bi nhỏ và cây nến ở giữa.", bestSeller = true, imageKey = "bow"),
        Product("mango", "Bánh kem xoài nho xanh", "kem", 290_000, true, description = "Bánh kem trắng phủ sốt vàng chảy, bày xoài, nho xanh và bánh quy xoắn.", imageKey = "mango"),
        Product("bento", "Bánh bento nơ hồng", "kem", 120_000, false, unit = "hộp", description = "Bánh nhỏ gọn trong hộp, viền kem sò, chữ hồng kèm tim nhỏ và bốn nơ ruy băng.", bestSeller = true, imageKey = "bento"),
        Product("twenty", "Bánh kem tuổi 20", "kem", 280_000, true, description = "Bánh kem trắng ngà, vẽ người que vui nhộn kèm dòng chữ 20 Kicking out 19.", imageKey = "twenty"),
        Product("couple", "Bánh kem cặp đôi", "kem", 250_000, true, description = "Bánh kem trắng mịn, vẽ đôi nhân vật vui nhộn, tim đỏ cùng lời chúc sinh nhật.", imageKey = "couple"),
        Product("burger", "Bánh burger vừng", "man", 25_000, false, unit = "cái", description = "Vỏ bánh vàng rắc vừng trắng, kẹp xà lách tươi và sốt phủ trên nhân.", imageKey = "burger"),
        Product("pizza", "Pizza mini xúc xích", "man", 25_000, false, unit = "cái", description = "Pizza mini phủ phô mai tan chảy cùng xúc xích thái lát và hạt ngô.", bestSeller = true, imageKey = "pizza"),
        Product("floss", "Bánh mì ruốc hành", "man", 30_000, false, unit = "cái", description = "Bánh mì mềm phết sốt vàng, rắc hành lá và phủ ruốc dày hai đầu.", imageKey = "floss"),
        Product("brioche", "Bánh mì hoa cúc", "ngot", 45_000, false, unit = "ổ", description = "Bánh mì thắt bím nướng vàng đều, rắc hạnh nhân lát và vừng trắng.", imageKey = "brioche"),
    )

    val products = menu.map { it.withoutAskPrice() }

    /**
     * Bánh tiệm đã làm, ảnh từ trang Facebook của tiệm (cùng ảnh với ShopCakeGallery). Tên và mô tả viết theo ảnh, giá liên hệ.
     * Thực đơn thật nạp từ trang quản trị web. Danh sách phải khớp web-admin/src/lib/shop-photos.ts.
     */
    val shopCakes = listOf(
        cake(18, "Bánh Người Nhện xanh biển", "Bánh kem xanh biển cắm hình Người Nhện và thành phố, bên dưới có xe đua, mèo máy và chữ Happy Birthday."),
        cake(19, "Bánh trái cây nơ dây", "Mặt bánh phủ bột ca cao, viền dâu tươi cắt miếng quanh rìa, thân kem mộc buộc nơ dây thừng."),
        cake(20, "Bánh cầu vồng bé gái", "Bánh cao nhiều tầng hồng phấn, cắm hình bé gái, bóng tròn và cầu vồng, hợp tiệc sinh nhật của bé."),
        cake(21, "Bánh nhóm thú vẽ nét", "Nền kem trắng vẽ nét đen một nhóm bạn thú đang cười, má hồng nhỏ xinh. Viết lời chúc trên đế."),
        cake(23, "Bánh cặp đôi tim đỏ", "Vẽ nét đôi cô dâu chú rể bên trái tim đỏ, cắm chữ Happy Birthday bạc. Hợp dịp kỷ niệm của hai người."),
        cake(26, "Bánh mèo cam tạo hình", "Bánh tạo hình chú mèo cam nằm, lông xù bằng kem bắt từng sợi, mắt tròn má hồng."),
        cake(27, "Bánh kỳ lân ngủ", "Bánh tạo hình kỳ lân trắng đang ngủ, lông kem xù, mõm hồng và chiếc sừng nâu nhỏ."),
        cake(29, "Bánh bò xanh tạo hình", "Chú bò xanh ngồi bụng kem, mắt to long lanh, lông kem bắt từng sợi. Hợp tuổi Sửu và các bé."),
        cake(30, "Bánh cầu vồng chữ Love", "Bánh hồng điểm dâu tươi, cắm mèo nơ, gấu ôm tim, cầu vồng và chữ Love đỏ."),
        cake(31, "Bánh mèo xanh vẽ nét", "Nền xanh nhạt vẽ chú mèo mặt tỉnh bơ, điểm tim đỏ quanh viền, chừa chỗ viết lời chúc vui."),
        cake(32, "Bánh vòng nhân vật nhiều màu", "Vòng các nhân vật mắt tròn đủ màu xếp quanh mặt bánh, hợp tặng cả nhóm bạn."),
        cake(33, "Bánh bó hoa hồng phấn", "Bánh kem như một bó hoa: mặt hoa hồng phấn, bọc lưới trắng và nơ mảnh quanh thân."),
        cake(35, "Bánh túi lộc thỏi vàng", "Túi lộc đỏ đầy tiền vàng, có thần tài và nơ vàng. Hợp khai trương, năm mới."),
        cake(36, "Bánh mèo thần tài", "Mèo thần tài ngồi giữa thỏi vàng, quạt đỏ và câu đối, thân kem đỏ chảy. Hợp khai trương."),
        cake(37, "Bánh làng Giáng sinh", "Bánh chữ nhật lớn dựng cả làng Noel: ông già Noel, cây thông, người tuyết và hộp quà."),
        cake(38, "Bánh hoa hồng cam và bướm", "Hoa hồng cam bắt kem nở trên mặt bánh trắng, điểm bướm vàng, chừa giữa để viết lời chúc."),
        cake(39, "Bánh mặt heo hồng", "Mặt chú heo hồng tai nhọn, mũi tròn, vẽ nét gọn trên nền kem mịn."),
        cake(40, "Bánh hồng viền hoa nhỏ", "Bánh hồng phấn viền hoa nhỏ li ti quanh mặt và chân, nhẹ nhàng, hợp tặng cô và mẹ."),
        cake(41, "Bánh hai tầng ren hồng", "Hai tầng hồng phấn, ren kem rủ từng nhịp, điểm ngọc trai và nơ trắng."),
        cake(42, "Bánh mặt gấu nâu", "Mặt chú gấu nâu há miệng cười, tai tròn nổi, vẽ nét trên nền kem nâu mịn."),
        cake(43, "Bánh tim vòng hoa màu", "Vòng hoa kem xanh, cam, tím xếp thành hình tim trên nền trắng, chừa giữa để viết lời chúc."),
        cake(44, "Bánh ren vương miện", "Bánh hồng viền ren trắng cam, đặt vương miện ánh vàng ở giữa."),
        cake(45, "Bánh lịch vuông hoa hồng", "Bánh vuông vẽ tờ lịch, khoanh đúng ngày cần nhớ, hoa hồng kem lớn ở các góc và nơ ruy băng."),
    )
    private fun cake(photo: Int, name: String, about: String) =
        Product("tiem-$photo", name, "kem", 0, true, description = about, imageKey = "shop_$photo")

    /** Giá vốn mẫu để thử phần tính lãi gộp (chỉ dùng ở bản demo) */
    val costs = products.filterNot { it.needsTalk }.associate { it.id to it.price * 45 / 100 / 1000 * 1000 } + ("pizza" to 19_000L)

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
                imageKey = "bow", status = OrderStatus.QUOTED, subtotal = 520_000, total = 520_000,
                quoteItems = listOf(QuoteItem("Bánh 2 tầng 20cm, cốt socola", 440_000), QuoteItem("Hoa kem hồng phấn quanh tầng dưới", 80_000)), receiveAt = at(2, 16), createdAt = at(-2, 9),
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
            Order("DH1032", "c-bich", "Vũ Ngọc Bích", "0922 818 181", lines = listOf(line("burger", "cái", 6, products.first { it.id == "burger" }.price)),
                imageKey = "burger", status = OrderStatus.WAITING, subtotal = products.first { it.id == "burger" }.price * 6, total = products.first { it.id == "burger" }.price * 6,
                receiveAt = at(0, 17), createdAt = at(0, 8, 30)),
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
        // Tình huống thường gặp để thử trang Tổng quan: khách tới dịp năm trước, đơn bị hủy, đơn dùng voucher
        val soon = TimeUtil.today().plusDays(9).minusYears(1); val sooner = TimeUtil.today().plusDays(5).minusYears(1)
        fun on(d: java.time.LocalDate, h: Int) = TimeUtil.toMillis(d, LocalTime.of(h, 0))
        list += Order("DH0712", "c-thao", "Lý Phương Thảo", "0944 121 212", lines = listOf(line("bow", "18cm · Vani", 1, 380_000, "Mừng sinh nhật Bống")), imageKey = "bow",
            status = OrderStatus.DONE, subtotal = 380_000, total = 380_000, receiveAt = on(soon, 16), createdAt = on(soon.minusDays(2), 9), completedAt = on(soon, 16))
        list += Order("DH0698", "c-son", "Đinh Công Sơn", "0933 454 545", lines = listOf(line("couple", "16cm · Vani", 1, 250_000)), imageKey = "couple",
            status = OrderStatus.DONE, subtotal = 250_000, total = 250_000, receiveAt = on(sooner, 10), createdAt = on(sooner.minusDays(1), 9), completedAt = on(sooner, 10))
        list += Order("DH1001", "c-ha", "Trần Thu Hà", "0987 111 222", lines = listOf(line("bow", "16cm · Vani", 1, 320_000)), imageKey = "bow", status = OrderStatus.DONE,
            subtotal = 320_000, discount = 30_000, total = 290_000, note = "Voucher: Noel giảm 30.000đ", receiveAt = at(-4, 15), createdAt = at(-5, 9), completedAt = at(-4, 15))
        list += Order("DH1002", "c-minh", "Lê Văn Minh", "0978 333 444", lines = listOf(line("pizza", "cái", 4, 25_000)), imageKey = "pizza", status = OrderStatus.DONE,
            subtotal = 100_000, total = 100_000, receiveAt = at(-2, 11), createdAt = at(-3, 9), completedAt = at(-2, 11))
        list += Order("DH1019", "c-bich", "Vũ Ngọc Bích", "0922 818 181", lines = listOf(line("mango", "16cm · Vani", 1, 290_000)), imageKey = "mango", status = OrderStatus.CANCELLED,
            subtotal = 290_000, total = 290_000, cancelledBy = Side.CUSTOMER.key, cancelReason = "Chờ lâu chưa thấy tiệm xác nhận", receiveAt = at(-5, 17), createdAt = at(-6, 8))
        list += Order("DH1022", "c-long", "Hoàng Đức Long", "0911 727 272", lines = listOf(line("twenty", "20cm · Vani", 1, 400_000)), imageKey = "twenty", status = OrderStatus.CANCELLED,
            subtotal = 400_000, total = 400_000, cancelledBy = Side.SHOP.key, cancelReason = "Ngày này tiệm đã kín lịch", receiveAt = at(-1, 9), createdAt = at(-3, 10))
        list += Order("DH1030", "c-yen", "Ngô Hải Yến", "0905 636 363", lines = listOf(line("twenty", "18cm · Vani", 1, 340_000)), imageKey = "twenty", status = OrderStatus.AWAITING_DEPOSIT,
            payment = PaymentMethod.DEPOSIT, subtotal = 340_000, total = 340_000, receiveAt = at(1, 17), createdAt = at(-1, 19))
        list += Order("YC0155", "c-tam", "Bùi Thanh Tâm", "0967 909 090", isCustom = true, custom = CustomSpec("18cm", "1 tầng", "Vani", "Kem phô mai", "Trắng kem", "Mừng tân gia", "250–400k"),
            imageKey = "couple", status = OrderStatus.QUOTED, subtotal = 360_000, total = 360_000, quoteUntil = TimeUtil.now() + 4 * 3_600_000L, receiveAt = at(3, 10), createdAt = at(-1, 10))
        // Đơn đã hoàn thành trong 7 ngày gần nhất: ghép từ món và giá thật trong thực đơn mẫu, hạt ngẫu nhiên cố định
        val rnd = kotlin.random.Random(1912)
        val names = listOf("Vũ Ngọc Bích", "Hoàng Đức Long", "Bùi Thanh Tâm", "Ngô Hải Yến", "Đinh Công Sơn", "Lý Phương Thảo")
        var no = 940
        for (day in -6L..0L) repeat(if (day == 0L) 1 else 1 + rnd.nextInt(4)) { k ->
            val lines = menu.shuffled(rnd).take(1 + rnd.nextInt(2)).map { p ->
                val size = if (p.sized) rnd.nextInt(3) else 0
                OrderLine(p.id, p.name, if (p.sized) "${ShopConfig.sizes[size].label} · Vani" else p.unit, if (p.sized) 1 else 1 + rnd.nextInt(4),
                    Pricing.quoted(p, size, emptyList()), sizeIndex = size)
            }
            val sum = lines.sumOf { it.unitPrice * it.quantity }
            val who = names[(no + k) % names.size]
            val hour = if (day == 0L) 7 else 9 + k * 2
            list += Order("DH0${no++}", "c-${who.hashCode() and 0xffff}", who, "0900 000 0${10 + no % 90}", lines = lines, imageKey = lines[0].productId,
                status = OrderStatus.DONE, subtotal = sum, total = sum, receiveAt = at(day, hour), createdAt = at(day - 1, 15 + k), completedAt = at(day, hour, 10 + k))
        }
        fun Order.said(type: LogType, text: String = "", amount: Long = 0, ref: String = "", side: Side = Side.CUSTOMER) =
            copy(log = log + LogEntry(TimeUtil.now() - 2 * 60_000, type, side, if (side == Side.CUSTOMER) userId else "sample", if (side == Side.CUSTOMER) customerName else "Dữ liệu mẫu",
                text, amount, if (amount > 0) MoneyMethod.TRANSFER else null, ref))
        // Mở app buổi sáng sớm thì các mốc "hôm nay 9 giờ" chưa tới: kéo giờ đặt về quá khứ
        val latest = TimeUtil.now() - 3_600_000L
        return list.map { it.copy(createdAt = minOf(it.createdAt, latest)).asTalk(products).withSampleLog().withoutAskPrice(products) }.map { o ->
            when (o.id) {
                "DH1030" -> o.said(LogType.TRANSFER_REPORTED, amount = o.deposit, ref = "FT26360118204")
                // Đã trao đổi xong, chờ tiệm gửi phiếu chốt
                "YC0157" -> o.said(LogType.MESSAGE, "Tiệm chào anh. Bánh mừng thọ mình cần khoảng mấy người ăn, có làm ít ngọt không, và chữ trên bánh ghi thế nào ạ?", side = Side.SHOP)
                    .said(LogType.MESSAGE, "Ít ngọt thôi tiệm nhé, khoảng 14 người ăn. Chữ là Mừng thọ Bà 80.").copy(talk = 2)
                "DH1026" -> o.said(LogType.MESSAGE, "Tiệm cho mình thêm 10 gói tương ớt nhé.")
                else -> o
            }
        }
    }

    const val NEXT_ORDER_NUMBER = 1033
    const val NEXT_CUSTOM_NUMBER = 158
}
