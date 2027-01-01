package com.example.data

import android.content.Context
import com.example.model.DEFAULT_CABANG_ID
import com.example.util.GoogleDriveBackupHelper
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupExportResult(
    val file: File,
    val totalRecords: Int,
    val fileSizeBytes: Long,
    val collectionCounts: Map<String, Int>,
    val skippedCollections: List<String>
)

data class BackupRestoreResult(
    val restoredRecords: Int,
    val skippedRecords: Int,
    val failedCollections: List<String>
)

object BackupJsonCodec {
    private const val TAG_KEY = "__t"
    private const val TAG_TIMESTAMP = "ts"

    fun encodeValue(value: Any?): Any {
        return when (value) {
            null -> JSONObject.NULL
            is Timestamp -> JSONObject().apply {
                put(TAG_KEY, TAG_TIMESTAMP)
                put("s", value.seconds)
                put("n", value.nanoseconds)
            }
            is Boolean -> value
            is Byte -> value.toLong()
            is Short -> value.toLong()
            is Int -> value.toLong()
            is Long -> value
            is Float -> if (value.isFinite()) value.toDouble() else 0.0
            is Double -> if (value.isFinite()) value else 0.0
            is String -> value
            is Map<*, *> -> JSONObject().apply {
                value.forEach { (k, v) ->
                    if (k is String) put(k, encodeValue(v))
                }
            }
            is List<*> -> JSONArray().apply {
                value.forEach { put(encodeValue(it)) }
            }
            else -> value.toString()
        }
    }

    fun decodeValue(value: Any?): Any? {
        return when (value) {
            null, JSONObject.NULL -> null
            is JSONObject -> {
                if (value.length() == 3 && value.optString(TAG_KEY) == TAG_TIMESTAMP &&
                    value.has("s") && value.has("n")
                ) {
                    Timestamp(value.getLong("s"), value.getInt("n"))
                } else {
                    val out = linkedMapOf<String, Any?>()
                    val keys = value.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        out[k] = decodeValue(value.opt(k))
                    }
                    out
                }
            }
            is JSONArray -> {
                val list = ArrayList<Any?>(value.length())
                for (i in 0 until value.length()) {
                    list.add(decodeValue(value.opt(i)))
                }
                list
            }
            is Int -> value.toLong()
            is Short -> value.toLong()
            is Byte -> value.toLong()
            is Long -> value
            is Float -> value.toDouble()
            is Double -> {
                // Pastikan bilangan bulat besar/kecil kembali menjadi Long agar sesuai aturan Firestore (is int)
                if (value.isFinite() && value % 1.0 == 0.0 && value >= Long.MIN_VALUE.toDouble() && value <= Long.MAX_VALUE.toDouble()) {
                    value.toLong()
                } else {
                    value
                }
            }
            is Boolean -> value
            is String -> value
            else -> value.toString()
        }
    }

    fun decodeMap(obj: JSONObject): MutableMap<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = decodeValue(obj.opt(k))
        }
        return map
    }
}

