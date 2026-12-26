package com.example.messaging

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.model.DailyDigestCalculator
import com.example.model.NotificationTargetKind
import com.example.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Menerima alarm harian untuk menampilkan Ringkasan Harian (CEO/Owner) dan
 * menjalankan cadangan otomatis ke Google Sheets saat aplikasi tertutup.
 */
class DailyDigestReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = DailyDigestScheduler.readPrefs(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

        when (intent.action) {
            ACTION_DAILY_DIGEST -> {
                val role = NotificationHelper.getStoredRole(context)
                if (role?.canManageCategoriesAndPlatforms == true) {
                    val cabangName = prefs.getString(DailyDigestScheduler.KEY_CABANG_NAME, "Warung Nyanyak") ?: "Warung Nyanyak"
                    val title = prefs.getString(DailyDigestScheduler.KEY_DIGEST_TITLE, "Ringkasan Harian • $cabangName")
                        ?: "Ringkasan Harian • $cabangName"
                    val body = prefs.getString(DailyDigestScheduler.KEY_DIGEST_BODY, "Buka aplikasi untuk melihat ringkasan penjualan, laba, dan selisih tutup kas hari ini.")
                        ?: "Buka aplikasi untuk melihat ringkasan hari ini."
                    val notifId = "daily_digest_${Formatters.todayDateKey()}"
                    NotificationHelper.showSystemNotification(
                        context = context,
                        notificationId = notifId,
                        title = title,
                        maskedBody = body,
                        targetKind = NotificationTargetKind.SUMMARY.value,
                        targetId = Formatters.todayDateKey(),
                        channelOverride = NotificationHelper.CHANNEL_SOUND
                    )
                }
                if (prefs.getBoolean(DailyDigestScheduler.KEY_DIGEST_ENABLED, true) && alarmManager != null) {
                    val timeStr = prefs.getString(DailyDigestScheduler.KEY_DIGEST_TIME, "22:00") ?: "22:00"
                    val nextAt = DailyDigestCalculator.nextTriggerMillis(timeStr, System.currentTimeMillis() + 120_000L)
                    DailyDigestScheduler.scheduleSingle(context, alarmManager, 94101, ACTION_DAILY_DIGEST, nextAt)
                }
            }

            ACTION_DAILY_BACKUP -> {
                val pending = goAsync()
                val webhookUrl = prefs.getString(DailyDigestScheduler.KEY_WEBHOOK_URL, "").orEmpty()
                val cabangId = prefs.getString(DailyDigestScheduler.KEY_CABANG_ID, "cabang_1").orEmpty()
                val cabangName = prefs.getString(DailyDigestScheduler.KEY_CABANG_NAME, "Cabang 1").orEmpty()
                val dateKey = prefs.getString(DailyDigestScheduler.KEY_DIGEST_DATE, Formatters.todayDateKey()).orEmpty()
                val sales = prefs.getLong(DailyDigestScheduler.KEY_DIGEST_SALES, 0L)
                val expense = prefs.getLong(DailyDigestScheduler.KEY_DIGEST_EXPENSE, 0L)
                val profit = prefs.getLong(DailyDigestScheduler.KEY_DIGEST_PROFIT, 0L)
                val diff = prefs.getLong(DailyDigestScheduler.KEY_DIGEST_DIFF, 0L)
                val cancels = prefs.getInt(DailyDigestScheduler.KEY_DIGEST_CANCEL, 0)

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val ok = postDailyBackup(
                            webhookUrl = webhookUrl,
                            cabangId = cabangId,
                            cabangName = cabangName,
                            dateKey = dateKey,
                            totalSales = sales,
                            totalExpense = expense,
                            netProfit = profit,
                            closingDiff = diff,
                            cancelledCount = cancels
                        )
                        DailyDigestScheduler.recordBackupOutcome(
                            context,
                            if (ok) "Berhasil (otomatis)" else "Gagal menghubungi webhook"
                        )
                    } finally {
                        if (prefs.getBoolean(DailyDigestScheduler.KEY_BACKUP_ENABLED, false) &&
                            webhookUrl.startsWith("https://") &&
                            alarmManager != null
                        ) {
                            val timeStr = prefs.getString(DailyDigestScheduler.KEY_BACKUP_TIME, "22:30") ?: "22:30"
                            val nextAt = DailyDigestCalculator.nextTriggerMillis(timeStr, System.currentTimeMillis() + 120_000L)
                            DailyDigestScheduler.scheduleSingle(context, alarmManager, 94102, ACTION_DAILY_BACKUP, nextAt)
                        }
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_DAILY_DIGEST = "com.aistudio.warungnyanyak.ACTION_DAILY_DIGEST"
        const val ACTION_DAILY_BACKUP = "com.aistudio.warungnyanyak.ACTION_DAILY_BACKUP"

        fun postDailyBackup(
            webhookUrl: String,
            cabangId: String,
            cabangName: String,
            dateKey: String,
            totalSales: Long,
            totalExpense: Long,
            netProfit: Long,
            closingDiff: Long,
            cancelledCount: Int
        ): Boolean {
            val target = webhookUrl.trim()
            if (target.isBlank() || !target.startsWith("https://")) return false
            var conn: HttpURLConnection? = null
            return try {
                val payload = JSONObject().apply {
                    put("source", "kas_warung_nyanyak_daily_backup")
                    put("type", "DAILY_BACKUP")
                    put("cabangId", cabangId)
                    put("cabangName", cabangName)
                    put("dateKey", dateKey)
                    put("totalSales", totalSales)
                    put("totalExpense", totalExpense)
                    put("netProfit", netProfit)
                    put("closingDifference", closingDiff)
                    put("cancelledCount", cancelledCount)
                    put("timestampMillis", System.currentTimeMillis())
                }.toString()

                conn = (URL(target).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    instanceFollowRedirects = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload)
                    writer.flush()
                }
                conn.responseCode in 200..399
            } catch (_: Exception) {
                false
            } finally {
                conn?.disconnect()
            }
        }
    }
}
