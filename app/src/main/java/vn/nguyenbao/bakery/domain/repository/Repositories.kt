package vn.nguyenbao.bakery.domain.repository

import vn.nguyenbao.bakery.domain.model.SavedAddress

import android.graphics.Bitmap
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import vn.nguyenbao.bakery.domain.model.Category
import vn.nguyenbao.bakery.domain.model.ChatMessage
import vn.nguyenbao.bakery.domain.model.CustomAgentReply
import vn.nguyenbao.bakery.domain.model.CustomDraft
import vn.nguyenbao.bakery.domain.model.CustomForm
import vn.nguyenbao.bakery.domain.model.CustomSpec
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.OrderLine
import vn.nguyenbao.bakery.domain.model.PaymentMethod
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.UserProfile

/*
 * Tầng Repository của mô hình MVVM. ViewModel chỉ biết các interface này,
 * nên có thể thay nguồn dữ liệu (Firebase hoặc dữ liệu demo) mà không sửa giao diện.
 */

interface AuthRepository {
    /** null khi chưa đăng nhập */
    val currentUser: StateFlow<UserProfile?>
    /** true khi đang khôi phục phiên đăng nhập lúc mở app */
    val restoring: StateFlow<Boolean>
    suspend fun signIn(email: String, password: String): Result<UserProfile>
    suspend fun register(name: String, email: String, phone: String, password: String): Result<UserProfile>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    suspend fun updateProfile(name: String, phone: String, address: String): Result<Unit>
    /** Đăng nhập bằng tài khoản Google (idToken lấy qua Credential Manager). Đang là khách thì nối vào để giữ đơn. */
    suspend fun signInWithGoogle(idToken: String): Result<UserProfile>
    /** Đăng nhập bằng Facebook (accessToken từ Facebook Login). Đang là khách thì nối vào để giữ đơn. */
    suspend fun signInWithFacebook(accessToken: String): Result<UserProfile>
    /** Dùng thử không cần tài khoản (Firebase ẩn danh) */
    suspend fun signInAsGuest(): Result<UserProfile>
    /** Khách lưu thành tài khoản email/mật khẩu, giữ nguyên đơn đã đặt */
    suspend fun upgradeGuest(name: String, email: String, phone: String, password: String): Result<UserProfile>
    /** Lưu sổ địa chỉ giao hàng */
    suspend fun saveAddresses(list: List<SavedAddress>): Result<Unit>
    /** Xoá tài khoản và hồ sơ của chính mình (đơn hàng giữ lại cho sổ sách của tiệm) */
    suspend fun deleteAccount(): Result<Unit>
    /** Tài khoản có mật khẩu riêng (đăng ký bằng email) hay chỉ đăng nhập qua Google/Facebook */
    val hasPassword: Boolean
    /** Đổi mật khẩu; phải nhập đúng mật khẩu hiện tại */
    suspend fun changePassword(current: String, new: String): Result<Unit>
    fun signOut()
}

interface CatalogRepository {
    val categories: Flow<List<Category>>
    /** Mọi sản phẩm, kể cả đang ngừng bán (giao diện khách tự lọc available) */
    val products: Flow<List<Product>>
    suspend fun saveProduct(product: Product): Result<Unit>
    suspend fun setAvailable(productId: String, available: Boolean): Result<Unit>
    suspend fun deleteProduct(productId: String): Result<Unit>
    suspend fun saveCategories(list: List<Category>): Result<Unit>
    /** Xoá danh mục; từ chối khi danh mục còn sản phẩm */
    suspend fun deleteCategory(categoryId: String): Result<Unit>
    /** Nạp thực đơn mẫu khi kho còn trống, hoặc thay thực đơn mẫu cũ. Trả về số món đã nạp (0 nếu không cần). */
    suspend fun seedSampleMenu(): Result<Int>
    /** Tải ảnh sản phẩm từ máy lên kho ảnh, trả về đường dẫn để lưu vào imageUrl. */
    suspend fun uploadProductImage(productId: String, localUri: String): Result<String>
}

