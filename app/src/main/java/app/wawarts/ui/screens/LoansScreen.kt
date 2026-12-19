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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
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
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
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
    onLogRegularIncome: () -> Unit,
    onCheckOffChecklistItem: (PaydayChecklistItem) -> Unit,
    onRemoveChecklistItem: (Long) -> Unit,
    onOpenRecurringBills: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances
    val paydayMode = state.settings.paydayChecklistEnabled
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Payoff/Payday Plan, 1 = I Owe, 2 = Owed to Me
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

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp + navBarBottom),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "loans_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (paydayMode) "Loans & Payday" else "Loans & Payoff",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (paydayMode) "Payday checklist, platforms, friends & bills" else "Platforms, friends & monthly payoff set-asides",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onAddLoan(if (tabIndex == 2) LoanDirection.LENT else LoanDirection.BORROWED)
                    },
                    shape = RoundedCornerShape(WawartsRadius.Pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentOn
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Loan",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        item(key = "loans_tabs", contentType = "tabs") {
            SegmentedPillBar(
                options = listOf(if (paydayMode) "Payday Plan" else "Payoff Plan", "I Owe", "Owed to Me"),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it }
            )
        }

        when (tabIndex) {
            // TAB 0: PAYOFF / PAYDAY PLAN
            0 -> {
                if (paydayMode && activeCycle != null) {
                    item(key = "active_payday_hero_${activeCycle.id}", contentType = "payday_hero") {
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
                        item(key = "checklist_header", contentType = "section_header") {
                            SectionHeader(
                                title = "Payday Checklist · ${activeCycle.completedCount}/${activeCycle.totalCount} paid"
                            )
                        }
                        items(sortedItems, key = { "chk_${it.id}" }, contentType = { "checklist_row" }) { item ->
                            PaydayChecklistRowCard(
                                item = item,
                                symbol = sym,
                                hide = hide,
                                onCheckOff = { onCheckOffChecklistItem(item) },
                                onRemove = { onRemoveChecklistItem(item.id) }
                            )
                        }
                    }

                    item(key = "upcoming_preview_header", contentType = "section_header") {
                        SectionHeader(
                            title = "Upcoming Obligations Preview",
                            actionLabel = "Configure",
                            onActionClick = onConfigureStipend
                        )
                    }
                }

                item(key = "obligations_preview_card", contentType = "obligations_preview") {
                    UpcomingObligationsPreviewCard(
                        plan = plan,
                        symbol = sym,
                        hide = hide,
                        paydayModeEnabled = paydayMode,
                        isPrimaryHero = !paydayMode || activeCycle == null,
                        onConfigureStipend = onConfigureStipend,
                        onStartPaydayFlow = onStartPaydayFlow,
                        onLogRegularIncome = onLogRegularIncome
                    )
                }

                item(key = "recurring_bills_summary", contentType = "bills_summary") {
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
                    item(key = "empty_payday_loans", contentType = "empty_state") {
                        EmptyStateCard(
                            icon = Icons.Rounded.CheckCircle,
                            title = "No active debts",
                            subtitle = "Add any loans from SPayLater, GLoan, SLoan, Maya Credit, or friends to organize your payday set-asides automatically.",
                            actionLabel = "Track a Loan",
                            onAction = { onAddLoan(LoanDirection.BORROWED) }
                        )
                    }
                } else {
                    if (plan.platformGroups.isNotEmpty()) {
                        item(key = "platforms_header", contentType = "section_header") {
                            val platTotal = plan.platformGroups.sumOf { it.plannedPayoffMinor }
                            SectionHeader(
                                title = "Platforms · ${MoneyFormatter.format(platTotal, sym, hide, false)} planned"
                            )
                        }
                        items(plan.platformGroups, key = { "P:${it.counterpartyName}" }, contentType = { "payoff_group" }) { group ->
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
                        item(key = "people_header", contentType = "section_header") {
                            val peopleTotal = plan.personGroups.sumOf { it.plannedPayoffMinor }
                            SectionHeader(
                                title = "People & Friends · ${MoneyFormatter.format(peopleTotal, sym, hide, false)} planned"
                            )
                        }
                        items(plan.personGroups, key = { "H:${it.counterpartyName}" }, contentType = { "payoff_group" }) { group ->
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
                item(key = "borrowed_summary", contentType = "direction_summary") {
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
                    item(key = "empty_borrowed", contentType = "empty_state") {
                        EmptyStateCard(
                            icon = Icons.Rounded.Handshake,
                            title = "No active debts",
                            subtitle = "Track loans from lending platforms or friends, installments, due dates, and partial repayments.",
                            actionLabel = "Track a Loan",
                            onAction = { onAddLoan(LoanDirection.BORROWED) }
                        )
                    }
                } else if (groupBorrowedByCounterparty) {
                    items(borrowedGrouped, key = { "BG:${it.counterpartyKind.name}:${it.counterpartyName}" }, contentType = { "payoff_group" }) { group ->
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
                    items(borrowedList, key = { it.id }, contentType = { "loan_card" }) { loan ->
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
                item(key = "lent_summary", contentType = "direction_summary") {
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
                    item(key = "empty_lent", contentType = "empty_state") {
                        EmptyStateCard(
                            icon = Icons.Rounded.Person,
                            title = "No active lent loans",
                            subtitle = "Keep track of money you lent to friends so nothing slips through the cracks.",
                            actionLabel = "Log Lent Money",
                            onAction = { onAddLoan(LoanDirection.LENT) }
                        )
                    }
                } else {
                    items(lentList, key = { it.id }, contentType = { "loan_card" }) { loan ->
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
        cornerRadius = WawartsRadius.Hero,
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
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = cycle.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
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
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = NumericFontFeatures),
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
                shape = RoundedCornerShape(WawartsRadius.Chip),
                border = BorderStroke(1.dp, colors.borderStrong),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Configure",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = "INCOME RECEIVED",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            ),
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
                    fontFeatureSettings = NumericFontFeatures
                ),
                color = if (cycle.totalCount > 0 && cycle.completedCount == cycle.totalCount) colors.positive else colors.textPrimary
            )
            if (cycle.totalCount > 0) {
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                    color = colors.textSecondary
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(WawartsRadius.Pill))
                .background(colors.surfaceElevated)
        ) {
            if (cycle.completedCount > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(8.dp)
                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                        .background(if (progress >= 1f) colors.positive else colors.accent)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Reserved unpaid protection strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(WawartsRadius.Button))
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
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                        color = colors.textTertiary
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedButton(
            onClick = onStartPaydayFlow,
            shape = RoundedCornerShape(WawartsRadius.Button),
            border = BorderStroke(1.dp, colors.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp),
            contentPadding = PaddingValues(vertical = 10.dp, horizontal = 14.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Start New Payday Cycle",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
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
        containerColor = if (item.isCompleted) colors.surfaceMuted else colors.surfaceCard,
        padding = PaddingValues(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .then(
                        if (!item.isCompleted) {
                            Modifier.clickable(
                                role = Role.Checkbox,
                                onClickLabel = "Mark ${item.title} paid"
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCheckOff()
                            }
                        } else {
                            Modifier
                        }
                    )
                    .semantics {
                        role = Role.Checkbox
                        stateDescription = if (item.isCompleted) "Paid" else "Unpaid"
                    },
                contentAlignment = Alignment.Center
            ) {
                if (item.isCompleted) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = colors.positive,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .border(2.dp, kindTint.copy(alpha = 0.85f), CircleShape)
                    )
                }
            }

            Spacer(Modifier.width(4.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (item.isCompleted) colors.textSecondary else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    item.isCompleted -> "Paid via ${item.paidFromAccountName ?: "Tracking only"}"
                    item.kind == ChecklistItemKind.SAVINGS && !item.targetAccountName.isNullOrBlank() ->
                        "To ${item.targetAccountName}"
                    else -> item.kind.label
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.isCompleted) colors.textTertiary else kindTint.copy(alpha = 0.85f),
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
                    showDecimalsIfZero = false,
                    modifier = Modifier.padding(end = 8.dp)
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TabularMoneyText(
                        amountMinor = item.plannedAmountMinor,
                        symbol = symbol,
                        hide = hide,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        showDecimalsIfZero = false
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Remove from checklist",
                                onClick = onRemove
                            )
                            .semantics {
                                contentDescription = "Remove ${item.title} from checklist"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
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
    paydayModeEnabled: Boolean,
    isPrimaryHero: Boolean,
    onConfigureStipend: () -> Unit,
    onStartPaydayFlow: () -> Unit,
    onLogRegularIncome: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    WawartsCard(
        luminousHero = isPrimaryHero,
        cornerRadius = if (isPrimaryHero) WawartsRadius.Hero else WawartsRadius.Card,
        padding = PaddingValues(if (isPrimaryHero) 22.dp else 18.dp)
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
                IconBadge(icon = Icons.Rounded.CalendarMonth, tint = colors.accent, size = 34.dp, iconSize = 18.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPrimaryHero) "EXPECTED PAYDAY INCOME" else "NEXT PAYDAY ESTIMATE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        ),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Expected day ${plan.stipendDayOfMonth} of month",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = NumericFontFeatures),
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isPrimaryHero) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onConfigureStipend,
                    shape = RoundedCornerShape(WawartsRadius.Chip),
                    border = BorderStroke(1.dp, colors.borderStrong),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Configure",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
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
            savingsMinor = plan.plannedSavingsMinor,
            showLegend = false
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AllocationLegendDot(colors.negative, "Loans")
                Spacer(Modifier.height(4.dp))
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
                AllocationLegendDot(colors.warning, "Bills")
                Spacer(Modifier.height(4.dp))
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
                AllocationLegendDot(colors.info, "Savings")
                Spacer(Modifier.height(4.dp))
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
                AllocationLegendDot(
                    color = if (plan.shortfallMinor > 0L) colors.negative else colors.accent,
                    label = if (plan.shortfallMinor > 0L) "Shortfall" else "Leftover"
                )
                Spacer(Modifier.height(4.dp))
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
            onClick = if (paydayModeEnabled) onStartPaydayFlow else onLogRegularIncome,
            shape = RoundedCornerShape(WawartsRadius.Button),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isPrimaryHero) colors.accent else colors.accentSoft,
                contentColor = if (isPrimaryHero) colors.accentOn else colors.accent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 42.dp),
            contentPadding = PaddingValues(vertical = 11.dp, horizontal = 14.dp)
        ) {
            Text(
                text = if (paydayModeEnabled) "Log Payday & Build Checklist" else "Log Income Received",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PaydayAllocationBar(
    stipendMinor: Long,
    loansMinor: Long,
    billsMinor: Long,
    savingsMinor: Long,
    showLegend: Boolean = true
) {
    if (billsMinor <= 0L) {
        StipendAllocationBar(
            stipendMinor = stipendMinor,
            loansMinor = loansMinor,
            savingsMinor = savingsMinor,
            showLegend = showLegend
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
        if (showLegend) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AllocationLegendDot(colors.negative, "Loans")
                AllocationLegendDot(colors.warning, "Bills")
                AllocationLegendDot(colors.info, "Savings")
                AllocationLegendDot(colors.accent, "Leftover")
            }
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
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
                val subtitleText = buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.textSecondary)) {
                        append("Total left ${MoneyFormatter.format(group.totalRemainingMinor, symbol, hide, false)}")
                    }
                    if (dueInfo != null) {
                        val dueColor = when (dueInfo.second) {
                            DueUrgency.OVERDUE -> colors.negative
                            DueUrgency.SOON -> colors.warning
                            DueUrgency.NORMAL -> colors.textTertiary
                        }
                        withStyle(SpanStyle(color = colors.textTertiary)) {
                            append(" · ")
                        }
                        withStyle(SpanStyle(color = dueColor, fontWeight = FontWeight.Medium)) {
                            append(dueInfo.first)
                        }
                    }
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = NumericFontFeatures),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                    shape = RoundedCornerShape(WawartsRadius.Chip),
                    border = BorderStroke(1.dp, colors.borderStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Text(
                        text = if (expanded) "Hide items" else "Breakdown",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onPayGroup,
                    shape = RoundedCornerShape(WawartsRadius.Chip),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentSoft,
                        contentColor = colors.accent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 36.dp)
                ) {
                    Text(
                        text = "Pay ${MoneyFormatter.format(group.plannedPayoffMinor, symbol, hide, false)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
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
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = NumericFontFeatures),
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
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp
                ),
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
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
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = NumericFontFeatures),
                color = colors.textTertiary
            )
            Text(
                text = if (showSettled) "Hide settled" else "Show settled",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .offset(x = 6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleSettled)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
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
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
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
                val footerText = when {
                    loan.paidMinor > 0L ->
                        "Paid ${MoneyFormatter.format(loan.paidMinor, symbol, hide, false)} (${(progress * 100).toInt()}%)"
                    isBorrowed && loan.includeInNextStipend -> "Included in payday plan"
                    isBorrowed -> "Not in payday plan"
                    loan.repaymentType == LoanRepaymentType.INSTALLMENT -> "Unpaid · Installments"
                    else -> "Unpaid · Lump-sum"
                }
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(WawartsRadius.Chip),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentSoft,
                        contentColor = colors.accent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Text(
                        text = if (isBorrowed) "Pay Now" else "Mark Repaid",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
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
