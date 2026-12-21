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

class InventoryManager(internal val context: Context) {
    internal var activeStoreId: String = ""
    internal var dbHelper = LocalDatabaseHelper(context, "kasebo_guest.db")
    internal var jsonFile = File(context.filesDir, "kasebo_guest.json")
    internal var storeListener: ValueEventListener? = null
    internal var storeListenerRef: com.google.firebase.database.DatabaseReference? = null
    internal val scopedStoreListeners = mutableListOf<Pair<com.google.firebase.database.DatabaseReference, ValueEventListener>>()
    internal var realtimeSyncStarting = false
    // Incremented on every start/stop so async callbacks from a previous
    // store/user session can never attach listeners or clear a newer session.
    internal var realtimeSyncGeneration = 0L

    internal val productList = mutableListOf<Product>()
    internal val salesHistory = mutableListOf<SaleRecord>()
    internal val expenseList = mutableListOf<ExpenseRecord>()
    internal val customerList = mutableListOf<CustomerAccount>()
    internal val shoppingCart = mutableListOf<CartItem>()

    internal var totalCashCollected = 0.0
    internal var totalRealProfit = 0.0
    internal val checkoutLock = Any()
    internal val syncLock = Any()
    internal var networkCallback: ConnectivityManager.NetworkCallback? = null
    internal var syncInProgress = false
    internal var localChangeGeneration = 0L
    internal val syncPrefsName = "offline_sync_state"
    internal val offlineSalesKeyPrefix = "pending_offline_sales_"
    internal val offlineInvoiceStatesKeyPrefix = "offline_invoice_states_"
    internal var offlineSalesSyncInProgress = false
    internal var dataChangedCallback: (() -> Unit)? = null

    init {
        val storeId = getCurrentStoreId()
        if (storeId.isNotBlank() && FirebaseAuth.getInstance().currentUser != null) {
            bindStore(storeId, startListener = false)
        }
    }

}
