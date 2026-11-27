package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val title: String = "",
    val price: Long = 0L,
    val description: String = "",
    val category: String = "Men",
    val image: String = "drawable:product_panjabi_navy",
    val nameBn: String = "",
    val brand: String = "SK Signature",
    val originalPrice: Long = 0L,
    val stock: Int = 20,
    val sizes: List<String> = listOf("M", "L", "XL"),
    val images: List<String> = emptyList(),
    val rating: Double = 4.7,
    val reviewCount: Int = 12,
    val descriptionBn: String = "",
    val active: Boolean = true,
    val featured: Boolean = false,
    val flashSale: Boolean = false,
    val badge: String? = null,
    val fabric: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val name: String
        get() = title

    @get:Exclude
    val galleryImages: List<String>
        get() = (listOf(image) + images)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { listOf("drawable:product_panjabi_navy") }

    @get:Exclude
    val discountPercent: Int
        get() = if (originalPrice > price && originalPrice > 0) {
            (((originalPrice - price).toDouble() / originalPrice.toDouble()) * 100).toInt().coerceIn(1, 90)
        } else 0

    fun toFirestoreMap(isNew: Boolean): Map<String, Any> = buildMap<String, Any?> {
        val cleanTitle = title.trim().take(180)
        val cleanImage = image.ifBlank { galleryImages.first() }.take(500)
        val cleanImages = galleryImages.take(8)
        put("title", cleanTitle)
        put("name", cleanTitle)
        put("price", price.coerceIn(0L, 1_000_000L))
        put("description", description.take(2000))
        put("category", category.trim().take(80))
        put("image", cleanImage)
        put("images", cleanImages)
        put("nameBn", nameBn.trim().take(180))
        put("brand", brand.trim().take(80))
        put("originalPrice", originalPrice.coerceIn(0L, 1_000_000L))
        put("stock", stock.coerceIn(0, 100_000))
        put("sizes", sizes.ifEmpty { listOf("M", "L", "XL") }.take(10))
        put("rating", rating.coerceIn(0.0, 5.0))
        put("reviewCount", reviewCount.coerceIn(0, 1_000_000))
        put("descriptionBn", descriptionBn.take(2000))
        put("active", active)
        put("featured", featured)
        put("flashSale", flashSale)
        put("badge", badge?.takeIf { it.isNotBlank() }?.take(40))
        put("fabric", fabric?.takeIf { it.isNotBlank() }?.take(120))
        put("createdAt", if (isNew || createdAt == null) FieldValue.serverTimestamp() else createdAt)
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}
