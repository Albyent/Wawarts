package app.dats.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import app.dats.domain.AccountType
import app.dats.domain.AccountWithBalance
import app.dats.domain.MoneyFormatter
import app.dats.ui.DatsUiState
import app.dats.ui.components.DatsCard
import app.dats.ui.components.DatsIcons
import app.dats.ui.components.EmptyStateCard
import app.dats.ui.components.HeroAmountText
import app.dats.ui.components.IconBadge
import app.dats.ui.components.SectionHeader
import app.dats.ui.components.StatusPill
import app.dats.ui.components.TabularMoneyText
import app.dats.ui.theme.DatsThemeTokens
import kotlin.math.abs

@Composable
fun WalletsScreen(
    state: DatsUiState,
    onAddAccount: (AccountType?) -> Unit,
    onEditAccount: (AccountWithBalance) -> Unit,
    onTransfer: (fromAccountId: Long?, toAccountId: Long?) -> Unit
) {
    val colors = DatsThemeTokens.colors
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances
    val ov = state.overview

    val active = state.accounts.filter { !it.isArchived }
    val archived = state.accounts.filter { it.isArchived }
    var showSavingsPockets by remember { mutableStateOf(true) }

    val savingsAccounts = active.filter { it.type == AccountType.SAVINGS }
    val ewalletAccounts = active.filter { it.type == AccountType.EWALLET }
    val bankAccounts = active.filter { it.type == AccountType.BANK }
    val cashAccounts = active.filter { it.type == AccountType.CASH }
    val cardAccounts = active.filter { it.type == AccountType.CREDIT_CARD }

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
                Column {
                    Text(
                        text = "Wallets & Savings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${active.size} active account${if (active.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Button(
                    onClick = { onAddAccount(null) },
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

        // Net Worth + Liquid vs Savings Hero Card
        item {
            DatsCard(
                luminousHero = true,
                accentGlowColor = colors.info,
                cornerRadius = 24.dp,
                padding = PaddingValues(22.dp)
            ) {
                Text(
                    text = "TOTAL NET WORTH",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                HeroAmountText(
                    amountMinor = ov.netWorthMinor,
                    symbol = sym,
                    hide = hide,
                    mainSize = 32.sp
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Spendable", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                        Spacer(Modifier.height(2.dp))
                        TabularMoneyText(
                            amountMinor = ov.spendableCashMinor,
                            symbol = sym,
                            hide = hide,
                            color = colors.positive,
                            fontSize = 15.sp,
                            showDecimalsIfZero = false
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Savings", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                        Spacer(Modifier.height(2.dp))
                        TabularMoneyText(
                            amountMinor = ov.totalSavingsMinor,
                            symbol = sym,
                            hide = hide,
                            color = colors.info,
                            fontSize = 15.sp,
                            showDecimalsIfZero = false
                        )
                    }
                    if (ov.totalCreditDebtMinor > 0L) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Card Due", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                            Spacer(Modifier.height(2.dp))
                            TabularMoneyText(
                                amountMinor = ov.totalCreditDebtMinor,
                                symbol = sym,
                                hide = hide,
                                color = colors.negative,
                                fontSize = 15.sp,
                                showDecimalsIfZero = false
                            )
                        }
                    }
                }
                if (active.size >= 2) {
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { onTransfer(null, null) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderStrong),
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Move Money Between Wallets / Savings",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        if (active.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "Add your wallets & banks",
                    subtitle = "Track GCash, Maya, GoTyme Main, GoTyme Savings pockets, bank accounts, and cash in one place.",
                    actionLabel = "Add Wallet",
                    onAction = { onAddAccount(null) }
                )
            }
        }

        // Savings Pockets Section (collapsible so users can tuck Savings out of view)
        if (savingsAccounts.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Savings Pockets (${savingsAccounts.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (showSavingsPockets) "Hide" else "Show",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textTertiary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showSavingsPockets = !showSavingsPockets }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        Text(
                            text = "+ Pocket",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onAddAccount(AccountType.SAVINGS) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            if (showSavingsPockets) {
                items(savingsAccounts, key = { it.id }) { acc ->
                    SavingsPocketCard(
                        account = acc,
                        symbol = sym,
                        hide = hide,
                        onClick = { onEditAccount(acc) },
                        onDeposit = { onTransfer(null, acc.id) }
                    )
                }
            }
        }

        if (ewalletAccounts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "E-Wallets",
                    actionLabel = "+ E-Wallet",
                    onActionClick = { onAddAccount(AccountType.EWALLET) }
                )
            }
            items(ewalletAccounts, key = { it.id }) { acc ->
                StandardAccountCard(account = acc, symbol = sym, hide = hide, onClick = { onEditAccount(acc) })
            }
        }

        if (bankAccounts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Banks",
                    actionLabel = "+ Bank",
                    onActionClick = { onAddAccount(AccountType.BANK) }
                )
            }
            items(bankAccounts, key = { it.id }) { acc ->
                StandardAccountCard(account = acc, symbol = sym, hide = hide, onClick = { onEditAccount(acc) })
            }
        }

        if (cashAccounts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Cash",
                    actionLabel = "+ Cash",
                    onActionClick = { onAddAccount(AccountType.CASH) }
                )
            }
            items(cashAccounts, key = { it.id }) { acc ->
                StandardAccountCard(account = acc, symbol = sym, hide = hide, onClick = { onEditAccount(acc) })
            }
        }

        if (cardAccounts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Credit Cards",
                    actionLabel = "+ Card",
                    onActionClick = { onAddAccount(AccountType.CREDIT_CARD) }
                )
            }
            items(cardAccounts, key = { it.id }) { acc ->
                CreditCardAccountCard(
                    account = acc,
                    symbol = sym,
                    hide = hide,
                    onClick = { onEditAccount(acc) },
                    onPayCard = { onTransfer(null, acc.id) }
                )
            }
        }

        if (archived.isNotEmpty()) {
            item {
                SectionHeader(title = "Archived")
            }
            items(archived, key = { it.id }) { acc ->
                StandardAccountCard(account = acc, symbol = sym, hide = hide, onClick = { onEditAccount(acc) })
            }
        }
    }
}

