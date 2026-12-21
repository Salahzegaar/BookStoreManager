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
    if (storeListener != null || scopedStoreListeners.isNotEmpty() || realtimeSyncStarting) return
    realtimeSyncStarting = true
    val storeRef = FirebaseDatabase.getInstance().getReference("Kasebo_Stores").child(storeId)
    storeRef.child("ownerUid").get().addOnSuccessListener { ownerSnapshot ->
        if (activeStoreId != storeId || FirebaseAuth.getInstance().currentUser?.uid != uid) { realtimeSyncStarting = false; return@addOnSuccessListener }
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
            realtimeSyncStarting = false
            storeRef.addValueEventListener(listener)
        } else {
            storeRef.child("members").child(uid).get().addOnSuccessListener { member ->
                val active = member.child("active").getValue(Boolean::class.java) ?: false
                val role = member.child("role").getValue(String::class.java).orEmpty().lowercase()
                if (!member.exists() || !active || role !in listOf("admin", "cashier")) { realtimeSyncStarting = false; clearSession(); return@addOnSuccessListener }
                // Phase 0: members may not read the store root (owner-only),
                // so attach listeners only to child nodes this role may
                // read. Each listener is cheap: it only schedules the same
                // debounced, request-coalesced, role-scoped refetch below,
                // so several listeners still cause one fetch per change
                // burst instead of an N+1 fan-out.
                val memberNodes = mutableListOf("products", "sales", "customers", "members/$uid")
                if (role == "admin") {
                    // Financial nodes are owner/active-admin only; a cashier
                    // must never attach a listener to them.
                    memberNodes.addAll(listOf("expenses", "totalCash", "totalProfit"))
                }
                var pending = false
                val debounceMs = 400L
                val handler = android.os.Handler(android.os.Looper.getMainLooper())
                fun scheduleRefetch() {
                    if (activeStoreId != storeId || FirebaseAuth.getInstance().currentUser?.uid != uid || isOfflineDirty()) return
                    if (pending) return
                    pending = true
                    handler.postDelayed({
                        pending = false
                        if (activeStoreId != storeId || FirebaseAuth.getInstance().currentUser?.uid != uid || isOfflineDirty()) return@postDelayed
                        fetchDataFromFirebase(storeId, onUpdate) { android.util.Log.e("InventoryManager", it) }
                    }, debounceMs)
                }
                for (node in memberNodes) {
                    val childRef = storeRef.child(node)
                    val listener = object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            // Membership change (revoked / role changed):
                            // refetch re-validates membership and role and
                            // clears the session if no longer valid.
                            scheduleRefetch()
                        }
                        override fun onCancelled(error: DatabaseError) {
                            if (error.code != DatabaseError.PERMISSION_DENIED) return
                            // Only loss of the membership record itself or a
                            // core node ends the session. A denied financial
                            // node (e.g. admin demoted to cashier) just
                            // triggers a refetch under the current role.
                            if (node == "members/$uid" || node == "products") {
                                clearSession()
                            } else {
                                android.util.Log.e("InventoryManager", "member listener denied on $node; refetching with current role")
                                scheduleRefetch()
                            }
                        }
                    }
                    scopedStoreListeners.add(childRef to listener)
                    childRef.addValueEventListener(listener)
                }
                realtimeSyncStarting = false
            }.addOnFailureListener { realtimeSyncStarting = false; clearSession() }
        }
    }.addOnFailureListener {
        realtimeSyncStarting = false
        android.util.Log.e("InventoryManager", "تعذر التحقق من ملكية المتجر")
    }
}
