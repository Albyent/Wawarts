package app.dats.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.dats.domain.AccentPalette
import app.dats.domain.CategoryItem
import app.dats.domain.CategoryKind
import app.dats.domain.MoneyFormatter
import app.dats.domain.SupportedCurrencies
import app.dats.domain.ThemeMode
import app.dats.ui.DatsUiState
import app.dats.ui.components.DatsCard
import app.dats.ui.components.DatsIcons
import app.dats.ui.components.IconBadge
import app.dats.ui.components.SectionHeader
import app.dats.ui.components.SegmentedPillBar
import app.dats.ui.theme.DatsThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: DatsUiState,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentPalette: (AccentPalette) -> Unit,
    onSelectCurrency: (String, String) -> Unit,
    onEditBudget: () -> Unit,
    onConfigurePayday: () -> Unit,
    onAddCategory: (CategoryKind) -> Unit,
    onEditCategory: (CategoryItem) -> Unit,
    onExportJsonBackup: () -> Unit,
    onRestoreJsonBackup: () -> Unit,
    onExportCsv: () -> Unit
) {
    val colors = DatsThemeTokens.colors
    val settings = state.settings
    val sym = settings.currencySymbol
    val hide = settings.hideBalances

    val expenseCats = state.categories.filter { !it.isArchived && it.kind == CategoryKind.EXPENSE }
    val incomeCats = state.categories.filter { !it.isArchived && it.kind == CategoryKind.INCOME }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Appearance
            item { SectionHeader(title = "Appearance") }
            item {
                DatsCard(padding = PaddingValues(16.dp)) {
                    Text("Theme", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    SegmentedPillBar(
                        options = ThemeMode.entries.map { it.label },
                        selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
                        onSelect = { onSelectThemeMode(ThemeMode.entries[it]) }
                    )

                    Spacer(Modifier.height(18.dp))
                    Text("Accent Color", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AccentPalette.entries.forEach { pal ->
                            val selected = pal == settings.accentPalette
                            val swatch = Color(if (colors.isDark) pal.darkPrimaryHex else pal.lightPrimaryHex)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectAccentPalette(pal) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .then(
                                            if (selected) Modifier.border(2.dp, colors.textPrimary, CircleShape)
                                            else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = if (colors.isDark) Color(0xFF0A0D12) else Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = pal.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) colors.textPrimary else colors.textTertiary
                                )
                            }
                        }
                    }
                }
            }

            // Currency & Targets
            item { SectionHeader(title = "Budget & Currency") }
            item {
                DatsCard(padding = PaddingValues(16.dp)) {
                    Text("Currency", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SupportedCurrencies.forEach { curr ->
                            val selected = curr.code == settings.currencyCode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) colors.accentSoft else colors.surfaceElevated,
                                border = BorderStroke(1.dp, if (selected) colors.accent else colors.border),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectCurrency(curr.code, curr.symbol) }
                            ) {
                                Text(
                                    text = "${curr.symbol} ${curr.code}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) colors.accent else colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border))
                    Spacer(Modifier.height(6.dp))

                    SettingsValueRow(
                        title = "Monthly Spending Budget",
                        value = if (settings.monthlyBudgetMinor > 0L) {
                            MoneyFormatter.format(settings.monthlyBudgetMinor, sym, hide, false)
                        } else "Not set",
                        onClick = onEditBudget
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    SettingsValueRow(
                        title = "Monthly Income & Payoff Plan",
                        value = if (settings.stipendAmountMinor > 0L) {
                            "${MoneyFormatter.format(settings.stipendAmountMinor, sym, hide, false)} · Day ${settings.stipendDayOfMonth}"
                        } else "Not set",
                        onClick = onConfigurePayday
                    )
                }
            }

            // Categories & Limits
            item {
                SectionHeader(
                    title = "Expense Categories & Limits",
                    actionLabel = "+ Add",
                    onActionClick = { onAddCategory(CategoryKind.EXPENSE) }
                )
            }
            item {
                DatsCard(padding = PaddingValues(vertical = 6.dp, horizontal = 14.dp)) {
                    expenseCats.forEachIndexed { idx, cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onEditCategory(cat) }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = DatsIcons.byKey(cat.iconKey),
                                tint = Color(cat.colorHex),
                                size = 32.dp,
                                iconSize = 16.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = cat.monthlyLimitMinor?.let {
                                    "Limit ${MoneyFormatter.format(it, sym, hide, false)}"
                                } ?: "No limit",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cat.monthlyLimitMinor != null) colors.accent else colors.textTertiary
                            )
                        }
                        if (idx < expenseCats.lastIndex) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Income Categories",
                    actionLabel = "+ Add",
                    onActionClick = { onAddCategory(CategoryKind.INCOME) }
                )
            }
            item {
                DatsCard(padding = PaddingValues(vertical = 6.dp, horizontal = 14.dp)) {
                    incomeCats.forEachIndexed { idx, cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onEditCategory(cat) }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = DatsIcons.byKey(cat.iconKey),
                                tint = Color(cat.colorHex),
                                size = 32.dp,
                                iconSize = 16.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (idx < incomeCats.lastIndex) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                        }
                    }
                }
            }

            // Data, Backup & Export
            item { SectionHeader(title = "Backup & Export") }
            item {
                DatsCard(padding = PaddingValues(vertical = 6.dp, horizontal = 14.dp)) {
                    SettingsActionRow(
                        icon = Icons.Rounded.Download,
                        title = "Export Full JSON Backup",
                        subtitle = "Saves all wallets, transactions, loans & settings",
                        tint = colors.accent,
                        onClick = onExportJsonBackup
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    SettingsActionRow(
                        icon = Icons.Rounded.UploadFile,
                        title = "Restore JSON Backup",
                        subtitle = "Replaces current ledger from a Wawarts backup file",
                        tint = colors.info,
                        onClick = onRestoreJsonBackup
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    SettingsActionRow(
                        icon = Icons.Rounded.TableChart,
                        title = "Export Transactions CSV",
                        subtitle = "Spreadsheet-ready ledger for Excel or Google Sheets",
                        tint = colors.positive,
                        onClick = onExportCsv
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsValueRow(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    val colors = DatsThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = colors.accent)
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = DatsThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = tint, size = 36.dp, iconSize = 18.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
        }
    }
}
