package app.wawarts.platform

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.wawarts.MainActivity
import app.wawarts.R
import app.wawarts.data.db.WawartsDatabase
import app.wawarts.domain.BillCadence
import app.wawarts.domain.FinanceEngine
import app.wawarts.domain.LoanDirection
import app.wawarts.domain.LoanRepaymentType
import app.wawarts.domain.MoneyFormatter
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

class DueDateReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private data class DueObligation(
        val label: String,
        val amountMinor: Long,
        val dueEpochDay: Long
    )

    override suspend fun doWork(): Result {
        val db = WawartsDatabase.getInstance(applicationContext)
        val settings = db.settingsDao().get() ?: return Result.success()
        if (!settings.remindersEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val today = LocalDate.now()
        val todayEpochDay = today.toEpochDay()
        val leadDays = settings.reminderDaysBefore.coerceIn(0, 14).toLong()
        val horizonEpochDay = todayEpochDay + leadDays

        val dueItems = mutableListOf<DueObligation>()

        // 1. Check open BORROWED loans due within the reminder window
        val loans = db.loanDao().getAll()
        val paidByLoan = db.loanPaymentDao().getAll()
            .groupBy { it.loanId }
            .mapValues { (_, payments) -> payments.sumOf { it.amountMinor } }

        for (loan in loans) {
            if (loan.isSettled) continue
            if (LoanDirection.fromString(loan.direction) != LoanDirection.BORROWED) continue
            val dueDay = loan.dueDateEpochDay ?: continue
            if (dueDay > horizonEpochDay) continue

            val paid = paidByLoan[loan.id] ?: 0L
            val remaining = max(0L, loan.principalMinor - paid)
            if (remaining <= 0L) continue

            val dueMinor = if (LoanRepaymentType.fromString(loan.repaymentType) == LoanRepaymentType.INSTALLMENT) {
                val perInstallment = loan.installmentAmountMinor?.takeIf { it > 0L }
                    ?: ceil(loan.principalMinor.toDouble() / max(1, loan.installmentCount).toDouble()).toLong()
                min(perInstallment, remaining)
            } else {
                remaining
            }

            val label = if (loan.title.isNotBlank()) {
                "${loan.counterpartyName} · ${loan.title}"
            } else {
                loan.counterpartyName
            }
            dueItems.add(DueObligation(label = label, amountMinor = dueMinor, dueEpochDay = dueDay))
        }

        // 2. Check active recurring bills with reminders enabled
        val bills = db.recurringBillDao().getAll()
        for (bill in bills) {
            if (!bill.isActive || !bill.reminderEnabled) continue
            val nextDue = FinanceEngine.computeNextBillDueEpochDay(
                dueDayOfMonth = bill.dueDayOfMonth,
                cadence = BillCadence.fromString(bill.cadence),
                lastPaidEpochMs = bill.lastPaidEpochMs,
                today = today
            )
            if (nextDue <= horizonEpochDay) {
                dueItems.add(
                    DueObligation(
                        label = bill.name,
                        amountMinor = bill.amountMinor,
                        dueEpochDay = nextDue
                    )
                )
            }
        }

        if (dueItems.isEmpty()) return Result.success()

        dueItems.sortBy { it.dueEpochDay }
        val totalCount = dueItems.size
        val overdueCount = dueItems.count { it.dueEpochDay < todayEpochDay }
        val totalDueMinor = dueItems.sumOf { it.amountMinor }

        val title = when {
            overdueCount > 0 && overdueCount == totalCount -> {
                "$overdueCount overdue ${if (overdueCount == 1) "payment" else "payments"}"
            }
            overdueCount > 0 -> {
                "$overdueCount overdue · $totalCount due soon"
            }
            else -> {
                "$totalCount upcoming ${if (totalCount == 1) "due date" else "due dates"}"
            }
        }

        val amountSummary = if (settings.hideBalances) {
            "Tap to review your upcoming obligations"
        } else {
            val formattedTotal = MoneyFormatter.format(
                minor = totalDueMinor,
                symbol = settings.currencySymbol,
                hide = false,
                showDecimalsIfZero = false
            )
            val previewNames = dueItems.take(2).joinToString(", ") { it.label }
            val extra = if (totalCount > 2) " +${totalCount - 2} more" else ""
            "Total due: $formattedTotal ($previewNames$extra)"
        }

        ReminderScheduler.createNotificationChannel(applicationContext)

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            applicationContext,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_wawarts)
            .setContentTitle(title)
            .setContentText(amountSummary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(amountSummary))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(applicationContext)
                .notify(ReminderScheduler.NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently; fail gracefully.
        }

        return Result.success()
    }
}
