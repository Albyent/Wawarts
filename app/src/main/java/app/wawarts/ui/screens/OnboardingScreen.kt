package app.wawarts.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.data.db.AccountEntity
import app.wawarts.domain.AccountType
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.SupportedCurrencies
import app.wawarts.ui.components.EmptyStateCard
import app.wawarts.ui.components.TabularMoneyText
import app.wawarts.ui.components.WawartsBrandMark
import app.wawarts.ui.components.WawartsCard
import app.wawarts.ui.components.WawartsIcons
import app.wawarts.ui.components.wawartsInputColors
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens
import app.wawarts.ui.theme.legibleColorOnSurface

private data class OnboardingAccountDraft(
    val localId: Long,
    val name: String,
    val type: AccountType,
    val institution: String,
    val initialBalanceMinor: Long,
    val goalTargetMinor: Long?,
    val colorHex: Long,
    val iconKey: String,
    val includeInSpendable: Boolean
) {
    fun toAccountWithBalance(): AccountWithBalance = AccountWithBalance(
        id = localId,
        name = name,
        type = type,
        institution = institution,
        initialBalanceMinor = initialBalanceMinor,
        currentBalanceMinor = initialBalanceMinor,
        goalTargetMinor = goalTargetMinor,
        colorHex = colorHex,
        iconKey = iconKey,
        includeInSpendable = includeInSpendable,
        isArchived = false,
        sortOrder = 0
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onComplete: (
        currencyCode: String,
        currencySymbol: String,
        monthlyBudgetMinor: Long,
        stipendAmountMinor: Long,
        stipendDay: Int,
        starterAccounts: List<AccountEntity>
    ) -> Unit,
    onRestoreBackup: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    var step by remember { mutableIntStateOf(0) }
    var finishing by remember { mutableStateOf(false) }
    var selectedCurrency by remember { mutableStateOf(SupportedCurrencies.first()) }
    var budgetText by remember { mutableStateOf("") }
    var stipendText by remember { mutableStateOf("") }
    var stipendDayText by remember { mutableStateOf("1") }

    BackHandler(enabled = step == 1) {
        step = 0
    }

    var nextDraftId by remember { mutableLongStateOf(2L) }
    val draftAccounts = remember {
        mutableStateListOf(
            OnboardingAccountDraft(
                localId = 1L,
                name = "Cash",
                type = AccountType.CASH,
                institution = "",
                initialBalanceMinor = 0L,
                goalTargetMinor = null,
                colorHex = 0xFF22C55E,
                iconKey = "cash",
                includeInSpendable = true
            )
        )
    }
    var accountSheetOpen by remember { mutableStateOf(false) }
    var editingDraft by remember { mutableStateOf<OnboardingAccountDraft?>(null) }
    var presetSheetType by remember { mutableStateOf<AccountType?>(null) }

    val scrollState = rememberScrollState()
    LaunchedEffect(step) {
        scrollState.scrollTo(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 22.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WawartsBrandMark(size = 28.dp)
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "WAWARTS",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    ),
                    color = colors.textPrimary
                )
            }
            TextButton(onClick = onRestoreBackup) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Restore backup",
                    color = colors.accent,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Step indicator
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(2) { idx ->
                Box(
                    modifier = Modifier
                        .height(4.dp)
                        .width(if (idx == step) 28.dp else 12.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (idx == step) colors.accent else colors.borderStrong)
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
        ) {
            if (step == 0) {
                Text(
                    text = "Know what's left,\nevery single day.",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Track wallets, savings pockets, expenses, and loan payoff plans — completely offline on your phone.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary
                )

                Spacer(Modifier.height(26.dp))

                Text(
                    text = "Currency",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SupportedCurrencies.forEach { curr ->
                        val isSel = curr.code == selectedCurrency.code
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSel) colors.accentSoft else colors.surfaceCard,
                            border = BorderStroke(1.dp, if (isSel) colors.accent else colors.border),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedCurrency = curr }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${curr.symbol} ${curr.code}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isSel) colors.accent else colors.textPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                WawartsCard {
                    Text(
                        text = "Monthly Targets (optional)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Set your monthly spending cap and expected monthly income (stipend, salary, or allowance) so Wawarts can organize loan payoffs automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(14.dp))

                    OutlinedTextField(
                        value = stipendText,
                        onValueChange = { stipendText = it },
                        label = { Text("Expected Monthly Income (${selectedCurrency.symbol})") },
                        placeholder = { Text("e.g. 10000") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WawartsRadius.Control),
                        colors = wawartsInputColors()
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = budgetText,
                            onValueChange = { budgetText = it },
                            label = { Text("Spending Budget (${selectedCurrency.symbol})") },
                            placeholder = { Text("Optional") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1.5f),
                            shape = RoundedCornerShape(WawartsRadius.Control),
                            colors = wawartsInputColors()
                        )
                        OutlinedTextField(
                            value = stipendDayText,
                            onValueChange = { stipendDayText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Payday (1–28)") },
                            placeholder = { Text("1-28") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(WawartsRadius.Control),
                            colors = wawartsInputColors()
                        )
                    }
                }
            } else {
                Text(
                    text = "Set up your wallets\n& savings",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Add the wallets, banks, and savings pockets you actually use — or start with Cash and add more anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            editingDraft = null
                            presetSheetType = AccountType.EWALLET
                            accountSheetOpen = true
                        },
                        shape = RoundedCornerShape(WawartsRadius.Button),
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.accentSoft,
                            contentColor = legibleColorOnSurface(colors.accent, colors.isDark)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Add Wallet",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            editingDraft = null
                            presetSheetType = AccountType.SAVINGS
                            accountSheetOpen = true
                        },
                        shape = RoundedCornerShape(WawartsRadius.Button),
                        border = BorderStroke(1.dp, colors.info.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.infoSoft,
                            contentColor = legibleColorOnSurface(colors.info, colors.isDark)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Savings,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Add Savings",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                if (draftAccounts.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "No wallets added yet",
                        subtitle = "Tap Add Wallet or Add Savings above to create your first account."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        draftAccounts.forEach { draft ->
                            val tint = Color(draft.colorHex)
                            val subtitle = buildString {
                                if (draft.institution.isNotBlank() && !draft.institution.equals(draft.name, ignoreCase = true)) {
                                    append(draft.institution)
                                    append(" · ")
                                }
                                append(
                                    when {
                                        draft.type == AccountType.SAVINGS -> "Savings · Protected"
                                        draft.name.equals(draft.type.label, ignoreCase = true) -> "Bills & coins on hand"
                                        else -> draft.type.label
                                    }
                                )
                            }
                            WawartsCard(
                                onClick = {
                                    editingDraft = draft
                                    presetSheetType = draft.type
                                    accountSheetOpen = true
                                },
                                padding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(tint.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = WawartsIcons.byKey(draft.iconKey),
                                            contentDescription = null,
                                            tint = legibleColorOnSurface(tint, colors.isDark),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = draft.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        TabularMoneyText(
                                            amountMinor = draft.initialBalanceMinor,
                                            symbol = selectedCurrency.symbol,
                                            hide = false,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (draft.initialBalanceMinor < 0L) colors.negative else colors.textPrimary,
                                            showDecimalsIfZero = false
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = null,
                                                tint = colors.textTertiary,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = "Edit",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textTertiary
                                            )
                                        }
                                    }
                                    if (draftAccounts.size > 1) {
                                        Spacer(Modifier.width(2.dp))
                                        IconButton(
                                            onClick = { draftAccounts.removeAll { it.localId == draft.localId } },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove ${draft.name}",
                                                tint = colors.textTertiary,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (step == 1) {
                OutlinedButton(
                    onClick = { step = 0 },
                    enabled = !finishing,
                    shape = RoundedCornerShape(WawartsRadius.Button),
                    border = BorderStroke(1.dp, colors.borderStrong),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text(
                        text = "Back",
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Button(
                onClick = {
                    if (step == 0) {
                        step = 1
                    } else {
                        if (finishing || draftAccounts.isEmpty()) return@Button
                        finishing = true
                        val budgetMinor = MoneyFormatter.parseToMinor(budgetText) ?: 0L
                        val stipendMinor = MoneyFormatter.parseToMinor(stipendText) ?: 0L
                        val stipendDay = stipendDayText.toIntOrNull()?.coerceIn(1, 28) ?: 1
                        val chosen = draftAccounts.mapIndexed { idx, draft ->
                            AccountEntity(
                                name = draft.name,
                                type = draft.type.name,
                                institution = draft.institution,
                                initialBalanceMinor = draft.initialBalanceMinor,
                                goalTargetMinor = draft.goalTargetMinor,
                                colorHex = draft.colorHex,
                                iconKey = draft.iconKey,
                                includeInSpendable = draft.includeInSpendable,
                                sortOrder = idx
                            )
                        }
                        onComplete(
                            selectedCurrency.code,
                            selectedCurrency.symbol,
                            budgetMinor,
                            stipendMinor,
                            stipendDay,
                            chosen
                        )
                    }
                },
                enabled = !finishing && (step == 0 || draftAccounts.isNotEmpty()),
                shape = RoundedCornerShape(WawartsRadius.Button),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentOn
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Text(
                    text = if (step == 0) "Continue" else "Start Tracking",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (accountSheetOpen) {
        AccountEditorSheet(
            editing = editingDraft?.toAccountWithBalance(),
            presetType = presetSheetType,
            currencySymbol = selectedCurrency.symbol,
            onDismiss = {
                accountSheetOpen = false
                editingDraft = null
            },
            onSave = { id, name, type, institution, initialBalanceMinor, goalTargetMinor, colorHex, iconKey, includeInSpendable ->
                val trimmedName = name.trim()
                val trimmedInst = institution.trim()
                if (id != 0L) {
                    val idx = draftAccounts.indexOfFirst { it.localId == id }
                    if (idx >= 0) {
                        draftAccounts[idx] = OnboardingAccountDraft(
                            localId = id,
                            name = trimmedName,
                            type = type,
                            institution = trimmedInst,
                            initialBalanceMinor = initialBalanceMinor,
                            goalTargetMinor = goalTargetMinor,
                            colorHex = colorHex,
                            iconKey = iconKey,
                            includeInSpendable = includeInSpendable
                        )
                    }
                } else {
                    val assignedId = nextDraftId++
                    draftAccounts.add(
                        OnboardingAccountDraft(
                            localId = assignedId,
                            name = trimmedName,
                            type = type,
                            institution = trimmedInst,
                            initialBalanceMinor = initialBalanceMinor,
                            goalTargetMinor = goalTargetMinor,
                            colorHex = colorHex,
                            iconKey = iconKey,
                            includeInSpendable = includeInSpendable
                        )
                    )
                }
            },
            onToggleArchive = null,
            onDelete = if (editingDraft != null && draftAccounts.size > 1) {
                { id ->
                    draftAccounts.removeAll { it.localId == id }
                }
            } else {
                null
            }
        )
    }
}

@Composable
fun wawartsTextFieldColors() = wawartsInputColors()
