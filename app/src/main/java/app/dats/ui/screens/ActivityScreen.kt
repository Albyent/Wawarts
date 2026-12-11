package app.dats.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dats.domain.DateFormatters
import app.dats.domain.MoneyFormatter
import app.dats.domain.TransactionItem
import app.dats.domain.TransactionType
import app.dats.ui.DatsUiState
import app.dats.ui.components.DatsCard
import app.dats.ui.components.EmptyStateCard
import app.dats.ui.theme.DatsThemeTokens
import java.time.Instant
import java.time.ZoneId

@Composable
fun ActivityScreen(
    state: DatsUiState,
    onEditTransaction: (TransactionItem) -> Unit,
    onAddTransaction: () -> Unit
) {
    val colors = DatsThemeTokens.colors
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances

    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var accountFilterId by remember { mutableStateOf<Long?>(null) }

    val filtered = remember(state.transactions, searchQuery, typeFilter, accountFilterId) {
        val q = searchQuery.trim().lowercase()
        state.transactions.filter { tx ->
            val matchType = typeFilter == null || tx.type == typeFilter
            val matchAccount = accountFilterId == null || tx.accountId == accountFilterId || tx.toAccountId == accountFilterId
            val matchQuery = q.isEmpty() ||
                tx.note.lowercase().contains(q) ||
                tx.accountName.lowercase().contains(q) ||
                (tx.toAccountName?.lowercase()?.contains(q) == true) ||
                (tx.categoryName?.lowercase()?.contains(q) == true)
            matchType && matchAccount && matchQuery
        }
    }

    val groupedByDay = remember(filtered) {
        val zone = ZoneId.systemDefault()
        filtered.groupBy {
            Instant.ofEpochMilli(it.timestampEpochMs).atZone(zone).toLocalDate()
        }.entries.sortedByDescending { it.key }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Activity",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${filtered.size} transaction${if (filtered.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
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
                colors = datsTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Type Filter Chips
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

        // Account Filter Chips (if user has multiple accounts)
        if (state.accounts.size > 1) {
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
                    state.accounts.filter { !it.isArchived }.forEach { acc ->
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
                        "Try clearing your search or switching filters."
                    },
                    actionLabel = if (state.transactions.isEmpty()) "Add Transaction" else null,
                    onAction = if (state.transactions.isEmpty()) onAddTransaction else null
                )
            }
        } else {
            groupedByDay.forEach { (date, dayTxs) ->
                item(key = "day_${date.toEpochDay()}") {
                    val dayExpense = dayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
                    val dayIncome = dayTxs.filter { it.type == TransactionType.INCOME || it.type == TransactionType.REFUND }.sumOf { it.amountMinor }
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
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = if (netDay >= 0L) colors.positive else colors.textTertiary
                                )
                            }
                        }

                        DatsCard(padding = PaddingValues(vertical = 4.dp, horizontal = 14.dp)) {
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
    val colors = DatsThemeTokens.colors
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
