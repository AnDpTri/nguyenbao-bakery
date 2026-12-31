package vn.nguyenbao.bakery.ui.navigation

import vn.nguyenbao.bakery.domain.model.BankState
import vn.nguyenbao.bakery.ui.admin.BankScreen
import kotlinx.coroutines.flow.combine
import vn.nguyenbao.bakery.domain.model.inbox
import vn.nguyenbao.bakery.ui.admin.ContactScreen
import vn.nguyenbao.bakery.ui.admin.ContactsScreen
import vn.nguyenbao.bakery.ui.policy.PolicyScreen
import vn.nguyenbao.bakery.ui.policy.PolicyListScreen
import vn.nguyenbao.bakery.ui.orders.OrderDetailScreen
import vn.nguyenbao.bakery.ui.admin.LedgerScreen
import vn.nguyenbao.bakery.ui.theme.LocalPlain
import vn.nguyenbao.bakery.ui.theme.AdminTheme
import vn.nguyenbao.bakery.ui.theme.Boxed
import vn.nguyenbao.bakery.util.TimeUtil
import vn.nguyenbao.bakery.domain.model.Side
import vn.nguyenbao.bakery.domain.model.OrderFlow
import vn.nguyenbao.bakery.domain.model.OrderFilter
import androidx.navigation.NavGraphBuilder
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import vn.nguyenbao.bakery.ui.custom.Studio3DScreen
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
    const val STUDIO = "studio"
    const val CHAT = "chat"
    const val CART = "cart"
    const val ORDERS = "orders"
    const val ORDER = "order/{id}?go={go}"
    const val POLICIES = "policies"
    const val POLICY = "policy/{key}"
    const val DETAIL = "detail/{id}?size={size}"
    const val ACCOUNT = "account"
    const val NOTIFICATIONS = "notifications"
    const val PROMOS = "promos"
    const val ADVENT = "advent"
    const val ADMIN_HOME = "admin"
    const val ADMIN_ORDERS = "admin/orders?filter={filter}"
    const val ADMIN_LEDGER = "admin/ledger?range={range}"
    const val ADMIN_PRODUCTS = "admin/products"
    const val ADMIN_PRODUCT_EDIT = "admin/products/edit?id={id}"
    const val CHAT_CAKE = "ask/{cake}"
    const val ADMIN_CONTACTS = "admin/contacts"
    const val ADMIN_CONTACT = "admin/contact/{uid}"
    const val ADMIN_SHOP = "admin/shop"
    const val ADMIN_SETTINGS = "admin/shop/settings"
    const val ADMIN_CUSTOMERS = "admin/shop/customers"
    const val ADMIN_CAMPAIGNS = "admin/shop/campaigns"
    const val ADMIN_REVIEWS = "admin/shop/reviews"
    const val ADMIN_BANK = "admin/shop/bank"
    const val ADMIN_CATEGORIES = "admin/shop/categories"
    const val ADMIN_TEST_DATA = "admin/shop/testdata"

    fun detail(id: String, size: Int = 1) = "detail/$id?size=$size"
    /** [go]: mở luôn hộp thoại việc chính của đơn (bấm nút trên thẻ) */
    fun order(id: String, go: Boolean = false) = "order/$id?go=$go"
    fun policy(key: String) = "policy/$key"
    fun askAbout(cake: String) = "ask/$cake"
    fun adminOrders(filter: String = "") = "admin/orders?filter=$filter"
    fun ledger(range: Int) = "admin/ledger?range=$range"
    fun editProduct(id: String) = "admin/products/edit?id=$id"
}

/** Màn cần mở do khách chạm thông báo, chờ tới khi đăng nhập xong. */
object OpenRequest { val route = kotlinx.coroutines.flow.MutableStateFlow<String?>(null) }

@Composable
private fun OpenFromNotice(nav: NavHostController, staff: Boolean) {
    val go by OpenRequest.route.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(go) {
        val r = go ?: return@LaunchedEffect
        OpenRequest.route.value = null
        if (r.startsWith("order/") || staff == r.startsWith("admin/")) nav.navigate(r) { launchSingleTop = true }
    }
}

private data class Tab(val route: String, val nav: String, val label: String, val icon: Ico)

