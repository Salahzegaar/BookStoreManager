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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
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
fun BackupSubScreen(inventoryManager: InventoryManager, isDark: Boolean, onDataChanged: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { try { val json = inventoryManager.exportToJson(); context.contentResolver.openOutputStream(it)?.use { out -> out.write(json.toByteArray()) }; Toast.makeText(context, "تم الحفظ بنجاح!", Toast.LENGTH_LONG).show() } catch (e: Exception) { Toast.makeText(context, "فشل الحفظ!", Toast.LENGTH_SHORT).show() } }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { try { val jsonStr = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { reader -> reader.readText() }; if (jsonStr != null && inventoryManager.importFromJson(jsonStr)) { onDataChanged(); Toast.makeText(context, "تم الاستعادة", Toast.LENGTH_LONG).show() } else { Toast.makeText(context, "ملف غير صالح!", Toast.LENGTH_SHORT).show() } } catch (e: Exception) { Toast.makeText(context, "فشل الاستعادة!", Toast.LENGTH_SHORT).show() } }
    }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppTheme.text(isDark)) }
            Text("النسخ الاحتياطي 💾", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
        }
        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("نسخ احتياطي واستعادة", color = AppTheme.GoldPrimary, fontWeight = FontWeight.Bold)
                PrimaryAppButton(text = "حفظ نسخة احتياطية الآن (تصدير)", modifier = Modifier.fillMaxWidth(), containerColor = AppTheme.PremiumGold, contentColor = Color.White) { backupLauncher.launch("Kasebo_Backup.json") }
                SecondaryAppButton(text = "استعادة بيانات من ملف (استيراد)", isDark = isDark, modifier = Modifier.fillMaxWidth()) { restoreLauncher.launch(arrayOf("application/json", "*/*")) }
            }
        }
    }
}

@Composable
fun CompanyInfoSubScreen(isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val companyManager = remember { CompanyInfoManager(context) }
    val saved = remember { companyManager.getCompanyInfo() }
    var name by remember { mutableStateOf(saved.name) }
    var activity by remember { mutableStateOf(saved.activity) }
    var legalForm by remember { mutableStateOf(saved.legalForm) }
    var address by remember { mutableStateOf(saved.address) }
    var wilaya by remember { mutableStateOf(saved.wilaya) }
    var commune by remember { mutableStateOf(saved.commune) }
    var phone by remember { mutableStateOf(saved.phoneFax) }
    var email by remember { mutableStateOf(saved.email) }
    var website by remember { mutableStateOf(saved.website) }
    var rc by remember { mutableStateOf(saved.rcNumber) }
    var nif by remember { mutableStateOf(saved.nifNumber) }
    var nis by remember { mutableStateOf(saved.nisNumber) }
    var nin by remember { mutableStateOf(saved.ninNumber) }
    var article by remember { mutableStateOf(saved.articleNumber) }
    var logo by remember { mutableStateOf(saved.logoBase64) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let { logo = uriToBase64(context, it) } }
    val field: @Composable (String, String, (String) -> Unit) -> Unit = { value, label, onChange ->
        OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
    }
    Column(Modifier.fillMaxSize().background(AppTheme.bg(isDark)).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        KaseboPageHeader("معلومات الشركة", "البيانات التجارية والجبائية التي تظهر في المستندات", isDark, onBack, Icons.Default.Business)
        KaseboSectionHeader("الهوية والنشاط", "البيانات الأساسية للمؤسسة", Icons.Default.Business, isDark)
        KaseboSectionCard("الهوية والنشاط", isDark) { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            field(name, "اسم المؤسسة / الاسم التجاري") { name = it }
            field(activity, "النشاط الرئيسي") { activity = it }
            field(legalForm, "الشكل القانوني (EURL / SARL / شخص طبيعي...) ") { legalForm = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Box(Modifier.weight(1f)) { field(wilaya, "الولاية") { wilaya = it } }; Box(Modifier.weight(1f)) { field(commune, "البلدية") { commune = it } } }
            field(address, "العنوان الكامل") { address = it }
            field(phone, "الهاتف / الفاكس") { phone = it }
            field(email, "البريد الإلكتروني") { email = it }
            field(website, "الموقع الإلكتروني (اختياري)") { website = it }
        } }
        KaseboSectionHeader("المعرفات الرسمية", "أرقام المؤسسة المسجلة لدى الجهات المختصة", Icons.Default.Badge, isDark)
        KaseboSectionCard("المعرفات الرسمية", isDark) { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            field(rc, "السجل التجاري (RC)") { rc = it }
            field(nif, "الرقم التعريفي الجبائي (NIF)") { nif = it }
            field(nis, "رقم التعريف الإحصائي (NIS)") { nis = it }
            field(nin, "رقم التعريف الوطني (NIN، عند الاقتضاء)") { nin = it }
            field(article, "رقم المادة / النشاط (إن كان مستخدمًا في مستنداتك)") { article = it }
        } }
        KaseboSectionHeader("الشعار", "يظهر عند استخدامه في المستندات", Icons.Default.Image, isDark)
        KaseboSectionCard("الشعار", isDark) { Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(110.dp).clip(RoundedCornerShape(AppTheme.RadiusMedium)).background(AppTheme.inputBg(isDark)).clickable { picker.launch("image/*") }, contentAlignment = Alignment.Center) { if (logo.isBlank()) Icon(Icons.Default.Image, null, tint = AppTheme.subText(isDark), modifier = Modifier.size(38.dp)) else Text("تم تحميل الشعار ✓", color = AppTheme.ColorSuccess, fontWeight = FontWeight.Bold) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SecondaryAppButton("اختيار صورة", isDark = isDark) { picker.launch("image/*") }; SecondaryAppButton("حذف", isDark = isDark, contentColor = AppTheme.ColorDanger) { logo = "" } }
        } }
        PrimaryAppButton("حفظ معلومات الشركة", Modifier.fillMaxWidth()) { companyManager.saveCompanyInfo(CompanyInfo(name, activity, legalForm, address, wilaya, commune, phone, email, website, rc, nif, nis, nin, article, saved.taxRegime, saved.subjectToTva, logo)); Toast.makeText(context, "تم حفظ معلومات الشركة", Toast.LENGTH_SHORT).show(); onBack() }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun TaxSettingsSubScreen(isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)
    var regime by remember { mutableStateOf(prefs.getString("tax_regime", "IFU") ?: "IFU") }
    var subjectTva by remember { mutableStateOf(prefs.getBoolean("tax_subject_tva", false)) }
    var tvaRate by remember { mutableStateOf(prefs.getFloat("tax_tva_rate", 19f).toString()) }
    val regimes = listOf("IFU", "RÉEL", "RÉEL SIMPLIFIÉ")
    Column(Modifier.fillMaxSize().background(AppTheme.bg(isDark)).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        KaseboPageHeader("الجباية والضرائب", "إعدادات حسابية مبنية على القواعد المنشورة من المديرية العامة للضرائب", isDark, onBack, Icons.AutoMirrored.Filled.ReceiptLong)
        KaseboSectionCard("إعدادات النظام", isDark) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("النظام الجبائي", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                regimes.forEach { option ->
                    FilterChip(selected = regime == option, onClick = { regime = option }, label = { Text(option) }, modifier = Modifier.fillMaxWidth())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("خاضع لـ TVA", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)); Text("لا تُفعّلها إلا إذا كانت المؤسسة خاضعة فعليًا للرسم", fontSize = 11.sp, color = AppTheme.subText(isDark)) }; Switch(subjectTva, onCheckedChange = { subjectTva = it }) }
                OutlinedTextField(value = tvaRate, onValueChange = { tvaRate = it }, label = { Text("معدل TVA المستخدم في التقرير (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
            }
        }
        KaseboSectionCard("مرجع الجباية", isDark) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("مرجع قانوني داخل التطبيق", fontWeight = FontWeight.Bold, color = AppTheme.GoldPrimary)
            Text("TVA: المعدل العادي 19% والمخفض 9%. IFU: النظام الجزافي يجمع TLS وTVA وIRG، وتختلف معدلاته حسب النشاط. IBS: 19% للإنتاج، 23% للبناء والأشغال والري والسياحة، و26% للأنشطة الأخرى.", fontSize = 12.sp, color = AppTheme.text(isDark), lineHeight = 20.sp)
            Text("هذه الشاشة تضبط الحسابات والتقارير داخل التطبيق ولا تُنشئ تصريحًا جبائيًا رسميًا ولا تحسم أهلية المؤسسة أو الإعفاءات من تلقاء نفسها.", fontSize = 11.sp, color = AppTheme.subText(isDark))
        } }
        PrimaryAppButton("حفظ إعدادات الجباية", Modifier.fillMaxWidth()) {
            val rate = tvaRate.replace(",", ".").toFloatOrNull()?.coerceIn(0f, 100f) ?: 19f
            prefs.edit().putString("tax_regime", regime).putBoolean("tax_subject_tva", subjectTva).putFloat("tax_tva_rate", rate).apply()
            val company = CompanyInfoManager(context).getCompanyInfo(); company.taxRegime = regime; company.subjectToTva = subjectTva; CompanyInfoManager(context).saveCompanyInfo(company)
            Toast.makeText(context, "تم حفظ إعدادات الجباية", Toast.LENGTH_SHORT).show(); onBack()
        }
    }
}

