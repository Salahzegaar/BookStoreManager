@file:Suppress("DEPRECATION")
package com.example.bookstoremanager.ui

import com.example.bookstoremanager.AppTheme

import com.example.bookstoremanager.*
import com.example.bookstoremanager.data.*
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.coroutines.resume
import androidx.activity.compose.BackHandler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// مساعد فحص دور المستخدم الحالي

fun isCurrentUserAdmin(context: Context): Boolean {
    val prefs = SessionStore.currentStorePrefs(context)
    return SessionStore.role(context) == "Admin" &&
        SessionStore.uid(context).orEmpty().isNotBlank() &&
        FirebaseAuth.getInstance().currentUser != null
}

@Composable
fun StoreManagerApp(inventoryManager: InventoryManager, isDarkMode: Boolean, onThemeChange: (Boolean) -> Unit, onDataChanged: () -> Unit) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)
    LaunchedEffect(Unit) { LocalCredentialStore.migrateLegacyPlaintext(context) }

    val suppliersManager = remember { SuppliersManager(context) }
    val employeesManager = remember { EmployeesManager(context) }

    var isLocked by remember { mutableStateOf(PinStore.isEnabled(context)) }

    // Re-lock automatically after the app has been in the background for a while.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var backgroundedAt = 0L
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> backgroundedAt = System.currentTimeMillis()
                Lifecycle.Event.ON_START -> {
                    if (backgroundedAt > 0L &&
                        System.currentTimeMillis() - backgroundedAt >= PinStore.AUTO_LOCK_MS &&
                        PinStore.isEnabled(context)
                    ) isLocked = true
                    backgroundedAt = 0L
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (isLocked) {
        PinLockScreen(isDark = isDarkMode) { isLocked = false }
        return
    }

    var refreshTrigger by remember { mutableStateOf(0) }
    LaunchedEffect(inventoryManager) {
        inventoryManager.setDataChangedListener { refreshTrigger++ }
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    // Cashiers land directly on the sale screen; everyone else on the tabs.
    var currentSubScreen by remember { mutableStateOf(if (SessionStore.isCashier(context)) "pos" else "none") }
    val lowStockCount = remember(refreshTrigger) { inventoryManager.getLowStockCount() }
    val pendingSyncCount = remember(refreshTrigger) { inventoryManager.getPendingOfflineSaleCount() }
    var showQuickSettingsPassword by remember { mutableStateOf(false) }
    val currentBgColor = AppTheme.bg(isDarkMode)

    // =========================================================
    // 🌟 التحكم في زر الرجوع (Back Button) لمنع الخروج المفاجئ
    // =========================================================
    BackHandler(enabled = currentSubScreen != "none") {
        currentSubScreen = "none"
    }

    BackHandler(enabled = currentSubScreen == "none" && selectedTab != 0) {
        selectedTab = 0
    }
    // =========================================================

    Surface(modifier = Modifier.fillMaxSize(), color = currentBgColor) {
        Scaffold(
            containerColor = Color.Transparent,
            floatingActionButton = {
                // One floating button per screen: the Inventory tab already has its own ("+" add product, cart),
                // and "More" has none, so the sale button shows on Home and Customers only, always in the same place.
                if (currentSubScreen == "none" && (selectedTab == 0 || selectedTab == 2)) {
                    ExtendedFloatingActionButton(
                        onClick = { currentSubScreen = "pos" },
                        icon = { Icon(Icons.Default.ShoppingCart, contentDescription = null) },
                        text = { Text("بيع جديد", fontWeight = FontWeight.Bold) },
                        containerColor = AppTheme.GoldPrimary,
                        contentColor = AppTheme.GoldPrimaryText
                    )
                }
            },
            bottomBar = {
                if (currentSubScreen == "none") {
                    MerchantSpotlightNavBar(
                        selectedTab = selectedTab,
                        isDark = isDarkMode,
                        // Badges: low-stock count on "Inventory", a dot on "More" when sales still wait to sync.
                        badges = listOf(0, lowStockCount, 0, if (pendingSyncCount > 0) 1 else 0)
                    ) { newIndex ->
                        selectedTab = newIndex
                        currentSubScreen = "none"
                    }
                }
            }
        ) { paddingValues ->
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues).padding(16.dp)) {
                when (currentSubScreen) {
                    "pos" -> POSScreen(isDark = isDarkMode, inventoryManager = inventoryManager) { currentSubScreen = "none" }
                    "analytics" -> AnalyticsScreen(isDark = isDarkMode, inventoryManager = inventoryManager) { currentSubScreen = "none" }
                    "stock_alerts" -> StockAlertsScreen(isDark = isDarkMode, inventoryManager = inventoryManager) { currentSubScreen = "none" }

                    // 🚀 السطر الذي تم إصلاحه بدقة:
                    "inventory_audit" -> InventoryAuditScreen(isDark = isDarkMode, inventoryManager = inventoryManager) { currentSubScreen = "none" }

                    "settings" -> SettingsScreen(
                        inventoryManager = inventoryManager,
                        isDark = isDarkMode,
                        onThemeChange = onThemeChange,
                        onDataChanged = onDataChanged,
                        onBack = { currentSubScreen = "none" }
                    )

                    "invoices" -> InvoicesTab(inventoryManager, refreshTrigger, isDarkMode, onBack = { currentSubScreen = "none" }, onOpenArchive = { currentSubScreen = "invoice_archive" }, onOpenPending = { currentSubScreen = "pending_offline_sales" })
                    "invoice_archive" -> InvoiceArchiveScreen(isDark = isDarkMode, onBack = { currentSubScreen = "invoices" })
                    "pending_offline_sales" -> PendingOfflineSalesScreen(inventoryManager, isDarkMode) { currentSubScreen = "invoices" }
                    "suppliers" -> SuppliersTab(suppliersManager, isDarkMode) { currentSubScreen = "none" }
                    "employees" -> if (isCurrentUserAdmin(context)) EmployeesTab(employeesManager, isDarkMode) { currentSubScreen = "none" } else { currentSubScreen = "none" }
                    "reports" -> ReportsTab(inventoryManager, suppliersManager, employeesManager, isDarkMode) { currentSubScreen = "none" }

                    "none" -> {
                        when (selectedTab) {
                            0 -> ERPDashboardTab(isDark = isDarkMode, inventoryManager = inventoryManager, suppliersManager = suppliersManager, refreshTrigger = refreshTrigger, onNavigateToSubScreen = { screenKey -> if (screenKey == "settings") showQuickSettingsPassword = true else currentSubScreen = screenKey }, onNavigateToTab = { tabIndex -> selectedTab = tabIndex }, onDataChanged = onDataChanged)
                            1 -> InventoryTab(inventoryManager, refreshTrigger, isDarkMode) { refreshTrigger++; onDataChanged() }
                            2 -> CustomersTab(inventoryManager, refreshTrigger, isDarkMode) { refreshTrigger++; onDataChanged() }
                            3 -> MoreTab(
                                isDark = isDarkMode,
                                onNavigateToSettings = { currentSubScreen = "settings" },
                                onNavigateToInvoices = { currentSubScreen = "invoices" },
                                onNavigateToSuppliers = { currentSubScreen = "suppliers" },
                                onNavigateToEmployees = { currentSubScreen = "employees" },
                                onNavigateToReports = { currentSubScreen = "reports" }
                            )
                        }
                    }
                }
            }
        }
        if (showQuickSettingsPassword) {
            AdminPasswordDialog(
                isDark = isDarkMode,
                onDismiss = { showQuickSettingsPassword = false },
                onVerified = { showQuickSettingsPassword = false; currentSubScreen = "settings" }
            )
        }
    }
}

