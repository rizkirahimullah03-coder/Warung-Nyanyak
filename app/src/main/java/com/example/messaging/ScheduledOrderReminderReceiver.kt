package com.example.messaging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.model.NotificationKind
import com.example.model.NotificationTargetKind

/**
 * BroadcastReceiver untuk menampilkan pengingat lokal Pesanan Terjadwal
 * walaupun aplikasi sedang tertutup atau layar HP mati.
 */
class ScheduledOrderReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderKey = intent.getStringExtra(EXTRA_REMINDER_KEY).orEmpty()
        val orderId = intent.getStringExtra(EXTRA_ORDER_ID).orEmpty()
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Pengingat Pesanan Terjadwal"
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        if (reminderKey.isBlank()) return

        if (!NotificationHelper.isKindEnabled(context, NotificationKind.SCHEDULED_ORDER_REMINDER)) {
            return
        }
        val storedEmail = NotificationHelper.getStoredEmail(context)
        if (storedEmail.isNotBlank() && NotificationHelper.hasShownNotification(context, storedEmail, reminderKey)) {
            return
        }
        if (storedEmail.isNotBlank()) {
            NotificationHelper.markNotificationShown(context, storedEmail, reminderKey)
        }
        if (NotificationHelper.isCurrentlyInDnd(context)) {
            return
        }
        NotificationHelper.showSystemNotification(
            context = context,
            notificationId = reminderKey,
            title = title,
            maskedBody = body.ifBlank { "Ada pesanan terjadwal yang perlu disiapkan." },
            targetKind = NotificationTargetKind.SCHEDULED_ORDER.value,
            targetId = orderId,
            channelOverride = NotificationHelper.CHANNEL_SCHEDULED_REMINDER
        )
    }

    companion object {
        const val EXTRA_REMINDER_KEY = "extra_scheduled_reminder_key"
        const val EXTRA_ORDER_ID = "extra_scheduled_order_id"
        const val EXTRA_TITLE = "extra_scheduled_title"
        const val EXTRA_BODY = "extra_scheduled_body"
    }
}
