package app.wawarts.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.AccountType
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.InstitutionSavingsGroup
import app.wawarts.domain.MoneyFormatter
import app.wawarts.ui.WawartsUiState
import app.wawarts.ui.components.EmptyStateCard
import app.wawarts.ui.components.HeroAmountText
import app.wawarts.ui.components.IconBadge
import app.wawarts.ui.components.SectionHeader
import app.wawarts.ui.components.TabularMoneyText
import app.wawarts.ui.components.WawartsCard
import app.wawarts.ui.components.WawartsIcons
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens
import app.wawarts.ui.theme.legibleColorOnSurface
import kotlin.math.abs

@Composable
fun WalletsScreen(
    state: WawartsUiState,
    onAddAccount: (AccountType?) -> Unit,
    onEditAccount: (AccountWithBalance) -> Unit,
    onAdjustBalance: (AccountWithBalance) -> Unit,
    onOpenAccountLedger: (AccountWithBalance) -> Unit,
    onTransfer: (fromAccountId: Long?, toAccountId: Long?) -> Unit,
    onOpenRecurringBills: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val sym = state.settings.currencySymbol
    val hide = state.settings.hideBalances
    val ov = state.overview

    val active = remember(state.accounts) { state.accounts.filter { !it.isArchived } }
    val archived = remember(state.accounts) { state.accounts.filter { it.isArchived } }
    var showSavingsPockets by remember { mutableStateOf(true) }

    val savingsAccounts = remember(active) { active.filter { it.type == AccountType.SAVINGS } }
    val ewalletAccounts = remember(active) { active.filter { it.type == AccountType.EWALLET } }
    val bankAccounts = remember(active) { active.filter { it.type == AccountType.BANK } }
    val cashAccounts = remember(active) { active.filter { it.type == AccountType.CASH } }
    val cardAccounts = remember(active) { active.filter { it.type == AccountType.CREDIT_CARD } }
    val hasSpendableGroup = ewalletAccounts.isNotEmpty() || bankAccounts.isNotEmpty() || cashAccounts.isNotEmpty()
    val activeBillsCount = remember(state.recurringBills) { state.recurringBills.count { it.isActive } }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 104.dp + navBottom),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Screen Header
        item(contentType = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wallets & Savings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${active.size} active account${if (active.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = { onAddAccount(null) },
                    shape = RoundedCornerShape(WawartsRadius.Pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentOn
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Wallet",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Net Worth / Spendable vs Savings Hero Card + Quick Action Row
        item(contentType = "hero_card") {
            WawartsCard(
                luminousHero = true,
                accentGlowColor = colors.info,
                cornerRadius = WawartsRadius.Hero,
                padding = PaddingValues(20.dp)
            ) {
                Text(
                    text = "TOTAL NET WORTH",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                HeroAmountText(
                    amountMinor = ov.netWorthMinor,
                    symbol = sym,
                    hide = hide,
                    mainSize = 32.sp
                )
                Spacer(Modifier.height(14.dp))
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

                Spacer(Modifier.height(16.dp))

                // Quick Action Row: Transfer + Recurring Bills (with active bill count badge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroQuickActionTile(
                        icon = Icons.Rounded.SwapHoriz,
                        label = "Transfer",
                        tint = colors.accent,
                        enabled = active.size >= 2,
                        badgeCount = null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTransfer(null, null)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HeroQuickActionTile(
                        icon = Icons.Rounded.Repeat,
                        label = "Recurring Bills",
                        tint = colors.info,
                        enabled = true,
                        badgeCount = activeBillsCount,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenRecurringBills()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (active.isEmpty()) {
            item(contentType = "empty_state") {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "Add your wallets & banks",
                    subtitle = "Track GCash, Maya, GoTyme Main, GoTyme Savings pockets, bank accounts, and cash in one place.",
                    actionLabel = "Add Wallet",
                    onAction = { onAddAccount(null) }
                )
            }
        }

        // Spendable Wallets Section (E-Wallets, Banks, Cash)
        if (hasSpendableGroup) {
            item(contentType = "section_header") {
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Spendable Wallets",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    SubtotalPill(
                        amountMinor = ov.spendableCashMinor,
                        symbol = sym,
                        hide = hide,
                        tint = colors.positive
                    )
                }
            }

            if (ewalletAccounts.isNotEmpty()) {
                item(contentType = "subgroup_header") {
                    SubgroupHeader(title = "E-Wallets")
                }
                items(ewalletAccounts, key = { it.id }, contentType = { "standard_account" }) { acc ->
                    StandardAccountCard(
                        account = acc,
                        symbol = sym,
                        hide = hide,
                        onClick = { onOpenAccountLedger(acc) },
                        onAdjust = { onAdjustBalance(acc) }
                    )
                }
            }

            if (bankAccounts.isNotEmpty()) {
                item(contentType = "subgroup_header") {
                    SubgroupHeader(title = "Banks")
                }
                items(bankAccounts, key = { it.id }, contentType = { "standard_account" }) { acc ->
                    StandardAccountCard(
                        account = acc,
                        symbol = sym,
                        hide = hide,
                        onClick = { onOpenAccountLedger(acc) },
                        onAdjust = { onAdjustBalance(acc) }
                    )
                }
            }

            if (cashAccounts.isNotEmpty()) {
                item(contentType = "subgroup_header") {
                    SubgroupHeader(title = "Cash")
                }
                items(cashAccounts, key = { it.id }, contentType = { "standard_account" }) { acc ->
                    StandardAccountCard(
                        account = acc,
                        symbol = sym,
                        hide = hide,
                        onClick = { onOpenAccountLedger(acc) },
                        onAdjust = { onAdjustBalance(acc) }
                    )
                }
            }
        }

        // Savings Pockets Section (Collapsible & Grouped by InstitutionSavingsGroup)
        if (savingsAccounts.isNotEmpty()) {
            item(contentType = "section_header") {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Savings Pockets",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        SubtotalPill(
                            amountMinor = ov.totalSavingsMinor,
                            symbol = sym,
                            hide = hide,
                            tint = colors.info
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (showSavingsPockets) "Hide" else "Show",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textTertiary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .offset(x = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showSavingsPockets = !showSavingsPockets }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }

            if (showSavingsPockets) {
                val groupsToRender: List<InstitutionSavingsGroup> = if (state.savingsGroups.isNotEmpty()) {
                    state.savingsGroups
                } else {
                    listOf(
                        InstitutionSavingsGroup(
                            institutionName = "Savings",
                            pockets = savingsAccounts,
                            totalBalanceMinor = savingsAccounts.sumOf { it.currentBalanceMinor },
                            totalGoalMinor = savingsAccounts.mapNotNull { it.goalTargetMinor?.takeIf { g -> g > 0L } }
                                .takeIf { it.isNotEmpty() }?.sum()
                        )
                    )
                }

                groupsToRender.forEach { group ->
                    if (group.pockets.size >= 2) {
                        item(key = "inst_hdr_${group.institutionName}", contentType = "institution_header") {
                            InstitutionSubtotalHeader(
                                group = group,
                                symbol = sym,
                                hide = hide
                            )
                        }
                    }
                    items(group.pockets, key = { it.id }, contentType = { "savings_pocket" }) { acc ->
                        SavingsPocketCard(
                            account = acc,
                            symbol = sym,
                            hide = hide,
                            onClick = { onOpenAccountLedger(acc) },
                            onDeposit = { onTransfer(null, acc.id) },
                            onAdjust = { onAdjustBalance(acc) }
                        )
                    }
                }
            }
        }

        // Credit Cards Section
        if (cardAccounts.isNotEmpty()) {
            item(contentType = "section_header") {
                Spacer(Modifier.height(4.dp))
                SectionHeader(
                    title = "Credit Cards",
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
            items(cardAccounts, key = { it.id }, contentType = { "credit_card" }) { acc ->
                CreditCardAccountCard(
                    account = acc,
                    symbol = sym,
                    hide = hide,
                    onClick = { onOpenAccountLedger(acc) },
                    onPayCard = { onTransfer(null, acc.id) },
                    onAdjust = { onAdjustBalance(acc) }
                )
            }
        }

        // Archived Section
        if (archived.isNotEmpty()) {
            item(contentType = "section_header") {
                Spacer(Modifier.height(4.dp))
                SectionHeader(
                    title = "Archived",
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
            items(archived, key = { it.id }, contentType = { "standard_account" }) { acc ->
                StandardAccountCard(
                    account = acc,
                    symbol = sym,
                    hide = hide,
                    onClick = { onEditAccount(acc) },
                    onAdjust = null
                )
            }
        }
    }
}

@Composable
private fun HeroQuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    badgeCount: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val shape = RoundedCornerShape(13.dp)
    val contentAlpha = if (enabled) 1f else 0.45f

    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        color = colors.surfaceElevated,
        border = if (colors.isDark) BorderStroke(1.dp, colors.borderStrong) else BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint.copy(alpha = contentAlpha),
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badgeCount != null && badgeCount > 0) {
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                        .background(tint.copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$badgeCount",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = NumericFontFeatures
                        ),
                        color = legibleColorOnSurface(tint, colors.isDark)
                    )
                }
            }
        }
    }
}

@Composable
private fun SubtotalPill(
    amountMinor: Long,
    symbol: String,
    hide: Boolean,
    tint: Color
) {
    val colors = WawartsThemeTokens.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(WawartsRadius.Pill))
            .background(tint.copy(alpha = if (colors.isDark) 0.15f else 0.11f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = MoneyFormatter.format(amountMinor, symbol, hide, showDecimalsIfZero = false),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = NumericFontFeatures
            ),
            color = legibleColorOnSurface(tint, colors.isDark),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SubgroupHeader(
    title: String
) {
    val colors = WawartsThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colors.textTertiary
        )
    }
}

