package app.wawarts.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.MoneyFormatter
import app.wawarts.ui.theme.WawartsThemeTokens
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * In-app miniature vector of the Wawarts Bifold Wallet brand mark.
 * Automatically adapts its peeking banknote to the user's chosen accent color.
 */
@Composable
fun WawartsBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 30.dp
) {
    val colors = WawartsThemeTokens.colors
    val walletBody = if (colors.isDark) Color(0xFF2D3849) else Color(0xFF1E293B)
    val walletFlap = if (colors.isDark) Color(0xFF212A37) else Color(0xFF0F172A)
    val claspBg = if (colors.isDark) Color(0xFF141A24) else Color(0xFF090D14)
    val claspStrap = if (colors.isDark) Color(0xFF404E66) else Color(0xFF334155)
    val accent = colors.accent

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Peeking banknote
        val bill = Path().apply {
            moveTo(w * 0.24f, h * 0.34f)
            lineTo(w * 0.77f, h * 0.14f)
            lineTo(w * 0.85f, h * 0.36f)
            lineTo(w * 0.24f, h * 0.36f)
            close()
        }
        drawPath(bill, color = accent)

        // Subtle back flap
        drawRoundRect(
            color = walletFlap,
            topLeft = Offset(w * 0.08f, h * 0.25f),
            size = Size(w * 0.78f, h * 0.25f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
        )

        // Main rounded bifold body
        drawRoundRect(
            color = walletBody,
            topLeft = Offset(w * 0.08f, h * 0.34f),
            size = Size(w * 0.84f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
        )

        // Clasp recess
        drawRoundRect(
            color = claspBg,
            topLeft = Offset(w * 0.57f, h * 0.50f),
            size = Size(w * 0.36f, h * 0.24f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )

        // Raised strap
        drawRoundRect(
            color = claspStrap,
            topLeft = Offset(w * 0.61f, h * 0.535f),
            size = Size(w * 0.35f, h * 0.17f),
            cornerRadius = CornerRadius(w * 0.085f, w * 0.085f)
        )

        // Clasp dot
        drawCircle(
            color = Color(0xFFF4F6FA),
            radius = w * 0.048f,
            center = Offset(w * 0.71f, h * 0.62f)
        )
    }
}

@Composable
fun WawartsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = WawartsThemeTokens.colors.surfaceCard,
    borderColor: Color = WawartsThemeTokens.colors.border,
    cornerRadius: Dp = 20.dp,
    padding: PaddingValues = PaddingValues(18.dp),
    luminousHero: Boolean = false,
    accentGlowColor: Color = WawartsThemeTokens.colors.accent,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardPressScale"
    )

    // Light mode uses crisp borderless cards with ultra-soft diffused elevation;
    // Dark mode uses calm tonal surfaces with understated hairline borders (no glaring white rims).
    val borderStroke: BorderStroke? = if (colors.isDark) {
        if (luminousHero) {
            BorderStroke(
                0.75.dp,
                Brush.verticalGradient(
                    colors = listOf(
                        accentGlowColor.copy(alpha = 0.18f),
                        colors.border
                    )
                )
            )
        } else {
            BorderStroke(0.75.dp, borderColor)
        }
    } else if (borderColor != colors.border) {
        BorderStroke(1.dp, borderColor)
    } else {
        null
    }

    val lightShadowMod = if (!colors.isDark) {
        Modifier.shadow(
            elevation = if (luminousHero) 12.dp else 6.dp,
            shape = shape,
            ambientColor = Color(0x160F172A),
            spotColor = Color(0x1A0F172A)
        )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(lightShadowMod)
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = containerColor,
        border = borderStroke,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (luminousHero) {
                        Modifier.drawBehind {
                            val auraAlpha = if (colors.isDark) 0.08f else 0.05f
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        accentGlowColor.copy(alpha = auraAlpha),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.90f, size.height * 0.06f),
                                    radius = size.width * 0.78f
                                )
                            )
                            if (colors.isDark) {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            colors.info.copy(alpha = 0.05f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.1f, size.height * 0.95f),
                                        radius = size.width * 0.65f
                                    )
                                )
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(padding),
            content = content
        )
    }
}

