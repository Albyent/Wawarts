package app.wawarts.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.BarChartPoint
import app.wawarts.domain.CategorySpendSummary
import app.wawarts.domain.DebtSavingsTrendPoint
import app.wawarts.domain.IncomeSplitSummary
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.PacePoint
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens
import app.wawarts.ui.theme.legibleColorOnSurface
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private const val CHART_REVEAL_MS = 280

private fun easedBarBrush(
    color: Color,
    topAlpha: Float,
    bottomAlpha: Float,
    startY: Float,
    endY: Float
): Brush {
    val midAlpha = bottomAlpha + (topAlpha - bottomAlpha) * 0.62f
    return Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to color.copy(alpha = topAlpha),
            0.45f to color.copy(alpha = midAlpha),
            1.0f to color.copy(alpha = bottomAlpha)
        ),
        startY = startY,
        endY = endY
    )
}

/**
 * Upgraded interactive bar chart with eased vertical gradient fills, dashed guides,
 * floating pill inspection readout, and subtle haptic feedback.
 */
@Composable
fun SpendingBarChart(
    points: List<BarChartPoint>,
    currencySymbol: String,
    hideBalances: Boolean,
    showIncomeBars: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateTrigger = true }
    val progress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = CHART_REVEAL_MS, easing = FastOutSlowInEasing),
        label = "barProgress"
    )
    val guideDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    val maxVal = remember(points, showIncomeBars) {
        points.maxOfOrNull {
            if (showIncomeBars) max(it.primaryMinor, it.secondaryMinor) else it.primaryMinor
        }?.coerceAtLeast(100L) ?: 100L
    }

    val chartDescription = remember(points, maxVal, currencySymbol, hideBalances, showIncomeBars) {
        if (points.isEmpty()) {
            "Spending bar chart, no data"
        } else {
            val peak = MoneyFormatter.formatCompact(maxVal, currencySymbol, hideBalances)
            val kind = if (showIncomeBars) "Spending and income" else "Spending"
            "$kind bar chart with ${points.size} periods, peak $peak. Tap any bar to inspect."
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        val activePoint = selectedIndex?.let { points.getOrNull(it) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activePoint != null) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderStrong, RoundedCornerShape(WawartsRadius.Pill))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = activePoint.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = MoneyFormatter.format(activePoint.primaryMinor, currencySymbol, hideBalances, false),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (showIncomeBars && activePoint.secondaryMinor > 0L) {
                        Text(
                            text = "In ${MoneyFormatter.format(activePoint.secondaryMinor, currencySymbol, hideBalances, false)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                            color = colors.info,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Text(
                    text = "Tap any bar to inspect",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Peak ${MoneyFormatter.formatCompact(maxVal, currencySymbol, hideBalances)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                color = colors.textTertiary,
                maxLines = 1,
                softWrap = false
            )
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(158.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(158.dp)
                    .semantics { contentDescription = chartDescription }
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isEmpty()) return@detectTapGestures
                            val slotWidth = size.width / points.size.toFloat()
                            val idx = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = guideDashEffect
                    )
                }

                if (points.isEmpty()) return@Canvas
                val slotWidth = size.width / points.size.toFloat()
                val usableHeight = size.height - 10.dp.toPx()
                val corner = CornerRadius(8.dp.toPx(), 8.dp.toPx())

                points.forEachIndexed { idx, pt ->
                    val isSelected = selectedIndex == idx
                    val dimmed = selectedIndex != null && !isSelected

                    if (showIncomeBars) {
                        val barW = (slotWidth * 0.28f).coerceIn(8.dp.toPx(), 18.dp.toPx())
                        val gap = 4.dp.toPx()
                        val center = idx * slotWidth + slotWidth / 2f

                        val spendRatio = (pt.primaryMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                        val spendH = max(if (pt.primaryMinor > 0) 6.dp.toPx() else 2.dp.toPx(), usableHeight * spendRatio)
                        val spendTop = size.height - spendH
                        drawRoundRect(
                            brush = easedBarBrush(
                                color = colors.accent,
                                topAlpha = if (dimmed) 0.28f else 1f,
                                bottomAlpha = if (dimmed) 0.12f else 0.55f,
                                startY = spendTop,
                                endY = size.height
                            ),
                            topLeft = Offset(center - barW - gap / 2f, spendTop),
                            size = Size(barW, spendH),
                            cornerRadius = corner
                        )

                        val incRatio = (pt.secondaryMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                        val incH = max(if (pt.secondaryMinor > 0) 6.dp.toPx() else 2.dp.toPx(), usableHeight * incRatio)
                        val incTop = size.height - incH
                        drawRoundRect(
                            brush = easedBarBrush(
                                color = colors.info,
                                topAlpha = if (dimmed) 0.22f else 0.88f,
                                bottomAlpha = if (dimmed) 0.10f else 0.42f,
                                startY = incTop,
                                endY = size.height
                            ),
                            topLeft = Offset(center + gap / 2f, incTop),
                            size = Size(barW, incH),
                            cornerRadius = corner
                        )
                    } else {
                        val barW = (slotWidth * 0.42f).coerceIn(14.dp.toPx(), 32.dp.toPx())
                        val left = idx * slotWidth + (slotWidth - barW) / 2f
                        val ratio = (pt.primaryMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                        val h = max(if (pt.primaryMinor > 0) 7.dp.toPx() else 3.dp.toPx(), usableHeight * ratio)
                        val top = size.height - h
                        if (pt.primaryMinor == 0L) {
                            drawRoundRect(
                                color = colors.border,
                                topLeft = Offset(left, top),
                                size = Size(barW, h),
                                cornerRadius = corner
                            )
                        } else {
                            val topAlpha = when {
                                isSelected -> 1f
                                dimmed -> 0.28f
                                else -> 0.96f
                            }
                            val bottomAlpha = when {
                                isSelected -> 0.62f
                                dimmed -> 0.12f
                                else -> 0.42f
                            }
                            drawRoundRect(
                                brush = easedBarBrush(
                                    color = colors.accent,
                                    topAlpha = topAlpha,
                                    bottomAlpha = bottomAlpha,
                                    startY = top,
                                    endY = size.height
                                ),
                                topLeft = Offset(left, top),
                                size = Size(barW, h),
                                cornerRadius = corner
                            )
                        }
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
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIndex = if (selectedIndex == idx) null else idx
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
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
 * Upgraded Donut Ring chart with Apple-ring style caps and ambient active glow.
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
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateTrigger = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = CHART_REVEAL_MS, easing = FastOutSlowInEasing),
        label = "donutSweep"
    )

    val selectedItem = remember(categories, selectedCategoryId) {
        categories.firstOrNull { it.categoryId == selectedCategoryId }
    }

    val chartDescription = remember(categories, totalSpentMinor, currencySymbol, hideBalances) {
        if (categories.isEmpty()) {
            "Category spending donut chart, no spending recorded"
        } else {
            val total = MoneyFormatter.formatCompact(totalSpentMinor, currencySymbol, hideBalances)
            val top = categories.first()
            val topPct = (top.shareFraction * 100f).roundToInt()
            "Category spending donut chart, total $total across ${categories.size} categories. Largest is ${top.name} at $topPct percent. Tap a slice to inspect."
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(222.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(204.dp)
                .semantics { contentDescription = chartDescription }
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
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (selectedCategoryId == cat.categoryId) onSelectCategory(null)
                                else onSelectCategory(cat)
                                return@detectTapGestures
                            }
                            acc += span
                        }
                    }
                }
        ) {
            val baseStroke = 18.dp.toPx()
            val selectedStroke = 23.dp.toPx()
            val inset = selectedStroke / 2f + 6.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Subtle base track ring
            drawArc(
                color = colors.surfaceElevated,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = baseStroke)
            )

            if (categories.isEmpty() || totalSpentMinor <= 0L) return@Canvas

            val gapDegrees = if (categories.size > 1) 2.2f else 0f
            var startAngle = -90f
            categories.forEach { cat ->
                val rawSweep = cat.shareFraction * 360f * sweepProgress
                val sweep = (rawSweep - gapDegrees).coerceAtLeast(1.5f)
                val isSelected = selectedCategoryId == cat.categoryId
                val dimmed = selectedCategoryId != null && !isSelected
                val sliceColor = Color(cat.colorHex)

                if (isSelected) {
                    drawArc(
                        color = sliceColor.copy(alpha = 0.20f),
                        startAngle = startAngle + gapDegrees / 2f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = selectedStroke + 8.dp.toPx(),
                            cap = StrokeCap.Butt
                        )
                    )
                }

                drawArc(
                    color = sliceColor.copy(alpha = if (dimmed) 0.25f else 1f),
                    startAngle = startAngle + gapDegrees / 2f,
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
            modifier = Modifier.padding(horizontal = 40.dp)
        ) {
            if (selectedItem != null) {
                val sliceColor = Color(selectedItem.colorHex)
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
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    showDecimalsIfZero = false
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${(selectedItem.shareFraction * 100f).roundToInt()}% of spend",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = NumericFontFeatures
                    ),
                    color = legibleColorOnSurface(sliceColor, colors.isDark),
                    maxLines = 1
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
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    showDecimalsIfZero = false
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${categories.size} ${if (categories.size == 1) "category" else "categories"}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = NumericFontFeatures
                    ),
                    color = colors.textTertiary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Stacked horizontal allocation bar with rounded pill segments.
 */
@Composable
fun StipendAllocationBar(
    stipendMinor: Long,
    loansMinor: Long,
    savingsMinor: Long,
    showLegend: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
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
                .clip(RoundedCornerShape(WawartsRadius.Pill))
                .background(colors.surfaceElevated),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (loansFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(loansFrac)
                        .height(10.dp)
                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                        .background(colors.negative)
                )
            }
            if (savingsFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(savingsFrac)
                        .height(10.dp)
                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                        .background(colors.info)
                )
            }
            if (leftoverFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(leftoverFrac)
                        .height(10.dp)
                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                        .background(colors.accent)
                )
            }
        }

        if (showLegend) {
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LegendDot(color = colors.negative, label = "Loans")
                LegendDot(color = colors.info, label = "Savings")
                LegendDot(color = colors.accent, label = "Leftover")
            }
        }
    }
}

