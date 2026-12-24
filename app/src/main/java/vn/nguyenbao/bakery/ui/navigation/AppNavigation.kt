package vn.nguyenbao.bakery.ui.navigation

import vn.nguyenbao.bakery.ui.admin.CategoriesScreen
import vn.nguyenbao.bakery.ui.admin.TestDataScreen
import vn.nguyenbao.bakery.ui.admin.ReviewsAdminScreen

import vn.nguyenbao.bakery.ui.admin.CampaignsScreen

import vn.nguyenbao.bakery.ui.admin.CustomersScreen

import vn.nguyenbao.bakery.ui.admin.ShopSettingsScreen

import vn.nguyenbao.bakery.ui.admin.ShopHubScreen

import android.app.Activity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.ui.account.AccountScreen
import vn.nguyenbao.bakery.ui.admin.AdminHomeScreen
import vn.nguyenbao.bakery.ui.admin.AdminOrdersScreen
import vn.nguyenbao.bakery.ui.admin.AdminProductsScreen
import vn.nguyenbao.bakery.ui.admin.ProductEditScreen
import vn.nguyenbao.bakery.ui.auth.LoginScreen
import vn.nguyenbao.bakery.ui.cart.CartScreen
import vn.nguyenbao.bakery.ui.chat.ChatScreen
import vn.nguyenbao.bakery.ui.common.appContainer
import vn.nguyenbao.bakery.ui.components.BIcon
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.popOnChange
import vn.nguyenbao.bakery.ui.custom.CustomOrderScreen
import vn.nguyenbao.bakery.ui.detail.ProductDetailScreen
import vn.nguyenbao.bakery.ui.home.HomeScreen
import vn.nguyenbao.bakery.ui.notifications.NotificationsScreen
import vn.nguyenbao.bakery.domain.model.OrderStatus
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import vn.nguyenbao.bakery.ui.orders.OrdersScreen
import vn.nguyenbao.bakery.ui.promo.AdventScreen
import vn.nguyenbao.bakery.ui.promo.PromoScreen
import vn.nguyenbao.bakery.ui.season.ParticleKind
import vn.nguyenbao.bakery.ui.season.Season
import vn.nguyenbao.bakery.ui.season.SeasonEdge
import vn.nguyenbao.bakery.ui.season.SeasonalParticles
import vn.nguyenbao.bakery.ui.theme.Bakery

object Routes {
    const val HOME = "home"
    const val CUSTOM = "custom"
    const val CHAT = "chat"
    const val CART = "cart"
    const val ORDERS = "orders?highlight={highlight}"
    const val DETAIL = "detail/{id}?size={size}"
    const val ACCOUNT = "account"
    const val NOTIFICATIONS = "notifications"
    const val PROMOS = "promos"
    const val ADVENT = "advent"
    const val ADMIN_HOME = "admin"
    const val ADMIN_ORDERS = "admin/orders?tab={tab}"
    const val ADMIN_PRODUCTS = "admin/products"
    const val ADMIN_PRODUCT_EDIT = "admin/products/edit?id={id}"
    const val ADMIN_SHOP = "admin/shop"
    const val ADMIN_SETTINGS = "admin/shop/settings"
    const val ADMIN_CUSTOMERS = "admin/shop/customers"
    const val ADMIN_CAMPAIGNS = "admin/shop/campaigns"
    const val ADMIN_REVIEWS = "admin/shop/reviews"
    const val ADMIN_CATEGORIES = "admin/shop/categories"
    const val ADMIN_TEST_DATA = "admin/shop/testdata"

    fun detail(id: String, size: Int = 1) = "detail/$id?size=$size"
    fun orders(highlight: String? = null) = if (highlight == null) "orders" else "orders?highlight=$highlight"
    fun adminOrders(tab: Int = 0) = "admin/orders?tab=$tab"
    fun editProduct(id: String) = "admin/products/edit?id=$id"
}

private data class Tab(val route: String, val nav: String, val label: String, val icon: Ico)

