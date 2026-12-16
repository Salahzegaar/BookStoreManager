@file:Suppress("DEPRECATION")
package com.example.bookstoremanager.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bookstoremanager.AppTheme
import com.example.bookstoremanager.KaseboAlertDialog
import com.example.bookstoremanager.data.SessionStore
import com.example.bookstoremanager.data.SuppliersManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Supplier data is intentionally store-scoped through SessionStore.currentStorePrefs().
 * Existing 1.8.x records remain readable; new fields are optional and backward compatible.
 */
data class SupplierInvoiceData(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val amount: Double,
    val isPayment: Boolean
)

data class SupplierData(
    val id: String = UUID.randomUUID().toString(),
    val code: String = "",
    val name: String,
    val supplierType: String = "شركة / مؤسسة",
    val legalForm: String = "",
    val activity: String = "",
    val phone: String = "",
    val secondaryPhone: String = "",
    val email: String = "",
    val wilaya: String = "",
    val commune: String = "",
    val address: String = "",
    val postalCode: String = "",
    val commercialRegister: String = "",
    val nif: String = "",
    val nis: String = "",
    val nin: String = "",
    val taxRegime: String = "",
    val subjectToTva: Boolean = false,
    val paymentTermDays: Int = 0,
    val creditLimit: Double = 0.0,
    val bankName: String = "",
    val rib: String = "",
    val contactPerson: String = "",
    val contactRole: String = "",
    val notes: String = "",
    val records: MutableList<SupplierInvoiceData> = mutableListOf()
) {
    fun getNetDebt(): Double = records.sumOf { if (it.isPayment) -it.amount else it.amount }
}

private fun JSONObject.optStringOrBlank(key: String): String = optString(key, "").trim()

fun loadSuppliersData(context: Context): List<SupplierData> {
    val prefs = SessionStore.currentStorePrefs(context)
    val jsonStr = prefs.getString("suppliers_data", "[]") ?: "[]"
    val list = mutableListOf<SupplierData>()
    try {
        val array = JSONArray(jsonStr)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val supplier = SupplierData(
                id = obj.optString("id", UUID.randomUUID().toString()),
                code = obj.optStringOrBlank("code"),
                name = obj.optStringOrBlank("name"),
                supplierType = obj.optString("supplierType", "شركة / مؤسسة"),
                legalForm = obj.optStringOrBlank("legalForm"),
                activity = obj.optStringOrBlank("activity"),
                phone = obj.optStringOrBlank("phone"),
                secondaryPhone = obj.optStringOrBlank("secondaryPhone"),
                email = obj.optStringOrBlank("email"),
                wilaya = obj.optStringOrBlank("wilaya"),
                commune = obj.optStringOrBlank("commune"),
                address = obj.optStringOrBlank("address"),
                postalCode = obj.optStringOrBlank("postalCode"),
                commercialRegister = obj.optStringOrBlank("commercialRegister"),
                nif = obj.optStringOrBlank("nif"),
                nis = obj.optStringOrBlank("nis"),
                nin = obj.optStringOrBlank("nin"),
                taxRegime = obj.optStringOrBlank("taxRegime"),
                subjectToTva = obj.optBoolean("subjectToTva", false),
                paymentTermDays = obj.optInt("paymentTermDays", 0),
                creditLimit = obj.optDouble("creditLimit", 0.0),
                bankName = obj.optStringOrBlank("bankName"),
                rib = obj.optStringOrBlank("rib"),
                contactPerson = obj.optStringOrBlank("contactPerson"),
                contactRole = obj.optStringOrBlank("contactRole"),
                notes = obj.optStringOrBlank("notes")
            )
            val recordsArr = obj.optJSONArray("records") ?: JSONArray()
            for (j in 0 until recordsArr.length()) {
                val rec = recordsArr.getJSONObject(j)
                supplier.records.add(SupplierInvoiceData(
                    id = rec.optString("id", UUID.randomUUID().toString()),
                    title = rec.optString("title", ""),
                    amount = rec.optDouble("amount", 0.0),
                    isPayment = rec.optBoolean("isPayment", false)
                ))
            }
            if (supplier.name.isNotBlank()) list.add(supplier)
        }
    } catch (_: Exception) { }
    return list
}