/**
 * Calm Modern Fintech horizontal segmented allocation bar splitting period income
 * (or outflows when no income is logged) across Living, Debt Repayments, Savings, and Unspent.
 */
@Composable
fun IncomeSplitChart(
    split: IncomeSplitSummary,
    currencySymbol: String,
    hideBalances: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateTrigger = true }
    val progress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = CHART_REVEAL_MS, easing = FastOutSlowInEasing),
        label = "incomeSplitProgress"
    )

    val totalOutflows = split.livingExpensesMinor + split.debtRepaymentsMinor + split.savingsContributionsMinor
    val hasIncome = split.totalIncomeMinor > 0L
    val hasAnyActivity = hasIncome || totalOutflows > 0L
    val overspent = hasIncome && totalOutflows > split.totalIncomeMinor

    val barDenominator = when {
        hasIncome -> max(split.totalIncomeMinor, totalOutflows + split.unspentMinor).coerceAtLeast(1L)
        totalOutflows > 0L -> totalOutflows
        else -> 1L
    }
    val pctDenominator = when {
        hasIncome -> split.totalIncomeMinor
        totalOutflows > 0L -> totalOutflows
        else -> 0L
    }

    val segments = remember(split, colors) {
        listOf(
            SplitSegment("Living Expenses", split.livingExpensesMinor, colors.negative),
            SplitSegment("Debt Repaid", split.debtRepaymentsMinor, colors.warning),
            SplitSegment("Savings Added", split.savingsContributionsMinor, colors.info),
            SplitSegment("Unspent", if (hasIncome) split.unspentMinor else 0L, colors.positive)
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    !hasAnyActivity -> "No activity recorded yet"
                    hasIncome -> "Of period income"
                    else -> "Share of total outflows"
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary
            )
            when {
                overspent -> StatusPill(text = "Outflows > Income", tint = colors.warning)
                hasIncome -> Text(
                    text = MoneyFormatter.format(split.totalIncomeMinor, currencySymbol, hideBalances, false),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = NumericFontFeatures
                    ),
                    color = colors.textPrimary
                )
                totalOutflows > 0L -> Text(
                    text = MoneyFormatter.format(totalOutflows, currencySymbol, hideBalances, false),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = NumericFontFeatures
                    ),
                    color = colors.textSecondary
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Animated segmented rounded horizontal bar
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(WawartsRadius.Pill))
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = colors.surfaceElevated,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = radius
            )

            val activeSegments = segments.filter { it.amountMinor > 0L }
            if (activeSegments.isEmpty()) return@Canvas

            val gapPx = if (activeSegments.size > 1) 3.dp.toPx() else 0f
            val totalGap = gapPx * (activeSegments.size - 1)
            val usableWidth = (size.width - totalGap).coerceAtLeast(1f)
            val segRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            clipRect(right = size.width * progress) {
                var currentX = 0f
                activeSegments.forEach { seg ->
                    val rawFrac = (seg.amountMinor.toFloat() / barDenominator.toFloat()).coerceIn(0f, 1f)
                    val remainingW = (size.width - currentX).coerceAtLeast(0f)
                    val segW = (usableWidth * rawFrac)
                        .coerceAtLeast(4.dp.toPx())
                        .coerceAtMost(remainingW)
                    if (segW > 0.5f) {
                        drawRoundRect(
                            color = seg.color,
                            topLeft = Offset(currentX, 0f),
                            size = Size(segW, size.height),
                            cornerRadius = segRadius
                        )
                        currentX += segW + gapPx
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2x2 Breakdown Grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IncomeSplitTile(
                    segment = segments[0],
                    pctDenominator = pctDenominator,
                    currencySymbol = currencySymbol,
                    hideBalances = hideBalances,
                    modifier = Modifier.weight(1f)
                )
                IncomeSplitTile(
                    segment = segments[1],
                    pctDenominator = pctDenominator,
                    currencySymbol = currencySymbol,
                    hideBalances = hideBalances,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IncomeSplitTile(
                    segment = segments[2],
                    pctDenominator = pctDenominator,
                    currencySymbol = currencySymbol,
                    hideBalances = hideBalances,
                    modifier = Modifier.weight(1f)
                )
                IncomeSplitTile(
                    segment = segments[3],
                    pctDenominator = pctDenominator,
                    currencySymbol = currencySymbol,
                    hideBalances = hideBalances,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private data class SplitSegment(
    val label: String,
    val amountMinor: Long,
    val color: Color
)

@Composable
private fun IncomeSplitTile(
    segment: SplitSegment,
    pctDenominator: Long,
    currencySymbol: String,
    hideBalances: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val pctText = if (pctDenominator > 0L) {
        val pct = ((segment.amountMinor.toFloat() / pctDenominator.toFloat()) * 100f).roundToInt()
        "$pct%"
    } else {
        "—"
    }
    Column(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(segment.color)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = segment.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = pctText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = NumericFontFeatures
                ),
                color = if (segment.amountMinor > 0L) segment.color else colors.textTertiary
            )
        }
        Spacer(Modifier.height(5.dp))
        TabularMoneyText(
            amountMinor = segment.amountMinor,
            symbol = currencySymbol,
            hide = hideBalances,
            color = if (segment.amountMinor > 0L) colors.textPrimary else colors.textTertiary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            showDecimalsIfZero = false
        )
    }
}

/**
 * Interactive animated cumulative spending pace line chart comparing actual spending
 * (solid accent curve + smooth 4-stop eased vertical gradient fill) against the dashed linear target pace.
 */
@Composable
fun SpendingPaceChart(
    points: List<PacePoint>,
    dailyAverageMinor: Long,
    safeDailyMinor: Long,
    currencySymbol: String,
    hideBalances: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateTrigger = true }
    val progress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = CHART_REVEAL_MS, easing = FastOutSlowInEasing),
        label = "paceLineProgress"
    )
    val guideDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }
    val targetDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f) }

    val hasTarget = remember(points) { points.any { it.targetCumulativeMinor > 0L } }
    val maxVal = remember(points) {
        val raw = points.maxOfOrNull { max(it.cumulativeSpentMinor, it.targetCumulativeMinor) } ?: 0L
        raw.coerceAtLeast(100L)
    }
    val overBurn = safeDailyMinor > 0L && dailyAverageMinor > safeDailyMinor

    val chartDescription = remember(points, dailyAverageMinor, safeDailyMinor, currencySymbol, hideBalances) {
        if (points.isEmpty()) {
            "Spending pace chart, no data"
        } else {
            val avg = MoneyFormatter.formatCompact(dailyAverageMinor, currencySymbol, hideBalances)
            val latest = MoneyFormatter.formatCompact(points.last().cumulativeSpentMinor, currencySymbol, hideBalances)
            "Cumulative spending pace chart over ${points.size} days, daily average $avg, cumulative total $latest. Tap chart to inspect a day."
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Top summary strip: Daily Avg vs Safe / Day
        val stripShape = RoundedCornerShape(WawartsRadius.Button)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(stripShape)
                .background(colors.surfaceElevated)
                .then(
                    if (colors.isDark) Modifier.border(1.dp, colors.border, stripShape)
                    else Modifier
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Daily Average",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    TabularMoneyText(
                        amountMinor = dailyAverageMinor,
                        symbol = currencySymbol,
                        hide = hideBalances,
                        color = if (overBurn) colors.warning else colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        showDecimalsIfZero = false
                    )
                    Text(
                        text = "/day",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(start = 2.dp, bottom = 1.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(colors.borderStrong)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Safe / Day",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    TabularMoneyText(
                        amountMinor = safeDailyMinor,
                        symbol = currencySymbol,
                        hide = hideBalances,
                        color = if (safeDailyMinor > 0L) colors.positive else colors.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        showDecimalsIfZero = false
                    )
                    Text(
                        text = "/day",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(start = 2.dp, bottom = 1.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Inspection header row
        val activePoint = selectedIndex?.let { points.getOrNull(it) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activePoint != null) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderStrong, RoundedCornerShape(WawartsRadius.Pill))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = activePoint.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = MoneyFormatter.format(activePoint.cumulativeSpentMinor, currencySymbol, hideBalances, false),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasTarget) {
                        Text(
                            text = "vs ${MoneyFormatter.formatCompact(activePoint.targetCumulativeMinor, currencySymbol, hideBalances)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Text(
                    text = "Tap chart to inspect day",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Peak ${MoneyFormatter.formatCompact(maxVal, currencySymbol, hideBalances)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                    color = colors.textTertiary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Interactive Line Chart with cached Path & eased gradient allocations
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(162.dp)
                .semantics { contentDescription = chartDescription }
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isEmpty()) return@detectTapGestures
                        val padX = 10.dp.toPx()
                        val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
                        val idx = if (points.size == 1) {
                            0
                        } else {
                            val frac = ((offset.x - padX) / chartW).coerceIn(0f, 1f)
                            (frac * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex)
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedIndex = if (selectedIndex == idx) null else idx
                    }
                }
                .drawWithCache {
                    val padX = 10.dp.toPx()
                    val padTop = 12.dp.toPx()
                    val padBottom = 10.dp.toPx()
                    val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val baseY = padTop + chartH
                    val yMax = maxVal.toFloat() * 1.08f

                    fun xFor(idx: Int): Float = if (points.size == 1) {
                        padX + chartW * 0.5f
                    } else {
                        padX + chartW * (idx.toFloat() / points.lastIndex.toFloat())
                    }

                    fun yFor(minor: Long): Float {
                        val frac = (minor.toFloat() / yMax).coerceIn(0f, 1f)
                        return baseY - chartH * frac
                    }

                    val targetPath = if (hasTarget && points.size > 1) {
                        Path().apply {
                            moveTo(xFor(0), yFor(points.first().targetCumulativeMinor))
                            for (i in 1 until points.size) {
                                lineTo(xFor(i), yFor(points[i].targetCumulativeMinor))
                            }
                        }
                    } else {
                        null
                    }

                    val linePath = if (points.size > 1) Path() else null
                    val fillPath = if (points.size > 1) Path() else null
                    if (linePath != null && fillPath != null) {
                        points.forEachIndexed { idx, pt ->
                            val x = xFor(idx)
                            val y = yFor(pt.cumulativeSpentMinor)
                            if (idx == 0) {
                                linePath.moveTo(x, y)
                                fillPath.moveTo(x, baseY)
                                fillPath.lineTo(x, y)
                            } else {
                                linePath.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                        }
                        fillPath.lineTo(xFor(points.lastIndex), baseY)
                        fillPath.close()
                    }

                    val peakAlpha = if (colors.isDark) 0.28f else 0.22f
                    val areaFillBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to colors.accent.copy(alpha = peakAlpha),
                            0.35f to colors.accent.copy(alpha = peakAlpha * 0.45f),
                            0.72f to colors.accent.copy(alpha = peakAlpha * 0.10f),
                            1.0f to Color.Transparent
                        ),
                        startY = padTop,
                        endY = baseY
                    )

                    val guideStrokePx = 1.dp.toPx()
                    val targetStroke = Stroke(
                        width = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = targetDashEffect
                    )
                    val lineStroke = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )

                    onDrawBehind {
                        for (i in 0..2) {
                            val y = padTop + chartH * (i / 2f)
                            drawLine(
                                color = colors.border,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = guideStrokePx,
                                pathEffect = guideDashEffect
                            )
                        }

                        if (points.isEmpty()) return@onDrawBehind

                        // Dashed target linear pace line
                        if (hasTarget) {
                            if (points.size == 1) {
                                val ty = yFor(points[0].targetCumulativeMinor)
                                drawLine(
                                    color = colors.textTertiary.copy(alpha = 0.72f),
                                    start = Offset(padX, ty),
                                    end = Offset(padX + chartW, ty),
                                    strokeWidth = 1.6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    pathEffect = targetDashEffect
                                )
                            } else if (targetPath != null) {
                                drawPath(
                                    path = targetPath,
                                    color = colors.textTertiary.copy(alpha = 0.72f),
                                    style = targetStroke
                                )
                            }
                        }

                        // Actual cumulative spending path + smooth 4-stop gradient fill
                        if (points.size == 1) {
                            val cx = xFor(0)
                            val cy = yFor(points[0].cumulativeSpentMinor)
                            drawCircle(
                                color = colors.accent.copy(alpha = 0.20f),
                                radius = 9.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = colors.accent,
                                radius = 4.5.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                        } else if (linePath != null && fillPath != null) {
                            clipRect(right = size.width * progress) {
                                drawPath(
                                    path = fillPath,
                                    brush = areaFillBrush
                                )
                                drawPath(
                                    path = linePath,
                                    color = colors.accent,
                                    style = lineStroke
                                )
                            }

                            // Latest point dot when no specific day is selected
                            if (selectedIndex == null && progress >= 0.96f) {
                                val lastX = xFor(points.lastIndex)
                                val lastY = yFor(points.last().cumulativeSpentMinor)
                                drawCircle(
                                    color = colors.accent.copy(alpha = 0.22f),
                                    radius = 7.5.dp.toPx(),
                                    center = Offset(lastX, lastY)
                                )
                                drawCircle(
                                    color = colors.accent,
                                    radius = 3.8.dp.toPx(),
                                    center = Offset(lastX, lastY)
                                )
                            }
                        }

                        // Selected day vertical guide & indicator nodes
                        val selIdx = selectedIndex
                        if (selIdx != null && selIdx in points.indices) {
                            val pt = points[selIdx]
                            val sx = xFor(selIdx)
                            val actualY = yFor(pt.cumulativeSpentMinor)

                            drawLine(
                                color = colors.borderStrong,
                                start = Offset(sx, padTop),
                                end = Offset(sx, baseY),
                                strokeWidth = guideStrokePx,
                                pathEffect = guideDashEffect
                            )

                            if (hasTarget) {
                                val targetY = yFor(pt.targetCumulativeMinor)
                                drawCircle(
                                    color = colors.surfaceCard,
                                    radius = 4.dp.toPx(),
                                    center = Offset(sx, targetY)
                                )
                                drawCircle(
                                    color = colors.textSecondary,
                                    radius = 3.dp.toPx(),
                                    center = Offset(sx, targetY)
                                )
                            }

                            drawCircle(
                                color = colors.accent.copy(alpha = 0.24f),
                                radius = 9.dp.toPx(),
                                center = Offset(sx, actualY)
                            )
                            drawCircle(
                                color = colors.surfaceCard,
                                radius = 5.dp.toPx(),
                                center = Offset(sx, actualY)
                            )
                            drawCircle(
                                color = colors.accent,
                                radius = 3.5.dp.toPx(),
                                center = Offset(sx, actualY)
                            )
                        }
                    }
                }
        )

        Spacer(Modifier.height(6.dp))

        // Clean X-axis labels (start, mid, end)
        if (points.isNotEmpty()) {
            val firstLabel = points.first().label
            val midLabel = if (points.size >= 3) points[points.size / 2].label else null
            val lastLabel = if (points.size >= 2) points.last().label else null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = firstLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary
                )
                if (midLabel != null) {
                    Text(
                        text = midLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary
                    )
                }
                if (lastLabel != null) {
                    Text(
                        text = lastLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = colors.accent, label = "Cumulative Spend")
            if (hasTarget) {
                LegendDot(color = colors.textTertiary, label = "Target Pace")
            }
        }
    }
}

