package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.AppLanguage
import com.example.data.model.NotificationLog
import com.example.data.prefs.AppPreferences
import com.example.notifications.NotificationHelper
import com.example.ui.auth.AuthManager
import com.example.ui.auth.AuthScreen
import com.example.ui.localization.SkStrings
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.CartAndWishlistScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationSettingsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrderSuccessScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.PolicyScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProfileEditScreen
import com.example.ui.theme.SkOrangeContainer
import com.example.ui.theme.SkShopTheme
import com.example.ui.viewmodel.ShopMessageEvent
import com.example.ui.viewmodel.ShopViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val CATALOG = "catalog"
    const val CART = "cart"
    const val ORDERS = "orders"
    const val ACCOUNT = "account"
    const val PRODUCT_DETAIL = "product/{productId}"
    const val CHECKOUT = "checkout"
    const val ORDER_SUCCESS = "order_success"
    const val PROFILE_EDIT = "profile_edit"
    const val NOTIFICATIONS = "notifications"
    const val NOTIF_SETTINGS = "notif_settings"
    const val PRIVACY = "privacy"
    const val RETURN_POLICY = "return_policy"
    const val ADMIN = "admin?tab={tab}"

    fun productDetail(productId: String) = "product/$productId"
    fun admin(tab: Int = 0) = "admin?tab=$tab"
}

