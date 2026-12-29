package vn.nguyenbao.bakery

import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.data.demo.DemoContactRepository
import vn.nguyenbao.bakery.data.demo.DemoCampaignRepository
import vn.nguyenbao.bakery.data.demo.DemoOrderRepository
import vn.nguyenbao.bakery.data.demo.DemoReviewRepository
import vn.nguyenbao.bakery.data.demo.DemoUserAdminRepository
import vn.nguyenbao.bakery.data.firebase.toMap
import vn.nguyenbao.bakery.data.seed.SeedData
import vn.nguyenbao.bakery.data.seed.TestData
import vn.nguyenbao.bakery.domain.model.*
import vn.nguyenbao.bakery.ui.orders.shopMain
import vn.nguyenbao.bakery.ui.orders.shopOthers
import vn.nguyenbao.bakery.util.TimeUtil

/**
 * Xuất kết quả của luật đơn trong app để đối chiếu với bản web (web-admin/src/lib/flow.ts).
 * Chỉ chạy khi có biến môi trường WEB_PARITY=1:
 *   WEB_PARITY=1 ./gradlew :app:testDebugUnitTest --tests "*WebParityExport" --rerun
 *   cd web-admin && npm test
 */
class WebParityExport {
    private val rnd = Random(2026)
    private fun <T> any(vararg x: T): T = x[rnd.nextInt(x.size)]

    private fun json(v: Any?): String = when (v) {
        null -> "null"
        is Map<*, *> -> v.entries.joinToString(",", "{", "}") { json(it.key.toString()) + ":" + json(it.value) }
        is List<*> -> v.joinToString(",", "[", "]") { json(it) }
        is Number, is Boolean -> v.toString()
        else -> buildString { append('"'); v.toString().forEach { c -> if (c == '"' || c == '\\') append('\\').append(c) else if (c < ' ') append("\\u%04x".format(c.code)) else append(c) }; append('"') }
    }

    private fun shopAction(o: Order, now: Long): Pair<OrderAction, Map<String, Any?>> {
        val text = any("", "ok", "  ghi đủ dài để qua  ", "Khách dặn lấy sớm, bánh ít ngọt", "x".repeat(600))
        val ref = any("", "12", "FT123456", " ft123456 ", "4 số 9981")
        val held = o.received - o.refunded
        val n = any(0L, 1L, -5L, 1_000L, 50_000L, o.due, o.depositMissing, held, held + 1, o.refundLeft, o.refundLeft + 1, 1_000_000L)
        val m = any(MoneyMethod.CASH, MoneyMethod.TRANSFER)
        val next = OrderAction.Advance to mapOf<String, Any?>("do" to "Advance")
        return when (rnd.nextInt(16)) {
            0 -> OrderAction.Confirm() to mapOf("do" to "Confirm")
            1, 2, 3 -> {
                val items = any(emptyList(), listOf(QuoteItem("Bánh kem 20cm ", 450_000), QuoteItem("Nến", 10_000)), listOf(QuoteItem("Bánh", 450_000), QuoteItem("", 0)), listOf(QuoteItem("Bánh", 20_000)),
                    listOf(QuoteItem("", 90_000)), listOf(QuoteItem("Bánh hai tầng", 1_250_000)))
                val fee = any(0L, 20_000L, 20_000L, -1L); val until = any(now + 86_400_000, now + 86_400_000, now - 1)
                val deal = any(null, null, CakeDeal(" Bánh 20cm vani ", "Mừng thọ Bà 80", "trứng"), CakeDeal("a"))
                val at = any(0L, now + 2 * 86_400_000, now - 1); val adr = any("", "12 Lương Ngọc Quyến", "abc")
                OrderAction.SendQuote(items, fee, text, until, deal, at, adr) to mapOf("do" to "SendQuote", "items" to items.map { mapOf("label" to it.label, "amount" to it.amount) }, "shippingFee" to fee, "note" to text,
                    "validUntil" to until, "deal" to deal?.let { mapOf("cake" to it.cake, "cakeText" to it.cakeText, "avoid" to it.avoid) }, "receiveAt" to at, "address" to adr)
            }
            4 -> OrderAction.WithdrawChange to mapOf("do" to "WithdrawChange")
            5, 6 -> OrderAction.RecordMoney(n, m, ref, text) to mapOf("do" to "RecordMoney", "amount" to n, "method" to m.name, "ref" to ref, "note" to text)
            7 -> OrderAction.TransferNotFound(text) to mapOf("do" to "TransferNotFound", "note" to text)
            8 -> OrderAction.FixMoney(n, text) to mapOf("do" to "FixMoney", "amount" to n, "reason" to text)
            9 -> OrderAction.Refund(n, m, ref) to mapOf("do" to "Refund", "amount" to n, "method" to m.name, "ref" to ref)
            10, 11 -> next
            12 -> OrderAction.DeliveryFailed(text) to mapOf("do" to "DeliveryFailed", "reason" to text)
            13 -> if (rnd.nextInt(3) > 0) next else OrderAction.ShopCancel(text, n) to mapOf("do" to "ShopCancel", "reason" to text, "refund" to n)
            14 -> OrderAction.ResolveIssue(text, n) to mapOf("do" to "ResolveIssue", "text" to text, "refund" to n)
            else -> if (rnd.nextBoolean()) OrderAction.Message(text) to mapOf("do" to "Message", "text" to text)
                else OrderAction.NoteTalk("Zalo", text) to mapOf("do" to "NoteTalk", "channel" to "Zalo", "text" to text)
        }
    }

