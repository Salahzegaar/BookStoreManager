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
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private const val FIREBASE_TIMEOUT_MS = 15000L

// ---- Duplicate-request coalescing -------------------------------------------------
// Startup, order updates, foreground and the realtime listener can all ask for a full
// store fetch at the same moment. Concurrent callers for the same store now share ONE
// network fetch; every caller's callback still fires when it completes.
private const val FETCH_STALE_MS = 20000L
private val fetchWaiters = HashMap<String, MutableList<Pair<() -> Unit, (String) -> Unit>>>()
private val fetchStartedAt = HashMap<String, Long>()

private fun drainFetchWaiters(key: String): List<Pair<() -> Unit, (String) -> Unit>> =
    synchronized(fetchWaiters) { fetchWaiters.remove(key)?.toList() ?: emptyList() }

// A fetch result may only be applied while the same store/user session is
// still active; after a store switch or logout the result is dropped so
// old-store data can never land in the new store's cache.
internal fun InventoryManager.isFetchSessionCurrent(storeId: String, uid: String): Boolean =
    activeStoreId == storeId && FirebaseAuth.getInstance().currentUser?.uid == uid

// Serialised background writer for the local SQLite cache (keeps heavy writes off the UI thread).
private val localPersistExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

private fun <T> com.google.android.gms.tasks.Task<T>.awaitWithTimeout(timeoutMs: Long = FIREBASE_TIMEOUT_MS): T {
    return try {
        Tasks.await(this, timeoutMs, TimeUnit.MILLISECONDS)
    } catch (e: TimeoutException) {
        throw RuntimeException("انتهت مهلة الاتصال (${timeoutMs}ms)", e)
    }
}

private inline fun <T> logDurationMs(label: String, block: () -> T): T {
    val start = System.currentTimeMillis()
    return try {
        block()
    } finally {
        android.util.Log.d("PerfTimer", "$label took ${System.currentTimeMillis() - start}ms")
    }
}

fun InventoryManager.syncToFirebase(storeId: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        try {
            if (storeId.isBlank() || FirebaseAuth.getInstance().currentUser?.uid.isNullOrBlank()) {
                onFailure("جلسة المستخدم غير صالحة.")
                return
            }
            bindStore(storeId, startListener = false)
            if (SessionStore.isCashier(context)) {
                onSuccess()
                return
            }
            autoSyncToCloud { success, error ->
                if (!success) {
                    onFailure(error ?: "تعذر مزامنة البيانات")
                    return@autoSyncToCloud
                }
                val database = FirebaseDatabase.getInstance().getReference("Kasebo_Stores").child(storeId)
                database.updateChildren(
                    hashMapOf<String, Any>(
                        "totalCash" to getTotalCashCollected(),
                        "totalProfit" to getTotalRealProfit()
                    )
                ).addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { e -> onFailure(e.message ?: "تعذر حفظ الإجماليات") }
            }
        } catch (e: Exception) { onFailure(e.message ?: "خطأ غير متوقع") }
    }

fun InventoryManager.fetchDataFromFirebase(storeId: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
    val key = storeId.trim()
    val shouldStart = synchronized(fetchWaiters) {
        val waiters = fetchWaiters.getOrPut(key) { mutableListOf() }
        val now = System.currentTimeMillis()
        // A fetch older than FETCH_STALE_MS is treated as hung so it can never block new ones.
        val start = waiters.isEmpty() || now - (fetchStartedAt[key] ?: 0L) > FETCH_STALE_MS
        waiters.add(onSuccess to onFailure)
        if (start) fetchStartedAt[key] = now
        start
    }
    if (!shouldStart) {
        android.util.Log.d("PerfTimer", "fetchDataFromFirebase coalesced into in-flight request")
        return
    }
    fetchDataFromFirebaseNow(
        key,
        { drainFetchWaiters(key).forEach { it.first() } },
        { message -> drainFetchWaiters(key).forEach { it.second(message) } }
    )
}