private val customerTabs = listOf(
    Tab(Routes.HOME, Routes.HOME, "Trang chủ", Ico.Home),
    Tab(Routes.CUSTOM, Routes.CUSTOM, "Đặt riêng", Ico.Cake),
    Tab(Routes.CHAT, Routes.CHAT, "Trợ lý AI", Ico.Spark),
    // Giỏ hàng và Đơn hàng nằm trên đầu trang chủ; Thông báo và Tài khoản ở thanh dưới
    Tab(Routes.NOTIFICATIONS, Routes.NOTIFICATIONS, "Thông báo", Ico.Bell),
    Tab(Routes.ACCOUNT, Routes.ACCOUNT, "Tài khoản", Ico.User),
)
private val adminTabs = listOf(
    Tab(Routes.ADMIN_HOME, Routes.ADMIN_HOME, "Tổng quan", Ico.Grid),
    Tab(Routes.ADMIN_ORDERS, Routes.adminOrders(), "Đơn hàng", Ico.Receipt),
    Tab(Routes.ADMIN_PRODUCTS, Routes.ADMIN_PRODUCTS, "Sản phẩm", Ico.Cake),
    Tab(Routes.ADMIN_SHOP, Routes.ADMIN_SHOP, "Cửa hàng", Ico.Store),
    Tab(Routes.ACCOUNT, Routes.ACCOUNT, "Tài khoản", Ico.User),
)
/** Nhân viên: chỉ xử lý đơn */
private val staffTabs = listOf(
    Tab(Routes.ADMIN_ORDERS, Routes.adminOrders(), "Đơn hàng", Ico.Receipt),
    Tab(Routes.ACCOUNT, Routes.ACCOUNT, "Tài khoản", Ico.User),
)
/** Màn hình có thanh tab dưới. Màn tác vụ (chi tiết, đặt riêng, trợ lý) ẩn thanh tab để tập trung. */
private val customerTabRoutes = setOf(Routes.HOME, Routes.NOTIFICATIONS, Routes.ACCOUNT, Routes.CART, Routes.ORDERS)
private val adminTabRoutes = setOf(Routes.ADMIN_HOME, Routes.ADMIN_ORDERS, Routes.ADMIN_PRODUCTS, Routes.ADMIN_SHOP, Routes.ACCOUNT)
/** Màn quản trị có đầu trang màu espresso: biểu tượng thanh trạng thái phải sáng. */
private val darkHeaderRoutes = setOf(Routes.ADMIN_HOME, Routes.ADMIN_ORDERS, Routes.ADMIN_PRODUCTS, Routes.ADMIN_SHOP)

@Composable
private fun StatusBarIcons(light: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !light
    }
}

/** Gốc giao diện: chọn màn hình theo trạng thái đăng nhập và vai trò. */
@Composable
fun AppRoot() {
    val container = appContainer()
    val user by container.auth.currentUser.collectAsStateWithLifecycle()
    val restoring by container.auth.restoring.collectAsStateWithLifecycle()
    val c = Bakery.colors
    if (user?.isStaff != true) StatusBarIcons(light = false)
    when {
        restoring -> Box(Modifier.fillMaxSize().background(c.background), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.primary) }
        user == null -> LoginScreen()
        // key: đổi tài khoản thì dựng lại NavHost từ đầu
        user!!.isStaff -> key(user!!.uid) { AdminApp(fullAccess = user!!.isAdmin) }
        else -> key(user!!.uid) { CustomerApp() }
    }
}

@Composable
private fun rememberSnackbar(): Pair<SnackbarHostState, (String) -> Unit> {
    val host = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    return host to { msg: String -> scope.launch { host.currentSnackbarData?.dismiss(); host.showSnackbar(msg) }; Unit }
}

