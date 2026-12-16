package com.example.bookstoremanager

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

// ==========================================
// 🧩 مكونات التصميم المشتركة
// ==========================================
@Composable
fun PrimaryAppButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    containerColor: Color = AppTheme.GoldPrimary,
    contentColor: Color = AppTheme.GoldPrimaryText,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(AppTheme.ButtonHeight),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor),
        shape = RoundedCornerShape(AppTheme.RadiusSmall),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text = text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SecondaryAppButton(
    text: String,
    modifier: Modifier = Modifier,
    isDark: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    contentColor: Color = AppTheme.text(isDark),
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(AppTheme.ButtonHeight),
        colors = ButtonDefaults.buttonColors(containerColor = AppTheme.inputBg(isDark), contentColor = contentColor),
        shape = RoundedCornerShape(AppTheme.RadiusMedium)
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(AppTheme.IconSmall))
                Spacer(Modifier.width(6.dp))
            }
            Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ملاحظة تنظيف: PremiumTextField أُزيلت من هنا — نسخة مكررة بالاسم نفسه لدالة في
// حزمة ui (PremiumComponents.kt). المستدعي الوحيد لها هنا كان InventoryDialogs.kt،
// وهو يستورد حزمة ui بالكامل (import com.example.bookstoremanager.ui.*) أصلاً،
// فبعد حذف هذه النسخة يُحل الاستدعاء تلقائياً لنسخة ui (وهي فعلياً أكثر اتساقاً
// مع نظام التصميم: ترتفع بقيمة AppTheme.FieldHeight الموحّدة).

@Composable
fun FilterChipItem(text: String, isSelected: Boolean, isDark: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (isSelected) AppTheme.GoldPrimary else AppTheme.inputBg(isDark),
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = text,
            color = if (isSelected) AppTheme.GoldPrimaryText else AppTheme.subText(isDark),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}


// ==========================================
// 🎨 Kasebo UI System — dialogs, headers, sections
// ==========================================
@Composable
fun KaseboAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable (() -> Unit))? = null,
    icon: (@Composable (() -> Unit))? = null,
    title: (@Composable (() -> Unit))? = null,
    text: (@Composable (() -> Unit))? = null,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    iconContentColor: Color = AppTheme.PremiumGold,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    tonalElevation: androidx.compose.ui.unit.Dp = 6.dp,
    properties: androidx.compose.ui.window.DialogProperties = androidx.compose.ui.window.DialogProperties()
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = properties
    )
}

@Composable
fun KaseboPageHeader(
    title: String,
    subtitle: String? = null,
    isDark: Boolean,
    onBack: (() -> Unit)? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = AppTheme.ItemGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppTheme.ContentGap)
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "عودة", tint = AppTheme.text(isDark)) }
        }
        if (icon != null) {
            Surface(color = AppTheme.PremiumGold.copy(alpha = .12f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall), modifier = Modifier.size(AppTheme.IconBoxMedium)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = AppTheme.PremiumGold, modifier = Modifier.size(AppTheme.IconLarge)) }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = AppTheme.text(isDark))
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppTheme.subText(isDark))
        }
    }
}

@Composable
fun KaseboSectionCard(
    title: String,
    isDark: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    accent: Color = AppTheme.PremiumGold,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
        border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(AppTheme.CardPadding), verticalArrangement = Arrangement.spacedBy(AppTheme.SectionGap)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppTheme.ContentGap)) {
                if (icon != null) {
                    Surface(color = accent.copy(alpha = .12f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall), modifier = Modifier.size(AppTheme.IconBoxSmall)) {
                        Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = accent, modifier = Modifier.size(AppTheme.IconSmall)) }
                    }
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = AppTheme.text(isDark))
            }
            HorizontalDivider(color = AppTheme.cardBorder(isDark).copy(alpha = .8f))
            content()
        }
    }
}

@Composable
fun KaseboListCard(
    title: String,
    subtitle: String? = null,
    isDark: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    accent: Color = AppTheme.PremiumGold,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
        border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)),
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(AppTheme.ListCardPadding), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Surface(color = accent.copy(alpha = .12f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall), modifier = Modifier.size(AppTheme.IconBoxMedium)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = accent, modifier = Modifier.size(21.dp)) }
                }
                Spacer(Modifier.width(AppTheme.SectionGap))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppTheme.subText(isDark))
            }
            trailing?.invoke()
        }
    }
}

