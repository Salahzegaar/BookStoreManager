package com.example.bookstoremanager.data

import java.util.Locale

// 📦 نموذج بيانات المنتج
data class Product(
    val id: String = "",
    var name: String = "",
    var barcode: String = "",
    var purchasePrice: Double = 0.0,
    var sellingPrice: Double = 0.0,
    var wholesalePrice: Double = 0.0,
    var stockQuantity: Double = 0.0,
    var minStockAlert: Double = 5.0,
    var expiryDate: Long = 0L,
    var category: String = "عام",
    var unitType: String = "قطعة",
    var imageUrl: String = ""
) {
    fun calculateUnitProfit(): Double {
        return sellingPrice - purchasePrice
    }
}

fun Product.validationError(): String? {
    if (name.isBlank()) return "اسم المنتج مطلوب"
    if (!purchasePrice.isFinite() || purchasePrice < 0.0) return "سعر الشراء غير صالح"
    if (!sellingPrice.isFinite() || sellingPrice <= 0.0) return "سعر البيع يجب أن يكون أكبر من صفر"
    if (!wholesalePrice.isFinite() || wholesalePrice < 0.0) return "سعر الجملة غير صالح"
    if (!stockQuantity.isFinite() || stockQuantity < 0.0) return "الكمية لا يمكن أن تكون سالبة"
    if (!minStockAlert.isFinite() || minStockAlert < 0.0) return "حد تنبيه المخزون غير صالح"
    if (expiryDate < 0L) return "تاريخ الصلاحية غير صالح"
    return null
}

// 🚀 سجل المبيعات
data class PendingOfflineSale(
    val invoiceId: String,
    val timestamp: Long,
    val status: String,
    val error: String,
    val itemCount: Int
)

data class SaleRecord(
    val saleId: String = "",
    val invoiceId: String = "",
    val productId: String = "",
    val staffUid: String = "",
    val productName: String = "",
    val quantity: Double = 0.0,
    val revenue: Double = 0.0,
    val profit: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

// 💸 سجل المصروفات
data class ExpenseRecord(
    val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

// 📑 سجل الديون والالتزامات
data class DebtRecord(
    val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val isReceivable: Boolean = true,
    val timestamp: Long = System.currentTimeMillis(),
    val createdByUid: String = "",
    val paymentMethod: String = ""
)

// 🛒 عناصر سلة الشراء
data class CartItem(
    val product: Product = Product(),
    var quantity: Double = 1.0
) {
    fun getTotalPrice() = product.sellingPrice * quantity
}

// 👤 كلاس حسابات العملاء
class CustomerAccount(
    val id: String = "",
    var name: String = "",
    var lastName: String = "",
    var phone: String = "",
    var socialMedia: String = "",
    val records: MutableList<DebtRecord> = mutableListOf()
) {
    fun getFullName() = if (lastName.isNotBlank()) "$name $lastName" else name
    fun getTotalReceivable() = records.filter { it.isReceivable }.sumOf { it.amount }
    fun getTotalPayable() = records.filter { !it.isReceivable }.sumOf { it.amount }
    fun getNetBalance() = getTotalReceivable() - getTotalPayable()
}

// ==========================================
// 🇩🇿 دوال مساعدة لتنسيق الأرقام والعملة
// ==========================================
fun Double.formatClean(): String {
    return if (this % 1.0 == 0.0) {
        this.toLong().toString()
    } else {
        String.format(Locale.getDefault(), "%.2f", this).replace(Regex("\\.?0+$"), "")
    }
}

fun Double.toDzd(): String {
    return "${this.formatClean()} دج"
}
