package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.StarterCatalog
import com.example.data.model.StoreSettings
import com.example.ui.components.OrderStatusBadge
import com.example.ui.components.ProductImage
import com.example.ui.localization.SkStrings
import com.example.ui.theme.SkError
import com.example.ui.theme.SkOrangeContainer
import com.example.ui.theme.SkWarning
import com.example.ui.viewmodel.ShopUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    state: ShopUiState,
    strings: SkStrings,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onSeedCatalog: () -> Unit,
    onSaveProduct: (Product) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onUpdateOrderStatus: (Order, OrderStatus, PaymentStatus, String?) -> Unit,
    onMarkNotifRead: (String) -> Unit,
    onMarkAllNotifRead: () -> Unit,
    onDeleteNotif: (String) -> Unit,
    onTestAlertSound: () -> Unit,
    onSaveSettings: (StoreSettings) -> Unit,
    buildExportReport: () -> String
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    if (!state.isAdmin) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Admin") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Access Denied: Admin RBAC authorization required.",
                    style = MaterialTheme.typography.titleMedium,
                    color = SkError
                )
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    LaunchedEffect(initialTab) {
        selectedTab = initialTab.coerceIn(0, 4)
    }

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showAddProduct by remember { mutableStateOf(false) }
    var editingOrder by remember { mutableStateOf<Order?>(null) }

    val orders = state.allOrders
    val totalRevenue = orders.filter { it.parsedOrderStatus != OrderStatus.CANCELLED }.sumOf { it.totalAmount }
    val pendingCount = orders.count { it.parsedOrderStatus == OrderStatus.PENDING }
    val deliveredCount = orders.count { it.parsedOrderStatus == OrderStatus.DELIVERED }
    val lowStockCount = state.products.count { it.stock <= 5 }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.adminPortal) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("admin_topbar_alerts_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Seller Notification Center",
                            tint = if (state.unreadAdminNotifCount > 0) SkOrangeContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedTab == 3) {
                FloatingActionButton(
                    onClick = { showAddProduct = true },
                    modifier = Modifier.testTag("admin_add_product_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add product")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Overview") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Alerts")
                            if (state.unreadAdminNotifCount > 0) {
                                Badge(containerColor = SkOrangeContainer, contentColor = Color.White) {
                                    Text(state.unreadAdminNotifCount.toString())
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("admin_tab_alerts")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Orders (${orders.size})") }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Products") }
                )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    text = { Text("Config") }
                )
            }

            when (selectedTab) {
                0 -> AdminOverviewTab(
                    totalRevenue = totalRevenue,
                    ordersCount = orders.size,
                    pendingCount = pendingCount,
                    deliveredCount = deliveredCount,
                    unreadAlertsCount = state.unreadAdminNotifCount,
                    lowStockCount = lowStockCount,
                    isCloudCatalogSeeded = state.isCloudCatalogSeeded,
                    onOpenAlerts = { selectedTab = 1 },
                    onSeedCatalog = onSeedCatalog,
                    onExportReport = {
                        val report = buildExportReport()
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "SK Shop Order Report")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, "Export Order Report"))
                        }
                    }
                )

                1 -> AdminNotificationCenterTab(
                    state = state,
                    strings = strings,
                    onMarkRead = onMarkNotifRead,
                    onMarkAllRead = onMarkAllNotifRead,
                    onDeleteNotification = onDeleteNotif,
                    onViewOrderDetails = { linkedOrder, notif ->
                        if (linkedOrder != null) {
                            editingOrder = linkedOrder
                        } else {
                            val fallback = orders.firstOrNull { it.id == notif.orderId }
                            if (fallback != null) editingOrder = fallback else selectedTab = 2
                        }
                    },
                    onTestAlertSound = onTestAlertSound
                )

                2 -> AdminOrdersTab(
                    orders = orders,
                    strings = strings,
                    onManageOrder = { editingOrder = it }
                )

                3 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.products, key = { it.id }) { prod ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProductImage(
                                    imageKey = prod.galleryImages.first(),
                                    contentDescription = prod.title,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${SkStrings.formatTaka(prod.price)} • Stock: ${prod.stock}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (prod.stock <= 5) SkWarning else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { editingProduct = prod }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                                }
                                IconButton(onClick = { onDeleteProduct(prod.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = SkError)
                                }
                            }
                        }
                    }
                }

                4 -> AdminStoreConfigTab(
                    cfg = state.storeSettings,
                    strings = strings,
                    onSaveSettings = onSaveSettings
                )
            }
        }
    }

    if (showAddProduct || editingProduct != null) {
        AdminProductDialog(
            initialProduct = editingProduct,
            strings = strings,
            onDismiss = {
                showAddProduct = false
                editingProduct = null
            },
            onSave = { updated ->
                onSaveProduct(updated)
                showAddProduct = false
                editingProduct = null
            }
        )
    }

    editingOrder?.let { target ->
        AdminOrderManageDialog(
            order = target,
            strings = strings,
            onDismiss = { editingOrder = null },
            onSave = { status, payment, note ->
                onUpdateOrderStatus(target, status, payment, note)
                editingOrder = null
            }
        )
    }
}

