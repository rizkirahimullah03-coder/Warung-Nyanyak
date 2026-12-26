package com.example.data

import android.util.Log
import com.example.model.ALL_CABANG_ID
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DailySummaryRecord
import com.example.model.EntryKind
import com.example.model.FeeInputMode
import com.example.model.MonthlySummaryRecord
import com.example.model.NotificationKind
import com.example.model.NotificationTargetKind
import com.example.model.PaymentMethod
import com.example.model.ScheduledOrder
import com.example.model.ScheduledOrderCalculations
import com.example.model.ScheduledOrderItemLine
import com.example.model.ScheduledOrderStatus
import com.example.model.ScheduledOrderType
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

/**
 * Repositori untuk koleksi `pesanan_terjadwal`.
 * Otomatis mencatat DP (kategori "Pesanan") saat disimpan & pelunasan sisa saat status SELESAI.
 */
class ScheduledOrderRepository(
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
                    throw IllegalStateException(cause.message ?: "Gagal memuat Pesanan Terjadwal.", cause)
                }
                cause = cause.cause
            }
            throw error
        }
        handleFirestoreError(error, operation, path)
        throw IllegalStateException(error.message ?: "Gagal memuat Pesanan Terjadwal.", error)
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
                    Log.w("ScheduledOrderRepo", "Gagal memperbarui ringkasan_harian/$dailyId", err)
                }
            val monthlyId = MonthlySummaryRecord.docId(safeCabang, monthKey)
            db.collection("ringkasan_bulanan")
                .document(monthlyId)
                .set(delta.toMonthlyFirestoreUpdates(safeCabang, monthKey, now), SetOptions.merge())
                .addOnFailureListener { err ->
                    Log.w("ScheduledOrderRepo", "Gagal memperbarui ringkasan_bulanan/$monthlyId", err)
                }
        } catch (err: Exception) {
            Log.w("ScheduledOrderRepo", "Gagal menyiapkan pembaruan ringkasan ($safeCabang/$dateKey)", err)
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
                    "action" to action.take(50),
                    "detail" to detail.take(280),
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
        kind: NotificationKind,
        title: String,
        prefixText: String,
        amount: Long,
        suffixText: String,
        targetKind: NotificationTargetKind,
        targetId: String,
        actorRole: UserRole,
        cabangId: String,
        cabangName: String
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
                    "prefixText" to prefixText.take(150),
                    "amount" to amount.coerceAtLeast(0L),
                    "suffixText" to suffixText.take(190),
                    "targetKind" to targetKind.value,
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
        userRole: UserRole,
        todayKey: String,
        tomorrowKey: String
    ): Flow<List<ScheduledOrder>> = flow {
        requireUserId()
        val path = "pesanan_terjadwal"
        val base = db.collection(path)
        val query = when {
            userRole == UserRole.STAF -> {
                base.whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                    .whereIn("dateKey", listOf(todayKey, tomorrowKey))
            }
            cabangId == ALL_CABANG_ID -> base
            else -> base.whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduledOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<ScheduledOrder> { it.dateKey }
                            .thenBy { ScheduledOrderCalculations.normalizeTimeSlot(it.timeSlot) }
                            .thenByDescending { it.createdAtMillis }
                    )
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, OperationType.LIST, path)
                }
        )
    }

    private suspend fun recordOrderIncomeTransaction(
        uid: String,
        email: String,
        displayName: String,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        cabangId: String,
        cabangName: String,
        amount: Long,
        walletLabel: String,
        noteText: String,
        titleText: String,
        txDateKey: String,
        nowMillis: Long
    ): String {
        val method = PaymentMethod.fromRaw(walletLabel).let {
            if (it == PaymentMethod.UANG_LACI) PaymentMethod.TUNAI else it
        }
        val txRef = db.collection("transactions").document()
        txRef.set(
            mapOf(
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
                "amount" to amount,
                "grossAmount" to 0L,
                "platformFee" to 0L,
                "platformName" to "",
                "feeInputMode" to FeeInputMode.NONE.value,
                "feeInputValue" to 0L,
                "category" to "Pesanan",
                "paymentMethod" to method.label,
                "targetPaymentMethod" to "",
                "note" to noteText.take(200),
                "receiptPhotoBase64" to "",
                "lampiranIds" to emptyList<String>(),
                "viaStaffMode" to viaStaffMode,
                "dateKey" to txDateKey,
                "transactionAtMillis" to nowMillis,
                "updatedAtMillis" to nowMillis,
                "deletedAtMillis" to 0L,
                "deletedByEmail" to "",
                "deletedByName" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        applySummaryDeltaBestEffort(
            cabangId = cabangId,
            dateKey = txDateKey,
            delta = SummaryDeltaCalculator.deltaFor(
                entryKind = EntryKind.OPERASIONAL,
                type = TransactionType.PEMASUKAN,
                paymentMethod = method,
                amount = amount,
                sign = 1L
            )
        )

        val branchSuffix = if (cabangName.isNotBlank()) " • $cabangName" else ""
        emitNotificationBestEffort(
            kind = NotificationKind.NEW_TX,
            title = "$titleText$branchSuffix",
            prefixText = "Pemasukan Pesanan (${method.label})",
            amount = amount,
            suffixText = "oleh $displayName",
            targetKind = NotificationTargetKind.TRANSACTION,
            targetId = txRef.id,
            actorRole = actorRole,
            cabangId = cabangId,
            cabangName = cabangName
        )

        return txRef.id
    }

    suspend fun createOrder(
        cabangId: String,
        cabangName: String,
        customerName: String,
        customerPhone: String,
        dateKey: String,
        timeSlot: String,
        orderType: ScheduledOrderType,
        deliveryAddress: String,
        items: List<ScheduledOrderItemLine>,
        discountAmount: Long,
        dpAmount: Long,
        dpWallet: PaymentMethod,
        note: String,
        remindMorningH: Boolean,
        remindMorningTime: String,
        remindHMinusOne: Boolean,
        remindHMinusOneTime: String,
        remindBeforeHoursEnabled: Boolean,
        remindBeforeHours: Int,
        actorRole: UserRole,
        viaStaffMode: Boolean
    ): Result<ScheduledOrder> {
        var path = "pesanan_terjadwal"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            val safeCabang = if (cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId.ifBlank { DEFAULT_CABANG_ID }
            val cleanCustomer = customerName.trim().take(80)
            require(cleanCustomer.isNotBlank()) { "Nama pelanggan wajib diisi." }
            val cleanItems = items.filter { it.name.isNotBlank() && it.qty > 0 }.take(80)
            val (subtotal, total) = ScheduledOrderCalculations.calculateTotals(cleanItems, discountAmount)
            val safeDp = dpAmount.coerceIn(0L, total)
            val safeWallet = if (dpWallet == PaymentMethod.UANG_LACI) PaymentMethod.TUNAI else dpWallet
            val cleanTime = ScheduledOrderCalculations.normalizeTimeSlot(timeSlot)
            val now = System.currentTimeMillis()
            val todayKey = Formatters.todayDateKey()

            var dpTxId = ""
            if (safeDp > 0L) {
                dpTxId = recordOrderIncomeTransaction(
                    uid = uid,
                    email = email,
                    displayName = displayName,
                    actorRole = actorRole,
                    viaStaffMode = viaStaffMode,
                    cabangId = safeCabang,
                    cabangName = cabangName,
                    amount = safeDp,
                    walletLabel = safeWallet.label,
                    noteText = "DP Pesanan $cleanCustomer ($dateKey $cleanTime)",
                    titleText = "DP Pesanan Baru",
                    txDateKey = todayKey,
                    nowMillis = now
                )
            }

            val docRef = db.collection("pesanan_terjadwal").document()
            path = docRef.path
            val payload = mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabang,
                "customerName" to cleanCustomer,
                "customerPhone" to customerPhone.trim().take(30),
                "dateKey" to dateKey,
                "timeSlot" to cleanTime,
                "orderType" to orderType.value,
                "deliveryAddress" to deliveryAddress.trim().take(240),
                "items" to cleanItems.map { it.toMap() },
                "subtotal" to subtotal,
                "discountAmount" to discountAmount.coerceIn(0L, subtotal),
                "totalAmount" to total,
                "dpAmount" to safeDp,
                "dpWallet" to if (safeDp > 0L) safeWallet.label else PaymentMethod.TUNAI.label,
                "dpTransactionId" to dpTxId,
                "dpRecordedAtMillis" to if (safeDp > 0L) now else 0L,
                "settlementAmount" to 0L,
                "settlementWallet" to "",
                "settlementTransactionId" to "",
                "settledAtMillis" to 0L,
                "note" to note.trim().take(400),
                "status" to ScheduledOrderStatus.DIJADWALKAN.value,
                "remindMorningH" to remindMorningH,
                "remindMorningTime" to ScheduledOrderCalculations.normalizeTimeSlot(remindMorningTime),
                "remindHMinusOne" to remindHMinusOne,
                "remindHMinusOneTime" to ScheduledOrderCalculations.normalizeTimeSlot(remindHMinusOneTime),
                "remindBeforeHoursEnabled" to remindBeforeHoursEnabled,
                "remindBeforeHours" to remindBeforeHours.coerceIn(0, 72),
                "sentReminderKeys" to emptyList<String>(),
                "createdByUid" to uid,
                "createdByEmail" to email,
                "createdByName" to displayName.take(80),
                "createdByRole" to actorRole.value,
                "updatedByEmail" to email,
                "updatedByName" to displayName.take(80),
                "createdAtMillis" to now,
                "updatedAtMillis" to now,
                "viaStaffMode" to viaStaffMode,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            val branchSuffix = if (cabangName.isNotBlank()) " • $cabangName" else ""
            val summaryItems = cleanItems.take(3).joinToString(", ") { "${it.name} x${it.qty}" }.ifBlank { "Pesanan baru" }
            emitNotificationBestEffort(
                kind = NotificationKind.SCHEDULED_ORDER_REMINDER,
                title = "Pesanan Terjadwal Baru$branchSuffix",
                prefixText = "$cleanCustomer • $dateKey $cleanTime",
                amount = 0L,
                suffixText = summaryItems,
                targetKind = NotificationTargetKind.SCHEDULED_ORDER,
                targetId = docRef.id,
                actorRole = actorRole,
                cabangId = safeCabang,
                cabangName = cabangName
            )

            logActivityBestEffort(
                action = "PESANAN_TERJADWAL_BARU",
                detail = "$cleanCustomer ($dateKey $cleanTime) total ${Formatters.formatRupiah(total)}, DP ${Formatters.formatRupiah(safeDp)}",
                actorRole = actorRole,
                cabangId = safeCabang,
                cabangName = cabangName
            )

            Result.success(
                ScheduledOrder(
                    id = docRef.id,
                    warungId = WARUNG_ID,
                    cabangId = safeCabang,
                    customerName = cleanCustomer,
                    customerPhone = customerPhone.trim().take(30),
                    dateKey = dateKey,
                    timeSlot = cleanTime,
                    orderType = orderType.value,
                    deliveryAddress = deliveryAddress.trim().take(240),
                    items = cleanItems,
                    subtotal = subtotal,
                    discountAmount = discountAmount.coerceIn(0L, subtotal),
                    totalAmount = total,
                    dpAmount = safeDp,
                    dpWallet = if (safeDp > 0L) safeWallet.label else PaymentMethod.TUNAI.label,
                    dpTransactionId = dpTxId,
                    dpRecordedAtMillis = if (safeDp > 0L) now else 0L,
                    note = note.trim().take(400),
                    status = ScheduledOrderStatus.DIJADWALKAN.value,
                    remindMorningH = remindMorningH,
                    remindMorningTime = ScheduledOrderCalculations.normalizeTimeSlot(remindMorningTime),
                    remindHMinusOne = remindHMinusOne,
                    remindHMinusOneTime = ScheduledOrderCalculations.normalizeTimeSlot(remindHMinusOneTime),
                    remindBeforeHoursEnabled = remindBeforeHoursEnabled,
                    remindBeforeHours = remindBeforeHours.coerceIn(0, 72),
                    createdByUid = uid,
                    createdByEmail = email,
                    createdByName = displayName.take(80),
                    createdByRole = actorRole.value,
                    updatedByEmail = email,
                    updatedByName = displayName.take(80),
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    viaStaffMode = viaStaffMode
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(IllegalStateException(e.message ?: "Gagal menyimpan pesanan terjadwal.", e))
        }
    }

    suspend fun updateOrder(
        existing: ScheduledOrder,
        cabangName: String,
        customerName: String,
        customerPhone: String,
        dateKey: String,
        timeSlot: String,
        orderType: ScheduledOrderType,
        deliveryAddress: String,
        items: List<ScheduledOrderItemLine>,
        discountAmount: Long,
        dpAmount: Long,
        dpWallet: PaymentMethod,
        note: String,
        remindMorningH: Boolean,
        remindMorningTime: String,
        remindHMinusOne: Boolean,
        remindHMinusOneTime: String,
        remindBeforeHoursEnabled: Boolean,
        remindBeforeHours: Int,
        actorRole: UserRole,
        viaStaffMode: Boolean
    ): Result<ScheduledOrder> {
        val docRef = db.collection("pesanan_terjadwal").document(existing.id)
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            val cleanCustomer = customerName.trim().take(80)
            require(cleanCustomer.isNotBlank()) { "Nama pelanggan wajib diisi." }
            val cleanItems = items.filter { it.name.isNotBlank() && it.qty > 0 }.take(80)
            val (subtotal, total) = ScheduledOrderCalculations.calculateTotals(cleanItems, discountAmount)
            val safeDp = dpAmount.coerceIn(0L, total)
            val safeWallet = if (dpWallet == PaymentMethod.UANG_LACI) PaymentMethod.TUNAI else dpWallet
            val cleanTime = ScheduledOrderCalculations.normalizeTimeSlot(timeSlot)
            val now = System.currentTimeMillis()

            var dpTxId = existing.dpTransactionId
            var dpRecordedAt = existing.dpRecordedAtMillis
            if (dpTxId.isBlank() && safeDp > 0L) {
                dpTxId = recordOrderIncomeTransaction(
                    uid = uid,
                    email = email,
                    displayName = displayName,
                    actorRole = actorRole,
                    viaStaffMode = viaStaffMode,
                    cabangId = existing.effectiveCabangId,
                    cabangName = cabangName,
                    amount = safeDp,
                    walletLabel = safeWallet.label,
                    noteText = "DP Pesanan $cleanCustomer ($dateKey $cleanTime)",
                    titleText = "DP Pesanan Diterima",
                    txDateKey = Formatters.todayDateKey(),
                    nowMillis = now
                )
                dpRecordedAt = now
            }

            docRef.update(
                mapOf(
                    "customerName" to cleanCustomer,
                    "customerPhone" to customerPhone.trim().take(30),
                    "dateKey" to dateKey,
                    "timeSlot" to cleanTime,
                    "orderType" to orderType.value,
                    "deliveryAddress" to deliveryAddress.trim().take(240),
                    "items" to cleanItems.map { it.toMap() },
                    "subtotal" to subtotal,
                    "discountAmount" to discountAmount.coerceIn(0L, subtotal),
                    "totalAmount" to total,
                    "dpAmount" to safeDp,
                    "dpWallet" to safeWallet.label,
                    "dpTransactionId" to dpTxId,
                    "dpRecordedAtMillis" to dpRecordedAt,
                    "note" to note.trim().take(400),
                    "remindMorningH" to remindMorningH,
                    "remindMorningTime" to ScheduledOrderCalculations.normalizeTimeSlot(remindMorningTime),
                    "remindHMinusOne" to remindHMinusOne,
                    "remindHMinusOneTime" to ScheduledOrderCalculations.normalizeTimeSlot(remindHMinusOneTime),
                    "remindBeforeHoursEnabled" to remindBeforeHoursEnabled,
                    "remindBeforeHours" to remindBeforeHours.coerceIn(0, 72),
                    "updatedByEmail" to email,
                    "updatedByName" to displayName.take(80),
                    "updatedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                existing.copy(
                    customerName = cleanCustomer,
                    customerPhone = customerPhone.trim().take(30),
                    dateKey = dateKey,
                    timeSlot = cleanTime,
                    orderType = orderType.value,
                    deliveryAddress = deliveryAddress.trim().take(240),
                    items = cleanItems,
                    subtotal = subtotal,
                    discountAmount = discountAmount.coerceIn(0L, subtotal),
                    totalAmount = total,
                    dpAmount = safeDp,
                    dpWallet = safeWallet.label,
                    dpTransactionId = dpTxId,
                    dpRecordedAtMillis = dpRecordedAt,
                    note = note.trim().take(400),
                    remindMorningH = remindMorningH,
                    remindMorningTime = ScheduledOrderCalculations.normalizeTimeSlot(remindMorningTime),
                    remindHMinusOne = remindHMinusOne,
                    remindHMinusOneTime = ScheduledOrderCalculations.normalizeTimeSlot(remindHMinusOneTime),
                    remindBeforeHoursEnabled = remindBeforeHoursEnabled,
                    remindBeforeHours = remindBeforeHours.coerceIn(0, 72),
                    updatedByEmail = email,
                    updatedByName = displayName.take(80),
                    updatedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(IllegalStateException(e.message ?: "Gagal memperbarui pesanan terjadwal.", e))
        }
    }

    suspend fun updateOrderStatus(
        order: ScheduledOrder,
        targetStatus: ScheduledOrderStatus,
        settlementWallet: PaymentMethod = PaymentMethod.TUNAI,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        cabangName: String = ""
    ): Result<ScheduledOrder> {
        val docRef = db.collection("pesanan_terjadwal").document(order.id)
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            val now = System.currentTimeMillis()

            var settlementTxId = order.settlementTransactionId
            var settlementAmt = order.settlementAmount
            var settlementWalletLabel = order.settlementWallet
            var settledAt = order.settledAtMillis

            if (targetStatus == ScheduledOrderStatus.SELESAI &&
                order.remainingAmount > 0L &&
                settlementTxId.isBlank()
            ) {
                val safeWallet = if (settlementWallet == PaymentMethod.UANG_LACI) PaymentMethod.TUNAI else settlementWallet
                settlementAmt = order.remainingAmount
                settlementWalletLabel = safeWallet.label
                settledAt = now
                settlementTxId = recordOrderIncomeTransaction(
                    uid = uid,
                    email = email,
                    displayName = displayName,
                    actorRole = actorRole,
                    viaStaffMode = viaStaffMode,
                    cabangId = order.effectiveCabangId,
                    cabangName = cabangName,
                    amount = settlementAmt,
                    walletLabel = safeWallet.label,
                    noteText = "Pelunasan Pesanan ${order.customerName} (${order.dateKey} ${order.timeSlot})",
                    titleText = "Pelunasan Pesanan Selesai",
                    txDateKey = Formatters.todayDateKey(),
                    nowMillis = now
                )
            }

            docRef.update(
                mapOf(
                    "status" to targetStatus.value,
                    "settlementAmount" to settlementAmt,
                    "settlementWallet" to settlementWalletLabel,
                    "settlementTransactionId" to settlementTxId,
                    "settledAtMillis" to settledAt,
                    "updatedByEmail" to email,
                    "updatedByName" to displayName.take(80),
                    "updatedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logActivityBestEffort(
                action = "PESANAN_${targetStatus.value}",
                detail = "${order.customerName} (${order.dateKey} ${order.timeSlot}) → ${targetStatus.label}" +
                    if (settlementTxId.isNotBlank() && settlementAmt > 0L) " (pelunasan ${Formatters.formatRupiah(settlementAmt)})" else "",
                actorRole = actorRole,
                cabangId = order.effectiveCabangId,
                cabangName = cabangName
            )

            Result.success(
                order.copy(
                    status = targetStatus.value,
                    settlementAmount = settlementAmt,
                    settlementWallet = settlementWalletLabel,
                    settlementTransactionId = settlementTxId,
                    settledAtMillis = settledAt,
                    updatedByEmail = email,
                    updatedByName = displayName.take(80),
                    updatedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(IllegalStateException(e.message ?: "Gagal memperbarui status pesanan.", e))
        }
    }

    suspend fun deleteOrder(orderId: String): Result<Unit> {
        val docRef = db.collection("pesanan_terjadwal").document(orderId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(IllegalStateException(e.message ?: "Gagal menghapus pesanan.", e))
        }
    }
}
