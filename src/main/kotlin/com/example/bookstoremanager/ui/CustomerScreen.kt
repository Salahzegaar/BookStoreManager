@file:Suppress("DEPRECATION")
package com.example.bookstoremanager.ui

import com.example.bookstoremanager.AppTheme

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import java.util.UUID
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ==========================================
// 👥 شاشة العملاء والديون
// ==========================================
@Composable
fun CustomersTab(
    inventoryManager: InventoryManager,
    refreshTrigger: Int,
    isDark: Boolean,
    onDataChanged: () -> Unit
) {
    val context = LocalContext.current

    // القراءة المباشرة من المحرك المركزي وتحويلها لقائمة لتحديث الواجهة فوراً
    val customers = remember(refreshTrigger, inventoryManager.getCustomerList().size) {
        inventoryManager.getCustomerList().toList()
    }

    var searchQuery by remember { mutableStateOf("") }
    var filterWithDebt by remember { mutableStateOf(false) }

    var showAddDialog by remember { mutableStateOf(false) }
    var selectedCustomerForRecords by remember { mutableStateOf<CustomerAccount?>(null) }
    var customerToEdit by remember { mutableStateOf<CustomerAccount?>(null) }

    val totalCustomers = customers.size
    val totalDebts = customers.sumOf { maxOf(0.0, it.getNetBalance()) }

    val debouncedQuery = rememberDebouncedValue(searchQuery)
    val filteredCustomers = remember(customers, debouncedQuery, filterWithDebt) {
        customers.filter {
            (it.name.contains(debouncedQuery, ignoreCase = true) || it.phone.contains(debouncedQuery)) &&
            (!filterWithDebt || it.getNetBalance() > 0)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)).background(AppTheme.GoldPrimary).clickable { showAddDialog = true },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(32.dp)) }

            OutlinedTextField(
                value = searchQuery, onValueChange = { searchQuery = it },
                placeholder = { Text("البحث عن عميل...", color = AppTheme.subText(isDark)) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = AppTheme.subText(isDark)) },
                modifier = Modifier.weight(1f).height(54.dp),
                shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = AppTheme.card(isDark),
                    unfocusedContainerColor = AppTheme.card(isDark),
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = AppTheme.text(isDark),
                    unfocusedTextColor = AppTheme.text(isDark)
                )
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterToggleButton("الكل", !filterWithDebt, isDark, Modifier.weight(1f)) { filterWithDebt = false }
            FilterToggleButton("مع ديون", filterWithDebt, isDark, Modifier.weight(1f)) { filterWithDebt = true }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryCard("إجمالي العملاء", "$totalCustomers", Icons.Default.Group, AppTheme.AccentSky, AppTheme.InfoContainerLight, isDark, Modifier.weight(1f))
            SummaryCard("مجموع الديون", totalDebts.toDzd(), Icons.Default.AttachMoney, AppTheme.ColorDanger, AppTheme.DangerContainerLight, isDark, Modifier.weight(1f))
        }

        Spacer(Modifier.height(8.dp))

        if (filteredCustomers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) { Text("لا يوجد عملاء", color = AppTheme.subText(isDark)) }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                items(filteredCustomers, key = { it.id }) { customer ->
                    CustomerCardItem(
                        customer = customer, isDark = isDark,
                        onOpenRecords = { selectedCustomerForRecords = customer },
                        onEdit = { customerToEdit = customer },
                        onDelete = {
                            inventoryManager.removeCustomer(customer.id)
                            onDataChanged()
                            Toast.makeText(context, "تم حذف العميل", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditCustomerDialog(
            customer = null,
            isDark = isDark,
            onDismiss = { showAddDialog = false },
            onSave = { newCust ->
            inventoryManager.addCustomer(newCust)
            onDataChanged()
            showAddDialog = false
            Toast.makeText(context, "تمت إضافة العميل ومزامنته", Toast.LENGTH_SHORT).show()
        }
        )
    }

    if (customerToEdit != null) {
        AddEditCustomerDialog(customerToEdit, isDark, onDismiss = { customerToEdit = null }) { updated ->
            val index = inventoryManager.getCustomerList().indexOfFirst { it.id == updated.id }
            if (index >= 0) {
                inventoryManager.getCustomerList()[index] = updated
                inventoryManager.autoSyncToCloud()
                onDataChanged()
            }
            customerToEdit = null
        }
    }

    if (selectedCustomerForRecords != null) {
        CustomerCarnetDialog(
            customer = selectedCustomerForRecords!!,
            isDark = isDark,
            inventoryManager = inventoryManager, // تمرير المتغير
            onDismiss = { selectedCustomerForRecords = null },
            onUpdate = { onDataChanged() }
        )
    }
}

// ==========================================
// 🎨 مكونات الواجهة
// ==========================================
@Composable
fun FilterToggleButton(text: String, isSelected: Boolean, isDark: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val borderColor = if (isSelected) AppTheme.GoldPrimary else AppTheme.cardBorder(isDark)
    val textColor = if (isSelected) AppTheme.text(isDark) else AppTheme.subText(isDark)
    Surface(
        shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall), border = BorderStroke(1.dp, borderColor), color = AppTheme.card(isDark),
        modifier = modifier.height(48.dp).clickable { onClick() }
    ) {
        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text(text, color = textColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.width(8.dp))
            Icon(if (isSelected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked, null, tint = borderColor, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun SummaryCard(title: String, value: String, icon: ImageVector, color: Color, lightBg: Color, isDark: Boolean, modifier: Modifier) {
    val bgColor = if (isDark) color.copy(alpha = 0.15f) else lightBg
    Card(colors = CardDefaults.cardColors(containerColor = bgColor), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, color.copy(alpha = 0.3f)), modifier = modifier.height(80.dp)) {
        Row(modifier = Modifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.Center) {
                Text(value, fontWeight = FontWeight.Black, fontSize = 18.sp, color = color)
                Text(title, fontSize = 12.sp, color = color.copy(alpha = 0.8f))
            }
            Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
fun CustomerCardItem(customer: CustomerAccount, isDark: Boolean, onOpenRecords: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val initials = if (customer.name.length >= 2) customer.name.take(2).uppercase() else customer.name.uppercase()
    val balance = customer.getNetBalance()

    Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = AppTheme.ColorDanger, shape = CircleShape, modifier = Modifier.size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text(initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(customer.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AppTheme.text(isDark))
                    Text("الهاتف: ${customer.phone.ifBlank { "لا يوجد" }}", fontSize = 12.sp, color = AppTheme.subText(isDark))
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("الديون المستحقة: ${balance.toDzd()}", fontWeight = FontWeight.Black, fontSize = 15.sp, color = if (balance > 0) AppTheme.ColorDanger else AppTheme.ColorSuccess)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomerActionIcon(Icons.Default.TrendingUp, AppTheme.ColorSuccess) { onOpenRecords() }
                    CustomerActionIcon(Icons.Default.Edit, AppTheme.AccentSky) { onEdit() }
                    CustomerActionIcon(Icons.Default.Delete, AppTheme.ColorDanger) { onDelete() }
                }
            }
        }
    }
}

@Composable
private fun CustomerActionIcon(icon: ImageVector, color: Color, onClick: () -> Unit) {
    Box(modifier = Modifier.size(36.dp).clip(RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)).background(color.copy(alpha = 0.15f)).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
    }
}

// ==========================================
// 📝 نوافذ الإضافة والسجل
// ==========================================
@Composable
fun AddEditCustomerDialog(customer: CustomerAccount?, isDark: Boolean, onDismiss: () -> Unit, onSave: (CustomerAccount) -> Unit) {
    var name by remember { mutableStateOf(customer?.name ?: "") }
    var lastName by remember { mutableStateOf(customer?.lastName ?: "") }
    var phone by remember { mutableStateOf(customer?.phone ?: "") }
    var socialMedia by remember { mutableStateOf(customer?.socialMedia ?: "") }
    val toastContext = LocalContext.current

    KaseboAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.card(isDark),
        shape = RoundedCornerShape(AppTheme.RadiusLarge),
        icon = {
            Surface(color = AppTheme.PremiumGold.copy(alpha = 0.14f), shape = RoundedCornerShape(AppTheme.RadiusMedium)) {
                Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, null, tint = AppTheme.PremiumGold, modifier = Modifier.size(24.dp))
                }
            }
        },
        title = {
            Text(if (customer == null) "إضافة عميل جديد" else "تعديل بيانات العميل", fontWeight = FontWeight.Black, color = AppTheme.text(isDark))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                KaseboDialogSection("المعلومات الأساسية", isDark, "بيانات العميل التي تظهر في الحسابات والسجلات", Icons.Default.Person) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم *") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                    OutlinedTextField(value = lastName, onValueChange = { lastName = it }, label = { Text("اللقب (اختياري)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                }
                KaseboDialogSection("التواصل", isDark, "يمكن استخدام هذه البيانات للمتابعة والتواصل", Icons.Default.Phone) {
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("رقم الهاتف") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                    OutlinedTextField(value = socialMedia, onValueChange = { socialMedia = it }, label = { Text("واتساب / شبكة اجتماعية (اختياري)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(AppTheme.RadiusMedium), colors = getSettingsFieldColors(isDark))
                }
            }
        },
        confirmButton = {
            PrimaryAppButton(text = if (customer == null) "إضافة العميل" else "حفظ التعديلات", modifier = Modifier.fillMaxWidth()) {
                if (name.isNotBlank()) {
                    val cust = CustomerAccount(id = customer?.id ?: UUID.randomUUID().toString(), name = name.trim(), lastName = lastName.trim(), phone = phone.trim(), socialMedia = socialMedia.trim())
                    customer?.records?.let { cust.records.addAll(it) }
                    onSave(cust)
                } else Toast.makeText(toastContext, "الاسم مطلوب", Toast.LENGTH_SHORT).show()
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
    )
}

// 🌟 هنا تم التعديل لتستقبل inventoryManager بشكل صحيح
@Composable
fun CustomerCarnetDialog(
    customer: CustomerAccount,
    isDark: Boolean,
    inventoryManager: InventoryManager,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit
) {
    var showAddRecordDialog by remember { mutableStateOf(false) }
    var isDebtType by remember { mutableStateOf(true) }
    var recordToEdit by remember { mutableStateOf<DebtRecord?>(null) }
    var recordToDelete by remember { mutableStateOf<DebtRecord?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val toastContext = LocalContext.current
    val isCashierUser = SessionStore.isCashier(toastContext)
    val records = remember(refresh, customer.records.size) { customer.records.toList() }
    val balance = customer.getNetBalance()

    KaseboAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.bg(isDark),
        shape = RoundedCornerShape(AppTheme.RadiusLarge),
        modifier = Modifier.fillMaxHeight(0.9f).fillMaxWidth(0.95f),
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("دفتر العميل: ${customer.getFullName()}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AppTheme.text(isDark))
                    Text(customer.phone.ifBlank { "بدون هاتف" }, fontSize = 11.sp, color = AppTheme.subText(isDark))
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null, tint = AppTheme.subText(isDark)) }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxSize()) {
                Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("الرصيد الحالي", fontSize = 12.sp, color = AppTheme.subText(isDark))
                        Text(balance.toDzd(), fontSize = 24.sp, fontWeight = FontWeight.Black,
                            color = when { balance > 0 -> AppTheme.ColorDanger; balance < 0 -> AppTheme.ColorSuccess; else -> AppTheme.subText(isDark) })
                        Text(
                            when { balance > 0 -> "عليه دين"; balance < 0 -> "له رصيد"; else -> "مسدد" },
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { isDebtType = true; recordToEdit = null; showAddRecordDialog = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorDanger)) { Text("➕ إضافة دين", color = Color.White) }
                    Button(onClick = { isDebtType = false; recordToEdit = null; showAddRecordDialog = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorSuccess)) { Text("💸 تسديد", color = Color.White) }
                }
                Spacer(Modifier.height(14.dp))
                Text("سجل العمليات (${records.size})", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(records, key = { it.id }) { record ->
                        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(record.title.ifBlank { if (record.isReceivable) "إضافة دين" else "تسديد" }, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark), fontSize = 13.sp)
                                    Text(
                                        "${if (record.isReceivable) "دين" else "تسديد"} • ${if (record.timestamp > 0) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(record.timestamp)) else "تاريخ غير متوفر"}",
                                        fontSize = 11.sp, color = if (record.isReceivable) AppTheme.ColorDanger else AppTheme.ColorSuccess
                                    )
                                }
                                Text(record.amount.toDzd(), fontWeight = FontWeight.Bold, color = if (record.isReceivable) AppTheme.ColorDanger else AppTheme.ColorSuccess)
                                if (!isCashierUser) {
                                    IconButton(onClick = { recordToEdit = record; isDebtType = record.isReceivable; showAddRecordDialog = true }) { Icon(Icons.Default.Edit, "تعديل", tint = AppTheme.AccentSky) }
                                    IconButton(onClick = { recordToDelete = record }) { Icon(Icons.Default.Delete, "حذف", tint = AppTheme.ColorDanger) }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {}
    )

    if (recordToDelete != null) {
        val target = recordToDelete!!
        KaseboAlertDialog(
            onDismissRequest = { recordToDelete = null },
            containerColor = AppTheme.card(isDark),
            title = { Text("حذف العملية؟", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)) },
            text = { Text("سيتم حذف هذه العملية من دفتر العميل وتحديث الرصيد.", color = AppTheme.text(isDark)) },
            confirmButton = {
                Button(onClick = {
                    if (inventoryManager.removeDebtRecordFromCustomer(customer.id, target.id)) {
                        refresh++
                        onUpdate()
                        Toast.makeText(toastContext, "تم حذف العملية", Toast.LENGTH_SHORT).show()
                    }
                    recordToDelete = null
                }, colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorDanger)) { Text("حذف", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { recordToDelete = null }) { Text("إلغاء") } }
        )
    }

    if (showAddRecordDialog) {
        DebtRecordEditorDialog(
            existing = recordToEdit,
            isDebtType = isDebtType,
            isDark = isDark,
            onDismiss = { showAddRecordDialog = false; recordToEdit = null },
            onSave = { amount, title, paymentMethod ->
                val old = recordToEdit
                val now = System.currentTimeMillis()
                val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                val record = DebtRecord(
                    id = old?.id ?: UUID.randomUUID().toString(),
                    title = title,
                    amount = amount,
                    isReceivable = old?.isReceivable ?: isDebtType,
                    timestamp = old?.timestamp?.takeIf { it > 0 } ?: now,
                    createdByUid = old?.createdByUid?.ifBlank { uid } ?: uid,
                    paymentMethod = paymentMethod
                )
                val ok = if (old == null) inventoryManager.addDebtRecordToCustomer(customer.id, record)
                         else inventoryManager.updateDebtRecordForCustomer(customer.id, record)
                if (ok) {
                    refresh++
                    onUpdate()
                    showAddRecordDialog = false
                    recordToEdit = null
                }
            }
        )
    }
}

