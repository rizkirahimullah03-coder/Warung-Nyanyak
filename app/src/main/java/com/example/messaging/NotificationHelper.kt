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
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.NotificationKind
import com.example.model.NotificationPreferences
import com.example.model.UserRole

object NotificationHelper {
    private const val PREFS_NAME = "kas_warung_notif_prefs"
    private const val KEY_ROLE = "active_role"
    private const val KEY_EMAIL = "active_email"
    private const val KEY_FCM_TOKEN = "last_fcm_token"
    private const val KEY_ENABLE_NEW_TX = "enable_new_tx"
    private const val KEY_ENABLE_EDIT_DELETE = "enable_edit_delete"
    private const val KEY_ENABLE_DEBT_DUE = "enable_debt_due"
    private const val KEY_ENABLE_CASH_DIFF = "enable_cash_diff"
    private const val KEY_SOUND = "sound_enabled"

    const val CHANNEL_SOUND = "warung_alerts_sound"
    const val CHANNEL_SILENT = "warung_alerts_silent"
    const val EXTRA_NOTIF_ID = "extra_notif_id"
    const val EXTRA_TARGET_KIND = "extra_target_kind"
    const val EXTRA_TARGET_ID = "extra_target_id"

    fun syncPreferences(context: Context, role: UserRole, email: String, prefs: NotificationPreferences) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ROLE, role.value)
            .putString(KEY_EMAIL, email.trim().lowercase())
            .putBoolean(KEY_ENABLE_NEW_TX, prefs.enableNewTx)
            .putBoolean(KEY_ENABLE_EDIT_DELETE, prefs.enableEditDeleteTx)
            .putBoolean(KEY_ENABLE_DEBT_DUE, prefs.enableDebtDue)
            .putBoolean(KEY_ENABLE_CASH_DIFF, prefs.enableCashClosingDiff)
            .putBoolean(KEY_SOUND, prefs.soundEnabled)
            .apply()
    }

    fun clearSessionRole(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ROLE)
            .remove(KEY_EMAIL)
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
        }
    }

    fun isSoundEnabled(context: Context): Boolean {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SOUND, true)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val soundChannel = NotificationChannel(
            CHANNEL_SOUND,
            "Notifikasi Kas Warung (Bunyi)",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Pemberitahuan transaksi, kasbon jatuh tempo, dan selisih tutup kas dengan bunyi."
            setSound(soundUri, audioAttrs)
            enableVibration(true)
        }

        val silentChannel = NotificationChannel(
            CHANNEL_SILENT,
            "Notifikasi Kas Warung (Senyap)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Pemberitahuan Kas Warung Nyanyak tanpa suara."
            setSound(null, null)
            enableVibration(false)
        }

        manager.createNotificationChannel(soundChannel)
        manager.createNotificationChannel(silentChannel)
    }

    fun showSystemNotification(
        context: Context,
        notificationId: String,
        title: String,
        maskedBody: String,
        targetKind: String,
        targetId: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val soundOn = isSoundEnabled(context)
        val channelId = if (soundOn) CHANNEL_SOUND else CHANNEL_SILENT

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
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "Kas Warung Nyanyak" })
            .setContentText(maskedBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(maskedBody))
            .setPriority(if (soundOn) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (!soundOn) {
            builder.setSilent(true)
        }

        try {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
        } catch (_: SecurityException) {
            // Izin notifikasi belum diberikan
        }
    }

    fun playInAppChime(context: Context) {
        if (!isSoundEnabled(context)) return
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
            val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
            ringtone?.play()
        } catch (_: Exception) {
            // Abaikan bila perangkat tidak mendukung ringtone default
        }
    }
}
