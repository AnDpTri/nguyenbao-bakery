package vn.nguyenbao.bakery.data.notify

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
 * Thông báo đơn hàng không cần máy chủ:
 *  - khi app đang chạy: nghe Firestore theo thời gian thực, báo ngay;
 *  - khi app đã tắt: WorkManager kiểm tra mỗi 15 phút (mức tối thiểu của Android).
 * Trạng thái đã báo lưu trong SharedPreferences để không báo lặp.
 */
object Notifier {
    private const val CHANNEL = "orders"
    private const val PREFS = "order_notices"

    fun setup(ctx: Context, container: AppContainer) {
        createChannel(ctx)
        if (!container.usesFirebase) return
        // Theo dõi khi app đang chạy
        @OptIn(ExperimentalCoroutinesApi::class)
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            container.auth.currentUser.flatMapLatest { u ->
                when { u == null -> emptyFlow(); u.isStaff -> container.orders.allOrders(); else -> container.orders.ordersOf(u.uid) }
            }.collect { list -> container.auth.currentUser.value?.let { u -> handle(ctx, u.uid, u.isStaff, list) } }
        }
        // Kiểm tra định kỳ khi app đã tắt
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("order-check", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<OrderCheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
    }

    /** So với lần trước, hiện thông báo cho phần thay đổi, rồi lưu trạng thái mới. */
    @Synchronized
    fun handle(ctx: Context, uid: String, staff: Boolean, orders: List<Order>) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = "$uid-${if (staff) "staff" else "me"}"
        val prev = prefs.getStringSet(key, emptySet())!!.mapNotNull { it.split('=').takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.toMap()
        val seeded = prefs.getBoolean("$key-seeded", false)
        val notices = OrderNotices.diff(prev, orders, staff, firstRun = !seeded)
        notices.forEach { show(ctx, it) }
        prefs.edit().putStringSet(key, orders.map { "${it.id}=${it.status.name}" }.toSet()).putBoolean("$key-seeded", true).apply()
    }

    private fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Đơn hàng", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Báo giá, bánh đã xong, đơn mới cho tiệm"
            })
    }

    private fun show(ctx: Context, n: Notice) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(ctx, n.key.hashCode(),
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("orderId", n.orderId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_bell).setContentTitle(n.title).setContentText(n.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(n.body))
            .setContentIntent(open).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).build()
        runCatching { NotificationManagerCompat.from(ctx).notify(n.key.hashCode(), notif) }
    }
}

/** Chạy nền định kỳ: đọc đơn một lần từ Firestore (phiên đăng nhập còn lưu trong máy) rồi so sánh như khi app đang chạy. */
class OrderCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = runCatching {
        val fu = FirebaseAuth.getInstance().currentUser ?: return Result.success()
        val db = FirebaseFirestore.getInstance()
        val me = db.collection("users").document(fu.uid).get().await().takeIf { it.exists() }?.toUser()
        val staff = me?.role == Role.ADMIN || me?.role == Role.STAFF
        val q = if (staff) db.collection("orders").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            else db.collection("orders").whereEqualTo("userId", fu.uid)
        val orders = q.get().await().documents.map { it.toOrder() }
        Notifier.handle(applicationContext, fu.uid, staff, orders)
        Result.success()
    }.getOrElse { Result.retry() }
}
