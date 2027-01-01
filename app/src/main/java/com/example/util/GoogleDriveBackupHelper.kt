package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LastBackupInfo(
    val timestampMillis: Long = 0L,
    val fileName: String = "",
    val totalRecords: Int = 0,
    val destinationLabel: String = "",
    val fileSizeBytes: Long = 0L
) {
    val hasBackup: Boolean get() = timestampMillis > 0L
}

data class BackupFilePreview(
    val version: Int,
    val appName: String,
    val exportedAt: String,
    val exportedBy: String,
    val activeCabangId: String,
    val totalRecords: Int,
    val collectionCounts: Map<String, Int>,
    val isLegacyV1: Boolean
) {
    val transactionsCount: Int
        get() = collectionCounts["transactions"] ?: 0
    val menusCount: Int
        get() = collectionCounts["menu"] ?: 0
    val customersCount: Int
        get() = collectionCounts["pelanggan"] ?: 0
    val debtsCount: Int
        get() = collectionCounts["debts"] ?: 0
    val ordersCount: Int
        get() = (collectionCounts["sales_orders"] ?: 0) +
            (collectionCounts["antrian_makol"] ?: 0) +
            (collectionCounts["pesanan_terjadwal"] ?: 0)
}

object GoogleDriveBackupHelper {
    const val BACKUP_APP_NAME = "Kas Warung Nyanyak"
    const val GOOGLE_DRIVE_PACKAGE = "com.google.android.apps.docs"
    const val MIME_JSON = "application/json"
    const val MAX_BACKUP_FILE_BYTES = 25L * 1024L * 1024L // 25 MB safety bound

    private const val PREFS_NAME = "warung_drive_backup_prefs"
    private const val KEY_LAST_TS = "last_backup_ts"
    private const val KEY_LAST_NAME = "last_backup_name"
    private const val KEY_LAST_RECORDS = "last_backup_records"
    private const val KEY_LAST_DEST = "last_backup_dest"
    private const val KEY_LAST_SIZE = "last_backup_size"
    private const val KEY_INCLUDE_PHOTOS = "include_receipt_photos"

    fun exportsDir(context: Context): File {
        return File(context.cacheDir, "exports").apply {
            if (!exists()) mkdirs()
        }
    }

    fun generateBackupFileName(now: Date = Date()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now)
        return "Cadangan_Kas_Warung_Nyanyak_$stamp.json"
    }

    fun isGoogleDriveInstalled(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    GOOGLE_DRIVE_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(GOOGLE_DRIVE_PACKAGE, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Membuat Intent yang langsung mengarah ke aplikasi Google Drive ("Simpan ke Drive").
     * Mengembalikan null jika Google Drive tidak terpasang atau tidak menerima MIME JSON.
     */
    fun buildSaveToDriveIntent(context: Context, file: File): Intent? {
        if (!isGoogleDriveInstalled(context)) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = MIME_JSON
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            putExtra(Intent.EXTRA_TITLE, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setPackage(GOOGLE_DRIVE_PACKAGE)
        }
        return if (intent.resolveActivity(context.packageManager) != null) intent else null
    }

    fun buildShareBackupIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = MIME_JSON
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Cadangan Kas Warung Nyanyak")
            putExtra(Intent.EXTRA_TITLE, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Simpan ke Google Drive atau Bagikan")
    }

    fun copyFileToUri(context: Context, source: File, destinationUri: Uri) {
        val output = context.contentResolver.openOutputStream(destinationUri)
            ?: throw IllegalStateException("Tidak dapat membuka lokasi tujuan penyimpanan.")
        output.use { out ->
            source.inputStream().use { input ->
                input.copyTo(out)
            }
        }
    }

    fun readTextFromUriSafely(
        context: Context,
        uri: Uri,
        maxBytes: Long = MAX_BACKUP_FILE_BYTES
    ): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("File cadangan tidak dapat dibuka.")
        input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0L
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException(
                        "Ukuran file cadangan melebihi batas aman (${maxBytes / (1024 * 1024)} MB)."
                    )
                }
                out.write(buffer, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    fun parseBackupPreview(jsonText: String): Result<BackupFilePreview> = runCatching {
        val trimmed = jsonText.trim()
        require(trimmed.startsWith("{")) { "Format file bukan JSON cadangan yang valid." }
        val root = JSONObject(trimmed)
        val appName = root.optString("app", "").trim()
        require(appName == BACKUP_APP_NAME) {
            "File ini bukan cadangan dari aplikasi $BACKUP_APP_NAME."
        }
        val exportedAt = root.optString("exportedAt", "-")
        val exportedBy = root.optString("exportedBy", "-")
        val activeCabangId = root.optString("activeCabangId", "")
        val version = root.optInt("backupVersion", 1)

        val counts = linkedMapOf<String, Int>()
        val collectionsObj = root.optJSONObject("collections")
        val isLegacyV1 = collectionsObj == null

        if (collectionsObj != null) {
            val keys = collectionsObj.keys()
            while (keys.hasNext()) {
                val col = keys.next()
                val arr = collectionsObj.optJSONArray(col)
                if (arr != null && arr.length() > 0) {
                    counts[col] = arr.length()
                }
            }
        } else {
            // Kompatibel dengan file cadangan versi lama (v1)
            val legacyMap = listOf(
                "users" to "users",
                "platforms" to "platforms",
                "categories" to "categories",
                "transactions" to "transactions",
                "cashClosings" to "cash_closings",
                "debts" to "debts",
                "activityLogs" to "activity_logs"
            )
            for ((jsonKey, colName) in legacyMap) {
                val arr: JSONArray? = root.optJSONArray(jsonKey)
                if (arr != null && arr.length() > 0) {
                    counts[colName] = arr.length()
                }
            }
        }

        val totalRecords = counts.values.sum()
        require(totalRecords > 0) { "File cadangan kosong (tidak ada data untuk dipulihkan)." }

        BackupFilePreview(
            version = version,
            appName = appName,
            exportedAt = exportedAt,
            exportedBy = exportedBy,
            activeCabangId = activeCabangId,
            totalRecords = totalRecords,
            collectionCounts = counts,
            isLegacyV1 = isLegacyV1
        )
    }

    fun saveLastBackupInfo(
        context: Context,
        info: LastBackupInfo
    ) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_TS, info.timestampMillis)
            .putString(KEY_LAST_NAME, info.fileName)
            .putInt(KEY_LAST_RECORDS, info.totalRecords)
            .putString(KEY_LAST_DEST, info.destinationLabel)
            .putLong(KEY_LAST_SIZE, info.fileSizeBytes)
            .apply()
    }

    fun loadLastBackupInfo(context: Context): LastBackupInfo {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return LastBackupInfo(
            timestampMillis = prefs.getLong(KEY_LAST_TS, 0L),
            fileName = prefs.getString(KEY_LAST_NAME, "").orEmpty(),
            totalRecords = prefs.getInt(KEY_LAST_RECORDS, 0),
            destinationLabel = prefs.getString(KEY_LAST_DEST, "").orEmpty(),
            fileSizeBytes = prefs.getLong(KEY_LAST_SIZE, 0L)
        )
    }

    fun setIncludeReceiptPhotos(context: Context, include: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INCLUDE_PHOTOS, include)
            .apply()
    }

    fun getIncludeReceiptPhotos(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_INCLUDE_PHOTOS, true)
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
