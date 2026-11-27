const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { defineSecret } = require("firebase-functions/params");
const admin = require("firebase-admin");
const nodemailer = require("nodemailer");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-skshop-e6998008-b8ce-4118-9869-324b71e21ce1";
const ADMIN_EMAIL = "jobayedshikder2@gmail.com";

// Configure securely via: firebase functions:secrets:set <SECRET_NAME>
const SMTP_USER = defineSecret("SMTP_USER");
const SMTP_PASS = defineSecret("SMTP_PASS");

function getDb() {
  return admin.firestore().databaseId === DATABASE_ID
    ? admin.firestore()
    : require("firebase-admin/firestore").getFirestore(DATABASE_ID);
}

/**
 * Triggered automatically whenever a new order is placed in Firestore.
 * - Deduplicates using deterministic doc id notif_{orderId}
 * - Sends FCM multicast push to all registered Admin tokens (works even when app is closed)
 * - Sends Email alert to Admin via Nodemailer + Gmail SMTP
 */
exports.onOrderCreatedNotifyAdmin = onDocumentCreated(
  {
    document: "orders/{orderId}",
    database: DATABASE_ID,
    secrets: [SMTP_USER, SMTP_PASS],
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const orderId = event.params.orderId;
    const order = snap.data();
    if (!order || !order.orderNumber || typeof order.totalAmount !== "number") {
      console.warn("Invalid order payload skipped:", orderId);
      return;
    }

    const db = getDb();
    const notifRef = db.collection("notifications").doc(`notif_${orderId}`);
    const notifSnap = await notifRef.get();

    // Prevent duplicate triggers if already dispatched
    if (notifSnap.exists && notifSnap.data()?.pushStatus === "SENT") {
      console.log(`Duplicate trigger prevented for ${orderId}`);
      return;
    }

    const itemsSummary = (order.items || [])
      .map((i) => `${i.productName} (${i.size}) x${i.quantity}`)
      .join(", ");

    const messageText = `Customer: ${order.customerName} (${order.customerPhone}) • Items: ${itemsSummary} • Total: ৳${order.totalAmount} • Address: ${order.deliveryAddress}, ${order.district}`;

    // 1. Ensure notification record exists in Firestore
    await notifRef.set(
      {
        recipientUserId: "admin",
        orderId,
        orderNumber: order.orderNumber,
        type: "ADMIN_ORDER",
        title: `New Order ${order.orderNumber}`,
        message: messageText,
        deliveryStatus: "DISPATCHED",
        readFlag: false,
        customerName: order.customerName,
        totalAmount: order.totalAmount,
        orderStatus: order.orderStatus || "PENDING",
        createdAt: order.createdAt || admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    // 2. Send FCM push notification to all Admin devices
    let pushStatus = "NO_TOKENS";
    const adminTokensSnap = await db.collection("fcm_tokens").where("role", "==", "admin").get();
    const adminTokens = adminTokensSnap.docs.map((d) => d.data().token).filter(Boolean);

    if (adminTokens.length > 0) {
      const fcmResponse = await admin.messaging().sendEachForMulticast({
        tokens: adminTokens,
        notification: {
          title: `New SK Shop Order ${order.orderNumber} (৳${order.totalAmount})`,
          body: `${order.customerName} placed an order • ${itemsSummary}`,
        },
        data: {
          type: "ADMIN_NEW_ORDER",
          orderId,
          orderNumber: order.orderNumber,
          customerName: String(order.customerName || ""),
          totalAmount: String(order.totalAmount || 0),
          notificationId: `notif_${orderId}`,
        },
        android: {
          priority: "high",
          notification: {
            channelId: "sk_shop_seller_orders",
            sound: "default",
          },
        },
      });
      pushStatus = fcmResponse.successCount > 0 ? "SENT" : "FAILED";
    }

    // 3. Send Admin Email Notification via Nodemailer + Gmail SMTP
    let emailStatus = "SKIPPED";
    const smtpUser = SMTP_USER.value();
    const smtpPass = SMTP_PASS.value();
    if (smtpUser && smtpPass) {
      try {
        const transporter = nodemailer.createTransport({
          service: "gmail",
          auth: { user: smtpUser, pass: smtpPass },
        });
        await transporter.sendMail({
          from: `"SK Shop Orders" <${smtpUser}>`,
          to: ADMIN_EMAIL,
          subject: `🛍️ New SK Shop Order ${order.orderNumber} — ৳${order.totalAmount}`,
          text: [
            `New Order Received on SK Shop`,
            `Order ID: ${order.orderNumber}`,
            `Customer: ${order.customerName}`,
            `Phone: ${order.customerPhone}`,
            `Total: ৳${order.totalAmount} (${order.paymentMethod}/${order.paymentStatus})`,
            `Items: ${itemsSummary}`,
            `Address: ${order.deliveryAddress}, ${order.thana || ""}, ${order.district}`,
          ].join("\n"),
        });
        emailStatus = "SENT";
      } catch (err) {
        console.error("Admin email failed:", err);
        emailStatus = "FAILED";
      }
    }

    await notifRef.set({ pushStatus, emailStatus }, { merge: true });
  }
);

/**
 * Sends customer order status notifications when orderStatus transitions to
 * CONFIRMED, PROCESSING, SHIPPED, DELIVERED, or CANCELLED.
 */
exports.onOrderStatusUpdatedNotifyCustomer = onDocumentUpdated(
  {
    document: "orders/{orderId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!before || !after || before.orderStatus === after.orderStatus) return;

    const tracked = ["CONFIRMED", "PROCESSING", "SHIPPED", "DELIVERED", "CANCELLED"];
    if (!tracked.includes(after.orderStatus)) return;

    const orderId = event.params.orderId;
    const db = getDb();
    const notifId = `cust_${orderId}_${after.orderStatus}`;
    const notifRef = db.collection("notifications").doc(notifId);

    // Prevent duplicate customer notification for the same status transition
    const existing = await notifRef.get();
    if (existing.exists && existing.data()?.pushStatus === "SENT") return;

    const title = `Order ${after.orderNumber}: ${after.orderStatus}`;
    const body = `Your SK Shop order ${after.orderNumber} (৳${after.totalAmount}) is now ${after.orderStatus}.`;

    await notifRef.set(
      {
        recipientUserId: after.userId,
        orderId,
        orderNumber: after.orderNumber,
        type: "ORDER_STATUS",
        title,
        message: body,
        deliveryStatus: "DISPATCHED",
        readFlag: false,
        customerName: after.customerName || "",
        totalAmount: after.totalAmount || 0,
        orderStatus: after.orderStatus,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    const userTokensSnap = await db
      .collection("fcm_tokens")
      .where("userId", "==", after.userId)
      .get();
    const tokens = userTokensSnap.docs.map((d) => d.data().token).filter(Boolean);

    if (tokens.length > 0) {
      await admin.messaging().sendEachForMulticast({
        tokens,
        notification: { title, body },
        data: {
          type: "ORDER_STATUS",
          orderId,
          orderNumber: after.orderNumber,
          orderStatus: after.orderStatus,
          notificationId: notifId,
        },
        android: {
          priority: "high",
          notification: {
            channelId: "sk_shop_customer_orders",
            sound: "default",
          },
        },
      });
      await notifRef.set({ pushStatus: "SENT" }, { merge: true });
    }
  }
);
