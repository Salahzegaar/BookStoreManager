package com.example.bookstoremanager.ui

import android.content.Context
import com.example.bookstoremanager.data.SessionStore
import org.json.JSONArray

data class ProductTransaction(
    val date: String,
    val partyName: String,
    val quantity: Double,
    val unitPrice: Double,
    val total: Double,
    val productId: String = "",
    val isSale: Boolean = true
)

fun getProductTransactions(context: Context, productId: String, isSale: Boolean): List<ProductTransaction> {
    val prefs = SessionStore.currentStorePrefs(context)
    val jsonStr = prefs.getString("transactions_data", "[]") ?: "[]"
    val list = mutableListOf<ProductTransaction>()
    try {
        val array = JSONArray(jsonStr)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            if (obj.optString("productId") == productId && obj.optBoolean("isSale") == isSale) {
                list.add(
                    ProductTransaction(
                        date = obj.optString("date", "غير محدد"),
                        partyName = obj.optString("partyName", ""),
                        quantity = obj.optDouble("quantity", 0.0),
                        unitPrice = obj.optDouble("unitPrice", 0.0),
                        total = obj.optDouble("total", 0.0),
                        productId = obj.optString("productId", ""),
                        isSale = obj.optBoolean("isSale", true)
                    )
                )
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return list.reversed()
}