class MainActivity : ComponentActivity() {
    private var openRouteState by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannels(this)
        openRouteState = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_ROUTE)
        setContent {
            SkShopRootApp(
                pendingDeepLink = openRouteState,
                onDeepLinkConsumed = { openRouteState = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openRouteState = intent.getStringExtra(NotificationHelper.EXTRA_OPEN_ROUTE)
    }
}

@Composable
fun SkShopRootApp(
    pendingDeepLink: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { AppPreferences(context.applicationContext) }

    val language by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)
    val darkModeOverride by prefs.darkModeFlow.collectAsStateWithLifecycle(initialValue = null)
    val isDarkMode = darkModeOverride ?: isSystemInDarkTheme()
    val strings = remember(language) { SkStrings(language) }

    var currentUser by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser) }
    var isFallbackAdminSession by remember { mutableStateOf(false) }
    var isCheckingAuth by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isFallbackAdminSession = false
            }
        }
        FirebaseAuth.getInstance().addAuthStateListener(listener)
        onDispose { FirebaseAuth.getInstance().removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            currentUser = AuthManager.attemptAutoSignIn(context)
        }
        isCheckingAuth = false
    }

    SkShopTheme(darkTheme = isDarkMode) {
        if (isCheckingAuth) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val activeUser = currentUser
            if (activeUser == null && !isFallbackAdminSession) {
                AuthScreen(
                    strings = strings,
                    onToggleLanguage = {
                        scope.launch {
                            prefs.setLanguage(if (language == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN)
                        }
                    },
                    onAuthenticated = {
                        isFallbackAdminSession = false
                        currentUser = FirebaseAuth.getInstance().currentUser
                    },
                    onFallbackAdminAccess = {
                        isFallbackAdminSession = true
                    }
                )
            } else {
                val sessionKey = activeUser?.uid ?: "fallback_admin"
                key(sessionKey) {
                    AuthenticatedSkShopShell(
                        user = activeUser,
                        isFallbackAdmin = (activeUser == null && isFallbackAdminSession),
                        strings = strings,
                        isDarkMode = isDarkMode,
                        pendingDeepLink = pendingDeepLink,
                        onDeepLinkConsumed = onDeepLinkConsumed,
                        onSignOut = {
                            scope.launch {
                                isFallbackAdminSession = false
                                if (activeUser != null) {
                                    AuthManager.signOut(context)
                                }
                                currentUser = null
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedSkShopShell(
    user: FirebaseUser?,
    isFallbackAdmin: Boolean,
    strings: SkStrings,
    isDarkMode: Boolean,
    pendingDeepLink: String?,
    onDeepLinkConsumed: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val vm: ShopViewModel = viewModel(
        key = user?.uid ?: "fallback_admin",
        factory = ShopViewModel.Factory(user, isFallbackAdmin, context)
    )
    val state by vm.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()

    fun openWhatsAppSupport(message: String) {
        val intent = Intent(Intent.ACTION_VIEW, vm.buildWhatsAppSupportUri(message))
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (!launched) {
            uiScope.launch {
                snackbarHostState.showSnackbar("WhatsApp Support: 01931806697")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Granted or denied handled gracefully by system notification settings */ }

    LaunchedEffect(Unit) {
        NotificationHelper.ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(pendingDeepLink, state.isLoading, state.isAdmin) {
        if (pendingDeepLink != null && !state.isLoading) {
            when (pendingDeepLink) {
                "admin_notifications" -> {
                    if (state.isAdmin) {
                        navController.navigate(Routes.admin(1))
                    } else {
                        navController.navigate(Routes.NOTIFICATIONS)
                    }
                }
                "orders" -> navController.navigate(Routes.ORDERS)
            }
            onDeepLinkConsumed()
        }
    }

    LaunchedEffect(Unit) {
        vm.events.collect { ev ->
            when (ev) {
                is ShopMessageEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(ev.message)
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val topLevelRoutes = setOf(
        Routes.HOME,
        Routes.CATALOG,
        Routes.CART,
        Routes.ORDERS,
        Routes.ACCOUNT
    )
    val showTopLevelChrome = currentRoute in topLevelRoutes
    val useNavigationRail = LocalConfiguration.current.screenWidthDp >= 600

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showTopLevelChrome && !useNavigationRail) {
                NavigationBar {
                    NavBarItems(
                        currentRoute = currentRoute,
                        strings = strings,
                        cartCount = state.cartItemCount,
                        onSelect = ::navigateTopLevel
                    ).forEach { item ->
                        NavigationBarItem(
                            selected = item.selected,
                            onClick = item.onClick,
                            icon = {
                                if (item.badgeCount > 0) {
                                    BadgedBox(badge = { Badge { Text(item.badgeCount.toString()) } }) {
                                        Icon(item.icon, contentDescription = item.label)
                                    }
                                } else {
                                    Icon(item.icon, contentDescription = item.label)
                                }
                            },
                            label = { Text(item.label, maxLines = 1) },
                            modifier = Modifier.testTag(item.tag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showTopLevelChrome && useNavigationRail) {
                NavigationRail {
                    NavBarItems(
                        currentRoute = currentRoute,
                        strings = strings,
                        cartCount = state.cartItemCount,
                        onSelect = ::navigateTopLevel
                    ).forEach { item ->
                        NavigationRailItem(
                            selected = item.selected,
                            onClick = item.onClick,
                            icon = {
                                if (item.badgeCount > 0) {
                                    BadgedBox(badge = { Badge { Text(item.badgeCount.toString()) } }) {
                                        Icon(item.icon, contentDescription = item.label)
                                    }
                                } else {
                                    Icon(item.icon, contentDescription = item.label)
                                }
                            },
                            label = { Text(item.label, maxLines = 1) },
                            modifier = Modifier.testTag(item.tag)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                if (state.isFallbackAdminMode) {
                    Surface(
                        color = SkOrangeContainer.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fallback_admin_mode_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.t(
                                    "Fallback Admin (${com.example.data.model.StarterCatalog.ADMIN_EMAIL}) • Local Preview",
                                    "ফলব্যাক অ্যাডমিন (${com.example.data.model.StarterCatalog.ADMIN_EMAIL}) • লোকাল প্রিভিউ"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            androidx.compose.material3.TextButton(
                                onClick = onSignOut,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    strings.t("Google Sign-In", "গুগল লগইন"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        state = state,
                        strings = strings,
                        isDarkMode = isDarkMode,
                        onToggleTheme = { vm.setDarkMode(!isDarkMode) },
                        onToggleLanguage = {
                            vm.setLanguage(if (strings.language == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN)
                        },
                        onOpenSearch = { navigateTopLevel(Routes.CATALOG) },
                        onSelectCategory = { cat ->
                            vm.setSelectedCategory(cat)
                            navigateTopLevel(Routes.CATALOG)
                        },
                        onOpenProduct = { p -> navController.navigate(Routes.productDetail(p.id)) },
                        onToggleWishlist = vm::toggleWishlist,
                        onQuickAdd = { p ->
                            vm.addToCart(
                                p,
                                p.sizes.firstOrNull() ?: "L",
                                1,
                                strings.t("Added to bag", "ব্যাগে যোগ করা হয়েছে")
                            )
                        },
                        onOpenNotifications = {
                            if (state.isAdmin) navController.navigate(Routes.admin(1))
                            else navController.navigate(Routes.NOTIFICATIONS)
                        }
                    )
                }

                composable(Routes.CATALOG) {
                    CatalogScreen(
                        state = state,
                        strings = strings,
                        onSearchChange = vm::setSearchQuery,
                        onCategorySelect = vm::setSelectedCategory,
                        onApplyFilters = vm::applyFilters,
                        onResetFilters = vm::resetFilters,
                        onOpenProduct = { p -> navController.navigate(Routes.productDetail(p.id)) },
                        onToggleWishlist = vm::toggleWishlist,
                        onQuickAdd = { p ->
                            vm.addToCart(
                                p,
                                p.sizes.firstOrNull() ?: "L",
                                1,
                                strings.t("Added to bag", "ব্যাগে যোগ করা হয়েছে")
                            )
                        }
                    )
                }

                composable(Routes.CART) {
                    CartAndWishlistScreen(
                        state = state,
                        strings = strings,
                        onUpdateCartQty = vm::updateCartQuantity,
                        onRemoveCartItem = vm::removeCartItem,
                        onMoveWishlistToCart = { w ->
                            vm.moveWishlistItemToCart(
                                w,
                                strings.t("Moved to bag", "ব্যাগে নেওয়া হয়েছে")
                            )
                        },
                        onRemoveWishlist = vm::toggleWishlist,
                        onProceedCheckout = {
                            vm.clearBuyNow()
                            navController.navigate(Routes.CHECKOUT)
                        },
                        onExploreCatalog = { navigateTopLevel(Routes.CATALOG) }
                    )
                }

                composable(Routes.ORDERS) {
                    OrdersScreen(
                        orders = state.customerOrders,
                        strings = strings,
                        onWhatsAppSupport = { order ->
                            openWhatsAppSupport(vm.buildWhatsAppOrderMessage(order))
                        },
                        onCancelOrder = { orderId ->
                            vm.cancelOrder(orderId, strings.t("Order cancelled", "অর্ডার বাতিল হয়েছে"))
                        },
                        onExploreShop = { navigateTopLevel(Routes.CATALOG) }
                    )
                }

                composable(Routes.ACCOUNT) {
                    AccountScreen(
                        state = state,
                        strings = strings,
                        isDarkMode = isDarkMode,
                        onToggleTheme = vm::setDarkMode,
                        onToggleLanguage = {
                            vm.setLanguage(if (strings.language == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN)
                        },
                        onOpenAdmin = { navController.navigate(Routes.admin(0)) },
                        onOpenProfileEdit = { navController.navigate(Routes.PROFILE_EDIT) },
                        onOpenNotifications = {
                            if (state.isAdmin) navController.navigate(Routes.admin(1))
                            else navController.navigate(Routes.NOTIFICATIONS)
                        },
                        onOpenNotifSettings = { navController.navigate(Routes.NOTIF_SETTINGS) },
                        onOpenWhatsAppSupport = {
                            openWhatsAppSupport("Assalamu Alaikum SK Shop! I need customer support.")
                        },
                        onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                        onOpenReturnPolicy = { navController.navigate(Routes.RETURN_POLICY) },
                        onSignOut = onSignOut
                    )
                }

                composable(
                    route = Routes.PRODUCT_DETAIL,
                    arguments = listOf(navArgument("productId") { type = NavType.StringType })
                ) { backStack ->
                    val pid = backStack.arguments?.getString("productId") ?: ""
                    val product = state.products.firstOrNull { it.id == pid } ?: state.products.first()
                    ProductDetailScreen(
                        product = product,
                        isWishlisted = state.wishlistProductIds.contains(product.id),
                        strings = strings,
                        onBack = { navController.popBackStack() },
                        onToggleWishlist = { vm.toggleWishlist(product) },
                        onAddToCart = { size ->
                            vm.addToCart(
                                product,
                                size,
                                1,
                                strings.t("Added to bag", "ব্যাগে যোগ করা হয়েছে")
                            )
                        },
                        onBuyNow = { size ->
                            vm.prepareBuyNow(product, size)
                            navController.navigate(Routes.CHECKOUT)
                        }
                    )
                }

                composable(Routes.CHECKOUT) {
                    CheckoutScreen(
                        state = state,
                        strings = strings,
                        onBack = {
                            vm.clearBuyNow()
                            navController.popBackStack()
                        },
                        onPlaceOrder = vm::placeOrder,
                        onOrderCreated = {
                            navController.navigate(Routes.ORDER_SUCCESS) {
                                popUpTo(Routes.CHECKOUT) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.ORDER_SUCCESS) {
                    val order = state.lastPlacedOrder ?: state.customerOrders.firstOrNull()
                    if (order != null) {
                        OrderSuccessScreen(
                            order = order,
                            strings = strings,
                            onConfirmViaWhatsApp = { confirmedOrder ->
                                openWhatsAppSupport(vm.buildWhatsAppOrderMessage(confirmedOrder))
                            },
                            onTrackOrders = {
                                navController.popBackStack(Routes.HOME, inclusive = false)
                                navigateTopLevel(Routes.ORDERS)
                            },
                            onContinueShopping = {
                                navController.popBackStack(Routes.HOME, inclusive = false)
                                navigateTopLevel(Routes.HOME)
                            }
                        )
                    } else {
                        LaunchedEffect(Unit) { navController.popBackStack() }
                    }
                }

                composable(Routes.PROFILE_EDIT) {
                    ProfileEditScreen(
                        state = state,
                        strings = strings,
                        onBack = { navController.popBackStack() },
                        onSave = { name, phone, district, thana, address ->
                            vm.updateProfile(
                                name, phone, district, thana, address,
                                strings.t("Profile saved", "প্রোফাইল সংরক্ষিত হয়েছে")
                            )
                        }
                    )
                }

                composable(Routes.NOTIFICATIONS) {
                    NotificationsScreen(
                        notifications = state.notifications,
                        strings = strings,
                        onMarkRead = vm::markNotificationRead,
                        onMarkAllRead = vm::markAllNotificationsRead,
                        onDelete = vm::deleteNotification,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.NOTIF_SETTINGS) {
                    NotificationSettingsScreen(
                        state = state,
                        strings = strings,
                        onSave = { o, p ->
                            vm.updateNotificationPrefs(
                                o, p,
                                strings.t("Preferences updated", "সেটিংস সংরক্ষিত হয়েছে")
                            )
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PRIVACY) {
                    PolicyScreen(
                        title = strings.privacyPolicy,
                        sections = listOf(
                            strings.t("Google Sign-In & Zero-Trust RBAC", "গুগল সাইন-ইন ও নিরাপত্তা") to strings.t(
                                "SK Shop authenticates accounts exclusively using Google Identity & Firebase Authentication. Role-based access rules enforce that only verified admins can manage inventory or view storewide orders.",
                                "এসকে শপ শুধুমাত্র গুগল ও ফায়ারবেস অথেনটিকেশন ব্যবহার করে এবং রোল-বেজড নিরাপত্তা নীতি মেনে চলে।"
                            ),
                            strings.t("Order & Price Integrity", "অর্ডার ও মূল্য সুরক্ষা") to strings.t(
                                "Order totals, product stock decrements, and payment status separation are protected by Firebase Firestore atomic transactions and security rules.",
                                "অর্ডারের মোট মূল্য, স্টক সমন্বয় এবং পেমেন্ট স্ট্যাটাস ফায়ারবেস ট্রানজেকশনের মাধ্যমে সুরক্ষিত।"
                            ),
                            strings.t("Data Control", "তথ্য সুরক্ষা") to strings.t(
                                "Your delivery address and phone number are stored exclusively in your private user profile and order records for courier dispatch.",
                                "আপনার ঠিকানা ও ফোন নম্বর শুধুমাত্র ডেলিভারির কাজে ব্যবহৃত হয়।"
                            )
                        ),
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.RETURN_POLICY) {
                    PolicyScreen(
                        title = strings.returnPolicy,
                        sections = listOf(
                            strings.t("7-Day Easy Return & Exchange", "৭ দিনের সহজ রিটার্ন ও এক্সচেঞ্জ") to strings.t(
                                "Unused items with original tags may be exchanged or returned within 7 days of delivery anywhere in Bangladesh.",
                                "ডেলিভারির ৭ দিনের মধ্যে অব্যবহৃত ও ট্যাগসহ পণ্য সহজেই পরিবর্তন বা রিটার্ন করা যাবে।"
                            ),
                            strings.t("Order Cancellation", "অর্ডার বাতিল") to strings.t(
                                "Customers may cancel orders directly from Order History while status is Pending or Confirmed prior to shipment.",
                                "অর্ডার শিপমেন্টের আগে পেন্ডিং বা কনফার্মড অবস্থায় সরাসরি বাতিল করা যাবে।"
                            ),
                            strings.t("WhatsApp & Email Support", "হোয়াটসঅ্যাপ ও ইমেইল সহায়তা") to strings.t(
                                "Reach our Dhaka support desk on WhatsApp at 01931806697 or email jobayedshikder2@gmail.com between 10 AM and 10 PM daily.",
                                "যেকোনো সহায়তার জন্য প্রতিদিন সকাল ১০টা থেকে রাত ১০টা পর্যন্ত 01931806697 নম্বরে হোয়াটসঅ্যাপ অথবা jobayedshikder2@gmail.com ঠিকানায় ইমেইল করুন।"
                            )
                        ),
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.ADMIN,
                    arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
                ) { backStack ->
                    val initialTab = backStack.arguments?.getInt("tab") ?: 0
                    AdminDashboardScreen(
                        state = state,
                        strings = strings,
                        initialTab = initialTab,
                        onBack = { navController.popBackStack() },
                        onSeedCatalog = {
                            vm.syncStarterCatalog("Catalog published to Firestore")
                        },
                        onSaveProduct = { prod ->
                            vm.saveProductAdmin(prod, "Product saved")
                        },
                        onDeleteProduct = { pid ->
                            vm.deleteProductAdmin(pid, "Product deleted")
                        },
                        onUpdateOrderStatus = { order, status, payStatus, note ->
                            vm.updateOrderStatusAdmin(order, status, payStatus, note, "Order updated")
                        },
                        onMarkNotifRead = vm::markNotificationRead,
                        onMarkAllNotifRead = vm::markAllNotificationsRead,
                        onDeleteNotif = vm::deleteNotification,
                        onTestAlertSound = vm::testSellerAlertSound,
                        onSaveSettings = { cfg ->
                            vm.saveStoreSettingsAdmin(cfg, "Store settings updated")
                        },
                        buildExportReport = vm::buildAdminOrderReport
                    )
                }
            }
            }
        }

        // Daraz-style Floating Live Order Alert Banner
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = state.activeOrderAlertBanner != null,
                enter = slideInVertically { -it },
                exit = slideOutVertically { -it },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                state.activeOrderAlertBanner?.let { bannerNotif ->
                    LiveOrderAlertBanner(
                        notif = bannerNotif,
                        isAdmin = state.isAdmin,
                        strings = strings,
                        onView = {
                            vm.markNotificationRead(bannerNotif.id)
                            vm.dismissOrderAlertBanner()
                            if (state.isAdmin) {
                                navController.navigate(Routes.admin(1))
                            } else {
                                navController.navigate(Routes.ORDERS)
                            }
                        },
                        onDismiss = vm::dismissOrderAlertBanner
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveOrderAlertBanner(
    notif: NotificationLog,
    isAdmin: Boolean,
    strings: SkStrings,
    onView: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        color = SkOrangeContainer,
        contentColor = Color.White,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_order_alert_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = "New Order Alert",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isAdmin) {
                        val amt = notif.totalAmount?.let { " • ৳$it" } ?: ""
                        "New Order ${notif.orderNumber}$amt"
                    } else {
                        notif.title
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = if (isAdmin && !notif.customerName.isNullOrBlank()) {
                        "${notif.customerName} • Tap View for Seller Center"
                    } else {
                        notif.message
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 2
                )
            }
            Button(
                onClick = onView,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = SkOrangeContainer
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.testTag("alert_banner_view")
            ) {
                Text(strings.t("View", "দেখুন"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(2.dp))
            androidx.compose.material3.IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp).testTag("alert_banner_dismiss")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss alert",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private data class NavItemSpec(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val selected: Boolean,
    val badgeCount: Int = 0,
    val tag: String,
    val onClick: () -> Unit
)

private fun NavBarItems(
    currentRoute: String?,
    strings: SkStrings,
    cartCount: Int,
    onSelect: (String) -> Unit
): List<NavItemSpec> = listOf(
    NavItemSpec(
        label = strings.navHome,
        icon = Icons.Rounded.Home,
        selected = currentRoute == Routes.HOME,
        tag = "nav_home",
        onClick = { onSelect(Routes.HOME) }
    ),
    NavItemSpec(
        label = strings.navShop,
        icon = Icons.Rounded.Storefront,
        selected = currentRoute == Routes.CATALOG,
        tag = "nav_catalog",
        onClick = { onSelect(Routes.CATALOG) }
    ),
    NavItemSpec(
        label = strings.navCart,
        icon = Icons.Rounded.ShoppingBag,
        selected = currentRoute == Routes.CART,
        badgeCount = cartCount,
        tag = "nav_cart",
        onClick = { onSelect(Routes.CART) }
    ),
    NavItemSpec(
        label = strings.navOrders,
        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
        selected = currentRoute == Routes.ORDERS,
        tag = "nav_orders",
        onClick = { onSelect(Routes.ORDERS) }
    ),
    NavItemSpec(
        label = strings.navAccount,
        icon = Icons.Rounded.Person,
        selected = currentRoute == Routes.ACCOUNT,
        tag = "nav_account",
        onClick = { onSelect(Routes.ACCOUNT) }
    )
)
