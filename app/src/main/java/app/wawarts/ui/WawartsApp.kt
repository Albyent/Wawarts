package app.wawarts.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wawarts.domain.AccountType
import app.wawarts.domain.AccountWithBalance
import app.wawarts.domain.BackupPreview
import app.wawarts.domain.CategoryItem
import app.wawarts.domain.CategoryKind
import app.wawarts.domain.CategorySpendSummary
import app.wawarts.domain.CounterpartyPayoffGroup
import app.wawarts.domain.CycleViewMode
import app.wawarts.domain.DateFormatters
import app.wawarts.domain.LoanDirection
import app.wawarts.domain.LoanWithProgress
import app.wawarts.domain.PaydayChecklistItem
import app.wawarts.domain.TransactionItem
import app.wawarts.domain.TransactionType
import app.wawarts.ui.components.AppLockGate
import app.wawarts.ui.components.WawartsConfirmDialog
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
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsTheme
import app.wawarts.ui.theme.WawartsThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private enum class WawartsTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    LOANS("Loans", Icons.Rounded.Handshake),
    WALLETS("Wallets", Icons.Rounded.AccountBalanceWallet),
    STATS("Stats", Icons.Rounded.BarChart)
}

private enum class DrilldownSource {
    HOME,
    STATS
}

private const val OVERLAY_NONE = "NONE"
private const val OVERLAY_SETTINGS = "SETTINGS"
private const val OVERLAY_RECURRING_BILLS = "RECURRING_BILLS"
private const val OVERLAY_ACTIVITY = "ACTIVITY"

