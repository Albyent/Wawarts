package app.wawarts.data.backup

import android.content.Context
import app.wawarts.data.db.AccountEntity
import app.wawarts.data.db.AppSettingsEntity
import app.wawarts.data.db.CategoryEntity
import app.wawarts.data.db.LoanEntity
import app.wawarts.data.db.LoanPaymentEntity
import app.wawarts.data.db.PaydayChecklistItemEntity
import app.wawarts.data.db.PaydayCycleEntity
import app.wawarts.data.db.RecurringBillEntity
import app.wawarts.data.db.TransactionEntity
import app.wawarts.domain.BackupPreview
import app.wawarts.domain.MoneyFormatter
import app.wawarts.domain.TransactionItem
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class BackupPayload(
    val version: Int = 2,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val settings: AppSettingsEntity,
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val loans: List<LoanEntity>,
    val loanPayments: List<LoanPaymentEntity>,
    val paydayCycles: List<PaydayCycleEntity> = emptyList(),
    val paydayChecklistItems: List<PaydayChecklistItemEntity> = emptyList(),
    val recurringBills: List<RecurringBillEntity> = emptyList()
)

object BackupSerializer {
    private val csvDateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun toJson(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("app", "Wawarts")
        root.put("version", payload.version)
        root.put("exportedAtEpochMs", payload.exportedAtEpochMs)

        root.put("settings", JSONObject().apply {
            put("currencyCode", payload.settings.currencyCode)
            put("currencySymbol", payload.settings.currencySymbol)
            put("monthlyBudgetMinor", payload.settings.monthlyBudgetMinor)
            put("stipendAmountMinor", payload.settings.stipendAmountMinor)
            put("stipendDayOfMonth", payload.settings.stipendDayOfMonth)
            put("stipendPlannedSavingsMinor", payload.settings.stipendPlannedSavingsMinor)
            put("themeMode", payload.settings.themeMode)
            put("accentPalette", payload.settings.accentPalette)
            put("hideBalances", payload.settings.hideBalances)
            put("onboardingCompleted", payload.settings.onboardingCompleted)
            put("appLockEnabled", payload.settings.appLockEnabled)
            put("recentsPrivacyBlur", payload.settings.recentsPrivacyBlur)
            put("remindersEnabled", payload.settings.remindersEnabled)
            put("reminderDaysBefore", payload.settings.reminderDaysBefore)
            put("reminderHour", payload.settings.reminderHour)
            if (payload.settings.lastUsedAccountId != null) put("lastUsedAccountId", payload.settings.lastUsedAccountId)
            put("cycleViewMode", payload.settings.cycleViewMode)
            put("paydayChecklistEnabled", payload.settings.paydayChecklistEnabled)
        })

        root.put("accounts", JSONArray().apply {
            payload.accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("type", a.type)
                    put("institution", a.institution)
                    put("initialBalanceMinor", a.initialBalanceMinor)
                    if (a.goalTargetMinor != null) put("goalTargetMinor", a.goalTargetMinor)
                    put("colorHex", a.colorHex)
                    put("iconKey", a.iconKey)
                    put("includeInSpendable", a.includeInSpendable)
                    put("isArchived", a.isArchived)
                    put("sortOrder", a.sortOrder)
                    put("createdAtEpochMs", a.createdAtEpochMs)
                })
            }
        })

        root.put("categories", JSONArray().apply {
            payload.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("kind", c.kind)
                    put("iconKey", c.iconKey)
                    put("colorHex", c.colorHex)
                    if (c.monthlyLimitMinor != null) put("monthlyLimitMinor", c.monthlyLimitMinor)
                    put("isArchived", c.isArchived)
                    put("sortOrder", c.sortOrder)
                })
            }
        })

        root.put("transactions", JSONArray().apply {
            payload.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type)
                    put("amountMinor", t.amountMinor)
                    put("accountId", t.accountId)
                    if (t.toAccountId != null) put("toAccountId", t.toAccountId)
                    if (t.categoryId != null) put("categoryId", t.categoryId)
                    put("note", t.note)
                    put("timestampEpochMs", t.timestampEpochMs)
                    if (t.linkedLoanId != null) put("linkedLoanId", t.linkedLoanId)
                    put("feeMinor", t.feeMinor)
                    put("isAdjustment", t.isAdjustment)
                    if (t.paydayCycleId != null) put("paydayCycleId", t.paydayCycleId)
                })
            }
        })

        root.put("loans", JSONArray().apply {
            payload.loans.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id)
                    put("direction", l.direction)
                    put("counterpartyKind", l.counterpartyKind)
                    put("counterpartyName", l.counterpartyName)
                    put("title", l.title)
                    put("principalMinor", l.principalMinor)
                    if (l.dueDateEpochDay != null) put("dueDateEpochDay", l.dueDateEpochDay)
                    put("note", l.note)
                    if (l.accountId != null) put("accountId", l.accountId)
                    put("includeInNextStipend", l.includeInNextStipend)
                    if (l.plannedStipendPayMinor != null) put("plannedStipendPayMinor", l.plannedStipendPayMinor)
                    put("isSettled", l.isSettled)
                    put("createdAtEpochMs", l.createdAtEpochMs)
                    put("repaymentType", l.repaymentType)
                    put("installmentCount", l.installmentCount)
                    put("installmentsPaid", l.installmentsPaid)
                    if (l.installmentAmountMinor != null) put("installmentAmountMinor", l.installmentAmountMinor)
                    if (l.dueDayOfMonth != null) put("dueDayOfMonth", l.dueDayOfMonth)
                    put("affectWalletOnCreate", l.affectWalletOnCreate)
                })
            }
        })

        root.put("loanPayments", JSONArray().apply {
            payload.loanPayments.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("loanId", p.loanId)
                    put("amountMinor", p.amountMinor)
                    if (p.accountId != null) put("accountId", p.accountId)
                    if (p.transactionId != null) put("transactionId", p.transactionId)
                    put("note", p.note)
                    put("timestampEpochMs", p.timestampEpochMs)
                })
            }
        })

        root.put("paydayCycles", JSONArray().apply {
            payload.paydayCycles.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("label", c.label)
                    put("incomeAmountMinor", c.incomeAmountMinor)
                    if (c.accountId != null) put("accountId", c.accountId)
                    put("startEpochMs", c.startEpochMs)
                    if (c.endEpochMs != null) put("endEpochMs", c.endEpochMs)
                    if (c.expectedNextPaydayEpochDay != null) put("expectedNextPaydayEpochDay", c.expectedNextPaydayEpochDay)
                    if (c.transactionId != null) put("transactionId", c.transactionId)
                    put("isActive", c.isActive)
                })
            }
        })

        root.put("paydayChecklistItems", JSONArray().apply {
            payload.paydayChecklistItems.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("cycleId", item.cycleId)
                    put("kind", item.kind)
                    put("title", item.title)
                    put("counterpartyName", item.counterpartyName)
                    if (item.linkedLoanId != null) put("linkedLoanId", item.linkedLoanId)
                    if (item.linkedRecurringBillId != null) put("linkedRecurringBillId", item.linkedRecurringBillId)
                    if (item.targetAccountId != null) put("targetAccountId", item.targetAccountId)
                    put("plannedAmountMinor", item.plannedAmountMinor)
                    put("paidAmountMinor", item.paidAmountMinor)
                    put("isCompleted", item.isCompleted)
                    if (item.completedAtEpochMs != null) put("completedAtEpochMs", item.completedAtEpochMs)
                    if (item.paidFromAccountId != null) put("paidFromAccountId", item.paidFromAccountId)
                    if (item.linkedTransactionId != null) put("linkedTransactionId", item.linkedTransactionId)
                    put("sortOrder", item.sortOrder)
                })
            }
        })

        root.put("recurringBills", JSONArray().apply {
            payload.recurringBills.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("name", b.name)
                    put("amountMinor", b.amountMinor)
                    if (b.categoryId != null) put("categoryId", b.categoryId)
                    if (b.defaultAccountId != null) put("defaultAccountId", b.defaultAccountId)
                    put("dueDayOfMonth", b.dueDayOfMonth)
                    put("cadence", b.cadence)
                    put("includeInPaydayChecklist", b.includeInPaydayChecklist)
                    put("reminderEnabled", b.reminderEnabled)
                    put("isActive", b.isActive)
                    if (b.lastPaidEpochMs != null) put("lastPaidEpochMs", b.lastPaidEpochMs)
                    put("createdAtEpochMs", b.createdAtEpochMs)
                })
            }
        })

        return root.toString(2)
    }

    /**
     * Parses both Wawarts v1 and v2 JSON backups cleanly.
     * Rejects non-Wawarts / arbitrary JSON payloads before any destructive restore can run.
     */
    fun fromJson(raw: String): BackupPayload {
        val root = try {
            JSONObject(raw)
        } catch (e: JSONException) {
            throw IllegalArgumentException("This file is not a valid Wawarts backup.", e)
        }
        val appHeader = root.optString("app", "")
        val hasValidAppHeader = appHeader.equals("Wawarts", ignoreCase = true) ||
            appHeader.equals("Dats", ignoreCase = true)
        val hasValidSchema = root.optJSONObject("settings") != null &&
            (root.optJSONArray("accounts") != null || root.optJSONArray("transactions") != null)
        if (!hasValidAppHeader && !hasValidSchema) {
            throw IllegalArgumentException("This file is not a valid Wawarts backup.")
        }
        val settingsObj = root.optJSONObject("settings")
        val settings = if (settingsObj != null) {
            AppSettingsEntity(
                id = 1,
                currencyCode = settingsObj.optString("currencyCode", "PHP"),
                currencySymbol = settingsObj.optString("currencySymbol", "₱"),
                monthlyBudgetMinor = settingsObj.optLong("monthlyBudgetMinor", 0L),
                stipendAmountMinor = settingsObj.optLong("stipendAmountMinor", 0L),
                stipendDayOfMonth = settingsObj.optInt("stipendDayOfMonth", 1).coerceIn(1, 28),
                stipendPlannedSavingsMinor = settingsObj.optLong("stipendPlannedSavingsMinor", 0L),
                themeMode = settingsObj.optString("themeMode", "DARK"),
                accentPalette = settingsObj.optString("accentPalette", "EMERALD"),
                hideBalances = settingsObj.optBoolean("hideBalances", false),
                onboardingCompleted = true,
                appLockEnabled = settingsObj.optBoolean("appLockEnabled", false),
                recentsPrivacyBlur = settingsObj.optBoolean("recentsPrivacyBlur", false),
                remindersEnabled = settingsObj.optBoolean("remindersEnabled", true),
                reminderDaysBefore = settingsObj.optInt("reminderDaysBefore", 3).coerceIn(0, 14),
                reminderHour = settingsObj.optInt("reminderHour", 9).coerceIn(0, 23),
                lastUsedAccountId = settingsObj.optNullableLong("lastUsedAccountId"),
                cycleViewMode = settingsObj.optString("cycleViewMode", "PAYDAY_CYCLE"),
                paydayChecklistEnabled = settingsObj.optBoolean("paydayChecklistEnabled", false)
            )
        } else {
            AppSettingsEntity(onboardingCompleted = true)
        }

        val accounts = buildList {
            val arr = root.optJSONArray("accounts") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    AccountEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        type = o.optString("type", "EWALLET"),
                        institution = o.optString("institution", ""),
                        initialBalanceMinor = o.optLong("initialBalanceMinor", 0L),
                        goalTargetMinor = o.optNullableLong("goalTargetMinor"),
                        colorHex = o.optLong("colorHex", 0xFF2DD4A8),
                        iconKey = o.optString("iconKey", "wallet"),
                        includeInSpendable = o.optBoolean("includeInSpendable", true),
                        isArchived = o.optBoolean("isArchived", false),
                        sortOrder = o.optInt("sortOrder", i),
                        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis())
                    )
                )
            }
        }

        val categories = buildList {
            val arr = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    CategoryEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        kind = o.optString("kind", "EXPENSE"),
                        iconKey = o.optString("iconKey", "tag"),
                        colorHex = o.optLong("colorHex", 0xFF60A5FA),
                        monthlyLimitMinor = o.optNullableLong("monthlyLimitMinor"),
                        isArchived = o.optBoolean("isArchived", false),
                        sortOrder = o.optInt("sortOrder", i)
                    )
                )
            }
        }

        val transactions = buildList {
            val arr = root.optJSONArray("transactions") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    TransactionEntity(
                        id = o.getLong("id"),
                        type = o.getString("type"),
                        amountMinor = o.getLong("amountMinor"),
                        accountId = o.getLong("accountId"),
                        toAccountId = o.optNullableLong("toAccountId"),
                        categoryId = o.optNullableLong("categoryId"),
                        note = o.optString("note", ""),
                        timestampEpochMs = o.optLong("timestampEpochMs", System.currentTimeMillis()),
                        linkedLoanId = o.optNullableLong("linkedLoanId"),
                        feeMinor = o.optLong("feeMinor", 0L),
                        isAdjustment = o.optBoolean("isAdjustment", false),
                        paydayCycleId = o.optNullableLong("paydayCycleId")
                    )
                )
            }
        }

        val loans = buildList {
            val arr = root.optJSONArray("loans") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    LoanEntity(
                        id = o.getLong("id"),
                        direction = o.getString("direction"),
                        counterpartyKind = o.optString("counterpartyKind", "PLATFORM"),
                        counterpartyName = o.getString("counterpartyName"),
                        title = o.optString("title", ""),
                        principalMinor = o.getLong("principalMinor"),
                        dueDateEpochDay = o.optNullableLong("dueDateEpochDay"),
                        note = o.optString("note", ""),
                        accountId = o.optNullableLong("accountId"),
                        includeInNextStipend = o.optBoolean("includeInNextStipend", true),
                        plannedStipendPayMinor = o.optNullableLong("plannedStipendPayMinor"),
                        isSettled = o.optBoolean("isSettled", false),
                        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
                        repaymentType = o.optString("repaymentType", "LUMP_SUM"),
                        installmentCount = o.optInt("installmentCount", 1).coerceAtLeast(1),
                        installmentsPaid = o.optInt("installmentsPaid", 0).coerceAtLeast(0),
                        installmentAmountMinor = o.optNullableLong("installmentAmountMinor"),
                        dueDayOfMonth = o.optNullableInt("dueDayOfMonth"),
                        affectWalletOnCreate = o.optBoolean("affectWalletOnCreate", false)
                    )
                )
            }
        }

        val loanPayments = buildList {
            val arr = root.optJSONArray("loanPayments") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    LoanPaymentEntity(
                        id = o.getLong("id"),
                        loanId = o.getLong("loanId"),
                        amountMinor = o.getLong("amountMinor"),
                        accountId = o.optNullableLong("accountId"),
                        transactionId = o.optNullableLong("transactionId"),
                        note = o.optString("note", ""),
                        timestampEpochMs = o.optLong("timestampEpochMs", System.currentTimeMillis())
                    )
                )
            }
        }

        val paydayCycles = buildList {
            val arr = root.optJSONArray("paydayCycles") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    PaydayCycleEntity(
                        id = o.getLong("id"),
                        label = o.optString("label", "Payday Cycle"),
                        incomeAmountMinor = o.optLong("incomeAmountMinor", 0L),
                        accountId = o.optNullableLong("accountId"),
                        startEpochMs = o.optLong("startEpochMs", System.currentTimeMillis()),
                        endEpochMs = o.optNullableLong("endEpochMs"),
                        expectedNextPaydayEpochDay = o.optNullableLong("expectedNextPaydayEpochDay"),
                        transactionId = o.optNullableLong("transactionId"),
                        isActive = o.optBoolean("isActive", false)
                    )
                )
            }
        }

        val paydayChecklistItems = buildList {
            val arr = root.optJSONArray("paydayChecklistItems") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    PaydayChecklistItemEntity(
                        id = o.getLong("id"),
                        cycleId = o.getLong("cycleId"),
                        kind = o.optString("kind", "LOAN_GROUP"),
                        title = o.optString("title", ""),
                        counterpartyName = o.optString("counterpartyName", ""),
                        linkedLoanId = o.optNullableLong("linkedLoanId"),
                        linkedRecurringBillId = o.optNullableLong("linkedRecurringBillId"),
                        targetAccountId = o.optNullableLong("targetAccountId"),
                        plannedAmountMinor = o.optLong("plannedAmountMinor", 0L),
                        paidAmountMinor = o.optLong("paidAmountMinor", 0L),
                        isCompleted = o.optBoolean("isCompleted", false),
                        completedAtEpochMs = o.optNullableLong("completedAtEpochMs"),
                        paidFromAccountId = o.optNullableLong("paidFromAccountId"),
                        linkedTransactionId = o.optNullableLong("linkedTransactionId"),
                        sortOrder = o.optInt("sortOrder", i)
                    )
                )
            }
        }

        val recurringBills = buildList {
            val arr = root.optJSONArray("recurringBills") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    RecurringBillEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        amountMinor = o.optLong("amountMinor", 0L),
                        categoryId = o.optNullableLong("categoryId"),
                        defaultAccountId = o.optNullableLong("defaultAccountId"),
                        dueDayOfMonth = o.optInt("dueDayOfMonth", 1).coerceIn(1, 31),
                        cadence = o.optString("cadence", "MONTHLY"),
                        includeInPaydayChecklist = o.optBoolean("includeInPaydayChecklist", true),
                        reminderEnabled = o.optBoolean("reminderEnabled", true),
                        isActive = o.optBoolean("isActive", true),
                        lastPaidEpochMs = o.optNullableLong("lastPaidEpochMs"),
                        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis())
                    )
                )
            }
        }

        return BackupPayload(
            version = root.optInt("version", 1),
            exportedAtEpochMs = root.optLong("exportedAtEpochMs", System.currentTimeMillis()),
            settings = settings,
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            loans = loans,
            loanPayments = loanPayments,
            paydayCycles = paydayCycles,
            paydayChecklistItems = paydayChecklistItems,
            recurringBills = recurringBills
        )
    }

    fun inspectPreview(raw: String): BackupPreview {
        val payload = fromJson(raw)
        return BackupPreview(
            rawJson = raw,
            exportedAtEpochMs = payload.exportedAtEpochMs,
            schemaVersion = payload.version,
            accountCount = payload.accounts.size,
            transactionCount = payload.transactions.size,
            loanCount = payload.loans.size,
            billCount = payload.recurringBills.size
        )
    }

    fun transactionsToCsv(
        transactions: List<TransactionItem>,
        currencyCode: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Amount,Fee,Currency,Account,To Account,Category,Note")
        for (tx in transactions) {
            val dateStr = Instant.ofEpochMilli(tx.timestampEpochMs).atZone(zoneId).format(csvDateFmt)
            val amountStr = MoneyFormatter.minorToSignedInputString(tx.amountMinor).ifEmpty { "0.00" }
            val feeStr = if (tx.feeMinor > 0L) MoneyFormatter.minorToInputString(tx.feeMinor) else ""
            val fields = listOf(
                dateStr,
                tx.type.label,
                amountStr,
                feeStr,
                currencyCode,
                tx.accountName,
                tx.toAccountName.orEmpty(),
                tx.categoryName.orEmpty(),
                tx.note
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (has(key) && !isNull(key)) getLong(key) else null

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (has(key) && !isNull(key)) getInt(key) else null

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }
}

object BackupPrefs {
    private const val PREFS_NAME = "wawarts_backup_prefs"
    private const val KEY_LAST_BACKUP_EPOCH_MS = "last_backup_epoch_ms"

    fun getLastBackupEpochMs(context: Context): Long? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getLong(KEY_LAST_BACKUP_EPOCH_MS, -1L)
        return if (stored > 0L) stored else null
    }

    fun recordBackupNow(context: Context): Long {
        val now = System.currentTimeMillis()
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BACKUP_EPOCH_MS, now)
            .apply()
        return now
    }
}
