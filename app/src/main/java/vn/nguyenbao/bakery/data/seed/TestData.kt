package vn.nguyenbao.bakery.data.seed

import vn.nguyenbao.bakery.domain.model.ProductStatus

import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random
import vn.nguyenbao.bakery.domain.model.Category
import vn.nguyenbao.bakery.domain.model.CustomSpec
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderLine
import vn.nguyenbao.bakery.domain.model.OrderStatus
import vn.nguyenbao.bakery.domain.model.PaymentMethod
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.util.TimeUtil

/**
 * Bộ dữ liệu THỬ NGHIỆM theo mục 4.2 của đề cương: cộng với thực đơn mẫu thì đủ trên 100 bánh, 10 danh mục, 50 đơn.
 * Tên khách, số điện thoại, giá đều là số liệu giả. Ảnh dùng lại 16 ảnh bánh có sẵn trong app.
 * Mã luôn bắt đầu bằng "tn-" (bánh, danh mục, khách) hoặc "TN" (đơn) để gỡ sạch được.
 * Sinh theo hạt ngẫu nhiên cố định nên lần nạp nào cũng ra cùng một bộ.
 */
object TestData {
    const val PREFIX = "tn-"
    const val ORDER_PREFIX = "TN"
    const val CUSTOM_IMAGE = "bow"

    private class Theme(val slug: String, val name: String, val image: String, val price: Long, val desc: String)
    private class Flavor(val name: String, val desc: String, val ingredients: String, val extra: Long)
    private class Group(val category: Category, val sized: Boolean, val unit: String, val themes: List<Theme>, val flavors: List<Flavor>)

    private const val BASE = "Bột mì, trứng, sữa, bơ, đường, kem tươi"
    // Bánh kem chọn vị (vani, socola, trà xanh) lúc đặt, nên hai bản của một mẫu khác nhau ở cách trang trí
    private val cream = listOf(
        Flavor("bản gọn", "Trang trí gọn, ít kem.", BASE, 0),
        Flavor("thêm hoa kem", "Thêm viền hoa kem quanh bánh.", BASE, 30_000),
    )
    private val bento = listOf(
        Flavor("cốt vani", "Cốt vani mềm, kem tươi ít ngọt.", "$BASE, vani", 0),
        Flavor("cốt socola", "Cốt socola đậm, kem tươi ít ngọt.", "$BASE, bột ca cao", 10_000),
    )
    private val fruit = listOf(
        Flavor("kem tươi", "Lớp kem tươi mỏng, vị trái cây rõ.", "$BASE, trái cây tươi", 0),
        Flavor("kem phô mai", "Kem phô mai béo nhẹ, cân vị chua của trái cây.", "$BASE, phô mai kem, trái cây tươi", 30_000),
    )
    private val savory = listOf(
        Flavor("cỡ thường", "Một suất ăn nhẹ.", "Bột mì, phô mai, sốt cà chua, xúc xích, ngô", 0),
        Flavor("nhiều phô mai", "Gấp đôi phô mai kéo sợi.", "Bột mì, phô mai mozzarella, sốt cà chua, xúc xích, ngô", 10_000),
    )

    private fun cat(slug: String, label: String, image: String, order: Int) = Category("${PREFIX}dm-$slug", label, image, order)

