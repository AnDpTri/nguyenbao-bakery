package vn.nguyenbao.bakery.data.demo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import vn.nguyenbao.bakery.domain.model.BankLink
import vn.nguyenbao.bakery.domain.model.BankMatch
import vn.nguyenbao.bakery.domain.model.BankState
import vn.nguyenbao.bakery.domain.model.BankTx
import vn.nguyenbao.bakery.domain.model.LogType
import vn.nguyenbao.bakery.domain.model.MoneyMethod
import vn.nguyenbao.bakery.domain.model.OrderAction
import vn.nguyenbao.bakery.domain.repository.BankRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.util.TimeUtil

/** Giả lập trong máy, cùng quy tắc với cloudflare/src/bank.js. */
class DemoBankRepository(private val orders: OrderRepository) : BankRepository {
    override val available = true
    override val canSimulate = true
    private val list = MutableStateFlow(listOf(
        BankTx("900001", TimeUtil.now() - 40 * 60_000, 200_000, "MBBank", "NGO HAI YEN chuyen tien banh", "FT900001", BankState.UNMATCHED, reason = "Nội dung không có mã đơn", test = true)))
    private var next = 900_002

    override fun recent(): Flow<List<BankTx>> = list
    override suspend fun check() = Result.success(BankLink(secret = true, live = false, lastAt = list.value.maxOfOrNull { it.at } ?: 0))

    override suspend fun simulate(amount: Long, content: String): Result<Unit> {
        if (amount <= 0) return Result.failure(IllegalArgumentException("Nhập số tiền."))
        val id = (next++).toString()
        val codes = BankMatch.codes(content)
        val o = codes.singleOrNull()?.let { c -> orders.allOrders().first().firstOrNull { it.id == c } }
        val twice = o?.log.orEmpty().any { it.type == LogType.MONEY_IN && it.method == MoneyMethod.TRANSFER && it.uid != BankMatch.UID && it.amount == amount }
        val reason = when {
            codes.isEmpty() -> "Nội dung không có mã đơn"
            codes.size > 1 -> "Nội dung có nhiều mã đơn"
            o == null -> "Không có đơn ${codes[0]}"
            twice -> "Đơn đã có khoản chuyển khoản cùng số tiền do tiệm ghi tay"
            else -> book(o.id, amount, "FT$id", "Tự ghi khi ngân hàng báo tiền về").exceptionOrNull()?.message.orEmpty()
        }
        list.update { listOf(BankTx(id, TimeUtil.now(), amount, "Giả lập", content, "FT$id", if (reason.isEmpty()) BankState.MATCHED else BankState.UNMATCHED, if (reason.isEmpty()) codes[0] else "", reason, test = true)) + it }
        return Result.success(Unit)
    }

    private suspend fun book(id: String, amount: Long, ref: String, note: String) = orders.act(id, BankMatch.bank, OrderAction.RecordMoney(amount, MoneyMethod.TRANSFER, ref, note))

    private fun settle(id: String, state: BankState, order: String, reason: String) = list.update { l -> l.map { if (it.id == id) it.copy(state = state, orderId = order, reason = reason, by = "Chủ tiệm") else it } }

    override suspend fun assign(txId: String, orderId: String): Result<Unit> {
        val t = list.value.firstOrNull { it.id == txId && it.state == BankState.UNMATCHED } ?: return Result.failure(IllegalStateException("Khoản này đã được xử lý rồi."))
        return book(orderId, t.amount, t.ref, "Chủ tiệm gắn khoản này vào đơn").onSuccess { settle(txId, BankState.ASSIGNED, orderId, "") }
    }
    override suspend fun ignore(txId: String, reason: String): Result<Unit> { settle(txId, BankState.IGNORED, "", reason); return Result.success(Unit) }
}
