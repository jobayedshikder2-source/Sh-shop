package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.ui.components.ProductImage
import com.example.ui.localization.SkStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminProductDialog(
    initialProduct: Product?,
    strings: SkStrings,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var title by remember { mutableStateOf(initialProduct?.title ?: "") }
    var nameBn by remember { mutableStateOf(initialProduct?.nameBn ?: "") }
    var category by remember { mutableStateOf(initialProduct?.category ?: "Men") }
    var brand by remember { mutableStateOf(initialProduct?.brand ?: "SK Signature") }
    var priceText by remember { mutableStateOf((initialProduct?.price ?: 1250L).toString()) }
    var origPriceText by remember { mutableStateOf((initialProduct?.originalPrice ?: 1600L).toString()) }
    var stockText by remember { mutableStateOf((initialProduct?.stock ?: 20).toString()) }
    var sizesText by remember { mutableStateOf(initialProduct?.sizes?.joinToString(", ") ?: "M, L, XL") }
    var imageKey by remember {
        mutableStateOf(initialProduct?.galleryImages?.firstOrNull() ?: "drawable:product_panjabi_navy")
    }
    var description by remember { mutableStateOf(initialProduct?.description ?: "") }
    var featured by remember { mutableStateOf(initialProduct?.featured ?: true) }
    var flashSale by remember { mutableStateOf(initialProduct?.flashSale ?: false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imageKey = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialProduct == null) strings.t("Add Product", "নতুন পণ্য যোগ করুন")
                else strings.t("Edit Product", "পণ্য সম্পাদনা")
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProductImage(
                        imageKey = imageKey,
                        contentDescription = "Preview",
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.t("Pick Photo", "ছবি নির্বাচন"))
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "drawable:product_panjabi_navy" to "Panjabi",
                        "drawable:product_kurti_emerald" to "Kurti",
                        "drawable:product_sneakers_urban" to "Sneakers",
                        "drawable:hero_eid_fashion" to "Editorial"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = imageKey == key,
                            onClick = { imageKey = key },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Product Title (EN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_prod_name")
                )
                OutlinedTextField(
                    value = nameBn,
                    onValueChange = { nameBn = it },
                    label = { Text("Product Name (BN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Men", "Women", "Footwear", "Accessories", "Kids").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Price (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = origPriceText,
                        onValueChange = { origPriceText = it },
                        label = { Text("Original (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it },
                        label = { Text("Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text("Brand") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = sizesText,
                    onValueChange = { sizesText = it },
                    label = { Text("Sizes (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = featured, onCheckedChange = { featured = it })
                    Text("Featured", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(12.dp))
                    Checkbox(checked = flashSale, onCheckedChange = { flashSale = it })
                    Text("Flash Sale", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    val orig = origPriceText.toLongOrNull()?.coerceAtLeast(price) ?: price
                    val stock = stockText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val parsedSizes = sizesText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        .ifEmpty { listOf("M", "L", "XL") }
                    onSave(
                        (initialProduct ?: Product()).copy(
                            title = title.trim().ifBlank { "SK Fashion Item" },
                            nameBn = nameBn.trim(),
                            category = category,
                            brand = brand.trim().ifBlank { "SK Signature" },
                            price = price,
                            originalPrice = orig,
                            stock = stock,
                            sizes = parsedSizes,
                            image = imageKey,
                            images = listOf(imageKey),
                            description = description.trim().ifBlank { "Quality crafted SK Shop item." },
                            active = true,
                            featured = featured,
                            flashSale = flashSale
                        )
                    )
                },
                modifier = Modifier.testTag("admin_save_product_button")
            ) {
                Text(strings.saveChanges)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.t("Cancel", "বাতিল"))
            }
        }
    )
}
