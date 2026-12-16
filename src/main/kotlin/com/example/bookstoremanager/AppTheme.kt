package com.example.bookstoremanager

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color

/** Kasebo unified visual system. All screens/dialogs/menus consume these tokens through MaterialTheme. */
enum class SemanticContainer { Info, Danger, Success, Warning, Premium, Rose, Neutral }

object AppTheme {
    // Unified spacing/radius tokens. UI screens should consume these instead of
    // introducing one-off dimensions, keeping the visual language consistent.
    val RadiusMicro = 8.dp
    val RadiusSmall = 12.dp
    val RadiusMedium = 16.dp
    val RadiusLarge = 20.dp
    val RadiusXL = 24.dp
    val FieldHeight = 56.dp
    val ButtonHeight = 52.dp
    val CardPadding = 16.dp
    val ListCardPadding = 14.dp
    val SectionGap = 12.dp
    val ContentGap = 10.dp
    val ItemGap = 8.dp
    val CompactGap = 6.dp
    val IconBoxSmall = 34.dp
    val IconBoxMedium = 42.dp
    val IconSmall = 18.dp
    val IconMedium = 20.dp
    val IconLarge = 22.dp
    val NavigationIndicatorHeight = 3.5.dp
    val NavigationIndicatorRadius = 4.dp
    val PosHeaderRadius = 24.dp

    val PremiumGold = Color(0xFF6366F1)
    val PremiumGoldDark = Color(0xFF4338CA)
    val PremiumGoldLight = Color(0xFF38BDF8)
    val GoldGradient = Brush.horizontalGradient(listOf(PremiumGoldLight, PremiumGoldDark))
    val GoldPrimary = PremiumGold
    val GoldPrimaryText = Color.White
    val ColorDanger = Color(0xFFDC3C5A)
    val ColorSuccess = Color(0xFF0F9D86)
    val AccentTeal = ColorSuccess
    val AccentSky = Color(0xFF38BDF8)
    val Warning = Color(0xFFF59E0B)

    // Semantic container colors shared by summary cards, status chips and alerts.
    val InfoContainerLight = Color(0xFFEFF6FF)
    val DangerContainerLight = Color(0xFFFEF2F2)
    val SuccessContainerLight = Color(0xFFECFDF5)
    val WarningContainerLight = Color(0xFFFFFBEB)
    val PremiumContainerLight = Color(0xFFF5F3FF)
    val RoseContainerLight = Color(0xFFFFF1F2)
    val NeutralContainerLight = Color(0xFFF1F5F9)
    val DarkSurface = Color(0xFF1E293B)
    val DarkOutline = Color(0xFF334155)
    val LightOutline = Color(0xFFE2E8F0)
    val InfoCyan = Color(0xFF06B6D4)
    val PrimaryContainerDark = Color(0xFF312E81)
    val OnPrimaryContainerDark = Color(0xFFE0E7FF)
    val PrimaryContainerLight = Color(0xFFE0E7FF)
    val OnPrimaryContainerLight = Color(0xFF312E81)
    val OutlineDark = Color(0xFF475569)
    val OutlineLight = Color(0xFFCBD5E1)
    val ReceiptBackground = Color(0xFFFDFDFD)
    val ReceiptBorder = Color(0xFFE5E7EB)

    fun semanticContainer(kind: SemanticContainer) = when (kind) {
        SemanticContainer.Info -> InfoContainerLight
        SemanticContainer.Danger -> DangerContainerLight
        SemanticContainer.Success -> SuccessContainerLight
        SemanticContainer.Warning -> WarningContainerLight
        SemanticContainer.Premium -> PremiumContainerLight
        SemanticContainer.Rose -> RoseContainerLight
        SemanticContainer.Neutral -> NeutralContainerLight
    }

    fun bg(isDark: Boolean) = if (isDark) Color(0xFF090E1A) else Color(0xFFF4F6FB)
    fun card(isDark: Boolean) = if (isDark) Color(0xFF111827) else Color.White
    fun inputBg(isDark: Boolean) = if (isDark) Color(0xFF182235) else Color(0xFFF8FAFC)
    fun text(isDark: Boolean) = if (isDark) Color(0xFFF8FAFC) else Color(0xFF111827)
    fun subText(isDark: Boolean) = if (isDark) Color(0xFFA8B3C7) else Color(0xFF64748B)
    fun cardBorder(isDark: Boolean) = if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
}
