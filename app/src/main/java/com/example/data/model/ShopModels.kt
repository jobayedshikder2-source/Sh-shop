package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class AppLanguage(val code: String) {
    EN("en"),
    BN("bn");

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: EN
    }
}

enum class OrderStatus(val wireValue: String) {
    PENDING("PENDING"),
    CONFIRMED("CONFIRMED"),
    PROCESSING("PROCESSING"),
    SHIPPED("SHIPPED"),
    DELIVERED("DELIVERED"),
    CANCELLED("CANCELLED");

    companion object {
        fun fromWire(raw: String?): OrderStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class PaymentMethod(val wireValue: String) {
    COD("COD"),
    DEMO("DEMO");

    companion object {
        fun fromWire(raw: String?): PaymentMethod =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: COD
    }
}

enum class PaymentStatus(val wireValue: String) {
    UNPAID("UNPAID"),
    DEMO_PAID("DEMO_PAID"),
    PAID("PAID"),
    REFUNDED("REFUNDED");

    companion object {
        fun fromWire(raw: String?): PaymentStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: UNPAID
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "customer",
    val photoUrl: String? = null,
    val phone: String? = null,
    val district: String? = null,
    val thana: String? = null,
    val address: String? = null,
    val preferredLanguage: String = "en",
    val darkMode: Boolean = false,
    val notifOrderUpdates: Boolean = true,
    val notifPromotions: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
        put("uid", uid)
        put("displayName", displayName.ifBlank { "SK Customer" }.take(100))
        put("email", email.take(200))
        put("role", role)
        put("photoUrl", photoUrl?.take(500))
        put("phone", phone?.take(30))
        put("district", district?.take(80))
        put("thana", thana?.take(80))
        put("address", address?.take(300))
        put("preferredLanguage", preferredLanguage)
        put("darkMode", darkMode)
        put("notifOrderUpdates", notifOrderUpdates)
        put("notifPromotions", notifPromotions)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class CategoryItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val nameBn: String = "",
    val slug: String = "",
    val iconName: String = "checkroom",
    val displayOrder: Int = 0,
    val active: Boolean = true
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "name" to name.take(80),
        "nameBn" to nameBn.take(80),
        "slug" to slug.take(60),
        "iconName" to iconName.take(60),
        "displayOrder" to displayOrder,
        "active" to active
    )
}

// Product model moved to dedicated Product.kt

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val productNameBn: String = "",
    val unitPrice: Long = 0L,
    val size: String = "L",
    val quantity: Int = 1,
    val imageKey: String = "",
    val addedAt: Timestamp? = null
) {
    val lineTotal: Long get() = unitPrice * quantity

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "productId" to productId.take(128),
        "productName" to productName.take(200),
        "productNameBn" to productNameBn.take(200),
        "unitPrice" to unitPrice.coerceIn(0L, 1_000_000L),
        "size" to size.take(20),
        "quantity" to quantity.coerceIn(1, 50),
        "imageKey" to imageKey.take(500),
        "addedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class WishlistItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val productNameBn: String = "",
    val price: Long = 0L,
    val originalPrice: Long = 0L,
    val imageKey: String = "",
    val category: String = "Men",
    val addedAt: Timestamp? = null
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "productId" to productId.take(128),
        "productName" to productName.take(200),
        "productNameBn" to productNameBn.take(200),
        "price" to price.coerceIn(0L, 1_000_000L),
        "originalPrice" to originalPrice.coerceIn(0L, 1_000_000L),
        "imageKey" to imageKey.take(500),
        "category" to category.take(80),
        "addedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val productId: String = "",
    val productName: String = "",
    val size: String = "",
    val quantity: Int = 1,
    val unitPrice: Long = 0L,
    val lineTotal: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "size" to size,
        "quantity" to quantity,
        "unitPrice" to unitPrice,
        "lineTotal" to lineTotal
    )
}

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val orderNumber: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val district: String = "Dhaka",
    val thana: String = "",
    val deliveryAddress: String = "",
    val items: List<OrderItem> = emptyList(),
    val subtotal: Long = 0L,
    val deliveryFee: Long = 60L,
    val discountAmount: Long = 0L,
    val totalAmount: Long = 0L,
    val paymentMethod: String = PaymentMethod.COD.wireValue,
    val paymentStatus: String = PaymentStatus.UNPAID.wireValue,
    val orderStatus: String = OrderStatus.PENDING.wireValue,
    val notes: String? = null,
    val trackingNote: String? = null,
    val cancelledBy: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val parsedOrderStatus: OrderStatus get() = OrderStatus.fromWire(orderStatus)
    val parsedPaymentMethod: PaymentMethod get() = PaymentMethod.fromWire(paymentMethod)
    val parsedPaymentStatus: PaymentStatus get() = PaymentStatus.fromWire(paymentStatus)

    fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
        put("orderNumber", orderNumber.take(30))
        put("userId", userId)
        put("customerName", customerName.trim().take(120))
        put("customerPhone", customerPhone.trim().take(25))
        put("district", district.trim().take(80))
        put("thana", thana.trim().take(80))
        put("deliveryAddress", deliveryAddress.trim().take(400))
        put("items", items.take(30).map { it.toMap() })
        put("subtotal", subtotal.coerceAtLeast(0L))
        put("deliveryFee", deliveryFee.coerceIn(0L, 5000L))
        put("discountAmount", discountAmount.coerceAtLeast(0L))
        put("totalAmount", (subtotal + deliveryFee - discountAmount).coerceAtLeast(0L))
        put("paymentMethod", paymentMethod)
        put("paymentStatus", paymentStatus)
        put("orderStatus", OrderStatus.PENDING.wireValue)
        put("notes", notes?.takeIf { it.isNotBlank() }?.take(300))
        put("trackingNote", trackingNote?.takeIf { it.isNotBlank() }?.take(300))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class NotificationLog(
    @DocumentId val id: String = "",
    val recipientUserId: String = "",
    val orderId: String = "",
    val orderNumber: String = "",
    val type: String = "ADMIN_ORDER",
    val title: String = "",
    val message: String = "",
    val deliveryStatus: String = "QUEUED",
    val readFlag: Boolean = false,
    val customerName: String? = null,
    val totalAmount: Long? = null,
    val orderStatus: String? = null,
    val emailStatus: String? = null,
    val pushStatus: String? = null,
    val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
        put("recipientUserId", recipientUserId.take(128))
        put("orderId", orderId.take(128))
        put("orderNumber", orderNumber.take(30))
        put("type", type)
        put("title", title.take(160))
        put("message", message.take(1000))
        put("deliveryStatus", deliveryStatus)
        put("readFlag", readFlag)
        put("customerName", customerName?.takeIf { it.isNotBlank() }?.take(120))
        put("totalAmount", totalAmount)
        put("orderStatus", orderStatus?.takeIf { it.isNotBlank() }?.take(30))
        put("emailStatus", emailStatus?.takeIf { it.isNotBlank() }?.take(30))
        put("pushStatus", pushStatus?.takeIf { it.isNotBlank() }?.take(30))
        put("createdAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class FcmTokenRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val token: String = "",
    val role: String = "customer",
    val platform: String = "android",
    val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "token" to token.take(512),
        "role" to role,
        "platform" to platform,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class StoreSettings(
    @DocumentId val id: String = "store_config",
    val storeName: String = "SK Shop",
    val supportEmail: String = "jobayedshikder2@gmail.com",
    val whatsappNumber: String = StarterCatalog.SUPPORT_WHATSAPP,
    val heroTitle: String = "Eid & Heritage Collection '26",
    val heroTitleBn: String = "ঈদ ও হেরিটেজ কালেকশন '২৬",
    val heroSubtitle: String = "Tailored Dhaka cotton Panjabis, handloom Kurtis & urban sneakers delivered nationwide.",
    val heroSubtitleBn: String = "খাঁটি ঢাকাই কটন পাঞ্জাবি, এলিগ্যান্ট কুর্তি এবং স্টাইলিশ স্নিকার্স এখন সারাদেশে হোম ডেলিভারিতে।",
    val announcement: String = "Free Delivery on orders above ৳3,000 • Cash on Delivery Available",
    val announcementBn: String = "৳৩,০০০+ অর্ডারে ফ্রি ডেলিভারি • সারাদেশে ক্যাশ অন ডেলিভারি সুবিধা",
    val dhakaDeliveryFee: Long = 60L,
    val outsideDhakaFee: Long = 120L,
    val freeDeliveryThreshold: Long = 3000L,
    val flashSaleActive: Boolean = true,
    val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "storeName" to storeName.take(80),
        "supportEmail" to supportEmail.take(160),
        "whatsappNumber" to whatsappNumber.trim().ifBlank { StarterCatalog.SUPPORT_WHATSAPP }.take(30),
        "heroTitle" to heroTitle.take(140),
        "heroTitleBn" to heroTitleBn.take(140),
        "heroSubtitle" to heroSubtitle.take(240),
        "heroSubtitleBn" to heroSubtitleBn.take(240),
        "announcement" to announcement.take(200),
        "announcementBn" to announcementBn.take(200),
        "dhakaDeliveryFee" to dhakaDeliveryFee.coerceIn(0L, 2000L),
        "outsideDhakaFee" to outsideDhakaFee.coerceIn(0L, 2000L),
        "freeDeliveryThreshold" to freeDeliveryThreshold.coerceIn(0L, 100000L),
        "flashSaleActive" to flashSaleActive,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