@Composable
private fun CustomerApp() {
    val nav = rememberNavController()
    val (snack, show) = rememberSnackbar()
    val scope = rememberCoroutineScope()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    // Số báo giá tiệm gửi mà khách chưa chốt: chấm đỏ trên tab Thông báo
    val container = appContainer()
    val pendingQuotes = remember(container) {
        container.auth.currentUser.flatMapLatest { u ->
            if (u == null) flowOf(emptyList()) else container.orders.ordersOf(u.uid)
        }.map { list -> list.count { it.status == OrderStatus.QUOTED } }
    }.collectAsStateWithLifecycle(0).value

    SeasonalOverlay {
    Scaffold(
        containerColor = Bakery.colors.background,
        snackbarHost = {
            // Ở màn Chi tiết, đẩy thông báo lên trên thanh nút "Thêm giỏ / Đặt ngay"
            SnackbarHost(snack, Modifier.padding(bottom = if (route == Routes.DETAIL) 76.dp else 0.dp)) {
                Snackbar(it, containerColor = Bakery.colors.primary, contentColor = Bakery.colors.onPrimary, actionColor = Bakery.colors.heroGold)
            }
        },
        bottomBar = { if (route in customerTabRoutes) BottomBar(customerTabs, route, nav, badge = mapOf(Routes.NOTIFICATIONS to pendingQuotes)) },
    ) { padding ->
        NavHost(nav, startDestination = Routes.HOME, enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 8 } },
            exitTransition = { fadeOut(tween(160)) }, popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 8 } }) {
            composable(Routes.HOME) {
                HomeScreen(onOpenProduct = { nav.navigate(Routes.detail(it)) }, onCustomOrder = { nav.navigate(Routes.CUSTOM) },
                    onAdvisor = { nav.navigate(Routes.CHAT) }, onOpenCart = { nav.navigate(Routes.CART) { launchSingleTop = true } },
                    onOpenOrders = { nav.navigate(Routes.orders()) { launchSingleTop = true } },
                    onPromos = { nav.navigate(Routes.PROMOS) }, contentPadding = padding)
            }
            composable(Routes.DETAIL, listOf(navArgument("id") { type = NavType.StringType }, navArgument("size") { type = NavType.IntType; defaultValue = 1 })) { e ->
                ProductDetailScreen(e.arguments?.getString("id").orEmpty(), e.arguments?.getInt("size") ?: 1, onBack = { nav.popBackStack() },
                    // "Giỏ": thêm rồi ở lại xem tiếp; "Đặt ngay": thêm rồi sang giỏ để thanh toán
                    onAdded = { name -> scope.launch {
                        snack.currentSnackbarData?.dismiss()
                        if (snack.showSnackbar("Đã thêm $name vào giỏ", actionLabel = "Xem giỏ", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                            nav.navigate(Routes.CART) { popUpTo(Routes.HOME) }
                    } },
                    onBuyNow = { _ -> nav.navigate(Routes.CART) { popUpTo(Routes.HOME) } },
                    onOpenProduct = { id -> nav.navigate(Routes.detail(id)) })
            }
            composable(Routes.CUSTOM) {
                CustomOrderScreen(onBack = { nav.popBackStack() }, onSubmitted = { id ->
                    nav.navigate(Routes.orders(id)) { popUpTo(Routes.HOME) }; show("Đã gửi yêu cầu $id · tiệm báo giá trong 30 phút")
                })
            }
            composable(Routes.CHAT) {
                ChatScreen(onBack = { nav.popBackStack() }, onOpenProduct = { id, size -> nav.navigate(Routes.detail(id, size)) },
                    onCustomOrder = { nav.navigate(Routes.CUSTOM) })
            }
            composable(Routes.CART) {
                CartScreen(onBrowse = { nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } } }, contentPadding = padding,
                    onPlaced = { id -> nav.navigate(Routes.orders(id)) { popUpTo(Routes.HOME) }; show("Đã nhận đơn $id") })
            }
            composable(Routes.ORDERS, listOf(navArgument("highlight") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
                OrdersScreen(e.arguments?.getString("highlight"), padding, show,
                    onReordered = { nav.navigate(Routes.CART) { launchSingleTop = true } })
            }
            composable(Routes.ACCOUNT) { AccountScreen(onBack = null, onMessage = show, onPromos = { nav.navigate(Routes.PROMOS) }, contentPadding = padding) }
            composable(Routes.NOTIFICATIONS) {
                NotificationsScreen(contentPadding = padding, onOpenOrder = { id -> nav.navigate(Routes.orders(id)) { launchSingleTop = true } })
            }
            composable(Routes.PROMOS) { PromoScreen(onBack = { nav.popBackStack() }, onAdvent = { nav.navigate(Routes.ADVENT) }) }
            composable(Routes.ADVENT) {
                AdventScreen(onBack = { nav.popBackStack() },
                    onWallet = { nav.navigate(Routes.PROMOS) { popUpTo(Routes.PROMOS) { inclusive = true } } })
            }
        }
    }
    }
}

