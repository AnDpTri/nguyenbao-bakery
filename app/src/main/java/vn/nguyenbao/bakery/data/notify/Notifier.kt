package vn.nguyenbao.bakery.data.notify

import kotlinx.coroutines.flow.map
import vn.nguyenbao.bakery.data.firebase.toContact
import vn.nguyenbao.bakery.domain.model.Contact
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import vn.nguyenbao.bakery.MainActivity
import vn.nguyenbao.bakery.R
import vn.nguyenbao.bakery.data.firebase.toOrder
import vn.nguyenbao.bakery.data.firebase.toUser
import vn.nguyenbao.bakery.di.AppContainer
import vn.nguyenbao.bakery.domain.model.Order
import vn.nguyenbao.bakery.domain.model.Role

/**
 * Thông báo đơn hàng và tin nhắn:
 *  - khi app đang chạy: nghe Firestore theo thời gian thực, báo ngay;
 *  - khi app đã tắt: máy chủ đánh thức qua [PushService]; phòng khi tín hiệu không tới thì WorkManager kiểm tra mỗi 15 phút (mức tối thiểu của Android).
 * Trạng thái đã báo lưu trong SharedPreferences để không báo lặp.
 */
object Notifier {
    private const val CHANNEL = "orders"
    private const val PREFS = "order_notices"

    fun setup(ctx: Context, container: AppContainer) {
        createChannel(ctx)
        // Bản demo giữ dữ liệu trong bộ nhớ, mở lại app là về như đầu nên dấu đã báo cũng phải xoá
        if (!container.usesFirebase) ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        // Theo dõi khi app đang chạy
        @OptIn(ExperimentalCoroutinesApi::class)
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            container.auth.currentUser.flatMapLatest { u ->
                when { u == null -> emptyFlow(); u.isStaff -> container.orders.allOrders(); else -> container.orders.ordersOf(u.uid) }
            }.collect { list -> container.auth.currentUser.value?.let { u -> handle(ctx, u.uid, u.isStaff, list) } }
        }
        @OptIn(ExperimentalCoroutinesApi::class)
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            container.auth.currentUser.flatMapLatest { u ->
                when { u == null -> emptyFlow(); u.isStaff -> container.contacts.all(); else -> container.contacts.of(u.uid).map { listOfNotNull(it) } }
            }.collect { list -> container.auth.currentUser.value?.let { u -> handleContacts(ctx, u.uid, u.isStaff, list) } }
        }
        if (container.usesFirebase) CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            container.auth.currentUser.distinctUntilChanged { a, b -> a?.uid == b?.uid && a?.isStaff == b?.isStaff }.collect { it?.let(Push::register) }
        }
        // Kiểm tra định kỳ khi app đã tắt
        if (container.usesFirebase) WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("order-check", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<OrderCheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
    }

    /** Đọc đơn và tin nhắn một lần từ Firestore (phiên đăng nhập còn lưu trong máy) rồi so sánh như khi app đang chạy. false: chưa đọc được, thử lại sau. */
    suspend fun checkOnce(ctx: Context): Boolean = runCatching {
        val fu = FirebaseAuth.getInstance().currentUser ?: return true
        val db = FirebaseFirestore.getInstance()
        val me = db.collection("users").document(fu.uid).get().await().takeIf { it.exists() }?.toUser()
        val staff = me?.role == Role.ADMIN || me?.role == Role.STAFF
        val q = if (staff) db.collection("orders").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            else db.collection("orders").whereEqualTo("userId", fu.uid)
        val orders = q.get().await().documents.map { it.toOrder() }
        handle(ctx, fu.uid, staff, orders)
        val contacts = if (staff) db.collection("contacts").orderBy("updatedAt", Query.Direction.DESCENDING).limit(100).get().await().documents
            else listOf(db.collection("contacts").document(fu.uid).get().await()).filter { it.exists() }
        handleContacts(ctx, fu.uid, staff, contacts.map { it.toContact() })
        true
    }.getOrElse { false }

    /** So với lần trước, hiện thông báo cho phần thay đổi, rồi lưu trạng thái mới. */
    @Synchronized
    fun handle(ctx: Context, uid: String, staff: Boolean, orders: List<Order>) =
        track(ctx, "$uid-${if (staff) "staff" else "me"}", orders.associate { it.id to OrderNotices.mark(it) }) { prev, first -> OrderNotices.diff(prev, orders, staff, first) }

    @Synchronized
    fun handleContacts(ctx: Context, uid: String, staff: Boolean, list: List<Contact>) =
        track(ctx, "contact-$uid-${if (staff) "staff" else "me"}", list.associate { it.uid to ContactNotices.mark(it) }) { prev, first -> ContactNotices.diff(prev, list, staff, first) }

    private fun track(ctx: Context, key: String, marks: Map<String, String>, diff: (Map<String, String>, Boolean) -> List<Notice>) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val prev = prefs.getStringSet(key, emptySet())!!.mapNotNull { it.split('=').takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.toMap()
        val seeded = prefs.getBoolean("$key-seeded", false)
        diff(prev, !seeded).forEach { show(ctx, it) }
        prefs.edit().putStringSet(key, marks.map { "${it.key}=${it.value}" }.toSet()).putBoolean("$key-seeded", true).apply()
    }

    private fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Đơn hàng", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tin nhắn, phiếu chốt, bánh đã xong, đơn mới cho tiệm"
            })
    }

    private fun show(ctx: Context, n: Notice) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(ctx, n.key.hashCode(),
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("open", n.route.ifBlank { "order/${n.orderId}" }),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_bell).setContentTitle(n.title).setContentText(n.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.body))
            .setContentIntent(open).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).build()
        runCatching { NotificationManagerCompat.from(ctx).notify(n.key.hashCode(), notif) }
    }
}

/** Chạy nền định kỳ, phòng khi tín hiệu tức thì không tới. */
class OrderCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = if (Notifier.checkOnce(applicationContext)) Result.success() else Result.retry()
}
