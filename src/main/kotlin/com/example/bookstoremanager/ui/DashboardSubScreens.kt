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
fun AnalyticsScreen(isDark: Boolean, inventoryManager: InventoryManager, onBack: () -> Unit) {
    val totalCash = inventoryManager.getTotalCashCollected()
    val netProfit = inventoryManager.getNetRealProfit()

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark))) {
        Row(modifier = Modifier.fillMaxWidth().background(AppTheme.card(isDark)).padding(16.dp).statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppTheme.text(isDark)) }
            Spacer(Modifier.width(8.dp))
            Text("التحليل المالي 📊", color = AppTheme.text(isDark), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnalyticsCard("إجمالي المبيعات", "${totalCash.formatClean()} د.ج", AppTheme.ColorSuccess, Icons.Default.TrendingUp, isDark, Modifier.weight(1f))
                AnalyticsCard("الربح الصافي", "${netProfit.formatClean()} د.ج", AppTheme.GoldPrimary, Icons.Default.AccountBalanceWallet, isDark, Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            Text("تفاصيل المنتجات والمخزون", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
            Spacer(Modifier.height(8.dp))
            Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("إجمالي قيمة رأس المال (المخزون):", color = AppTheme.subText(isDark), fontSize = 12.sp)
                    Text("${inventoryManager.getTotalInventoryCost().formatClean()} د.ج", color = AppTheme.text(isDark), fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
fun AnalyticsCard(title: String, value: String, color: Color, icon: ImageVector, isDark: Boolean, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, AppTheme.inputBg(isDark)), modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(color = color.copy(alpha = 0.15f), shape = CircleShape, modifier = Modifier.size(36.dp)) { Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = color, modifier = Modifier.size(18.dp)) } }
            Spacer(Modifier.height(12.dp))
            Text(title, fontSize = 12.sp, color = AppTheme.subText(isDark), fontWeight = FontWeight.Bold)
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Black, color = color)
        }
    }
}

