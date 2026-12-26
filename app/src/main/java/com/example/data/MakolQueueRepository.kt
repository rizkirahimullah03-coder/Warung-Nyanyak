package com.example.data

import android.util.Log
import com.example.model.ALL_CABANG_ID
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DailySummaryRecord
import com.example.model.EntryKind
import com.example.model.FeeInputMode
import com.example.model.MakolCalculations
import com.example.model.MakolFeeSettings
import com.example.model.MakolOrderItemLine
import com.example.model.MakolOrderStatus
import com.example.model.MakolPlatformFeeRule
import com.example.model.MakolPlatformKey
import com.example.model.MakolQueueOrder
import com.example.model.MonthlySummaryRecord
import com.example.model.NotificationKind
import com.example.model.NotificationTargetKind
import com.example.model.PaymentMethod
import com.example.model.SummaryDelta
import com.example.model.SummaryDeltaCalculator
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WARUNG_ID
import com.example.util.Formatters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

/**
 * Repositori khusus Antrian Makol (`antrian_makol`) dan pengaturan potongan platform
 * (`warung_settings/makol_fees_{cabangId}`).
 */
class MakolQueueRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Sesi login tidak aktif.")

    private fun requireVerifiedEmail(): String {
        val user = auth.currentUser ?: throw IllegalStateException("Sesi login tidak aktif.")
        return user.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Email akun tidak tersedia.")
    }

    private fun currentDisplayName(): String {
        val user = auth.currentUser ?: return "Pengguna"
        return user.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Pengguna"
    }

    private fun unwrapAndThrowFirestore(
        error: Throwable,
        operation: OperationType,
        path: String
    ): Nothing {
        if (error is CancellationException) {
            var cause: Throwable? = error.cause
            while (cause != null) {
                if (cause is FirebaseFirestoreException) {
                    handleFirestoreError(cause, operation, path)
                    throw IllegalStateException(cause.message ?: "Gagal memuat data Makol.", cause)
                }
                cause = cause.cause
            }
            throw error
        }
        handleFirestoreError(error, operation, path)
        throw IllegalStateException(error.message ?: "Gagal memuat data Makol.", error)
    }

    private fun applySummaryDeltaBestEffort(
        cabangId: String,
        dateKey: String,
        delta: SummaryDelta
    ) {
        if (delta.isZero || dateKey.length < 7) return
        val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        val monthKey = DailySummaryRecord.monthKeyOf(dateKey)
        val now = System.currentTimeMillis()
        try {
            val dailyId = DailySummaryRecord.docId(safeCabang, dateKey)
            db.collection("ringkasan_harian")
                .document(dailyId)
                .set(delta.toDailyFirestoreUpdates(safeCabang, dateKey, now), SetOptions.merge())
                .addOnFailureListener { err ->
                    Log.w("MakolQueueRepo", "Gagal memperbarui ringkasan_harian/$dailyId", err)
                }
            val monthlyId = MonthlySummaryRecord.docId(safeCabang, monthKey)
            db.collection("ringkasan_bulanan")
                .document(monthlyId)
                .set(delta.toMonthlyFirestoreUpdates(safeCabang, monthKey, now), SetOptions.merge())
                .addOnFailureListener { err ->
                    Log.w("MakolQueueRepo", "Gagal memperbarui ringkasan_bulanan/$monthlyId", err)
                }
        } catch (err: Exception) {
            Log.w("MakolQueueRepo", "Gagal menyiapkan pembaruan ringkasan ($safeCabang/$dateKey)", err)
        }
    }

    private suspend fun logActivityBestEffort(
        action: String,
        detail: String,
        actorRole: UserRole,
        cabangId: String,
        cabangName: String
    ) {
        try {
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            db.collection("activity_logs").document().set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to cabangId.ifBlank { DEFAULT_CABANG_ID },
                    "cabangName" to cabangName.take(60),
                    "action" to action.take(40),
                    "detail" to detail.take(260),
                    "actorEmail" to email,
                    "actorName" to displayName.take(80),
                    "actorRole" to actorRole.value,
                    "timestampMillis" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    private suspend fun emitNotificationBestEffort(
        title: String,
        prefixText: String,
        amount: Long,
        suffixText: String,
        targetId: String,
        actorRole: UserRole,
        cabangId: String,
        cabangName: String,
        kind: NotificationKind = NotificationKind.NEW_TX
    ) {
        try {
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            db.collection("notifications").document().set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to cabangId.ifBlank { DEFAULT_CABANG_ID },
                    "cabangName" to cabangName.take(60),
                    "kind" to kind.value,
                    "title" to title.take(80),
                    "prefixText" to prefixText.take(120),
                    "amount" to amount.coerceAtLeast(0L),
                    "suffixText" to suffixText.take(140),
                    "targetKind" to NotificationTargetKind.TRANSACTION.value,
                    "targetId" to targetId.take(128),
                    "actorEmail" to email,
                    "actorName" to displayName.take(80),
                    "actorRole" to actorRole.value,
                    "readByEmails" to listOf(email),
                    "createdAtMillis" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    fun observeOrders(
        cabangId: String,
        dateKey: String
    ): Flow<List<MakolQueueOrder>> = flow {
        requireUserId()
        val path = "antrian_makol"
        val base = db.collection(path)
        val query = if (cabangId == ALL_CABANG_ID) {
            base.whereEqualTo("dateKey", dateKey)
        } else {
            base
                .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                .whereEqualTo("dateKey", dateKey)
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MakolQueueOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, OperationType.LIST, path)
                }
        )
    }

    fun observeFeeSettings(cabangId: String): Flow<MakolFeeSettings> = flow {
        requireUserId()
        val safeCabang = if (cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId.ifBlank { DEFAULT_CABANG_ID }
        val docId = MakolFeeSettings.docId(safeCabang)
        val path = "warung_settings/$docId"

        emitAll(
            db.collection("warung_settings").document(docId).snapshots()
                .map { doc ->
                    if (!doc.exists()) {
                        MakolFeeSettings(cabangId = safeCabang)
                    } else {
                        val rawJson = doc.getString("rulesJson").orEmpty()
                        val parsedRules = parseFeeRulesJson(rawJson)
                        MakolFeeSettings(
                            cabangId = safeCabang,
                            rules = parsedRules.ifEmpty { MakolFeeSettings.defaultRules() },
                            updatedByEmail = doc.getString("updatedByEmail").orEmpty(),
                            updatedAtMillis = (doc.get("updatedAtMillis") as? Number)?.toLong() ?: 0L
                        )
                    }
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, OperationType.GET, path)
                }
        )
    }

    suspend fun saveFeeSettings(
        cabangId: String,
        rules: Map<String, MakolPlatformFeeRule>,
        actorRole: UserRole
    ): Result<Unit> {
        val safeCabang = if (cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId.ifBlank { DEFAULT_CABANG_ID }
        val docId = MakolFeeSettings.docId(safeCabang)
        val path = "warung_settings/$docId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val root = JSONObject()
            rules.forEach { (plat, rule) ->
                val canonical = MakolPlatformKey.canonicalize(plat)
                val obj = JSONObject()
                    .put("mode", rule.feeMode.value)
                    .put("value", rule.feeValue.coerceAtLeast(0L))
                root.put(canonical, obj)
            }
            val now = System.currentTimeMillis()
            db.collection("warung_settings").document(docId).set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to safeCabang,
                    "rulesJson" to root.toString(),
                    "updatedByEmail" to email,
                    "updatedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logActivityBestEffort(
                action = "ATUR_POTONGAN_MAKOL",
                detail = "Memperbarui potongan platform Makol cabang $safeCabang",
                actorRole = actorRole,
                cabangId = safeCabang,
                cabangName = ""
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(IllegalStateException(e.message ?: "Gagal menyimpan potongan Makol.", e))
        }
    }

    suspend fun createOrder(
        cabangId: String,
        cabangName: String,
        platform: String,
        orderNumber: String,
        grossAmount: Long,
        feeMode: FeeInputMode,
        feeValue: Long,
        items: List<MakolOrderItemLine>,
        note: String,
        source: String,
        needsReview: Boolean,
        uncertainFields: List<String>,
        markReadyImmediately: Boolean,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        dateKey: String = Formatters.todayDateKey()
    ): Result<MakolQueueOrder> {
        var path = "antrian_makol"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            val safeCabang = if (cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId.ifBlank { DEFAULT_CABANG_ID }
            val canonicalPlatform = MakolPlatformKey.canonicalize(platform)
            val cleanOrderNumber = orderNumber.trim().take(60)
            val normalizedNum = MakolCalculations.normalizeOrderNumber(cleanOrderNumber)
            val safeGross = grossAmount.coerceAtLeast(0L)
            val fee = MakolCalculations.calculateFee(safeGross, feeMode, feeValue)
            val net = (safeGross - fee).coerceAtLeast(0L)
            val now = System.currentTimeMillis()
            val cleanItems = items.filter { it.name.isNotBlank() }.take(60)
            val initialStatus = if (markReadyImmediately) MakolOrderStatus.SIAP else MakolOrderStatus.BARU

            var linkedTxId = ""
            if (markReadyImmediately && net > 0L) {
                linkedTxId = createMakolIncomeTransaction(
                    uid = uid,
                    email = email,
                    displayName = displayName,
                    actorRole = actorRole,
                    viaStaffMode = viaStaffMode,
                    cabangId = safeCabang,
                    cabangName = cabangName,
                    platform = canonicalPlatform,
                    orderNumber = cleanOrderNumber,
                    grossAmount = safeGross,
                    feeMode = feeMode,
                    feeValue = feeValue,
                    platformFee = fee,
                    netAmount = net,
                    itemsSummary = cleanItems.joinToString(", ") { "${it.qty}x ${it.name}" },
                    note = note,
                    dateKey = dateKey,
                    nowMillis = now
                )
            }

            val docRef = db.collection("antrian_makol").document()
            path = docRef.path
            val payload = mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabang,
                "platform" to canonicalPlatform,
                "orderNumber" to cleanOrderNumber,
                "normalizedOrderNumber" to normalizedNum,
                "grossAmount" to safeGross,
                "feeInputMode" to feeMode.value,
                "feeInputValue" to feeValue.coerceAtLeast(0L),
                "platformFee" to fee,
                "netAmount" to net,
                "items" to cleanItems.map { it.toMap() },
                "note" to note.trim().take(300),
                "status" to initialStatus.value,
                "dateKey" to dateKey,
                "createdAtMillis" to now,
                "readyAtMillis" to if (markReadyImmediately) now else 0L,
                "completedAtMillis" to 0L,
                "cancelledAtMillis" to 0L,
                "cancelReason" to "",
                "cancelledByName" to "",
                "cancelledByEmail" to "",
                "linkedTransactionId" to linkedTxId,
                "source" to source.take(20),
                "needsReview" to needsReview,
                "uncertainFields" to uncertainFields.take(10),
                "createdByUid" to uid,
                "createdByEmail" to email,
                "createdByName" to displayName.take(80),
                "createdByRole" to actorRole.value,
                "updatedByEmail" to email,
                "updatedByName" to displayName.take(80),
                "updatedAtMillis" to now,
                "viaStaffMode" to viaStaffMode,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            val orderTag = if (cleanOrderNumber.isNotBlank()) " #$cleanOrderNumber" else ""
            logActivityBestEffort(
                action = if (markReadyImmediately) "MAKOL_SIAP" else "MAKOL_BARU",
                detail = "$canonicalPlatform$orderTag kotor ${Formatters.formatRupiah(safeGross)} / bersih ${Formatters.formatRupiah(net)} (${initialStatus.label})",
                actorRole = actorRole,
                cabangId = safeCabang,
                cabangName = cabangName
            )

            Result.success(
                MakolQueueOrder(
                    id = docRef.id,
                    warungId = WARUNG_ID,
                    cabangId = safeCabang,
                    platform = canonicalPlatform,
                    orderNumber = cleanOrderNumber,
                    normalizedOrderNumber = normalizedNum,
                    grossAmount = safeGross,
                    feeInputMode = feeMode.value,
                    feeInputValue = feeValue.coerceAtLeast(0L),
                    platformFee = fee,
                    netAmount = net,
                    items = cleanItems,
                    note = note.trim().take(300),
                    status = initialStatus.value,
                    dateKey = dateKey,
                    createdAtMillis = now,
                    readyAtMillis = if (markReadyImmediately) now else 0L,
                    linkedTransactionId = linkedTxId,
                    source = source,
                    needsReview = needsReview,
                    uncertainFields = uncertainFields,
                    createdByUid = uid,
                    createdByEmail = email,
                    createdByName = displayName.take(80),
                    createdByRole = actorRole.value,
                    updatedByEmail = email,
                    updatedByName = displayName.take(80),
                    updatedAtMillis = now,
                    viaStaffMode = viaStaffMode
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(IllegalStateException(e.message ?: "Gagal menambahkan pesanan Makol.", e))
        }
    }

    suspend fun updateOrderStatus(
        order: MakolQueueOrder,
        targetStatus: MakolOrderStatus,
        cancelReason: String = "",
        actorRole: UserRole,
        viaStaffMode: Boolean,
        cabangName: String = ""
    ): Result<MakolQueueOrder> {
        val docRef = db.collection("antrian_makol").document(order.id)
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            val now = System.currentTimeMillis()
            val safeCabang = order.effectiveCabangId

            var linkedTxId = order.linkedTransactionId
            var readyAt = order.readyAtMillis
            var completedAt = order.completedAtMillis
            var cancelledAt = order.cancelledAtMillis
            var finalCancelReason = order.cancelReason
            var cancelledByName = order.cancelledByName
            var cancelledByEmail = order.cancelledByEmail

            when (targetStatus) {
                MakolOrderStatus.BARU, MakolOrderStatus.DIPROSES -> Unit
                MakolOrderStatus.SIAP -> {
                    if (readyAt <= 0L) readyAt = now
                    if (linkedTxId.isBlank() && order.netAmount > 0L) {
                        linkedTxId = createMakolIncomeTransaction(
                            uid = uid,
                            email = email,
                            displayName = displayName,
                            actorRole = actorRole,
                            viaStaffMode = viaStaffMode,
                            cabangId = safeCabang,
                            cabangName = cabangName,
                            platform = order.platform,
                            orderNumber = order.orderNumber,
                            grossAmount = order.grossAmount,
                            feeMode = order.feeModeEnum,
                            feeValue = order.feeInputValue,
                            platformFee = order.platformFee,
                            netAmount = order.netAmount,
                            itemsSummary = order.effectiveItemsSummary,
                            note = order.note,
                            dateKey = order.dateKey,
                            nowMillis = now
                        )
                    }
                }
                MakolOrderStatus.SELESAI -> {
                    if (readyAt <= 0L) readyAt = now
                    if (linkedTxId.isBlank() && order.netAmount > 0L) {
                        linkedTxId = createMakolIncomeTransaction(
                            uid = uid,
                            email = email,
                            displayName = displayName,
                            actorRole = actorRole,
                            viaStaffMode = viaStaffMode,
                            cabangId = safeCabang,
                            cabangName = cabangName,
                            platform = order.platform,
                            orderNumber = order.orderNumber,
                            grossAmount = order.grossAmount,
                            feeMode = order.feeModeEnum,
                            feeValue = order.feeInputValue,
                            platformFee = order.platformFee,
                            netAmount = order.netAmount,
                            itemsSummary = order.effectiveItemsSummary,
                            note = order.note,
                            dateKey = order.dateKey,
                            nowMillis = now
                        )
                    }
                    completedAt = now
                }
                MakolOrderStatus.BATAL -> {
                    val cleanReason = cancelReason.trim().take(200).ifBlank { "Dibatalkan" }
                    cancelledAt = now
                    finalCancelReason = cleanReason
                    cancelledByName = displayName.take(80)
                    cancelledByEmail = email

                    // Balik pencatatan otomatis jika transaksi Makol sudah tercatat ke Saldo Platform
                    if (linkedTxId.isNotBlank()) {
                        reverseMakolTransaction(
                            txId = linkedTxId,
                            cabangId = safeCabang,
                            dateKey = order.dateKey,
                            amount = order.netAmount,
                            email = email,
                            displayName = displayName,
                            nowMillis = now
                        )
                    }
                }
            }

            val updates = mapOf(
                "status" to targetStatus.value,
                "readyAtMillis" to readyAt,
                "completedAtMillis" to completedAt,
                "cancelledAtMillis" to cancelledAt,
                "cancelReason" to finalCancelReason,
                "cancelledByName" to cancelledByName,
                "cancelledByEmail" to cancelledByEmail,
                "linkedTransactionId" to linkedTxId,
                "updatedByEmail" to email,
                "updatedByName" to displayName.take(80),
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()

            val orderTag = if (order.orderNumber.isNotBlank()) " #${order.orderNumber}" else ""
            val detail = when (targetStatus) {
                MakolOrderStatus.SIAP -> "${order.platform}$orderTag SIAP → otomatis masuk Saldo Platform ${Formatters.formatRupiah(order.netAmount)}"
                MakolOrderStatus.BATAL -> "${order.platform}$orderTag BATAL ($finalCancelReason)" +
                    if (linkedTxId.isNotBlank()) " → saldo ${Formatters.formatRupiah(order.netAmount)} dibalik" else ""
                else -> "${order.platform}$orderTag → ${targetStatus.label}"
            }
            logActivityBestEffort(
                action = "MAKOL_${targetStatus.value}",
                detail = detail,
                actorRole = actorRole,
                cabangId = safeCabang,
                cabangName = cabangName
            )

            Result.success(
                order.copy(
                    status = targetStatus.value,
                    readyAtMillis = readyAt,
                    completedAtMillis = completedAt,
                    cancelledAtMillis = cancelledAt,
                    cancelReason = finalCancelReason,
                    cancelledByName = cancelledByName,
                    cancelledByEmail = cancelledByEmail,
                    linkedTransactionId = linkedTxId,
                    updatedByEmail = email,
                    updatedByName = displayName.take(80),
                    updatedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(IllegalStateException(e.message ?: "Gagal memperbarui status pesanan Makol.", e))
        }
    }

    private suspend fun createMakolIncomeTransaction(
        uid: String,
        email: String,
        displayName: String,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        cabangId: String,
        cabangName: String,
        platform: String,
        orderNumber: String,
        grossAmount: Long,
        feeMode: FeeInputMode,
        feeValue: Long,
        platformFee: Long,
        netAmount: Long,
        itemsSummary: String,
        note: String,
        dateKey: String,
        nowMillis: Long
    ): String {
        val txRef = db.collection("transactions").document()
        val tag = if (orderNumber.isNotBlank()) " #$orderNumber" else ""
        val combinedNote = buildString {
            append("Makol $platform$tag")
            if (itemsSummary.isNotBlank()) append(" • $itemsSummary")
            if (note.isNotBlank()) append(" ($note)")
        }.take(200)

        val payload = mapOf(
            "warungId" to WARUNG_ID,
            "cabangId" to cabangId,
            "createdByUid" to uid,
            "createdByEmail" to email,
            "createdByName" to displayName,
            "createdByRole" to actorRole.value,
            "updatedByEmail" to email,
            "updatedByName" to displayName,
            "entryKind" to EntryKind.OPERASIONAL.value,
            "type" to TransactionType.PEMASUKAN.value,
            "amount" to netAmount,
            "grossAmount" to grossAmount.coerceAtLeast(netAmount),
            "platformFee" to platformFee.coerceAtLeast(0L),
            "platformName" to platform.take(40),
            "feeInputMode" to feeMode.value,
            "feeInputValue" to feeValue.coerceAtLeast(0L),
            "category" to "Makol",
            "paymentMethod" to PaymentMethod.SALDO_PLATFORM.label,
            "targetPaymentMethod" to "",
            "note" to combinedNote,
            "receiptPhotoBase64" to "",
            "lampiranIds" to emptyList<String>(),
            "viaStaffMode" to viaStaffMode,
            "dateKey" to dateKey,
            "transactionAtMillis" to nowMillis,
            "updatedAtMillis" to nowMillis,
            "deletedAtMillis" to 0L,
            "deletedByEmail" to "",
            "deletedByName" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        txRef.set(payload).await()

        applySummaryDeltaBestEffort(
            cabangId = cabangId,
            dateKey = dateKey,
            delta = SummaryDeltaCalculator.deltaFor(
                entryKind = EntryKind.OPERASIONAL,
                type = TransactionType.PEMASUKAN,
                paymentMethod = PaymentMethod.SALDO_PLATFORM,
                amount = netAmount,
                sign = 1L
            )
        )

        emitNotificationBestEffort(
            title = "Pesanan Makol Siap ($platform)",
            prefixText = "Pemasukan Makol$tag",
            amount = netAmount,
            suffixText = "($platform) oleh $displayName",
            targetId = txRef.id,
            actorRole = actorRole,
            cabangId = cabangId,
            cabangName = cabangName
        )

        return txRef.id
    }

    private suspend fun reverseMakolTransaction(
        txId: String,
        cabangId: String,
        dateKey: String,
        amount: Long,
        email: String,
        displayName: String,
        nowMillis: Long
    ) {
        val txRef = db.collection("transactions").document(txId)
        txRef.update(
            mapOf(
                "deletedAtMillis" to nowMillis,
                "deletedByEmail" to email,
                "deletedByName" to displayName.take(80),
                "updatedAtMillis" to nowMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        applySummaryDeltaBestEffort(
            cabangId = cabangId,
            dateKey = dateKey,
            delta = SummaryDeltaCalculator.deltaFor(
                entryKind = EntryKind.OPERASIONAL,
                type = TransactionType.PEMASUKAN,
                paymentMethod = PaymentMethod.SALDO_PLATFORM,
                amount = amount,
                sign = -1L
            )
        )
    }

    private fun parseFeeRulesJson(raw: String): Map<String, MakolPlatformFeeRule> {
        if (raw.isBlank()) return emptyMap()
        return try {
            val json = JSONObject(raw)
            val result = mutableMapOf<String, MakolPlatformFeeRule>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = json.optJSONObject(key) ?: continue
                val mode = FeeInputMode.fromRaw(obj.optString("mode", FeeInputMode.PERSEN.value))
                val value = obj.optLong("value", 20L).coerceAtLeast(0L)
                val canonical = MakolPlatformKey.canonicalize(key)
                result[canonical] = MakolPlatformFeeRule(
                    platform = canonical,
                    feeMode = mode,
                    feeValue = value
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