@Composable
private fun DebtRecordEditorDialog(
    existing: DebtRecord?,
    isDebtType: Boolean,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double, String, String) -> Unit
) {
    var amountInput by remember(existing?.id) { mutableStateOf(existing?.amount?.toString() ?: "") }
    var titleInput by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var paymentMethod by remember(existing?.id) { mutableStateOf(existing?.paymentMethod ?: "") }
    var error by remember { mutableStateOf("") }
    val context = LocalContext.current

    KaseboAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.card(isDark),
        title = { Text(if (existing == null) if (isDebtType) "إضافة دين جديد" else "تسجيل تسديد" else "تعديل العملية", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = amountInput, onValueChange = { amountInput = it; error = "" }, label = { Text("المبلغ (دج)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = titleInput, onValueChange = { titleInput = it }, label = { Text("البيان") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = paymentMethod, onValueChange = { paymentMethod = it }, label = { Text("طريقة التسديد (اختياري)") }, placeholder = { Text("نقدًا، تحويل، شيك...") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (error.isNotBlank()) Text(error, color = AppTheme.ColorDanger, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(onClick = {
                val amount = amountInput.trim().replace(',', '.').toDoubleOrNull()
                if (amount == null || !amount.isFinite() || amount <= 0.0) {
                    error = "أدخل مبلغًا صحيحًا أكبر من صفر"
                } else onSave(amount, titleInput.trim(), paymentMethod.trim())
            }, colors = ButtonDefaults.buttonColors(containerColor = if (isDebtType) AppTheme.ColorDanger else AppTheme.ColorSuccess)) { Text("حفظ", color = Color.White) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