@Composable
fun ListManagerSubScreen(title: String, subtitle: String, desc: String, inputLabel: String, prefsKey: String, defaultItems: String, isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)

    var items by remember { mutableStateOf(prefs.getString(prefsKey, defaultItems)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()) }
    var inputValue by remember { mutableStateOf("") }

    fun saveItems(newList: List<String>) { items = newList; prefs.edit().putString(prefsKey, newList.joinToString(",")).apply() }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AppTheme.text(isDark)) }
            Text(title, color = AppTheme.text(isDark), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Build, null, tint = AppTheme.PremiumGold, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(8.dp))
                Text(subtitle, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark), fontSize = 16.sp)
                Text(desc, color = AppTheme.subText(isDark), fontSize = 12.sp)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = inputValue, onValueChange = { inputValue = it }, label = { Text(inputLabel) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                Button(onClick = { if (inputValue.isNotBlank() && !items.contains(inputValue)) { saveItems(items + inputValue); inputValue = ""; Toast.makeText(context, "تمت الإضافة", Toast.LENGTH_SHORT).show() } }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.PremiumGold)) { Text("إضافة 💾") }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("القائمة", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                    Surface(color = AppTheme.PremiumGold.copy(alpha = 0.2f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)) { Text("المجموع ${items.size}", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = AppTheme.PremiumGold, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(16.dp))
                items.forEachIndexed { index, item ->
                    Card(colors = CardDefaults.cardColors(containerColor = AppTheme.bg(isDark)), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(item, color = AppTheme.text(isDark), fontWeight = FontWeight.Bold); Text("#${index + 1}", color = AppTheme.subText(isDark)) }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { saveItems(items.filter { it != item }) }, modifier = Modifier.weight(1f).height(35.dp), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorDanger.copy(alpha = 0.2f)), contentPadding = PaddingValues(0.dp)) { Icon(Icons.Default.Delete, null, tint = AppTheme.ColorDanger, modifier = Modifier.size(16.dp)) }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}
