package com.example

import com.example.data.BackupJsonCodec
import com.example.util.GoogleDriveBackupHelper
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GoogleDriveBackupTest {

    @Test
    fun backupJsonCodec_roundTripsFirestoreTypesAndTimestamps() {
        val ts = Timestamp(1_767_225_600L, 123_456_000)
        val original = mapOf(
            "amount" to 150_000L,
            "rate" to 12.5,
            "wholeDouble" to 42.0,
            "active" to true,
            "note" to "Nasi Goreng",
            "createdAt" to ts,
            "items" to listOf("Ayam", "Es Teh"),
            "meta" to mapOf("branch" to "cabang_1", "seq" to 7L)
        )

        val encoded = BackupJsonCodec.encodeValue(original) as JSONObject
        val decoded = BackupJsonCodec.decodeMap(encoded)

        assertEquals(150_000L, decoded["amount"])
        assertEquals(12.5, decoded["rate"])
        assertEquals(42L, decoded["wholeDouble"])
        assertEquals(true, decoded["active"])
        assertEquals("Nasi Goreng", decoded["note"])
        assertEquals(ts, decoded["createdAt"])
        assertEquals(listOf("Ayam", "Es Teh"), decoded["items"])
        @Suppress("UNCHECKED_CAST")
        val meta = decoded["meta"] as Map<String, Any?>
        assertEquals("cabang_1", meta["branch"])
        assertEquals(7L, meta["seq"])
    }

    @Test
    fun parseBackupPreview_parsesV2FullBackupAccurately() {
        val root = JSONObject().apply {
            put("app", GoogleDriveBackupHelper.BACKUP_APP_NAME)
            put("backupVersion", 2)
            put("exportedAt", "2027-01-01T10:00:00")
            put("exportedBy", "Rizki")
            put("collections", JSONObject().apply {
                put("transactions", JSONArray().apply {
                    put(JSONObject().put("__id", "tx1").put("data", JSONObject()))
                    put(JSONObject().put("__id", "tx2").put("data", JSONObject()))
                    put(JSONObject().put("__id", "tx3").put("data", JSONObject()))
                })
                put("menu", JSONArray().apply {
                    put(JSONObject().put("__id", "m1").put("data", JSONObject()))
                    put(JSONObject().put("__id", "m2").put("data", JSONObject()))
                })
                put("pelanggan", JSONArray().apply {
                    put(JSONObject().put("__id", "p1").put("data", JSONObject()))
                })
                put("sales_orders", JSONArray().apply {
                    put(JSONObject().put("__id", "o1").put("data", JSONObject()))
                })
            })
        }

        val preview = GoogleDriveBackupHelper.parseBackupPreview(root.toString()).getOrThrow()
        assertFalse(preview.isLegacyV1)
        assertEquals(2, preview.version)
        assertEquals("Rizki", preview.exportedBy)
        assertEquals(7, preview.totalRecords)
        assertEquals(3, preview.transactionsCount)
        assertEquals(2, preview.menusCount)
        assertEquals(1, preview.customersCount)
        assertEquals(1, preview.ordersCount)
    }

    @Test
    fun parseBackupPreview_supportsLegacyV1Format() {
        val root = JSONObject().apply {
            put("app", GoogleDriveBackupHelper.BACKUP_APP_NAME)
            put("exportedAt", "2026-12-30T09:00:00")
            put("transactions", JSONArray().apply {
                put(JSONObject().put("id", "tx1"))
                put(JSONObject().put("id", "tx2"))
            })
            put("debts", JSONArray().apply {
                put(JSONObject().put("id", "d1"))
            })
        }

        val preview = GoogleDriveBackupHelper.parseBackupPreview(root.toString()).getOrThrow()
        assertTrue(preview.isLegacyV1)
        assertEquals(3, preview.totalRecords)
        assertEquals(2, preview.transactionsCount)
        assertEquals(1, preview.debtsCount)
    }

    @Test
    fun parseBackupPreview_rejectsInvalidAndForeignJson() {
        val foreign = JSONObject().apply {
            put("app", "Aplikasi Lain")
            put("transactions", JSONArray().put(JSONObject().put("id", "1")))
        }.toString()

        assertTrue(GoogleDriveBackupHelper.parseBackupPreview(foreign).isFailure)
        assertTrue(GoogleDriveBackupHelper.parseBackupPreview("not json").isFailure)
        assertTrue(
            GoogleDriveBackupHelper.parseBackupPreview(
                JSONObject().put("app", GoogleDriveBackupHelper.BACKUP_APP_NAME).toString()
            ).isFailure
        )
    }
}
