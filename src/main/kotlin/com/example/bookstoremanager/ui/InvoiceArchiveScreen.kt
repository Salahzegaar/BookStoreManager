package com.example.bookstoremanager.ui

import com.example.bookstoremanager.AppTheme
import com.example.bookstoremanager.KaseboAlertDialog

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bookstoremanager.BluetoothPrinterManager
import com.example.bookstoremanager.data.SessionStore
import com.example.bookstoremanager.data.InventoryManager
import com.example.bookstoremanager.data.bindStore
import com.example.bookstoremanager.data.getLocalSalesHistory
import com.example.bookstoremanager.data.getPendingOfflineSaleInvoiceIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Locale

// 🌟 دوال مساعدة محلية لتجنب أخطاء الاستيراد 🌟
private fun Double.formatClean(): String {
    return if (this % 1.0 == 0.0) this.toLong().toString() else String.format(Locale.US, "%.2f", this)
}

private fun Double.toDzd(): String {
    return "${this.formatClean()} دج"
}

// 🌟 كلاس محلي للبيانات 🌟
data class ArchiveTransaction(
    val date: String,
    val partyName: String,
    val quantity: Double,
    val unitPrice: Double,
    val total: Double,
    val invoiceId: String = "",
    val pendingSync: Boolean = false,
    val productName: String = ""
)

// 🌟 دالة لتنسيق شكل الفاتورة للطباعة 🌟
private fun generateReceiptText(date: String, customerName: String, items: List<ArchiveTransaction>, total: Double): String {
    val sb = StringBuilder()
    sb.append("==============================\n")
    sb.append("         فاتورة مبيعات        \n")
    sb.append("==============================\n")
    sb.append("التاريخ: $date\n")
    sb.append("العميل: $customerName\n")
    sb.append("------------------------------\n")
    sb.append("الكمية   السعر      المجموع\n")
    sb.append("------------------------------\n")

    items.forEach { item ->
        val qty = item.quantity.formatClean()
        val price = item.unitPrice.formatClean()
        val itemTotal = item.total.formatClean()
        sb.append("عنصر x$qty  | $price | $itemTotal\n")
    }

    sb.append("------------------------------\n")
    sb.append("الاجمالي: ${total.toDzd()}\n")
    sb.append("==============================\n")
    sb.append("        شكرا لزيارتكم!        \n")
    sb.append("\n\n\n") // مسافة لقطع الورقة
    return sb.toString()
}

