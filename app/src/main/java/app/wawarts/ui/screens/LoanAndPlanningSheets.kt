package app.wawarts.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.AccountType
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.AppSettings
import app.wawarts.domain.ChecklistItemKind
import app.wawarts.domain.CounterpartyPayoffGroup
import app.wawarts.domain.DateFormatters
import app.wawarts.domain.DueUrgency
import app.wawarts.domain.FinanceEngine
import app.wawarts.domain.LoanCounterpartyKind
import app.wawarts.domain.LoanDirection
import app.wawarts.domain.LoanRepaymentType
import app.wawarts.domain.LoanWithProgress
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.PaydayAllocationDraft
import app.wawarts.domain.PaydayChecklistItem
import app.wawarts.ui.WawartsUiState
import app.wawarts.ui.components.SegmentedPillBar
import app.wawarts.ui.components.StatusPill
import app.wawarts.ui.components.SyncModalSheetStatusBar
import app.wawarts.ui.components.TabularMoneyText
import app.wawarts.ui.components.WawartsCard
import app.wawarts.ui.components.WawartsConfirmDialog
import app.wawarts.ui.components.wawartsInputColors
import app.wawarts.ui.components.wawartsSwitchColors
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.min

private val QuickLoanPlatforms = listOf(
    "SPayLater", "SLoan", "GLoan", "GGives", "Maya Credit", "Atome", "Billease"
)

private fun nextDayOfMonthDate(day: Int, today: LocalDate = LocalDate.now()): LocalDate {
    val thisYm = YearMonth.from(today)
    val clampedThis = min(day.coerceIn(1, 31), thisYm.lengthOfMonth())
    val candidate = thisYm.atDay(clampedThis)
    return if (!candidate.isBefore(today)) {
        candidate
    } else {
        val nextYm = thisYm.plusMonths(1)
        nextYm.atDay(min(day.coerceIn(1, 31), nextYm.lengthOfMonth()))
    }
}

