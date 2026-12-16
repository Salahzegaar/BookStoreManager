package com.example.bookstoremanager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bookstoremanager.AppTheme

@Composable
fun KaseboDialogSection(
    title: String,
    isDark: Boolean,
    subtitle: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AppTheme.inputBg(isDark).copy(alpha = if (isDark) 0.72f else 0.86f),
        shape = RoundedCornerShape(AppTheme.RadiusMedium),
        border = BorderStroke(1.dp, AppTheme.cardBorder(isDark).copy(alpha = 0.72f))
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                if (icon != null) {
                    Surface(
                        color = AppTheme.PremiumGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(AppTheme.RadiusSmall),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, null, tint = AppTheme.PremiumGold, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 13.sp, fontWeight = FontWeight.Black, color = AppTheme.text(isDark))
                    if (!subtitle.isNullOrBlank()) {
                        Text(subtitle, fontSize = 10.sp, color = AppTheme.subText(isDark))
                    }
                }
            }
            content()
        }
    }
}

