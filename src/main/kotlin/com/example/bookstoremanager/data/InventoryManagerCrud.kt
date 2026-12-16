package com.example.bookstoremanager.data
import com.example.bookstoremanager.*
import android.content.Context
import android.net.Uri
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkRequest
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.security.MessageDigest

internal fun InventoryManager.parseProductSnapshot(pChild: DataSnapshot): Product? {
        val id = pChild.child("id").value?.toString() ?: pChild.key ?: ""
        val name = pChild.child("name").value?.toString() ?: ""
        if (name.isBlank()) return null
        return Product(
            id = id,
            name = name,
            barcode = pChild.child("barcode").value?.toString() ?: "",
            purchasePrice = pChild.child("purchasePrice").value?.toString()?.toDoubleOrNull() ?: 0.0,
            sellingPrice = pChild.child("sellingPrice").value?.toString()?.toDoubleOrNull() ?: 0.0,
            stockQuantity = pChild.child("stockQuantity").value?.toString()?.toDoubleOrNull() ?: 0.0,
            category = pChild.child("category").value?.toString() ?: "عام",
            unitType = pChild.child("unitType").value?.toString() ?: "قطعة",
            imageUrl = pChild.child("imageUrl").value?.toString() ?: "",
            wholesalePrice = pChild.child("wholesalePrice").value?.toString()?.toDoubleOrNull() ?: 0.0,
            minStockAlert = pChild.child("minStockAlert").value?.toString()?.toDoubleOrNull() ?: 5.0,
            expiryDate = pChild.child("expiryDate").value?.toString()?.toLongOrNull() ?: 0L
        )
    }

internal fun InventoryManager.parseSaleSnapshot(sSnap: DataSnapshot): SaleRecord? {
        val name = sSnap.child("productName").value?.toString() ?: return null
        return SaleRecord(
            saleId = sSnap.child("saleId").value?.toString() ?: sSnap.key ?: "",
            invoiceId = sSnap.child("invoiceId").value?.toString() ?: "",
            productId = sSnap.child("productId").value?.toString() ?: "",
            staffUid = sSnap.child("staffUid").value?.toString() ?: "",
            productName = name,
            quantity = sSnap.child("quantity").value?.toString()?.toDoubleOrNull() ?: 0.0,
            revenue = sSnap.child("revenue").value?.toString()?.toDoubleOrNull() ?: 0.0,
            profit = sSnap.child("profit").value?.toString()?.toDoubleOrNull() ?: 0.0,
            timestamp = sSnap.child("timestamp").value?.toString()?.toLongOrNull() ?: 0L
        )
    }

internal fun InventoryManager.parseExpenseSnapshot(eSnap: DataSnapshot): ExpenseRecord? {
        val id = eSnap.child("id").value?.toString() ?: eSnap.key ?: return null
        return ExpenseRecord(
            id = id,
            title = eSnap.child("title").value?.toString() ?: "",
            amount = eSnap.child("amount").value?.toString()?.toDoubleOrNull() ?: 0.0,
            timestamp = eSnap.child("timestamp").value?.toString()?.toLongOrNull() ?: 0L
        )
    }

    // [LOCAL-DB]

internal fun InventoryManager.loadFromLocalDatabase() {
        try {
            productList.clear()
            productList.addAll(dbHelper.getAllProducts())
            salesHistory.clear()
            salesHistory.addAll(dbHelper.getAllSales())
            expenseList.clear()
            expenseList.addAll(dbHelper.getAllExpenses())
            loadCustomerAndFinancials()
            if (productList.isEmpty() && jsonFile.exists()) {
                importFromJson(jsonFile.readText())
            }
            // If the JSON totals were not persisted by an older/offline path, derive
            // them from the durable local sales ledger instead of showing zero.
            if (salesHistory.isNotEmpty() && totalCashCollected == 0.0) {
                totalCashCollected = salesHistory.sumOf { it.revenue }
            }
            if (salesHistory.isNotEmpty() && totalRealProfit == 0.0) {
                totalRealProfit = salesHistory.sumOf { it.profit }
            }
            notifyDataChanged()
        } catch (e: Exception) { com.example.bookstoremanager.AppLog.e("InventoryCrud", "loading local data failed", e) }
    }

