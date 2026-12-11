package app.wawarts.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.ChecklistItemKind
import app.wawarts.domain.CounterpartyPayoffGroup
import app.wawarts.domain.DateFormatters
import app.wawarts.domain.DueUrgency
import app.wawarts.domain.LoanCounterpartyKind
import app.wawarts.domain.LoanDirection
import app.wawarts.domain.LoanRepaymentType
import app.wawarts.domain.LoanWithProgress
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.PaydayChecklistItem
import app.wawarts.domain.PaydayCycleSummary
import app.wawarts.domain.RecurringBillItem
import app.wawarts.domain.StipendPlanSummary
import app.wawarts.ui.WawartsUiState
import app.wawarts.ui.components.EmptyStateCard
import app.wawarts.ui.components.HeroAmountText
import app.wawarts.ui.components.IconBadge
import app.wawarts.ui.components.SectionHeader
import app.wawarts.ui.components.SegmentedPillBar
import app.wawarts.ui.components.StatusPill
import app.wawarts.ui.components.StipendAllocationBar
import app.wawarts.ui.components.TabularMoneyText
import app.wawarts.ui.components.WawartsCard
import app.wawarts.ui.theme.WawartsThemeTokens
import kotlin.math.max

@Composable
fun LoansScreen(
    state: WawartsUiState,
    onAddLoan: (LoanDirection) -> Unit,
    onOpenLoanDetail: (LoanWithProgress) -> Unit,
    onPaySingleLoan: (LoanWithProgress) -> Unit,
    onPayCounterpartyGroup: (CounterpartyPayoffGroup) -> Unit,
    onToggleLoanInStipend: (loanId: Long, included: Boolean) -> Unit,
    onConfigureStipend: () -> Unit,
    onStartPaydayFlow: () -> Unit,
    onCheckOffChecklistItem: (PaydayChecklistItem) -> Unit,
    onRemoveChecklistItem: (Long) -> Unit,
    onOpenRecurringBills: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Payday Plan, 1 = I Owe, 2 = Owed to Me
    var showSettled by remember { mutableStateOf(false) }
    var groupBorrowedByCounterparty by remember { mutableStateOf(false) }
    var billsPreviewExpanded by remember { mutableStateOf(false) }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }

    val plan = state.stipendPlan
    val activeCycle = state.activePaydayCycle
    val activeBills = remember(state.recurringBills) {
        state.recurringBills.filter { it.isActive }.sortedBy { it.nextDueEpochDay }
    }
    val borrowedList = remember(state.loans, showSettled) {
        state.loans.filter { it.direction == LoanDirection.BORROWED && (showSettled || !it.isSettled) }
    }
    val borrowedGrouped = remember(borrowedList) {
        borrowedList
            .groupBy { Pair(it.counterpartyKind, it.counterpartyName.trim().ifEmpty { "Unnamed" }) }
            .map { (key, list) ->
                val sorted = list.sortedWith(
                    compareBy<LoanWithProgress> { it.isSettled }
                        .thenBy { it.dueDateEpochDay ?: Long.MAX_VALUE }
                        .thenByDescending { it.remainingMinor }
                )
                CounterpartyPayoffGroup(
                    counterpartyName = key.second,
                    counterpartyKind = key.first,
                    loans = sorted,
                    totalRemainingMinor = sorted.sumOf { it.remainingMinor },
                    plannedPayoffMinor = sorted.sumOf { it.effectiveStipendAllocationMinor },
                    earliestDueDateEpochDay = sorted.filter { !it.isSettled }.mapNotNull { it.dueDateEpochDay }.minOrNull()
                )
            }
            .sortedWith(
                compareBy<CounterpartyPayoffGroup> { it.totalRemainingMinor == 0L }
                    .thenBy { it.earliestDueDateEpochDay ?: Long.MAX_VALUE }
                    .thenByDescending { it.totalRemainingMinor }
            )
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Loans & Payday",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Payday checklist, platforms, friends & bills",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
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
                options = listOf("Payday Plan", "I Owe", "Owed to Me"),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it }
            )
        }

        when (tabIndex) {
            // TAB 0: PAYDAY PLAN
            0 -> {
                if (activeCycle != null) {
                    item(key = "active_payday_hero_${activeCycle.id}") {
                        ActivePaydayHeroCard(
                            cycle = activeCycle,
                            symbol = sym,
                            hide = hide,
                            onStartPaydayFlow = onStartPaydayFlow,
                            onConfigureStipend = onConfigureStipend
                        )
                    }

                    if (activeCycle.checklistItems.isNotEmpty()) {
                        val sortedItems = activeCycle.checklistItems.sortedWith(
                            compareBy<PaydayChecklistItem> { it.isCompleted }.thenBy { it.sortOrder }
                        )
                        item(key = "checklist_header") {
                            SectionHeader(
                                title = "Payday Checklist · ${activeCycle.completedCount}/${activeCycle.totalCount} paid"
                            )
                        }
                        items(sortedItems, key = { "chk_${it.id}" }) { item ->
                            PaydayChecklistRowCard(
                                item = item,
                                symbol = sym,
                                hide = hide,
                                onCheckOff = { onCheckOffChecklistItem(item) },
                                onRemove = { onRemoveChecklistItem(item.id) }
                            )
                        }
                    }

                    item(key = "upcoming_preview_header") {
                        SectionHeader(
                            title = "Upcoming Obligations Preview",
                            actionLabel = "Configure",
                            onActionClick = onConfigureStipend
                        )
                    }
                }

                item(key = "obligations_preview_card") {
                    UpcomingObligationsPreviewCard(
                        plan = plan,
                        symbol = sym,
                        hide = hide,
                        isPrimaryHero = activeCycle == null,
                        onConfigureStipend = onConfigureStipend,
                        onStartPaydayFlow = onStartPaydayFlow
                    )
                }

                item(key = "recurring_bills_summary") {
                    RecurringBillsSummaryCard(
                        bills = activeBills,
                        totalPlannedBillsMinor = plan.totalPlannedBillsMinor,
                        symbol = sym,
                        hide = hide,
                        expanded = billsPreviewExpanded,
                        onToggleExpand = { billsPreviewExpanded = !billsPreviewExpanded },
                        onOpenRecurringBills = onOpenRecurringBills
                    )
                }

                if (plan.allGroups.isEmpty()) {
                    item(key = "empty_payday_loans") {
                        EmptyStateCard(
                            icon = Icons.Rounded.CheckCircle,
                            title = "No outgoing loans to pay",
                            subtitle = "Add any loans from SPayLater, GLoan, SLoan, Maya Credit, or friends to organize your payday set-asides automatically.",
                            actionLabel = "Add Borrowed Loan",
                            onAction = { onAddLoan(LoanDirection.BORROWED) }
                        )
                    }
                } else {
                    if (plan.platformGroups.isNotEmpty()) {
                        item(key = "platforms_header") {
                            val platTotal = plan.platformGroups.sumOf { it.plannedPayoffMinor }
                            SectionHeader(
                                title = "Platforms · ${MoneyFormatter.format(platTotal, sym, hide, false)} planned"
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
                        item(key = "people_header") {
                            val peopleTotal = plan.personGroups.sumOf { it.plannedPayoffMinor }
                            SectionHeader(
                                title = "People & Friends · ${MoneyFormatter.format(peopleTotal, sym, hide, false)} planned"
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
                item(key = "borrowed_summary") {
                    LoanDirectionSummaryCard(
                        label = "TOTAL BORROWED REMAINING",
                        totalMinor = state.overview.totalOwedMinor,
                        openCount = state.loans.count { it.direction == LoanDirection.BORROWED && !it.isSettled },
                        isOwedByMe = true,
                        showSettled = showSettled,
                        onToggleSettled = { showSettled = !showSettled },
                        symbol = sym,
                        hide = hide,
                        showGroupToggle = true,
                        groupByCounterparty = groupBorrowedByCounterparty,
                        onToggleGroupByCounterparty = { groupBorrowedByCounterparty = it }
                    )
                }
                if (borrowedList.isEmpty()) {
                    item(key = "empty_borrowed") {
                        EmptyStateCard(
                            icon = Icons.Rounded.Handshake,
                            title = "No borrowed loans",
                            subtitle = "Track loans from lending platforms or friends, installments, due dates, and partial repayments.",
                            actionLabel = "Add Borrowed Loan",
                            onAction = { onAddLoan(LoanDirection.BORROWED) }
                        )
                    }
                } else if (groupBorrowedByCounterparty) {
                    items(borrowedGrouped, key = { "BG:${it.counterpartyKind.name}:${it.counterpartyName}" }) { group ->
                        val key = "BG:${group.counterpartyKind.name}:${group.counterpartyName}"
                        CounterpartyPayoffCard(
                            group = group,
                            symbol = sym,
                            hide = hide,
                            expanded = expandedGroups[key] != false,
                            onToggleExpand = { expandedGroups[key] = expandedGroups[key] == false },
                            onPayGroup = { onPayCounterpartyGroup(group) },
                            onToggleLoan = onToggleLoanInStipend,
                            onOpenLoan = onOpenLoanDetail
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
                item(key = "lent_summary") {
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
                    item(key = "empty_lent") {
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
private fun ActivePaydayHeroCard(
    cycle: PaydayCycleSummary,
    symbol: String,
    hide: Boolean,
    onStartPaydayFlow: () -> Unit,
    onConfigureStipend: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val progress = if (cycle.totalCount > 0) {
        (cycle.completedCount.toFloat() / cycle.totalCount.toFloat()).coerceIn(0f, 1f)
    } else 1f

    WawartsCard(
        luminousHero = true,
        cornerRadius = 24.dp,
        padding = PaddingValues(20.dp)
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
                IconBadge(
                    icon = Icons.Rounded.CalendarMonth,
                    tint = colors.accent,
                    size = 36.dp,
                    iconSize = 18.dp
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = cycle.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        StatusPill(text = "Active", tint = colors.positive)
                    }
                    val meta = buildList {
                        cycle.accountName?.let { add("Into $it") }
                        cycle.expectedNextPaydayEpochDay?.let { add("Next ${DateFormatters.formatShortDate(it)}") }
                    }.joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onConfigureStipend,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.borderStrong),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Configure", style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = "INCOME RECEIVED",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            color = colors.textTertiary
        )
        Spacer(Modifier.height(2.dp))
        HeroAmountText(
            amountMinor = cycle.incomeAmountMinor,
            symbol = symbol,
            hide = hide,
            mainSize = 30.sp
        )

        Spacer(Modifier.height(14.dp))

        // Checklist progress bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (cycle.totalCount > 0) {
                    "${cycle.completedCount} / ${cycle.totalCount} paid"
                } else {
                    "No checklist items"
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (cycle.totalCount > 0 && cycle.completedCount == cycle.totalCount) colors.positive else colors.textPrimary
            )
            if (cycle.totalCount > 0) {
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.surfaceElevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (progress >= 1f) colors.positive else colors.accent)
            )
        }

        Spacer(Modifier.height(14.dp))

        // Reserved unpaid protection strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceElevated)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = if (cycle.totalReservedUnpaidMinor > 0L) colors.warning else colors.positive,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Reserved Unpaid",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (cycle.totalReservedUnpaidMinor > 0L) {
                            "Protected from Free-to-Spend"
                        } else {
                            "All obligations settled"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                TabularMoneyText(
                    amountMinor = cycle.totalReservedUnpaidMinor,
                    symbol = symbol,
                    hide = hide,
                    color = if (cycle.totalReservedUnpaidMinor > 0L) colors.warning else colors.positive,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    showDecimalsIfZero = false
                )
                if (cycle.totalPaidMinor > 0L) {
                    Text(
                        text = "Paid ${MoneyFormatter.format(cycle.totalPaidMinor, symbol, hide, false)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textTertiary
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Button(
            onClick = onStartPaydayFlow,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accent,
                contentColor = colors.accentOn
            ),
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 11.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Start New Payday",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun PaydayChecklistRowCard(
    item: PaydayChecklistItem,
    symbol: String,
    hide: Boolean,
    onCheckOff: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val kindTint = when (item.kind) {
        ChecklistItemKind.LOAN_GROUP -> colors.negative
        ChecklistItemKind.RECURRING_BILL -> colors.warning
        ChecklistItemKind.SAVINGS -> colors.info
    }

    WawartsCard(
        onClick = if (!item.isCompleted) {
            {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckOff()
            }
        } else null,
        containerColor = if (item.isCompleted) colors.surfaceCard.copy(alpha = 0.72f) else colors.surfaceCard,
        padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Paid",
                    tint = colors.positive,
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .border(2.dp, kindTint.copy(alpha = 0.85f), CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCheckOff()
                        }
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (item.isCompleted) colors.textSecondary else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(text = item.kind.label, tint = kindTint)
                }
                Spacer(Modifier.height(3.dp))
                val subtitle = if (item.isCompleted) {
                    val wallet = item.paidFromAccountName ?: "Tracking only"
                    "Paid via $wallet"
                } else {
                    when (item.kind) {
                        ChecklistItemKind.SAVINGS -> item.targetAccountName?.let { "Transfer to $it" } ?: "Savings transfer"
                        ChecklistItemKind.RECURRING_BILL -> "Tap to log bill payment"
                        ChecklistItemKind.LOAN_GROUP -> "Tap to pay & update loan balance"
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            if (item.isCompleted) {
                TabularMoneyText(
                    amountMinor = item.paidAmountMinor,
                    symbol = symbol,
                    hide = hide,
                    color = colors.positive,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    showDecimalsIfZero = false
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        TabularMoneyText(
                            amountMinor = item.plannedAmountMinor,
                            symbol = symbol,
                            hide = hide,
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            showDecimalsIfZero = false
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.accentSoft)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onCheckOff()
                                }
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Pay",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accent
                            )
                        }
                    }
                    Spacer(Modifier.width(2.dp))
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove from checklist",
                            tint = colors.textTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingObligationsPreviewCard(
    plan: StipendPlanSummary,
    symbol: String,
    hide: Boolean,
    isPrimaryHero: Boolean,
    onConfigureStipend: () -> Unit,
    onStartPaydayFlow: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    WawartsCard(
        luminousHero = isPrimaryHero,
        cornerRadius = if (isPrimaryHero) 24.dp else 20.dp,
        padding = PaddingValues(if (isPrimaryHero) 22.dp else 18.dp)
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
                        text = if (isPrimaryHero) "EXPECTED PAYDAY INCOME" else "NEXT PAYDAY ESTIMATE",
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
            if (isPrimaryHero) {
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
        }

        Spacer(Modifier.height(14.dp))

        if (plan.stipendAmountMinor > 0L) {
            HeroAmountText(
                amountMinor = plan.stipendAmountMinor,
                symbol = symbol,
                hide = hide,
                mainSize = if (isPrimaryHero) 30.sp else 24.sp
            )
        } else {
            Text(
                text = "Set your expected payday income",
                style = MaterialTheme.typography.titleMedium,
                color = colors.accent,
                modifier = Modifier.clickable(onClick = onConfigureStipend)
            )
            Text(
                text = "Enter your expected stipend, salary, or allowance to calculate exact loan, bill & savings set-asides.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        Spacer(Modifier.height(16.dp))

        PaydayAllocationBar(
            stipendMinor = plan.stipendAmountMinor,
            loansMinor = plan.totalPlannedLoansMinor,
            billsMinor = plan.totalPlannedBillsMinor,
            savingsMinor = plan.plannedSavingsMinor
        )

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Loans", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                Spacer(Modifier.height(2.dp))
                TabularMoneyText(
                    amountMinor = plan.totalPlannedLoansMinor,
                    symbol = symbol,
                    hide = hide,
                    color = colors.negative,
                    fontSize = 14.sp,
                    showDecimalsIfZero = false
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Bills", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                Spacer(Modifier.height(2.dp))
                TabularMoneyText(
                    amountMinor = plan.totalPlannedBillsMinor,
                    symbol = symbol,
                    hide = hide,
                    color = colors.warning,
                    fontSize = 14.sp,
                    showDecimalsIfZero = false
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Savings", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                Spacer(Modifier.height(2.dp))
                TabularMoneyText(
                    amountMinor = plan.plannedSavingsMinor,
                    symbol = symbol,
                    hide = hide,
                    color = colors.info,
                    fontSize = 14.sp,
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
                    symbol = symbol,
                    hide = hide,
                    color = if (plan.shortfallMinor > 0L) colors.negative else colors.positive,
                    fontSize = 14.sp,
                    showDecimalsIfZero = false
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = onStartPaydayFlow,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isPrimaryHero) colors.accent else colors.accentSoft,
                contentColor = if (isPrimaryHero) colors.accentOn else colors.accent
            ),
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 11.dp)
        ) {
            Text(
                text = "Log Payday & Build Checklist",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun PaydayAllocationBar(
    stipendMinor: Long,
    loansMinor: Long,
    billsMinor: Long,
    savingsMinor: Long
) {
    if (billsMinor <= 0L) {
        StipendAllocationBar(
            stipendMinor = stipendMinor,
            loansMinor = loansMinor,
            savingsMinor = savingsMinor
        )
        return
    }
    val colors = WawartsThemeTokens.colors
    val committed = loansMinor + billsMinor + savingsMinor
    val denominator = max(stipendMinor, committed).coerceAtLeast(1L).toFloat()
    val loansFrac = (loansMinor / denominator).coerceIn(0f, 1f)
    val billsFrac = (billsMinor / denominator).coerceIn(0f, 1f - loansFrac)
    val savingsFrac = (savingsMinor / denominator).coerceIn(0f, 1f - loansFrac - billsFrac)
    val leftoverFrac = if (stipendMinor > committed) {
        ((stipendMinor - committed) / denominator).coerceIn(0f, 1f)
    } else 0f

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.surfaceElevated),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (loansFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(loansFrac)
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.negative)
                )
            }
            if (billsFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(billsFrac)
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.warning)
                )
            }
            if (savingsFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(savingsFrac)
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.info)
                )
            }
            if (leftoverFrac > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(leftoverFrac)
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.accent)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AllocationLegendDot(colors.negative, "Loans")
            AllocationLegendDot(colors.warning, "Bills")
            AllocationLegendDot(colors.info, "Savings")
            AllocationLegendDot(colors.accent, "Free")
        }
    }
}

@Composable
private fun AllocationLegendDot(color: Color, label: String) {
    val colors = WawartsThemeTokens.colors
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

@Composable
private fun RecurringBillsSummaryCard(
    bills: List<RecurringBillItem>,
    totalPlannedBillsMinor: Long,
    symbol: String,
    hide: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenRecurringBills: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val inChecklistCount = bills.count { it.includeInPaydayChecklist }

    WawartsCard(
        onClick = if (bills.isEmpty()) onOpenRecurringBills else onToggleExpand,
        padding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                tint = colors.warning,
                size = 38.dp,
                iconSize = 18.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Recurring Bills",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Text(
                    text = if (bills.isEmpty()) {
                        "Add WiFi, rent, utilities or subscriptions"
                    } else {
                        "${bills.size} active · $inChecklistCount in payday checklist"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                TabularMoneyText(
                    amountMinor = totalPlannedBillsMinor,
                    symbol = symbol,
                    hide = hide,
                    color = if (totalPlannedBillsMinor > 0L) colors.warning else colors.textTertiary,
                    fontSize = 15.sp,
                    showDecimalsIfZero = false
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenRecurringBills)
                        .padding(top = 2.dp)
                ) {
                    Text(
                        text = "Manage",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accent
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        if (expanded && bills.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.border)
            )
            Spacer(Modifier.height(8.dp))
            bills.take(4).forEach { bill ->
                val dueInfo = DateFormatters.dueBadgeText(bill.nextDueEpochDay)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenRecurringBills)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bill.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildList {
                            add(bill.cadence.label)
                            dueInfo?.let { add(it.first) }
                        }.joinToString(" · ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = when (dueInfo?.second) {
                                DueUrgency.OVERDUE -> colors.negative
                                DueUrgency.SOON -> colors.warning
                                else -> colors.textTertiary
                            }
                        )
                    }
                    TabularMoneyText(
                        amountMinor = bill.amountMinor,
                        symbol = symbol,
                        hide = hide,
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        showDecimalsIfZero = false
                    )
                }
            }
            if (bills.size > 4) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "+${bills.size - 4} more bills · View all",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenRecurringBills)
                        .padding(vertical = 4.dp)
                )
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
    val colors = WawartsThemeTokens.colors
    val dueInfo = DateFormatters.dueBadgeText(group.earliestDueDateEpochDay)
    val kindIcon = if (group.counterpartyKind == LoanCounterpartyKind.PLATFORM) {
        Icons.Rounded.Storefront
    } else {
        Icons.Rounded.Person
    }
    val kindTint = if (group.counterpartyKind == LoanCounterpartyKind.PLATFORM) colors.warning else colors.info

    WawartsCard(padding = PaddingValues(16.dp)) {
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
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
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
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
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
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        )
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
                    if (!loan.isSettled) {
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
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Settled",
                            tint = colors.positive,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = loan.title.ifBlank { loan.counterpartyName },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (loan.isSettled) colors.textSecondary else colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = buildList {
                            if (loan.repaymentType == LoanRepaymentType.INSTALLMENT) {
                                val perMo = installmentRateMinor(loan)
                                add("${loan.installmentsPaid}/${loan.installmentCount} paid · ${MoneyFormatter.format(perMo, symbol, hide, false)}/mo")
                            } else if (loan.plannedStipendPayMinor != null && loan.plannedStipendPayMinor < loan.remainingMinor) {
                                add("Planned ${MoneyFormatter.format(loan.plannedStipendPayMinor, symbol, hide, false)} of ${MoneyFormatter.format(loan.remainingMinor, symbol, hide, false)}")
                            } else if (!loan.isSettled) {
                                add("Remaining ${MoneyFormatter.format(loan.remainingMinor, symbol, hide, false)}")
                            } else {
                                add("Settled")
                            }
                            if (!loan.isSettled) {
                                DateFormatters.dueBadgeText(loan.dueDateEpochDay)?.let { add(it.first) }
                            }
                        }.joinToString(" · ")
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TabularMoneyText(
                        amountMinor = if (loan.isSettled) loan.principalMinor else loan.effectiveStipendAllocationMinor,
                        symbol = symbol,
                        hide = hide,
                        color = if (loan.isSettled) colors.positive else if (loan.includeInNextStipend) colors.textPrimary else colors.textTertiary,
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
    hide: Boolean,
    showGroupToggle: Boolean = false,
    groupByCounterparty: Boolean = false,
    onToggleGroupByCounterparty: (Boolean) -> Unit = {}
) {
    val colors = WawartsThemeTokens.colors
    WawartsCard(padding = PaddingValues(18.dp)) {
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
                text = if (showSettled) "Showing settled" else "Active only",
                tint = colors.accent
            )
        }
        Spacer(Modifier.height(8.dp))
        HeroAmountText(
            amountMinor = totalMinor,
            symbol = symbol,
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
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = colors.textTertiary
            )
            Text(
                text = if (showSettled) "Hide settled" else "Show settled",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleSettled)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        if (showGroupToggle) {
            Spacer(Modifier.height(12.dp))
            SegmentedPillBar(
                options = listOf("All items", "Group by counterparty"),
                selectedIndex = if (groupByCounterparty) 1 else 0,
                onSelect = { onToggleGroupByCounterparty(it == 1) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoanItemCard(
    loan: LoanWithProgress,
    symbol: String,
    hide: Boolean,
    onClick: () -> Unit,
    onActionClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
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

    WawartsCard(onClick = onClick, padding = PaddingValues(16.dp)) {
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
                Text(
                    text = loan.counterpartyName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textTertiary
                    )
                }
            }
        }

        // Badges row: installment pill + due urgency / settled badge
        val hasInstallment = loan.repaymentType == LoanRepaymentType.INSTALLMENT
        if (loan.isSettled || dueInfo != null || hasInstallment) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (hasInstallment) {
                    val perMo = installmentRateMinor(loan)
                    StatusPill(
                        text = "${loan.installmentsPaid}/${loan.installmentCount} paid · ${MoneyFormatter.format(perMo, symbol, hide, false)}/mo",
                        tint = colors.info
                    )
                }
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
                        "Included in payday plan"
                    } else {
                        "Tap for details"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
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

private fun installmentRateMinor(loan: LoanWithProgress): Long {
    return loan.installmentAmountMinor?.takeIf { it > 0L }
        ?: loan.effectiveInstallmentDueMinor.takeIf { it > 0L }
        ?: ((loan.principalMinor + loan.installmentCount.coerceAtLeast(1) - 1) / loan.installmentCount.coerceAtLeast(1))
}
