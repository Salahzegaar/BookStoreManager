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
fun PasswordsSubScreen(isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)

    LaunchedEffect(Unit) { LocalCredentialStore.migrateLegacyPlaintext(context) }
    var usersVersion by remember { mutableIntStateOf(0) }
    val usersMap = remember(usersVersion) { LocalCredentialStore.users(context).associateWith { "••••••" } }

    var selectedUser by remember { mutableStateOf(usersMap.keys.firstOrNull() ?: "") }
    var currentPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppTheme.text(isDark)) }
            Text("كلمة المرور 🔑", color = AppTheme.text(isDark), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), border = BorderStroke(1.dp, AppTheme.GoldPrimary.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("معرّف المدير", color = AppTheme.GoldPrimary, fontWeight = FontWeight.Bold)
                Text("admin", color = AppTheme.text(isDark), fontSize = 16.sp, fontWeight = FontWeight.Black)
                val adminEmail = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email.orEmpty()
                if (adminEmail.isNotBlank()) Text("حساب Firebase: $adminEmail", color = AppTheme.subText(isDark), fontSize = 11.sp)
                Text("كلمة المرور لا يمكن عرضها أو استرجاعها. يمكن تغييرها فقط عبر التحقق من كلمة المرور الحالية.", color = AppTheme.subText(isDark), fontSize = 11.sp)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.ColorDanger.copy(alpha = 0.1f)), border = BorderStroke(1.dp, AppTheme.ColorDanger.copy(alpha = 0.3f)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Warning, null, tint = AppTheme.ColorDanger); Spacer(Modifier.width(8.dp)); Text("مهم", color = AppTheme.ColorDanger, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(4.dp))
                Text("إذا كانت كلمة مرور المدير admin، يرجى تغييرها لحماية حسابك.", color = AppTheme.ColorDanger, fontSize = 12.sp)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SafeDropdownSelector("المستخدم", usersMap.keys.toList(), selectedUser, { selectedUser = it }, isDark)
                OutlinedTextField(value = currentPwd, onValueChange = { currentPwd = it }, label = { Text("كلمة المرور الحالية") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                OutlinedTextField(value = newPwd, onValueChange = { newPwd = it }, label = { Text("كلمة المرور الجديدة") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                OutlinedTextField(value = confirmPwd, onValueChange = { confirmPwd = it }, label = { Text("تأكيد كلمة المرور") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))

                Button(
                    onClick = {
                        if(newPwd == confirmPwd && newPwd.length >= 6) {
                            if (LocalCredentialStore.verify(context, selectedUser, currentPwd)) {
                                LocalCredentialStore.setPassword(context, selectedUser, newPwd)
                                usersVersion++
                                currentPwd = ""; newPwd = ""; confirmPwd = ""
                                Toast.makeText(context, "تم التغيير بنجاح", Toast.LENGTH_SHORT).show()
                            } else { Toast.makeText(context, "كلمة المرور الحالية خاطئة", Toast.LENGTH_SHORT).show() }
                        } else { Toast.makeText(context, "يجب أن تتطابق كلمة المرور الجديدة وألا تقل عن 6 أحرف", Toast.LENGTH_SHORT).show() }
                    },
                    modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.PremiumGold)
                ) { Text("حفظ التغييرات 💾") }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("قائمة المستخدمين", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                    Surface(color = AppTheme.AccentSky.copy(alpha = 0.2f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)) { Text("المجموع ${usersMap.size}", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = AppTheme.AccentSky, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
                usersMap.keys.forEach { user ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Person, null, tint = AppTheme.subText(isDark), modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(user, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)) }
                        Button(onClick = { selectedUser = user }, colors = ButtonDefaults.buttonColors(containerColor = AppTheme.AccentSky)) { Text("تغيير السر") }
                    }
                    HorizontalDivider(color = AppTheme.inputBg(isDark))
                }
            }
        }
    }
}

