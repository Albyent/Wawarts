package app.dats.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dats.domain.AccountType
import app.dats.domain.AccountWithBalance
import app.dats.domain.CategoryItem
import app.dats.domain.CategoryKind
import app.dats.domain.CategorySpendSummary
import app.dats.domain.DateFormatters
import app.dats.domain.MoneyFormatter
import app.dats.domain.TransactionItem
import app.dats.domain.TransactionType
import app.dats.ui.components.DatsIcons
import app.dats.ui.components.SegmentedPillBar
import app.dats.ui.components.TabularMoneyText
import app.dats.ui.theme.DatsThemeTokens
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    initialType: TransactionType,
    editing: TransactionItem?,
    presetFromAccountId: Long?,
    presetToAccountId: Long?,
    accounts: List<AccountWithBalance>,
    categories: List<CategoryItem>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        type: TransactionType,
        amountMinor: Long,
        accountId: Long,
        toAccountId: Long?,
        categoryId: Long?,
        note: String,
        timestampEpochMs: Long
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val colors = DatsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }

    var type by remember { mutableStateOf(editing?.type ?: initialType) }
    var amountText by remember {
        mutableStateOf(editing?.let { MoneyFormatter.minorToInputString(it.amountMinor) }.orEmpty())
    }
    var accountId by remember {
        mutableLongStateOf(
            editing?.accountId
                ?: presetFromAccountId
                ?: activeAccounts.firstOrNull { it.includeInSpendable }?.id
                ?: activeAccounts.firstOrNull()?.id
                ?: 0L
        )
    }
    var toAccountId by remember {
        mutableLongStateOf(
            editing?.toAccountId
                ?: presetToAccountId
                ?: activeAccounts.firstOrNull { it.id != accountId }?.id
                ?: 0L
        )
    }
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
    var dateText by remember {
        val initialDate = editing?.let {
            Instant.ofEpochMilli(it.timestampEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
        } ?: LocalDate.now()
        mutableStateOf(DateFormatters.formatIsoDate(initialDate.toEpochDay()))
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editing == null) "Log Transaction" else "Edit Transaction",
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

            SegmentedPillBar(
                options = TransactionType.entries.map { it.label },
                selectedIndex = TransactionType.entries.indexOf(type),
                onSelect = { type = TransactionType.entries[it] }
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount ($currencySymbol)") },
                placeholder = { Text("0.00") },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                colors = datsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            if (activeAccounts.isEmpty()) {
                Text(
                    text = "Add a wallet or bank account first in the Wallets tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.negative
                )
            } else {
                Text(
                    text = if (type == TransactionType.TRANSFER) "From Account" else "Account",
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
                    activeAccounts.forEach { acc ->
                        val selected = acc.id == accountId
                        SelectablePill(
                            label = acc.name,
                            selected = selected,
                            tint = Color(acc.colorHex),
                            onClick = {
                                accountId = acc.id
                                if (toAccountId == acc.id) {
                                    toAccountId = activeAccounts.firstOrNull { it.id != acc.id }?.id ?: 0L
                                }
                            }
                        )
                    }
                }

                if (type == TransactionType.TRANSFER) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "To Account (Wallet, Savings, or Credit Card)",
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
                        activeAccounts.filter { it.id != accountId }.forEach { acc ->
                            SelectablePill(
                                label = acc.name,
                                selected = acc.id == toAccountId,
                                tint = Color(acc.colorHex),
                                onClick = { toAccountId = acc.id }
                            )
                        }
                    }
                }
            }

            if (type != TransactionType.TRANSFER && relevantCategories.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Category", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    relevantCategories.forEach { cat ->
                        val selected = categoryId == cat.id
                        SelectablePill(
                            label = cat.name,
                            selected = selected,
                            tint = Color(cat.colorHex),
                            onClick = { categoryId = cat.id }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note / Merchant") },
                    placeholder = { Text("Optional") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = datsTextFieldColors(),
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Date") },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = datsTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(20.dp))

            val parsedAmount = MoneyFormatter.parseToMinor(amountText) ?: 0L
            val valid = parsedAmount > 0L && accountId != 0L &&
                (type != TransactionType.TRANSFER || (toAccountId != 0L && toAccountId != accountId))

            Button(
                onClick = {
                    val epochDay = DateFormatters.parseIsoDate(dateText) ?: LocalDate.now().toEpochDay()
                    val date = LocalDate.ofEpochDay(epochDay)
                    val time = if (date == LocalDate.now()) LocalTime.now() else LocalTime.NOON
                    val ts = date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    onSave(
                        editing?.id ?: 0L,
                        type,
                        parsedAmount,
                        accountId,
                        if (type == TransactionType.TRANSFER) toAccountId else null,
                        if (type == TransactionType.TRANSFER) null else categoryId,
                        note,
                        ts
                    )
                    onDismiss()
                },
                enabled = valid,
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
                    text = if (editing == null) "Save ${type.label}" else "Update Transaction",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            Spacer(Modifier.height(14.dp))
        }
    }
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
    val colors = DatsThemeTokens.colors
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
                colors = datsTextFieldColors(),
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
                colors = datsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = balanceText,
                onValueChange = { balanceText = it },
                label = { Text(if (editing == null) "Current Balance ($currencySymbol)" else "Opening Balance ($currencySymbol)") },
                placeholder = { Text("0.00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = datsTextFieldColors(),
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
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = datsTextFieldColors(),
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
    val colors = DatsThemeTokens.colors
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
                colors = datsTextFieldColors(),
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
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = datsTextFieldColors(),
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
                DatsIcons.categoryIconKeys.forEach { key ->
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
                            imageVector = DatsIcons.byKey(key),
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
    val colors = DatsThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val matching = remember(transactions, category) {
        transactions.filter {
            it.categoryId == category.categoryId &&
                (it.type == TransactionType.EXPENSE || it.type == TransactionType.REFUND)
        }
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
    val colors = DatsThemeTokens.colors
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
    val colors = DatsThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DatsIcons.swatchColors.forEach { hex ->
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
