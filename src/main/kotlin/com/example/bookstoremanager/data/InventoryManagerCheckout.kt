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

fun InventoryManager.checkoutCartAsync(onSuccess: (String) -> Unit, onFailure: (String) -> Unit) = synchronized(checkoutLock) {
        if (shoppingCart.isEmpty()) {
            onFailure("السلة فارغة")
            return@synchronized
        }

        val storeId = activeStoreId.ifBlank { getCurrentStoreId() }
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (storeId.isBlank() || uid.isNullOrBlank()) {
            onFailure("جلسة المستخدم غير صالحة")
            return@synchronized
        }
        if (!hasNetwork()) {
            checkoutCartOffline(onSuccess, onFailure)
            return@synchronized
        }
        if (SessionStore.isCashier(context)) {
            checkoutCartAsCashier(onSuccess, onFailure)
            return@synchronized
        }

        val allowNegativeInventory = SessionStore.currentStorePrefs(context)
            .getBoolean("allow_negative_inventory", false)
        val transactionTimestamp = System.currentTimeMillis()
        val prefs = SessionStore.currentStorePrefs(context)
        val fingerprint = cartSnapshotFingerprint(shoppingCart)
        val savedInvoice = prefs.getString("pending_checkout_invoice_id", "").orEmpty()
        val savedFingerprint = prefs.getString("pending_checkout_fingerprint", "").orEmpty()
        val invoiceId = if (savedInvoice.isNotBlank() && savedFingerprint == fingerprint) {
            savedInvoice
        } else {
            "INV-" + UUID.randomUUID().toString().replace("-", "").take(12).uppercase(Locale.US)
        }
        val attemptId = UUID.randomUUID().toString()
        prefs.edit().putString("pending_checkout_invoice_id", invoiceId).putString("pending_checkout_fingerprint", fingerprint).apply()
        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(transactionTimestamp))
        val cartSnapshot = shoppingCart.map { it.copy(product = it.product.copy()) }

        val invalidItem = cartSnapshot.firstOrNull { item ->
            val product = productList.find { it.id == item.product.id }
            product == null || item.product.id.isBlank() || item.quantity <= 0.0 ||
                (!allowNegativeInventory && product.stockQuantity < item.quantity)
        }
        if (invalidItem != null) {
            prefs.edit().remove("pending_checkout_invoice_id").remove("pending_checkout_fingerprint").apply()
            onFailure("الكمية المطلوبة غير متوفرة أو المنتج غير صالح")
            return@synchronized
        }

        val database = FirebaseDatabase.getInstance().getReference("Kasebo_Stores").child(storeId)
        database.runTransaction(object : Transaction.Handler {
            override fun doTransaction(currentData: MutableData): Transaction.Result {
                // Idempotency guard: the same invoice can never be applied twice.
                if (currentData.child("checkoutOperations").child(invoiceId).value != null) {
                    return Transaction.success(currentData)
                }

                var totalRevenueDelta = 0.0
                var totalProfitDelta = 0.0
                val saleValues = mutableListOf<Map<String, Any>>()

                for (item in cartSnapshot) {
                    // Products in older stores were stored as an array (numeric Firebase keys).
                    // Resolve by immutable product.id so the transaction works for both legacy and new data.
                    val productData = currentData.child("products").children
                        .firstOrNull { it.child("id").value?.toString() == item.product.id }
                        ?: return Transaction.abort()

                    val stock = productData.child("stockQuantity").value?.toString()?.toDoubleOrNull() ?: return Transaction.abort()
                    val sellingPrice = productData.child("sellingPrice").value?.toString()?.toDoubleOrNull() ?: return Transaction.abort()
                    val purchasePrice = productData.child("purchasePrice").value?.toString()?.toDoubleOrNull() ?: 0.0
                    val qty = item.quantity
                    if (!qty.isFinite() || qty <= 0.0 || (!allowNegativeInventory && stock < qty)) {
                        return Transaction.abort()
                    }

                    val newStock = stock - qty
                    productData.child("stockQuantity").value = newStock
                    val revenue = sellingPrice * qty
                    val profit = revenue - (purchasePrice * qty)
                    totalRevenueDelta += revenue
                    totalProfitDelta += profit

                    val saleId = "${invoiceId}_${item.product.id}"
                    saleValues += mapOf(
                        "saleId" to saleId,
                        "invoiceId" to invoiceId,
                        "productId" to item.product.id,
                        "staffUid" to uid,
                        "productName" to (productData.child("name").value?.toString() ?: item.product.name),
                        "quantity" to qty,
                        "revenue" to revenue,
                        "profit" to profit,
                        "timestamp" to transactionTimestamp
                    )
                }

                val currentCash = currentData.child("totalCash").value?.toString()?.toDoubleOrNull() ?: 0.0
                val currentProfit = currentData.child("totalProfit").value?.toString()?.toDoubleOrNull() ?: 0.0
                currentData.child("totalCash").value = currentCash + totalRevenueDelta
                currentData.child("totalProfit").value = currentProfit + totalProfitDelta

                for (sale in saleValues) {
                    val saleId = sale["saleId"].toString()
                    currentData.child("sales").child(saleId).value = sale
                }

                currentData.child("checkoutOperations").child(invoiceId).value = mapOf(
                    "invoiceId" to invoiceId,
                    "uid" to uid,
                    "attemptId" to attemptId,
                    "timestamp" to transactionTimestamp,
                    "total" to totalRevenueDelta,
                    "status" to "COMMITTED"
                )
                return Transaction.success(currentData)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, currentData: DataSnapshot?) {
                if (error != null) {
                    onFailure("فشل حفظ البيع على الخادم: ${error.message}")
                    return
                }
                if (!committed) {
                    onFailure("تعذر إتمام البيع بسبب تعارض أو نقص في المخزون")
                    return
                }

                val committedByThisAttempt = currentData?.child("checkoutOperations")
                    ?.child(invoiceId)?.child("attemptId")?.value?.toString() == attemptId
                if (!committedByThisAttempt) {
                    // The invoice was already committed by an earlier attempt. Do not apply it locally twice.
                    val duplicateInvoice = buildString {
                        append("🧾 فاتورة مبيعات - كاسبو Kasebo\n")
                        append("رقم الفاتورة: $invoiceId\n")
                        append("----------------\n")
                        cartSnapshot.forEach { item ->
                            val revenue = item.product.sellingPrice * item.quantity
                            append("▪ ${item.product.name}\n  ${item.quantity.formatClean()} ${item.product.unitType} × ${item.product.sellingPrice.formatClean()} = ${revenue.formatClean()} دج\n")
                        }
                        append("----------------\n💰 المجموع الإجمالي: ${cartSnapshot.sumOf { it.product.sellingPrice * it.quantity }.formatClean()} دج")
                    }
                    fetchDataFromFirebase(
                        storeId,
                        onSuccess = {
                            prefs.edit().remove("pending_checkout_invoice_id").remove("pending_checkout_fingerprint").apply()
                            shoppingCart.clear()
                            onSuccess(duplicateInvoice)
                        },
                        onFailure = { message -> onFailure("الفاتورة مسجلة مسبقاً، لكن تعذر تحديث الجهاز: $message") }
                    )
                    return
                }

                val invoice = buildString {
                    append("🧾 فاتورة مبيعات - كاسبو Kasebo\n")
                    append("رقم الفاتورة: $invoiceId\n")
                    append("التاريخ: $date\n")
                    append("----------------\n")
                    cartSnapshot.forEach { item ->
                        val revenue = item.product.sellingPrice * item.quantity
                        append("▪ ${item.product.name}\n  ${item.quantity.formatClean()} ${item.product.unitType} × ${item.product.sellingPrice.formatClean()} = ${revenue.formatClean()} دج\n")
                    }
                    append("----------------\n💰 المجموع الإجمالي: ${cartSnapshot.sumOf { item -> item.product.sellingPrice * item.quantity }.formatClean()} دج\nشكراً لزيارتكم!")
                }

                // Never manually apply stock/totals after the server commit: the realtime listener
                // may already have delivered the authoritative values. Refresh the store snapshot
                // instead, eliminating a local double-decrement race.
                fetchDataFromFirebase(
                    storeId,
                    onSuccess = {
                        shoppingCart.clear()
                        prefs.edit().remove("pending_checkout_invoice_id").remove("pending_checkout_fingerprint").apply()
                        onSuccess(invoice)
                    },
                    onFailure = { message ->
                        // Keep the pending invoice ID so a retry remains idempotent.
                        onFailure("تم حفظ البيع على الخادم، لكن تعذر تحديث الجهاز: $message")
                    }
                )
            }
        })
    }


