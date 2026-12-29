package vn.nguyenbao.bakery

import android.app.Application
import android.content.Context
import com.google.firebase.FirebaseApp
import vn.nguyenbao.bakery.data.advisor.MenuAdvisor
import vn.nguyenbao.bakery.data.demo.DemoAuthRepository
import vn.nguyenbao.bakery.data.demo.DemoCatalogRepository
import vn.nguyenbao.bakery.data.demo.DemoOrderRepository
import vn.nguyenbao.bakery.data.firebase.FirebaseAuthRepository
import vn.nguyenbao.bakery.data.firebase.FirestoreCatalogRepository
import vn.nguyenbao.bakery.data.firebase.FirestoreOrderRepository
import vn.nguyenbao.bakery.data.firebase.GeminiAdvisor
import vn.nguyenbao.bakery.domain.repository.AdvisorRepository
import vn.nguyenbao.bakery.domain.repository.AuthRepository
import vn.nguyenbao.bakery.data.local.CartRepository
import vn.nguyenbao.bakery.domain.repository.CatalogRepository
import vn.nguyenbao.bakery.data.local.FavoritesRepository
import vn.nguyenbao.bakery.domain.repository.OrderRepository

import vn.nguyenbao.bakery.di.AppContainer

class BakeryApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        if (container.usesFirebase) AppCheckSetup.install()
        // Thông báo tin nhắn / bánh xong / đơn mới (không cần máy chủ)
        vn.nguyenbao.bakery.data.notify.Notifier.setup(this, container)
    }
}