    /** Việc khách có thể làm, để đơn đi tới được mọi trạng thái */
    private fun customerAction(o: Order): OrderAction = any(OrderAction.AcceptQuote(o.quoteNo), OrderAction.AcceptQuote(o.quoteNo), OrderAction.ConfirmTalk, OrderAction.AcceptChange(o.proposal?.no ?: 0), OrderAction.RejectChange("giữ phiếu cũ"),
        OrderAction.AskQuoteChange("đổi màu hồng"), OrderAction.ReportTransfer(maxOf(o.depositMissing, 1_000), "FT" + rnd.nextInt(1000, 9999)), OrderAction.RequestCancel("bận việc"), OrderAction.ReportIssue("bánh bị móp"),
        OrderAction.ConfirmRefund, OrderAction.ConfirmReceived, OrderAction.Message("tiệm ơi"), OrderAction.Message("Dạ đúng rồi ạ"), OrderAction.CustomerCancel("đổi ý"))

    private fun view(o: Order, now: Long): Map<String, Any?> = OrderFlow.turn(o, now).let { t -> mapOf(
        "side" to t.waitingOn?.key, "text" to t.forShop, "filters" to OrderFilter.entries.filter { it.match(o, now) }.map { it.name },
        "main" to shopMain(o, true)?.let { listOf(it.first, it.second.name) }, "mainStaff" to shopMain(o, false)?.let { listOf(it.first, it.second.name) },
        "others" to shopOthers(o).map { listOf(it.first, it.second.name) }, "summary" to o.summary, "draft" to MenuAdvisor().shopDraft(o).message) }