@Composable
private fun InstitutionSubtotalHeader(
    group: InstitutionSavingsGroup,
    symbol: String,
    hide: Boolean
) {
    val colors = WawartsThemeTokens.colors
    val formattedTotal = MoneyFormatter.format(group.totalBalanceMinor, symbol, hide, showDecimalsIfZero = false)
    val goalPct = group.totalGoalMinor?.takeIf { it > 0L }?.let { totalGoal ->
        ((group.totalBalanceMinor.toFloat() / totalGoal.toFloat()).coerceIn(0f, 1f) * 100).toInt()
    }

    Surface(
        shape = RoundedCornerShape(WawartsRadius.Control),
        color = colors.infoSoft,
        border = if (colors.isDark) BorderStroke(1.dp, colors.info.copy(alpha = 0.25f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalance,
                    contentDescription = null,
                    tint = colors.info,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "${group.institutionName} · $formattedTotal across ${group.pockets.size} pockets",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = NumericFontFeatures
                    ),
                    color = colors.info,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (goalPct != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$goalPct%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = NumericFontFeatures
                    ),
                    color = colors.info
                )
            }
        }
    }
}

@Composable
private fun CardQuickActionChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val contentTint = legibleColorOnSurface(tint, colors.isDark)
    val shape = RoundedCornerShape(WawartsRadius.Chip)
    Surface(
        shape = shape,
        color = tint.copy(alpha = if (colors.isDark) 0.14f else 0.10f),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentTint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun accountIcon(account: AccountWithBalance): ImageVector =
    if (account.iconKey.isNotBlank()) WawartsIcons.iconFor(account.iconKey)
    else WawartsIcons.forAccountType(account.type)

@Composable
private fun SavingsPocketCard(
    account: AccountWithBalance,
    symbol: String,
    hide: Boolean,
    onClick: () -> Unit,
    onDeposit: () -> Unit,
    onAdjust: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val rawTint = Color(account.colorHex)
    val legibleTint = legibleColorOnSurface(rawTint, colors.isDark)
    WawartsCard(
        onClick = onClick,
        cornerRadius = WawartsRadius.Card,
        padding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon = accountIcon(account), tint = legibleTint, size = 38.dp, iconSize = 19.dp)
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
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            TabularMoneyText(
                amountMinor = account.currentBalanceMinor,
                symbol = symbol,
                hide = hide,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        val goal = account.goalTargetMinor
        if (goal != null && goal > 0L) {
            val pct = (account.currentBalanceMinor.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Goal ${MoneyFormatter.format(goal, symbol, hide, false)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = NumericFontFeatures
                    ),
                    color = colors.textSecondary
                )
                Text(
                    text = "${(pct * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = NumericFontFeatures
                    ),
                    color = legibleTint
                )
            }
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(WawartsRadius.Pill))
                    .background(colors.surfaceElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(pct)
                        .height(5.dp)
                        .clip(RoundedCornerShape(WawartsRadius.Pill))
                        .background(rawTint)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CardQuickActionChip(
                icon = Icons.Rounded.Add,
                label = "Top up",
                tint = rawTint,
                onClick = onDeposit
            )
            Spacer(Modifier.width(8.dp))
            CardQuickActionChip(
                icon = Icons.Rounded.Tune,
                label = "Adjust",
                tint = colors.textSecondary,
                onClick = onAdjust
            )
        }
    }
}

