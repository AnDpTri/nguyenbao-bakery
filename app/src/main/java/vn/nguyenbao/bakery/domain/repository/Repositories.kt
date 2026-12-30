package vn.nguyenbao.bakery.domain.repository

import vn.nguyenbao.bakery.domain.model.BankLink
import vn.nguyenbao.bakery.domain.model.BankTx
import vn.nguyenbao.bakery.domain.model.ShopDraft
import vn.nguyenbao.bakery.domain.model.SlipFacts
import vn.nguyenbao.bakery.domain.model.TalkLine
import vn.nguyenbao.bakery.domain.model.Contact
import vn.nguyenbao.bakery.domain.model.placedEntry
import vn.nguyenbao.bakery.domain.model.Brief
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
import vn.nguyenbao.bakery.domain.model.OrderAction
import vn.nguyenbao.bakery.domain.model.Product
import vn.nguyenbao.bakery.domain.model.ProductEdit
import vn.nguyenbao.bakery.domain.model.ProductPrivate
import vn.nguyenbao.bakery.domain.model.Role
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
    /** Nút dùng thử: vào thẳng làm khách thử hoặc người của tiệm, không mật khẩu */
    suspend fun signInDemo(role: Role): Result<UserProfile>
    /** Khách lưu thành tài khoản email/mật khẩu, giữ nguyên đơn đã đặt */
    suspend fun upgradeGuest(name: String, email: String, phone: String, password: String): Result<UserProfile>
    /** Lưu sổ địa chỉ giao hàng */
    suspend fun saveAddresses(list: List<SavedAddress>): Result<Unit>
    /** Cho phép hoặc thôi cho tiệm nhắn nhắc khi gần tới dịp đã đặt bánh năm trước */
    suspend fun setRemindOk(ok: Boolean): Result<Unit>
    /** Xoá tài khoản và hồ sơ của chính mình (đơn hàng giữ lại cho sổ sách của tiệm) */
    suspend fun deleteAccount(): Result<Unit>
    /** Tài khoản có mật khẩu riêng (đăng ký bằng email) hay chỉ đăng nhập qua Google/Facebook */
    val hasPassword: Boolean
    /** Email đã được chủ tài khoản xác minh */
    val emailVerified: Boolean
    suspend fun sendEmailVerification(): Result<Unit>
    /** Đổi mật khẩu; phải nhập đúng mật khẩu hiện tại */
    suspend fun changePassword(current: String, new: String): Result<Unit>
    fun signOut()
}

interface CatalogRepository {
    val categories: Flow<List<Category>>
    /** Mọi sản phẩm, kể cả đang ngừng bán (giao diện khách tự lọc available) */
    val products: Flow<List<Product>>
    /** Giá vốn, ghi chú và lịch sử sửa của từng món; chỉ quản trị đọc được */
    val privates: Flow<Map<String, ProductPrivate>>
    /** Lưu một hoặc nhiều món cùng lúc, kèm lịch sử ai sửa gì và vì sao */
    suspend fun saveProducts(edits: List<ProductEdit>, by: UserProfile, reason: String = ""): Result<Unit>
    /** Chỉ xoá được bản nháp. Món đã bán thì chuyển sang Ngừng bán để giữ lịch sử. */
    suspend fun deleteProduct(product: Product): Result<Unit>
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
    /** Đơn có bánh kem: điều cần trao đổi. Khi có thì chưa có giá, tiệm báo trong phiếu chốt */
    val brief: Brief? = null,
)

data class NewCustomRequest(
    val spec: CustomSpec,
    val delivery: DeliveryMethod,
    val address: String,
    val receiveAt: Long,
    val note: String,
    /** Ảnh mẫu khách chọn từ máy (content://), tải lên Storage khi gửi */
    val referenceImageUri: String? = null,
    val brief: Brief? = null,
    /** Mẫu có sẵn khách bấm hỏi đặt */
    val lines: List<OrderLine> = emptyList(),
    val imageKey: String = "bow",
    val aiImage: Bitmap? = null,
)

/** Đơn mới từ giỏ hàng, dùng chung cho hai kho dữ liệu. Có bánh kem thì chưa có giá chốt, chỉ giữ khoản giảm đã hứa. */
fun NewOrder.toOrder(id: String, user: UserProfile, now: Long): Order {
    val asked = brief != null
    val sum = if (asked) 0 else subtotal + shippingFee - discount
    return Order(id = id, userId = user.uid, customerName = user.name, customerPhone = user.phone, lines = lines, imageKey = imageKey,
        subtotal = if (asked) 0 else subtotal, shippingFee = if (asked) 0 else shippingFee, discount = discount, total = sum,
        delivery = delivery, address = address, payment = if (asked) PaymentMethod.DEPOSIT else payment, receiveAt = receiveAt, createdAt = now,
        log = listOf(placedEntry(user, sum, now)), brief = brief,
        note = listOf(note, promoNote).filter { it.isNotBlank() }.joinToString(" · "))
}