@Composable
private fun AdminOverviewTab(
    totalRevenue: Long,
    ordersCount: Int,
    pendingCount: Int,
    deliveredCount: Int,
    unreadAlertsCount: Int,
    lowStockCount: Int,
    isCloudCatalogSeeded: Boolean,
    onOpenAlerts: () -> Unit,
    onSeedCatalog: () -> Unit,
    onExportReport: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (unreadAlertsCount > 0) {
            Surface(
                color = SkOrangeContainer.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = SkOrangeContainer)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "$unreadAlertsCount unread seller order alert(s)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(onClick = onOpenAlerts) { Text("View Alerts") }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KpiCard("Revenue", SkStrings.formatTaka(totalRevenue), Modifier.weight(1f))
            KpiCard("Orders", ordersCount.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KpiCard("Pending", pendingCount.toString(), Modifier.weight(1f))
            KpiCard("Delivered", deliveredCount.toString(), Modifier.weight(1f))
        }
        if (lowStockCount > 0) {
            Surface(
                color = SkWarning.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = SkWarning)
                    Spacer(Modifier.width(10.dp))
                    Text("$lowStockCount product(s) have low stock (<= 5 units).")
                }
            }
        }
        Button(
            onClick = onSeedCatalog,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_sync_catalog_btn")
        ) {
            Icon(Icons.Rounded.CloudUpload, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (isCloudCatalogSeeded) "Cloud Catalog Synced" else "Publish Starter Catalog to Firestore")
        }
        OutlinedButton(
            onClick = onExportReport,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_export_report_btn")
        ) {
            Icon(Icons.Rounded.Share, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Export Order Report")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOrdersTab(
    orders: List<Order>,
    strings: SkStrings,
    onManageOrder: (Order) -> Unit
) {
    var statusFilter by remember { mutableStateOf<OrderStatus?>(null) }
    val filteredOrders = if (statusFilter == null) orders else orders.filter { it.parsedOrderStatus == statusFilter }

    Column(modifier = Modifier.fillMaxSize()) {
        FlowRow(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("All") })
            OrderStatus.entries.forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { statusFilter = st },
                    label = { Text(st.wireValue) }
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filteredOrders, key = { it.id }) { order ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(order.orderNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OrderStatusBadge(status = order.parsedOrderStatus, strings = strings)
                        }
                        Text("${order.customerName} • ${order.customerPhone} • ${order.district}", style = MaterialTheme.typography.bodySmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${SkStrings.formatTaka(order.totalAmount)} (${order.paymentMethod}/${order.paymentStatus})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedButton(onClick = { onManageOrder(order) }) {
                                Text("Details & Manage")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOrderManageDialog(
    order: Order,
    strings: SkStrings,
    onDismiss: () -> Unit,
    onSave: (OrderStatus, PaymentStatus, String?) -> Unit
) {
    var nextStatus by remember(order.id) { mutableStateOf(order.parsedOrderStatus) }
    var nextPayment by remember(order.id) { mutableStateOf(order.parsedPaymentStatus) }
    var note by remember(order.id) { mutableStateOf(order.trackingNote ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Order ${order.orderNumber}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${order.customerName} • ${order.customerPhone}", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${order.deliveryAddress}, ${order.thana}, ${order.district}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider()
                order.items.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${item.productName} (${item.size}) x${item.quantity}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(SkStrings.formatTaka(item.lineTotal), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Text(
                    "Total: ${SkStrings.formatTaka(order.totalAmount)} (Delivery ৳${order.deliveryFee})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                HorizontalDivider()
                Text("Order Status", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OrderStatus.entries.forEach { st ->
                        FilterChip(
                            selected = nextStatus == st,
                            onClick = { nextStatus = st },
                            label = { Text(st.wireValue, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Payment Status", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentStatus.entries.forEach { ps ->
                        FilterChip(
                            selected = nextPayment == ps,
                            onClick = { nextPayment = ps },
                            label = { Text(ps.wireValue, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Tracking / Courier Note") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(nextStatus, nextPayment, note.trim().ifBlank { null }) }) {
                Text(strings.saveChanges)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun AdminStoreConfigTab(
    cfg: StoreSettings,
    strings: SkStrings,
    onSaveSettings: (StoreSettings) -> Unit
) {
    var supportEmail by remember(cfg.supportEmail) { mutableStateOf(cfg.supportEmail) }
    var whatsappNumber by remember(cfg.whatsappNumber) { mutableStateOf(cfg.whatsappNumber) }
    var heroTitle by remember(cfg.heroTitle) { mutableStateOf(cfg.heroTitle) }
    var announcement by remember(cfg.announcement) { mutableStateOf(cfg.announcement) }
    var dhakaFee by remember(cfg.dhakaDeliveryFee) { mutableStateOf(cfg.dhakaDeliveryFee.toString()) }
    var outsideFee by remember(cfg.outsideDhakaFee) { mutableStateOf(cfg.outsideDhakaFee.toString()) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Seller Channels & Storefront Configuration", style = MaterialTheme.typography.titleMedium)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Admin Email Alerts (Nodemailer): ${StarterCatalog.ADMIN_EMAIL}", style = MaterialTheme.typography.bodySmall)
                Text("WhatsApp Support Line: ${cfg.whatsappNumber.ifBlank { StarterCatalog.SUPPORT_WHATSAPP }}", style = MaterialTheme.typography.bodySmall)
                Text("Push Channel: Firebase Cloud Messaging (FCM)", style = MaterialTheme.typography.bodySmall)
            }
        }
        OutlinedTextField(value = supportEmail, onValueChange = { supportEmail = it }, label = { Text("Support Email") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = whatsappNumber, onValueChange = { whatsappNumber = it }, label = { Text("WhatsApp Support Number") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = heroTitle, onValueChange = { heroTitle = it }, label = { Text("Hero Title") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Announcement Banner") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = dhakaFee, onValueChange = { dhakaFee = it }, label = { Text("Dhaka Fee ৳") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = outsideFee, onValueChange = { outsideFee = it }, label = { Text("Outside Dhaka ৳") }, modifier = Modifier.weight(1f))
        }
        Button(
            onClick = {
                onSaveSettings(
                    cfg.copy(
                        supportEmail = supportEmail.trim().ifBlank { StarterCatalog.ADMIN_EMAIL },
                        whatsappNumber = whatsappNumber.trim().ifBlank { StarterCatalog.SUPPORT_WHATSAPP },
                        heroTitle = heroTitle.trim().ifBlank { cfg.heroTitle },
                        announcement = announcement.trim().ifBlank { cfg.announcement },
                        dhakaDeliveryFee = dhakaFee.toLongOrNull() ?: 60L,
                        outsideDhakaFee = outsideFee.toLongOrNull() ?: 120L
                    )
                )
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text(strings.saveChanges)
        }
    }
}

@Composable
private fun KpiCard(title: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
        }
    }
}
