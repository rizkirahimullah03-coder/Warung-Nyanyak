package com.example.messaging

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.NotificationKind
import com.example.model.NotificationPreferences
import com.example.model.UserRole
import com.example.model.WarungNotification

object NotificationHelper {
    private const val PREFS_NAME = "kas_warung_notif_prefs"
    private const val KEY_ROLE = "active_role"
    private const val KEY_EMAIL = "active_email"
    private const val KEY_FCM_TOKEN = "last_fcm_token"
    private const val KEY_ENABLE_NEW_TX = "enable_new_tx"
    private const val KEY_ENABLE_EDIT_DELETE = "enable_edit_delete"
    private const val KEY_ENABLE_DEBT_DUE = "enable_debt_due"
    private const val KEY_ENABLE_CASH_DIFF = "enable_cash_diff"
    private const val KEY_ENABLE_SCHEDULED_ORDER = "enable_scheduled_order"
    private const val KEY_SHOW_NOMINAL = "show_nominal_in_notif"
    private const val KEY_DND_ENABLED = "dnd_enabled"
    private const val KEY_DND_START = "dnd_start"
    private const val KEY_DND_END = "dnd_end"
    private const val KEY_SOUND = "sound_enabled"
    private const val KEY_STAFF_MODE_ACTIVE = "staff_mode_active"
    private const val KEY_ACTIVE_CABANG_ID = "active_cabang_id"
    private const val KEY_ACTIVE_CABANG_NAME = "active_cabang_name"
    private const val KEY_SHOWN_IDS_PREFIX = "shown_notif_ids_"
    private const val KEY_BASELINE_SET_PREFIX = "shown_notif_baseline_"
    private const val MAX_SHOWN_IDS = 250
    private const val LEGACY_CHANNEL_SOUND = "warung_alerts_sound"
    private const val LEGACY_CHANNEL_SILENT = "warung_alerts_silent"
    private const val MAX_ALERT_AGE_MILLIS = 24L * 60L * 60L * 1000L

    private val VIBRATION_PATTERN = longArrayOf(0L, 220L, 120L, 220L)

    const val CHANNEL_SOUND = "warung_alerts_sound_v2"
    const val CHANNEL_SILENT = "warung_alerts_silent_v2"
    const val CHANNEL_SCHEDULED_REMINDER = "warung_scheduled_reminders_v1"
    const val EXTRA_NOTIF_ID = "extra_notif_id"
    const val EXTRA_TARGET_KIND = "extra_target_kind"
    const val EXTRA_TARGET_ID = "extra_target_id"

    data class InAppBannerEvent(
        val notificationId: String,
        val title: String,
        val body: String,
        val targetKind: String,
        val targetId: String
    )

    @Volatile
    var isAppInForeground: Boolean = false

    val inAppBannerEvents = kotlinx.coroutines.flow.MutableSharedFlow<InAppBannerEvent>(extraBufferCapacity = 8)

