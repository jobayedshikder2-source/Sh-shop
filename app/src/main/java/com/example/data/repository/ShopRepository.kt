package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CartItem
import com.example.data.model.CategoryItem
import com.example.data.model.FcmTokenRecord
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
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

class ShopRepository(private val context: Context) {

    private val db: FirebaseFirestore by lazy {
        val databaseId = context.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(databaseId)
    }

    private fun <T> DocumentSnapshot.toEstimatedObject(clazz: Class<T>): T? =
        toObject(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

    suspend fun checkIsAdmin(user: FirebaseUser): Boolean {
        val emailMatch = user.isEmailVerified &&
            user.email?.equals(StarterCatalog.ADMIN_EMAIL, ignoreCase = true) == true
        if (emailMatch) return true
        return try {
            val roleDoc = db.collection("admin_roles").document(user.uid).get().await()
            roleDoc.exists()
        } catch (e: Exception) {
            false
        }
    }

    suspend fun ensureUserProfile(user: FirebaseUser): UserProfile {
        val docRef = db.collection("users").document(user.uid)
        val isAdmin = checkIsAdmin(user)
        return try {
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val existing = snapshot.toEstimatedObject(UserProfile::class.java)
                    ?: UserProfile(
                        id = user.uid,
                        uid = user.uid,
                        displayName = user.displayName ?: "SK Customer",
                        email = user.email ?: "",
                        role = if (isAdmin) "admin" else "customer",
                        photoUrl = user.photoUrl?.toString()
                    )
                if (isAdmin && existing.role != "admin") {
                    docRef.update(
                        mapOf(
                            "role" to "admin",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    existing.copy(role = "admin")
                } else {
                    existing
                }
            } else {
                val newProfile = UserProfile(
                    id = user.uid,
                    uid = user.uid,
                    displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "SK Customer",
                    email = user.email ?: "",
                    role = if (isAdmin) "admin" else "customer",
                    photoUrl = user.photoUrl?.toString(),
                    district = "Dhaka"
                )
                docRef.set(newProfile.toCreateMap()).await()
                newProfile
            }
        } catch (e: Exception) {
            handleFirestoreError(OperationType.WRITE, "users/${user.uid}", e)
            throw e
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap -> snap.toEstimatedObject(UserProfile::class.java) }
            .catch { e ->
                if (e is Exception) handleFirestoreError(OperationType.GET, "users/$uid", e)
                throw e
            }

    suspend fun updateUserProfile(
        uid: String,
        displayName: String,
        phone: String,
        district: String,
        thana: String,
        address: String
    ) {
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to displayName.trim().take(100),
                    "phone" to phone.trim().take(30),
                    "district" to district.trim().take(80),
                    "thana" to thana.trim().take(80),
                    "address" to address.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.UPDATE, "users/$uid", e)
            throw e
        }
    }

    suspend fun updateNotificationPreferences(
        uid: String,
        orderUpdates: Boolean,
        promotions: Boolean
    ) {
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "notifOrderUpdates" to orderUpdates,
                    "notifPromotions" to promotions,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.UPDATE, "users/$uid", e)
            throw e
        }
    }

    suspend fun registerFcmToken(uid: String, isAdmin: Boolean) {
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isBlank()) return
            val docId = "${uid}_${token.takeLast(12)}"
            val record = FcmTokenRecord(
                id = docId,
                userId = uid,
                token = token,
                role = if (isAdmin) "admin" else "customer",
                platform = "android"
            )
            db.collection("fcm_tokens").document(docId).set(record.toFirestoreMap()).await()
        } catch (e: Exception) {
            // Token registration failure should not block app startup (e.g. emulator without Play Services)
            android.util.Log.w("ShopRepository", "FCM token sync skipped: ${e.message}")
        }
    }

    fun observeProducts(): Flow<List<Product>> =
        db.collection("products")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toEstimatedObject(Product::class.java)?.let { p ->
                        val fallbackTitle = doc.getString("name").orEmpty()
                        val normalizedImage = p.image.ifBlank {
                            p.images.firstOrNull() ?: "drawable:product_panjabi_navy"
                        }
                        p.copy(
                            title = p.title.ifBlank { fallbackTitle },
                            image = normalizedImage
                        )
                    }
                }.sortedByDescending { it.featured }
            }
            .catch { e ->
                if (e is Exception) handleFirestoreError(OperationType.LIST, "products", e)
                throw e
            }

    fun observeCategories(): Flow<List<CategoryItem>> =
        db.collection("categories")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toEstimatedObject(CategoryItem::class.java)
                }.sortedBy { it.displayOrder }
            }
            .catch { e ->
                if (e is Exception) handleFirestoreError(OperationType.LIST, "categories", e)
                throw e
            }

    fun observeStoreSettings(): Flow<StoreSettings> =
        db.collection("settings").document("store_config")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snap ->
                snap.toEstimatedObject(StoreSettings::class.java) ?: StoreSettings()
            }
            .catch { e ->
                if (e is Exception) handleFirestoreError(OperationType.GET, "settings/store_config", e)
                throw e
            }

    fun observeCart(uid: String): Flow<List<CartItem>> =
        db.collection("users").document(uid).collection("cart")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toEstimatedObject(CartItem::class.java)
                }.sortedByDescending { it.addedAt?.seconds ?: 0L }
            }
            .catch { e ->
                if (e is Exception) handleFirestoreError(OperationType.LIST, "users/$uid/cart", e)
                throw e
            }

    fun observeWishlist(uid: String): Flow<List<WishlistItem>> =
        db.collection("users").document(uid).collection("wishlist")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toEstimatedObject(WishlistItem::class.java)
                }.sortedByDescending { it.addedAt?.seconds ?: 0L }
            }
            .catch { e ->
                if (e is Exception) handleFirestoreError(OperationType.LIST, "users/$uid/wishlist", e)
                throw e
            }

    fun observeCustomerOrders(uid: String): Flow<List<Order>> =
        db.collection("orders")
            .whereEqualTo("userId", uid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toEstimatedObject(Order::class.java)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { e ->
                if (e is Exception) handleFirestoreError(OperationType.LIST, "orders?userId=$uid", e)
                throw e
            }

    fun observeAllOrders(): Flow<List<Order>> =
        db.collection("orders")
            .snapshots(MetadataChanges.EXCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toEstimatedObject(Order::class.java)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { e ->
                if (e is Exception) handleFirestoreError(OperationType.LIST, "orders", e)
                throw e
            }

    fun observeNotifications(uid: String, isAdmin: Boolean): Flow<List<NotificationLog>> {
        val query = if (isAdmin) {
            db.collection("notifications")
        } else {
            db.collection("notifications").whereEqualTo("recipientUserId", uid)
        }
        return query.snapshots(MetadataChanges.EXCLUDE)
            .map { querySnap ->
                querySnap.documents.mapNotNull { doc ->
                    doc.toEstimatedObject(NotificationLog::class.java)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { e ->
                if (e is Exception) handleFirestoreError(OperationType.LIST, "notifications", e)
                throw e
            }
    }

    suspend fun addToCart(uid: String, product: Product, size: String, quantityDelta: Int = 1) {
        val safeKey = "${product.id}_${size}".replace("/", "_")
        val docRef = db.collection("users").document(uid).collection("cart").document(safeKey)
        try {
            db.runTransaction { tx ->
                val existing = tx.get(docRef)
                val currentQty = existing.getLong("quantity")?.toInt() ?: 0
                val nextQty = (currentQty + quantityDelta).coerceIn(1, 50)
                val item = CartItem(
                    id = safeKey,
                    productId = product.id,
                    productName = product.name,
                    productNameBn = product.nameBn,
                    unitPrice = product.price,
                    size = size,
                    quantity = nextQty,
                    imageKey = product.galleryImages.first()
                )
                tx.set(docRef, item.toFirestoreMap())
            }.await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.WRITE, "users/$uid/cart/$safeKey", e)
            throw e
        }
    }

    suspend fun updateCartQuantity(uid: String, cartItemId: String, newQuantity: Int) {
        val docRef = db.collection("users").document(uid).collection("cart").document(cartItemId)
        try {
            if (newQuantity <= 0) {
                docRef.delete().await()
            } else {
                docRef.update("quantity", newQuantity.coerceIn(1, 50)).await()
            }
        } catch (e: Exception) {
            handleFirestoreError(OperationType.UPDATE, "users/$uid/cart/$cartItemId", e)
            throw e
        }
    }

    suspend fun removeCartItem(uid: String, cartItemId: String) {
        try {
            db.collection("users").document(uid).collection("cart").document(cartItemId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.DELETE, "users/$uid/cart/$cartItemId", e)
            throw e
        }
    }

    suspend fun toggleWishlist(uid: String, product: Product, currentlySaved: Boolean) {
        val docRef = db.collection("users").document(uid).collection("wishlist").document(product.id)
        try {
            if (currentlySaved) {
                docRef.delete().await()
            } else {
                val item = WishlistItem(
                    id = product.id,
                    productId = product.id,
                    productName = product.name,
                    productNameBn = product.nameBn,
                    price = product.price,
                    originalPrice = product.originalPrice,
                    imageKey = product.galleryImages.first(),
                    category = product.category
                )
                docRef.set(item.toFirestoreMap()).await()
            }
        } catch (e: Exception) {
            handleFirestoreError(OperationType.WRITE, "users/$uid/wishlist/${product.id}", e)
            throw e
        }
    }

    suspend fun placeOrderTransaction(
        uid: String,
        customerName: String,
        customerPhone: String,
        district: String,
        thana: String,
        deliveryAddress: String,
        cartItems: List<CartItem>,
        paymentMethod: PaymentMethod,
        settings: StoreSettings,
        notes: String? = null,
        clearCartAfterOrder: Boolean = true
    ): Order {
        require(cartItems.isNotEmpty()) { "Cart cannot be empty" }
        val orderId = "ord_${UUID.randomUUID().toString().take(12)}"
        val orderNumber = "#SK${Random.nextInt(10000, 99999)}"
        val orderRef = db.collection("orders").document(orderId)
        val notifRef = db.collection("notifications").document("notif_$orderId")

        val paymentStatus = when (paymentMethod) {
            PaymentMethod.COD -> PaymentStatus.UNPAID
            PaymentMethod.DEMO -> PaymentStatus.DEMO_PAID
        }

        return try {
            val createdOrder = db.runTransaction { tx ->
                // 1. Read all referenced Firestore product docs BEFORE any writes
                val productIds = cartItems.map { it.productId }.distinct()
                val snapshots = productIds.associateWith { pid ->
                    tx.get(db.collection("products").document(pid))
                }

                // 2. Aggregate requested quantity per productId and validate stock
                val qtyByProduct = cartItems.groupBy { it.productId }
                    .mapValues { (_, list) -> list.sumOf { it.quantity } }

                val validatedItems = cartItems.map { cart ->
                    val snap = snapshots[cart.productId]
                    val resolvedPrice = if (snap != null && snap.exists()) {
                        snap.getLong("price") ?: cart.unitPrice
                    } else {
                        cart.unitPrice
                    }
                    OrderItem(
                        productId = cart.productId,
                        productName = cart.productName,
                        size = cart.size,
                        quantity = cart.quantity,
                        unitPrice = resolvedPrice,
                        lineTotal = resolvedPrice * cart.quantity
                    )
                }

                // 3. Decrement stock atomically for products present in Firestore
                for ((pid, totalRequestedQty) in qtyByProduct) {
                    val snap = snapshots[pid]
                    if (snap != null && snap.exists()) {
                        val currentStock = snap.getLong("stock")?.toInt() ?: 0
                        if (currentStock < totalRequestedQty) {
                            val prodName = snap.getString("title") ?: snap.getString("name") ?: pid
                            throw IllegalStateException("Insufficient stock for $prodName (Available: $currentStock)")
                        }
                        tx.update(
                            db.collection("products").document(pid),
                            mapOf(
                                "stock" to (currentStock - totalRequestedQty),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                val subtotal = validatedItems.sumOf { it.lineTotal }
                val baseFee = if (district.equals("Dhaka", ignoreCase = true)) {
                    settings.dhakaDeliveryFee
                } else {
                    settings.outsideDhakaFee
                }
                val deliveryFee = if (subtotal >= settings.freeDeliveryThreshold && settings.freeDeliveryThreshold > 0) {
                    0L
                } else {
                    baseFee
                }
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
                    items = validatedItems,
                    subtotal = subtotal,
                    deliveryFee = deliveryFee,
                    discountAmount = 0L,
                    totalAmount = totalAmount,
                    paymentMethod = paymentMethod.wireValue,
                    paymentStatus = paymentStatus.wireValue,
                    orderStatus = OrderStatus.PENDING.wireValue,
                    notes = notes
                )

                val firstItemSummary = validatedItems.joinToString(", ") { "${it.productName} (${it.size}) x${it.quantity}" }
                val adminNotif = NotificationLog(
                    id = "notif_$orderId",
                    recipientUserId = "admin",
                    orderId = orderId,
                    orderNumber = orderNumber,
                    type = "ADMIN_ORDER",
                    title = "New Order $orderNumber",
                    message = "Customer: $customerName ($customerPhone) • Items: $firstItemSummary • Total: ৳$totalAmount • Address: $deliveryAddress, $district",
                    deliveryStatus = "QUEUED",
                    readFlag = false,
                    customerName = customerName.trim(),
                    totalAmount = totalAmount,
                    orderStatus = OrderStatus.PENDING.wireValue,
                    emailStatus = "QUEUED",
                    pushStatus = "QUEUED"
                )

                // 4. Write Order and Admin Order Notification atomically
                tx.set(orderRef, order.toCreateMap())
                tx.set(notifRef, adminNotif.toCreateMap())
                order
            }.await()

            // 5. Clear cart items after successful transaction
            if (clearCartAfterOrder) {
                val batch = db.batch()
                cartItems.forEach { cart ->
                    batch.delete(db.collection("users").document(uid).collection("cart").document(cart.id))
                }
                batch.commit().await()
            }

            createdOrder
        } catch (e: Exception) {
            handleFirestoreError(OperationType.CREATE, "orders/$orderId", e)
            throw e
        }
    }

    suspend fun cancelCustomerOrder(orderId: String) {
        try {
            db.collection("orders").document(orderId).update(
                mapOf(
                    "orderStatus" to OrderStatus.CANCELLED.wireValue,
                    "cancelledBy" to "customer",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.UPDATE, "orders/$orderId", e)
            throw e
        }
    }

    // --- Admin Actions ---
    suspend fun seedStarterCatalogIfEmpty() {
        try {
            val batch = db.batch()
            val existingProds = db.collection("products").limit(1).get().await()
            if (existingProds.isEmpty) {
                StarterCatalog.starterProducts.forEach { p ->
                    batch.set(db.collection("products").document(p.id), p.toFirestoreMap(isNew = true))
                }
            }
            val existingCats = db.collection("categories").limit(1).get().await()
            if (existingCats.isEmpty) {
                StarterCatalog.defaultCategories.forEach { c ->
                    batch.set(db.collection("categories").document(c.id), c.toFirestoreMap())
                }
            }
            val existingSettings = db.collection("settings").document("store_config").get().await()
            if (!existingSettings.exists()) {
                batch.set(db.collection("settings").document("store_config"), StoreSettings().toFirestoreMap())
            }
            batch.commit().await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.WRITE, "products/seed", e)
            throw e
        }
    }

    suspend fun saveProduct(product: Product) {
        val isNew = product.id.isBlank()
        val id = if (isNew) "prod_${UUID.randomUUID().toString().take(8)}" else product.id
        try {
            db.collection("products").document(id).set(product.toFirestoreMap(isNew = isNew)).await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.WRITE, "products/$id", e)
            throw e
        }
    }

    suspend fun deleteProduct(productId: String) {
        try {
            db.collection("products").document(productId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.DELETE, "products/$productId", e)
            throw e
        }
    }

    suspend fun updateOrderStatusAdmin(
        order: Order,
        newOrderStatus: OrderStatus,
        newPaymentStatus: PaymentStatus,
        trackingNote: String? = null
    ) {
        try {
            val updates = buildMap<String, Any?> {
                put("orderStatus", newOrderStatus.wireValue)
                put("paymentStatus", newPaymentStatus.wireValue)
                put("trackingNote", trackingNote?.takeIf { it.isNotBlank() }?.take(300))
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }.mapValues { it.value!! }
            db.collection("orders").document(order.id).update(updates).await()

            // Deterministic customer status alert ID prevents duplicate notifications
            val notifId = "cust_${order.id}_${newOrderStatus.wireValue}"
            val custNotif = NotificationLog(
                id = notifId,
                recipientUserId = order.userId,
                orderId = order.id,
                orderNumber = order.orderNumber,
                type = "ORDER_STATUS",
                title = "Order ${order.orderNumber}: ${newOrderStatus.wireValue}",
                message = "Your SK Shop order ${order.orderNumber} (৳${order.totalAmount}) is now ${newOrderStatus.wireValue}.",
                deliveryStatus = "DISPATCHED",
                readFlag = false,
                customerName = order.customerName,
                totalAmount = order.totalAmount,
                orderStatus = newOrderStatus.wireValue,
                pushStatus = "QUEUED"
            )
            db.collection("notifications").document(notifId).set(custNotif.toCreateMap()).await()

            // Sync admin order notification status badge if present
            runCatching {
                db.collection("notifications").document("notif_${order.id}")
                    .update("orderStatus", newOrderStatus.wireValue).await()
            }
        } catch (e: Exception) {
            handleFirestoreError(OperationType.UPDATE, "orders/${order.id}", e)
            throw e
        }
    }

    suspend fun markAdminNotificationDispatched(notifId: String) {
        try {
            db.collection("notifications").document(notifId).update(
                mapOf(
                    "deliveryStatus" to "DISPATCHED",
                    "readFlag" to true
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.UPDATE, "notifications/$notifId", e)
            throw e
        }
    }

    suspend fun saveStoreSettings(settings: StoreSettings) {
        try {
            db.collection("settings").document("store_config").set(settings.toFirestoreMap()).await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.WRITE, "settings/store_config", e)
            throw e
        }
    }

    suspend fun markNotificationRead(notifId: String) {
        try {
            db.collection("notifications").document(notifId).update("readFlag", true).await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.UPDATE, "notifications/$notifId", e)
        }
    }

    suspend fun markAllNotificationsRead(notifications: List<NotificationLog>) {
        val unread = notifications.filter { !it.readFlag }
        if (unread.isEmpty()) return
        try {
            unread.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { n ->
                    batch.update(db.collection("notifications").document(n.id), "readFlag", true)
                }
                batch.commit().await()
            }
        } catch (e: Exception) {
            handleFirestoreError(OperationType.UPDATE, "notifications/markAllRead", e)
            throw e
        }
    }

    suspend fun deleteNotification(notifId: String) {
        try {
            db.collection("notifications").document(notifId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(OperationType.DELETE, "notifications/$notifId", e)
            throw e
        }
    }
}
