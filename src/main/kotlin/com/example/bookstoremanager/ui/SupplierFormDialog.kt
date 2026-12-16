package com.example.bookstoremanager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.bookstoremanager.AppTheme
import com.example.bookstoremanager.KaseboAlertDialog
import java.util.UUID

private fun formatSupplierDzd(value: Double): String = "%,.2f دج".format(value)

@Composable
fun AddEditSupplierDialog(supplier: SupplierData?, isDark: Boolean, onDismiss: () -> Unit, onSave: (SupplierData) -> Unit) {
    var name by remember { mutableStateOf(supplier?.name ?: "") }
    var type by remember { mutableStateOf(supplier?.supplierType ?: "شركة / مؤسسة") }
    var legalForm by remember { mutableStateOf(supplier?.legalForm ?: "") }
    var activity by remember { mutableStateOf(supplier?.activity ?: "") }
    var code by remember { mutableStateOf(supplier?.code ?: "") }
    var phone by remember { mutableStateOf(supplier?.phone ?: "") }
    var secondPhone by remember { mutableStateOf(supplier?.secondaryPhone ?: "") }
    var email by remember { mutableStateOf(supplier?.email ?: "") }
    var wilaya by remember { mutableStateOf(supplier?.wilaya ?: "") }
    var commune by remember { mutableStateOf(supplier?.commune ?: "") }
    var address by remember { mutableStateOf(supplier?.address ?: "") }
    var postalCode by remember { mutableStateOf(supplier?.postalCode ?: "") }
    var rc by remember { mutableStateOf(supplier?.commercialRegister ?: "") }
    var nif by remember { mutableStateOf(supplier?.nif ?: "") }
    var nis by remember { mutableStateOf(supplier?.nis ?: "") }
    var nin by remember { mutableStateOf(supplier?.nin ?: "") }
    var taxRegime by remember { mutableStateOf(supplier?.taxRegime ?: "") }
    var tva by remember { mutableStateOf(supplier?.subjectToTva ?: false) }
    var paymentDays by remember { mutableStateOf(supplier?.paymentTermDays?.toString() ?: "0") }
    var creditLimit by remember { mutableStateOf(supplier?.creditLimit?.toString() ?: "0") }
    var bank by remember { mutableStateOf(supplier?.bankName ?: "") }
    var rib by remember { mutableStateOf(supplier?.rib ?: "") }
    var contact by remember { mutableStateOf(supplier?.contactPerson ?: "") }
    var contactRole by remember { mutableStateOf(supplier?.contactRole ?: "") }
    var notes by remember { mutableStateOf(supplier?.notes ?: "") }
    var error by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth(.96f).fillMaxHeight(.94f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusXL), color = AppTheme.bg(isDark)) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (supplier == null) "إضافة مورد جديد" else "تعديل بيانات المورد", fontSize = 20.sp, fontWeight = FontWeight.Black, color = AppTheme.text(isDark))
                        Text("بيانات تعريفية وتجارية وجبائية قابلة للتدقيق", fontSize = 11.sp, color = AppTheme.subText(isDark))
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "إغلاق") }
                }
                HorizontalDivider()
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SupplierFormSection("الهوية والنشاط", Icons.Default.Business, isDark) {
                        SupplierField("اسم المورد / التسمية الاجتماعية *", name, { name = it }, isDark)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SupplierField("رمز داخلي", code, { code = it }, isDark, Modifier.weight(1f))
                            SupplierField("نوع المورد", type, { type = it }, isDark, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SupplierField("الشكل القانوني", legalForm, { legalForm = it }, isDark, Modifier.weight(1f))
                            SupplierField("النشاط", activity, { activity = it }, isDark, Modifier.weight(1f))
                        }
                    }
                    SupplierFormSection("المعلومات التجارية والجبائية", Icons.Default.Badge, isDark) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SupplierField("السجل التجاري RC", rc, { rc = it }, isDark, Modifier.weight(1f))
                            SupplierField("NIF", nif, { nif = it }, isDark, Modifier.weight(1f), KeyboardType.Number)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SupplierField("NIS", nis, { nis = it }, isDark, Modifier.weight(1f), KeyboardType.Number)
                            SupplierField("NIN", nin, { nin = it }, isDark, Modifier.weight(1f), KeyboardType.Number)
                        }
                        SupplierField("النظام الجبائي", taxRegime, { taxRegime = it }, isDark)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) { Text("الخضوع لـ TVA", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)); Text("يُحدد حسب وضع المورد والمعاملة الضريبية", fontSize = 10.sp, color = AppTheme.subText(isDark)) }
                            Switch(checked = tva, onCheckedChange = { tva = it })
                        }
                    }
                    SupplierFormSection("العنوان ووسائل الاتصال", Icons.Default.ContactPhone, isDark) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SupplierField("الهاتف الرئيسي", phone, { phone = it }, isDark, Modifier.weight(1f), KeyboardType.Phone)
                            SupplierField("هاتف إضافي", secondPhone, { secondPhone = it }, isDark, Modifier.weight(1f), KeyboardType.Phone)
                        }
                        SupplierField("البريد الإلكتروني", email, { email = it }, isDark, keyboardType = KeyboardType.Email)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SupplierField("الولاية", wilaya, { wilaya = it }, isDark, Modifier.weight(1f))
                            SupplierField("البلدية", commune, { commune = it }, isDark, Modifier.weight(1f))
                        }
                        SupplierField("العنوان التفصيلي", address, { address = it }, isDark)
                        SupplierField("الرمز البريدي", postalCode, { postalCode = it }, isDark, keyboardType = KeyboardType.Number)
                    }
                    SupplierFormSection("شروط التعامل والدفع", Icons.Default.Payments, isDark) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SupplierField("أجل الدفع بالأيام", paymentDays, { paymentDays = it }, isDark, Modifier.weight(1f), KeyboardType.Number)
                            SupplierField("الحد الائتماني بالدج", creditLimit, { creditLimit = it }, isDark, Modifier.weight(1f), KeyboardType.Decimal)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SupplierField("البنك", bank, { bank = it }, isDark, Modifier.weight(1f))
                            SupplierField("RIB", rib, { rib = it }, isDark, Modifier.weight(1f), KeyboardType.Number)
                        }
                    }
                    SupplierFormSection("جهة الاتصال والملاحظات", Icons.AutoMirrored.Filled.Notes, isDark) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SupplierField("اسم المسؤول", contact, { contact = it }, isDark, Modifier.weight(1f))
                            SupplierField("الصفة", contactRole, { contactRole = it }, isDark, Modifier.weight(1f))
                        }
                        SupplierField("ملاحظات داخلية", notes, { notes = it }, isDark, minLines = 3)
                    }
                    if (error.isNotBlank()) Text(error, color = AppTheme.ColorDanger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)) { Text("إلغاء") }
                    Button(onClick = {
                        when {
                            name.isBlank() -> error = "اسم المورد أو التسمية الاجتماعية مطلوب."
                            nif.isNotBlank() && nif.filter(Char::isDigit).length < 5 -> error = "تحقق من رقم NIF المدخل."
                            email.isNotBlank() && !email.contains("@") -> error = "تحقق من البريد الإلكتروني."
                            else -> onSave(SupplierData(
                                id = supplier?.id ?: UUID.randomUUID().toString(), code = code.trim(), name = name.trim(), supplierType = type.trim(), legalForm = legalForm.trim(), activity = activity.trim(),
                                phone = phone.trim(), secondaryPhone = secondPhone.trim(), email = email.trim(), wilaya = wilaya.trim(), commune = commune.trim(), address = address.trim(), postalCode = postalCode.trim(),
                                commercialRegister = rc.trim(), nif = nif.trim(), nis = nis.trim(), nin = nin.trim(), taxRegime = taxRegime.trim(), subjectToTva = tva,
                                paymentTermDays = paymentDays.toIntOrNull()?.coerceAtLeast(0) ?: 0, creditLimit = creditLimit.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                bankName = bank.trim(), rib = rib.trim(), contactPerson = contact.trim(), contactRole = contactRole.trim(), notes = notes.trim(), records = supplier?.records ?: mutableListOf()
                            ))
                        }
                    }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.PremiumGold)) { Text("حفظ المورد", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun SupplierFormSection(title: String, icon: ImageVector, isDark: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), border = BorderStroke(1.dp, AppTheme.cardBorder(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusLarge), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = AppTheme.PremiumGold.copy(alpha = .12f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall), modifier = Modifier.size(34.dp)) { Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = AppTheme.PremiumGold, modifier = Modifier.size(18.dp)) } }
                Spacer(Modifier.width(10.dp)); Text(title, fontWeight = FontWeight.Black, color = AppTheme.text(isDark))
            }
            content()
        }
    }
}

