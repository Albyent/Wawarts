package app.wawarts.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.wawarts.domain.AccentPalette
import app.wawarts.domain.CategoryItem
import app.wawarts.domain.CategoryKind
import app.wawarts.domain.DateFormatters
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.SupportedCurrencies
import app.wawarts.domain.ThemeMode
import app.wawarts.platform.AppLockManager
import app.wawarts.ui.WawartsUiState
import app.wawarts.ui.components.IconBadge
import app.wawarts.ui.components.SectionHeader
import app.wawarts.ui.components.SegmentedPillBar
import app.wawarts.ui.components.WawartsCard
import app.wawarts.ui.components.WawartsConfirmDialog
import app.wawarts.ui.components.WawartsIcons
import app.wawarts.ui.components.WawartsSubScreenTopBar
import app.wawarts.ui.components.wawartsSwitchColors
import app.wawarts.ui.theme.NumericFontFeatures
import app.wawarts.ui.theme.WawartsRadius
import app.wawarts.ui.theme.WawartsThemeTokens
import app.wawarts.ui.theme.isDynamicColorSupported
import java.time.Instant
import java.time.ZoneId

private val ReminderLeadOptions = listOf(
    0 to "Same day",
    1 to "1 day",
    3 to "3 days",
    5 to "5 days",
    7 to "7 days"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: WawartsUiState,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentPalette: (AccentPalette) -> Unit,
    onSelectCurrency: (String, String) -> Unit,
    onEditBudget: () -> Unit,
    onConfigurePayday: () -> Unit,
    onTogglePaydayChecklist: (Boolean) -> Unit,
    onOpenRecurringBills: () -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleRecentsBlur: (Boolean) -> Unit,
    onUpdateReminders: (enabled: Boolean, daysBefore: Int) -> Unit,
    onAddCategory: (CategoryKind) -> Unit,
    onEditCategory: (CategoryItem) -> Unit,
    onExportJsonBackup: () -> Unit,
    onRestoreJsonBackup: () -> Unit,
    onExportCsv: () -> Unit,
    onFreshStart: () -> Unit = {},
    lastBackupEpochMs: Long? = null
) {
    val colors = WawartsThemeTokens.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val settings = state.settings
    val sym = settings.currencySymbol
    val hide = settings.hideBalances

    val dynamicSupported = remember { isDynamicColorSupported() }
    var canAuthenticate by remember(context) { mutableStateOf(AppLockManager.canAuthenticate(context)) }
    var hasNotificationPermission by remember(context) {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var showFreshStartConfirm by remember { mutableStateOf(false) }
    var notificationPermissionDenied by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canAuthenticate = AppLockManager.canAuthenticate(context)
                hasNotificationPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                if (hasNotificationPermission) {
                    notificationPermissionDenied = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            notificationPermissionDenied = false
            onUpdateReminders(true, settings.reminderDaysBefore)
        } else {
            notificationPermissionDenied = true
        }
    }

    val activeBillCount = state.recurringBills.count { it.isActive }
    val expenseCats = state.categories.filter { !it.isArchived && it.kind == CategoryKind.EXPENSE }
    val incomeCats = state.categories.filter { !it.isArchived && it.kind == CategoryKind.INCOME }
    val lastBackupSubtitle = remember(lastBackupEpochMs) {
        if (lastBackupEpochMs != null && lastBackupEpochMs > 0L) {
            val epochDay = Instant.ofEpochMilli(lastBackupEpochMs)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .toEpochDay()
            "Last backed up ${DateFormatters.formatShortDate(epochDay)}"
        } else {
            "Never backed up yet"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        WawartsSubScreenTopBar(
            title = "Settings",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Appearance
            item(key = "sec_appearance", contentType = "section_header") { SectionHeader(title = "Appearance") }
            item(key = "card_appearance", contentType = "settings_card") {
                WawartsCard(padding = PaddingValues(16.dp)) {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    SegmentedPillBar(
                        options = ThemeMode.entries.map { it.label },
                        selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
                        onSelect = { onSelectThemeMode(ThemeMode.entries[it]) }
                    )

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Accent Color",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AccentPalette.entries.chunked(3).forEach { rowPalettes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                rowPalettes.forEach { pal ->
                                    val isDynamic = pal == AccentPalette.DYNAMIC
                                    val isEnabled = !isDynamic || dynamicSupported
                                    val isSelected = pal == settings.accentPalette && isEnabled
                                    val swatchColor = Color(if (colors.isDark) pal.darkPrimaryHex else pal.lightPrimaryHex)
                                    val dynamicBrush = Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary,
                                            colors.info,
                                            colors.positive
                                        )
                                    )

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .alpha(if (isEnabled) 1f else 0.45f)
                                            .clip(RoundedCornerShape(WawartsRadius.Control))
                                            .clickable(enabled = isEnabled, role = Role.Button) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSelectAccentPalette(pal)
                                            }
                                            .semantics {
                                                contentDescription = pal.label
                                                selected = isSelected
                                                role = Role.Button
                                            }
                                            .padding(vertical = 4.dp, horizontal = 2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .then(
                                                    if (isDynamic && dynamicSupported) {
                                                        Modifier.background(dynamicBrush)
                                                    } else if (isDynamic) {
                                                        Modifier
                                                            .background(colors.surfaceElevated)
                                                            .border(1.dp, colors.borderStrong, CircleShape)
                                                    } else {
                                                        Modifier.background(swatchColor)
                                                    }
                                                )
                                                .then(
                                                    if (isSelected) Modifier.border(2.dp, colors.textPrimary, CircleShape)
                                                    else Modifier
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            when {
                                                isSelected -> {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = if (colors.isDark) colors.canvas else colors.accentOn,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                isDynamic -> {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = if (dynamicSupported) Color.White else colors.textTertiary,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = pal.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) colors.textPrimary else colors.textTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isDynamic && !dynamicSupported) {
                                            Text(
                                                text = "Android 12+",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = colors.textTertiary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Budget, Payday & Recurring Bills
            item(key = "sec_budget", contentType = "section_header") { SectionHeader(title = "Budget, Payday & Bills") }
            item(key = "card_budget", contentType = "settings_card") {
                WawartsCard(padding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp)) {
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
                                val isSelected = curr.code == settings.currencyCode
                                Surface(
                                    shape = RoundedCornerShape(WawartsRadius.Chip),
                                    color = if (isSelected) colors.accentSoft else colors.surfaceElevated,
                                    border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(WawartsRadius.Chip))
                                        .clickable(role = Role.Button) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectCurrency(curr.code, curr.symbol)
                                        }
                                ) {
                                    Text(
                                        text = "${curr.symbol} ${curr.code}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isSelected) colors.accent else colors.textSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border))
                    Spacer(Modifier.height(4.dp))

                    SettingsValueRow(
                        title = "Monthly Spending Budget",
                        value = if (settings.monthlyBudgetMinor > 0L) {
                            MoneyFormatter.format(settings.monthlyBudgetMinor, sym, hide, false)
                        } else {
                            "Not set"
                        },
                        onClick = onEditBudget
                    )
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    SettingsValueRow(
                        title = "Payday Plan & Income",
                        value = if (settings.stipendAmountMinor > 0L) {
                            "${MoneyFormatter.format(settings.stipendAmountMinor, sym, hide, false)} · Day ${settings.stipendDayOfMonth}"
                        } else {
                            "Not set"
                        },
                        onClick = onConfigurePayday
                    )
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    SettingsValueRow(
                        title = "Recurring Bills & Subscriptions",
                        value = if (activeBillCount > 0) "$activeBillCount active" else "Manage",
                        onClick = onOpenRecurringBills
                    )
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    Spacer(Modifier.height(4.dp))
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Checklist,
                        tint = colors.accent,
                        title = "Payday Cycles & Checklist",
                        subtitle = "Optional — reserve payday obligations & check them off",
                        checked = settings.paydayChecklistEnabled,
                        enabled = true,
                        onCheckedChange = { enabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTogglePaydayChecklist(enabled)
                        }
                    )
                }
            }

            // 3. Due-Date Reminders
            item(key = "sec_reminders", contentType = "section_header") { SectionHeader(title = "Due-Date Reminders") }
            item(key = "card_reminders", contentType = "settings_card") {
                WawartsCard(padding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)) {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.NotificationsActive,
                        tint = colors.accent,
                        title = "Loan & Bill Alerts",
                        subtitle = "Offline daily check at ${formatReminderHour(settings.reminderHour)}",
                        checked = settings.remindersEnabled,
                        enabled = true,
                        onCheckedChange = { wantEnabled ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!wantEnabled) {
                                notificationPermissionDenied = false
                                onUpdateReminders(false, settings.reminderDaysBefore)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                hasNotificationPermission = granted
                                if (granted) {
                                    notificationPermissionDenied = false
                                    onUpdateReminders(true, settings.reminderDaysBefore)
                                } else {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                onUpdateReminders(true, settings.reminderDaysBefore)
                            }
                        }
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        settings.remindersEnabled && !hasNotificationPermission
                    ) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Permission needed — tap to grant",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.warning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(WawartsRadius.Chip))
                                .clickable(role = Role.Button) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    } else if (notificationPermissionDenied) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Notification permission is required on Android 13+. Grant it in Android Settings to enable reminders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.warning,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    Spacer(Modifier.height(12.dp))

                    Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = "Notify before due date",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (settings.remindersEnabled) 1f else 0.5f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReminderLeadOptions.forEach { (days, label) ->
                                val isSelected = settings.reminderDaysBefore == days
                                Surface(
                                    shape = RoundedCornerShape(WawartsRadius.Chip),
                                    color = if (isSelected) colors.accentSoft else colors.surfaceElevated,
                                    border = BorderStroke(1.dp, if (isSelected) colors.accent else colors.border),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(WawartsRadius.Chip))
                                        .clickable(role = Role.Button) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onUpdateReminders(settings.remindersEnabled, days)
                                        }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = NumericFontFeatures
                                        ),
                                        color = if (isSelected) colors.accent else colors.textSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Security & Privacy (Strictly optional)
            item(key = "sec_security", contentType = "section_header") { SectionHeader(title = "Security & Privacy") }
            item(key = "card_security", contentType = "settings_card") {
                WawartsCard(padding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Fingerprint,
                        tint = colors.info,
                        title = "App Lock (Biometric / PIN)",
                        subtitle = "Unlock once on app open with fingerprint, face, or PIN",
                        checked = settings.appLockEnabled,
                        enabled = canAuthenticate || settings.appLockEnabled,
                        onCheckedChange = { enableLock ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!enableLock || canAuthenticate) {
                                onToggleAppLock(enableLock)
                            }
                        }
                    )

                    if (!canAuthenticate) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Device screen lock isn't set up. Add a PIN, pattern, fingerprint, or face unlock in Android Settings first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textTertiary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    Spacer(Modifier.height(4.dp))

                    SettingsSwitchRow(
                        icon = Icons.Rounded.Shield,
                        tint = colors.positive,
                        title = "Blur in Recents",
                        subtitle = "Hides ledger preview in app switcher & blocks screenshots",
                        checked = settings.recentsPrivacyBlur,
                        enabled = true,
                        onCheckedChange = { blur ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleRecentsBlur(blur)
                        }
                    )
                }
            }

            // 5. Categories & Limits
            item(key = "sec_expense_cats", contentType = "section_header") {
                SectionHeader(
                    title = "Expense Categories & Limits",
                    actionLabel = "+ Add",
                    onActionClick = { onAddCategory(CategoryKind.EXPENSE) }
                )
            }
            item(key = "card_expense_cats", contentType = "settings_list_card") {
                WawartsCard(padding = PaddingValues(vertical = 6.dp, horizontal = 8.dp)) {
                    expenseCats.forEachIndexed { idx, cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(WawartsRadius.Control))
                                .clickable { onEditCategory(cat) }
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = WawartsIcons.byKey(cat.iconKey),
                                tint = Color(cat.colorHex),
                                size = 32.dp,
                                iconSize = 16.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = cat.monthlyLimitMinor?.let {
                                    "Limit ${MoneyFormatter.format(it, sym, hide, false)}"
                                } ?: "No limit",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = NumericFontFeatures),
                                color = if (cat.monthlyLimitMinor != null) colors.accent else colors.textTertiary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (idx < expenseCats.lastIndex) {
                            Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                        }
                    }
                }
            }

            item(key = "sec_income_cats", contentType = "section_header") {
                SectionHeader(
                    title = "Income Categories",
                    actionLabel = "+ Add",
                    onActionClick = { onAddCategory(CategoryKind.INCOME) }
                )
            }
            item(key = "card_income_cats", contentType = "settings_list_card") {
                WawartsCard(padding = PaddingValues(vertical = 6.dp, horizontal = 8.dp)) {
                    incomeCats.forEachIndexed { idx, cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(WawartsRadius.Control))
                                .clickable { onEditCategory(cat) }
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = WawartsIcons.byKey(cat.iconKey),
                                tint = Color(cat.colorHex),
                                size = 32.dp,
                                iconSize = 16.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (idx < incomeCats.lastIndex) {
                            Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                        }
                    }
                }
            }

            // 6. Data, Backup & Reset
            item(key = "sec_backup", contentType = "section_header") { SectionHeader(title = "Backup & Data") }
            item(key = "card_backup", contentType = "settings_list_card") {
                WawartsCard(padding = PaddingValues(vertical = 6.dp, horizontal = 8.dp)) {
                    SettingsActionRow(
                        icon = Icons.Rounded.Download,
                        title = "Export Full JSON Backup",
                        subtitle = lastBackupSubtitle,
                        tint = colors.accent,
                        onClick = onExportJsonBackup
                    )
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    SettingsActionRow(
                        icon = Icons.Rounded.UploadFile,
                        title = "Restore JSON Backup",
                        subtitle = "Compatible with Wawarts v1 & v2 backup files",
                        tint = colors.info,
                        onClick = onRestoreJsonBackup
                    )
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    SettingsActionRow(
                        icon = Icons.Rounded.TableChart,
                        title = "Export Transactions CSV",
                        subtitle = "Spreadsheet-ready ledger for Excel or Google Sheets",
                        tint = colors.positive,
                        onClick = onExportCsv
                    )
                    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(colors.border.copy(alpha = 0.5f)))
                    SettingsActionRow(
                        icon = Icons.Rounded.RestartAlt,
                        title = "Fresh Start",
                        subtitle = "Erase all wallets, entries, loans & return to setup",
                        tint = colors.negative,
                        onClick = { showFreshStartConfirm = true }
                    )
                }
            }
        }
    }

    if (showFreshStartConfirm) {
        WawartsConfirmDialog(
            title = "Start Fresh?",
            message = "This permanently erases all wallets, entries, loans, recurring bills, and payday cycles on this device, then restarts setup from scratch. Export a backup first if you might want your history later.",
            confirmLabel = "Erase & Start Fresh",
            isDestructive = true,
            secondaryLabel = "Export Backup First",
            onSecondary = {
                showFreshStartConfirm = false
                onExportJsonBackup()
            },
            onConfirm = {
                showFreshStartConfirm = false
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onFreshStart()
            },
            onDismiss = { showFreshStartConfirm = false }
        )
    }
}

private fun formatReminderHour(hour: Int): String {
    val h = hour.coerceIn(0, 23)
    return when {
        h == 0 -> "12:00 AM"
        h < 12 -> "$h:00 AM"
        h == 12 -> "12:00 PM"
        else -> "${h - 12}:00 PM"
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = WawartsThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.55f)
            .clip(RoundedCornerShape(WawartsRadius.Control))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = tint, size = 36.dp, iconSize = 18.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null,
            colors = wawartsSwitchColors()
        )
    }
}

@Composable
private fun SettingsValueRow(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    val colors = WawartsThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WawartsRadius.Control))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = NumericFontFeatures),
            color = colors.accent,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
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
    val colors = WawartsThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(WawartsRadius.Control))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = icon, tint = tint, size = 36.dp, iconSize = 18.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textTertiary
            )
        }
    }
}
