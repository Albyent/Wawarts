package app.dats.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dats.domain.AccountType
import app.dats.domain.AccountWithBalance
import app.dats.domain.CategoryItem
import app.dats.domain.CategoryKind
import app.dats.domain.CategorySpendSummary
import app.dats.domain.CounterpartyPayoffGroup
import app.dats.domain.LoanDirection
import app.dats.domain.LoanWithProgress
import app.dats.domain.TransactionItem
import app.dats.domain.TransactionType
import app.dats.ui.screens.AccountEditorSheet
import app.dats.ui.screens.ActivityScreen
import app.dats.ui.screens.BudgetEditorSheet
import app.dats.ui.screens.CategoryDrilldownSheet
import app.dats.ui.screens.CategoryEditorSheet
import app.dats.ui.screens.HomeScreen
import app.dats.ui.screens.LoanDetailSheet
import app.dats.ui.screens.LoanEditorSheet
import app.dats.ui.screens.LoanRepaymentSheet
import app.dats.ui.screens.LoansScreen
import app.dats.ui.screens.OnboardingScreen
import app.dats.ui.screens.PaydayPlanConfigSheet
import app.dats.ui.screens.RecordIncomeSheet
import app.dats.ui.screens.SettingsScreen
import app.dats.ui.screens.StatsScreen
import app.dats.ui.screens.TransactionEditorSheet
import app.dats.ui.screens.WalletsScreen
import app.dats.ui.theme.DatsTheme
import app.dats.ui.theme.DatsThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private enum class DatsTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    WALLETS("Wallets", Icons.Rounded.AccountBalanceWallet),
    LOANS("Loans", Icons.Rounded.Handshake),
    STATS("Stats", Icons.Rounded.BarChart),
    ACTIVITY("Activity", Icons.AutoMirrored.Rounded.ReceiptLong)
}

