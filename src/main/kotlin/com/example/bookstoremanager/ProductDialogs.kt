package com.example.bookstoremanager

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID
import java.text.SimpleDateFormat
import java.util.Locale

import com.example.bookstoremanager.data.*
import com.example.bookstoremanager.ui.*



@Composable
fun AddProductDialog(
    inventoryManager: InventoryManager,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onDataChanged: () -> Unit
) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)
    val isAdmin = SessionStore.role(context).ifBlank { "Admin" } == "Admin"

    val categoriesList = remember { prefs.getString("store_categories", "عام")?.split(",")?.filter { it.isNotBlank() } ?: listOf("عام") }
    val unitsList = remember { prefs.getString("store_units", "قطعة")?.split(",")?.filter { it.isNotBlank() } ?: listOf("قطعة") }

    var name by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var purchasePrice by remember { mutableStateOf("") }
    var sellingPrice by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var wholesalePrice by remember { mutableStateOf("") }
    var minStock by remember { mutableStateOf("5") }
    var expiryDate by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(categoriesList.firstOrNull() ?: "عام") }
    var selectedUnit by remember { mutableStateOf(unitsList.firstOrNull() ?: "قطعة") }
    var selectedImageUri by remember { mutableStateOf("") }

    // 📸 حالة للتحكم في ظهور نافذة ماسح الباركود
    var showScanner by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = AppTheme.text(isDark),
        unfocusedTextColor = AppTheme.text(isDark),
        focusedContainerColor = AppTheme.inputBg(isDark),
        unfocusedContainerColor = AppTheme.inputBg(isDark),
        focusedBorderColor = AppTheme.GoldPrimary,
        unfocusedBorderColor = AppTheme.cardBorder(isDark),
        focusedLabelColor = AppTheme.GoldPrimary,
        unfocusedLabelColor = AppTheme.subText(isDark)
    )

    KaseboAlertDialog(
        onDismissRequest = onDismiss, 
        containerColor = AppTheme.card(isDark), 
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge),
        icon = { Icon(Icons.Default.Inventory2, null, tint = AppTheme.PremiumGold) },
        title = { Text("إضافة منتج جديد", color = AppTheme.text(isDark), fontWeight = FontWeight.Black, fontSize = 19.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                KaseboDialogSection("هوية المنتج", isDark, "الاسم والتصنيف والوحدة والباركود", Icons.Default.Inventory2) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم المنتج *") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = fieldColors)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { SafeDropdownSelector("القسم", categoriesList, category, { category = it }, isDark) }
                        Box(Modifier.weight(1f)) { SafeDropdownSelector("الوحدة", unitsList, selectedUnit, { selectedUnit = it }, isDark) }
                    }
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("الباركود") }, trailingIcon = { IconButton(onClick = { showScanner = true }) { Icon(Icons.Default.QrCodeScanner, "مسح الباركود", tint = AppTheme.GoldPrimary) } }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = fieldColors)
                }
                KaseboDialogSection("الأسعار", isDark, "أسعار الشراء والبيع والجملة", Icons.Default.Payments) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isAdmin) {
                            OutlinedTextField(value = purchasePrice, onValueChange = { purchasePrice = it }, label = { Text("سعر الشراء") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = fieldColors)
                        }
                        OutlinedTextField(value = sellingPrice, onValueChange = { sellingPrice = it }, label = { Text("سعر البيع *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = fieldColors)
                    }
                    OutlinedTextField(value = wholesalePrice, onValueChange = { wholesalePrice = it }, label = { Text("سعر الجملة") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = fieldColors)
                }
                KaseboDialogSection("المخزون والصلاحية", isDark, "الكمية الأولية وحد التنبيه وتاريخ الانتهاء", Icons.Default.Inventory) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = quantity, onValueChange = { quantity = it }, label = { Text("الكمية الابتدائية") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = fieldColors)
                        OutlinedTextField(value = minStock, onValueChange = { minStock = it }, label = { Text("حد التنبيه") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = fieldColors)
                    }
                    OutlinedTextField(value = expiryDate, onValueChange = { expiryDate = it }, label = { Text("تاريخ الصلاحية (YYYY-MM-DD، اختياري)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = fieldColors)
                }
            }
        },
        confirmButton = {
            PrimaryAppButton(text = "حفظ المنتج", modifier = Modifier.fillMaxWidth()) {
                val pPrice = purchasePrice.replace(",", ".").toDoubleOrNull() ?: 0.0
                val sPrice = sellingPrice.replace(",", ".").toDoubleOrNull() ?: 0.0
                val qty = quantity.replace(",", ".").toDoubleOrNull() ?: 0.0
                val wholesale = wholesalePrice.replace(",", ".").toDoubleOrNull() ?: 0.0
                val min = minStock.replace(",", ".").toDoubleOrNull() ?: 5.0
                val expiry = parseExpiryDateStrict(expiryDate) ?: 0L
                if (name.isNotBlank() && sPrice > 0) {
                    val newProduct = Product(
                        id = System.currentTimeMillis().toString(),
                        name = name.trim(),
                        barcode = barcode.trim(),
                        purchasePrice = pPrice,
                        sellingPrice = sPrice,
                        wholesalePrice = wholesale,
                        stockQuantity = qty,
                        minStockAlert = min,
                        expiryDate = expiry,
                        category = category,
                        unitType = selectedUnit,
                        imageUrl = selectedImageUri
                    )
                    inventoryManager.addProduct(newProduct)
                    onDataChanged()
                    onDismiss()
                    Toast.makeText(context, "تمت إضافة المنتج بنجاح!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "الرجاء إدخال اسم وسعر بيع صحيحين", Toast.LENGTH_SHORT).show()
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
    )

    // 📸 استدعاء نافذة الماسح عند الضغط على الزر
    if (showScanner) {
        BarcodeScannerDialog(
            onBarcodeScanned = { scannedCode ->
                barcode = scannedCode
                showScanner = false
            },
            onDismiss = { showScanner = false }
        )
    }
}

@Composable
fun EditProductDialog(
    product: Product,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    // 👈 السطر السحري الذي كان مفقوداً!
    val context = LocalContext.current

    var nameInput by remember { mutableStateOf(product.name) }
    var barcodeInput by remember { mutableStateOf(product.barcode) }
    var purchasePriceInput by remember { mutableStateOf(product.purchasePrice.formatClean()) }
    var sellingPriceInput by remember { mutableStateOf(product.sellingPrice.formatClean()) }
    var stockQuantityInput by remember { mutableStateOf(product.stockQuantity.formatClean()) }
    var expiryDateInput by remember { mutableStateOf(formatExpiryDate(product.expiryDate)) }
    var categoryInput by remember { mutableStateOf(product.category) }
    var unitTypeInput by remember { mutableStateOf(product.unitType) }
    var selectedImageUri by remember { mutableStateOf(product.imageUrl) }
    var showEditScanner by remember { mutableStateOf(false) }

    // 🛠️ معالجة الفاصلة والنقطة للأرقام بدقة لتجنب اختفاء السعر
    val purchaseVal = purchasePriceInput.replace(",", ".").toDoubleOrNull() ?: 0.0
    val sellingVal = sellingPriceInput.replace(",", ".").toDoubleOrNull() ?: 0.0
    val netProfit = sellingVal - purchaseVal
    val profitPercentage = if (purchaseVal > 0.0) (netProfit / purchaseVal) * 100 else 0.0

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = AppTheme.text(isDark),
        unfocusedTextColor = AppTheme.text(isDark),
        focusedContainerColor = AppTheme.inputBg(isDark),
        unfocusedContainerColor = AppTheme.inputBg(isDark),
        focusedBorderColor = AppTheme.GoldPrimary,
        unfocusedBorderColor = AppTheme.cardBorder(isDark),
        focusedLabelColor = AppTheme.GoldPrimary,
        unfocusedLabelColor = AppTheme.subText(isDark)
    )

    KaseboAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.card(isDark),
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge),
        title = {
            Text(
                text = "✏️ تعديل بيانات المنتج",
                color = AppTheme.text(isDark),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp)
                .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("اسم المنتج") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                    colors = fieldColors
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = purchasePriceInput,
                        onValueChange = { purchasePriceInput = it },
                        label = { Text("سعر الشراء") },
                        trailingIcon = { Text("دج", color = AppTheme.subText(isDark), fontSize = 11.sp) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                        colors = fieldColors
                    )

                    OutlinedTextField(
                        value = sellingPriceInput,
                        onValueChange = { sellingPriceInput = it },
                        label = { Text("سعر البيع") },
                        trailingIcon = { Text("دج", color = AppTheme.subText(isDark), fontSize = 11.sp) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                        colors = fieldColors
                    )
                }

                if (sellingVal > 0) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (netProfit >= 0) AppTheme.ColorSuccess.copy(alpha = 0.15f) else AppTheme.ColorDanger.copy(alpha = 0.15f)
                        ),
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "📊 مؤشر الربحية المتوقع:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppTheme.text(isDark)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "الربح: ${netProfit.toDzd()}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (netProfit >= 0) AppTheme.ColorSuccess else AppTheme.ColorDanger
                                )
                                Text(
                                    text = "الهامش: ${String.format(java.util.Locale.getDefault(), "%.1f", profitPercentage)}%",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppTheme.subText(isDark)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = stockQuantityInput,
                    onValueChange = { stockQuantityInput = it },
                    label = { Text("الكمية بالمخزون") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                    colors = fieldColors
                )

                OutlinedTextField(
                    value = barcodeInput,
                    onValueChange = { barcodeInput = it },
                    label = { Text("رقم الباركود (اختياري)") },
                    trailingIcon = {
                        IconButton(onClick = { showEditScanner = true }) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = "مسح الباركود",
                                tint = AppTheme.GoldPrimary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                    colors = fieldColors
                )

                OutlinedTextField(
                    value = expiryDateInput,
                    onValueChange = { expiryDateInput = it },
                    label = { Text("تاريخ انتهاء الصلاحية (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                    colors = fieldColors
                )

                OutlinedTextField(
                    value = categoryInput,
                    onValueChange = { categoryInput = it },
                    label = { Text("القسم / التصنيف") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                    colors = fieldColors
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanBarcode = barcodeInput.trim()
                    val cleanName = nameInput.trim()
                    val parsedExpiry = parseExpiryDateStrict(expiryDateInput)
                    if (parsedExpiry == null) {
                        Toast.makeText(context, "تاريخ الصلاحية غير صحيح. استخدم YYYY-MM-DD", Toast.LENGTH_LONG).show()
                        return@Button
                    }
                    val parsedPurchase = purchasePriceInput.replace(",", ".").toDoubleOrNull()
                    val parsedSelling = sellingPriceInput.replace(",", ".").toDoubleOrNull()
                    val parsedStock = stockQuantityInput.replace(",", ".").toDoubleOrNull()
                    if (parsedPurchase == null || parsedSelling == null || parsedStock == null) {
                        Toast.makeText(context, "تحقق من أسعار المنتج والكمية المدخلة", Toast.LENGTH_LONG).show()
                        return@Button
                    }

                    val updatedProduct = product.copy(
                        name = cleanName,
                        barcode = cleanBarcode,
                        // 🛠️ الحفظ الآمن للأرقام لمنع أي اختفاء لسعر الشراء أو الكمية
                        purchasePrice = parsedPurchase,
                        sellingPrice = parsedSelling,
                        stockQuantity = parsedStock,
                        expiryDate = parsedExpiry,
                        category = categoryInput.trim().ifBlank { "عام" },
                        unitType = unitTypeInput,
                        imageUrl = selectedImageUri
                    )

                    updatedProduct.validationError()?.let {
                        Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                        return@Button
                    }

                    onSave(updatedProduct)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AppTheme.GoldPrimary)
            ) {
                Text("حفظ التعديلات", color = AppTheme.GoldPrimaryText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("إلغاء", color = AppTheme.subText(isDark))
            }
        }
    )

    if (showEditScanner) {
        BarcodeScannerDialog(
            onBarcodeScanned = { scannedCode ->
                barcodeInput = scannedCode
                showEditScanner = false
                Toast.makeText(context, "تم مسح الباركود: $scannedCode", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showEditScanner = false }
        )
    }
}
