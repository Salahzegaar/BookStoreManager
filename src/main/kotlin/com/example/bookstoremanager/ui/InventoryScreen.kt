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
fun InventoryTab(inventoryManager: InventoryManager, refreshTrigger: Int, isDark: Boolean, onDataChanged: () -> Unit) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)

    val isAdmin = SessionStore.role(context).ifBlank { "Admin" } == "Admin"

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("الكل") }
    var showAddProductDialog by remember { mutableStateOf(false) }
    var showBulkAddDialog by remember { mutableStateOf(false) }
    var showCartDialog by remember { mutableStateOf(false) }
    var showQuickAuditDialog by remember { mutableStateOf(false) }
    var showSearchScanner by remember { mutableStateOf(false) }
    var productToEdit by remember { mutableStateOf<Product?>(null) }
    var productToCart by remember { mutableStateOf<Product?>(null) }

    val cartSize = remember(refreshTrigger) { try { inventoryManager.getShoppingCart().size } catch (e: Exception) { 0 } }

    val allProducts = remember(refreshTrigger) { inventoryManager.getProductList().toList() }
    val availableCount = remember(allProducts) { allProducts.count { it.stockQuantity > 0 } }
    val outOfStockCount = remember(allProducts) { allProducts.count { it.stockQuantity <= 0 } }

    val debouncedQuery = rememberDebouncedValue(searchQuery)
    val filteredProducts = remember(refreshTrigger, debouncedQuery, filterMode) {
        allProducts.filter {
            (it.name.contains(debouncedQuery, ignoreCase = true) ||
                it.barcode.contains(debouncedQuery, ignoreCase = true) ||
                it.category.contains(debouncedQuery, ignoreCase = true)) &&
            when (filterMode) {
                "متوفر" -> it.stockQuantity > 0
                "نفاد المخزون" -> it.stockQuantity <= 0
                else -> true
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {

            Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("المنتجات والمخزون", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))

                if (isAdmin) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = { showQuickAuditDialog = true }, modifier = Modifier.size(36.dp).background(AppTheme.inputBg(isDark), RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium))) {
                            Icon(Icons.Default.Build, contentDescription = "جرد سريع", tint = AppTheme.GoldPrimary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { showBulkAddDialog = true }, modifier = Modifier.size(36.dp).background(AppTheme.inputBg(isDark), RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium))) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "كاتالوج جماعي", tint = AppTheme.GoldPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    PremiumTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = "ابحث بالاسم أو الباركود...", isDark = isDark, icon = Icons.Default.Search)
                }
                IconButton(onClick = { showSearchScanner = true }, modifier = Modifier.size(52.dp).background(AppTheme.GoldPrimary.copy(alpha = 0.15f), RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium))) {
                    Icon(imageVector = Icons.Default.QrCodeScanner, contentDescription = "مسح باركود وإضافة للسلة", tint = AppTheme.GoldPrimary, modifier = Modifier.size(24.dp))
                }
            }

            StatCard(title = "إجمالي المنتجات", value = "${allProducts.size}", icon = Icons.Default.Category, color = AppTheme.AccentSky, isDark = isDark)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard(title = "المنتجات المتوفرة", value = "$availableCount", icon = Icons.Default.CheckCircle, color = AppTheme.ColorSuccess, isDark = isDark, modifier = Modifier.weight(1f).clickable { filterMode = "متوفر" })
                StatCard(title = "غير متوفرة", value = "$outOfStockCount", icon = Icons.Default.Warning, color = AppTheme.ColorDanger, isDark = isDark, modifier = Modifier.weight(1f).clickable { filterMode = "نفاد المخزون" })
            }

            if (filterMode != "الكل") {
                TextButton(onClick = { filterMode = "الكل" }, modifier = Modifier.fillMaxWidth()) {
                    Text("إلغاء الفلتر (عرض الكل)", color = AppTheme.GoldPrimary, fontWeight = FontWeight.Bold)
                }
            } else {
                Spacer(Modifier.height(8.dp))
            }

            if (filteredProducts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                    Text("لا توجد منتجات.", color = AppTheme.subText(isDark), fontSize = 13.sp)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize().weight(1f)) {
                    itemsIndexed(filteredProducts, key = { index, prod -> "${prod.id}_$index" }) { _, prod ->
                        ProductPremiumCard(
                            product = prod, isDark = isDark, isAdmin = isAdmin,
                            onAddToCart = { productToCart = prod },
                            onEdit = { productToEdit = prod },
                            onDelete = { try { inventoryManager.removeProduct(prod.id); onDataChanged() } catch (e: Exception) { Toast.makeText(context, "خطأ في الحذف", Toast.LENGTH_SHORT).show() } }
                        )
                    }
                    item { Spacer(Modifier.height(100.dp)) }
                }
            }
        }

        Column(modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (cartSize > 0) {
                ExtendedFloatingActionButton(onClick = { showCartDialog = true }, containerColor = AppTheme.ColorSuccess, contentColor = Color.White, shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)) {
                    Text("🛒 السلة ($cartSize)", fontWeight = FontWeight.Bold)
                }
            }
            if (isAdmin) {
                FloatingActionButton(onClick = { showAddProductDialog = true }, containerColor = AppTheme.GoldPrimary, contentColor = AppTheme.GoldPrimaryText, shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)) {
                    Icon(Icons.Default.Add, contentDescription = "إضافة منتج")
                }
            }
        }
    }

    if (showSearchScanner) {
        BarcodeScannerDialog(
            onBarcodeScanned = { code -> showSearchScanner = false; inventoryManager.scanAndAddToCart(code) { success, msg -> Toast.makeText(context, msg, if(success) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show(); if (success) { onDataChanged() } else { searchQuery = code } } },
            onDismiss = { showSearchScanner = false }
        )
    }

    if (showAddProductDialog) AddProductDialog(inventoryManager, isDark, { showAddProductDialog = false }, onDataChanged)
    if (showBulkAddDialog) BulkAddProductsDialog(inventoryManager, isDark, { showBulkAddDialog = false }, onDataChanged)
    if (showQuickAuditDialog) QuickStockAuditDialog(inventoryManager, isDark, { showQuickAuditDialog = false }, onDataChanged)

    if (productToEdit != null) { EditProductDialog(product = productToEdit!!, isDark = isDark, onDismiss = { productToEdit = null }, onSave = { updatedProduct -> inventoryManager.updateProduct(updatedProduct); productToEdit = null; onDataChanged() }) }

    if (productToCart != null) {
        val targetProduct = productToCart!!
        AddToCartDialog(targetProduct, isDark, { productToCart = null }) { qty ->
            if (inventoryManager.addToCart(targetProduct, qty)) { onDataChanged(); productToCart = null; Toast.makeText(context, "تمت الإضافة للسلة!", Toast.LENGTH_SHORT).show() } else { Toast.makeText(context, "الكمية المطلوبة غير متوفرة!", Toast.LENGTH_SHORT).show() }
        }
    }

    if (showCartDialog) {
        CartDialog(inventoryManager, isDark, onDataChanged, { showCartDialog = false }) { invoice ->
            showCartDialog = false; onDataChanged(); Toast.makeText(context, "تم تسجيل الدفع بنجاح!", Toast.LENGTH_SHORT).show()
            val sendIntent = Intent().apply { action = Intent.ACTION_SEND; putExtra(Intent.EXTRA_TEXT, invoice); type = "text/plain" }
            context.startActivity(Intent.createChooser(sendIntent, "مشاركة الفاتورة"))
        }
    }
}
