package com.example.data

import android.util.Log
import com.example.model.ALL_CABANG_ID
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DEFAULT_CABANG_NAME
import com.example.model.DailySummaryRecord
import com.example.model.DebtKind
import com.example.model.DebtPaymentEntry
import com.example.model.DebtRecord
import com.example.model.EntryKind
import com.example.model.InvoiceBankSettings
import com.example.model.InvoiceItem
import com.example.model.InvoiceItemsCodec
import com.example.model.InvoiceNumbering
import com.example.model.InvoiceRecord
import com.example.model.InvoiceStatus
import com.example.model.MonthlySummaryRecord
import com.example.model.PaymentMethod
import com.example.model.SummaryDelta
import com.example.model.SummaryDeltaCalculator
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WARUNG_ID
import com.example.model.WarungTransaction
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Pure finance-link helpers so both repository writes and unit tests share identical
 * anti-double-counting invariants for Bon / Faktur ↔ Kasbon ↔ Pemasukan ("Pesanan").
 */
object InvoiceFinancePlanner {

    fun buildLinkedDebtRecord(
        invoice: InvoiceRecord,
        debtId: String,
        actorUid: String,
        actorEmail: String,
        actorName: String,
        nowMillis: Long
    ): DebtRecord {
        val noteText = buildString {
            append("[BON:${invoice.invoiceNumber}]")
            if (invoice.customerAddress.isNotBlank()) append(" ").append(invoice.customerAddress)
            if (invoice.note.isNotBlank()) append(" • ").append(invoice.note)
        }.take(200)
        return DebtRecord(
            id = debtId,
            warungId = WARUNG_ID,
            cabangId = invoice.effectiveCabangId,
            kind = DebtKind.PIUTANG_PELANGGAN.value,
            personName = invoice.customerName.trim().take(80),
            phone = "",
            totalAmount = invoice.totalAmount,
            paidAmount = 0L,
            dueDateKey = invoice.dueDateKey,
            note = noteText,
            settled = false,
            disburseWallet = "",
            paymentsJson = "[]",
            createdByUid = actorUid,
            createdByEmail = actorEmail,
            createdByName = actorName.take(80),
            createdAtMillis = nowMillis
        )
    }

    fun buildPesananIncomeTransaction(
        invoice: InvoiceRecord,
        txId: String,
        paymentMethod: PaymentMethod,
        actorUid: String,
        actorEmail: String,
        actorName: String,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        nowMillis: Long,
        dateKey: String = Formatters.todayDateKey()
    ): WarungTransaction {
        val safeMethod = when (paymentMethod) {
            PaymentMethod.TUNAI, PaymentMethod.QRIS, PaymentMethod.TRANSFER -> paymentMethod
            else -> PaymentMethod.TUNAI
        }
        return WarungTransaction(
            id = txId,
            warungId = WARUNG_ID,
            cabangId = invoice.effectiveCabangId,
            createdByUid = actorUid,
            createdByEmail = actorEmail,
            createdByName = actorName.take(80),
            createdByRole = actorRole.value,
            entryKind = EntryKind.OPERASIONAL.value,
            type = TransactionType.PEMASUKAN.value,
            amount = invoice.totalAmount,
            grossAmount = invoice.totalAmount,
            platformFee = 0L,
            platformName = "",
            feeInputMode = "",
            feeInputValue = 0L,
            category = "Pesanan",
            paymentMethod = safeMethod.label,
            targetPaymentMethod = "",
            note = "Pelunasan Bon ${invoice.invoiceNumber} - ${invoice.customerName}".take(200),
            receiptPhotoBase64 = "",
            lampiranIds = emptyList(),
            viaStaffMode = viaStaffMode,
            dateKey = dateKey,
            transactionAtMillis = nowMillis,
            updatedAtMillis = nowMillis,
            deletedAtMillis = 0L
        )
    }

    /**
     * Guards against double income when a Bon is already settled or already linked to a transaction.
     */
    fun canSettle(invoice: InvoiceRecord): Boolean {
        return !invoice.isSettled &&
            invoice.linkedTransactionId.isBlank() &&
            invoice.totalAmount > 0L
    }

    fun shouldCreateDebtOnSave(
        status: InvoiceStatus,
        isCeoOrOwner: Boolean,
        totalAmount: Long
    ): Boolean {
        return status == InvoiceStatus.BELUM_LUNAS && isCeoOrOwner && totalAmount > 0L
    }
}

class InvoiceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus masuk terlebih dahulu.")

    private fun requireEmail(): String =
        auth.currentUser?.email?.trim()?.lowercase()
            ?: throw IllegalStateException("Email Google tidak tersedia.")

    private fun currentName(): String {
        val u = auth.currentUser
        return u?.displayName?.trim()?.take(80)?.ifBlank {
            u.email?.substringBefore("@") ?: "Pengguna"
        } ?: "Pengguna"
    }

    fun observeInvoices(cabangId: String?): Flow<List<InvoiceRecord>> {
        val col = db.collection("invoices")
        val query = if (!cabangId.isNullOrBlank() && cabangId != ALL_CABANG_ID) {
            col.whereEqualTo("cabangId", cabangId)
        } else {
            col.orderBy("createdAtMillis", Query.Direction.DESCENDING)
        }
        return query.snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(InvoiceRecord::class.java) }
                    .sortedByDescending { it.createdAtMillis }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(emptyList())
            }
    }

    fun observeBankSettings(cabangId: String): Flow<InvoiceBankSettings> {
        val effectiveCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        val docId = InvoiceBankSettings.docIdForCabang(effectiveCabang)
        return db.collection("warung_settings").document(docId)
            .snapshots()
            .map { snap ->
                snap.toObject(InvoiceBankSettings::class.java)?.copy(id = snap.id)
                    ?: InvoiceBankSettings.defaults(effectiveCabang)
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(InvoiceBankSettings.defaults(effectiveCabang))
            }
    }

    suspend fun saveBankSettings(
        cabangId: String,
        bankName: String,
        accountNumber: String,
        accountOwner: String,
        ownerSignatureBase64: String = "",
        ownerSignatureLabel: String = "",
        ownerSignatureScale: Float = 1.0f,
        ownerSignatureOffsetX: Float = 0f,
        ownerSignatureOffsetY: Float = 0f,
        ownerSignatureRotation: Float = 0f
    ): Result<Unit> {
        val effectiveCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        val docId = InvoiceBankSettings.docIdForCabang(effectiveCabang)
        val cleanSig = ownerSignatureBase64.trim()
        if (cleanSig.length > 160_000) {
            return Result.failure(Exception("Ukuran tanda tangan terlalu besar. Pilih gambar lain."))
        }
        return try {
            val email = requireEmail()
            val payload = hashMapOf<String, Any?>(
                "warungId" to WARUNG_ID,
                "cabangId" to effectiveCabang,
                "bankName" to bankName.trim().take(80),
                "accountNumber" to accountNumber.trim().take(50),
                "accountOwner" to accountOwner.trim().take(100),
                "ownerSignatureBase64" to cleanSig,
                "ownerSignatureLabel" to ownerSignatureLabel.trim().take(80),
                "ownerSignatureScale" to ownerSignatureScale.coerceIn(0.20f, 2.00f).toDouble(),
                "ownerSignatureOffsetX" to ownerSignatureOffsetX.coerceIn(-0.75f, 0.75f).toDouble(),
                "ownerSignatureOffsetY" to ownerSignatureOffsetY.coerceIn(-0.75f, 0.75f).toDouble(),
                "ownerSignatureRotation" to ownerSignatureRotation.coerceIn(-45f, 45f).toDouble(),
                "updatedByEmail" to email,
                "updatedByName" to currentName(),
                "updatedAtMillis" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("warung_settings").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(formatError(e)))
        }
    }

    suspend fun peekNextInvoiceNumber(cabangId: String, dateKey: String): String {
        val effectiveCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        val year = InvoiceNumbering.yearFromDateKey(dateKey)
        val counterId = InvoiceNumbering.counterDocId(effectiveCabang, year)
        val nextSeq = try {
            val snap = db.collection("bon_counters").document(counterId).get().await()
            val last = snap.getLong("lastSeq")?.toInt() ?: 0
            (last + 1).coerceAtLeast(1)
        } catch (_: Throwable) {
            1
        }
        return InvoiceNumbering.formatInvoiceNumber(effectiveCabang, year, nextSeq)
    }

    private suspend fun incrementCounterBestEffort(cabangId: String, dateKey: String) {
        val effectiveCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        val year = InvoiceNumbering.yearFromDateKey(dateKey)
        val counterId = InvoiceNumbering.counterDocId(effectiveCabang, year)
        val ref = db.collection("bon_counters").document(counterId)
        try {
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    tx.set(
                        ref,
                        hashMapOf<String, Any>(
                            "warungId" to WARUNG_ID,
                            "cabangId" to effectiveCabang,
                            "year" to year,
                            "lastSeq" to 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val cur = snap.getLong("lastSeq") ?: 0L
                    tx.update(
                        ref,
                        mapOf(
                            "lastSeq" to (cur + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
        } catch (_: Throwable) {
            // Non-blocking fallback when offline or counter contended
        }
    }

    suspend fun saveInvoice(
        existing: InvoiceRecord?,
        cabangId: String,
        cabangName: String,
        invoiceNumber: String,
        dateKey: String,
        customerName: String,
        customerAddress: String,
        items: List<InvoiceItem>,
        discountAmount: Long,
        note: String,
        showBankBox: Boolean,
        status: InvoiceStatus,
        paymentMethod: PaymentMethod,
        dueDateKey: String,
        sourceOrderId: String,
        actorRole: UserRole,
        viaStaffMode: Boolean
    ): Result<InvoiceRecord> {
        return try {
            val uid = requireUid()
            val email = requireEmail()
            val name = currentName()
            val now = System.currentTimeMillis()
            val effectiveCabang = (existing?.effectiveCabangId ?: cabangId).ifBlank { DEFAULT_CABANG_ID }
            val effectiveCabangName = cabangName.ifBlank { existing?.cabangName.orEmpty() }.ifBlank { DEFAULT_CABANG_NAME }
            val cleanedItems = items.filter { it.name.isNotBlank() && it.safeQty > 0 }
            require(customerName.isNotBlank()) { "Nama pelanggan wajib diisi." }
            require(cleanedItems.isNotEmpty()) { "Tambahkan minimal 1 barang." }

            val (subtotal, total) = InvoiceRecord.calculateTotals(cleanedItems, discountAmount)
            val safeDiscount = discountAmount.coerceIn(0L, subtotal)
            val isCeoOrOwner = (actorRole == UserRole.CEO || actorRole == UserRole.OWNER) && !viaStaffMode
            val isCreate = existing == null || existing.id.isBlank()
            val invoiceId = existing?.id?.takeIf { it.isNotBlank() } ?: "bon_${UUID.randomUUID()}"

            var linkedDebtId = existing?.linkedDebtId.orEmpty()
            var linkedTransactionId = existing?.linkedTransactionId.orEmpty()
            var settledAtMillis = existing?.settledAtMillis ?: 0L

            val invRef = db.collection("invoices").document(invoiceId)
            val draftRecord = InvoiceRecord(
                id = invoiceId,
                warungId = WARUNG_ID,
                cabangId = effectiveCabang,
                cabangName = effectiveCabangName.take(60),
                invoiceNumber = invoiceNumber.trim().take(50),
                dateKey = dateKey,
                customerName = customerName.trim().take(80),
                customerAddress = customerAddress.trim().take(160),
                itemsJson = InvoiceItemsCodec.encode(cleanedItems),
                subtotal = subtotal,
                discountAmount = safeDiscount,
                totalAmount = total,
                note = "",
                showBankBox = showBankBox,
                status = status.value,
                paymentMethod = if (status == InvoiceStatus.LUNAS) paymentMethod.label else "",
                dueDateKey = if (status == InvoiceStatus.BELUM_LUNAS) dueDateKey else "",
                linkedDebtId = linkedDebtId,
                linkedTransactionId = linkedTransactionId,
                sourceOrderId = sourceOrderId,
                settledAtMillis = settledAtMillis,
                viaStaffMode = existing?.viaStaffMode ?: viaStaffMode,
                signatureOverrideSet = existing?.signatureOverrideSet ?: false,
                signatureBase64 = existing?.signatureBase64.orEmpty().take(160_000),
                signatureLabel = existing?.signatureLabel.orEmpty().take(80),
                signatureScale = existing?.signatureScale ?: 0f,
                signatureOffsetX = existing?.signatureOffsetX ?: 0f,
                signatureOffsetY = existing?.signatureOffsetY ?: 0f,
                signatureRotation = existing?.signatureRotation ?: 0f,
                createdByUid = existing?.createdByUid?.ifBlank { uid } ?: uid,
                createdByEmail = existing?.createdByEmail?.ifBlank { email } ?: email,
                createdByName = existing?.createdByName?.ifBlank { name } ?: name,
                createdByRole = existing?.createdByRole?.ifBlank { actorRole.value } ?: actorRole.value,
                createdAtMillis = existing?.createdAtMillis?.takeIf { it > 0L } ?: now,
                updatedAtMillis = now
            )

            // Link to Kasbon (Piutang Pelanggan) if Belum Lunas & CEO/Owner — ZERO income recorded yet!
            if (isCreate && InvoiceFinancePlanner.shouldCreateDebtOnSave(status, isCeoOrOwner, total)) {
                val debtId = "debt_bon_${UUID.randomUUID()}"
                val debt = InvoiceFinancePlanner.buildLinkedDebtRecord(
                    invoice = draftRecord,
                    debtId = debtId,
                    actorUid = uid,
                    actorEmail = email,
                    actorName = name,
                    nowMillis = now
                )
                linkedDebtId = debtId
                db.collection("debts").document(debtId).set(debtToMap(debt)).await()
            } else if (!isCreate && linkedDebtId.isNotBlank() && isCeoOrOwner && status == InvoiceStatus.BELUM_LUNAS && total > 0L) {
                db.collection("debts").document(linkedDebtId).update(
                    mapOf(
                        "personName" to draftRecord.customerName,
                        "totalAmount" to total,
                        "dueDateKey" to draftRecord.dueDateKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Record "Pesanan" income ONCE if newly created directly as Lunas & not from an already-paid POS order
            if (isCreate && status == InvoiceStatus.LUNAS && sourceOrderId.isBlank() && isCeoOrOwner && total > 0L) {
                val txId = "tx_bon_${UUID.randomUUID()}"
                val tx = InvoiceFinancePlanner.buildPesananIncomeTransaction(
                    invoice = draftRecord,
                    txId = txId,
                    paymentMethod = paymentMethod,
                    actorUid = uid,
                    actorEmail = email,
                    actorName = name,
                    actorRole = actorRole,
                    viaStaffMode = viaStaffMode,
                    nowMillis = now,
                    dateKey = dateKey
                )
                linkedTransactionId = txId
                settledAtMillis = now
                db.collection("transactions").document(txId).set(txToMap(tx)).await()
                applySummaryDeltaBestEffort(
                    cabangId = effectiveCabang,
                    dateKey = dateKey,
                    delta = SummaryDeltaCalculator.deltaFor(
                        entryKind = EntryKind.OPERASIONAL,
                        type = TransactionType.PEMASUKAN,
                        paymentMethod = paymentMethod,
                        amount = total,
                        sign = 1L
                    )
                )
            }

            val finalRecord = draftRecord.copy(
                linkedDebtId = linkedDebtId,
                linkedTransactionId = linkedTransactionId,
                settledAtMillis = settledAtMillis
            )

            val payload = invoiceToMap(finalRecord, isCreate = isCreate)
            invRef.set(payload).await()

            if (isCreate) {
                incrementCounterBestEffort(effectiveCabang, dateKey)
            }
            Result.success(finalRecord)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(formatError(e)))
        }
    }

    /**
     * Marks a Bon as Lunas: records ONE operational PEMASUKAN ("Pesanan") in the chosen wallet
     * and settles any linked PIUTANG_PELANGGAN record without creating duplicate transactions.
     */
    suspend fun markInvoiceSettled(
        invoice: InvoiceRecord,
        paymentMethod: PaymentMethod,
        actorRole: UserRole
    ): Result<InvoiceRecord> {
        return try {
            if (!InvoiceFinancePlanner.canSettle(invoice)) {
                return Result.failure(IllegalStateException("Bon ini sudah lunas atau sudah tercatat di pemasukan."))
            }
            val uid = requireUid()
            val email = requireEmail()
            val name = currentName()
            val now = System.currentTimeMillis()
            val todayKey = Formatters.todayDateKey()
            val safeMethod = when (paymentMethod) {
                PaymentMethod.TUNAI, PaymentMethod.QRIS, PaymentMethod.TRANSFER -> paymentMethod
                else -> PaymentMethod.TUNAI
            }

            val invRef = db.collection("invoices").document(invoice.id)
            val txId = "tx_bon_${UUID.randomUUID()}"
            val txRef = db.collection("transactions").document(txId)
            val tx = InvoiceFinancePlanner.buildPesananIncomeTransaction(
                invoice = invoice,
                txId = txId,
                paymentMethod = safeMethod,
                actorUid = uid,
                actorEmail = email,
                actorName = name,
                actorRole = actorRole,
                viaStaffMode = false,
                nowMillis = now,
                dateKey = todayKey
            )

            val debtRef = invoice.linkedDebtId.takeIf { it.isNotBlank() }?.let {
                db.collection("debts").document(it)
            }

            // Transaction checks existing invoice status atomically to guarantee single income entry
            db.runTransaction { tr ->
                val freshInv = tr.get(invRef)
                val currentStatus = freshInv.getString("status").orEmpty()
                val existingTxId = freshInv.getString("linkedTransactionId").orEmpty()
                if (currentStatus == InvoiceStatus.LUNAS.value || existingTxId.isNotBlank()) {
                    throw IllegalStateException("Bon ini sudah ditandai lunas sebelumnya.")
                }

                val freshDebt = debtRef?.let { tr.get(it) }
                tr.set(txRef, txToMap(tx))
                tr.update(
                    invRef,
                    mapOf(
                        "status" to InvoiceStatus.LUNAS.value,
                        "paymentMethod" to safeMethod.label,
                        "linkedTransactionId" to txId,
                        "settledAtMillis" to now,
                        "updatedAtMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (debtRef != null && freshDebt != null && freshDebt.exists()) {
                    val debtTotal = freshDebt.getLong("totalAmount") ?: invoice.totalAmount
                    val existingPayments = DebtRecord(paymentsJson = freshDebt.getString("paymentsJson").orEmpty()).parsePayments()
                    val updatedPayments = existingPayments + DebtPaymentEntry(
                        id = UUID.randomUUID().toString(),
                        amount = (debtTotal - (freshDebt.getLong("paidAmount") ?: 0L)).coerceAtLeast(0L),
                        paymentMethod = safeMethod.label,
                        dateKey = todayKey,
                        note = "Pelunasan Bon ${invoice.invoiceNumber}",
                        recordedByName = name,
                        recordedAtMillis = now
                    )
                    tr.update(
                        debtRef,
                        mapOf(
                            "paidAmount" to debtTotal,
                            "settled" to true,
                            "paymentsJson" to DebtRecord.encodePayments(updatedPayments),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            applySummaryDeltaBestEffort(
                cabangId = invoice.effectiveCabangId,
                dateKey = todayKey,
                delta = SummaryDeltaCalculator.deltaFor(
                    entryKind = EntryKind.OPERASIONAL,
                    type = TransactionType.PEMASUKAN,
                    paymentMethod = safeMethod,
                    amount = invoice.totalAmount,
                    sign = 1L
                )
            )

            Result.success(
                invoice.copy(
                    status = InvoiceStatus.LUNAS.value,
                    paymentMethod = safeMethod.label,
                    linkedTransactionId = txId,
                    settledAtMillis = now,
                    updatedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(formatError(e)))
        }
    }

    suspend fun deleteInvoice(invoice: InvoiceRecord): Result<Unit> {
        return try {
            db.collection("invoices").document(invoice.id).delete().await()
            if (invoice.linkedDebtId.isNotBlank() && !invoice.isSettled) {
                try {
                    db.collection("debts").document(invoice.linkedDebtId).delete().await()
                } catch (_: Throwable) {
                    // Best-effort cleanup of unsettled linked piutang
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(formatError(e)))
        }
    }

    private fun invoiceToMap(inv: InvoiceRecord, isCreate: Boolean): HashMap<String, Any> {
        val m = hashMapOf<String, Any>(
            "warungId" to inv.warungId,
            "cabangId" to inv.cabangId,
            "cabangName" to inv.cabangName,
            "invoiceNumber" to inv.invoiceNumber,
            "dateKey" to inv.dateKey,
            "customerName" to inv.customerName,
            "customerAddress" to inv.customerAddress,
            "itemsJson" to inv.itemsJson,
            "subtotal" to inv.subtotal,
            "discountAmount" to inv.discountAmount,
            "totalAmount" to inv.totalAmount,
            "note" to inv.note,
            "showBankBox" to inv.showBankBox,
            "status" to inv.status,
            "paymentMethod" to inv.paymentMethod,
            "dueDateKey" to inv.dueDateKey,
            "linkedDebtId" to inv.linkedDebtId,
            "linkedTransactionId" to inv.linkedTransactionId,
            "sourceOrderId" to inv.sourceOrderId,
            "settledAtMillis" to inv.settledAtMillis,
            "viaStaffMode" to inv.viaStaffMode,
            "signatureOverrideSet" to inv.signatureOverrideSet,
            "signatureBase64" to inv.signatureBase64.take(160_000),
            "signatureLabel" to inv.signatureLabel.take(80),
            "signatureScale" to inv.signatureScale.toDouble(),
            "signatureOffsetX" to inv.signatureOffsetX.toDouble(),
            "signatureOffsetY" to inv.signatureOffsetY.toDouble(),
            "signatureRotation" to inv.signatureRotation.toDouble(),
            "createdByUid" to inv.createdByUid,
            "createdByEmail" to inv.createdByEmail,
            "createdByName" to inv.createdByName,
            "createdByRole" to inv.createdByRole,
            "createdAtMillis" to inv.createdAtMillis,
            "updatedAtMillis" to inv.updatedAtMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            m["createdAt"] = FieldValue.serverTimestamp()
        } else {
            m["createdAt"] = inv.createdAt ?: FieldValue.serverTimestamp()
        }
        return m
    }

    private fun debtToMap(debt: DebtRecord): HashMap<String, Any> = hashMapOf(
        "warungId" to debt.warungId,
        "cabangId" to debt.cabangId,
        "kind" to debt.kind,
        "personName" to debt.personName,
        "phone" to debt.phone,
        "totalAmount" to debt.totalAmount,
        "paidAmount" to debt.paidAmount,
        "dueDateKey" to debt.dueDateKey,
        "note" to debt.note,
        "settled" to debt.settled,
        "disburseWallet" to debt.disburseWallet,
        "paymentsJson" to debt.paymentsJson,
        "createdByUid" to debt.createdByUid,
        "createdByEmail" to debt.createdByEmail,
        "createdByName" to debt.createdByName,
        "createdAtMillis" to debt.createdAtMillis,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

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
                    Log.w("InvoiceRepo", "Gagal memperbarui ringkasan_harian/$dailyId", err)
                }
            val monthlyId = MonthlySummaryRecord.docId(safeCabang, monthKey)
            db.collection("ringkasan_bulanan")
                .document(monthlyId)
                .set(delta.toMonthlyFirestoreUpdates(safeCabang, monthKey, now), SetOptions.merge())
                .addOnFailureListener { err ->
                    Log.w("InvoiceRepo", "Gagal memperbarui ringkasan_bulanan/$monthlyId", err)
                }
        } catch (err: Exception) {
            Log.w("InvoiceRepo", "Gagal menyiapkan pembaruan ringkasan Bon ($safeCabang/$dateKey)", err)
        }
    }

    private fun txToMap(tx: WarungTransaction): HashMap<String, Any> = hashMapOf(
        "warungId" to tx.warungId,
        "cabangId" to tx.cabangId,
        "createdByUid" to tx.createdByUid,
        "createdByEmail" to tx.createdByEmail,
        "createdByName" to tx.createdByName,
        "createdByRole" to tx.createdByRole,
        "entryKind" to tx.entryKind,
        "type" to tx.type,
        "amount" to tx.amount,
        "grossAmount" to tx.grossAmount,
        "platformFee" to tx.platformFee,
        "platformName" to tx.platformName,
        "feeInputMode" to tx.feeInputMode,
        "feeInputValue" to tx.feeInputValue,
        "category" to tx.category,
        "paymentMethod" to tx.paymentMethod,
        "targetPaymentMethod" to tx.targetPaymentMethod,
        "note" to tx.note,
        "receiptPhotoBase64" to tx.receiptPhotoBase64,
        "lampiranIds" to tx.lampiranIds,
        "viaStaffMode" to tx.viaStaffMode,
        "dateKey" to tx.dateKey,
        "transactionAtMillis" to tx.transactionAtMillis,
        "updatedAtMillis" to tx.updatedAtMillis,
        "deletedAtMillis" to tx.deletedAtMillis,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun formatError(e: Exception): String {
        return when (e) {
            is FirebaseFirestoreException -> when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Akses ditolak untuk aksi Bon ini."
                FirebaseFirestoreException.Code.UNAVAILABLE -> "Koneksi terputus. Coba lagi nanti."
                else -> e.localizedMessage ?: "Gagal memproses Bon."
            }
            else -> e.localizedMessage ?: "Gagal memproses Bon."
        }
    }
}
