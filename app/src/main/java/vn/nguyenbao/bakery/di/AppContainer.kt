package vn.nguyenbao.bakery.di

import android.app.Application
import android.content.Context
import com.google.firebase.FirebaseApp
import vn.nguyenbao.bakery.BuildConfig
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.data.demo.DemoAuthRepository
import vn.nguyenbao.bakery.data.demo.DemoCatalogRepository
import vn.nguyenbao.bakery.data.demo.DemoOrderRepository
import vn.nguyenbao.bakery.data.demo.DemoPromoRepository
import vn.nguyenbao.bakery.data.demo.UnavailableModel3D
import vn.nguyenbao.bakery.data.firebase.FirebaseAuthRepository
import vn.nguyenbao.bakery.data.firebase.FirebaseModel3DService
import vn.nguyenbao.bakery.data.firebase.FirestoreCatalogRepository
import vn.nguyenbao.bakery.data.firebase.FirestoreOrderRepository
import vn.nguyenbao.bakery.data.firebase.FirestorePromoRepository
import vn.nguyenbao.bakery.data.firebase.GeminiAdvisor
import vn.nguyenbao.bakery.data.local.CartRepository
import vn.nguyenbao.bakery.data.local.FavoritesRepository
import vn.nguyenbao.bakery.data.remote.WorkerModel3DService
import vn.nguyenbao.bakery.domain.repository.AdvisorRepository
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.domain.repository.Model3DRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository
import vn.nguyenbao.bakery.domain.repository.PromoRepository

/**
 * Nơi tạo các Repository một lần cho cả app (dependency injection thủ công).
 * Có cấu hình Firebase thì dùng Firebase, chưa có thì dùng dữ liệu demo trong máy.
 */
class AppContainer(context: Context) {
    val usesFirebase: Boolean = FirebaseApp.getApps(context).isNotEmpty()

    val auth: AuthRepository = if (usesFirebase) FirebaseAuthRepository() else DemoAuthRepository()
    val catalog: CatalogRepository = if (usesFirebase) FirestoreCatalogRepository() else DemoCatalogRepository()
    val orders: OrderRepository = if (usesFirebase) FirestoreOrderRepository() else DemoOrderRepository()
    val advisor: AdvisorRepository = if (usesFirebase) GeminiAdvisor() else MenuAdvisor()
    /** Dựng 3D: Cloudflare Worker nếu đã đặt model3d.url, không thì Cloud Functions (cần gói Blaze). */
    val model3d: Model3DRepository = when {
        !usesFirebase -> UnavailableModel3D()
        BuildConfig.MODEL3D_URL.isNotBlank() -> WorkerModel3DService(BuildConfig.MODEL3D_URL)
        else -> FirebaseModel3DService()
    }
    val promos: PromoRepository =
        if (usesFirebase) FirestorePromoRepository(auth) else DemoPromoRepository()
    val cart = CartRepository()
    val favorites = FavoritesRepository()
}

