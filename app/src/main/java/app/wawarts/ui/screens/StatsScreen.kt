package app.wawarts.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import app.wawarts.domain.CategorySpendSummary
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.StatsRange
import app.wawarts.ui.WawartsUiState
import app.wawarts.ui.components.CategoryDonutChart
import app.wawarts.ui.components.DebtSavingsTrendChart
import app.wawarts.ui.components.EmptyStateCard
import app.wawarts.ui.components.IconBadge
import app.wawarts.ui.components.IncomeSplitChart
import app.wawarts.ui.components.SectionHeader
import app.wawarts.ui.components.SegmentedPillBar
import app.wawarts.ui.components.SpendingBarChart
import app.wawarts.ui.components.SpendingPaceChart
import app.wawarts.ui.components.StatusPill
import app.wawarts.ui.components.TabularMoneyText
import app.wawarts.ui.components.WawartsCard
import app.wawarts.ui.components.WawartsIcons
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens
import app.wawarts.ui.theme.legibleColorOnSurface
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    state: WawartsUiState,
    onSelectRange: (StatsRange) -> Unit,
    onSelectCategory: (CategorySpendSummary) -> Unit,
    onLogExpense: () -> Unit = {}
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances
    val stats = state.stats
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var barChartMode by remember { mutableIntStateOf(0) } // 0 = Period spending, 1 = 6M Spent vs Income
    var selectedDonutCatId by remember(stats.range) { mutableStateOf<Long?>(null) }

    val cycleRanges = remember {
        listOf(StatsRange.CURRENT_CYCLE, StatsRange.PREVIOUS_CYCLE)
    }
    val calendarRanges = remember {
        StatsRange.entries.filter { it !in cycleRanges }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp + navBottom),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item(contentType = "header") {
            Column(modifier = Modifier.padding(horizontal = 2.dp)) {
                Text(
                    text = "Statistics",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = stats.rangeSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = NumericFontFeatures
                    ),
                    color = colors.textSecondary
                )
            }
        }

        // Period Selector Strip (Payday Cycle group shown only when Payday Cycles are enabled)
        item(contentType = "range_strip") {
            val showCycles = state.settings.paydayChecklistEnabled
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showCycles) {
                    cycleRanges.forEach { range ->
                        RangeFilterPill(
                            label = range.label,
                            selected = range == state.statsRange,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectRange(range)
                            }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(18.dp)
                            .background(colors.borderStrong)
                    )
                }

                calendarRanges.forEach { range ->
                    RangeFilterPill(
                        label = range.label,
                        selected = range == state.statsRange,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectRange(range)
                        }
                    )
                }
            }
        }

        // 2x2 KPI Bento Grid + Net Cash Flow subtitle strip
        item(contentType = "kpi_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiTile(
                        label = "Living Spent",
                        amountMinor = stats.totalSpentMinor,
                        symbol = sym,
                        hide = hide,
                        valueColor = colors.textPrimary,
                        dotColor = colors.negative,
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiTile(
                        label = "Income",
                        amountMinor = stats.totalIncomeMinor,
                        symbol = sym,
                        hide = hide,
                        valueColor = colors.positive,
                        dotColor = colors.positive,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiTile(
                        label = "Debt Repaid",
                        amountMinor = stats.totalDebtRepaidMinor,
                        symbol = sym,
                        hide = hide,
                        valueColor = colors.warning,
                        dotColor = colors.warning,
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiTile(
                        label = "Savings Added",
                        amountMinor = stats.totalSavingsAddedMinor,
                        symbol = sym,
                        hide = hide,
                        valueColor = colors.info,
                        dotColor = colors.info,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Net Cash Flow subtitle row
                WawartsCard(
                    cornerRadius = WawartsRadius.Card,
                    padding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Net Cash Flow",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Income minus living spend & debt repaid",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        TabularMoneyText(
                            amountMinor = stats.netCashFlowMinor,
                            symbol = sym,
                            hide = hide,
                            color = if (stats.netCashFlowMinor >= 0L) colors.positive else colors.negative,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            showPlus = true,
                            showDecimalsIfZero = false
                        )
                    }
                }
            }
        }

        // 1. Income Allocation Split Card
        item(contentType = "income_split") {
            WawartsCard(
                cornerRadius = WawartsRadius.Card,
                padding = PaddingValues(18.dp)
            ) {
                Text(
                    text = "Income Allocation Split",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Text(
                    text = if (stats.incomeSplit.totalIncomeMinor > 0L) {
                        "How your income was allocated this period"
                    } else {
                        "Outflow breakdown across living, debt, and savings"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary
                )
                Spacer(Modifier.height(14.dp))
                IncomeSplitChart(
                    split = stats.incomeSplit,
                    currencySymbol = sym,
                    hideBalances = hide
                )
            }
        }

        // 2. Spending Breakdown Bar Chart Card
        item(contentType = "spending_bars") {
            WawartsCard(
                luminousHero = true,
                cornerRadius = WawartsRadius.Hero,
                padding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (barChartMode == 0) "Spending Breakdown" else "6-Month Cash Flow",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                }
                Spacer(Modifier.height(12.dp))
                SegmentedPillBar(
                    options = listOf("Period Bars", "6M Spent vs In"),
                    selectedIndex = barChartMode,
                    onSelect = { barChartMode = it }
                )
                Spacer(Modifier.height(14.dp))
                SpendingBarChart(
                    points = if (barChartMode == 0) stats.periodBars else stats.monthlyTrendBars,
                    currencySymbol = sym,
                    hideBalances = hide,
                    showIncomeBars = barChartMode == 1
                )
            }
        }

        // 3. By Category Donut Chart + Clickable Rows
        if (stats.categoryBreakdown.isEmpty()) {
            item(contentType = "empty_state") {
                EmptyStateCard(
                    icon = Icons.Rounded.BarChart,
                    title = "No spending data in this period",
                    subtitle = "Record expenses to see your category ring chart, spending pace, and top categories.",
                    actionLabel = "Log Expense",
                    onAction = onLogExpense
                )
            }
        } else {
            item(contentType = "by_category") {
                val showMonthlyLimits = state.statsRange == StatsRange.THIS_MONTH ||
                    state.statsRange == StatsRange.CURRENT_CYCLE
                WawartsCard(
                    cornerRadius = WawartsRadius.Card,
                    padding = PaddingValues(vertical = 18.dp, horizontal = 10.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = "By Category",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Tap a slice or row to inspect transactions",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                        CategoryDonutChart(
                            categories = stats.categoryBreakdown,
                            totalSpentMinor = stats.totalSpentMinor,
                            currencySymbol = sym,
                            hideBalances = hide,
                            selectedCategoryId = selectedDonutCatId,
                            onSelectCategory = { selectedDonutCatId = it?.categoryId }
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .height(1.dp)
                            .background(colors.border)
                    )
                    Spacer(Modifier.height(6.dp))

                    stats.categoryBreakdown.forEachIndexed { idx, cat ->
                        val isHighlighted = selectedDonutCatId == cat.categoryId
                        val catColor = Color(cat.colorHex)
                        val limit = cat.monthlyLimitMinor
                        val limitRatio = if (limit != null && limit > 0L) {
                            (cat.spentMinor.toFloat() / limit.toFloat()).coerceIn(0f, 1.5f)
                        } else null

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(WawartsRadius.Control))
                                .background(if (isHighlighted) colors.surfaceElevated else Color.Transparent)
                                .clickable { onSelectCategory(cat) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = WawartsIcons.byKey(cat.iconKey),
                                tint = legibleColorOnSurface(catColor, colors.isDark),
                                size = 36.dp,
                                iconSize = 18.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    TabularMoneyText(
                                        amountMinor = cat.spentMinor,
                                        symbol = sym,
                                        hide = hide,
                                        fontSize = 14.sp,
                                        showDecimalsIfZero = false
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${cat.transactionCount} txn${if (cat.transactionCount == 1) "" else "s"} · ${(cat.shareFraction * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = NumericFontFeatures
                                        ),
                                        color = colors.textTertiary
                                    )
                                    if (limit != null && limit > 0L && showMonthlyLimits) {
                                        val over = cat.spentMinor > limit
                                        Text(
                                            text = "Limit ${MoneyFormatter.format(limit, sym, hide, false)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFeatureSettings = NumericFontFeatures
                                            ),
                                            color = if (over) colors.negative else colors.textSecondary
                                        )
                                    }
                                }
                                if (limitRatio != null && showMonthlyLimits) {
                                    Spacer(Modifier.height(5.dp))
                                    val barColor = when {
                                        limitRatio >= 1f -> colors.negative
                                        limitRatio >= 0.8f -> colors.warning
                                        else -> catColor
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(WawartsRadius.Pill))
                                            .background(colors.surfaceElevated)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(limitRatio.coerceAtMost(1f))
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(WawartsRadius.Pill))
                                                .background(barColor)
                                        )
                                    }
                                }
                            }
                        }
                        if (idx < stats.categoryBreakdown.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .height(1.dp)
                                    .background(colors.border.copy(alpha = 0.5f))
                            )
                        }
                    }
                }
            }
        }

        // 4. Daily Burn Rate & Spending Pace Card
        if (stats.pacePoints.isNotEmpty()) {
            item(contentType = "spending_pace") {
                val latestPace = stats.pacePoints.last()
                val hasPaceTarget = latestPace.targetCumulativeMinor > 0L
                val onTrack = latestPace.cumulativeSpentMinor <= latestPace.targetCumulativeMinor
                WawartsCard(
                    cornerRadius = WawartsRadius.Card,
                    padding = PaddingValues(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Burn & Spending Pace",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Cumulative spend against linear target",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textTertiary
                            )
                        }
                        if (hasPaceTarget) {
                            Spacer(Modifier.width(8.dp))
                            StatusPill(
                                text = if (onTrack) "On Track" else "Above Pace",
                                tint = if (onTrack) colors.positive else colors.warning
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    SpendingPaceChart(
                        points = stats.pacePoints,
                        dailyAverageMinor = stats.dailyAverageSpentMinor,
                        safeDailyMinor = stats.safeDailySpendMinor,
                        currencySymbol = sym,
                        hideBalances = hide
                    )
                }
            }
        }

        // 5. Debt vs Savings 6-Month Trend Card
        if (stats.debtSavingsTrends.isNotEmpty()) {
            item(contentType = "debt_savings_trend") {
                WawartsCard(
                    cornerRadius = WawartsRadius.Card,
                    padding = PaddingValues(18.dp)
                ) {
                    Text(
                        text = "Debt vs Savings Trend",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "6-month outstanding debt against total savings",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary
                    )
                    Spacer(Modifier.height(14.dp))
                    DebtSavingsTrendChart(
                        points = stats.debtSavingsTrends,
                        currencySymbol = sym,
                        hideBalances = hide
                    )
                }
            }
        }

        // 6. Most Used Wallets Breakdown Card
        if (stats.accountBreakdown.isNotEmpty()) {
            item(contentType = "section_header") {
                SectionHeader(
                    title = "Most Used Wallets",
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
            item(contentType = "wallet_breakdown") {
                WawartsCard(
                    cornerRadius = WawartsRadius.Card,
                    padding = PaddingValues(16.dp)
                ) {
                    stats.accountBreakdown.forEachIndexed { idx, acc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(acc.colorHex))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = acc.accountName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${(acc.shareFraction * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = NumericFontFeatures
                                        ),
                                        color = colors.textTertiary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    TabularMoneyText(
                                        amountMinor = acc.spentMinor,
                                        symbol = sym,
                                        hide = hide,
                                        fontSize = 14.sp,
                                        showDecimalsIfZero = false
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                                        .background(colors.surfaceElevated)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(acc.shareFraction.coerceIn(0.03f, 1f))
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(WawartsRadius.Pill))
                                            .background(Color(acc.colorHex))
                                    )
                                }
                            }
                        }
                        if (idx < stats.accountBreakdown.lastIndex) {
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val pillShape = RoundedCornerShape(WawartsRadius.Pill)
    Surface(
        shape = pillShape,
        color = if (selected) colors.accentSoft else colors.surfaceCard,
        border = when {
            colors.isDark -> BorderStroke(
                1.dp,
                if (selected) colors.accent.copy(alpha = 0.55f) else colors.border
            )
            selected -> BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
            else -> null
        },
        modifier = Modifier
            .clip(pillShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) colors.accent else colors.textSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun StatKpiTile(
    label: String,
    amountMinor: Long,
    symbol: String,
    hide: Boolean,
    valueColor: Color,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    WawartsCard(
        modifier = modifier,
        cornerRadius = WawartsRadius.Card,
        padding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(7.dp))
        TabularMoneyText(
            amountMinor = amountMinor,
            symbol = symbol,
            hide = hide,
            color = valueColor,
            fontSize = 17.sp,
            showDecimalsIfZero = false
        )
    }
}
