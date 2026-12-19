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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import app.wawarts.ui.components.WawartsConfirmDialog
import app.wawarts.ui.components.WawartsIcons
import app.wawarts.ui.components.wawartsInputColors
import app.wawarts.ui.components.wawartsSwitchColors
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens
import app.wawarts.ui.theme.legibleColorOnSurface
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
    var shouldFocusNote by remember { mutableStateOf(false) }
    val noteFocusRequester = remember { FocusRequester() }
    var dateExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val yesterday = remember { today.minusDays(1) }
    val initialEditingDate = remember(editing) {
        editing?.let {
            Instant.ofEpochMilli(it.timestampEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
        }
    }
    var selectedDate by remember {
        mutableStateOf(initialEditingDate ?: today)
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
    val evaluatedMinorOrNull = CalculatorEvaluator.evaluateToMinor(amountExpr)
    val evaluatedMinor = evaluatedMinorOrNull ?: 0L
    val isInvalidExpr = amountExpr.isNotBlank() && evaluatedMinorOrNull == null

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
    val hasIncompleteFriendRow = remember(friendDrafts, splitExpanded, type, editing) {
        if (type != TransactionType.EXPENSE || editing != null || !splitExpanded) {
            false
        } else {
            friendDrafts.any { draft ->
                val hasName = draft.name.isNotBlank()
                val hasValidAmt = (MoneyFormatter.parseToMinor(draft.amountText) ?: 0L) > 0L
                val hasRawAmt = draft.amountText.isNotBlank()
                (hasName && !hasValidAmt) || ((hasValidAmt || hasRawAmt) && !hasName)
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

    if (showDatePicker) {
        val initEpochMs = selectedDate.toEpochDay() * 86_400_000L
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initEpochMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { ms ->
                            val epochDay = Instant.ofEpochMilli(ms)
                                .atZone(ZoneId.of("UTC"))
                                .toLocalDate()
                                .toEpochDay()
                            selectedDate = LocalDate.ofEpochDay(epochDay)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(
                        text = "Select",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(
                        text = "Cancel",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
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
                .imePadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp)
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
                                    fontFeatureSettings = NumericFontFeatures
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
                        if (isInvalidExpr) {
                            Text(
                                text = "Invalid expression",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (hasOp) {
                            Text(
                                text = "= ${MoneyFormatter.format(evaluatedMinor, currencySymbol, hide = false)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = NumericFontFeatures
                                ),
                                color = colors.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (type == TransactionType.TRANSFER) {
                            val liveFee = MoneyFormatter.parseToMinor(feeText) ?: 0L
                            if (liveFee > 0L && evaluatedMinor > 0L) {
                                Text(
                                    text = "Total debited: ${MoneyFormatter.format(evaluatedMinor + liveFee, currencySymbol, hide = false, showDecimalsIfZero = false)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                                    color = colors.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (editing == null && (type == TransactionType.INCOME || type == TransactionType.REFUND)) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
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
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = NumericFontFeatures),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(WawartsRadius.Control),
                        colors = wawartsInputColors(),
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
                        val rawTint = Color(cat.colorHex)
                        val displayTint = legibleColorOnSurface(rawTint, colors.isDark)
                        Surface(
                            shape = RoundedCornerShape(WawartsRadius.Chip),
                            color = if (selected) rawTint.copy(alpha = 0.16f) else colors.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) displayTint else colors.border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(WawartsRadius.Chip))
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
                                    tint = if (selected) displayTint else colors.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (selected) displayTint else colors.textSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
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
                        if (!noteExpanded) shouldFocusNote = true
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SelectablePill(
                            label = "Today",
                            selected = selectedDate == today,
                            tint = colors.accent,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedDate = today
                            }
                        )
                        SelectablePill(
                            label = "Yesterday",
                            selected = selectedDate == yesterday,
                            tint = colors.accent,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedDate = yesterday
                            }
                        )
                        val isOtherDate = selectedDate != today && selectedDate != yesterday
                        SelectablePill(
                            label = if (isOtherDate) DateFormatters.formatShortDate(selectedDate.toEpochDay()) else "Other date",
                            selected = isOtherDate,
                            tint = colors.accent,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showDatePicker = true
                            }
                        )
                    }
                }
            }

            // Expandable Note Input
            AnimatedVisibility(
                visible = noteExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                LaunchedEffect(noteExpanded) {
                    if (noteExpanded && shouldFocusNote) {
                        shouldFocusNote = false
                        runCatching { noteFocusRequester.requestFocus() }
                    }
                }
                Column {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note / Merchant (optional)") },
                        placeholder = { Text(if (type == TransactionType.TRANSFER) "e.g. Monthly savings" else "e.g. Coffee, Grab") },
                        singleLine = true,
                        shape = RoundedCornerShape(WawartsRadius.Control),
                        colors = wawartsInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(noteFocusRequester)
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
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = NumericFontFeatures),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(WawartsRadius.Control),
                                        colors = wawartsInputColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (hasIncompleteFriendRow) {
                                    Text(
                                        text = "Enter each friend's name and share",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = colors.negative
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
                                            shape = RoundedCornerShape(WawartsRadius.Control),
                                            colors = wawartsInputColors(),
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
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = NumericFontFeatures),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            shape = RoundedCornerShape(WawartsRadius.Control),
                                            colors = wawartsInputColors(),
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
                                    shape = RoundedCornerShape(WawartsRadius.Control),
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
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                            Text(
                                text = "Each friend's share automatically creates an “Owed to Me” loan without inflating your living expenses.",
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
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                val feeMinor = if (type == TransactionType.TRANSFER) (MoneyFormatter.parseToMinor(feeText) ?: 0L) else 0L
                val splitValid = isBillSplitActive &&
                    accountId != 0L &&
                    !hasIncompleteFriendRow &&
                    (customMyShareEnabled || totalFriendShareMinor <= evaluatedMinor) &&
                    (effectiveMyShareMinor > 0L || validFriendShares.isNotEmpty())
                val normalValid = evaluatedMinor > 0L &&
                    !isInvalidExpr &&
                    !hasIncompleteFriendRow &&
                    accountId != 0L &&
                    (type != TransactionType.TRANSFER || (toAccountId != 0L && toAccountId != accountId))
                val canSave = (if (isBillSplitActive) splitValid else normalValid) && !submitted

                Button(
                    onClick = {
                        if (submitted) return@Button
                        submitted = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val ts = if (editing != null && selectedDate == initialEditingDate) {
                            editing.timestampEpochMs
                        } else {
                            val time = if (selectedDate == today) LocalTime.now() else LocalTime.NOON
                            selectedDate.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }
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
                    shape = RoundedCornerShape(WawartsRadius.Button),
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
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        maxLines = 1,
                        softWrap = false,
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
    val shape = RoundedCornerShape(WawartsRadius.Chip)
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
                softWrap = false,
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
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var targetText by remember {
        val initStr = MoneyFormatter.minorToSignedInputString(account.currentBalanceMinor).ifEmpty { "0" }
        mutableStateOf(initStr)
    }
    var countAsExpenseOrIncome by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    val parsedTarget = MoneyFormatter.parseSignedMinor(targetText)
    val delta = parsedTarget?.let { it - account.currentBalanceMinor }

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
                    fontFeatureSettings = NumericFontFeatures
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(WawartsRadius.Button),
                colors = wawartsInputColors(),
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
                        shape = RoundedCornerShape(WawartsRadius.Pill),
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
                                fontFeatureSettings = NumericFontFeatures
                            ),
                            color = deltaTint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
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
                    colors = wawartsSwitchColors()
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. Wallet recount, bank interest") },
                singleLine = true,
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    if (submitted) return@Button
                    if (parsedTarget != null && delta != null && delta != 0L) {
                        submitted = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onConfirm(parsedTarget, countAsExpenseOrIncome, note)
                        onDismiss()
                    }
                },
                enabled = !submitted && parsedTarget != null && delta != null && delta != 0L,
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
                    text = "Confirm Adjustment",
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

private fun defaultAccountIconKey(type: AccountType): String = when (type) {
    AccountType.CASH -> "cash"
    AccountType.EWALLET -> "wallet"
    AccountType.BANK -> "bank"
    AccountType.SAVINGS -> "savings"
    AccountType.CREDIT_CARD -> "credit_card"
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
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialType = editing?.type ?: presetType ?: AccountType.EWALLET
    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var type by remember { mutableStateOf(initialType) }
    var institution by remember { mutableStateOf(editing?.institution.orEmpty()) }
    var balanceText by remember {
        mutableStateOf(
            editing?.let { MoneyFormatter.minorToSignedInputString(it.initialBalanceMinor) }.orEmpty()
        )
    }
    var goalText by remember {
        mutableStateOf(editing?.goalTargetMinor?.let { MoneyFormatter.minorToInputString(it) }.orEmpty())
    }
    var iconKey by remember {
        mutableStateOf(editing?.iconKey?.ifBlank { null } ?: defaultAccountIconKey(initialType))
    }
    var customIconPicked by remember { mutableStateOf(editing != null) }
    var colorHex by remember { mutableLongStateOf(editing?.colorHex ?: WawartsIcons.swatchColors[0]) }
    var includeInSpendable by remember {
        mutableStateOf(editing?.includeInSpendable ?: initialType.defaultSpendable)
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    val balanceInvalid = balanceText.isNotBlank() && MoneyFormatter.parseSignedMinor(balanceText) == null

    if (showDeleteConfirm && editing != null && onDelete != null) {
        val canArchive = onToggleArchive != null && !editing.isArchived
        WawartsConfirmDialog(
            title = "Delete Wallet?",
            message = "Deleting permanently removes this wallet and marks its past entries as “Deleted Account”. Archiving hides it while keeping your history intact.",
            confirmLabel = "Delete Permanently",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete(editing.id)
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false },
            secondaryLabel = if (canArchive) "Archive Instead" else null,
            onSecondary = if (canArchive) {
                {
                    showDeleteConfirm = false
                    onToggleArchive!!(editing)
                    onDismiss()
                }
            } else null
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
                    IconButton(onClick = { showDeleteConfirm = true }) {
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
                                if (!customIconPicked) {
                                    iconKey = defaultAccountIconKey(accType)
                                }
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
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = institution,
                onValueChange = { institution = it },
                label = { Text("Bank / Platform Group (optional)") },
                placeholder = { Text("e.g. GoTyme, GCash, BPI") },
                singleLine = true,
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = balanceText,
                onValueChange = { balanceText = it },
                label = { Text(if (editing == null) "Current Balance ($currencySymbol)" else "Opening Balance ($currencySymbol)") },
                placeholder = { Text(if (type == AccountType.CREDIT_CARD) "e.g. -2500 or 0.00" else "0.00") },
                isError = balanceInvalid,
                supportingText = if (balanceInvalid) {
                    { Text("Enter a valid amount (e.g. 1500 or -2500)", color = colors.negative) }
                } else null,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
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
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    colors = wawartsInputColors(),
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
                    colors = wawartsSwitchColors()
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
                val activeIconTint = legibleColorOnSurface(Color(colorHex), colors.isDark)
                WawartsIcons.accountIconKeys.forEach { key ->
                    val isSelected = key == iconKey ||
                        (iconKey == "ewallet" && key == "wallet") ||
                        (iconKey == "card" && key == "credit_card")
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(WawartsRadius.Control))
                            .background(if (isSelected) Color(colorHex).copy(alpha = 0.2f) else colors.surfaceElevated)
                            .border(
                                1.dp,
                                if (isSelected) activeIconTint else colors.border,
                                RoundedCornerShape(WawartsRadius.Control)
                            )
                            .clickable(role = Role.RadioButton) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                iconKey = key
                                customIconPicked = true
                            }
                            .semantics {
                                contentDescription = "Icon $key"
                                selected = isSelected
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = WawartsIcons.byKey(key),
                            contentDescription = null,
                            tint = if (isSelected) activeIconTint else colors.textSecondary,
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

            if (editing != null && onToggleArchive != null) {
                OutlinedButton(
                    onClick = { onToggleArchive(editing); onDismiss() },
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    border = BorderStroke(1.dp, colors.borderStrong),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (editing.isArchived) "Unarchive Account" else "Archive Account",
                        color = colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            Button(
                onClick = {
                    if (submitted) return@Button
                    submitted = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val initBal = MoneyFormatter.parseSignedMinor(balanceText) ?: 0L
                    val goalMinor = if (type == AccountType.SAVINGS) MoneyFormatter.parseToMinor(goalText) else null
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
                enabled = name.isNotBlank() && !balanceInvalid && !submitted,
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
                    text = if (editing == null) "Save Account" else "Update Account",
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
fun CategoryEditorSheet(
    editing: CategoryItem?,
    defaultKind: CategoryKind,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (id: Long, name: String, kind: CategoryKind, iconKey: String, colorHex: Long, limitMinor: Long?) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var kind by remember { mutableStateOf(editing?.kind ?: defaultKind) }
    var iconKey by remember { mutableStateOf(editing?.iconKey ?: "food") }
    var colorHex by remember { mutableLongStateOf(editing?.colorHex ?: WawartsIcons.swatchColors[1]) }
    var limitText by remember {
        mutableStateOf(editing?.monthlyLimitMinor?.let { MoneyFormatter.minorToInputString(it) }.orEmpty())
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    if (showDeleteConfirm && editing != null && onDelete != null) {
        WawartsConfirmDialog(
            title = "Delete Category?",
            message = "Deleting permanently removes this category. Past transactions will stay in your ledger as uncategorized.",
            confirmLabel = "Delete Category",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete(editing.id)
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
                    IconButton(onClick = { showDeleteConfirm = true }) {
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
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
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
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    colors = wawartsInputColors(),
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
                val activeIconTint = legibleColorOnSurface(Color(colorHex), colors.isDark)
                WawartsIcons.categoryIconKeys.forEach { key ->
                    val isSelected = key == iconKey
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(WawartsRadius.Control))
                            .background(if (isSelected) Color(colorHex).copy(alpha = 0.2f) else colors.surfaceElevated)
                            .border(
                                1.dp,
                                if (isSelected) activeIconTint else colors.border,
                                RoundedCornerShape(WawartsRadius.Control)
                            )
                            .clickable(role = Role.RadioButton) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                iconKey = key
                            }
                            .semantics {
                                contentDescription = "Icon $key"
                                selected = isSelected
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = WawartsIcons.byKey(key),
                            contentDescription = null,
                            tint = if (isSelected) activeIconTint else colors.textSecondary,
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
                    if (submitted) return@Button
                    submitted = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val limitMinor = if (kind == CategoryKind.EXPENSE) {
                        MoneyFormatter.parseToMinor(limitText)?.takeIf { it > 0L }
                    } else null
                    onSave(editing?.id ?: 0L, name, kind, iconKey, colorHex, limitMinor)
                    onDismiss()
                },
                enabled = name.isNotBlank() && !submitted,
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
                    text = "Save Category",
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
fun CategoryDrilldownSheet(
    category: CategorySpendSummary,
    transactions: List<TransactionItem>,
    currencySymbol: String,
    hideBalances: Boolean,
    onDismiss: () -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    periodLabel: String = ""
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
    val entriesLabel = "${matching.size} ${if (matching.size == 1) "entry" else "entries"}" +
        if (periodLabel.isNotBlank()) " · $periodLabel" else ""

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
                        text = category.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = entriesLabel,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                TabularMoneyText(
                    amountMinor = category.spentMinor,
                    symbol = currencySymbol,
                    hide = hideBalances,
                    fontSize = 18.sp,
                    color = legibleColorOnSurface(Color(category.colorHex), colors.isDark)
                )
            }

            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 18.dp)
            ) {
                itemsIndexed(
                    items = matching,
                    key = { _, tx -> tx.id },
                    contentType = { _, _ -> "drilldown_tx" }
                ) { idx, tx ->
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
            }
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
    val displayTint = legibleColorOnSurface(tint, colors.isDark)
    Surface(
        shape = RoundedCornerShape(WawartsRadius.Chip),
        color = if (selected) tint.copy(alpha = 0.16f) else colors.surfaceElevated,
        border = BorderStroke(1.dp, if (selected) displayTint else colors.border),
        modifier = Modifier
            .clip(RoundedCornerShape(WawartsRadius.Chip))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) displayTint else colors.textSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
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
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        WawartsIcons.swatchColors.forEachIndexed { index, hex ->
            val isSelected = hex == selectedHex
            val swatchColor = Color(hex)
            val checkTint = if (swatchColor.luminance() > 0.45f) Color(0xFF0F172A) else Color.White
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.RadioButton) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(hex)
                    }
                    .semantics {
                        contentDescription = "Color ${index + 1}"
                        selected = isSelected
                        role = Role.RadioButton
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .then(
                            if (isSelected) Modifier.border(2.dp, colors.textPrimary, CircleShape)
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = checkTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
