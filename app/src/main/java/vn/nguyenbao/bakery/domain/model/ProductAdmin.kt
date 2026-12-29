package vn.nguyenbao.bakery.domain.model

/** Trạng thái kinh doanh của một món. */
enum class ProductStatus(val label: String, val hint: String) {
    DRAFT("Bản nháp", "Đang soạn, khách chưa thấy"),
    SELLING("Đang bán", "Khách xem và đặt được"),
    SOLD_OUT("Tạm hết", "Khách vẫn thấy nhưng chưa đặt được"),
    STOPPED("Ngừng bán", "Ẩn khỏi thực đơn, giữ lại lịch sử"),
}

/** Các chất dễ gây dị ứng thường gặp trong bánh */
val Allergens = listOf("Gluten (bột mì)", "Trứng", "Sữa", "Đậu phộng", "Các loại hạt", "Đậu nành", "Vừng", "Hải sản")

/** Một lần sửa: ai, lúc nào, đổi gì, từ đâu thành gì, vì sao. */
data class ProductChange(val at: Long, val by: String, val field: String, val from: String, val to: String, val reason: String = "")

/** Phần chỉ quản trị thấy: giá vốn, ghi chú nội bộ, lịch sử sửa. Lưu tách khỏi thực đơn công khai. */
data class ProductPrivate(val id: String, val cost: Long = 0, val note: String = "", val history: List<ProductChange> = emptyList())

/** Một lần lưu: món trước và sau khi sửa ([before] null = thêm mới). */
data class ProductEdit(val before: Product?, val after: Product, val costBefore: Long = 0, val costAfter: Long = 0,
                       val noteBefore: String = "", val noteAfter: String = "")

object ProductRules {
    /** Việc phải xong mới được bán */
    fun blockers(p: Product): List<String> = buildList {
        if (p.name.trim().length < 2) add("Tên món")
        if (!p.needsTalk && p.price < 1_000) add("Giá bán")
        if (p.categoryId.isBlank()) add("Danh mục")
        if (p.description.trim().length < 20) add("Mô tả từ 20 ký tự")
        if (p.imageKey.isBlank() && p.imageUrl.isBlank()) add("Ảnh")
        if (!p.sized && p.unit.isBlank()) add("Đơn vị bán")
    }

    /** Thiếu thì vẫn bán được, nhưng khách hoặc tiệm chịu thiệt */
    fun warnings(p: Product, cost: Long): List<String> = buildList {
        if (p.ingredients.isBlank()) add("Thành phần")
        if (!p.allergensChecked) add("Khai báo dị ứng")
        if (p.storage.isBlank()) add("Bảo quản, hạn dùng")
        if (p.needsTalk) Unit // giá theo từng phiếu chốt, không có giá vốn chung
        else if (cost <= 0) add("Giá vốn")
        else if (cost >= p.price) add("Giá bán thấp hơn giá vốn")
    }

    /** Tỉ lệ lãi gộp trên giá bán (%), null khi chưa có giá vốn */
    fun margin(price: Long, cost: Long): Int? = if (cost <= 0 || price <= 0) null else ((price - cost) * 100 / price).toInt()

    /** Đổi giá theo phần trăm, làm tròn đến nghìn đồng */
    fun percent(price: Long, pct: Int): Long = ((price * (100 + pct) / 100 + 500) / 1000 * 1000).coerceAtLeast(1_000)

    /** So hai bản của món, ra danh sách thay đổi để ghi vào lịch sử */
    fun changes(e: ProductEdit, by: String, at: Long, reason: String): List<ProductChange> {
        val a = e.before; val b = e.after
        if (a == null) return listOf(ProductChange(at, by, "Thêm món", "", b.name, reason))
        fun row(field: String, x: String, y: String) = if (x == y) null else ProductChange(at, by, field, x.take(80), y.take(80), reason)
        fun hours(h: Int) = if (h == 0) "Không cần" else "$h giờ"
        fun limit(n: Int) = if (n == 0) "Không giới hạn" else "$n / ngày"
        return listOfNotNull(
            row("Trạng thái", a.status.label, b.status.label), row("Giá bán", a.price.vnd(), b.price.vnd()), row("Giá vốn", e.costBefore.vnd(), e.costAfter.vnd()),
            row("Tên", a.name, b.name), row("Mã hàng", a.sku, b.sku), row("Danh mục", a.categoryId, b.categoryId),
            row("Cách bán", if (a.sized) "Theo cỡ" else a.unit, if (b.sized) "Theo cỡ" else b.unit),
            row("Mô tả", a.description, b.description), row("Thành phần", a.ingredients, b.ingredients),
            row("Dị ứng", a.allergens.joinToString().ifBlank { if (a.allergensChecked) "Không có" else "Chưa khai báo" },
                b.allergens.joinToString().ifBlank { if (b.allergensChecked) "Không có" else "Chưa khai báo" }),
            row("Bảo quản", a.storage, b.storage), row("Đặt trước", hours(a.leadHours), hours(b.leadHours)), row("Mỗi ngày", limit(a.dailyLimit), limit(b.dailyLimit)),
            row("Ảnh", a.imageUrl.ifBlank { a.imageKey }, b.imageUrl.ifBlank { b.imageKey }),
            row("Tiệm gợi ý", if (a.bestSeller) "Có" else "Không", if (b.bestSeller) "Có" else "Không"),
            row("Ghi chú nội bộ", e.noteBefore, e.noteAfter),
        )
    }

    /** Số lượng món [productId] đã chốt cho ngày nhận bánh cùng ngày với [day]; bỏ qua đơn [exceptOrder] */
    fun booked(orders: List<Order>, productId: String, day: java.time.LocalDate, exceptOrder: String = ""): Int =
        orders.filter { it.id != exceptOrder && (it.status.isAgreed || it.status == OrderStatus.DONE) && vn.nguyenbao.bakery.util.TimeUtil.dateOf(it.receiveAt) == day }
            .sumOf { o -> o.lines.filter { it.productId == productId }.sumOf { it.quantity } }

    /** Món nào vượt sức làm trong ngày nếu nhận thêm đơn này */
    fun overLimit(o: Order, products: List<Product>, orders: List<Order>): List<String> {
        val day = vn.nguyenbao.bakery.util.TimeUtil.dateOf(o.receiveAt)
        return o.lines.groupBy { it.productId }.mapNotNull { (id, ls) ->
            val p = products.firstOrNull { it.id == id }?.takeIf { it.dailyLimit > 0 } ?: return@mapNotNull null
            val before = booked(orders, id, day, o.id); val add = ls.sumOf { it.quantity }
            if (before + add > p.dailyLimit) "${p.name}: đã nhận $before, đơn này thêm $add, sức làm ${p.dailyLimit} mỗi ngày" else null
        }
    }
}
