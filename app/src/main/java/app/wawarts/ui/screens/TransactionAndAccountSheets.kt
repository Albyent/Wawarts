package app.wawarts.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.AccountType
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.BillSplitFriendShare
import app.wawarts.domain.CalculatorEvaluator
import app.wawarts.domain.CategoryItem
import app.wawarts.domain.CategoryKind
import app.wawarts.domain.CategorySpendSummary
import app.wawarts.domain.DateFormatters
import app.wawarts.domain.FinanceEngine
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.TransactionItem
import app.wawarts.domain.TransactionType
import app.wawarts.ui.components.CalculatorKeypad
import app.wawarts.ui.components.SegmentedPillBar
import app.wawarts.ui.components.StatusPill
import app.wawarts.ui.components.SyncModalSheetStatusBar
import app.wawarts.ui.components.TabularMoneyText
import app.wawarts.ui.components.WawartsIcons
import app.wawarts.ui.theme.WawartsThemeTokens
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private data class SplitFriendDraft(
    val key: Int,
    val name: String = "",
    val amountText: String = ""
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    initialType: TransactionType,
    editing: TransactionItem?,
    presetFromAccountId: Long?,
    presetToAccountId: Long?,
    defaultAccountId: Long?,
    accounts: List<AccountWithBalance>,
    categories: List<CategoryItem>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSwitchToLoan: () -> Unit = {},
    onSave: (
        id: Long,
        type: TransactionType,
        amountMinor: Long,
        accountId: Long,
        toAccountId: Long?,
        categoryId: Long?,
        note: String,
        timestampEpochMs: Long,
        feeMinor: Long
    ) -> Unit,
    onSaveBillSplit: (
        myShareMinor: Long,
        accountId: Long,
        categoryId: Long?,
        note: String,
        timestampEpochMs: Long,
        friendShares: List<BillSplitFriendShare>
    ) -> Unit = { _, _, _, _, _, _ -> },
    onDelete: ((Long) -> Unit)? = null
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val localView = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }

    var type by remember { mutableStateOf(editing?.type ?: initialType) }
    var amountExpr by remember {
        mutableStateOf(
            editing?.let { MoneyFormatter.minorToInputString(kotlin.math.abs(it.amountMinor)) }.orEmpty()
        )
    }

    var accountId by remember {
        val preferredDefault = defaultAccountId?.takeIf { id ->
            activeAccounts.any { it.id == id } && id != presetToAccountId
        }
        mutableLongStateOf(
            presetFromAccountId
                ?: editing?.accountId
                ?: preferredDefault
                ?: activeAccounts.firstOrNull { it.includeInSpendable && it.id != presetToAccountId }?.id
                ?: activeAccounts.firstOrNull { it.id != presetToAccountId }?.id
                ?: activeAccounts.firstOrNull()?.id
                ?: 0L
        )
    }
    var toAccountId by remember {
        mutableLongStateOf(
            presetToAccountId
                ?: editing?.toAccountId
                ?: activeAccounts.firstOrNull { it.id != accountId }?.id
                ?: 0L
        )
    }

    var feeText by remember {
        mutableStateOf(
            editing?.feeMinor?.takeIf { it > 0L }?.let { MoneyFormatter.minorToInputString(it) }.orEmpty()
        )
    }

    val showCategories = type == TransactionType.EXPENSE ||
        type == TransactionType.INCOME ||
        type == TransactionType.REFUND

    val relevantCategories = remember(categories, type) {
        val kind = if (type == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        categories.filter { !it.isArchived && it.kind == kind }
    }

    var categoryId by remember(type) {
        mutableStateOf(
            if (editing != null && editing.type == type) editing.categoryId
            else relevantCategories.firstOrNull()?.id
        )
    }

    var note by remember { mutableStateOf(editing?.note.orEmpty()) }
    var noteExpanded by remember { mutableStateOf(editing?.note?.isNotBlank() == true) }
    var dateExpanded by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val yesterday = remember { today.minusDays(1) }
    var selectedDate by remember {
        mutableStateOf(
            editing?.let {
                Instant.ofEpochMilli(it.timestampEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
            } ?: today
        )
    }
    var customDateExpanded by remember { mutableStateOf(false) }
    var customDateText by remember(selectedDate) {
        mutableStateOf(DateFormatters.formatIsoDate(selectedDate.toEpochDay()))
    }

    // Expense bill split state (collapsed by default)
    var splitExpanded by remember { mutableStateOf(false) }
    var nextFriendKey by remember { mutableIntStateOf(2) }
    var friendDrafts by remember {
        mutableStateOf(listOf(SplitFriendDraft(key = 1)))
    }
    var customMyShareEnabled by remember { mutableStateOf(false) }
    var customMyShareText by remember { mutableStateOf("") }

    val hasOp = CalculatorEvaluator.hasOperator(amountExpr)
    val evaluatedMinor = CalculatorEvaluator.evaluateToMinor(amountExpr) ?: 0L

    val amountTint = when (type) {
        TransactionType.INCOME, TransactionType.REFUND, TransactionType.DEBT_COLLECTION -> colors.positive
        TransactionType.TRANSFER -> colors.info
        TransactionType.DEBT_PAYMENT -> colors.warning
        else -> colors.textPrimary
    }

    val validFriendShares = remember(friendDrafts) {
        friendDrafts.mapNotNull { draft ->
            val amt = MoneyFormatter.parseToMinor(draft.amountText) ?: 0L
            if (draft.name.isNotBlank() && amt > 0L) {
                BillSplitFriendShare(friendName = draft.name.trim(), amountMinor = amt)
            } else {
                null
            }
        }
    }
    val totalFriendShareMinor = remember(validFriendShares) {
        validFriendShares.sumOf { it.amountMinor }
    }
    val autoMyShareMinor = (evaluatedMinor - totalFriendShareMinor).coerceAtLeast(0L)
    val effectiveMyShareMinor = if (customMyShareEnabled) {
        MoneyFormatter.parseToMinor(customMyShareText) ?: 0L
    } else {
        autoMyShareMinor
    }
    val isBillSplitActive = type == TransactionType.EXPENSE &&
        editing == null &&
        splitExpanded &&
        validFriendShares.isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.statusBarsPadding()
    ) {
        SyncModalSheetStatusBar()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 4.dp)
            ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editing == null) "Quick Add" else "Edit ${type.label}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )
                if (editing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(editing.id); onDismiss() }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = colors.negative
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Top Mode Pill Bar
            if (editing == null) {
                if (initialType == TransactionType.REFUND) {
                    val refundModes = listOf(
                        TransactionType.EXPENSE,
                        TransactionType.INCOME,
                        TransactionType.REFUND,
                        TransactionType.TRANSFER
                    )
                    SegmentedPillBar(
                        options = refundModes.map { it.label },
                        selectedIndex = refundModes.indexOf(type).coerceAtLeast(0),
                        onSelect = { idx ->
                            type = refundModes[idx]
                            if (type != TransactionType.EXPENSE) splitExpanded = false
                        }
                    )
                } else {
                    val createModes = listOf("Expense", "Income", "Transfer", "Loan")
                    val selectedIdx = when (type) {
                        TransactionType.EXPENSE -> 0
                        TransactionType.INCOME, TransactionType.REFUND -> 1
                        TransactionType.TRANSFER -> 2
                        else -> 0
                    }
                    SegmentedPillBar(
                        options = createModes,
                        selectedIndex = selectedIdx,
                        onSelect = { idx ->
                            when (idx) {
                                0 -> type = TransactionType.EXPENSE
                                1 -> {
                                    type = TransactionType.INCOME
                                    splitExpanded = false
                                }
                                2 -> {
                                    type = TransactionType.TRANSFER
                                    splitExpanded = false
                                }
                                3 -> {
                                    onDismiss()
                                    onSwitchToLoan()
                                }
                            }
                        }
                    )
                }
            } else if (
                editing.type == TransactionType.DEBT_PAYMENT ||
                editing.type == TransactionType.DEBT_COLLECTION ||
                editing.type == TransactionType.ADJUSTMENT
            ) {
                StatusPill(
                    text = editing.type.label,
                    tint = if (editing.type == TransactionType.DEBT_PAYMENT) colors.warning else colors.info
                )
            } else {
                val editModes = listOf(
                    TransactionType.EXPENSE,
                    TransactionType.INCOME,
                    TransactionType.REFUND,
                    TransactionType.TRANSFER
                )
                SegmentedPillBar(
                    options = editModes.map { it.label },
                    selectedIndex = editModes.indexOf(type).coerceAtLeast(0),
                    onSelect = { idx -> type = editModes[idx] }
                )
            }

            Spacer(Modifier.height(12.dp))

            // Large Live Tabular Amount Display
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.surfaceElevated,
                border = if (colors.isDark) BorderStroke(1.dp, colors.border) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isBillSplitActive) "TOTAL PAID" else type.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = colors.textTertiary
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = currencySymbol,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = colors.textSecondary,
                                modifier = Modifier.alignByBaseline()
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = amountExpr.ifEmpty { "0.00" },
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (amountExpr.isEmpty()) colors.textTertiary else amountTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.alignByBaseline()
                            )
                        }
                    }

                    // Fixed-height preview slot so keypad never jumps when an operator is typed
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        if (hasOp) {
                            Text(
                                text = "= ${MoneyFormatter.format(evaluatedMinor, currencySymbol, hide = false)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colors.accent
                            )
                        } else if (type == TransactionType.TRANSFER) {
                            val liveFee = MoneyFormatter.parseToMinor(feeText) ?: 0L
                            if (liveFee > 0L && evaluatedMinor > 0L) {
                                Text(
                                    text = "Total debited: ${MoneyFormatter.format(evaluatedMinor + liveFee, currencySymbol, hide = false, showDecimalsIfZero = false)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = colors.textTertiary
                                )
                            }
                        }
                    }
                }
            }

            if (editing == null && (type == TransactionType.INCOME || type == TransactionType.REFUND)) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SelectablePill(
                        label = "Regular Income",
                        selected = type == TransactionType.INCOME,
                        tint = colors.positive,
                        onClick = { type = TransactionType.INCOME }
                    )
                    SelectablePill(
                        label = "Refund (offsets expense)",
                        selected = type == TransactionType.REFUND,
                        tint = colors.info,
                        onClick = { type = TransactionType.REFUND }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Account Selection
            if (activeAccounts.isEmpty()) {
                Text(
                    text = "Add a wallet or bank account first in the Wallets tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.negative
                )
            } else {
                Text(
                    text = if (type == TransactionType.TRANSFER) "From Wallet" else "Wallet",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeAccounts.forEach { acc ->
                        val selected = acc.id == accountId
                        SelectablePill(
                            label = acc.name,
                            selected = selected,
                            tint = Color(acc.colorHex),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                accountId = acc.id
                                if (toAccountId == acc.id) {
                                    toAccountId = activeAccounts.firstOrNull { it.id != acc.id }?.id ?: 0L
                                }
                            }
                        )
                    }
                }

                if (type == TransactionType.TRANSFER) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "To Wallet / Savings / Card",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeAccounts.filter { it.id != accountId }.forEach { acc ->
                            SelectablePill(
                                label = acc.name,
                                selected = acc.id == toAccountId,
                                tint = Color(acc.colorHex),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    toAccountId = acc.id
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text("Fee ($currencySymbol, optional)") },
                        placeholder = { Text("e.g. 15") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        colors = wawartsTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Quick Category Chips right above keypad
            if (showCategories && relevantCategories.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    relevantCategories.forEach { cat ->
                        val selected = categoryId == cat.id
                        val tint = Color(cat.colorHex)
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) tint.copy(alpha = 0.16f) else colors.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) tint else colors.border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    categoryId = cat.id
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = WawartsIcons.byKey(cat.iconKey),
                                    contentDescription = null,
                                    tint = if (selected) tint else colors.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (selected) tint else colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Built-in 4x4 Calculator Keypad
            CalculatorKeypad(
                expression = amountExpr,
                onExpressionChange = { amountExpr = it },
                onAnyKeyPress = {
                    focusManager.clearFocus(force = true)
                    localView.clearFocus()
                }
            )

            Spacer(Modifier.height(10.dp))

            // Single Compact Toolbar Row (Date · Note · Split) so Expense fits 100% above the fold
            val dateLabel = when (selectedDate) {
                today -> "Today"
                yesterday -> "Yesterday"
                else -> DateFormatters.formatShortDate(selectedDate.toEpochDay())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactToolbarPill(
                    icon = Icons.Rounded.CalendarMonth,
                    label = dateLabel,
                    active = dateExpanded || selectedDate != today,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        dateExpanded = !dateExpanded
                    }
                )
                CompactToolbarPill(
                    icon = Icons.Rounded.Edit,
                    label = if (note.isNotBlank()) note.take(18) else "Add note",
                    active = noteExpanded || note.isNotBlank(),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        noteExpanded = !noteExpanded
                    }
                )
                if (type == TransactionType.EXPENSE && editing == null) {
                    CompactToolbarPill(
                        icon = Icons.Rounded.Group,
                        label = if (validFriendShares.isNotEmpty()) "Split (${validFriendShares.size})" else "Split",
                        active = splitExpanded || validFriendShares.isNotEmpty(),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            splitExpanded = !splitExpanded
                        }
                    )
                }
            }

            // Expandable Date Selector
            AnimatedVisibility(
                visible = dateExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SelectablePill(
                            label = "Today",
                            selected = selectedDate == today && !customDateExpanded,
                            tint = colors.accent,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedDate = today
                                customDateExpanded = false
                            }
                        )
                        SelectablePill(
                            label = "Yesterday",
                            selected = selectedDate == yesterday && !customDateExpanded,
                            tint = colors.accent,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedDate = yesterday
                                customDateExpanded = false
                            }
                        )
                        val isOtherDate = selectedDate != today && selectedDate != yesterday
                        SelectablePill(
                            label = if (isOtherDate) DateFormatters.formatShortDate(selectedDate.toEpochDay()) else "Other date",
                            selected = isOtherDate || customDateExpanded,
                            tint = colors.accent,
                            onClick = { customDateExpanded = !customDateExpanded }
                        )
                    }
                    AnimatedVisibility(
                        visible = customDateExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customDateText,
                                onValueChange = { raw ->
                                    customDateText = raw
                                    DateFormatters.parseIsoDate(raw)?.let { epochDay ->
                                        selectedDate = LocalDate.ofEpochDay(epochDay)
                                    }
                                },
                                label = { Text("Date (YYYY-MM-DD)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = wawartsTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Expandable Note Input
            AnimatedVisibility(
                visible = noteExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note / Merchant (optional)") },
                        placeholder = { Text(if (type == TransactionType.TRANSFER) "e.g. Monthly savings" else "e.g. Coffee, Grab") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = wawartsTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Expandable Bill Split Builder (Expense mode only)
            if (type == TransactionType.EXPENSE && editing == null) {
                AnimatedVisibility(
                    visible = splitExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceElevated,
                        border = if (colors.isDark) BorderStroke(0.75.dp, colors.border) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(colors.border)
                                )

                                // Summary + Equal Split Helper
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "My share",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textTertiary
                                        )
                                        TabularMoneyText(
                                            amountMinor = effectiveMyShareMinor,
                                            symbol = currencySymbol,
                                            hide = false,
                                            fontSize = 15.sp,
                                            color = colors.textPrimary
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = colors.surfaceCard,
                                            border = BorderStroke(1.dp, colors.borderStrong),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .clickable {
                                                    customMyShareEnabled = !customMyShareEnabled
                                                    if (customMyShareEnabled) {
                                                        customMyShareText = MoneyFormatter.minorToInputString(autoMyShareMinor)
                                                    }
                                                }
                                        ) {
                                            Text(
                                                text = if (customMyShareEnabled) "Auto share" else "Edit share",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.textSecondary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = colors.accentSoft,
                                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(9.dp))
                                                .clickable {
                                                    if (evaluatedMinor > 0L && friendDrafts.isNotEmpty()) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        val totalPeople = friendDrafts.size + 1
                                                        val perFriend = evaluatedMinor / totalPeople
                                                        val formatted = MoneyFormatter.minorToInputString(perFriend)
                                                        friendDrafts = friendDrafts.map { it.copy(amountText = formatted) }
                                                        customMyShareEnabled = false
                                                    }
                                                }
                                        ) {
                                            Text(
                                                text = "Equal split",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.accent,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                if (customMyShareEnabled) {
                                    OutlinedTextField(
                                        value = customMyShareText,
                                        onValueChange = { customMyShareText = it },
                                        label = { Text("My Share ($currencySymbol)") },
                                        placeholder = { Text("0.00") },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = wawartsTextFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (!customMyShareEnabled && totalFriendShareMinor > evaluatedMinor && evaluatedMinor > 0L) {
                                    Text(
                                        text = "Friend shares exceed total paid.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.negative
                                    )
                                }

                                // Friend Rows
                                friendDrafts.forEachIndexed { idx, draft ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = draft.name,
                                            onValueChange = { newName ->
                                                friendDrafts = friendDrafts.toMutableList().also {
                                                    it[idx] = draft.copy(name = newName)
                                                }
                                            },
                                            label = { Text("Friend") },
                                            placeholder = { Text("Name") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = wawartsTextFieldColors(),
                                            modifier = Modifier.weight(1.25f)
                                        )
                                        OutlinedTextField(
                                            value = draft.amountText,
                                            onValueChange = { newAmt ->
                                                friendDrafts = friendDrafts.toMutableList().also {
                                                    it[idx] = draft.copy(amountText = newAmt)
                                                }
                                            },
                                            label = { Text(currencySymbol) },
                                            placeholder = { Text("0") },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = wawartsTextFieldColors(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (friendDrafts.size > 1) {
                                            IconButton(
                                                onClick = {
                                                    friendDrafts = friendDrafts.filterIndexed { i, _ -> i != idx }
                                                },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Remove friend",
                                                    tint = colors.textTertiary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        val key = nextFriendKey++
                                        friendDrafts = friendDrafts + SplitFriendDraft(key = key)
                                    },
                                    shape = RoundedCornerShape(11.dp),
                                    border = BorderStroke(1.dp, colors.borderStrong),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (validFriendShares.isNotEmpty()) "Add another friend" else "Add Friend",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary
                                    )
                                }

                            Text(
                                text = "Each friend's share automatically creates an 'Owed to Me' loan without inflating your living expenses.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textTertiary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            } // End scrollable content

            // Sticky Bottom Save Bar (always visible above gesture bar)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(colors.border)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceCard)
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                val feeMinor = if (type == TransactionType.TRANSFER) (MoneyFormatter.parseToMinor(feeText) ?: 0L) else 0L
                val splitValid = isBillSplitActive &&
                    accountId != 0L &&
                    (customMyShareEnabled || totalFriendShareMinor <= evaluatedMinor) &&
                    (effectiveMyShareMinor > 0L || validFriendShares.isNotEmpty())
                val normalValid = evaluatedMinor > 0L &&
                    accountId != 0L &&
                    (type != TransactionType.TRANSFER || (toAccountId != 0L && toAccountId != accountId))
                val canSave = if (isBillSplitActive) splitValid else normalValid

                Button(
                    onClick = {
                        val time = if (selectedDate == today) LocalTime.now() else LocalTime.NOON
                        val ts = selectedDate.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        if (isBillSplitActive) {
                            onSaveBillSplit(
                                effectiveMyShareMinor,
                                accountId,
                                categoryId,
                                note,
                                ts,
                                validFriendShares
                            )
                        } else {
                            val finalAmount = if (editing != null && editing.type == TransactionType.ADJUSTMENT && editing.amountMinor < 0L) {
                                -evaluatedMinor
                            } else {
                                evaluatedMinor
                            }
                            onSave(
                                editing?.id ?: 0L,
                                type,
                                finalAmount,
                                accountId,
                                if (type == TransactionType.TRANSFER) toAccountId else null,
                                if (showCategories) categoryId else null,
                                note,
                                ts,
                                feeMinor
                            )
                        }
                        onDismiss()
                    },
                    enabled = canSave,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentOn
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    val buttonLabel = when {
                        isBillSplitActive -> {
                            val totalOut = effectiveMyShareMinor + validFriendShares.sumOf { it.amountMinor }
                            "Save Split · ${MoneyFormatter.format(totalOut, currencySymbol, hide = false, showDecimalsIfZero = false)}"
                        }
                        editing != null -> "Update Transaction"
                        type == TransactionType.TRANSFER && evaluatedMinor > 0L && feeMinor > 0L ->
                            "Save Transfer · ${MoneyFormatter.format(evaluatedMinor, currencySymbol, hide = false, showDecimalsIfZero = false)} (+${MoneyFormatter.format(feeMinor, currencySymbol, hide = false, showDecimalsIfZero = false)} fee)"
                        evaluatedMinor > 0L -> "Save ${type.label} · ${MoneyFormatter.format(evaluatedMinor, currencySymbol, hide = false, showDecimalsIfZero = false)}"
                        else -> "Save ${type.label}"
                    }
                    Text(
                        text = buttonLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactToolbarPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val shape = RoundedCornerShape(10.dp)
    Surface(
        shape = shape,
        color = if (active) colors.accentSoft else colors.surfaceElevated,
        border = BorderStroke(0.75.dp, if (active) colors.accent.copy(alpha = 0.45f) else colors.border),
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) colors.accent else colors.textSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (active) colors.accent else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustBalanceSheet(
    account: AccountWithBalance,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (targetBalanceMinor: Long, countAsExpenseOrIncome: Boolean, note: String) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var targetText by remember {
        val initStr = when {
            account.currentBalanceMinor == 0L -> "0"
            account.currentBalanceMinor < 0L -> "-${MoneyFormatter.minorToInputString(account.currentBalanceMinor)}"
            else -> MoneyFormatter.minorToInputString(account.currentBalanceMinor)
        }
        mutableStateOf(initStr)
    }
    var countAsExpenseOrIncome by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    val parsedTarget = parseSignedMinor(targetText)
    val delta = parsedTarget?.let { it - account.currentBalanceMinor }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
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
                text = "Adjust Balance",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = account.name,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            Spacer(Modifier.height(14.dp))

            // Current Balance Summary
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceElevated,
                border = if (colors.isDark) BorderStroke(1.dp, colors.border) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Current Balance",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    TabularMoneyText(
                        amountMinor = account.currentBalanceMinor,
                        symbol = currencySymbol,
                        hide = false,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (account.currentBalanceMinor < 0L) colors.negative else colors.textPrimary
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = targetText,
                onValueChange = { targetText = it },
                label = { Text("Actual Real Balance ($currencySymbol)") },
                placeholder = { Text("0.00") },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                colors = wawartsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            if (delta != null) {
                Spacer(Modifier.height(10.dp))
                val deltaTint = when {
                    delta > 0L -> colors.positive
                    delta < 0L -> colors.negative
                    else -> colors.textTertiary
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Computed Difference",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = deltaTint.copy(alpha = if (colors.isDark) 0.15f else 0.11f)
                    ) {
                        Text(
                            text = if (delta == 0L) {
                                "No change"
                            } else {
                                MoneyFormatter.format(delta, currencySymbol, hide = false, showPlusSign = true)
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = deltaTint,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Count difference as Expense/Income",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Off = neutral balance adjustment",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = countAsExpenseOrIncome,
                    onCheckedChange = { countAsExpenseOrIncome = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.accentOn,
                        checkedTrackColor = colors.accent
                    )
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. Wallet recount, bank interest") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = wawartsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    if (parsedTarget != null && delta != null && delta != 0L) {
                        onConfirm(parsedTarget, countAsExpenseOrIncome, note)
                        onDismiss()
                    }
                },
                enabled = parsedTarget != null && delta != null && delta != 0L,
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
                    text = "Confirm Adjustment",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

private fun parseSignedMinor(raw: String): Long? {
    val cleaned = raw.trim().replace(",", "").replace(" ", "")
    if (cleaned.isEmpty()) return null
    val isNeg = cleaned.startsWith("-") || cleaned.startsWith("−")
    val unsigned = if (isNeg || cleaned.startsWith("+")) cleaned.drop(1) else cleaned
    val absMinor = MoneyFormatter.parseToMinor(unsigned) ?: return null
    return if (isNeg) -absMinor else absMinor
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountEditorSheet(
    editing: AccountWithBalance?,
    presetType: AccountType?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        name: String,
        type: AccountType,
        institution: String,
        initialBalanceMinor: Long,
        goalTargetMinor: Long?,
        colorHex: Long,
        iconKey: String,
        includeInSpendable: Boolean
    ) -> Unit,
    onToggleArchive: ((AccountWithBalance) -> Unit)? = null,
    onDelete: ((Long) -> Unit)? = null
) {
    val colors = WawartsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var type by remember { mutableStateOf(editing?.type ?: presetType ?: AccountType.EWALLET) }
    var institution by remember { mutableStateOf(editing?.institution.orEmpty()) }
    var balanceText by remember {
        mutableStateOf(
            editing?.let { MoneyFormatter.minorToInputString(it.initialBalanceMinor) }.orEmpty()
        )
    }
    var goalText by remember {
        mutableStateOf(editing?.goalTargetMinor?.let { MoneyFormatter.minorToInputString(it) }.orEmpty())
    }
    var colorHex by remember { mutableLongStateOf(editing?.colorHex ?: 0xFF2DD4A8L) }
    var includeInSpendable by remember {
        mutableStateOf(editing?.includeInSpendable ?: (presetType ?: AccountType.EWALLET).defaultSpendable)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editing == null) "Add Account" else "Edit Account",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )
                if (editing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(editing.id); onDismiss() }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.negative)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Text("Account Type", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AccountType.entries.forEach { accType ->
                    SelectablePill(
                        label = accType.label,
                        selected = accType == type,
                        tint = colors.accent,
                        onClick = {
                            type = accType
                            if (editing == null) {
                                includeInSpendable = accType.defaultSpendable
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Account Name") },
                placeholder = { Text(if (type == AccountType.SAVINGS) "e.g. GoTyme Emergency Fund" else "e.g. GCash, BPI, Cash") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = wawartsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = institution,
                onValueChange = { institution = it },
                label = { Text("Bank / Platform Group (optional)") },
                placeholder = { Text("e.g. GoTyme, GCash, BPI") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = wawartsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = balanceText,
                onValueChange = { balanceText = it },
                label = { Text(if (editing == null) "Current Balance ($currencySymbol)" else "Opening Balance ($currencySymbol)") },
                placeholder = { Text("0.00") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = wawartsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            if (type == AccountType.SAVINGS) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    label = { Text("Savings Goal Target ($currencySymbol, optional)") },
                    placeholder = { Text("e.g. 20000") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = wawartsTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Include in Spendable Cash",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Keep off for Savings pockets so you don't accidentally spend them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = includeInSpendable,
                    onCheckedChange = { includeInSpendable = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.accentOn,
                        checkedTrackColor = colors.accent
                    )
                )
            }

            Spacer(Modifier.height(14.dp))

            Text("Color", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
            ColorSwatchRow(selectedHex = colorHex, onSelect = { colorHex = it })

            Spacer(Modifier.height(20.dp))

            if (editing != null && onToggleArchive != null) {
                OutlinedButton(
                    onClick = { onToggleArchive(editing); onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.borderStrong),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (editing.isArchived) "Unarchive Account" else "Archive Account",
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            Button(
                onClick = {
                    val initBal = MoneyFormatter.parseToMinor(balanceText) ?: 0L
                    val goalMinor = if (type == AccountType.SAVINGS) MoneyFormatter.parseToMinor(goalText) else null
                    val iconKey = when (type) {
                        AccountType.CASH -> "cash"
                        AccountType.EWALLET -> "ewallet"
                        AccountType.BANK -> "bank"
                        AccountType.SAVINGS -> "savings"
                        AccountType.CREDIT_CARD -> "card"
                    }
                    onSave(
                        editing?.id ?: 0L,
                        name,
                        type,
                        institution,
                        initBal,
                        goalMinor,
                        colorHex,
                        iconKey,
                        includeInSpendable
                    )
                    onDismiss()
                },
                enabled = name.isNotBlank(),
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
                    text = if (editing == null) "Save Account" else "Update Account",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryEditorSheet(
    editing: CategoryItem?,
    defaultKind: CategoryKind,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (id: Long, name: String, kind: CategoryKind, iconKey: String, colorHex: Long, limitMinor: Long?) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val colors = WawartsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var kind by remember { mutableStateOf(editing?.kind ?: defaultKind) }
    var iconKey by remember { mutableStateOf(editing?.iconKey ?: "food") }
    var colorHex by remember { mutableLongStateOf(editing?.colorHex ?: 0xFF38BDF8L) }
    var limitText by remember {
        mutableStateOf(editing?.monthlyLimitMinor?.let { MoneyFormatter.minorToInputString(it) }.orEmpty())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editing == null) "New Category" else "Edit Category",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (editing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(editing.id); onDismiss() }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = colors.negative)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Category Name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = wawartsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            if (kind == CategoryKind.EXPENSE) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("Monthly Spending Limit ($currencySymbol, optional)") },
                    placeholder = { Text("Leave blank for no limit") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = wawartsTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(14.dp))
            Text("Icon", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WawartsIcons.categoryIconKeys.forEach { key ->
                    val selected = key == iconKey
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Color(colorHex).copy(alpha = 0.2f) else colors.surfaceElevated)
                            .border(
                                1.dp,
                                if (selected) Color(colorHex) else colors.border,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { iconKey = key },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = WawartsIcons.byKey(key),
                            contentDescription = key,
                            tint = if (selected) Color(colorHex) else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Color", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
            ColorSwatchRow(selectedHex = colorHex, onSelect = { colorHex = it })

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    val limitMinor = if (kind == CategoryKind.EXPENSE) {
                        MoneyFormatter.parseToMinor(limitText)?.takeIf { it > 0L }
                    } else null
                    onSave(editing?.id ?: 0L, name, kind, iconKey, colorHex, limitMinor)
                    onDismiss()
                },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentOn
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Save Category", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDrilldownSheet(
    category: CategorySpendSummary,
    transactions: List<TransactionItem>,
    currencySymbol: String,
    hideBalances: Boolean,
    onDismiss: () -> Unit,
    onEditTransaction: (TransactionItem) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val matching = remember(transactions, category) {
        if (category.categoryId == -1L) {
            transactions.filter { FinanceEngine.isTransferFeeExpense(it) }
        } else {
            transactions.filter {
                it.categoryId == category.categoryId &&
                    (FinanceEngine.isLivingExpense(it) || it.type == TransactionType.REFUND)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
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
                Column {
                    Text(category.name, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                    Text(
                        text = "${matching.size} transaction${if (matching.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                TabularMoneyText(
                    amountMinor = category.spentMinor,
                    symbol = currencySymbol,
                    hide = hideBalances,
                    fontSize = 18.sp,
                    color = Color(category.colorHex)
                )
            }

            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
            Spacer(Modifier.height(6.dp))

            matching.forEachIndexed { idx, tx ->
                TransactionRow(
                    tx = tx,
                    symbol = currencySymbol,
                    hide = hideBalances,
                    onClick = { onDismiss(); onEditTransaction(tx) }
                )
                if (idx < matching.lastIndex) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
fun SelectablePill(
    label: String,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) tint.copy(alpha = 0.16f) else colors.surfaceElevated,
        border = BorderStroke(1.dp, if (selected) tint else colors.border),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) tint else colors.textSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun ColorSwatchRow(
    selectedHex: Long,
    onSelect: (Long) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        WawartsIcons.swatchColors.forEach { hex ->
            val selected = hex == selectedHex
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .then(
                        if (selected) Modifier.border(2.dp, colors.textPrimary, CircleShape)
                        else Modifier
                    )
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color(0xFF0A0D12),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