@Composable
fun HeroAmountText(
    amountMinor: Long,
    symbol: String,
    hide: Boolean,
    modifier: Modifier = Modifier,
    color: Color = WawartsThemeTokens.colors.textPrimary,
    mainSize: TextUnit = 38.sp,
    showPlus: Boolean = false
) {
    val colors = WawartsThemeTokens.colors
    if (hide) {
        Text(
            text = "$symbol•••••",
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = mainSize,
                fontFeatureSettings = "tnum"
            ),
            color = color,
            modifier = modifier,
            maxLines = 1
        )
        return
    }

    val neg = amountMinor < 0L
    val absMinor = abs(amountMinor)
    val whole = absMinor / 100L
    val cents = absMinor % 100L
    val wholeFmt = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US)).format(whole)
    val centsFmt = String.format(Locale.US, ".%02d", cents)
    val sign = when {
        neg -> "−"
        showPlus && amountMinor > 0L -> "+"
        else -> ""
    }

    val annotated = buildAnnotatedString {
        if (sign.isNotEmpty()) {
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.Medium, fontSize = mainSize * 0.68f)) {
                append(sign)
            }
        }
        withStyle(SpanStyle(color = colors.textSecondary, fontWeight = FontWeight.Medium, fontSize = mainSize * 0.56f)) {
            append(symbol)
        }
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold, fontSize = mainSize)) {
            append(wholeFmt)
        }
        withStyle(SpanStyle(color = colors.textTertiary, fontWeight = FontWeight.Medium, fontSize = mainSize * 0.50f)) {
            append(centsFmt)
        }
    }

    Text(
        text = annotated,
        style = MaterialTheme.typography.displayLarge.copy(
            fontSize = mainSize,
            lineHeight = mainSize * 1.1f,
            fontFeatureSettings = "tnum"
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun TabularMoneyText(
    amountMinor: Long,
    symbol: String,
    hide: Boolean,
    modifier: Modifier = Modifier,
    color: Color = WawartsThemeTokens.colors.textPrimary,
    fontSize: TextUnit = 15.sp,
    fontWeight: FontWeight = FontWeight.SemiBold,
    showPlus: Boolean = false,
    showDecimalsIfZero: Boolean = true
) {
    Text(
        text = MoneyFormatter.format(
            minor = amountMinor,
            symbol = symbol,
            hide = hide,
            showDecimalsIfZero = showDecimalsIfZero,
            showPlusSign = showPlus
        ),
        style = MaterialTheme.typography.titleMedium.copy(
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFeatureSettings = "tnum"
        ),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun SegmentedPillBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val outerShape = RoundedCornerShape(16.dp)
    val pillShape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(colors.surfaceElevated)
            .then(
                if (colors.isDark) Modifier.border(1.dp, colors.border, outerShape)
                else Modifier
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val activeShadow = if (selected && !colors.isDark) {
                Modifier.shadow(4.dp, pillShape, ambientColor = Color(0x140F172A), spotColor = Color(0x180F172A))
            } else Modifier
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(activeShadow)
                    .clip(pillShape)
                    .background(if (selected) colors.surfaceCard else Color.Transparent)
                    .then(
                        if (selected && colors.isDark) Modifier.border(1.dp, colors.borderStrong, pillShape)
                        else Modifier
                    )
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(idx)
                    }
                    .padding(vertical = 9.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (selected) colors.textPrimary else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val colors = WawartsThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.1.sp
            ),
            color = colors.textSecondary
        )
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp
) {
    val colors = WawartsThemeTokens.colors
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(tint.copy(alpha = if (colors.isDark) 0.15f else 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = if (colors.isDark) 0.15f else 0.11f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    WawartsCard(modifier = modifier, padding = PaddingValues(26.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconBadge(icon = icon, tint = colors.accent, size = 50.dp, iconSize = 24.dp)
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentOn
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

/**
 * Keeps status & navigation bar icons readable on Android 15 when ModalBottomSheet opens in Dark Mode.
 */
@Composable
fun SyncModalSheetStatusBar() {
    val colors = WawartsThemeTokens.colors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !colors.isDark
            controller.isAppearanceLightNavigationBars = !colors.isDark
        }
    }
}