data class NewOrder(
    val lines: List<OrderLine>,
    val subtotal: Long,
    val shippingFee: Long,
    val delivery: DeliveryMethod,
    val address: String,
    val payment: PaymentMethod,
    val receiveAt: Long,
    val note: String,
    val imageKey: String,
    /** Tổng tiền được giảm; tổng thanh toán = tiền bánh + phí giao − giảm */
    val discount: Long = 0,
    /** Ghi chú các ưu đãi đã áp dụng, ví dụ "Voucher Giảm 10% đơn đầu · Đặt sớm Noel" */
    val promoNote: String = "",
)

data class NewCustomRequest(
    val spec: CustomSpec,
    val delivery: DeliveryMethod,
    val address: String,
    val receiveAt: Long,
    val note: String,
    /** Ảnh mẫu khách chọn từ máy (content://), tải lên Storage khi gửi */
    val referenceImageUri: String? = null,
)

interface OrderRepository {
    fun ordersOf(userId: String): Flow<List<Order>>
    fun allOrders(): Flow<List<Order>>
    suspend fun placeOrder(user: UserProfile, order: NewOrder): Result<String>
    suspend fun submitCustomRequest(user: UserProfile, request: NewCustomRequest): Result<String>
    /** Khách chấp nhận hoặc từ chối báo giá */
    suspend fun respondToQuote(orderId: String, accept: Boolean): Result<Unit>
    /** Khách hủy đơn khi tiệm chưa xác nhận */
    suspend fun cancelByCustomer(orderId: String, reason: String = ""): Result<Unit>
    // ----- Quản trị -----
    suspend fun sendQuote(orderId: String, price: Long, note: String): Result<Unit>
    /** Chờ xác nhận → Đang làm → Sẵn sàng giao → Hoàn thành */
    suspend fun advance(orderId: String): Result<Unit>
    suspend fun reject(orderId: String, reason: String): Result<Unit>
    /** Quản trị đánh dấu đã nhận cọc / đã thu đủ tiền */
    suspend fun setPaid(orderId: String, depositPaid: Boolean, paid: Boolean): Result<Unit>
}

interface AdvisorRepository {
    /** Tên hiển thị của nguồn trả lời */
    val sourceName: String
    suspend fun reply(history: List<ChatMessage>, question: String, menu: List<Product>, customerName: String): ChatMessage
    /** Đọc mô tả bằng lời của khách và điền sẵn các lựa chọn cho đơn đặt riêng. */
    suspend fun draftCustomCake(description: String): CustomDraft
    /**
     * AI agent đặt bánh riêng: đọc câu khách vừa nói, cập nhật phiếu và hỏi tiếp mục còn thiếu.
     * App tự quyết khi nào phiếu đủ (CustomForm.ready); việc gửi đơn luôn do khách bấm xác nhận.
     */
    suspend fun customOrderAgent(history: List<ChatMessage>, userText: String, form: CustomForm, lastAsked: String?): CustomAgentReply
    /** Sinh ảnh bánh như thật từ phiếu đặt riêng (bước 2 của quy trình hỏi ý → sinh ảnh → dựng 3D). */
    suspend fun generateCakeImage(form: CustomForm): Result<Bitmap>
    /** Nguồn của ảnh vừa tạo: "Gemini" hoặc "free" (bản miễn phí, chất lượng thấp hơn). */
    val lastImageSource: String
}

/** Trạng thái một lượt dựng mô hình 3D từ ảnh (bước 3: ảnh → 3D). */
data class Model3DJob(val status: String, val progress: Int = 0, val path: String? = null, val message: String? = null,
                      /** Các mức chi tiết trên Storage, xếp từ nhẹ đến nặng (lo, md, hi). */
                      val levels: List<Pair<String, String>> = emptyList()) {
    val done get() = status == "success"
    val failed get() = status == "failed"
}

/** Dựng mô hình 3D từ ảnh bánh qua máy chủ của tiệm (máy chủ gọi Tripo, khoá API không nằm trong app). */
interface Model3DRepository {
    val available: Boolean
    suspend fun start(image: Bitmap): Result<String>
    suspend fun status(taskId: String): Result<Model3DJob>
    suspend fun download(path: String, dest: File): Result<File>
}

