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

    // ========================================================
    // ⚠️ الأسطر التي سقطت في الكود السابق وأدت إلى الـ 442 خطأ! ⚠️
    // ========================================================

fun InventoryManager.getTotalStoreReceivable(): Double = customerList.sumOf { maxOf(0.0, it.getNetBalance()) }

fun InventoryManager.getTotalStorePayable(): Double = 0.0

    /**
     * Permanently clears sales/expenses/invoice archive data for the active store.
     * The operation is intentionally online-only: local data is not cleared until
     * Firebase confirms deletion, so a disconnected device can never appear to have
     * permanently deleted cloud records that still exist on the server.
     */

fun InventoryManager.resetDailyDataAsync(onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val storeId = activeStoreId.ifBlank { getCurrentStoreId() }
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (storeId.isBlank() || uid.isNullOrBlank()) {
            onFailure("جلسة المستخدم غير صالحة.")
            return
        }
        if (!hasNetwork()) {
            onFailure("يجب الاتصال بالإنترنت لإجراء التصفير النهائي وحذف البيانات من الخادم.")
            return
        }

        val store = FirebaseDatabase.getInstance().getReference("Kasebo_Stores").child(storeId)
        val updates = hashMapOf<String, Any?>(
            "sales" to null,
            "expenses" to null,
            "checkoutOperations" to null,
            "archives" to null,
            "totalCash" to 0.0,
            "totalProfit" to 0.0
        )
        store.updateChildren(updates)
            .addOnSuccessListener {
                totalCashCollected = 0.0
                totalRealProfit = 0.0
                salesHistory.clear()
                expenseList.clear()
                shoppingCart.clear()
                dbHelper.resetDaily()
                clearPendingDeletes()
                syncPrefs().edit()
                    .remove(pendingOfflineSalesKey())
                    .remove(offlineInvoiceStatesKey())
                    .putBoolean("dirty_$storeId", false)
                    .apply()
                context.filesDir.listFiles()?.forEach { file ->
                    if (file.name.startsWith("kasebo_reset_archive_")) file.delete()
                }
                saveCustomerAndFinancials()
                onSuccess()
            }
            .addOnFailureListener { e ->
                onFailure("تعذر حذف بيانات المبيعات والفواتير نهائياً: ${e.message ?: "خطأ غير معروف"}")
            }
    }

fun InventoryManager.getLowStockCount(): Int = productList.count { it.stockQuantity <= it.minStockAlert }

fun InventoryManager.getExpiringProducts(now: Long = System.currentTimeMillis()): List<Product> {
        val days = SessionStore.currentStorePrefs(context).getInt("expiry_alert_days", 0)
        if (days <= 0) return emptyList()
        val limit = now + days * 24L * 60L * 60L * 1000L
        return productList.filter { it.expiryDate > 0L && it.expiryDate <= limit }
            .sortedBy { it.expiryDate }
    }

fun InventoryManager.getExpiringProductCount(): Int = getExpiringProducts().size
