package vn.nguyenbao.bakery.domain.model

/**
 * Cài đặt của tiệm, quản trị sửa trong app (lưu Firestore settings/shop).
 * Giá trị mặc định lấy từ [ShopConfig] để app vẫn chạy khi chưa lưu cài đặt nào.
 */
data class ShopSettings(
    val phone: String = ShopConfig.SHOP_PHONE,
    val address: String = ShopConfig.SHOP_ADDRESS,
    val shippingFee: Long = ShopConfig.SHIPPING_FEE,
    val freeShipFrom: Long = ShopConfig.FREE_SHIP_FROM,
    val openHours: String = "6:00 – 21:00",
    /** Tài khoản nhận cọc: mã BIN ngân hàng theo chuẩn VietQR, số tài khoản, tên chủ tài khoản */
    val bankBin: String = "970436",
    val bankName: String = "Vietcombank",
    val bankAccount: String = "",
    val bankOwner: String = "",
    /** Tạm ngừng nhận đơn (nghỉ lễ, quá tải); khách vẫn xem được thực đơn */
    val acceptingOrders: Boolean = true,
    /** Thông báo ngắn hiện ở giỏ hàng, ví dụ "Tiệm nghỉ Tết từ 28/1 đến 3/2" */
    val notice: String = "",
    /** Thông tin pháp lý, tiệm tự điền theo giấy tờ thật; để trống thì khách thấy "Tiệm chưa cung cấp" */
    val legalName: String = "",
    val ownerName: String = "",
    val businessNo: String = "",
    val foodCert: String = "",
    val email: String = "",
) {
    /** Các mục pháp lý còn trống, nhắc quản trị ở trang tổng quan */
    val missingLegal get() = listOf("Tên đăng ký kinh doanh" to legalName, "Người đại diện" to ownerName, "Mã số hộ kinh doanh / thuế" to businessNo,
        "Giấy an toàn thực phẩm" to foodCert, "Email" to email).filter { it.second.isBlank() }.map { it.first }
    val canTakeDeposit get() = bankAccount.isNotBlank() && bankBin.isNotBlank()
}

/** Cài đặt đang dùng; [vn.nguyenbao.bakery.domain.repository.SettingsRepository] cập nhật khi Firestore đổi. */
object Shop {
    @Volatile var settings: ShopSettings = ShopSettings()
}

/** Đánh giá của khách cho một đơn đã nhận (mã tài liệu = mã đơn, mỗi đơn đánh giá một lần). */
data class Review(
    val orderId: String,
    val userId: String,
    val name: String,
    val stars: Int,
    val comment: String,
    val productIds: List<String>,
    val createdAt: Long,
    val hidden: Boolean = false,
)

/** Chiến dịch voucher do quản trị tạo; khách nhập mã để nhận vào ví. */
data class Campaign(
    val code: String,
    val title: String,
    val detail: String,
    val kind: VoucherKind,
    val value: Long,
    val maxOff: Long = 0,
    val minOrder: Long = 0,
    val expiresAt: Long = 0,
    val active: Boolean = true,
) {
    fun toVoucher() = Voucher("CODE_$code", title, detail, kind, value, maxOff, minOrder, expiresAt, source = "code")
}

/** Lý do khách hủy đơn (chọn nhanh) */
val CancelReasons = listOf("Đổi ý, không cần nữa", "Đặt nhầm món hoặc giờ", "Muốn đổi sang món khác", "Lý do khác")
