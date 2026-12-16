@file:Suppress("DEPRECATION")
package com.example.bookstoremanager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bookstoremanager.AppTheme
import com.example.bookstoremanager.KaseboListCard
import com.example.bookstoremanager.KaseboPageHeader
import com.example.bookstoremanager.KaseboSectionHeader
import com.example.bookstoremanager.data.*

@Composable
fun ReportsTab(
    inventoryManager: InventoryManager,
    suppliersManager: SuppliersManager,
    employeesManager: EmployeesManager,
    isDark: Boolean,
    onBack: () -> Unit
) {
    var currentReportScreen by remember { mutableStateOf("menu") }

    when (currentReportScreen) {
        "menu" -> ReportsMenuScreen(isDark, onBack = onBack, onNavigate = { currentReportScreen = it })

        // 💰 التقارير المالية
        "analytics" -> AdvancedAnalyticsScreen(inventoryManager, isDark, onBack = { currentReportScreen = "menu" })
        "taxes" -> TaxesReportScreen(inventoryManager, isDark, onBack = { currentReportScreen = "menu" })

        // 📦 تقارير المخزون
        "products_list" -> ProductsListReportScreen(inventoryManager, isDark, onBack = { currentReportScreen = "menu" })
        "stock_movement" -> StockMovementReportScreen(inventoryManager, isDark, onBack = { currentReportScreen = "menu" })
        "audit" -> AuditReportScreen(inventoryManager, isDark, onBack = { currentReportScreen = "menu" })
        "stagnant_products" -> StagnantProductsReportScreen(inventoryManager, isDark, onBack = { currentReportScreen = "menu" })
        "stock_alerts" -> StockAlertsReportScreen(inventoryManager, isDark, onBack = { currentReportScreen = "menu" })
        "export" -> ReportsExportScreen(inventoryManager, isDark, onBack = { currentReportScreen = "menu" })

        // 👥 تقارير الديون
        "customer_debts" -> CustomerDebtsReportScreen(inventoryManager, isDark, onBack = { currentReportScreen = "menu" })
        "supplier_debts" -> SupplierDebtsReportScreen(isDark, onBack = { currentReportScreen = "menu" })

        else -> GenericEmptyReportScreen("قيد التطوير", Icons.Default.Build, AppTheme.GoldPrimary, isDark, onBack = { currentReportScreen = "menu" })
    }
}

@Composable
fun ReportsMenuScreen(isDark: Boolean, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.bg(isDark))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(AppTheme.SectionGap)
    ) {
        KaseboPageHeader(
            title = "التقارير",
            subtitle = "التقارير المالية والمخزون والديون والجباية والتصدير",
            isDark = isDark,
            onBack = onBack,
            icon = Icons.Default.Article
        )

        KaseboListCard("التحليل المالي والأرباح", "الأرباح والمبيعات والمصروفات", isDark, Icons.Default.TrendingUp, AppTheme.ColorDanger, onClick = { onNavigate("analytics") }, trailing = { ReportArrow(isDark) })
        KaseboListCard("قائمة المنتجات في المخزون", "عرض المنتجات والكميات", isDark, Icons.Default.Inventory2, AppTheme.AccentSky, onClick = { onNavigate("products_list") }, trailing = { ReportArrow(isDark) })
        KaseboListCard("وضعية ديون العملاء", "الأرصدة والمبالغ المستحقة", isDark, Icons.Default.Group, AppTheme.AccentSky, onClick = { onNavigate("customer_debts") }, trailing = { ReportArrow(isDark) })
        KaseboListCard("وضعية ديون الموردين", "الأرصدة والمبالغ المستحقة للموردين", isDark, Icons.Default.LocalShipping, AppTheme.PremiumGold, onClick = { onNavigate("supplier_debts") }, trailing = { ReportArrow(isDark) })
        KaseboListCard("حركة المخزون", "الدخول والخروج والتعديلات", isDark, Icons.Default.SyncAlt, AppTheme.PremiumGold, onClick = { onNavigate("stock_movement") }, trailing = { ReportArrow(isDark) })
        KaseboListCard("الجرد", "مراجعة وتصحيح وضعية المخزون", isDark, Icons.Default.FactCheck, AppTheme.ColorSuccess, onClick = { onNavigate("audit") }, trailing = { ReportArrow(isDark) })
        KaseboListCard("الجباية", "المعطيات الضريبية والتقديرات", isDark, Icons.Default.AccountBalance, AppTheme.AccentSky, onClick = { onNavigate("taxes") }, trailing = { ReportArrow(isDark) })
        KaseboListCard("تصدير ومشاركة التقارير", "تصدير التقارير وحفظها ومشاركتها", isDark, Icons.Default.Share, AppTheme.ColorSuccess, onClick = { onNavigate("export") }, trailing = { ReportArrow(isDark) })

        KaseboSectionHeader("التنبيهات", "متابعة المنتجات الراكدة وحالة المخزون", Icons.Default.Notifications, isDark)
        KaseboListCard("المنتجات الراكدة", "منتجات لم تتحرك خلال الفترة", isDark, Icons.Default.Inventory, AppTheme.PremiumGold, onClick = { onNavigate("stagnant_products") }, trailing = { ReportArrow(isDark) })
        KaseboListCard("تنبيه المخزون", "المنتجات منخفضة الكمية", isDark, Icons.Default.Warning, AppTheme.Warning, onClick = { onNavigate("stock_alerts") }, trailing = { ReportArrow(isDark) })

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ReportArrow(isDark: Boolean) {
    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "فتح", tint = AppTheme.subText(isDark), modifier = Modifier.size(20.dp))
}

@Composable
fun GenericEmptyReportScreen(title: String, icon: ImageVector, color: Color, isDark: Boolean, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.bg(isDark)).padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "عودة", tint = AppTheme.text(isDark)) }
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AppTheme.text(isDark))
        }
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(color = color.copy(alpha = 0.1f), shape = CircleShape, modifier = Modifier.size(100.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = color, modifier = Modifier.size(50.dp)) }
                }
                Text("لا توجد بيانات حالياً", color = AppTheme.text(isDark), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White)) { Text("العودة للقائمة") }
            }
        }
    }
}
