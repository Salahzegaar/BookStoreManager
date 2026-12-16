package com.example.bookstoremanager.data

import android.content.Context
import android.net.Uri
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * استيراد المنتجات من ملف Excel (.xlsx) — قراءة الأرشيف المضغوط، تحليل XML
 * لورقة العمل والسلاسل النصية المشتركة، ثم دمج الصفوف كمنتجات.
 *
 * منقول من `InventoryManager` بنفس أسلوب `ProductCsvImporter`: استخراج آمن بالكامل
 * (Extract Class) بلا أي تغيير في توقيع الدوال العامة في InventoryManager، لذا
 * لا حاجة لتعديل أي شاشة تستدعيها.
 */
object SpreadsheetXlsxImporter {

    private fun readZipEntry(context: Context, uri: Uri, entryName: String): ByteArray? {
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == entryName) {
                        val output = ByteArrayOutputStream()
                        zip.copyTo(output)
                        return output.toByteArray()
                    }
                    entry = zip.nextEntry
                }
            }
        }
        return null
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
        var current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "si") current = StringBuilder()
            if (event == XmlPullParser.START_TAG && parser.name == "t") current.append(parser.nextText())
            if (event == XmlPullParser.END_TAG && parser.name == "si") result.add(current.toString())
            event = parser.next()
        }
        return result
    }

    private fun spreadsheetColumnIndex(reference: String): Int {
        val letters = reference.takeWhile { it.isLetter() }.uppercase(Locale.US)
        var result = 0
        for (ch in letters) result = result * 26 + (ch - 'A' + 1)
        return (result - 1).coerceAtLeast(0)
    }

    private fun parseWorksheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
        var row = mutableListOf<String>()
        var currentColumn = 0
        var cellType = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> row = mutableListOf()
                    "c" -> {
                        val cellReference = parser.getAttributeValue(null, "r") ?: ""
                        currentColumn = spreadsheetColumnIndex(cellReference)
                        while (row.size < currentColumn) row.add("")
                        cellType = parser.getAttributeValue(null, "t") ?: ""
                    }
                    "v", "t" -> {
                        val raw = parser.nextText()
                        if (parser.name == "t" || cellType == "inlineStr") {
                            while (row.size <= currentColumn) row.add("")
                            row[currentColumn] = raw
                        } else {
                            val value = if (cellType == "s") sharedStrings.getOrNull(raw.toIntOrNull() ?: -1) ?: "" else raw
                            while (row.size <= currentColumn) row.add("")
                            row[currentColumn] = value
                        }
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name == "row" && row.any { it.isNotBlank() }) rows.add(row.toList())
            }
            event = parser.next()
        }
        return rows
    }

    fun getXlsxRows(context: Context, uri: Uri): List<List<String>> {
        return try {
            val shared = readZipEntry(context, uri, "xl/sharedStrings.xml")?.let { parseSharedStrings(it) } ?: emptyList()
            val sheet = readZipEntry(context, uri, "xl/worksheets/sheet1.xml") ?: return emptyList()
            parseWorksheet(sheet, shared)
        } catch (_: Exception) { emptyList() }
    }

    /** ملاحظة: هذه الدالة لم تُستدعَ من أي شاشة عند نقلها (كود ميت موروث)؛ أُبقيت للتوافق فقط. */
    fun getSpreadsheetHeaders(context: Context, uri: Uri): List<String> {
        val name = uri.toString().lowercase(Locale.US)
        return if (name.endsWith(".xlsx") || name.contains("xlsx")) {
            getXlsxRows(context, uri).firstOrNull() ?: emptyList()
        } else ProductCsvImporter.readHeaders(context, uri)
    }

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
        expiryIdx: Int,
        afterImport: () -> Unit,
        onSuccess: (Int) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val rows = getXlsxRows(context, uri)
        if (rows.size <= 1) {
            onFailure("ملف XLSX فارغ أو لا يحتوي على ورقة العمل الأولى")
            return
        }
        importRows(rows.drop(1), productList, dbHelper, nameIdx, barcodeIdx, purchaseIdx, sellIdx, qtyIdx, catIdx, expiryIdx, afterImport, onSuccess, onFailure)
    }

    private fun importRows(
        rows: List<List<String>>,
        productList: MutableList<Product>,
        dbHelper: LocalDatabaseHelper,
        nameIdx: Int,
        barcodeIdx: Int,
        purchaseIdx: Int,
        sellIdx: Int,
        qtyIdx: Int,
        catIdx: Int,
        expiryIdx: Int,
        afterImport: () -> Unit,
        onSuccess: (Int) -> Unit,
        onFailure: (String) -> Unit
    ) {
        try {
            val productsToSave = mutableListOf<Product>()
            var count = 0
            rows.forEachIndexed { rowIndex, columns ->
                if (columns.all { it.isBlank() }) return@forEachIndexed
                fun column(index: Int, fallback: String = ""): String = if (index in columns.indices) columns[index].trim() else fallback
                val name = column(nameIdx)
                if (name.isBlank()) return@forEachIndexed
                val purchase = column(purchaseIdx, "0").replace(",", ".").toDoubleOrNull()
                val selling = column(sellIdx, "0").replace(",", ".").toDoubleOrNull()
                val quantity = column(qtyIdx, "0").replace(",", ".").toDoubleOrNull()
                val expiry = parseSpreadsheetDate(column(expiryIdx))
                if (purchase == null || selling == null || quantity == null || purchase < 0 || selling <= 0 || quantity < 0 || expiry == null) {
                    onFailure("بيانات غير صالحة في صف Excel رقم ${rowIndex + 2}")
                    return
                }
                val purchaseValue = purchase
                val sellingValue = selling
                val quantityValue = quantity
                val expiryValue = expiry
                val barcode = column(barcodeIdx)
                val category = column(catIdx, "عام").ifBlank { "عام" }
                val existingIndex = productList.indexOfFirst { (barcode.isNotBlank() && it.barcode == barcode) || it.name.trim().equals(name, true) }
                val product = if (existingIndex >= 0) {
                    productList[existingIndex].copy(
                        purchasePrice = purchaseValue, sellingPrice = sellingValue,
                        stockQuantity = productList[existingIndex].stockQuantity + quantityValue,
                        barcode = barcode.ifBlank { productList[existingIndex].barcode },
                        category = category, expiryDate = if (expiryValue > 0) expiryValue else productList[existingIndex].expiryDate
                    )
                } else Product(
                    id = UUID.randomUUID().toString(), name = name, barcode = barcode,
                    purchasePrice = purchaseValue, sellingPrice = sellingValue, stockQuantity = quantityValue,
                    category = category, expiryDate = expiryValue
                )
                val error = product.validationError()
                if (error != null) {
                    onFailure("صف Excel رقم ${rowIndex + 2}: $error")
                    return
                }
                if (existingIndex >= 0) productList[existingIndex] = product else productList.add(product)
                productsToSave.add(product)
                count++
            }
            if (productsToSave.isEmpty()) onFailure("لم يتم العثور على منتجات صالحة في ملف Excel")
            else {
                dbHelper.insertBatchProducts(productsToSave)
                afterImport()
                onSuccess(count)
            }
        } catch (e: Exception) { onFailure("تعذر قراءة ملف XLSX: ${e.message ?: "صيغة غير مدعومة"}") }
    }

    /** نسخة مطابقة تماماً لمنطق InventoryManager.parseSpreadsheetDate الأصلي (منطق نقي بلا حالة خارجية). */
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
