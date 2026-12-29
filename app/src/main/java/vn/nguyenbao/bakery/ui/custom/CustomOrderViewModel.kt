package vn.nguyenbao.bakery.ui.custom

import vn.nguyenbao.bakery.ui.orders.BriefState
import vn.nguyenbao.bakery.domain.model.ContactWay
import vn.nguyenbao.bakery.domain.model.Shop
import kotlinx.coroutines.withContext

import kotlinx.coroutines.Dispatchers

import android.graphics.BitmapFactory

import android.content.ContentResolver

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import java.io.File
import java.time.LocalTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.domain.model.ChatMessage
import vn.nguyenbao.bakery.domain.model.CustomDraft
import vn.nguyenbao.bakery.domain.model.CustomForm
import vn.nguyenbao.bakery.domain.model.CustomSpec
import vn.nguyenbao.bakery.domain.model.DeliveryMethod
import vn.nguyenbao.bakery.domain.model.Pricing
import vn.nguyenbao.bakery.domain.model.ShopConfig
import vn.nguyenbao.bakery.domain.model.vnd
import vn.nguyenbao.bakery.domain.repository.AdvisorRepository
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.Model3DRepository
import vn.nguyenbao.bakery.domain.repository.NewCustomRequest
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.ui.common.CopyPool
import vn.nguyenbao.bakery.ui.common.appViewModel
import vn.nguyenbao.bakery.ui.components.ActionBar
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.BakeryCard
import vn.nguyenbao.bakery.ui.components.BakeryTextField
import vn.nguyenbao.bakery.ui.components.ChipGroup
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.KeyValue
import vn.nguyenbao.bakery.ui.components.OptionItem
import vn.nguyenbao.bakery.ui.components.OptionList
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.PrimaryButton
import vn.nguyenbao.bakery.ui.components.SectionCard
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.components.TopNav
import vn.nguyenbao.bakery.ui.theme.Bakery
import vn.nguyenbao.bakery.util.TimeUtil

