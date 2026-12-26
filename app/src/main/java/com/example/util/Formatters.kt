package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Formatters {
    private val indonesiaLocale = Locale.forLanguageTag("id-ID")
    private val jakartaTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")

    private val currencyFormatTl = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(indonesiaLocale)
    }

    private fun dateFormatTl(
        pattern: String,
        locale: Locale,
        tz: TimeZone = jakartaTimeZone
    ): ThreadLocal<SimpleDateFormat> = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat(pattern, locale).apply {
            timeZone = tz
        }
    }

    private val jakartaYmdTl = dateFormatTl("yyyy-MM-dd", Locale.US, jakartaTimeZone)
    private val utcYmdTl = dateFormatTl("yyyy-MM-dd", Locale.US, utcTimeZone)
    private val ddMmmYyyyTl = dateFormatTl("dd MMM yyyy", indonesiaLocale)
    private val ddMmmTl = dateFormatTl("dd MMM", indonesiaLocale)
    private val fullIndonesianTl = dateFormatTl("EEEE, dd MMMM yyyy", indonesiaLocale)
    private val timeColonTl = dateFormatTl("HH:mm", indonesiaLocale)
    private val timeDotTl = dateFormatTl("HH.mm", indonesiaLocale)
    private val dateTimeTl = dateFormatTl("dd MMM yyyy HH:mm", indonesiaLocale)
    private val monthYearTl = dateFormatTl("MMMM yyyy", indonesiaLocale)
    private val shortMonthTl = dateFormatTl("MMM", indonesiaLocale)
    private val eeeDdMmmYyyyTl = dateFormatTl("EEE, dd MMM yyyy", indonesiaLocale)

    private fun formatNumber(value: Long): String =
        (currencyFormatTl.get() ?: NumberFormat.getNumberInstance(indonesiaLocale)).format(value)

    fun formatRupiah(amount: Long, withPrefix: Boolean = true): String {
        val absValue = kotlin.math.abs(amount)
        val formatted = formatNumber(absValue)
        return when {
            amount < 0 && withPrefix -> "-Rp $formatted"
            amount < 0 -> "-$formatted"
            withPrefix -> "Rp $formatted"
            else -> formatted
        }
    }

    fun formatRupiahNoSpace(amount: Long): String {
        val absValue = kotlin.math.abs(amount)
        val formatted = formatNumber(absValue)
        return if (amount < 0) "-Rp$formatted" else "Rp$formatted"
    }

    fun formatCompactRupiah(amount: Long): String {
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            abs >= 1_000_000_000 -> "${sign}${String.format(indonesiaLocale, "%.1f", abs / 1_000_000_000.0)}M"
            abs >= 1_000_000 -> "${sign}${String.format(indonesiaLocale, "%.1f", abs / 1_000_000.0)}jt"
            abs >= 1_000 -> "${sign}${abs / 1_000}rb"
            else -> "${sign}$abs"
        }
    }

    fun todayDateKey(): String = dateKeyFromMillis(System.currentTimeMillis())

    /**
     * Returns milliseconds remaining until the next 00:00:00.050 WIB (Asia/Jakarta)
     * so timers reliably fire just after midnight with zero busy-polling.
     */
    fun millisUntilNextJakartaMidnight(nowMillis: Long = System.currentTimeMillis()): Long {
        val nextMidnight = Calendar.getInstance(jakartaTimeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 50)
        }
        return (nextMidnight.timeInMillis - nowMillis).coerceAtLeast(1_000L)
    }

    fun dateKeyFromMillis(millis: Long): String {
        return jakartaYmdTl.get()!!.format(Date(millis))
    }

    fun millisFromDateKey(dateKey: String): Long {
        return try {
            val parsed = jakartaYmdTl.get()!!.parse(dateKey) ?: return System.currentTimeMillis()
            val now = Calendar.getInstance(jakartaTimeZone)
            val cal = Calendar.getInstance(jakartaTimeZone).apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, now.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, now.get(Calendar.MINUTE))
                set(Calendar.SECOND, now.get(Calendar.SECOND))
            }
            cal.timeInMillis
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    fun formatDateIndonesian(dateKey: String): String {
        return try {
            val date = jakartaYmdTl.get()!!.parse(dateKey) ?: return dateKey
            ddMmmYyyyTl.get()!!.format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatDateShort(dateKey: String): String {
        return try {
            val date = jakartaYmdTl.get()!!.parse(dateKey) ?: return dateKey
            ddMmmTl.get()!!.format(date).replace(".", "")
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatDateFullIndonesian(dateKey: String): String {
        return try {
            val date = jakartaYmdTl.get()!!.parse(dateKey) ?: return dateKey
            fullIndonesianTl.get()!!.format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatTimeFromMillis(millis: Long): String {
        if (millis <= 0L) return ""
        return timeColonTl.get()!!.format(Date(millis))
    }

    fun formatTimeDotFromMillis(millis: Long): String {
        if (millis <= 0L) return ""
        return timeDotTl.get()!!.format(Date(millis))
    }

    fun formatDateTimeFromMillis(millis: Long): String {
        if (millis <= 0L) return ""
        return dateTimeTl.get()!!.format(Date(millis))
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance(jakartaTimeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return monthYearTl.get()!!.format(cal.time)
    }

    fun monthPrefix(year: Int, monthZeroBased: Int): String {
        return String.format(Locale.US, "%04d-%02d", year, monthZeroBased + 1)
    }

    fun currentYear(): Int = Calendar.getInstance(jakartaTimeZone).get(Calendar.YEAR)

    fun currentMonthZeroBased(): Int = Calendar.getInstance(jakartaTimeZone).get(Calendar.MONTH)

    fun shortMonthLabel(monthZeroBased: Int): String {
        val cal = Calendar.getInstance(jakartaTimeZone).apply {
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return shortMonthTl.get()!!.format(cal.time)
    }

    fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        return try {
            val parser = jakartaYmdTl.get()!!
            val parsed = parser.parse(dateKey) ?: return dateKey
            val cal = Calendar.getInstance(jakartaTimeZone).apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, deltaDays)
            }
            parser.format(cal.time)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun daysBetween(olderDateKey: String, newerDateKey: String): Int {
        return try {
            val parser = jakartaYmdTl.get()!!
            val older = parser.parse(olderDateKey) ?: return 0
            val newer = parser.parse(newerDateKey) ?: return 0
            val calOlder = Calendar.getInstance(jakartaTimeZone).apply {
                time = older
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val calNewer = Calendar.getInstance(jakartaTimeZone).apply {
                time = newer
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val diffMillis = calNewer.timeInMillis - calOlder.timeInMillis
            kotlin.math.round(diffMillis / 86_400_000.0).toInt()
        } catch (_: Exception) {
            0
        }
    }

    fun dateKeyToUtcMidnightMillis(dateKey: String): Long {
        return try {
            utcYmdTl.get()!!.parse(dateKey)?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    fun utcMidnightMillisToDateKey(utcMillis: Long): String {
        return utcYmdTl.get()!!.format(Date(utcMillis))
    }

    fun formatCardDateLabel(dateKey: String, todayKey: String = todayDateKey()): String {
        val yesterdayKey = shiftDateKey(todayKey, -1)
        return when (dateKey) {
            todayKey -> "Hari Ini"
            yesterdayKey -> "Kemarin"
            else -> try {
                val date = jakartaYmdTl.get()!!.parse(dateKey) ?: return dateKey
                eeeDdMmmYyyyTl.get()!!.format(date).replace(".", "")
            } catch (_: Exception) {
                dateKey
            }
        }
    }

    /**
     * Converts a non-negative Rupiah amount into Indonesian words with capitalized first letter,
     * e.g. 1_500_000L -> "Satu juta lima ratus ribu rupiah". Returns empty string for 0.
     */
    fun numberToIndonesianWords(amount: Long): String {
        if (amount <= 0L) return ""
        val words = convertToIndonesianWords(amount).trim().replace(Regex("\\s+"), " ")
        if (words.isEmpty()) return ""
        val capitalized = words.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(indonesiaLocale) else ch.toString()
        }
        return "$capitalized rupiah"
    }

    private val indonesianSmallWords = arrayOf(
        "", "satu", "dua", "tiga", "empat", "lima",
        "enam", "tujuh", "delapan", "sembilan", "sepuluh", "sebelas"
    )

    private fun convertToIndonesianWords(n: Long): String {
        return when {
            n < 12L -> indonesianSmallWords[n.toInt()]
            n < 20L -> "${convertToIndonesianWords(n - 10L)} belas"
            n < 100L -> {
                val tens = convertToIndonesianWords(n / 10L)
                val rem = n % 10L
                if (rem == 0L) "$tens puluh" else "$tens puluh ${convertToIndonesianWords(rem)}"
            }
            n < 200L -> {
                val rem = n - 100L
                if (rem == 0L) "seratus" else "seratus ${convertToIndonesianWords(rem)}"
            }
            n < 1_000L -> {
                val hundreds = convertToIndonesianWords(n / 100L)
                val rem = n % 100L
                if (rem == 0L) "$hundreds ratus" else "$hundreds ratus ${convertToIndonesianWords(rem)}"
            }
            n < 2_000L -> {
                val rem = n - 1_000L
                if (rem == 0L) "seribu" else "seribu ${convertToIndonesianWords(rem)}"
            }
            n < 1_000_000L -> {
                val thousands = convertToIndonesianWords(n / 1_000L)
                val rem = n % 1_000L
                if (rem == 0L) "$thousands ribu" else "$thousands ribu ${convertToIndonesianWords(rem)}"
            }
            n < 1_000_000_000L -> {
                val millions = convertToIndonesianWords(n / 1_000_000L)
                val rem = n % 1_000_000L
                if (rem == 0L) "$millions juta" else "$millions juta ${convertToIndonesianWords(rem)}"
            }
            n < 1_000_000_000_000L -> {
                val billions = convertToIndonesianWords(n / 1_000_000_000L)
                val rem = n % 1_000_000_000L
                if (rem == 0L) "$billions miliar" else "$billions miliar ${convertToIndonesianWords(rem)}"
            }
            else -> {
                val trillions = convertToIndonesianWords(n / 1_000_000_000_000L)
                val rem = n % 1_000_000_000_000L
                if (rem == 0L) "$trillions triliun" else "$trillions triliun ${convertToIndonesianWords(rem)}"
            }
        }
    }

    fun formatQty(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            String.format(indonesiaLocale, "%.2f", value).trimEnd('0').trimEnd(',')
        }
    }
}
