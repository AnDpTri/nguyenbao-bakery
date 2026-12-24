package vn.nguyenbao.bakery.data.firebase

import vn.nguyenbao.bakery.domain.model.ChatMessage
import vn.nguyenbao.bakery.domain.model.ChatSession
import vn.nguyenbao.bakery.domain.model.ProductSuggestion
import vn.nguyenbao.bakery.domain.model.VoucherKind

import vn.nguyenbao.bakery.domain.model.Campaign

import vn.nguyenbao.bakery.domain.model.Review

import vn.nguyenbao.bakery.domain.model.ShopSettings

import vn.nguyenbao.bakery.domain.model.SavedAddress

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
 *                        bestSeller, imageKey, imageUrl, available, ingredients, createdAt
 *   orders/{id}          userId, customerName, ..., status, lines[], custom{}
 *   chats/{uid}/sessions/{id}   title, createdAt, updatedAt, messages[]   (lịch sử tư vấn)
 *   counters/orders      nextOrder, nextCustom   (cấp mã đơn DHxxxx / YC0xxx)
 */

object Col {
    const val USERS = "users"
    const val CATEGORIES = "categories"
    const val PRODUCTS = "products"
    const val ORDERS = "orders"
    const val COUNTERS = "counters"
    const val SETTINGS = "settings"
    const val REVIEWS = "reviews"
    const val CAMPAIGNS = "campaigns"
    const val CHATS = "chats"
    const val SESSIONS = "sessions"
}

private fun DocumentSnapshot.str(k: String) = getString(k).orEmpty()
private fun DocumentSnapshot.long(k: String) = getLong(k) ?: 0L
private fun Map<*, *>.str(k: String) = this[k] as? String ?: ""
private fun Map<*, *>.long(k: String) = (this[k] as? Number)?.toLong() ?: 0L

fun DocumentSnapshot.toUser(): UserProfile = UserProfile(
    uid = id, name = str("name"), email = str("email"), phone = str("phone"), address = str("address"),
    role = runCatching { Role.valueOf(str("role")) }.getOrDefault(Role.CUSTOMER),
    addresses = (get("addresses") as? List<*>).orEmpty().mapNotNull { a ->
        (a as? Map<*, *>)?.let { SavedAddress(it.str("label"), it.str("receiver"), it.str("phone"), it.str("address")) }
    },
    isGuest = getBoolean("isGuest") ?: false,
    blocked = getBoolean("blocked") ?: false,
    createdAt = long("createdAt"),
)

fun SavedAddress.toMap(): Map<String, Any> = mapOf("label" to label, "receiver" to receiver, "phone" to phone, "address" to address)

fun DocumentSnapshot.toCategory(): Category = Category(id, str("label"), str("imageKey"), long("order").toInt())

fun Category.toMap(): Map<String, Any> = mapOf("label" to label, "imageKey" to imageKey, "order" to order)

fun DocumentSnapshot.toProduct(): Product = Product(
    id = id, name = str("name"), categoryId = str("categoryId"), price = long("price"),
    sized = getBoolean("sized") ?: false, unit = str("unit"), description = str("description"),
    rating = getDouble("rating") ?: 5.0, sold = long("sold").toInt(), bestSeller = getBoolean("bestSeller") ?: false,
    imageKey = str("imageKey"), imageUrl = str("imageUrl"), available = getBoolean("available") ?: true,
    ingredients = str("ingredients"), createdAt = long("createdAt"),
)

fun Product.toMap(): Map<String, Any> = mapOf(
    "name" to name, "categoryId" to categoryId, "price" to price, "sized" to sized, "unit" to unit,
    "description" to description, "rating" to rating, "sold" to sold, "bestSeller" to bestSeller,
    "imageKey" to imageKey, "imageUrl" to imageUrl, "available" to available,
    "ingredients" to ingredients, "createdAt" to createdAt,
)

fun OrderLine.toMap(): Map<String, Any> = mapOf(
    "productId" to productId, "name" to name, "option" to option, "quantity" to quantity,
    "unitPrice" to unitPrice, "cakeText" to cakeText, "sizeIndex" to sizeIndex, "addonIds" to addonIds,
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
    put("depositPaid", depositPaid); put("paid", paid); put("cancelReason", cancelReason); put("cancelledBy", cancelledBy)
}