@Composable
private fun SavingsPocketCard(
    account: AccountWithBalance,
    symbol: String,
    hide: Boolean,
    onClick: () -> Unit,
    onDeposit: () -> Unit
) {
    val colors = DatsThemeTokens.colors
    val tint = Color(account.colorHex)
    DatsCard(onClick = onClick, padding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon = DatsIcons.byKey(account.iconKey), tint = tint, size = 40.dp, iconSize = 20.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (account.institution.isNotBlank()) "${account.institution} · Savings" else "Savings Pocket",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                TabularMoneyText(
                    amountMinor = account.currentBalanceMinor,
                    symbol = symbol,
                    hide = hide,
                    fontSize = 16.sp
                )
                Spacer(Modifier.height(4.dp))
                StatusPill(
                    text = "Top up",
                    tint = tint,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDeposit)
                )
            }
        }

        val goal = account.goalTargetMinor
        if (goal != null && goal > 0L) {
            val pct = (account.currentBalanceMinor.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Goal ${MoneyFormatter.format(goal, symbol, hide, false)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "${(pct * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tint
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.surfaceElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(pct)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(tint)
                )
            }
        }
    }
}

@Composable
private fun StandardAccountCard(
    account: AccountWithBalance,
    symbol: String,
    hide: Boolean,
    onClick: () -> Unit
) {
    val colors = DatsThemeTokens.colors
    val tint = Color(account.colorHex)
    DatsCard(onClick = onClick, padding = PaddingValues(15.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = DatsIcons.forAccountType(account.type),
                tint = tint,
                size = 38.dp,
                iconSize = 18.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (account.isArchived) colors.textSecondary else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildList {
                    if (account.institution.isNotBlank() && !account.institution.equals(account.name, ignoreCase = true)) {
                        add(account.institution)
                    }
                    add(account.type.label)
                    if (!account.includeInSpendable && !account.isArchived) add("Excluded from spendable")
                    if (account.isArchived) add("Archived")
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            TabularMoneyText(
                amountMinor = account.currentBalanceMinor,
                symbol = symbol,
                hide = hide,
                color = if (account.currentBalanceMinor < 0L) colors.negative else colors.textPrimary,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
private fun CreditCardAccountCard(
    account: AccountWithBalance,
    symbol: String,
    hide: Boolean,
    onClick: () -> Unit,
    onPayCard: () -> Unit
) {
    val colors = DatsThemeTokens.colors
    val owed = if (account.currentBalanceMinor < 0L) abs(account.currentBalanceMinor) else 0L
    DatsCard(onClick = onClick, padding = PaddingValues(15.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon = DatsIcons.forAccountType(AccountType.CREDIT_CARD), tint = Color(account.colorHex), size = 38.dp, iconSize = 18.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(account.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(
                    text = if (owed > 0L) "Statement balance owed" else "Paid off",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (owed > 0L) colors.negative else colors.positive
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                TabularMoneyText(
                    amountMinor = owed,
                    symbol = symbol,
                    hide = hide,
                    color = if (owed > 0L) colors.negative else colors.positive,
                    fontSize = 16.sp
                )
                if (owed > 0L) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onPayCard,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, colors.accent),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("Pay card", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                    }
                }
            }
        }
    }
}
