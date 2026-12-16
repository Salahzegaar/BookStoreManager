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
fun StockAlertsReportScreen(inventoryManager: InventoryManager, isDark: Boolean, onBack: () -> Unit) {
    val lowStockProducts = inventoryManager.getProductList().filter { it.stockQuantity <= it.minStockAlert }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "عودة", tint = AppTheme.text(isDark)) }
            Text("تنبيه المخزون ⚠️", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
        }

        if (lowStockProducts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("المخزون بحالة جيدة ولا توجد نواقص.", color = AppTheme.subText(isDark)) }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(lowStockProducts) { p ->
                    Card(colors = CardDefaults.cardColors(containerColor = AppTheme.ColorDanger.copy(alpha = 0.1f)), border = BorderStroke(1.dp, AppTheme.ColorDanger.copy(alpha = 0.3f)), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(p.name, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark), fontSize = 16.sp)
                                Text("حد التنبيه: ${p.minStockAlert.formatClean()}", fontSize = 12.sp, color = AppTheme.subText(isDark))
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("الكمية", fontSize = 10.sp, color = AppTheme.subText(isDark))
                                Text(p.stockQuantity.formatClean(), fontWeight = FontWeight.Black, fontSize = 20.sp, color = AppTheme.ColorDanger)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProductsListReportScreen(inventoryManager: InventoryManager, isDark: Boolean, onBack: () -> Unit) {
    val products = inventoryManager.getProductList()
    val totalCost = products.sumOf { it.purchasePrice * it.stockQuantity }
    val totalRetail = products.sumOf { it.sellingPrice * it.stockQuantity }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "عودة", tint = AppTheme.text(isDark)) }
            Text("قائمة المنتجات 📦", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("إجمالي التكلفة", fontSize = 11.sp, color = AppTheme.subText(isDark))
                    Text(totalCost.toDzd(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppTheme.ColorDanger)
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("القيمة البيعية", fontSize = 11.sp, color = AppTheme.subText(isDark))
                    Text(totalRetail.toDzd(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppTheme.ColorSuccess)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (products.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("لا توجد منتجات.", color = AppTheme.subText(isDark)) }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(products) { product ->
                    Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), border = BorderStroke(1.dp, AppTheme.inputBg(isDark)), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(product.name, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark), fontSize = 14.sp)
                                Text("المخزون: ${product.stockQuantity.formatClean()} ${product.unitType}", color = AppTheme.subText(isDark), fontSize = 12.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(product.sellingPrice.toDzd(), fontWeight = FontWeight.Bold, color = AppTheme.ColorSuccess, fontSize = 14.sp)
                                Text("شراء: ${product.purchasePrice.toDzd()}", color = AppTheme.subText(isDark), fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