private val customerTabs = listOf(
    Tab(Routes.HOME, Routes.HOME, "Trang chủ", Ico.Home),
    Tab(Routes.STUDIO, Routes.STUDIO, "Bánh 3D", Ico.Cake),
    Tab(Routes.CHAT, Routes.CHAT, "Liên hệ", Ico.Chat),
    // Giỏ hàng và Đơn hàng nằm trên đầu trang chủ; Thông báo và Tài khoản ở thanh dưới
    Tab(Routes.NOTIFICATIONS, Routes.NOTIFICATIONS, "Thông báo", Ico.Bell),
    Tab(Routes.ACCOUNT, Routes.ACCOUNT, "Tài khoản", Ico.User),
)
private val adminTabs = listOf(
    Tab(Routes.ADMIN_HOME, Routes.ADMIN_HOME, "Tổng quan", Ico.Grid),
    Tab(Routes.ADMIN_ORDERS, Routes.adminOrders(), "Đơn hàng", Ico.Receipt),
    Tab(Routes.ADMIN_CONTACTS, Routes.ADMIN_CONTACTS, "Liên hệ", Ico.Chat),
    Tab(Routes.ADMIN_PRODUCTS, Routes.ADMIN_PRODUCTS, "Sản phẩm", Ico.Cake),
    Tab(Routes.ADMIN_SHOP, Routes.ADMIN_SHOP, "Cửa hàng", Ico.Store),
    Tab(Routes.ACCOUNT, Routes.ACCOUNT, "Tài khoản", Ico.User),
)
/** Nhân viên: xử lý đơn và trả lời khách */
private val staffTabs = listOf(
    Tab(Routes.ADMIN_ORDERS, Routes.adminOrders(), "Đơn hàng", Ico.Receipt),
    Tab(Routes.ADMIN_CONTACTS, Routes.ADMIN_CONTACTS, "Liên hệ", Ico.Chat),
    Tab(Routes.ACCOUNT, Routes.ACCOUNT, "Tài khoản", Ico.User),
)
/** Màn hình có thanh tab dưới. Màn tác vụ (chi tiết, đặt riêng, trợ lý) ẩn thanh tab để tập trung. */
private val customerTabRoutes = setOf(Routes.HOME, Routes.STUDIO, Routes.NOTIFICATIONS, Routes.ACCOUNT, Routes.CART, Routes.ORDERS)
private val adminTabRoutes = setOf(Routes.ADMIN_HOME, Routes.ADMIN_ORDERS, Routes.ADMIN_CONTACTS, Routes.ADMIN_PRODUCTS, Routes.ADMIN_SHOP, Routes.ACCOUNT)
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
    StatusBarIcons(light = false)
    when {
        restoring -> Box(Modifier.fillMaxSize().background(c.background), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.primary) }
        user == null -> LoginScreen()
        // key: đổi tài khoản thì dựng lại NavHost từ đầu
        user!!.isStaff -> key(user!!.uid) { AdminTheme { AdminApp(fullAccess = user!!.isAdmin) } }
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
    // Số đơn đang chờ khách trả lời hoặc trả tiền: số trên tab Thông báo
    val container = appContainer()
    val pendingQuotes = remember(container) {
        container.auth.currentUser.flatMapLatest { u ->
            if (u == null) flowOf(emptyList()) else container.orders.ordersOf(u.uid)
        }.map { list -> val now = TimeUtil.now(); list.count { OrderFlow.turn(it, now).waitingOn == Side.CUSTOMER } }
    }.collectAsStateWithLifecycle(0).value

    // Tiệm trả lời xong mà cuộc còn mở: nhắc trên tab Liên hệ
    val answered = remember(container) { container.auth.currentUser.flatMapLatest { u -> if (u == null) flowOf(null) else container.contacts.of(u.uid) }
        .map { if (it != null && it.open && it.last?.side == Side.SHOP) 1 else 0 } }.collectAsStateWithLifecycle(0).value

    SeasonalOverlay {
    Scaffold(
        containerColor = Bakery.colors.background,
        snackbarHost = {
            // Ở màn Chi tiết, đẩy thông báo lên trên thanh nút "Thêm giỏ / Đặt ngay"
            SnackbarHost(snack, Modifier.padding(bottom = if (route == Routes.DETAIL) 76.dp else 0.dp)) {
                Snackbar(it, containerColor = Bakery.colors.primary, contentColor = Bakery.colors.onPrimary, actionColor = Bakery.colors.heroGold)
            }
        },
        bottomBar = { if (route in customerTabRoutes) BottomBar(customerTabs, route, nav, badge = mapOf(Routes.NOTIFICATIONS to pendingQuotes, Routes.CHAT to answered)) },
    ) { padding ->
        NavHost(nav, startDestination = Routes.HOME, enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 8 } },
            exitTransition = { fadeOut(tween(160)) }, popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 8 } }) {
            composable(Routes.HOME) {
                HomeScreen(onOpenProduct = { nav.navigate(Routes.detail(it)) }, onCustomOrder = { nav.navigate(Routes.CUSTOM) },
                    onAdvisor = { nav.navigate(Routes.CHAT) }, onOpenCart = { nav.navigate(Routes.CART) { launchSingleTop = true } },
                    onOpenOrders = { nav.navigate(Routes.ORDERS) { launchSingleTop = true } },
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
                    onOpenProduct = { id -> nav.navigate(Routes.detail(id)) }, onAsk = { id -> nav.navigate(Routes.askAbout(id)) })
            }
            // Đặt bánh riêng, hỏi trợ lý và gặp người của tiệm cùng một khung chat
            val browse = { nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } } }
            val sent = { id: String -> nav.navigate(Routes.order(id)) { popUpTo(Routes.HOME) }; show("Đã gửi yêu cầu $id, tiệm sẽ trao đổi với bạn") }
            val open = { id: String, size: Int -> nav.navigate(Routes.detail(id, size)) }
            composable(Routes.CUSTOM) { ChatScreen(order = true, onBack = { nav.popBackStack() }, onOpenProduct = open, onSubmitted = sent, onOpenOrder = { nav.navigate(Routes.order(it)) }) }
            composable(Routes.STUDIO) {
                Studio3DScreen(padding) { slip, back -> ChatScreen(order = true, onBack = back, onOpenProduct = open, onSubmitted = sent, onOpenOrder = { nav.navigate(Routes.order(it)) }, slip = slip) }
            }
            composable(Routes.CHAT) { ChatScreen(onBack = { nav.popBackStack() }, onOpenProduct = open, onSubmitted = sent, onOpenOrder = { nav.navigate(Routes.order(it)) }) }
            composable(Routes.CHAT_CAKE, listOf(navArgument("cake") { type = NavType.StringType })) { e ->
                ChatScreen(e.arguments?.getString("cake").orEmpty(), onBack = { nav.popBackStack() }, onOpenProduct = open, onSubmitted = sent, onOpenOrder = { nav.navigate(Routes.order(it)) })
            }
            composable(Routes.CART) {
                CartScreen(onBrowse = { nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } } }, contentPadding = padding,
                    onPolicy = { nav.navigate(Routes.policy(it)) },
                    onPlaced = { id -> nav.navigate(Routes.order(id)) { popUpTo(Routes.HOME) }; show("Đã gửi $id cho tiệm") })
            }
            composable(Routes.ORDERS) {
                OrdersScreen(padding, show, onOpen = { id, go -> nav.navigate(Routes.order(id, go)) },
                    onReordered = { nav.navigate(Routes.CART) { launchSingleTop = true } }, onBrowse = browse, onContact = { nav.navigate(Routes.CHAT) })
            }
            sharedScreens(nav, show) { nav.navigate(Routes.CART) { launchSingleTop = true } }
            composable(Routes.ACCOUNT) { AccountScreen(onBack = null, onMessage = show, onPromos = { nav.navigate(Routes.PROMOS) }, onPolicy = { nav.navigate(Routes.policy(it)) }, contentPadding = padding,
                onOrders = { nav.navigate(Routes.ORDERS) { launchSingleTop = true } }, onPolicies = { nav.navigate(Routes.POLICIES) }) }
            composable(Routes.NOTIFICATIONS) {
                NotificationsScreen(contentPadding = padding, onOpenOrder = { id -> nav.navigate(Routes.order(id)) { launchSingleTop = true } }, onBrowse = browse)
            }
            composable(Routes.PROMOS) { PromoScreen(onBack = { nav.popBackStack() }, onAdvent = { nav.navigate(Routes.ADVENT) }) }
            composable(Routes.ADVENT) {
                AdventScreen(onBack = { nav.popBackStack() },
                    onWallet = { nav.navigate(Routes.PROMOS) { popUpTo(Routes.PROMOS) { inclusive = true } } })
            }
        }
        OpenFromNotice(nav, staff = false)
    }
    }
}

