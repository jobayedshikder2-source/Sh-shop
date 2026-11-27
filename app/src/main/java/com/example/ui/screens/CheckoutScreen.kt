package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Order
import com.example.data.model.PaymentMethod
import com.example.data.model.StarterCatalog
import com.example.ui.localization.SkStrings
import com.example.ui.viewmodel.ShopUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    state: ShopUiState,
    strings: SkStrings,
    onBack: () -> Unit,
    onPlaceOrder: (
        name: String,
        phone: String,
        district: String,
        thana: String,
        address: String,
        method: PaymentMethod,
        notes: String?,
        onSuccess: (Order) -> Unit
    ) -> Unit,
    onOrderCreated: (Order) -> Unit
) {
    BackHandler(onBack = onBack)

    val checkoutItems = state.buyNowItems ?: state.cart
    val profile = state.userProfile

    var fullName by remember(profile?.uid) {
        mutableStateOf(profile?.displayName?.takeIf { it.isNotBlank() } ?: "")
    }
    var phone by remember(profile?.uid) {
        mutableStateOf(profile?.phone ?: "")
    }
    var district by remember(profile?.uid) {
        mutableStateOf(profile?.district?.takeIf { it.isNotBlank() } ?: "Dhaka")
    }
    var thana by remember(profile?.uid) {
        mutableStateOf(profile?.thana ?: "")
    }
    var address by remember(profile?.uid) {
        mutableStateOf(profile?.address ?: "")
    }
    var notes by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.COD) }
    var districtMenuExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val subtotal = checkoutItems.sumOf { it.lineTotal }
    val baseFee = if (district.equals("Dhaka", ignoreCase = true)) {
        state.storeSettings.dhakaDeliveryFee
    } else {
        state.storeSettings.outsideDhakaFee
    }
    val deliveryFee = if (subtotal >= state.storeSettings.freeDeliveryThreshold && state.storeSettings.freeDeliveryThreshold > 0) {
        0L
    } else baseFee
    val total = subtotal + deliveryFee

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.checkoutTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("checkout_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(strings.deliveryInfo, style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; validationError = null },
                label = { Text(strings.fullName) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_name_input")
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it; validationError = null },
                label = { Text(strings.phoneNumber) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_phone_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = district,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.districtLabel) },
                        trailingIcon = {
                            IconButton(onClick = { districtMenuExpanded = true }) {
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Select district")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { districtMenuExpanded = true }
                    )
                    DropdownMenu(
                        expanded = districtMenuExpanded,
                        onDismissRequest = { districtMenuExpanded = false }
                    ) {
                        StarterCatalog.districts.forEach { d ->
                            DropdownMenuItem(
                                text = { Text(d) },
                                onClick = {
                                    district = d
                                    districtMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = thana,
                    onValueChange = { thana = it },
                    label = { Text(strings.thanaLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = address,
                onValueChange = { address = it; validationError = null },
                label = { Text(strings.streetAddressLabel) },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_address_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(strings.t("Delivery Note (Optional)", "ডেলিভারি নোট (ঐচ্ছিক)")) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(4.dp))
            Text(strings.paymentMethodTitle, style = MaterialTheme.typography.titleMedium)

            PaymentOptionCard(
                selected = paymentMethod == PaymentMethod.COD,
                title = strings.codTitle,
                subtitle = strings.codSubtitle,
                icon = Icons.Rounded.LocalShipping,
                onClick = { paymentMethod = PaymentMethod.COD },
                modifier = Modifier.testTag("payment_option_cod")
            )

            PaymentOptionCard(
                selected = paymentMethod == PaymentMethod.DEMO,
                title = strings.demoPayTitle,
                subtitle = strings.demoPaySubtitle,
                icon = Icons.Rounded.AccountBalanceWallet,
                onClick = { paymentMethod = PaymentMethod.DEMO },
                modifier = Modifier.testTag("payment_option_demo")
            )

            // Order Summary Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.t("Order Summary (${checkoutItems.size} items)", "অর্ডার বিবরণ (${checkoutItems.size}টি পণ্য)"),
                        style = MaterialTheme.typography.titleSmall
                    )
                    checkoutItems.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${item.productName} (${item.size}) x${item.quantity}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = SkStrings.formatTaka(item.lineTotal),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SummaryLine(strings.subtotalLabel, SkStrings.formatTaka(subtotal))
                    SummaryLine(
                        strings.deliveryFeeLabel,
                        if (deliveryFee == 0L) strings.freeLabel else SkStrings.formatTaka(deliveryFee)
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.totalPayable, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = SkStrings.formatTaka(total),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            validationError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val cleanPhone = phone.filter { it.isDigit() || it == '+' }
                    when {
                        fullName.trim().length < 2 ->
                            validationError = strings.t("Please enter your full name.", "অনুগ্রহ করে আপনার পূর্ণ নাম লিখুন।")
                        cleanPhone.length < 10 ->
                            validationError = strings.t("Please enter a valid Bangladesh mobile number.", "সঠিক মোবাইল নম্বর লিখুন (যেমন 017XXXXXXXX)।")
                        address.trim().length < 5 ->
                            validationError = strings.t("Please enter your full delivery address.", "বিস্তারিত ডেলিভারি ঠিকানা লিখুন।")
                        checkoutItems.isEmpty() ->
                            validationError = strings.emptyBagTitle
                        else -> {
                            onPlaceOrder(
                                fullName.trim(),
                                phone.trim(),
                                district,
                                thana.trim(),
                                address.trim(),
                                paymentMethod,
                                notes.trim().ifBlank { null },
                                onOrderCreated
                            )
                        }
                    }
                },
                enabled = !state.isBusy && checkoutItems.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("checkout_place_order_button")
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                } else {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = "${strings.placeOrderBtn} • ${SkStrings.formatTaka(total)}",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PaymentOptionCard(
    selected: Boolean,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
