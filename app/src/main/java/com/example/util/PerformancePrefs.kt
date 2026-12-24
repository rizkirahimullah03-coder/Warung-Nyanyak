package com.example.util

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings

/**
 * Pengelola "Mode Hemat" untuk HP Android kelas menengah ke bawah.
 * - Otomatis aktif bila perangkat ber-RAM rendah (<= 3 GB / isLowRamDevice / <= 4 core)
 *   atau bila pengaturan animasi sistem dimatikan (`ANIMATOR_DURATION_SCALE == 0`).
 * - Pengguna dapat menimpa secara manual lewat Pengaturan > Tampilan.
 */
object PerformanceModeManager {
    private const val PREFS_NAME = "kas_warung_prefs"
    private const val KEY_LOW_POWER_OVERRIDE = "mode_hemat_override" // -1 = auto, 0 = off, 1 = on

    data class DevicePerformanceProfile(
        val isLowRamDevice: Boolean,
        val totalRamMb: Long,
        val cpuCores: Int,
        val systemAnimationsDisabled: Boolean
    ) {
        val recommendLowPowerMode: Boolean
            get() = isLowRamDevice ||
                (totalRamMb in 1L..3200L) ||
                (cpuCores in 1..4) ||
                systemAnimationsDisabled
    }

    fun inspectDevice(context: Context): DevicePerformanceProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = am?.isLowRamDevice ?: false
        val totalRamMb = try {
            val info = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(info)
            if (info.totalMem > 0L) info.totalMem / (1024L * 1024L) else 0L
        } catch (_: Exception) {
            0L
        }
        val cores = try {
            Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        } catch (_: Exception) {
            4
        }
        val animScale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        } catch (_: Exception) {
            1f
        }
        return DevicePerformanceProfile(
            isLowRamDevice = isLowRam,
            totalRamMb = totalRamMb,
            cpuCores = cores,
            systemAnimationsDisabled = animScale <= 0f
        )
    }

    fun isLowPowerModeEnabled(
        context: Context,
        profile: DevicePerformanceProfile = inspectDevice(context)
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return when (prefs.getInt(KEY_LOW_POWER_OVERRIDE, -1)) {
            1 -> true
            0 -> false
            else -> profile.recommendLowPowerMode
        }
    }

    fun isUsingAutoDetection(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_LOW_POWER_OVERRIDE, -1) == -1
    }

    fun setLowPowerMode(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LOW_POWER_OVERRIDE, if (enabled) 1 else 0)
            .apply()
    }

    fun resetToAuto(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LOW_POWER_OVERRIDE, -1)
            .apply()
    }
}
