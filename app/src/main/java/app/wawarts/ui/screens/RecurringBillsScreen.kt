package app.wawarts.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.BillCadence
import app.wawarts.domain.CategoryItem
import app.wawarts.domain.CategoryKind
import app.wawarts.domain.DateFormatters
import app.wawarts.domain.DueUrgency
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.RecurringBillItem
import app.wawarts.ui.WawartsUiState
import app.wawarts.ui.components.EmptyStateCard
import app.wawarts.ui.components.HeroAmountText
import app.wawarts.ui.components.IconBadge
import app.wawarts.ui.components.SectionHeader
import app.wawarts.ui.components.SegmentedPillBar
import app.wawarts.ui.components.StatusPill
import app.wawarts.ui.components.SyncModalSheetStatusBar
import app.wawarts.ui.components.TabularMoneyText
import app.wawarts.ui.components.WawartsCard
import app.wawarts.ui.components.WawartsIcons
import app.wawarts.ui.components.WawartsSubScreenTopBar
import app.wawarts.ui.components.wawartsInputColors
import app.wawarts.ui.components.wawartsSwitchColors
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens
import app.wawarts.ui.theme.legibleColorOnSurface
import java.time.Instant
import java.time.ZoneId

private val QuickBillPresets = listOf(
    "Rent", "Internet", "Electricity", "Water", "Phone Plan", "Spotify", "Netflix", "iCloud"
)

