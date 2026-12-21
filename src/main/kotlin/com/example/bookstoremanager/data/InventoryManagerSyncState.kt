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

internal fun InventoryManager.removePendingDelete(type: String, id: String) {
        if (id.isBlank()) return
        val root = pendingDeletesSnapshot()
        val array = root.optJSONArray(type) ?: return
        val remaining = JSONArray()
        for (i in 0 until array.length()) {
            val value = array.optString(i)
            if (value.isNotBlank() && value != id) remaining.put(value)
        }
        if (remaining.length() == 0) root.remove(type) else root.put(type, remaining)
        syncPrefs().edit().putString(pendingDeletesKey(), root.toString()).apply()
    }

internal fun InventoryManager.clearPendingDeletes() {
        syncPrefs().edit().remove(pendingDeletesKey()).apply()
    }

internal fun InventoryManager.syncPendingDeletes(store: com.google.firebase.database.DatabaseReference, done: (DatabaseError?) -> Unit) {
        val root = pendingDeletesSnapshot()
        val types = listOf("products", "expenses", "customers")
        val pendingByType = types.mapNotNull { type ->
            val array = root.optJSONArray(type) ?: return@mapNotNull null
            val ids = mutableSetOf<String>()
            for (i in 0 until array.length()) {
                array.optString(i).takeIf { it.isNotBlank() }?.let { ids.add(it) }
            }
            if (ids.isEmpty()) null else type to ids
        }
        if (pendingByType.isEmpty()) { done(null); return }

        var remaining = pendingByType.size
        var firstError: DatabaseError? = null
        fun finish(error: DatabaseError?) {
            if (error != null && firstError == null) firstError = error
            remaining--
            if (remaining == 0) done(firstError)
        }
        for ((type, ids) in pendingByType) {
            store.child(type).runTransaction(object : Transaction.Handler {
                override fun doTransaction(data: MutableData): Transaction.Result {
                    val toDelete = data.children.filter { child ->
                        val key = child.key.orEmpty()
                        val id = child.child("id").value?.toString().orEmpty()
                        key in ids || id in ids
                    }.mapNotNull { it.key }
                    for (key in toDelete) data.child(key).value = null
                    return Transaction.success(data)
                }
                override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                    finish(error)
                }
            })
        }
    }

    /**
     * Switch the local cache to one store. Every store gets a different DB/file,
     * preventing one account from inheriting another account's offline cache.
     */
    // [SYNC]

fun InventoryManager.bindStore(storeId: String, startListener: Boolean = true) {
        val clean = storeId.trim()
        if (clean.isBlank()) return
        if (clean == activeStoreId) {
            // The Activity may call bindStore after Compose has already been created.
            // Reload the store-local cache and notify the UI so offline invoices/totals
            // are visible immediately after relaunch without requiring another restart.
            loadFromLocalDatabase()
            registerNetworkSync()
            if (isOfflineDirty() && hasNetwork()) {
                if (pendingOfflineSalesSnapshot().length() > 0) syncPendingOfflineSales()
                else autoSyncToCloud()
            }
            if (startListener) startRealtimeSync()
            notifyDataChanged()
            return
        }

        stopRealtimeSync()
        try { dbHelper.close() } catch (_: Exception) {}

        activeStoreId = clean
        dbHelper = LocalDatabaseHelper(context, databaseNameForStore(clean))
        jsonFile = jsonFileForStore(clean)
        loadFromLocalDatabase()
        registerNetworkSync()
        if (isOfflineDirty() && hasNetwork()) {
            if (pendingOfflineSalesSnapshot().length() > 0) syncPendingOfflineSales()
            else autoSyncToCloud()
        }

        if (startListener) startRealtimeSync()
    }

fun InventoryManager.clearSession() {
        stopRealtimeSync()
        activeStoreId = ""
        productList.clear()
        salesHistory.clear()
        expenseList.clear()
        customerList.clear()
        shoppingCart.clear()
        totalCashCollected = 0.0
        totalRealProfit = 0.0
    }

internal fun InventoryManager.stopRealtimeSync() {
        unregisterNetworkSync()
        // Invalidate every in-flight start callback, then remove every
        // stored listener unconditionally: gating removal on a non-blank
        // activeStoreId left live listeners behind after logout/switch
        // with no reference left to remove them by.
        realtimeSyncGeneration++
        storeListener?.let { listener -> storeListenerRef?.removeEventListener(listener) }
        scopedStoreListeners.forEach { (childRef, listener) -> childRef.removeEventListener(listener) }
        scopedStoreListeners.clear()
        storeListener = null
        storeListenerRef = null
        realtimeSyncStarting = false
    }

    // مزامنة غير مدمرة + دعم العمل دون اتصال: التعديلات المحلية تبقى محفوظة حتى عودة الشبكة.
    // [CLOUD]

fun InventoryManager.autoSyncToCloud(onComplete: ((Boolean, String?) -> Unit)? = null) {
        synchronized(syncLock) {
            val storeId = activeStoreId.ifBlank { getCurrentStoreId() }
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (storeId.isBlank() || uid.isNullOrBlank()) return

            markOfflineDirty()
            if (!hasNetwork()) {
                onComplete?.invoke(false, "لا يوجد اتصال بالإنترنت. تم حفظ التعديل محلياً وسيتم رفعه تلقائياً عند عودة الاتصال.")
                return
            }
            if (pendingOfflineSalesSnapshot().length() > 0) {
                if (!offlineSalesSyncInProgress) syncPendingOfflineSales()
                onComplete?.invoke(false, "توجد مبيعات محلية بانتظار التأكيد على الخادم.")
                return
            }
            if (syncInProgress) {
                onComplete?.invoke(false, "المزامنة قيد التنفيذ.")
                return
            }
            syncInProgress = true

            try {
                val store = FirebaseDatabase.getInstance().getReference("Kasebo_Stores").child(storeId)
                if (SessionStore.isCashier(context)) {
                    // Cashier mutations are committed through the dedicated checkout path.
                    syncInProgress = false
                    onComplete?.invoke(true, null)
                    return@synchronized
                }
                val generationAtStart = localChangeGeneration
                var remaining = 6
                var firstError: String? = null
                fun done(error: DatabaseError?) {
                    if (error != null && firstError == null) firstError = error.message
                    remaining--
                    if (remaining == 0) {
                        syncInProgress = false
                        val success = firstError == null
                        if (success && localChangeGeneration == generationAtStart) {
                            clearPendingDeletes()
                            clearOfflineDirty()
                        }
                        onComplete?.invoke(success, firstError)
                        if (success && localChangeGeneration != generationAtStart && hasNetwork()) {
                            autoSyncToCloud()
                        }
                    }
                }
                mergeProductsToCloud(store.child("products"), ::done)
                mergeSalesToCloud(store.child("sales"), ::done)
                mergeExpensesToCloud(store.child("expenses"), ::done)
                mergeCustomersToCloud(store.child("customers"), ::done)
                syncPendingDeletes(store, ::done)
                store.updateChildren(
                    hashMapOf<String, Any>(
                        "totalCash" to getTotalCashCollected(),
                        "totalProfit" to getTotalRealProfit()
                    )
                ).addOnSuccessListener { done(null) }
                    .addOnFailureListener { done(DatabaseError.fromException(it)) }
            } catch (e: Exception) {
                syncInProgress = false
                onComplete?.invoke(false, e.message ?: "تعذر مزامنة البيانات")
            }
        }
    }
