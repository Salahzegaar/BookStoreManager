package com.example.bookstoremanager.ui

import com.example.bookstoremanager.AppTheme

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bookstoremanager.*
import com.example.bookstoremanager.data.*
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun CustomerDebtsReportScreen(inventoryManager: InventoryManager, isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    val customers = remember(inventoryManager.getCustomerList().size) { inventoryManager.getCustomerList().toList() }

    val filteredCustomers = customers.filter { it.name.contains(searchQuery, ignoreCase = true) }
    val totalFacture = customers.sumOf { maxOf(0.0, it.getNetBalance()) }
    val totalVerse = customers.sumOf { it.getTotalPayable() }
    val resteAPayer = customers.sumOf { it.getNetBalance() }
    val crediteurs = customers.count { it.getNetBalance() < 0 }
    val debiteurs = customers.count { it.getNetBalance() > 0 }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark))) {
        Row(modifier = Modifier.fillMaxWidth().background(AppTheme.card(isDark)).padding(16.dp).statusBarsPadding(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)).background(AppTheme.ColorDanger).clickable { Toast.makeText(context, "الطباعة قيد التحضير", Toast.LENGTH_SHORT).show() }, contentAlignment = Alignment.Center) { Icon(Icons.Default.Description, contentDescription = "PDF", tint = AppTheme.text(isDark)) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("وضعية العملاء", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 20.sp); Icon(Icons.Default.Group, null, tint = AppTheme.AccentSky) }
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = AppTheme.text(isDark)) }
        }

        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SituationCard("العملاء", "${customers.size}", Icons.Default.Group, AppTheme.AccentSky, AppTheme.InfoContainerLight, isDark, Modifier.weight(1f))
                SituationCard("إجمالي الديون", "${totalFacture.formatClean()} دج", Icons.Default.Receipt, AppTheme.PremiumGold, AppTheme.PremiumContainerLight, isDark, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SituationCard("إجمالي التسديدات", "${totalVerse.formatClean()} دج", Icons.Default.AttachMoney, AppTheme.ColorSuccess, AppTheme.SuccessContainerLight, isDark, Modifier.weight(1f))
                SituationCard("الرصيد المستحق", "${resteAPayer.formatClean()} دج", Icons.Default.Warning, AppTheme.ColorDanger, AppTheme.DangerContainerLight, isDark, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SituationCard("دائنون", "$crediteurs", Icons.Default.Person, AppTheme.PremiumGold, AppTheme.WarningContainerLight, isDark, Modifier.weight(1f))
                SituationCard("مدينون", "$debiteurs", Icons.Default.PersonOutline, AppTheme.ColorDanger, AppTheme.RoseContainerLight, isDark, Modifier.weight(1f))
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, placeholder = { Text("البحث عن عميل...", color = AppTheme.subText(isDark)) }, trailingIcon = { Icon(Icons.Default.Search, null, tint = AppTheme.subText(isDark)) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = AppTheme.inputBg(isDark), unfocusedContainerColor = AppTheme.inputBg(isDark), focusedBorderColor = AppTheme.AccentSky, unfocusedBorderColor = AppTheme.cardBorder(isDark)))
            Spacer(Modifier.height(8.dp))

            Card(shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().background(AppTheme.inputBg(isDark)).padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الاسم", color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 12.sp)
                        Text("المبلغ", color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 12.sp)
                        Text("المدفوع", color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 12.sp)
                        Text("الباقي", color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 12.sp)
                        Text("الحالة", color = AppTheme.text(isDark), modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center, fontSize = 12.sp)
                    }
                    if (filteredCustomers.isEmpty()) { Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { Text("لا يوجد عملاء", color = AppTheme.subText(isDark)) }
                    } else { filteredCustomers.forEach { customer ->
                            val montant = customer.getTotalReceivable(); val verse = customer.getTotalPayable(); val reste = customer.getNetBalance()
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(customer.name, color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(montant.formatClean(), color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 11.sp)
                                Text(verse.formatClean(), color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 11.sp)
                                Text(reste.formatClean(), color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Box(modifier = Modifier.weight(1.2f), contentAlignment = Alignment.Center) {
                                    when {
                                        reste > 0 -> Surface(color = AppTheme.ColorDanger.copy(alpha = if (isDark) 0.18f else 0.10f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMicro)) { Text("عليه دين", color = AppTheme.ColorDanger, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) }
                                        reste < 0 -> Surface(color = AppTheme.PremiumGold.copy(alpha = if (isDark) 0.18f else 0.10f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMicro)) { Text("له رصيد", color = AppTheme.PremiumGold, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) }
                                        else -> Surface(color = AppTheme.ColorSuccess.copy(alpha = if (isDark) 0.18f else 0.10f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMicro)) { Text("مسدد", color = AppTheme.ColorSuccess, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) }
                                    }
                                }
                            }
                            HorizontalDivider(color = AppTheme.inputBg(isDark))
                        }
                    }
                }
            }
        }
    }
}

data class SupplierReportItem(val id: String, val name: String, val totalAchete: Double, val totalVerse: Double, val reste: Double)