    @Test fun export() = runBlocking {
        assumeTrue(System.getenv("WEB_PARITY") == "1")
        val now = TimeUtil.now()
        val seed = SeedData.orders(); val all = seed + TestData.orders()
        val boss = Actor.of(SeedData.demoAdmin); val staff = Actor("nv", "Nhân viên", Side.SHOP, false)
        val cases = mutableListOf<Map<String, Any?>>()
        repeat(1500) { run ->
            var o = all[run % all.size]
            // Một nửa bắt đầu từ đơn mới tinh để đi hết luồng
            if (run % 2 == 0 && !o.status.isActive) o = o.copy(status = OrderStatus.WAITING, received = 0, refundDue = 0, refunded = 0, cancelReason = "", cancelledBy = "", completedAt = 0, log = o.log.take(1),
                delivery = any(DeliveryMethod.SHIP, DeliveryMethod.PICKUP), payment = any(PaymentMethod.COD, PaymentMethod.DEPOSIT))
            // Khiếu nại chỉ mở được sau khi giao xong, đi ngẫu nhiên hiếm khi tới, nên đặt sẵn một phần
            if (run % 6 == 1) o = OrderFlow.apply(o.copy(status = OrderStatus.DONE, completedAt = now), OrderAction.ReportIssue("bánh bị móp góc"), Actor(o.userId, o.customerName, Side.CUSTOMER), now).getOrDefault(o)
            var t = now
            repeat(16) {
                t += 60_000
                if (rnd.nextInt(5) < 2) OrderFlow.apply(o, customerAction(o), Actor(o.userId, o.customerName, Side.CUSTOMER), t).onSuccess { x -> o = x }
                else {
                    val by = any(boss, boss, staff); val (a, map) = shopAction(o, t); val r = OrderFlow.apply(o, a, by, t)
                    val after = r.getOrNull(); val old = o.toMap()
                    // Mỗi loại từ chối chỉ cần vài mẫu; thao tác thành công thì giữ hết
                    if (after != null || rnd.nextInt(12) == 0) cases += mapOf("id" to o.id, "before" to old, "action" to map, "by" to mapOf("uid" to by.uid, "name" to by.name, "isAdmin" to by.isAdmin), "now" to t,
                        "error" to r.exceptionOrNull()?.message, "changed" to after?.toMap()?.filter { (k, v) -> old[k] != v }, "view" to view(o, t))
                    if (after != null) o = after
                }
            }
        }
        val contacts = DemoContactRepository().all().first()
        val rows = ShopReport.ledger(all)
        val out = mapOf("now" to now, "cases" to cases, "orders" to all.map { mapOf("id" to it.id, "data" to it.toMap()) }, "contacts" to contacts.map { contact(it) },
            "products" to productCases(), "sold" to ShopReport.sold(all, 30),
            "fromContact" to run {
                val cake = SeedData.shopCakes[0]; val by = Actor("nv", "Nhân viên", Side.SHOP)
                val k = Contact("khach", "Khách Thử", "0900", messages = listOf(ContactMessage(1, Side.CUSTOMER, "khach", "Khách Thử", "hỏi bánh", product = cake.id), ContactMessage(2, Side.SHOP, "nv", "Nhân viên", "dạ")))
                mapOf("contact" to contact(k), "cake" to mapOf("id" to cake.id, "data" to cake.toMap()), "by" to mapOf("uid" to by.uid, "name" to by.name, "isAdmin" to false), "now" to now, "order" to orderFromContact("DHx", k, cake, DeliveryMethod.SHIP, by, now).getOrThrow().toMap())
            },
            "inbox" to inbox(contacts, all).map { listOf(it.key, it.name, it.text, it.since) },
            "ledger" to rows.map { listOf(it.at, it.order.id, it.type.name, it.amount, it.method?.name.orEmpty(), it.ref, it.by, it.note) },
            "reports" to (0..3).map { i -> ShopReport.report(all, Period.of(i, TimeUtil.today()), rows).let { listOf(it.rows.size, it.net, it.cash, it.transfer, it.other, it.moneyIn, it.refunds) } },
            "defaults" to ShopSettings().toMap(),
            "sales" to (0..3).map { i -> ShopReport.report(all, Period.of(i, TimeUtil.today()), rows).let { listOf(it.done.size, it.doneValue, it.placed.size, it.cancelled.size, it.top.map { t -> listOf(t.name, t.quantity, t.value) }, it.byDay.map { d -> d.second }) } },
            "insight" to run {
                val menu = (SeedData.products + SeedData.shopCakes + TestData.products).map { if (it.id in SeedData.costs) it.copy(price = maxOf(it.price, 100_000)) else it }; val costs = menu.mapIndexed { i, p -> p.id to if (i % 3 == 0) 0L else p.price * (40 + i % 50) / 100 }.toMap()
                val s = SalesInsights.build(all, menu, costs, emptyList(), now)
                mapOf("products" to menu.map { mapOf("id" to it.id, "data" to it.toMap(), "cost" to costs[it.id]) }, "out" to listOf(s.quotesSent, s.quotesWon, s.replyTime, s.lost.map { listOf(if (it.byShop) "Tiệm" else "Khách", it.reason, it.count, it.value) },
                    s.thin.map { listOf(it.first.id, it.second) }, s.noCost, s.vouchers.map { listOf(it.title, it.orders, it.value) }, s.profit.map { listOf(it.product.id, it.quantity, it.sales, it.profit) }, s.unsold.map { it.id }))
            })
        File("build/web-parity.json").writeText(json(out))
        // Dữ liệu mẫu cho bản web chạy thử trên máy: đúng bộ mà app demo đang dùng
        val demo = DemoOrderRepository().allOrders().first()
        File("../web-admin/src/assets/demo.json").writeText(json(mapOf("now" to now, "orders" to demo.map { mapOf("id" to it.id, "data" to it.toMap()) }, "contacts" to contacts.map { contact(it) },
            "products" to (SeedData.products + SeedData.shopCakes).map { mapOf("id" to it.id, "data" to it.toMap(), "cost" to (SeedData.costs[it.id] ?: 0L)) }, "categories" to SeedData.categories.map { mapOf("id" to it.id, "data" to it.toMap()) }, "settings" to ShopSettings(bankAccount = "0123456789", bankOwner = "NGUYEN BAO BAKERY").toMap(),
            "users" to (listOf(SeedData.demoAdmin) + DemoUserAdminRepository(emptyList()).allUsers().first()).map { mapOf("id" to it.uid, "data" to mapOf("name" to it.name, "email" to it.email, "phone" to it.phone, "role" to it.role.name, "isGuest" to it.isGuest, "createdAt" to it.createdAt, "remindOk" to it.remindOk)) },
            "campaigns" to DemoCampaignRepository().all().first().map { mapOf("id" to it.code, "data" to it.toMap()) }, "reviews" to DemoReviewRepository().all().first().map { mapOf("id" to it.orderId, "data" to it.toMap()) })))
        println("WEB_PARITY ${cases.size} tình huống, ${cases.count { it["error"] == null }} thành công, loại: ${cases.filter { it["error"] == null }.groupingBy { (it["action"] as Map<*, *>)["do"] }.eachCount()}")
    }