class FullBackupRepository(
    private val db: FirebaseFirestore
) {
    companion object {
        const val BACKUP_VERSION = 2
        const val WARUNG_ID = "warung_nyanyak"

        // Urutan pemulihan agar data master tersedia sebelum data transaksi
        val BACKUP_COLLECTIONS = listOf(
            "cabang",
            "users",
            "platforms",
            "categories",
            "menu_categories",
            "menu",
            "menu_cabang",
            "menu_costs",
            "menu_costs_cabang",
            "pelanggan",
            "suppliers",
            "stok_gudang",
            "resep_menu",
            "diskon_promo",
            "warung_settings",
            "transactions",
            "cash_closings",
            "debts",
            "transfer_antar_cabang",
            "sales_orders",
            "antrian_makol",
            "pesanan_terjadwal",
            "invoices",
            "retur_barang",
            "drawer_movements",
            "uang_laci_harian",
            "tiket_dapur",
            "meja_warung",
            "bill_terbuka",
            "pembelian_bahan",
            "activity_logs"
        )

        private val IMMUTABLE_TRANSACTION_FIELDS = setOf(
            "warungId",
            "cabangId",
            "createdByUid",
            "createdByEmail",
            "createdAt"
        )
    }

    suspend fun exportCompleteBackupJson(
        context: Context,
        exportedByEmail: String,
        exportedByName: String,
        activeCabangId: String,
        includeReceiptPhotos: Boolean = true
    ): Result<BackupExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val now = Date()
            val fileName = GoogleDriveBackupHelper.generateBackupFileName(now)
            val outFile = File(GoogleDriveBackupHelper.exportsDir(context), fileName)
            val exportedAtIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(now)

            val collectionsJson = JSONObject()
            val counts = linkedMapOf<String, Int>()
            val skippedCollections = mutableListOf<String>()

            for (collectionName in BACKUP_COLLECTIONS) {
                try {
                    val snapshot = db.collection(collectionName).get().await()
                    val docsArray = JSONArray()
                    for (doc in snapshot.documents) {
                        val rawData = doc.data ?: continue
                        val dataObj = JSONObject()
                        for ((field, value) in rawData) {
                            if (!includeReceiptPhotos &&
                                collectionName == "transactions" &&
                                field == "receiptPhotoBase64"
                            ) {
                                dataObj.put(field, "")
                            } else {
                                dataObj.put(field, BackupJsonCodec.encodeValue(value))
                            }
                        }
                        docsArray.put(
                            JSONObject().apply {
                                put("__id", doc.id)
                                put("data", dataObj)
                            }
                        )
                    }
                    collectionsJson.put(collectionName, docsArray)
                    if (docsArray.length() > 0) {
                        counts[collectionName] = docsArray.length()
                    }
                } catch (_: Exception) {
                    skippedCollections.add(collectionName)
                }
            }

            val root = JSONObject().apply {
                put("app", GoogleDriveBackupHelper.BACKUP_APP_NAME)
                put("backupVersion", BACKUP_VERSION)
                put("warungId", WARUNG_ID)
                put("exportedAt", exportedAtIso)
                put("exportedBy", exportedByName.ifBlank { exportedByEmail })
                put("exportedByEmail", exportedByEmail)
                put("activeCabangId", activeCabangId)
                put("includeReceiptPhotos", includeReceiptPhotos)
                put("counts", JSONObject().apply {
                    counts.forEach { (k, v) -> put(k, v) }
                })
                put("collections", collectionsJson)
            }

            BufferedWriter(OutputStreamWriter(FileOutputStream(outFile), Charsets.UTF_8)).use { writer ->
                writer.write(root.toString())
            }

            BackupExportResult(
                file = outFile,
                totalRecords = counts.values.sum(),
                fileSizeBytes = outFile.length(),
                collectionCounts = counts,
                skippedCollections = skippedCollections
            )
        }
    }

    suspend fun restoreFromBackupJson(
        jsonText: String
    ): Result<BackupRestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val authUser = Firebase.auth.currentUser
                ?: throw IllegalStateException("Harus masuk dengan akun Google CEO terlebih dahulu.")
            val authUid = authUser.uid
            val authEmail = authUser.email.orEmpty().trim().lowercase(Locale.ROOT)
            require(authEmail.isNotBlank()) { "Email akun Google tidak ditemukan." }

            // Validasi awal struktur & identitas aplikasi
            GoogleDriveBackupHelper.parseBackupPreview(jsonText).getOrThrow()
            val root = JSONObject(jsonText.trim())
            val collectionsObj = root.optJSONObject("collections")

            if (collectionsObj != null) {
                restoreV2Collections(collectionsObj, authUid, authEmail)
            } else {
                restoreLegacyV1(root, authUid, authEmail)
            }
        }
    }

    private suspend fun restoreV2Collections(
        collectionsObj: JSONObject,
        authUid: String,
        authEmail: String
    ): BackupRestoreResult {
        var restored = 0
        var skipped = 0
        val failedCollections = mutableListOf<String>()

        for (col in BACKUP_COLLECTIONS) {
            val arr = collectionsObj.optJSONArray(col) ?: continue
            if (arr.length() == 0) continue

            // Untuk activity_logs tidak perlu menimpa log lama; tambahkan yang belum ada saja.
            val existingIds: Set<String> = try {
                if (col == "transactions" || col == "activity_logs") {
                    db.collection(col).get().await().documents.mapTo(HashSet()) { it.id }
                } else {
                    emptySet()
                }
            } catch (_: Exception) {
                emptySet()
            }

            val pendingOps = mutableListOf<Triple<String, Map<String, Any?>, Boolean>>() // (id, data, merge)
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                val docId = entry.optString("__id", "").trim()
                val dataObj = entry.optJSONObject("data") ?: continue
                if (docId.isBlank() || docId.contains("/")) {
                    skipped++
                    continue
                }
                // Jangan sampai CEO mengunci/menurunkan akses akunnya sendiri saat restore
                if (col == "users" && docId.equals(authEmail, ignoreCase = true)) {
                    skipped++
                    continue
                }
                if (col == "activity_logs" && docId in existingIds) {
                    skipped++
                    continue
                }

                val data = BackupJsonCodec.decodeMap(dataObj)
                if (col == "transactions") {
                    val sanitized = sanitizeTransactionForRestore(
                        raw = data,
                        exists = docId in existingIds,
                        authUid = authUid,
                        authEmail = authEmail
                    )
                    if (sanitized == null) {
                        skipped++
                        continue
                    }
                    pendingOps.add(Triple(docId, sanitized, docId in existingIds))
                } else {
                    if (data.containsKey("createdAt") && data["createdAt"] == null) {
                        data["createdAt"] = FieldValue.serverTimestamp()
                    }
                    if (data.containsKey("updatedAt") || col in listOf("categories", "platforms", "menu", "cabang")) {
                        data["updatedAt"] = FieldValue.serverTimestamp()
                    }
                    pendingOps.add(Triple(docId, data, true))
                }
            }

            if (pendingOps.isEmpty()) continue
            var colHadError = false
            for (chunk in pendingOps.chunked(250)) {
                try {
                    val batch = db.batch()
                    for ((docId, payload, merge) in chunk) {
                        val ref = db.collection(col).document(docId)
                        if (merge) {
                            batch.set(ref, payload, SetOptions.merge())
                        } else {
                            batch.set(ref, payload)
                        }
                    }
                    batch.commit().await()
                    restored += chunk.size
                } catch (_: Exception) {
                    // Fallback per dokumen agar satu dokumen bermasalah tidak membatalkan semuanya
                    colHadError = true
                    for ((docId, payload, merge) in chunk) {
                        try {
                            val ref = db.collection(col).document(docId)
                            if (merge) {
                                ref.set(payload, SetOptions.merge()).await()
                            } else {
                                ref.set(payload).await()
                            }
                            restored++
                        } catch (_: Exception) {
                            skipped++
                        }
                    }
                }
            }
            if (colHadError) {
                failedCollections.add(col)
            }
        }

        return BackupRestoreResult(
            restoredRecords = restored,
            skippedRecords = skipped,
            failedCollections = failedCollections
        )
    }

    private suspend fun restoreLegacyV1(
        root: JSONObject,
        authUid: String,
        authEmail: String
    ): BackupRestoreResult {
        val synthetic = JSONObject()
        fun wrapArray(sourceKey: String, idKey: String = "id"): JSONArray {
            val src = root.optJSONArray(sourceKey) ?: return JSONArray()
            val out = JSONArray()
            for (i in 0 until src.length()) {
                val item = src.optJSONObject(i) ?: continue
                val id = item.optString(idKey, "").trim()
                if (id.isBlank()) continue
                val data = JSONObject()
                val keys = item.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k == idKey && idKey == "id") continue
                    data.put(k, item.opt(k))
                }
                if (sourceKey == "transactions") {
                    data.put("warungId", WARUNG_ID)
                    data.put("createdByUid", authUid)
                    data.put("createdByEmail", data.optString("createdByEmail", authEmail).ifBlank { authEmail })
                    if (!data.has("feeInputMode")) data.put("feeInputMode", "")
                    if (!data.has("feeInputValue")) data.put("feeInputValue", 0L)
                    if (!data.has("cabangId")) data.put("cabangId", DEFAULT_CABANG_ID)
                } else if (sourceKey in listOf("platforms", "categories", "cashClosings", "debts")) {
                    data.put("warungId", WARUNG_ID)
                    data.put("createdByUid", authUid)
                    data.put("createdByEmail", authEmail)
                }
                out.put(JSONObject().apply {
                    put("__id", id)
                    put("data", data)
                })
            }
            return out
        }

        synthetic.put("users", wrapArray("users", idKey = "email"))
        synthetic.put("platforms", wrapArray("platforms"))
        synthetic.put("categories", wrapArray("categories"))
        synthetic.put("transactions", wrapArray("transactions"))
        synthetic.put("cash_closings", wrapArray("cashClosings"))
        synthetic.put("debts", wrapArray("debts"))
        synthetic.put("activity_logs", wrapArray("activityLogs"))
        return restoreV2Collections(synthetic, authUid, authEmail)
    }

    private fun sanitizeTransactionForRestore(
        raw: MutableMap<String, Any?>,
        exists: Boolean,
        authUid: String,
        authEmail: String
    ): MutableMap<String, Any?>? {
        val amount = (raw["amount"] as? Number)?.toLong() ?: return null
        if (amount <= 0L) return null
        val txAtMillis = (raw["transactionAtMillis"] as? Number)?.toLong() ?: return null
        if (txAtMillis <= 0L) return null

        val out = linkedMapOf<String, Any?>()
        for ((k, v) in raw) {
            if (exists && k in IMMUTABLE_TRANSACTION_FIELDS) continue
            out[k] = v
        }

        if (!exists) {
            out["warungId"] = WARUNG_ID
            out["createdByUid"] = authUid
            out["createdByEmail"] = authEmail
            out["createdAt"] = FieldValue.serverTimestamp()
            out.putIfAbsent("cabangId", DEFAULT_CABANG_ID)
            out.putIfAbsent("createdByRole", "CEO")
            out.putIfAbsent("grossAmount", 0L)
            out.putIfAbsent("platformFee", 0L)
            out.putIfAbsent("platformName", "")
            out.putIfAbsent("feeInputMode", "")
            out.putIfAbsent("feeInputValue", 0L)
            out.putIfAbsent("targetPaymentMethod", "")
            out.putIfAbsent("note", "")
            out.putIfAbsent("receiptPhotoBase64", "")
            out.putIfAbsent("deletedAtMillis", 0L)
        }

        val note = (out["note"] as? String).orEmpty()
        out["note"] = note.take(200)
        val photo = (out["receiptPhotoBase64"] as? String).orEmpty()
        out["receiptPhotoBase64"] = if (photo.length <= 300_000) photo else ""
        val deletedAt = (out["deletedAtMillis"] as? Number)?.toLong() ?: 0L
        out["deletedAtMillis"] = deletedAt.coerceAtLeast(0L)
        out["updatedAt"] = FieldValue.serverTimestamp()
        return out
    }
}
