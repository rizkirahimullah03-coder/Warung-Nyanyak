package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Variabel warna terpusat (setara CSS variables) untuk Kas Warung Nyanyak.
 * Ubah nilai hex di objek ini untuk memperbarui tampilan seluruh aplikasi secara konsisten.
 */
object WarungColorVars {
    // --- Mode Terang ---
    val LightPrimary = Color(0xFFB3342F)            // Merah bata: header, tombol utama, menu aktif
    val LightPrimaryDark = Color(0xFF7F1F1C)        // Merah bata gelap: tekan/hover, judul penting
    val LightPrimarySoft = Color(0xFFF9EAEA)        // Latar halus tombol/chip aktif
    val LightPrimaryInk = Color(0xFF5A1513)

    val LightGoldAccent = Color(0xFFE3B04B)         // Emas lembut: ikon, garis, lencana
    val LightGoldText = Color(0xFF8A5E0B)           // Emas gelap kontras WCAG AA di atas putih/krem
    val LightGoldContainer = Color(0xFFFDF5E2)

    val LightBackground = Color(0xFFFAF6F0)         // Krem hangat: latar halaman
    val LightCard = Color(0xFFFFFFFF)               // Putih: kartu dengan bayangan tipis
    val LightSurfaceVariant = Color(0xFFF4EDE4)     // Krem sekunder untuk baris dalam kartu
    val LightDivider = Color(0xFFEBE3DA)            // Garis pemisah hangat
    val LightTextPrimary = Color(0xFF2B2220)        // Cokelat tua: teks utama
    val LightTextSecondary = Color(0xFF756864)      // Teks pendukung (WCAG AA di atas putih & krem)
    val LightDisabledCard = Color(0xFFEAE6E2)       // Kartu abu-abu untuk menu Habis

    val LightIncome = Color(0xFF2F8F6B)             // Hijau daun: pemasukan
    val LightIncomeContainer = Color(0xFFE7F5EF)
    val LightIncomeText = Color(0xFF216A4E)         // Hijau gelap kontras WCAG AA untuk teks kecil

    val LightExpense = Color(0xFFD9593D)            // Terakota: pengeluaran
    val LightExpenseContainer = Color(0xFFFCECE8)
    val LightExpenseText = Color(0xFFA83921)        // Terakota gelap kontras WCAG AA untuk teks kecil

    val LightWarning = Color(0xFFF2B63D)            // Kuning: peringatan
    val LightWarningContainer = Color(0xFFFEF6E2)
    val LightWarningText = Color(0xFF875B06)

    val LightInfo = Color(0xFF4A86B8)               // Biru lembut: info
    val LightInfoContainer = Color(0xFFEBF3FA)
    val LightInfoText = Color(0xFF2B5B84)

    // --- Mode Gelap ---
    val DarkBackground = Color(0xFF1B1615)          // Latar gelap hangat
    val DarkCard = Color(0xFF261F1D)                // Kartu gelap
    val DarkSurfaceVariant = Color(0xFF322927)
    val DarkDivider = Color(0xFF3E3330)
    val DarkTextPrimary = Color(0xFFF4ECE6)         // Teks utama terang hangat
    val DarkTextSecondary = Color(0xFFB5A8A2)       // Teks pendukung gelap
    val DarkDisabledCard = Color(0xFF2F2A28)        // Kartu abu-abu gelap untuk menu Habis

    val DarkPrimary = Color(0xFFD9534E)             // Merah bata terang untuk mode gelap
    val DarkPrimaryDark = Color(0xFF9F2B27)
    val DarkPrimaryContainer = Color(0xFF4B201E)
    val DarkPrimaryInk = Color(0xFFFFD9D7)

    val DarkGoldAccent = Color(0xFFE8BE63)          // Aksen emas mode gelap
    val DarkGoldContainer = Color(0xFF3B2E13)

    val DarkIncome = Color(0xFF4DB68D)              // Hijau pemasukan mode gelap
    val DarkIncomeContainer = Color(0xFF17362A)

    val DarkExpense = Color(0xFFEE7A5F)             // Terakota pengeluaran mode gelap
    val DarkExpenseContainer = Color(0xFF3F2018)

    val DarkWarning = Color(0xFFF2B63D)
    val DarkWarningContainer = Color(0xFF3A2D12)

    val DarkInfo = Color(0xFF6DA6D6)
    val DarkInfoContainer = Color(0xFF1B2E3F)
}

// Alias token agar komponen lama tetap terhubung ke variabel terpusat
val MaroonPrimary = WarungColorVars.LightPrimary
val MaroonGelap = WarungColorVars.LightPrimaryDark
val MaroonCerahkan = WarungColorVars.LightPrimary
val MaroonLembut = WarungColorVars.LightPrimarySoft
val MaroonTinta = WarungColorVars.LightPrimaryInk

val EmasAksen = WarungColorVars.LightGoldAccent
val EmasGelap = WarungColorVars.LightGoldText
val EmasLatar = WarungColorVars.LightGoldContainer

val PutihBersih = WarungColorVars.LightCard
val LatarPutihFintech = WarungColorVars.LightBackground
val PermukaanKartu = WarungColorVars.LightCard
val PermukaanSekunder = WarungColorVars.LightSurfaceVariant
val GarisTepi = WarungColorVars.LightDivider
val TeksGelap = WarungColorVars.LightTextPrimary
val TeksAbu = WarungColorVars.LightTextSecondary

val DarkBackground = WarungColorVars.DarkBackground
val DarkSurface = WarungColorVars.DarkCard
val DarkSurfaceVariant = WarungColorVars.DarkSurfaceVariant
val DarkOutline = WarungColorVars.DarkDivider
val DarkMaroonPrimary = WarungColorVars.DarkPrimary
val DarkMaroonContainer = WarungColorVars.DarkPrimaryContainer
val DarkGoldAccent = WarungColorVars.DarkGoldAccent
val DarkGoldContainer = WarungColorVars.DarkGoldContainer
val DarkTeksUtama = WarungColorVars.DarkTextPrimary
val DarkTeksAbu = WarungColorVars.DarkTextSecondary

val HijauPemasukan = WarungColorVars.LightIncome
val HijauPemasukanLatar = WarungColorVars.LightIncomeContainer
val HijauPemasukanDark = WarungColorVars.DarkIncome
val HijauPemasukanLatarDark = WarungColorVars.DarkIncomeContainer

val MerahPengeluaran = WarungColorVars.LightExpense
val MerahPengeluaranLatar = WarungColorVars.LightExpenseContainer
val MerahPengeluaranDark = WarungColorVars.DarkExpense
val MerahPengeluaranLatarDark = WarungColorVars.DarkExpenseContainer

val MerahUtama = WarungColorVars.LightPrimary
val MerahGelap = WarungColorVars.LightPrimaryDark
val MerahLembut = WarungColorVars.LightPrimarySoft
val MerahTinta = WarungColorVars.LightPrimaryInk