    /** Sửa món: bản trước, bản sau, điều còn thiếu, lãi, giá đổi theo phần trăm và dòng lịch sử */
    private fun productCases(): List<Map<String, Any?>> = (0 until 300).map {
        fun vary(p: Product) = p.copy(name = any(p.name, "  Bánh mới ", "a"), price = any(p.price, 999L, 185_000L, 0L), unit = any(p.unit, "", "hộp 4 cái"), sized = any(p.sized, true, false), description = any(p.description, "ngắn", "x".repeat(120)),
            status = any(p.status, *ProductStatus.entries.toTypedArray()), imageKey = any(p.imageKey, ""), imageUrl = any("", "", "https://vi.du/anh.jpg"), bestSeller = rnd.nextBoolean(), leadHours = any(0, 4), dailyLimit = any(0, 12),
            allergens = any(emptyList(), listOf("Trứng", "Sữa")), allergensChecked = rnd.nextBoolean(), storage = any("", "Ngăn mát"), categoryId = any(p.categoryId, ""))
        val a = vary(any(*SeedData.products.toTypedArray())); val b = vary(a); val e = ProductEdit(if (it % 10 == 0) null else a, b, any(0L, 90_000L), any(0L, 90_000L, 200_000L), any("", "cũ"), any("", "mới")); val pct = rnd.nextInt(-90, 91)
        mapOf("id" to b.id, "before" to e.before?.toMap(), "after" to b.toMap(), "costBefore" to e.costBefore, "costAfter" to e.costAfter, "noteBefore" to e.noteBefore, "noteAfter" to e.noteAfter, "blockers" to ProductRules.blockers(b), "margin" to ProductRules.margin(b.price, e.costAfter),
            "pct" to pct, "percent" to ProductRules.percent(b.price, pct), "changes" to ProductRules.changes(e, "Chủ tiệm", 1L, "vì sao").map { c -> c.toMap() })
    }

    private fun contact(c: Contact) = mapOf("id" to c.uid, "data" to mapOf("name" to c.name, "phone" to c.phone, "open" to c.open, "aiPart" to c.aiPart, "updatedAt" to c.updatedAt,
        "messages" to c.messages.map { mapOf("at" to it.at, "side" to it.side.key, "uid" to it.uid, "name" to it.name, "text" to it.text, "invite" to it.invite, "product" to it.product, "order" to it.order) }))
}
