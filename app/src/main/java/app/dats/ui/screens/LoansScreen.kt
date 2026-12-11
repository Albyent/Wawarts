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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dats.domain.CounterpartyPayoffGroup
import app.dats.domain.DateFormatters
import app.dats.domain.DueUrgency
import app.dats.domain.LoanCounterpartyKind
import app.dats.domain.LoanDirection
import app.dats.domain.LoanWithProgress
import app.dats.domain.MoneyFormatter
import app.dats.ui.DatsUiState
import app.dats.ui.components.DatsCard
import app.dats.ui.components.EmptyStateCard
import app.dats.ui.components.HeroAmountText
import app.dats.ui.components.IconBadge
import app.dats.ui.components.SectionHeader
import app.dats.ui.components.SegmentedPillBar
import app.dats.ui.components.StatusPill
import app.dats.ui.components.StipendAllocationBar
import app.dats.ui.components.TabularMoneyText
import app.dats.ui.theme.DatsThemeTokens

@Composable
fun LoansScreen(
    state: DatsUiState,
    onAddLoan: (LoanDirection) -> Unit,
    onOpenLoanDetail: (LoanWithProgress) -> Unit,
    onPaySingleLoan: (LoanWithProgress) -> Unit,
    onPayCounterpartyGroup: (CounterpartyPayoffGroup) -> Unit,
    onToggleLoanInStipend: (loanId: Long, included: Boolean) -> Unit,
    onConfigureStipend: () -> Unit,
    onRecordStipendReceived: () -> Unit
) {
    val colors = DatsThemeTokens.colors
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Stipend Plan, 1 = I Owe, 2 = Owed to Me
    var showSettled by remember { mutableStateOf(false) }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }

    val plan = state.stipendPlan
    val borrowedList = remember(state.loans, showSettled) {
        state.loans.filter { it.direction == LoanDirection.BORROWED && (showSettled || !it.isSettled) }
    }
    val lentList = remember(state.loans, showSettled) {
        state.loans.filter { it.direction == LoanDirection.LENT && (showSettled || !it.isSettled) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Loans & Payoff",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Track platforms, friends & payday set-asides",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Button(
                    onClick = {
                        onAddLoan(if (tabIndex == 2) LoanDirection.LENT else LoanDirection.BORROWED)
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentOn
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Loan", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }

        item {
            SegmentedPillBar(
                options = listOf("Payoff Plan", "I Owe", "Owed to Me"),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it }
            )
        }

        when (tabIndex) {
            // TAB 0: STIPEND PAYOFF PLANNER
            0 -> {
                item {
                    DatsCard(
                        luminousHero = true,
                        cornerRadius = 24.dp,
                        padding = PaddingValues(22.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(icon = Icons.Rounded.CalendarMonth, tint = colors.accent, size = 34.dp, iconSize = 18.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "MONTHLY INCOME",
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                                        color = colors.textSecondary
                                    )
                                    Text(
                                        text = "Expected day ${plan.stipendDayOfMonth} of month",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textTertiary
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onConfigureStipend,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.borderStrong),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Configure", style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        if (plan.stipendAmountMinor > 0L) {
                            HeroAmountText(
                                amountMinor = plan.stipendAmountMinor,
                                symbol = sym,
                                hide = hide,
                                mainSize = 30.sp
                            )
                        } else {
                            Text(
                                text = "Set your monthly income",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.accent,
                                modifier = Modifier.clickable(onClick = onConfigureStipend)
                            )
                            Text(
                                text = "Enter your expected stipend, salary, or allowance to calculate exact loan deductions & leftover cash.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        StipendAllocationBar(
                            stipendMinor = plan.stipendAmountMinor,
                            loansMinor = plan.totalPlannedLoansMinor,
                            savingsMinor = plan.plannedSavingsMinor
                        )

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Set Aside (Loans)", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                                Spacer(Modifier.height(2.dp))
                                TabularMoneyText(
                                    amountMinor = plan.totalPlannedLoansMinor,
                                    symbol = sym,
                                    hide = hide,
                                    color = colors.negative,
                                    fontSize = 15.sp,
                                    showDecimalsIfZero = false
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Planned Savings", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                                Spacer(Modifier.height(2.dp))
                                TabularMoneyText(
                                    amountMinor = plan.plannedSavingsMinor,
                                    symbol = sym,
                                    hide = hide,
                                    color = colors.info,
                                    fontSize = 15.sp,
                                    showDecimalsIfZero = false
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (plan.shortfallMinor > 0L) "Shortfall" else "Leftover",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textTertiary
                                )
                                Spacer(Modifier.height(2.dp))
                                TabularMoneyText(
                                    amountMinor = if (plan.shortfallMinor > 0L) -plan.shortfallMinor else plan.remainingStipendMinor,
                                    symbol = sym,
                                    hide = hide,
                                    color = if (plan.shortfallMinor > 0L) colors.negative else colors.positive,
                                    fontSize = 15.sp,
                                    showDecimalsIfZero = false
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Button(
                            onClick = onRecordStipendReceived,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.accentOn
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 11.dp)
                        ) {
                            Text(
                                text = "Log Income Received",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }

                if (plan.allGroups.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.CheckCircle,
                            title = "No outgoing loans to pay",
                            subtitle = "Add any loans from SPayLater, GLoan, SLoan, Maya Credit, or friends to organize your payoff set-aside automatically.",
                            actionLabel = "Add Borrowed Loan",
                            onAction = { onAddLoan(LoanDirection.BORROWED) }
                        )
                    }
                } else {
                    if (plan.platformGroups.isNotEmpty()) {
                        item {
                            val platTotal = plan.platformGroups.sumOf { it.plannedPayoffMinor }
                            SectionHeader(
                                title = "Platforms · ${MoneyFormatter.format(platTotal, sym, hide, false)} to pay"
                            )
                        }
                        items(plan.platformGroups, key = { "P:${it.counterpartyName}" }) { group ->
                            val key = "P:${group.counterpartyName}"
                            CounterpartyPayoffCard(
                                group = group,
                                symbol = sym,
                                hide = hide,
                                expanded = expandedGroups[key] == true,
                                onToggleExpand = { expandedGroups[key] = !(expandedGroups[key] == true) },
                                onPayGroup = { onPayCounterpartyGroup(group) },
                                onToggleLoan = onToggleLoanInStipend,
                                onOpenLoan = onOpenLoanDetail
                            )
                        }
                    }

                    if (plan.personGroups.isNotEmpty()) {
                        item {
                            val peopleTotal = plan.personGroups.sumOf { it.plannedPayoffMinor }
                            SectionHeader(
                                title = "People & Friends · ${MoneyFormatter.format(peopleTotal, sym, hide, false)} to pay"
                            )
                        }
                        items(plan.personGroups, key = { "H:${it.counterpartyName}" }) { group ->
                            val key = "H:${group.counterpartyName}"
                            CounterpartyPayoffCard(
                                group = group,
                                symbol = sym,
                                hide = hide,
                                expanded = expandedGroups[key] == true,
                                onToggleExpand = { expandedGroups[key] = !(expandedGroups[key] == true) },
                                onPayGroup = { onPayCounterpartyGroup(group) },
                                onToggleLoan = onToggleLoanInStipend,
                                onOpenLoan = onOpenLoanDetail
                            )
                        }
                    }
                }
            }

            // TAB 1: I OWE (BORROWED)
            1 -> {
                item {
                    LoanDirectionSummaryCard(
                        label = "TOTAL BORROWED REMAINING",
                        totalMinor = state.overview.totalOwedMinor,
                        openCount = state.loans.count { it.direction == LoanDirection.BORROWED && !it.isSettled },
                        isOwedByMe = true,
                        showSettled = showSettled,
                        onToggleSettled = { showSettled = !showSettled },
                        symbol = sym,
                        hide = hide
                    )
                }
                if (borrowedList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Handshake,
                            title = "No borrowed loans",
                            subtitle = "Track loans from lending platforms or friends, due dates, and partial repayments.",
                            actionLabel = "Add Borrowed Loan",
                            onAction = { onAddLoan(LoanDirection.BORROWED) }
                        )
                    }
                } else {
                    items(borrowedList, key = { it.id }) { loan ->
                        LoanItemCard(
                            loan = loan,
                            symbol = sym,
                            hide = hide,
                            onClick = { onOpenLoanDetail(loan) },
                            onActionClick = { onPaySingleLoan(loan) }
                        )
                    }
                }
            }

            // TAB 2: OWED TO ME (LENT)
            2 -> {
                item {
                    LoanDirectionSummaryCard(
                        label = "TOTAL OWED TO YOU",
                        totalMinor = state.overview.totalLentMinor,
                        openCount = state.loans.count { it.direction == LoanDirection.LENT && !it.isSettled },
                        isOwedByMe = false,
                        showSettled = showSettled,
                        onToggleSettled = { showSettled = !showSettled },
                        symbol = sym,
                        hide = hide
                    )
                }
                if (lentList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Person,
                            title = "No outgoing friend loans",
                            subtitle = "Keep track of money you lent to friends so nothing slips through the cracks.",
                            actionLabel = "Record Money Lent",
                            onAction = { onAddLoan(LoanDirection.LENT) }
                        )
                    }
                } else {
                    items(lentList, key = { it.id }) { loan ->
                        LoanItemCard(
                            loan = loan,
                            symbol = sym,
                            hide = hide,
                            onClick = { onOpenLoanDetail(loan) },
                            onActionClick = { onPaySingleLoan(loan) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CounterpartyPayoffCard(
    group: CounterpartyPayoffGroup,
    symbol: String,
    hide: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onPayGroup: () -> Unit,
    onToggleLoan: (Long, Boolean) -> Unit,
    onOpenLoan: (LoanWithProgress) -> Unit
) {
    val colors = DatsThemeTokens.colors
    val dueInfo = DateFormatters.dueBadgeText(group.earliestDueDateEpochDay)
    val kindIcon = if (group.counterpartyKind == LoanCounterpartyKind.PLATFORM) {
        Icons.Rounded.Storefront
    } else {
        Icons.Rounded.Person
    }
    val kindTint = if (group.counterpartyKind == LoanCounterpartyKind.PLATFORM) colors.warning else colors.info

    DatsCard(padding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon = kindIcon, tint = kindTint, size = 38.dp, iconSize = 18.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = group.counterpartyName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (group.loans.size > 1) {
                        StatusPill(text = "${group.loans.size} items", tint = colors.textSecondary)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Total left ${MoneyFormatter.format(group.totalRemainingMinor, symbol, hide, false)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    if (dueInfo != null) {
                        val dueColor = when (dueInfo.second) {
                            DueUrgency.OVERDUE -> colors.negative
                            DueUrgency.SOON -> colors.warning
                            DueUrgency.NORMAL -> colors.textTertiary
                        }
                        Text(
                            text = "· ${dueInfo.first}",
                            style = MaterialTheme.typography.labelSmall,
                            color = dueColor
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                TabularMoneyText(
                    amountMinor = group.plannedPayoffMinor,
                    symbol = symbol,
                    hide = hide,
                    color = if (group.plannedPayoffMinor > 0L) colors.negative else colors.textTertiary,
                    fontSize = 16.sp,
                    showDecimalsIfZero = false
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (group.plannedPayoffMinor > 0L) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleExpand,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.borderStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = if (expanded) "Hide items" else "Breakdown",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
                Button(
                    onClick = onPayGroup,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentSoft,
                        contentColor = colors.accent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                ) {
                    Text(
                        text = "Pay ${MoneyFormatter.format(group.plannedPayoffMinor, symbol, hide, false)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        if (expanded) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.border)
            )
            Spacer(Modifier.height(8.dp))
            group.loans.forEach { loan ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenLoan(loan) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = loan.includeInNextStipend,
                        onCheckedChange = { checked -> onToggleLoan(loan.id, checked) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = colors.accent,
                            checkmarkColor = colors.accentOn,
                            uncheckedColor = colors.textTertiary
                        ),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = loan.title.ifBlank { loan.counterpartyName },
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = buildList {
                            if (loan.plannedStipendPayMinor != null && loan.plannedStipendPayMinor < loan.remainingMinor) {
                                add("Planned ${MoneyFormatter.format(loan.plannedStipendPayMinor, symbol, hide, false)} of ${MoneyFormatter.format(loan.remainingMinor, symbol, hide, false)}")
                            } else {
                                add("Remaining ${MoneyFormatter.format(loan.remainingMinor, symbol, hide, false)}")
                            }
                            DateFormatters.dueBadgeText(loan.dueDateEpochDay)?.let { add(it.first) }
                        }.joinToString(" · ")
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary
                        )
                    }
                    TabularMoneyText(
                        amountMinor = loan.effectiveStipendAllocationMinor,
                        symbol = symbol,
                        hide = hide,
                        color = if (loan.includeInNextStipend) colors.textPrimary else colors.textTertiary,
                        fontSize = 13.sp,
                        showDecimalsIfZero = false
                    )
                }
            }
        }
    }
}

@Composable
private fun LoanDirectionSummaryCard(
    label: String,
    totalMinor: Long,
    openCount: Int,
    isOwedByMe: Boolean,
    showSettled: Boolean,
    onToggleSettled: () -> Unit,
    symbol: String,
    hide: Boolean
) {
    val colors = DatsThemeTokens.colors
    DatsCard(padding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                color = colors.textSecondary
            )
            StatusPill(
                text = if (showSettled) "Showing settled" else "Hide settled",
                tint = colors.accent
            )
        }
        Spacer(Modifier.height(8.dp))
        HeroAmountText(
            amountMinor = totalMinor,
            symbol = symOrEmpty(symbol),
            hide = hide,
            color = if (totalMinor == 0L) colors.textPrimary else if (isOwedByMe) colors.negative else colors.positive,
            mainSize = 30.sp
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$openCount active loan${if (openCount == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary
            )
            Text(
                text = if (showSettled) "Show active only" else "Show settled too",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleSettled)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

private fun symOrEmpty(symbol: String) = symbol

@Composable
private fun LoanItemCard(
    loan: LoanWithProgress,
    symbol: String,
    hide: Boolean,
    onClick: () -> Unit,
    onActionClick: () -> Unit
) {
    val colors = DatsThemeTokens.colors
    val isBorrowed = loan.direction == LoanDirection.BORROWED
    val dueInfo = if (!loan.isSettled) DateFormatters.dueBadgeText(loan.dueDateEpochDay) else null
    val progress = if (loan.principalMinor > 0L) {
        (loan.paidMinor.toFloat() / loan.principalMinor.toFloat()).coerceIn(0f, 1f)
    } else 1f
    val accentColor = when {
        loan.isSettled -> colors.positive
        isBorrowed -> colors.negative
        else -> colors.positive
    }

    DatsCard(onClick = onClick, padding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = if (loan.counterpartyKind == LoanCounterpartyKind.PLATFORM) Icons.Rounded.Storefront else Icons.Rounded.Person,
                tint = accentColor,
                size = 38.dp,
                iconSize = 18.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = loan.counterpartyName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (loan.isSettled) {
                        StatusPill(text = "Settled", tint = colors.positive)
                    } else if (dueInfo != null) {
                        val badgeColor = when (dueInfo.second) {
                            DueUrgency.OVERDUE -> colors.negative
                            DueUrgency.SOON -> colors.warning
                            DueUrgency.NORMAL -> colors.textSecondary
                        }
                        StatusPill(text = dueInfo.first, tint = badgeColor)
                    }
                }
                Spacer(Modifier.height(2.dp))
                val meta = buildList {
                    if (loan.title.isNotBlank()) add(loan.title)
                    add(if (loan.accountName != null) loan.accountName else "Tracking only")
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                TabularMoneyText(
                    amountMinor = if (loan.isSettled) loan.principalMinor else loan.remainingMinor,
                    symbol = symbol,
                    hide = hide,
                    color = if (loan.isSettled) colors.textSecondary else accentColor,
                    fontSize = 16.sp,
                    showDecimalsIfZero = false
                )
                if (!loan.isSettled && loan.paidMinor > 0L) {
                    Text(
                        text = "of ${MoneyFormatter.format(loan.principalMinor, symbol, hide, false)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary
                    )
                }
            }
        }

        if (!loan.isSettled) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.surfaceElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.accent)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (loan.paidMinor > 0L) {
                        "Paid ${MoneyFormatter.format(loan.paidMinor, symbol, hide, false)} (${(progress * 100).toInt()}%)"
                    } else if (isBorrowed && loan.includeInNextStipend) {
                        "Included in payoff plan"
                    } else {
                        "Tap for details"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary
                )
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentSoft,
                        contentColor = colors.accent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text(
                        text = if (isBorrowed) "Record Pay" else "Mark Repaid",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}