class CustomOrderViewModel(private val auth: AuthRepository, private val orders: OrderRepository, private val advisor: AdvisorRepository,
                            private val modelRepo: Model3DRepository) : ViewModel() {
    val steps = listOf("Chọn kiểu bánh", "Nhận bánh", "Xác nhận")
    var step by mutableIntStateOf(0); private set
    var size by mutableIntStateOf(1)
    var tiers by mutableIntStateOf(0)
    var base by mutableIntStateOf(0)
    var filling by mutableIntStateOf(0)
    var color by mutableIntStateOf(0)
    var cakeText by mutableStateOf("")
    var referenceImage by mutableStateOf<Uri?>(null)
        private set

    /** Ảnh bánh có sẵn khách chọn (thu về tối đa 1280px): đính kèm phiếu và dùng được để dựng 3D. */
    var userPhoto by mutableStateOf<Bitmap?>(null); private set

    /** Khách chọn ảnh từ máy: giữ đường dẫn để gửi kèm phiếu, đọc ảnh nền để xem trước và dựng 3D. */
    fun pickPhoto(uri: Uri, resolver: ContentResolver) {
        referenceImage = uri
        viewModelScope.launch {
            userPhoto = withContext(Dispatchers.IO) { decodeScaled(uri, resolver, 1280) }
            model3d = null; modelError = null
        }
    }

    private fun decodeScaled(uri: Uri, resolver: ContentResolver, maxSide: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }.getOrNull()
    val dates = TimeUtil.customDates()
    var date by mutableIntStateOf(0)
    var time by mutableIntStateOf(1)
    var delivery by mutableStateOf(DeliveryMethod.PICKUP)
    var address by mutableStateOf(auth.currentUser.value?.address.orEmpty())
    var budget by mutableIntStateOf(1)
    var note by mutableStateOf("")
    var submitting by mutableStateOf(false); private set
    // ----- AI agent trò chuyện (mặc định) -----
    var agentMode by mutableStateOf(true)
    val agentMessages = mutableStateListOf(
        ChatMessage(false, CopyPool.agentHello),
    )
    var agentQuick by mutableStateOf(listOf("Sinh nhật 10 người", "Mừng thọ ông bà", "Kỷ niệm ngày cưới", "Bánh cho bé"))
    var agentDraft by mutableStateOf("")
    var agentTyping by mutableStateOf(false); private set
    var form by mutableStateOf(CustomForm()); private set
    private var lastAsked: String? = null
    val agentSource get() = advisor.sourceName

    fun sendToAgent(text: String = agentDraft) {
        val q = text.trim()
        if (q.isEmpty() || agentTyping) return
        agentMessages += ChatMessage(true, q); agentDraft = ""; agentQuick = emptyList(); agentTyping = true; error = null
        viewModelScope.launch {
            val r = advisor.customOrderAgent(agentMessages.toList(), q, form, lastAsked)
            form = r.form
            applyForm(r.form)
            lastAsked = r.form.missing().firstOrNull()
            agentMessages += ChatMessage(false, r.text, source = r.source)
            agentQuick = r.quickReplies
            agentTyping = false
        }
    }

    // ----- Bước 3: dựng mô hình 3D (GLB) từ ảnh AI, qua máy chủ của tiệm -----
    /** Các file mô hình theo mức chi tiết (nhẹ → nặng); trình xem tự chọn mức theo FPS của máy. */
    var model3d by mutableStateOf<List<File>?>(null); private set
    var modelBusy by mutableStateOf(false); private set
    var modelProgress by mutableStateOf(0); private set
    var modelError by mutableStateOf<String?>(null); private set
    /** Thư mục cache: mô hình của khách là dữ liệu tạm, Android tự xoá khi máy cần chỗ. */
    private var cacheDir: File? = null
    private var modelJob: Job? = null

    /** Gọi khi mở màn hình: nhớ thư mục lưu file và nạp mô hình gần nhất (nếu có). */
    fun refreshModel(dir: File, legacyFilesDir: File? = null) {
        cacheDir = dir
        // Bản cũ lưu mô hình trong files/ (không tự dọn): xoá đi để trả chỗ cho máy
        legacyFilesDir?.let { File(it, "models").takeIf { d -> d.exists() }?.deleteRecursively() }
        if (model3d == null) model3d = latestLocalModel(File(dir, "models"))
    }

    /** Mô hình gần nhất trong máy: bộ nhiều mức {id}_lo/md/hi.glb, hoặc một file .glb lẻ. */
    private fun latestLocalModel(dir: File): List<File>? {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".glb") && f.length() > 0 }?.toList().orEmpty()
        if (files.isEmpty()) return null
        val newest = files.maxBy { it.lastModified() }
        val m = Regex("^(.*)_(lo|md|hi)\\.glb$").find(newest.name) ?: return listOf(newest)
        val id = m.groupValues[1]
        return listOf("lo", "md", "hi").map { File(dir, "${id}_$it.glb") }.filter { it.exists() && it.length() > 0 }
    }

    /** Dựng 3D từ ảnh AI (mặc định) hoặc từ ảnh có sẵn của khách ([fromPhoto]). */
    fun buildModel(fromPhoto: Boolean = false) {
        val img = (if (fromPhoto) userPhoto else aiImage) ?: return
        val dir = cacheDir ?: return
        if (!modelRepo.available) { modelError = "Dựng mô hình 3D cần kết nối máy chủ của tiệm."; return }
        modelJob?.cancel()
        modelBusy = true; modelProgress = 0; modelError = null
        modelJob = viewModelScope.launch {
            val fail: (String?) -> Unit = { modelError = it ?: "Chưa dựng được mô hình 3D."; modelBusy = false }
            val taskId = modelRepo.start(img).getOrElse { fail(it.message); return@launch }
            var misses = 0
            repeat(150) { // tối đa khoảng 10 phút
                delay(4_000)
                val job = modelRepo.status(taskId).getOrElse { if (++misses > 5) { fail(it.message); return@launch }; null } ?: return@repeat
                misses = 0
                when {
                    job.failed -> { fail(job.message); return@launch }
                    job.done && job.path != null -> {
                        val levels = job.levels.ifEmpty { listOf("md" to job.path) }
                        // Mức nhẹ nhất tải trước để hiện ngay, các mức chi tiết hơn tải tiếp phía sau
                        val got = mutableListOf<File>()
                        for ((i, lv) in levels.withIndex()) {
                            val dest = File(dir, "models/${taskId}_${lv.first}.glb")
                            val f = modelRepo.download(lv.second, dest).getOrNull()
                            if (f == null) { if (got.isEmpty()) { fail("Chưa tải được mô hình 3D."); return@launch } else break }
                            got += f
                            if (i == 0) { model3d = got.toList(); modelProgress = 100; modelBusy = false }
                        }
                        if (got.size > 1) model3d = got.toList()
                        return@launch
                    }
                    else -> modelProgress = job.progress.coerceIn(0, 99)
                }
            }
            fail("Việc dựng 3D đang lâu hơn thường lệ. Bạn thử lại sau ít phút.")
        }
    }

    // ----- Bước 2: sinh ảnh bánh bằng AI -----
    var aiImage by mutableStateOf<Bitmap?>(null); private set
    var aiImageLoading by mutableStateOf(false); private set
    var aiImageError by mutableStateOf<String?>(null); private set
    /** Ảnh vừa tạo bằng bản miễn phí (chất lượng thấp hơn Gemini) */
    var aiImageFree by mutableStateOf(false); private set

    /** Phiếu từ các lựa chọn ở chế độ chọn tay (để sinh ảnh đúng cái khách đang chọn). */
    private fun manualForm() = form.copy(size = size, tiers = tiers, base = base, filling = filling, color = color,
        cakeText = cakeText.takeIf { it.isNotBlank() })

    fun generateImage() {
        if (aiImageLoading) return
        aiImageLoading = true; aiImageError = null
        viewModelScope.launch {
            advisor.generateCakeImage(if (agentMode) form else manualForm())
                .onSuccess { aiImage = it; aiImageFree = advisor.lastImageSource == "free"; model3d = null; modelError = null }
                .onFailure { aiImageError = it.message }
            aiImageLoading = false
        }
    }

    /** Đồng bộ phiếu của agent sang các lựa chọn của chế độ thủ công (để chuyển qua lại không mất dữ liệu). */
    private fun applyForm(f: CustomForm) {
        f.size?.let { size = it }; f.tiers?.let { tiers = it }; f.base?.let { base = it }; f.filling?.let { filling = it }
        f.color?.let { color = it }; f.cakeText?.let { cakeText = it.ifBlank { "Không" } }; f.date?.let { date = it }
        f.time?.let { time = it }; f.delivery?.let { delivery = it }; f.address?.let { address = it }
        f.budget?.let { budget = it }; f.note?.let { note = it }
        f.occasion?.let { brief.occasion = it }; f.contact?.let { brief.contact = it }
        (f.people ?: f.size?.let { listOf("6–8 người", "8–10 người", "12–14 người", "Trên 15 người")[it] })?.let { brief.people = it }
        f.allergy?.let { if (it == BriefState.NONE) brief.allergic = 0 else { brief.allergic = 1; brief.avoid = it } }
    }

    // ----- AI điền giúp -----
    var aiPrompt by mutableStateOf("")
    var aiLoading by mutableStateOf(false); private set
    var aiResult by mutableStateOf<CustomDraft?>(null); private set

    /** Gửi mô tả cho trợ lý, rồi áp các lựa chọn AI chắc chắn vào phiếu (khách vẫn sửa được). */
    fun fillWithAi() {
        val text = aiPrompt.trim()
        if (text.length < 6 || aiLoading) { error = "Mô tả thêm một chút, ví dụ: bánh 2 tầng mừng thọ bà, 20 người, tông hồng, ít ngọt."; return }
        error = null; aiLoading = true
        viewModelScope.launch {
            val d = advisor.draftCustomCake(text)
            d.sizeIndex?.let { size = it }; d.tierIndex?.let { tiers = it }; d.baseIndex?.let { base = it }
            d.fillingIndex?.let { filling = it }; d.colorIndex?.let { color = it }; d.budgetIndex?.let { budget = it }
            d.cakeText?.let { cakeText = it.take(ShopConfig.CAKE_TEXT_MAX) }
            d.note?.let { if (note.isBlank()) note = it }
            aiResult = d; aiLoading = false
        }
    }
    var error by mutableStateOf<String?>(null); private set
    val brief = BriefState()


    fun next() {
        error = null
        if (step == 0 && cakeText.isBlank()) { error = "Nhập chữ muốn viết lên bánh, hoặc gõ \"Không\" nếu không cần chữ."; return }
        if (step == 1 && delivery == DeliveryMethod.SHIP && address.trim().length < 6) { error = "Nhập địa chỉ giao bánh."; return }
        if (step == 1) brief.problem?.let { error = it; return }
        step = (step + 1).coerceAtMost(2)
    }

    fun back() { error = null; step = (step - 1).coerceAtLeast(0) }
    fun goTo(s: Int) { error = null; step = s }

    fun spec() = CustomSpec(
        size = ShopConfig.customSizes[size].first, tiers = ShopConfig.customTiers[tiers].first,
        base = ShopConfig.customBases[base], filling = ShopConfig.customFillings[filling],
        color = ShopConfig.customColors[color].first, cakeText = cakeText.trim(), budget = ShopConfig.customBudgets[budget],
    )

    fun submit(onDone: (String) -> Unit) {
        val user = auth.currentUser.value ?: return
        error = when {
            user.blocked -> "Tài khoản đang tạm khoá đặt hàng. Bạn gọi tiệm ${Shop.settings.phone} để được hỗ trợ."
            !Shop.settings.acceptingOrders -> Shop.settings.notice.ifBlank { "Tiệm đang tạm ngừng nhận đơn, bạn quay lại sau nhé." }
            user.phone.isBlank() && brief.contact != ContactWay.APP -> "Tài khoản chưa có số điện thoại. Bạn thêm số trong mục Tài khoản, hoặc chọn nhắn trong app."
            else -> brief.problem
        }
        if (error != null) return
        submitting = true
        val parts = ShopConfig.customTimes[time].split(":").map(String::toInt)
        val receiveAt = TimeUtil.toMillis(dates[date], LocalTime.of(parts[0], parts[1]))
        viewModelScope.launch {
            orders.submitCustomRequest(user, NewCustomRequest(
                spec(), delivery, if (delivery == DeliveryMethod.SHIP) address.trim() else Shop.settings.address,
                receiveAt, note.trim(), referenceImage?.toString(), brief.toBrief(), aiImage = aiImage,
            )).onSuccess { onDone(it) }.onFailure { error = it.message }
            submitting = false
        }
    }
}
