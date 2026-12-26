package com.example.messaging

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.model.BillingSettings
import com.example.model.DailyDigestCalculator
import com.example.model.DailyDigestSnapshot
import com.example.util.Formatters

/**
 * Penjadwal AlarmManager untuk Ringkasan Harian otomatis (CEO/Owner) dan
 * Cadangan Harian otomatis ke Google Sheets (via webhook URL di Pengaturan).
 */
object DailyDigestScheduler {
    private const val PREFS_NAME = "daily_digest_alarms"
    private const val REQ_DIGEST = 94101
    private const val REQ_BACKUP = 94102

    const val KEY_DIGEST_ENABLED = "digest_enabled"
    const val KEY_DIGEST_TIME = "digest_time"
    const val KEY_BACKUP_ENABLED = "backup_enabled"
    const val KEY_BACKUP_TIME = "backup_time"
    const val KEY_WEBHOOK_URL = "webhook_url"
    const val KEY_CABANG_ID = "cabang_id"
    const val KEY_CABANG_NAME = "cabang_name"
    const val KEY_DIGEST_TITLE = "digest_title"
    const val KEY_DIGEST_BODY = "digest_body"
    const val KEY_DIGEST_SALES = "digest_sales"
    const val KEY_DIGEST_EXPENSE = "digest_expense"
    const val KEY_DIGEST_PROFIT = "digest_profit"
    const val KEY_DIGEST_DIFF = "digest_diff"
    const val KEY_DIGEST_CANCEL = "digest_cancel"
    const val KEY_DIGEST_DATE = "digest_date"
    const val KEY_LAST_BACKUP_STATUS = "last_backup_status"
    const val KEY_LAST_BACKUP_MILLIS = "last_backup_millis"

    fun saveSnapshot(
        context: Context,
        snapshot: DailyDigestSnapshot,
        cabangId: String,
        cabangName: String,
        webhookUrl: String
    ) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CABANG_ID, cabangId)
            .putString(KEY_CABANG_NAME, cabangName)
            .putString(KEY_WEBHOOK_URL, webhookUrl.trim())
            .putString(KEY_DIGEST_TITLE, "Ringkasan Harian • $cabangName")
            .putString(KEY_DIGEST_BODY, snapshot.formatNotificationBody())
            .putLong(KEY_DIGEST_SALES, snapshot.salesTotal)
            .putLong(KEY_DIGEST_EXPENSE, snapshot.expenseTotal)
            .putLong(KEY_DIGEST_PROFIT, snapshot.profit)
            .putLong(KEY_DIGEST_DIFF, snapshot.cashDifference ?: 0L)
            .putInt(KEY_DIGEST_CANCEL, snapshot.cancelCount)
            .putString(KEY_DIGEST_DATE, snapshot.dateKey.ifBlank { Formatters.todayDateKey() })
            .apply()
    }

    fun syncAlarms(
        context: Context,
        settings: BillingSettings,
        cabangId: String,
        cabangName: String,
        webhookUrl: String,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_DIGEST_ENABLED, settings.dailySummaryEnabled)
            .putString(KEY_DIGEST_TIME, settings.dailySummaryTime)
            .putBoolean(KEY_BACKUP_ENABLED, settings.autoBackupEnabled)
            .putString(KEY_BACKUP_TIME, settings.autoBackupTime)
            .putString(KEY_CABANG_ID, cabangId)
            .putString(KEY_CABANG_NAME, cabangName)
            .putString(KEY_WEBHOOK_URL, webhookUrl.trim())
            .apply()

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        if (settings.dailySummaryEnabled) {
            val triggerAt = DailyDigestCalculator.nextTriggerMillis(settings.dailySummaryTime, nowMillis)
            scheduleSingle(
                context = context,
                alarmManager = alarmManager,
                requestCode = REQ_DIGEST,
                action = DailyDigestReceiver.ACTION_DAILY_DIGEST,
                triggerAtMillis = triggerAt
            )
        } else {
            cancelSingle(context, alarmManager, REQ_DIGEST, DailyDigestReceiver.ACTION_DAILY_DIGEST)
        }

        if (settings.autoBackupEnabled && webhookUrl.trim().startsWith("https://")) {
            val triggerAt = DailyDigestCalculator.nextTriggerMillis(settings.autoBackupTime, nowMillis)
            scheduleSingle(
                context = context,
                alarmManager = alarmManager,
                requestCode = REQ_BACKUP,
                action = DailyDigestReceiver.ACTION_DAILY_BACKUP,
                triggerAtMillis = triggerAt
            )
        } else {
            cancelSingle(context, alarmManager, REQ_BACKUP, DailyDigestReceiver.ACTION_DAILY_BACKUP)
        }
    }

    fun recordBackupOutcome(context: Context, statusMessage: String, timestampMillis: Long = System.currentTimeMillis()) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_BACKUP_STATUS, statusMessage)
            .putLong(KEY_LAST_BACKUP_MILLIS, timestampMillis)
            .apply()
    }

    fun readPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    internal fun scheduleSingle(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        action: String,
        triggerAtMillis: Long
    ) {
        val intent = Intent(context, DailyDigestReceiver::class.java).apply {
            this.action = action
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } catch (_: SecurityException) {
            try {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } catch (_: Exception) {
            }
        }
    }

    private fun cancelSingle(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        action: String
    ) {
        val intent = Intent(context, DailyDigestReceiver::class.java).apply {
            this.action = action
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }
}
