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
fun AdvancedStoreSettingsScreen(isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)

    var allowNegativeInventory by remember { mutableStateOf(prefs.getBoolean("allow_negative_inventory", false)) }
    var expiryDays by remember { mutableStateOf(prefs.getInt("expiry_alert_days", 0).toString()) }
    var selectedTemplate by remember { mutableStateOf(prefs.getString("invoice_template", "classic") ?: "classic") }

    val bluePrimary = AppTheme.PremiumGold
    val grayBg = if (isDark) AppTheme.DarkSurface else AppTheme.NeutralContainerLight

    Column(
        modifier = Modifier
        .fillMaxSize()
        .background(AppTheme.bg(isDark))
        .padding(16.dp)
        .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // 1️⃣ قسم المخزون السالب
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
            Text("السماح بالبيع بمخزون سالب", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
            Text("يسمح أو يمنع البيع عند عدم كفاية المخزون.", fontSize = 12.sp, color = AppTheme.subText(isDark))

            Spacer(modifier = Modifier.height(16.dp))

            // أزرار OUI / NON
            Row(modifier = Modifier.fillMaxWidth().height(50.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.weight(1f).fillMaxHeight().clickable { allowNegativeInventory = false },
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall),
                    color = if (!allowNegativeInventory) grayBg else Color.Transparent,
                    border = BorderStroke(1.dp, if (!allowNegativeInventory) Color.Transparent else AppTheme.cardBorder(isDark))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("NON", fontWeight = FontWeight.Bold, color = if (!allowNegativeInventory) AppTheme.text(isDark) else AppTheme.subText(isDark))
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f).fillMaxHeight().clickable { allowNegativeInventory = true },
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall),
                    color = if (allowNegativeInventory) bluePrimary else Color.Transparent,
                    border = BorderStroke(1.dp, if (allowNegativeInventory) Color.Transparent else AppTheme.cardBorder(isDark))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("OUI", fontWeight = FontWeight.Bold, color = if (allowNegativeInventory) Color.White else AppTheme.subText(isDark))
                    }
                }
            }
        }

        // 2️⃣ حقل إدخال أيام الصلاحية
        OutlinedTextField(
            value = expiryDays,
            onValueChange = { expiryDays = it },
            label = { Text("تنبيه أيام الصلاحية", fontSize = 12.sp) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = bluePrimary,
                unfocusedBorderColor = AppTheme.cardBorder(isDark),
                focusedTextColor = AppTheme.text(isDark),
                unfocusedTextColor = AppTheme.text(isDark)
            )
        )

        // 3️⃣ قسم نماذج الفاتورة
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
            Text("نموذج الفاتورة", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
            Spacer(modifier = Modifier.height(16.dp))

            InvoiceTemplateCard(
                title = "عصري", desc = "شريط أزرق ومربعات للزبون والشركة.", isSelected = selectedTemplate == "modern", isDark = isDark,
                onClick = { selectedTemplate = "modern" }, blueColor = bluePrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            InvoiceTemplateCard(
                title = "كلاسيكي", desc = "بسيط بالأبيض والأسود وقريب من الوثائق.", isSelected = selectedTemplate == "classic", isDark = isDark,
                onClick = { selectedTemplate = "classic" }, blueColor = bluePrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            InvoiceTemplateCard(
                title = "مختصر", desc = "أكثر كثافة للفواتير ذات العديد من الأسطر.", isSelected = selectedTemplate == "compact", isDark = isDark,
                onClick = { selectedTemplate = "compact" }, blueColor = bluePrimary
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // 4️⃣ أزرار الحفظ والرجوع
        Row(modifier = Modifier.fillMaxWidth().height(55.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = grayBg),
                shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                modifier = Modifier.weight(1f).fillMaxHeight()
            ) {
                Text("رجوع", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Button(
                onClick = {
                    val parsedExpiryDays = expiryDays.trim().toIntOrNull()
                    if (parsedExpiryDays == null || parsedExpiryDays < 0 || parsedExpiryDays > 3650) {
                        Toast.makeText(context, "أدخل عدد أيام صحيحاً بين 0 و3650", Toast.LENGTH_LONG).show()
                    } else {
                        prefs.edit()
                            .putBoolean("allow_negative_inventory", allowNegativeInventory)
                            .putInt("expiry_alert_days", parsedExpiryDays)
                            .putString("invoice_template", selectedTemplate)
                            .apply()

                        Toast.makeText(context, "تم حفظ الإعدادات بنجاح! 💾", Toast.LENGTH_SHORT).show()
                        onBack()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = bluePrimary),
                shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                modifier = Modifier.weight(1f).fillMaxHeight()
            ) {
                Text("حفظ 💾", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun InvoiceTemplateCard(title: String, desc: String, isSelected: Boolean, isDark: Boolean, onClick: () -> Unit, blueColor: Color) {
    val bgColor = if (isSelected) Color.Transparent else (if (isDark) AppTheme.DarkSurface else AppTheme.NeutralContainerLight)
    val borderColor = if (isSelected) blueColor else Color.Transparent
    val titleColor = if (isSelected) blueColor else AppTheme.text(isDark)

    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
        color = bgColor,
        border = BorderStroke(1.5.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.End) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = titleColor)
            Spacer(modifier = Modifier.height(4.dp))
            Text(desc, fontSize = 12.sp, color = AppTheme.subText(isDark))
        }
    }
}

@Composable
fun TicketInfoSubScreen(isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)

    var welcomeMsg by remember { mutableStateOf(prefs.getString("ticket_welcome", "مرحباً بكم في متجرنا") ?: "") }
    var footerMsg by remember { mutableStateOf(prefs.getString("ticket_footer", "شكراً لزيارتكم") ?: "") }
    var socialLinks by remember { mutableStateOf(prefs.getString("ticket_social", "") ?: "") }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppTheme.text(isDark)) }
            Text("معلومات التذكرة 🎫", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(value = welcomeMsg, onValueChange = { welcomeMsg = it }, label = { Text("رسالة الترحيب") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                OutlinedTextField(value = footerMsg, onValueChange = { footerMsg = it }, label = { Text("تذييل التذكرة") }, modifier = Modifier.fillMaxWidth().height(100.dp), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                OutlinedTextField(value = socialLinks, onValueChange = { socialLinks = it }, label = { Text("شبكات التواصل الاجتماعي") }, modifier = Modifier.fillMaxWidth().height(100.dp), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrimaryAppButton(text = "حفظ 💾", modifier = Modifier.weight(1f), containerColor = AppTheme.PremiumGold, contentColor = Color.White) {
                        prefs.edit().putString("ticket_welcome", welcomeMsg).putString("ticket_footer", footerMsg).putString("ticket_social", socialLinks).apply()
                        Toast.makeText(context, "تم الحفظ", Toast.LENGTH_SHORT).show(); onBack()
                    }
                    SecondaryAppButton(text = "رجوع", isDark = isDark, modifier = Modifier.weight(1f)) { onBack() }
                }
            }
        }
    }
}

@Composable
fun OtherSettingsSubScreen(
    isDark: Boolean,
    inventoryManager: InventoryManager,
    onThemeChange: (Boolean) -> Unit,
    onDataChanged: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)

    var showResetTransactionsDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppTheme.text(isDark)) }
            Text("إعدادات أخرى 🎛️", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // المظهر العام
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column { Text("المظهر العام", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)); Text("تغيير ألوان التطبيق", fontSize = 11.sp, color = AppTheme.subText(isDark)) }
                    SecondaryAppButton(text = if (isDark) "نهاري ☀️" else "ليلي 🌙", isDark = isDark) { onThemeChange(!isDark) }
                }

                HorizontalDivider(color = AppTheme.inputBg(isDark), modifier = Modifier.padding(vertical = 8.dp))

                // إدارة البيانات والتصفير
                Text("إدارة البيانات ⚠️", fontWeight = FontWeight.Bold, color = AppTheme.ColorDanger)
                Button(
                    onClick = { showResetTransactionsDialog = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorDanger),
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("حذف بيانات المبيعات والفواتير نهائياً", color = Color.White, fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = AppTheme.inputBg(isDark), modifier = Modifier.padding(vertical = 8.dp))

                // 🚀 زر تسجيل الخروج
                Text("الحساب 👤", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                Button(
                    onClick = { showLogoutDialog = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.dp, AppTheme.ColorDanger),
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)
                ) {
                    Icon(Icons.Default.ExitToApp, contentDescription = null, tint = AppTheme.ColorDanger)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تسجيل الخروج من الحساب", color = AppTheme.ColorDanger, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // 🔴 نافذة تأكيد تصفير البيانات
    if (showResetTransactionsDialog) {
        KaseboAlertDialog(
            onDismissRequest = { showResetTransactionsDialog = false },
            containerColor = AppTheme.card(isDark),
            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
            title = { Text("تأكيد التصفير ⚠️", fontWeight = FontWeight.Bold, color = AppTheme.ColorDanger) },
            text = { Text("سيتم حذف جميع المبيعات والمصروفات وأرشيف الفواتير نهائياً من الجهاز والخادم. لن يتم حذف المنتجات أو العملاء. يجب توفر الإنترنت لإتمام الحذف بشكل نهائي.", color = AppTheme.text(isDark), fontSize = 14.sp, lineHeight = 22.sp) },
                        confirmButton = {
                Button(
                    onClick = {
                        showResetTransactionsDialog = false

                        inventoryManager.resetDailyDataAsync(
                            onSuccess = {
                                prefs.edit().remove("transactions_data").apply()
                                showResetTransactionsDialog = false
                                onDataChanged()
                                Toast.makeText(context, "تم حذف المبيعات والفواتير والمصروفات نهائياً.", Toast.LENGTH_LONG).show()
                            },
                            onFailure = { error ->
                                Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorDanger)
                ) { Text("نعم، حذف نهائياً", color = Color.White, fontWeight = FontWeight.Bold) }
            },

            dismissButton = { TextButton(onClick = { showResetTransactionsDialog = false }) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
        )
    }

    // 🔴 نافذة تأكيد تسجيل الخروج (بالتحديث النهائي والجذري)
    if (showLogoutDialog) {
        KaseboAlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = AppTheme.card(isDark),
            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
            title = { Text("تسجيل الخروج 🚪", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)) },
            text = { Text("هل أنت متأكد أنك تريد تسجيل الخروج والعودة لشاشة الدخول؟", color = AppTheme.subText(isDark), fontSize = 14.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false

                        // إيقاف مزامنة المتجر ومسح ذاكرة الجلسة قبل تسجيل الخروج.
                        inventoryManager.clearSession()
                        AuthManager(context).logout()
                        Toast.makeText(context, "تم تسجيل الخروج بنجاح! 🔒", Toast.LENGTH_SHORT).show()

                        // 2. الانتقال إلى الشاشة الرئيسية بمسار نظيف تماماً ومسح كل الواجهات السابقة
                        val intent = android.content.Intent(context, MainActivity::class.java).apply {
                            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        context.startActivity(intent)

                        // 3. إغلاق الـ Activity الحالية لضمان عدم بقاء أي Compose State
                        (context as? android.app.Activity)?.finish()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorDanger)
                ) { Text("نعم، خروج", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showLogoutDialog = false }) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
        )
    }
}

// ==========================================
// 4️⃣ شاشة النسخ الاحتياطي
// ==========================================