fun DocumentSnapshot.toOrder(): Order {
    val lines = (get("lines") as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }.map {
        OrderLine(it.str("productId"), it.str("name"), it.str("option"), it.long("quantity").toInt(), it.long("unitPrice"), it.str("cakeText"),
            it.long("sizeIndex").toInt(), (it["addonIds"] as? List<*>).orEmpty().filterIsInstance<String>())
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
        depositPaid = getBoolean("depositPaid") ?: false, paid = getBoolean("paid") ?: false, cancelReason = str("cancelReason"), cancelledBy = str("cancelledBy"),
    )
}

// ----- Cài đặt tiệm, đánh giá, chiến dịch voucher

fun DocumentSnapshot.toSettings(): ShopSettings = ShopSettings().let { d ->
    ShopSettings(
        phone = getString("phone") ?: d.phone, address = getString("address") ?: d.address,
        shippingFee = getLong("shippingFee") ?: d.shippingFee, freeShipFrom = getLong("freeShipFrom") ?: d.freeShipFrom,
        openHours = getString("openHours") ?: d.openHours,
        bankBin = getString("bankBin") ?: d.bankBin, bankName = getString("bankName") ?: d.bankName,
        bankAccount = str("bankAccount"), bankOwner = str("bankOwner"),
        acceptingOrders = getBoolean("acceptingOrders") ?: true, notice = str("notice"),
    )
}

fun ShopSettings.toMap(): Map<String, Any> = mapOf(
    "phone" to phone, "address" to address, "shippingFee" to shippingFee, "freeShipFrom" to freeShipFrom,
    "openHours" to openHours, "bankBin" to bankBin, "bankName" to bankName, "bankAccount" to bankAccount,
    "bankOwner" to bankOwner, "acceptingOrders" to acceptingOrders, "notice" to notice,
)

fun DocumentSnapshot.toReview(): Review = Review(
    orderId = id, userId = str("userId"), name = str("name"), stars = long("stars").toInt(), comment = str("comment"),
    productIds = (get("productIds") as? List<*>).orEmpty().filterIsInstance<String>(), createdAt = long("createdAt"),
    hidden = getBoolean("hidden") ?: false,
)

fun Review.toMap(): Map<String, Any> = mapOf(
    "orderId" to orderId, "userId" to userId, "name" to name, "stars" to stars, "comment" to comment,
    "productIds" to productIds, "createdAt" to createdAt, "hidden" to hidden,
)

fun DocumentSnapshot.toCampaign(): Campaign = Campaign(
    code = id, title = str("title"), detail = str("detail"),
    kind = runCatching { VoucherKind.valueOf(str("kind")) }.getOrDefault(VoucherKind.AMOUNT),
    value = long("value"), maxOff = long("maxOff"), minOrder = long("minOrder"), expiresAt = long("expiresAt"),
    active = getBoolean("active") ?: true,
)

fun Campaign.toMap(): Map<String, Any> = mapOf(
    "title" to title, "detail" to detail, "kind" to kind.name, "value" to value, "maxOff" to maxOff,
    "minOrder" to minOrder, "expiresAt" to expiresAt, "active" to active,
)

// ----- Lịch sử tư vấn

fun ChatMessage.toMap(): Map<String, Any> = mapOf(
    "fromUser" to fromUser, "text" to text, "customOrder" to suggestCustomOrder, "source" to source,
    "products" to suggestions.map { mapOf("id" to it.productId, "size" to it.sizeIndex) },
)

fun ChatSession.toMap(): Map<String, Any> = mapOf(
    "title" to title, "createdAt" to createdAt, "updatedAt" to updatedAt,
    "messages" to messages.takeLast(ChatSession.MAX_MESSAGES).map { it.toMap() },
)

fun DocumentSnapshot.toChatSession(): ChatSession = ChatSession(
    id = id, title = str("title"), createdAt = long("createdAt"), updatedAt = long("updatedAt"),
    messages = (get("messages") as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }.map { m ->
        ChatMessage(
            fromUser = m["fromUser"] == true, text = m.str("text"),
            suggestions = (m["products"] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }
                .map { ProductSuggestion(it.str("id"), it.long("size").toInt()) },
            suggestCustomOrder = m["customOrder"] == true, source = m.str("source"),
        )
    },
)
