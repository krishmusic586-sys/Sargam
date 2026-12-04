package com.sargam.player.domain.util

import com.sargam.player.core.logging.AppLog
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class ParsedReleaseDate(
    val formattedDate: String,
    val timestampMs: Long,
    val daysAgo: Int
)

object ReleaseDateUtil {

    private val MONTH_MAP = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12
    )

    /**
     * Parses release dates from YouTube Music subtitle runs, release date headers, or relative labels.
     * Returns null for bare years like "2026" or "Album • 2026", strictly enforcing the date confirmation rule.
     */
    fun parseReleaseDate(text: String?, referenceNowMs: Long = System.currentTimeMillis()): ParsedReleaseDate? {
        if (text.isNullOrBlank()) return null
        val clean = text.trim().lowercase(Locale.ENGLISH)

        // Rule: Never trust a bare year like "2026" or "Album • 2026"
        val bareYearRegex = Regex("""^(?:album|single|ep)?\s*(?:[•·\-])?\s*(?:19\d\d|20\d\d)\s*$""")
        if (bareYearRegex.matches(clean)) {
            return null
        }

        val refCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = referenceNowMs
        }
        val currentYear = refCal.get(Calendar.YEAR)

        // 1. Check relative date formats: "X hours ago", "X days ago", "X weeks ago", "X months ago", "yesterday"
        val relativeDays = parseRelativeDays(clean)
        if (relativeDays != null) {
            val dateCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = referenceNowMs
                add(Calendar.DAY_OF_YEAR, -relativeDays)
            }
            val formatted = String.format(
                Locale.ENGLISH,
                "%s %02d, %d",
                getMonthName(dateCal.get(Calendar.MONTH) + 1),
                dateCal.get(Calendar.DAY_OF_MONTH),
                dateCal.get(Calendar.YEAR)
            )
            return ParsedReleaseDate(formatted, dateCal.timeInMillis, relativeDays)
        }

        // 2. Format: "October 28, 2026" or "Oct 28, 2026" or "28 Oct 2026" or "28 October 2026"
        val monthDayYearRegex = Regex("""([a-z]+)\s+([0-9]{1,2})(?:st|nd|rd|th)?,?\s+([0-9]{4})""")
        val mdyMatch = monthDayYearRegex.find(clean)
        if (mdyMatch != null) {
            val monthStr = mdyMatch.groupValues[1]
            val day = mdyMatch.groupValues[2].toIntOrNull() ?: 1
            val year = mdyMatch.groupValues[3].toIntOrNull() ?: currentYear
            val month = MONTH_MAP[monthStr]
            if (month != null) {
                return buildResult(year, month, day, referenceNowMs)
            }
        }

        val dayMonthYearRegex = Regex("""([0-9]{1,2})(?:st|nd|rd|th)?\s+([a-z]+),?\s+([0-9]{4})""")
        val dmyMatch = dayMonthYearRegex.find(clean)
        if (dmyMatch != null) {
            val day = dmyMatch.groupValues[1].toIntOrNull() ?: 1
            val monthStr = dmyMatch.groupValues[2]
            val year = dmyMatch.groupValues[3].toIntOrNull() ?: currentYear
            val month = MONTH_MAP[monthStr]
            if (month != null) {
                return buildResult(year, month, day, referenceNowMs)
            }
        }

        // 3. Format: "October 2026" or "Oct 2026" (month + year without exact day -> assume 15th)
        val monthYearRegex = Regex("""([a-z]+)\s+([0-9]{4})""")
        val myMatch = monthYearRegex.find(clean)
        if (myMatch != null) {
            val monthStr = myMatch.groupValues[1]
            val year = myMatch.groupValues[2].toIntOrNull() ?: currentYear
            val month = MONTH_MAP[monthStr]
            if (month != null) {
                return buildResult(year, month, 15, referenceNowMs)
            }
        }

        // 4. ISO format: "2026-10-28" or "2026/10/28"
        val isoRegex = Regex("""([0-9]{4})[-/]([0-9]{1,2})[-/]([0-9]{1,2})""")
        val isoMatch = isoRegex.find(clean)
        if (isoMatch != null) {
            val year = isoMatch.groupValues[1].toIntOrNull() ?: currentYear
            val month = isoMatch.groupValues[2].toIntOrNull() ?: 1
            val day = isoMatch.groupValues[3].toIntOrNull() ?: 1
            return buildResult(year, month, day, referenceNowMs)
        }

        return null
    }

    private fun parseRelativeDays(text: String): Int? {
        if (text.contains("yesterday")) return 1
        if (text.contains("today") || text.contains("hour") || text.contains("minute")) return 0

        val daysMatch = Regex("""([0-9]+)\s*days?\s*ago""").find(text)
        if (daysMatch != null) {
            return daysMatch.groupValues[1].toIntOrNull()
        }

        val weeksMatch = Regex("""([0-9]+)\s*weeks?\s*ago""").find(text)
        if (weeksMatch != null) {
            val weeks = weeksMatch.groupValues[1].toIntOrNull() ?: return null
            return weeks * 7
        }

        val monthsMatch = Regex("""([0-9]+)\s*months?\s*ago""").find(text)
        if (monthsMatch != null) {
            val months = monthsMatch.groupValues[1].toIntOrNull() ?: return null
            return months * 30
        }

        return null
    }

    private fun buildResult(year: Int, month: Int, day: Int, referenceNowMs: Long): ParsedReleaseDate {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val diffMs = referenceNowMs - cal.timeInMillis
        val daysAgo = (diffMs / (24L * 3600 * 1000L)).toInt()
        val formatted = String.format(Locale.ENGLISH, "%s %02d, %d", getMonthName(month), day, year)
        return ParsedReleaseDate(formatted, cal.timeInMillis, daysAgo)
    }

    private fun getMonthName(month1Based: Int): String {
        return when (month1Based) {
            1 -> "Jan"
            2 -> "Feb"
            3 -> "Mar"
            4 -> "Apr"
            5 -> "May"
            6 -> "Jun"
            7 -> "Jul"
            8 -> "Aug"
            9 -> "Sep"
            10 -> "Oct"
            11 -> "Nov"
            12 -> "Dec"
            else -> "Unknown"
        }
    }
}