@Composable
private fun AdminApp(fullAccess: Boolean) {
    val nav = rememberNavController()
    val (snack, show) = rememberSnackbar()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    StatusBarIcons(light = route in darkHeaderRoutes)
    SeasonalOverlay {
    Scaffold(
        containerColor = Bakery.colors.background,
        snackbarHost = { SnackbarHost(snack) { Snackbar(it, containerColor = Bakery.colors.primary, contentColor = Bakery.colors.onPrimary) } },
        bottomBar = { if (route in adminTabRoutes) BottomBar(if (fullAccess) adminTabs else staffTabs, route, nav) },
    ) { padding ->
        NavHost(nav, startDestination = if (fullAccess) Routes.ADMIN_HOME else Routes.ADMIN_ORDERS, enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 8 } },
            exitTransition = { fadeOut(tween(160)) }, popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 8 } }) {
            composable(Routes.ADMIN_HOME) {
                AdminHomeScreen(onOpenOrders = { tab -> nav.navigate(Routes.adminOrders(tab)) { launchSingleTop = true } },
                    onAccount = { nav.navigate(Routes.ACCOUNT) { launchSingleTop = true } }, onMessage = show, contentPadding = padding)
            }
            composable(Routes.ADMIN_ORDERS, listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })) { e ->
                AdminOrdersScreen(e.arguments?.getInt("tab") ?: 0, padding, show)
            }
            composable(Routes.ADMIN_PRODUCTS) { AdminProductsScreen(padding, show, onEdit = { nav.navigate(Routes.editProduct(it)) },
                onCategories = { nav.navigate(Routes.ADMIN_CATEGORIES) }) }
            composable(Routes.ADMIN_PRODUCT_EDIT, listOf(navArgument("id") { type = NavType.StringType; defaultValue = "" })) { e ->
                ProductEditScreen(e.arguments?.getString("id").orEmpty(), onClose = { nav.popBackStack() }, onMessage = show)
            }
            composable(Routes.ACCOUNT) { AccountScreen(onBack = null, onMessage = show, contentPadding = padding) }
            composable(Routes.ADMIN_SHOP) { ShopHubScreen(padding) { nav.navigate("admin/shop/$it") } }
            composable(Routes.ADMIN_SETTINGS) { ShopSettingsScreen(onBack = { nav.popBackStack() }, onMessage = show) }
            composable(Routes.ADMIN_CUSTOMERS) { CustomersScreen(onBack = { nav.popBackStack() }, onMessage = show) }
            composable(Routes.ADMIN_CAMPAIGNS) { CampaignsScreen(onBack = { nav.popBackStack() }, onMessage = show) }
            composable(Routes.ADMIN_CATEGORIES) { CategoriesScreen(onBack = { nav.popBackStack() }, onMessage = show) }
            composable(Routes.ADMIN_TEST_DATA) { TestDataScreen(onBack = { nav.popBackStack() }, onMessage = show) }
            composable(Routes.ADMIN_REVIEWS) { ReviewsAdminScreen(onBack = { nav.popBackStack() }) }
        }
    }
    }
}

/**
 * Bọc toàn bộ app bằng lớp hạt rơi theo mùa (tuyết Noel, mai Tết...).
 * Lớp này chỉ vẽ, không nhận chạm, nên không cản nút bấm hay ô nhập.
 */
@Composable
private fun SeasonalOverlay(content: @Composable () -> Unit) {
    val season = remember { Season.of() }
    Box(Modifier.fillMaxSize()) {
        content()
        SeasonalParticles(season, Modifier.fillMaxSize(), count = 14, alpha = 0.55f, scale = 0.7f,
            // Tuyết màu xám xanh nhạt để thấy được trên nền kem và trên đầu trang nâu
            colorsOverride = if (season.particle == ParticleKind.SNOW) listOf(Color(0xFFB7C5D3), Color(0xFFD9E3EC), Color(0xFFE6C998)) else null)
    }
}

@Composable
private fun BottomBar(tabs: List<Tab>, current: String?, nav: NavHostController, badge: Map<String, Int> = emptyMap()) {
    val c = Bakery.colors
    val season = remember { Season.of() }
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        Divider()
        SeasonEdge(season, Modifier.fillMaxWidth().height(12.dp))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 2.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceAround) {
            tabs.forEach { t ->
                val on = current == t.route
                val n = badge[t.route] ?: 0
                Column(
                    Modifier.weight(1f).clip(CircleShape)
                        .selectable(on, role = Role.Tab) {
                            if (!on) nav.navigate(t.nav) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true; restoreState = true
                            }
                        }
                        .semantics { selected = on; contentDescription = t.label + if (n > 0) ", $n món" else "" }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        BIcon(t.icon, size = 22.dp, tint = if (on) c.primary else c.muted)
                        // Số trên giỏ nhún nhẹ mỗi khi thêm/bớt món
                        if (n > 0) Text(n.toString(), style = Bakery.type.muted.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = c.text,
                            modifier = Modifier.align(Alignment.TopEnd).offset(x = 9.dp, y = (-5).dp).popOnChange(n).clip(CircleShape).background(c.accent)
                                .padding(horizontal = 5.dp))
                    }
                    Text(t.label, style = Bakery.type.muted.copy(fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (on) c.primary else c.muted, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                    Box(Modifier.padding(top = 3.dp).size(width = 18.dp, height = 2.dp).background(if (on) c.accent else c.surface))
                }
            }
        }
    }
}