    private val groups = listOf(
        Group(cat("be", "Sinh nhật bé", "baby", 11), true, "", listOf(
            Theme("be-trai", "Bánh bé trai xanh trời", "baby", 300_000, "Tông xanh trời dịu cho tiệc của bé trai."),
            Theme("bong-bay", "Bánh bóng bay HBD", "balloon", 310_000, "Chùm bóng bay và dòng HBD nổi."),
            Theme("hoi-ban", "Bánh hội bạn vui nhộn", "funny", 270_000, "Hình vẽ ngộ nghĩnh cho nhóm bạn nhỏ."),
            Theme("thoi-noi", "Bánh thôi nôi", "baby", 330_000, "Bánh thôi nôi, ghi tên bé theo yêu cầu."),
            Theme("day-thang", "Bánh đầy tháng", "balloon", 320_000, "Bánh đầy tháng tông xanh nhạt."),
            Theme("mam-non", "Bánh lớp mầm non", "funny", 290_000, "Dễ cắt chia cho cả lớp."),
            Theme("sieu-quay", "Bánh siêu quậy", "funny", 280_000, "Nét vẽ tinh nghịch, chữ viết tay."),
        ), cream),
        Group(cat("bo-me", "Tặng bố mẹ, ông bà", "grandpa", 12), true, "", listOf(
            Theme("tang-ong", "Bánh mừng thọ ông", "grandpa", 350_000, "Hình ông và trái cây tươi quanh viền."),
            Theme("tang-ba", "Bánh mừng thọ bà", "fruit", 350_000, "Trái cây tươi phủ mặt, dễ ăn cho người lớn tuổi."),
            Theme("tang-bo", "Bánh tặng bố", "grandpa", 330_000, "Màu trầm, chữ viết theo yêu cầu."),
            Theme("tang-me", "Bánh tặng mẹ", "bow", 330_000, "Nơ hồng nhạt, viền kem sò."),
            Theme("hieu-hy", "Bánh sum họp gia đình", "fruit", 360_000, "Cỡ lớn cho bữa cơm nhiều thế hệ."),
            Theme("ngay-cua-me", "Bánh Ngày của Mẹ", "bow", 340_000, "Hợp dịp 8/3, 20/10 và Ngày của Mẹ."),
            Theme("tuoi-60", "Bánh lục tuần", "grandpa", 370_000, "Bánh mừng tuổi 60."),
        ), cream),
        Group(cat("doi", "Kỷ niệm, cặp đôi", "couple", 13), true, "", listOf(
            Theme("ky-niem", "Bánh kỷ niệm ngày yêu", "couple", 280_000, "Đôi nhân vật vẽ tay và tim đỏ."),
            Theme("cau-hon", "Bánh cầu hôn", "bow", 340_000, "Nơ ruy băng và nến ở giữa."),
            Theme("ngay-cuoi", "Bánh kỷ niệm ngày cưới", "couple", 350_000, "Ghi số năm và tên hai người."),
            Theme("valentine", "Bánh Valentine", "bow", 300_000, "Hợp dịp 14/2."),
            Theme("ban-than", "Bánh bạn thân", "funny", 260_000, "Hình vẽ hội bạn, chữ tuỳ ý."),
            Theme("tuoi-doi-muoi", "Bánh chào tuổi mới", "twenty", 290_000, "Số tuổi vẽ tay theo yêu cầu."),
            Theme("tot-nghiep", "Bánh tốt nghiệp", "twenty", 310_000, "Chúc mừng tân cử nhân."),
        ), cream),
        Group(cat("bento", "Bento mini", "bento", 14), false, "hộp", listOf(
            Theme("bento-no", "Bento nơ xinh", "bento", 120_000, "Bánh nhỏ một đến hai người ăn."),
            Theme("bento-tim", "Bento tim hồng", "bento", 125_000, "Tim nhỏ và chữ hồng."),
            Theme("bento-20", "Bento số tuổi", "twenty", 130_000, "Số tuổi vẽ tay trên mặt bánh."),
            Theme("bento-doi", "Bento cặp đôi", "couple", 130_000, "Đôi nhân vật vẽ tay cỡ nhỏ."),
            Theme("bento-ban", "Bento hội bạn", "funny", 125_000, "Quà gọn cho bạn cùng lớp."),
            Theme("bento-cam-on", "Bento cảm ơn", "bento", 120_000, "Thay lời cảm ơn thầy cô, đồng nghiệp."),
            Theme("bento-xin-loi", "Bento xin lỗi", "bento", 120_000, "Một câu xin lỗi viết bằng kem."),
        ), bento),
        Group(cat("trai-cay", "Bánh trái cây", "mango", 15), true, "", listOf(
            Theme("xoai", "Bánh kem xoài", "mango", 300_000, "Xoài chín cắt miếng, sốt xoài phủ mặt."),
            Theme("nho", "Bánh kem nho xanh", "mango", 310_000, "Nho xanh giòn không hạt."),
            Theme("dau-xoai", "Bánh kem dâu xoài", "fruit", 330_000, "Dâu tây và xoài xếp vòng."),
            Theme("thap-cam", "Bánh trái cây thập cẩm", "fruit", 340_000, "Trái cây theo mùa."),
            Theme("viet-quat", "Bánh kem việt quất", "fruit", 350_000, "Việt quất và dâu tây."),
            Theme("nhiet-doi", "Bánh nhiệt đới", "mango", 320_000, "Xoài, nho và bánh quy xoắn."),
            Theme("it-ngot", "Bánh trái cây ít ngọt", "fruit", 320_000, "Giảm nửa đường so với công thức thường."),
        ), fruit),
        Group(cat("tai-loc", "Tài lộc, khai trương", "money", 16), true, "", listOf(
            Theme("phat-tai", "Bánh phát tài", "money", 380_000, "Trang trí tiền chúc tài lộc."),
            Theme("xe-hop", "Bánh xế hộp", "car", 400_000, "Mô hình xe hơi trên mặt bánh."),
            Theme("khai-truong", "Bánh khai trương", "money", 420_000, "Ghi tên cửa hàng theo yêu cầu."),
            Theme("thang-chuc", "Bánh mừng thăng chức", "car", 390_000, "Chúc mừng vị trí mới."),
            Theme("tan-gia", "Bánh mừng tân gia", "money", 400_000, "Chúc nhà mới đủ đầy."),
            Theme("tat-nien", "Bánh tất niên công ty", "money", 430_000, "Cỡ lớn cho tiệc cuối năm."),
            Theme("sinh-nhat-sep", "Bánh sinh nhật sếp", "car", 410_000, "Trang trọng, chữ viết theo yêu cầu."),
        ), cream),
        Group(cat("pizza", "Pizza và đồ mặn", "pizza", 17), false, "cái", listOf(
            Theme("pizza-xuc-xich", "Pizza xúc xích ngô", "pizza", 30_000, "Pizza mini nướng trong ngày."),
            Theme("pizza-ba-chi", "Pizza ba chỉ xông khói", "pizza", 35_000, "Ba chỉ xông khói giòn cạnh."),
            Theme("pizza-hai-san", "Pizza hải sản", "pizza", 40_000, "Tôm và mực nhỏ."),
            Theme("burger-bo", "Burger bò vừng", "burger", 35_000, "Nhân bò, xà lách và sốt."),
            Theme("burger-ga", "Burger gà giòn", "burger", 32_000, "Gà chiên giòn, sốt mayonnaise."),
            Theme("ruoc-pho-mai", "Bánh ruốc phô mai", "floss", 32_000, "Ruốc dày, hành lá."),
            Theme("hoa-cuc-mini", "Hoa cúc mini", "brioche", 28_000, "Bánh mì thắt bím cỡ nhỏ."),
        ), savory),
    )

