package app.wawarts.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.CalculatorEvaluator
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsThemeTokens

private const val MAX_EXPRESSION_LENGTH = 24
private val OPERATOR_CHARS = setOf('+', '−', '×', '÷', '-', '*', '/')

/**
 * Compact, tactile 4x4 fintech keypad with built-in arithmetic evaluation
 * so logging transactions takes 3 taps without invoking the system keyboard.
 */
@Composable
fun CalculatorKeypad(
    expression: String,
    onExpressionChange: (String) -> Unit,
    onDone: (() -> Unit)? = null,
    onAnyKeyPress: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val hasOperator = CalculatorEvaluator.hasOperator(expression)
    val evaluatedDisplay = if (hasOperator) {
        CalculatorEvaluator.evaluateToDisplayString(expression)
    } else {
        null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Fixed-height utility strip so keypad buttons NEVER jump vertically mid-equation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (expression.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surfaceElevated,
                    border = if (colors.isDark) BorderStroke(0.75.dp, colors.border) else null,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onAnyKeyPress()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onExpressionChange("")
                        }
                ) {
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            } else {
                Text(
                    text = "Tip: use + − × ÷ to total items",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary
                )
            }

            if (hasOperator && evaluatedDisplay != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.accentSoft,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onAnyKeyPress()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onExpressionChange(evaluatedDisplay)
                        }
                ) {
                    Text(
                        text = "= $evaluatedDisplay",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        color = colors.accent,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            } else if (expression.isNotEmpty() && onDone != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.accentSoft,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onAnyKeyPress()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDone()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Done",
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Row 1: 7 8 9 ÷
        KeypadRow(
            keys = listOf("7", "8", "9", "÷"),
            onKeyPress = { key ->
                onAnyKeyPress()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onExpressionChange(applyKeypadToken(expression, key))
            }
        )

        // Row 2: 4 5 6 ×
        KeypadRow(
            keys = listOf("4", "5", "6", "×"),
            onKeyPress = { key ->
                onAnyKeyPress()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onExpressionChange(applyKeypadToken(expression, key))
            }
        )

        // Row 3: 1 2 3 −
        KeypadRow(
            keys = listOf("1", "2", "3", "−"),
            onKeyPress = { key ->
                onAnyKeyPress()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onExpressionChange(applyKeypadToken(expression, key))
            }
        )

        // Row 4: . 0 ⌫ +
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            KeypadButton(
                label = ".",
                isOperator = false,
                onClick = {
                    onAnyKeyPress()
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onExpressionChange(applyKeypadToken(expression, "."))
                },
                modifier = Modifier.weight(1f)
            )
            KeypadButton(
                label = "0",
                isOperator = false,
                onClick = {
                    onAnyKeyPress()
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onExpressionChange(applyKeypadToken(expression, "0"))
                },
                modifier = Modifier.weight(1f)
            )
            BackspaceKeyButton(
                onClick = {
                    onAnyKeyPress()
                    if (expression.isNotEmpty()) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onExpressionChange(expression.dropLast(1))
                    }
                },
                onLongClick = {
                    onAnyKeyPress()
                    if (expression.isNotEmpty()) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onExpressionChange("")
                    }
                },
                modifier = Modifier.weight(1f)
            )
            KeypadButton(
                label = "+",
                isOperator = true,
                onClick = {
                    onAnyKeyPress()
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onExpressionChange(applyKeypadToken(expression, "+"))
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KeypadRow(
    keys: List<String>,
    onKeyPress: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        keys.forEachIndexed { index, key ->
            KeypadButton(
                label = key,
                isOperator = index == keys.lastIndex,
                onClick = { onKeyPress(key) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KeypadButton(
    label: String,
    isOperator: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val shape = RoundedCornerShape(14.dp)
    val bgColor: Color = if (isOperator) colors.accentSoft else colors.surfaceElevated
    val fgColor: Color = if (isOperator) colors.accent else colors.textPrimary
    val border: BorderStroke? = when {
        isOperator -> BorderStroke(1.dp, colors.accent.copy(alpha = if (colors.isDark) 0.25f else 0.18f))
        colors.isDark -> BorderStroke(1.dp, colors.border)
        else -> null
    }

    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = bgColor,
        border = border
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = if (isOperator) 21.sp else 19.sp,
                    fontWeight = if (isOperator) FontWeight.Bold else FontWeight.SemiBold,
                    fontFeatureSettings = NumericFontFeatures
                ),
                color = fgColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BackspaceKeyButton(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = shape,
        color = colors.surfaceElevated,
        border = if (colors.isDark) BorderStroke(1.dp, colors.border) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = "Backspace",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun applyKeypadToken(current: String, token: String): String {
    if (token.length != 1) return current
    val ch = token[0]

    // Operators
    if (ch in OPERATOR_CHARS) {
        if (current.isEmpty()) return current
        val last = current.last()
        return when {
            last in OPERATOR_CHARS -> current.dropLast(1) + ch
            last == '.' -> current.dropLast(1) + ch
            current.length >= MAX_EXPRESSION_LENGTH -> current
            else -> current + ch
        }
    }

    if (current.length >= MAX_EXPRESSION_LENGTH) return current

    val lastOpIndex = current.indexOfLast { it in OPERATOR_CHARS }
    val segment = if (lastOpIndex == -1) current else current.substring(lastOpIndex + 1)

    // Decimal point
    if (ch == '.') {
        if (segment.contains('.')) return current
        return if (segment.isEmpty()) "${current}0." else "$current."
    }

    // Digits 0-9
    if (ch.isDigit()) {
        val dotIndex = segment.indexOf('.')
        if (dotIndex != -1 && segment.length - dotIndex - 1 >= 2) {
            return current
        }
        if (segment == "0") {
            return if (ch == '0') current else current.dropLast(1) + ch
        }
        return current + ch
    }

    return current
}
