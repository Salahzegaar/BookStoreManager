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

fun InventoryManager.getCsvHeaders(context: Context, uri: Uri): List<String> =
        ProductCsvImporter.readHeaders(context, uri)

    // ==========================================
    // 📥 استيراد المنتجات المطور (بدعم ربط الأعمدة الديناميكي)
    // ==========================================

fun InventoryManager.importProductsFromCsvMapped(
        context: Context,
        uri: Uri,
        nameIdx: Int,
        barcodeIdx: Int,
        purchaseIdx: Int,
        sellIdx: Int,
        qtyIdx: Int,
        catIdx: Int,
        hasHeaderRow: Boolean,
        expiryIdx: Int = -1,
        onSuccess: (Int) -> Unit,
        onFailure: (String) -> Unit
    ) {
        ProductCsvImporter.importMapped(
            context = context,
            uri = uri,
            productList = productList,
            dbHelper = dbHelper,
            nameIdx = nameIdx,
            barcodeIdx = barcodeIdx,
            purchaseIdx = purchaseIdx,
            sellIdx = sellIdx,
            qtyIdx = qtyIdx,
            catIdx = catIdx,
            hasHeaderRow = hasHeaderRow,
            expiryIdx = expiryIdx,
            afterImport = { autoSyncToCloud() },
            onSuccess = onSuccess,
            onFailure = onFailure
        )
    }

fun InventoryManager.exportToJson(): String {
        return try {
            val root = JSONObject()
            root.put("totalCash", getTotalCashCollected())
            root.put("totalProfit", getTotalRealProfit())
            val pArr = JSONArray()
            for (p in productList) {
                pArr.put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("barcode", p.barcode)
                        put("purchasePrice", p.purchasePrice)
                        put("sellingPrice", p.sellingPrice)
                        put("stockQuantity", p.stockQuantity)
                        put("category", p.category)
                        put("unitType", p.unitType)
                        put("imageUrl", p.imageUrl)
                        put("wholesalePrice", p.wholesalePrice)
                        put("minStockAlert", p.minStockAlert)
                        put("expiryDate", p.expiryDate)
                })
            }
            root.put("products", pArr)
            root.toString()
        } catch (e: Exception) { "{}" }
    }

fun InventoryManager.importFromJson(jsonStr: String): Boolean {
        return try {
            val root = JSONObject(jsonStr)
            val pArr = root.optJSONArray("products")
            if (pArr != null) {
                val list = mutableListOf<Product>()
                for (i in 0 until pArr.length()) {
                    val o = pArr.getJSONObject(i)
                    val importedProduct = Product(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            name = o.optString("name", ""),
                            barcode = o.optString("barcode", ""),
                            purchasePrice = o.optDouble("purchasePrice", o.optDouble("purchase", 0.0)),
                            sellingPrice = o.optDouble("sellingPrice", o.optDouble("sell", 0.0)),
                            stockQuantity = o.optDouble("stockQuantity", o.optDouble("qty", 0.0)),
                            category = o.optString("category", "عام"),
                            unitType = o.optString("unitType", "قطعة"),
                            imageUrl = o.optString("imageUrl", ""),
                            wholesalePrice = o.optDouble("wholesalePrice", 0.0),
                            minStockAlert = o.optDouble("minStockAlert", 5.0),
                            expiryDate = o.optLong("expiryDate", 0L)
                        )
                    if (importedProduct.validationError() != null) return false
                    list.add(importedProduct)
                }
                addProducts(list)
            }
            true
        } catch (e: Exception) { false }
    }

fun InventoryManager.getXlsxRows(context: Context, uri: Uri): List<List<String>> =
        SpreadsheetXlsxImporter.getXlsxRows(context, uri)

fun InventoryManager.getSpreadsheetHeaders(context: Context, uri: Uri): List<String> =
        SpreadsheetXlsxImporter.getSpreadsheetHeaders(context, uri)

fun InventoryManager.importProductsFromXlsxMapped(
        context: Context,
        uri: Uri,
        nameIdx: Int,
        barcodeIdx: Int,
        purchaseIdx: Int,
        sellIdx: Int,
        qtyIdx: Int,
        catIdx: Int,
        expiryIdx: Int,
        onSuccess: (Int) -> Unit,
        onFailure: (String) -> Unit
    ) {
        SpreadsheetXlsxImporter.importMapped(
            context = context,
            uri = uri,
            productList = productList,
            dbHelper = dbHelper,
            nameIdx = nameIdx,
            barcodeIdx = barcodeIdx,
            purchaseIdx = purchaseIdx,
            sellIdx = sellIdx,
            qtyIdx = qtyIdx,
            catIdx = catIdx,
            expiryIdx = expiryIdx,
            afterImport = { autoSyncToCloud() },
            onSuccess = onSuccess,
            onFailure = onFailure
        )
    }
