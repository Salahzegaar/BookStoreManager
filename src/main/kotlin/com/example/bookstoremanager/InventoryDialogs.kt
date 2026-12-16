package com.example.bookstoremanager

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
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
import java.text.SimpleDateFormat
import java.util.Locale

import com.example.bookstoremanager.data.*
import com.example.bookstoremanager.ui.*



fun parseExpiryDateStrict(value: String): Long? = try {
    if (value.isBlank()) 0L else SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(value.trim())?.time
} catch (_: Exception) { null }

fun formatExpiryDate(value: Long): String = if (value <= 0L) "" else SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(value))

@Composable
fun SafeDropdownSelector(
    label: String,
    options: List<String>,
    selectedOption: String,
    onOptionSelected: (String) -> Unit,
    isDark: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = selectedOption, onValueChange = {}, readOnly = true,
            label = { Text(label, color = AppTheme.subText(isDark)) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, null, tint = AppTheme.subText(isDark)) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AppTheme.inputBg(isDark),
                unfocusedContainerColor = AppTheme.inputBg(isDark),
                focusedTextColor = AppTheme.text(isDark),
                unfocusedTextColor = AppTheme.text(isDark),
                focusedBorderColor = AppTheme.GoldPrimary,
                unfocusedBorderColor = AppTheme.cardBorder(isDark)
            ),
            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), modifier = Modifier.fillMaxWidth()
        )
        Box(modifier = Modifier.matchParentSize().clickable { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.background(AppTheme.card(isDark), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)).then(Modifier.padding(2.dp))) {
            if (options.isEmpty()) {
                DropdownMenuItem(text = { Text("يرجى الإضافة من الإعدادات", color = AppTheme.subText(isDark)) }, onClick = { expanded = false })
            } else {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(option, color = AppTheme.text(isDark), fontWeight = FontWeight.Bold) }, onClick = { onOptionSelected(option); expanded = false })
                }
            }
        }
    }
}

@Composable
fun QuickStockAuditDialog(
    inventoryManager: InventoryManager,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onDataChanged: () -> Unit
) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)
    val isAdmin = SessionStore.role(context).ifBlank { "Admin" } == "Admin"

    val productList = remember { inventoryManager.getProductList() }
    var searchQuery by remember { mutableStateOf("") }
    val filteredList = remember(searchQuery, productList) {
        if (searchQuery.isBlank()) productList
        else productList.filter { it.name.contains(searchQuery, ignoreCase = true) || it.barcode.contains(searchQuery, ignoreCase = true) }
    }

    KaseboAlertDialog(
        onDismissRequest = onDismiss, containerColor = AppTheme.card(isDark), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Build, null, tint = AppTheme.GoldPrimary)
                Text("⚡ وضع الجرد السريع", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(420.dp)) {
                PremiumTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = "بحث...", isDark = isDark, icon = Icons.Default.Search)
                if (filteredList.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text("لا يوجد منتجات مطابقة", color = AppTheme.subText(isDark)) }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        itemsIndexed(filteredList) { _, prod ->
                            var qtyInput by remember { mutableStateOf(prod.stockQuantity.formatClean()) }
                            Surface(color = AppTheme.inputBg(isDark), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.name, color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("الوحدة: ${prod.unitType} | السعر: ${prod.sellingPrice.toDzd()}", color = AppTheme.subText(isDark), fontSize = 10.sp)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (isAdmin) {
                                            OutlinedButton(
                                                onClick = {
                                                    val current = qtyInput.toDoubleOrNull() ?: prod.stockQuantity
                                                    if (current > 0) {
                                                        qtyInput = (current - 1).coerceAtLeast(0.0).formatClean()
                                                        prod.stockQuantity = qtyInput.toDoubleOrNull() ?: 0.0
                                                        inventoryManager.updateProduct(prod)
                                                        onDataChanged()
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp),
                                                contentPadding = PaddingValues(0.dp)
                                            ) { Text("-", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)) }
                                        }
                                        Text(text = qtyInput, color = AppTheme.GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.widthIn(min = 35.dp))
                                        if (isAdmin) {
                                            OutlinedButton(
                                                onClick = {
                                                    val current = qtyInput.toDoubleOrNull() ?: prod.stockQuantity
                                                    qtyInput = (current + 1).formatClean()
                                                    prod.stockQuantity = qtyInput.toDoubleOrNull() ?: 0.0
                                                    inventoryManager.updateProduct(prod)
                                                    onDataChanged()
                                                },
                                                modifier = Modifier.size(32.dp),
                                                contentPadding = PaddingValues(0.dp)
                                            ) { Text("+", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { PrimaryAppButton(text = "إغلاق", modifier = Modifier.fillMaxWidth(), onClick = onDismiss) }
    )
}

// ملاحظة تنظيف: BulkAddProductsDialog أُزيلت من هذا الملف — كانت نسخة مكررة
// بالاسم نفسه لدالة في حزمة ui (InventoryBulkDialog.kt)، وتأكدت أن نقطة الاستدعاء
// الوحيدة في المشروع (InventoryScreen.kt) تستخدم نسخة حزمة ui فعلياً (نفس الحزمة،
// بلا حاجة لاستيراد)، فهذه النسخة هنا كانت كوداً ميتاً بالكامل بلا أي مستدعٍ.
