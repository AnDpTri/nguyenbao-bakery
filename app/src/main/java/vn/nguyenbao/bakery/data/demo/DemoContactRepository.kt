package vn.nguyenbao.bakery.data.demo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import vn.nguyenbao.bakery.domain.model.Contact
import vn.nguyenbao.bakery.domain.model.ContactFlow
import vn.nguyenbao.bakery.domain.model.ContactMessage
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.UserProfile
import vn.nguyenbao.bakery.domain.repository.ContactRepository
import vn.nguyenbao.bakery.util.TimeUtil

class DemoContactRepository : ContactRepository {
    private val list = MutableStateFlow(listOf(
        Contact("c-yen", "Ngô Hải Yến", "0905 636 363", aiPart = "Khách: Bé nhà mình dị ứng trứng, có bánh nào ăn được không?\nTrợ lý tự động: Bạn xem mục Thành phần chính trong trang của từng bánh, và hỏi người của tiệm để xác nhận trước khi đặt nhé.",
            messages = listOf(ContactMessage(TimeUtil.now() - 25 * 60_000, Side.CUSTOMER, "c-yen", "Ngô Hải Yến", "Tiệm có làm được bánh không trứng không ạ? Bé nhà mình dị ứng trứng."))),
    ))
    override fun of(uid: String): Flow<Contact?> = list.map { l -> l.firstOrNull { it.uid == uid } }
    override fun all(): Flow<List<Contact>> = list
    override suspend fun send(by: UserProfile, customerUid: String, text: String, aiPart: String, invite: Boolean, product: String, order: String): Result<Unit> =
        ContactFlow.send(list.value.firstOrNull { it.uid == customerUid }, by, customerUid, text, TimeUtil.now(), aiPart, invite, product, order)
            .map { c -> list.update { l -> l.filterNot { it.uid == customerUid } + c } }
    override suspend fun close(by: UserProfile, customerUid: String): Result<Unit> {
        if (!by.isStaff && by.uid != customerUid) return Result.failure(IllegalStateException("Cuộc trò chuyện này không thuộc tài khoản của bạn."))
        list.update { l -> l.map { if (it.uid == customerUid) it.copy(open = false) else it } }
        return Result.success(Unit)
    }
}
