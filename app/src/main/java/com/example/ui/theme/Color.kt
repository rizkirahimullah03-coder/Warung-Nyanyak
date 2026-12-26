package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Variabel warna terpusat (setara CSS variables) untuk Kas Warung Nyanyak.
 * Ubah nilai hex di objek ini untuk memperbarui tampilan seluruh aplikasi secara konsisten.
 */
object WarungColorVars {
    // --- Mode Terang (Warm Editorial Heritage) ---
    val LightPrimary = Color(0xFFAB2F2A)            // Merah bata elegan: header, tombol utama, menu aktif
    val LightPrimaryDark = Color(0xFF721A18)        // Marun dalam: gradasi hero, tekan, judul penting
    val LightPrimarySoft = Color(0xFFFAECEB)        // Latar halus tombol/chip aktif
    val LightPrimaryInk = Color(0xFF521210)

    val LightGoldAccent = Color(0xFFE4B450)         // Emas sampanye lembut: ikon, aksen, lencana
    val LightGoldText = Color(0xFF805608)           // Emas gelap kontras WCAG AA di atas putih/krem
    val LightGoldContainer = Color(0xFFFDF4DF)

    val LightBackground = Color(0xFFFAF5EE)         // Krem sutra hangat: latar halaman
    val LightCard = Color(0xFFFFFFFF)               // Putih bersih: kartu elegan dengan bayangan halus
    val LightSurfaceVariant = Color(0xFFF3ECE2)     // Krem latte lembut untuk baris dalam kartu
    val LightDivider = Color(0xFFE8DDD1)            // Garis pemisah pasir halus
    val LightTextPrimary = Color(0xFF241A18)        // Espresso pekat: teks utama tajam
    val LightTextSecondary = Color(0xFF6F605A)      // Taupe hangat: teks pendukung (WCAG AA)
    val LightDisabledCard = Color(0xFFEAE3DC)       // Kartu abu-krem untuk menu Habis

    val LightIncome = Color(0xFF237D5B)             // Hijau zamrud lembut: pemasukan
    val LightIncomeContainer = Color(0xFFE4F4ED)
    val LightIncomeText = Color(0xFF1A5F45)         // Hijau gelap kontras WCAG AA untuk teks kecil

    val LightExpense = Color(0xFFCA4F33)            // Terakota hangat: pengeluaran
    val LightExpenseContainer = Color(0xFFFCEDE8)
    val LightExpenseText = Color(0xFF9A331C)        // Terakota gelap kontras WCAG AA untuk teks kecil

    val LightWarning = Color(0xFFEAB034)            // Kuning madu: peringatan
    val LightWarningContainer = Color(0xFFFEF5DF)
    val LightWarningText = Color(0xFF7D5305)

    val LightInfo = Color(0xFF3E7CB1)               // Biru baja lembut: info
    val LightInfoContainer = Color(0xFFE9F2FA)
    val LightInfoText = Color(0xFF24527A)

    // --- Mode Gelap (Deep Velvet Espresso) ---
    val DarkBackground = Color(0xFF161110)          // Latar gelap espresso dalam
    val DarkCard = Color(0xFF221B19)                // Kartu velvet gelap
    val DarkSurfaceVariant = Color(0xFF2E2522)
    val DarkDivider = Color(0xFF3A2F2B)
    val DarkTextPrimary = Color(0xFFF5EDE7)         // Ivory hangat: teks utama
    val DarkTextSecondary = Color(0xFFB6A69D)       // Mocha lembut: teks pendukung
    val DarkDisabledCard = Color(0xFF2C2623)        // Kartu abu gelap untuk menu Habis

    val DarkPrimary = Color(0xFFD95751)             // Merah bata bercahaya untuk mode gelap
    val DarkPrimaryDark = Color(0xFF8F2420)
    val DarkPrimaryContainer = Color(0xFF471C1A)
    val DarkPrimaryInk = Color(0xFFFFDBD9)

    val DarkGoldAccent = Color(0xFFEBC369)          // Aksen emas hangat mode gelap
    val DarkGoldContainer = Color(0xFF3A2C12)

    val DarkIncome = Color(0xFF52C196)              // Zamrud bercahaya mode gelap
    val DarkIncomeContainer = Color(0xFF143528)

    val DarkExpense = Color(0xFFF08266)             // Terakota hangat mode gelap
    val DarkExpenseContainer = Color(0xFF3E1E16)

    val DarkWarning = Color(0xFFF2BE4D)
    val DarkWarningContainer = Color(0xFF382B11)

    val DarkInfo = Color(0xFF74ADD9)
    val DarkInfoContainer = Color(0xFF182C3E)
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