/** Cashier-safe checkout: child-level stock transactions plus immutable sales records. */
/**
 * Resolves a product's database reference. Tries a direct child read first (O(1)); if the
 * product is stored under a different key (legacy array layout) falls back to the indexed
 * query on "id" (requires ".indexOn": ["id"] under products in database.rules.json).
 */
private fun lookupProductRef(
    store: com.google.firebase.database.DatabaseReference,
    productId: String
): com.google.android.gms.tasks.Task<com.google.firebase.database.DatabaseReference?> {
    val products = store.child("products")
    fun byIndex(): com.google.android.gms.tasks.Task<com.google.firebase.database.DatabaseReference?> =
        products.orderByChild("id").equalTo(productId).get().continueWith(
            com.google.android.gms.tasks.Continuation<DataSnapshot, com.google.firebase.database.DatabaseReference?> { q ->
                if (!q.isSuccessful) throw (q.exception ?: RuntimeException("query failed"))
                q.result?.children?.firstOrNull()?.ref
            }
        )
    val direct = try {
        if (productId.isBlank() || productId.any { it in ".#$[]/" }) null else products.child(productId).get()
    } catch (_: Exception) { null }
    if (direct == null) return byIndex()
    return direct.continueWithTask(
        com.google.android.gms.tasks.Continuation<DataSnapshot, com.google.android.gms.tasks.Task<com.google.firebase.database.DatabaseReference?>> { d ->
            val snap = if (d.isSuccessful) d.result else null
            if (snap != null && snap.exists() && snap.child("id").value?.toString() == productId) {
                com.google.android.gms.tasks.Tasks.forResult<com.google.firebase.database.DatabaseReference?>(snap.ref)
            } else byIndex()
        }
    )
}

