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

internal fun InventoryManager.mergeProductsToCloud(ref: com.google.firebase.database.DatabaseReference, done: (DatabaseError?) -> Unit) {
        val local = productList.toList()
        if (local.isEmpty()) { done(null); return }
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(data: MutableData): Transaction.Result {
                for (product in local) {
                    if (product.id.isBlank()) continue
                    val existing = data.children.firstOrNull {
                        it.child("id").value?.toString() == product.id || it.key == product.id
                    }
                    val target = existing ?: data.child(product.id)
                    target.value = product
                }
                return Transaction.success(data)
            }
            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error != null) android.util.Log.e("InventoryManager", error.message)
                done(error)
            }
        })
    }

internal fun InventoryManager.mergeSalesToCloud(ref: com.google.firebase.database.DatabaseReference, done: (DatabaseError?) -> Unit) {
        val pendingInvoices = pendingOfflineInvoiceIds()
        val local = salesHistory.filter { it.invoiceId.isBlank() || it.invoiceId !in pendingInvoices }.toList()
        if (local.isEmpty()) { done(null); return }
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(data: MutableData): Transaction.Result {
                for (sale in local) {
                    val saleId = sale.saleId.ifBlank { "LEGACY-${sale.timestamp}-${sale.productId}" }
                    val existing = data.children.firstOrNull {
                        it.child("saleId").value?.toString() == saleId || it.key == saleId
                    }
                    val target = existing ?: data.child(saleId)
                    target.value = sale.copy(saleId = saleId)
                }
                return Transaction.success(data)
            }
            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error != null) android.util.Log.e("InventoryManager", error.message)
                done(error)
            }
        })
    }

internal fun InventoryManager.mergeExpensesToCloud(ref: com.google.firebase.database.DatabaseReference, done: (DatabaseError?) -> Unit) {
        val local = expenseList.toList()
        if (local.isEmpty()) { done(null); return }
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(data: MutableData): Transaction.Result {
                for (expense in local) {
                    if (expense.id.isBlank()) continue
                    val target = data.children.firstOrNull { it.child("id").value?.toString() == expense.id }
                        ?: data.child(expense.id)
                    target.value = expense
                }
                return Transaction.success(data)
            }
            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error != null) android.util.Log.e("InventoryManager", error.message)
                done(error)
            }
        })
    }


internal fun InventoryManager.syncCustomerDebtRecordToCloud(
    customerId: String, record: DebtRecord, done: ((Boolean, String?) -> Unit)? = null
) {
    val storeId = activeStoreId.ifBlank { getCurrentStoreId() }
    if (storeId.isBlank() || customerId.isBlank() || record.id.isBlank()) {
        done?.invoke(false, "بيانات الدين غير مكتملة"); return
    }
    val ref = FirebaseDatabase.getInstance().getReference("Kasebo_Stores")
        .child(storeId).child("customers").child(customerId).child("records").child(record.id)
    ref.setValue(record).addOnSuccessListener { done?.invoke(true, null) }
        .addOnFailureListener { done?.invoke(false, it.message ?: "تعذر مزامنة سجل الدين") }
}

internal fun InventoryManager.syncDeletedCustomerDebtRecordToCloud(
    customerId: String, recordId: String, done: ((Boolean, String?) -> Unit)? = null
) {
    val storeId = activeStoreId.ifBlank { getCurrentStoreId() }
    if (storeId.isBlank() || customerId.isBlank() || recordId.isBlank()) {
        done?.invoke(false, "بيانات الحذف غير مكتملة"); return
    }
    val ref = FirebaseDatabase.getInstance().getReference("Kasebo_Stores")
        .child(storeId).child("customers").child(customerId).child("records").child(recordId)
    ref.removeValue().addOnSuccessListener { done?.invoke(true, null) }
        .addOnFailureListener { done?.invoke(false, it.message ?: "تعذر حذف سجل الدين من السحابة") }
}

