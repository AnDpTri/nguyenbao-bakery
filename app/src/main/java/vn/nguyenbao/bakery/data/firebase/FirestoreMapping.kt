package vn.nguyenbao.bakery.data.firebase

import com.google.firebase.firestore.DocumentSnapshot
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

/*
 * Chuyển đổi giữa model của app và tài liệu Firestore.
 * Viết tay (không dùng reflection) để tên trường trên Firestore rõ ràng và ổn định.
 *
 * Cấu trúc dữ liệu:
 *   users/{uid}          name, email, phone, address, role
 *   categories/{id}      label, imageKey, order
 *   products/{id}        name, categoryId, price, sized, unit, description, rating, sold,
 *                        bestSeller, imageKey, imageUrl, available
 *   orders/{id}          userId, customerName, ..., status, lines[], custom{}
 *   counters/orders      nextOrder, nextCustom   (cấp mã đơn DHxxxx / YC0xxx)
 */

object Col {
    const val USERS = "users"
    const val CATEGORIES = "categories"
    const val PRODUCTS = "products"
    const val ORDERS = "orders"
    const val COUNTERS = "counters"
}

private fun DocumentSnapshot.str(k: String) = getString(k).orEmpty()
private fun DocumentSnapshot.long(k: String) = getLong(k) ?: 0L
private fun Map<*, *>.str(k: String) = this[k] as? String ?: ""
private fun Map<*, *>.long(k: String) = (this[k] as? Number)?.toLong() ?: 0L

fun DocumentSnapshot.toUser(): UserProfile = UserProfile(
    uid = id, name = str("name"), email = str("email"), phone = str("phone"), address = str("address"),
    role = if (str("role") == Role.ADMIN.name) Role.ADMIN else Role.CUSTOMER,
)

fun DocumentSnapshot.toCategory(): Category = Category(id, str("label"), str("imageKey"), long("order").toInt())

fun Category.toMap(): Map<String, Any> = mapOf("label" to label, "imageKey" to imageKey, "order" to order)

fun DocumentSnapshot.toProduct(): Product = Product(
    id = id, name = str("name"), categoryId = str("categoryId"), price = long("price"),
    sized = getBoolean("sized") ?: false, unit = str("unit"), description = str("description"),
    rating = getDouble("rating") ?: 5.0, sold = long("sold").toInt(), bestSeller = getBoolean("bestSeller") ?: false,
    imageKey = str("imageKey"), imageUrl = str("imageUrl"), available = getBoolean("available") ?: true,
)

fun Product.toMap(): Map<String, Any> = mapOf(
    "name" to name, "categoryId" to categoryId, "price" to price, "sized" to sized, "unit" to unit,
    "description" to description, "rating" to rating, "sold" to sold, "bestSeller" to bestSeller,
    "imageKey" to imageKey, "imageUrl" to imageUrl, "available" to available,
)

fun OrderLine.toMap(): Map<String, Any> = mapOf(
    "productId" to productId, "name" to name, "option" to option, "quantity" to quantity,
    "unitPrice" to unitPrice, "cakeText" to cakeText,
)

fun CustomSpec.toMap(): Map<String, Any> = mapOf(
    "size" to size, "tiers" to tiers, "base" to base, "filling" to filling, "color" to color,
    "cakeText" to cakeText, "budget" to budget, "referenceImageUrl" to referenceImageUrl,
)

fun Order.toMap(): Map<String, Any> = buildMap {
    put("userId", userId); put("customerName", customerName); put("customerPhone", customerPhone)
    put("isCustom", isCustom); put("lines", lines.map { it.toMap() }); custom?.let { put("custom", it.toMap()) }
    put("imageKey", imageKey); put("status", status.name); put("subtotal", subtotal); put("shippingFee", shippingFee); put("discount", discount)
    put("total", total); put("delivery", delivery.name); put("address", address); put("payment", payment.name)
    put("receiveAt", receiveAt); put("createdAt", createdAt); put("completedAt", completedAt)
    put("note", note); put("quoteNote", quoteNote)
}

fun DocumentSnapshot.toOrder(): Order {
    val lines = (get("lines") as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }.map {
        OrderLine(it.str("productId"), it.str("name"), it.str("option"), it.long("quantity").toInt(), it.long("unitPrice"), it.str("cakeText"))
    }
    val custom = (get("custom") as? Map<*, *>)?.let {
        CustomSpec(it.str("size"), it.str("tiers"), it.str("base"), it.str("filling"), it.str("color"),
            it.str("cakeText"), it.str("budget"), it.str("referenceImageUrl"))
    }
    return Order(
        id = id, userId = str("userId"), customerName = str("customerName"), customerPhone = str("customerPhone"),
        isCustom = getBoolean("isCustom") ?: false, lines = lines, custom = custom, imageKey = str("imageKey"),
        status = runCatching { OrderStatus.valueOf(str("status")) }.getOrDefault(OrderStatus.WAITING),
        subtotal = long("subtotal"), shippingFee = long("shippingFee"), discount = long("discount"), total = long("total"),
        delivery = runCatching { DeliveryMethod.valueOf(str("delivery")) }.getOrDefault(DeliveryMethod.PICKUP),
        address = str("address"),
        payment = runCatching { PaymentMethod.valueOf(str("payment")) }.getOrDefault(PaymentMethod.COD),
        receiveAt = long("receiveAt"), createdAt = long("createdAt"), completedAt = long("completedAt"),
        note = str("note"), quoteNote = str("quoteNote"),
    )
}
