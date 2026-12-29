package vn.nguyenbao.bakery.data.firebase

import vn.nguyenbao.bakery.domain.model.ContactWay
import vn.nguyenbao.bakery.domain.model.Proposal
import vn.nguyenbao.bakery.domain.model.CakeDeal
import vn.nguyenbao.bakery.domain.model.Brief
import vn.nguyenbao.bakery.domain.model.LogEntry
import vn.nguyenbao.bakery.domain.model.LogType
import vn.nguyenbao.bakery.domain.model.MoneyMethod
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.ProductChange
import vn.nguyenbao.bakery.domain.model.ProductPrivate
import vn.nguyenbao.bakery.domain.model.ProductStatus
import vn.nguyenbao.bakery.domain.model.QuoteItem
import vn.nguyenbao.bakery.domain.model.Side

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
 *   products/{id}        name, sku, categoryId, price, status, sized, unit, description, bestSeller, imageKey, imageUrl,
 *                        ingredients, allergens[], storage, leadHours, dailyLimit, createdAt, updatedAt
 *   productPrivate/{id}  cost, note, history[]   (chỉ quản trị)
 *   orders/{id}          userId, customerName, ..., status, lines[], custom{}, quoteItems[],
 *                        received, refundDue, refunded, log[]   (sổ ghi chỉ thêm)
 *   chats/{uid}/sessions/{id}   title, createdAt, updatedAt, messages[]   (lịch sử tư vấn)
 *   counters/orders      nextOrder, nextCustom   (cấp mã đơn DHxxxx / YC0xxx)
 */

object Col {
    const val USERS = "users"
    const val CATEGORIES = "categories"
    const val PRODUCTS = "products"
    const val ORDERS = "orders"
    const val PRODUCT_PRIVATE = "productPrivate"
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
    createdAt = long("createdAt"), termsVersion = str("termsVersion"), termsAt = long("termsAt"),
    remindOk = getBoolean("remindOk") ?: false,
)

fun SavedAddress.toMap(): Map<String, Any> = mapOf("label" to label, "receiver" to receiver, "phone" to phone, "address" to address)

fun DocumentSnapshot.toCategory(): Category = Category(id, str("label"), str("imageKey"), long("order").toInt(), str("description"), getBoolean("hidden") ?: false)

fun Category.toMap(): Map<String, Any> = mapOf("label" to label, "imageKey" to imageKey, "order" to order,
    "description" to description, "hidden" to hidden)

fun DocumentSnapshot.toProduct(): Product = Product(
    id = id, name = str("name"), categoryId = str("categoryId"), price = long("price"),
    sized = getBoolean("sized") ?: false, unit = str("unit"), description = str("description"),
    bestSeller = getBoolean("bestSeller") ?: false,
    imageKey = str("imageKey"), imageUrl = str("imageUrl"), 
    // Món lưu từ bản cũ chỉ có cờ available
    status = runCatching { ProductStatus.valueOf(str("status")) }.getOrElse { if (getBoolean("available") != false) ProductStatus.SELLING else ProductStatus.STOPPED },
    ingredients = str("ingredients"), createdAt = long("createdAt"), sku = str("sku"),
    allergens = (get("allergens") as? List<*>).orEmpty().filterIsInstance<String>(), allergensChecked = getBoolean("allergensChecked") ?: false,
    storage = str("storage"), leadHours = long("leadHours").toInt(), dailyLimit = long("dailyLimit").toInt(), updatedAt = long("updatedAt"),
)

fun Product.toMap(): Map<String, Any> = mapOf(
    "name" to name, "categoryId" to categoryId, "price" to price, "sized" to sized, "unit" to unit,
    "description" to description, "bestSeller" to bestSeller,
    "imageKey" to imageKey, "imageUrl" to imageUrl, "available" to available,
    "ingredients" to ingredients, "createdAt" to createdAt, "status" to status.name, "sku" to sku, "allergens" to allergens,
    "allergensChecked" to allergensChecked, "storage" to storage, "leadHours" to leadHours, "dailyLimit" to dailyLimit, "updatedAt" to updatedAt,
)

fun ProductChange.toMap(): Map<String, Any> = mapOf("at" to at, "by" to by, "field" to field, "from" to from, "to" to to, "reason" to reason)

fun DocumentSnapshot.toProductPrivate(): ProductPrivate = ProductPrivate(id, long("cost"), str("note"),
    (get("history") as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }.map {
        ProductChange(it.long("at"), it.str("by"), it.str("field"), it.str("from"), it.str("to"), it.str("reason"))
    })

fun LogEntry.toMap(): Map<String, Any> = mapOf(
    "at" to at, "type" to type.name, "by" to side.key, "uid" to uid, "name" to name, "text" to text,
    "amount" to amount, "method" to method?.name.orEmpty(), "ref" to ref,
)

private fun Map<*, *>.toLogEntry(): LogEntry? {
    // Loại dòng lạ (từ bản app mới hơn) thì bỏ qua khi hiện, không làm hỏng màn hình
    val type = runCatching { LogType.valueOf(str("type")) }.getOrNull() ?: return null
    return LogEntry(long("at"), type, if (str("by") == Side.SHOP.key) Side.SHOP else Side.CUSTOMER, str("uid"), str("name"), str("text"),
        long("amount"), runCatching { MoneyMethod.valueOf(str("method")) }.getOrNull(), str("ref"))
}

fun OrderLine.toMap(): Map<String, Any> = mapOf(
    "productId" to productId, "name" to name, "option" to option, "quantity" to quantity,
    "unitPrice" to unitPrice, "cakeText" to cakeText, "sizeIndex" to sizeIndex, "addonIds" to addonIds,
)