// ==========================================
// 🚀 الدوال المساعدة (Helper Functions)
// ==========================================

data class ScannedProductInfo(val name: String, val imageUrl: String)

// 🔍 محرك البحث المزدوج عن الباركود
suspend fun fetchProductInfoByBarcode(barcode: String): ScannedProductInfo? {
    val cleanBarcode = barcode.trim()
    if (cleanBarcode.isBlank()) return null

    return withContext(Dispatchers.IO) {
        try {
            // 1️⃣ البحث أولاً في كتالوج كاسبو السحابي الموحد (Kasebo Global Community Catalog)
            val firebaseResult = suspendCancellableCoroutine<ScannedProductInfo?> { continuation ->
                FirebaseDatabase.getInstance().getReference("Kasebo_Global_Catalog")
                .child(cleanBarcode).get().addOnSuccessListener { snapshot ->
                    if (snapshot.exists()) {
                        val name = snapshot.child("name").value?.toString() ?: ""
                        val imageUrl = snapshot.child("imageUrl").value?.toString() ?: ""
                        if (name.isNotBlank()) {
                            continuation.resume(ScannedProductInfo(name, imageUrl))
                            return@addOnSuccessListener
                        }
                    }
                    continuation.resume(null)
                }.addOnFailureListener { continuation.resume(null) }
            }
            if (firebaseResult != null) return@withContext firebaseResult

            // 2️⃣ البحث في قاعدة البيانات العالمية (Open Food Facts)
            val url = URL("https://world.openfoodfacts.org/api/v0/product/$cleanBarcode.json")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 4000; conn.readTimeout = 4000
            conn.setRequestProperty("User-Agent", "KaseboStore - Android")

            if (conn.responseCode == 200) {
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)
                if (json.optInt("status", 0) == 1) {
                    val productObj = json.optJSONObject("product")
                    if (productObj != null) {
                        val prodName = productObj.optString("product_name_ar")
                        .ifBlank { productObj.optString("product_name_fr") }
                        .ifBlank { productObj.optString("product_name", "") }
                        val prodImg = productObj.optString("image_url").ifBlank { productObj.optString("image_front_url", "") }
                        return@withContext ScannedProductInfo(prodName, prodImg)
                    }
                }
            }
            null
        } catch (e: Exception) { null }
    }
}

// 🖼️ تحويل الصور للنصوص (للحفظ السحابي)
fun uriToBase64(context: Context, uri: Uri): String {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri)
        val bytes = inputStream?.readBytes()
        inputStream?.close()
        if (bytes != null) android.util.Base64.encodeToString(bytes, android.util.Base64.DEFAULT) else ""
    } catch (e: Exception) { "" }
}


// ============================================================
// KASEBO UNIFIED UI/UX PRIMITIVES — 1.8.12
// Use these primitives for every new/edit/delete window and menu.
// They intentionally rely on MaterialTheme so dark/light mode stays consistent.
// ============================================================

@Composable
fun KaseboSectionHeader(
    title: String,
    subtitle: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    isDark: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall),
                color = MaterialTheme.colorScheme.primaryContainer
            ) { Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp)) } }
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = AppTheme.text(isDark))
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppTheme.subText(isDark))
        }
    }
}

@Composable
fun KaseboCard(
    modifier: Modifier = Modifier,
    isDark: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, AppTheme.cardBorder(isDark))
    ) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
fun KaseboSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = if (value.isNotBlank()) ({
            IconButton(onClick = { onValueChange("") }) { Icon(Icons.Default.Clear, "مسح") }
        }) else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedTextColor = AppTheme.text(isDark),
            unfocusedTextColor = AppTheme.text(isDark)
        )
    )
}

@Composable
fun KaseboMenuSurface(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) { Column(content = content) }
}

@Composable
fun KaseboMenuItem(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = Color.Transparent,
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(AppTheme.SectionGap))
            }
            Text(text, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        }
    }
}
