@file:Suppress("DEPRECATION")
package com.example.bookstoremanager.ui

import com.example.bookstoremanager.AppTheme

import com.example.bookstoremanager.*
import com.example.bookstoremanager.data.*
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.coroutines.resume
import androidx.activity.compose.BackHandler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// مساعد فحص دور المستخدم الحالي

@Composable
fun MerchantSpotlightNavBar(
    selectedTab: Int,
    isDark: Boolean = false,
    badges: List<Int> = emptyList(),
    onTabSelected: (Int) -> Unit
) {
    val navBarBg = AppTheme.card(isDark)
    val navBarBorder = AppTheme.cardBorder(isDark)
    val activeGlowColor = AppTheme.GoldPrimary
    val tabs = listOf(
        "الرئيسية" to Icons.Default.Home,
        "المخزون" to Icons.AutoMirrored.Filled.List,
        "العملاء" to Icons.Default.Person,
        "المزيد" to Icons.Default.Menu
    )

    Box(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Surface(color = navBarBg, shape = RoundedCornerShape(AppTheme.RadiusXL), shadowElevation = 14.dp, border = BorderStroke(1.dp, navBarBorder), modifier = Modifier.fillMaxWidth().height(76.dp)) {
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEachIndexed { index, (label, icon) ->
                    MerchantSpotlightNavItem(
                        modifier = Modifier.weight(1f),
                        icon = icon,
                        label = label,
                        isSelected = selectedTab == index,
                        badgeCount = badges.getOrElse(index) { 0 },
                        isDotBadge = index == tabs.lastIndex,
                        activeColor = activeGlowColor,
                        isDark = isDark
                    ) { onTabSelected(index) }
                }
            }
        }
    }
}

@Composable
fun MerchantSpotlightNavItem(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    badgeCount: Int,
    isDotBadge: Boolean,
    activeColor: Color,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val alpha by animateFloatAsState(targetValue = if (isSelected) 1f else 0f, animationSpec = tween(280), label = "glowAlpha")
    val unselectedColor = AppTheme.subText(isDark)
    val contentColor by animateColorAsState(targetValue = if (isSelected) activeColor else unselectedColor, animationSpec = tween(280), label = "contentColor")

    Box(modifier = modifier.fillMaxHeight().clickable { onClick() }, contentAlignment = Alignment.TopCenter) {
        if (alpha > 0f) {
            Box(modifier = Modifier.width(AppTheme.IconBoxSmall).height(AppTheme.NavigationIndicatorHeight).clip(RoundedCornerShape(bottomStart = AppTheme.NavigationIndicatorRadius, bottomEnd = AppTheme.NavigationIndicatorRadius)).background(activeColor))
            Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(colors = listOf(activeColor.copy(alpha = 0.18f * alpha), activeColor.copy(alpha = 0.03f * alpha), Color.Transparent))))
        }
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            BadgedBox(badge = {
                if (badgeCount > 0) {
                    if (isDotBadge) {
                        Badge(containerColor = AppTheme.PremiumGold)
                    } else {
                        Badge(containerColor = AppTheme.ColorDanger) {
                            Text(if (badgeCount > 99) "99+" else badgeCount.toString(), color = Color.White, fontSize = 10.sp)
                        }
                    }
                }
            }) {
                Icon(imageVector = icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(label, color = contentColor, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
        }
    }
}