@Composable
private fun AdminApp(fullAccess: Boolean) {
    val nav = rememberNavController()
    val (snack, show) = rememberSnackbar()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val container = appContainer()
    // Tiền về mà chưa rõ của đơn nào: chỉ chủ tiệm thấy
    val lost = remember(container) { if (fullAccess) container.bank.recent().map { l -> l.count { it.state == BankState.UNMATCHED } } else flowOf(0) }.collectAsStateWithLifecycle(0).value
    val asking = remember(container) { combine(container.contacts.all(), container.orders.allOrders()) { k, o -> inbox(k, o).size } }.collectAsStateWithLifecycle(0).value
    // Số đơn đang chờ tiệm: hiện trên tab Đơn hàng
    val todo = remember(container) { container.orders.allOrders().map { l -> val now = TimeUtil.now(); l.count { OrderFilter.TODO.match(it, now) } } }
        .collectAsStateWithLifecycle(0).value
    Scaffold(
        containerColor = Bakery.colors.background,
        snackbarHost = { SnackbarHost(snack) { Snackbar(it, containerColor = Bakery.colors.primary, contentColor = Bakery.colors.onPrimary) } },
        bottomBar = { if (route in adminTabRoutes) BottomBar(if (fullAccess) adminTabs else staffTabs, route, nav, badge = mapOf(Routes.ADMIN_ORDERS to todo, Routes.ADMIN_CONTACTS to asking, Routes.ADMIN_SHOP to lost)) },
    ) { padding ->
        NavHost(nav, startDestination = if (fullAccess) Routes.ADMIN_HOME else Routes.ADMIN_ORDERS, enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 8 } },
            exitTransition = { fadeOut(tween(160)) }, popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 8 } }) {
            composable(Routes.ADMIN_HOME) {
                AdminHomeScreen(onOpenOrders = { f -> nav.navigate(Routes.adminOrders(f.name)) { launchSingleTop = true } },
                    onOpenOrder = { nav.navigate(Routes.order(it)) }, onLedger = { nav.navigate(Routes.ledger(it)) },
                    onProduct = { nav.navigate(Routes.editProduct(it)) }, onContact = { nav.navigate("admin/contact/$it") }, onSettings = { nav.navigate(Routes.ADMIN_SETTINGS) },
                    onMessage = show, contentPadding = padding)
            }
            composable(Routes.ADMIN_ORDERS, listOf(navArgument("filter") { type = NavType.StringType; defaultValue = "" })) { e ->
                AdminOrdersScreen(e.arguments?.getString("filter").orEmpty(), padding, show, onOpen = { id, go -> nav.navigate(Routes.order(id, go)) })
            }
            composable(Routes.ADMIN_LEDGER, listOf(navArgument("range") { type = NavType.IntType; defaultValue = 1 })) { e ->
                LedgerScreen(e.arguments?.getInt("range") ?: 1, onBack = { nav.popBackStack() }, onOpenOrder = { nav.navigate(Routes.order(it)) })
            }
            composable(Routes.ADMIN_CONTACTS) { ContactsScreen(padding, onContact = { nav.navigate("admin/contact/$it") }, onOrder = { nav.navigate(Routes.order(it)) }) }
            composable(Routes.ADMIN_CONTACT, listOf(navArgument("uid") { type = NavType.StringType })) { e ->
                ContactScreen(e.arguments?.getString("uid").orEmpty(), onBack = { nav.popBackStack() }, onMessage = show, onOrder = { nav.navigate(Routes.order(it)) })
            }
            sharedScreens(nav, show) {}
            composable(Routes.ADMIN_PRODUCTS) { AdminProductsScreen(padding, show, onEdit = { nav.navigate(Routes.editProduct(it)) },
                onCategories = { nav.navigate(Routes.ADMIN_CATEGORIES) }) }
            composable(Routes.ADMIN_PRODUCT_EDIT, listOf(navArgument("id") { type = NavType.StringType; defaultValue = "" })) { e ->
                ProductEditScreen(e.arguments?.getString("id").orEmpty(), onClose = { nav.popBackStack() }, onMessage = show)
            }
            composable(Routes.ACCOUNT) { Boxed { AccountScreen(onBack = null, onMessage = show, onPolicy = { nav.navigate(Routes.policy(it)) }, contentPadding = padding) } }
            composable(Routes.ADMIN_SHOP) { ShopHubScreen(padding) { nav.navigate("admin/shop/$it") } }
            composable(Routes.ADMIN_SETTINGS) { ShopSettingsScreen(onBack = { nav.popBackStack() }, onMessage = show) }
            composable(Routes.ADMIN_CUSTOMERS) { CustomersScreen(onBack = { nav.popBackStack() }, onMessage = show) }
            composable(Routes.ADMIN_CAMPAIGNS) { CampaignsScreen(onBack = { nav.popBackStack() }, onMessage = show) }
            composable(Routes.ADMIN_BANK) { BankScreen(onBack = { nav.popBackStack() }, onMessage = show, onOrder = { nav.navigate(Routes.order(it)) }) }
            composable(Routes.ADMIN_CATEGORIES) { CategoriesScreen(onBack = { nav.popBackStack() }, onMessage = show) }
            composable(Routes.ADMIN_TEST_DATA) { TestDataScreen(onBack = { nav.popBackStack() }, onMessage = show) }
            composable(Routes.ADMIN_REVIEWS) { ReviewsAdminScreen(onBack = { nav.popBackStack() }) }
        }
        OpenFromNotice(nav, staff = true)
    }
}

