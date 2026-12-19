package app.wawarts.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.AccountType
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.CategorySpendSummary
import app.wawarts.domain.CycleViewMode
import app.wawarts.domain.DateFormatters
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.TransactionItem
import app.wawarts.domain.TransactionType
import app.wawarts.ui.WawartsUiState
import app.wawarts.ui.components.EmptyStateCard
import app.wawarts.ui.components.HeroAmountText
import app.wawarts.ui.components.IconBadge
import app.wawarts.ui.components.SectionHeader
import app.wawarts.ui.components.StatusPill
import app.wawarts.ui.components.TabularMoneyText
import app.wawarts.ui.components.WawartsBrandMark
import app.wawarts.ui.components.WawartsCard
import app.wawarts.ui.components.WawartsIcons
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens
import app.wawarts.ui.theme.legibleColorOnSurface
import kotlin.math.roundToInt
import java.time.Instant
import java.time.ZoneId

@Composable
fun HomeScreen(
    state: WawartsUiState,
    onToggleHideBalances: () -> Unit,
    onToggleCycleViewMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditBudget: () -> Unit,
    onQuickAddTransaction: (TransactionType) -> Unit,
    onQuickAddLoan: () -> Unit,
    onStartPaydayFlow: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenAccountLedger: (AccountWithBalance) -> Unit,
    onOpenLoans: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenStats: () -> Unit,
    onSelectCategory: (CategorySpendSummary) -> Unit,
    onEditTransaction: (TransactionItem) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val ov = state.overview
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances
    val activeAccounts = state.accounts.filter { !it.isArchived }
    val spendingWallets = activeAccounts.filter {
        it.type != AccountType.SAVINGS && it.type != AccountType.CREDIT_CARD
    }
    val savingsCount = activeAccounts.count { it.type == AccountType.SAVINGS }

    val paydayMode = state.settings.paydayChecklistEnabled
    val cycleSubtext = if (paydayMode && state.activePaydayCycle != null && state.settings.cycleViewMode == CycleViewMode.PAYDAY_CYCLE) {
        "${ov.activeCycleLabel} · Day ${ov.activeCycleDaysElapsed}"
    } else {
        ov.activeCycleLabel
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(top = 10.dp, bottom = 104.dp + navBottom),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Editorial Top Header with Brand Mark & Cycle Pill
        item(contentType = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    WawartsBrandMark(size = 32.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Wawarts",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (paydayMode && state.activePaydayCycle != null) {
                                        Modifier.clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleCycleViewMode()
                                        }
                                    } else Modifier
                                )
                                .padding(end = 6.dp, top = 1.dp, bottom = 1.dp)
                        ) {
                            Text(
                                text = cycleSubtext,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = NumericFontFeatures
                                ),
                                color = colors.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderIconCircle(
                        icon = if (hide) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (hide) "Show balances" else "Hide balances",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleHideBalances()
                        }
                    )
                    HeaderIconCircle(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        onClick = onOpenSettings
                    )
                }
            }
        }

        // Hero Balance Card (Free-to-Spend when Payday Checklist is ON, Spendable / Left to Spend when OFF)
        item(contentType = "hero_card") {
            val heroAmountMinor = if (paydayMode) ov.freeToSpendMinor else ov.leftToSpendMinor
            val heroOverdrawn = heroAmountMinor < 0L
            val heroTitle = when {
                paydayMode -> "FREE TO SPEND"
                ov.monthlyBudgetMinor > 0L -> "LEFT TO SPEND"
                else -> "SPENDABLE CASH"
            }
            WawartsCard(
                modifier = Modifier.padding(horizontal = 14.dp),
                onClick = onEditBudget,
                luminousHero = true,
                accentGlowColor = if (heroOverdrawn) colors.negative else colors.accent,
                cornerRadius = WawartsRadius.Hero,
                padding = PaddingValues(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = heroTitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.1.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colors.textSecondary
                    )
                    StatusPill(
                        text = if (ov.monthlyBudgetMinor > 0L) {
                            "Budget ${MoneyFormatter.formatCompact(ov.monthlyBudgetMinor, sym, hide)}"
                        } else {
                            "Set budget"
                        },
                        tint = legibleColorOnSurface(colors.accent, colors.isDark)
                    )
                }

                Spacer(Modifier.height(10.dp))

                HeroAmountText(
                    amountMinor = heroAmountMinor,
                    symbol = sym,
                    hide = hide,
                    color = if (heroOverdrawn) colors.negative else colors.textPrimary,
                    mainSize = 38.sp
                )

                Spacer(Modifier.height(6.dp))

                val paceSummary = when {
                    heroOverdrawn && paydayMode -> "Reserved obligations exceed spendable wallets · ${ov.activeCycleDaysRemaining}d left"
                    heroAmountMinor > 0L -> "${MoneyFormatter.format(ov.dailySafeSpendMinor, sym, hide, false)}/day safe · ${ov.activeCycleDaysRemaining}d left"
                    else -> "${ov.activeCycleDaysRemaining}d left · Log income or wallet balance"
                }
                Text(
                    text = paceSummary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = NumericFontFeatures
                    ),
                    color = if (heroOverdrawn) colors.negative else colors.textSecondary
                )

                val denominator = when {
                    ov.monthlyBudgetMinor > 0L -> ov.monthlyBudgetMinor
                    ov.spendableCashMinor + ov.monthlySpentMinor > 0L -> ov.spendableCashMinor + ov.monthlySpentMinor
                    else -> 1L
                }
                val rawSpentRatio = (ov.monthlySpentMinor.toFloat() / denominator.toFloat()).coerceIn(0f, 1f)
                val animatedRatio by animateFloatAsState(
                    targetValue = rawSpentRatio.coerceAtLeast(if (ov.monthlySpentMinor > 0L) 0.04f else 0f),
                    animationSpec = tween(520, easing = FastOutSlowInEasing),
                    label = "heroSpentBar"
                )
                val barTint = when {
                    heroOverdrawn -> colors.negative
                    ov.monthlyBudgetMinor > 0L && rawSpentRatio >= 0.95f -> colors.negative
                    ov.monthlyBudgetMinor > 0L && rawSpentRatio >= 0.78f -> colors.warning
                    ov.monthlyBudgetMinor == 0L && ov.spendableCashMinor < 0L -> colors.negative
                    else -> colors.accent
                }

                Spacer(Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                        .background(colors.surfaceElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .graphicsLayer {
                                scaleX = animatedRatio
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .clip(RoundedCornerShape(WawartsRadius.Pill))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(barTint.copy(alpha = 0.78f), barTint)
                                )
                            )
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Crisp 3-metric ledger readout: Liquid Spendable | Cycle Spent | Reserved
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceElevated.copy(alpha = if (colors.isDark) 0.55f else 0.85f))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenWallets)
                    ) {
                        Text(
                            text = "Spendable",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary
                        )
                        Spacer(Modifier.height(3.dp))
                        TabularMoneyText(
                            amountMinor = ov.spendableCashMinor,
                            symbol = sym,
                            hide = hide,
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            showDecimalsIfZero = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(colors.borderStrong.copy(alpha = 0.6f))
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenStats)
                    ) {
                        Text(
                            text = "Spent",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary
                        )
                        Spacer(Modifier.height(3.dp))
                        TabularMoneyText(
                            amountMinor = ov.monthlySpentMinor,
                            symbol = sym,
                            hide = hide,
                            color = if (ov.monthlySpentMinor > 0L) colors.textPrimary else colors.textSecondary,
                            fontSize = 14.sp,
                            showDecimalsIfZero = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(colors.borderStrong.copy(alpha = 0.6f))
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenLoans)
                    ) {
                        Text(
                            text = if (paydayMode) "Reserved" else "After loans",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary
                        )
                        Spacer(Modifier.height(3.dp))
                        TabularMoneyText(
                            amountMinor = if (paydayMode) ov.reservedForObligationsMinor else ov.spendableAfterLoansMinor,
                            symbol = sym,
                            hide = hide,
                            color = if (paydayMode) {
                                if (ov.reservedForObligationsMinor > 0L) colors.warning else colors.positive
                            } else {
                                if (ov.spendableAfterLoansMinor < 0L) colors.negative else colors.positive
                            },
                            fontSize = 14.sp,
                            showDecimalsIfZero = false
                        )
                    }
                }
            }
        }

        // Compact 1-row Payday Checklist Progress Strip (keeps Savings & I Owe visible above bottom nav)
        if (paydayMode && ov.uncheckedPaydayItemsCount > 0 && state.activePaydayCycle != null) {
            item(contentType = "payday_strip") {
                val cycle = state.activePaydayCycle
                val done = cycle.completedCount
                val total = cycle.totalCount.coerceAtLeast(1)
                val progress = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                WawartsCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    onClick = onOpenLoans,
                    cornerRadius = WawartsRadius.Card,
                    padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Checklist,
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Payday Checklist · $done/$total",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = NumericFontFeatures
                            ),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${MoneyFormatter.format(cycle.totalReservedUnpaidMinor, sym, hide, false)} left",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = NumericFontFeatures
                            ),
                            color = legibleColorOnSurface(colors.warning, colors.isDark)
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(WawartsRadius.Pill))
                            .background(colors.surfaceElevated)
                    ) {
                        if (done > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress.coerceAtLeast(0.05f))
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(WawartsRadius.Pill))
                                    .background(colors.accent)
                            )
                        }
                    }
                }
            }
        } else if (state.stipendPlan.totalPlannedLoansMinor > 0L || state.stipendPlan.totalPlannedBillsMinor > 0L) {
            item(contentType = "payday_strip") {
                val plan = state.stipendPlan
                val totalObligations = plan.totalPlannedLoansMinor + plan.totalPlannedBillsMinor
                val count = plan.allGroups.count { it.plannedPayoffMinor > 0 } + plan.includedRecurringBills.size
                WawartsCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    onClick = if (paydayMode) onStartPaydayFlow else onOpenLoans,
                    luminousHero = true,
                    accentGlowColor = if (plan.shortfallMinor > 0L) colors.negative else colors.accent,
                    cornerRadius = WawartsRadius.Hero,
                    padding = PaddingValues(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (paydayMode) "NEXT PAYDAY SET-ASIDE" else "UPCOMING LOAN SET-ASIDE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.9.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = colors.accent
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${MoneyFormatter.format(totalObligations, sym, hide, false)} across $count obligation${if (count == 1) "" else "s"}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFeatureSettings = NumericFontFeatures
                                ),
                                color = colors.textPrimary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            text = if (paydayMode) "Log Payday" else "View plan",
                            tint = legibleColorOnSurface(colors.accent, colors.isDark)
                        )
                    }
                }
            }
        }

        // Quick Actions Row
        item(contentType = "quick_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AiryQuickAction(
                    icon = Icons.Rounded.ArrowUpward,
                    label = "Expense",
                    tint = colors.negative,
                    onClick = { onQuickAddTransaction(TransactionType.EXPENSE) }
                )
                AiryQuickAction(
                    icon = Icons.Rounded.ArrowDownward,
                    label = if (paydayMode) "Payday" else "Income",
                    tint = colors.positive,
                    onClick = {
                        if (paydayMode) onStartPaydayFlow() else onQuickAddTransaction(TransactionType.INCOME)
                    }
                )
                AiryQuickAction(
                    icon = Icons.Rounded.SwapHoriz,
                    label = "Transfer",
                    tint = colors.info,
                    onClick = { onQuickAddTransaction(TransactionType.TRANSFER) }
                )
                AiryQuickAction(
                    icon = Icons.Rounded.Handshake,
                    label = "Loan",
                    tint = colors.warning,
                    onClick = onQuickAddLoan
                )
            }
        }

        // Spending Wallets Strip
        if (spendingWallets.isNotEmpty()) {
            item(contentType = "wallets_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Wallets",
                        actionLabel = "All accounts",
                        onActionClick = onOpenWallets,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(spendingWallets, key = { it.id }, contentType = { "mini_wallet" }) { acc ->
                            MiniWalletCard(
                                account = acc,
                                symbol = sym,
                                hide = hide,
                                onClick = { onOpenAccountLedger(acc) }
                            )
                        }
                    }
                }
            }
        }

        // Savings & Loans Glance Row
        item(contentType = "glance_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WawartsCard(
                    onClick = onOpenWallets,
                    modifier = Modifier.weight(1f),
                    cornerRadius = WawartsRadius.Card,
                    padding = PaddingValues(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconBadge(icon = Icons.Rounded.Savings, tint = colors.info, size = 34.dp, iconSize = 18.dp)
                        Text(
                            text = "Savings",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    TabularMoneyText(
                        amountMinor = ov.totalSavingsMinor,
                        symbol = sym,
                        hide = hide,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        showDecimalsIfZero = false
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (savingsCount > 0) "$savingsCount pocket${if (savingsCount == 1) "" else "s"} · Protected" else "Add savings",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                WawartsCard(
                    onClick = onOpenLoans,
                    modifier = Modifier.weight(1f),
                    cornerRadius = WawartsRadius.Card,
                    padding = PaddingValues(18.dp),
                    borderColor = if (ov.overdueLoanCount > 0) colors.negative.copy(alpha = 0.45f) else colors.border
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.Handshake,
                            tint = if (ov.totalOwedMinor > 0L) colors.negative else colors.positive,
                            size = 34.dp,
                            iconSize = 18.dp
                        )
                        Text(
                            text = "I Owe",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    TabularMoneyText(
                        amountMinor = ov.totalOwedMinor,
                        symbol = sym,
                        hide = hide,
                        color = if (ov.totalOwedMinor > 0L) colors.negative else colors.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        showDecimalsIfZero = false
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = when {
                            ov.overdueLoanCount > 0 -> "${ov.overdueLoanCount} overdue · Plan"
                            ov.totalLentMinor > 0L -> "Owed to me ${MoneyFormatter.formatCompact(ov.totalLentMinor, sym, hide)}"
                            else -> "Payoff planner"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        color = if (ov.overdueLoanCount > 0) colors.negative else colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Top Spending Categories
        if (ov.topCategories.isNotEmpty()) {
            item(contentType = "section_header") {
                SectionHeader(
                    title = "Top Spending",
                    actionLabel = "All stats",
                    onActionClick = onOpenStats,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item(contentType = "top_spending") {
                WawartsCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    cornerRadius = WawartsRadius.Card,
                    padding = PaddingValues(vertical = 10.dp, horizontal = 10.dp)
                ) {
                    ov.topCategories.forEachIndexed { idx, cat ->
                        val catColor = Color(cat.colorHex)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(WawartsRadius.Control))
                                .clickable { onSelectCategory(cat) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = WawartsIcons.byKey(cat.iconKey),
                                tint = legibleColorOnSurface(catColor, colors.isDark),
                                size = 38.dp,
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
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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
                                Spacer(Modifier.height(7.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(WawartsRadius.Pill))
                                            .background(colors.surfaceElevated)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(cat.shareFraction.coerceIn(0.04f, 1f))
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(WawartsRadius.Pill))
                                                .background(catColor)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "${(cat.shareFraction * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = NumericFontFeatures
                                        ),
                                        color = colors.textTertiary
                                    )
                                }
                            }
                        }
                        if (idx < ov.topCategories.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .height(1.dp)
                                    .background(colors.border.copy(alpha = 0.55f))
                            )
                        }
                    }
                }
            }
        }

        // Recent Activity -> See All opens full Activity Ledger
        item(contentType = "section_header") {
            SectionHeader(
                title = "Recent Activity",
                actionLabel = if (ov.recentTransactions.isNotEmpty()) "See all" else null,
                onActionClick = onOpenActivity,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        if (ov.recentTransactions.isEmpty()) {
            item(contentType = "empty_state") {
                EmptyStateCard(
                    icon = Icons.Rounded.Add,
                    title = "No transactions yet",
                    subtitle = "Tap + below to log your first expense, payday, or wallet transfer.",
                    actionLabel = "Log Expense",
                    onAction = { onQuickAddTransaction(TransactionType.EXPENSE) },
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        } else {
            item(contentType = "recent_activity") {
                WawartsCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    cornerRadius = WawartsRadius.Card,
                    padding = PaddingValues(vertical = 8.dp, horizontal = 16.dp)
                ) {
                    val recentSix = ov.recentTransactions.take(6)
                    recentSix.forEachIndexed { idx, tx ->
                        TransactionRow(
                            tx = tx,
                            symbol = sym,
                            hide = hide,
                            onClick = { onEditTransaction(tx) }
                        )
                        if (idx < recentSix.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(colors.border.copy(alpha = 0.55f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderIconCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val shadowMod = if (!colors.isDark) {
        Modifier.shadow(5.dp, CircleShape, ambientColor = colors.shadowAmbient, spotColor = colors.shadowSpot)
    } else Modifier
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = colors.surfaceCard,
            border = if (colors.isDark) BorderStroke(1.dp, colors.border) else null,
            modifier = Modifier
                .size(38.dp)
                .then(shadowMod)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun AiryQuickAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(tint.copy(alpha = if (colors.isDark) 0.15f else 0.11f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = colors.textSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniWalletCard(
    account: AccountWithBalance,
    symbol: String,
    hide: Boolean,
    onClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val rawTint = Color(account.colorHex)
    val legibleTint = legibleColorOnSurface(rawTint, colors.isDark)
    val icon = if (account.iconKey.isNotBlank()) {
        WawartsIcons.iconFor(account.iconKey)
    } else {
        WawartsIcons.forAccountType(account.type)
    }
    val shape = RoundedCornerShape(WawartsRadius.Card)
    val shadowMod = if (!colors.isDark) {
        Modifier.shadow(6.dp, shape, ambientColor = colors.shadowAmbient, spotColor = colors.shadowSpot)
    } else Modifier

    Surface(
        modifier = Modifier
            .width(156.dp)
            .then(shadowMod)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = colors.surfaceCard,
        border = if (colors.isDark) BorderStroke(1.dp, colors.border) else null
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(WawartsRadius.Chip))
                        .background(rawTint.copy(alpha = if (colors.isDark) 0.16f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = legibleTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (!account.name.equals(account.type.label, ignoreCase = true)) {
                    Text(
                        text = account.type.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = account.name,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            TabularMoneyText(
                amountMinor = account.currentBalanceMinor,
                symbol = symbol,
                hide = hide,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                showDecimalsIfZero = false
            )
        }
    }
}

@Composable
fun TransactionRow(
    tx: TransactionItem,
    symbol: String,
    hide: Boolean,
    onClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val (icon, tint) = when (tx.type) {
        TransactionType.TRANSFER -> Icons.Rounded.SwapHoriz to colors.info
        TransactionType.INCOME -> (tx.categoryIconKey?.let { WawartsIcons.byKey(it) } ?: Icons.Rounded.ArrowDownward) to colors.positive
        TransactionType.REFUND -> (tx.categoryIconKey?.let { WawartsIcons.byKey(it) } ?: Icons.Rounded.ArrowDownward) to colors.positive
        TransactionType.DEBT_PAYMENT -> Icons.Rounded.Handshake to colors.warning
        TransactionType.DEBT_COLLECTION -> Icons.Rounded.Handshake to colors.positive
        TransactionType.ADJUSTMENT -> Icons.Rounded.SwapHoriz to colors.textSecondary
        TransactionType.EXPENSE -> WawartsIcons.byKey(tx.categoryIconKey) to (
            tx.categoryColorHex?.let { legibleColorOnSurface(Color(it), colors.isDark) } ?: colors.textSecondary
        )
    }
    val title = when {
        tx.note.isNotBlank() -> tx.note
        tx.type == TransactionType.TRANSFER -> "${tx.accountName} → ${tx.toAccountName ?: "Account"}"
        !tx.categoryName.isNullOrBlank() -> tx.categoryName
        else -> tx.type.label
    }
    val dateStr = DateFormatters.formatDayHeader(
        Instant.ofEpochMilli(tx.timestampEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
    )
    val subtitle = when (tx.type) {
        TransactionType.TRANSFER -> buildList {
            if (tx.note.isNotBlank()) add("${tx.accountName} → ${tx.toAccountName ?: ""}")
            if (tx.feeMinor > 0L) add("Fee ${MoneyFormatter.format(tx.feeMinor, symbol, hide, false)}")
            if (tx.note.isBlank() && tx.feeMinor == 0L) add("Transfer")
            add(dateStr)
        }.joinToString(" · ")
        TransactionType.DEBT_PAYMENT, TransactionType.DEBT_COLLECTION, TransactionType.ADJUSTMENT ->
            listOfNotNull(tx.type.label, tx.accountName, dateStr).joinToString(" · ")
        else -> listOfNotNull(tx.categoryName, tx.accountName, dateStr).joinToString(" · ")
    }

    val signedAmount = when (tx.type) {
        TransactionType.EXPENSE, TransactionType.DEBT_PAYMENT -> -tx.amountMinor
        TransactionType.INCOME, TransactionType.REFUND, TransactionType.DEBT_COLLECTION -> tx.amountMinor
        TransactionType.TRANSFER -> tx.amountMinor
        TransactionType.ADJUSTMENT -> tx.amountMinor
    }
    val amountColor = when (tx.type) {
        TransactionType.INCOME, TransactionType.REFUND, TransactionType.DEBT_COLLECTION -> colors.positive
        TransactionType.TRANSFER -> colors.info
        TransactionType.DEBT_PAYMENT -> colors.warning
        TransactionType.ADJUSTMENT -> if (tx.amountMinor >= 0L) colors.positive else colors.negative
        TransactionType.EXPENSE -> colors.textPrimary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WawartsRadius.Control))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = tint, size = 38.dp, iconSize = 18.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFeatureSettings = NumericFontFeatures
                ),
                color = colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        TabularMoneyText(
            amountMinor = signedAmount,
            symbol = symbol,
            hide = hide,
            color = amountColor,
            fontSize = 14.sp,
            showPlus = tx.type == TransactionType.INCOME || tx.type == TransactionType.REFUND || tx.type == TransactionType.DEBT_COLLECTION || (tx.type == TransactionType.ADJUSTMENT && tx.amountMinor > 0L),
            showDecimalsIfZero = false
        )
    }
}
