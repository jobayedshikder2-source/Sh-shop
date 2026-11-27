package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppLanguage
import com.example.data.model.CartItem
import com.example.data.model.CategoryItem
import com.example.data.model.NotificationLog
import com.example.data.model.Order
import com.example.data.model.OrderItem
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.StarterCatalog
import com.example.data.model.StoreSettings
import com.example.data.model.UserProfile
import com.example.data.model.WishlistItem
import com.example.data.prefs.AppPreferences
import com.example.data.repository.ShopRepository
import com.example.notifications.NotificationHelper
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

enum class SortOption {
    FEATURED,
    PRICE_LOW,
    PRICE_HIGH,
    TOP_RATED
}

data class ShopUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val isAdmin: Boolean = false,
    val isFallbackAdminMode: Boolean = false,
    val isCloudCatalogSeeded: Boolean = false,
    val userProfile: UserProfile? = null,
    val products: List<Product> = StarterCatalog.starterProducts,
    val categories: List<CategoryItem> = StarterCatalog.defaultCategories,
    val cart: List<CartItem> = emptyList(),
    val wishlist: List<WishlistItem> = emptyList(),
    val customerOrders: List<Order> = emptyList(),
    val allOrders: List<Order> = emptyList(),
    val notifications: List<NotificationLog> = emptyList(),
    val storeSettings: StoreSettings = StoreSettings(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val selectedSizeFilter: String? = null,
    val maxPriceFilter: Long = 10000L,
    val minRatingFilter: Double = 0.0,
    val sortOption: SortOption = SortOption.FEATURED,
    val buyNowItems: List<CartItem>? = null,
    val lastPlacedOrder: Order? = null,
    val activeOrderAlertBanner: NotificationLog? = null,
    val errorBanner: String? = null
) {
    val wishlistProductIds: Set<String> get() = wishlist.map { it.productId }.toSet()
    val cartItemCount: Int get() = cart.sumOf { it.quantity }
    val cartSubtotal: Long get() = cart.sumOf { it.lineTotal }
    val unreadNotifCount: Int get() = notifications.count { !it.readFlag }
    val unreadAdminNotifCount: Int get() = notifications.count { !it.readFlag && it.type == "ADMIN_ORDER" }

    val filteredProducts: List<Product>
        get() {
            val q = searchQuery.trim().lowercase()
            val list = products.filter { p ->
                p.active &&
                    (selectedCategory.equals("All", ignoreCase = true) ||
                        p.category.equals(selectedCategory, ignoreCase = true)) &&
                    (q.isEmpty() ||
                        p.title.lowercase().contains(q) ||
                        p.nameBn.lowercase().contains(q) ||
                        p.brand.lowercase().contains(q) ||
                        p.category.lowercase().contains(q)) &&
                    (selectedSizeFilter == null || p.sizes.contains(selectedSizeFilter)) &&
                    p.price <= maxPriceFilter &&
                    p.rating >= minRatingFilter
            }
            return when (sortOption) {
                SortOption.FEATURED -> list.sortedByDescending { it.featured }
                SortOption.PRICE_LOW -> list.sortedBy { it.price }
                SortOption.PRICE_HIGH -> list.sortedByDescending { it.price }
                SortOption.TOP_RATED -> list.sortedByDescending { it.rating }
            }
        }
}

sealed interface ShopMessageEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : ShopMessageEvent
}

