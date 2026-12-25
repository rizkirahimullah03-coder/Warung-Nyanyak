package com.example.messaging

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.model.ScheduledOrder
import com.example.model.ScheduledOrderCalculations

/**
 * Menjadwalkan pengingat lokal AlarmManager (H-1 sore, pagi hari H, dan X jam sebelum ambil/antar)
 * agar notifikasi muncul tepat waktu meskipun aplikasi Kas Warung Nyanyak sedang tertutup.
 */
object ScheduledOrderReminderScheduler {
    private const val PREFS_NAME = "scheduled_order_alarms"
    private const val KEY_ACTIVE_KEYS = "active_alarm_keys"
    private const val MAX_ALARMS = 60

    @Synchronized
    fun syncAlarms(
        context: Context,
        orders: List<ScheduledOrder>,
        branchLabel: String,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previousKeys = prefs.getStringSet(KEY_ACTIVE_KEYS, emptySet())?.toSet().orEmpty()

        val upcoming = orders
            .flatMap { ScheduledOrderCalculations.computeReminderEvents(it, branchLabel, nowMillis) }
            .sortedBy { it.triggerAtMillis }
            .take(MAX_ALARMS)

        val newKeys = upcoming.map { it.reminderKey }.toSet()

        // Batalkan alarm lama yang sudah tidak aktif / sudah selesai / diubah
        (previousKeys - newKeys).forEach { oldKey ->
            cancelAlarm(context, alarmManager, oldKey)
        }

        // Jadwalkan alarm baru
        upcoming.forEach { event ->
            val requestCode = (event.reminderKey.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
            val intent = Intent(context, ScheduledOrderReminderReceiver::class.java).apply {
                putExtra(ScheduledOrderReminderReceiver.EXTRA_REMINDER_KEY, event.reminderKey)
                putExtra(ScheduledOrderReminderReceiver.EXTRA_ORDER_ID, event.orderId)
                putExtra(ScheduledOrderReminderReceiver.EXTRA_TITLE, event.title)
                putExtra(ScheduledOrderReminderReceiver.EXTRA_BODY, event.body)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    event.triggerAtMillis,
                    pi
                )
            } catch (_: SecurityException) {
                try {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, event.triggerAtMillis, pi)
                } catch (_: Exception) {
                }
            }
        }

        prefs.edit().putStringSet(KEY_ACTIVE_KEYS, newKeys).apply()
    }

    private fun cancelAlarm(context: Context, alarmManager: AlarmManager, reminderKey: String) {
        val requestCode = (reminderKey.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
        val intent = Intent(context, ScheduledOrderReminderReceiver::class.java)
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
