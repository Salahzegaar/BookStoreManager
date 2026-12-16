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

fun InventoryManager.setDataChangedListener(listener: (() -> Unit)?) {
        dataChangedCallback = listener
        listener?.invoke()
    }

internal fun InventoryManager.notifyDataChanged() {
        try { dataChangedCallback?.invoke() } catch (_: Exception) {}
    }

internal fun InventoryManager.getCurrentStoreId(): String {
        val prefs = SessionStore.currentStorePrefs(context)
        return prefs.getString("store_secret_id", "").orEmpty().trim()
    }

internal fun InventoryManager.databaseNameForStore(storeId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(storeId.toByteArray(Charsets.UTF_8))
        val key = digest.joinToString("") { "%02x".format(it) }.take(24)
        return "kasebo_store_$key.db"
    }

internal fun InventoryManager.jsonFileForStore(storeId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(storeId.toByteArray(Charsets.UTF_8))
        val key = digest.joinToString("") { "%02x".format(it) }.take(24)
        return File(context.filesDir, "kasebo_store_$key.json")
    }

internal fun InventoryManager.syncPrefs() = context.getSharedPreferences(syncPrefsName, Context.MODE_PRIVATE)

internal fun InventoryManager.isOfflineDirty(): Boolean =
        syncPrefs().getBoolean("dirty_$activeStoreId", false)

internal fun InventoryManager.markOfflineDirty() {
        if (activeStoreId.isNotBlank()) {
            localChangeGeneration++
            syncPrefs().edit().putBoolean("dirty_$activeStoreId", true).apply()
        }
    }

internal fun InventoryManager.clearOfflineDirty() {
        if (activeStoreId.isNotBlank()) {
            syncPrefs().edit().putBoolean("dirty_$activeStoreId", false).apply()
        }
    }

internal fun InventoryManager.hasNetwork(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } else {
            @Suppress("DEPRECATION")
            cm.activeNetworkInfo?.isConnected == true
        }
    }

    private val connectivityHandler = Handler(Looper.getMainLooper())
    private var connectivitySyncScheduled = false

internal fun InventoryManager.triggerSyncAfterConnectivity() {
        if (activeStoreId.isBlank() || !isOfflineDirty()) return
        if (!hasNetwork()) return
        if (connectivitySyncScheduled) return
        connectivitySyncScheduled = true
        connectivityHandler.postDelayed({
            connectivitySyncScheduled = false
            if (activeStoreId.isBlank() || !hasNetwork()) return@postDelayed
            if (pendingOfflineSalesSnapshot().length() > 0) syncPendingOfflineSales()
            else autoSyncToCloud()
        }, 500L)
    }

internal fun InventoryManager.registerNetworkSync() {
        if (networkCallback != null) return
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                triggerSyncAfterConnectivity()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                if (networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                    triggerSyncAfterConnectivity()
                }
            }
        }
        try {
            cm.registerNetworkCallback(
                NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build(),
                callback
            )
            networkCallback = callback
            // registerNetworkCallback may not deliver an immediate callback on every
            // Android/CodeAssist runtime. Explicitly test the current connection too.
            triggerSyncAfterConnectivity()
        } catch (_: Exception) {
            networkCallback = null
        }
    }

internal fun InventoryManager.unregisterNetworkSync() {
        val callback = networkCallback ?: return
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        try { cm?.unregisterNetworkCallback(callback) } catch (_: Exception) {}
        networkCallback = null
    }

