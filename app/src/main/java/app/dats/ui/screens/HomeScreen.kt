package app.dats.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dats.domain.AccountType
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
    val ov = state.overview
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances
    val monthLabel = LocalDate.now().format(DateTimeFormatter.ofPattern("MMMM yyyy"))
    val savingsCount = state.accounts.count { !it.isArchived && it.type == AccountType.SAVINGS }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Minimal Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Wawarts",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onToggleHideBalances) {
                        Icon(
                            imageVector = if (hide) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (hide) "Show balances" else "Hide balances",
                            tint = colors.textSecondary
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Hero Spendable Balance & Monthly Spending Card
        item {
            DatsCard(
                onClick = onEditBudget,
                padding = PaddingValues(20.dp)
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
                    mainSize = 36.sp
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = if (ov.leftToSpendMinor > 0L) {
                        "${MoneyFormatter.format(ov.dailySafeSpendMinor, sym, hide, false)}/day · ${ov.daysLeftInMonth}d left in month"
                    } else {
                        "${ov.daysLeftInMonth}d left in month · Add wallets or income to track cash"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )

                // Sleek spending progress bar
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
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.surfaceElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(spentRatio)
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(barTint)
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Bottom 2-column strip inside Hero Card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Spent this month",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary
                        )
                        Spacer(Modifier.height(2.dp))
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
                            .height(32.dp)
                            .background(colors.border)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "After open loans",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary
                        )
                        Spacer(Modifier.height(2.dp))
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

        // Quick Actions Pill Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                QuickActionPill(
                    icon = Icons.Rounded.ArrowUpward,
                    label = "Expense",
                    tint = colors.negative,
                    onClick = { onQuickAddTransaction(TransactionType.EXPENSE) },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                QuickActionPill(
                    icon = Icons.Rounded.ArrowDownward,
                    label = "Income",
                    tint = colors.positive,
                    onClick = { onQuickAddTransaction(TransactionType.INCOME) },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                QuickActionPill(
                    icon = Icons.Rounded.SwapHoriz,
                    label = "Transfer",
                    tint = colors.info,
                    onClick = { onQuickAddTransaction(TransactionType.TRANSFER) },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                QuickActionPill(
                    icon = Icons.Rounded.Handshake,
                    label = "Loan",
                    tint = colors.warning,
                    onClick = onQuickAddLoan,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Bento Summary Row: Savings Pockets & Loans/Stipend
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DatsCard(
                    onClick = onOpenWallets,
                    modifier = Modifier.weight(1f),
                    padding = PaddingValues(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconBadge(icon = Icons.Rounded.Savings, tint = colors.info, size = 30.dp, iconSize = 16.dp)
                        Text(
                            text = "Savings",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    TabularMoneyText(
                        amountMinor = ov.totalSavingsMinor,
                        symbol = sym,
                        hide = hide,
                        fontSize = 18.sp,
                        showDecimalsIfZero = false
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (savingsCount > 0) "$savingsCount pocket${if (savingsCount == 1) "" else "s"}" else "Add savings",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary
                    )
                }

                DatsCard(
                    onClick = onOpenLoans,
                    modifier = Modifier.weight(1f),
                    padding = PaddingValues(16.dp),
                    borderColor = if (ov.overdueLoanCount > 0) colors.negative.copy(alpha = 0.5f) else colors.border
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.Handshake,
                            tint = if (ov.totalOwedMinor > 0L) colors.negative else colors.positive,
                            size = 30.dp,
                            iconSize = 16.dp
                        )
                        Text(
                            text = "I Owe",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    TabularMoneyText(
                        amountMinor = ov.totalOwedMinor,
                        symbol = sym,
                        hide = hide,
                        color = if (ov.totalOwedMinor > 0L) colors.negative else colors.textPrimary,
                        fontSize = 18.sp,
                        showDecimalsIfZero = false
                    )
                    Spacer(Modifier.height(4.dp))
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

        // Stipend Set-Aside Banner (shown when user has open loans to pay from stipend)
        if (state.stipendPlan.totalPlannedLoansMinor > 0L) {
            item {
                val plan = state.stipendPlan
                DatsCard(
                    onClick = onOpenLoans,
                    containerColor = colors.surfaceCard,
                    borderColor = colors.accent.copy(alpha = 0.35f),
                    padding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NEXT PAYDAY SET-ASIDE",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                                color = colors.accent
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${MoneyFormatter.format(plan.totalPlannedLoansMinor, sym, hide, false)} across ${plan.allGroups.count { it.plannedPayoffMinor > 0 }} platform/person${if (plan.allGroups.count { it.plannedPayoffMinor > 0 } == 1) "" else "s"}",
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
                                    fontSize = 14.sp,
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
                    onActionClick = onOpenStats
                )
            }
            item {
                DatsCard(padding = PaddingValues(vertical = 8.dp, horizontal = 16.dp)) {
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
                                size = 36.dp,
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
                                        style = MaterialTheme.typography.titleSmall,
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
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(colors.surfaceElevated)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(cat.shareFraction.coerceIn(0.03f, 1f))
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(2.dp))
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
                                    .background(colors.border.copy(alpha = 0.6f))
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
                onActionClick = onOpenActivity
            )
        }

        if (ov.recentTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Add,
                    title = "No transactions yet",
                    subtitle = "Log your first expense, income, or wallet transfer to see live spending stats.",
                    actionLabel = "Log Expense",
                    onAction = { onQuickAddTransaction(TransactionType.EXPENSE) }
                )
            }
        } else {
            item {
                DatsCard(padding = PaddingValues(vertical = 6.dp, horizontal = 14.dp)) {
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
                                    .background(colors.border.copy(alpha = 0.6f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = DatsThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceCard)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textPrimary,
            maxLines = 1
        )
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
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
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