@Composable
fun DatsApp(viewModel: DatsViewModel) {
    val state by viewModel.uiState.collectAsState()
    val statusMsg by viewModel.statusMessage.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMsg) {
        if (statusMsg != null) {
            snackbarHostState.showSnackbar(statusMsg!!)
            viewModel.clearStatusMessage()
        }
    }

    // SAF Launchers for Backup & CSV
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.buildBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                    }
                    viewModel.showMessage("Backup exported")
                } catch (e: Exception) {
                    viewModel.showMessage("Export failed: ${e.message}")
                }
            }
        }
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val raw = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.orEmpty()
                    if (raw.isNotBlank()) {
                        viewModel.restoreBackupJson(raw) { _, _ -> }
                    }
                } catch (e: Exception) {
                    viewModel.showMessage("Restore failed: ${e.message}")
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val csv = viewModel.buildTransactionsCsv()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
                    }
                    viewModel.showMessage("CSV exported")
                } catch (e: Exception) {
                    viewModel.showMessage("CSV export failed: ${e.message}")
                }
            }
        }
    }

    DatsTheme(
        themeMode = state.settings.themeMode,
        accentPalette = state.settings.accentPalette
    ) {
        val colors = DatsThemeTokens.colors

        if (!state.isReady) {
            Box(Modifier.fillMaxSize().background(colors.canvas))
            return@DatsTheme
        }

        if (!state.settings.onboardingCompleted) {
            OnboardingScreen(
                onComplete = { code, sym, budget, income, payday, accounts ->
                    viewModel.completeOnboarding(code, sym, budget, income, payday, accounts)
                },
                onRestoreBackup = {
                    restoreJsonLauncher.launch(arrayOf("application/json", "*/*"))
                }
            )
            return@DatsTheme
        }

        var currentTab by remember { mutableStateOf(DatsTab.HOME) }
        var showSettings by remember { mutableStateOf(false) }

        // Sheet states
        var txSheetOpen by remember { mutableStateOf(false) }
        var txInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
        var txEditing by remember { mutableStateOf<TransactionItem?>(null) }
        var txPresetFrom by remember { mutableStateOf<Long?>(null) }
        var txPresetTo by remember { mutableStateOf<Long?>(null) }

        var accSheetOpen by remember { mutableStateOf(false) }
        var accEditing by remember { mutableStateOf<AccountWithBalance?>(null) }
        var accPresetType by remember { mutableStateOf<AccountType?>(null) }

        var loanSheetOpen by remember { mutableStateOf(false) }
        var loanDirection by remember { mutableStateOf(LoanDirection.BORROWED) }
        var loanEditing by remember { mutableStateOf<LoanWithProgress?>(null) }

        var loanDetailTarget by remember { mutableStateOf<LoanWithProgress?>(null) }
        var repayLoanTarget by remember { mutableStateOf<LoanWithProgress?>(null) }
        var repayGroupTarget by remember { mutableStateOf<CounterpartyPayoffGroup?>(null) }

        var showBudgetSheet by remember { mutableStateOf(false) }
        var showPaydayConfigSheet by remember { mutableStateOf(false) }
        var showRecordIncomeSheet by remember { mutableStateOf(false) }

        var catSheetOpen by remember { mutableStateOf(false) }
        var catEditing by remember { mutableStateOf<CategoryItem?>(null) }
        var catDefaultKind by remember { mutableStateOf(CategoryKind.EXPENSE) }

        var drilldownCategory by remember { mutableStateOf<CategorySpendSummary?>(null) }

        if (showSettings) {
            SettingsScreen(
                state = state,
                onBack = { showSettings = false },
                onSelectThemeMode = viewModel::updateThemeMode,
                onSelectAccentPalette = viewModel::updateAccentPalette,
                onSelectCurrency = viewModel::updateCurrency,
                onEditBudget = { showBudgetSheet = true },
                onConfigurePayday = { showPaydayConfigSheet = true },
                onAddCategory = { kind ->
                    catEditing = null
                    catDefaultKind = kind
                    catSheetOpen = true
                },
                onEditCategory = { cat ->
                    catEditing = cat
                    catDefaultKind = cat.kind
                    catSheetOpen = true
                },
                onExportJsonBackup = {
                    exportJsonLauncher.launch("wawarts-backup-${LocalDate.now()}.json")
                },
                onRestoreJsonBackup = {
                    restoreJsonLauncher.launch(arrayOf("application/json", "*/*"))
                },
                onExportCsv = {
                    exportCsvLauncher.launch("wawarts-transactions-${LocalDate.now()}.csv")
                }
            )
        } else {
            Scaffold(
                containerColor = colors.canvas,
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.textPrimary,
                            actionColor = colors.accent,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                },
                floatingActionButton = {
                    if (currentTab == DatsTab.HOME || currentTab == DatsTab.ACTIVITY) {
                        FloatingActionButton(
                            onClick = {
                                txEditing = null
                                txInitialType = TransactionType.EXPENSE
                                txPresetFrom = null
                                txPresetTo = null
                                txSheetOpen = true
                            },
                            shape = CircleShape,
                            containerColor = colors.accent,
                            contentColor = colors.accentOn,
                            elevation = FloatingActionButtonDefaults.elevation(
                                defaultElevation = 2.dp,
                                pressedElevation = 4.dp
                            )
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add transaction")
                        }
                    }
                },
                bottomBar = {
                    DatsBottomNavBar(
                        current = currentTab,
                        onSelect = { currentTab = it }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                        .statusBarsPadding()
                ) {
                    Crossfade(
                        targetState = currentTab,
                        animationSpec = tween(180),
                        label = "tabCrossfade"
                    ) { tab ->
                        when (tab) {
                            DatsTab.HOME -> HomeScreen(
                                state = state,
                                onToggleHideBalances = viewModel::toggleHideBalances,
                                onOpenSettings = { showSettings = true },
                                onEditBudget = { showBudgetSheet = true },
                                onQuickAddTransaction = { type ->
                                    txEditing = null
                                    txInitialType = type
                                    txPresetFrom = null
                                    txPresetTo = null
                                    txSheetOpen = true
                                },
                                onQuickAddLoan = {
                                    loanEditing = null
                                    loanDirection = LoanDirection.BORROWED
                                    loanSheetOpen = true
                                },
                                onOpenWallets = { currentTab = DatsTab.WALLETS },
                                onOpenLoans = { currentTab = DatsTab.LOANS },
                                onOpenActivity = { currentTab = DatsTab.ACTIVITY },
                                onOpenStats = { currentTab = DatsTab.STATS },
                                onSelectCategory = { drilldownCategory = it },
                                onEditTransaction = { tx ->
                                    txEditing = tx
                                    txInitialType = tx.type
                                    txPresetFrom = null
                                    txPresetTo = null
                                    txSheetOpen = true
                                }
                            )

                            DatsTab.WALLETS -> WalletsScreen(
                                state = state,
                                onAddAccount = { type ->
                                    accEditing = null
                                    accPresetType = type
                                    accSheetOpen = true
                                },
                                onEditAccount = { acc ->
                                    accEditing = acc
                                    accPresetType = acc.type
                                    accSheetOpen = true
                                },
                                onTransfer = { fromId, toId ->
                                    txEditing = null
                                    txInitialType = TransactionType.TRANSFER
                                    txPresetFrom = fromId
                                    txPresetTo = toId
                                    txSheetOpen = true
                                }
                            )

                            DatsTab.LOANS -> LoansScreen(
                                state = state,
                                onAddLoan = { dir ->
                                    loanEditing = null
                                    loanDirection = dir
                                    loanSheetOpen = true
                                },
                                onOpenLoanDetail = { loanDetailTarget = it },
                                onPaySingleLoan = { repayLoanTarget = it },
                                onPayCounterpartyGroup = { repayGroupTarget = it },
                                onToggleLoanInStipend = { loanId, included ->
                                    viewModel.toggleLoanStipendInclusion(loanId, included)
                                },
                                onConfigureStipend = { showPaydayConfigSheet = true },
                                onRecordStipendReceived = { showRecordIncomeSheet = true }
                            )

                            DatsTab.STATS -> StatsScreen(
                                state = state,
                                onSelectRange = viewModel::setStatsRange,
                                onSelectCategory = { drilldownCategory = it }
                            )

                            DatsTab.ACTIVITY -> ActivityScreen(
                                state = state,
                                onEditTransaction = { tx ->
                                    txEditing = tx
                                    txInitialType = tx.type
                                    txPresetFrom = null
                                    txPresetTo = null
                                    txSheetOpen = true
                                },
                                onAddTransaction = {
                                    txEditing = null
                                    txInitialType = TransactionType.EXPENSE
                                    txPresetFrom = null
                                    txPresetTo = null
                                    txSheetOpen = true
                                }
                            )
                        }
                    }
                }
            }
        }

        // Modal Sheets
        if (txSheetOpen) {
            TransactionEditorSheet(
                initialType = txInitialType,
                editing = txEditing,
                presetFromAccountId = txPresetFrom,
                presetToAccountId = txPresetTo,
                accounts = state.accounts,
                categories = state.categories,
                currencySymbol = state.settings.currencySymbol,
                onDismiss = { txSheetOpen = false },
                onSave = viewModel::saveTransaction,
                onDelete = viewModel::deleteTransaction
            )
        }

        if (accSheetOpen) {
            AccountEditorSheet(
                editing = accEditing,
                presetType = accPresetType,
                currencySymbol = state.settings.currencySymbol,
                onDismiss = { accSheetOpen = false },
                onSave = viewModel::saveAccount,
                onToggleArchive = viewModel::toggleArchiveAccount,
                onDelete = viewModel::deleteAccount
            )
        }

        if (loanSheetOpen) {
            LoanEditorSheet(
                initialDirection = loanDirection,
                editing = loanEditing,
                accounts = state.accounts,
                currencySymbol = state.settings.currencySymbol,
                onDismiss = { loanSheetOpen = false },
                onAdd = viewModel::addLoan,
                onUpdate = viewModel::updateLoanDetails
            )
        }

        if (repayLoanTarget != null || repayGroupTarget != null) {
            LoanRepaymentSheet(
                loan = repayLoanTarget,
                group = repayGroupTarget,
                accounts = state.accounts,
                currencySymbol = state.settings.currencySymbol,
                onDismiss = {
                    repayLoanTarget = null
                    repayGroupTarget = null
                },
                onConfirmSingle = viewModel::recordLoanPayment,
                onConfirmGroup = viewModel::payCounterpartyGroup
            )
        }

        loanDetailTarget?.let { target ->
            val fresh = state.loans.firstOrNull { it.id == target.id } ?: target
            LoanDetailSheet(
                loan = fresh,
                currencySymbol = state.settings.currencySymbol,
                hideBalances = state.settings.hideBalances,
                onDismiss = { loanDetailTarget = null },
                onRecordPayment = { repayLoanTarget = fresh },
                onEdit = {
                    loanEditing = fresh
                    loanDirection = fresh.direction
                    loanSheetOpen = true
                },
                onDelete = { viewModel.deleteLoan(fresh.id) }
            )
        }

        if (showBudgetSheet) {
            BudgetEditorSheet(
                currentBudgetMinor = state.settings.monthlyBudgetMinor,
                currencySymbol = state.settings.currencySymbol,
                onDismiss = { showBudgetSheet = false },
                onSave = viewModel::updateMonthlyBudget
            )
        }

        if (showPaydayConfigSheet) {
            PaydayPlanConfigSheet(
                settings = state.settings,
                onDismiss = { showPaydayConfigSheet = false },
                onSave = viewModel::updateStipendConfig
            )
        }

        if (showRecordIncomeSheet) {
            RecordIncomeSheet(
                defaultAmountMinor = state.settings.stipendAmountMinor,
                accounts = state.accounts,
                currencySymbol = state.settings.currencySymbol,
                onDismiss = { showRecordIncomeSheet = false },
                onConfirm = viewModel::recordStipendReceived
            )
        }

        if (catSheetOpen) {
            CategoryEditorSheet(
                editing = catEditing,
                defaultKind = catDefaultKind,
                currencySymbol = state.settings.currencySymbol,
                onDismiss = { catSheetOpen = false },
                onSave = viewModel::saveCategory,
                onDelete = viewModel::deleteCategory
            )
        }

        drilldownCategory?.let { cat ->
            CategoryDrilldownSheet(
                category = cat,
                transactions = state.transactions,
                currencySymbol = state.settings.currencySymbol,
                hideBalances = state.settings.hideBalances,
                onDismiss = { drilldownCategory = null },
                onEditTransaction = { tx ->
                    txEditing = tx
                    txInitialType = tx.type
                    txSheetOpen = true
                }
            )
        }
    }
}

@Composable
private fun DatsBottomNavBar(
    current: DatsTab,
    onSelect: (DatsTab) -> Unit
) {
    val colors = DatsThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceCard)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.border)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DatsTab.entries.forEach { tab ->
                val selected = tab == current
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.accentSoft else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) colors.accent else colors.textTertiary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) colors.textPrimary else colors.textTertiary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
