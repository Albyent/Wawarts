package app.dats.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dats.domain.CategorySpendSummary
import app.dats.domain.MoneyFormatter
import app.dats.domain.StatsRange
import app.dats.ui.DatsUiState
import app.dats.ui.components.CategoryDonutChart
import app.dats.ui.components.DatsCard
import app.dats.ui.components.DatsIcons
import app.dats.ui.components.EmptyStateCard
import app.dats.ui.components.IconBadge
import app.dats.ui.components.SectionHeader
import app.dats.ui.components.SegmentedPillBar
import app.dats.ui.components.SpendingBarChart
import app.dats.ui.components.TabularMoneyText
import app.dats.ui.theme.DatsThemeTokens

@Composable
fun StatsScreen(
    state: DatsUiState,
    onSelectRange: (StatsRange) -> Unit,
    onSelectCategory: (CategorySpendSummary) -> Unit
) {
    val colors = DatsThemeTokens.colors
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances
    val stats = state.stats

    var barChartMode by remember { mutableIntStateOf(0) } // 0 = Period spending, 1 = 6M Spent vs Income
    var selectedDonutCatId by remember(stats.range) { mutableStateOf<Long?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Statistics",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = stats.rangeSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        // Date Range Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatsRange.entries.forEach { range ->
                    val selected = range == state.statsRange
                    val pillShape = RoundedCornerShape(999.dp)
                    Surface(
                        shape = pillShape,
                        color = if (selected) colors.accentSoft else colors.surfaceCard,
                        border = if (colors.isDark) BorderStroke(1.dp, if (selected) colors.accent.copy(alpha = 0.5f) else colors.border) else null,
                        modifier = Modifier
                            .clip(pillShape)
                            .clickable { onSelectRange(range) }
                    ) {
                        Text(
                            text = range.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) colors.accent else colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }

        // 2x2 Bento KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiTile(
                        label = "Total Spent",
                        amountMinor = stats.totalSpentMinor,
                        symbol = sym,
                        hide = hide,
                        valueColor = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiTile(
                        label = "Total Income",
                        amountMinor = stats.totalIncomeMinor,
                        symbol = sym,
                        hide = hide,
                        valueColor = colors.positive,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiTile(
                        label = "Net Cash Flow",
                        amountMinor = stats.netCashFlowMinor,
                        symbol = sym,
                        hide = hide,
                        valueColor = if (stats.netCashFlowMinor >= 0L) colors.positive else colors.negative,
                        showPlus = true,
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiTile(
                        label = "Daily Average",
                        amountMinor = stats.dailyAverageSpentMinor,
                        symbol = sym,
                        hide = hide,
                        valueColor = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Bar Chart Card
        item {
            DatsCard(
                luminousHero = true,
                cornerRadius = 22.dp,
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

        // Donut / Pie Chart + Category Breakdown
        if (stats.categoryBreakdown.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.BarChart,
                    title = "No spending data in this period",
                    subtitle = "Record expenses to see your category pie chart, spending bars, and top categories."
                )
            }
        } else {
            item {
                DatsCard(padding = PaddingValues(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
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
                    }

                    Spacer(Modifier.height(12.dp))

                    CategoryDonutChart(
                        categories = stats.categoryBreakdown,
                        totalSpentMinor = stats.totalSpentMinor,
                        currencySymbol = sym,
                        hideBalances = hide,
                        selectedCategoryId = selectedDonutCatId,
                        onSelectCategory = { selectedDonutCatId = it?.categoryId }
                    )

                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.border)
                    )
                    Spacer(Modifier.height(6.dp))

                    stats.categoryBreakdown.forEachIndexed { idx, cat ->
                        val isHighlighted = selectedDonutCatId == cat.categoryId
                        val limit = cat.monthlyLimitMinor
                        val limitRatio = if (limit != null && limit > 0L) {
                            (cat.spentMinor.toFloat() / limit.toFloat()).coerceIn(0f, 1.5f)
                        } else null

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isHighlighted) colors.surfaceElevated else Color.Transparent)
                                .clickable { onSelectCategory(cat) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = DatsIcons.byKey(cat.iconKey),
                                tint = Color(cat.colorHex),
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
                                        text = "${cat.transactionCount} txn${if (cat.transactionCount == 1) "" else "s"} · ${(cat.shareFraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textTertiary
                                    )
                                    if (limit != null && limit > 0L && state.statsRange == StatsRange.THIS_MONTH) {
                                        val over = cat.spentMinor > limit
                                        Text(
                                            text = "Limit ${MoneyFormatter.format(limit, sym, hide, false)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (over) colors.negative else colors.textSecondary
                                        )
                                    }
                                }
                                if (limitRatio != null && state.statsRange == StatsRange.THIS_MONTH) {
                                    Spacer(Modifier.height(5.dp))
                                    val barColor = when {
                                        limitRatio >= 1f -> colors.negative
                                        limitRatio >= 0.8f -> colors.warning
                                        else -> Color(cat.colorHex)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(colors.surfaceElevated)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(limitRatio.coerceAtMost(1f))
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(2.dp))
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
                                    .height(1.dp)
                                    .background(colors.border.copy(alpha = 0.5f))
                            )
                        }
                    }
                }
            }
        }

        // Spending by Wallet / Bank
        if (stats.accountBreakdown.isNotEmpty()) {
            item {
                SectionHeader(title = "Most Used Wallets")
            }
            item {
                DatsCard(padding = PaddingValues(16.dp)) {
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
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = acc.accountName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary
                                    )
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
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(colors.surfaceElevated)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(acc.shareFraction.coerceIn(0.03f, 1f))
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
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
private fun StatKpiTile(
    label: String,
    amountMinor: Long,
    symbol: String,
    hide: Boolean,
    valueColor: Color,
    showPlus: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = DatsThemeTokens.colors
    DatsCard(modifier = modifier, padding = PaddingValues(16.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textTertiary
        )
        Spacer(Modifier.height(6.dp))
        TabularMoneyText(
            amountMinor = amountMinor,
            symbol = symbol,
            hide = hide,
            color = valueColor,
            fontSize = 17.sp,
            showPlus = showPlus,
            showDecimalsIfZero = false
        )
    }
}
