package com.example.util

import android.content.Context
import com.example.model.AppThemeSettings
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.ThemeColorMath
import com.example.model.ThemeMode
import com.example.model.WarungThemePresets

/**
 * Cache pengaturan warna & webhook di SharedPreferences agar aplikasi langsung
 * tampil dengan warna terakhir tanpa berkedip saat dibuka.
 */
object ThemeSettingsManager {
    private const val PREFS_NAME = "kas_warung_theme_cache"
    private const val KEY_PRIMARY = "primary_hex"
    private const val KEY_ACCENT = "accent_hex"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_APPLY_ALL = "apply_all_branches"
    private const val KEY_WEBHOOK = "spreadsheet_webhook_url"

    private fun suffix(cabangId: String, applyAll: Boolean): String =
        if (applyAll || cabangId.isBlank()) "_global" else "_${cabangId.trim()}"

    fun loadCached(context: Context, cabangId: String = DEFAULT_CABANG_ID): AppThemeSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val branchKey = suffix(cabangId, applyAll = false)
        val hasBranchOverride = prefs.contains("${KEY_PRIMARY}$branchKey") &&
            !prefs.getBoolean("${KEY_APPLY_ALL}$branchKey", true)
        val k = if (hasBranchOverride) branchKey else "_global"

        val primary = ThemeColorMath.normalizeHex(
            prefs.getString("${KEY_PRIMARY}$k", WarungThemePresets.DEFAULT_PRIMARY_HEX).orEmpty()
        ) ?: WarungThemePresets.DEFAULT_PRIMARY_HEX
        val accent = ThemeColorMath.normalizeHex(
            prefs.getString("${KEY_ACCENT}$k", WarungThemePresets.DEFAULT_ACCENT_HEX).orEmpty()
        ) ?: WarungThemePresets.DEFAULT_ACCENT_HEX
        val mode = ThemeMode.fromRaw(
            prefs.getString("${KEY_MODE}$k", ThemeMode.TERANG.value).orEmpty()
        ).value
        val applyAll = prefs.getBoolean("${KEY_APPLY_ALL}$k", true)
        val webhook = prefs.getString(KEY_WEBHOOK, "").orEmpty()

        return AppThemeSettings(
            cabangId = cabangId.ifBlank { DEFAULT_CABANG_ID },
            primaryHex = primary,
            accentHex = accent,
            mode = mode,
            applyToAllBranches = applyAll,
            spreadsheetWebhookUrl = webhook
        )
    }

    fun saveCached(context: Context, settings: AppThemeSettings) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val k = suffix(settings.cabangId, settings.applyToAllBranches)
        editor.putString("${KEY_PRIMARY}$k", settings.safePrimaryHex)
        editor.putString("${KEY_ACCENT}$k", settings.safeAccentHex)
        editor.putString("${KEY_MODE}$k", settings.themeModeEnum.value)
        editor.putBoolean("${KEY_APPLY_ALL}$k", settings.applyToAllBranches)
        if (settings.applyToAllBranches) {
            editor.putString("${KEY_PRIMARY}_global", settings.safePrimaryHex)
            editor.putString("${KEY_ACCENT}_global", settings.safeAccentHex)
            editor.putString("${KEY_MODE}_global", settings.themeModeEnum.value)
            editor.putBoolean("${KEY_APPLY_ALL}_global", true)
        }
        editor.putString(KEY_WEBHOOK, settings.spreadsheetWebhookUrl.trim())
        // Selalu jaga sinkronisasi flag dark_mode lama bila mode eksplisit
        if (settings.themeModeEnum != ThemeMode.OTOMATIS) {
            context.getSharedPreferences("kas_warung_prefs", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("dark_mode", settings.themeModeEnum == ThemeMode.GELAP)
                .apply()
        }
        editor.apply()
    }

    fun getCachedWebhookUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_WEBHOOK, "").orEmpty().trim()
    }
}
