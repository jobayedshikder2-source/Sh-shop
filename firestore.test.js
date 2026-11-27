const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const { createRequire } = require('node:module');

const globalReq = createRequire('/usr/local/lib/node_modules/@firebase/rules-unit-testing/package.json');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing');
const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  collection,
  getDocs,
  query,
  where,
  serverTimestamp,
  runTransaction,
} = globalReq('firebase/firestore');

const PROJECT_ID = 'gen-lang-client-0466845126';
const DATABASE_ID = 'ai-studio-android-skshop-e6998008-b8ce-4118-9869-324b71e21ce1';
const ADMIN_EMAIL = 'jobayedshikder2@gmail.com';

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync('firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

function adminCtx() {
  return testEnv.authenticatedContext('admin-uid', {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function customerCtx(uid = 'cust-1', email = 'rahim@example.com') {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  });
}

function dbFor(ctx) {
  return ctx.firestore(DATABASE_ID);
}

test('unauthenticated users cannot read or write any collection', async () => {
  const unauthDb = dbFor(testEnv.unauthenticatedContext());
  await assertFails(getDocs(collection(unauthDb, 'products')));
  await assertFails(getDoc(doc(unauthDb, 'settings', 'store_config')));
  await assertFails(
    setDoc(doc(unauthDb, 'users', 'anon'), {
      uid: 'anon',
      displayName: 'Anon',
      email: '',
      role: 'customer',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test('user profile creation enforces owner, non-escalation, and immutable createdAt', async () => {
  await testEnv.clearFirestore();
  const c1Db = dbFor(customerCtx('cust-1'));
  const c2Db = dbFor(customerCtx('cust-2', 'karim@example.com'));

  await assertSucceeds(
    setDoc(doc(c1Db, 'users', 'cust-1'), {
      uid: 'cust-1',
      displayName: 'Rahim Uddin',
      email: 'rahim@example.com',
      role: 'customer',
      phone: '01711000000',
      district: 'Dhaka',
      preferredLanguage: 'en',
      darkMode: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Customer cannot self-escalate to admin
  await assertFails(
    setDoc(doc(c2Db, 'users', 'cust-2'), {
      uid: 'cust-2',
      displayName: 'Karim',
      email: 'karim@example.com',
      role: 'admin',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Customer cannot read or list another user profile
  await assertFails(getDoc(doc(c2Db, 'users', 'cust-1')));
  await assertFails(getDocs(collection(c1Db, 'users')));

  // Customer can update own phone/address without modifying role
  await assertSucceeds(
    updateDoc(doc(c1Db, 'users', 'cust-1'), {
      phone: '01811000000',
      district: 'Chattogram',
      updatedAt: serverTimestamp(),
    })
  );

  // Customer cannot escalate own role on update
  await assertFails(
    updateDoc(doc(c1Db, 'users', 'cust-1'), {
      role: 'admin',
      updatedAt: serverTimestamp(),
    })
  );
});

test('user cart and wishlist subcollections are strictly owner-scoped', async () => {
  await testEnv.clearFirestore();
  const c1Db = dbFor(customerCtx('cust-1'));
  const c2Db = dbFor(customerCtx('cust-2', 'karim@example.com'));

  await assertSucceeds(
    setDoc(doc(c1Db, 'users', 'cust-1', 'cart', 'prod-1_XL'), {
      productId: 'prod-1',
      productName: 'Premium Navy Panjabi',
      productNameBn: 'প্রিমিয়াম নেভি পাঞ্জাবি',
      unitPrice: 1450,
      size: 'XL',
      quantity: 2,
      imageKey: 'drawable:product_panjabi_navy',
      addedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(getDocs(collection(c1Db, 'users', 'cust-1', 'cart')));
  await assertFails(getDocs(collection(c2Db, 'users', 'cust-1', 'cart')));

  await assertSucceeds(
    setDoc(doc(c1Db, 'users', 'cust-1', 'wishlist', 'prod-1'), {
      productId: 'prod-1',
      productName: 'Premium Navy Panjabi',
      productNameBn: 'প্রিমিয়াম নেভি পাঞ্জাবি',
      price: 1450,
      originalPrice: 1850,
      imageKey: 'drawable:product_panjabi_navy',
      category: 'Men',
      addedAt: serverTimestamp(),
    })
  );

  await assertFails(deleteDoc(doc(c2Db, 'users', 'cust-1', 'wishlist', 'prod-1')));
});

test('products can be managed only by admin and stock decremented atomically on order', async () => {
  await testEnv.clearFirestore();
  const aDb = dbFor(adminCtx());
  const c1Db = dbFor(customerCtx('cust-1'));

  const prodPayload = {
    title: 'Premium Navy Panjabi',
    name: 'Premium Navy Panjabi',
    nameBn: 'প্রিমিয়াম নেভি পাঞ্জাবি',
    category: 'Men',
    brand: 'SK Signature',
    price: 1450,
    originalPrice: 1850,
    stock: 15,
    sizes: ['M', 'L', 'XL'],
    image: 'drawable:product_panjabi_navy',
    images: ['drawable:product_panjabi_navy'],
    rating: 4.8,
    reviewCount: 42,
    description: 'Pure Dhaka cotton panjabi.',
    descriptionBn: 'খাঁটি ঢাকাই কটন পাঞ্জাবি।',
    active: true,
    featured: true,
    flashSale: false,
    badge: 'NEW',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  // Non-admin cannot create product
  await assertFails(setDoc(doc(c1Db, 'products', 'prod-1'), prodPayload));

  // Admin can create product
  await assertSucceeds(setDoc(doc(aDb, 'products', 'prod-1'), prodPayload));

  // Customer can read products
  await assertSucceeds(getDocs(collection(c1Db, 'products')));

  // Customer cannot tamper with product price
  await assertFails(
    updateDoc(doc(c1Db, 'products', 'prod-1'), {
      price: 1,
      updatedAt: serverTimestamp(),
    })
  );

  // Customer cannot increase product stock
  await assertFails(
    updateDoc(doc(c1Db, 'products', 'prod-1'), {
      stock: 50,
      updatedAt: serverTimestamp(),
    })
  );

  // Customer can atomically decrement stock in an order transaction
  await assertSucceeds(
    runTransaction(c1Db, async (tx) => {
      const pRef = doc(c1Db, 'products', 'prod-1');
      const snap = await tx.get(pRef);
      const nextStock = snap.data().stock - 2;
      tx.update(pRef, {
        stock: nextStock,
        updatedAt: serverTimestamp(),
      });
      tx.set(doc(c1Db, 'orders', 'order-101'), {
        orderNumber: '#SK101',
        userId: 'cust-1',
        customerName: 'Rahim Uddin',
        customerPhone: '01711000000',
        district: 'Dhaka',
        thana: 'Dhanmondi',
        deliveryAddress: 'House 12, Road 5, Dhanmondi',
        items: [
          {
            productId: 'prod-1',
            productName: 'Premium Navy Panjabi',
            size: 'XL',
            quantity: 2,
            unitPrice: 1450,
            lineTotal: 2900,
          },
        ],
        subtotal: 2900,
        deliveryFee: 60,
        discountAmount: 0,
        totalAmount: 2960,
        paymentMethod: 'COD',
        paymentStatus: 'UNPAID',
        orderStatus: 'PENDING',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    })
  );

  const updatedSnap = await getDoc(doc(c1Db, 'products', 'prod-1'));
  assert.equal(updatedSnap.data().stock, 13);
});

test('orders enforce price integrity, ownership queries, cancellation, and admin RBAC', async () => {
  await testEnv.clearFirestore();
  const aDb = dbFor(adminCtx());
  const c1Db = dbFor(customerCtx('cust-1'));
  const c2Db = dbFor(customerCtx('cust-2', 'karim@example.com'));

  const validOrder = {
    orderNumber: '#SK202',
    userId: 'cust-1',
    customerName: 'Rahim Uddin',
    customerPhone: '01711000000',
    district: 'Dhaka',
    thana: 'Mirpur',
    deliveryAddress: 'Block C, Mirpur 10',
    items: [
      {
        productId: 'prod-1',
        productName: 'Emerald Kurti',
        size: 'M',
        quantity: 1,
        unitPrice: 1200,
        lineTotal: 1200,
      },
    ],
    subtotal: 1200,
    deliveryFee: 60,
    discountAmount: 0,
    totalAmount: 1260,
    paymentMethod: 'DEMO',
    paymentStatus: 'DEMO_PAID',
    orderStatus: 'PENDING',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  await assertSucceeds(setDoc(doc(c1Db, 'orders', 'order-202'), validOrder));

  // Cannot tamper with totalAmount mismatch
  await assertFails(
    setDoc(doc(c1Db, 'orders', 'order-bad-total'), {
      ...validOrder,
      totalAmount: 10,
    })
  );

  // Cannot use disallowed bKash paymentMethod
  await assertFails(
    setDoc(doc(c1Db, 'orders', 'order-bad-pay'), {
      ...validOrder,
      paymentMethod: 'BKASH',
    })
  );

  // Customer cannot create an order already marked CONFIRMED
  await assertFails(
    setDoc(doc(c1Db, 'orders', 'order-bad-status'), {
      ...validOrder,
      orderStatus: 'CONFIRMED',
    })
  );

  // Customer can query own orders via whereEqualTo
  await assertSucceeds(
    getDocs(query(collection(c1Db, 'orders'), where('userId', '==', 'cust-1')))
  );

  // Other customer cannot read or list cust-1 orders
  await assertFails(getDoc(doc(c2Db, 'orders', 'order-202')));
  await assertFails(getDocs(collection(c2Db, 'orders')));

  // Customer cannot mark own order CONFIRMED or DELIVERED
  await assertFails(
    updateDoc(doc(c1Db, 'orders', 'order-202'), {
      orderStatus: 'CONFIRMED',
      updatedAt: serverTimestamp(),
    })
  );

  // Customer can cancel own PENDING order
  await assertSucceeds(
    updateDoc(doc(c1Db, 'orders', 'order-202'), {
      orderStatus: 'CANCELLED',
      cancelledBy: 'customer',
      updatedAt: serverTimestamp(),
    })
  );

  // Admin can list all orders and update status
  await assertSucceeds(getDocs(collection(aDb, 'orders')));
  await assertSucceeds(
    updateDoc(doc(aDb, 'orders', 'order-202'), {
      orderStatus: 'CONFIRMED',
      paymentStatus: 'PAID',
      trackingNote: 'Dispatched via Steadfast Courier',
      updatedAt: serverTimestamp(),
    })
  );
});

test('notifications log admin order alerts cleanly and restrict reads', async () => {
  await testEnv.clearFirestore();
  const aDb = dbFor(adminCtx());
  const c1Db = dbFor(customerCtx('cust-1'));
  const c2Db = dbFor(customerCtx('cust-2', 'karim@example.com'));

  await assertSucceeds(
    setDoc(doc(c1Db, 'notifications', 'notif-1'), {
      recipientUserId: 'admin',
      orderId: 'order-101',
      orderNumber: '#SK101',
      type: 'ADMIN_ORDER',
      title: 'New Order #SK101',
      message: 'New order placed by Rahim Uddin for ৳2960',
      deliveryStatus: 'QUEUED',
      readFlag: false,
      customerName: 'Rahim Uddin',
      totalAmount: 2960,
      orderStatus: 'PENDING',
      emailStatus: 'QUEUED',
      pushStatus: 'QUEUED',
      createdAt: serverTimestamp(),
    })
  );

  // Non-admin cannot read admin notifications or delete notifications
  await assertFails(getDocs(collection(c2Db, 'notifications')));
  await assertFails(deleteDoc(doc(c1Db, 'notifications', 'notif-1')));

  // Admin can read, mark dispatched, and delete notification
  await assertSucceeds(getDocs(collection(aDb, 'notifications')));
  await assertSucceeds(
    updateDoc(doc(aDb, 'notifications', 'notif-1'), {
      deliveryStatus: 'DISPATCHED',
      readFlag: true,
    })
  );
  await assertSucceeds(deleteDoc(doc(aDb, 'notifications', 'notif-1')));
});

test('fcm_tokens enforce ownership and prevent customer admin-role spoofing', async () => {
  await testEnv.clearFirestore();
  const aDb = dbFor(adminCtx());
  const c1Db = dbFor(customerCtx('cust-1'));
  const c2Db = dbFor(customerCtx('cust-2', 'karim@example.com'));

  await assertSucceeds(
    setDoc(doc(c1Db, 'fcm_tokens', 'cust-1_tok'), {
      userId: 'cust-1',
      token: 'fcm-device-token-abc',
      role: 'customer',
      platform: 'android',
      updatedAt: serverTimestamp(),
    })
  );

  // Customer cannot register an admin role token
  await assertFails(
    setDoc(doc(c1Db, 'fcm_tokens', 'cust-1_fake_admin'), {
      userId: 'cust-1',
      token: 'fcm-device-token-xyz',
      role: 'admin',
      platform: 'android',
      updatedAt: serverTimestamp(),
    })
  );

  // Other customer cannot read cust-1 token
  await assertFails(getDoc(doc(c2Db, 'fcm_tokens', 'cust-1_tok')));

  // Admin can register admin role token and query tokens
  await assertSucceeds(
    setDoc(doc(aDb, 'fcm_tokens', 'admin_tok'), {
      userId: 'admin-uid',
      token: 'fcm-admin-token-123',
      role: 'admin',
      platform: 'android',
      updatedAt: serverTimestamp(),
    })
  );
  await assertSucceeds(getDocs(collection(aDb, 'fcm_tokens')));
});

test('store settings allow admin updates with WhatsApp support number and block non-admins', async () => {
  await testEnv.clearFirestore();
  const aDb = dbFor(adminCtx());
  const c1Db = dbFor(customerCtx('cust-1'));

  const cfg = {
    storeName: 'SK Shop',
    supportEmail: ADMIN_EMAIL,
    whatsappNumber: '01931806697',
    heroTitle: 'Eid Collection',
    heroTitleBn: 'ঈদ কালেকশন',
    heroSubtitle: 'Delivered nationwide',
    heroSubtitleBn: 'সারাদেশে ডেলিভারি',
    announcement: 'Free Delivery above ৳3,000',
    announcementBn: '৳৩,০০০+ অর্ডারে ফ্রি ডেলিভারি',
    dhakaDeliveryFee: 60,
    outsideDhakaFee: 120,
    freeDeliveryThreshold: 3000,
    flashSaleActive: true,
    updatedAt: serverTimestamp(),
  };

  await assertFails(setDoc(doc(c1Db, 'settings', 'store_config'), cfg));
  await assertSucceeds(setDoc(doc(aDb, 'settings', 'store_config'), cfg));
  await assertSucceeds(getDoc(doc(c1Db, 'settings', 'store_config')));
});


