package app.dats.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.dats.domain.AccentPalette
import app.dats.domain.ThemeMode

@Immutable
data class DatsColors(
    val isDark: Boolean,
    val canvas: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentOn: Color,
    val accentSoft: Color,
    val positive: Color,
    val positiveSoft: Color,
    val negative: Color,
    val negativeSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val info: Color,
    val infoSoft: Color
)

val LocalDatsColors = staticCompositionLocalOf {
    buildDatsColors(isDark = true, palette = AccentPalette.EMERALD)
}

private fun buildDatsColors(isDark: Boolean, palette: AccentPalette): DatsColors {
    val accent = Color(if (isDark) palette.darkPrimaryHex else palette.lightPrimaryHex)
    val accentOn = if (isDark) {
        if (palette == AccentPalette.INDIGO) Color(0xFF0A0D14) else Color(0xFF061310)
    } else {
        Color.White
    }
    return if (isDark) {
        DatsColors(
            isDark = true,
            canvas = Color(0xFF090B0E),
            surfaceCard = Color(0xFF11151B),
            surfaceElevated = Color(0xFF181E27),
            border = Color(0xFF1F2631),
            borderStrong = Color(0xFF2D3746),
            textPrimary = Color(0xFFF3F5F8),
            textSecondary = Color(0xFF8E99A8),
            textTertiary = Color(0xFF5D6878),
            accent = accent,
            accentOn = accentOn,
            accentSoft = accent.copy(alpha = 0.14f),
            positive = Color(0xFF2DD4A8),
            positiveSoft = Color(0xFF2DD4A8).copy(alpha = 0.14f),
            negative = Color(0xFFF87171),
            negativeSoft = Color(0xFFF87171).copy(alpha = 0.14f),
            warning = Color(0xFFFBBF24),
            warningSoft = Color(0xFFFBBF24).copy(alpha = 0.14f),
            info = Color(0xFF60A5FA),
            infoSoft = Color(0xFF60A5FA).copy(alpha = 0.14f)
        )
    } else {
        DatsColors(
            isDark = false,
            canvas = Color(0xFFF6F7F9),
            surfaceCard = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFEEF1F6),
            border = Color(0xFFE4E8EF),
            borderStrong = Color(0xFFCBD4E1),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF526075),
            textTertiary = Color(0xFF8A96A8),
            accent = accent,
            accentOn = accentOn,
            accentSoft = accent.copy(alpha = 0.12f),
            positive = Color(0xFF0D9473),
            positiveSoft = Color(0xFF0D9473).copy(alpha = 0.12f),
            negative = Color(0xFFDC2626),
            negativeSoft = Color(0xFFDC2626).copy(alpha = 0.11f),
            warning = Color(0xFFD97706),
            warningSoft = Color(0xFFD97706).copy(alpha = 0.12f),
            info = Color(0xFF2563EB),
            infoSoft = Color(0xFF2563EB).copy(alpha = 0.11f)
        )
    }
}

private val DatsTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun DatsTheme(
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val datsColors = buildDatsColors(isDark = isDark, palette = accentPalette)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    val m3Scheme = if (isDark) {
        darkColorScheme(
            primary = datsColors.accent,
            onPrimary = datsColors.accentOn,
            secondary = datsColors.info,
            background = datsColors.canvas,
            onBackground = datsColors.textPrimary,
            surface = datsColors.surfaceCard,
            onSurface = datsColors.textPrimary,
            surfaceVariant = datsColors.surfaceElevated,
            onSurfaceVariant = datsColors.textSecondary,
            outline = datsColors.border,
            error = datsColors.negative
        )
    } else {
        lightColorScheme(
            primary = datsColors.accent,
            onPrimary = datsColors.accentOn,
            secondary = datsColors.info,
            background = datsColors.canvas,
            onBackground = datsColors.textPrimary,
            surface = datsColors.surfaceCard,
            onSurface = datsColors.textPrimary,
            surfaceVariant = datsColors.surfaceElevated,
            onSurfaceVariant = datsColors.textSecondary,
            outline = datsColors.border,
            error = datsColors.negative
        )
    }

    CompositionLocalProvider(LocalDatsColors provides datsColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = DatsTypography,
            content = content
        )
    }
}

object DatsThemeTokens {
    val colors: DatsColors
        @Composable get() = LocalDatsColors.current
}