    val categories: List<Category> = groups.map { it.category }

    /** Thực đơn khách thấy: bánh kem không có giá */
    val products: List<Product> by lazy { menu.map { it.withoutAskPrice() } }

    /** Có giá mẫu, chỉ để dựng phiếu chốt của đơn thử */
    private val menu: List<Product> by lazy {
        val start = LocalDate.of(2026, 11, 1)
        var n = 0
        groups.flatMap { g -> g.themes.flatMap { t -> g.flavors.map { f ->
            n++
            // Món mặn dùng sẵn thành phần theo từng loại, không áp công thức pizza cho mọi món
            val ingredients = if (t.image == "pizza" || t.image in setOf("burger", "floss", "brioche")) savoryIngredients(t.slug, f) else f.ingredients
            Product(
                id = PREFIX + t.slug + if (f === g.flavors[0]) "-1" else "-2",
                name = "${t.name} ${f.name}", categoryId = g.category.id, price = t.price + f.extra, sized = g.sized, unit = g.unit,
                description = "${t.desc} ${f.desc}",
                imageKey = t.image, status = if (n % 17 != 0) ProductStatus.SELLING else ProductStatus.STOPPED, ingredients = ingredients, sku = "TN-%03d".format(n),
                createdAt = TimeUtil.toMillis(start.plusDays((n / 2).toLong()), LocalTime.of(8, 0)),
            )
        } } }
    }

    private fun savoryIngredients(slug: String, f: Flavor): String {
        val base = when (slug) {
            "pizza-ba-chi" -> "Bột mì, phô mai, sốt cà chua, ba chỉ xông khói"
            "pizza-hai-san" -> "Bột mì, phô mai, sốt cà chua, tôm, mực"
            "burger-bo" -> "Bột mì, vừng, thịt bò, xà lách, sốt mayonnaise (trứng)"
            "burger-ga" -> "Bột mì, vừng, thịt gà, xà lách, sốt mayonnaise (trứng)"
            "ruoc-pho-mai" -> "Bột mì, trứng, sữa, ruốc thịt lợn, phô mai, hành lá"
            "hoa-cuc-mini" -> "Bột mì, trứng, sữa, bơ, hạnh nhân, vừng"
            else -> "Bột mì, phô mai, sốt cà chua, xúc xích, ngô"
        }
        return if (f.extra > 0) "$base, phô mai mozzarella" else base
    }

    val customers: List<UserProfile> = listOf(
        "Trần Thu Hà" to "Phường Tân Thịnh", "Lê Văn Minh" to "Phường Quang Trung", "Phạm Quốc Toàn" to "Phường Hoàng Văn Thụ",
        "Đỗ Mai Anh" to "Phường Đồng Quang", "Vũ Ngọc Bích" to "Phường Túc Duyên", "Hoàng Đức Long" to "Phường Gia Sàng",
        "Bùi Thanh Tâm" to "Phường Phan Đình Phùng", "Ngô Hải Yến" to "Phường Trưng Vương", "Đinh Công Sơn" to "Phường Tân Lập",
        "Lý Phương Thảo" to "Phường Thịnh Đán",
    ).mapIndexed { i, (name, ward) ->
        val no = "%02d".format(i + 1)
        UserProfile("${PREFIX}khach-$no", name, "khach$no@example.com", "09000000$no", "$ward, Thái Nguyên")
    }

