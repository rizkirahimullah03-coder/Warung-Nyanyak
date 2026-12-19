package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.example.messaging.NotificationHelper
import com.example.model.NotificationKind
import com.example.model.NotificationPreferences
import com.example.model.UserRole
import com.example.model.WarungNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationDisplayTest {

    private lateinit var app: Application
    private lateinit var manager: NotificationManager

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("kas_warung_notif_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(manager).setNotificationsEnabled(true)
    }

    @Test
    fun ensureChannels_createsHighImportanceV2ChannelAndDeletesLegacy() {
        manager.createNotificationChannel(
            NotificationChannel("warung_alerts_sound", "Old", NotificationManager.IMPORTANCE_DEFAULT)
        )
        manager.createNotificationChannel(
            NotificationChannel("warung_alerts_silent", "Old Silent", NotificationManager.IMPORTANCE_LOW)
        )

        NotificationHelper.ensureChannels(app)

        assertNull(manager.getNotificationChannel("warung_alerts_sound"))
        assertNull(manager.getNotificationChannel("warung_alerts_silent"))

        val soundChannel = manager.getNotificationChannel(NotificationHelper.CHANNEL_SOUND)
        assertNotNull(soundChannel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, soundChannel.importance)
        assertTrue(soundChannel.shouldVibrate())

        val silentChannel = manager.getNotificationChannel(NotificationHelper.CHANNEL_SILENT)
        assertNotNull(silentChannel)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, silentChannel.importance)
        assertFalse(silentChannel.shouldVibrate())
    }

    @Test
    fun showSystemNotification_postsHeadsUpNotificationWithMaskedBodyAndPendingIntent() {
        val posted = NotificationHelper.showSystemNotification(
            context = app,
            notificationId = "notif_abc",
            title = "Pemasukan Baru",
            maskedBody = "Pemasukan Kasir Rp ••••• (Tunai) oleh Budi, 10.15",
            targetKind = "TRANSACTION",
            targetId = "tx_123",
            soundEnabledOverride = true
        )

        assertTrue(posted)
        val notifications = shadowOf(manager).allNotifications
        assertEquals(1, notifications.size)
        val notif = notifications.first()
        assertEquals(NotificationHelper.CHANNEL_SOUND, notif.channelId)
        assertEquals("Pemasukan Baru", notif.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(
            "Pemasukan Kasir Rp ••••• (Tunai) oleh Budi, 10.15",
            notif.extras.getString(Notification.EXTRA_TEXT)
        )
        assertEquals(NotificationCompat.PRIORITY_HIGH, notif.priority)
        assertEquals(NotificationCompat.CATEGORY_MESSAGE, notif.category)
        assertEquals(NotificationCompat.VISIBILITY_PRIVATE, notif.visibility)
        assertNotNull(notif.contentIntent)
        assertNotNull(notif.smallIcon)
    }

    @Test
    fun showSystemNotification_silentModeUsesSilentChannel() {
        val posted = NotificationHelper.showSystemNotification(
            context = app,
            notificationId = "notif_silent",
            title = "Pengeluaran Baru",
            maskedBody = "Pengeluaran Bahan Rp •••••",
            targetKind = "TRANSACTION",
            targetId = "tx_456",
            soundEnabledOverride = false
        )

        assertTrue(posted)
        val notif = shadowOf(manager).allNotifications.single()
        assertEquals(NotificationHelper.CHANNEL_SILENT, notif.channelId)
        assertEquals(NotificationCompat.PRIORITY_DEFAULT, notif.priority)
    }

    @Test
    fun dispatchIncomingAlerts_seedsBaseline_thenPostsFreshExternalAndDeduplicates() {
        val now = 1_700_000_000_000L
        val prefs = NotificationPreferences(id = "ceo@warung.id", email = "ceo@warung.id", soundEnabled = true)

        val oldNotif = WarungNotification(
            id = "old_1",
            kind = NotificationKind.NEW_TX.value,
            title = "Transaksi Lama",
            prefixText = "Pemasukan Lama",
            amount = 25000L,
            suffixText = "oleh Staf",
            actorEmail = "staf@warung.id",
            createdAtMillis = now - 60_000L
        )

        // Kunjungan pertama hanya menyimpan baseline, tidak membanjiri layar HP
        val baselinePosted = NotificationHelper.dispatchIncomingAlerts(
            context = app,
            role = UserRole.CEO,
            currentUserEmail = "ceo@warung.id",
            staffModeActive = false,
            notifications = listOf(oldNotif),
            prefs = prefs,
            nowMillis = now
        )
        assertEquals(0, baselinePosted)
        assertTrue(shadowOf(manager).allNotifications.isEmpty())

        // Transaksi baru dari staf (bahkan jika jam HP staf lebih lambat 15 detik dari CEO)
        val freshFromStaff = WarungNotification(
            id = "new_staff_1",
            kind = NotificationKind.NEW_TX.value,
            title = "Penjualan Kasir Baru",
            prefixText = "Pemasukan Kasir",
            amount = 75000L,
            suffixText = "(Tunai) oleh Staf",
            actorEmail = "staf@warung.id",
            createdAtMillis = now - 15_000L
        )
        val ownTx = WarungNotification(
            id = "new_ceo_1",
            kind = NotificationKind.NEW_TX.value,
            title = "Pemasukan Baru",
            prefixText = "Pemasukan Sendiri",
            amount = 50000L,
            suffixText = "oleh CEO",
            actorEmail = "ceo@warung.id",
            createdAtMillis = now
        )

        val posted = NotificationHelper.dispatchIncomingAlerts(
            context = app,
            role = UserRole.CEO,
            currentUserEmail = "ceo@warung.id",
            staffModeActive = false,
            notifications = listOf(oldNotif, freshFromStaff, ownTx),
            prefs = prefs,
            nowMillis = now
        )
        assertEquals(1, posted)
        val postedNotif = shadowOf(manager).allNotifications.single()
        assertEquals("Penjualan Kasir Baru", postedNotif.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(postedNotif.extras.getString(Notification.EXTRA_TEXT).orEmpty().contains("Rp •••••"))
        assertFalse(postedNotif.extras.getString(Notification.EXTRA_TEXT).orEmpty().contains("75.000"))

        // Snapshot emit ulang tidak memunculkan notifikasi ganda
        val duplicatePosted = NotificationHelper.dispatchIncomingAlerts(
            context = app,
            role = UserRole.CEO,
            currentUserEmail = "ceo@warung.id",
            staffModeActive = false,
            notifications = listOf(oldNotif, freshFromStaff, ownTx),
            prefs = prefs,
            nowMillis = now + 5_000L
        )
        assertEquals(0, duplicatePosted)
        assertEquals(1, shadowOf(manager).allNotifications.size)
    }

    @Test
    fun dispatchIncomingAlerts_respectsStaffRole_staffMode_andDisabledPrefs() {
        val now = 1_700_000_000_000L
        val prefs = NotificationPreferences(id = "ceo@warung.id", email = "ceo@warung.id", enableNewTx = true)

        // Seed baseline kosong
        NotificationHelper.dispatchIncomingAlerts(
            context = app,
            role = UserRole.CEO,
            currentUserEmail = "ceo@warung.id",
            staffModeActive = false,
            notifications = emptyList(),
            prefs = prefs,
            nowMillis = now
        )

        val staffAlert = WarungNotification(
            id = "alert_1",
            kind = NotificationKind.NEW_TX.value,
            title = "Pemasukan Baru",
            prefixText = "Pemasukan",
            amount = 30000L,
            actorEmail = "staf@warung.id",
            createdAtMillis = now
        )

        // Akun STAF tidak pernah menerima banner
        assertEquals(
            0,
            NotificationHelper.dispatchIncomingAlerts(
                context = app,
                role = UserRole.STAF,
                currentUserEmail = "staf@warung.id",
                staffModeActive = false,
                notifications = listOf(staffAlert),
                prefs = prefs,
                nowMillis = now
            )
        )

        // CEO dalam Mode Staf tidak menerima banner atau bunyi
        assertEquals(
            0,
            NotificationHelper.dispatchIncomingAlerts(
                context = app,
                role = UserRole.CEO,
                currentUserEmail = "ceo@warung.id",
                staffModeActive = true,
                notifications = listOf(staffAlert),
                prefs = prefs,
                nowMillis = now
            )
        )

        // Jika preferensi jenis notifikasi dimatikan, tidak muncul
        val disabledAlert = staffAlert.copy(id = "alert_2")
        assertEquals(
            0,
            NotificationHelper.dispatchIncomingAlerts(
                context = app,
                role = UserRole.CEO,
                currentUserEmail = "ceo@warung.id",
                staffModeActive = false,
                notifications = listOf(disabledAlert),
                prefs = prefs.copy(enableNewTx = false),
                nowMillis = now
            )
        )

        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }
}
