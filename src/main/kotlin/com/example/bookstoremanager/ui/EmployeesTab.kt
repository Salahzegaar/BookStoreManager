package com.example.bookstoremanager.ui

import com.example.bookstoremanager.AppTheme

import com.example.bookstoremanager.*
import com.example.bookstoremanager.data.*
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// ==========================================
// 1. نموذج بيانات الموظف
// ==========================================
data class Employee(
    val id: String,
    var name: String,
    var email: String = "",
    var inviteToken: String = "",
    var phone: String,
    var nationalId: String = "",
    var address: String = "",
    var hireDate: String = "",
    var role: String,
    var salary: Double,
    var notes: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("email", email)
        put("inviteToken", inviteToken)
        put("phone", phone)
        put("nationalId", nationalId)
        put("address", address)
        put("hireDate", hireDate)
        put("role", role)
        put("salary", salary)
        put("notes", notes)
    }

    companion object {
        fun fromJson(json: JSONObject): Employee = Employee(
            id = json.optString("id", UUID.randomUUID().toString()),
            name = json.getString("name"),
            email = json.optString("email", ""),
            inviteToken = json.optString("inviteToken", ""),
            phone = json.optString("phone", ""),
            nationalId = json.optString("nationalId", ""),
            address = json.optString("address", ""),
            hireDate = json.optString("hireDate", ""),
            role = json.optString("role", "كاشير"),
            salary = json.optDouble("salary", 0.0),
            notes = json.optString("notes", "")
        )
    }
}

// ==========================================
// 2. مدير بيانات الموظفين (EmployeesManager)
// ==========================================
class EmployeesManager(context: Context) {
    private val prefs = SessionStore.currentStorePrefs(context)

    fun getEmployeeList(): List<Employee> {
        val jsonStr = prefs.getString("employees_list_json", "[]") ?: "[]"
        val list = mutableListOf<Employee>()
        try {
            val jArray = JSONArray(jsonStr)
            for (i in 0 until jArray.length()) {
                list.add(Employee.fromJson(jArray.getJSONObject(i)))
            }
        } catch (e: Exception) { e.printStackTrace() }
        return list
    }

    private fun saveEmployeeList(list: List<Employee>) {
        val jArray = JSONArray()
        list.forEach { jArray.put(it.toJson()) }
        prefs.edit().putString("employees_list_json", jArray.toString()).apply()
    }

    fun addEmployee(employee: Employee) {
        val list = getEmployeeList().toMutableList()
        val index = list.indexOfFirst { it.id == employee.id }
        if (index != -1) {
            list[index] = employee
        } else {
            list.add(employee)
        }
        saveEmployeeList(list)
    }

    fun removeEmployee(id: String) {
        val list = getEmployeeList().toMutableList()
        list.removeAll { it.id == id }
        saveEmployeeList(list)
    }

    fun removeEmployeeLocal(id: String) {
        removeEmployee(id)
    }
}