@Composable
fun InvoiceArchiveScreen(isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)
    val coroutineScope = rememberCoroutineScope()

    var showPrintDialog by remember { mutableStateOf(false) }
    var selectedInvoiceForPrint by remember { mutableStateOf<Pair<String, List<ArchiveTransaction>>?>(null) }
    var printerName by remember { mutableStateOf(prefs.getString("printer_name", "MTP-II") ?: "MTP-II") }
    var isPrinting by remember { mutableStateOf(false) }

    var invoices by remember { mutableStateOf<Map<String, List<ArchiveTransaction>>>(emptyMap()) }

    // 🌟 جلب المبيعات من قاعدة المتجر المحلية حتى تشمل الفواتير Offline
    LaunchedEffect(Unit) {
        val manager = InventoryManager(context)
        val storeId = SessionStore.storeId(context)
        if (storeId.isNotBlank()) {
            manager.bindStore(storeId, startListener = false)
            val pendingIds = manager.getPendingOfflineSaleInvoiceIds()
            // Read the durable store-local SQLite ledger directly. This is the
            // source of truth for the archive after an offline sale, process
            // restart, or creation of a new InventoryManager instance.
            val sales = manager.getLocalSalesHistory()
            val grouped = sales.groupBy { sale ->
                sale.invoiceId.ifBlank { "LEGACY-${sale.timestamp}" }
            }.mapValues { (_, rows) ->
                rows.map { sale ->
                    ArchiveTransaction(
                        date = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault()).format(java.util.Date(sale.timestamp)),
                        partyName = "زبون نقدي",
                        quantity = sale.quantity,
                        unitPrice = if (sale.quantity != 0.0) sale.revenue / sale.quantity else 0.0,
                        total = sale.revenue,
                        invoiceId = sale.invoiceId,
                        pendingSync = sale.invoiceId.isNotBlank() && sale.invoiceId in pendingIds,
                        productName = sale.productName
                    )
                }
            }
            invoices = grouped.entries
                .sortedByDescending { entry -> entry.value.maxOfOrNull { it.date.let { d ->
                    try { SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault()).parse(d)?.time ?: 0L } catch (_: Exception) { 0L }
                } } ?: 0L }
                .associate { it.key to it.value }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark))) {
        Row(
            modifier = Modifier.fillMaxWidth().background(AppTheme.card(isDark)).padding(16.dp).statusBarsPadding(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "عودة", tint = AppTheme.PremiumGold) }
            Text("أرشيف الفواتير", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
            Spacer(modifier = Modifier.size(48.dp))
        }

        if (invoices.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("أرشيف الفواتير فارغ", color = AppTheme.subText(isDark), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(invoices.entries.toList()) { (invoiceKey, items) ->
                    val date = items.firstOrNull()?.date.orEmpty()
                    val invoiceTotal = items.sumOf { it.total }
                    val customerName = items.firstOrNull()?.partyName ?: "زبون نقدي"

                    Card(
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                        colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
                        border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(AppTheme.InfoContainerLight), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Receipt, contentDescription = null, tint = AppTheme.AccentSky)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(customerName, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark), fontSize = 16.sp)
                                        Text(date, color = AppTheme.subText(isDark), fontSize = 12.sp)
                                        val isPending = items.any { it.pendingSync }
                                        if (isPending) {
                                            Text("⚠ بانتظار المزامنة", color = AppTheme.Warning, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                // 🖨️ زر الطباعة
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(invoiceTotal.toDzd(), fontWeight = FontWeight.Black, color = AppTheme.ColorSuccess, fontSize = 16.sp)
                                    Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)).background(AppTheme.PremiumGold).clickable {
                                            selectedInvoiceForPrint = Pair(date, items)
                                            showPrintDialog = true
                                        }, contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Print, contentDescription = "طباعة", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = AppTheme.inputBg(isDark))
                            Text("عناصر الفاتورة (${items.size}):", fontSize = 12.sp, color = AppTheme.subText(isDark), fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))

                            items.forEach { item ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("• ${item.productName.ifBlank { "منتج" }} (الكمية: ${item.quantity.formatClean()})", color = AppTheme.subText(isDark), fontSize = 12.sp)
                                    Text(item.total.toDzd(), color = AppTheme.subText(isDark), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 🖨️ نافذة إعداد الطباعة
        if (showPrintDialog && selectedInvoiceForPrint != null) {
            val (invoiceDate, invoiceItems) = selectedInvoiceForPrint!!
            val customerName = invoiceItems.firstOrNull()?.partyName ?: "زبون نقدي"
            val total = invoiceItems.sumOf { it.total }

            KaseboAlertDialog(
                onDismissRequest = { if (!isPrinting) showPrintDialog = false },
                containerColor = AppTheme.card(isDark),
                shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                title = { Text("طباعة الفاتورة", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("يرجى التأكد من تشغيل طابعة البلوتوث واقترانها بالهاتف.", fontSize = 12.sp, color = AppTheme.subText(isDark))
                        OutlinedTextField(
                            value = printerName,
                            onValueChange = { printerName = it },
                            label = { Text("اسم الطابعة (مثال: MTP-II)") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            isPrinting = true
                            prefs.edit().putString("printer_name", printerName).apply()

                            coroutineScope.launch(Dispatchers.IO) {
                                val printerManager = BluetoothPrinterManager()
                                val isConnected = printerManager.connectToPrinter(printerName)

                                withContext(Dispatchers.Main) {
                                    if (isConnected) {
                                        val receiptText = generateReceiptText(invoiceDate, customerName, invoiceItems, total)

                                        coroutineScope.launch(Dispatchers.IO) {
                                            printerManager.printText(receiptText)
                                            printerManager.disconnect()
                                            withContext(Dispatchers.Main) {
                                                isPrinting = false
                                                showPrintDialog = false
                                                Toast.makeText(context, "تمت الطباعة بنجاح! 🧾", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } else {
                                        isPrinting = false
                                        Toast.makeText(context, "فشل الاتصال بالطابعة! تأكد من الاسم وتشغيل البلوتوث.", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppTheme.PremiumGold),
                        enabled = !isPrinting
                    ) {
                        if (isPrinting) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("طباعة الآن 🖨️", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPrintDialog = false }, enabled = !isPrinting) {
                        Text("إلغاء", color = AppTheme.subText(isDark))
                    }
                }
            )
        }
    }
}