@Composable
fun WawartsApp(viewModel: WawartsViewModel) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusEvent?.id) {
        val event = state.statusEvent ?: return@LaunchedEffect
        try {
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.undoLabel,
                withDismissAction = event.undoLabel == null,
                duration = if (event.undoLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                event.onUndo?.invoke()
            }
        } finally {
            viewModel.clearStatusEvent(event.id)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.buildBackupJson()
                    val wrote = withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(json.toByteArray(Charsets.UTF_8))
                            true
                        } ?: false
                    }
                    if (wrote) {
                        viewModel.recordBackupExported("Backup exported")
                    } else {
                        viewModel.showStatus("Could not write backup file")
                    }
                } catch (e: Exception) {
                    viewModel.showStatus("Export failed: ${e.message ?: "Unknown error"}")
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
                    }
                    if (raw.isNullOrBlank()) {
                        viewModel.showStatus("Could not read backup file")
                    } else {
                        viewModel.prepareRestoreBackup(raw)
                    }
                } catch (e: Exception) {
                    viewModel.showStatus("Restore failed: ${e.message ?: "Unknown error"}")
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
                    val wrote = withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(csv.toByteArray(Charsets.UTF_8))
                            true
                        } ?: false
                    }
                    if (wrote) {
                        viewModel.showStatus("CSV exported")
                    } else {
                        viewModel.showStatus("Could not write CSV file")
                    }
                } catch (e: Exception) {
                    viewModel.showStatus("CSV export failed: ${e.message ?: "Unknown error"}")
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvas)
            ) {
                OnboardingScreen(
                    onComplete = { code, sym, budget, income, payday, accounts ->
                        viewModel.completeOnboarding(code, sym, budget, income, payday, accounts)
                    },
                    onRestoreBackup = {
                        restoreJsonLauncher.launch(arrayOf("application/json", "*/*"))
                    }
                )
                WawartsSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 18.dp, start = 14.dp, end = 14.dp)
                )
            }
            BackupRestorePreviewDialog(
                preview = state.pendingBackupPreview,
                onConfirm = { viewModel.confirmRestoreBackup() },
                onDismiss = { viewModel.dismissBackupPreview() }
            )
            return@WawartsTheme
        }

        // Strictly optional App Lock Gate (no-op when appLockEnabled == false)
        AppLockGate(enabled = state.settings.appLockEnabled) {
            var currentTabName by rememberSaveable { mutableStateOf(WawartsTab.HOME.name) }
            val currentTab = WawartsTab.entries.firstOrNull { it.name == currentTabName } ?: WawartsTab.HOME

            var overlayRouteKey by rememberSaveable { mutableStateOf(OVERLAY_NONE) }
            var returnOverlayRouteKey by rememberSaveable { mutableStateOf<String?>(null) }
            var activityAccountFilterId by rememberSaveable { mutableStateOf<Long?>(null) }
            var activityCategoryFilterId by rememberSaveable { mutableStateOf<Long?>(null) }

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
            var drilldownSource by remember { mutableStateOf(DrilldownSource.HOME) }

            fun navigateBackOverlay() {
                val returnTo = returnOverlayRouteKey
                returnOverlayRouteKey = null
                if (returnTo != null && returnTo != OVERLAY_NONE) {
                    overlayRouteKey = returnTo
                } else {
                    overlayRouteKey = OVERLAY_NONE
                    activityAccountFilterId = null
                    activityCategoryFilterId = null
                }
            }

            fun openActivity(accountId: Long? = null, categoryId: Long? = null) {
                returnOverlayRouteKey = null
                activityAccountFilterId = accountId
                activityCategoryFilterId = categoryId
                overlayRouteKey = OVERLAY_ACTIVITY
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

            LaunchedEffect(state.accounts, activityAccountFilterId) {
                val filterId = activityAccountFilterId
                if (filterId != null && state.accounts.none { it.id == filterId }) {
                    activityAccountFilterId = null
                }
            }

            LaunchedEffect(state.isReady, state.settings.onboardingCompleted, state.pendingShortcutAction) {
                val action = state.pendingShortcutAction
                if (state.isReady && state.settings.onboardingCompleted && action != null) {
                    openQuickAdd(
                        type = if (action == "transfer") TransactionType.TRANSFER else TransactionType.EXPENSE
                    )
                    viewModel.consumeShortcut()
                }
            }

            BackHandler(enabled = overlayRouteKey != OVERLAY_NONE) {
                navigateBackOverlay()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvas)
            ) {
                when (overlayRouteKey) {
                    OVERLAY_SETTINGS -> {
                        SettingsScreen(
                            state = state,
                            lastBackupEpochMs = state.lastBackupEpochMs,
                            onBack = ::navigateBackOverlay,
                            onSelectThemeMode = viewModel::updateThemeMode,
                            onSelectAccentPalette = viewModel::updateAccentPalette,
                            onSelectCurrency = viewModel::updateCurrency,
                            onEditBudget = { showBudgetSheet = true },
                            onConfigurePayday = { showPaydayConfigSheet = true },
                            onTogglePaydayChecklist = viewModel::updatePaydayChecklistEnabled,
                            onOpenRecurringBills = {
                                returnOverlayRouteKey = OVERLAY_SETTINGS
                                overlayRouteKey = OVERLAY_RECURRING_BILLS
                            },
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
                            },
                            onFreshStart = {
                                currentTabName = WawartsTab.HOME.name
                                overlayRouteKey = OVERLAY_NONE
                                returnOverlayRouteKey = null
                                activityAccountFilterId = null
                                activityCategoryFilterId = null
                                viewModel.resetAllData()
                            }
                        )
                    }

                    OVERLAY_RECURRING_BILLS -> {
                        RecurringBillsScreen(
                            state = state,
                            onBack = ::navigateBackOverlay,
                            onSaveBill = viewModel::saveRecurringBill,
                            onMarkPaid = viewModel::markRecurringBillPaid,
                            onDeleteBill = viewModel::deleteRecurringBill
                        )
                    }

                    OVERLAY_ACTIVITY -> {
                        ActivityScreen(
                            state = state,
                            initialAccountFilterId = activityAccountFilterId,
                            initialCategoryFilterId = activityCategoryFilterId,
                            onBack = ::navigateBackOverlay,
                            onEditAccount = { acc ->
                                accEditing = acc
                                accPresetType = acc.type
                                accSheetOpen = true
                            },
                            onEditTransaction = { tx -> openQuickAdd(type = tx.type, editing = tx) },
                            onAddTransaction = { openQuickAdd(TransactionType.EXPENSE) }
                        )
                    }

                    else -> {
                        val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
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
                                        onOpenSettings = {
                                            returnOverlayRouteKey = null
                                            overlayRouteKey = OVERLAY_SETTINGS
                                        },
                                        onEditBudget = { showBudgetSheet = true },
                                        onQuickAddTransaction = { type -> openQuickAdd(type) },
                                        onQuickAddLoan = {
                                            loanEditing = null
                                            loanDirection = LoanDirection.BORROWED
                                            loanSheetOpen = true
                                        },
                                        onStartPaydayFlow = { showStartPaydaySheet = true },
                                        onOpenWallets = { currentTabName = WawartsTab.WALLETS.name },
                                        onOpenAccountLedger = { acc ->
                                            openActivity(accountId = acc.id)
                                        },
                                        onOpenLoans = { currentTabName = WawartsTab.LOANS.name },
                                        onOpenActivity = { openActivity() },
                                        onOpenStats = { currentTabName = WawartsTab.STATS.name },
                                        onSelectCategory = { cat ->
                                            drilldownSource = DrilldownSource.HOME
                                            drilldownCategory = cat
                                        },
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
                                        onOpenRecurringBills = {
                                            returnOverlayRouteKey = null
                                            overlayRouteKey = OVERLAY_RECURRING_BILLS
                                        }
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
                                            openActivity(accountId = acc.id)
                                        },
                                        onTransfer = { fromId, toId ->
                                            openQuickAdd(
                                                type = TransactionType.TRANSFER,
                                                fromId = fromId,
                                                toId = toId
                                            )
                                        },
                                        onOpenRecurringBills = {
                                            returnOverlayRouteKey = null
                                            overlayRouteKey = OVERLAY_RECURRING_BILLS
                                        }
                                    )

                                    WawartsTab.STATS -> StatsScreen(
                                        state = state,
                                        onSelectRange = viewModel::setStatsRange,
                                        onSelectCategory = { cat ->
                                            drilldownSource = DrilldownSource.STATS
                                            drilldownCategory = cat
                                        },
                                        onLogExpense = { openQuickAdd(TransactionType.EXPENSE) }
                                    )
                                }
                            }
                        }

                        // Cubic-eased bottom fade scrim behind the floating pill dock
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(104.dp + navBottomInset)
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.16f to colors.canvas.copy(alpha = 0.18f),
                                        0.34f to colors.canvas.copy(alpha = 0.58f),
                                        0.52f to colors.canvas.copy(alpha = 0.92f),
                                        0.68f to colors.canvas,
                                        1.0f to colors.canvas
                                    )
                                )
                        )

                        // Floating 4-Tab + Center Quick-Add Capsule Navigation Bar
                        FloatingCapsuleNavBar(
                            current = currentTab,
                            onSelect = { currentTabName = it.name },
                            onQuickAdd = { openQuickAdd(TransactionType.EXPENSE) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }

                // Floating Snackbar above dock / bottom edge
                WawartsSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            bottom = if (overlayRouteKey == OVERLAY_NONE) 92.dp else 18.dp,
                            start = 14.dp,
                            end = 14.dp
                        )
                )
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
                    onConfirm = { fromAccId, actualMinor, feeMinor, note, overrideTargetAccountId ->
                        viewModel.completeChecklistItem(
                            itemId = item.id,
                            fromAccountId = fromAccId,
                            actualAmountMinor = actualMinor,
                            transferFeeMinor = feeMinor,
                            note = note,
                            overrideTargetAccountId = overrideTargetAccountId
                        )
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
                val drilldownTransactions = if (drilldownSource == DrilldownSource.STATS) {
                    state.stats.periodTransactions
                } else {
                    state.overview.periodTransactions
                }
                val drilldownPeriodLabel = if (drilldownSource == DrilldownSource.STATS) {
                    state.statsRange.label
                } else {
                    state.overview.periodLabel
                }
                CategoryDrilldownSheet(
                    category = cat,
                    transactions = drilldownTransactions,
                    currencySymbol = state.settings.currencySymbol,
                    hideBalances = state.settings.hideBalances,
                    periodLabel = drilldownPeriodLabel,
                    onDismiss = { drilldownCategory = null },
                    onEditTransaction = { tx -> openQuickAdd(type = tx.type, editing = tx) }
                )
            }

            BackupRestorePreviewDialog(
                preview = state.pendingBackupPreview,
                onConfirm = { viewModel.confirmRestoreBackup() },
                onDismiss = { viewModel.dismissBackupPreview() }
            )
        }
    }
}

