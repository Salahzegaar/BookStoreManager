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
fun ProductPremiumCard(product: Product, isDark: Boolean, isAdmin: Boolean, onAddToCart: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val isAvailable = product.stockQuantity > 0

    Card(
        colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
        border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = product.name, color = AppTheme.text(isDark), fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.width(6.dp))
                        Box(modifier = Modifier.size(8.dp).background(if (isAvailable) AppTheme.ColorSuccess else AppTheme.ColorDanger, CircleShape))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "الفئة: ${product.category}  |  الوحدة: ${product.unitType}", color = AppTheme.subText(isDark), fontSize = 11.sp)
                    if(product.barcode.isNotBlank()) { Text(text = "الرمز (Barcode): ${product.barcode}", color = AppTheme.subText(isDark), fontSize = 11.sp) }
                }
                Surface(color = AppTheme.inputBg(isDark), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall), modifier = Modifier.size(42.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Inventory2, contentDescription = null, tint = AppTheme.GoldPrimary, modifier = Modifier.size(24.dp)) }
                }
            }

            HorizontalDivider(color = AppTheme.inputBg(isDark).copy(alpha = 0.5f))

            if (isAdmin) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("الشراء: ${product.purchasePrice.toDzd()}", fontSize = 11.sp, color = AppTheme.subText(isDark))
                    val profit = product.sellingPrice - product.purchasePrice
                    Text("الربح: ${profit.toDzd()}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (profit >= 0) AppTheme.AccentSky else AppTheme.ColorDanger)
                }
                HorizontalDivider(color = AppTheme.inputBg(isDark).copy(alpha = 0.5f))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isAdmin) {
                        ActionIconButton(Icons.Default.Delete, AppTheme.ColorDanger) { onDelete() }
                    }
                    ActionIconButton(Icons.Default.Edit, AppTheme.AccentSky) { onEdit() }
                    ActionIconButton(Icons.Default.ShoppingCart, AppTheme.GoldPrimary) { onAddToCart() }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(text = product.sellingPrice.toDzd(), color = AppTheme.text(isDark), fontSize = 15.sp, fontWeight = FontWeight.Black)
                    Text(text = if(isAvailable) "المخزون ${product.stockQuantity.formatClean()}" else "نفد المخزون", color = if (isAvailable) AppTheme.ColorSuccess else AppTheme.ColorDanger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun StatCard(title: String, value: String, icon: ImageVector, color: Color, isDark: Boolean, modifier: Modifier = Modifier) {
    Surface(color = color.copy(alpha = 0.1f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, color.copy(alpha = 0.3f)), modifier = modifier) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.Black, color = color)
                Text(title, fontSize = 12.sp, color = color, fontWeight = FontWeight.Bold)
            }
            Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
fun ActionIconButton(icon: ImageVector, color: Color, onClick: () -> Unit) {
    Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)).background(color.copy(alpha = 0.12f)).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
    }
}

@Composable
fun CsvColumnSelector(label: String, headers: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, isDark: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    val selectedText = if (selectedIndex in headers.indices) headers[selectedIndex] else "تخطي (لا يوجد)"

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, color = AppTheme.subText(isDark), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
            .fillMaxWidth()
            .background(AppTheme.inputBg(isDark), RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium))
            .border(1.dp, AppTheme.cardBorder(isDark), RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium))
            .clickable { expanded = true }
            .padding(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(selectedText, color = AppTheme.text(isDark), fontSize = 13.sp)
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = AppTheme.subText(isDark))
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(AppTheme.card(isDark), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)).then(Modifier.padding(2.dp))
            ) {
                DropdownMenuItem(
                    text = { Text("تخطي (لا يوجد)", color = AppTheme.text(isDark)) },
                    onClick = { onSelect(-1); expanded = false }
                )
                headers.forEachIndexed { index, header ->
                    val cleanHeader = if (header.isBlank()) "العمود رقم ${index + 1}" else header
                    DropdownMenuItem(
                        text = { Text(cleanHeader, color = AppTheme.text(isDark)) },
                        onClick = { onSelect(index); expanded = false }
                    )
                }
            }
        }
    }
}