private fun InventoryManager.fetchDataFromFirebaseNow(storeId: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
    val cleanStoreId = storeId.trim()
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    if (cleanStoreId.isBlank() || uid.isNullOrBlank()) { onFailure("جلسة المستخدم غير صالحة."); return }
    bindStore(cleanStoreId, startListener = false)
    val store = FirebaseDatabase.getInstance().getReference("Kasebo_Stores").child(cleanStoreId)
    val startedAt = System.currentTimeMillis()

    store.child("ownerUid").get().addOnSuccessListener { ownerSnapshot ->
        if (!isFetchSessionCurrent(cleanStoreId, uid)) {
            onFailure("تم تبديل المتجر أثناء التحديث، فلم تُطبَّق نتيجة المتجر السابق.")
            return@addOnSuccessListener
        }
        if (!ownerSnapshot.exists()) { onFailure("لم يتم العثور على متجر بهذا الكود."); return@addOnSuccessListener }
        if (ownerSnapshot.getValue(String::class.java) == uid) {
            syncSessionRole(cleanStoreId, uid, "Admin")
            store.get().addOnSuccessListener { snapshot ->
                android.util.Log.d("PerfTimer", "fetchDataFromFirebase(owner/full) network ${System.currentTimeMillis() - startedAt}ms; parsing async")
                applyFullStoreSnapshot(snapshot, {
                    android.util.Log.d("PerfTimer", "fetchDataFromFirebase(owner/full) total ${System.currentTimeMillis() - startedAt}ms")
                    onSuccess()
                }, onFailure, cleanStoreId, uid)
            }
                .addOnFailureListener { onFailure("تعذر تحديث بيانات المتجر الآن: ${it.message ?: "لا يوجد اتصال"}. تم الاحتفاظ بالبيانات المحلية.") }
            return@addOnSuccessListener
        }
        store.child("members").child(uid).get().addOnSuccessListener { member ->
            if (!isFetchSessionCurrent(cleanStoreId, uid)) {
                onFailure("تم تبديل المتجر أثناء التحديث، فلم تُطبَّق نتيجة المتجر السابق.")
                return@addOnSuccessListener
            }
            val active = member.child("active").getValue(Boolean::class.java) ?: false
            val role = member.child("role").getValue(String::class.java).orEmpty().lowercase()
            if (!member.exists() || !active || role !in listOf("admin", "cashier")) {
                clearSession(); onFailure("لا تملك صلاحية الوصول إلى هذا المتجر."); return@addOnSuccessListener
            }
            // Sync the local session role with the server role so a
            // demotion/promotion mid-session updates dashboard financial
            // visibility and listener scope without re-login.
            val sessionRole = if (role == "admin") "Admin" else "Cashier"
            val roleChanged = SessionStore.storeId(context) == cleanStoreId &&
                SessionStore.uid(context) == uid &&
                SessionStore.role(context) != sessionRole
            syncSessionRole(cleanStoreId, uid, sessionRole)
            if (roleChanged && (storeListener != null || scopedStoreListeners.isNotEmpty())) {
                stopRealtimeSync()
                startRealtimeSync()
            }
            loadMemberScopedStore(store, cleanStoreId, uid, role, onSuccess, onFailure, startedAt)
        }.addOnFailureListener { onFailure("تعذر التحقق من عضوية المتجر.") }
    }.addOnFailureListener { onFailure("تعذر التحقق من المتجر: ${it.message ?: "خطأ اتصال"}") }
}