/**
 * 6-month grouped bar chart comparing Debt Owed (negative) vs Total Savings (info)
 * with animated eased vertical gradient bars, tap-to-inspect pill, and legend dots.
 */
@Composable
fun DebtSavingsTrendChart(
    points: List<DebtSavingsTrendPoint>,
    currencySymbol: String,
    hideBalances: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateTrigger = true }
    val progress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = CHART_REVEAL_MS, easing = FastOutSlowInEasing),
        label = "debtSavingsProgress"
    )
    val guideDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }

    val maxVal = remember(points) {
        points.maxOfOrNull { max(it.debtMinor, it.savingsMinor) }?.coerceAtLeast(100L) ?: 100L
    }

    val chartDescription = remember(points, maxVal, currencySymbol, hideBalances) {
        if (points.isEmpty()) {
            "Debt versus savings trend chart, no data"
        } else {
            val latest = points.last()
            val debt = MoneyFormatter.formatCompact(latest.debtMinor, currencySymbol, hideBalances)
            val save = MoneyFormatter.formatCompact(latest.savingsMinor, currencySymbol, hideBalances)
            "Debt versus savings chart across ${points.size} months. Latest ${latest.label}: debt $debt, savings $save. Tap any month to inspect."
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        val activePoint = selectedIndex?.let { points.getOrNull(it) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activePoint != null) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderStrong, RoundedCornerShape(WawartsRadius.Pill))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = activePoint.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Debt ${MoneyFormatter.formatCompact(activePoint.debtMinor, currencySymbol, hideBalances)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        color = colors.negative,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Save ${MoneyFormatter.formatCompact(activePoint.savingsMinor, currencySymbol, hideBalances)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        color = colors.info,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = "Tap any month to inspect",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Peak ${MoneyFormatter.formatCompact(maxVal, currencySymbol, hideBalances)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                    color = colors.textTertiary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(154.dp)
                .semantics { contentDescription = chartDescription }
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isEmpty()) return@detectTapGestures
                        val slotWidth = size.width / points.size.toFloat()
                        val idx = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedIndex = if (selectedIndex == idx) null else idx
                    }
                }
        ) {
            for (i in 0..2) {
                val y = size.height * (i / 3f) + 6.dp.toPx()
                drawLine(
                    color = colors.border,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = guideDashEffect
                )
            }

            if (points.isEmpty()) return@Canvas
            val slotWidth = size.width / points.size.toFloat()
            val usableHeight = size.height - 10.dp.toPx()
            val barW = (slotWidth * 0.28f).coerceIn(8.dp.toPx(), 18.dp.toPx())
            val gap = 4.dp.toPx()
            val corner = CornerRadius(7.dp.toPx(), 7.dp.toPx())

            points.forEachIndexed { idx, pt ->
                val isSelected = selectedIndex == idx
                val dimmed = selectedIndex != null && !isSelected
                val center = idx * slotWidth + slotWidth / 2f

                // Debt bar (left)
                val debtRatio = (pt.debtMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                val debtH = max(if (pt.debtMinor > 0L) 6.dp.toPx() else 3.dp.toPx(), usableHeight * debtRatio)
                val debtTop = size.height - debtH
                if (pt.debtMinor == 0L) {
                    drawRoundRect(
                        color = colors.border,
                        topLeft = Offset(center - barW - gap / 2f, debtTop),
                        size = Size(barW, debtH),
                        cornerRadius = corner
                    )
                } else {
                    drawRoundRect(
                        brush = easedBarBrush(
                            color = colors.negative,
                            topAlpha = if (dimmed) 0.26f else if (isSelected) 1f else 0.94f,
                            bottomAlpha = if (dimmed) 0.10f else if (isSelected) 0.62f else 0.45f,
                            startY = debtTop,
                            endY = size.height
                        ),
                        topLeft = Offset(center - barW - gap / 2f, debtTop),
                        size = Size(barW, debtH),
                        cornerRadius = corner
                    )
                }

                // Savings bar (right)
                val saveRatio = (pt.savingsMinor.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * progress
                val saveH = max(if (pt.savingsMinor > 0L) 6.dp.toPx() else 3.dp.toPx(), usableHeight * saveRatio)
                val saveTop = size.height - saveH
                if (pt.savingsMinor == 0L) {
                    drawRoundRect(
                        color = colors.border,
                        topLeft = Offset(center + gap / 2f, saveTop),
                        size = Size(barW, saveH),
                        cornerRadius = corner
                    )
                } else {
                    drawRoundRect(
                        brush = easedBarBrush(
                            color = colors.info,
                            topAlpha = if (dimmed) 0.24f else if (isSelected) 1f else 0.92f,
                            bottomAlpha = if (dimmed) 0.10f else if (isSelected) 0.60f else 0.44f,
                            startY = saveTop,
                            endY = size.height
                        ),
                        topLeft = Offset(center + gap / 2f, saveTop),
                        size = Size(barW, saveH),
                        cornerRadius = corner
                    )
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
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedIndex = if (selectedIndex == idx) null else idx
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) colors.textPrimary else colors.textTertiary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = colors.negative, label = "Debt Owed")
            LegendDot(color = colors.info, label = "Total Savings")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val colors = WawartsThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
    }
}
