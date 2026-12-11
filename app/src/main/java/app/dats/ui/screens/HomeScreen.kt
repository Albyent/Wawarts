package app.dats.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dats.domain.AccountType
import app.dats.domain.AccountWithBalance
import app.dats.domain.CategorySpendSummary
import app.dats.domain.DateFormatters
import app.dats.domain.MoneyFormatter
import app.dats.domain.TransactionItem
import app.dats.domain.TransactionType
import app.dats.ui.DatsUiState
import app.dats.ui.components.DatsCard
import app.dats.ui.components.DatsIcons
import app.dats.ui.components.EmptyStateCard
import app.dats.ui.components.HeroAmountText
import app.dats.ui.components.IconBadge
import app.dats.ui.components.SectionHeader
import app.dats.ui.components.StatusPill
import app.dats.ui.components.TabularMoneyText
import app.dats.ui.components.WawartsBrandMark
import app.dats.ui.theme.DatsThemeTokens
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    state: DatsUiState,
    onToggleHideBalances: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditBudget: () -> Unit,
    onQuickAddTransaction: (TransactionType) -> Unit,
    onQuickAddLoan: () -> Unit,
    onOpenWallets: () -> Unit,
    onOpenLoans: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenStats: () -> Unit,
    onSelectCategory: (CategorySpendSummary) -> Unit,
    onEditTransaction: (TransactionItem) -> Unit
) {
    val colors = DatsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val ov = state.overview
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances
    val monthLabel = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy"))
    val activeAccounts = state.accounts.filter { !it.isArchived }
    // Keep Savings pockets separated/hidden from the daily Wallets strip
    val spendingWallets = activeAccounts.filter {
        it.type != AccountType.SAVINGS && it.type != AccountType.CREDIT_CARD
    }
    val savingsCount = activeAccounts.count { it.type == AccountType.SAVINGS }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(top = 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Editorial Top Header with Brand Mark
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WawartsBrandMark(size = 32.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Wawarts",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                        Text(
                            text = monthLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        // Hero Spendable Balance Card
        item {
            DatsCard(
                modifier = Modifier.padding(horizontal = 14.dp),
                onClick = onEditBudget,
                luminousHero = true,
                cornerRadius = 22.dp,
                padding = PaddingValues(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (ov.monthlyBudgetMinor > 0L) "LEFT TO SPEND" else "SPENDABLE CASH",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.1.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colors.textSecondary
                    )
                    StatusPill(
                        text = if (ov.monthlyBudgetMinor > 0L) "Edit budget" else "Set budget",
                        tint = colors.accent
                    )
                }

                Spacer(Modifier.height(10.dp))

                HeroAmountText(
                    amountMinor = ov.leftToSpendMinor,
                    symbol = sym,
                    hide = hide,
                    mainSize = 38.sp
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = if (ov.leftToSpendMinor > 0L) {
                        "${MoneyFormatter.format(ov.dailySafeSpendMinor, sym, hide, false)}/day safe · ${ov.daysLeftInMonth}d left"
                    } else {
                        "${ov.daysLeftInMonth}d left in month · Log income or wallet balance"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )

                val denominator = when {
                    ov.monthlyBudgetMinor > 0L -> ov.monthlyBudgetMinor
                    ov.spendableCashMinor + ov.monthlySpentMinor > 0L -> ov.spendableCashMinor + ov.monthlySpentMinor
                    else -> 1L
                }
                val spentRatio = (ov.monthlySpentMinor.toFloat() / denominator.toFloat()).coerceIn(0f, 1f)
                val barTint = when {
                    ov.monthlyBudgetMinor > 0L && spentRatio >= 0.95f -> colors.negative
                    ov.monthlyBudgetMinor > 0L && spentRatio >= 0.78f -> colors.warning
                    else -> colors.accent
                }

                Spacer(Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(spentRatio.coerceAtLeast(if (ov.monthlySpentMinor > 0L) 0.04f else 0f))
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(barTint.copy(alpha = 0.78f), barTint)
                                )
                            )
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceElevated.copy(alpha = if (colors.isDark) 0.55f else 0.85f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Spent this month",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary
                        )
                        Spacer(Modifier.height(3.dp))
                        TabularMoneyText(
                            amountMinor = ov.monthlySpentMinor,
                            symbol = sym,
                            hide = hide,
                            color = if (ov.monthlySpentMinor > 0L) colors.textPrimary else colors.textSecondary,
                            fontSize = 15.sp,
                            showDecimalsIfZero = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(colors.borderStrong.copy(alpha = 0.6f))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "After open loans",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary
                        )
                        Spacer(Modifier.height(3.dp))
                        TabularMoneyText(
                            amountMinor = ov.spendableAfterLoansMinor,
                            symbol = sym,
                            hide = hide,
                            color = if (ov.spendableAfterLoansMinor < 0L) colors.negative else colors.positive,
                            fontSize = 15.sp,
                            showDecimalsIfZero = false
                        )
                    }
                }
            }
        }

        // Clean Borderless Squircle Quick Actions
        item {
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
                    label = "Income",
                    tint = colors.positive,
                    onClick = { onQuickAddTransaction(TransactionType.INCOME) }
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

        // Spending Wallets Strip (Savings pockets intentionally excluded/hidden here)
        if (spendingWallets.isNotEmpty()) {
            item {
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
                        items(spendingWallets, key = { it.id }) { acc ->
                            MiniWalletCard(
                                account = acc,
                                symbol = sym,
                                hide = hide,
                                onClick = onOpenWallets
                            )
                        }
                    }
                }
            }
        }

        // Dedicated Savings & Loans Bento Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DatsCard(
                    onClick = onOpenWallets,
                    modifier = Modifier.weight(1f),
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
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                DatsCard(
                    onClick = onOpenLoans,
                    modifier = Modifier.weight(1f),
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
                            ov.totalLentMinor > 0L -> "Lent ${MoneyFormatter.formatCompact(ov.totalLentMinor, sym, hide)}"
                            else -> "Payoff planner"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ov.overdueLoanCount > 0) colors.negative else colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Next Payday Set-Aside Banner
        if (state.stipendPlan.totalPlannedLoansMinor > 0L) {
            item {
                val plan = state.stipendPlan
                val count = plan.allGroups.count { it.plannedPayoffMinor > 0 }
                DatsCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    onClick = onOpenLoans,
                    luminousHero = true,
                    accentGlowColor = if (plan.shortfallMinor > 0L) colors.negative else colors.accent,
                    padding = PaddingValues(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NEXT PAYDAY SET-ASIDE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.9.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = colors.accent
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${MoneyFormatter.format(plan.totalPlannedLoansMinor, sym, hide, false)} across $count platform/person${if (count == 1) "" else "s"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                        }
                        if (plan.stipendAmountMinor > 0L) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (plan.shortfallMinor > 0L) "Shortfall" else "Leftover",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textTertiary
                                )
                                TabularMoneyText(
                                    amountMinor = if (plan.shortfallMinor > 0L) -plan.shortfallMinor else plan.remainingStipendMinor,
                                    symbol = sym,
                                    hide = hide,
                                    color = if (plan.shortfallMinor > 0L) colors.negative else colors.positive,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    showDecimalsIfZero = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Spending Categories this month
        if (ov.topCategories.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Top Spending",
                    actionLabel = "All stats",
                    onActionClick = onOpenStats,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                DatsCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    padding = PaddingValues(vertical = 10.dp, horizontal = 18.dp)
                ) {
                    ov.topCategories.forEachIndexed { idx, cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectCategory(cat) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = DatsIcons.byKey(cat.iconKey),
                                tint = Color(cat.colorHex),
                                size = 38.dp,
                                iconSize = 18.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(colors.surfaceElevated)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(cat.shareFraction.coerceIn(0.04f, 1f))
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(Color(cat.colorHex))
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "${(cat.shareFraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = colors.textTertiary
                                    )
                                }
                            }
                        }
                        if (idx < ov.topCategories.lastIndex) {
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

        // Recent Activity
        item {
            SectionHeader(
                title = "Recent Activity",
                actionLabel = if (ov.recentTransactions.isNotEmpty()) "See all" else null,
                onActionClick = onOpenActivity,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        if (ov.recentTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Add,
                    title = "No transactions yet",
                    subtitle = "Log your first expense, income, or wallet transfer to see live spending stats.",
                    actionLabel = "Log Expense",
                    onAction = { onQuickAddTransaction(TransactionType.EXPENSE) },
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        } else {
            item {
                DatsCard(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    padding = PaddingValues(vertical = 8.dp, horizontal = 16.dp)
                ) {
                    ov.recentTransactions.take(6).forEachIndexed { idx, tx ->
                        TransactionRow(
                            tx = tx,
                            symbol = sym,
                            hide = hide,
                            onClick = { onEditTransaction(tx) }
                        )
                        if (idx < ov.recentTransactions.take(6).lastIndex) {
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
    val colors = DatsThemeTokens.colors
    val shadowMod = if (!colors.isDark) {
        Modifier.shadow(5.dp, CircleShape, ambientColor = Color(0x140F172A), spotColor = Color(0x180F172A))
    } else Modifier
    Surface(
        shape = CircleShape,
        color = colors.surfaceCard,
        border = if (colors.isDark) BorderStroke(1.dp, colors.border) else null,
        modifier = Modifier
            .size(38.dp)
            .then(shadowMod)
            .clip(CircleShape)
            .clickable(onClick = onClick)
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

@Composable
private fun AiryQuickAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = DatsThemeTokens.colors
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
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = colors.textSecondary,
            maxLines = 1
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
    val colors = DatsThemeTokens.colors
    val tint = Color(account.colorHex)
    val shape = RoundedCornerShape(18.dp)
    val shadowMod = if (!colors.isDark) {
        Modifier.shadow(6.dp, shape, ambientColor = Color(0x140F172A), spotColor = Color(0x180F172A))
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(tint.copy(alpha = if (colors.isDark) 0.16f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = DatsIcons.forAccountType(account.type),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = account.type.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = colors.textTertiary
                )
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
    val colors = DatsThemeTokens.colors
    val (icon, tint) = when (tx.type) {
        TransactionType.TRANSFER -> Icons.Rounded.SwapHoriz to colors.info
        TransactionType.INCOME -> (tx.categoryIconKey?.let { DatsIcons.byKey(it) } ?: Icons.Rounded.ArrowDownward) to colors.positive
        TransactionType.REFUND -> (tx.categoryIconKey?.let { DatsIcons.byKey(it) } ?: Icons.Rounded.ArrowDownward) to colors.positive
        TransactionType.EXPENSE -> DatsIcons.byKey(tx.categoryIconKey) to Color(tx.categoryColorHex ?: 0xFF94A3B8)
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
        TransactionType.TRANSFER -> "${tx.accountName} → ${tx.toAccountName ?: ""} · $dateStr"
        else -> listOfNotNull(tx.categoryName, tx.accountName, dateStr).joinToString(" · ")
    }

    val signedAmount = when (tx.type) {
        TransactionType.EXPENSE -> -tx.amountMinor
        TransactionType.INCOME, TransactionType.REFUND -> tx.amountMinor
        TransactionType.TRANSFER -> tx.amountMinor
    }
    val amountColor = when (tx.type) {
        TransactionType.INCOME, TransactionType.REFUND -> colors.positive
        TransactionType.TRANSFER -> colors.info
        TransactionType.EXPENSE -> colors.textPrimary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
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
                style = MaterialTheme.typography.bodySmall,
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
            showPlus = tx.type == TransactionType.INCOME || tx.type == TransactionType.REFUND,
            showDecimalsIfZero = false
        )
    }
}