@Composable
fun RecurringBillsScreen(
    state: WawartsUiState,
    onBack: () -> Unit,
    onSaveBill: (
        id: Long,
        name: String,
        amountMinor: Long,
        categoryId: Long?,
        defaultAccountId: Long?,
        dueDayOfMonth: Int,
        cadence: BillCadence,
        includeInPaydayChecklist: Boolean,
        reminderEnabled: Boolean,
        isActive: Boolean
    ) -> Unit,
    onMarkPaid: (billId: Long, accountId: Long, amountMinor: Long, note: String) -> Unit,
    onDeleteBill: (Long) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances

    var showEditor by remember { mutableStateOf(false) }
    var editingBill by remember { mutableStateOf<RecurringBillItem?>(null) }
    var payingBill by remember { mutableStateOf<RecurringBillItem?>(null) }

    val activeBills = remember(state.recurringBills) {
        state.recurringBills.filter { it.isActive }.sortedBy { it.nextDueEpochDay }
    }
    val pausedBills = remember(state.recurringBills) {
        state.recurringBills.filter { !it.isActive }.sortedBy { it.name.lowercase() }
    }
    val monthlyEquivalentMinor = remember(activeBills) {
        activeBills.sumOf { bill ->
            when (bill.cadence) {
                BillCadence.MONTHLY -> bill.amountMinor
                BillCadence.BIWEEKLY -> bill.amountMinor * 2L
                BillCadence.WEEKLY -> bill.amountMinor * 4L
            }
        }
    }
    val inChecklistMinor = remember(activeBills) {
        activeBills.filter { it.includeInPaydayChecklist }.sumOf { it.amountMinor }
    }
    val inChecklistCount = remember(activeBills) {
        activeBills.count { it.includeInPaydayChecklist }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top App Bar
        WawartsSubScreenTopBar(
            title = "Recurring Bills",
            subtitle = "Subscriptions, rent & monthly utilities",
            onBack = onBack,
            trailing = {
                Button(
                    onClick = {
                        editingBill = null
                        showEditor = true
                    },
                    shape = RoundedCornerShape(WawartsRadius.Pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentOn
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Bill",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "bills_summary", contentType = "bills_hero") {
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
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                tint = colors.warning,
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ESTIMATED MONTHLY BILLS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeBills.size} active bill${if (activeBills.size == 1) "" else "s"}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = NumericFontFeatures),
                                    color = colors.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (inChecklistCount > 0) {
                            Spacer(Modifier.width(8.dp))
                            StatusPill(text = "$inChecklistCount in payday", tint = colors.accent)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    HeroAmountText(
                        amountMinor = monthlyEquivalentMinor,
                        symbol = sym,
                        hide = hide,
                        mainSize = 30.sp
                    )

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Payday Checklist Total", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                            Spacer(Modifier.height(2.dp))
                            TabularMoneyText(
                                amountMinor = inChecklistMinor,
                                symbol = sym,
                                hide = hide,
                                color = colors.warning,
                                fontSize = 15.sp,
                                showDecimalsIfZero = false
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Paused Bills", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${pausedBills.size}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = NumericFontFeatures
                                ),
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            if (state.recurringBills.isEmpty()) {
                item(key = "empty_bills", contentType = "empty_state") {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = "No recurring bills yet",
                        subtitle = "Track rent, internet, utilities, and subscriptions so they automatically reserve inside your Payday Checklist.",
                        actionLabel = "Add Recurring Bill",
                        onAction = {
                            editingBill = null
                            showEditor = true
                        }
                    )
                }
            } else {
                if (activeBills.isNotEmpty()) {
                    item(key = "active_bills_header", contentType = "section_header") {
                        SectionHeader(title = "Active Bills · ${activeBills.size}")
                    }
                    items(activeBills, key = { "bill_${it.id}" }, contentType = { "bill_card" }) { bill ->
                        RecurringBillCard(
                            bill = bill,
                            symbol = sym,
                            hide = hide,
                            onEdit = {
                                editingBill = bill
                                showEditor = true
                            },
                            onLogPaid = { payingBill = bill }
                        )
                    }
                }

                if (pausedBills.isNotEmpty()) {
                    item(key = "paused_bills_header", contentType = "section_header") {
                        SectionHeader(title = "Paused Bills · ${pausedBills.size}")
                    }
                    items(pausedBills, key = { "paused_${it.id}" }, contentType = { "bill_card" }) { bill ->
                        RecurringBillCard(
                            bill = bill,
                            symbol = sym,
                            hide = hide,
                            onEdit = {
                                editingBill = bill
                                showEditor = true
                            },
                            onLogPaid = { payingBill = bill }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        RecurringBillEditorSheet(
            editing = editingBill,
            accounts = state.accounts,
            categories = state.categories,
            currencySymbol = sym,
            onDismiss = { showEditor = false },
            onSave = onSaveBill,
            onDelete = onDeleteBill
        )
    }

    payingBill?.let { bill ->
        MarkRecurringBillPaidSheet(
            bill = bill,
            accounts = state.accounts,
            lastUsedAccountId = state.settings.lastUsedAccountId,
            currencySymbol = sym,
            onDismiss = { payingBill = null },
            onConfirm = { accountId, amountMinor, note ->
                onMarkPaid(bill.id, accountId, amountMinor, note)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecurringBillCard(
    bill: RecurringBillItem,
    symbol: String,
    hide: Boolean,
    onEdit: () -> Unit,
    onLogPaid: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val dueInfo = if (bill.isActive) DateFormatters.dueBadgeText(bill.nextDueEpochDay) else null
    val iconTint = bill.categoryColorHex?.let { Color(it) } ?: colors.warning
    val lastPaidText = remember(bill.lastPaidEpochMs) {
        bill.lastPaidEpochMs?.let { ms ->
            val d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
            "Last paid ${DateFormatters.formatShortDate(d.toEpochDay())}"
        }
    }

    WawartsCard(
        onClick = onEdit,
        containerColor = if (bill.isActive) colors.surfaceCard else colors.surfaceMuted,
        padding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = WawartsIcons.byKey(bill.categoryIconKey ?: "repeat"),
                tint = if (bill.isActive) iconTint else colors.textTertiary,
                size = 40.dp,
                iconSize = 19.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bill.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (bill.isActive) colors.textPrimary else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val meta = buildList {
                    add(bill.cadence.label)
                    if (bill.cadence == BillCadence.MONTHLY) add("Day ${bill.dueDayOfMonth}")
                    bill.defaultAccountName?.let { add(it) }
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
            TabularMoneyText(
                amountMinor = bill.amountMinor,
                symbol = symbol,
                hide = hide,
                color = if (bill.isActive) colors.textPrimary else colors.textTertiary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                showDecimalsIfZero = false
            )
        }

        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!bill.isActive) {
                StatusPill(text = "Paused", tint = colors.textTertiary)
            } else if (dueInfo != null) {
                val dueTint = when (dueInfo.second) {
                    DueUrgency.OVERDUE -> colors.negative
                    DueUrgency.SOON -> colors.warning
                    DueUrgency.NORMAL -> colors.textSecondary
                }
                StatusPill(text = dueInfo.first, tint = dueTint)
            }
            if (bill.includeInPaydayChecklist && bill.isActive) {
                StatusPill(text = "In Payday Checklist", tint = colors.accent)
            }
            if (bill.reminderEnabled && bill.isActive) {
                StatusPill(text = "Reminder on", tint = colors.info)
            }
            bill.categoryName?.let { cat ->
                StatusPill(text = cat, tint = legibleColorOnSurface(iconTint, colors.isDark))
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = lastPaidText ?: "Not logged yet",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                color = colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(WawartsRadius.Chip),
                    border = BorderStroke(1.dp, colors.borderStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (bill.isActive) {
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLogPaid()
                        },
                        shape = RoundedCornerShape(WawartsRadius.Chip),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentSoft,
                            contentColor = colors.accent
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Log Paid",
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MarkRecurringBillPaidSheet(
    bill: RecurringBillItem,
    accounts: List<AccountWithBalance>,
    lastUsedAccountId: Long?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (accountId: Long, amountMinor: Long, note: String) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }

    var amountText by remember { mutableStateOf(MoneyFormatter.minorToInputString(bill.amountMinor)) }
    var selectedAccountId by remember {
        val preferred = bill.defaultAccountId?.takeIf { id -> activeAccounts.any { it.id == id } }
            ?: lastUsedAccountId?.takeIf { id -> activeAccounts.any { it.id == id } }
        mutableLongStateOf(
            preferred
                ?: activeAccounts.firstOrNull { it.includeInSpendable }?.id
                ?: activeAccounts.firstOrNull()?.id
                ?: 0L
        )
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
                text = "Log Paid · ${bill.name}",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Records an expense transaction and advances the next due date automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount Paid ($currencySymbol)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = NumericFontFeatures),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            Text("Pay From Wallet", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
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

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text(bill.name) },
                singleLine = true,
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            val parsedAmount = MoneyFormatter.parseToMinor(amountText) ?: 0L
            Button(
                onClick = {
                    if (submitted) return@Button
                    submitted = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onConfirm(selectedAccountId, parsedAmount, note.trim())
                    onDismiss()
                },
                enabled = !submitted && parsedAmount > 0L && selectedAccountId != 0L,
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
                    text = "Confirm Bill Paid",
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecurringBillEditorSheet(
    editing: RecurringBillItem?,
    accounts: List<AccountWithBalance>,
    categories: List<CategoryItem>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        name: String,
        amountMinor: Long,
        categoryId: Long?,
        defaultAccountId: Long?,
        dueDayOfMonth: Int,
        cadence: BillCadence,
        includeInPaydayChecklist: Boolean,
        reminderEnabled: Boolean,
        isActive: Boolean
    ) -> Unit,
    onDelete: (Long) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }
    val expenseCategories = remember(categories) {
        categories.filter { !it.isArchived && it.kind == CategoryKind.EXPENSE }
    }

    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var amountText by remember {
        mutableStateOf(editing?.let { MoneyFormatter.minorToInputString(it.amountMinor) }.orEmpty())
    }
    var cadence by remember { mutableStateOf(editing?.cadence ?: BillCadence.MONTHLY) }
    var dueDayText by remember { mutableStateOf((editing?.dueDayOfMonth ?: 15).toString()) }
    var categoryId by remember {
        val defaultBillCat = expenseCategories.firstOrNull {
            it.name.contains("Bill", ignoreCase = true) ||
                it.name.contains("Util", ignoreCase = true) ||
                it.name.contains("Sub", ignoreCase = true)
        }?.id
        mutableStateOf<Long?>(editing?.categoryId ?: defaultBillCat)
    }
    var defaultAccountId by remember { mutableStateOf<Long?>(editing?.defaultAccountId) }
    var includeInPayday by remember { mutableStateOf(editing?.includeInPaydayChecklist ?: true) }
    var reminderEnabled by remember { mutableStateOf(editing?.reminderEnabled ?: true) }
    var isActive by remember { mutableStateOf(editing?.isActive ?: true) }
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editing == null) "Add Recurring Bill" else "Edit Recurring Bill",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )
                if (editing != null) {
                    IconButton(onClick = { onDelete(editing.id); onDismiss() }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete bill", tint = colors.negative)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (editing == null) {
                Text("Quick Presets", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickBillPresets.forEach { preset ->
                        SelectablePill(
                            label = preset,
                            selected = name.equals(preset, ignoreCase = true),
                            tint = colors.warning,
                            onClick = { name = preset }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Bill Name") },
                placeholder = { Text("e.g. WiFi, Rent, Electricity") },
                singleLine = true,
                shape = RoundedCornerShape(WawartsRadius.Control),
                colors = wawartsInputColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currencySymbol)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = NumericFontFeatures),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(WawartsRadius.Control),
                    colors = wawartsInputColors(),
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = dueDayText,
                    onValueChange = { dueDayText = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Due Day") },
                    placeholder = { Text("1-31") },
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
                listOf(1 to "1st", 5 to "5th", 15 to "15th", 28 to "28th", 30 to "30th").forEach { (d, lbl) ->
                    SelectablePill(
                        label = lbl,
                        selected = dueDayText == d.toString(),
                        tint = colors.accent,
                        onClick = { dueDayText = d.toString() }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text("Billing Cadence", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
            SegmentedPillBar(
                options = BillCadence.entries.map { it.label },
                selectedIndex = BillCadence.entries.indexOf(cadence).coerceAtLeast(0),
                onSelect = { idx -> cadence = BillCadence.entries[idx] }
            )

            if (expenseCategories.isNotEmpty()) {
                val catRowState = rememberLazyListState()
                LaunchedEffect(categoryId) {
                    val idx = expenseCategories.indexOfFirst { it.id == categoryId }
                    if (idx >= 0) {
                        catRowState.animateScrollToItem(idx + 1)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Category", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    state = catRowState,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "cat_none") {
                        SelectablePill(
                            label = "None",
                            selected = categoryId == null,
                            tint = colors.textSecondary,
                            onClick = { categoryId = null }
                        )
                    }
                    items(expenseCategories, key = { it.id }) { cat ->
                        SelectablePill(
                            label = cat.name,
                            selected = categoryId == cat.id,
                            tint = Color(cat.colorHex),
                            onClick = { categoryId = cat.id }
                        )
                    }
                }
            }

            if (activeAccounts.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("Default Wallet (optional)", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectablePill(
                        label = "Ask each time",
                        selected = defaultAccountId == null,
                        tint = colors.accent,
                        onClick = { defaultAccountId = null }
                    )
                    activeAccounts.forEach { acc ->
                        SelectablePill(
                            label = acc.name,
                            selected = defaultAccountId == acc.id,
                            tint = Color(acc.colorHex),
                            onClick = { defaultAccountId = acc.id }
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
                    Text("Include in Payday Checklist", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    Text(
                        text = "Reserve this bill automatically when you log payday.",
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

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = colors.info,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Due-Date Reminder", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(
                            text = "Notify before this bill comes due.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { reminderEnabled = it },
                    colors = wawartsSwitchColors()
                )
            }

            if (editing != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bill Active", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                        Text(
                            text = "Turn off to pause without deleting history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                        colors = wawartsSwitchColors()
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            val parsedAmount = MoneyFormatter.parseToMinor(amountText) ?: 0L
            val parsedDay = (dueDayText.toIntOrNull() ?: 15).coerceIn(1, 31)
            Button(
                onClick = {
                    if (submitted) return@Button
                    submitted = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSave(
                        editing?.id ?: 0L,
                        name.trim(),
                        parsedAmount,
                        categoryId,
                        defaultAccountId,
                        parsedDay,
                        cadence,
                        includeInPayday,
                        reminderEnabled,
                        isActive
                    )
                    onDismiss()
                },
                enabled = !submitted && name.isNotBlank() && parsedAmount > 0L,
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
                    text = if (editing == null) "Save Recurring Bill" else "Update Recurring Bill",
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
