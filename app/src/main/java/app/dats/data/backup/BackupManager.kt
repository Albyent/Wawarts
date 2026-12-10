package app.dats.data.backup

import app.dats.data.db.AccountEntity
import app.dats.data.db.AppSettingsEntity
import app.dats.data.db.CategoryEntity
import app.dats.data.db.LoanEntity
import app.dats.data.db.LoanPaymentEntity
import app.dats.data.db.TransactionEntity
import app.dats.domain.MoneyFormatter
import app.dats.domain.TransactionItem
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class BackupPayload(
    val version: Int = 1,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val settings: AppSettingsEntity,
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val loans: List<LoanEntity>,
    val loanPayments: List<LoanPaymentEntity>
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

        return root.toString(2)
    }

    fun fromJson(raw: String): BackupPayload {
        val root = JSONObject(raw)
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
                onboardingCompleted = true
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
                        goalTargetMinor = if (o.has("goalTargetMinor") && !o.isNull("goalTargetMinor")) o.getLong("goalTargetMinor") else null,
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
                        monthlyLimitMinor = if (o.has("monthlyLimitMinor") && !o.isNull("monthlyLimitMinor")) o.getLong("monthlyLimitMinor") else null,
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
                        toAccountId = if (o.has("toAccountId") && !o.isNull("toAccountId")) o.getLong("toAccountId") else null,
                        categoryId = if (o.has("categoryId") && !o.isNull("categoryId")) o.getLong("categoryId") else null,
                        note = o.optString("note", ""),
                        timestampEpochMs = o.optLong("timestampEpochMs", System.currentTimeMillis()),
                        linkedLoanId = if (o.has("linkedLoanId") && !o.isNull("linkedLoanId")) o.getLong("linkedLoanId") else null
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
                        dueDateEpochDay = if (o.has("dueDateEpochDay") && !o.isNull("dueDateEpochDay")) o.getLong("dueDateEpochDay") else null,
                        note = o.optString("note", ""),
                        accountId = if (o.has("accountId") && !o.isNull("accountId")) o.getLong("accountId") else null,
                        includeInNextStipend = o.optBoolean("includeInNextStipend", true),
                        plannedStipendPayMinor = if (o.has("plannedStipendPayMinor") && !o.isNull("plannedStipendPayMinor")) o.getLong("plannedStipendPayMinor") else null,
                        isSettled = o.optBoolean("isSettled", false),
                        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis())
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
                        accountId = if (o.has("accountId") && !o.isNull("accountId")) o.getLong("accountId") else null,
                        transactionId = if (o.has("transactionId") && !o.isNull("transactionId")) o.getLong("transactionId") else null,
                        note = o.optString("note", ""),
                        timestampEpochMs = o.optLong("timestampEpochMs", System.currentTimeMillis())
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
            loanPayments = loanPayments
        )
    }

    fun transactionsToCsv(
        transactions: List<TransactionItem>,
        currencyCode: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Amount,Currency,Account,To Account,Category,Note")
        for (tx in transactions) {
            val dateStr = Instant.ofEpochMilli(tx.timestampEpochMs).atZone(zoneId).format(csvDateFmt)
            val amountStr = MoneyFormatter.minorToInputString(tx.amountMinor).ifEmpty { "0.00" }
            val fields = listOf(
                dateStr,
                tx.type.label,
                amountStr,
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

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }
}