internal fun InventoryManager.mergeCustomersToCloud(ref: com.google.firebase.database.DatabaseReference, done: (DatabaseError?) -> Unit) {
        val local = customerList.toList()
        if (local.isEmpty()) { done(null); return }
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(data: MutableData): Transaction.Result {
                for (customer in local) {
                    if (customer.id.isBlank()) continue
                    val target = data.children.firstOrNull { it.child("id").value?.toString() == customer.id }
                        ?: data.child(customer.id)
                    target.value = customer
                }
                return Transaction.success(data)
            }
            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error != null) android.util.Log.e("InventoryManager", error.message)
                done(error)
            }
        })
    }

fun InventoryManager.startRealtimeSync(onUpdate: () -> Unit = {}) {
    val storeId = activeStoreId.ifBlank { getCurrentStoreId() }
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (storeId.isBlank() || uid.isNullOrBlank()) return
    if (storeListener != null || scopedStoreListeners.isNotEmpty()) return
    val storeRef = FirebaseDatabase.getInstance().getReference("Kasebo_Stores").child(storeId)
    storeRef.child("ownerUid").get().addOnSuccessListener { ownerSnapshot ->
        if (activeStoreId != storeId || FirebaseAuth.getInstance().currentUser?.uid != uid) return@addOnSuccessListener
        if (ownerSnapshot.getValue(String::class.java) == uid) {
            var latestSnapshot: DataSnapshot? = null
            var applyScheduled = false
            val ownerHandler = android.os.Handler(android.os.Looper.getMainLooper())
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (activeStoreId != storeId || FirebaseAuth.getInstance().currentUser?.uid != uid) return
                    if (isOfflineDirty()) { if (hasNetwork()) autoSyncToCloud(); return }
                    // Coalesce bursts: parse/persist only the newest snapshot once per 250ms window.
                    latestSnapshot = snapshot
                    if (applyScheduled) return
                    applyScheduled = true
                    ownerHandler.postDelayed({
                        applyScheduled = false
                        val snap = latestSnapshot ?: return@postDelayed
                        latestSnapshot = null
                        if (activeStoreId != storeId || FirebaseAuth.getInstance().currentUser?.uid != uid || isOfflineDirty()) return@postDelayed
                        applyFullStoreSnapshot(snap, onUpdate, { android.util.Log.e("InventoryManager", it) })
                    }, 250L)
                }
                override fun onCancelled(error: DatabaseError) { if (error.code == DatabaseError.PERMISSION_DENIED) clearSession() }
            }
            storeListener = listener
            storeRef.addValueEventListener(listener)
        } else {
            storeRef.child("members").child(uid).get().addOnSuccessListener { member ->
                val active = member.child("active").getValue(Boolean::class.java) ?: false
                val role = member.child("role").getValue(String::class.java).orEmpty().lowercase()
                if (!member.exists() || !active || role !in listOf("admin", "cashier")) { clearSession(); return@addOnSuccessListener }
                // IMPORTANT (perf): do NOT attach one listener per node that re-fetches the whole store.
                // That caused an N+1-style fan-out (6 listeners -> 6 full multi-node reads per change).
                // A single root listener gives one snapshot per change; we debounce locally.
                var pending = false
                val debounceMs = 400L
                val handler = android.os.Handler(android.os.Looper.getMainLooper())
                val listener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        if (activeStoreId != storeId || FirebaseAuth.getInstance().currentUser?.uid != uid || isOfflineDirty()) return
                        if (pending) return
                        pending = true
                        handler.postDelayed({
                            pending = false
                            if (activeStoreId != storeId || FirebaseAuth.getInstance().currentUser?.uid != uid || isOfflineDirty()) return@postDelayed
                            fetchDataFromFirebase(storeId, onUpdate) { android.util.Log.e("InventoryManager", it) }
                        }, debounceMs)
                    }
                    override fun onCancelled(error: DatabaseError) { if (error.code == DatabaseError.PERMISSION_DENIED) clearSession() }
                }
                scopedStoreListeners.add(storeRef to listener)
                storeRef.addValueEventListener(listener)
                fetchDataFromFirebase(storeId, onUpdate) { android.util.Log.e("InventoryManager", it) }
            }.addOnFailureListener { clearSession() }
        }
    }.addOnFailureListener { android.util.Log.e("InventoryManager", "تعذر التحقق من ملكية المتجر") }
}