class ShopViewModel(
    private val appContext: Context,
    private val firebaseUser: FirebaseUser?,
    private val isFallbackAdmin: Boolean,
    private val repository: ShopRepository,
    private val prefs: AppPreferences
) : ViewModel() {

    private val uid: String = firebaseUser?.uid ?: if (isFallbackAdmin) "fallback-admin-local" else ""
    private val knownNotifIds = mutableSetOf<String>()
    private var initialNotifSnapshotHandled = false

    private val _uiState = MutableStateFlow(ShopUiState())
    val uiState: StateFlow<ShopUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ShopMessageEvent>()
    val events: SharedFlow<ShopMessageEvent> = _events.asSharedFlow()

    init {
        bootstrap()
    }

    private fun bootstrap() {
        if (firebaseUser == null) {
            if (isFallbackAdmin) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isAdmin = true,
                        isFallbackAdminMode = true,
                        isCloudCatalogSeeded = false,
                        userProfile = UserProfile(
                            id = uid,
                            uid = uid,
                            displayName = "SK Shop Admin",
                            email = StarterCatalog.ADMIN_EMAIL,
                            role = "admin",
                            district = "Dhaka"
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorBanner = "Sign in with Google to continue."
                    )
                }
            }
            return
        }

        val activeUser = firebaseUser
        if (uid.isBlank()) {
            _uiState.update { it.copy(isLoading = false, errorBanner = "Invalid user session.") }
            return
        }

        viewModelScope.launch {
            try {
                val isAdmin = repository.checkIsAdmin(activeUser)
                val profile = repository.ensureUserProfile(activeUser)
                _uiState.update {
                    it.copy(
                        isAdmin = isAdmin,
                        isFallbackAdminMode = false,
                        userProfile = profile,
                        isLoading = false
                    )
                }
                viewModelScope.launch {
                    repository.registerFcmToken(uid, isAdmin)
                }
                if (isAdmin) {
                    runCatching { repository.seedStarterCatalogIfEmpty() }
                }
                startRealtimeListeners(isAdmin)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorBanner = mapError(e)
                    )
                }
            }
        }
    }

    private fun startRealtimeListeners(isAdmin: Boolean) {
        if (firebaseUser == null || uid.isBlank()) return

        viewModelScope.launch {
            repository.observeUserProfile(uid)
                .catch { e -> handleFlowError(e) }
                .collect { profile ->
                    if (profile != null) {
                        _uiState.update { it.copy(userProfile = profile) }
                    }
                }
        }

        viewModelScope.launch {
            repository.observeProducts()
                .catch { e -> handleFlowError(e) }
                .collect { cloudProducts ->
                    _uiState.update {
                        it.copy(
                            isCloudCatalogSeeded = cloudProducts.isNotEmpty(),
                            products = if (cloudProducts.isNotEmpty()) cloudProducts else StarterCatalog.starterProducts
                        )
                    }
                }
        }

        viewModelScope.launch {
            repository.observeCategories()
                .catch { e -> handleFlowError(e) }
                .collect { cloudCats ->
                    _uiState.update {
                        it.copy(
                            categories = if (cloudCats.isNotEmpty()) cloudCats else StarterCatalog.defaultCategories
                        )
                    }
                }
        }

        viewModelScope.launch {
            repository.observeStoreSettings()
                .catch { e -> handleFlowError(e) }
                .collect { settings ->
                    _uiState.update { it.copy(storeSettings = settings) }
                }
        }

        viewModelScope.launch {
            repository.observeCart(uid)
                .catch { e -> handleFlowError(e) }
                .collect { cart ->
                    _uiState.update { it.copy(cart = cart) }
                }
        }

        viewModelScope.launch {
            repository.observeWishlist(uid)
                .catch { e -> handleFlowError(e) }
                .collect { wishlist ->
                    _uiState.update { it.copy(wishlist = wishlist) }
                }
        }

        viewModelScope.launch {
            repository.observeCustomerOrders(uid)
                .catch { e -> handleFlowError(e) }
                .collect { orders ->
                    _uiState.update { it.copy(customerOrders = orders) }
                }
        }

        viewModelScope.launch {
            repository.observeNotifications(uid, isAdmin)
                .catch { e -> handleFlowError(e) }
                .collect { notifs ->
                    if (!initialNotifSnapshotHandled) {
                        knownNotifIds.addAll(notifs.map { it.id })
                        initialNotifSnapshotHandled = true
                        _uiState.update { it.copy(notifications = notifs) }
                    } else {
                        val newUnread = notifs.filter { !it.readFlag && it.id !in knownNotifIds }
                        knownNotifIds.addAll(notifs.map { it.id })
                        val newest = newUnread.firstOrNull()
                        if (newest != null) {
                            NotificationHelper.playNotificationSound(appContext)
                            if (isAdmin && newest.type == "ADMIN_ORDER") {
                                NotificationHelper.showSellerOrderNotification(
                                    context = appContext,
                                    orderNumber = newest.orderNumber,
                                    customerName = newest.customerName ?: "Customer",
                                    totalAmount = newest.totalAmount ?: 0L,
                                    notificationKey = newest.id
                                )
                            } else if (newest.type == "ORDER_STATUS") {
                                NotificationHelper.showCustomerOrderNotification(
                                    context = appContext,
                                    title = newest.title,
                                    message = newest.message,
                                    notificationKey = newest.id
                                )
                            }
                            _uiState.update {
                                it.copy(
                                    notifications = notifs,
                                    activeOrderAlertBanner = newest
                                )
                            }
                        } else {
                            _uiState.update { it.copy(notifications = notifs) }
                        }
                    }
                }
        }

        if (isAdmin) {
            viewModelScope.launch {
                repository.observeAllOrders()
                    .catch { e -> handleFlowError(e) }
                    .collect { orders ->
                        _uiState.update { it.copy(allOrders = orders) }
                    }
            }
        }
    }

    private fun handleFlowError(e: Throwable) {
        if (e is CancellationException) throw e
        _uiState.update { it.copy(errorBanner = mapError(e)) }
    }

    private fun mapError(e: Throwable): String {
        return when (e) {
            is FirebaseFirestoreException -> when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Access denied by Firebase Security Rules."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Network unavailable. Changes will sync when back online."
                else -> e.localizedMessage ?: "Database error"
            }
            else -> e.localizedMessage ?: "Something went wrong"
        }
    }

    fun dismissErrorBanner() {
        _uiState.update { it.copy(errorBanner = null) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSelectedCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun applyFilters(
        sizeFilter: String?,
        maxPrice: Long,
        minRating: Double,
        sortOption: SortOption
    ) {
        _uiState.update {
            it.copy(
                selectedSizeFilter = sizeFilter,
                maxPriceFilter = maxPrice,
                minRatingFilter = minRating,
                sortOption = sortOption
            )
        }
    }

    fun resetFilters() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                selectedCategory = "All",
                selectedSizeFilter = null,
                maxPriceFilter = 10000L,
                minRatingFilter = 0.0,
                sortOption = SortOption.FEATURED
            )
        }
    }

    fun addToCart(product: Product, size: String, quantity: Int = 1, successMsg: String) {
        if (_uiState.value.isFallbackAdminMode) {
            val safeKey = "${product.id}_${size}".replace("/", "_")
            _uiState.update { st ->
                val existing = st.cart.firstOrNull { it.id == safeKey }
                val updatedCart = if (existing != null) {
                    st.cart.map {
                        if (it.id == safeKey) it.copy(quantity = (it.quantity + quantity).coerceIn(1, 50))
                        else it
                    }
                } else {
                    st.cart + CartItem(
                        id = safeKey,
                        productId = product.id,
                        productName = product.title,
                        productNameBn = product.nameBn,
                        unitPrice = product.price,
                        size = size,
                        quantity = quantity.coerceIn(1, 50),
                        imageKey = product.galleryImages.first()
                    )
                }
                st.copy(cart = updatedCart)
            }
            viewModelScope.launch { _events.emit(ShopMessageEvent.ShowMessage(successMsg)) }
            return
        }

        viewModelScope.launch {
            try {
                repository.addToCart(uid, product, size, quantity)
                _events.emit(ShopMessageEvent.ShowMessage(successMsg))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun prepareBuyNow(product: Product, size: String) {
        val singleItem = CartItem(
            id = "${product.id}_$size",
            productId = product.id,
            productName = product.title,
            productNameBn = product.nameBn,
            unitPrice = product.price,
            size = size,
            quantity = 1,
            imageKey = product.galleryImages.first()
        )
        _uiState.update { it.copy(buyNowItems = listOf(singleItem)) }
    }

    fun clearBuyNow() {
        _uiState.update { it.copy(buyNowItems = null) }
    }

    fun updateCartQuantity(cartItemId: String, newQty: Int) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st ->
                val next = if (newQty <= 0) {
                    st.cart.filterNot { it.id == cartItemId }
                } else {
                    st.cart.map { if (it.id == cartItemId) it.copy(quantity = newQty.coerceIn(1, 50)) else it }
                }
                st.copy(cart = next)
            }
            return
        }

        viewModelScope.launch {
            try {
                repository.updateCartQuantity(uid, cartItemId, newQty)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun removeCartItem(cartItemId: String) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st -> st.copy(cart = st.cart.filterNot { it.id == cartItemId }) }
            return
        }

        viewModelScope.launch {
            try {
                repository.removeCartItem(uid, cartItemId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun toggleWishlist(product: Product) {
        val currentlySaved = _uiState.value.wishlistProductIds.contains(product.id)
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st ->
                val next = if (currentlySaved) {
                    st.wishlist.filterNot { it.productId == product.id }
                } else {
                    st.wishlist + WishlistItem(
                        id = product.id,
                        productId = product.id,
                        productName = product.title,
                        productNameBn = product.nameBn,
                        price = product.price,
                        originalPrice = product.originalPrice,
                        imageKey = product.galleryImages.first(),
                        category = product.category
                    )
                }
                st.copy(wishlist = next)
            }
            return
        }

        viewModelScope.launch {
            try {
                repository.toggleWishlist(uid, product, currentlySaved)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun moveWishlistItemToCart(item: WishlistItem, addedMsg: String) {
        val product = _uiState.value.products.firstOrNull { it.id == item.productId }
            ?: Product(
                id = item.productId,
                title = item.productName,
                nameBn = item.productNameBn,
                price = item.price,
                originalPrice = item.originalPrice,
                category = item.category,
                image = item.imageKey,
                images = listOf(item.imageKey),
                sizes = listOf("M", "L", "XL"),
                stock = 10
            )
        addToCart(product, product.sizes.firstOrNull() ?: "L", 1, addedMsg)
    }

    fun placeOrder(
        customerName: String,
        customerPhone: String,
        district: String,
        thana: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        notes: String?,
        onSuccess: (Order) -> Unit
    ) {
        val currentState = _uiState.value
        val isBuyNow = currentState.buyNowItems != null
        val checkoutItems = currentState.buyNowItems ?: currentState.cart
        if (checkoutItems.isEmpty()) return

        if (currentState.isFallbackAdminMode) {
            val orderId = "ord_${UUID.randomUUID().toString().take(12)}"
            val orderNumber = "#SK${Random.nextInt(10000, 99999)}"
            val orderItems = checkoutItems.map {
                OrderItem(
                    productId = it.productId,
                    productName = it.productName,
                    size = it.size,
                    quantity = it.quantity,
                    unitPrice = it.unitPrice,
                    lineTotal = it.lineTotal
                )
            }
            val subtotal = orderItems.sumOf { it.lineTotal }
            val settings = currentState.storeSettings
            val baseFee = if (district.equals("Dhaka", ignoreCase = true)) settings.dhakaDeliveryFee else settings.outsideDhakaFee
            val deliveryFee = if (subtotal >= settings.freeDeliveryThreshold && settings.freeDeliveryThreshold > 0) 0L else baseFee
            val totalAmount = subtotal + deliveryFee
            val order = Order(
                id = orderId,
                orderNumber = orderNumber,
                userId = uid,
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                district = district.trim(),
                thana = thana.trim(),
                deliveryAddress = deliveryAddress.trim(),
                items = orderItems,
                subtotal = subtotal,
                deliveryFee = deliveryFee,
                discountAmount = 0L,
                totalAmount = totalAmount,
                paymentMethod = paymentMethod.wireValue,
                paymentStatus = if (paymentMethod == PaymentMethod.DEMO) PaymentStatus.DEMO_PAID.wireValue else PaymentStatus.UNPAID.wireValue,
                orderStatus = OrderStatus.PENDING.wireValue,
                notes = notes,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            val summary = orderItems.joinToString(", ") { "${it.productName} (${it.size}) x${it.quantity}" }
            val notif = NotificationLog(
                id = "notif_$orderId",
                recipientUserId = "admin",
                orderId = orderId,
                orderNumber = orderNumber,
                type = "ADMIN_ORDER",
                title = "New Order $orderNumber",
                message = "Customer: $customerName ($customerPhone) • Items: $summary • Total: ৳$totalAmount",
                deliveryStatus = "QUEUED",
                readFlag = false,
                customerName = customerName.trim(),
                totalAmount = totalAmount,
                orderStatus = OrderStatus.PENDING.wireValue,
                createdAt = Timestamp.now()
            )
            NotificationHelper.playNotificationSound(appContext)
            _uiState.update { st ->
                st.copy(
                    buyNowItems = null,
                    cart = if (isBuyNow) st.cart else emptyList(),
                    lastPlacedOrder = order,
                    customerOrders = listOf(order) + st.customerOrders,
                    allOrders = listOf(order) + st.allOrders,
                    notifications = listOf(notif) + st.notifications,
                    activeOrderAlertBanner = notif
                )
            }
            onSuccess(order)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val order = repository.placeOrderTransaction(
                    uid = uid,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    district = district,
                    thana = thana,
                    deliveryAddress = deliveryAddress,
                    cartItems = checkoutItems,
                    paymentMethod = paymentMethod,
                    settings = currentState.storeSettings,
                    notes = notes,
                    clearCartAfterOrder = !isBuyNow
                )
                runCatching {
                    repository.updateUserProfile(
                        uid = uid,
                        displayName = customerName,
                        phone = customerPhone,
                        district = district,
                        thana = thana,
                        address = deliveryAddress
                    )
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        buyNowItems = null,
                        lastPlacedOrder = order
                    )
                }
                onSuccess(order)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun cancelOrder(orderId: String, cancelledMsg: String) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st ->
                fun updateList(list: List<Order>) = list.map {
                    if (it.id == orderId) it.copy(orderStatus = OrderStatus.CANCELLED.wireValue, cancelledBy = "customer")
                    else it
                }
                st.copy(customerOrders = updateList(st.customerOrders), allOrders = updateList(st.allOrders))
            }
            viewModelScope.launch { _events.emit(ShopMessageEvent.ShowMessage(cancelledMsg)) }
            return
        }

        viewModelScope.launch {
            try {
                repository.cancelCustomerOrder(orderId)
                _events.emit(ShopMessageEvent.ShowMessage(cancelledMsg))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun updateProfile(
        displayName: String,
        phone: String,
        district: String,
        thana: String,
        address: String,
        savedMsg: String
    ) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st ->
                st.copy(
                    userProfile = (st.userProfile ?: UserProfile(uid = uid, email = StarterCatalog.ADMIN_EMAIL, role = "admin")).copy(
                        displayName = displayName.trim().take(100),
                        phone = phone.trim().take(30),
                        district = district.trim().take(80),
                        thana = thana.trim().take(80),
                        address = address.trim().take(300)
                    )
                )
            }
            viewModelScope.launch { _events.emit(ShopMessageEvent.ShowMessage(savedMsg)) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.updateUserProfile(uid, displayName, phone, district, thana, address)
                _uiState.update { it.copy(isBusy = false) }
                _events.emit(ShopMessageEvent.ShowMessage(savedMsg))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun updateNotificationPrefs(orderUpdates: Boolean, promotions: Boolean, savedMsg: String) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st ->
                st.copy(
                    userProfile = st.userProfile?.copy(
                        notifOrderUpdates = orderUpdates,
                        notifPromotions = promotions
                    )
                )
            }
            viewModelScope.launch { _events.emit(ShopMessageEvent.ShowMessage(savedMsg)) }
            return
        }

        viewModelScope.launch {
            try {
                repository.updateNotificationPreferences(uid, orderUpdates, promotions)
                _events.emit(ShopMessageEvent.ShowMessage(savedMsg))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefs.setLanguage(language)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setDarkMode(enabled)
        }
    }

    // --- Admin Actions ---
    fun syncStarterCatalog(doneMsg: String) {
        if (_uiState.value.isFallbackAdminMode) {
            viewModelScope.launch {
                _events.emit(
                    ShopMessageEvent.ShowMessage(
                        "Local starter catalog active. Sign in with Google (${StarterCatalog.ADMIN_EMAIL}) to publish to Firestore."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.seedStarterCatalogIfEmpty()
                _uiState.update { it.copy(isBusy = false) }
                _events.emit(ShopMessageEvent.ShowMessage(doneMsg))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun saveProductAdmin(product: Product, savedMsg: String) {
        if (_uiState.value.isFallbackAdminMode) {
            val isNew = product.id.isBlank()
            val id = if (isNew) "prod_${UUID.randomUUID().toString().take(8)}" else product.id
            val resolved = product.copy(id = id)
            _uiState.update { st ->
                val updated = if (st.products.any { it.id == id }) {
                    st.products.map { if (it.id == id) resolved else it }
                } else {
                    listOf(resolved) + st.products
                }
                st.copy(products = updated)
            }
            viewModelScope.launch { _events.emit(ShopMessageEvent.ShowMessage(savedMsg)) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.saveProduct(product)
                _uiState.update { it.copy(isBusy = false) }
                _events.emit(ShopMessageEvent.ShowMessage(savedMsg))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun deleteProductAdmin(productId: String, deletedMsg: String) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st -> st.copy(products = st.products.filterNot { it.id == productId }) }
            viewModelScope.launch { _events.emit(ShopMessageEvent.ShowMessage(deletedMsg)) }
            return
        }

        viewModelScope.launch {
            try {
                repository.deleteProduct(productId)
                _events.emit(ShopMessageEvent.ShowMessage(deletedMsg))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun updateOrderStatusAdmin(
        order: Order,
        newStatus: OrderStatus,
        newPaymentStatus: PaymentStatus,
        trackingNote: String?,
        updatedMsg: String
    ) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st ->
                fun patch(list: List<Order>) = list.map {
                    if (it.id == order.id) it.copy(
                        orderStatus = newStatus.wireValue,
                        paymentStatus = newPaymentStatus.wireValue,
                        trackingNote = trackingNote
                    ) else it
                }
                val custNotif = NotificationLog(
                    id = "cust_${order.id}_${newStatus.wireValue}",
                    recipientUserId = order.userId,
                    orderId = order.id,
                    orderNumber = order.orderNumber,
                    type = "ORDER_STATUS",
                    title = "Order ${order.orderNumber}: ${newStatus.wireValue}",
                    message = "Your SK Shop order ${order.orderNumber} (৳${order.totalAmount}) is now ${newStatus.wireValue}.",
                    deliveryStatus = "DISPATCHED",
                    readFlag = false,
                    customerName = order.customerName,
                    totalAmount = order.totalAmount,
                    orderStatus = newStatus.wireValue,
                    createdAt = Timestamp.now()
                )
                st.copy(
                    allOrders = patch(st.allOrders),
                    customerOrders = patch(st.customerOrders),
                    notifications = (listOf(custNotif) + st.notifications.filterNot { it.id == custNotif.id })
                )
            }
            viewModelScope.launch { _events.emit(ShopMessageEvent.ShowMessage(updatedMsg)) }
            return
        }

        viewModelScope.launch {
            try {
                repository.updateOrderStatusAdmin(order, newStatus, newPaymentStatus, trackingNote)
                _events.emit(ShopMessageEvent.ShowMessage(updatedMsg))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun markNotificationDispatched(notifId: String) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st ->
                st.copy(
                    notifications = st.notifications.map {
                        if (it.id == notifId) it.copy(deliveryStatus = "DISPATCHED", readFlag = true) else it
                    }
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                repository.markAdminNotificationDispatched(notifId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun dismissOrderAlertBanner() {
        _uiState.update { it.copy(activeOrderAlertBanner = null) }
    }

    fun testSellerAlertSound() {
        NotificationHelper.playNotificationSound(appContext)
        viewModelScope.launch {
            _events.emit(ShopMessageEvent.ShowMessage("Seller alert chime tested"))
        }
    }

    fun markNotificationRead(notifId: String) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st ->
                st.copy(notifications = st.notifications.map { if (it.id == notifId) it.copy(readFlag = true) else it })
            }
            return
        }

        viewModelScope.launch {
            repository.markNotificationRead(notifId)
        }
    }

    fun markAllNotificationsRead() {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st ->
                st.copy(notifications = st.notifications.map { it.copy(readFlag = true) })
            }
            viewModelScope.launch { _events.emit(ShopMessageEvent.ShowMessage("All notifications marked as read")) }
            return
        }

        val list = _uiState.value.notifications
        viewModelScope.launch {
            try {
                repository.markAllNotificationsRead(list)
                _events.emit(ShopMessageEvent.ShowMessage("All notifications marked as read"))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun deleteNotification(notifId: String) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { st -> st.copy(notifications = st.notifications.filterNot { it.id == notifId }) }
            viewModelScope.launch { _events.emit(ShopMessageEvent.ShowMessage("Notification deleted")) }
            return
        }

        viewModelScope.launch {
            try {
                repository.deleteNotification(notifId)
                _events.emit(ShopMessageEvent.ShowMessage("Notification deleted"))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun saveStoreSettingsAdmin(settings: StoreSettings, savedMsg: String) {
        if (_uiState.value.isFallbackAdminMode) {
            _uiState.update { it.copy(storeSettings = settings) }
            viewModelScope.launch { _events.emit(ShopMessageEvent.ShowMessage(savedMsg)) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                repository.saveStoreSettings(settings)
                _uiState.update { it.copy(isBusy = false) }
                _events.emit(ShopMessageEvent.ShowMessage(savedMsg))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(isBusy = false) }
                _events.emit(ShopMessageEvent.ShowMessage(mapError(e), isError = true))
            }
        }
    }

    fun buildAdminOrderReport(): String {
        val orders = _uiState.value.allOrders
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val totalRevenue = orders.filter { it.parsedOrderStatus != OrderStatus.CANCELLED }.sumOf { it.totalAmount }
        return buildString {
            appendLine("SK SHOP – ADMIN ORDER REPORT")
            appendLine("Generated: ${sdf.format(Date())}")
            appendLine("Total Orders: ${orders.size}")
            appendLine("Active Revenue: ৳$totalRevenue")
            appendLine("----------------------------------------")
            orders.forEach { o ->
                appendLine("${o.orderNumber} | ${o.orderStatus} | ${o.paymentMethod}/${o.paymentStatus} | ৳${o.totalAmount} | ${o.customerName} (${o.customerPhone}) | ${o.district}")
            }
        }
    }

    fun buildWhatsAppSupportUri(message: String): Uri {
        val raw = _uiState.value.storeSettings.whatsappNumber.filter { it.isDigit() }
        val intlPhone = when {
            raw.startsWith("880") -> raw
            raw.startsWith("0") && raw.length == 11 -> "88$raw"
            raw.isNotBlank() -> raw
            else -> StarterCatalog.SUPPORT_WHATSAPP_INTL
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        return Uri.parse("https://wa.me/$intlPhone?text=$encoded")
    }

    fun buildWhatsAppOrderMessage(order: Order): String {
        val itemsText = order.items.joinToString(", ") { "${it.productName} (${it.size}) x${it.quantity}" }
        return "Assalamu Alaikum SK Shop! Order ${order.orderNumber} (${order.orderStatus})\n" +
            "Customer: ${order.customerName} (${order.customerPhone})\n" +
            "Items: $itemsText\n" +
            "Total: ৳${order.totalAmount} (${order.paymentMethod})\n" +
            "Address: ${order.deliveryAddress}, ${order.thana}, ${order.district}"
    }

    class Factory(
        private val user: FirebaseUser?,
        private val isFallbackAdmin: Boolean,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            return ShopViewModel(
                appContext = appCtx,
                firebaseUser = user,
                isFallbackAdmin = isFallbackAdmin,
                repository = ShopRepository(appCtx),
                prefs = AppPreferences(appCtx)
            ) as T
        }
    }
}
