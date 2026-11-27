package com.example.notifications

import android.util.Log
import com.example.R
import com.example.data.model.FcmTokenRecord
import com.example.data.model.StarterCatalog
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class SkShopMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val dbId = getString(R.string.firestore_database_id)
        val isAdmin = user.isEmailVerified &&
            user.email?.equals(StarterCatalog.ADMIN_EMAIL, ignoreCase = true) == true
        val docId = "${user.uid}_${token.takeLast(12)}"
        val record = FcmTokenRecord(
            id = docId,
            userId = user.uid,
            token = token,
            role = if (isAdmin) "admin" else "customer",
            platform = "android"
        )
        FirebaseFirestore.getInstance(dbId)
            .collection("fcm_tokens")
            .document(docId)
            .set(record.toFirestoreMap())
            .addOnFailureListener { e ->
                Log.w("SkShopFCM", "Failed to save FCM token: ${e.message}")
            }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val type = data["type"] ?: ""
        val orderNumber = data["orderNumber"] ?: remoteMessage.notification?.title ?: "#SK"
        val customerName = data["customerName"] ?: "Customer"
        val totalAmount = data["totalAmount"]?.toLongOrNull() ?: 0L
        val key = data["notificationId"] ?: remoteMessage.messageId ?: orderNumber

        if (type == "ADMIN_NEW_ORDER") {
            NotificationHelper.showSellerOrderNotification(
                context = applicationContext,
                orderNumber = orderNumber,
                customerName = customerName,
                totalAmount = totalAmount,
                notificationKey = key
            )
        } else {
            val title = remoteMessage.notification?.title ?: data["title"] ?: "SK Shop Order Update"
            val body = remoteMessage.notification?.body ?: data["message"] ?: "Tap to view your order status."
            NotificationHelper.showCustomerOrderNotification(
                context = applicationContext,
                title = title,
                message = body,
                notificationKey = key
            )
        }
    }
}