fun saveSuppliersData(context: Context, suppliers: List<SupplierData>) {
    val array = JSONArray()
    suppliers.forEach { s ->
        val obj = JSONObject()
        obj.put("id", s.id); obj.put("code", s.code); obj.put("name", s.name)
        obj.put("supplierType", s.supplierType); obj.put("legalForm", s.legalForm); obj.put("activity", s.activity)
        obj.put("phone", s.phone); obj.put("secondaryPhone", s.secondaryPhone); obj.put("email", s.email)
        obj.put("wilaya", s.wilaya); obj.put("commune", s.commune); obj.put("address", s.address); obj.put("postalCode", s.postalCode)
        obj.put("commercialRegister", s.commercialRegister); obj.put("nif", s.nif); obj.put("nis", s.nis); obj.put("nin", s.nin)
        obj.put("taxRegime", s.taxRegime); obj.put("subjectToTva", s.subjectToTva)
        obj.put("paymentTermDays", s.paymentTermDays); obj.put("creditLimit", s.creditLimit)
        obj.put("bankName", s.bankName); obj.put("rib", s.rib)
        obj.put("contactPerson", s.contactPerson); obj.put("contactRole", s.contactRole); obj.put("notes", s.notes)
        val records = JSONArray()
        s.records.forEach { r ->
            records.put(JSONObject().apply { put("id", r.id); put("title", r.title); put("amount", r.amount); put("isPayment", r.isPayment) })
        }
        obj.put("records", records); obj.put("totalDebt", s.getNetDebt())
        array.put(obj)
    }
    SessionStore.currentStorePrefs(context).edit().putString("suppliers_data", array.toString()).apply()
}

@Composable
fun SuppliersTab(suppliersManager: SuppliersManager, isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var suppliers by remember { mutableStateOf(loadSuppliersData(context)) }
    var searchQuery by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SupplierData?>(null) }
    var ledger by remember { mutableStateOf<SupplierData?>(null) }
    var deleteTarget by remember { mutableStateOf<SupplierData?>(null) }

    val debouncedQuery = rememberDebouncedValue(searchQuery)
    val filtered = remember(suppliers, debouncedQuery) {
        suppliers.filter {
            debouncedQuery.isBlank() || listOf(it.name, it.code, it.phone, it.nif, it.nis, it.commercialRegister)
                .any { value -> value.contains(debouncedQuery, ignoreCase = true) }
        }
    }
    val debt = suppliers.sumOf { it.getNetDebt().coerceAtLeast(0.0) }
    val creditors = suppliers.count { it.getNetDebt() > 0.0 }

    Column(
        modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowForward, "عودة", tint = AppTheme.text(isDark)) }
            Column(Modifier.weight(1f)) {
                Text("الموردون", fontSize = 22.sp, fontWeight = FontWeight.Black, color = AppTheme.text(isDark))
                Text("إدارة الموردين والبيانات التجارية والجبائية", fontSize = 12.sp, color = AppTheme.subText(isDark))
            }
            Button(onClick = { showAdd = true }, shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.PremiumGold)) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("مورد جديد", fontWeight = FontWeight.Bold)
            }
        }

        OutlinedTextField(
            value = searchQuery, onValueChange = { searchQuery = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium),
            placeholder = { Text("ابحث بالاسم أو NIF أو NIS أو RC أو الهاتف") },
            leadingIcon = { Icon(Icons.Default.Search, null) }, trailingIcon = {
                if (searchQuery.isNotBlank()) IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Default.Clear, "مسح") }
            }
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SupplierSummaryCard("إجمالي الموردين", suppliers.size.toString(), Icons.Default.LocalShipping, AppTheme.AccentSky, isDark, Modifier.weight(1f))
            SupplierSummaryCard("عليّ للموردين", formatDzd(debt), Icons.Default.AccountBalanceWallet, AppTheme.PremiumGold, isDark, Modifier.weight(1f))
            SupplierSummaryCard("حسابات مفتوحة", creditors.toString(), Icons.Default.ReceiptLong, AppTheme.ColorSuccess, isDark, Modifier.weight(1f))
        }

        if (filtered.isEmpty()) {
            EmptySuppliersState(isDark, searchQuery.isNotBlank()) { showAdd = true }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(filtered, key = { it.id }) { supplier ->
                    SupplierCardItem(
                        supplier, isDark,
                        onOpenRecords = { ledger = supplier },
                        onEdit = { editing = supplier },
                        onDelete = { deleteTarget = supplier }
                    )
                }
            }
        }
    }

    if (showAdd) AddEditSupplierDialog(null, isDark, { showAdd = false }) { newSupplier ->
        suppliers = suppliers + newSupplier; saveSuppliersData(context, suppliers); showAdd = false
    }
    editing?.let { target -> AddEditSupplierDialog(target, isDark, { editing = null }) { updated ->
        suppliers = suppliers.map { if (it.id == updated.id) updated else it }; saveSuppliersData(context, suppliers); editing = null
    } }
    ledger?.let { current -> SupplierLedgerDialog(current, isDark, { ledger = null }) { updated ->
        suppliers = suppliers.map { if (it.id == updated.id) updated else it }; saveSuppliersData(context, suppliers); ledger = updated
    } }
    deleteTarget?.let { target ->
        KaseboAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف المورد؟", fontWeight = FontWeight.Bold) },
            text = { Text("سيتم حذف بيانات المورد وسجل حركاته من هذا الجهاز لهذا المتجر. لا يمكن التراجع عن العملية.") },
            confirmButton = { Button(onClick = { suppliers = suppliers.filter { it.id != target.id }; saveSuppliersData(context, suppliers); deleteTarget = null }, colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorDanger)) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("إلغاء") } }
        )
    }
}