    private val customTexts = listOf("Mừng thọ Bà 80", "Happy Birthday", "Mừng sinh nhật Mẹ", "Kỷ niệm 10 năm", "Chúc mừng tân gia",
        "Bé Bông 3 tuổi", "Cảm ơn thầy cô", "Khai trương hồng phát")

    /** 50 đơn: 42 đơn bánh có sẵn và 8 yêu cầu đặt riêng, trải 45 ngày gần đây tới 4 ngày sau, đủ mọi trạng thái. */
    fun orders(today: LocalDate = TimeUtil.today()): List<Order> {
        val rnd = Random(4242)
        fun at(day: Int, hour: Int) = TimeUtil.toMillis(today.plusDays(day.toLong()), LocalTime.of(hour, 0))
        val sellable = menu.filter { it.available }
        return (1..50).map { n ->
            val id = ORDER_PREFIX + "%03d".format(n)
            val who = customers[(n * 7) % customers.size]
            val custom = n % 6 == 0
            val ship = rnd.nextBoolean()
            // 12 đơn cuối còn đang xử lý (nhận từ hôm nay tới 4 ngày sau), còn lại đã xong hoặc đã huỷ
            val active = n > 38
            val day = if (active) n % 5 else -45 + n
            val status = when {
                !active -> if (n % 9 == 0) OrderStatus.CANCELLED else OrderStatus.DONE
                custom -> if (n % 4 == 0) OrderStatus.QUOTED else OrderStatus.WAITING
                n == 44 -> OrderStatus.CONFIRMED
                n == 49 -> OrderStatus.AWAITING_DEPOSIT
                n % 4 == 0 -> OrderStatus.WAITING
                n % 4 == 1 -> OrderStatus.IN_PROGRESS
                n % 4 == 2 -> OrderStatus.READY
                else -> OrderStatus.DELIVERING
            }
            val shipping = ship || status == OrderStatus.DELIVERING
            val delivery = if (shipping) DeliveryMethod.SHIP else DeliveryMethod.PICKUP
            val receive = at(day, listOf(10, 14, 17, 19)[rnd.nextInt(4)])
            val created = at(minOf(day - if (custom) 3 else 1, -1), 8 + rnd.nextInt(10))
            val done = status == OrderStatus.DONE
            val cancelled = status == OrderStatus.CANCELLED
            val base = Order(id, who.uid, who.name, who.phone, isCustom = custom, status = status, delivery = delivery,
                address = if (shipping) who.address else "", payment = if (custom || n == 49) PaymentMethod.DEPOSIT else PaymentMethod.COD,
                receiveAt = receive, createdAt = created, completedAt = if (done) receive else 0,
                cancelReason = if (cancelled) "Khách đổi ngày tổ chức" else "", cancelledBy = if (cancelled) "customer" else "")
            if (custom) {
                val size = rnd.nextInt(ShopConfig.customSizes.size)
                val tiers = rnd.nextInt(2)
                val price = if (status == OrderStatus.WAITING) 0 else ShopConfig.customSizes[size].second + ShopConfig.customTiers[tiers].second
                base.copy(
                    custom = CustomSpec(ShopConfig.customSizes[size].first, ShopConfig.customTiers[tiers].first,
                        ShopConfig.customBases[rnd.nextInt(4)], ShopConfig.customFillings[rnd.nextInt(3)], ShopConfig.customColors[rnd.nextInt(6)].first,
                        customTexts[n / 6 - 1], ShopConfig.customBudgets[rnd.nextInt(4)]),
                    imageKey = CUSTOM_IMAGE, subtotal = price, total = price,
                    quoteNote = if (price > 0) "Giá gồm nến và dao đĩa." else "")
            } else {
                val lines = sellable.shuffled(rnd).take(1 + rnd.nextInt(3)).map { p ->
                    val size = if (p.sized) rnd.nextInt(3) else 0
                    OrderLine(p.id, p.name, if (p.sized) "${ShopConfig.sizes[size].label} · ${ShopConfig.flavors[rnd.nextInt(3)]}" else p.unit,
                        if (p.sized) 1 else 1 + rnd.nextInt(4), Pricing.quoted(p, size, emptyList()), sizeIndex = size)
                }
                val subtotal = lines.sumOf { it.unitPrice * it.quantity }
                val fee = if (shipping && subtotal < ShopConfig.FREE_SHIP_FROM) ShopConfig.SHIPPING_FEE else 0
                base.copy(lines = lines, imageKey = products.first { it.id == lines[0].productId }.imageKey,
                    subtotal = subtotal, shippingFee = fee, total = subtotal + fee)
            }
        }.map { it.asTalk(products).withSampleLog().withoutAskPrice(products) }
    }
}
