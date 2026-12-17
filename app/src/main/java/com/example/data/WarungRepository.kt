package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CashClosingRecord
import com.example.model.DebtKind
import com.example.model.DebtPaymentEntry
import com.example.model.DebtRecord
import com.example.model.EntryKind
import com.example.model.MAX_ALLOWED_EMAILS
import com.example.model.OWNER_EMAIL
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.WARUNG_CONFIG_DOC_ID
import com.example.model.WARUNG_ID
import com.example.model.WarungCategories
import com.example.model.WarungCategory
import com.example.model.WarungConfig
import com.example.model.WarungTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class WarungRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(createOfflineReadyFirestore(context))

    companion object {
        fun createOfflineReadyFirestore(context: Context): FirebaseFirestore {
            val db = FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
                db.firestoreSettings = settings
            } catch (_: IllegalStateException) {
                // Sudah dikonfigurasi sebelumnya sebelum query pertama berjalan
            }
            return db
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    private fun requireVerifiedEmail(): String {
        val user = auth.currentUser
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
        val email = user.email?.trim()?.lowercase()
        require(!email.isNullOrBlank()) { "Email Google tidak tersedia." }
        return email
    }

    private fun currentDisplayName(): String {
        val user = auth.currentUser
        return user?.displayName?.trim()?.take(80)?.ifBlank {
            user.email?.substringBefore("@") ?: "Pengguna"
        } ?: "Pengguna"
    }

    suspend fun ensureOwnerConfigIfNeeded(): Result<Unit> {
        val docPath = "warung_config/$WARUNG_CONFIG_DOC_ID"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            if (email != OWNER_EMAIL) return Result.success(Unit)

            val docRef = db.collection("warung_config").document(WARUNG_CONFIG_DOC_ID)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "ownerEmail" to OWNER_EMAIL,
                    "allowedEmails" to listOf(OWNER_EMAIL),
                    "warungName" to "Warung Nyanyak",
                    "updatedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun ensureDefaultCategoriesIfNeeded(allowedEmails: List<String>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val existing = db.collection("categories")
                .whereArrayContains("allowedEmails", email)
                .get()
                .await()
            if (!existing.isEmpty) return Result.success(Unit)

            val sanitizedAllowed = buildAllowedEmailList(allowedEmails, email)
            val batch = db.batch()
            var order = 1
            WarungCategories.pemasukan.forEach { catName ->
                val docId = "def_in_${catName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
                batch.set(
                    db.collection("categories").document(docId),
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "allowedEmails" to sanitizedAllowed,
                        "name" to catName,
                        "type" to TransactionType.PEMASUKAN.value,
                        "hidden" to false,
                        "sortOrder" to order++,
                        "createdByUid" to uid,
                        "createdByEmail" to email,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            WarungCategories.pengeluaran.forEach { catName ->
                val docId = "def_out_${catName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
                batch.set(
                    db.collection("categories").document(docId),
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "allowedEmails" to sanitizedAllowed,
                        "name" to catName,
                        "type" to TransactionType.PENGELUARAN.value,
                        "hidden" to false,
                        "sortOrder" to order++,
                        "createdByUid" to uid,
                        "createdByEmail" to email,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "categories")
            Result.failure(e)
        }
    }

    fun observeConfig(): Flow<WarungConfig?> = flow {
        val uid = requireUserId()
        val path = "warung_config/$WARUNG_CONFIG_DOC_ID"
        emitAll(
            db.collection("warung_config").document(WARUNG_CONFIG_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        WarungConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.GET, path)
                }
        )
    }

    fun observeCategories(userEmail: String): Flow<List<WarungCategory>> = flow {
        val uid = requireUserId()
        val normalizedEmail = userEmail.trim().lowercase()
        val path = "categories"
        emitAll(
            db.collection("categories")
                .whereArrayContains("allowedEmails", normalizedEmail)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WarungCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<WarungCategory> { it.sortOrder }.thenBy { it.name })
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                }
        )
    }

    fun observeTransactions(userEmail: String): Flow<List<WarungTransaction>> = flow {
        val uid = requireUserId()
        val normalizedEmail = userEmail.trim().lowercase()
        require(normalizedEmail.isNotBlank()) { "Email tidak boleh kosong." }
        val path = "transactions"

        emitAll(
            db.collection("transactions")
                .whereArrayContains("allowedEmails", normalizedEmail)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WarungTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<WarungTransaction> { it.dateKey }
                            .thenByDescending { it.transactionAtMillis }
                    )
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                }
        )
    }

    fun observeCashClosings(userEmail: String): Flow<List<CashClosingRecord>> = flow {
        val uid = requireUserId()
        val normalizedEmail = userEmail.trim().lowercase()
        val path = "cash_closings"
        emitAll(
            db.collection("cash_closings")
                .whereArrayContains("allowedEmails", normalizedEmail)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CashClosingRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.recordedAtMillis }
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                }
        )
    }

    fun observeDebts(userEmail: String): Flow<List<DebtRecord>> = flow {
        val uid = requireUserId()
        val normalizedEmail = userEmail.trim().lowercase()
        val path = "debts"
        emitAll(
            db.collection("debts")
                .whereArrayContains("allowedEmails", normalizedEmail)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DebtRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<DebtRecord> { it.settled }
                            .thenByDescending { it.createdAtMillis }
                    )
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                }
        )
    }

    suspend fun addCategory(
        name: String,
        type: TransactionType,
        allowedEmails: List<String>
    ): Result<Unit> {
        val cleaned = name.trim().take(40)
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            require(cleaned.isNotBlank()) { "Nama kategori tidak boleh kosong." }
            val docRef = db.collection("categories").document()
            val sanitizedAllowed = buildAllowedEmailList(allowedEmails, email)
            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "allowedEmails" to sanitizedAllowed,
                    "name" to cleaned,
                    "type" to type.value,
                    "hidden" to false,
                    "sortOrder" to 100,
                    "createdByUid" to uid,
                    "createdByEmail" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "categories")
            Result.failure(e)
        }
    }

    suspend fun updateCategory(
        categoryId: String,
        newName: String,
        hidden: Boolean
    ): Result<Unit> {
        val cleaned = newName.trim().take(40)
        val path = "categories/$categoryId"
        return try {
            requireUserId()
            require(categoryId.isNotBlank() && cleaned.isNotBlank()) { "Kategori tidak valid." }
            db.collection("categories").document(categoryId)
                .update(
                    mapOf(
                        "name" to cleaned,
                        "hidden" to hidden,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        type: TransactionType,
        entryKind: EntryKind = EntryKind.OPERASIONAL,
        amount: Long,
        category: String,
        paymentMethod: PaymentMethod,
        targetPaymentMethod: PaymentMethod? = null,
        note: String,
        receiptPhotoBase64: String = "",
        dateKey: String,
        transactionAtMillis: Long,
        allowedEmails: List<String>
    ): Result<Unit> {
        var docPath = "transactions"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            validateTransactionFields(amount, category, note, receiptPhotoBase64, dateKey, transactionAtMillis)

            val sanitizedAllowed = buildAllowedEmailList(allowedEmails, email)
            val docRef = db.collection("transactions").document()
            docPath = docRef.path
            val nowMillis = System.currentTimeMillis()

            val payload = mapOf(
                "warungId" to WARUNG_ID,
                "allowedEmails" to sanitizedAllowed,
                "createdByUid" to uid,
                "createdByEmail" to email,
                "createdByName" to displayName,
                "updatedByEmail" to email,
                "updatedByName" to displayName,
                "entryKind" to entryKind.value,
                "type" to type.value,
                "amount" to amount,
                "category" to category.trim().take(40),
                "paymentMethod" to paymentMethod.label,
                "targetPaymentMethod" to (targetPaymentMethod?.label ?: ""),
                "note" to note.trim().take(200),
                "receiptPhotoBase64" to receiptPhotoBase64,
                "dateKey" to dateKey,
                "transactionAtMillis" to transactionAtMillis,
                "updatedAtMillis" to nowMillis,
                "deletedAtMillis" to 0L,
                "deletedByEmail" to "",
                "deletedByName" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        transactionId: String,
        type: TransactionType,
        amount: Long,
        category: String,
        paymentMethod: PaymentMethod,
        note: String,
        receiptPhotoBase64: String,
        dateKey: String,
        transactionAtMillis: Long
    ): Result<Unit> {
        var docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            validateTransactionFields(amount, category, note, receiptPhotoBase64, dateKey, transactionAtMillis)

            val docRef = db.collection("transactions").document(transactionId)
            docPath = docRef.path

            docRef.update(
                mapOf(
                    "type" to type.value,
                    "amount" to amount,
                    "category" to category.trim().take(40),
                    "paymentMethod" to paymentMethod.label,
                    "note" to note.trim().take(200),
                    "receiptPhotoBase64" to receiptPhotoBase64,
                    "dateKey" to dateKey,
                    "transactionAtMillis" to transactionAtMillis,
                    "updatedByEmail" to email,
                    "updatedByName" to displayName,
                    "updatedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun softDeleteTransaction(transactionId: String): Result<Unit> {
        val docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            val now = System.currentTimeMillis()
            db.collection("transactions").document(transactionId)
                .update(
                    mapOf(
                        "deletedAtMillis" to now,
                        "deletedByEmail" to email,
                        "deletedByName" to displayName,
                        "updatedByEmail" to email,
                        "updatedByName" to displayName,
                        "updatedAtMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun restoreTransaction(transactionId: String): Result<Unit> {
        val docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            val now = System.currentTimeMillis()
            db.collection("transactions").document(transactionId)
                .update(
                    mapOf(
                        "deletedAtMillis" to 0L,
                        "deletedByEmail" to "",
                        "deletedByName" to "",
                        "updatedByEmail" to email,
                        "updatedByName" to displayName,
                        "updatedAtMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransactionPermanently(transactionId: String): Result<Unit> {
        val docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            db.collection("transactions").document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCashClosing(
        dateKey: String,
        openingCash: Long,
        cashInToday: Long,
        cashOutToday: Long,
        expectedCash: Long,
        actualCash: Long,
        note: String,
        allowedEmails: List<String>
    ): Result<CashClosingRecord> {
        val docRef = db.collection("cash_closings").document()
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            require(openingCash in 0L..100_000_000_000L) { "Modal awal tidak valid." }
            require(actualCash in 0L..100_000_000_000L) { "Uang fisik tidak valid." }
            val diff = actualCash - expectedCash
            val now = System.currentTimeMillis()
            val sanitizedAllowed = buildAllowedEmailList(allowedEmails, email)

            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "allowedEmails" to sanitizedAllowed,
                    "dateKey" to dateKey,
                    "openingCash" to openingCash,
                    "cashInToday" to cashInToday.coerceAtLeast(0L),
                    "cashOutToday" to cashOutToday.coerceAtLeast(0L),
                    "expectedCash" to expectedCash,
                    "actualCash" to actualCash,
                    "difference" to diff,
                    "note" to note.trim().take(200),
                    "createdByUid" to uid,
                    "createdByEmail" to email,
                    "createdByName" to name,
                    "recordedAtMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                CashClosingRecord(
                    id = docRef.id,
                    warungId = WARUNG_ID,
                    allowedEmails = sanitizedAllowed,
                    dateKey = dateKey,
                    openingCash = openingCash,
                    cashInToday = cashInToday,
                    cashOutToday = cashOutToday,
                    expectedCash = expectedCash,
                    actualCash = actualCash,
                    difference = diff,
                    note = note.trim().take(200),
                    createdByUid = uid,
                    createdByEmail = email,
                    createdByName = name,
                    recordedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addDebtRecord(
        kind: DebtKind,
        personName: String,
        phone: String,
        totalAmount: Long,
        dueDateKey: String,
        note: String,
        moveCashNow: Boolean,
        wallet: PaymentMethod,
        allowedEmails: List<String>
    ): Result<Unit> {
        val docRef = db.collection("debts").document()
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            val cleanedName = personName.trim().take(80)
            require(cleanedName.isNotBlank()) { "Nama wajib diisi." }
            require(totalAmount in 1L..100_000_000_000L) { "Nominal harus lebih dari Rp 0." }
            val sanitizedAllowed = buildAllowedEmailList(allowedEmails, email)
            val now = System.currentTimeMillis()
            val disburseLabel = if (moveCashNow && kind == DebtKind.KASBON_KARYAWAN) wallet.label else ""

            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "allowedEmails" to sanitizedAllowed,
                    "kind" to kind.value,
                    "personName" to cleanedName,
                    "phone" to phone.trim().take(30),
                    "totalAmount" to totalAmount,
                    "paidAmount" to 0L,
                    "dueDateKey" to dueDateKey.trim(),
                    "note" to note.trim().take(200),
                    "settled" to false,
                    "disburseWallet" to disburseLabel,
                    "paymentsJson" to "[]",
                    "createdByUid" to uid,
                    "createdByEmail" to email,
                    "createdByName" to name,
                    "createdAtMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Saldo hanya berubah jika uang benar-benar keluar (misal kasbon karyawan dicairkan dari kas)
            if (moveCashNow && kind == DebtKind.KASBON_KARYAWAN) {
                addTransaction(
                    type = TransactionType.PENGELUARAN,
                    entryKind = EntryKind.KASBON_MUTASI,
                    amount = totalAmount,
                    category = "Kasbon Karyawan",
                    paymentMethod = wallet,
                    note = "Pencairan kasbon: $cleanedName${if (note.isNotBlank()) " - $note" else ""}".take(200),
                    dateKey = com.example.util.Formatters.todayDateKey(),
                    transactionAtMillis = now,
                    allowedEmails = sanitizedAllowed
                )
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordDebtPayment(
        debt: DebtRecord,
        paymentAmount: Long,
        paymentMethod: PaymentMethod,
        note: String,
        allowedEmails: List<String>
    ): Result<Unit> {
        val path = "debts/${debt.id}"
        return try {
            requireUserId()
            val name = currentDisplayName()
            val remaining = debt.remainingAmount
            require(paymentAmount in 1L..remaining) { "Nominal cicilan harus 1 s/d Rp $remaining." }

            val now = System.currentTimeMillis()
            val todayKey = com.example.util.Formatters.todayDateKey()
            val newPaid = debt.paidAmount + paymentAmount
            val isSettled = newPaid >= debt.totalAmount
            val newEntry = DebtPaymentEntry(
                id = UUID.randomUUID().toString().take(8),
                amount = paymentAmount,
                paymentMethod = paymentMethod.label,
                dateKey = todayKey,
                note = note.trim().take(120),
                recordedByName = name,
                recordedAtMillis = now
            )
            val updatedPayments = debt.parsePayments() + newEntry
            val encodedJson = DebtRecord.encodePayments(updatedPayments)

            db.collection("debts").document(debt.id)
                .update(
                    mapOf(
                        "paidAmount" to newPaid,
                        "settled" to isSettled,
                        "paymentsJson" to encodedJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            // Uang benar-benar berpindah saat cicilan/pelunasan diterima atau dibayar
            val cashType = when (debt.debtKind) {
                DebtKind.PIUTANG_PELANGGAN, DebtKind.KASBON_KARYAWAN -> TransactionType.PEMASUKAN
                DebtKind.UTANG_PEMASOK -> TransactionType.PENGELUARAN
            }
            val actionLabel = when (debt.debtKind) {
                DebtKind.PIUTANG_PELANGGAN -> "Bayar Piutang: ${debt.personName}"
                DebtKind.KASBON_KARYAWAN -> "Cicil Kasbon: ${debt.personName}"
                DebtKind.UTANG_PEMASOK -> "Bayar Utang: ${debt.personName}"
            }
            addTransaction(
                type = cashType,
                entryKind = EntryKind.KASBON_MUTASI,
                amount = paymentAmount,
                category = debt.debtKind.label,
                paymentMethod = paymentMethod,
                note = "$actionLabel${if (note.isNotBlank()) " ($note)" else ""}".take(200),
                dateKey = todayKey,
                transactionAtMillis = now,
                allowedEmails = allowedEmails
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDebtRecord(debtId: String): Result<Unit> {
        val path = "debts/$debtId"
        return try {
            requireUserId()
            require(debtId.isNotBlank()) { "ID tidak valid." }
            db.collection("debts").document(debtId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAllowedEmails(emails: List<String>): Result<Unit> {
        val configPath = "warung_config/$WARUNG_CONFIG_DOC_ID"
        return try {
            val uid = requireUserId()
            val callerEmail = requireVerifiedEmail()
            require(callerEmail == OWNER_EMAIL) { "Hanya pemilik utama yang dapat mengubah daftar email." }

            val cleaned = (listOf(OWNER_EMAIL) + emails.map { it.trim().lowercase() })
                .filter { it.isNotBlank() && it.contains("@") && it.length in 3..120 }
                .distinct()
                .take(MAX_ALLOWED_EMAILS)

            db.collection("warung_config").document(WARUNG_CONFIG_DOC_ID)
                .update(
                    mapOf(
                        "allowedEmails" to cleaned,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            listOf("transactions", "categories", "cash_closings", "debts").forEach { col ->
                val docs = db.collection(col)
                    .whereArrayContains("allowedEmails", OWNER_EMAIL)
                    .get()
                    .await()
                    .documents
                for (chunk in docs.chunked(400)) {
                    val batch = db.batch()
                    for (doc in chunk) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "allowedEmails" to cleaned,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, configPath)
            Result.failure(e)
        }
    }

    private suspend fun unwrapAndThrowFirestore(
        error: Throwable,
        uid: String,
        operation: OperationType,
        path: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    private fun buildAllowedEmailList(configEmails: List<String>, currentUserEmail: String): List<String> {
        return (listOf(OWNER_EMAIL) + configEmails.map { it.trim().lowercase() } + listOf(currentUserEmail))
            .filter { it.isNotBlank() }
            .distinct()
            .take(MAX_ALLOWED_EMAILS)
    }

    private fun validateTransactionFields(
        amount: Long,
        category: String,
        note: String,
        receiptPhotoBase64: String,
        dateKey: String,
        transactionAtMillis: Long
    ) {
        require(amount in 1L..100_000_000_000L) { "Nominal harus lebih dari Rp 0." }
        require(category.trim().length in 1..40) { "Kategori wajib diisi (maks 40 karakter)." }
        require(note.trim().length <= 200) { "Catatan maksimal 200 karakter." }
        require(receiptPhotoBase64.length <= 300_000) { "Ukuran foto nota terlalu besar." }
        require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateKey)) { "Format tanggal tidak valid." }
        require(transactionAtMillis > 0L) { "Waktu transaksi tidak valid." }
    }
}