internal fun InventoryManager.checkoutCartAsCashier(
    onSuccess: (String) -> Unit,
    onFailure: (String) -> Unit
) {
    val storeId = activeStoreId.ifBlank { getCurrentStoreId() }
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (storeId.isBlank() || uid.isNullOrBlank()) { onFailure("جلسة المستخدم غير صالحة"); return }
    val cartSnapshot = shoppingCart.map { it.copy(product = it.product.copy()) }
    if (cartSnapshot.isEmpty()) { onFailure("السلة فارغة"); return }
    val prefs = SessionStore.currentStorePrefs(context)
    val timestamp = System.currentTimeMillis()
    val fingerprint = cartSnapshotFingerprint(cartSnapshot)
    val savedInvoice = prefs.getString("pending_checkout_invoice_id", "").orEmpty()
    val savedFingerprint = prefs.getString("pending_checkout_fingerprint", "").orEmpty()
    val invoiceId = if (savedInvoice.isNotBlank() && savedFingerprint == fingerprint) savedInvoice
        else "INV-" + UUID.randomUUID().toString().replace("-", "").take(12).uppercase(Locale.US)
    prefs.edit().putString("pending_checkout_invoice_id", invoiceId).putString("pending_checkout_fingerprint", fingerprint).apply()
    val store = FirebaseDatabase.getInstance().getReference("Kasebo_Stores").child(storeId)
    val checkoutStartedAt = System.currentTimeMillis()

    store.child("checkoutOperations").child(invoiceId).get().addOnSuccessListener { existing ->
        if (existing.exists()) {
            shoppingCart.clear()
            prefs.edit().remove("pending_checkout_invoice_id").remove("pending_checkout_fingerprint").apply()
            fetchDataFromFirebase(storeId, { onSuccess(buildInvoiceText(invoiceId, timestamp, cartSnapshot, false)) },
                { onFailure("الفاتورة مسجلة مسبقاً، وتعذر تحديث الجهاز: $it") })
            return@addOnSuccessListener
        }
        val changed = mutableListOf<Pair<com.google.firebase.database.DatabaseReference, Double>>()
        // Product lookups run concurrently up-front instead of one blocking query per cart line.
        val lookups = cartSnapshot.map { lookupProductRef(store, it.product.id) }
        fun rollback(index: Int, message: String) {
            if (index < 0) { onFailure(message); return }
            val (ref, qty) = changed[index]
            ref.runTransaction(object : Transaction.Handler {
                override fun doTransaction(data: MutableData): Transaction.Result {
                    val stock = data.child("stockQuantity").value?.toString()?.toDoubleOrNull() ?: return Transaction.abort()
                    data.child("stockQuantity").value = stock + qty
                    return Transaction.success(data)
                }
                override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                    rollback(index - 1, if (error != null || !committed) "$message (تعذر استرجاع كامل المخزون)" else message)
                }
            })
        }
        fun process(index: Int, revenueTotal: Double, sales: MutableList<Map<String, Any>>) {
            if (index >= cartSnapshot.size) {
                val updates = hashMapOf<String, Any>()
                sales.forEach { sale -> updates["sales/${sale["saleId"]}"] = sale }
                updates["checkoutOperations/$invoiceId"] = mapOf(
                    "invoiceId" to invoiceId, "uid" to uid, "attemptId" to UUID.randomUUID().toString(),
                    "timestamp" to timestamp, "total" to revenueTotal, "status" to "COMMITTED"
                )
                store.updateChildren(updates).addOnSuccessListener {
                    android.util.Log.d("PerfTimer", "checkoutCartAsCashier committed ${cartSnapshot.size} items in ${System.currentTimeMillis() - checkoutStartedAt}ms")
                    shoppingCart.clear()
                    prefs.edit().remove("pending_checkout_invoice_id").remove("pending_checkout_fingerprint").apply()
                    fetchDataFromFirebase(storeId, { onSuccess(buildInvoiceText(invoiceId, timestamp, cartSnapshot, false)) },
                        { onFailure("تم حفظ البيع، لكن تعذر تحديث الجهاز: $it") })
                }.addOnFailureListener { rollback(changed.lastIndex, "تعذر تسجيل الفاتورة: ${it.message ?: "خطأ"}") }
                return
            }
            val item = cartSnapshot[index]
            lookups[index].addOnSuccessListener { foundRef ->
                if (foundRef == null) { rollback(changed.lastIndex, "المنتج غير موجود: ${item.product.name}"); return@addOnSuccessListener }
                val ref = foundRef
                ref.runTransaction(object : Transaction.Handler {
                    override fun doTransaction(data: MutableData): Transaction.Result {
                        val stock = data.child("stockQuantity").value?.toString()?.toDoubleOrNull() ?: return Transaction.abort()
                        if (!item.quantity.isFinite() || item.quantity <= 0.0 || stock < item.quantity) return Transaction.abort()
                        data.child("stockQuantity").value = stock - item.quantity
                        return Transaction.success(data)
                    }
                    override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                        if (error != null || !committed) { rollback(changed.lastIndex, "الكمية غير متوفرة للمنتج: ${item.product.name}"); return }
                        val selling = snapshot?.child("sellingPrice")?.value?.toString()?.toDoubleOrNull() ?: item.product.sellingPrice
                        val purchase = snapshot?.child("purchasePrice")?.value?.toString()?.toDoubleOrNull() ?: item.product.purchasePrice
                        val itemRevenue = selling * item.quantity
                        changed.add(ref to item.quantity)
                        sales.add(mapOf(
                            "saleId" to "${invoiceId}_${item.product.id}", "invoiceId" to invoiceId,
                            "productId" to item.product.id, "staffUid" to uid,
                            "productName" to (snapshot?.child("name")?.value?.toString() ?: item.product.name),
                            "quantity" to item.quantity, "revenue" to itemRevenue,
                            "profit" to (itemRevenue - purchase * item.quantity), "timestamp" to timestamp
                        ))
                        process(index + 1, revenueTotal + itemRevenue, sales)
                    }
                })
            }.addOnFailureListener { rollback(changed.lastIndex, "تعذر قراءة المنتج: ${item.product.name}") }
        }
        process(0, 0.0, mutableListOf())
    }.addOnFailureListener { onFailure("تعذر التحقق من حالة الفاتورة: ${it.message ?: "خطأ"}") }
}
