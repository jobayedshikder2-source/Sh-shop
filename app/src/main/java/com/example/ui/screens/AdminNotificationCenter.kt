package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationLog
import com.example.data.model.Order
import com.example.data.model.OrderStatus
import com.example.ui.components.OrderStatusBadge
import com.example.ui.localization.SkStrings
import com.example.ui.theme.SkError
import com.example.ui.theme.SkInfo
import com.example.ui.theme.SkOrangeContainer
import com.example.ui.theme.SkSuccess
import com.example.ui.viewmodel.ShopUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SellerNotifFilter(val tag: String, val labelEn: String, val labelBn: String) {
    ALL("all", "All", "সব"),
    UNREAD("unread", "New Orders", "নতুন অর্ডার"),
    PENDING("pending", "Pending", "অপেক্ষমাণ"),
    CONFIRMED("confirmed", "Confirmed", "নিশ্চিত"),
    PROCESSING("processing", "Processing", "প্রক্রিয়াধীন"),
    SHIPPED("shipped", "Shipped", "পাঠানো হয়েছে"),
    DELIVERED("delivered", "Delivered", "ডেলিভারি"),
    CANCELLED("cancelled", "Cancelled", "বাতিল")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminNotificationCenterTab(
    state: ShopUiState,
    strings: SkStrings,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onViewOrderDetails: (Order?, NotificationLog) -> Unit,
    onTestAlertSound: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(SellerNotifFilter.ALL) }
    val sellerNotifs = state.notifications.filter { it.type == "ADMIN_ORDER" }
    val orderById = remember(state.allOrders) { state.allOrders.associateBy { it.id } }

    fun liveStatusOf(notif: NotificationLog): OrderStatus {
        return orderById[notif.orderId]?.parsedOrderStatus
            ?: OrderStatus.fromWire(notif.orderStatus)
    }

    val filteredNotifs = remember(sellerNotifs, selectedFilter, orderById) {
        sellerNotifs.filter { notif ->
            val st = liveStatusOf(notif)
            when (selectedFilter) {
                SellerNotifFilter.ALL -> true
                SellerNotifFilter.UNREAD -> !notif.readFlag
                SellerNotifFilter.PENDING -> st == OrderStatus.PENDING
                SellerNotifFilter.CONFIRMED -> st == OrderStatus.CONFIRMED
                SellerNotifFilter.PROCESSING -> st == OrderStatus.PROCESSING
                SellerNotifFilter.SHIPPED -> st == OrderStatus.SHIPPED
                SellerNotifFilter.DELIVERED -> st == OrderStatus.DELIVERED
                SellerNotifFilter.CANCELLED -> st == OrderStatus.CANCELLED
            }
        }
    }

    val timeFormatter = remember { SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Daraz-style Seller Alert Header Strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            color = SkOrangeContainer.copy(alpha = 0.16f),
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = "Seller Alerts",
                                    tint = SkOrangeContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.t("Seller Notification Center", "সেলার নোটিফিকেশন সেন্টার"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.t(
                                    "${state.unreadAdminNotifCount} unread • ${sellerNotifs.size} total alerts",
                                    "${state.unreadAdminNotifCount}টি অপঠিত • মোট ${sellerNotifs.size}টি"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.unreadAdminNotifCount > 0) SkOrangeContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onTestAlertSound,
                            modifier = Modifier.testTag("admin_test_sound_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = "Test notification sound",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        TextButton(
                            onClick = onMarkAllRead,
                            enabled = sellerNotifs.any { !it.readFlag },
                            modifier = Modifier.testTag("admin_mark_all_read_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = strings.t("Mark all read", "সব পঠিত"),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Horizontal Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SellerNotifFilter.entries.forEach { filter ->
                        val count = sellerNotifs.count { n ->
                            val st = liveStatusOf(n)
                            when (filter) {
                                SellerNotifFilter.ALL -> true
                                SellerNotifFilter.UNREAD -> !n.readFlag
                                SellerNotifFilter.PENDING -> st == OrderStatus.PENDING
                                SellerNotifFilter.CONFIRMED -> st == OrderStatus.CONFIRMED
                                SellerNotifFilter.PROCESSING -> st == OrderStatus.PROCESSING
                                SellerNotifFilter.SHIPPED -> st == OrderStatus.SHIPPED
                                SellerNotifFilter.DELIVERED -> st == OrderStatus.DELIVERED
                                SellerNotifFilter.CANCELLED -> st == OrderStatus.CANCELLED
                            }
                        }
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = "${strings.t(filter.labelEn, filter.labelBn)} ($count)",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("notif_filter_${filter.tag}")
                        )
                    }
                }
            }
        }

        if (filteredNotifs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = strings.t(
                            "No seller alerts in this category yet.",
                            "এই ক্যাটাগরিতে এখনো কোনো অর্ডার অ্যালার্ট নেই।"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredNotifs, key = { it.id }) { notif ->
                    val linkedOrder = orderById[notif.orderId]
                    val liveStatus = linkedOrder?.parsedOrderStatus ?: OrderStatus.fromWire(notif.orderStatus)
                    val customerDisplay = linkedOrder?.customerName
                        ?: notif.customerName?.takeIf { it.isNotBlank() }
                        ?: "Customer"
                    val amountDisplay = linkedOrder?.totalAmount ?: notif.totalAmount ?: 0L
                    val orderTimeText = notif.createdAt?.toDate()?.let { timeFormatter.format(it) }
                        ?: linkedOrder?.createdAt?.toDate()?.let { timeFormatter.format(it) }
                        ?: timeFormatter.format(Date())

                    SellerNotificationCard(
                        notif = notif,
                        linkedOrder = linkedOrder,
                        liveStatus = liveStatus,
                        customerDisplay = customerDisplay,
                        amountDisplay = amountDisplay,
                        orderTimeText = orderTimeText,
                        strings = strings,
                        onMarkRead = { onMarkRead(notif.id) },
                        onDelete = { onDeleteNotification(notif.id) },
                        onViewOrderDetails = {
                            if (!notif.readFlag) onMarkRead(notif.id)
                            onViewOrderDetails(linkedOrder, notif)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SellerNotificationCard(
    notif: NotificationLog,
    linkedOrder: Order?,
    liveStatus: OrderStatus,
    customerDisplay: String,
    amountDisplay: Long,
    orderTimeText: String,
    strings: SkStrings,
    onMarkRead: () -> Unit,
    onDelete: () -> Unit,
    onViewOrderDetails: () -> Unit
) {
    val isUnread = !notif.readFlag
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isUnread) {
                SkOrangeContainer.copy(alpha = 0.08f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isUnread) 2.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onViewOrderDetails)
            .testTag("seller_notif_card_${notif.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(SkOrangeContainer)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = notif.orderNumber.ifBlank { notif.title },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = orderTimeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OrderStatusBadge(status = liveStatus, strings = strings)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = customerDisplay,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    val phoneOrArea = linkedOrder?.let { "${it.customerPhone} • ${it.district}" } ?: ""
                    if (phoneOrArea.isNotBlank()) {
                        Text(
                            text = phoneOrArea,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (amountDisplay > 0L) {
                    Text(
                        text = SkStrings.formatTaka(amountDisplay),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = notif.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            // Channel status chips (FCM Push & Email)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ChannelBadge(
                    label = "Push: ${notif.pushStatus ?: "QUEUED"}",
                    color = if (notif.pushStatus == "SENT") SkSuccess else SkInfo
                )
                ChannelBadge(
                    label = "Email: ${notif.emailStatus ?: "QUEUED"}",
                    color = if (notif.emailStatus == "SENT") SkSuccess else MaterialTheme.colorScheme.secondary
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onViewOrderDetails,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("notif_view_order_${notif.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.t("Order Details", "বিস্তারিত"), style = MaterialTheme.typography.labelMedium)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isUnread) {
                        IconButton(
                            onClick = onMarkRead,
                            modifier = Modifier.testTag("notif_mark_read_${notif.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MarkEmailRead,
                                contentDescription = "Mark as read",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("notif_delete_${notif.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete notification",
                            tint = SkError
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelBadge(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
