package vn.nguyenbao.bakery

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.nguyenbao.bakery.data.demo.DemoOrderRepository
import vn.nguyenbao.bakery.data.seed.SeedData
import vn.nguyenbao.bakery.domain.model.*
import vn.nguyenbao.bakery.domain.repository.NewCustomRequest
import vn.nguyenbao.bakery.domain.repository.NewOrder
import vn.nguyenbao.bakery.util.TimeUtil

/** Luồng đơn hai phía: đúng bước, đúng người, tiền khớp sổ ghi. */
class OrderFlowTest {
    private val lan = SeedData.demoCustomer
    private val admin = SeedData.demoAdmin
    private val staff = admin.copy(uid = "nv", name = "Nhân viên", role = Role.STAFF)
    private val r = DemoOrderRepository()
    private fun get(id: String) = runBlocking { r.allOrders().first().first { it.id == id } }
    private fun act(id: String, by: UserProfile, a: OrderAction) = runBlocking { r.act(id, by, a) }
    private fun ok(id: String, by: UserProfile, a: OrderAction): Order { act(id, by, a).getOrThrow(); return get(id) }
    private fun no(id: String, by: UserProfile, a: OrderAction) { val before = get(id); assertTrue("$a phải bị từ chối", act(id, by, a).isFailure); assertEquals(before, get(id)) }
    private fun place(pay: PaymentMethod = PaymentMethod.COD, how: DeliveryMethod = DeliveryMethod.SHIP) = runBlocking {
        r.placeOrder(lan, NewOrder(listOf(OrderLine("pizza", "Pizza", "cái", 1, 130_000)), 130_000, 20_000, how, "Địa chỉ", pay, 0, "", "pizza")).getOrThrow()
    }
    private fun cash(n: Long) = OrderAction.RecordMoney(n, MoneyMethod.CASH)
    private val go = OrderAction.Advance

    @Test fun cashOrderCannotFinishUntilPaid() {
        val id = place()
        assertEquals("DH${SeedData.NEXT_ORDER_NUMBER}", id)
        no(id, staff, go)                                  // tiệm chưa nhận đơn
        no(id, staff, cash(150_000))                       // chưa chốt thì chưa thu tiền
        assertEquals(OrderStatus.CONFIRMED, ok(id, staff, OrderAction.Confirm()).status)
        listOf(OrderStatus.IN_PROGRESS, OrderStatus.READY, OrderStatus.DELIVERING).forEach { assertEquals(it, ok(id, staff, go).status) }
        no(id, staff, go)                                  // còn 150.000đ chưa thu
        ok(id, staff, cash(100_000)); no(id, staff, go)
        assertTrue(ok(id, staff, cash(50_000)).paid)
        val done = ok(id, staff, go)
        assertEquals(OrderStatus.DONE, done.status); assertTrue(done.completedAt > 0)
        no(id, staff, go)
        assertEquals(done.received, done.log.filter { it.type == LogType.MONEY_IN }.sumOf { it.amount })
    }

    @Test fun customQuoteNeedsCustomerThenDeposit() {
        val id = runBlocking { r.submitCustomRequest(lan, NewCustomRequest(CustomSpec("18cm", "1 tầng", "Vani", "Kem tươi", "Hồng", "Chúc mừng", "400–600k"),
            DeliveryMethod.PICKUP, "", 0, "")).getOrThrow() }
        val until = TimeUtil.now() + 3_600_000
        fun q(n: Long) = OrderAction.SendQuote(listOf(QuoteItem("Bánh 18cm", n), QuoteItem("Hoa kem", 50_000)), 0, "", until)
        no(id, staff, OrderAction.Confirm()); no(id, lan, OrderAction.AcceptQuote(0))
        no(id, staff, q(400_000))                          // chưa trao đổi thì chưa có phiếu
        ok(id, staff, OrderAction.Message("Bánh cho mấy người ạ?")); no(id, staff, q(400_000))
        ok(id, lan, OrderAction.Message("Khoảng 10 người"))
        assertEquals(450_000, ok(id, staff, q(400_000)).total)
        ok(id, staff, q(450_000))
        no(id, lan, OrderAction.AcceptQuote(1))            // giá đã đổi sang lần 2
        no(id, staff, OrderAction.AcceptQuote(2))          // tiệm không đồng ý thay khách
        val agreed = ok(id, lan, OrderAction.AcceptQuote(2))
        assertEquals(OrderStatus.AWAITING_DEPOSIT, agreed.status); assertEquals(150_000, agreed.deposit)
        no(id, staff, go)                                  // chưa có cọc
        assertTrue(ok(id, lan, OrderAction.ReportTransfer(150_000, "FT0001")).received == 0L) // khách báo chưa phải là đã nhận
        no(id, staff, OrderAction.RecordMoney(150_000, MoneyMethod.TRANSFER)) // thiếu mã giao dịch
        assertEquals(OrderStatus.CONFIRMED, ok(id, staff, OrderAction.RecordMoney(150_000, MoneyMethod.TRANSFER, "FT0001")).status)
        assertEquals(OrderStatus.IN_PROGRESS, ok(id, staff, go).status)
    }