@Composable
private fun StandardAccountCard(
    account: AccountWithBalance,
    symbol: String,
    hide: Boolean,
    onClick: () -> Unit,
    onAdjust: (() -> Unit)?
) {
    val colors = WawartsThemeTokens.colors
    val legibleTint = legibleColorOnSurface(Color(account.colorHex), colors.isDark)
    WawartsCard(
        onClick = onClick,
        cornerRadius = WawartsRadius.Card,
        padding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = accountIcon(account),
                tint = legibleTint,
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
                    if (!account.name.equals(account.type.label, ignoreCase = true)) {
                        add(account.type.label)
                    }
                    if (!account.includeInSpendable && !account.isArchived) add("Excluded")
                    if (account.isArchived) add("Archived")
                }.joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                TabularMoneyText(
                    amountMinor = account.currentBalanceMinor,
                    symbol = symbol,
                    hide = hide,
                    color = if (account.currentBalanceMinor < 0L) colors.negative else colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                if (onAdjust != null) {
                    Spacer(Modifier.height(6.dp))
                    CardQuickActionChip(
                        icon = Icons.Rounded.Tune,
                        label = "Adjust",
                        tint = colors.textSecondary,
                        onClick = onAdjust
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditCardAccountCard(
    account: AccountWithBalance,
    symbol: String,
    hide: Boolean,
    onClick: () -> Unit,
    onPayCard: () -> Unit,
    onAdjust: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    val legibleTint = legibleColorOnSurface(Color(account.colorHex), colors.isDark)
    val owed = if (account.currentBalanceMinor < 0L) abs(account.currentBalanceMinor) else 0L
    WawartsCard(
        onClick = onClick,
        cornerRadius = WawartsRadius.Card,
        padding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = accountIcon(account),
                tint = legibleTint,
                size = 38.dp,
                iconSize = 18.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (owed > 0L) "Statement balance owed" else "Paid off",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (owed > 0L) colors.negative else colors.positive
                )
            }
            Spacer(Modifier.width(8.dp))
            TabularMoneyText(
                amountMinor = owed,
                symbol = symbol,
                hide = hide,
                color = if (owed > 0L) colors.negative else colors.positive,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (owed > 0L) {
                CardQuickActionChip(
                    icon = Icons.Rounded.SwapHoriz,
                    label = "Pay card",
                    tint = colors.accent,
                    onClick = onPayCard
                )
                Spacer(Modifier.width(8.dp))
            }
            CardQuickActionChip(
                icon = Icons.Rounded.Tune,
                label = "Adjust",
                tint = colors.textSecondary,
                onClick = onAdjust
            )
        }
    }
}
