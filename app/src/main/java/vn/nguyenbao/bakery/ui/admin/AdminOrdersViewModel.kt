package vn.nguyenbao.bakery.ui.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderFilter
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.ui.common.UiMessages

class AdminOrdersViewModel(orders: OrderRepository, auth: AuthRepository) : ViewModel() {
    val all = orders.allOrders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val me = auth.currentUser
    val messages = UiMessages()
    var filter by mutableStateOf(OrderFilter.TODO)
    /** Tìm đơn theo mã, tên hoặc số điện thoại khách (tìm trên mọi nhóm) */
    var query by mutableStateOf("")

    fun matches(o: Order): Boolean {
        val q = query.trim().lowercase().removePrefix("#")
        if (q.isEmpty()) return true
        val digits = q.filter(Char::isDigit)
        return o.id.lowercase().contains(q) || o.customerName.lowercase().contains(q) ||
            (digits.length >= 3 && o.customerPhone.filter(Char::isDigit).contains(digits))
    }
}