    private fun cake(discount: Long = 0) = runBlocking {
        r.placeOrder(lan, NewOrder(listOf(OrderLine("bow", "Bánh nơ", "20cm", 1, 380_000)), 380_000, 20_000, DeliveryMethod.SHIP, "12 Lương Ngọc Quyến", PaymentMethod.COD,
            TimeUtil.now() + 3 * 86_400_000, "", "bow", discount = discount, brief = Brief("Mừng thọ", "10 người", "Đậu phộng"))).getOrThrow()
    }
    private fun slip(n: Long, deal: CakeDeal? = null) = OrderAction.SendQuote(listOf(QuoteItem("Bánh", n)), 20_000, "", TimeUtil.now() + 3_600_000, deal)

    @Test fun cakeNeedsRealTalkBeforeSlip() {
        val id = cake(30_000)
        assertEquals(0L, get(id).total); assertEquals("Đậu phộng", dealOf(get(id)).avoid)
        no(id, staff, OrderAction.Confirm()); no(id, staff, cash(100_000)); no(id, staff, slip(400_000))
        ok(id, lan, OrderAction.Message("Tiệm ơi")); no(id, staff, slip(400_000))       // tiệm chưa nói gì
        no(id, staff, OrderAction.NoteTalk("Gọi điện", "ngắn"))
        ok(id, staff, OrderAction.NoteTalk("Gọi điện", "Bánh 20cm, chữ Mừng thọ Bà"))
        no(id, staff, OrderAction.ConfirmTalk); no(id, staff, slip(400_000))             // khách phải tự xác nhận
        ok(id, lan, OrderAction.ConfirmTalk)
        val q = ok(id, staff, slip(400_000))
        assertEquals(390_000, q.total)                                                  // vẫn trừ khoản đã hứa
        assertEquals(OrderStatus.AWAITING_DEPOSIT, ok(id, lan, OrderAction.AcceptQuote(1)).status)
    }

    @Test fun lateSlipCannotBeAcceptedAndCustomerCannotFillTheLog() {
        val now = 1_000_000_000L; val me = Actor.of(lan)
        val quoted = get(cake()).copy(status = OrderStatus.QUOTED, quoteNo = 1, total = 400_000, quoteUntil = now + 1_000, receiveAt = now - 1)
        assertTrue(OrderFlow.apply(quoted, OrderAction.AcceptQuote(1), me, now).exceptionOrNull()!!.message!!.contains("Giờ nhận"))
        assertTrue(OrderFlow.apply(quoted.copy(receiveAt = now + 1), OrderAction.AcceptQuote(1), me, now).isSuccess)
        // Khách dừng ở 150 dòng, tiệm còn 50 dòng để làm nốt đơn (khớp firestore.rules)
        val full = quoted.copy(log = List(150) { quoted.log[0] })
        assertTrue(OrderFlow.apply(full, OrderAction.Message("alo"), me, now).isFailure)
        assertTrue(OrderFlow.apply(full, OrderAction.Message("dạ"), Actor.of(staff), now).isSuccess)
    }

    @Test fun seasonalOffersEndWithTheirDeadline() {
        fun on(m: Int, d: Int) = vn.nguyenbao.bakery.ui.season.Season.offer(java.time.LocalDate.of(2026, m, d)).name
        assertEquals("CHRISTMAS", on(12, 23)); assertEquals("NEW_YEAR", on(12, 24)); assertEquals("NEW_YEAR", on(12, 29)); assertEquals("REGULAR", on(7, 1))
    }

    @Test fun agreedSlipChangesOnlyWhenBothAccept() {
        val id = cake()
        ok(id, staff, OrderAction.Message("Chào bạn")); ok(id, lan, OrderAction.Message("Chào tiệm")); ok(id, staff, slip(380_000)); ok(id, lan, OrderAction.AcceptQuote(1))
        ok(id, staff, cash(120_000)); assertEquals(OrderStatus.CONFIRMED, get(id).status)
        val p = ok(id, staff, slip(580_000, CakeDeal("Bánh 24cm", "", "Đậu phộng")))
        assertEquals(400_000, p.total); assertEquals(600_000, p.proposal!!.total)       // phiếu cũ vẫn có hiệu lực
        no(id, staff, go); no(id, staff, OrderAction.AcceptChange(2)); no(id, lan, OrderAction.AcceptChange(1))
        assertEquals(400_000, ok(id, lan, OrderAction.RejectChange("Giữ cỡ cũ")).total)
        ok(id, staff, slip(580_000)); ok(id, staff, OrderAction.WithdrawChange); no(id, lan, OrderAction.AcceptChange(2))
        ok(id, staff, slip(580_000, CakeDeal("Bánh 24cm", "", "Đậu phộng")))
        val n = ok(id, lan, OrderAction.AcceptChange(get(id).proposal!!.no))
        assertEquals(600_000, n.total); assertEquals("Bánh 24cm", n.deal!!.cake); assertEquals(OrderStatus.AWAITING_DEPOSIT, n.status)
        ok(id, staff, cash(60_000)); ok(id, staff, go)
        ok(id, staff, slip(100_000))
        assertEquals(60_000, ok(id, lan, OrderAction.AcceptChange(get(id).proposal!!.no)).refundLeft)   // đã trả 180k, phiếu mới 120k
    }