@Composable
private fun SupplierField(label: String, value: String, onValueChange: (String) -> Unit, isDark: Boolean, modifier: Modifier = Modifier.fillMaxWidth(), keyboardType: KeyboardType = KeyboardType.Text, minLines: Int = 1) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) }, modifier = modifier, minLines = minLines,
        singleLine = minLines == 1, shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusSmall), keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = AppTheme.bg(isDark), unfocusedContainerColor = AppTheme.bg(isDark), focusedBorderColor = AppTheme.PremiumGold, unfocusedBorderColor = AppTheme.cardBorder(isDark), focusedTextColor = AppTheme.text(isDark), unfocusedTextColor = AppTheme.text(isDark), focusedLabelColor = AppTheme.PremiumGold, unfocusedLabelColor = AppTheme.subText(isDark))
    )
}

@Composable
fun SupplierLedgerDialog(supplier: SupplierData, isDark: Boolean, onDismiss: () -> Unit, onUpdate: (SupplierData) -> Unit) {
    var addPayment by remember { mutableStateOf(false) }
    var showRecordDialog by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(.96f).fillMaxHeight(.9f), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusXL), color = AppTheme.bg(isDark)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("حساب المورد", fontWeight = FontWeight.Black, fontSize = 20.sp); Text(supplier.name, color = AppTheme.subText(isDark), fontSize = 12.sp) }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "إغلاق") }
                }
                Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text("الرصيد المستحق", fontSize = 11.sp, color = AppTheme.subText(isDark)); Text(formatSupplierDzd(supplier.getNetDebt()), fontSize = 25.sp, fontWeight = FontWeight.Black, color = AppTheme.PremiumGold) }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { addPayment = false; showRecordDialog = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.PremiumGold)) { Text("فاتورة شراء") }
                    Button(onClick = { addPayment = true; showRecordDialog = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorSuccess)) { Text("تسديد دفعة") }
                }
                Spacer(Modifier.height(12.dp)); Text("سجل الحركات", fontWeight = FontWeight.Bold, color = AppTheme.text(isDark)); Spacer(Modifier.height(6.dp))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(supplier.records.asReversed(), key = { it.id }) { record ->
                        Card(colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)), shape = RoundedCornerShape(com.example.bookstoremanager.AppTheme.RadiusMedium)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (record.isPayment) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.ReceiptLong, null, tint = if (record.isPayment) AppTheme.ColorSuccess else AppTheme.PremiumGold)
                                Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text(record.title.ifBlank { if (record.isPayment) "تسديد دفعة" else "فاتورة شراء" }, fontWeight = FontWeight.Bold); Text(if (record.isPayment) "دفع للمورد" else "شراء/دين", fontSize = 10.sp, color = AppTheme.subText(isDark)) }
                                Text(formatSupplierDzd(record.amount), fontWeight = FontWeight.Black, color = if (record.isPayment) AppTheme.ColorSuccess else AppTheme.PremiumGold)
                            }
                        }
                    }
                }
            }
        }
    }
    if (showRecordDialog) {
        var amount by remember { mutableStateOf("") }
        var reference by remember { mutableStateOf("") }
        KaseboAlertDialog(onDismissRequest = { showRecordDialog = false }, title = { Text(if (addPayment) "تسجيل تسديد" else "تسجيل فاتورة شراء", fontWeight = FontWeight.Bold) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SupplierField("المبلغ بالدج *", amount, { amount = it }, isDark, keyboardType = KeyboardType.Decimal)
                SupplierField(if (addPayment) "طريقة الدفع / المرجع" else "رقم الفاتورة / المرجع", reference, { reference = it }, isDark)
            }
        }, confirmButton = { Button(onClick = { val value = amount.toDoubleOrNull() ?: 0.0; if (value > 0) { supplier.records.add(SupplierInvoiceData(title = reference, amount = value, isPayment = addPayment)); onUpdate(supplier); showRecordDialog = false } }, colors = ButtonDefaults.buttonColors(containerColor = if (addPayment) AppTheme.ColorSuccess else AppTheme.PremiumGold)) { Text("تأكيد") } }, dismissButton = { TextButton(onClick = { showRecordDialog = false }) { Text("إلغاء") } })
    }
}
