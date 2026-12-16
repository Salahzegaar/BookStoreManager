@file:Suppress("DEPRECATION")
package com.example.bookstoremanager.ui

import com.example.bookstoremanager.AppTheme

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

import com.example.bookstoremanager.*
import com.example.bookstoremanager.data.*
import org.json.JSONArray

// ==========================================
// 💾 محرك بيانات حركات المنتجات (حقيقي)
// ==========================================


@Composable
fun AuditReportScreen(inventoryManager: InventoryManager, isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var allProducts by remember { mutableStateOf(inventoryManager.getProductList()) }
    var searchQuery by remember { mutableStateOf("") }
    var countedQuantities by remember { mutableStateOf(mapOf<String, String>()) }

    val totalProducts = allProducts.size
    val countedProductsCount = countedQuantities.count { it.value.isNotBlank() }
    var differencesCount = 0
    var quantityDifference = 0.0
    var valueDifference = 0.0

    allProducts.forEach { product ->
        val countStr = countedQuantities[product.id]
        if (!countStr.isNullOrBlank()) {
            val countedQty = countStr.toDoubleOrNull() ?: product.stockQuantity
            val diff = countedQty - product.stockQuantity
            if (diff != 0.0) {
                differencesCount++
                quantityDifference += diff
                valueDifference += (diff * product.purchasePrice)
            }
        }
    }

    val filteredProducts = allProducts.filter {
        it.name.contains(searchQuery, ignoreCase = true) || it.barcode.contains(searchQuery, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark))) {
        Row(
            modifier = Modifier.fillMaxWidth().background(AppTheme.card(isDark)).padding(16.dp).statusBarsPadding(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = AppTheme.text(isDark))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الجرد", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Icon(Icons.Default.FactCheck, null, tint = AppTheme.AccentSky)
            }
            Spacer(modifier = Modifier.size(48.dp))
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("بحث", fontSize = 12.sp, color = AppTheme.subText(isDark), fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("الكود، الاسم، المرجع...", fontSize = 12.sp, color = AppTheme.subText(isDark)) },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall),
                        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = AppTheme.cardBorder(isDark), focusedBorderColor = AppTheme.AccentSky)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { countedQuantities = mapOf() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = AppTheme.PremiumGold),
                            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)
                        ) {
                            Text("مسح الادخال", color = AppTheme.GoldPrimaryText, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                var updated = 0
                                allProducts.forEach { product ->
                                    val countStr = countedQuantities[product.id]
                                    if (!countStr.isNullOrBlank()) {
                                        val newQty = countStr.toDoubleOrNull()
                                        if (newQty != null && newQty != product.stockQuantity) {
                                            product.stockQuantity = newQty
                                            inventoryManager.updateProduct(product)
                                            updated++
                                        }
                                    }
                                }
                                if (updated > 0) {
                                    Toast.makeText(context, "تم تأكيد وتحديث $updated منتجات!", Toast.LENGTH_SHORT).show()
                                    countedQuantities = mapOf()
                                    allProducts = inventoryManager.getProductList()
                                } else {
                                    Toast.makeText(context, "لم تقم بإدخال أي فروقات.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = AppTheme.AccentSky),
                            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)
                        ) {
                            Text("تأكيد الجرد", color = AppTheme.GoldPrimaryText, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    AuditStatRow("المنتجات", "$totalProducts", isDark = isDark)
                    HorizontalDivider(color = AppTheme.inputBg(isDark))
                    AuditStatRow("منتجات محسوبة", "$countedProductsCount", isDark = isDark)
                    HorizontalDivider(color = AppTheme.inputBg(isDark))
                    AuditStatRow("فروقات", "$differencesCount", isDark = isDark)
                    HorizontalDivider(color = AppTheme.inputBg(isDark))
                    AuditStatRow("فرق الكمية", quantityDifference.formatClean(), isDark = isDark)
                    HorizontalDivider(color = AppTheme.inputBg(isDark))
                    val diffColor = if (valueDifference < 0) AppTheme.ColorDanger else if (valueDifference > 0) AppTheme.ColorSuccess else AppTheme.text(isDark)
                    AuditStatRow("قيمة الفرق", valueDifference.toDzd(), isDark = isDark, isBold = true, textColor = diffColor)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().background(AppTheme.inputBg(isDark)).padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("المنتج", color = AppTheme.text(isDark), modifier = Modifier.weight(2f), fontSize = 12.sp)
                        Text("النظام", color = AppTheme.text(isDark), modifier = Modifier.weight(1f), fontSize = 12.sp, textAlign = TextAlign.Center)
                        Text("الفعلي", color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 12.sp, textAlign = TextAlign.Center)
                    }

                    filteredProducts.forEach { product ->
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(2f)) {
                                Text(product.name, color = AppTheme.text(isDark), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(product.barcode.ifBlank { "بدون كود" }, color = AppTheme.subText(isDark), fontSize = 10.sp)
                            }
                            Text(product.stockQuantity.formatClean(), color = AppTheme.subText(isDark), modifier = Modifier.weight(1f), fontSize = 12.sp, textAlign = TextAlign.Center)
                            OutlinedTextField(
                                value = countedQuantities[product.id] ?: "",
                                onValueChange = { newValue -> countedQuantities = countedQuantities.toMutableMap().apply { put(product.id, newValue) } },
                                modifier = Modifier.weight(1.5f).height(50.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = AppTheme.inputBg(isDark),
                                    unfocusedContainerColor = AppTheme.bg(isDark),
                                    focusedBorderColor = AppTheme.AccentSky,
                                    unfocusedBorderColor = AppTheme.cardBorder(isDark)
                                ),
                                placeholder = { Text("-", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = AppTheme.subText(isDark)) }
                            )
                        }
                        HorizontalDivider(color = AppTheme.inputBg(isDark))
                    }
                }
            }
        }
    }
}

