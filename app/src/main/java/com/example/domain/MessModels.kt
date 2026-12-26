package com.example.domain

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    BANGLA("bn");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class MainTab {
    DASHBOARD,
    MEALS,
    BAZAR,
    DEPOSITS,
    REPORT
}

data class MemberSettlement(
    val memberId: Long,
    val memberName: String,
    val phone: String,
    val totalDeposit: Double,
    val totalMeals: Double,
    val lunchMeals: Double,
    val dinnerMeals: Double,
    val mealCost: Double,
    val balance: Double,
    val isReceivable: Boolean
)

data class DailyBazarPoint(
    val date: String,
    val dayOfMonth: Int,
    val amount: Double
)

data class MemberMealShare(
    val memberId: Long,
    val memberName: String,
    val totalMeals: Double,
    val percentage: Float
)

data class MonthlySummary(
    val monthKey: String,
    val totalBazarCost: Double,
    val totalDeposits: Double,
    val cashInHand: Double,
    val totalMeals: Double,
    val mealRate: Double,
    val rawMealRate: Double,
    val settlements: List<MemberSettlement>,
    val dailyBazarPoints: List<DailyBazarPoint>,
    val mealShares: List<MemberMealShare>
)

/**
 * API 24-safe date & month utilities using Calendar (no java.time desugaring required).
 */
object MessDateUtils {
    private val englishMonthsShort = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
    private val englishMonthsFull = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    private val banglaMonthsFull = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )
    private val englishWeekdaysShort = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    private val banglaWeekdaysShort = arrayOf("রবি", "সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র", "শনি")

    fun todayDateKey(): String {
        val cal = Calendar.getInstance()
        return formatDateKey(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        return formatMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatMonthKey(year: Int, month1Based: Int): String =
        String.format(Locale.US, "%04d-%02d", year, month1Based.coerceIn(1, 12))

    fun formatDateKey(year: Int, month1Based: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month1Based.coerceIn(1, 12), day.coerceIn(1, 31))

    fun parseMonthKey(monthKey: String): Pair<Int, Int> {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: 12
        return year to month
    }

    fun parseDateKey(dateKey: String): Triple<Int, Int, Int> {
        val parts = dateKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: 12
        val day = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 31) ?: 1
        return Triple(year, month, day)
    }

    fun monthKeyFromDate(dateKey: String): String {
        val (y, m, _) = parseDateKey(dateKey)
        return formatMonthKey(y, m)
    }

    fun daysInMonth(monthKey: String): Int {
        val (year, month) = parseMonthKey(monthKey)
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        val (year, month) = parseMonthKey(monthKey)
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return formatMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun shiftDate(dateKey: String, deltaDays: Int): String {
        val (year, month, day) = parseDateKey(dateKey)
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            add(Calendar.DAY_OF_MONTH, deltaDays)
        }
        return formatDateKey(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun defaultDateForMonth(monthKey: String): String {
        val today = todayDateKey()
        if (monthKeyFromDate(today) == monthKey) return today
        val (year, month) = parseMonthKey(monthKey)
        return formatDateKey(year, month, 1)
    }

    fun formatMonthLabelShort(monthKey: String, language: AppLanguage): String {
        val (year, month) = parseMonthKey(monthKey)
        return if (language == AppLanguage.BANGLA) {
            "${banglaMonthsFull[month - 1]} ${toBanglaDigits(year.toString())}"
        } else {
            "${englishMonthsShort[month - 1]} $year"
        }
    }

    fun formatMonthLabelFull(monthKey: String, language: AppLanguage): String {
        val (year, month) = parseMonthKey(monthKey)
        return if (language == AppLanguage.BANGLA) {
            "${banglaMonthsFull[month - 1]} ${toBanglaDigits(year.toString())}"
        } else {
            "${englishMonthsFull[month - 1]} $year"
        }
    }

    fun formatDateFriendly(dateKey: String, language: AppLanguage): String {
        val (year, month, day) = parseDateKey(dateKey)
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
        val dowIndex = (cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
        return if (language == AppLanguage.BANGLA) {
            "${banglaWeekdaysShort[dowIndex]}, ${toBanglaDigits(day.toString())} ${banglaMonthsFull[month - 1]} ${toBanglaDigits(year.toString())}"
        } else {
            "${englishWeekdaysShort[dowIndex]}, $day ${englishMonthsShort[month - 1]} $year"
        }
    }

    fun formatDayShort(dateKey: String, language: AppLanguage): String {
        val (_, month, day) = parseDateKey(dateKey)
        return if (language == AppLanguage.BANGLA) {
            "${toBanglaDigits(day.toString())} ${banglaMonthsFull[month - 1].take(4)}"
        } else {
            "$day ${englishMonthsShort[month - 1]}"
        }
    }

    fun toBanglaDigits(input: String): String {
        val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(banglaDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }
}

object MessFormatters {
    fun round2(value: Double): Double {
        if (!value.isFinite()) return 0.0
        val rounded = (value * 100.0).roundToInt() / 100.0
        return if (abs(rounded) < 0.005) 0.0 else rounded
    }

    fun formatTaka(amount: Double, showDecimals: Boolean = false, language: AppLanguage = AppLanguage.ENGLISH): String {
        val safe = if (amount.isFinite()) amount else 0.0
        val absVal = abs(safe)
        val formatted = if (showDecimals || (absVal % 1.0) > 0.004 && (absVal % 1.0) < 0.996) {
            String.format(Locale.US, "%,.2f", absVal)
        } else {
            String.format(Locale.US, "%,.0f", absVal)
        }
        val sign = if (safe < -0.004) "-" else ""
        val raw = "${sign}৳$formatted"
        return if (language == AppLanguage.BANGLA) MessDateUtils.toBanglaDigits(raw) else raw
    }

    fun formatTakaExact(amount: Double, language: AppLanguage = AppLanguage.ENGLISH): String {
        val safe = if (amount.isFinite()) round2(amount) else 0.0
        val absVal = abs(safe)
        val sign = if (safe < -0.004) "-" else ""
        val raw = "${sign}৳${String.format(Locale.US, "%,.2f", absVal)}"
        return if (language == AppLanguage.BANGLA) MessDateUtils.toBanglaDigits(raw) else raw
    }

    fun formatSignedTaka(amount: Double, language: AppLanguage = AppLanguage.ENGLISH): String {
        val safe = if (amount.isFinite()) round2(amount) else 0.0
        val absVal = abs(safe)
        val prefix = if (safe >= -0.004) "+৳" else "-৳"
        val raw = "$prefix${String.format(Locale.US, "%,.2f", absVal)}"
        return if (language == AppLanguage.BANGLA) MessDateUtils.toBanglaDigits(raw) else raw
    }

    fun formatMealCount(meals: Double, language: AppLanguage = AppLanguage.ENGLISH): String {
        val safe = if (meals.isFinite()) round2(meals) else 0.0
        val raw = if (abs(safe - safe.roundToInt()) < 0.001) {
            safe.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.1f", safe)
        }
        return if (language == AppLanguage.BANGLA) MessDateUtils.toBanglaDigits(raw) else raw
    }

    fun parseSafePositiveAmount(text: String): Double? {
        val cleaned = text.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (!value.isFinite() || value <= 0.0) return null
        return round2(value)
    }

    fun sanitizeMealValue(value: Double): Double {
        if (!value.isFinite() || value < 0.0) return 0.0
        // Snap to 0.5 increments up to 20.0
        val snapped = (value * 2.0).roundToInt() / 2.0
        return snapped.coerceIn(0.0, 20.0)
    }
}
