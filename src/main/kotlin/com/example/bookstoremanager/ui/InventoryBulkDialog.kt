package com.example.bookstoremanager.ui

import com.example.bookstoremanager.AppTheme

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bookstoremanager.*
import com.example.bookstoremanager.data.*

@Composable
fun BulkAddProductsDialog(
    inventoryManager: InventoryManager,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val context = LocalContext.current
    var isImporting by remember { mutableStateOf(false) }

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var csvHeaders by remember { mutableStateOf<List<String>>(emptyList()) }
    var showMappingDialog by remember { mutableStateOf(false) }

    var nameCol by remember { mutableIntStateOf(-1) }
    var barcodeCol by remember { mutableIntStateOf(-1) }
    var purchaseCol by remember { mutableIntStateOf(-1) }
    var sellCol by remember { mutableIntStateOf(-1) }
    var qtyCol by remember { mutableIntStateOf(-1) }
    var catCol by remember { mutableIntStateOf(-1) }
    var expiryCol by remember { mutableIntStateOf(-1) }
    var selectedIsXlsx by remember { mutableStateOf(false) }
    var selectedIsLegacyXls by remember { mutableStateOf(false) }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
            uri?.let {
                selectedUri = it
                val mime = context.contentResolver.getType(it).orEmpty().lowercase()
                val uriText = it.toString().lowercase()
                selectedIsXlsx = uriText.contains("xlsx") || mime.contains("openxmlformats")
                selectedIsLegacyXls = !selectedIsXlsx && (uriText.contains(".xls") || mime.contains("ms-excel"))
                if (selectedIsLegacyXls) {
                    Toast.makeText(context, "صيغة XLS القديمة غير مدعومة مباشرة. احفظ الملف بصيغة XLSX ثم أعد المحاولة.", Toast.LENGTH_LONG).show()
                    return@let
                }
                csvHeaders = if (selectedIsXlsx) inventoryManager.getXlsxRows(context, it).firstOrNull() ?: emptyList() else inventoryManager.getCsvHeaders(context, it)

            if (csvHeaders.isNotEmpty()) {
                nameCol = if (csvHeaders.size > 1) 1 else 0
                barcodeCol = if (csvHeaders.isNotEmpty()) 0 else -1
                purchaseCol = if (csvHeaders.size > 2) 2 else -1
                sellCol = if (csvHeaders.size > 3) 3 else -1
                qtyCol = if (csvHeaders.size > 4) 4 else -1
                catCol = if (csvHeaders.size > 5) 5 else -1
                expiryCol = -1

                showMappingDialog = true
            } else {
                Toast.makeText(context, "الملف فارغ أو صيغته غير مدعومة!", Toast.LENGTH_LONG).show()
            }
        }
    }

    if (showMappingDialog && selectedUri != null) {
        KaseboAlertDialog(
            onDismissRequest = { showMappingDialog = false },
            containerColor = AppTheme.card(isDark),
            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge),
            title = {
                Text("🔗 ربط أعمدة ملف الإكسيل", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("اختر العمود الذي يطابق كل حقل في متجرك (اضغط على الحقل للتغيير):", color = AppTheme.subText(isDark), fontSize = 13.sp)

                    CsvColumnSelector("اسم المنتج (إجباري)", csvHeaders, nameCol, { nameCol = it }, isDark)
                    CsvColumnSelector("الباركود", csvHeaders, barcodeCol, { barcodeCol = it }, isDark)
                    CsvColumnSelector("سعر الشراء", csvHeaders, purchaseCol, { purchaseCol = it }, isDark)
                    CsvColumnSelector("سعر البيع", csvHeaders, sellCol, { sellCol = it }, isDark)
                    CsvColumnSelector("الكمية المتوفرة", csvHeaders, qtyCol, { qtyCol = it }, isDark)
                    CsvColumnSelector("القسم / التصنيف", csvHeaders, catCol, { catCol = it }, isDark)
                    CsvColumnSelector("تاريخ الصلاحية (اختياري)", csvHeaders, expiryCol, { expiryCol = it }, isDark)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameCol == -1) {
                            Toast.makeText(context, "يجب تحديد عمود لاسم المنتج على الأقل!", Toast.LENGTH_LONG).show()
                            return@Button
                        }
                        showMappingDialog = false
                        isImporting = true

                        // ⚠️ هنا كان الخطأ: تم إصلاح الفواصل بدقة
                        val onSuccess: (Int) -> Unit = { count ->
                            isImporting = false
                            Toast.makeText(context, "نجاح! تم استيراد $count منتج ✅", Toast.LENGTH_LONG).show()
                            onSave()
                            onDismiss()
                        }
                        val onFailure: (String) -> Unit = { errorMsg ->
                            isImporting = false
                            Toast.makeText(context, "خطأ: $errorMsg", Toast.LENGTH_LONG).show()
                        }
                        if (selectedIsXlsx) inventoryManager.importProductsFromXlsxMapped(
                            context = context, uri = selectedUri!!, nameIdx = nameCol, barcodeIdx = barcodeCol,
                            purchaseIdx = purchaseCol, sellIdx = sellCol, qtyIdx = qtyCol, catIdx = catCol,
                            expiryIdx = expiryCol, onSuccess = onSuccess, onFailure = onFailure
                        ) else inventoryManager.importProductsFromCsvMapped(
                            context = context,
                            uri = selectedUri!!,
                            nameIdx = nameCol,
                            barcodeIdx = barcodeCol,
                            purchaseIdx = purchaseCol,
                            sellIdx = sellCol,
                            qtyIdx = qtyCol,
                            catIdx = catCol,
                            expiryIdx = expiryCol,
                            hasHeaderRow = true,
                            onSuccess = onSuccess,
                            onFailure = onFailure
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.GoldPrimary)
                ) {
                    Text("تأكيد وبدء الاستيراد 🚀", color = AppTheme.GoldPrimaryText, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMappingDialog = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("إلغاء", color = AppTheme.subText(isDark))
                }
            }
        )
    } else {
        KaseboAlertDialog(
            onDismissRequest = onDismiss,
            containerColor = AppTheme.card(isDark),
            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.List, null, tint = AppTheme.GoldPrimary)
                    Text("استيراد المنتجات المتقدم 📋", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "هذه الميزة تتيح استيراد CSV أو Excel XLSX حتى لو كانت الأعمدة غير مرتبة. القيم الناتجة من الصيغ في Excel تُقرأ كما يحفظها Excel.\n\nالخطوات:\n1. اختر الملف.\n2. اربط الأعمدة.\n3. أكد الاستيراد.",
                        color = AppTheme.subText(isDark), fontSize = 12.sp, lineHeight = 20.sp
                    )

                    Button(
                        onClick = { if (!isImporting) csvPickerLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-excel", "*/*")) },
                        modifier = Modifier.fillMaxWidth().height(55.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorSuccess),
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Icon(Icons.Default.UploadFile, contentDescription = "استيراد", tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("اختر ملف Excel أو CSV 📥", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("إغلاق", color = AppTheme.subText(isDark), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
