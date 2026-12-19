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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateMapOf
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
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.SupportedCurrencies
import app.wawarts.ui.components.WawartsBrandMark
import app.wawarts.ui.components.WawartsCard
import app.wawarts.ui.components.WawartsIcons
import app.wawarts.ui.components.wawartsInputColors
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens

private data class StarterAccountPreset(
    val key: String,
    val name: String,
    val type: AccountType,
    val institution: String,
    val colorHex: Long,
    val iconKey: String
)

private val StarterPresets = listOf(
    StarterAccountPreset("cash", "Cash", AccountType.CASH, "", 0xFF22C55E, "cash"),
    StarterAccountPreset("gcash", "GCash", AccountType.EWALLET, "GCash", 0xFF38BDF8, "ewallet"),
    StarterAccountPreset("maya", "Maya", AccountType.EWALLET, "Maya", 0xFF2DD4A8, "ewallet"),
    StarterAccountPreset("gotyme_main", "GoTyme Main", AccountType.BANK, "GoTyme", 0xFF06B6D4, "bank"),
    StarterAccountPreset("gotyme_save1", "GoTyme Savings 1", AccountType.SAVINGS, "GoTyme", 0xFF38BDF8, "savings"),
    StarterAccountPreset("gotyme_save2", "GoTyme Savings 2", AccountType.SAVINGS, "GoTyme", 0xFF818CF8, "savings"),
    StarterAccountPreset("bpi", "BPI", AccountType.BANK, "BPI", 0xFFEF4444, "bank"),
    StarterAccountPreset("seabank", "SeaBank", AccountType.BANK, "SeaBank", 0xFFF97316, "bank")
)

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

    val selectedKeys = remember {
        mutableStateMapOf(
            "cash" to true,
            "gcash" to true,
            "gotyme_main" to true,
            "gotyme_save1" to true,
            "gotyme_save2" to true
        )
    }
    val openingBalances = remember { mutableStateMapOf<String, String>() }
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
                    text = "Pick your wallets\n& savings pockets",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Tap the ones you use and optionally enter current balances. You can add or rename anything later.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(18.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StarterPresets.forEach { preset ->
                        val checked = selectedKeys[preset.key] == true
                        WawartsCard(
                            onClick = { selectedKeys[preset.key] = !checked },
                            borderColor = if (checked) colors.accent.copy(alpha = 0.7f) else colors.border,
                            padding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(preset.colorHex).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = WawartsIcons.byKey(preset.iconKey),
                                        contentDescription = null,
                                        tint = Color(preset.colorHex),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    val presetSubtitle = when {
                                        preset.type == AccountType.SAVINGS -> "Savings Pocket · Protected"
                                        preset.name.equals(preset.type.label, ignoreCase = true) -> "Bills & coins on hand"
                                        else -> preset.type.label
                                    }
                                    Text(
                                        text = presetSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (checked) colors.accent else colors.surfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (checked) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = colors.accentOn,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            if (checked) {
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = openingBalances[preset.key].orEmpty(),
                                    onValueChange = { openingBalances[preset.key] = it },
                                    label = { Text("Starting balance (${selectedCurrency.symbol})") },
                                    placeholder = { Text("0.00") },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = NumericFontFeatures),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(WawartsRadius.Chip),
                                    colors = wawartsInputColors()
                                )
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
                        if (finishing) return@Button
                        finishing = true
                        val budgetMinor = MoneyFormatter.parseToMinor(budgetText) ?: 0L
                        val stipendMinor = MoneyFormatter.parseToMinor(stipendText) ?: 0L
                        val stipendDay = stipendDayText.toIntOrNull()?.coerceIn(1, 28) ?: 1
                        val chosen = StarterPresets.filter { selectedKeys[it.key] == true }
                            .mapIndexed { idx, preset ->
                                AccountEntity(
                                    name = preset.name,
                                    type = preset.type.name,
                                    institution = preset.institution,
                                    initialBalanceMinor = MoneyFormatter.parseToMinor(openingBalances[preset.key].orEmpty()) ?: 0L,
                                    colorHex = preset.colorHex,
                                    iconKey = preset.iconKey,
                                    includeInSpendable = preset.type.defaultSpendable,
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
                enabled = !finishing,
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
}

@Composable
fun wawartsTextFieldColors() = wawartsInputColors()
