package com.example.util

import kotlin.math.abs

object TerbilangHelper {
    private val satuan = arrayOf(
        "", "satu", "dua", "tiga", "empat", "lima",
        "enam", "tujuh", "delapan", "sembilan", "sepuluh", "sebelas"
    )

    fun toWords(amount: Long): String {
        if (amount == 0L) return "nol"
        val value = abs(amount)
        val prefix = if (amount < 0L) "minus " else ""
        return (prefix + convert(value).trim().replace(Regex("\\s+"), " ")).trim()
    }

    fun qrisConfirmationSpeech(amountRupiah: Long): String {
        val nominalWords = toWords(amountRupiah.coerceAtLeast(0L))
        return "Pembayaran QRIS diterima, sejumlah $nominalWords rupiah"
    }

    private fun convert(n: Long): String = when {
        n < 12L -> satuan[n.toInt()]
        n < 20L -> "${satuan[(n - 10L).toInt()]} belas"
        n < 100L -> "${satuan[(n / 10L).toInt()]} puluh ${convert(n % 10L)}".trim()
        n < 200L -> "seratus ${convert(n - 100L)}".trim()
        n < 1_000L -> "${satuan[(n / 100L).toInt()]} ratus ${convert(n % 100L)}".trim()
        n < 2_000L -> "seribu ${convert(n - 1_000L)}".trim()
        n < 1_000_000L -> "${convert(n / 1_000L)} ribu ${convert(n % 1_000L)}".trim()
        n < 1_000_000_000L -> "${convert(n / 1_000_000L)} juta ${convert(n % 1_000_000L)}".trim()
        n < 1_000_000_000_000L -> "${convert(n / 1_000_000_000L)} miliar ${convert(n % 1_000_000_000L)}".trim()
        else -> "${convert(n / 1_000_000_000_000L)} triliun ${convert(n % 1_000_000_000_000L)}".trim()
    }
}