@Composable
fun SupplierDebtsReportScreen(isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = SessionStore.currentStorePrefs(context)
    var suppliers by remember { mutableStateOf<List<SupplierReportItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            val jsonStr = prefs.getString("suppliers_data", "[]") ?: "[]"
            val array = JSONArray(jsonStr)
            val list = mutableListOf<SupplierReportItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val name = obj.optString("name", "")
                val recordsArr = obj.optJSONArray("records") ?: JSONArray()
                var achete = 0.0; var verse = 0.0
                for (j in 0 until recordsArr.length()) {
                    val rec = recordsArr.getJSONObject(j)
                    val amount = rec.optDouble("amount", 0.0); val isPayment = rec.optBoolean("isPayment", false)
                    if (isPayment) verse += amount else achete += amount
                }
                list.add(SupplierReportItem(id = obj.optString("id", ""), name = name, totalAchete = achete, totalVerse = verse, reste = achete - verse))
            }
            suppliers = list
        } catch (e: Exception) { }
    }

    val filteredSuppliers = suppliers.filter { it.name.contains(searchQuery, ignoreCase = true) }
    val totalAcheteAll = suppliers.sumOf { it.totalAchete }; val totalVerseAll = suppliers.sumOf { it.totalVerse }; val resteAPayerAll = suppliers.sumOf { it.reste }
    val crediteurs = suppliers.count { it.reste > 0 }; val debiteurs = suppliers.count { it.reste < 0 }

    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark))) {
        Row(modifier = Modifier.fillMaxWidth().background(AppTheme.card(isDark)).padding(16.dp).statusBarsPadding(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)).background(AppTheme.ColorDanger).clickable { Toast.makeText(context, "الطباعة قيد التحضير", Toast.LENGTH_SHORT).show() }, contentAlignment = Alignment.Center) { Icon(Icons.Default.Description, contentDescription = "PDF", tint = AppTheme.text(isDark)) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("وضعية الموردين", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 20.sp); Icon(Icons.Default.LocalShipping, null, tint = AppTheme.AccentSky) }
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = AppTheme.text(isDark)) }
        }

        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SituationCard("الموردين", "${suppliers.size}", Icons.Default.LocalShipping, AppTheme.AccentSky, AppTheme.InfoContainerLight, isDark, Modifier.weight(1f))
                SituationCard("إجمالي المشتريات", "${totalAcheteAll.formatClean()} دج", Icons.Default.Receipt, AppTheme.PremiumGold, AppTheme.PremiumContainerLight, isDark, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SituationCard("إجمالي التسديدات", "${totalVerseAll.formatClean()} دج", Icons.Default.AttachMoney, AppTheme.ColorSuccess, AppTheme.SuccessContainerLight, isDark, Modifier.weight(1f))
                SituationCard("الرصيد المستحق", "${resteAPayerAll.formatClean()} دج", Icons.Default.Warning, AppTheme.ColorDanger, AppTheme.DangerContainerLight, isDark, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SituationCard("دائنون", "$crediteurs", Icons.Default.Domain, AppTheme.PremiumGold, AppTheme.WarningContainerLight, isDark, Modifier.weight(1f))
                SituationCard("مدينون", "$debiteurs", Icons.Default.PersonOff, AppTheme.ColorDanger, AppTheme.RoseContainerLight, isDark, Modifier.weight(1f))
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, placeholder = { Text("البحث عن مورد...", color = AppTheme.subText(isDark)) }, trailingIcon = { Icon(Icons.Default.Search, null, tint = AppTheme.subText(isDark)) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = AppTheme.inputBg(isDark), unfocusedContainerColor = AppTheme.inputBg(isDark), focusedBorderColor = AppTheme.AccentSky, unfocusedBorderColor = AppTheme.cardBorder(isDark)))
            Spacer(Modifier.height(8.dp))

            Card(shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().background(AppTheme.inputBg(isDark)).padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الاسم", color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 12.sp)
                        Text("المبلغ", color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 12.sp)
                        Text("المدفوع", color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 12.sp)
                        Text("الباقي", color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 12.sp)
                        Text("الحالة", color = AppTheme.text(isDark), modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center, fontSize = 12.sp)
                    }
                    if (filteredSuppliers.isEmpty()) { Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { Text("لا يوجد موردين", color = AppTheme.subText(isDark)) }
                    } else { filteredSuppliers.forEach { supplier ->
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(supplier.name, color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(supplier.totalAchete.formatClean(), color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 11.sp)
                                Text(supplier.totalVerse.formatClean(), color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 11.sp)
                                Text(supplier.reste.formatClean(), color = AppTheme.text(isDark), modifier = Modifier.weight(1.5f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Box(modifier = Modifier.weight(1.2f), contentAlignment = Alignment.Center) {
                                    when {
                                        supplier.reste > 0 -> Surface(color = AppTheme.ColorDanger.copy(alpha = if (isDark) 0.18f else 0.10f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMicro)) { Text("مستحق للمورد", color = AppTheme.ColorDanger, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) }
                                        supplier.reste < 0 -> Surface(color = AppTheme.PremiumGold.copy(alpha = if (isDark) 0.18f else 0.10f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMicro)) { Text("رصيد زائد", color = AppTheme.PremiumGold, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) }
                                        else -> Surface(color = AppTheme.ColorSuccess.copy(alpha = if (isDark) 0.18f else 0.10f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMicro)) { Text("مسدد", color = AppTheme.ColorSuccess, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) }
                                    }
                                }
                            }
                            HorizontalDivider(color = AppTheme.inputBg(isDark))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SituationCard(title: String, value: String, icon: ImageVector, color: Color, bgColor: Color, isDark: Boolean, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = if (isDark) AppTheme.card(isDark) else bgColor), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), modifier = modifier.height(90.dp)) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Surface(color = color.copy(alpha = 0.2f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall), modifier = Modifier.size(32.dp)) { Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = color, modifier = Modifier.size(18.dp)) } }
                Text(value, fontWeight = FontWeight.Black, fontSize = 13.sp, color = AppTheme.text(isDark))
            }
            Text(title, fontSize = 11.sp, color = AppTheme.subText(isDark), modifier = Modifier.align(Alignment.End), fontWeight = FontWeight.Bold)
        }
    }
}
