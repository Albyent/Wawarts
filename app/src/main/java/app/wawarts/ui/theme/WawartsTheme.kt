package app.wawarts.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.wawarts.R
import app.wawarts.domain.AccentPalette
import app.wawarts.domain.ThemeMode

const val NumericFontFeatures = "tnum, zero"

object WawartsRadius {
    val Pill = 999.dp
    val Hero = 24.dp
    val Card = 20.dp
    val Sheet = 24.dp
    val Button = 14.dp
    val Control = 12.dp
    val Chip = 10.dp
}

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

@Immutable
data class WawartsColors(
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
    val infoSoft: Color,
    val surfaceMuted: Color = if (isDark) Color(0xFF10151F) else Color(0xFFF8FAFC),
    val shadowAmbient: Color = if (isDark) Color.Black.copy(alpha = 0.28f) else Color(0x160F172A),
    val shadowSpot: Color = if (isDark) Color.Black.copy(alpha = 0.36f) else Color(0x220F172A)
)

val LocalWawartsColors = staticCompositionLocalOf {
    buildWawartsColors(isDark = true, palette = AccentPalette.EMERALD)
}

fun isDynamicColorSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Ensures bright user-picked swatch hues remain vibrant yet >= 4.5:1 legible as text in Light Mode.
 */
fun legibleColorOnSurface(raw: Color, isDark: Boolean): Color {
    return if (!isDark && raw.luminance() > 0.36f) {
        lerp(raw, Color(0xFF0F172A), 0.38f)
    } else {
        raw
    }
}

private fun buildWawartsColors(
    isDark: Boolean,
    palette: AccentPalette,
    dynamicAccent: Color? = null,
    dynamicOnAccent: Color? = null,
    dynamicCanvas: Color? = null,
    dynamicSurface: Color? = null,
    dynamicSurfaceElevated: Color? = null,
    dynamicSurfaceMuted: Color? = null,
    dynamicTextPrimary: Color? = null,
    dynamicTextSecondary: Color? = null,
    dynamicTextTertiary: Color? = null,
    dynamicBorder: Color? = null,
    dynamicBorderStrong: Color? = null
): WawartsColors {
    val accent = dynamicAccent ?: Color(if (isDark) palette.darkPrimaryHex else palette.lightPrimaryHex)
    val accentOn = dynamicOnAccent ?: if (isDark) {
        when (palette) {
            AccentPalette.AMBER -> Color(0xFF1A1102)
            AccentPalette.MONOCHROME, AccentPalette.TEAL, AccentPalette.INDIGO -> Color(0xFF0A0D13)
            AccentPalette.EMERALD, AccentPalette.DYNAMIC -> Color(0xFF05130F)
        }
    } else {
        Color.White
    }
    return if (isDark) {
        val canvas = dynamicCanvas ?: Color(0xFF0A0D13)
        val surface = dynamicSurface ?: Color(0xFF131924)
        val elevated = dynamicSurfaceElevated ?: Color(0xFF1C2433)
        val muted = dynamicSurfaceMuted ?: Color(0xFF10151F)
        WawartsColors(
            isDark = true,
            canvas = canvas,
            surfaceCard = surface,
            surfaceElevated = elevated,
            surfaceGlass = surface.copy(alpha = 0.97f),
            border = dynamicBorder ?: Color(0x09FFFFFF),
            borderTopGlow = dynamicTextPrimary?.copy(alpha = 0.08f) ?: Color(0x0DFFFFFF),
            borderStrong = dynamicBorderStrong ?: Color(0x16FFFFFF),
            textPrimary = dynamicTextPrimary ?: Color(0xFFF5F7FB),
            textSecondary = dynamicTextSecondary ?: Color(0xFF98A4B7),
            textTertiary = dynamicTextTertiary ?: Color(0xFF8694AB),
            accent = accent,
            accentOn = accentOn,
            accentSoft = accent.copy(alpha = 0.15f),
            positive = Color(0xFF2DD4A8),
            positiveSoft = Color(0xFF2DD4A8).copy(alpha = 0.14f),
            negative = Color(0xFFF87171),
            negativeSoft = Color(0xFFF87171).copy(alpha = 0.14f),
            warning = Color(0xFFFBBF24),
            warningSoft = Color(0xFFFBBF24).copy(alpha = 0.14f),
            info = Color(0xFF60A5FA),
            infoSoft = Color(0xFF60A5FA).copy(alpha = 0.14f),
            surfaceMuted = muted,
            shadowAmbient = Color.Black.copy(alpha = 0.28f),
            shadowSpot = Color.Black.copy(alpha = 0.36f)
        )
    } else {
        val canvas = dynamicCanvas ?: Color(0xFFF4F6FA)
        val surface = dynamicSurface ?: Color(0xFFFFFFFF)
        val elevated = dynamicSurfaceElevated ?: Color(0xFFEEF2F7)
        val muted = dynamicSurfaceMuted ?: Color(0xFFF8FAFC)
        WawartsColors(
            isDark = false,
            canvas = canvas,
            surfaceCard = surface,
            surfaceElevated = elevated,
            surfaceGlass = surface.copy(alpha = 0.98f),
            border = dynamicBorder ?: Color(0xFFE6ECF4),
            borderTopGlow = dynamicSurface ?: Color(0xFFFFFFFF),
            borderStrong = dynamicBorderStrong ?: Color(0xFFCFD9E6),
            textPrimary = dynamicTextPrimary ?: Color(0xFF0F172A),
            textSecondary = dynamicTextSecondary ?: Color(0xFF526075),
            textTertiary = dynamicTextTertiary ?: Color(0xFF5E6D82),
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
            infoSoft = Color(0xFF2563EB).copy(alpha = 0.10f),
            surfaceMuted = muted,
            shadowAmbient = Color(0x160F172A),
            shadowSpot = Color(0x220F172A)
        )
    }
}

