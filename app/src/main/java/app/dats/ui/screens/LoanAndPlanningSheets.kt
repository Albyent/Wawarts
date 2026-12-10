package app.dats.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dats.domain.AccountWithBalance
import app.dats.domain.AppSettings
import app.dats.domain.CounterpartyPayoffGroup
import app.dats.domain.DateFormatters
import app.dats.domain.LoanCounterpartyKind
import app.dats.domain.LoanDirection
import app.dats.domain.LoanWithProgress
import app.dats.domain.MoneyFormatter
import app.dats.ui.components.DatsCard
import app.dats.ui.components.SegmentedPillBar
import app.dats.ui.components.TabularMoneyText
import app.dats.ui.theme.DatsThemeTokens
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private val QuickLoanPlatforms = listOf(
    "SPayLater", "SLoan", "GLoan", "GGives", "Maya Credit", "Atome", "Billease"
)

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
        recordInitialCashFlow: Boolean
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
        plannedPayMinor: Long?
    ) -> Unit
) {
    val colors = DatsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }

    var direction by remember { mutableStateOf(editing?.direction ?: initialDirection) }
    var counterpartyKind by remember {
        mutableStateOf(
            editing?.counterpartyKind
                ?: if (initialDirection == LoanDirection.LENT) LoanCounterpartyKind.PERSON else LoanCounterpartyKind.PLATFORM
        )
    }
    var counterpartyName by remember { mutableStateOf(editing?.counterpartyName.orEmpty()) }
    var title by remember { mutableStateOf(editing?.title.orEmpty()) }
    var principalText by remember {
        mutableStateOf(editing?.let { MoneyFormatter.minorToInputString(it.principalMinor) }.orEmpty())
    }
    var dueDateText by remember {
        mutableStateOf(editing?.dueDateEpochDay?.let { DateFormatters.formatIsoDate(it) }.orEmpty())
    }
    var note by remember { mutableStateOf(editing?.note.orEmpty()) }
    // null = Tracking only
    var selectedAccountId by remember { mutableStateOf<Long?>(editing?.accountId) }
    var includeInPayday by remember { mutableStateOf(editing?.includeInNextStipend ?: true) }
    var plannedPayText by remember {
        mutableStateOf(editing?.plannedStipendPayMinor?.let { MoneyFormatter.minorToInputString(it) }.orEmpty())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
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
                    onSelect = { counterpartyKind = if (it == 0) LoanCounterpartyKind.PLATFORM else LoanCounterpartyKind.PERSON }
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

            OutlinedTextField(
                value = counterpartyName,
                onValueChange = { counterpartyName = it },
                label = {
                    Text(
                        if (counterpartyKind == LoanCounterpartyKind.PLATFORM) "Platform Name"
                        else if (direction == LoanDirection.BORROWED) "Lender (Friend / Person)"
                        else "Borrower (Friend / Person)"
                    )
                },
                placeholder = { Text(if (counterpartyKind == LoanCounterpartyKind.PLATFORM) "e.g. SPayLater, GLoan" else "e.g. Carlo, Mia") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = datsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it },
                    label = { Text("Amount ($currencySymbol)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = datsTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Item / Label") },
                    placeholder = { Text("e.g. Dec bill") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = datsTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = dueDateText,
                onValueChange = { dueDateText = it },
                label = { Text("Due Date (YYYY-MM-DD, optional)") },
                placeholder = { Text("e.g. 2026-12-30") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = datsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val today = LocalDate.now()
                listOf(
                    "+7d" to today.plusDays(7),
                    "+15d" to today.plusDays(15),
                    "+30d" to today.plusDays(30),
                    "End of month" to YearMonth.from(today).atEndOfMonth()
                ).forEach { (lbl, dt) ->
                    SelectablePill(
                        label = lbl,
                        selected = dueDateText == DateFormatters.formatIsoDate(dt.toEpochDay()),
                        tint = colors.accent,
                        onClick = { dueDateText = DateFormatters.formatIsoDate(dt.toEpochDay()) }
                    )
                }
            }

            if (editing == null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (direction == LoanDirection.BORROWED) "Deposit into Account (or Tracking Only)" else "Deduct from Account (or Tracking Only)",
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
                        tint = colors.accent,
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
                            text = "Include in Next Payoff Plan",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Automatically set aside from your next incoming payout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = includeInPayday,
                        onCheckedChange = { includeInPayday = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.accentOn,
                            checkedTrackColor = colors.accent
                        )
                    )
                }

                if (includeInPayday) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = plannedPayText,
                        onValueChange = { plannedPayText = it },
                        label = { Text("Installment to Set Aside ($currencySymbol, blank = full)") },
                        placeholder = { Text("Leave blank to pay full remaining") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = datsTextFieldColors(),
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
                shape = RoundedCornerShape(12.dp),
                colors = datsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            val parsedPrincipal = MoneyFormatter.parseToMinor(principalText) ?: 0L
            Button(
                onClick = {
                    val dueDay = DateFormatters.parseIsoDate(dueDateText)
                    val plannedMinor = MoneyFormatter.parseToMinor(plannedPayText)?.takeIf { it > 0L }
                    if (editing == null) {
                        onAdd(
                            direction,
                            counterpartyKind,
                            counterpartyName,
                            title,
                            parsedPrincipal,
                            dueDay,
                            note,
                            selectedAccountId,
                            includeInPayday,
                            plannedMinor,
                            selectedAccountId != null
                        )
                    } else {
                        onUpdate(
                            editing,
                            counterpartyKind,
                            counterpartyName,
                            title,
                            parsedPrincipal,
                            dueDay,
                            note,
                            includeInPayday,
                            plannedMinor
                        )
                    }
                    onDismiss()
                },
                enabled = counterpartyName.isNotBlank() && parsedPrincipal > 0L,
                shape = RoundedCornerShape(14.dp),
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
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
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
    val colors = DatsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }

    val isGroup = group != null
    val isBorrowed = isGroup || (loan?.direction == LoanDirection.BORROWED)
    val defaultAmount = group?.plannedPayoffMinor ?: loan?.remainingMinor ?: 0L

    var amountText by remember { mutableStateOf(MoneyFormatter.minorToInputString(defaultAmount)) }
    var selectedAccountId by remember {
        mutableStateOf<Long?>(activeAccounts.firstOrNull { it.includeInSpendable }?.id)
    }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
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
                } else {
                    "Remaining balance: ${MoneyFormatter.format(defaultAmount, currencySymbol, false, false)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )

            Spacer(Modifier.height(16.dp))

            if (!isGroup && loan != null) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Payment Amount ($currencySymbol)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = datsTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "25%" to (loan.remainingMinor / 4L),
                        "50%" to (loan.remainingMinor / 2L),
                        "Full" to loan.remainingMinor
                    ).forEach { (lbl, amt) ->
                        SelectablePill(
                            label = lbl,
                            selected = MoneyFormatter.parseToMinor(amountText) == amt,
                            tint = colors.accent,
                            onClick = { amountText = MoneyFormatter.minorToInputString(amt) }
                        )
                    }
                }
            } else if (group != null) {
                DatsCard(padding = PaddingValues(14.dp), containerColor = colors.surfaceElevated) {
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
                shape = RoundedCornerShape(12.dp),
                colors = datsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))
            val parsedAmt = MoneyFormatter.parseToMinor(amountText) ?: 0L
            Button(
                onClick = {
                    if (group != null) {
                        onConfirmGroup(group.loans, selectedAccountId, note)
                    } else if (loan != null && parsedAmt > 0L) {
                        onConfirmSingle(loan.id, parsedAmt, selectedAccountId, note)
                    }
                    onDismiss()
                },
                enabled = isGroup || parsedAmt > 0L,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentOn
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = if (isBorrowed) "Confirm Payment" else "Confirm Repayment Received",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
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
    val colors = DatsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isBorrowed = loan.direction == LoanDirection.BORROWED

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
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
                    Text(loan.counterpartyName, style = MaterialTheme.typography.headlineSmall)
                    if (loan.title.isNotBlank()) {
                        Text(loan.title, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    }
                }
                Row {
                    IconButton(onClick = { onDismiss(); onEdit() }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = colors.textSecondary)
                    }
                    IconButton(onClick = { onDelete(); onDismiss() }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.negative)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            DatsCard(containerColor = colors.surfaceElevated, padding = PaddingValues(16.dp)) {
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
                if (loan.note.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(loan.note, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }

            if (!loan.isSettled) {
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { onDismiss(); onRecordPayment() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentOn
                    ),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Text(
                        text = if (isBorrowed) "Record Payment" else "Record Repayment Received",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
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
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${DateFormatters.formatDayHeader(d)} · ${pay.accountName ?: "Tracking only"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textTertiary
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
    val colors = DatsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember { mutableStateOf(MoneyFormatter.minorToInputString(currentBudgetMinor)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text("Monthly Spending Budget", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Your Home screen caps 'Left to Spend' by this monthly limit and your actual liquid wallet balances.",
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = datsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (currentBudgetMinor > 0L) {
                    OutlinedButton(
                        onClick = { onSave(0L); onDismiss() },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderStrong),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Clear", color = colors.textSecondary)
                    }
                }
                Button(
                    onClick = {
                        onSave(MoneyFormatter.parseToMinor(text) ?: 0L)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentOn),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Save Budget", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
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
    onSave: (incomeMinor: Long, payday: Int, plannedSavingsMinor: Long) -> Unit
) {
    val colors = DatsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sym = settings.currencySymbol
    var incomeText by remember { mutableStateOf(MoneyFormatter.minorToInputString(settings.stipendAmountMinor)) }
    var dayText by remember { mutableStateOf(settings.stipendDayOfMonth.toString()) }
    var savingsText by remember { mutableStateOf(MoneyFormatter.minorToInputString(settings.stipendPlannedSavingsMinor)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text("Monthly Income & Payoff Plan", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Set your expected monthly income (stipend, salary, or allowance) and savings target to see how much goes to loans and what remains.",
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = datsTextFieldColors(),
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
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = datsTextFieldColors(),
                    modifier = Modifier.weight(1.5f)
                )
                OutlinedTextField(
                    value = dayText,
                    onValueChange = { dayText = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Payday") },
                    placeholder = { Text("1-28") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = datsTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    onSave(
                        MoneyFormatter.parseToMinor(incomeText) ?: 0L,
                        dayText.toIntOrNull()?.coerceIn(1, 28) ?: 1,
                        MoneyFormatter.parseToMinor(savingsText) ?: 0L
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentOn),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Save Plan", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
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
    val colors = DatsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }

    var amountText by remember { mutableStateOf(MoneyFormatter.minorToInputString(defaultAmountMinor)) }
    var accountId by remember {
        mutableStateOf(activeAccounts.firstOrNull { it.includeInSpendable }?.id ?: activeAccounts.firstOrNull()?.id ?: 0L)
    }
    var note by remember { mutableStateOf("Monthly Income") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = datsTextFieldColors(),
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
                shape = RoundedCornerShape(12.dp),
                colors = datsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(18.dp))
            val amt = MoneyFormatter.parseToMinor(amountText) ?: 0L
            Button(
                onClick = {
                    if (amt > 0L && accountId != 0L) {
                        onConfirm(amt, accountId, note)
                        onDismiss()
                    }
                },
                enabled = amt > 0L && accountId != 0L,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.accentOn),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Add Income", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