internal fun InventoryManager.loadCustomerAndFinancials() {
        try {
            if (!jsonFile.exists()) return
            val jsonStr = jsonFile.readText()
            if (jsonStr.isBlank()) return
            val root = JSONObject(jsonStr)

            totalCashCollected = root.optDouble("totalCash", 0.0)
            totalRealProfit = root.optDouble("totalProfit", 0.0)

            customerList.clear()
            val cArr = root.optJSONArray("customers")
            if (cArr != null) {
                for (i in 0 until cArr.length()) {
                    try {
                        val o = cArr.getJSONObject(i)
                        val cust = CustomerAccount(
                            o.optString("id", ""), o.optString("name", ""), o.optString("last", ""), o.optString("phone", ""), o.optString("social", "")
                        )
                        val rArr = o.optJSONArray("records")
                        if (rArr != null) {
                            for (j in 0 until rArr.length()) {
                                try {
                                    val ro = rArr.getJSONObject(j)
                                    cust.records.add(DebtRecord(
                                        id = ro.optString("id", ""),
                                        title = ro.optString("title", ""),
                                        amount = ro.optString("amount", "0.0").toDoubleOrNull() ?: 0.0,
                                        isReceivable = ro.optBoolean("isRec", ro.optBoolean("isReceivable", true)),
                                        timestamp = ro.optLong("timestamp", 0L),
                                        createdByUid = ro.optString("createdByUid", ""),
                                        paymentMethod = ro.optString("paymentMethod", "")
                                    ))
                                } catch (e: Exception) { com.example.bookstoremanager.AppLog.e("InventoryCrud", "parsing a customer debt record failed", e) }
                            }
                        }
                        customerList.add(cust)
                    } catch (e: Exception) { com.example.bookstoremanager.AppLog.e("InventoryCrud", "parsing local customer JSON failed", e) }
                }
            }
        } catch (e: Exception) { com.example.bookstoremanager.AppLog.e("InventoryCrud", "parsing local customer JSON failed", e) }
    }

internal fun InventoryManager.saveCustomerAndFinancials() {
        try {
            val root = JSONObject()
            root.put("totalCash", totalCashCollected)
            root.put("totalProfit", totalRealProfit)
            val cArr = JSONArray()
            for (c in customerList) {
                val o = JSONObject().apply { put("id", c.id); put("name", c.name); put("last", c.lastName); put("phone", c.phone); put("social", c.socialMedia) }
                val rArr = JSONArray()
                for (r in c.records) {
                    rArr.put(JSONObject().apply {
                        put("id", r.id); put("title", r.title); put("amount", r.amount);
                        put("isRec", r.isReceivable); put("timestamp", r.timestamp);
                        put("createdByUid", r.createdByUid); put("paymentMethod", r.paymentMethod)
                    })
                }
                o.put("records", rArr)
                cArr.put(o)
            }
            root.put("customers", cArr)
            jsonFile.writeText(root.toString())
        } catch (e: Exception) { com.example.bookstoremanager.AppLog.e("InventoryCrud", "saving customers JSON failed", e) }
    }

    // [CRUD]

fun InventoryManager.addProduct(product: Product) {
        if (product.validationError() != null) return
        val existingIndex = productList.indexOfFirst { it.id == product.id || (it.name.trim().lowercase() == product.name.trim().lowercase() && product.name.isNotBlank()) }
        val productToSave = if (existingIndex >= 0) {
            val originalId = productList[existingIndex].id
            val updated = product.copy(id = originalId)
            productList[existingIndex] = updated
            updated
        } else {
            productList.add(product)
            product
        }
        dbHelper.insertOrUpdateProduct(productToSave)
        removePendingDelete("products", productToSave.id)
        autoSyncToCloud()
    }