private val WawartsTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = NumericFontFeatures
    ),
    displaySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = NumericFontFeatures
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
fun WawartsTheme(
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val context = LocalContext.current
    val useDynamic = accentPalette == AccentPalette.DYNAMIC && isDynamicColorSupported()
    val dynamicScheme = if (useDynamic) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }

    val wawartsColors = if (dynamicScheme != null) {
        val dynamicCanvas = dynamicScheme.background
        val dynamicSurface = dynamicScheme.surfaceContainerLow
        buildWawartsColors(
            isDark = isDark,
            palette = accentPalette,
            dynamicAccent = dynamicScheme.primary,
            dynamicOnAccent = dynamicScheme.onPrimary,
            dynamicCanvas = dynamicCanvas,
            dynamicSurface = dynamicSurface,
            dynamicSurfaceElevated = dynamicScheme.surfaceContainerHigh,
            dynamicSurfaceMuted = lerp(dynamicCanvas, dynamicSurface, 0.72f),
            dynamicTextPrimary = dynamicScheme.onSurface,
            dynamicTextSecondary = dynamicScheme.onSurfaceVariant,
            dynamicTextTertiary = dynamicScheme.onSurfaceVariant.copy(alpha = 0.78f),
            dynamicBorder = dynamicScheme.outlineVariant,
            dynamicBorderStrong = dynamicScheme.outline
        )
    } else {
        buildWawartsColors(isDark = isDark, palette = accentPalette)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
    }

    val m3Scheme = dynamicScheme ?: if (isDark) {
        darkColorScheme(
            primary = wawartsColors.accent,
            onPrimary = wawartsColors.accentOn,
            secondary = wawartsColors.info,
            background = wawartsColors.canvas,
            onBackground = wawartsColors.textPrimary,
            surface = wawartsColors.surfaceCard,
            onSurface = wawartsColors.textPrimary,
            surfaceVariant = wawartsColors.surfaceElevated,
            onSurfaceVariant = wawartsColors.textSecondary,
            outline = wawartsColors.border,
            error = wawartsColors.negative
        )
    } else {
        lightColorScheme(
            primary = wawartsColors.accent,
            onPrimary = wawartsColors.accentOn,
            secondary = wawartsColors.info,
            background = wawartsColors.canvas,
            onBackground = wawartsColors.textPrimary,
            surface = wawartsColors.surfaceCard,
            onSurface = wawartsColors.textPrimary,
            surfaceVariant = wawartsColors.surfaceElevated,
            onSurfaceVariant = wawartsColors.textSecondary,
            outline = wawartsColors.border,
            error = wawartsColors.negative
        )
    }

    CompositionLocalProvider(LocalWawartsColors provides wawartsColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = WawartsTypography,
            content = content
        )
    }
}

object WawartsThemeTokens {
    val colors: WawartsColors
        @Composable get() = LocalWawartsColors.current
}