@Composable
fun StockAlertsScreen(isDark: Boolean, inventoryManager: InventoryManager, onBack: () -> Unit) {
    val lowStockProducts = inventoryManager.getProductList().filter { it.stockQuantity <= it.minStockAlert }
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark))) {
        Row(modifier = Modifier.fillMaxWidth().background(AppTheme.card(isDark)).padding(16.dp).statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppTheme.text(isDark)) }; Spacer(Modifier.width(8.dp)); Text("تنبيهات المخزون ⚠️", color = AppTheme.text(isDark), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(modifier = Modifier.padding(16.dp)) {
            if (lowStockProducts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("المخزون بحالة ممتازة!", color = AppTheme.subText(isDark))
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(lowStockProducts) { p ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
                            border = BorderStroke(1.dp, AppTheme.inputBg(isDark)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(p.name, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                                    Text(
                                        "حد التنبيه: ${p.minStockAlert.formatClean()}",
                                        fontSize = 11.sp,
                                        color = AppTheme.subText(isDark)
                                    )
                                }
                                Text(
                                    "المتبقي: ${p.stockQuantity.formatClean()}",
                                    fontWeight = FontWeight.Black,
                                    color = AppTheme.ColorDanger
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InventoryAuditScreen(isDark: Boolean, inventoryManager: InventoryManager, onBack: () -> Unit) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }

    // خريطة لحفظ الكميات التي قام المستخدم بجردها (المعرف -> الكمية الفعلية)
    var auditedQuantities by remember { mutableStateOf(mapOf<String, Double>()) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    val allProducts = inventoryManager.getProductList()
    val filteredProducts = remember(searchQuery, allProducts.size) {
        if (searchQuery.isNotBlank()) {
            allProducts.filter { it.name.contains(searchQuery, ignoreCase = true) || it.barcode.contains(searchQuery) }
        } else {
            allProducts
        }
    }

    // 🧮 حسابات ملخص الجرد
    val totalProducts = allProducts.size
    val countedProducts = auditedQuantities.size
    var diffCount = 0
    var qtyDiff = 0.0
    var valueDiff = 0.0

    auditedQuantities.forEach { (id, actualQty) ->
        val product = allProducts.find { it.id == id }
        if (product != null) {
            val sysQty = product.stockQuantity
            if (actualQty != sysQty) {
                diffCount++
                val diff = actualQty - sysQty
                qtyDiff += diff
                valueDiff += diff * product.purchasePrice // قيمة العجز أو الزيادة بسعر الشراء
            }
        }
    }

    // ألوان التصميم المخصص من صورتك
    val blueButtonColor = AppTheme.AccentSky
    val orangeButtonColor = AppTheme.PremiumGold
    val darkHeaderColor = AppTheme.DarkSurface

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark))) {
        // 1. الشريط العلوي
        Row(
            modifier = Modifier.fillMaxWidth().background(darkHeaderColor).padding(16.dp).statusBarsPadding(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Inventory, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("الجرد", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
            }
        }

        Column(modifier = Modifier.padding(16.dp).fillMaxSize()) {
            // 2. بطاقة البحث والأزرار
            Card(
                colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
                shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("الكود، الاسم، المرجع...", color = AppTheme.subText(isDark)) },
                        label = { Text("بحث") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = blueButtonColor,
                            unfocusedBorderColor = AppTheme.cardBorder(isDark),
                            focusedTextColor = AppTheme.text(isDark),
                            unfocusedTextColor = AppTheme.text(isDark)
                        )
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (auditedQuantities.isNotEmpty()) showConfirmDialog = true
                                else Toast.makeText(context, "لم تقم بجرد أي منتج بعد!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = blueButtonColor),
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)
                        ) {
                            Text("تأكيد الجرد", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }

                        Button(
                            onClick = { auditedQuantities = emptyMap() },
                            colors = ButtonDefaults.buttonColors(containerColor = orangeButtonColor),
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)
                        ) {
                            Text("مسح الادخال", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }

            // 3. بطاقة ملخص الجرد
            Card(
                colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
                shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    AuditSummaryRow("المنتجات", totalProducts.toString(), isDark)
                    HorizontalDivider(color = AppTheme.inputBg(isDark), modifier = Modifier.padding(vertical = 8.dp))
                    AuditSummaryRow("منتجات محسوبة", countedProducts.toString(), isDark)
                    HorizontalDivider(color = AppTheme.inputBg(isDark), modifier = Modifier.padding(vertical = 8.dp))
                    AuditSummaryRow("فروقات", diffCount.toString(), isDark)
                    HorizontalDivider(color = AppTheme.inputBg(isDark), modifier = Modifier.padding(vertical = 8.dp))
                    AuditSummaryRow("فرق الكمية", qtyDiff.formatClean(), isDark)
                    HorizontalDivider(color = AppTheme.inputBg(isDark), modifier = Modifier.padding(vertical = 8.dp))
                    AuditSummaryRow("قيمة الفرق", "${valueDiff.formatClean()} دج", isDark, isBold = true)
                }
            }

            // 4. جدول المنتجات
            Card(
                colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
                shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                Column {
                    // رأس الجدول
                    Row(
                        modifier = Modifier.fillMaxWidth().background(darkHeaderColor).padding(vertical = 12.dp, horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("المنتج", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2f))
                        Text("النظام", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("الفعلي", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f))
                    }

                    // قائمة المنتجات
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filteredProducts, key = { it.id }) { product ->
                            AuditProductItem(
                                product = product,
                                auditedQty = auditedQuantities[product.id],
                                isDark = isDark,
                                onQtyChange = { newQty ->
                                    val currentMap = auditedQuantities.toMutableMap()
                                    if (newQty != null) {
                                        currentMap[product.id] = newQty
                                    } else {
                                        currentMap.remove(product.id)
                                    }
                                    auditedQuantities = currentMap
                                }
                            )
                            HorizontalDivider(color = AppTheme.inputBg(isDark))
                        }
                    }
                }
            }
        }
    }

    // نافذة تأكيد تسوية المخزون
    if (showConfirmDialog) {
        KaseboAlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = AppTheme.card(isDark),
            title = { Text("تأكيد تسوية المخزون", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)) },
            text = { Text("سيتم تحديث كميات $countedProducts منتج في النظام بناءً على الجرد الفعلي. هل أنت متأكد؟", color = AppTheme.subText(isDark)) },
            confirmButton = {
                Button(
                    onClick = {
                        // تحديث المنتجات في النظام
                        auditedQuantities.forEach { (id, actualQty) ->
                            val p = inventoryManager.getProductList().find { it.id == id }
                            if (p != null && p.stockQuantity != actualQty) {
                                p.stockQuantity = actualQty
                                inventoryManager.updateProduct(p)
                            }
                        }
                        Toast.makeText(context, "تم تسوية المخزون بنجاح! ✅", Toast.LENGTH_LONG).show()
                        auditedQuantities = emptyMap()
                        showConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = blueButtonColor)
                ) { Text("نعم، حدّث المخزون", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("إلغاء", color = AppTheme.subText(isDark)) }
            }
        )
    }
}

@Composable
fun AuditSummaryRow(label: String, value: String, isDark: Boolean, isBold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = AppTheme.subText(isDark), fontSize = 14.sp)
        Text(value, color = AppTheme.text(isDark), fontWeight = if (isBold) FontWeight.Black else FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
fun AuditProductItem(product: Product, auditedQty: Double?, isDark: Boolean, onQtyChange: (Double?) -> Unit) {
    // حالة محلية للحقل النصي لضمان سلاسة الكتابة
    var textValue by remember(auditedQty) {
        mutableStateOf(auditedQty?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "")
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(2f)) {
            Text(product.name, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark), fontSize = 14.sp)
            Text(product.barcode.ifBlank { "بدون كود" }, color = AppTheme.subText(isDark), fontSize = 11.sp)
        }

        Text(
            text = product.stockQuantity.formatClean(),
            color = AppTheme.subText(isDark),
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )

        OutlinedTextField(
            value = textValue,
            onValueChange = {
                textValue = it
                onQtyChange(it.replace(",", ".").toDoubleOrNull())
            },
            placeholder = { Text("-", color = AppTheme.subText(isDark)) },
            modifier = Modifier.weight(1.5f).height(50.dp),
            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AppTheme.AccentSky,
                unfocusedBorderColor = AppTheme.cardBorder(isDark),
                focusedTextColor = AppTheme.text(isDark),
                unfocusedTextColor = AppTheme.text(isDark)
            )
        )
    }
}
