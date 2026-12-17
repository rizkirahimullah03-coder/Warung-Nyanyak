package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val indonesiaLocale = Locale.forLanguageTag("id-ID")
    private val currencyFormat = NumberFormat.getNumberInstance(indonesiaLocale)

    fun formatRupiah(amount: Long, withPrefix: Boolean = true): String {
        val absValue = kotlin.math.abs(amount)
        val formatted = currencyFormat.format(absValue)
        return when {
            amount < 0 && withPrefix -> "-Rp $formatted"
            amount < 0 -> "-$formatted"
            withPrefix -> "Rp $formatted"
            else -> formatted
        }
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

    fun dateKeyFromMillis(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun millisFromDateKey(dateKey: String): Long {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val parsed = sdf.parse(dateKey) ?: return System.currentTimeMillis()
            val cal = Calendar.getInstance().apply {
                time = parsed
                val now = Calendar.getInstance()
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
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            val formatter = SimpleDateFormat("dd MMM yyyy", indonesiaLocale)
            formatter.format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatDateFullIndonesian(dateKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            val formatter = SimpleDateFormat("EEEE, dd MMMM yyyy", indonesiaLocale)
            formatter.format(date)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatTimeFromMillis(millis: Long): String {
        if (millis <= 0L) return ""
        val formatter = SimpleDateFormat("HH:mm", indonesiaLocale)
        return formatter.format(Date(millis))
    }

    fun formatDateTimeFromMillis(millis: Long): String {
        if (millis <= 0L) return ""
        val formatter = SimpleDateFormat("dd MMM yyyy HH:mm", indonesiaLocale)
        return formatter.format(Date(millis))
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", indonesiaLocale).format(cal.time)
    }

    fun monthPrefix(year: Int, monthZeroBased: Int): String {
        return String.format(Locale.US, "%04d-%02d", year, monthZeroBased + 1)
    }

    fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    fun currentMonthZeroBased(): Int = Calendar.getInstance().get(Calendar.MONTH)

    fun shortMonthLabel(monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMM", indonesiaLocale).format(cal.time)
    }
}
