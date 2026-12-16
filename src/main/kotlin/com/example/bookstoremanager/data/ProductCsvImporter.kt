package com.example.bookstoremanager.data

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

/**
 * استيراد المنتجات من ملف CSV (قراءة الأعمدة + الدمج مع المخزون الحالي).
 *
 * منقول من `InventoryManager` كخطوة "Extract Class" آمنة: هذا المنطق كان مستقلاً
 * فعلياً (لا يعتمد إلا على قائمة المنتجات وقاعدة البيانات المحلية، وليس على حالة
 * المزامنة السحابية أو الجلسة)، لذا استخراجه لا يغيّر أي سلوك ولا يكسر أي استدعاء
 * من واجهة المستخدم: `InventoryManager.getCsvHeaders`/`importProductsFromCsvMapped`
 * ما زالا موجودين بنفس التوقيع تماماً، ويقومان فقط بتفويض العمل لهذا الصف.
 */
object ProductCsvImporter {

    /** يقرأ عناوين الأعمدة من أول سطر في الملف (يدعم الفاصلة "," أو الفاصلة المنقوطة ";"). */
    fun readHeaders(context: Context, uri: Uri): List<String> {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val reader = BufferedReader(InputStreamReader(inputStream!!))
            val firstLine = reader.readLine() ?: ""
            inputStream.close()

            val separator = if (firstLine.contains(";")) ";" else ","
            if (firstLine.isBlank()) emptyList() else firstLine.split(separator).map { it.trim() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * يستورد المنتجات مع ربط ديناميكي للأعمدة، ويدمجها في [productList] الممرَّرة
     * (تحديث الموجود بالباركود/الاسم، أو إضافة جديد)، ثم يحفظها محلياً عبر [dbHelper].
     * [afterImport] يُستدعى بعد نجاح الحفظ المحلي فقط (تستخدمه InventoryManager لتشغيل
     * autoSyncToCloud بدون أن يعرف هذا الصف شيئاً عن حالة السحابة).
     */
    fun importMapped(
        context: Context,
        uri: Uri,
        productList: MutableList<Product>,
        dbHelper: LocalDatabaseHelper,
        nameIdx: Int,
        barcodeIdx: Int,
        purchaseIdx: Int,
        sellIdx: Int,
        qtyIdx: Int,
        catIdx: Int,
        hasHeaderRow: Boolean,
        expiryIdx: Int = -1,
        afterImport: () -> Unit,
        onSuccess: (Int) -> Unit,
        onFailure: (String) -> Unit
    ) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri)
            if (inputStream == null) {
                onFailure("لم نتمكن من قراءة الملف!")
                return
            }

            val reader = BufferedReader(InputStreamReader(inputStream))
            val lines = reader.readLines()

            if (lines.isEmpty() || (hasHeaderRow && lines.size <= 1)) {
                onFailure("الملف فارغ أو لا يحتوي على بيانات منتجات!")
                return
            }

            val productsToSaveLocally = mutableListOf<Product>()
            val startIndex = if (hasHeaderRow) 1 else 0
            var addedOrUpdatedCount = 0

            for (i in startIndex until lines.size) {
                val line = lines[i]
                if (line.isBlank()) continue

                val separator = if (line.contains(";")) ";" else ","
                val columns = line.split(separator)

                val name = if (nameIdx in columns.indices && nameIdx != -1) columns[nameIdx].trim() else ""
                val barcode = if (barcodeIdx in columns.indices && barcodeIdx != -1) columns[barcodeIdx].trim() else ""

                val purchasePriceStr = if (purchaseIdx in columns.indices && purchaseIdx != -1) columns[purchaseIdx].trim() else "0"
                val sellingPriceStr = if (sellIdx in columns.indices && sellIdx != -1) columns[sellIdx].trim() else "0"
                val qtyStr = if (qtyIdx in columns.indices && qtyIdx != -1) columns[qtyIdx].trim() else "0"
                val expiryStr = if (expiryIdx in columns.indices && expiryIdx != -1) columns[expiryIdx].trim() else ""

                val purchasePrice = purchasePriceStr.replace(",", ".").toDoubleOrNull()
                val sellingPrice = sellingPriceStr.replace(",", ".").toDoubleOrNull()
                val stock = qtyStr.replace(",", ".").toDoubleOrNull()
                val expiryDate = parseSpreadsheetDate(expiryStr)
                if (purchasePrice == null || sellingPrice == null || stock == null || expiryDate == null || purchasePrice < 0.0 || sellingPrice <= 0.0 || stock < 0.0) {
                    onFailure("بيانات رقمية غير صالحة في السطر ${i + 1}")
                    return
                }
                val purchaseValue = purchasePrice
                val sellingValue = sellingPrice
                val stockValue = stock
                val expiryValue = expiryDate

                val category = if (catIdx in columns.indices && catIdx != -1) columns[catIdx].trim() else "عام"

                if (name.isNotBlank()) {
                    val existingIndex = productList.indexOfFirst {
                        (it.barcode.isNotBlank() && it.barcode == barcode) ||
                        (it.name.trim().equals(name, ignoreCase = true))
                    }

                    if (existingIndex >= 0) {
                        val existingProduct = productList[existingIndex]
                        val updatedProduct = existingProduct.copy(
                            purchasePrice = if (purchaseIdx != -1) purchaseValue else existingProduct.purchasePrice,
                            sellingPrice = if (sellIdx != -1) sellingValue else existingProduct.sellingPrice,
                            stockQuantity = existingProduct.stockQuantity + stockValue,
                            category = if (category.isNotBlank() && category != "عام") category else existingProduct.category,
                            barcode = barcode.ifBlank { existingProduct.barcode },
                            expiryDate = if (expiryValue > 0L) expiryValue else existingProduct.expiryDate
                        )
                        productList[existingIndex] = updatedProduct
                        productsToSaveLocally.add(updatedProduct)
                    } else {
                        val newProduct = Product(
                            id = UUID.randomUUID().toString(),
                            name = name,
                            barcode = barcode,
                            purchasePrice = purchaseValue,
                            sellingPrice = sellingValue,
                            stockQuantity = stockValue,
                            category = if (category.isBlank()) "عام" else category,
                            expiryDate = expiryValue
                        )
                        productList.add(newProduct)
                        productsToSaveLocally.add(newProduct)
                    }
                    addedOrUpdatedCount++
                }
            }

            if (productsToSaveLocally.isNotEmpty()) {
                dbHelper.insertBatchProducts(productsToSaveLocally)
                afterImport()
                onSuccess(addedOrUpdatedCount)
            } else {
                onFailure("لم يتم العثور على بيانات صالحة! تأكد من ربط عمود 'اسم المنتج' بشكل صحيح.")
            }

        } catch (e: Exception) {
            e.printStackTrace()
            onFailure("حدث خطأ: تأكد أن الملف بصيغة CSV ومغلق في التطبيقات الأخرى.")
        }
    }

    /** نسخة مطابقة تماماً لدالة InventoryManager.parseSpreadsheetDate الأصلية (منطق نقي بلا حالة خارجية). */
    private fun parseSpreadsheetDate(value: String): Long? {
        val clean = value.trim()
        if (clean.isBlank()) return 0L
        clean.toDoubleOrNull()?.let { serial ->
            if (serial >= 1.0 && serial <= 2958465.0) {
                return ((serial - 25569.0) * 86400000.0).toLong()
            }
        }
        return try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(clean)?.time
        } catch (_: Exception) { null }
    }
}
