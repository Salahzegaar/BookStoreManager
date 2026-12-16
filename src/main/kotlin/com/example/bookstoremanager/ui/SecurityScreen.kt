package com.example.bookstoremanager.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bookstoremanager.AppTheme
import com.example.bookstoremanager.data.PinResult
import com.example.bookstoremanager.data.PinStore
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PinLockScreen(isDark: Boolean, onUnlock: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enteredPin by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var attemptsLeft by remember { mutableStateOf(-1) }
    var lockedUntil by remember { mutableStateOf(PinStore.lockedUntil(context)) }
    var remainingSec by remember { mutableStateOf(0L) }
    var showForgot by remember { mutableStateOf(false) }
    var accountPassword by remember { mutableStateOf("") }
    var resetting by remember { mutableStateOf(false) }

    // Live countdown while the keypad is locked out.
    LaunchedEffect(lockedUntil) {
        while (true) {
            val left = (lockedUntil - System.currentTimeMillis() + 999L) / 1000L
            remainingSec = if (left > 0L) left else 0L
            if (left <= 0L) break
            delay(500)
        }
    }

    val isLockedOut = remainingSec > 0L
    val statusText = when {
        isLockedOut -> "محاولات خاطئة كثيرة. حاول بعد ${remainingSec / 60}:${(remainingSec % 60).toString().padStart(2, '0')}"
        isError && attemptsLeft in 1..4 -> "رمز خاطئ، تبقّى $attemptsLeft محاولات قبل القفل المؤقت"
        isError -> "رمز خاطئ، حاول مجدداً"
        else -> "الرجاء إدخال الرمز السري"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.bg(isDark))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Lock, contentDescription = "قفل", tint = AppTheme.GoldPrimary, modifier = Modifier.size(64.dp))
        Spacer(modifier = Modifier.height(16.dp))
        Text("كاسبو مقفل", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
        Text(
            statusText,
            fontSize = 14.sp,
            color = if (isError || isLockedOut) AppTheme.ColorDanger else AppTheme.subText(isDark)
        )

        Spacer(modifier = Modifier.height(32.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (i in 0 until PinStore.PIN_LENGTH) {
                val isFilled = i < enteredPin.length
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(
                            color = if (isError) AppTheme.ColorDanger else if (isFilled) AppTheme.GoldPrimary else AppTheme.inputBg(isDark),
                            shape = CircleShape
                        )
                )
            }
        }

        Spacer(modifier = Modifier.height(40.dp))

        val buttons = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "⌫")
        )

        for (row in buttons) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(bottom = 20.dp)) {
                for (btn in row) {
                    if (btn.isEmpty()) {
                        Spacer(modifier = Modifier.size(72.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .background(AppTheme.card(isDark), CircleShape)
                                .clickable(enabled = !busy && !isLockedOut) {
                                    if (btn == "⌫") {
                                        if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                    } else if (enteredPin.length < PinStore.PIN_LENGTH) {
                                        enteredPin += btn
                                        if (enteredPin.length == PinStore.PIN_LENGTH) {
                                            val attempt = enteredPin
                                            scope.launch {
                                                busy = true
                                                // PBKDF2 is deliberately slow: keep it off the UI thread.
                                                val result = withContext(Dispatchers.Default) { PinStore.verify(context, attempt) }
                                                busy = false
                                                when (result) {
                                                    is PinResult.Success -> onUnlock()
                                                    is PinResult.Wrong -> {
                                                        attemptsLeft = result.attemptsLeftBeforeLock
                                                        isError = true
                                                        delay(400)
                                                        enteredPin = ""
                                                        isError = false
                                                    }
                                                    is PinResult.Locked -> {
                                                        lockedUntil = result.untilMillis
                                                        enteredPin = ""
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = btn,
                                fontSize = if (btn == "⌫") 24.sp else 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (btn == "⌫") AppTheme.ColorDanger else AppTheme.text(isDark)
                            )
                        }
                    }
                }
            }
        }

        TextButton(onClick = { showForgot = true }) {
            Text("نسيت الرمز؟", color = AppTheme.subText(isDark), fontSize = 14.sp)
        }
    }

    if (showForgot) {
        AlertDialog(
            onDismissRequest = { if (!resetting) showForgot = false },
            title = { Text("إلغاء القفل", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("أدخل كلمة مرور حسابك لإلغاء قفل الرمز على هذا الجهاز (يتطلب اتصالاً بالإنترنت).", fontSize = 13.sp, color = AppTheme.subText(isDark))
                    OutlinedTextField(
                        value = accountPassword,
                        onValueChange = { accountPassword = it },
                        label = { Text("كلمة المرور") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !resetting && accountPassword.isNotEmpty(),
                    onClick = {
                        val user = FirebaseAuth.getInstance().currentUser
                        val email = user?.email
                        if (user == null || email.isNullOrBlank()) {
                            Toast.makeText(context, "انتهت الجلسة، سجّل الدخول مرة أخرى.", Toast.LENGTH_LONG).show()
                            return@Button
                        }
                        resetting = true
                        user.reauthenticate(EmailAuthProvider.getCredential(email, accountPassword))
                            .addOnSuccessListener {
                                resetting = false
                                accountPassword = ""
                                showForgot = false
                                PinStore.disable(context)
                                Toast.makeText(context, "أُلغي القفل. يمكنك تفعيله من الإعدادات.", Toast.LENGTH_LONG).show()
                                onUnlock()
                            }
                            .addOnFailureListener {
                                resetting = false
                                Toast.makeText(context, "كلمة المرور غير صحيحة أو لا يوجد اتصال.", Toast.LENGTH_LONG).show()
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppTheme.GoldPrimary)
                ) { Text("تأكيد", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { if (!resetting) showForgot = false }) { Text("إلغاء", color = AppTheme.subText(isDark)) }
            }
        )
    }
}
