package com.example.bookstoremanager.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bookstoremanager.AppTheme
import com.example.bookstoremanager.data.PinStore

@Composable
fun PinSettingsScreen(isDark: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(PinStore.isEnabled(context)) }
    var showSetDialog by remember { mutableStateOf(false) }
    var showDisableDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = AppTheme.text(isDark))
            }
            Text("قفل التطبيق (PIN)", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = AppTheme.card(isDark)),
            shape = RoundedCornerShape(AppTheme.RadiusMedium),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (enabled) "القفل مفعّل" else "القفل غير مفعّل",
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) AppTheme.ColorSuccess else AppTheme.subText(isDark)
                )
                Text(
                    "يُطلب الرمز عند فتح التطبيق وبعد ${PinStore.AUTO_LOCK_MS / 1000} ثانية من تركه في الخلفية. " +
                        "بعد 5 محاولات خاطئة يُقفل مؤقتاً لمدة تتزايد. " +
                        "الرمز محفوظ مشفّراً على هذا الجهاز فقط ولا يُرفع إلى السحابة.",
                    fontSize = 13.sp,
                    color = AppTheme.subText(isDark)
                )
            }
        }

        Button(
            onClick = { showSetDialog = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = AppTheme.GoldPrimary)
        ) { Text(if (enabled) "تغيير الرمز" else "تفعيل القفل", color = Color.White, fontWeight = FontWeight.Bold) }

        if (enabled) {
            OutlinedButton(onClick = { showDisableDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text("إيقاف القفل", color = AppTheme.ColorDanger, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showSetDialog) {
        var pin by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSetDialog = false },
            title = { Text(if (enabled) "تغيير الرمز" else "تفعيل القفل", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("اختر رمزاً من ${PinStore.PIN_LENGTH} أرقام. تجنّب الأرقام المكررة أو المتسلسلة.", fontSize = 13.sp, color = AppTheme.subText(isDark))
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= PinStore.PIN_LENGTH && it.all { c -> c.isDigit() }) pin = it },
                        label = { Text("الرمز الجديد") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { if (it.length <= PinStore.PIN_LENGTH && it.all { c -> c.isDigit() }) confirm = it },
                        label = { Text("تأكيد الرمز") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = pin.length == PinStore.PIN_LENGTH && confirm.length == PinStore.PIN_LENGTH,
                    onClick = {
                        when {
                            pin != confirm -> Toast.makeText(context, "الرمزان غير متطابقين.", Toast.LENGTH_SHORT).show()
                            PinStore.isWeak(pin) -> Toast.makeText(context, "الرمز ضعيف جداً، اختر رمزاً غير متسلسل أو مكرر.", Toast.LENGTH_LONG).show()
                            PinStore.setPin(context, pin) -> {
                                enabled = true
                                showSetDialog = false
                                Toast.makeText(context, "تم حفظ الرمز وتفعيل القفل.", Toast.LENGTH_SHORT).show()
                            }
                            else -> Toast.makeText(context, "تعذّر حفظ الرمز.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.GoldPrimary)
                ) { Text("حفظ", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showSetDialog = false }) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
        )
    }

    if (showDisableDialog) {
        AlertDialog(
            onDismissRequest = { showDisableDialog = false },
            title = { Text("إيقاف القفل؟", fontWeight = FontWeight.Bold) },
            text = { Text("لن يُطلب رمز عند فتح التطبيق على هذا الجهاز.", fontSize = 13.sp, color = AppTheme.subText(isDark)) },
            confirmButton = {
                Button(
                    onClick = {
                        PinStore.disable(context)
                        enabled = false
                        showDisableDialog = false
                        Toast.makeText(context, "أُوقف القفل.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.ColorDanger)
                ) { Text("إيقاف", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showDisableDialog = false }) { Text("إلغاء", color = AppTheme.subText(isDark)) } }
        )
    }
}