fun CustomSpec.toMap(): Map<String, Any> = mapOf(
    "size" to size, "tiers" to tiers, "base" to base, "filling" to filling, "color" to color,
    "cakeText" to cakeText, "budget" to budget, "referenceImageUrl" to referenceImageUrl, "aiImageUrl" to aiImageUrl,
)

fun Brief.toMap(): Map<String, Any> = mapOf("occasion" to occasion, "people" to people, "allergy" to allergy, "contact" to contact.name, "story" to story)
private fun Map<*, *>.toBrief() = Brief(str("occasion"), str("people"), str("allergy"),
    runCatching { ContactWay.valueOf(str("contact")) }.getOrDefault(ContactWay.APP), str("story"))

private fun CakeDeal.toMap(): Map<String, Any> = mapOf("cake" to cake, "cakeText" to cakeText, "avoid" to avoid)
private fun Map<*, *>.toDeal() = CakeDeal(str("cake"), str("cakeText"), str("avoid"))
private fun List<QuoteItem>.toMaps() = map { mapOf("label" to it.label, "amount" to it.amount) }
private fun Any?.toItems() = (this as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }.map { QuoteItem(it.str("label"), it.long("amount")) }

private fun Proposal.toMap(): Map<String, Any> = mapOf("no" to no, "deal" to deal.toMap(), "receiveAt" to receiveAt, "address" to address,
    "items" to items.toMaps(), "subtotal" to subtotal, "shippingFee" to shippingFee, "total" to total, "note" to note)
private fun Map<*, *>.toProposal() = Proposal(long("no").toInt(), (this["deal"] as? Map<*, *>)?.toDeal() ?: CakeDeal(""), long("receiveAt"), str("address"),
    this["items"].toItems(), long("subtotal"), long("shippingFee"), long("total"), str("note"))

fun Order.toMap(): Map<String, Any> = buildMap {
    brief?.let { put("brief", it.toMap()) }; deal?.let { put("deal", it.toMap()) }; put("talk", talk)
    // Không có đề nghị thì ghi map rỗng, để lúc rút hoặc trả lời xong là xoá sạch được
    put("proposal", proposal?.toMap() ?: emptyMap<String, Any>())
    put("userId", userId); put("customerName", customerName); put("customerPhone", customerPhone)
    put("isCustom", isCustom); put("lines", lines.map { it.toMap() }); custom?.let { put("custom", it.toMap()) }
    put("imageKey", imageKey); put("status", status.name); put("subtotal", subtotal); put("shippingFee", shippingFee); put("discount", discount)
    put("total", total); put("delivery", delivery.name); put("address", address); put("payment", payment.name)
    put("receiveAt", receiveAt); put("createdAt", createdAt); put("completedAt", completedAt)
    put("note", note); put("quoteNote", quoteNote)
    put("depositPaid", received > 0); put("paid", paid)
    put("received", received); put("refundDue", refundDue); put("refunded", refunded); put("log", log.map { it.toMap() })
    put("quoteItems", quoteItems.toMaps()); put("quoteUntil", quoteUntil); put("quoteNo", quoteNo)
    put("cancelReason", cancelReason); put("cancelledBy", cancelledBy)
}

fun DocumentSnapshot.toOrder(): Order {
    val lines = (get("lines") as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }.map {
        OrderLine(it.str("productId"), it.str("name"), it.str("option"), it.long("quantity").toInt(), it.long("unitPrice"), it.str("cakeText"),
            it.long("sizeIndex").toInt(), (it["addonIds"] as? List<*>).orEmpty().filterIsInstance<String>())
    }
    val custom = (get("custom") as? Map<*, *>)?.let {
        CustomSpec(it.str("size"), it.str("tiers"), it.str("base"), it.str("filling"), it.str("color"),
            it.str("cakeText"), it.str("budget"), it.str("referenceImageUrl"), it.str("aiImageUrl"))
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
        quoteItems = get("quoteItems").toItems(),
        brief = (get("brief") as? Map<*, *>)?.toBrief(), deal = (get("deal") as? Map<*, *>)?.toDeal(), talk = long("talk").toInt(),
        proposal = (get("proposal") as? Map<*, *>)?.takeIf { it.isNotEmpty() }?.toProposal(),
        quoteUntil = long("quoteUntil"), quoteNo = long("quoteNo").toInt(),
        // Đơn từ bản cũ chỉ đánh dấu đã cọc / đã thu đủ: đổi sang số tiền tương ứng
        received = getLong("received") ?: when { getBoolean("paid") == true -> long("total"); getBoolean("depositPaid") == true -> Pricing.deposit(long("total")); else -> 0L },
        refundDue = getLong("refundDue") ?: if (str("status") == "CANCELLED" && getBoolean("depositPaid") == true) Pricing.deposit(long("total")) else 0L,
        refunded = long("refunded"), log = (get("log") as? List<*>).orEmpty().mapNotNull { (it as? Map<*, *>)?.toLogEntry() },
        cancelReason = str("cancelReason"), cancelledBy = str("cancelledBy"),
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
        legalName = str("legalName"), ownerName = str("ownerName"), businessNo = str("businessNo"), foodCert = str("foodCert"), email = str("email"),
    )
}

fun ShopSettings.toMap(): Map<String, Any> = mapOf(
    "phone" to phone, "address" to address, "shippingFee" to shippingFee, "freeShipFrom" to freeShipFrom,
    "openHours" to openHours, "bankBin" to bankBin, "bankName" to bankName, "bankAccount" to bankAccount,
    "bankOwner" to bankOwner, "acceptingOrders" to acceptingOrders, "notice" to notice,
    "legalName" to legalName, "ownerName" to ownerName, "businessNo" to businessNo, "foodCert" to foodCert, "email" to email,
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
