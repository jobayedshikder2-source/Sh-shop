package com.example.ui.localization

import com.example.data.model.AppLanguage
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import java.text.NumberFormat
import java.util.Locale

data class SkStrings(
    val language: AppLanguage
) {
    val isBn: Boolean get() = language == AppLanguage.BN

    fun t(en: String, bn: String): String = if (isBn) bn else en

    val brandName: String get() = "SK Shop"
    val brandTagline: String get() = t("Dhaka Fashion & Lifestyle", "ঢাকা ফ্যাশন ও লাইফস্টাইল")

    // Navigation tabs
    val navHome: String get() = t("Home", "হোম")
    val navShop: String get() = t("Catalog", "ক্যাটালগ")
    val navCart: String get() = t("Bag", "ব্যাগ")
    val navOrders: String get() = t("Orders", "অর্ডার")
    val navAccount: String get() = t("Account", "অ্যাকাউন্ট")
    val navAdmin: String get() = t("Admin", "অ্যাডমিন")

    // Auth Screen
    val authWelcomeTitle: String get() = t("Curated Bangladesh Fashion", "বাংলাদেশের সেরা ফ্যাশন কালেকশন")
    val authWelcomeSubtitle: String get() = t(
        "Sign in securely with Google to shop premium Panjabis, Kurtis, footwear & track orders with instant order notifications.",
        "প্রিমিয়াম পাঞ্জাবি, কুর্তি ও লাইফস্টাইল শপিং এবং তাৎক্ষণিক অর্ডার নোটিফিকেশনের জন্য গুগল দিয়ে নিরাপদে সাইন ইন করুন।"
    )
    val continueWithGoogle: String get() = t("Continue with Google", "গুগল দিয়ে চালিয়ে যান")
    val signingIn: String get() = t("Signing in...", "সাইন ইন হচ্ছে...")
    val googleProtectedBadge: String get() = t("Protected by Google Identity & Firebase RBAC", "গুগল আইডেন্টিটি ও ফায়ারবেস সুরক্ষিত")
    val fallbackAdminTitle: String get() = t("Admin Credentials & Fallback Access", "অ্যাডমিন অ্যাকাউন্ট ও ফলব্যাক অ্যাক্সেস")
    val fallbackAdminBtn: String get() = t("1-Click Fallback Admin Access", "১-ক্লিক ফলব্যাক অ্যাডমিন অ্যাক্সেস")
    val domainHelpTitle: String get() = t("Firebase Login & Domain Guidance", "ফায়ারবেস লগইন ও ডোমেইন নির্দেশিকা")
    val copySetupBtn: String get() = t("Copy Domains & SHA-1", "ডোমেইন ও SHA-1 কপি করুন")

    // Home
    val searchPlaceholder: String get() = t("Search Panjabi, Kurti, Sneakers...", "পাঞ্জাবি, কুর্তি, জুতা খুঁজুন...")
    val shopByCategory: String get() = t("Shop by Category", "ক্যাটাগরি অনুযায়ী কিনুন")
    val flashSales: String get() = t("Flash Deals", "ফ্ল্যাশ ডিল")
    val featuredCollection: String get() = t("Trending in Dhaka", "ট্রেন্ডিং কালেকশন")
    val viewAll: String get() = t("View All", "সব দেখুন")
    val shopNow: String get() = t("Shop Now", "এখনই কিনুন")
    val codAvailable: String get() = t("Cash on Delivery", "ক্যাশ অন ডেলিভারি")
    val fastDelivery: String get() = t("Dhaka 24h Express", "ঢাকায় ২৪ ঘণ্টায় ডেলিভারি")
    val easyReturns: String get() = t("7-Day Easy Return", "৭ দিনের সহজ রিটার্ন")
    val verifiedQuality: String get() = t("100% Authentic", "১০০% অরিজিনাল পণ্য")

    // Categories
    fun categoryLabel(slug: String): String = when (slug.lowercase()) {
        "all" -> t("All", "সব")
        "men" -> t("Men", "পুরুষ")
        "women" -> t("Women", "নারী")
        "footwear" -> t("Footwear", "জুতা")
        "accessories" -> t("Accessories", "অ্যাক্সেসরিজ")
        "kids" -> t("Kids", "শিশু")
        else -> slug
    }

    // Catalog & Filters
    val filterTitle: String get() = t("Filter & Sort", "ফিল্টার ও সর্ট")
    val sortBy: String get() = t("Sort By", "সাজান")
    val sortPopular: String get() = t("Featured", "জনপ্রিয়")
    val sortPriceLow: String get() = t("Price: Low to High", "দাম: কম থেকে বেশি")
    val sortPriceHigh: String get() = t("Price: High to Low", "দাম: বেশি থেকে কম")
    val sortRating: String get() = t("Top Rated", "সেরা রেটিং")
    val priceRange: String get() = t("Max Price", "সর্বোচ্চ মূল্য")
    val resetFilters: String get() = t("Reset", "রিসেট")
    val applyFilters: String get() = t("Apply", "প্রয়োগ করুন")
    val noProductsFound: String get() = t("No products match your filter.", "কোনো পণ্য পাওয়া যায়নি।")

    // Product Detail
    val selectSize: String get() = t("Select Size", "সাইজ নির্বাচন করুন")
    val sizeChart: String get() = t("Size Chart", "সাইজ চার্ট")
    val inStock: String get() = t("In Stock", "স্টকে আছে")
    val outOfStock: String get() = t("Out of Stock", "স্টক শেষ")
    val addToCart: String get() = t("Add to Bag", "ব্যাগে যোগ করুন")
    val buyNow: String get() = t("Buy Now", "এখনই কিনুন")
    val descriptionTitle: String get() = t("Fabric & Craftsmanship", "কাপড় ও বিবরণ")
    val deliveryEstimatorTitle: String get() = t("Delivery across Bangladesh", "সারাদেশে ডেলিভারি সুবিধা")
    val dhakaDeliveryNote: String get() = t("Dhaka City: ৳60 (24–48 hrs) • Outside Dhaka: ৳120 (2–4 days)", "ঢাকা সিটি: ৳৬০ (২৪-৪৮ ঘণ্টা) • ঢাকার বাইরে: ৳১২০ (২-৪ দিন)")

    // Cart & Wishlist
    val myBag: String get() = t("Shopping Bag", "শপিং ব্যাগ")
    val myWishlist: String get() = t("Wishlist", "উইশলিস্ট")
    val emptyBagTitle: String get() = t("Your bag is empty", "আপনার শপিং ব্যাগ খালি")
    val emptyBagDesc: String get() = t("Explore Dhaka's newest Panjabis, Kurtis and sneakers.", "আমাদের নতুন কালেকশন থেকে আপনার পছন্দের পণ্য যোগ করুন।")
    val emptyWishlistTitle: String get() = t("No saved items yet", "উইশলিস্টে কোনো পণ্য নেই")
    val moveToBag: String get() = t("Move to Bag", "ব্যাগে নিন")
    val subtotalLabel: String get() = t("Subtotal", "সাবটোটাল")
    val proceedCheckout: String get() = t("Proceed to Checkout", "চেকআউট করুন")

    // Checkout
    val checkoutTitle: String get() = t("Secure Checkout", "নিরাপদ চেকআউট")
    val deliveryInfo: String get() = t("Delivery Address", "ডেলিভারি ঠিকানা")
    val fullName: String get() = t("Full Name", "পূর্ণ নাম")
    val phoneNumber: String get() = t("Mobile Number (01XXXXXXXXX)", "মোবাইল নম্বর (01XXXXXXXXX)")
    val districtLabel: String get() = t("District", "জেলা")
    val thanaLabel: String get() = t("Thana / Area", "থানা / এলাকা")
    val streetAddressLabel: String get() = t("House, Road & Landmark", "বাড়ি, রোড ও বিস্তারিত ঠিকানা")
    val paymentMethodTitle: String get() = t("Payment Method", "পেমেন্ট পদ্ধতি")
    val codTitle: String get() = t("Cash on Delivery (COD)", "ক্যাশ অন ডেলিভারি (COD)")
    val codSubtitle: String get() = t("Pay in cash when your parcel arrives", "পণ্য হাতে পেয়ে নগদ পরিশোধ করুন")
    val demoPayTitle: String get() = t("Demo Payment Mode", "ডেমো পেমেন্ট মোড")
    val demoPaySubtitle: String get() = t("Instant simulated payment confirmation for testing", "টেস্টিংয়ের জন্য তাৎক্ষণিক ডেমো পেমেন্ট কনফার্মেশন")
    val deliveryFeeLabel: String get() = t("Delivery Fee", "ডেলিভারি চার্জ")
    val freeLabel: String get() = t("FREE", "ফ্রি")
    val totalPayable: String get() = t("Total Payable", "মোট পরিশোধ্য")
    val placeOrderBtn: String get() = t("Place Order", "অর্ডার সম্পন্ন করুন")

    // Order Success
    val orderPlacedTitle: String get() = t("Order Placed Successfully!", "আপনার অর্ডার সফলভাবে সম্পন্ন হয়েছে!")
    val orderPlacedSub: String get() = t(
        "Your order has been securely saved and our team has been notified.",
        "আপনার অর্ডারটি সুরক্ষিতভাবে সংরক্ষিত হয়েছে এবং অ্যাডমিনকে জানানো হয়েছে।"
    )
    val trackOrderBtn: String get() = t("Track Order", "অর্ডার ট্র্যাক করুন")
    val continueShopping: String get() = t("Continue Shopping", "শপিং চালিয়ে যান")
    val whatsappSupportLabel: String get() = t("WhatsApp Support (01931806697)", "হোয়াটসঅ্যাপ সাপোর্ট (01931806697)")
    val confirmViaWhatsApp: String get() = t("Confirm via WhatsApp", "হোয়াটসঅ্যাপে কনফার্ম করুন")

    // Orders
    val myOrdersTitle: String get() = t("Order History & Tracking", "অর্ডার ইতিহাস ও ট্র্যাকিং")
    val noOrdersYet: String get() = t("You haven't placed any orders yet.", "আপনি এখনো কোনো অর্ডার করেননি।")
    val cancelOrder: String get() = t("Cancel Order", "অর্ডার বাতিল করুন")
    val cancelConfirmTitle: String get() = t("Cancel this order?", "অর্ডারটি বাতিল করতে চান?")
    val cancelConfirmBody: String get() = t(
        "Pending and Confirmed orders can be cancelled before shipping.",
        "শিপিংয়ের আগে পেন্ডিং বা কনফার্মড অর্ডার বাতিল করা যাবে।"
    )

    fun orderStatusLabel(status: OrderStatus): String = when (status) {
        OrderStatus.PENDING -> t("Pending", "অপেক্ষমাণ")
        OrderStatus.CONFIRMED -> t("Confirmed", "নিশ্চিত")
        OrderStatus.PROCESSING -> t("Processing", "প্রক্রিয়াধীন")
        OrderStatus.SHIPPED -> t("Shipped", "পাঠানো হয়েছে")
        OrderStatus.DELIVERED -> t("Delivered", "ডেলিভারি সম্পন্ন")
        OrderStatus.CANCELLED -> t("Cancelled", "বাতিল")
    }

    fun paymentMethodLabel(method: PaymentMethod): String = when (method) {
        PaymentMethod.COD -> codTitle
        PaymentMethod.DEMO -> demoPayTitle
    }

    fun paymentStatusLabel(status: PaymentStatus): String = when (status) {
        PaymentStatus.UNPAID -> t("Unpaid (COD)", "অপরিশোধিত (COD)")
        PaymentStatus.DEMO_PAID -> t("Demo Paid", "ডেমো পরিশোধিত")
        PaymentStatus.PAID -> t("Paid", "পরিশোধিত")
        PaymentStatus.REFUNDED -> t("Refunded", "রিফান্ড সম্পন্ন")
    }

    // Account & Settings
    val editProfile: String get() = t("Profile & Delivery Defaults", "প্রোফাইল ও ডেলিভারি তথ্য")
    val notifSettings: String get() = t("Notification Preferences", "নোটিফিকেশন সেটিংস")
    val privacyPolicy: String get() = t("Security & Privacy Policy", "নিরাপত্তা ও প্রাইভেসি নীতিমালা")
    val returnPolicy: String get() = t("Return & Refund Policy", "রিটার্ন ও রিফান্ড নীতিমালা")
    val adminPortal: String get() = t("SK Shop Admin Dashboard", "অ্যাডমিন ড্যাশবোর্ড")
    val darkModeLabel: String get() = t("Dark Mode", "ডার্ক মোড")
    val languageLabel: String get() = t("Language (English / বাংলা)", "ভাষা (English / বাংলা)")
    val signOutLabel: String get() = t("Sign Out", "সাইন আউট")
    val saveChanges: String get() = t("Save Changes", "সংরক্ষণ করুন")

    companion object {
        fun formatTaka(amount: Long): String {
            val formatted = NumberFormat.getNumberInstance(Locale.US).format(amount)
            return "৳$formatted"
        }
    }
}