internal fun InventoryManager.addPendingDelete(type: String, id: String) {
        if (activeStoreId.isBlank() || id.isBlank()) return
        val prefs = syncPrefs()
        val root = try { JSONObject(prefs.getString(pendingDeletesKey(), "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
        val array = root.optJSONArray(type) ?: JSONArray()
        var exists = false
        for (i in 0 until array.length()) if (array.optString(i) == id) exists = true
        if (!exists) array.put(id)
        root.put(type, array)
        prefs.edit().putString(pendingDeletesKey(), root.toString()).apply()
    }

internal fun InventoryManager.pendingDeletesSnapshot(): JSONObject {
        return try { JSONObject(syncPrefs().getString(pendingDeletesKey(), "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
    }

internal fun InventoryManager.pendingDeletesKey(): String = "pending_deletes_$activeStoreId"

internal fun InventoryManager.pendingOfflineSalesKey(): String = "${offlineSalesKeyPrefix}$activeStoreId"

internal fun InventoryManager.offlineInvoiceStatesKey(): String = "${offlineInvoiceStatesKeyPrefix}$activeStoreId"

internal fun InventoryManager.offlineInvoiceStatesSnapshot(): JSONObject {
        return try {
            JSONObject(syncPrefs().getString(offlineInvoiceStatesKey(), "{}") ?: "{}")
        } catch (_: Exception) { JSONObject() }
    }

internal fun InventoryManager.setOfflineInvoiceState(invoiceId: String, status: String, error: String? = null) {
        if (activeStoreId.isBlank() || invoiceId.isBlank()) return
        val root = offlineInvoiceStatesSnapshot()
        val value = JSONObject().apply {
            put("status", status)
            put("updatedAt", System.currentTimeMillis())
            if (!error.isNullOrBlank()) put("error", error) else remove("error")
        }
        root.put(invoiceId, value)
        syncPrefs().edit().putString(offlineInvoiceStatesKey(), root.toString()).apply()
    }

fun InventoryManager.getPendingOfflineSaleDetails(): List<PendingOfflineSale> {
        val states = offlineInvoiceStatesSnapshot()
        val array = pendingOfflineSalesSnapshot()
        val result = mutableListOf<PendingOfflineSale>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val invoiceId = item.optString("invoiceId", "")
            if (invoiceId.isBlank()) continue
            val state = states.optJSONObject(invoiceId)
            result.add(PendingOfflineSale(
                invoiceId = invoiceId,
                timestamp = item.optLong("timestamp", 0L),
                status = state?.optString("status", item.optString("status", "PENDING")) ?: item.optString("status", "PENDING"),
                error = state?.optString("error", "").orEmpty(),
                itemCount = item.optJSONArray("items")?.length() ?: 0
            ))
        }
        return result.sortedByDescending { it.timestamp }
    }

fun InventoryManager.retryPendingOfflineSale(invoiceId: String): Boolean {
        if (invoiceId.isBlank()) return false
        val exists = pendingOfflineInvoiceIds().contains(invoiceId)
        if (!exists) return false
        setOfflineInvoiceState(invoiceId, "PENDING")
        if (hasNetwork() && !offlineSalesSyncInProgress) syncPendingOfflineSales()
        notifyDataChanged()
        return true
    }

internal fun InventoryManager.pendingOfflineSalesSnapshot(): JSONArray {
        return try {
            JSONArray(syncPrefs().getString(pendingOfflineSalesKey(), "[]") ?: "[]")
        } catch (_: Exception) { JSONArray() }
    }

internal fun InventoryManager.savePendingOfflineSales(array: JSONArray) {
        syncPrefs().edit().putString(pendingOfflineSalesKey(), array.toString()).apply()
    }

internal fun InventoryManager.pendingOfflineInvoiceIds(): Set<String> {
        val result = mutableSetOf<String>()
        val array = pendingOfflineSalesSnapshot()
        for (i in 0 until array.length()) {
            array.optJSONObject(i)?.optString("invoiceId")?.takeIf { it.isNotBlank() }?.let { result.add(it) }
        }
        return result
    }

fun InventoryManager.getPendingOfflineSaleCount(): Int = pendingOfflineSalesSnapshot().length()

fun InventoryManager.getPendingOfflineSaleInvoiceIds(): Set<String> = pendingOfflineInvoiceIds()

fun InventoryManager.isInvoicePendingOffline(invoiceId: String): Boolean =
        invoiceId.isNotBlank() && invoiceId in pendingOfflineInvoiceIds()

fun InventoryManager.isNetworkAvailable(): Boolean = hasNetwork()

    /**
     * Foreground recovery hook: when the app returns to the foreground, retry
     * durable offline work without requiring a process restart. This is safe
     * to call repeatedly because the existing sync locks/queue guards prevent
     * duplicate work.
     */

fun InventoryManager.onAppForegrounded() {
        if (activeStoreId.isBlank() || !hasNetwork() || !isOfflineDirty()) return
        if (pendingOfflineSalesSnapshot().length() > 0) {
            if (!offlineSalesSyncInProgress) syncPendingOfflineSales()
        } else {
            autoSyncToCloud()
        }
    }

internal fun InventoryManager.removePendingOfflineSale(invoiceId: String) {
        val array = pendingOfflineSalesSnapshot()
        val remaining = JSONArray()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i)
            if (item != null && item.optString("invoiceId") != invoiceId) remaining.put(item)
        }
        savePendingOfflineSales(remaining)
    }

internal fun InventoryManager.addPendingOfflineSale(invoiceId: String, timestamp: Long, uid: String, items: List<CartItem>) {
        val array = pendingOfflineSalesSnapshot()
        val root = JSONObject().apply {
            put("invoiceId", invoiceId)
            put("timestamp", timestamp)
            put("uid", uid)
            put("status", "PENDING")
            put("items", JSONArray().also { itemArray ->
                items.forEach { item ->
                    itemArray.put(JSONObject().apply {
                        put("productId", item.product.id)
                        put("productName", item.product.name)
                        put("sellingPrice", item.product.sellingPrice)
                        put("purchasePrice", item.product.purchasePrice)
                        put("quantity", item.quantity)
                        put("unitType", item.product.unitType)
                    })
                }
            })
        }
        // The same invoice is never queued twice.
        for (i in 0 until array.length()) {
            if (array.optJSONObject(i)?.optString("invoiceId") == invoiceId) return
        }
        array.put(root)
        savePendingOfflineSales(array)
        setOfflineInvoiceState(invoiceId, "PENDING")
    }

internal fun InventoryManager.pendingItemsFromJson(root: JSONObject): List<CartItem> {
        val result = mutableListOf<CartItem>()
        val items = root.optJSONArray("items") ?: return result
        for (i in 0 until items.length()) {
            val o = items.optJSONObject(i) ?: continue
            val id = o.optString("productId", "")
            val qty = o.optDouble("quantity", 0.0)
            if (id.isBlank() || !qty.isFinite() || qty <= 0.0) continue
            val current = productList.find { it.id == id }
            val product = (current ?: Product(
                id = id,
                name = o.optString("productName", ""),
                sellingPrice = o.optDouble("sellingPrice", 0.0),
                purchasePrice = o.optDouble("purchasePrice", 0.0),
                unitType = o.optString("unitType", "قطعة")
            )).copy(
                name = o.optString("productName", current?.name ?: ""),
                sellingPrice = o.optDouble("sellingPrice", current?.sellingPrice ?: 0.0),
                purchasePrice = o.optDouble("purchasePrice", current?.purchasePrice ?: 0.0),
                unitType = o.optString("unitType", current?.unitType ?: "قطعة")
            )
            result.add(CartItem(product, qty))
        }
        return result
    }

internal fun InventoryManager.buildInvoiceText(invoiceId: String, timestamp: Long, items: List<CartItem>, pending: Boolean): String {
        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))
        return buildString {
            append("🧾 فاتورة مبيعات - كاسبو Kasebo\n")
            append("رقم الفاتورة: $invoiceId\n")
            append("التاريخ: $date\n")
            if (pending) append("⚠️ بيع مسجل محلياً - بانتظار المزامنة\n")
            append("----------------\n")
            items.forEach { item ->
                val revenue = item.product.sellingPrice * item.quantity
                append("▪ ${item.product.name}\n  ${item.quantity.formatClean()} ${item.product.unitType} × ${item.product.sellingPrice.formatClean()} = ${revenue.formatClean()} دج\n")
            }
            append("----------------\n💰 المجموع الإجمالي: ${items.sumOf { it.product.sellingPrice * it.quantity }.formatClean()} دج")
            if (!pending) append("\nشكراً لزيارتكم!")
        }
    }

    /**
     * Offline POS: creates a provisional local sale and queues it for the same
     * server-authoritative transaction when connectivity returns. It never
     * writes a provisional sale directly to Firebase.
     */

fun InventoryManager.checkoutCartOffline(onSuccess: (String) -> Unit, onFailure: (String) -> Unit) = synchronized(checkoutLock) {
        if (shoppingCart.isEmpty()) { onFailure("السلة فارغة"); return@synchronized }
        val storeId = activeStoreId.ifBlank { getCurrentStoreId() }
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (storeId.isBlank() || uid.isNullOrBlank()) { onFailure("جلسة المستخدم غير صالحة"); return@synchronized }

        val allowNegativeInventory = !SessionStore.isCashier(context) &&
            SessionStore.currentStorePrefs(context).getBoolean("allow_negative_inventory", false)
        val items = shoppingCart.map { it.copy(product = it.product.copy()) }
        val invalid = items.firstOrNull { item ->
            val local = productList.find { it.id == item.product.id }
            local == null || item.product.id.isBlank() || item.quantity <= 0.0 ||
                (!allowNegativeInventory && (local.stockQuantity < item.quantity))
        }
        if (invalid != null) { onFailure("الكمية المطلوبة غير متوفرة في المخزون المحلي"); return@synchronized }

        val timestamp = System.currentTimeMillis()
        val invoiceId = "INV-OFF-" + UUID.randomUUID().toString().replace("-", "").take(12).uppercase(Locale.US)
        var revenueTotal = 0.0
        var profitTotal = 0.0
        items.forEach { item ->
            val local = productList.first { it.id == item.product.id }
            local.stockQuantity -= item.quantity
            dbHelper.insertOrUpdateProduct(local)
            revenueTotal += item.product.sellingPrice * item.quantity
            profitTotal += (item.product.sellingPrice - item.product.purchasePrice) * item.quantity
            val sale = SaleRecord(
                saleId = "${invoiceId}_${item.product.id}", invoiceId = invoiceId,
                productId = item.product.id, staffUid = uid, productName = item.product.name,
                quantity = item.quantity, revenue = item.product.sellingPrice * item.quantity,
                profit = (item.product.sellingPrice - item.product.purchasePrice) * item.quantity, timestamp = timestamp
            )
            salesHistory.add(0, sale)
            dbHelper.insertSale(sale)
        }
        totalCashCollected += revenueTotal
        totalRealProfit += profitTotal
        addPendingOfflineSale(invoiceId, timestamp, uid, items)
        markOfflineDirty()
        saveCustomerAndFinancials()
        shoppingCart.clear()
        notifyDataChanged()
        onSuccess(buildInvoiceText(invoiceId, timestamp, items, pending = true))
    }

internal fun InventoryManager.syncPendingOfflineSales() {
        if (offlineSalesSyncInProgress || !hasNetwork() || activeStoreId.isBlank() || FirebaseAuth.getInstance().currentUser == null) return
        val array = pendingOfflineSalesSnapshot()
        if (array.length() == 0) return
        offlineSalesSyncInProgress = true

        fun process(index: Int) {
            val current = pendingOfflineSalesSnapshot()
            if (index >= current.length()) {
                offlineSalesSyncInProgress = false
                notifyDataChanged()
                if (isOfflineDirty() && hasNetwork()) autoSyncToCloud()
                return
            }
            val root = current.optJSONObject(index)
            if (root == null) { process(index + 1); return }
            val invoiceId = root.optString("invoiceId", "")
            setOfflineInvoiceState(invoiceId, "SYNCING")
            val items = pendingItemsFromJson(root)
            if (invoiceId.isBlank() || items.isEmpty()) {
                if (invoiceId.isNotBlank()) setOfflineInvoiceState(invoiceId, "CONFLICT", "بيانات الفاتورة المحلية غير صالحة")
                offlineSalesSyncInProgress = false
                notifyDataChanged()
                return
            }
            val original = shoppingCart.toList()
            shoppingCart.clear()
            shoppingCart.addAll(items)
            val prefs = SessionStore.currentStorePrefs(context)
            prefs.edit().putString("pending_checkout_invoice_id", invoiceId)
                .putString("pending_checkout_fingerprint", cartSnapshotFingerprint(items)).apply()
            checkoutCartAsync(
                onSuccess = {
                    setOfflineInvoiceState(invoiceId, "COMPLETED")
                    removePendingOfflineSale(invoiceId)
                    process(0)
                },
                onFailure = { message ->
                    shoppingCart.clear()
                    shoppingCart.addAll(original)
                    offlineSalesSyncInProgress = false
                    val conflict = message.contains("تعارض") || message.contains("نقص في المخزون") || message.contains("غير متوفر")
                    setOfflineInvoiceState(invoiceId, if (conflict) "CONFLICT" else "RETRY", message)
                    // Leave the queued sale untouched. A later connectivity event or manual retry can retry it.
                    notifyDataChanged()
                }
            )
        }
        process(0)
    }