/** Các màn hai phía dùng chung: trang đơn và chính sách. */
private fun NavGraphBuilder.sharedScreens(nav: NavHostController, show: (String) -> Unit, onReordered: () -> Unit) {
    composable(Routes.ORDER, listOf(navArgument("id") { type = NavType.StringType }, navArgument("go") { type = NavType.BoolType; defaultValue = false })) { e ->
        OrderDetailScreen(e.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() }, onMessage = show,
            onPolicy = { nav.navigate(Routes.policy(it)) }, openMain = e.arguments?.getBoolean("go") == true, onReordered = onReordered)
    }
    composable(Routes.POLICIES) { Boxed { PolicyListScreen({ nav.popBackStack() }) { nav.navigate(Routes.policy(it)) } } }
    composable(Routes.POLICY, listOf(navArgument("key") { type = NavType.StringType })) { e ->
        Boxed { PolicyScreen(e.arguments?.getString("key").orEmpty()) { nav.popBackStack() } }
    }
}

/**
 * Bọc phía khách bằng lớp hạt rơi theo mùa (tuyết Noel, mai Tết...).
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
    val plain = LocalPlain.current
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        Divider()
        if (!plain) SeasonEdge(season, Modifier.fillMaxWidth().height(12.dp))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(top = if (plain) 6.dp else 2.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceAround) {
            tabs.forEach { t ->
                val on = current == t.route
                val n = badge[t.route] ?: 0
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .selectable(on, role = Role.Tab) {
                            // Về tab đầu thì chỉ gỡ các màn đang mở bên trên: navigate + restoreState sẽ mở lại đúng màn vừa rời
                            val start = nav.graph.findStartDestination()
                            if (!on && start.route == t.route) nav.popBackStack(start.id, inclusive = false, saveState = true)
                            else if (!on) nav.navigate(t.nav) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true; restoreState = true
                            }
                        }
                        .semantics { selected = on; contentDescription = t.label + if (n > 0) ", $n mục đang chờ" else "" }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        BIcon(t.icon, size = 22.dp, tint = if (on) c.primary else c.muted)
                        // Số trên giỏ nhún nhẹ mỗi khi thêm/bớt món
                        if (n > 0) Text(n.toString(), style = Bakery.type.muted.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = c.text,
                            modifier = Modifier.align(Alignment.TopEnd).offset(x = 9.dp, y = (-4).dp).popOnChange(n).clip(CircleShape).background(c.accent)
                                .padding(horizontal = 5.dp))
                    }
                    Text(t.label, style = Bakery.type.muted.copy(fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (on) c.primary else c.muted, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                    Box(Modifier.padding(top = 3.dp).size(width = 18.dp, height = 2.dp).background(if (!on) c.surface else if (plain) c.primary else c.accent))
                }
            }
        }
    }
}
