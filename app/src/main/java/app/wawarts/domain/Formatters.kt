package app.wawarts.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

object MoneyFormatter {
    const val MAX_MONEY_MINOR: Long = 1_000_000_000_000_00L

    private val wholeFormat = ThreadLocal.withInitial {
        DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
    }

    fun format(
        minor: Long,
        symbol: String,
        hide: Boolean = false,
        showDecimalsIfZero: Boolean = true,
        showPlusSign: Boolean = false
    ): String {
        if (hide) return "$symbol••••"
        val neg = minor < 0L
        val absMinor = if (minor == Long.MIN_VALUE) Long.MAX_VALUE else abs(minor)
        val whole = absMinor / 100L
        val cents = absMinor % 100L
        val wholeStr = wholeFormat.get()!!.format(whole)
        val numberStr = if (cents == 0L && !showDecimalsIfZero) {
            wholeStr
        } else {
            "$wholeStr${String.format(Locale.US, ".%02d", cents)}"
        }
        val sign = when {
            neg -> "−"
            showPlusSign && minor > 0L -> "+"
            else -> ""
        }
        return "$sign$symbol$numberStr"
    }

    fun formatCompact(minor: Long, symbol: String, hide: Boolean = false): String {
        if (hide) return "$symbol•••"
        val neg = minor < 0L
        val absMinor = if (minor == Long.MIN_VALUE) Long.MAX_VALUE else abs(minor)
        val absMajor = absMinor / 100.0
        val sign = if (neg) "−" else ""
        return when {
            absMajor >= 1_000_000 -> String.format(Locale.US, "%s%s%.1fM", sign, symbol, absMajor / 1_000_000.0)
            absMajor >= 10_000 -> String.format(Locale.US, "%s%s%.1fk", sign, symbol, absMajor / 1_000.0)
            absMajor >= 1_000 -> String.format(Locale.US, "%s%s%.1fk", sign, symbol, absMajor / 1_000.0)
            else -> "$sign$symbol${wholeFormat.get()!!.format(absMinor / 100L)}"
        }
    }

    /**
     * Parses user input string like "1,250.50" or "500" into integer centavos (minor units).
     * Caps values at [MAX_MONEY_MINOR] to prevent 64-bit Long overflow.
     */
    fun parseToMinor(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toBigDecimalOrNull() ?: return null
        if (parsed.signum() < 0) return null
        return try {
            val minor = parsed.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
            if (minor > MAX_MONEY_MINOR) null else minor
        } catch (_: ArithmeticException) {
            null
        }
    }

    /**
     * Parses signed user input like "-250.50" or "1,000" into signed integer minor units,
     * capped within [-MAX_MONEY_MINOR, MAX_MONEY_MINOR].
     */
    fun parseSignedMinor(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "").replace(" ", "").replace('−', '-')
        if (cleaned.isEmpty()) return null
        val neg = cleaned.startsWith("-")
        val unsigned = if (neg) cleaned.substring(1) else cleaned
        if (unsigned.isEmpty() || unsigned.startsWith("-") || unsigned.startsWith("+")) return null
        val absMinor = parseToMinor(unsigned) ?: return null
        return if (neg) -absMinor else absMinor
    }

    fun minorToInputString(minor: Long): String {
        if (minor == 0L) return ""
        val absMinor = if (minor == Long.MIN_VALUE) Long.MAX_VALUE else abs(minor)
        val whole = absMinor / 100L
        val cents = absMinor % 100L
        return if (cents == 0L) "$whole" else String.format(Locale.US, "%d.%02d", whole, cents)
    }

    fun minorToSignedInputString(minor: Long): String {
        if (minor == 0L) return ""
        val unsigned = minorToInputString(minor)
        return if (minor < 0L) "-$unsigned" else unsigned
    }
}

object DateFormatters {
    private val dateHeaderFmt = DateTimeFormatter.ofPattern("EEE, MMM d")
    private val dateHeaderYearFmt = DateTimeFormatter.ofPattern("MMM d, yyyy")
    private val shortDateFmt = DateTimeFormatter.ofPattern("MMM d")
    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
    private val isoDateFmt = DateTimeFormatter.ISO_LOCAL_DATE

    fun formatDayHeader(date: LocalDate, today: LocalDate = LocalDate.now()): String {
        return when (date) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> if (date.year == today.year) date.format(dateHeaderFmt) else date.format(dateHeaderYearFmt)
        }
    }

    fun formatTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime().format(timeFmt)

    fun formatShortDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(shortDateFmt)

    fun formatIsoDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(isoDateFmt)

    fun parseIsoDate(raw: String): Long? = try {
        LocalDate.parse(raw.trim(), isoDateFmt).toEpochDay()
    } catch (_: Exception) {
        null
    }

    fun dueBadgeText(dueEpochDay: Long?, today: LocalDate = LocalDate.now()): Pair<String, DueUrgency>? {
        if (dueEpochDay == null) return null
        val diff = ChronoUnit.DAYS.between(today, LocalDate.ofEpochDay(dueEpochDay))
        return when {
            diff < 0 -> "${abs(diff)}d overdue" to DueUrgency.OVERDUE
            diff == 0L -> "Due today" to DueUrgency.SOON
            diff <= 5L -> "Due in ${diff}d" to DueUrgency.SOON
            else -> "Due ${formatShortDate(dueEpochDay)}" to DueUrgency.NORMAL
        }
    }
}

enum class DueUrgency {
    NORMAL, SOON, OVERDUE
}
