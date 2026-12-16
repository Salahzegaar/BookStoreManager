@file:Suppress("DEPRECATION")
package com.example.bookstoremanager.ui

import com.example.bookstoremanager.AppTheme

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

import com.example.bookstoremanager.*
import com.example.bookstoremanager.data.AuthManager
import com.example.bookstoremanager.data.*

@Composable
fun SettingsScreen(
    inventoryManager: InventoryManager,
    isDark: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onDataChanged: () -> Unit,
    onBack: () -> Unit
) {
    var activePage by remember { mutableStateOf("menu") }

    BackHandler(enabled = activePage != "menu") { activePage = "menu" }

    when (activePage) {
        "menu" -> SettingsMainMenu(isDark, onBack = onBack, onNavigate = { activePage = it })
        "tax" -> TaxSettingsSubScreen(isDark, onBack = { activePage = "menu" })
        "company" -> CompanyInfoSubScreen(isDark, onBack = { activePage = "menu" })
        "ticket" -> TicketInfoSubScreen(isDark, onBack = { activePage = "menu" })
        "units" -> ListManagerSubScreen("الوحدات ⚖️", "تسيير وحدات المنتجات", "عند التعديل يتم تحديث حقل الوحدة في المنتجات.", "اسم الوحدة", "store_units", "قطعة,كيلو,رطل,لتر,صندوق", isDark, onBack = { activePage = "menu" })
        "categories" -> ListManagerSubScreen("الفئات 🏷️", "تسيير فئات المنتجات", "عند التعديل يتم تحديث فئة المنتجات.", "اسم الفئة", "store_categories", "عام", isDark, onBack = { activePage = "menu" })
        "passwords" -> PasswordsSubScreen(isDark, onBack = { activePage = "menu" })
        "users" -> UsersSubScreen(isDark, onBack = { activePage = "menu" })
        "pin" -> PinSettingsScreen(isDark, onBack = { activePage = "menu" })
        "audit" -> AuditSubScreen(isDark, onBack = { activePage = "menu" })
        "other" -> OtherSettingsSubScreen(
            isDark = isDark,
            inventoryManager = inventoryManager,
            onThemeChange = onThemeChange,
            onDataChanged = onDataChanged,
            onBack = { activePage = "menu" }
        )
        "backup" -> BackupSubScreen(inventoryManager, isDark, onDataChanged, onBack = { activePage = "menu" })
        // 🚀 إضافة توجيه التصفح لشاشة الإعدادات المتقدمة الجديدة
        "advanced_store" -> AdvancedStoreSettingsScreen(isDark = isDark, onBack = { activePage = "menu" })
    }
}

@Composable
fun getSettingsFieldColors(isDark: Boolean) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AppTheme.text(isDark), unfocusedTextColor = AppTheme.text(isDark),
    focusedContainerColor = AppTheme.inputBg(isDark), unfocusedContainerColor = AppTheme.inputBg(isDark),
    focusedBorderColor = AppTheme.GoldPrimary, unfocusedBorderColor = AppTheme.cardBorder(isDark),
    focusedLabelColor = AppTheme.GoldPrimary, unfocusedLabelColor = AppTheme.subText(isDark)
)

// ==========================================
// 1️⃣ القائمة الرئيسية (Main Menu)
// ==========================================
@Composable
fun SettingsMainMenu(isDark: Boolean, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        KaseboPageHeader(
            title = "الإعدادات",
            subtitle = "إدارة بيانات المتجر والمظهر والأمان والنسخ الاحتياطي",
            isDark = isDark,
            onBack = onBack,
            icon = Icons.Default.Settings
        )
        Spacer(Modifier.height(4.dp))
        SettingsMenuItem("الجباية والضرائب", "النظام الجبائي وTVA ومعايير التقارير", Icons.Default.AccountBalance, AppTheme.ColorDanger, isDark) { onNavigate("tax") }
        SettingsMenuItem("معلومات الشركة", "بيانات المؤسسة والسجل التجاري", Icons.Default.Business, AppTheme.AccentSky, isDark) { onNavigate("company") }
        SettingsMenuItem("معلومات التذكرة", "رسالة الترحيب والتذييل وطباعة الإيصال", Icons.Default.Receipt, AppTheme.PremiumGold, isDark) { onNavigate("ticket") }
        SettingsMenuItem("الوحدات", "إدارة وحدات القياس المستخدمة في المنتجات", Icons.Default.Scale, AppTheme.ColorDanger, isDark) { onNavigate("units") }
        SettingsMenuItem("الفئات", "تنظيم وتصنيف المنتجات", Icons.Default.Label, AppTheme.PremiumGold, isDark) { onNavigate("categories") }
        SettingsMenuItem("كلمات المرور", "تغيير كلمات مرور المستخدمين", Icons.Default.VpnKey, AppTheme.PremiumGold, isDark) { onNavigate("passwords") }
        SettingsMenuItem("المستخدمون", "المستخدمون والأدوار والصلاحيات", Icons.Default.GroupAdd, AppTheme.ColorDanger, isDark) { onNavigate("users") }
        SettingsMenuItem("قفل التطبيق (PIN)", "رمز سري لفتح التطبيق وقفل تلقائي", Icons.Default.Lock, AppTheme.ColorDanger, isDark) { onNavigate("pin") }
        SettingsMenuItem("تدقيق الجرد", "سجل تصحيحات المخزون المؤكدة", Icons.Default.FactCheck, AppTheme.AccentSky, isDark) { onNavigate("audit") }
        SettingsMenuItem("النسخ الاحتياطي", "نسخ يدوي وسجل ونسخ تلقائي", Icons.Default.Storage, AppTheme.PremiumGold, isDark) { onNavigate("backup") }
        SettingsMenuItem("إعدادات المتجر المتقدمة", "المخزون السالب والتنبيهات ونماذج الفواتير", Icons.Default.SettingsApplications, AppTheme.PremiumGold, isDark) { onNavigate("advanced_store") }
        SettingsMenuItem("إعدادات أخرى", "المظهر والتصفير وخيارات التطبيق الإضافية", Icons.Default.Tune, AppTheme.ColorDanger, isDark) { onNavigate("other") }
        Spacer(Modifier.height(60.dp))
    }
}

@Composable
fun SettingsMenuItem(title: String, subtitle: String, icon: ImageVector, iconTint: Color, isDark: Boolean, onClick: () -> Unit) {
    KaseboListCard(
        title = title,
        subtitle = subtitle,
        isDark = isDark,
        icon = icon,
        accent = iconTint,
        onClick = onClick,
        trailing = {
            Icon(Icons.Filled.ChevronLeft, contentDescription = null, tint = AppTheme.subText(isDark), modifier = Modifier.size(20.dp))
        }
    )
}