@Composable
fun UsersSubScreen(isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)

    LaunchedEffect(Unit) { LocalCredentialStore.migrateLegacyPlaintext(context) }
    var usersVersion by remember { mutableIntStateOf(0) }
    var rolesStr by remember { mutableStateOf(prefs.getString("app_roles", "{\"admin\":\"مدير\"}") ?: "{\"admin\":\"مدير\"}") }

    val usersMap = remember(usersVersion) { LocalCredentialStore.users(context).associateWith { "••••••" } }
    val rolesMap = remember(rolesStr) { val map = mutableMapOf<String, String>(); try { val json = JSONObject(rolesStr); json.keys().forEach { map[it] = json.getString(it) } } catch (e: Exception) {}; map }

    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var userToDelete by remember { mutableStateOf<String?>(null) }

    var selectedUserForRole by remember { mutableStateOf(usersMap.keys.firstOrNull() ?: "") }
    var selectedRole by remember { mutableStateOf(rolesMap[selectedUserForRole] ?: "كاشير") }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppTheme.text(isDark)) }
            Text("المستخدمون والصلاحيات 👥", color = AppTheme.text(isDark), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("إضافة مستخدم ➕", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold)
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("اسم المستخدم") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("كلمة المرور") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))

                Button(
                    onClick = {
                        val cleanUsername = username.trim()
                        val cleanPassword = password.trim()
                        if(cleanUsername.isBlank() || cleanPassword.length < 6) {
                            Toast.makeText(context, "أدخل اسم المستخدم وكلمة مرور من 6 أحرف على الأقل", Toast.LENGTH_LONG).show()
                        } else if (usersMap.containsKey(cleanUsername)) {
                            Toast.makeText(context, "اسم المستخدم موجود مسبقاً", Toast.LENGTH_SHORT).show()
                        } else {
                            LocalCredentialStore.setPassword(context, cleanUsername, cleanPassword)
                            val rJson = JSONObject(rolesStr); rJson.put(cleanUsername, "كاشير")
                            prefs.edit().putString("app_roles", rJson.toString()).apply()
                            rolesStr = rJson.toString(); usersVersion++
                            username = ""; password = ""
                            Toast.makeText(context, "تمت إضافة المستخدم", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.align(Alignment.End), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.PremiumGold)
                ) { Text("إضافة مستخدم") }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("الحقوق والصلاحيات 🛡️", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                Text("تحديد مستوى الوصول والصلاحية للمستخدمين.", fontSize = 12.sp, color = AppTheme.subText(isDark))

                SafeDropdownSelector("المستخدم المراد تهيئته", usersMap.keys.toList(), selectedUserForRole, { selectedUserForRole = it; selectedRole = rolesMap[it] ?: "كاشير" }, isDark)
                SafeDropdownSelector("الصلاحية والمستوى", listOf("مدير", "كاشير"), selectedRole, { selectedRole = it }, isDark)

                Button(
                    onClick = {
                        val rJson = JSONObject(rolesStr)
                        rJson.put(selectedUserForRole, selectedRole)
                        prefs.edit().putString("app_roles", rJson.toString()).apply()
                        if (selectedUserForRole == "admin" || selectedUserForRole == SessionStore.uid(context)) {
                            prefs.edit().putString("user_role", if (selectedRole == "مدير") "Admin" else "Cashier").apply()
                        }
                        rolesStr = rJson.toString()
                        Toast.makeText(context, "تم تحديث الصلاحيات", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.PremiumGold)
                ) { Text("حفظ الصلاحيات 💾") }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("إدارة المستخدمين", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                Text("يمكن للمدير حذف المستخدم المحلي. لا يمكن حذف حساب المدير الرئيسي من هنا.", fontSize = 12.sp, color = AppTheme.subText(isDark))
                usersMap.keys.forEach { user ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(user, color = AppTheme.text(isDark), fontWeight = FontWeight.SemiBold)
                        if (user != "admin") {
                            OutlinedButton(onClick = { userToDelete = user }, border = BorderStroke(1.dp, AppTheme.ColorDanger)) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = AppTheme.ColorDanger)
                                Spacer(Modifier.width(4.dp))
                                Text("حذف المستخدم", color = AppTheme.ColorDanger)
                            }
                        } else {
                            Text("المدير الرئيسي", color = AppTheme.GoldPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    userToDelete?.let { target ->
        KaseboAlertDialog(
            onDismissRequest = { userToDelete = null },
            containerColor = AppTheme.card(isDark),
            title = { Text("حذف المستخدم", color = AppTheme.ColorDanger, fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف المستخدم المحلي \"$target\" وكلمة مروره المحفوظة والصلاحية المحلية. لا يمكن التراجع عن هذا الإجراء.", color = AppTheme.text(isDark)) },
            confirmButton = {
                TextButton(onClick = {
                    LocalCredentialStore.removeUser(context, target)
                    val rJson = JSONObject(rolesStr)
                    rJson.remove(target)
                    rolesStr = rJson.toString()
                    prefs.edit().putString("app_roles", rolesStr).apply()
                    if (selectedUserForRole == target) {
                        selectedUserForRole = LocalCredentialStore.users(context).firstOrNull() ?: ""
                        selectedRole = rolesMap[selectedUserForRole] ?: "كاشير"
                    }
                    usersVersion++
                    userToDelete = null
                    Toast.makeText(context, "تم حذف المستخدم", Toast.LENGTH_SHORT).show()
                }) { Text("حذف نهائي", color = AppTheme.ColorDanger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { userToDelete = null }) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
        )
    }
}

@Composable
fun AuditSubScreen(isDark: Boolean, onBack: () -> Unit) {
    var searchLog by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppTheme.text(isDark)) }
            Text("تدقيق الجرد 📋", color = AppTheme.text(isDark), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = searchLog, onValueChange = { searchLog = it }, label = { Text("بحث (الجلسة، الكود، المنتج...)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.weight(1f)) { OutlinedTextField(value = "", onValueChange = {}, label = { Text("تاريخ البداية") }, enabled = false, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark)) }
                    Box(modifier = Modifier.weight(1f)) { OutlinedTextField(value = "", onValueChange = {}, label = { Text("تاريخ النهاية") }, enabled = false, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark)) }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("السطور", color = AppTheme.subText(isDark)); Text("0", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark), fontSize = 18.sp) }
                HorizontalDivider(color = AppTheme.inputBg(isDark))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("الجلسات", color = AppTheme.subText(isDark)); Text("0", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark), fontSize = 18.sp) }
                HorizontalDivider(color = AppTheme.inputBg(isDark))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("فرق الكمية", color = AppTheme.subText(isDark)); Text("0", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark), fontSize = 18.sp) }
                HorizontalDivider(color = AppTheme.inputBg(isDark))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("قيمة الفرق", color = AppTheme.subText(isDark)); Text("0.00 DA", fontWeight = FontWeight.Black, color = AppTheme.PremiumGoldDark, fontSize = 20.sp) }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.DarkSurface), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp).fillMaxWidth()) {
                Text("المستخدم", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("الجلسة", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2f))
                Text("التاريخ", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f))
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Text("لا توجد سجلات جرد محفوظة حالياً.", color = AppTheme.subText(isDark), modifier = Modifier.padding(24.dp).align(Alignment.CenterHorizontally))
        }
        Spacer(Modifier.height(40.dp))
    }
}
