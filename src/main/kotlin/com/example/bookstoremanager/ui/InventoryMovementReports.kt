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
fun SalesHistoryDialog(inventoryManager: InventoryManager, product: Product, isDark: Boolean, onDismiss: () -> Unit) {
    var transactions by remember { mutableStateOf<List<ProductTransaction>>(emptyList()) }

    LaunchedEffect(product.id) {
        transactions = inventoryManager.getSalesHistory()
            .filter { it.productId == product.id }
            .map { sale ->
                ProductTransaction(
                    date = java.text.SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(sale.timestamp)),
                    partyName = "نقدي",
                    quantity = sale.quantity,
                    unitPrice = if (sale.quantity > 0.0) sale.revenue / sale.quantity else 0.0,
                    total = sale.revenue,
                    productId = sale.productId,
                    isSale = true
                )
            }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.85f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark))) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(AppTheme.card(isDark)).padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("سجل البيع", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(product.name, color = AppTheme.text(isDark).copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                    Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)).background(AppTheme.ColorDanger).clickable { onDismiss() }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, null, tint = AppTheme.text(isDark), modifier = Modifier.size(20.dp))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth().background(AppTheme.bg(isDark)).padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("التاريخ", modifier = Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = AppTheme.subText(isDark))
                    Text("العميل", modifier = Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = AppTheme.subText(isDark))
                    Text("الكمية", modifier = Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = AppTheme.subText(isDark))
                    Text("السعر", modifier = Modifier.weight(1.2f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = AppTheme.subText(isDark))
                    Text("المجموع", modifier = Modifier.weight(1.2f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = AppTheme.subText(isDark))
                }
                HorizontalDivider(color = AppTheme.cardBorder(isDark))

                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    if (transactions.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("لا توجد مبيعات مسجلة لهذا المنتج", color = AppTheme.subText(isDark), fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        items(transactions) { t ->
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(t.date, modifier = Modifier.weight(1f), fontSize = 11.sp, textAlign = TextAlign.Center, color = AppTheme.text(isDark))
                                Text(t.partyName.ifBlank { "نقدي" }, modifier = Modifier.weight(1f), fontSize = 11.sp, textAlign = TextAlign.Center, color = AppTheme.text(isDark))
                                Text(t.quantity.formatClean(), modifier = Modifier.weight(1f), fontSize = 11.sp, textAlign = TextAlign.Center, color = AppTheme.text(isDark))
                                Text(t.unitPrice.toDzd(), modifier = Modifier.weight(1.2f), fontSize = 11.sp, textAlign = TextAlign.Center, color = AppTheme.text(isDark))
                                Text(t.total.toDzd(), modifier = Modifier.weight(1.2f), fontSize = 11.sp, textAlign = TextAlign.Center, color = AppTheme.text(isDark), fontWeight = FontWeight.Bold)
                            }
                            HorizontalDivider(color = AppTheme.inputBg(isDark))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PurchaseHistoryDialog(product: Product, isDark: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var transactions by remember { mutableStateOf<List<ProductTransaction>>(emptyList()) }

    LaunchedEffect(product.id) {
        transactions = getProductTransactions(context, product.id, isSale = false)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.85f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark))) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(AppTheme.card(isDark)).padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("سجل الشراء", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(product.name, color = AppTheme.text(isDark).copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                    Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)).background(AppTheme.ColorDanger).clickable { onDismiss() }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Close, null, tint = AppTheme.text(isDark), modifier = Modifier.size(20.dp))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth().background(AppTheme.bg(isDark)).padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("التاريخ", modifier = Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = AppTheme.subText(isDark))
                    Text("المورد", modifier = Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = AppTheme.subText(isDark))
                    Text("الكمية", modifier = Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = AppTheme.subText(isDark))
                    Text("السعر", modifier = Modifier.weight(1.2f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = AppTheme.subText(isDark))
                    Text("المجموع", modifier = Modifier.weight(1.2f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = AppTheme.subText(isDark))
                }
                HorizontalDivider(color = AppTheme.cardBorder(isDark))

                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    if (transactions.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("لا توجد مشتريات مسجلة لهذا المنتج", color = AppTheme.subText(isDark), fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        items(transactions) { t ->
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(t.date, modifier = Modifier.weight(1f), fontSize = 11.sp, textAlign = TextAlign.Center, color = AppTheme.text(isDark))
                                Text(t.partyName.ifBlank { "غير معروف" }, modifier = Modifier.weight(1f), fontSize = 11.sp, textAlign = TextAlign.Center, color = AppTheme.text(isDark))
                                Text(t.quantity.formatClean(), modifier = Modifier.weight(1f), fontSize = 11.sp, textAlign = TextAlign.Center, color = AppTheme.text(isDark))
                                Text(t.unitPrice.toDzd(), modifier = Modifier.weight(1.2f), fontSize = 11.sp, textAlign = TextAlign.Center, color = AppTheme.text(isDark))
                                Text(t.total.toDzd(), modifier = Modifier.weight(1.2f), fontSize = 11.sp, textAlign = TextAlign.Center, color = AppTheme.text(isDark), fontWeight = FontWeight.Bold)
                            }
                            HorizontalDivider(color = AppTheme.inputBg(isDark))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MovementStatCard(title: String, value: String, icon: ImageVector, color: Color, bgColor: Color, isDark: Boolean, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = if (isDark) AppTheme.card(isDark) else bgColor), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), modifier = modifier.height(80.dp)) {
        Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(color = color.copy(alpha = 0.2f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMicro), modifier = Modifier.size(28.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = color, modifier = Modifier.size(16.dp)) }
                }
                Text(value, fontWeight = FontWeight.Black, fontSize = 14.sp, color = AppTheme.text(isDark))
            }
            Text(title, fontSize = 10.sp, color = AppTheme.subText(isDark), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

// ==========================================
// 3️⃣ المنتجات الراكدة، التنبيهات وقائمة المنتجات
// ==========================================
