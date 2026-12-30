package com.example.util

import android.content.Context
import com.example.model.ALL_CABANG_ID
import com.example.model.CardAppearanceSetting
import com.example.model.CardAppearanceTarget
import com.example.model.CardThemePreset
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.ThemeColorMath

/**
 * Cache ringan di SharedPreferences untuk warna, preset, dan pengaturan tampilan kartu
 * agar Beranda langsung menampilkan warna terakhir tanpa berkedip saat aplikasi dibuka.
 * Foto base64 tidak disimpan di SharedPreferences supaya cold start tetap ringan.
 */
object CardAppearanceCache {
    private const val PREFS_NAME = "kas_warung_card_appearance_cache"

    private fun cleanCabang(cabangId: String): String =
        if (cabangId == ALL_CABANG_ID || cabangId.isBlank()) DEFAULT_CABANG_ID else cabangId.trim()

    private fun keyPrefix(target: CardAppearanceTarget, cabangId: String, applyAll: Boolean): String {
        val scope = if (applyAll) "global" else cleanCabang(cabangId)
        return "${target.globalDocId}_${scope}_"
    }

    fun loadFallback(
        context: Context,
        target: CardAppearanceTarget,
        cabangId: String
    ): CardAppearanceSetting {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val branchPrefix = keyPrefix(target, cabangId, applyAll = false)
        val globalPrefix = keyPrefix(target, cabangId, applyAll = true)
        val hasBranchOverride = prefs.contains("${branchPrefix}preset") &&
            !prefs.getBoolean("${branchPrefix}apply_all", true)
        val p = if (hasBranchOverride) branchPrefix else globalPrefix

        val defaultPreset = CardThemePreset.HIJAU_HUTAN
        val defaultDim = if (target == CardAppearanceTarget.WARUNG_PHOTO) 48 else CardAppearanceSetting.DEFAULT_DIM_PERCENT
        val presetId = prefs.getString("${p}preset", defaultPreset.id).orEmpty().ifBlank { defaultPreset.id }
        val customHex = ThemeColorMath.normalizeHex(
            prefs.getString("${p}custom_hex", defaultPreset.startHex).orEmpty()
        ) ?: defaultPreset.startHex
        val dim = prefs.getInt("${p}dim", defaultDim)
            .coerceIn(CardAppearanceSetting.MIN_DIM_PERCENT, CardAppearanceSetting.MAX_DIM_PERCENT)
        val applyAll = prefs.getBoolean("${p}apply_all", true)
        val zoom = prefs.getFloat("${p}zoom", 1f).toDouble().coerceIn(1.0, 3.0)
        val offsetX = prefs.getFloat("${p}ox", 0f).toDouble().coerceIn(-1.0, 1.0)
        val offsetY = prefs.getFloat("${p}oy", 0f).toDouble().coerceIn(-1.0, 1.0)

        return CardAppearanceSetting(
            cabangId = cleanCabang(cabangId),
            presetId = presetId,
            customHex = customHex,
            dimPercent = dim,
            photoZoom = zoom,
            photoCropOffsetX = offsetX,
            photoCropOffsetY = offsetY,
            applyToAllBranches = applyAll
        )
    }

    fun saveFallback(
        context: Context,
        target: CardAppearanceTarget,
        setting: CardAppearanceSetting
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p = keyPrefix(target, setting.cabangId, setting.applyToAllBranches)
        prefs.edit().apply {
            putString("${p}preset", setting.presetId)
            putString("${p}custom_hex", setting.safeCustomHex)
            putInt("${p}dim", setting.safeDimPercent)
            putBoolean("${p}apply_all", setting.applyToAllBranches)
            putFloat("${p}zoom", setting.safeZoom)
            putFloat("${p}ox", setting.safeOffsetX)
            putFloat("${p}oy", setting.safeOffsetY)
            if (setting.applyToAllBranches) {
                val branchPrefix = keyPrefix(target, setting.cabangId, applyAll = false)
                remove("${branchPrefix}preset")
                remove("${branchPrefix}apply_all")
            }
            apply()
        }
    }

    fun clearFallback(
        context: Context,
        target: CardAppearanceTarget,
        cabangId: String,
        allBranches: Boolean
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p = keyPrefix(target, cabangId, allBranches)
        prefs.edit().apply {
            remove("${p}preset")
            remove("${p}custom_hex")
            remove("${p}dim")
            remove("${p}apply_all")
            remove("${p}zoom")
            remove("${p}ox")
            remove("${p}oy")
            apply()
        }
    }
}
