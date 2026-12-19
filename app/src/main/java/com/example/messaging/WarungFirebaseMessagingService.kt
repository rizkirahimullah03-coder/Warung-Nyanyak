package com.example.messaging

import com.example.data.WarungRepository
import com.example.model.NotificationKind
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class WarungFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        NotificationHelper.saveLastToken(applicationContext, token)
        val role = NotificationHelper.getStoredRole(applicationContext)
        if ((role == UserRole.CEO || role == UserRole.OWNER) && Firebase.auth.currentUser != null) {
            serviceScope.launch {
                val repo = WarungRepository(applicationContext)
                repo.upsertFcmToken(token, role)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        // Hanya CEO dan Owner yang boleh menerima pemberitahuan (dan nonaktif selama Mode Staf aktif)
        if (!NotificationHelper.isExecutiveRoleStored(applicationContext)) return
        if (NotificationHelper.isStaffModeActive(applicationContext)) return

        val data = message.data
        val kind = NotificationKind.fromRaw(data["kind"] ?: NotificationKind.NEW_TX.value)
        if (!NotificationHelper.isKindEnabled(applicationContext, kind)) return

        val notifId = data["notificationId"] ?: message.messageId ?: System.currentTimeMillis().toString()
        val storedEmail = NotificationHelper.getStoredEmail(applicationContext)
        if (storedEmail.isNotBlank()) {
            NotificationHelper.markNotificationShown(applicationContext, storedEmail, notifId)
        }

        val title = data["title"] ?: message.notification?.title ?: kind.label
        val prefix = data["prefixText"].orEmpty()
        val suffix = data["suffixText"].orEmpty()

        // Nominal selalu disembunyikan sebagai "Rp •••••" di notifikasi push sampai diketuk di aplikasi
        val maskedBody = if (prefix.isNotBlank() || suffix.isNotBlank()) {
            listOf(prefix.trim(), "Rp •••••", suffix.trim())
                .filter { it.isNotBlank() }
                .joinToString(" ")
        } else {
            val rawBody = message.notification?.body ?: "Ada pembaruan data kas warung. Ketuk untuk lihat detail."
            rawBody.replace(Regex("Rp\\s?[0-9.,]+"), "Rp •••••")
        }

        NotificationHelper.showSystemNotification(
            context = applicationContext,
            notificationId = notifId,
            title = title,
            maskedBody = maskedBody,
            targetKind = data["targetKind"] ?: "TRANSACTION",
            targetId = data["targetId"].orEmpty()
        )
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
