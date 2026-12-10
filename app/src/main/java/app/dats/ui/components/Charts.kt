package app.dats.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dats.domain.BarChartPoint
import app.dats.domain.CategorySpendSummary
import app.dats.domain.MoneyFormatter
import app.dats.ui.theme.DatsThemeTokens
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max

/**
 * Sleek animated interactive bar chart for spending (and optional income comparison).
 */
@Composable
fun SpendingBarChart(
    points: List<BarChartPoint>,
    currencySymbol: String,
    hideBalances: Boolean,
    showIncomeBars: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = DatsThemeTokens.colors
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    var animateTrigger by remember(points) { mutableStateOf(false) }
    LaunchedEffect(points) { animateTrigger = true }
    val progress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "barProgress"
    )

    val maxVal = remember(points, showIncomeBars) {
        points.maxOfOrNull {
            if (showIncomeBars) max(it.primaryMinor, it.secondaryMinor) else it.primaryMinor
        }?.coerceAtLeast(100L) ?: 100L
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Tooltip header showing selected bar or max scale
        val activePoint = selectedIndex?.let { points.getOrNull(it) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activePoint != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = activePoint.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Spent ${MoneyFormatter.format(activePoint.primaryMinor, currencySymbol, hideBalances, false)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.accent
                    )
                    if (showIncomeBars && activePoint.secondaryMinor > 0L) {
                        Text(
                            text = "In ${MoneyFormatter.format(activePoint.secondaryMinor, currencySymbol, hideBalances, false)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = colors.positive
                        )
                    }
                }
            } else {
                Text(
                    text = "Tap any bar to inspect",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary
                )
                Text(
                    text = "Peak ${MoneyFormatter.formatCompact(maxVal, currencySymbol, hideBalances)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textTertiary
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isEmpty()) return@detectTapGestures
                            val slotWidth = size.width / points.size.toFloat()
                            val idx = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                            selectedIndex = if (selectedIndex == idx) null else idx
                        }
                    }
            ) {
                val guideColor = colors.border
                for (i in 0..2) {
                    val y = size.height * (i / 3f) + 6.dp.toPx()
                    drawLine(
                        color = guideColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                if (points.isEmpty()) return@Canvas
                val slotWidth = size.width / points.size.toFloat()
                val usableHeight = size.height - 10.dp.toPx()
                val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                points.forEachIndexed { idx, pt ->
                    val isSelected = selectedIndex == idx
                    val dimmed = selectedIndex != null && !isSelected

                    if (showIncomeBars) {
                        val barW = (slotWidth * 0.28f).coerceIn(8.dp.toPx(), 18.dp.toPx())
                        val gap = 4.dp.toPx()
                        val center = idx * slotWidth + slotWidth / 2f

                        val spendRatio = (pt.primaryMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                        val spendH = max(if (pt.primaryMinor > 0) 4.dp.toPx() else 2.dp.toPx(), usableHeight * spendRatio)
                        drawRoundRect(
                            color = colors.accent.copy(alpha = if (dimmed) 0.3f else 1f),
                            topLeft = Offset(center - barW - gap / 2f, size.height - spendH),
                            size = Size(barW, spendH),
                            cornerRadius = corner
                        )

                        val incRatio = (pt.secondaryMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                        val incH = max(if (pt.secondaryMinor > 0) 4.dp.toPx() else 2.dp.toPx(), usableHeight * incRatio)
                        drawRoundRect(
                            color = colors.info.copy(alpha = if (dimmed) 0.25f else 0.72f),
                            topLeft = Offset(center + gap / 2f, size.height - incH),
                            size = Size(barW, incH),
                            cornerRadius = corner
                        )
                    } else {
                        val barW = (slotWidth * 0.44f).coerceIn(14.dp.toPx(), 32.dp.toPx())
                        val left = idx * slotWidth + (slotWidth - barW) / 2f
                        val ratio = (pt.primaryMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                        val h = max(if (pt.primaryMinor > 0) 6.dp.toPx() else 2.dp.toPx(), usableHeight * ratio)
                        val barColor = when {
                            pt.primaryMinor == 0L -> colors.border
                            isSelected -> colors.accent
                            dimmed -> colors.accent.copy(alpha = 0.28f)
                            else -> colors.accent.copy(alpha = 0.85f)
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - h),
                            size = Size(barW, h),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEachIndexed { idx, pt ->
                val isSelected = selectedIndex == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedIndex = if (selectedIndex == idx) null else idx },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) colors.textPrimary else colors.textTertiary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Sleek minimalist interactive Donut / Pie chart for spending categories.
 */
@Composable
fun CategoryDonutChart(
    categories: List<CategorySpendSummary>,
    totalSpentMinor: Long,
    currencySymbol: String,
    hideBalances: Boolean,
    selectedCategoryId: Long?,
    onSelectCategory: (CategorySpendSummary?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = DatsThemeTokens.colors
    var animateTrigger by remember(categories) { mutableStateOf(false) }
    LaunchedEffect(categories) { animateTrigger = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "donutSweep"
    )

    val selectedItem = remember(categories, selectedCategoryId) {
        categories.firstOrNull { it.categoryId == selectedCategoryId }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(212.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(196.dp)
                .pointerInput(categories) {
                    detectTapGestures { offset ->
                        if (categories.isEmpty()) return@detectTapGestures
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        if (dist < size.width * 0.24f) {
                            onSelectCategory(null)
                            return@detectTapGestures
                        }
                        var angle = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI + 90.0)
                        if (angle < 0) angle += 360.0
                        var acc = 0.0
                        for (cat in categories) {
                            val span = cat.shareFraction * 360.0
                            if (angle in acc..(acc + span)) {
                                if (selectedCategoryId == cat.categoryId) onSelectCategory(null)
                                else onSelectCategory(cat)
                                return@detectTapGestures
                            }
                            acc += span
                        }
                    }
                }
        ) {
            val baseStroke = 20.dp.toPx()
            val selectedStroke = 25.dp.toPx()
            val inset = selectedStroke / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            if (categories.isEmpty() || totalSpentMinor <= 0L) {
                drawArc(
                    color = colors.border,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStroke)
                )
                return@Canvas
            }

            val gapDegrees = if (categories.size > 1) 2.2f else 0f
            var startAngle = -90f
            categories.forEach { cat ->
                val rawSweep = cat.shareFraction * 360f * sweepProgress
                val sweep = (rawSweep - gapDegrees).coerceAtLeast(1.5f)
                val isSelected = selectedCategoryId == cat.categoryId
                val dimmed = selectedCategoryId != null && !isSelected
                drawArc(
                    color = Color(cat.colorHex).copy(alpha = if (dimmed) 0.28f else 1f),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(
                        width = if (isSelected) selectedStroke else baseStroke,
                        cap = StrokeCap.Butt
                    )
                )
                startAngle += rawSweep
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 36.dp)
        ) {
            if (selectedItem != null) {
                Text(
                    text = selectedItem.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                TabularMoneyText(
                    amountMinor = selectedItem.spentMinor,
                    symbol = currencySymbol,
                    hide = hideBalances,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    showDecimalsIfZero = false
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${(selectedItem.shareFraction * 100).toInt()}% of spend",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(selectedItem.colorHex)
                )
            } else {
                Text(
                    text = "Total Spent",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(2.dp))
                TabularMoneyText(
                    amountMinor = totalSpentMinor,
                    symbol = currencySymbol,
                    hide = hideBalances,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    showDecimalsIfZero = false
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${categories.size} categories",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary
                )
            }
        }
    }
}

/**
 * Stacked horizontal allocation bar for Stipend Payoff Planner:
 * Loans Set-Aside vs Planned Savings vs Remaining Free Stipend.
 */
@Composable
fun StipendAllocationBar(
    stipendMinor: Long,
    loansMinor: Long,
    savingsMinor: Long,
    modifier: Modifier = Modifier
) {
    val colors = DatsThemeTokens.colors
    val denominator = max(stipendMinor, loansMinor + savingsMinor).coerceAtLeast(1L).toFloat()
    val loansFrac = (loansMinor / denominator).coerceIn(0f, 1f)
    val savingsFrac = (savingsMinor / denominator).coerceIn(0f, 1f - loansFrac)
    val leftoverFrac = if (stipendMinor > loansMinor + savingsMinor) {
        ((stipendMinor - loansMinor - savingsMinor) / denominator).coerceIn(0f, 1f)
    } else 0f

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.surfaceElevated),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (loansFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(loansFrac)
                        .height(10.dp)
                        .background(colors.negative)
                )
            }
            if (savingsFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(savingsFrac)
                        .height(10.dp)
                        .background(colors.info)
                )
            }
            if (leftoverFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(leftoverFrac)
                        .height(10.dp)
                        .background(colors.accent)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LegendDot(color = colors.negative, label = "Loans")
            LegendDot(color = colors.info, label = "Savings")
            LegendDot(color = colors.accent, label = "Free to Spend")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val colors = DatsThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
    }
}
