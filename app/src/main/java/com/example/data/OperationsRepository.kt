package com.example.data

import android.util.Log
import com.example.model.ALL_CABANG_ID
import com.example.model.AppThemeSettings
import com.example.model.CustomerRecord
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DailySummaryRecord
import com.example.model.DiscountMode
import com.example.model.DiscountPromo
import com.example.model.EntryKind
import com.example.model.FeeInputMode
import com.example.model.MonthlySummaryRecord
import com.example.model.PaymentMethod
import com.example.model.ReturnRecord
import com.example.model.StockItem
import com.example.model.SummaryDelta
import com.example.model.SummaryDeltaCalculator
import com.example.model.SupplierRecord
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WARUNG_ID
import com.example.util.Formatters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OperationsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun uid(): String = auth.currentUser?.uid ?: throw IllegalStateException("Silakan login terlebih dahulu.")
    private fun email(): String = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
    private fun displayName(): String {
        val user = auth.currentUser
        return com.example.model.ActiveUserDisplayName.resolve(user?.email, user?.displayName)
    }

    private fun cleanCabang(cabangId: String): String =
        if (cabangId == ALL_CABANG_ID || cabangId.isBlank()) DEFAULT_CABANG_ID else cabangId.trim()

    private fun applySummaryDeltaBestEffort(
        cabangId: String,
        dateKey: String,
        delta: SummaryDelta
    ) {
        if (delta.isZero || dateKey.length < 7) return
        val safeCabang = cleanCabang(cabangId)
        val monthKey = DailySummaryRecord.monthKeyOf(dateKey)
        val now = System.currentTimeMillis()
        try {
            val dailyId = DailySummaryRecord.docId(safeCabang, dateKey)
            db.collection("ringkasan_harian")
                .document(dailyId)
                .set(delta.toDailyFirestoreUpdates(safeCabang, dateKey, now), SetOptions.merge())
                .addOnFailureListener { err ->
                    Log.w("OpsRepo", "Gagal memperbarui ringkasan_harian/$dailyId", err)
                }
            val monthlyId = MonthlySummaryRecord.docId(safeCabang, monthKey)
            db.collection("ringkasan_bulanan")
                .document(monthlyId)
                .set(delta.toMonthlyFirestoreUpdates(safeCabang, monthKey, now), SetOptions.merge())
                .addOnFailureListener { err ->
                    Log.w("OpsRepo", "Gagal memperbarui ringkasan_bulanan/$monthlyId", err)
                }
        } catch (err: Exception) {
            Log.w("OpsRepo", "Gagal menyiapkan pembaruan ringkasan ($safeCabang/$dateKey)", err)
        }
    }

    // --- Pengaturan Tema & Webhook ---
    fun observeThemeSettings(cabangId: String): Flow<AppThemeSettings?> = flow {
        val targetCabang = cleanCabang(cabangId)
        val branchDocRef = db.collection("warung_settings").document("app_theme_$targetCabang")
        val globalDocRef = db.collection("warung_settings").document("app_theme")

        val branchSnap = try {
            branchDocRef.get().await()
        } catch (_: Exception) {
            null
        }
        val activeRef = if (branchSnap != null && branchSnap.exists() && branchSnap.getBoolean("applyToAllBranches") == false) {
            branchDocRef
        } else {
            globalDocRef
        }
        emitAll(
            activeRef.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AppThemeSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { emit(null) }
        )
    }

    suspend fun saveThemeSettings(settings: AppThemeSettings): Result<AppThemeSettings> = runCatching {
        val actorEmail = email()
        val now = System.currentTimeMillis()
        val targetCabang = cleanCabang(settings.cabangId)
        val cleanSettings = settings.copy(
            cabangId = targetCabang,
            primaryHex = settings.safePrimaryHex,
            accentHex = settings.safeAccentHex,
            mode = settings.themeModeEnum.value,
            spreadsheetWebhookUrl = settings.spreadsheetWebhookUrl.trim().take(500),
            updatedByEmail = actorEmail,
            updatedAtMillis = now
        )
        val payload = cleanSettings.toFirestoreMap(actorEmail, now) + mapOf("updatedAt" to FieldValue.serverTimestamp())
        val docId = if (cleanSettings.applyToAllBranches) "app_theme" else "app_theme_$targetCabang"
        db.collection("warung_settings").document(docId).set(payload).await()
        if (cleanSettings.applyToAllBranches) {
            // Hapus override cabang ini agar semua cabang konsisten memakai tema global
            try {
                db.collection("warung_settings").document("app_theme_$targetCabang").delete().await()
            } catch (_: Exception) {}
        }
        cleanSettings
    }

    // --- Pelanggan ---
    fun observeCustomers(cabangId: String): Flow<List<CustomerRecord>> = flow {
        val cId = cleanCabang(cabangId)
        val query = if (cabangId == ALL_CABANG_ID) {
            db.collection("pelanggan")
        } else {
            db.collection("pelanggan").whereEqualTo("cabangId", cId)
        }
        emitAll(
            query.snapshots().map { snap ->
                snap.toObjects(CustomerRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase() }
            }
        )
    }

    suspend fun saveCustomer(existing: CustomerRecord?, cabangId: String, name: String, phone: String, address: String, note: String): Result<Unit> = runCatching {
        val cId = existing?.cabangId?.ifBlank { cleanCabang(cabangId) } ?: cleanCabang(cabangId)
        val ref = if (existing?.id.isNullOrBlank()) db.collection("pelanggan").document() else db.collection("pelanggan").document(existing!!.id)
        val now = System.currentTimeMillis()
        val data = hashMapOf<String, Any>(
            "warungId" to WARUNG_ID,
            "cabangId" to cId,
            "name" to name.trim().take(80),
            "phone" to phone.trim().take(30),
            "address" to address.trim().take(200),
            "note" to note.trim().take(240),
            "updatedByEmail" to email(),
            "updatedAtMillis" to now,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing == null) data["createdAt"] = FieldValue.serverTimestamp()
        ref.set(data, com.google.firebase.firestore.SetOptions.merge()).await()
    }

    suspend fun deleteCustomer(id: String): Result<Unit> = runCatching {
        db.collection("pelanggan").document(id).delete().await()
    }

    // --- Supplier ---
    fun observeSuppliers(cabangId: String): Flow<List<SupplierRecord>> = flow {
        val cId = cleanCabang(cabangId)
        val query = if (cabangId == ALL_CABANG_ID) {
            db.collection("suppliers")
        } else {
            db.collection("suppliers").whereEqualTo("cabangId", cId)
        }
        emitAll(
            query.snapshots().map { snap ->
                snap.toObjects(SupplierRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase() }
            }
        )
    }

    suspend fun saveSupplier(existing: SupplierRecord?, cabangId: String, name: String, contact: String, address: String, debtAmount: Long, note: String): Result<Unit> = runCatching {
        val cId = existing?.cabangId?.ifBlank { cleanCabang(cabangId) } ?: cleanCabang(cabangId)
        val ref = if (existing?.id.isNullOrBlank()) db.collection("suppliers").document() else db.collection("suppliers").document(existing!!.id)
        val now = System.currentTimeMillis()
        val data = hashMapOf<String, Any>(
            "warungId" to WARUNG_ID,
            "cabangId" to cId,
            "name" to name.trim().take(80),
            "contact" to contact.trim().take(60),
            "address" to address.trim().take(200),
            "debtAmount" to debtAmount.coerceAtLeast(0L),
            "note" to note.trim().take(240),
            "updatedByEmail" to email(),
            "updatedAtMillis" to now,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing == null) data["createdAt"] = FieldValue.serverTimestamp()
        ref.set(data, com.google.firebase.firestore.SetOptions.merge()).await()
    }

    suspend fun deleteSupplier(id: String): Result<Unit> = runCatching {
        db.collection("suppliers").document(id).delete().await()
    }

    // --- Stok (Gudang) ---
    fun observeStockItems(cabangId: String): Flow<List<StockItem>> = flow {
        val cId = cleanCabang(cabangId)
        val query = if (cabangId == ALL_CABANG_ID) {
            db.collection("stok_gudang")
        } else {
            db.collection("stok_gudang").whereEqualTo("cabangId", cId)
        }
        emitAll(
            query.snapshots().map { snap ->
                snap.toObjects(StockItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<StockItem> { it.isLow }.thenBy { it.name.lowercase() })
            }
        )
    }

    suspend fun saveStockItem(existing: StockItem?, cabangId: String, name: String, unit: String, qty: Int, minQty: Int, note: String): Result<Unit> = runCatching {
        val cId = existing?.cabangId?.ifBlank { cleanCabang(cabangId) } ?: cleanCabang(cabangId)
        val ref = if (existing?.id.isNullOrBlank()) db.collection("stok_gudang").document() else db.collection("stok_gudang").document(existing!!.id)
        val now = System.currentTimeMillis()
        val data = hashMapOf<String, Any>(
            "warungId" to WARUNG_ID,
            "cabangId" to cId,
            "name" to name.trim().take(80),
            "unit" to unit.trim().ifBlank { "pcs" }.take(20),
            "qty" to qty.coerceAtLeast(0),
            "minQty" to minQty.coerceAtLeast(0),
            "menuId" to (existing?.menuId.orEmpty()),
            "note" to note.trim().take(200),
            "updatedByEmail" to email(),
            "updatedAtMillis" to now,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing == null) data["createdAt"] = FieldValue.serverTimestamp()
        ref.set(data, com.google.firebase.firestore.SetOptions.merge()).await()
    }

    suspend fun adjustStockQty(item: StockItem, delta: Int): Result<Unit> = runCatching {
        val newQty = (item.qty + delta).coerceAtLeast(0)
        db.collection("stok_gudang").document(item.id).update(
            mapOf(
                "qty" to newQty,
                "updatedByEmail" to email(),
                "updatedAtMillis" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteStockItem(id: String): Result<Unit> = runCatching {
        db.collection("stok_gudang").document(id).delete().await()
    }

    // --- Retur ---
    fun observeReturns(cabangId: String): Flow<List<ReturnRecord>> = flow {
        val cId = cleanCabang(cabangId)
        val query = if (cabangId == ALL_CABANG_ID) {
            db.collection("retur_barang")
        } else {
            db.collection("retur_barang").whereEqualTo("cabangId", cId)
        }
        emitAll(
            query.snapshots().map { snap ->
                snap.toObjects(ReturnRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAtMillis }
            }
        )
    }

    suspend fun createReturn(
        cabangId: String,
        itemName: String,
        qty: Int,
        refundAmount: Long,
        refundWallet: PaymentMethod,
        reason: String,
        actorRole: UserRole
    ): Result<Unit> = runCatching {
        val cId = cleanCabang(cabangId)
        val userUid = uid()
        val userEmail = email()
        val userName = displayName()
        val now = System.currentTimeMillis()
        val today = Formatters.todayDateKey()
        val safeWallet = if (refundWallet == PaymentMethod.UANG_LACI) PaymentMethod.TUNAI else refundWallet

        var linkedTxId = ""
        if (refundAmount > 0L) {
            val txRef = db.collection("transactions").document()
            txRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to cId,
                    "createdByUid" to userUid,
                    "createdByEmail" to userEmail,
                    "createdByName" to userName,
                    "createdByRole" to actorRole.value,
                    "updatedByEmail" to userEmail,
                    "updatedByName" to userName,
                    "entryKind" to EntryKind.OPERASIONAL.value,
                    "type" to TransactionType.PENGELUARAN.value,
                    "amount" to refundAmount,
                    "grossAmount" to 0L,
                    "platformFee" to 0L,
                    "platformName" to "",
                    "feeInputMode" to FeeInputMode.NONE.value,
                    "feeInputValue" to 0L,
                    "category" to "Retur",
                    "paymentMethod" to safeWallet.label,
                    "targetPaymentMethod" to "",
                    "note" to "Retur ${itemName.trim()} x${qty.coerceAtLeast(1)}${if (reason.isNotBlank()) " — ${reason.trim()}" else ""}".take(200),
                    "receiptPhotoBase64" to "",
                    "lampiranIds" to emptyList<String>(),
                    "viaStaffMode" to false,
                    "dateKey" to today,
                    "transactionAtMillis" to now,
                    "updatedAtMillis" to now,
                    "deletedAtMillis" to 0L,
                    "deletedByEmail" to "",
                    "deletedByName" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            applySummaryDeltaBestEffort(
                cabangId = cId,
                dateKey = today,
                delta = SummaryDeltaCalculator.deltaFor(
                    entryKind = EntryKind.OPERASIONAL,
                    type = TransactionType.PENGELUARAN,
                    paymentMethod = safeWallet,
                    amount = refundAmount,
                    sign = 1L
                )
            )
            linkedTxId = txRef.id
        }

        db.collection("retur_barang").document().set(
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to cId,
                "itemName" to itemName.trim().take(80),
                "qty" to qty.coerceAtLeast(1),
                "refundAmount" to refundAmount.coerceAtLeast(0L),
                "refundWallet" to safeWallet.label,
                "reason" to reason.trim().take(200),
                "dateKey" to today,
                "linkedTransactionId" to linkedTxId,
                "createdByEmail" to userEmail,
                "createdByName" to userName,
                "createdAtMillis" to now,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- Diskon / Promo ---
    fun observeDiscounts(cabangId: String): Flow<List<DiscountPromo>> = flow {
        val cId = cleanCabang(cabangId)
        val query = if (cabangId == ALL_CABANG_ID) {
            db.collection("diskon_promo")
        } else {
            db.collection("diskon_promo").whereEqualTo("cabangId", cId)
        }
        emitAll(
            query.snapshots().map { snap ->
                snap.toObjects(DiscountPromo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.active }
            }
        )
    }

    suspend fun saveDiscount(
        existing: DiscountPromo?,
        cabangId: String,
        name: String,
        mode: DiscountMode,
        value: Long,
        startDateKey: String,
        endDateKey: String,
        targetMenuName: String,
        active: Boolean
    ): Result<Unit> = runCatching {
        val cId = existing?.cabangId?.ifBlank { cleanCabang(cabangId) } ?: cleanCabang(cabangId)
        val ref = if (existing?.id.isNullOrBlank()) db.collection("diskon_promo").document() else db.collection("diskon_promo").document(existing!!.id)
        val now = System.currentTimeMillis()
        val data = hashMapOf<String, Any>(
            "warungId" to WARUNG_ID,
            "cabangId" to cId,
            "name" to name.trim().take(80),
            "mode" to mode.value,
            "value" to if (mode == DiscountMode.PERSEN) value.coerceIn(0L, 100L) else value.coerceAtLeast(0L),
            "startDateKey" to startDateKey.trim(),
            "endDateKey" to endDateKey.trim(),
            "targetMenuName" to targetMenuName.trim().take(80),
            "active" to active,
            "updatedByEmail" to email(),
            "updatedAtMillis" to now,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing == null) data["createdAt"] = FieldValue.serverTimestamp()
        ref.set(data, com.google.firebase.firestore.SetOptions.merge()).await()
    }

    suspend fun deleteDiscount(id: String): Result<Unit> = runCatching {
        db.collection("diskon_promo").document(id).delete().await()
    }

    // --- CEO Data Tools: Muat Data Contoh & Kosongkan Data ---
    suspend fun loadSampleData(cabangId: String): Result<String> = runCatching {
        val cId = cleanCabang(cabangId)
        val userUid = uid()
        val userEmail = email()
        val userName = displayName()
        val now = System.currentTimeMillis()
        val today = Formatters.todayDateKey()

        val batch = db.batch()
        val sampleMenus = listOf(
            Triple("Ayam Panir Original", "Makanan", 15_000L),
            Triple("Ayam Panir Pedas", "Makanan", 17_000L),
            Triple("Nasi Hangat", "Tambahan", 5_000L),
            Triple("Es Teh Manis", "Minuman", 5_000L)
        )
        sampleMenus.forEachIndexed { idx, (name, cat, price) ->
            val ref = db.collection("menu").document("sample_menu_${idx + 1}")
            batch.set(
                ref,
                mapOf(
                    "warungId" to WARUNG_ID,
                    "name" to name,
                    "category" to cat,
                    "sellPrice" to price,
                    "available" to true,
                    "favorite" to (idx == 0),
                    "bestSeller" to (idx == 0),
                    "trackStock" to false,
                    "stockQty" to 0,
                    "lowStockThreshold" to 5,
                    "foto" to "",
                    "thumbBase64" to "",
                    "photoBase64" to "",
                    "variantsJson" to "[]",
                    "updatedAtMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        val sampleTx = listOf(
            Triple(TransactionType.PEMASUKAN, "Penjualan Kasir", 150_000L),
            Triple(TransactionType.PEMASUKAN, "Makol", 95_000L),
            Triple(TransactionType.PENGELUARAN, "Belanja Bahan", 60_000L)
        )
        sampleTx.forEachIndexed { idx, (type, cat, amount) ->
            val ref = db.collection("transactions").document()
            batch.set(
                ref,
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to cId,
                    "createdByUid" to userUid,
                    "createdByEmail" to userEmail,
                    "createdByName" to userName,
                    "createdByRole" to UserRole.CEO.value,
                    "updatedByEmail" to userEmail,
                    "updatedByName" to userName,
                    "entryKind" to EntryKind.OPERASIONAL.value,
                    "type" to type.value,
                    "amount" to amount,
                    "grossAmount" to 0L,
                    "platformFee" to 0L,
                    "platformName" to "",
                    "feeInputMode" to FeeInputMode.NONE.value,
                    "feeInputValue" to 0L,
                    "category" to cat,
                    "paymentMethod" to if (idx == 1) PaymentMethod.SALDO_PLATFORM.label else PaymentMethod.TUNAI.label,
                    "targetPaymentMethod" to "",
                    "note" to "Data contoh latihan",
                    "receiptPhotoBase64" to "",
                    "lampiranIds" to emptyList<String>(),
                    "viaStaffMode" to false,
                    "dateKey" to today,
                    "transactionAtMillis" to now + idx,
                    "updatedAtMillis" to now + idx,
                    "deletedAtMillis" to 0L,
                    "deletedByEmail" to "",
                    "deletedByName" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        val sampleStock = db.collection("stok_gudang").document("sample_stock_1")
        batch.set(
            sampleStock,
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to cId,
                "name" to "Tepung Panir",
                "unit" to "kg",
                "qty" to 3,
                "minQty" to 5,
                "menuId" to "",
                "note" to "Data contoh stok menipis",
                "updatedByEmail" to userEmail,
                "updatedAtMillis" to now,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        sampleTx.forEachIndexed { idx, (type, _, amount) ->
            val method = if (idx == 1) PaymentMethod.SALDO_PLATFORM else PaymentMethod.TUNAI
            applySummaryDeltaBestEffort(
                cabangId = cId,
                dateKey = today,
                delta = SummaryDeltaCalculator.deltaFor(
                    entryKind = EntryKind.OPERASIONAL,
                    type = type,
                    paymentMethod = method,
                    amount = amount,
                    sign = 1L
                )
            )
        }
        "Data contoh berhasil dimuat (4 menu, 3 transaksi, 1 stok)."
    }

    suspend fun wipeAllOperationalData(): Result<Int> = runCatching {
        val collections = listOf(
            "transactions",
            "sales_orders",
            "antrian_makol",
            "pesanan_terjadwal",
            "cash_closings",
            "debts",
            "invoices",
            "pelanggan",
            "suppliers",
            "stok_gudang",
            "retur_barang",
            "diskon_promo",
            "ringkasan_harian",
            "ringkasan_bulanan"
        )
        var deletedTotal = 0
        for (col in collections) {
            val snap = db.collection(col).get().await()
            val docs = snap.documents
            for (chunk in docs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
                deletedTotal += chunk.size
            }
        }
        deletedTotal
    }
}
