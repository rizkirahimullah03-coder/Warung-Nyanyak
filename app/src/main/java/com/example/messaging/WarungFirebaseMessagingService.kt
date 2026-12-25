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
        val role = NotificationHelper.getStoredRole(applicationContext) ?: return
        val cabangId = NotificationHelper.getStoredCabangId(applicationContext)
        if (Firebase.auth.currentUser != null) {
            serviceScope.launch {
                val repo = WarungRepository(applicationContext)
                repo.upsertFcmToken(token, role, cabangId)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val kind = NotificationKind.fromRaw(data["kind"] ?: NotificationKind.NEW_TX.value)

        // Aturan peran: Staf HANYA boleh menerima pengingat Pesanan Terjadwal (bukan notifikasi keuangan)
        val storedRole = NotificationHelper.getStoredRole(applicationContext)
        val isExec = storedRole == UserRole.CEO || storedRole == UserRole.OWNER
        if (kind.isFinancial) {
            if (!isExec) return
            if (NotificationHelper.isStaffModeActive(applicationContext)) return
        }

        if (!NotificationHelper.isKindEnabled(applicationContext, kind)) return

        val notifId = data["notificationId"] ?: message.messageId ?: System.currentTimeMillis().toString()
        val storedEmail = NotificationHelper.getStoredEmail(applicationContext)
        if (storedEmail.isNotBlank()) {
            if (NotificationHelper.hasShownNotification(applicationContext, storedEmail, notifId)) {
                return
            }
            NotificationHelper.markNotificationShown(applicationContext, storedEmail, notifId)
        }

        if (NotificationHelper.isCurrentlyInDnd(applicationContext)) return

        val branchLabel = data["cabangName"] ?: NotificationHelper.getStoredCabangName(applicationContext)
        val baseTitle = data["title"] ?: message.notification?.title ?: kind.label
        val title = if (branchLabel.isNotBlank() && !baseTitle.contains(branchLabel, ignoreCase = true)) {
            "$baseTitle • $branchLabel"
        } else {
            baseTitle
        }

        val showNominal = NotificationHelper.isShowNominalEnabled(applicationContext)
        val body = if (kind == NotificationKind.SCHEDULED_ORDER_REMINDER) {
            data["body"] ?: message.notification?.body
                ?: listOf(data["prefixText"].orEmpty(), data["suffixText"].orEmpty())
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "Ada pesanan terjadwal yang perlu disiapkan." }
        } else {
            val rawBody = data["body"] ?: message.notification?.body
                ?: listOf(data["prefixText"].orEmpty(), data["suffixText"].orEmpty())
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "Ada pembaruan data kas warung. Ketuk untuk lihat detail." }
            if (showNominal) rawBody else rawBody.replace(Regex("Rp\\s?[0-9.,]+"), "Rp •••••")
        }

        val targetKind = data["targetKind"] ?: if (kind == NotificationKind.SCHEDULED_ORDER_REMINDER) "SCHEDULED_ORDER" else "TRANSACTION"
        val targetId = data["targetId"].orEmpty()

        // Jika aplikasi sedang terbuka di depan, tampilkan banner in-app & cegah duplikat notifikasi sistem
        if (NotificationHelper.isAppInForeground) {
            NotificationHelper.inAppBannerEvents.tryEmit(
                NotificationHelper.InAppBannerEvent(
                    notificationId = notifId,
                    title = title,
                    body = body,
                    targetKind = targetKind,
                    targetId = targetId
                )
            )
            NotificationHelper.playInAppChime(applicationContext)
            return
        }

        NotificationHelper.showSystemNotification(
            context = applicationContext,
            notificationId = notifId,
            title = title,
            maskedBody = body,
            targetKind = targetKind,
            targetId = targetId,
            channelOverride = if (kind == NotificationKind.SCHEDULED_ORDER_REMINDER) {
                NotificationHelper.CHANNEL_SCHEDULED_REMINDER
            } else null
        )
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