private fun nextMonthPaydayDate(paydayDay: Int, today: LocalDate = LocalDate.now()): LocalDate {
    val safeDay = paydayDay.coerceIn(1, 28)
    val thisYm = YearMonth.from(today)
    val thisCandidate = thisYm.atDay(min(safeDay, thisYm.lengthOfMonth()))
    return if (thisCandidate.isAfter(today.plusDays(6))) {
        thisCandidate
    } else {
        val nextYm = thisYm.plusMonths(1)
        nextYm.atDay(min(safeDay, nextYm.lengthOfMonth()))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LoanEditorSheet(
    initialDirection: LoanDirection,
    editing: LoanWithProgress?,
    accounts: List<AccountWithBalance>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onAdd: (
        direction: LoanDirection,
        kind: LoanCounterpartyKind,
        counterpartyName: String,
        title: String,
        principalMinor: Long,
        dueDateEpochDay: Long?,
        note: String,
        accountId: Long?,
        includeInNextPayday: Boolean,
        plannedPayMinor: Long?,
        recordInitialCashFlow: Boolean,
        repaymentType: LoanRepaymentType,
        installmentCount: Int,
        installmentsPaid: Int,
        installmentAmountMinor: Long?
    ) -> Unit,
    onUpdate: (
        loan: LoanWithProgress,
        kind: LoanCounterpartyKind,
        counterpartyName: String,
        title: String,
        principalMinor: Long,
        dueDateEpochDay: Long?,
        note: String,
        includeInNextPayday: Boolean,
        plannedPayMinor: Long?,
        repaymentType: LoanRepaymentType,
        installmentCount: Int,
        installmentAmountMinor: Long?
    ) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }
    val firstSpendableId = remember(activeAccounts) {
        activeAccounts.firstOrNull { it.includeInSpendable }?.id ?: activeAccounts.firstOrNull()?.id
    }
    var submitted by remember { mutableStateOf(false) }

    var direction by remember { mutableStateOf(editing?.direction ?: initialDirection) }
    var counterpartyKind by remember {
        mutableStateOf(
            editing?.counterpartyKind
                ?: if (initialDirection == LoanDirection.LENT) LoanCounterpartyKind.PERSON else LoanCounterpartyKind.PLATFORM
        )
    }
    var counterpartyName by remember { mutableStateOf(editing?.counterpartyName.orEmpty()) }
    var title by remember { mutableStateOf(editing?.title.orEmpty()) }
    var repaymentType by remember { mutableStateOf(editing?.repaymentType ?: LoanRepaymentType.LUMP_SUM) }
    // 0 = Monthly * Months, 1 = Total / Months
    var installmentInputMode by remember {
        mutableIntStateOf(
            if (editing?.repaymentType == LoanRepaymentType.INSTALLMENT && editing.installmentAmountMinor == null) 1 else 0
        )
    }
    var principalText by remember {
        mutableStateOf(editing?.let { MoneyFormatter.minorToInputString(it.principalMinor) }.orEmpty())
    }
    var monthlyAmountText by remember {
        val initialMonthly = editing?.installmentAmountMinor
            ?: editing?.takeIf { it.repaymentType == LoanRepaymentType.INSTALLMENT }?.effectiveInstallmentDueMinor
        mutableStateOf(initialMonthly?.let { MoneyFormatter.minorToInputString(it) }.orEmpty())
    }
    var installmentCountText by remember {
        mutableStateOf(
            if (editing?.repaymentType == LoanRepaymentType.INSTALLMENT) {
                editing.installmentCount.coerceAtLeast(2).toString()
            } else {
                "3"
            }
        )
    }
    var installmentsPaidText by remember {
        mutableStateOf(editing?.installmentsPaid?.toString() ?: "0")
    }
    var dueDateText by remember {
        mutableStateOf(editing?.dueDateEpochDay?.let { DateFormatters.formatIsoDate(it) }.orEmpty())
    }
    var note by remember { mutableStateOf(editing?.note.orEmpty()) }

    // Wallet linking toggle (only used when creating a new loan)
    var affectWalletNow by remember { mutableStateOf(editing?.affectWalletOnCreate ?: false) }
    var selectedAccountId by remember { mutableStateOf<Long?>(editing?.accountId ?: firstSpendableId) }

    var includeInPayday by remember { mutableStateOf(editing?.includeInNextStipend ?: true) }
    var plannedPayText by remember {
        mutableStateOf(editing?.plannedStipendPayMinor?.let { MoneyFormatter.minorToInputString(it) }.orEmpty())
    }

    val parsedMonths = installmentCountText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val computedPrincipalMinor: Long
    val computedMonthlyMinor: Long?
    if (repaymentType == LoanRepaymentType.INSTALLMENT) {
        if (installmentInputMode == 0) {
            val monthly = MoneyFormatter.parseToMinor(monthlyAmountText) ?: 0L
            computedMonthlyMinor = monthly.takeIf { it > 0L }
            computedPrincipalMinor = if (parsedMonths >= 2 && monthly > 0L) monthly * parsedMonths else 0L
        } else {
            val total = MoneyFormatter.parseToMinor(principalText) ?: 0L
            computedPrincipalMinor = total
            computedMonthlyMinor = if (parsedMonths >= 2 && total > 0L) {
                ceil(total.toDouble() / parsedMonths.toDouble()).toLong()
            } else {
                null
            }
        }
    } else {
        computedPrincipalMinor = MoneyFormatter.parseToMinor(principalText) ?: 0L
        computedMonthlyMinor = null
    }
    val parsedAlreadyPaid = if (repaymentType == LoanRepaymentType.INSTALLMENT && parsedMonths >= 2) {
        (installmentsPaidText.toIntOrNull() ?: 0).coerceIn(0, parsedMonths - 1)
    } else {
        0
    }
    val dueDateInvalid = dueDateText.isNotBlank() && DateFormatters.parseIsoDate(dueDateText) == null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = WawartsRadius.Sheet, topEnd = WawartsRadius.Sheet),
        modifier = Modifier.statusBarsPadding()
    ) {
        SyncModalSheetStatusBar()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (editing == null) "Add Loan" else "Edit Loan",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary
            )

            Spacer(Modifier.height(14.dp))

            if (editing == null) {
                SegmentedPillBar(
                    options = listOf("I Owe (Borrowed)", "Owed to Me (Lent)"),
                    selectedIndex = if (direction == LoanDirection.BORROWED) 0 else 1,
                    onSelect = { idx ->
                        direction = if (idx == 0) LoanDirection.BORROWED else LoanDirection.LENT
                        counterpartyKind = if (direction == LoanDirection.LENT) {
                            LoanCounterpartyKind.PERSON
                        } else {
                            LoanCounterpartyKind.PLATFORM
                        }
                    }
                )
                Spacer(Modifier.height(12.dp))
            }

            if (direction == LoanDirection.BORROWED) {
                SegmentedPillBar(
                    options = listOf("Platform / App", "Friend / Person"),
                    selectedIndex = if (counterpartyKind == LoanCounterpartyKind.PLATFORM) 0 else 1,
                    onSelect = {
                        counterpartyKind = if (it == 0) LoanCounterpartyKind.PLATFORM else LoanCounterpartyKind.PERSON
                    }
                )
                Spacer(Modifier.height(12.dp))
            }

            if (direction == LoanDirection.BORROWED && counterpartyKind == LoanCounterpartyKind.PLATFORM) {
                Text("Quick Pick Platform", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickLoanPlatforms.forEach { plat ->
                        SelectablePill(
                            label = plat,
                            selected = counterpartyName.equals(plat, ignoreCase = true),
                            tint = colors.warning,
                            onClick = { counterpartyName = plat }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = counterpartyName,
                    onValueChange = { counterpartyName = it },
                    label = {
                        Text(
                            if (counterpartyKind == LoanCounterpartyKind.PLATFORM) "Platform"
                            else if (direction == LoanDirection.BORROWED) "Lender"
                            else "Borrower"
                        )
                    },
                    placeholder = {
                        Text(if (counterpartyKind == LoanCounterpartyKind.PLATFORM) "e.g. SPayLater" else "e.g. Carlo")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    colors = wawartsInputColors(),
                    modifier = Modifier.weight(1.1f)
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Item / Label") },
                    placeholder = { Text("e.g. Headphones") },
                    singleLine = true,
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    colors = wawartsInputColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(14.dp))

            Text("Repayment Schedule", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
            SegmentedPillBar(
                options = listOf("Lump-Sum", "Installments"),
                selectedIndex = if (repaymentType == LoanRepaymentType.LUMP_SUM) 0 else 1,
                onSelect = { idx ->
                    val nextType = if (idx == 0) LoanRepaymentType.LUMP_SUM else LoanRepaymentType.INSTALLMENT
                    if (nextType != repaymentType) {
                        repaymentType = nextType
                        if (nextType == LoanRepaymentType.INSTALLMENT) {
                            if ((installmentCountText.toIntOrNull() ?: 0) < 2) installmentCountText = "3"
                            if (monthlyAmountText.isBlank() && principalText.isNotBlank()) {
                                val tot = MoneyFormatter.parseToMinor(principalText) ?: 0L
                                val m = installmentCountText.toIntOrNull()?.coerceAtLeast(2) ?: 3
                                if (tot > 0L) {
                                    monthlyAmountText = MoneyFormatter.minorToInputString(
                                        ceil(tot.toDouble() / m.toDouble()).toLong()
                                    )
                                }
                            }
                        } else if (principalText.isBlank() && computedPrincipalMinor > 0L) {
                            principalText = MoneyFormatter.minorToInputString(computedPrincipalMinor)
                        }
                    }
                }
            )

            Spacer(Modifier.height(12.dp))

            if (repaymentType == LoanRepaymentType.LUMP_SUM) {
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it },
                    label = { Text("Amount ($currencySymbol)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = NumericFontFeatures),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    colors = wawartsInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // Multi-month installment entry
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectablePill(
                        label = "Enter Monthly",
                        selected = installmentInputMode == 0,
                        tint = colors.info,
                        onClick = {
                            if (installmentInputMode != 0) {
                                if (computedMonthlyMinor != null) {
                                    monthlyAmountText = MoneyFormatter.minorToInputString(computedMonthlyMinor)
                                }
                                installmentInputMode = 0
                            }
                        }
                    )
                    SelectablePill(
                        label = "Enter Total",
                        selected = installmentInputMode == 1,
                        tint = colors.info,
                        onClick = {
                            if (installmentInputMode != 1) {
                                if (computedPrincipalMinor > 0L) {
                                    principalText = MoneyFormatter.minorToInputString(computedPrincipalMinor)
                                }
                                installmentInputMode = 1
                            }
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (installmentInputMode == 0) {
                        OutlinedTextField(
                            value = monthlyAmountText,
                            onValueChange = { monthlyAmountText = it },
                            label = { Text("Monthly ($currencySymbol)") },
                            placeholder = { Text("850") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = NumericFontFeatures),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(WawartsRadius.Control),
                            colors = wawartsInputColors(),
                            modifier = Modifier.weight(1.3f)
                        )
                    } else {
                        OutlinedTextField(
                            value = principalText,
                            onValueChange = { principalText = it },
                            label = { Text("Total Payable ($currencySymbol)") },
                            placeholder = { Text("5100") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = NumericFontFeatures),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(WawartsRadius.Control),
                            colors = wawartsInputColors(),
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                    OutlinedTextField(
                        value = installmentCountText,
                        onValueChange = { installmentCountText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Months") },
                        placeholder = { Text("6") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = NumericFontFeatures),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(WawartsRadius.Control),
                        colors = wawartsInputColors(),
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(3, 6, 9, 12, 18, 24).forEach { m ->
                        SelectablePill(
                            label = "${m}m",
                            selected = parsedMonths == m,
                            tint = colors.accent,
                            onClick = { installmentCountText = m.toString() }
                        )
                    }
                }

                if (computedPrincipalMinor > 0L && computedMonthlyMinor != null && parsedMonths >= 2) {
                    Spacer(Modifier.height(10.dp))
                    WawartsCard(
                        containerColor = colors.surfaceElevated,
                        cornerRadius = 14.dp,
                        padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Auto-Calculated Plan", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                                Text(
                                    text = "$parsedMonths monthly payments",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = NumericFontFeatures),
                                    color = colors.textSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (installmentInputMode == 0) "Total Payable" else "Monthly Due",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textTertiary
                                )
                                TabularMoneyText(
                                    amountMinor = if (installmentInputMode == 0) computedPrincipalMinor else computedMonthlyMinor,
                                    symbol = currencySymbol,
                                    hide = false,
                                    color = colors.info,
                                    fontSize = 15.sp,
                                    showDecimalsIfZero = false
                                )
                            }
                        }
                    }
                }

                if (editing == null) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = installmentsPaidText,
                        onValueChange = { installmentsPaidText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Already Paid Months (optional)") },
                        placeholder = { Text("0 (for new plan)") },
                        supportingText = {
                            Text("For mid-plan loans (e.g. 2 of 6 already paid) — records prior payments as tracking only.")
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(WawartsRadius.Control),
                        colors = wawartsInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            var showLoanDatePicker by remember { mutableStateOf(false) }
            if (showLoanDatePicker) {
                val initEpochMs = (DateFormatters.parseIsoDate(dueDateText) ?: LocalDate.now().toEpochDay()) * 86_400_000L
                val pickerState = rememberDatePickerState(initialSelectedDateMillis = initEpochMs)
                DatePickerDialog(
                    onDismissRequest = { showLoanDatePicker = false },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pickerState.selectedDateMillis?.let { ms ->
                                    val epochDay = Instant.ofEpochMilli(ms).atZone(ZoneId.of("UTC")).toLocalDate().toEpochDay()
                                    dueDateText = DateFormatters.formatIsoDate(epochDay)
                                }
                                showLoanDatePicker = false
                            }
                        ) { Text("Select", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showLoanDatePicker = false }) { Text("Cancel", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                    }
                ) {
                    DatePicker(state = pickerState)
                }
            }

            OutlinedTextField(
                value = dueDateText,
                onValueChange = { dueDateText = it },
                label = {
                    Text(
                        if (repaymentType == LoanRepaymentType.INSTALLMENT) "Next Due Date (YYYY-MM-DD)"
                        else "Due Date (YYYY-MM-DD, optional)"
                    )
                },
                placeholder = { Text("e.g. 2026-12-15") },
                isError = dueDateInvalid,
                supportingText = if (dueDateInvalid) {
                    { Text("Use YYYY-MM-DD or pick a date", color = colors.negative) }
                } else null,
                trailingIcon = {
                    IconButton(onClick = { showLoanDatePicker = true }) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Pick date",
                            tint = colors.accent
                        )
                    }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val today = LocalDate.now()
                listOf(
                    "5th" to nextDayOfMonthDate(5, today),
                    "15th" to nextDayOfMonthDate(15, today),
                    "30th" to nextDayOfMonthDate(30, today),
                    "+7d" to today.plusDays(7),
                    "+30d" to today.plusDays(30)
                ).forEach { (lbl, dt) ->
                    val iso = DateFormatters.formatIsoDate(dt.toEpochDay())
                    SelectablePill(
                        label = lbl,
                        selected = dueDateText == iso,
                        tint = colors.accent,
                        onClick = { dueDateText = iso }
                    )
                }
            }

            if (editing == null) {
                Spacer(Modifier.height(14.dp))
                Text("Wallet Balance Impact", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Spacer(Modifier.height(8.dp))
                SegmentedPillBar(
                    options = listOf(
                        "Tracking only / BNPL",
                        if (direction == LoanDirection.BORROWED) "Add to wallet now" else "Deduct from wallet now"
                    ),
                    selectedIndex = if (affectWalletNow) 1 else 0,
                    onSelect = { idx ->
                        affectWalletNow = idx == 1
                        if (affectWalletNow && selectedAccountId == null) {
                            selectedAccountId = firstSpendableId
                        }
                    }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (!affectWalletNow) {
                        "Best for SPayLater, BNPL purchases, or existing debt — leaves wallet balances untouched."
                    } else if (direction == LoanDirection.BORROWED) {
                        "Deposits borrowed cash into the selected wallet right away."
                    } else {
                        "Deducts lent cash from the selected wallet right away."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary
                )

                if (affectWalletNow && activeAccounts.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeAccounts.forEach { acc ->
                            SelectablePill(
                                label = acc.name,
                                selected = selectedAccountId == acc.id,
                                tint = Color(acc.colorHex),
                                onClick = { selectedAccountId = acc.id }
                            )
                        }
                    }
                }
            }

            if (direction == LoanDirection.BORROWED) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Include in Next Payday Plan",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (repaymentType == LoanRepaymentType.INSTALLMENT) {
                                "Automatically reserves 1 monthly installment on payday."
                            } else {
                                "Automatically reserves this payoff from your next payday."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = includeInPayday,
                        onCheckedChange = { includeInPayday = it },
                        colors = wawartsSwitchColors()
                    )
                }

                if (includeInPayday) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = plannedPayText,
                        onValueChange = { plannedPayText = it },
                        label = { Text("Custom Payday Set-Aside ($currencySymbol, optional)") },
                        placeholder = {
                            Text(
                                if (repaymentType == LoanRepaymentType.INSTALLMENT && computedMonthlyMinor != null) {
                                    "Auto: ${MoneyFormatter.format(computedMonthlyMinor, currencySymbol, false, false)}/mo"
                                } else {
                                    "Leave blank to reserve full remaining"
                                }
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(WawartsRadius.Control),
                        colors = wawartsInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Notes (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            val scheduleValid = repaymentType == LoanRepaymentType.LUMP_SUM || parsedMonths >= 2
            val canSave = counterpartyName.isNotBlank() && computedPrincipalMinor > 0L && scheduleValid && !dueDateInvalid && !submitted
            Button(
                onClick = {
                    if (submitted) return@Button
                    submitted = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val dueDay = DateFormatters.parseIsoDate(dueDateText)
                    val plannedMinor = MoneyFormatter.parseToMinor(plannedPayText)?.takeIf { it > 0L }
                    val safeCount = if (repaymentType == LoanRepaymentType.INSTALLMENT) parsedMonths.coerceAtLeast(2) else 1
                    if (editing == null) {
                        val finalAccountId = if (affectWalletNow) selectedAccountId else null
                        onAdd(
                            direction,
                            counterpartyKind,
                            counterpartyName,
                            title,
                            computedPrincipalMinor,
                            dueDay,
                            note,
                            finalAccountId,
                            includeInPayday,
                            plannedMinor,
                            affectWalletNow && finalAccountId != null,
                            repaymentType,
                            safeCount,
                            parsedAlreadyPaid,
                            computedMonthlyMinor
                        )
                    } else {
                        onUpdate(
                            editing,
                            counterpartyKind,
                            counterpartyName,
                            title,
                            computedPrincipalMinor,
                            dueDay,
                            note,
                            includeInPayday,
                            plannedMinor,
                            repaymentType,
                            safeCount,
                            computedMonthlyMinor
                        )
                    }
                    onDismiss()
                },
                enabled = canSave,
                shape = RoundedCornerShape(WawartsRadius.Button),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentOn
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = if (editing == null) "Save Loan" else "Update Loan",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartPaydayFlowSheet(
    state: WawartsUiState,
    onDismiss: () -> Unit,
    onConfirm: (
        label: String,
        amountMinor: Long,
        accountId: Long,
        expectedNextPaydayEpochDay: Long?,
        allocations: List<PaydayAllocationDraft>,
        note: String,
        recordIncomeTransaction: Boolean,
        startEpochMs: Long
    ) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val sym = state.settings.currencySymbol
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(state.accounts) { state.accounts.filter { !it.isArchived } }

    val today = remember { LocalDate.now() }
    val defaultLabel = remember(today) {
        "${today.format(DateTimeFormatter.ofPattern("MMM"))} Payday"
    }
    val defaultNextPayday = remember(today, state.settings.stipendDayOfMonth) {
        nextMonthPaydayDate(state.settings.stipendDayOfMonth, today)
    }

    var step by remember { mutableIntStateOf(1) }
    var cycleLabel by remember { mutableStateOf(defaultLabel) }
    var amountText by remember {
        mutableStateOf(MoneyFormatter.minorToInputString(state.settings.stipendAmountMinor))
    }
    var selectedAccountId by remember {
        val preferred = state.settings.lastUsedAccountId?.takeIf { id -> activeAccounts.any { it.id == id } }
        mutableLongStateOf(
            preferred
                ?: activeAccounts.firstOrNull { it.includeInSpendable }?.id
                ?: activeAccounts.firstOrNull()?.id
                ?: 0L
        )
    }
    var nextPaydayText by remember {
        mutableStateOf(DateFormatters.formatIsoDate(defaultNextPayday.toEpochDay()))
    }
    var alreadyReceived by remember { mutableStateOf(false) }
    var cycleStartDate by remember { mutableStateOf(today) }
    var note by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    val initialDrafts = remember(state.stipendPlan, state.accounts) {
        FinanceEngine.buildPaydayAllocationDrafts(state.stipendPlan, state.accounts)
    }
    val drafts = remember(initialDrafts) {
        mutableStateListOf<PaydayAllocationDraft>().apply { addAll(initialDrafts) }
    }
    val draftAmountInputs = remember(initialDrafts) {
        mutableStateMapOf<String, String>().apply {
            initialDrafts.forEach { d ->
                put(d.key, MoneyFormatter.minorToInputString(d.plannedAmountMinor))
            }
        }
    }

    val incomeMinor = MoneyFormatter.parseToMinor(amountText) ?: 0L
    val nextPaydayInvalid = nextPaydayText.isNotBlank() && DateFormatters.parseIsoDate(nextPaydayText) == null
    val reservedMinor = drafts.sumOf { d ->
        if (!d.included) 0L
        else {
            val raw = draftAmountInputs[d.key].orEmpty()
            if (raw.isBlank()) 0L else (MoneyFormatter.parseToMinor(raw) ?: 0L).coerceAtLeast(0L)
        }
    }
    val freeToSpendMinor = incomeMinor - reservedMinor

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = WawartsRadius.Sheet, topEnd = WawartsRadius.Sheet),
        modifier = Modifier.statusBarsPadding()
    ) {
        SyncModalSheetStatusBar()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            // Step header + 2-segment progress pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (step == 1) "STEP 1 OF 2 · LOG PAYDAY" else "STEP 2 OF 2 · REVIEW CHECKLIST",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                        color = colors.accent
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (step == 1) "Start Payday Cycle" else "Allocate & Lock Obligations",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.accent)
                    )
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (step == 2) colors.accent else colors.surfaceElevated)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (step == 1) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = cycleLabel,
                        onValueChange = { cycleLabel = it },
                        label = { Text("Cycle Name") },
                        placeholder = { Text("e.g. Dec Payday, Mid-Month Stipend") },
                        singleLine = true,
                        shape = RoundedCornerShape(WawartsRadius.Control),
                        colors = wawartsInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = {
                            Text(
                                if (alreadyReceived) "Cycle Income / Stipend Amount ($sym)"
                                else "Exact Amount Received ($sym)"
                            )
                        },
                        placeholder = { Text("0.00") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = NumericFontFeatures),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(WawartsRadius.Control),
                        colors = wawartsInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(WawartsRadius.Control))
                            .background(colors.surfaceElevated.copy(alpha = 0.7f))
                            .clickable { alreadyReceived = !alreadyReceived }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Already in my wallets (track only)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Turn on if your payday already arrived so we don't add it again to your wallet balance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textTertiary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = alreadyReceived,
                            onCheckedChange = { alreadyReceived = it },
                            colors = wawartsSwitchColors()
                        )
                    }

                    if (!alreadyReceived) {
                        Column {
                            Text("Deposit Into Wallet", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeAccounts.forEach { acc ->
                                    SelectablePill(
                                        label = acc.name,
                                        selected = acc.id == selectedAccountId,
                                        tint = Color(acc.colorHex),
                                        onClick = { selectedAccountId = acc.id }
                                    )
                                }
                            }
                        }
                    } else {
                        Column {
                            Text("When did this payday arrive?", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val firstOfMonth = today.withDayOfMonth(1)
                                val fifteenth = today.withDayOfMonth(15.coerceAtMost(today.lengthOfMonth()))
                                val startOptions = buildList {
                                    add("Today" to today)
                                    add("1st of month" to firstOfMonth)
                                    if (!fifteenth.isAfter(today)) add("15th of month" to fifteenth)
                                    add("7d ago" to today.minusDays(7))
                                }.distinctBy { it.second }
                                startOptions.forEach { (lbl, dt) ->
                                    SelectablePill(
                                        label = lbl,
                                        selected = cycleStartDate == dt,
                                        tint = colors.accent,
                                        onClick = { cycleStartDate = dt }
                                    )
                                }
                            }
                        }
                    }

                    var showPaydayDatePicker by remember { mutableStateOf(false) }
                    if (showPaydayDatePicker) {
                        val initEpochMs = (DateFormatters.parseIsoDate(nextPaydayText) ?: defaultNextPayday.toEpochDay()) * 86_400_000L
                        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initEpochMs)
                        DatePickerDialog(
                            onDismissRequest = { showPaydayDatePicker = false },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        pickerState.selectedDateMillis?.let { ms ->
                                            val epochDay = Instant.ofEpochMilli(ms).atZone(ZoneId.of("UTC")).toLocalDate().toEpochDay()
                                            nextPaydayText = DateFormatters.formatIsoDate(epochDay)
                                        }
                                        showPaydayDatePicker = false
                                    }
                                ) { Text("Select") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showPaydayDatePicker = false }) { Text("Cancel") }
                            }
                        ) {
                            DatePicker(state = pickerState)
                        }
                    }

                    Column {
                        OutlinedTextField(
                            value = nextPaydayText,
                            onValueChange = { nextPaydayText = it },
                            label = { Text("Expected Next Payday (YYYY-MM-DD)") },
                            placeholder = { Text("e.g. 2027-01-15") },
                            isError = nextPaydayInvalid,
                            supportingText = if (nextPaydayInvalid) {
                                { Text("Use YYYY-MM-DD or pick a date", color = colors.negative) }
                            } else null,
                            trailingIcon = {
                                IconButton(onClick = { showPaydayDatePicker = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = "Pick next payday date",
                                        tint = colors.accent
                                    )
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                            shape = RoundedCornerShape(WawartsRadius.Control),
                            colors = wawartsInputColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val chips = listOf(
                                "+15d" to today.plusDays(15),
                                "+30d" to today.plusDays(30),
                                "Day ${state.settings.stipendDayOfMonth}" to defaultNextPayday
                            )
                            chips.forEach { (lbl, dt) ->
                                val iso = DateFormatters.formatIsoDate(dt.toEpochDay())
                                SelectablePill(
                                    label = lbl,
                                    selected = nextPaydayText == iso,
                                    tint = colors.accent,
                                    onClick = { nextPaydayText = iso }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        placeholder = { Text("e.g. Salary, Scholarship stipend") },
                        singleLine = true,
                        shape = RoundedCornerShape(WawartsRadius.Control),
                        colors = wawartsInputColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(4.dp))
                }

                Spacer(Modifier.height(14.dp))

                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        step = 2
                    },
                    enabled = incomeMinor > 0L && !nextPaydayInvalid && (alreadyReceived || selectedAccountId != 0L),
                    shape = RoundedCornerShape(WawartsRadius.Button),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentOn
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "Review Allocations",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(14.dp))
            } else {
                // STEP 2: Interactive checklist review with inline toggles & amounts
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (drafts.isEmpty()) {
                        WawartsCard(
                            containerColor = colors.surfaceElevated,
                            padding = PaddingValues(16.dp)
                        ) {
                            Text(
                                text = "No obligations queued",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "All of your payday income will be Free-to-Spend. You can add loans, recurring bills, or planned savings anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    } else {
                        Text(
                            text = "Toggle obligations to reserve from Free-to-Spend and adjust amounts if needed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        drafts.forEachIndexed { idx, draft ->
                            val kindTint = when (draft.kind) {
                                ChecklistItemKind.LOAN_GROUP -> colors.negative
                                ChecklistItemKind.RECURRING_BILL -> colors.warning
                                ChecklistItemKind.SAVINGS -> colors.info
                            }
                            WawartsCard(
                                containerColor = if (draft.included) colors.surfaceElevated else colors.surfaceCard,
                                borderColor = if (draft.included) kindTint.copy(alpha = 0.25f) else colors.border,
                                cornerRadius = 14.dp,
                                padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = draft.included,
                                        onCheckedChange = { checked ->
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            drafts[idx] = draft.copy(included = checked)
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = colors.accent,
                                            checkmarkColor = colors.accentOn,
                                            uncheckedColor = colors.textTertiary
                                        ),
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = draft.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (draft.included) colors.textPrimary else colors.textTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        StatusPill(text = draft.kind.label, tint = kindTint)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (draft.included) {
                                        OutlinedTextField(
                                            value = draftAmountInputs[draft.key].orEmpty(),
                                            onValueChange = { raw ->
                                                draftAmountInputs[draft.key] = raw
                                                val parsed = if (raw.isBlank()) 0L else MoneyFormatter.parseToMinor(raw)
                                                if (parsed != null) {
                                                    drafts[idx] = draft.copy(plannedAmountMinor = parsed)
                                                }
                                            },
                                            prefix = { Text(sym, style = MaterialTheme.typography.labelMedium) },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = NumericFontFeatures),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            shape = RoundedCornerShape(WawartsRadius.Chip),
                                            colors = wawartsInputColors(),
                                            modifier = Modifier.width(118.dp)
                                        )
                                    } else {
                                        TabularMoneyText(
                                            amountMinor = draft.plannedAmountMinor,
                                            symbol = sym,
                                            hide = false,
                                            color = colors.textTertiary,
                                            fontSize = 13.sp,
                                            showDecimalsIfZero = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                Spacer(Modifier.height(12.dp))

                // Sticky live summary: Income - Reserved = Free-to-Spend
                WawartsCard(
                    containerColor = colors.surfaceElevated,
                    borderColor = if (freeToSpendMinor < 0L) colors.negative.copy(alpha = 0.45f) else colors.accent.copy(alpha = 0.30f),
                    cornerRadius = 16.dp,
                    padding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Income", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                            TabularMoneyText(
                                amountMinor = incomeMinor,
                                symbol = sym,
                                hide = false,
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                showDecimalsIfZero = false
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("− Reserved", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                            TabularMoneyText(
                                amountMinor = reservedMinor,
                                symbol = sym,
                                hide = false,
                                color = colors.warning,
                                fontSize = 14.sp,
                                showDecimalsIfZero = false
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = if (freeToSpendMinor < 0L) "= Shortfall" else "= Free-to-Spend",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (freeToSpendMinor < 0L) colors.negative else colors.positive
                            )
                            TabularMoneyText(
                                amountMinor = freeToSpendMinor,
                                symbol = sym,
                                hide = false,
                                color = if (freeToSpendMinor < 0L) colors.negative else colors.positive,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                showDecimalsIfZero = false
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { step = 1 },
                        enabled = !submitted,
                        shape = RoundedCornerShape(WawartsRadius.Button),
                        border = BorderStroke(1.dp, colors.borderStrong),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text(
                            text = "Back",
                            color = colors.textSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            if (submitted) return@Button
                            submitted = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val finalDrafts = drafts.map { d ->
                                val raw = draftAmountInputs[d.key].orEmpty()
                                val parsed = if (raw.isBlank()) 0L else (MoneyFormatter.parseToMinor(raw) ?: 0L)
                                d.copy(plannedAmountMinor = parsed.coerceAtLeast(0L))
                            }
                            val nextEpoch = DateFormatters.parseIsoDate(nextPaydayText)
                            val startMs = if (alreadyReceived) {
                                // Anchor track-only cycles to start-of-day so same-day expenses remain counted
                                cycleStartDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            } else {
                                System.currentTimeMillis()
                            }
                            onConfirm(
                                cycleLabel.trim().ifBlank { defaultLabel },
                                incomeMinor,
                                selectedAccountId,
                                nextEpoch,
                                finalDrafts,
                                note.trim(),
                                !alreadyReceived,
                                startMs
                            )
                            onDismiss()
                        },
                        enabled = !submitted && incomeMinor > 0L && !nextPaydayInvalid && (alreadyReceived || selectedAccountId != 0L),
                        shape = RoundedCornerShape(WawartsRadius.Button),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentOn
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text(
                            text = "Lock Payday Checklist",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChecklistCheckOffSheet(
    item: PaydayChecklistItem,
    accounts: List<AccountWithBalance>,
    defaultAccountId: Long?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (fromAccountId: Long?, actualAmountMinor: Long, transferFeeMinor: Long, note: String, overrideTargetAccountId: Long?) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sourceAccounts = remember(accounts, item.targetAccountId) {
        accounts.filter { !it.isArchived && (item.kind != ChecklistItemKind.SAVINGS || it.id != item.targetAccountId) }
    }

    val kindTint = when (item.kind) {
        ChecklistItemKind.LOAN_GROUP -> colors.negative
        ChecklistItemKind.RECURRING_BILL -> colors.warning
        ChecklistItemKind.SAVINGS -> colors.info
    }

    var amountText by remember { mutableStateOf(MoneyFormatter.minorToInputString(item.plannedAmountMinor)) }
    var selectedAccountId by remember {
        val preferred = defaultAccountId?.takeIf { id -> sourceAccounts.any { it.id == id } }
        mutableStateOf<Long?>(
            preferred
                ?: sourceAccounts.firstOrNull { it.includeInSpendable }?.id
                ?: sourceAccounts.firstOrNull()?.id
        )
    }
    var overrideTargetAccountId by remember {
        mutableStateOf<Long?>(
            if (item.kind == ChecklistItemKind.SAVINGS && item.targetAccountId == null) {
                accounts.firstOrNull { !it.isArchived && it.type == AccountType.SAVINGS && it.id != selectedAccountId }?.id
            } else {
                null
            }
        )
    }
    LaunchedEffect(selectedAccountId) {
        if (item.kind == ChecklistItemKind.SAVINGS && item.targetAccountId == null &&
            overrideTargetAccountId != null && overrideTargetAccountId == selectedAccountId
        ) {
            overrideTargetAccountId = accounts.firstOrNull {
                !it.isArchived && it.type == AccountType.SAVINGS && it.id != selectedAccountId
            }?.id
        }
    }
    val destinationAccounts = remember(accounts, selectedAccountId) {
        accounts
            .filter { !it.isArchived && it.id != selectedAccountId }
            .sortedByDescending { it.type == AccountType.SAVINGS }
    }
    var feeText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = WawartsRadius.Sheet, topEnd = WawartsRadius.Sheet),
        modifier = Modifier.statusBarsPadding()
    ) {
        SyncModalSheetStatusBar()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                StatusPill(text = item.kind.label, tint = kindTint)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = buildString {
                    append("Planned: ${MoneyFormatter.format(item.plannedAmountMinor, currencySymbol, false, false)}")
                    if (item.kind == ChecklistItemKind.SAVINGS && item.targetAccountName != null) {
                        append(" · To ${item.targetAccountName}")
                    }
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = NumericFontFeatures),
                color = colors.textSecondary
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Actual Amount ($currencySymbol)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = NumericFontFeatures),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = if (item.kind == ChecklistItemKind.SAVINGS) "Transfer From Wallet" else "Pay From Wallet",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.kind == ChecklistItemKind.LOAN_GROUP) {
                    SelectablePill(
                        label = "Tracking only",
                        selected = selectedAccountId == null,
                        tint = colors.warning,
                        onClick = { selectedAccountId = null }
                    )
                }
                sourceAccounts.forEach { acc ->
                    SelectablePill(
                        label = acc.name,
                        selected = selectedAccountId == acc.id,
                        tint = Color(acc.colorHex),
                        onClick = { selectedAccountId = acc.id }
                    )
                }
            }

            if (item.kind == ChecklistItemKind.SAVINGS && item.targetAccountId == null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Destination Savings / Wallet",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectablePill(
                        label = "Tracking only",
                        selected = overrideTargetAccountId == null,
                        tint = colors.warning,
                        onClick = { overrideTargetAccountId = null }
                    )
                    destinationAccounts.forEach { acc ->
                        SelectablePill(
                            label = acc.name,
                            selected = overrideTargetAccountId == acc.id,
                            tint = Color(acc.colorHex),
                            onClick = { overrideTargetAccountId = acc.id }
                        )
                    }
                }
                if (overrideTargetAccountId == null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Tracking only (no destination wallet)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary
                    )
                }
            }

            if (item.kind == ChecklistItemKind.SAVINGS) {
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it },
                    label = { Text("Transfer Fee ($currencySymbol, optional)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = NumericFontFeatures),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    colors = wawartsInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("0", "10", "15", "25").forEach { feePreset ->
                        SelectablePill(
                            label = if (feePreset == "0") "Free" else "$currencySymbol$feePreset",
                            selected = (feeText.ifBlank { "0" }) == feePreset,
                            tint = colors.info,
                            onClick = { feeText = if (feePreset == "0") "" else feePreset }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            val parsedActual = MoneyFormatter.parseToMinor(amountText) ?: 0L
            val parsedFee = if (item.kind == ChecklistItemKind.SAVINGS) {
                (MoneyFormatter.parseToMinor(feeText) ?: 0L).coerceAtLeast(0L)
            } else 0L
            val effectiveTargetId = if (item.kind == ChecklistItemKind.SAVINGS && item.targetAccountId == null) {
                overrideTargetAccountId
            } else {
                null
            }
            val accountValid = when (item.kind) {
                ChecklistItemKind.LOAN_GROUP -> true
                ChecklistItemKind.RECURRING_BILL -> selectedAccountId != null
                ChecklistItemKind.SAVINGS -> selectedAccountId != null &&
                    (item.targetAccountId ?: overrideTargetAccountId) != selectedAccountId
            }

            Button(
                onClick = {
                    if (submitted) return@Button
                    submitted = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onConfirm(selectedAccountId, parsedActual, parsedFee, note.trim(), effectiveTargetId)
                    onDismiss()
                },
                enabled = !submitted && parsedActual > 0L && accountValid,
                shape = RoundedCornerShape(WawartsRadius.Button),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentOn
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = "Mark Paid",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanRepaymentSheet(
    loan: LoanWithProgress?,
    group: CounterpartyPayoffGroup?,
    accounts: List<AccountWithBalance>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirmSingle: (loanId: Long, amountMinor: Long, accountId: Long?, note: String) -> Unit,
    onConfirmGroup: (loans: List<LoanWithProgress>, accountId: Long?, note: String) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }

    val isGroup = group != null
    val isBorrowed = isGroup || (loan?.direction == LoanDirection.BORROWED)
    val isInstallment = loan?.repaymentType == LoanRepaymentType.INSTALLMENT
    val defaultAmount = group?.plannedPayoffMinor
        ?: (if (isInstallment) loan?.effectiveInstallmentDueMinor else loan?.remainingMinor)
        ?: 0L

    var amountText by remember { mutableStateOf(MoneyFormatter.minorToInputString(defaultAmount)) }
    var selectedAccountId by remember {
        mutableStateOf<Long?>(activeAccounts.firstOrNull { it.includeInSpendable }?.id)
    }
    var note by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = WawartsRadius.Sheet, topEnd = WawartsRadius.Sheet),
        modifier = Modifier.statusBarsPadding()
    ) {
        SyncModalSheetStatusBar()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Text(
                text = when {
                    group != null -> "Pay ${group.counterpartyName}"
                    isBorrowed -> "Record Payment → ${loan?.counterpartyName.orEmpty()}"
                    else -> "Mark Repaid ← ${loan?.counterpartyName.orEmpty()}"
                },
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (group != null) {
                    "Pays planned allocations across ${group.loans.count { it.effectiveStipendAllocationMinor > 0L }} item(s)."
                } else if (loan != null) {
                    buildString {
                        append("Remaining balance: ${MoneyFormatter.format(loan.remainingMinor, currencySymbol, false, false)}")
                        if (isInstallment) {
                            append(" · ${loan.installmentsPaid}/${loan.installmentCount} paid")
                        }
                    }
                } else {
                    ""
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = NumericFontFeatures),
                color = colors.textSecondary
            )

            Spacer(Modifier.height(16.dp))

            if (!isGroup && loan != null) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Payment Amount ($currencySymbol)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = NumericFontFeatures),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    colors = wawartsInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickOptions = buildList {
                        if (isInstallment && loan.effectiveInstallmentDueMinor in 1L until loan.remainingMinor) {
                            add("1 Installment" to loan.effectiveInstallmentDueMinor)
                        }
                        add("25%" to (loan.remainingMinor / 4L))
                        add("50%" to (loan.remainingMinor / 2L))
                        add("Full" to loan.remainingMinor)
                    }
                    quickOptions.forEach { (lbl, amt) ->
                        if (amt > 0L) {
                            SelectablePill(
                                label = lbl,
                                selected = MoneyFormatter.parseToMinor(amountText) == amt,
                                tint = colors.accent,
                                onClick = { amountText = MoneyFormatter.minorToInputString(amt) }
                            )
                        }
                    }
                }
            } else if (group != null) {
                WawartsCard(padding = PaddingValues(14.dp), containerColor = colors.surfaceElevated) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total to Pay", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
                        TabularMoneyText(
                            amountMinor = group.plannedPayoffMinor,
                            symbol = currencySymbol,
                            hide = false,
                            color = colors.accent,
                            fontSize = 18.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = if (isBorrowed) "Pay From Account" else "Receive Into Account",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectablePill(
                    label = "Tracking only",
                    selected = selectedAccountId == null,
                    tint = colors.warning,
                    onClick = { selectedAccountId = null }
                )
                activeAccounts.forEach { acc ->
                    SelectablePill(
                        label = acc.name,
                        selected = selectedAccountId == acc.id,
                        tint = Color(acc.colorHex),
                        onClick = { selectedAccountId = acc.id }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))
            val parsedAmt = MoneyFormatter.parseToMinor(amountText) ?: 0L
            Button(
                onClick = {
                    if (submitted) return@Button
                    submitted = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (group != null) {
                        onConfirmGroup(group.loans, selectedAccountId, note)
                    } else if (loan != null && parsedAmt > 0L) {
                        onConfirmSingle(loan.id, parsedAmt, selectedAccountId, note)
                    }
                    onDismiss()
                },
                enabled = !submitted && (isGroup || parsedAmt > 0L),
                shape = RoundedCornerShape(WawartsRadius.Button),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentOn
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = if (isBorrowed) "Confirm Payment" else "Confirm Repaid",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDetailSheet(
    loan: LoanWithProgress,
    currencySymbol: String,
    hideBalances: Boolean,
    onDismiss: () -> Unit,
    onRecordPayment: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isBorrowed = loan.direction == LoanDirection.BORROWED
    val isInstallment = loan.repaymentType == LoanRepaymentType.INSTALLMENT
    val dueInfo = if (!loan.isSettled) DateFormatters.dueBadgeText(loan.dueDateEpochDay) else null
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        WawartsConfirmDialog(
            title = "Delete Loan?",
            message = "This permanently deletes this loan and its repayment history.",
            confirmLabel = "Delete Loan",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = WawartsRadius.Sheet, topEnd = WawartsRadius.Sheet),
        modifier = Modifier.statusBarsPadding()
    ) {
        SyncModalSheetStatusBar()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = loan.counterpartyName,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (loan.title.isNotBlank()) {
                        Text(
                            text = loan.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row {
                    IconButton(onClick = { onDismiss(); onEdit() }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = colors.textSecondary)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.negative)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            WawartsCard(containerColor = colors.surfaceElevated, padding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Remaining", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                        TabularMoneyText(
                            amountMinor = loan.remainingMinor,
                            symbol = currencySymbol,
                            hide = hideBalances,
                            color = if (loan.isSettled) colors.positive else if (isBorrowed) colors.negative else colors.positive,
                            fontSize = 20.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Original", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                        TabularMoneyText(
                            amountMinor = loan.principalMinor,
                            symbol = currencySymbol,
                            hide = hideBalances,
                            fontSize = 16.sp
                        )
                    }
                }

                if (isInstallment) {
                    val safeTotal = loan.installmentCount.coerceAtLeast(1)
                    val instProgress = (loan.installmentsPaid.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
                    val perMo = loan.installmentAmountMinor?.takeIf { it > 0L }
                        ?: loan.effectiveInstallmentDueMinor.takeIf { it > 0L }
                        ?: ((loan.principalMinor + safeTotal - 1) / safeTotal)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${loan.installmentsPaid} of $safeTotal installments paid",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = NumericFontFeatures
                            ),
                            color = colors.info
                        )
                        Text(
                            text = "${MoneyFormatter.format(perMo, currencySymbol, hideBalances, false)}/mo",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = NumericFontFeatures),
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(WawartsRadius.Pill))
                            .background(colors.surfaceCard)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(instProgress)
                                .height(6.dp)
                                .clip(RoundedCornerShape(WawartsRadius.Pill))
                                .background(if (loan.isSettled) colors.positive else colors.info)
                        )
                    }
                }

                if (dueInfo != null) {
                    Spacer(Modifier.height(10.dp))
                    val dueTint = when (dueInfo.second) {
                        DueUrgency.OVERDUE -> colors.negative
                        DueUrgency.SOON -> colors.warning
                        DueUrgency.NORMAL -> colors.textSecondary
                    }
                    StatusPill(text = dueInfo.first, tint = dueTint)
                }

                if (loan.note.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(loan.note, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }

            if (!loan.isSettled) {
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { onDismiss(); onRecordPayment() },
                    shape = RoundedCornerShape(WawartsRadius.Button),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentOn
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text(
                        text = if (isBorrowed) "Record Payment" else "Log Repayment",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("Repayment History", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))

            if (loan.payments.isEmpty()) {
                Text("No payments recorded yet.", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
            } else {
                loan.payments.forEach { pay ->
                    val d = Instant.ofEpochMilli(pay.timestampEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pay.note.ifBlank { if (isBorrowed) "Payment" else "Repayment" },
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${DateFormatters.formatDayHeader(d)} · ${pay.accountName ?: "Tracking only"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TabularMoneyText(
                            amountMinor = pay.amountMinor,
                            symbol = currencySymbol,
                            hide = hideBalances,
                            color = colors.positive,
                            fontSize = 14.sp,
                            showDecimalsIfZero = false
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetEditorSheet(
    currentBudgetMinor: Long,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember { mutableStateOf(MoneyFormatter.minorToInputString(currentBudgetMinor)) }
    var submitted by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = WawartsRadius.Sheet, topEnd = WawartsRadius.Sheet),
        modifier = Modifier.statusBarsPadding()
    ) {
        SyncModalSheetStatusBar()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text("Monthly Spending Budget", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Your Home screen caps “Left to Spend” by this monthly limit and your actual liquid wallet balances.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Monthly Budget ($currencySymbol)") },
                placeholder = { Text("Leave blank to use wallet balance") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (currentBudgetMinor > 0L) {
                    OutlinedButton(
                        onClick = {
                            if (submitted) return@OutlinedButton
                            submitted = true
                            onSave(0L)
                            onDismiss()
                        },
                        enabled = !submitted,
                        shape = RoundedCornerShape(WawartsRadius.Button),
                        border = BorderStroke(1.dp, colors.borderStrong),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = "Clear",
                            color = colors.textSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Button(
                    onClick = {
                        if (submitted) return@Button
                        submitted = true
                        onSave(MoneyFormatter.parseToMinor(text) ?: 0L)
                        onDismiss()
                    },
                    enabled = !submitted,
                    shape = RoundedCornerShape(WawartsRadius.Button),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentOn),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(
                        text = "Save Budget",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaydayPlanConfigSheet(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onTogglePaydayChecklist: (Boolean) -> Unit,
    onSave: (incomeMinor: Long, payday: Int, plannedSavingsMinor: Long) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sym = settings.currencySymbol
    var incomeText by remember { mutableStateOf(MoneyFormatter.minorToInputString(settings.stipendAmountMinor)) }
    var dayText by remember { mutableStateOf(settings.stipendDayOfMonth.toString()) }
    var savingsText by remember { mutableStateOf(MoneyFormatter.minorToInputString(settings.stipendPlannedSavingsMinor)) }
    var paydayModeEnabled by remember(settings.paydayChecklistEnabled) {
        mutableStateOf(settings.paydayChecklistEnabled)
    }
    var submitted by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = WawartsRadius.Sheet, topEnd = WawartsRadius.Sheet),
        modifier = Modifier.statusBarsPadding()
    ) {
        SyncModalSheetStatusBar()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text("Monthly Income & Payday Plan", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Set your expected monthly income (stipend, salary, or allowance) and savings target to pre-fill your payday checklist.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = incomeText,
                onValueChange = { incomeText = it },
                label = { Text("Expected Monthly Income ($sym)") },
                placeholder = { Text("e.g. 10000") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = savingsText,
                    onValueChange = { savingsText = it },
                    label = { Text("Planned Savings ($sym)") },
                    placeholder = { Text("e.g. 2000") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    colors = wawartsInputColors(),
                    modifier = Modifier.weight(1.5f)
                )
                OutlinedTextField(
                    value = dayText,
                    onValueChange = { dayText = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Payday") },
                    placeholder = { Text("1-28") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    colors = wawartsInputColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(WawartsRadius.Control))
                    .background(colors.surfaceElevated.copy(alpha = 0.7f))
                    .clickable {
                        paydayModeEnabled = !paydayModeEnabled
                        onTogglePaydayChecklist(paydayModeEnabled)
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Payday Cycles & Checklist",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Reserve unpaid payday obligations from Free-to-Spend & check them off as you pay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = paydayModeEnabled,
                    onCheckedChange = {
                        paydayModeEnabled = it
                        onTogglePaydayChecklist(it)
                    },
                    colors = wawartsSwitchColors()
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    if (submitted) return@Button
                    submitted = true
                    onSave(
                        MoneyFormatter.parseToMinor(incomeText) ?: 0L,
                        dayText.toIntOrNull()?.coerceIn(1, 28) ?: 1,
                        MoneyFormatter.parseToMinor(savingsText) ?: 0L
                    )
                    onDismiss()
                },
                enabled = !submitted,
                shape = RoundedCornerShape(WawartsRadius.Button),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentOn),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(
                    text = "Save Plan",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordIncomeSheet(
    defaultAmountMinor: Long,
    accounts: List<AccountWithBalance>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (amountMinor: Long, accountId: Long, note: String) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }

    var amountText by remember { mutableStateOf(MoneyFormatter.minorToInputString(defaultAmountMinor)) }
    var accountId by remember {
        mutableStateOf(activeAccounts.firstOrNull { it.includeInSpendable }?.id ?: activeAccounts.firstOrNull()?.id ?: 0L)
    }
    var note by remember { mutableStateOf("Monthly Income") }
    var submitted by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = WawartsRadius.Sheet, topEnd = WawartsRadius.Sheet),
        modifier = Modifier.statusBarsPadding()
    ) {
        SyncModalSheetStatusBar()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text("Log Income Received", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Adds your stipend, salary, or payout directly into the selected account.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount ($currencySymbol)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Text("Deposit Into", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeAccounts.forEach { acc ->
                    SelectablePill(
                        label = acc.name,
                        selected = acc.id == accountId,
                        tint = Color(acc.colorHex),
                        onClick = { accountId = acc.id }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Label / Source") },
                singleLine = true,
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(18.dp))
            val amt = MoneyFormatter.parseToMinor(amountText) ?: 0L
            Button(
                onClick = {
                    if (submitted) return@Button
                    if (amt > 0L && accountId != 0L) {
                        submitted = true
                        onConfirm(amt, accountId, note)
                        onDismiss()
                    }
                },
                enabled = !submitted && amt > 0L && accountId != 0L,
                shape = RoundedCornerShape(WawartsRadius.Button),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentOn),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(
                    text = "Add Income",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
