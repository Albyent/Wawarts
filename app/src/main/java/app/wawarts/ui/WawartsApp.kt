package app.wawarts.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.AccountType
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.CategoryItem
import app.wawarts.domain.CategoryKind
import app.wawarts.domain.CategorySpendSummary
import app.wawarts.domain.CounterpartyPayoffGroup
import app.wawarts.domain.CycleViewMode
import app.wawarts.domain.LoanDirection
import app.wawarts.domain.LoanWithProgress
import app.wawarts.domain.PaydayChecklistItem
import app.wawarts.domain.TransactionItem
import app.wawarts.domain.TransactionType
import app.wawarts.ui.components.AppLockGate
import app.wawarts.ui.screens.AccountEditorSheet
import app.wawarts.ui.screens.ActivityScreen
import app.wawarts.ui.screens.AdjustBalanceSheet
import app.wawarts.ui.screens.BudgetEditorSheet
import app.wawarts.ui.screens.CategoryDrilldownSheet
import app.wawarts.ui.screens.CategoryEditorSheet
import app.wawarts.ui.screens.ChecklistCheckOffSheet
import app.wawarts.ui.screens.HomeScreen
import app.wawarts.ui.screens.LoanDetailSheet
import app.wawarts.ui.screens.LoanEditorSheet
import app.wawarts.ui.screens.LoanRepaymentSheet
import app.wawarts.ui.screens.LoansScreen
import app.wawarts.ui.screens.OnboardingScreen
import app.wawarts.ui.screens.PaydayPlanConfigSheet
import app.wawarts.ui.screens.RecurringBillsScreen
import app.wawarts.ui.screens.SettingsScreen
import app.wawarts.ui.screens.StartPaydayFlowSheet
import app.wawarts.ui.screens.StatsScreen
import app.wawarts.ui.screens.TransactionEditorSheet
import app.wawarts.ui.screens.WalletsScreen
import app.wawarts.ui.theme.WawartsTheme
import app.wawarts.ui.theme.WawartsThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private enum class WawartsTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    LOANS("Loans", Icons.Rounded.Handshake),
    WALLETS("Wallets", Icons.Rounded.AccountBalanceWallet),
    STATS("Stats", Icons.Rounded.BarChart)
}

private sealed interface OverlayRoute {
    data object None : OverlayRoute
    data object Settings : OverlayRoute
    data object RecurringBills : OverlayRoute
    data class Activity(
        val accountId: Long? = null,
        val categoryId: Long? = null
    ) : OverlayRoute
}

