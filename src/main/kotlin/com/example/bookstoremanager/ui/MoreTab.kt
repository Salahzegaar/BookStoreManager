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

@Composable
fun MoreTab(
    isDark: Boolean,
    onNavigateToSettings: () -> Unit,
    onNavigateToInvoices: () -> Unit,
    onNavigateToSuppliers: () -> Unit,
    onNavigateToEmployees: () -> Unit,
    onNavigateToReports: () -> Unit
) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)
    val storeId = SessionStore.storeId(context)
    var showPrinterSettings by remember { mutableStateOf(false) }
    var showAdminPinPrompt by remember { mutableStateOf(false) }
    var enteredPin by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("المزيد من الخيارات", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))

        MoreSectionHeader("العمليات", isDark)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f)) { GridMenuItem("المبيعات والفواتير", Icons.Default.ReceiptLong, AppTheme.ColorSuccess, isDark) { onNavigateToInvoices() } }
            Box(modifier = Modifier.weight(1f)) { GridMenuItem("التقارير", Icons.Default.DateRange, AppTheme.ColorSuccess, isDark) { onNavigateToReports() } }
        }

        MoreSectionHeader("الإدارة", isDark)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f)) { GridMenuItem("الموردون", Icons.Default.LocalShipping, AppTheme.AccentSky, isDark) { onNavigateToSuppliers() } }
            if (isCurrentUserAdmin(context)) {
                Box(modifier = Modifier.weight(1f)) { GridMenuItem("الموظفين", Icons.Default.Person, AppTheme.PremiumGold, isDark) { onNavigateToEmployees() } }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }

        MoreSectionHeader("النظام", isDark)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f)) { GridMenuItem("طابعات (Bluetooth)", Icons.Default.Build, AppTheme.ColorDanger, isDark) { showPrinterSettings = true } }
            Box(modifier = Modifier.weight(1f)) {
                GridMenuItem("الإعدادات", Icons.Default.Settings, Color.Gray, isDark) {
                    enteredPin = ""
                    showAdminPinPrompt = true
                }
            }
        }

        if (isCurrentUserAdmin(context)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f)) {
                    GridMenuItem("سجل الأخطاء", Icons.Default.Info, AppTheme.AccentSky, isDark) {
                        if (!com.example.bookstoremanager.AppLog.shareRecentErrors(context)) {
                            Toast.makeText(context, "لا توجد أخطاء مسجّلة.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(80.dp))
    }

    if (showPrinterSettings) { PrinterSettingsDialog(isDark = isDark) { showPrinterSettings = false } }

    if (showAdminPinPrompt) {
        KaseboAlertDialog(
            onDismissRequest = { showAdminPinPrompt = false },
            containerColor = AppTheme.card(isDark),
            title = { Text("🔒 صلاحيات المدير مطلوبة", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("أدخل كلمة مرور المدير للوصول إلى الإعدادات:", color = AppTheme.subText(isDark), fontSize = 12.sp)
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = { enteredPin = it },
                        label = { Text("كلمة المرور") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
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
                    onClick = {
                        if (!isCurrentUserAdmin(context)) {
                            showAdminPinPrompt = false
                            Toast.makeText(context, "هذه العملية متاحة للمدير فقط.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val currentUser = FirebaseAuth.getInstance().currentUser
                        if (currentUser?.email != null) {
                            val credential = EmailAuthProvider.getCredential(currentUser.email!!, enteredPin)
                            currentUser.reauthenticate(credential)
                                .addOnSuccessListener {
                                    showAdminPinPrompt = false
                                    enteredPin = ""
                                    onNavigateToSettings()
                                }
                                .addOnFailureListener {
                                    Toast.makeText(context, "كلمة المرور غير صحيحة!", Toast.LENGTH_SHORT).show()
                                }
                        } else {
                            Toast.makeText(context, "انتهت الجلسة، سجّل الدخول مرة أخرى.", Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.GoldPrimary)
                ) { Text("دخول", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAdminPinPrompt = false }) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
        )
    }
}

@Composable
fun GridMenuItem(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, isDark: Boolean, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth().height(110.dp).clickable { onClick() }) {
        Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) { Surface(color = color.copy(alpha = 0.15f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), modifier = Modifier.size(48.dp)) { Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(28.dp)) } }; Spacer(Modifier.height(10.dp)); Text(title, color = AppTheme.text(isDark), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun PrinterSettingsDialog(isDark: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val printerManager = remember { BluetoothPrinterManager(context) }
    val prefs = SessionStore.currentStorePrefs(context)
    var pairedDevices by remember { mutableStateOf(emptyList<android.bluetooth.BluetoothDevice>()) }
    var selectedDeviceAddress by remember { mutableStateOf(prefs.getString("saved_printer_mac", "") ?: "") }
    var statusMessage by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { pairedDevices = printerManager.getPairedDevices() }

    KaseboAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.card(isDark),
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge),
        title = { Text("🖨️ إعدادات الطابعات", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(300.dp)) {
                Text("الأجهزة المقترنة:", color = AppTheme.subText(isDark), fontSize = 12.sp)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    itemsIndexed(pairedDevices, key = { index, device -> "${device.address}_$index" }) { _, device ->
                        @android.annotation.SuppressLint("MissingPermission")
                        val name = device.name ?: "طابعة"
                        val isSelected = device.address == selectedDeviceAddress
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) AppTheme.GoldPrimary.copy(alpha = 0.2f) else AppTheme.inputBg(isDark)
                            ),
                            border = BorderStroke(1.dp, if (isSelected) AppTheme.GoldPrimary else AppTheme.cardBorder(isDark)),
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedDeviceAddress = device.address
                                prefs.edit().putString("saved_printer_mac", device.address).apply()
                            }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(name, color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(device.address, color = AppTheme.subText(isDark), fontSize = 11.sp)
                            }
                        }
                    }
                }
                if (statusMessage.isNotBlank()) {
                    Text(statusMessage, color = AppTheme.GoldPrimary, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedDeviceAddress.isNotBlank()) {
                        statusMessage = "جاري الإرسال..."
                        printerManager.printReceipt(selectedDeviceAddress, "تجربة طباعة كاسبو\n") { _, msg -> statusMessage = msg }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("طباعة تجريبية") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق", color = AppTheme.subText(isDark)) } }
    )
}

@Composable
private fun MoreSectionHeader(title: String, isDark: Boolean) {
    Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppTheme.subText(isDark))
}