private fun InventoryManager.loadMemberScopedStore(
    store: com.google.firebase.database.DatabaseReference,
    storeId: String,
    uid: String,
    role: String,
    onSuccess: () -> Unit,
    onFailure: (String) -> Unit,
    startedAt: Long = System.currentTimeMillis()
) {
    // Parallel fetch instead of 6 sequential nested .get() calls (biggest latency win).
    Thread {
        try {
            val t0 = System.currentTimeMillis()
            // Phase 0: financial nodes are owner/active-admin only in the
            // rules. Cashiers must not even attempt to read them, and a
            // denied/skipped financial read must never fail the whole load.
            val canReadFinancials = role == "admin"
            val productsTask = store.child("products").get()
            val salesTask = store.child("sales").get()
            val customersTask = store.child("customers").get()
            val expensesTask = if (canReadFinancials) store.child("expenses").get() else null
            val cashTask = if (canReadFinancials) store.child("totalCash").get() else null
            val profitTask = if (canReadFinancials) store.child("totalProfit").get() else null
            Tasks.await(
                Tasks.whenAllComplete(
                    listOfNotNull(productsTask, salesTask, customersTask, expensesTask, cashTask, profitTask)
                ),
                FIREBASE_TIMEOUT_MS,
                TimeUnit.MILLISECONDS
            )
            android.util.Log.d("PerfTimer", "loadMemberScopedStore parallel network ${System.currentTimeMillis() - t0}ms")

            val productsSnap = if (productsTask.isSuccessful) productsTask.result else throw (productsTask.exception ?: RuntimeException("تعذر قراءة المنتجات."))
            val salesSnap = if (salesTask.isSuccessful) salesTask.result else throw (salesTask.exception ?: RuntimeException("تعذر قراءة المبيعات."))
            val customersSnap = if (customersTask.isSuccessful) customersTask.result else throw (customersTask.exception ?: RuntimeException("تعذر قراءة العملاء."))
            // Financial snapshots are optional: skipped for cashiers, and a
            // denied read for an admin degrades to empty/zero instead of
            // failing products/sales/customers loading.
            val expensesSnap = expensesTask?.takeIf { it.isSuccessful }?.result
            val cashSnap = cashTask?.takeIf { it.isSuccessful }?.result
            val profitSnap = profitTask?.takeIf { it.isSuccessful }?.result

            val parseStart = System.currentTimeMillis()
            val products = productsSnap.children.mapNotNull { parseProductSnapshot(it) }
            val sales = salesSnap.children.mapNotNull { parseSaleSnapshot(it) }
            val expenses = expensesSnap?.children?.mapNotNull { parseExpenseSnapshot(it) } ?: emptyList()
            val customers = customersSnap.children.map { cSnap ->
                val cust = CustomerAccount(
                    id = cSnap.child("id").value?.toString() ?: cSnap.key.orEmpty(),
                    name = cSnap.child("name").value?.toString() ?: "",
                    lastName = cSnap.child("lastName").value?.toString() ?: cSnap.child("last").value?.toString() ?: "",
                    phone = cSnap.child("phone").value?.toString() ?: "",
                    socialMedia = cSnap.child("socialMedia").value?.toString() ?: cSnap.child("social").value?.toString() ?: ""
                )
                for (rSnap in cSnap.child("records").children) cust.records.add(DebtRecord(
                    id = rSnap.child("id").value?.toString() ?: rSnap.key.orEmpty(),
                    title = rSnap.child("title").value?.toString() ?: "",
                    amount = rSnap.child("amount").value?.toString()?.toDoubleOrNull() ?: 0.0,
                    isReceivable = rSnap.child("receivable").value as? Boolean ?: (rSnap.child("isRec").value as? Boolean ?: rSnap.child("isReceivable").value as? Boolean ?: true),
                    timestamp = rSnap.child("timestamp").value?.toString()?.toLongOrNull() ?: 0L,
                    createdByUid = rSnap.child("createdByUid").value?.toString() ?: "",
                    paymentMethod = rSnap.child("paymentMethod").value?.toString() ?: ""
                ))
                cust
            }
            // Never synthesize financial totals from sales for a cashier:
            // 0 here means "not available to this role", and the dashboard
            // hides the financial card for cashiers instead of showing a
            // fabricated total as real.
            val totalCash = cashSnap?.value?.toString()?.toDoubleOrNull() ?: 0.0
            val totalProfit = profitSnap?.value?.toString()?.toDoubleOrNull() ?: 0.0
            android.util.Log.d("PerfTimer", "loadMemberScopedStore parse ${System.currentTimeMillis() - parseStart}ms (p=${products.size} s=${sales.size} e=${expenses.size} c=${customers.size})")

            Handler(Looper.getMainLooper()).post {
                if (!isFetchSessionCurrent(storeId, uid)) {
                    onFailure("تم تبديل المتجر أثناء التحديث، فلم تُطبَّق نتيجة المتجر السابق.")
                    return@post
                }
                totalCashCollected = totalCash
                totalRealProfit = totalProfit
                replaceLocalData(products, sales, expenses, customers)
                android.util.Log.d("PerfTimer", "loadMemberScopedStore total ${System.currentTimeMillis() - startedAt}ms")
                onSuccess()
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post {
                onFailure("تعذر قراءة بيانات المتجر: ${e.message ?: "خطأ اتصال"}")
            }
        }
    }.start()
}

internal fun InventoryManager.applyFullStoreSnapshot(
    snapshot: DataSnapshot,
    onSuccess: () -> Unit,
    onFailure: (String) -> Unit,
    expectedStoreId: String? = null,
    expectedUid: String? = null
) {
    if (!snapshot.exists()) { onFailure("لم يتم العثور على متجر بهذا الكود."); return }
    if (expectedStoreId != null && expectedUid != null && !isFetchSessionCurrent(expectedStoreId, expectedUid)) {
        onFailure("تم تبديل المتجر أثناء التحديث، فلم تُطبَّق نتيجة المتجر السابق.")
        return
    }
    // Parse/persist off the Firebase callback thread to avoid blocking UI on large stores.
    Thread {
        try {
            val t0 = System.currentTimeMillis()
            val totalCash = snapshot.child("totalCash").value?.toString()?.toDoubleOrNull() ?: 0.0
            val totalProfit = snapshot.child("totalProfit").value?.toString()?.toDoubleOrNull() ?: 0.0
            val products = snapshot.child("products").children.mapNotNull { parseProductSnapshot(it) }
            val sales = snapshot.child("sales").children.mapNotNull { parseSaleSnapshot(it) }
            val expenses = snapshot.child("expenses").children.mapNotNull { parseExpenseSnapshot(it) }
            val customers = snapshot.child("customers").children.map { cSnap ->
                val cust = CustomerAccount(
                    id = cSnap.child("id").value?.toString() ?: cSnap.key.orEmpty(),
                    name = cSnap.child("name").value?.toString() ?: "",
                    lastName = cSnap.child("lastName").value?.toString() ?: cSnap.child("last").value?.toString() ?: "",
                    phone = cSnap.child("phone").value?.toString() ?: "",
                    socialMedia = cSnap.child("socialMedia").value?.toString() ?: cSnap.child("social").value?.toString() ?: ""
                )
                for (rSnap in cSnap.child("records").children) cust.records.add(DebtRecord(
                    id = rSnap.child("id").value?.toString() ?: rSnap.key.orEmpty(),
                    title = rSnap.child("title").value?.toString() ?: "",
                    amount = rSnap.child("amount").value?.toString()?.toDoubleOrNull() ?: 0.0,
                    isReceivable = rSnap.child("receivable").value as? Boolean ?: (rSnap.child("isRec").value as? Boolean ?: rSnap.child("isReceivable").value as? Boolean ?: true),
                    timestamp = rSnap.child("timestamp").value?.toString()?.toLongOrNull() ?: 0L,
                    createdByUid = rSnap.child("createdByUid").value?.toString() ?: "",
                    paymentMethod = rSnap.child("paymentMethod").value?.toString() ?: ""
                ))
                cust
            }
            android.util.Log.d("PerfTimer", "applyFullStoreSnapshot parse ${System.currentTimeMillis()-t0}ms (p=${products.size} s=${sales.size} e=${expenses.size} c=${customers.size})")
            Handler(Looper.getMainLooper()).post {
                if (expectedStoreId != null && expectedUid != null && !isFetchSessionCurrent(expectedStoreId, expectedUid)) {
                    onFailure("تم تبديل المتجر أثناء التحديث، فلم تُطبَّق نتيجة المتجر السابق.")
                    return@post
                }
                totalCashCollected = totalCash
                totalRealProfit = totalProfit
                replaceLocalData(products, sales, expenses, customers)
                onSuccess()
            }
        } catch (e: Exception) {
            Handler(Looper.getMainLooper()).post { onFailure("خطأ أثناء معالجة بيانات المتجر: ${e.message}") }
        }
    }.start()
}

private fun InventoryManager.replaceLocalData(
    products: List<Product>, sales: List<SaleRecord>, expenses: List<ExpenseRecord>, customers: List<CustomerAccount>
) {
    val t0 = System.currentTimeMillis()
    productList.clear(); productList.addAll(products)
    salesHistory.clear(); salesHistory.addAll(sales)
    expenseList.clear(); expenseList.addAll(expenses)
    customerList.clear(); customerList.addAll(customers)
    // SQLite rewrite (delete-all + re-insert) was running on the main thread on every sync.
    val productsCopy = products.toList()
    val salesCopy = sales.toList()
    val expensesCopy = expenses.toList()
    // Capture this store's helper now: reading dbHelper inside the
    // background task could write this store's data into a newly bound
    // store's database after a switch.
    val persistHelper = dbHelper
    localPersistExecutor.execute {
        try {
            val persistStart = System.currentTimeMillis()
            persistHelper.replaceProducts(productsCopy)
            persistHelper.replaceTransactions(salesCopy, expensesCopy)
            android.util.Log.d("PerfTimer", "sqlite persist (background) ${System.currentTimeMillis() - persistStart}ms")
        } catch (e: Exception) {
            android.util.Log.e("InventoryManager", "local persist failed: ${e.message}")
        }
    }
    saveCustomerAndFinancials()
    notifyDataChanged()
    android.util.Log.d("PerfTimer", "replaceLocalData+localPersist ${System.currentTimeMillis()-t0}ms")
}


    // [XLSX] — منطق الاستيراد منقول إلى SpreadsheetXlsxImporter (استخراج صف)؛
    // نفس نمط ProductCsvImporter تماماً: تفويض بسيط بتوقيع عام مطابق حرفياً.