fun formatDzd(value: Double): String = "%,.2f دج".format(value)

@Composable
private fun SupplierSummaryCard(title: String, value: String, icon: ImageVector, color: Color, isDark: Boolean, modifier: Modifier) {
    Card(modifier = modifier.height(86.dp), colors = CardDefaults.cardColors(containerColor = color.copy(alpha = if (isDark) .14f else .08f)), border = BorderStroke(1.dp, color.copy(alpha = .25f)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)) {
        Row(Modifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Text(value, fontWeight = FontWeight.Black, fontSize = 16.sp, color = color); Text(title, fontSize = 11.sp, color = AppTheme.subText(isDark)) }
            Icon(icon, null, tint = color, modifier = Modifier.size(25.dp))
        }
    }
}

@Composable
private fun EmptySuppliersState(isDark: Boolean, filtered: Boolean, onAdd: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(bottom = 40.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = CircleShape, color = AppTheme.PremiumGold.copy(alpha = .12f), modifier = Modifier.size(72.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.LocalShipping, null, tint = AppTheme.PremiumGold, modifier = Modifier.size(34.dp)) } }
            Text(if (filtered) "لا توجد نتائج مطابقة" else "لم تتم إضافة موردين بعد", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
            if (!filtered) Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = AppTheme.PremiumGold)) { Text("إضافة أول مورد") }
        }
    }
}

@Composable
private fun SupplierCardItem(supplier: SupplierData, isDark: Boolean, onOpenRecords: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val debt = supplier.getNetDebt()
    Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = AppTheme.PremiumGold, shape = CircleShape, modifier = Modifier.size(48.dp)) { Box(contentAlignment = Alignment.Center) { Text(supplier.name.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.Black) } }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(supplier.name, fontWeight = FontWeight.Black, color = AppTheme.text(isDark), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotBlank(supplier.supplierType, supplier.activity).joinToString(" • "), fontSize = 11.sp, color = AppTheme.subText(isDark), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onOpenRecords) { Icon(Icons.Default.ReceiptLong, "الحساب", tint = AppTheme.PremiumGold) }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "تعديل", tint = AppTheme.AccentSky) }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "حذف", tint = AppTheme.ColorDanger) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SupplierMetaChip("NIF", supplier.nif, isDark, Modifier.weight(1f))
                SupplierMetaChip("RC", supplier.commercialRegister, isDark, Modifier.weight(1f))
                SupplierMetaChip("هاتف", supplier.phone, isDark, Modifier.weight(1f))
            }
            HorizontalDivider(color = AppTheme.cardBorder(isDark))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text("الرصيد المستحق", fontSize = 10.sp, color = AppTheme.subText(isDark)); Text(formatDzd(debt), fontWeight = FontWeight.Black, color = if (debt > 0) AppTheme.PremiumGold else AppTheme.ColorSuccess) }
                Text(if (supplier.subjectToTva) "TVA: خاضع" else "TVA: غير خاضع/غير محدد", fontSize = 11.sp, color = AppTheme.subText(isDark))
            }
        }
    }
}

private fun listOfNotBlank(vararg values: String): List<String> = values.filter { it.isNotBlank() }

@Composable
private fun SupplierMetaChip(label: String, value: String, isDark: Boolean, modifier: Modifier = Modifier) {
    Surface(color = AppTheme.bg(isDark), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), modifier = modifier) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, fontSize = 9.sp, color = AppTheme.subText(isDark)); Text(value.ifBlank { "—" }, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

