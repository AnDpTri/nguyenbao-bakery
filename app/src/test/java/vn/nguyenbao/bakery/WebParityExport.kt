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
import vn.nguyenbao.bakery.ui.cart.Bill
import vn.nguyenbao.bakery.ui.cart.CartLine
import vn.nguyenbao.bakery.ui.cart.MAX_LINES
import vn.nguyenbao.bakery.ui.orders.shopMain
import vn.nguyenbao.bakery.ui.orders.shopOthers
import vn.nguyenbao.bakery.util.TimeUtil

/**
 * Xuất kết quả của luật đơn trong app để đối chiếu với bản web (web-shared).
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
            },
            // Để cuối cùng: dùng chung bộ sinh số ngẫu nhiên nên đứng trước sẽ làm đổi hết các tình huống ở trên
            "customer" to customerCases(all, now), "says" to contactCases(now), "slips" to slipCases(all, now), "money" to MONEY.map { listOf(it, SlipReader.moneyIn(it).sorted()) }, "carts" to cartCases(),
            "cartRules" to mapOf("maxLines" to MAX_LINES, "sizes" to ShopConfig.sizes.map { listOf(it.label, it.people, it.extra) },
                "flavors" to ShopConfig.flavors, "addons" to ShopConfig.addons.map { listOf(it.id, it.label, it.price) }))
        File("build/web-parity.json").writeText(json(out))
        // Dữ liệu mẫu cho bản web chạy thử trên máy: đúng bộ mà app demo đang dùng
        val demo = DemoOrderRepository().allOrders().first()
        File("../web-admin/src/assets/demo.json").writeText(json(mapOf("now" to now, "orders" to demo.map { mapOf("id" to it.id, "data" to it.toMap()) }, "contacts" to contacts.map { contact(it) },
            "products" to (SeedData.products + SeedData.shopCakes).map { mapOf("id" to it.id, "data" to it.toMap(), "cost" to (SeedData.costs[it.id] ?: 0L)) }, "categories" to SeedData.categories.map { mapOf("id" to it.id, "data" to it.toMap()) }, "settings" to ShopSettings(bankAccount = "0123456789", bankOwner = "NGUYEN BAO BAKERY").toMap(),
            "users" to (listOf(SeedData.demoAdmin) + DemoUserAdminRepository(emptyList()).allUsers().first()).map { mapOf("id" to it.uid, "data" to mapOf("name" to it.name, "email" to it.email, "phone" to it.phone, "role" to it.role.name, "isGuest" to it.isGuest, "createdAt" to it.createdAt, "remindOk" to it.remindOk)) },
            "campaigns" to DemoCampaignRepository().all().first().map { mapOf("id" to it.code, "data" to it.toMap()) }, "reviews" to DemoReviewRepository().all().first().map { mapOf("id" to it.orderId, "data" to it.toMap()) })))
        println("WEB_PARITY ${cases.size} tình huống, ${cases.count { it["error"] == null }} thành công, loại: ${cases.filter { it["error"] == null }.groupingBy { (it["action"] as Map<*, *>)["do"] }.eachCount()}")
    }

    private val MONEY = listOf("bánh 450k nha", "1tr2", "1 triệu rưỡi", "1,5tr", "450.000đ", "tổng 1.250.000", "số 0981273882", "ship 20 nghìn", "lấy 10 cái", "2 triệu 350", "bánh 18cm 10 người 5h chiều", "500000", "3 trứng", "25,5k", "1tr250 cả hoa", "", "12/2027")

    /** Tự điền phiếu chốt: AI trả đúng, trả bừa và không trả gì */
    private fun slipCases(all: List<Order>, now: Long): List<Map<String, Any?>> {
        val day = TimeUtil.dateOf(now)
        val says = listOf(TalkLine(false, "Mình đặt bánh sinh nhật mẹ"), TalkLine(true, "Bánh 18cm 450k ạ, hoa tươi thêm 50.000đ"), TalkLine(true, "Phí giao 20k"), TalkLine(false, "Bé dị ứng đậu phộng nha"), TalkLine(false, "Mình trả 300k được không"), TalkLine(true, "Dạ 1tr2 cho bánh hai tầng"), TalkLine(false, "ok"), TalkLine(false, "Khỏi viết chữ nha"))
        return (0 until 400).map {
            val o = any(*all.toTypedArray()); val talk = if (rnd.nextInt(3) == 0) SlipReader.talkOf(o) else says.filter { rnd.nextInt(4) > 0 }
            val f = if (it % 20 == 0) null else SlipFacts(any("bánh 18cm cốt vani, màu hồng", "bánh vani màu hồng", "Bánh 20cm", "", "ab", "Bánh 450k", "x".repeat(500)), any("Mừng thọ Bà", "", "c".repeat(80)), rnd.nextInt(4) == 0, any("", "đậu phộng", "Không có", "trứng, sữa"),
                any("", "SHIP", "PICKUP", "GIAO"), any("", "12 Lương Ngọc Quyến", "abc"), any("", day.plusDays(1).toString(), day.toString(), day.minusDays(1).toString(), day.plusDays(90).toString(), "2026-02-30", "mai"), any("", "17:00", "00:00", "25:00", "9h", "23:59"),
                any(emptyList(), listOf(QuoteItem("Bánh 18cm", 450_000), QuoteItem("Hoa tươi", 50_000)), listOf(QuoteItem("Bánh", 300_000)), listOf(QuoteItem("Bánh hai tầng", 1_200_000), QuoteItem("Phí giao", 20_000)), listOf(QuoteItem("", 450_000)), listOf(QuoteItem("Bánh", 999_000), QuoteItem("Nến", 0))),
                any("", "ít ngọt", "giá 450k"))
            val r = SlipReader.fill(o, f, talk, now)
            mapOf("order" to mapOf("id" to o.id, "data" to o.toMap()), "facts" to f?.let { x -> mapOf("cake" to x.cake, "cakeText" to x.cakeText, "noText" to x.noText, "avoid" to x.avoid, "delivery" to x.delivery, "address" to x.address, "date" to x.date, "time" to x.time, "note" to x.note, "items" to x.items.map { i -> mapOf("label" to i.label, "amount" to i.amount) }) },
                "talk" to talk.map { l -> mapOf("shop" to l.shop, "text" to l.text) }, "own" to SlipReader.talkOf(o).map { l -> listOf(l.shop, l.text) }, "out" to mapOf("read" to r.read, "missing" to r.missing, "data" to r.order.toMap()))
        }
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

    private fun go(a: OrderAction, name: String, vararg more: Pair<String, Any?>) = a to mapOf("do" to name, *more)

    /** Thao tác của khách với tham số đúng lẫn sai. Phần đúng nhiều hơn để đơn còn đi tiếp được. */
    private fun customerMove(o: Order): Pair<OrderAction, Map<String, Any?>> {
        val text = any("đổi ý rồi", "đổi ý rồi", "  ghi đủ dài để qua  ", "Bánh bị móp góc", "ok", "", "   ", "x".repeat(600))
        val ref = any("FT123456", "FT123456", " 4 số 9981 ", "12", "", "9".repeat(60))
        val amount = any(o.depositMissing, o.due, o.due, 1_000L, 999L, 0L, -5L, o.due + 1)
        val quoteNo = any(o.quoteNo, o.quoteNo, o.quoteNo, o.quoteNo - 1)
        val changeNo = (o.proposal?.no ?: 0).let { any(it, it, it, it + 1) }
        return when (rnd.nextInt(13)) {
            0 -> go(OrderAction.AcceptQuote(quoteNo), "AcceptQuote", "quoteNo" to quoteNo)
            1 -> go(OrderAction.ConfirmTalk, "ConfirmTalk")
            2 -> go(OrderAction.AcceptChange(changeNo), "AcceptChange", "no" to changeNo)
            3 -> go(OrderAction.RejectChange(text), "RejectChange", "reason" to text)
            4 -> go(OrderAction.AskQuoteChange(text), "AskQuoteChange", "text" to text)
            5 -> go(OrderAction.DeclineQuote(text), "DeclineQuote", "reason" to text)
            6 -> go(OrderAction.ReportTransfer(amount, ref), "ReportTransfer", "amount" to amount, "ref" to ref)
            7 -> go(OrderAction.CustomerCancel(text), "CustomerCancel", "reason" to text)
            8 -> go(OrderAction.RequestCancel(text), "RequestCancel", "reason" to text)
            9 -> go(OrderAction.ConfirmReceived, "ConfirmReceived")
            10 -> go(OrderAction.ReportIssue(text), "ReportIssue", "text" to text)
            11 -> go(OrderAction.ConfirmRefund, "ConfirmRefund")
            else -> go(OrderAction.Message(text), "Message", "text" to text)
        }
    }

    /** Bước hợp lý của tiệm, chỉ để đưa đơn tới chỗ khách có việc phải trả lời */
    private fun shopHelps(o: Order, t: Long): OrderAction {
        val quote = OrderAction.SendQuote(listOf(QuoteItem("Bánh hai tầng", any(450_000L, 900_000L))), 20_000, "",
            t + any(1, 10) * 86_400_000L)
        val held = (o.received - o.refunded - o.refundLeft).coerceAtLeast(0)
        return any(OrderAction.Confirm(), OrderAction.Message("Dạ tiệm đây ạ"), OrderAction.NoteTalk("Gọi điện", "Bánh 20cm vani ít ngọt"),
            quote, quote, OrderAction.RecordMoney(any(o.due, o.depositMissing, o.due + 50_000), MoneyMethod.CASH), OrderAction.Advance,
            OrderAction.Advance, OrderAction.TransferNotFound("chưa thấy tiền"), OrderAction.Refund(o.refundLeft, MoneyMethod.CASH, ""),
            OrderAction.Refund(o.refundLeft, MoneyMethod.CASH, ""), OrderAction.ResolveIssue("tiệm xin lỗi bạn", held),
            OrderAction.WithdrawChange)
    }

    private fun customerCases(all: List<Order>, now: Long): List<Map<String, Any?>> {
        val out = mutableListOf<Map<String, Any?>>(); val refused = mutableMapOf<String, Int>(); val passed = mutableMapOf<String, Int>()
        /** Thử một thao tác, ghi lại kết quả. Mỗi câu từ chối giữ 3 mẫu, mỗi thao tác thành công giữ 150 mẫu là đủ tin. */
        fun attempt(o: Order, move: Pair<OrderAction, Map<String, Any?>>, by: Actor, t: Long): Order? {
            val r = OrderFlow.apply(o, move.first, by, t); val after = r.getOrNull(); val error = r.exceptionOrNull()?.message
            val name = move.second["do"].toString(); val seen = if (error == null) passed else refused
            val key = if (error == null) name else name + error.replace(o.id, "")
            seen[key] = (seen[key] ?: 0) + 1
            if (seen.getValue(key) > (if (error == null) 150 else 3)) return after
            val old = o.toMap()
            out += mapOf("id" to o.id, "before" to old, "action" to move.second, "now" to t, "error" to error,
                "by" to mapOf("uid" to by.uid, "name" to by.name, "isAdmin" to by.isAdmin, "side" to by.side.key),
                "changed" to after?.toMap()?.filter { (k, v) -> old[k] != v })
            return after
        }
        val boss = Actor.of(SeedData.demoAdmin)
        repeat(3000) { run ->
            var o = all[run % all.size]; val me = Actor(o.userId, o.customerName, Side.CUSTOMER)
            if (run % 2 == 0 && !o.status.isActive) o = o.copy(status = OrderStatus.WAITING, received = 0, refundDue = 0, refunded = 0,
                cancelReason = "", cancelledBy = "", completedAt = 0, log = o.log.take(1), receiveAt = now + 2 * 86_400_000)
            if (run % 6 == 1) o = o.copy(status = OrderStatus.DONE, completedAt = now)
            // Khoản hoàn cũng hiếm khi đi tới được, nên đặt sẵn đơn đã hủy mà tiệm còn giữ tiền
            if (run % 6 == 3) o = o.copy(status = OrderStatus.CANCELLED, received = 100_000, refundDue = 100_000,
                refunded = 0, log = o.log.take(1))
            var t = now
            repeat(16) {
                t += 60_000
                if (rnd.nextBoolean()) OrderFlow.apply(o, shopHelps(o, t), boss, t).onSuccess { x -> o = x }
                else when (rnd.nextInt(12)) {
                    // Sai người, sai phía, để lâu quá hạn: chỉ thử, không giữ kết quả
                    0 -> attempt(o, customerMove(o), Actor("nguoi-la", "Người lạ", Side.CUSTOMER), t)
                    1 -> attempt(o, customerMove(o), boss, t)
                    2 -> attempt(o, shopAction(o, t), me, t)
                    3, 4 -> attempt(o, customerMove(o), me, t + 3 * 86_400_000L)
                    // Khách dừng ở 150 dòng, tiệm ở 200
                    5 -> o.copy(log = List(any(149, 150, 199, 200)) { o.log.first() })
                        .let { attempt(it, customerMove(it), any(me, boss), t) }
                    else -> attempt(o, customerMove(o), me, t)?.let { x -> o = x }
                }
            }
        }
        println("WEB_PARITY khách: ${out.size} tình huống, thành công: $passed, ${refused.size} kiểu từ chối")
        return out
    }

    /** Nhắn tin ở mục Liên hệ, cả hai phía */
    private fun contactCases(now: Long): List<Map<String, Any?>> = buildList {
        val lan = SeedData.demoCustomer
        fun person(u: UserProfile) = mapOf("uid" to u.uid, "name" to u.name, "phone" to u.phone,
            "blocked" to u.blocked, "staff" to u.isStaff)
        repeat(60) {
            var c: Contact? = null
            repeat(12) { i ->
                if (rnd.nextInt(5) == 0) c = c?.copy(open = false)
                val probe = c?.takeIf { rnd.nextInt(8) == 0 }?.let { k -> k.copy(messages = List(any(299, 300)) { k.messages.first() }) }
                val before = probe ?: c
                val by = any(lan, lan, lan.copy(name = "Lan đổi tên", phone = "0911"), SeedData.demoAdmin, SeedData.demoAdmin,
                    lan.copy(blocked = true), lan.copy(uid = "nguoi-la"))
                val text = any("Tiệm ơi", "  còn bánh không ạ  ", "", "   ", "x".repeat(600))
                val ai = any("", "Khách: hỏi trợ lý", "y".repeat(7_000))
                val product = if (by.isStaff) "" else any("", "bow", "z".repeat(90)); val order = any("", "DH1031")
                // Khách gửi kèm lời mời hay mã đơn thì phải bị bỏ đi, chỉ tiệm mới gắn được
                val r = ContactFlow.send(before, by, lan.uid, text, now + i, ai, invite = !by.isStaff, product = product, order = order)
                add(mapOf("before" to before?.let { contact(it) }, "by" to person(by), "customerUid" to lan.uid,
                    "text" to text, "now" to now + i,
                    "aiPart" to ai, "product" to product, "order" to order, "error" to r.exceptionOrNull()?.message,
                    "after" to r.getOrNull()?.let { contact(it) }))
                if (probe == null) c = r.getOrNull() ?: c
            }
        }
    }

    /** Giỏ hàng tính như CartViewModel.bill. Ưu đãi Noel chỉ có ở bánh kem nên ở đơn có giá luôn bằng 0. */
    private fun cartCases(): List<Map<String, Any?>> = List(600) {
        val menu = if (rnd.nextInt(4) == 0) SeedData.products + SeedData.shopCakes else SeedData.products.filterNot { it.needsTalk }
        val shop = ShopSettings(shippingFee = any(20_000L, 25_000L, 0L), freeShipFrom = any(500_000L, 300_000L, 0L))
        val delivery = any(DeliveryMethod.SHIP, DeliveryMethod.PICKUP)
        val lines = List(rnd.nextInt(0, 9)) {
            val p = any(*menu.toTypedArray()).let { if (rnd.nextInt(12) == 0) it.copy(status = ProductStatus.SOLD_OUT) else it }
            val addons = any("", "candle", "card,candle", "candle,card,knife", "knife", "vang").split(",").filter { it.isNotEmpty() }
            val item = CartItem("k", p.id, rnd.nextInt(3), rnd.nextInt(3), addons, any(1, 2, 3, 50), any("", "Mừng Mẹ"), any("", "18"))
            CartLine(item, p, Pricing.unitPrice(p, item.sizeIndex, item.addonIds))
        }
        val v = Voucher("V", "", "", any(*VoucherKind.entries.toTypedArray()), any(5L, 10L, 50L, 15_000L, 65_000L),
            any(0L, 30_000L), any(0L, 100_000L))
            .let { if (it.kind == VoucherKind.PERCENT) it.copy(value = minOf(it.value, 50)) else it }.takeIf { rnd.nextInt(4) > 0 }
        val sub = lines.sumOf { it.total }; val asks = lines.any { it.product.needsTalk }
        val ship = Pricing.shipping(sub, delivery, shop); val off = v?.let { Promos.voucherOff(it, sub, ship) } ?: 0
        val bill = if (asks) Bill(0, 0, 0, 0, 0, v) else Bill(sub, ship, 0, 0, off, v)
        mapOf("lines" to lines.map { l -> mapOf("product" to mapOf("id" to l.product.id, "data" to l.product.toMap()),
            "item" to l.item.let { i -> mapOf("productId" to i.productId, "sizeIndex" to i.sizeIndex, "flavorIndex" to i.flavorIndex,
                "addonIds" to i.addonIds, "quantity" to i.quantity, "cakeText" to i.cakeText, "candleNumber" to i.candleNumber) },
            "line" to OrderLine(l.product.id, l.product.name, l.optionText, l.item.quantity, l.unitPrice, l.item.cakeText,
                if (l.product.sized) l.item.sizeIndex else 0, l.item.addonIds).toMap()) },
            "shop" to shop.toMap(), "delivery" to delivery.name, "asks" to asks,
            "voucher" to v?.let { mapOf("kind" to it.kind.name, "value" to it.value, "maxOff" to it.maxOff, "minOrder" to it.minOrder) },
            "sub" to bill.sub, "ship" to bill.ship, "off" to bill.discount, "total" to bill.total)
    }

    private fun contact(c: Contact) = mapOf("id" to c.uid, "data" to mapOf("name" to c.name, "phone" to c.phone, "open" to c.open, "aiPart" to c.aiPart, "updatedAt" to c.updatedAt,
        "messages" to c.messages.map { mapOf("at" to it.at, "side" to it.side.key, "uid" to it.uid, "name" to it.name, "text" to it.text, "invite" to it.invite, "product" to it.product, "order" to it.order) }))
}
