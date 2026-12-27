package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64

data class PrinterSettings(
    val paperWidthMm: Int = 80,
    val autoCut: Boolean = true,
    val copies: Int = 1,
    val openCashDrawer: Boolean = false,
    val autoPrintAfterPay: Boolean = true,
    val printLogo: Boolean = true,
    val storeAddress: String = "",
    val footerText: String = ""
) {
    val charWidth: Int get() = if (paperWidthMm >= 80) 48 else 32
    val is80mm: Boolean get() = paperWidthMm >= 80
    val safeCopies: Int get() = copies.coerceIn(1, 3)
}

object PrinterSettingsManager {
    private const val PREFS_NAME = "kas_warung_printer_prefs"
    private const val KEY_PAPER_WIDTH = "printer_paper_width_mm"
    private const val KEY_AUTO_CUT = "printer_auto_cut"
    private const val KEY_COPIES = "printer_copies"
    private const val KEY_OPEN_DRAWER = "printer_open_drawer"
    private const val KEY_AUTO_PRINT = "printer_auto_print_after_pay"
    private const val KEY_PRINT_LOGO = "printer_print_logo"
    private const val KEY_STORE_ADDRESS = "printer_store_address"
    private const val KEY_FOOTER_TEXT = "printer_footer_text"

    fun load(context: Context): PrinterSettings {
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val width = p.getInt(KEY_PAPER_WIDTH, 80)
        return PrinterSettings(
            paperWidthMm = if (width == 58) 58 else 80,
            autoCut = p.getBoolean(KEY_AUTO_CUT, true),
            copies = p.getInt(KEY_COPIES, 1).coerceIn(1, 3),
            openCashDrawer = p.getBoolean(KEY_OPEN_DRAWER, false),
            autoPrintAfterPay = p.getBoolean(KEY_AUTO_PRINT, true),
            printLogo = p.getBoolean(KEY_PRINT_LOGO, true),
            storeAddress = p.getString(KEY_STORE_ADDRESS, "").orEmpty(),
            footerText = p.getString(KEY_FOOTER_TEXT, "").orEmpty()
        )
    }

    fun save(context: Context, settings: PrinterSettings) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_PAPER_WIDTH, if (settings.paperWidthMm == 58) 58 else 80)
            .putBoolean(KEY_AUTO_CUT, settings.autoCut)
            .putInt(KEY_COPIES, settings.safeCopies)
            .putBoolean(KEY_OPEN_DRAWER, settings.openCashDrawer)
            .putBoolean(KEY_AUTO_PRINT, settings.autoPrintAfterPay)
            .putBoolean(KEY_PRINT_LOGO, settings.printLogo)
            .putString(KEY_STORE_ADDRESS, settings.storeAddress.trim().take(120))
            .putString(KEY_FOOTER_TEXT, settings.footerText.trim().take(120))
            .apply()
    }

    fun isAutoPrintEnabled(context: Context): Boolean = load(context).autoPrintAfterPay

    /**
     * Mengirim perintah ESC/POS langsung ke aplikasi RawBT di Android (cadangan jika Bluetooth langsung tidak didukung).
     */
    fun sendToRawBt(context: Context, escPosBytes: ByteArray): Boolean {
        val b64 = Base64.encodeToString(escPosBytes, Base64.NO_WRAP)
        val rawbtUri = Uri.parse("rawbt:base64,$b64")
        val intent = Intent(Intent.ACTION_VIEW, rawbtUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            try {
                val playStoreIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=ru.a402d.rawbtprinter")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(playStoreIntent)
                false
            } catch (_: Throwable) {
                false
            }
        }
    }
}