// ==========================================
// 3. واجهة إدارة الموظفين (EmployeesTab)
// ==========================================
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmployeesTab(employeesManager: EmployeesManager, isDark: Boolean, onBack: () -> Unit) {
    var searchQuery by remember { mutableStateOf("") }
    var showAddEmployee by remember { mutableStateOf(false) }

    var newName by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newNationalId by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var newHireDate by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf("كاشير") }
    var newSalary by remember { mutableStateOf("") }
    var newNotes by remember { mutableStateOf("") }

    var employeeToEdit by remember { mutableStateOf<Employee?>(null) }
    var employeeToDelete by remember { mutableStateOf<Employee?>(null) }
    var editName by remember { mutableStateOf("") }
    var editPhone by remember { mutableStateOf("") }
    var editNationalId by remember { mutableStateOf("") }
    var editAddress by remember { mutableStateOf("") }
    var editHireDate by remember { mutableStateOf("") }
    var editRole by remember { mutableStateOf("") }
    var editSalary by remember { mutableStateOf("") }
    var editNotes by remember { mutableStateOf("") }

    var refreshTrigger by remember { mutableStateOf(0) }
    val debouncedQuery = rememberDebouncedValue(searchQuery)
    val employees = remember(refreshTrigger, debouncedQuery) {
        employeesManager.getEmployeeList().filter {
            it.name.contains(debouncedQuery, ignoreCase = true) || it.role.contains(debouncedQuery, ignoreCase = true)
        }
    }

    val context = LocalContext.current
    val authManager = remember { AuthManager(context) }
    var employeeInvites by remember { mutableStateOf<List<AuthManager.EmployeeInvite>>(emptyList()) }
    var invitesLoading by remember { mutableStateOf(true) }

    fun loadEmployeeInvites() {
        invitesLoading = true
        authManager.getEmployeeInvites(
            storeCode = SessionStore.storeId(context),
            onSuccess = { invitesLoading = false; employeeInvites = it },
            onFailure = { invitesLoading = false; Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
        )
    }

    LaunchedEffect(Unit) { loadEmployeeInvites() }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().padding(16.dp)) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "عودة", tint = AppTheme.GoldPrimary)
                    }
                    Text("👥 إدارة الموظفين والصلاحيات", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                }
            }

            PremiumTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = "بحث عن موظف أو دور...", isDark = isDark, icon = Icons.Default.Search)

            if (employeeInvites.isNotEmpty() || invitesLoading) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
                    shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("دعوات الموظفين", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
                                Text("الدعوات الجديدة صالحة 48 ساعة. الرمز محفوظ هنا ويمكن نسخه في أي وقت قبل انتهاء الدعوة", fontSize = 10.sp, color = AppTheme.subText(isDark))
                            }
                            TextButton(onClick = { loadEmployeeInvites() }) { Text("تحديث", fontSize = 11.sp, color = AppTheme.GoldPrimary) }
                        }
                        if (invitesLoading) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else {
                            employeeInvites.forEach { invite ->
                                val expired = invite.expiresAt < System.currentTimeMillis()
                                val statusText = when {
                                    invite.status == "claimed" -> "مستخدمة"
                                    expired -> "منتهية"
                                    else -> "صالحة"
                                }
                                Card(colors = CardDefaults.cardColors(containerColor = AppTheme.bg(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall)) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(invite.displayName.ifBlank { invite.email }, fontWeight = FontWeight.SemiBold, color = AppTheme.text(isDark))
                                        Text(invite.email, fontSize = 11.sp, color = AppTheme.subText(isDark))
                                        Text("الدور: ${invite.role}  •  الحالة: $statusText", fontSize = 11.sp, color = if (expired || invite.status == "claimed") AppTheme.subText(isDark) else AppTheme.ColorSuccess)
                                        Text(invite.token.chunked(4).joinToString(" "), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AppTheme.GoldPrimary)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(onClick = {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                clipboard.setPrimaryClip(ClipData.newPlainText("رمز دعوة الموظف", invite.token))
                                                Toast.makeText(context, "تم نسخ رمز الدعوة", Toast.LENGTH_SHORT).show()
                                            }) { Text("نسخ الرمز", color = AppTheme.GoldPrimary) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (employees.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                    Text("لا يوجد موظفون مسجلون. اضغط على زر + لإضافة موظف جديد.", color = AppTheme.subText(isDark), fontSize = 12.sp)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize().weight(1f)) {
                    itemsIndexed(employees, key = { index, emp -> "${emp.id}_$index" }) { _, emp ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
                            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
                            modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {
                                    editName = emp.name
                                    editPhone = emp.phone
                                    editNationalId = emp.nationalId
                                    editAddress = emp.address
                                    editHireDate = emp.hireDate
                                    editRole = emp.role
                                    editSalary = emp.salary.toString()
                                    editNotes = emp.notes
                                    employeeToEdit = emp
                                },
                                onLongClick = {
                                    editName = emp.name
                                    editPhone = emp.phone
                                    editNationalId = emp.nationalId
                                    editAddress = emp.address
                                    editHireDate = emp.hireDate
                                    editRole = emp.role
                                    editSalary = emp.salary.toString()
                                    editNotes = emp.notes
                                    employeeToEdit = emp
                                }
                            )
                        ) {
                            Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(text = emp.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AppTheme.text(isDark))
                                    Text(text = "الوظيفة: ${emp.role}", fontSize = 12.sp, color = AppTheme.GoldPrimary)
                                    if (emp.email.isNotBlank()) {
                                        Text(text = emp.email, fontSize = 11.sp, color = AppTheme.subText(isDark))
                                    }
                                    if (emp.phone.isNotBlank()) {
                                        Text(text = "هاتف: ${emp.phone}", fontSize = 11.sp, color = AppTheme.subText(isDark))
                                    }
                                    if (emp.salary > 0) {
                                        Text(text = "الراتب: ${emp.salary} دج", fontSize = 11.sp, color = AppTheme.ColorSuccess)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    IconButton(
                                        onClick = {
                                            editName = emp.name
                                            editPhone = emp.phone
                                            editRole = emp.role
                                            editSalary = emp.salary.toString()
                                            editNotes = emp.notes
                                            employeeToEdit = emp
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, "تعديل", tint = AppTheme.text(isDark), modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    TextButton(onClick = {
                                            employeeToDelete = emp
                                    }) { Text("حذف", color = AppTheme.ColorDanger, fontSize = 10.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddEmployee = true },
            containerColor = AppTheme.GoldPrimary,
            contentColor = AppTheme.GoldPrimaryText,
            shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(Icons.Default.Add, null)
        }
    }

    if (showAddEmployee) {
        KaseboAlertDialog(
            onDismissRequest = { showAddEmployee = false },
            confirmButton = {
                PrimaryAppButton(
                    text = "حفظ الموظف",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val salVal = newSalary.replace(",", ".").toDoubleOrNull() ?: 0.0
                        if (newName.isBlank() || newEmail.isBlank()) {
                            Toast.makeText(context, "اسم الموظف والبريد الإلكتروني مطلوبان", Toast.LENGTH_SHORT).show()
                        } else {
                            val authManager = AuthManager(context)
                            val cloudRole = if (newRole.contains("مدير")) "admin" else "cashier"
                            authManager.createEmployeeInvite(
                                storeCode = SessionStore.storeId(context),
                                email = newEmail,
                                role = cloudRole,
                                displayName = newName.trim(),
                                onSuccess = { token ->
                                    employeesManager.addEmployee(Employee(
                                        id = UUID.randomUUID().toString(),
                                        name = newName.trim(),
                                        email = newEmail.trim().lowercase(),
                                        inviteToken = token,
                                        phone = newPhone.trim(),
                                        nationalId = newNationalId.trim(),
                                        address = newAddress.trim(),
                                        hireDate = newHireDate.trim(),
                                        role = newRole.trim().ifBlank { "كاشير" },
                                        salary = salVal,
                                        notes = newNotes.trim()
                                    ))
                                    newName = ""; newEmail = ""; newPhone = ""; newNationalId = ""; newAddress = ""; newHireDate = ""; newRole = "كاشير"; newSalary = ""; newNotes = ""
                                    showAddEmployee = false
                                    refreshTrigger++
                                    loadEmployeeInvites()
                                    Toast.makeText(context, "تم إنشاء دعوة الموظف. يمكنك نسخ الرمز من قسم دعوات الموظفين.", Toast.LENGTH_LONG).show()
                                },
                                onFailure = { error -> Toast.makeText(context, "تعذر إنشاء الدعوة: $error", Toast.LENGTH_LONG).show() }
                            )
                        }
                    }
                )
            },
            containerColor = AppTheme.card(isDark),
            icon = { Icon(Icons.Default.PersonAdd, null, tint = AppTheme.PremiumGold) },
            title = { Text("إضافة موظف جديد", color = AppTheme.text(isDark), fontWeight = FontWeight.Black) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    KaseboDialogSection("هوية الموظف", isDark, "بيانات الموظف الأساسية", Icons.Default.Person) {
                        PremiumTextField(value = newName, onValueChange = { newName = it }, label = "اسم الموظف (إجباري)", isDark = isDark, icon = Icons.Default.Person)
                        PremiumTextField(value = newEmail, onValueChange = { newEmail = it.trim() }, label = "البريد الإلكتروني للحساب (إجباري)", isDark = isDark, icon = Icons.Default.Email)
                        PremiumTextField(value = newRole, onValueChange = { newRole = it }, label = "الدور / الوظيفة", isDark = isDark, icon = Icons.Default.Badge)
                    }
                    KaseboDialogSection("بيانات العمل", isDark, "الهاتف والعنوان وتاريخ التوظيف", Icons.Default.Work) {
                        PremiumTextField(value = newPhone, onValueChange = { newPhone = it }, label = "رقم الهاتف", isNumber = true, isDark = isDark, icon = Icons.Default.Phone)
                        PremiumTextField(value = newNationalId, onValueChange = { newNationalId = it }, label = "رقم التعريف الوطني (اختياري)", isDark = isDark, icon = Icons.Default.Badge)
                        PremiumTextField(value = newAddress, onValueChange = { newAddress = it }, label = "العنوان (اختياري)", isDark = isDark, icon = Icons.Default.LocationOn)
                        PremiumTextField(value = newHireDate, onValueChange = { newHireDate = it }, label = "تاريخ التوظيف (YYYY-MM-DD)", isDark = isDark, icon = Icons.Default.DateRange)
                    }
                    KaseboDialogSection("الأجر والملاحظات", isDark, "معلومات داخلية للمؤسسة", Icons.Default.Payments) {
                        PremiumTextField(value = newSalary, onValueChange = { newSalary = it }, label = "الراتب الشهري", isNumber = true, isDark = isDark, icon = Icons.Default.Payments)
                        PremiumTextField(value = newNotes, onValueChange = { newNotes = it }, label = "ملاحظات إضافية", isDark = isDark)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showAddEmployee = false }) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
        )
    }

    if (employeeToEdit != null) {
        KaseboAlertDialog(
            onDismissRequest = { employeeToEdit = null },
            confirmButton = {
                PrimaryAppButton(
                    text = "حفظ التعديلات",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val salVal = editSalary.replace(",", ".").toDoubleOrNull() ?: 0.0
                        if (editName.isNotBlank()) {
                            val emp = employeeToEdit!!
                            emp.name = editName.trim()
                            emp.role = editRole.trim()
                            emp.phone = editPhone.trim()
                            emp.nationalId = editNationalId.trim()
                            emp.address = editAddress.trim()
                            emp.hireDate = editHireDate.trim()
                            emp.salary = salVal
                            emp.notes = editNotes.trim()
                            employeesManager.addEmployee(emp)
                            employeeToEdit = null
                            refreshTrigger++
                            Toast.makeText(context, "تم حفظ تعديلات الموظف", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "الرجاء إدخال اسم الموظف على الأقل", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            },
            containerColor = AppTheme.card(isDark),
            icon = { Icon(Icons.Default.Edit, null, tint = AppTheme.PremiumGold) },
            title = { Text("تعديل بيانات الموظف", color = AppTheme.text(isDark), fontWeight = FontWeight.Black) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    KaseboDialogSection("هوية الموظف", isDark, "بيانات الموظف الأساسية", Icons.Default.Person) {
                        PremiumTextField(value = editName, onValueChange = { editName = it }, label = "اسم الموظف", isDark = isDark, icon = Icons.Default.Person)
                        PremiumTextField(value = editRole, onValueChange = { editRole = it }, label = "الدور / الوظيفة", isDark = isDark, icon = Icons.Default.Badge)
                    }
                    KaseboDialogSection("بيانات العمل", isDark, "الهاتف والعنوان وتاريخ التوظيف", Icons.Default.Work) {
                        PremiumTextField(value = editPhone, onValueChange = { editPhone = it }, label = "رقم الهاتف", isNumber = true, isDark = isDark, icon = Icons.Default.Phone)
                        PremiumTextField(value = editNationalId, onValueChange = { editNationalId = it }, label = "رقم التعريف الوطني", isDark = isDark, icon = Icons.Default.Badge)
                        PremiumTextField(value = editAddress, onValueChange = { editAddress = it }, label = "العنوان", isDark = isDark, icon = Icons.Default.LocationOn)
                        PremiumTextField(value = editHireDate, onValueChange = { editHireDate = it }, label = "تاريخ التوظيف (YYYY-MM-DD)", isDark = isDark, icon = Icons.Default.DateRange)
                    }
                    KaseboDialogSection("الأجر والملاحظات", isDark, "معلومات داخلية للمؤسسة", Icons.Default.Payments) {
                        PremiumTextField(value = editSalary, onValueChange = { editSalary = it }, label = "الراتب الشهري", isNumber = true, isDark = isDark, icon = Icons.Default.Payments)
                        PremiumTextField(value = editNotes, onValueChange = { editNotes = it }, label = "ملاحظات إضافية", isDark = isDark)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { employeeToEdit = null }) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
        )
    }

    if (employeeToDelete != null) {
        val emp = employeeToDelete!!
        KaseboAlertDialog(
            onDismissRequest = { employeeToDelete = null },
            containerColor = AppTheme.card(isDark),
            title = { Text("حذف الموظف والدعوة", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "سيتم حذف بطاقة الموظف من الجهاز، وإلغاء دعوته وربطها من المتجر. إذا كان الموظف قد قبل الدعوة، سيتم أيضًا إلغاء عضويته من هذا المتجر. حساب Firebase نفسه لن يُحذف.\n\n${emp.name}${if (emp.email.isNotBlank()) "\n${emp.email}" else ""}",
                    color = AppTheme.text(isDark),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val token = emp.inviteToken.trim().uppercase()
                    authManager.deleteEmployeeAndInvite(
                        storeCode = SessionStore.storeId(context),
                        inviteToken = token,
                        email = emp.email,
                        onSuccess = {
                            employeesManager.removeEmployeeLocal(emp.id)
                            employeeToDelete = null
                            refreshTrigger++
                            loadEmployeeInvites()
                            Toast.makeText(context, "تم حذف بطاقة الموظف وإلغاء دعوته", Toast.LENGTH_LONG).show()
                        },
                        onFailure = { error ->
                            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                        }
                    )
                }) { Text("حذف نهائي", color = AppTheme.ColorDanger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { employeeToDelete = null }) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
        )
    }
}
