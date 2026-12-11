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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.dats.R
import app.dats.domain.AccentPalette
import app.dats.domain.ThemeMode

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

@Immutable
data class DatsColors(
    val isDark: Boolean,
    val canvas: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val surfaceGlass: Color,
    val border: Color,
    val borderTopGlow: Color,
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
        if (palette == AccentPalette.INDIGO) Color(0xFF090C14) else Color(0xFF05130F)
    } else {
        Color.White
    }
    return if (isDark) {
        DatsColors(
            isDark = true,
            canvas = Color(0xFF090C11),
            surfaceCard = Color(0xFF121720),
            surfaceElevated = Color(0xFF1A212E),
            surfaceGlass = Color(0xF0151B26),
            border = Color(0x12FFFFFF),
            borderTopGlow = Color(0x22FFFFFF),
            borderStrong = Color(0x29FFFFFF),
            textPrimary = Color(0xFFF4F6FA),
            textSecondary = Color(0xFF939FB1),
            textTertiary = Color(0xFF606D82),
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
            canvas = Color(0xFFF3F5F9),
            surfaceCard = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFF0F3F8),
            surfaceGlass = Color(0xF7FFFFFF),
            border = Color(0xFFE7ECF3),
            borderTopGlow = Color(0xFFFFFFFF),
            borderStrong = Color(0xFFD0D9E6),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF556378),
            textTertiary = Color(0xFF8A97AB),
            accent = accent,
            accentOn = accentOn,
            accentSoft = accent.copy(alpha = 0.12f),
            positive = Color(0xFF0D9473),
            positiveSoft = Color(0xFF0D9473).copy(alpha = 0.11f),
            negative = Color(0xFFDC2626),
            negativeSoft = Color(0xFFDC2626).copy(alpha = 0.10f),
            warning = Color(0xFFD97706),
            warningSoft = Color(0xFFD97706).copy(alpha = 0.11f),
            info = Color(0xFF2563EB),
            infoSoft = Color(0xFF2563EB).copy(alpha = 0.10f)
        )
    }
}

private val DatsTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.15).sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.35.sp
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