    @Test fun bankMoneyFindsItsOrderOnce() = runBlocking {
        val id = place(PaymentMethod.DEPOSIT); ok(id, staff, OrderAction.Confirm())
        val b = vn.nguyenbao.bakery.data.demo.DemoBankRepository(r)
        val d = get(id).deposit
        b.simulate(d, "MBVCB.123.NB$id.CT tu 0123").getOrThrow()
        assertEquals(OrderStatus.CONFIRMED, get(id).status); assertEquals(BankMatch.UID, get(id).log.last().uid)
        val t = b.recent().first().first(); assertEquals(BankState.MATCHED, t.state)
        no(id, staff, OrderAction.RecordMoney(d, MoneyMethod.TRANSFER, t.ref.lowercase()))   // cùng mã thì không ghi tay lần nữa
        b.simulate(50_000, "tien banh").getOrThrow()
        val lost = b.recent().first().first(); assertEquals(BankState.UNMATCHED, lost.state)
        assertTrue(b.assign(lost.id, "DH9").isFailure); b.assign(lost.id, id).getOrThrow(); assertTrue(b.assign(lost.id, id).isFailure)
        assertEquals(d + 50_000, get(id).received)
        assertEquals(listOf("DH1031"), BankMatch.codes("nb dh1031 NBDH1031 chuyen")); assertTrue(BankMatch.codes("NBDH10311234567 abc").isEmpty())
    }

    @Test fun cancelAndRefund() {
        val id = place(PaymentMethod.DEPOSIT)
        ok(id, staff, OrderAction.Confirm()); ok(id, staff, cash(get(id).deposit))
        val paid = get(id).received
        val c = ok(id, lan, OrderAction.CustomerCancel("Đổi ý"))
        assertEquals(paid, c.refundLeft); assertEquals(Side.CUSTOMER.key, c.cancelledBy)
        no(id, staff, OrderAction.Refund(paid, MoneyMethod.CASH, ""))      // hoàn tiền cần quản trị
        no(id, admin, OrderAction.Refund(paid + 1, MoneyMethod.CASH, ""))
        assertEquals(0, ok(id, admin, OrderAction.Refund(paid, MoneyMethod.CASH, "")).refundLeft)
        assertEquals(LogType.REFUND_SEEN, ok(id, lan, OrderAction.ConfirmRefund).log.last().type)
    }

    @Test fun cancelRequestBlocksWorkUntilAnswered() {
        val id = place(); ok(id, staff, OrderAction.Confirm()); ok(id, staff, go)
        no(id, lan, OrderAction.CustomerCancel("Đổi ý"))   // đang làm thì phải xin
        ok(id, lan, OrderAction.RequestCancel("Đổi ngày sinh nhật")); no(id, staff, go)
        ok(id, staff, cash(150_000)); no(id, staff, go)    // ghi tiền không phải là trả lời khách
        ok(id, staff, OrderAction.Message("Bánh đã nướng xong cốt, tiệm đổi ngày giao nhé"))
        assertEquals(OrderStatus.READY, ok(id, staff, go).status)
    }

    @Test fun mistakesAreFixedInTheOpenNotErased() {
        val id = place(); ok(id, staff, OrderAction.Confirm()); ok(id, staff, cash(150_000))
        no(id, staff, OrderAction.FixMoney(50_000, "Ghi nhầm số tiền"))
        val f = ok(id, admin, OrderAction.FixMoney(50_000, "Ghi nhầm số tiền"))
        assertEquals(100_000, f.received)
        assertEquals(listOf(150_000L, -50_000L), f.log.filter { it.type == LogType.MONEY_IN || it.type == LogType.MONEY_FIX }.map { it.amount })
        assertEquals(20_000, ok(id, staff, cash(70_000)).refundLeft)       // khách đưa thừa thì thành tiền phải trả lại
    }

    @Test fun strangersCannotTouchAnOrder() {
        no("DH1031", lan, OrderAction.Message("xin chào"))
        assertTrue(runBlocking { r.ordersOf(lan.uid).first() }.all { it.userId == lan.uid })
    }
}