    fun syncPreferences(
        context: Context,
        role: UserRole,
        email: String,
        prefs: NotificationPreferences,
        cabangId: String = "",
        cabangName: String = ""
    ) {
        val editor = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ROLE, role.value)
            .putString(KEY_EMAIL, email.trim().lowercase())
            .putBoolean(KEY_ENABLE_NEW_TX, prefs.enableNewTx)
            .putBoolean(KEY_ENABLE_EDIT_DELETE, prefs.enableEditDeleteTx)
            .putBoolean(KEY_ENABLE_DEBT_DUE, prefs.enableDebtDue)
            .putBoolean(KEY_ENABLE_CASH_DIFF, prefs.enableCashClosingDiff)
            .putBoolean(KEY_ENABLE_SCHEDULED_ORDER, prefs.enableScheduledOrder)
            .putBoolean(KEY_SHOW_NOMINAL, prefs.showNominalInNotification)
            .putBoolean(KEY_DND_ENABLED, prefs.dndEnabled)
            .putString(KEY_DND_START, prefs.dndStart)
            .putString(KEY_DND_END, prefs.dndEnd)
            .putBoolean(KEY_SOUND, prefs.soundEnabled)
        if (cabangId.isNotBlank()) editor.putString(KEY_ACTIVE_CABANG_ID, cabangId)
        if (cabangName.isNotBlank()) editor.putString(KEY_ACTIVE_CABANG_NAME, cabangName)
        editor.apply()
    }

    fun getStoredCabangId(context: Context): String =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_CABANG_ID, "cabang_1").orEmpty().ifBlank { "cabang_1" }

    fun getStoredCabangName(context: Context): String =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_CABANG_NAME, "Cabang 1").orEmpty().ifBlank { "Cabang 1" }

    fun isShowNominalEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_NOMINAL, false)

    fun isCurrentlyInDnd(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = sp.getBoolean(KEY_DND_ENABLED, false)
        if (!enabled) return false
        val start = sp.getString(KEY_DND_START, "22:00") ?: "22:00"
        val end = sp.getString(KEY_DND_END, "06:00") ?: "06:00"
        return NotificationPreferences(dndEnabled = true, dndStart = start, dndEnd = end).isInDndWindow(nowMillis)
    }

    fun setStaffModeActive(context: Context, active: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_STAFF_MODE_ACTIVE, active)
            .apply()
    }

    fun isStaffModeActive(context: Context): Boolean {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_STAFF_MODE_ACTIVE, false)
    }

    fun clearSessionRole(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ROLE)
            .remove(KEY_EMAIL)
            .putBoolean(KEY_STAFF_MODE_ACTIVE, false)
            .apply()
    }

    fun saveLastToken(context: Context, token: String) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FCM_TOKEN, token)
            .apply()
    }

    fun getLastToken(context: Context): String {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, "") ?: ""
    }

    fun getStoredRole(context: Context): UserRole? {
        val raw = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ROLE, null) ?: return null
        return UserRole.fromRaw(raw)
    }

    fun getStoredEmail(context: Context): String {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_EMAIL, "")?.trim()?.lowercase().orEmpty()
    }

    fun isExecutiveRoleStored(context: Context): Boolean {
        val role = getStoredRole(context) ?: return false
        return role == UserRole.CEO || role == UserRole.OWNER
    }

    fun isKindEnabled(context: Context, kind: NotificationKind): Boolean {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return when (kind) {
            NotificationKind.NEW_TX -> sp.getBoolean(KEY_ENABLE_NEW_TX, true)
            NotificationKind.EDIT_TX, NotificationKind.DELETE_TX, NotificationKind.RESTORE_TX ->
                sp.getBoolean(KEY_ENABLE_EDIT_DELETE, true)
            NotificationKind.DEBT_DUE -> sp.getBoolean(KEY_ENABLE_DEBT_DUE, true)
            NotificationKind.CASH_CLOSING_DIFF -> sp.getBoolean(KEY_ENABLE_CASH_DIFF, true)
            NotificationKind.SCHEDULED_ORDER_REMINDER -> sp.getBoolean(KEY_ENABLE_SCHEDULED_ORDER, true)
            NotificationKind.LOW_STOCK -> sp.getBoolean(KEY_ENABLE_CASH_DIFF, true)
            NotificationKind.DAILY_DIGEST -> sp.getBoolean(KEY_ENABLE_NEW_TX, true)
        }
    }

    fun isSoundEnabled(context: Context): Boolean {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SOUND, true)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!runtimeGranted) return false
        return try {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        } catch (_: Exception) {
            true
        }
    }

    fun openSystemNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // Abaikan jika perangkat tidak mendukung intent pengaturan
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        // Hapus channel lama agar perangkat langsung memakai pengaturan heads-up v2
        if (manager.getNotificationChannel(LEGACY_CHANNEL_SOUND) != null) {
            manager.deleteNotificationChannel(LEGACY_CHANNEL_SOUND)
        }
        if (manager.getNotificationChannel(LEGACY_CHANNEL_SILENT) != null) {
            manager.deleteNotificationChannel(LEGACY_CHANNEL_SILENT)
        }

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val soundChannel = NotificationChannel(
            CHANNEL_SOUND,
            "Transaksi & Kas Warung (Bunyi)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Menampilkan banner di layar saat ada transaksi baru, perubahan kas, kasbon jatuh tempo, atau selisih tutup kas."
            setSound(soundUri, audioAttrs)
            enableVibration(true)
            vibrationPattern = VIBRATION_PATTERN
            enableLights(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }

        val silentChannel = NotificationChannel(
            CHANNEL_SILENT,
            "Transaksi & Kas Warung (Senyap)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Pemberitahuan Kas Warung Nyanyak tanpa suara dan getar."
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }

        val scheduledChannel = NotificationChannel(
            CHANNEL_SCHEDULED_REMINDER,
            "Pengingat Pesanan Terjadwal",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Pengingat H-1 sore, pagi hari H, dan beberapa jam sebelum jam ambil/antar pesanan terjadwal."
            setSound(soundUri, audioAttrs)
            enableVibration(true)
            vibrationPattern = VIBRATION_PATTERN
            enableLights(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(soundChannel)
        manager.createNotificationChannel(silentChannel)
        manager.createNotificationChannel(scheduledChannel)
    }

    private fun shownIdsKey(email: String): String {
        val safe = email.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_")
        return "$KEY_SHOWN_IDS_PREFIX$safe"
    }

    private fun baselineKey(email: String): String {
        val safe = email.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_")
        return "$KEY_BASELINE_SET_PREFIX$safe"
    }

    private fun readShownIds(context: Context, email: String): MutableList<String> {
        val raw = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(shownIdsKey(email), "")
            .orEmpty()
        if (raw.isBlank()) return mutableListOf()
        return raw.split('\n').filter { it.isNotBlank() }.toMutableList()
    }

    private fun writeShownIds(context: Context, email: String, ids: List<String>) {
        val trimmed = if (ids.size > MAX_SHOWN_IDS) ids.takeLast(MAX_SHOWN_IDS) else ids
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(shownIdsKey(email), trimmed.joinToString("\n"))
            .putBoolean(baselineKey(email), true)
            .apply()
    }

    fun hasShownNotification(context: Context, email: String, notificationId: String): Boolean {
        if (notificationId.isBlank()) return false
        return readShownIds(context, email).contains(notificationId)
    }

    fun markNotificationShown(context: Context, email: String, notificationId: String) {
        if (notificationId.isBlank()) return
        val ids = readShownIds(context, email)
        if (!ids.contains(notificationId)) {
            ids.add(notificationId)
            writeShownIds(context, email, ids)
        }
    }

    /**
     * Memproses daftar notifikasi Firestore terbaru dan menampilkan heads-up banner di layar HP
     * untuk setiap pemberitahuan baru yang belum pernah ditampilkan (tahan terhadap selisih jam HP).
     * Mengembalikan jumlah notifikasi sistem yang berhasil ditampilkan.
     */
    @Synchronized
    fun dispatchIncomingAlerts(
        context: Context,
        role: UserRole,
        currentUserEmail: String,
        staffModeActive: Boolean,
        notifications: List<WarungNotification>,
        prefs: NotificationPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val email = currentUserEmail.trim().lowercase()
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasBaseline = sp.getBoolean(baselineKey(email), false)
        val shownIds = readShownIds(context, email)
        val shownSet = shownIds.toHashSet()

        if (!hasBaseline) {
            notifications.forEach { notif ->
                if (notif.id.isNotBlank() && shownSet.add(notif.id)) {
                    shownIds.add(notif.id)
                }
            }
            writeShownIds(context, email, shownIds)
            return 0
        }

        val isExec = role == UserRole.CEO || role == UserRole.OWNER
        val freshExternal = notifications
            .filter { notif ->
                val roleAllowed = if (isExec) true else notif.kindEnum == NotificationKind.SCHEDULED_ORDER_REMINDER
                roleAllowed &&
                    notif.id.isNotBlank() &&
                    !shownSet.contains(notif.id) &&
                    prefs.isEnabledFor(notif.kindEnum) &&
                    !notif.isReadBy(email) &&
                    !notif.actorEmail.equals(email, ignoreCase = true) &&
                    (notif.createdAtMillis <= 0L || (nowMillis - notif.createdAtMillis) <= MAX_ALERT_AGE_MILLIS)
            }
            .sortedBy { it.createdAtMillis }

        if (freshExternal.isEmpty()) return 0

        freshExternal.forEach { notif ->
            if (shownSet.add(notif.id)) {
                shownIds.add(notif.id)
            }
        }
        writeShownIds(context, email, shownIds)

        if (staffModeActive) {
            val staffAllowed = freshExternal.filter { it.kindEnum == NotificationKind.SCHEDULED_ORDER_REMINDER }
            if (staffAllowed.isEmpty()) return 0
        }

        if (prefs.isInDndWindow(nowMillis)) return 0

        val candidates = if (staffModeActive || !isExec) {
            freshExternal.filter { it.kindEnum == NotificationKind.SCHEDULED_ORDER_REMINDER }
        } else {
            freshExternal
        }

        var postedCount = 0
        for (notif in candidates.takeLast(3)) {
            val titleText = notif.title.ifBlank {
                if (notif.cabangName.isNotBlank()) "${notif.kindEnum.label} • ${notif.cabangName}"
                else notif.kindEnum.label
            }
            val bodyText = notif.formattedBody(showNominal = prefs.showNominalInNotification)

            if (isAppInForeground) {
                inAppBannerEvents.tryEmit(
                    InAppBannerEvent(
                        notificationId = notif.id,
                        title = titleText,
                        body = bodyText,
                        targetKind = notif.targetKind,
                        targetId = notif.targetId
                    )
                )
                if (prefs.soundEnabled) playInAppChime(context, soundEnabledOverride = true)
                postedCount++
            } else {
                val posted = showSystemNotification(
                    context = context,
                    notificationId = notif.id,
                    title = titleText,
                    maskedBody = bodyText,
                    targetKind = notif.targetKind,
                    targetId = notif.targetId,
                    soundEnabledOverride = prefs.soundEnabled,
                    channelOverride = if (notif.kindEnum == NotificationKind.SCHEDULED_ORDER_REMINDER) {
                        CHANNEL_SCHEDULED_REMINDER
                    } else null
                )
                if (posted) postedCount++
            }
        }

        if (postedCount == 0 && prefs.soundEnabled) {
            playInAppChime(context, soundEnabledOverride = true)
        }
        return postedCount
    }

    fun showTestNotification(context: Context, soundEnabled: Boolean = isSoundEnabled(context)): Boolean {
        return showSystemNotification(
            context = context,
            notificationId = "test_${System.currentTimeMillis()}",
            title = "Tes Notifikasi Kas Warung",
            maskedBody = "Pemasukan Contoh Rp ••••• berhasil tampil di layar HP Anda.",
            targetKind = "TRANSACTION",
            targetId = "",
            soundEnabledOverride = soundEnabled
        )
    }

    fun showSystemNotification(
        context: Context,
        notificationId: String,
        title: String,
        maskedBody: String,
        targetKind: String,
        targetId: String,
        soundEnabledOverride: Boolean? = null,
        channelOverride: String? = null
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val soundOn = soundEnabledOverride ?: isSoundEnabled(context)
        val channelId = channelOverride ?: if (soundOn) CHANNEL_SOUND else CHANNEL_SILENT
        val soundUri = if (soundOn) RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) else null

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIF_ID, notificationId)
            putExtra(EXTRA_TARGET_KIND, targetKind)
            putExtra(EXTRA_TARGET_ID, targetId)
        }

        val requestCode = (notificationId.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_kas_warung)
            .setColor(ContextCompat.getColor(context, R.color.warung_primary))
            .setContentTitle(title.ifBlank { "Kas Warung Nyanyak" })
            .setContentText(maskedBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(maskedBody))
            .setPriority(if (soundOn) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(pendingIntent)

        if (soundOn) {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
            if (soundUri != null) {
                builder.setSound(soundUri)
            }
            builder.setVibrate(VIBRATION_PATTERN)
        } else {
            builder.setSilent(true)
        }

        return try {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun playInAppChime(context: Context, soundEnabledOverride: Boolean? = null) {
        val enabled = soundEnabledOverride ?: isSoundEnabled(context)
        if (!enabled) return
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
            val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
            ringtone?.play()
        } catch (_: Exception) {
            // Abaikan bila perangkat tidak mendukung ringtone default
        }
    }
}
