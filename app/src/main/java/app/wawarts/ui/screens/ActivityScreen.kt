package app.wawarts.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.DateFormatters
import app.wawarts.domain.FinanceEngine
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.TransactionItem
import app.wawarts.domain.TransactionType
import app.wawarts.ui.WawartsUiState
import app.wawarts.ui.components.EmptyStateCard
import app.wawarts.ui.components.WawartsCard
import app.wawarts.ui.components.WawartsIcons
import app.wawarts.ui.theme.WawartsThemeTokens
import java.time.Instant
import java.time.ZoneId

@Composable
fun ActivityScreen(
    state: WawartsUiState,
    initialAccountFilterId: Long? = null,
    initialCategoryFilterId: Long? = null,
    onBack: (() -> Unit)? = null,
    onEditAccount: ((AccountWithBalance) -> Unit)? = null,
    onEditTransaction: (TransactionItem) -> Unit,
    onAddTransaction: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances

    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var accountFilterId by remember(initialAccountFilterId) { mutableStateOf(initialAccountFilterId) }
    var categoryFilterId by remember(initialCategoryFilterId) { mutableStateOf(initialCategoryFilterId) }

    val activeCategory = remember(state.categories, categoryFilterId) {
        categoryFilterId?.let { id -> state.categories.firstOrNull { it.id == id } }
    }
    val activeAccount = remember(state.accounts, accountFilterId) {
        accountFilterId?.let { id -> state.accounts.firstOrNull { it.id == id } }
    }

    val filterAccounts = remember(state.accounts, accountFilterId) {
        val activeOnly = state.accounts.filter { !it.isArchived }
        val extra = accountFilterId?.let { id ->
            state.accounts.firstOrNull { it.id == id && it.isArchived }
        }
        if (extra != null) activeOnly + extra else activeOnly
    }

    val hasAnyFilter = searchQuery.isNotBlank() ||
        typeFilter != null ||
        accountFilterId != null ||
        categoryFilterId != null

    val filtered = remember(state.transactions, searchQuery, typeFilter, accountFilterId, categoryFilterId) {
        val q = searchQuery.trim().lowercase()
        state.transactions.filter { tx ->
            val matchType = typeFilter == null || tx.type == typeFilter
            val matchAccount = accountFilterId == null ||
                tx.accountId == accountFilterId ||
                tx.toAccountId == accountFilterId
            val matchCategory = categoryFilterId == null || tx.categoryId == categoryFilterId
            val matchQuery = q.isEmpty() ||
                tx.note.lowercase().contains(q) ||
                tx.accountName.lowercase().contains(q) ||
                tx.type.label.lowercase().contains(q) ||
                (tx.toAccountName?.lowercase()?.contains(q) == true) ||
                (tx.categoryName?.lowercase()?.contains(q) == true)
            matchType && matchAccount && matchCategory && matchQuery
        }
    }

    val groupedByDay = remember(filtered) {
        val zone = ZoneId.systemDefault()
        filtered.groupBy {
            Instant.ofEpochMilli(it.timestampEpochMs).atZone(zone).toLocalDate()
        }.entries.sortedByDescending { it.key }
    }

    val containerMod = if (onBack != null) {
        Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    } else {
        Modifier
            .fillMaxSize()
            .background(colors.canvas)
    }

    LazyColumn(
        modifier = containerMod,
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 12.dp,
            bottom = if (onBack != null) 28.dp else 112.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row (with optional back button when pushed full-screen)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (onBack != null) {
                        Surface(
                            shape = CircleShape,
                            color = colors.surfaceCard,
                            border = if (colors.isDark) BorderStroke(1.dp, colors.border) else null,
                            modifier = Modifier.size(38.dp)
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                    }
                    Column {
                        Text(
                            text = if (onBack != null && activeAccount != null) activeAccount.name else "Activity",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${filtered.size} transaction${if (filtered.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onBack != null && activeAccount != null && onEditAccount != null) {
                        Surface(
                            shape = CircleShape,
                            color = colors.surfaceCard,
                            border = if (colors.isDark) BorderStroke(0.75.dp, colors.border) else null,
                            modifier = Modifier.size(38.dp)
                        ) {
                            IconButton(onClick = { onEditAccount(activeAccount) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit account",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Button(
                        onClick = onAddTransaction,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.accentOn
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search notes, categories, wallets...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.textTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = colors.textTertiary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = wawartsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Active Category Filter Badge (clearable)
        if (categoryFilterId != null) {
            item {
                val badgeTint = activeCategory?.let { Color(it.colorHex) } ?: colors.accent
                val badgeLabel = activeCategory?.name ?: "Filtered Category"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = badgeTint.copy(alpha = if (colors.isDark) 0.16f else 0.12f),
                        border = BorderStroke(1.dp, badgeTint.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { categoryFilterId = null }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (activeCategory != null) {
                                Icon(
                                    imageVector = WawartsIcons.byKey(activeCategory.iconKey),
                                    contentDescription = null,
                                    tint = badgeTint,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = "Category: $badgeLabel",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = badgeTint
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear category filter",
                                tint = badgeTint,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Transaction Type Filter Chips (including Debt Payment, Debt Repaid, Adjustment)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChipPill(
                    label = "All",
                    selected = typeFilter == null,
                    onClick = { typeFilter = null }
                )
                TransactionType.entries.forEach { t ->
                    FilterChipPill(
                        label = t.label,
                        selected = typeFilter == t,
                        onClick = { typeFilter = if (typeFilter == t) null else t }
                    )
                }
            }
        }

        // Account Filter Chips
        if (filterAccounts.size > 1 || accountFilterId != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChipPill(
                        label = "All Wallets",
                        selected = accountFilterId == null,
                        onClick = { accountFilterId = null }
                    )
                    filterAccounts.forEach { acc ->
                        FilterChipPill(
                            label = acc.name,
                            selected = accountFilterId == acc.id,
                            onClick = { accountFilterId = if (accountFilterId == acc.id) null else acc.id }
                        )
                    }
                }
            }
        }

        if (groupedByDay.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = if (state.transactions.isEmpty()) "No activity yet" else "No matching transactions",
                    subtitle = if (state.transactions.isEmpty()) {
                        "Tap the + button anytime to log an expense, income, refund, or wallet transfer."
                    } else {
                        "Try clearing your search or switching active filters."
                    },
                    actionLabel = when {
                        state.transactions.isEmpty() -> "Add Transaction"
                        hasAnyFilter -> "Clear Filters"
                        else -> null
                    },
                    onAction = when {
                        state.transactions.isEmpty() -> onAddTransaction
                        hasAnyFilter -> {
                            {
                                searchQuery = ""
                                typeFilter = null
                                accountFilterId = null
                                categoryFilterId = null
                            }
                        }
                        else -> null
                    }
                )
            }
        } else {
            groupedByDay.forEach { (date, dayTxs) ->
                item(key = "day_${date.toEpochDay()}") {
                    val dayExpense = dayTxs.sumOf { tx ->
                        when {
                            FinanceEngine.isLivingExpense(tx) -> tx.amountMinor
                            FinanceEngine.isTransferFeeExpense(tx) -> tx.feeMinor.coerceAtLeast(0L)
                            else -> 0L
                        }
                    }
                    val dayIncome = dayTxs
                        .filter { it.type == TransactionType.INCOME || it.type == TransactionType.REFUND }
                        .sumOf { it.amountMinor }
                    val netDay = dayIncome - dayExpense

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DateFormatters.formatDayHeader(date),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textSecondary
                            )
                            if (dayExpense > 0L || dayIncome > 0L) {
                                Text(
                                    text = MoneyFormatter.format(netDay, sym, hide, false, showPlusSign = true),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (netDay >= 0L) colors.positive else colors.textTertiary
                                )
                            }
                        }

                        WawartsCard(padding = PaddingValues(vertical = 4.dp, horizontal = 14.dp)) {
                            dayTxs.forEachIndexed { idx, tx ->
                                TransactionRow(
                                    tx = tx,
                                    symbol = sym,
                                    hide = hide,
                                    onClick = { onEditTransaction(tx) }
                                )
                                if (idx < dayTxs.lastIndex) {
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
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val shape = RoundedCornerShape(999.dp)
    Surface(
        shape = shape,
        color = if (selected) colors.accentSoft else colors.surfaceCard,
        border = if (colors.isDark) BorderStroke(1.dp, if (selected) colors.accent.copy(alpha = 0.5f) else colors.border) else null,
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) colors.accent else colors.textSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
