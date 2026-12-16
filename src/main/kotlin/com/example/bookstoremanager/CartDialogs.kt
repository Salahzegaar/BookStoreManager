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
fun CartDialog(
    inventoryManager: InventoryManager,
    isDark: Boolean,
    onDataChanged: () -> Unit,
    onDismiss: () -> Unit,
    onCheckout: (String) -> Unit
) {
    val context = LocalContext.current
    var cartItems by remember { mutableStateOf(inventoryManager.getShoppingCart().toList()) }
    val total = cartItems.sumOf { it.getTotalPrice() }
    var customerPhoneInput by remember { mutableStateOf("") }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = AppTheme.text(isDark),
        unfocusedTextColor = AppTheme.text(isDark),
        focusedContainerColor = AppTheme.inputBg(isDark),
        unfocusedContainerColor = AppTheme.inputBg(isDark),
        focusedBorderColor = AppTheme.GoldPrimary,
        unfocusedBorderColor = AppTheme.cardBorder(isDark)
    )

    KaseboAlertDialog(
        onDismissRequest = onDismiss, containerColor = AppTheme.card(isDark), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge),
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("🛒 سلة المبيعات", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null, tint = AppTheme.subText(isDark)) }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                if (cartItems.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) { Text("السلة فارغة حالياً", color = AppTheme.subText(isDark), fontSize = 13.sp) }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(cartItems) { _, item ->
                            Surface(color = AppTheme.inputBg(isDark), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.product.name, color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("${item.product.sellingPrice.toDzd()} × ${item.quantity.formatClean()} ${item.product.unitType}", color = AppTheme.subText(isDark), fontSize = 11.sp)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(item.getTotalPrice().toDzd(), color = AppTheme.GoldPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Box(
                                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)).background(AppTheme.ColorDanger.copy(alpha = 0.12f)).clickable {
                                                inventoryManager.removeFromCart(item.product.id)
                                                cartItems = inventoryManager.getShoppingCart().toList()
                                                onDataChanged()
                                            },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Delete, null, tint = AppTheme.ColorDanger, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = AppTheme.inputBg(isDark))
                OutlinedTextField(value = customerPhoneInput, onValueChange = { customerPhoneInput = it }, label = { Text("اسم / رقم هاتف الزبون", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = fieldColors)

                Card(colors = CardDefaults.cardColors(containerColor = AppTheme.inputBg(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("الإجمالي المطلوب:", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppTheme.text(isDark))
                            Text(total.toDzd(), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = AppTheme.GoldPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (cartItems.isEmpty()) return@Button
                        inventoryManager.checkoutCartAsync(
                            onSuccess = { invoice -> onCheckout(invoice); onDataChanged() },
                            onFailure = { message -> Toast.makeText(context, message, Toast.LENGTH_LONG).show() }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.GoldPrimary),
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("إصدار الفاتورة وتفريغ السلة", color = AppTheme.GoldPrimaryText, fontWeight = FontWeight.Bold) }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (cartItems.isEmpty()) return@OutlinedButton
                            inventoryManager.checkoutCartAsync(
                                onSuccess = { invoice ->
                                    shareInvoiceToWhatsApp(context, invoice, customerPhoneInput)
                                    onCheckout(invoice)
                                    onDataChanged()
                                },
                                onFailure = { message -> Toast.makeText(context, message, Toast.LENGTH_LONG).show() }
                            )
                        },
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                        border = BorderStroke(1.dp, AppTheme.ColorSuccess),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) { Text("💬 واتساب", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppTheme.ColorSuccess) }

                    OutlinedButton(
                        onClick = {
                            if (cartItems.isEmpty()) return@OutlinedButton
                            PdfInvoiceGenerator.generateAndSavePdf(context, cartItems, total, 0.0, customerPhoneInput)
                        },
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                        border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) { Text("📄 حفظ PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)) }
                }
            }
        },
        dismissButton = null
    )
}

@Composable
fun AddToCartDialog(
    product: Product,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onAddToCart: (qty: Double) -> Unit
) {
    var qtyStr by remember { mutableStateOf("1") }

    KaseboAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.card(isDark),
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge),
        title = {
            Text("إضافة للسلة: ${product.name}", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("المتوفر: ${product.stockQuantity.formatClean()} ${product.unitType}", color = AppTheme.subText(isDark), fontSize = 12.sp)

                OutlinedTextField(
                    value = qtyStr,
                    onValueChange = { qtyStr = it },
                    label = { Text("الكمية المطلوبة") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AppTheme.text(isDark),
                        unfocusedTextColor = AppTheme.text(isDark),
                        focusedContainerColor = AppTheme.inputBg(isDark),
                        unfocusedContainerColor = AppTheme.inputBg(isDark),
                        focusedBorderColor = AppTheme.GoldPrimary,
                        unfocusedBorderColor = AppTheme.cardBorder(isDark)
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyStr.replace(",", ".").toDoubleOrNull() ?: 1.0
                    if (qty > 0) onAddToCart(qty)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AppTheme.GoldPrimary)
            ) {
                Text("إضافة للسلة", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = AppTheme.subText(isDark))
            }
        }
    )
}