@Composable
fun WawartsApp(viewModel: WawartsViewModel) {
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

    WawartsTheme(
        themeMode = state.settings.themeMode,
        accentPalette = state.settings.accentPalette
    ) {
        val colors = WawartsThemeTokens.colors

        if (!state.isReady) {
            Box(Modifier.fillMaxSize().background(colors.canvas))
            return@WawartsTheme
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
            return@WawartsTheme
        }

        // Strictly optional App Lock Gate (no-op when appLockEnabled == false)
        AppLockGate(enabled = state.settings.appLockEnabled) {
            var currentTab by remember { mutableStateOf(WawartsTab.HOME) }
            var overlayRoute by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }

            var txSheetOpen by remember { mutableStateOf(false) }
            var txInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
            var txEditing by remember { mutableStateOf<TransactionItem?>(null) }
            var txPresetFrom by remember { mutableStateOf<Long?>(null) }
            var txPresetTo by remember { mutableStateOf<Long?>(null) }

            var accSheetOpen by remember { mutableStateOf(false) }
            var accEditing by remember { mutableStateOf<AccountWithBalance?>(null) }
            var accPresetType by remember { mutableStateOf<AccountType?>(null) }
            var adjustBalanceTarget by remember { mutableStateOf<AccountWithBalance?>(null) }

            var loanSheetOpen by remember { mutableStateOf(false) }
            var loanDirection by remember { mutableStateOf(LoanDirection.BORROWED) }
            var loanEditing by remember { mutableStateOf<LoanWithProgress?>(null) }

            var loanDetailTarget by remember { mutableStateOf<LoanWithProgress?>(null) }
            var repayLoanTarget by remember { mutableStateOf<LoanWithProgress?>(null) }
            var repayGroupTarget by remember { mutableStateOf<CounterpartyPayoffGroup?>(null) }

            var showBudgetSheet by remember { mutableStateOf(false) }
            var showPaydayConfigSheet by remember { mutableStateOf(false) }
            var showStartPaydaySheet by remember { mutableStateOf(false) }
            var checkOffItemTarget by remember { mutableStateOf<PaydayChecklistItem?>(null) }

            var catSheetOpen by remember { mutableStateOf(false) }
            var catEditing by remember { mutableStateOf<CategoryItem?>(null) }
            var catDefaultKind by remember { mutableStateOf(CategoryKind.EXPENSE) }

            var drilldownCategory by remember { mutableStateOf<CategorySpendSummary?>(null) }

            BackHandler(enabled = overlayRoute != OverlayRoute.None) {
                overlayRoute = OverlayRoute.None
            }

            fun openQuickAdd(
                type: TransactionType = TransactionType.EXPENSE,
                editing: TransactionItem? = null,
                fromId: Long? = null,
                toId: Long? = null
            ) {
                txEditing = editing
                txInitialType = type
                txPresetFrom = fromId
                txPresetTo = toId
                txSheetOpen = true
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvas)
            ) {
                when (val route = overlayRoute) {
                    OverlayRoute.Settings -> {
                        SettingsScreen(
                            state = state,
                            onBack = { overlayRoute = OverlayRoute.None },
                            onSelectThemeMode = viewModel::updateThemeMode,
                            onSelectAccentPalette = viewModel::updateAccentPalette,
                            onSelectCurrency = viewModel::updateCurrency,
                            onEditBudget = { showBudgetSheet = true },
                            onConfigurePayday = { showPaydayConfigSheet = true },
                            onTogglePaydayChecklist = viewModel::updatePaydayChecklistEnabled,
                            onOpenRecurringBills = { overlayRoute = OverlayRoute.RecurringBills },
                            onToggleAppLock = viewModel::updateAppLockEnabled,
                            onToggleRecentsBlur = viewModel::updateRecentsPrivacyBlur,
                            onUpdateReminders = { enabled, days -> viewModel.updateRemindersConfig(enabled, days) },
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
                    }

                    OverlayRoute.RecurringBills -> {
                        RecurringBillsScreen(
                            state = state,
                            onBack = { overlayRoute = OverlayRoute.None },
                            onSaveBill = viewModel::saveRecurringBill,
                            onMarkPaid = viewModel::markRecurringBillPaid,
                            onDeleteBill = viewModel::deleteRecurringBill
                        )
                    }

                    is OverlayRoute.Activity -> {
                        ActivityScreen(
                            state = state,
                            initialAccountFilterId = route.accountId,
                            initialCategoryFilterId = route.categoryId,
                            onBack = { overlayRoute = OverlayRoute.None },
                            onEditAccount = { acc ->
                                accEditing = acc
                                accPresetType = acc.type
                                accSheetOpen = true
                            },
                            onEditTransaction = { tx -> openQuickAdd(type = tx.type, editing = tx) },
                            onAddTransaction = { openQuickAdd(TransactionType.EXPENSE) }
                        )
                    }

                    OverlayRoute.None -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                        ) {
                            Crossfade(
                                targetState = currentTab,
                                animationSpec = tween(190),
                                label = "tabCrossfade"
                            ) { tab ->
                                when (tab) {
                                    WawartsTab.HOME -> HomeScreen(
                                        state = state,
                                        onToggleHideBalances = viewModel::toggleHideBalances,
                                        onToggleCycleViewMode = {
                                            val next = if (state.settings.cycleViewMode == CycleViewMode.PAYDAY_CYCLE) {
                                                CycleViewMode.CALENDAR_MONTH
                                            } else {
                                                CycleViewMode.PAYDAY_CYCLE
                                            }
                                            viewModel.updateCycleViewMode(next)
                                        },
                                        onOpenSettings = { overlayRoute = OverlayRoute.Settings },
                                        onEditBudget = { showBudgetSheet = true },
                                        onQuickAddTransaction = { type -> openQuickAdd(type) },
                                        onQuickAddLoan = {
                                            loanEditing = null
                                            loanDirection = LoanDirection.BORROWED
                                            loanSheetOpen = true
                                        },
                                        onStartPaydayFlow = { showStartPaydaySheet = true },
                                        onOpenWallets = { currentTab = WawartsTab.WALLETS },
                                        onOpenAccountLedger = { acc ->
                                            overlayRoute = OverlayRoute.Activity(accountId = acc.id)
                                        },
                                        onOpenLoans = { currentTab = WawartsTab.LOANS },
                                        onOpenActivity = { overlayRoute = OverlayRoute.Activity() },
                                        onOpenStats = { currentTab = WawartsTab.STATS },
                                        onSelectCategory = { drilldownCategory = it },
                                        onEditTransaction = { tx -> openQuickAdd(type = tx.type, editing = tx) }
                                    )

                                    WawartsTab.LOANS -> LoansScreen(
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
                                        onStartPaydayFlow = { showStartPaydaySheet = true },
                                        onLogRegularIncome = { openQuickAdd(TransactionType.INCOME) },
                                        onCheckOffChecklistItem = { checkOffItemTarget = it },
                                        onRemoveChecklistItem = viewModel::removeChecklistItem,
                                        onOpenRecurringBills = { overlayRoute = OverlayRoute.RecurringBills }
                                    )

                                    WawartsTab.WALLETS -> WalletsScreen(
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
                                        onAdjustBalance = { acc -> adjustBalanceTarget = acc },
                                        onOpenAccountLedger = { acc ->
                                            overlayRoute = OverlayRoute.Activity(accountId = acc.id)
                                        },
                                        onTransfer = { fromId, toId ->
                                            openQuickAdd(
                                                type = TransactionType.TRANSFER,
                                                fromId = fromId,
                                                toId = toId
                                            )
                                        },
                                        onOpenRecurringBills = { overlayRoute = OverlayRoute.RecurringBills }
                                    )

                                    WawartsTab.STATS -> StatsScreen(
                                        state = state,
                                        onSelectRange = viewModel::setStatsRange,
                                        onSelectCategory = { drilldownCategory = it }
                                    )
                                }
                            }
                        }

                        // Solid bottom fade scrim behind the floating pill dock so scrolled cards never bleed under its corners
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(128.dp)
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.32f to colors.canvas.copy(alpha = 0.88f),
                                        0.56f to colors.canvas,
                                        1.0f to colors.canvas
                                    )
                                )
                        )

                        // Floating 4-Tab + Center Quick-Add Capsule Navigation Bar
                        FloatingCapsuleNavBar(
                            current = currentTab,
                            onSelect = { currentTab = it },
                            onQuickAdd = { openQuickAdd(TransactionType.EXPENSE) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }

                // Floating Snackbar above dock / bottom edge
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            bottom = if (overlayRoute == OverlayRoute.None) 92.dp else 18.dp,
                            start = 14.dp,
                            end = 14.dp
                        )
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = colors.surfaceElevated,
                        contentColor = colors.textPrimary,
                        actionColor = colors.accent,
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            }

            // Modal Sheets
            if (txSheetOpen) {
                TransactionEditorSheet(
                    initialType = txInitialType,
                    editing = txEditing,
                    presetFromAccountId = txPresetFrom,
                    presetToAccountId = txPresetTo,
                    defaultAccountId = state.settings.lastUsedAccountId,
                    accounts = state.accounts,
                    categories = state.categories,
                    currencySymbol = state.settings.currencySymbol,
                    onDismiss = { txSheetOpen = false },
                    onSwitchToLoan = {
                        loanEditing = null
                        loanDirection = LoanDirection.BORROWED
                        loanSheetOpen = true
                    },
                    onSave = viewModel::saveTransaction,
                    onSaveBillSplit = viewModel::saveExpenseWithBillSplit,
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

            adjustBalanceTarget?.let { acc ->
                val freshAcc = state.accounts.firstOrNull { it.id == acc.id } ?: acc
                AdjustBalanceSheet(
                    account = freshAcc,
                    currencySymbol = state.settings.currencySymbol,
                    onDismiss = { adjustBalanceTarget = null },
                    onConfirm = { targetMinor, countAsFlow, note ->
                        viewModel.reconcileAccountBalance(freshAcc, targetMinor, countAsFlow, note)
                    }
                )
            }

            if (loanSheetOpen) {
                LoanEditorSheet(
                    initialDirection = loanDirection,
                    editing = loanEditing,
                    accounts = state.accounts,
                    currencySymbol = state.settings.currencySymbol,
                    onDismiss = { loanSheetOpen = false },
                    onAdd = { dir, kind, name, title, principal, due, note, acc, inc, planned, cashFlow, repType, instCount, instPaid, instAmt ->
                        viewModel.addLoan(
                            direction = dir,
                            counterpartyKind = kind,
                            counterpartyName = name,
                            title = title,
                            principalMinor = principal,
                            dueDateEpochDay = due,
                            note = note,
                            accountId = acc,
                            includeInNextStipend = inc,
                            plannedStipendPayMinor = planned,
                            recordInitialCashFlow = cashFlow,
                            repaymentType = repType,
                            installmentCount = instCount,
                            installmentsPaid = instPaid,
                            installmentAmountMinor = instAmt
                        )
                    },
                    onUpdate = { loan, kind, name, title, principal, due, note, inc, planned, repType, instCount, instAmt ->
                        viewModel.updateLoanDetails(
                            loan = loan,
                            counterpartyKind = kind,
                            counterpartyName = name,
                            title = title,
                            principalMinor = principal,
                            dueDateEpochDay = due,
                            note = note,
                            includeInNextStipend = inc,
                            plannedStipendPayMinor = planned,
                            repaymentType = repType,
                            installmentCount = instCount,
                            installmentAmountMinor = instAmt
                        )
                    }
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

            if (showStartPaydaySheet) {
                StartPaydayFlowSheet(
                    state = state,
                    onDismiss = { showStartPaydaySheet = false },
                    onConfirm = { label, amount, accountId, nextEpoch, allocations, note, recordIncome, startMs ->
                        viewModel.startPaydayCycle(
                            label = label,
                            amountMinor = amount,
                            accountId = accountId,
                            expectedNextPaydayEpochDay = nextEpoch,
                            allocations = allocations,
                            note = note,
                            recordIncomeTransaction = recordIncome,
                            startEpochMs = startMs
                        )
                    }
                )
            }

            checkOffItemTarget?.let { item ->
                ChecklistCheckOffSheet(
                    item = item,
                    accounts = state.accounts,
                    defaultAccountId = state.settings.lastUsedAccountId,
                    currencySymbol = state.settings.currencySymbol,
                    onDismiss = { checkOffItemTarget = null },
                    onConfirm = { fromAccId, actualMinor, feeMinor, note ->
                        viewModel.completeChecklistItem(item.id, fromAccId, actualMinor, feeMinor, note)
                    }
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
                    onTogglePaydayChecklist = viewModel::updatePaydayChecklistEnabled,
                    onSave = viewModel::updateStipendConfig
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
                    onEditTransaction = { tx -> openQuickAdd(type = tx.type, editing = tx) }
                )
            }
        }
    }
}

@Composable
private fun FloatingCapsuleNavBar(
    current: WawartsTab,
    onSelect: (WawartsTab) -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(28.dp)
    val shadowMod = if (!colors.isDark) {
        Modifier.shadow(16.dp, shape, ambientColor = Color(0x1C0F172A), spotColor = Color(0x240F172A))
    } else Modifier
    val borderStroke = if (colors.isDark) {
        BorderStroke(0.75.dp, colors.borderStrong)
    } else null

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(shadowMod),
        shape = shape,
        color = colors.surfaceGlass,
        border = borderStroke,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavBarItem(
                tab = WawartsTab.HOME,
                selected = current == WawartsTab.HOME,
                onClick = { onSelect(WawartsTab.HOME) },
                modifier = Modifier.weight(1f)
            )
            NavBarItem(
                tab = WawartsTab.LOANS,
                selected = current == WawartsTab.LOANS,
                onClick = { onSelect(WawartsTab.LOANS) },
                modifier = Modifier.weight(1f)
            )

            // Center Elevated Quick-Add [+] Button
            Box(
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(48.dp)
                    .shadow(
                        elevation = if (colors.isDark) 8.dp else 10.dp,
                        shape = RoundedCornerShape(18.dp),
                        ambientColor = colors.accent.copy(alpha = 0.4f),
                        spotColor = colors.accent.copy(alpha = 0.4f)
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.accent)
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onQuickAdd()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Quick Add",
                    tint = colors.accentOn,
                    modifier = Modifier.size(26.dp)
                )
            }

            NavBarItem(
                tab = WawartsTab.WALLETS,
                selected = current == WawartsTab.WALLETS,
                onClick = { onSelect(WawartsTab.WALLETS) },
                modifier = Modifier.weight(1f)
            )
            NavBarItem(
                tab = WawartsTab.STATS,
                selected = current == WawartsTab.STATS,
                onClick = { onSelect(WawartsTab.STATS) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NavBarItem(
    tab: WawartsTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) colors.accentSoft else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = if (selected) colors.accent else colors.textTertiary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) colors.accent else colors.textTertiary,
            maxLines = 1
        )
    }
}
