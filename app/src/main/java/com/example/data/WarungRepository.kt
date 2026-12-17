package com.example.data

import android.content.Context
import com.example.R
import com.example.model.OWNER_EMAIL
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.WARUNG_CONFIG_DOC_ID
import com.example.model.WARUNG_ID
import com.example.model.WarungCategories
import com.example.model.WarungConfig
import com.example.model.WarungTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class WarungRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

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
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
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
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTransaction(
        type: TransactionType,
        amount: Long,
        category: String,
        paymentMethod: PaymentMethod,
        note: String,
        dateKey: String,
        transactionAtMillis: Long,
        allowedEmails: List<String>
    ): Result<Unit> {
        var docPath = "transactions"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            validateTransactionFields(type, amount, category, paymentMethod, note, dateKey, transactionAtMillis)

            val sanitizedAllowed = buildAllowedEmailList(allowedEmails, email)
            val docRef = db.collection("transactions").document()
            docPath = docRef.path

            val payload = mapOf(
                "warungId" to WARUNG_ID,
                "allowedEmails" to sanitizedAllowed,
                "createdByUid" to uid,
                "createdByEmail" to email,
                "type" to type.value,
                "amount" to amount,
                "category" to category,
                "paymentMethod" to paymentMethod.label,
                "note" to note.trim().take(200),
                "dateKey" to dateKey,
                "transactionAtMillis" to transactionAtMillis,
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
        dateKey: String,
        transactionAtMillis: Long
    ): Result<Unit> {
        var docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            validateTransactionFields(type, amount, category, paymentMethod, note, dateKey, transactionAtMillis)

            val docRef = db.collection("transactions").document(transactionId)
            docPath = docRef.path

            docRef.update(
                mapOf(
                    "type" to type.value,
                    "amount" to amount,
                    "category" to category,
                    "paymentMethod" to paymentMethod.label,
                    "note" to note.trim().take(200),
                    "dateKey" to dateKey,
                    "transactionAtMillis" to transactionAtMillis,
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

    suspend fun deleteTransaction(transactionId: String): Result<Unit> {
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

    suspend fun updateAllowedEmails(emails: List<String>): Result<Unit> {
        val configPath = "warung_config/$WARUNG_CONFIG_DOC_ID"
        return try {
            val uid = requireUserId()
            val callerEmail = requireVerifiedEmail()
            require(callerEmail == OWNER_EMAIL) { "Hanya pemilik utama yang dapat mengubah daftar email." }

            val cleaned = (listOf(OWNER_EMAIL) + emails.map { it.trim().lowercase() })
                .filter { it.isNotBlank() && it.contains("@") && it.length in 3..120 }
                .distinct()
                .take(10)

            db.collection("warung_config").document(WARUNG_CONFIG_DOC_ID)
                .update(
                    mapOf(
                        "allowedEmails" to cleaned,
                        "updatedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            // Sinkronkan allowedEmails pada seluruh transaksi yang ada agar istri langsung melihat riwayat lama
            val existingDocs = db.collection("transactions")
                .whereArrayContains("allowedEmails", OWNER_EMAIL)
                .get()
                .await()
                .documents

            val chunks = existingDocs.chunked(400)
            for (chunk in chunks) {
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

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, configPath)
            Result.failure(e)
        }
    }

    private fun buildAllowedEmailList(configEmails: List<String>, currentUserEmail: String): List<String> {
        return (listOf(OWNER_EMAIL) + configEmails.map { it.trim().lowercase() } + listOf(currentUserEmail))
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)
    }

    private fun validateTransactionFields(
        type: TransactionType,
        amount: Long,
        category: String,
        paymentMethod: PaymentMethod,
        note: String,
        dateKey: String,
        transactionAtMillis: Long
    ) {
        require(amount in 1L..100_000_000_000L) { "Nominal harus lebih dari Rp 0." }
        require(category in WarungCategories.forType(type)) { "Kategori tidak valid untuk ${type.label}." }
        require(paymentMethod in PaymentMethod.entries) { "Metode pembayaran tidak valid." }
        require(note.trim().length <= 200) { "Catatan maksimal 200 karakter." }
        require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateKey)) { "Format tanggal tidak valid." }
        require(transactionAtMillis > 0L) { "Waktu transaksi tidak valid." }
    }
}