@Composable
private fun AdminPasswordDialog(isDark: Boolean, onDismiss: () -> Unit, onVerified: () -> Unit) {
    val context = LocalContext.current
    var password by remember { mutableStateOf("") }
    var isChecking by remember { mutableStateOf(false) }

    KaseboAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.card(isDark),
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusXL),
        title = { Text("حماية إعدادات المدير", color = AppTheme.text(isDark), fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("أدخل كلمة مرور حساب المدير للمتابعة.", color = AppTheme.subText(isDark), fontSize = 13.sp)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("كلمة المرور") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AppTheme.text(isDark), unfocusedTextColor = AppTheme.text(isDark),
                        focusedContainerColor = AppTheme.inputBg(isDark), unfocusedContainerColor = AppTheme.inputBg(isDark),
                        focusedBorderColor = AppTheme.GoldPrimary, unfocusedBorderColor = AppTheme.cardBorder(isDark)
                    )
                )
            }
        },
        confirmButton = {
            Button(
                enabled = password.isNotEmpty() && !isChecking,
                onClick = {
                    isChecking = true
                    val user = FirebaseAuth.getInstance().currentUser
                    val email = user?.email
                    if (user != null && email != null) {
                        user.reauthenticate(EmailAuthProvider.getCredential(email, password))
                            .addOnSuccessListener {
                                isChecking = false
                                password = ""
                                onVerified()
                            }
                            .addOnFailureListener {
                                isChecking = false
                                Toast.makeText(context, "كلمة المرور غير صحيحة", Toast.LENGTH_SHORT).show()
                            }
                    } else {
                        isChecking = false
                        Toast.makeText(context, "انتهت جلسة Firebase، سجّل الدخول مرة أخرى", Toast.LENGTH_LONG).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AppTheme.GoldPrimary)
            ) { Text(if (isChecking) "جارٍ التحقق..." else "دخول", color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
    )
}
