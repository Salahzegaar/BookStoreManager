@file:Suppress("DEPRECATION")
package com.example.bookstoremanager.ui

import com.example.bookstoremanager.AppTheme

import com.example.bookstoremanager.*
import com.example.bookstoremanager.data.*
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.coroutines.resume
import androidx.activity.compose.BackHandler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// مساعد فحص دور المستخدم الحالي

@Composable
fun InvoicesTab(
    inventoryManager: InventoryManager,
    refreshTrigger: Int,
    isDark: Boolean,
    onBack: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenPending: () -> Unit
) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)
    val printerManager = remember { BluetoothPrinterManager(context) }

    // 🧾 كل فاتورة تُجمع برقمها الثابت، مع إبقاء المبيعات القديمة قابلة للعرض.
    val pendingInvoiceIds = remember(refreshTrigger, inventoryManager.getPendingOfflineSaleCount()) {
        inventoryManager.getPendingOfflineSaleInvoiceIds()
    }
    val groupedInvoices = remember(refreshTrigger, inventoryManager.getSalesHistory().size, pendingInvoiceIds) {
        inventoryManager.getSalesHistory()
            .groupBy { sale -> sale.invoiceId.ifBlank { "LEGACY-${sale.timestamp}" } }
            .map { (invoiceId, rows) -> invoiceId to rows.sortedBy { it.timestamp } }
            .sortedByDescending { (_, rows) -> rows.maxOfOrNull { it.timestamp } ?: 0L }
    }

    val totalInvoicesCount = groupedInvoices.size

    // متغير للتحكم في ظهور نافذة المعاينة
    var selectedInvoiceText by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark))) {
        // 💎 الهيدر
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "عودة", tint = AppTheme.text(isDark))
                }
                Text("سجل المبيعات والفواتير", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpenArchive) {
                    Icon(Icons.Default.Receipt, contentDescription = null, tint = AppTheme.GoldPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("أرشيف الفواتير", color = AppTheme.GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Icon(Icons.Default.ReceiptLong, null, tint = AppTheme.GoldPrimary, modifier = Modifier.size(28.dp))
            }
        }

        if (groupedInvoices.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Receipt, null, tint = AppTheme.subText(isDark), modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("لا توجد فواتير حتى الآن", color = AppTheme.subText(isDark), fontSize = 16.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(groupedInvoices) { index, (invoiceKey, itemsList) ->
                    val timestamp = itemsList.maxOfOrNull { it.timestamp } ?: System.currentTimeMillis()
                    val sequentialNum = totalInvoicesCount - index
                    val yearStr = java.text.SimpleDateFormat("yy", java.util.Locale.US).format(java.util.Date(timestamp))
                    val formattedInvoiceId = String.format(java.util.Locale.US, "%03d/%s", sequentialNum, yearStr)
                    val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(timestamp))
                    val timeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(timestamp))

                    val invoiceTotal = itemsList.sumOf { it.revenue }
                    val itemsCount = itemsList.size

                    Card(
                        colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                        border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
                        // 🚀 جعل الفاتورة قابلة للضغط لفتح المعاينة
                        modifier = Modifier.fillMaxWidth().clickable {
                            // بناء نص الفاتورة للطباعة
                            var text = "🧾 فاتورة مبيعات - كاسبو Kasebo\n"
                            text += "رقم الفاتورة: $formattedInvoiceId\n"
                            text += "التاريخ: $dateStr | الوقت: $timeStr\n"
                            text += "--------------------------------\n"
                            itemsList.forEach { sale ->
                                val price = if(sale.quantity > 0) sale.revenue / sale.quantity else 0.0
                                text += "▪ ${sale.productName}\n  ${sale.quantity.formatClean()} × ${price.formatClean()} = ${sale.revenue.formatClean()} دج\n"
                            }
                            text += "--------------------------------\n"
                            if (itemsList.any { it.invoiceId in pendingInvoiceIds }) {
                                text += "⚠️ بيع مسجل محلياً - بانتظار المزامنة\n"
                            }
                            text += "💰 المجموع الإجمالي: ${invoiceTotal.formatClean()} دج\n"
                            text += "      شكراً لزيارتكم!\n"
                            text += "\n\n"

                            selectedInvoiceText = text
                        }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Tag, null, tint = AppTheme.GoldPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("فاتورة: ${itemsList.firstOrNull()?.invoiceId?.ifBlank { formattedInvoiceId } ?: formattedInvoiceId}", color = AppTheme.GoldPrimary, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                }
                                Text("+ ${invoiceTotal.formatClean()} د.ج", color = AppTheme.ColorSuccess, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            }

                            val isPending = itemsList.any { it.invoiceId in pendingInvoiceIds }
                            if (isPending) {
                                Text("⚠ بانتظار المزامنة", color = AppTheme.PremiumGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                            }
                            HorizontalDivider(color = AppTheme.inputBg(isDark), modifier = Modifier.padding(vertical = 10.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if(itemsCount == 1) itemsList.first().productName else "فاتورة متعددة المنتجات ($itemsCount منتجات)", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Icon(Icons.Default.Print, null, tint = AppTheme.subText(isDark), modifier = Modifier.size(18.dp))
                            }

                            Spacer(Modifier.height(12.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.DateRange, null, tint = AppTheme.subText(isDark), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(dateStr, color = AppTheme.subText(isDark), fontSize = 12.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccessTime, null, tint = AppTheme.subText(isDark), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(timeStr, color = AppTheme.subText(isDark), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 🖨️ نافذة معاينة الفاتورة والطباعة
    selectedInvoiceText?.let { invoiceText ->
        InvoicePreviewDialog(
            invoiceText = invoiceText,
            isDark = isDark,
            onDismiss = { selectedInvoiceText = null },
            onPrint = {
                val mac = prefs.getString("saved_printer_mac", "") ?: ""
                if (mac.isNotBlank()) {
                    Toast.makeText(context, "جاري إرسال الفاتورة للطابعة...", Toast.LENGTH_SHORT).show()
                    printerManager.printReceipt(mac, invoiceText) { success, msg ->
                        // سيتم إظهار رسالة النجاح من داخل الـ Thread
                    }
                } else {
                    Toast.makeText(context, "لم يتم تحديد طابعة! يرجى ربط طابعة من الإعدادات.", Toast.LENGTH_LONG).show()
                }
            }
        )
    }
}

@Composable
fun InvoicePreviewDialog(
    invoiceText: String,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onPrint: () -> Unit
) {
    KaseboAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.card(isDark),
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
        title = {
            Text("معاينة الفاتورة 🧾", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
        },
        text = {
            // محاكاة شكل الورقة الحرارية (خلفية بيضاء دائماً لتوضيح الطباعة)
            Surface(
                color = AppTheme.ReceiptBackground,
                shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMicro),
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, AppTheme.ReceiptBorder),
                modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 250.dp, max = 400.dp)
            ) {
                Column(
                    modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                ) {
                    Text(
                        text = invoiceText,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        color = Color.Black,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onPrint,
                colors = ButtonDefaults.buttonColors(containerColor = AppTheme.GoldPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Print, contentDescription = "طباعة", tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("طباعة الفاتورة", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("إغلاق", color = AppTheme.subText(isDark))
            }
        }
    )
}