@Composable
fun AuditStatRow(label: String, value: String, isDark: Boolean, isBold: Boolean = false, textColor: Color = AppTheme.subText(isDark)) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = AppTheme.subText(isDark), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(value, color = textColor, fontSize = if (isBold) 18.sp else 16.sp, fontWeight = if (isBold) FontWeight.Black else FontWeight.Bold)
    }
}

// ==========================================
// 2️⃣ حركة المخزون الشاملة + النوافذ المنبثقة
// ==========================================

@Composable
fun StockMovementReportScreen(
    inventoryManager: InventoryManager,
    isDark: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val products = remember { inventoryManager.getProductList() }
    val sales = remember { inventoryManager.getSalesHistory() }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }

    val saleByProduct = sales.groupBy { it.productId }
    val movementRows = products.map { product ->
        val productSales = saleByProduct[product.id].orEmpty()
        val soldQty = productSales.sumOf { it.quantity }
        val revenue = productSales.sumOf { it.revenue }
        val purchases = getProductTransactions(context, product.id, isSale = false)
        val purchasedQty = purchases.sumOf { it.quantity }
        Triple(product, purchasedQty, soldQty)
    }.filter { it.second > 0.0 || it.third > 0.0 }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark))) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp).statusBarsPadding(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "عودة", tint = AppTheme.text(isDark))
            }
            Text("حركة المخزون", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.size(48.dp))
        }

        val totalPurchased = movementRows.sumOf { it.second }
        val totalSold = movementRows.sumOf { it.third }
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MovementStatCard("المشتريات", totalPurchased.formatClean(), Icons.Default.AddBox, AppTheme.ColorSuccess, AppTheme.card(isDark), isDark, Modifier.weight(1f))
            MovementStatCard("المبيعات", totalSold.formatClean(), Icons.Default.RemoveShoppingCart, AppTheme.ColorDanger, AppTheme.card(isDark), isDark, Modifier.weight(1f))
        }

        if (movementRows.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("لا توجد حركات مخزون مسجلة.", color = AppTheme.subText(isDark))
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(movementRows) { row ->
                    val product = row.first
                    val productSales = saleByProduct[product.id].orEmpty()
                    val revenue = productSales.sumOf { it.revenue }
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { selectedProduct = product },
                        colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
                        border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(product.name, color = AppTheme.text(isDark), fontWeight = FontWeight.Bold)
                                Text("${product.stockQuantity.formatClean()} ${product.unitType}", color = AppTheme.AccentSky, fontWeight = FontWeight.Bold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("شراء: ${row.second.formatClean()}", color = AppTheme.subText(isDark), fontSize = 12.sp)
                                Text("بيع: ${row.third.formatClean()}", color = AppTheme.subText(isDark), fontSize = 12.sp)
                                Text(revenue.toDzd(), color = AppTheme.ColorSuccess, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    selectedProduct?.let { product ->
        SalesHistoryDialog(inventoryManager, product, isDark) { selectedProduct = null }
    }
}

@Composable
fun StagnantProductsReportScreen(
    inventoryManager: InventoryManager,
    isDark: Boolean,
    onBack: () -> Unit
) {
    val products = remember { inventoryManager.getProductList() }
    val sales = remember { inventoryManager.getSalesHistory() }
    val lastSaleByProduct = sales.groupBy { it.productId }.mapValues { (_, rows) -> rows.maxOfOrNull { it.timestamp } ?: 0L }
    val now = System.currentTimeMillis()
    val stagnantDays = 30L
    val stagnant = products.filter { product ->
        val lastSale = lastSaleByProduct[product.id] ?: 0L
        lastSale == 0L || now - lastSale >= stagnantDays * 24L * 60L * 60L * 1000L
    }.sortedByDescending { it.stockQuantity * it.purchasePrice }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark))) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp).statusBarsPadding(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "عودة", tint = AppTheme.text(isDark))
            }
            Text("المنتجات الراكدة", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.size(48.dp))
        }

        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
            border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)
        ) {
            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("بدون مبيعات لمدة 30 يومًا", color = AppTheme.subText(isDark), fontSize = 12.sp)
                Text("${stagnant.size}", color = AppTheme.PremiumGold, fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
        }

        if (stagnant.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("لا توجد منتجات راكدة حسب معيار 30 يومًا.", color = AppTheme.subText(isDark))
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stagnant) { product ->
                    val lastSale = lastSaleByProduct[product.id] ?: 0L
                    val lastSaleText = if (lastSale == 0L) "لم تُسجل مبيعات" else {
                        java.text.SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(lastSale))
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
                        border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(product.name, color = AppTheme.text(isDark), fontWeight = FontWeight.Bold)
                                Text("آخر بيع: $lastSaleText", color = AppTheme.subText(isDark), fontSize = 11.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("المخزون: ${product.stockQuantity.formatClean()}", color = AppTheme.AccentSky, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text((product.stockQuantity * product.purchasePrice).toDzd(), color = AppTheme.ColorDanger, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
