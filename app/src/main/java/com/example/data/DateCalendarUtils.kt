package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateCalendarUtils {

    private val monthNamesPt = arrayOf(
        "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
        "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
    )

    private val shortWeekdaysPt = arrayOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")

    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        return toEpochDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun currentYearMonth(): String {
        val cal = Calendar.getInstance()
        return formatYearMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatYearMonth(year: Int, month1To12: Int): String {
        return String.format(Locale.US, "%04d-%02d", year, month1To12)
    }

    fun yearMonthFromEpochDay(epochDay: Long): String {
        val (y, m, _) = fromEpochDay(epochDay)
        return formatYearMonth(y, m)
    }

    fun formatYearMonthDisplay(yearMonth: String): String {
        val parts = yearMonth.split("-")
        if (parts.size != 2) return yearMonth
        val year = parts[0].toIntOrNull() ?: 2026
        val month = (parts[1].toIntOrNull() ?: 1).coerceIn(1, 12)
        return "${monthNamesPt[month - 1]} $year"
    }

    fun shiftYearMonth(yearMonth: String, deltaMonths: Int): String {
        val parts = yearMonth.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return formatYearMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun toEpochDay(year: Int, month1To12: Int, dayOfMonth: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month1To12 - 1, dayOfMonth, 0, 0, 0)
        }
        return cal.timeInMillis / 86_400_000L
    }

    fun fromEpochDay(epochDay: Long): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * 86_400_000L
        }
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatEpochDayPt(epochDay: Long): String {
        val (y, m, d) = fromEpochDay(epochDay)
        val monthShort = monthNamesPt[(m - 1).coerceIn(0, 11)].take(3)
        return String.format(Locale.forLanguageTag("pt-BR"), "%02d de %s, %04d", d, monthShort, y)
    }

    fun formatIsoDate(epochDay: Long): String {
        val (y, m, d) = fromEpochDay(epochDay)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    fun todayIsoDate(): String = formatIsoDate(todayEpochDay())

    fun parseIsoOrBrDateToEpochDay(raw: String): Long? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        // 1. YYYY-MM-DD
        if (clean.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
            val parts = clean.split("-")
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            return toEpochDay(y, m, d)
        }
        // 2. DD/MM/YYYY
        if (clean.matches(Regex("\\d{2}/\\d{2}/\\d{4}"))) {
            val parts = clean.split("/")
            val d = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val y = parts[2].toIntOrNull() ?: return null
            return toEpochDay(y, m, d)
        }
        // 3. 8 digits DDMMYYYY
        val digits = clean.filter { it.isDigit() }
        if (digits.length == 8) {
            val d = digits.substring(0, 2).toIntOrNull() ?: return null
            val m = digits.substring(2, 4).toIntOrNull() ?: return null
            val y = digits.substring(4, 8).toIntOrNull() ?: return null
            if (m in 1..12 && d in 1..31) {
                return toEpochDay(y, m, d)
            }
        }
        // 4. "DD de Mmm, YYYY" formatted Pt date
        val matchPt = Regex("(\\d{1,2})\\s+de\\s+([A-Za-zÀ-ÿ]{3})[^0-9]*(\\d{4})").find(clean)
        if (matchPt != null) {
            val d = matchPt.groupValues[1].toIntOrNull() ?: return null
            val mShort = matchPt.groupValues[2].lowercase(Locale.ROOT)
            val y = matchPt.groupValues[3].toIntOrNull() ?: return null
            val mIdx = monthNamesPt.indexOfFirst { it.take(3).lowercase(Locale.ROOT) == mShort }
            if (mIdx >= 0) {
                return toEpochDay(y, mIdx + 1, d)
            }
        }
        return null
    }

    fun currentTimeHHmm(): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date())
    }

    fun formatTime(hour: Int, minute: Int): String {
        return String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    }

    fun weekdayNamesShort(): List<String> = shortWeekdaysPt.toList()

    fun daysInMonth(year: Int, month1To12: Int): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, (month1To12 - 1).coerceIn(0, 11), 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /**
     * Generates a list of calendar cells for a given YYYY-MM month.
     * Null entries represent leading empty days before day 1 of the month.
     */
    fun buildMonthCalendarGrid(yearMonth: String): List<Long?> {
        val parts = yearMonth.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)

        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, 1)
        }
        val firstDayOfWeekIndex = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0 = Sunday .. 6 = Saturday
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val cells = mutableListOf<Long?>()
        repeat(firstDayOfWeekIndex.coerceAtLeast(0)) {
            cells.add(null)
        }
        for (day in 1..daysInMonth) {
            cells.add(toEpochDay(year, month, day))
        }
        return cells
    }

    fun epochMillisForAlarm(epochDay: Long, hour: Int, minute: Int): Long {
        val (y, m, d) = fromEpochDay(epochDay)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, d)
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun nextDueAlarmMillis(dueDayOfMonth: Int, reminderDaysBefore: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, dueDayOfMonth.coerceIn(1, maxDay))
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, -reminderDaysBefore.coerceIn(0, 15))
        }
        if (target.timeInMillis <= now.timeInMillis) {
            target.add(Calendar.MONTH, 1)
        }
        return target.timeInMillis
    }

    fun currentTimestampLabel(): String {
        val sdf = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR"))
        return sdf.format(Date())
    }
}