fun NewCustomRequest.toOrder(id: String, user: UserProfile, now: Long, refUrl: String = referenceImageUri.orEmpty(), aiUrl: String = "") =
    Order(id = id, userId = user.uid, customerName = user.name, customerPhone = user.phone, isCustom = true, lines = lines, brief = brief ?: Brief(),
        custom = spec.copy(referenceImageUrl = refUrl, aiImageUrl = aiUrl), imageKey = imageKey, delivery = delivery, address = address,
        payment = PaymentMethod.DEPOSIT, receiveAt = receiveAt, createdAt = now, note = note, log = listOf(placedEntry(user, 0, now)))

interface OrderRepository {
    fun ordersOf(userId: String): Flow<List<Order>>
    fun allOrders(): Flow<List<Order>>
    suspend fun placeOrder(user: UserProfile, order: NewOrder): Result<String>
    suspend fun submitCustomRequest(user: UserProfile, request: NewCustomRequest): Result<String>
    /** Tiệm lập đơn từ cuộc nhắn, kèm luôn phiếu chốt đầu tiên. Trả về mã đơn. */
    suspend fun openFromContact(by: UserProfile, contact: Contact, cake: Product?, delivery: DeliveryMethod, quote: OrderAction.SendQuote): Result<String>
    /**
     * Mọi thao tác trên đơn của cả hai phía: xác nhận, báo giá, tiền, giao bánh, hủy, khiếu nại, nhắn tin.
     * Quy tắc nằm ở [vn.nguyenbao.bakery.domain.model.OrderFlow]; mỗi thao tác thêm đúng một dòng vào sổ ghi của đơn.
     */
    suspend fun act(orderId: String, by: UserProfile, action: OrderAction): Result<Unit>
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
    /** Soạn nháp cho người của tiệm từ đơn đang trao đổi. Chỉ gọi khi bấm nút. */
    suspend fun draftForShop(o: Order): ShopDraft
    /** Đọc cuộc trao đổi, chép lại thành các mục của phiếu chốt. null: chưa đọc được. SlipReader kiểm lại trước khi vào phiếu. */
    suspend fun readTalk(talk: List<TalkLine>, cake: String): SlipFacts?
    /** Soạn nháp câu trả lời trong mục Khách liên hệ. */
    suspend fun draftContactReply(c: Contact): String
    /** Sinh ảnh bánh như thật từ phiếu đặt riêng (bước 2 của quy trình hỏi ý → sinh ảnh → dựng 3D). */
    suspend fun generateCakeImage(form: CustomForm): Result<Bitmap>
    /** Nguồn của ảnh vừa tạo: "Gemini" hoặc "free" (bản miễn phí, chất lượng thấp hơn). */
    val lastImageSource: String
}

/** Tin tiền về từ ngân hàng. App chỉ đọc; việc ghi vào đơn do máy chủ làm để không ai tự khai là đã trả. */
interface BankRepository {
    /** Bản app này có địa chỉ máy chủ không */
    val available: Boolean
    /** Bản demo cho giả một khoản chuyển để xem luồng chạy */
    val canSimulate: Boolean
    fun recent(): Flow<List<BankTx>>
    suspend fun check(): Result<BankLink>
    suspend fun assign(txId: String, orderId: String): Result<Unit>
    suspend fun ignore(txId: String, reason: String): Result<Unit>
    suspend fun simulate(amount: Long, content: String): Result<Unit> = Result.failure(IllegalStateException("Chỉ có trong bản demo."))
}

/** Khách nói chuyện với người của tiệm. Tách khỏi cuộc hỏi trợ lý: tiệm chỉ thấy phần khách đồng ý gửi. */
interface ContactRepository {
    fun of(uid: String): Flow<Contact?>
    fun all(): Flow<List<Contact>>
    /** [aiPart]: đoạn hỏi trợ lý khách cho gửi kèm, chỉ dùng khi khách mở cuộc liên hệ */
    suspend fun send(by: UserProfile, customerUid: String, text: String, aiPart: String = "", invite: Boolean = false, product: String = "", order: String = ""): Result<Unit>
    suspend fun close(by: UserProfile, customerUid: String): Result<Unit>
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
    /** Máy chủ đang chạy thử: ảnh nào cũng trả về cùng một mô hình mẫu, không tốn tiền. */
    suspend fun trial(): Boolean = false
    suspend fun start(image: Bitmap): Result<String>
    suspend fun status(taskId: String): Result<Model3DJob>
    suspend fun download(path: String, dest: File): Result<File>
}