fun InventoryManager.addProducts(newProducts: List<Product>) {
        val validProducts = newProducts.filter { it.validationError() == null }
        if (validProducts.isNotEmpty()) {
            for (p in validProducts) {
                val existingIndex = productList.indexOfFirst { it.id == p.id || (it.name.trim().lowercase() == p.name.trim().lowercase() && p.name.isNotBlank()) }
                if (existingIndex >= 0) {
                    productList[existingIndex] = p.copy(id = productList[existingIndex].id)
                } else {
                    productList.add(p)
                }
            }
            dbHelper.insertBatchProducts(validProducts)
            validProducts.forEach { removePendingDelete("products", it.id) }
            autoSyncToCloud()
        }
    }

fun InventoryManager.updateProduct(product: Product) {
        if (product.validationError() != null) return
        productList.removeAll { it.name.trim().lowercase() == product.name.trim().lowercase() && it.id != product.id }
        var index = productList.indexOfFirst { it.id == product.id }
        if (index < 0) index = productList.indexOfFirst { it.name.trim().lowercase() == product.name.trim().lowercase() }
        val productToSave = if (index >= 0) {
            val originalId = productList[index].id
            val updated = product.copy(id = originalId)
            productList[index] = updated
            updated
        } else {
            productList.add(product)
            product
        }
        dbHelper.insertOrUpdateProduct(productToSave)
        removePendingDelete("products", productToSave.id)
        autoSyncToCloud()
    }

fun InventoryManager.removeProduct(id: String): Boolean {
        val removed = productList.removeIf { it.id == id }
        if (removed) {
            dbHelper.deleteProduct(id)
            addPendingDelete("products", id)
            autoSyncToCloud()
        }
        return removed
    }

    // ==========================================
    // 🔍 قراءة عناوين الأعمدة من ملف CSV
    // ==========================================
    // [CSV] — منطق الاستيراد منقول إلى ProductCsvImporter (استخراج صف)؛
    // هاتان الدالتان تفويض بسيط فقط، بنفس التوقيع العام تماماً كما كان،
    // لذا لا حاجة لتعديل أي شاشة تستدعيهما.

fun InventoryManager.addExpense(expense: ExpenseRecord) {
        expenseList.add(0, expense)
        dbHelper.insertExpense(expense)
        removePendingDelete("expenses", expense.id)
        autoSyncToCloud()
    }

fun InventoryManager.removeExpense(id: String): Boolean {
        val removed = expenseList.removeIf { it.id == id }
        if (removed) {
            dbHelper.deleteExpense(id)
            addPendingDelete("expenses", id)
            autoSyncToCloud()
        }
        return removed
    }

fun InventoryManager.addCustomer(customer: CustomerAccount) {
        customerList.add(0, customer)
        saveCustomerAndFinancials()
        removePendingDelete("customers", customer.id)
        autoSyncToCloud()
    }

fun InventoryManager.removeCustomer(id: String): Boolean {
        val removed = customerList.removeIf { it.id == id }
        if (removed) {
            saveCustomerAndFinancials()
            addPendingDelete("customers", id)
            autoSyncToCloud()
        }
        return removed
    }

fun InventoryManager.addDebtRecordToCustomer(customerId: String, record: DebtRecord): Boolean {
        if (record.id.isBlank() || record.amount <= 0.0) return false
        val customer = customerList.find { it.id == customerId } ?: return false
        if (customer.records.any { it.id == record.id }) return false
        customer.records.add(0, record)
        saveCustomerAndFinancials()
        if (SessionStore.isCashier(context)) {
            syncCustomerDebtRecordToCloud(customerId, record)
        } else {
            autoSyncToCloud()
        }
        notifyDataChanged()
        return true
    }

fun InventoryManager.updateDebtRecordForCustomer(customerId: String, record: DebtRecord): Boolean {
        // Least privilege: cashiers may only ADD debt records (enforced by the database rules too).
        if (SessionStore.isCashier(context)) return false
        if (record.id.isBlank() || record.amount <= 0.0) return false
        val customer = customerList.find { it.id == customerId } ?: return false
        val index = customer.records.indexOfFirst { it.id == record.id }
        if (index < 0) return false
        customer.records[index] = record
        saveCustomerAndFinancials()
        autoSyncToCloud()
        notifyDataChanged()
        return true
    }

