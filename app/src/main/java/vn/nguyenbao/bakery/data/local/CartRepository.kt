package vn.nguyenbao.bakery.data.local

import android.content.SharedPreferences
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import vn.nguyenbao.bakery.domain.model.CartItem
import vn.nguyenbao.bakery.domain.model.DeliveryMethod

/**
 * Giỏ hàng lưu trong bộ nhớ của phiên dùng app (không cần lưu lên máy chủ).
 * Một món giống hệt (cùng cỡ, cốt, phụ kiện, chữ) được cộng dồn số lượng.
 */
class CartRepository {
    private val _items = MutableStateFlow<List<CartItem>>(emptyList())
    val items: StateFlow<List<CartItem>> = _items.asStateFlow()

    fun add(productId: String, sizeIndex: Int, flavorIndex: Int, addonIds: List<String>, quantity: Int, cakeText: String, candleNumber: String = "") {
        _items.update { list ->
            val same = list.indexOfFirst {
                it.productId == productId && it.sizeIndex == sizeIndex && it.flavorIndex == flavorIndex &&
                    it.addonIds.toSet() == addonIds.toSet() && it.cakeText == cakeText && it.candleNumber == candleNumber
            }
            if (same >= 0) list.mapIndexed { i, it -> if (i == same) it.copy(quantity = it.quantity + quantity) else it }
            else list + CartItem(UUID.randomUUID().toString(), productId, sizeIndex, flavorIndex, addonIds, quantity, cakeText, candleNumber)
        }
    }

    fun changeQuantity(key: String, delta: Int) {
        _items.update { list ->
            list.mapNotNull { if (it.key == key) it.copy(quantity = it.quantity + delta).takeIf { c -> c.quantity > 0 } else it }
        }
    }

    fun remove(key: String) = _items.update { list -> list.filterNot { it.key == key } }
    fun clear() { _items.value = emptyList() }

    // Cách nhận bánh khách đã chọn (ở đầu trang chủ hoặc trong giỏ), dùng chung để không phải chọn lại
    private val _delivery = MutableStateFlow(DeliveryMethod.SHIP)
    val delivery: StateFlow<DeliveryMethod> = _delivery.asStateFlow()
    private val _address = MutableStateFlow("")
    val address: StateFlow<String> = _address.asStateFlow()
    fun setDelivery(method: DeliveryMethod) { _delivery.value = method }
    fun setAddress(text: String) { _address.value = text }
}

/** Danh sách bánh yêu thích (nút trái tim trên thẻ bánh), nhớ trên máy sau khi tắt app. */
class FavoritesRepository(private val prefs: SharedPreferences? = null) {
    private val _ids = MutableStateFlow<Set<String>>(prefs?.getStringSet("ids", null)?.toSet().orEmpty())
    val ids: StateFlow<Set<String>> = _ids.asStateFlow()
    fun toggle(productId: String) {
        _ids.update { if (productId in it) it - productId else it + productId }
        prefs?.edit()?.putStringSet("ids", _ids.value)?.apply()
    }
}
