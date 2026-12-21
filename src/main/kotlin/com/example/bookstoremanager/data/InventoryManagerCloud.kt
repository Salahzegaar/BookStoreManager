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
    // Every async callback below re-checks this generation plus store/user
    // identity, so a callback from a previous store/user session can never
    // attach listeners, reset the starting flag, or clear a newer session.
    val generation = ++realtimeSyncGeneration
    fun isCurrentSession(): Boolean =
        generation == realtimeSyncGeneration &&
            activeStoreId == storeId &&
            FirebaseAuth.getInstance().currentUser?.uid == uid
    val storeRef = FirebaseDatabase.getInstance().getReference("Kasebo_Stores").child(storeId)
    storeRef.child("ownerUid").get().addOnSuccessListener { ownerSnapshot ->
        if (!isCurrentSession()) return@addOnSuccessListener
        if (ownerSnapshot.getValue(String::class.java) == uid) {
            syncSessionRole(storeId, uid, "Admin")
            var latestSnapshot: DataSnapshot? = null
            var applyScheduled = false
            val ownerHandler = android.os.Handler(android.os.Looper.getMainLooper())
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!isCurrentSession()) return
                    if (isOfflineDirty()) { if (hasNetwork()) autoSyncToCloud(); return }
                    // Coalesce bursts: parse/persist only the newest snapshot once per 250ms window.
                    latestSnapshot = snapshot
                    if (applyScheduled) return
                    applyScheduled = true
                    ownerHandler.postDelayed({
                        applyScheduled = false
                        val snap = latestSnapshot ?: return@postDelayed
                        latestSnapshot = null
                        if (!isCurrentSession() || isOfflineDirty()) return@postDelayed
                        applyFullStoreSnapshot(snap, onUpdate, { android.util.Log.e("InventoryManager", it) }, storeId, uid)
                    }, 250L)
                }
                override fun onCancelled(error: DatabaseError) {
                    if (error.code == DatabaseError.PERMISSION_DENIED && isCurrentSession()) clearSession()
                }
            }
            storeListener = listener
            storeListenerRef = storeRef
            realtimeSyncStarting = false
            storeRef.addValueEventListener(listener)
        } else {
            storeRef.child("members").child(uid).get().addOnSuccessListener { member ->
                if (!isCurrentSession()) return@addOnSuccessListener
                val active = member.child("active").getValue(Boolean::class.java) ?: false
                val role = member.child("role").getValue(String::class.java).orEmpty().lowercase()
                if (!member.exists() || !active || role !in listOf("admin", "cashier")) { realtimeSyncStarting = false; clearSession(); return@addOnSuccessListener }
                syncSessionRole(storeId, uid, if (role == "admin") "Admin" else "Cashier")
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
                    if (!isCurrentSession() || isOfflineDirty()) return
                    if (pending) return
                    pending = true
                    handler.postDelayed({
                        pending = false
                        if (!isCurrentSession() || isOfflineDirty()) return@postDelayed
                        fetchDataFromFirebase(storeId, onUpdate) { android.util.Log.e("InventoryManager", it) }
                    }, debounceMs)
                }
                for (node in memberNodes) {
                    val childRef = storeRef.child(node)
                    val listener = object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            if (!isCurrentSession()) return
                            if (node == "members/$uid") {
                                val nowActive = snapshot.child("active").getValue(Boolean::class.java) ?: false
                                val nowRole = snapshot.child("role").getValue(String::class.java).orEmpty().lowercase()
                                if (!snapshot.exists() || !nowActive || nowRole !in listOf("admin", "cashier")) {
                                    clearSession()
                                    return
                                }
                                val nowSessionRole = if (nowRole == "admin") "Admin" else "Cashier"
                                if (SessionStore.role(context) != nowSessionRole) {
                                    // Demotion/promotion mid-session: sync
                                    // the local role (dashboard financial
                                    // visibility) and rebuild listener
                                    // scope for the new role immediately,
                                    // without waiting for re-login.
                                    syncSessionRole(storeId, uid, nowSessionRole)
                                    stopRealtimeSync()
                                    startRealtimeSync(onUpdate)
                                    scheduleRefetchAfterRestart(storeId, onUpdate)
                                    return
                                }
                            }
                            scheduleRefetch()
                        }
                        override fun onCancelled(error: DatabaseError) {
                            if (error.code != DatabaseError.PERMISSION_DENIED || !isCurrentSession()) return
                            // Loss of the membership record or any core node
                            // (products/sales/customers) ends the session:
                            // silently keeping stale sales/customers data
                            // is worse than a clean re-login. A denied
                            // financial node (e.g. admin demoted to
                            // cashier) just triggers a refetch under the
                            // current role, which also resyncs the role
                            // and listener scope.
                            if (node in listOf("members/$uid", "products", "sales", "customers")) {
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
            }.addOnFailureListener {
                if (isCurrentSession()) { realtimeSyncStarting = false; clearSession() }
            }
        }
    }.addOnFailureListener {
        if (isCurrentSession()) realtimeSyncStarting = false
        android.util.Log.e("InventoryManager", "تعذر التحقق من ملكية المتجر")
    }
}

/**
 * Keep the local session role in step with the server role so dashboard
 * financial visibility and listener scope follow demotion/promotion during
 * a session. Only touches the session when it still belongs to this
 * store/user; unknown roles are stored blank (least privilege).
 */
internal fun InventoryManager.syncSessionRole(storeId: String, uid: String, sessionRole: String) {
    if (SessionStore.storeId(context) != storeId || SessionStore.uid(context) != uid) return
    if (SessionStore.role(context) == sessionRole) return
    SessionStore.save(context, storeId, uid, sessionRole)
    notifyDataChanged()
}

private fun InventoryManager.scheduleRefetchAfterRestart(storeId: String, onUpdate: () -> Unit) {
    // The listeners that would have scheduled this refetch were just
    // replaced for the new role; fetch once so data and totals match it.
    fetchDataFromFirebase(storeId, onUpdate) { android.util.Log.e("InventoryManager", it) }
}