fun InventoryManager.removeDebtRecordFromCustomer(customerId: String, recordId: String): Boolean {
        // Least privilege: cashiers may not delete debt records (enforced by the database rules too).
        if (SessionStore.isCashier(context)) return false
        val customer = customerList.find { it.id == customerId } ?: return false
        val removed = customer.records.removeIf { it.id == recordId }
        if (removed) {
            saveCustomerAndFinancials()
            autoSyncToCloud()
            notifyDataChanged()
        }
        return removed
    }

fun InventoryManager.getShoppingCart(): MutableList<CartItem> = shoppingCart

fun InventoryManager.addToCart(product: Product, quantity: Double): Boolean {
        if (product.stockQuantity < quantity) return false
        val existing = shoppingCart.find { it.product.id == product.id }
        if (existing != null) {
            if (existing.quantity + quantity > product.stockQuantity) return false
            existing.quantity += quantity
        } else {
            shoppingCart.add(CartItem(product, quantity))
        }
        return true
    }

fun InventoryManager.scanAndAddToCart(scannedCode: String, onResult: (Boolean, String) -> Unit) {
        val code = scannedCode.trim()
        val product = productList.find { it.barcode.trim() == code || it.id.trim() == code || it.name.trim().equals(code, ignoreCase = true) }
        if (product != null) {
            val added = addToCart(product, 1.0)
            if (added) onResult(true, "تمت إضافة: ${product.name}") else onResult(false, "نفذت الكمية في المخزون (${product.name})")
        } else {
            onResult(false, "المنتج غير مسجل في المخزون ($code)")
        }
    }

fun InventoryManager.removeFromCart(productId: String) { shoppingCart.removeIf { it.product.id == productId } }

fun InventoryManager.getCartTotal(): Double = shoppingCart.sumOf { it.getTotalPrice() }

internal fun InventoryManager.cartSnapshotFingerprint(items: List<CartItem>): String {
        val canonical = items.joinToString("|") {
            "${it.product.id.trim()}=${it.quantity}=${it.product.sellingPrice}=${it.product.purchasePrice}"
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    /**
     * Checkout with a stable invoice ID and a Firebase Realtime Database transaction.
     * The server transaction is the authority for stock, sale creation and totals.
     * Repeated execution of the same invoice is a no-op through checkoutOperations/{invoiceId}.
     */
    // [CHECKOUT] — أهم مسار مالي في التطبيق: معاملة Firebase ذرية + حماية من التكرار.

fun InventoryManager.getProductList(): MutableList<Product> = productList

fun InventoryManager.getSalesHistory(): MutableList<SaleRecord> = salesHistory

    /**
     * Returns the durable sales ledger for the currently bound store.
     * The invoice archive must read from SQLite directly so it never depends
     * on the lifetime of a particular InventoryManager instance or Compose state.
     */

fun InventoryManager.getLocalSalesHistory(): List<SaleRecord> = try {
        dbHelper.getAllSales()
    } catch (_: Exception) {
        salesHistory.toList()
    }

fun InventoryManager.getExpenseList(): MutableList<ExpenseRecord> = expenseList

fun InventoryManager.getCustomerList(): MutableList<CustomerAccount> = customerList

fun InventoryManager.getTotalCashCollected(): Double = if (salesHistory.isNotEmpty()) salesHistory.sumOf { it.revenue } else totalCashCollected

fun InventoryManager.getTotalRealProfit(): Double = if (salesHistory.isNotEmpty()) salesHistory.sumOf { it.profit } else totalRealProfit

fun InventoryManager.setTotalCashCollected(value: Double) {
        totalCashCollected = value
        saveCustomerAndFinancials()
        autoSyncToCloud()
    }

fun InventoryManager.setTotalRealProfit(value: Double) {
        totalRealProfit = value
        saveCustomerAndFinancials()
        autoSyncToCloud()
    }

fun InventoryManager.getTotalExpenses(): Double = expenseList.sumOf { it.amount }

fun InventoryManager.getNetRealProfit(): Double = totalRealProfit - getTotalExpenses()

fun InventoryManager.getTotalInventoryCost(): Double = productList.sumOf { it.purchasePrice * it.stockQuantity }