@Composable
private fun WawartsSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val colors = WawartsThemeTokens.colors
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        Snackbar(
            snackbarData = data,
            containerColor = colors.surfaceElevated,
            contentColor = colors.textPrimary,
            actionColor = colors.accent,
            dismissActionContentColor = colors.textSecondary,
            shape = RoundedCornerShape(WawartsRadius.Button)
        )
    }
}

@Composable
private fun BackupRestorePreviewDialog(
    preview: BackupPreview?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (preview == null) return
    val exportedHeader = if (preview.exportedAtEpochMs > 0L) {
        val localDate = Instant.ofEpochMilli(preview.exportedAtEpochMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        "Exported ${DateFormatters.formatDayHeader(localDate)}\n"
    } else {
        ""
    }
    WawartsConfirmDialog(
        title = "Restore Backup?",
        message = "${exportedHeader}${preview.accountCount} wallets · ${preview.transactionCount} entries · ${preview.loanCount} loans · ${preview.billCount} bills.\n\nThis replaces all current data on this device.",
        confirmLabel = "Restore Data",
        isDestructive = true,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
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
    val shape = RoundedCornerShape(WawartsRadius.Pill)
    val shadowMod = if (!colors.isDark) {
        Modifier.shadow(16.dp, shape, ambientColor = colors.shadowAmbient, spotColor = colors.shadowSpot)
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
                .selectableGroup()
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
                    .clickable(role = Role.Button) {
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
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(WawartsRadius.Pill))
            .background(if (selected) colors.accentSoft else Color.Transparent)
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = null,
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
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
