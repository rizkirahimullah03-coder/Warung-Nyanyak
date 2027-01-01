package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.model.ALL_CABANG_ID
import com.example.model.AccountValidation
import com.example.model.ActiveUserDisplayName
import com.example.model.ActivityLogEntry
import com.example.model.DisplayNameValidationResult
import com.example.model.MAX_USER_DISPLAY_NAME_LENGTH
import com.example.model.Cabang
import com.example.model.CashClosingRecord
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DEFAULT_CABANG_NAME
import com.example.model.DailyDrawerModal
import com.example.model.DailySummaryRecord
import com.example.model.DebtKind
import com.example.model.DebtPaymentEntry
import com.example.model.DebtRecord
import com.example.model.DrawerFloatSetting
import com.example.model.DrawerMovement
import com.example.model.DrawerMovementKind
import com.example.model.EntryKind
import com.example.model.FIRST_CEO_EMAIL
import com.example.model.FeeInputMode
import com.example.model.InterBranchTransfer
import com.example.model.MakolPlatform
import com.example.model.NotificationKind
import com.example.model.NotificationPreferences
import com.example.model.NotificationTargetKind
import com.example.model.PaymentMethod
import com.example.model.MonthlySummaryRecord
import com.example.model.RebuildSummaryResult
import com.example.model.SECOND_CABANG_ID
import com.example.model.SECOND_CABANG_NAME
import com.example.model.SummaryDelta
import com.example.model.SummaryDeltaCalculator
import com.example.model.TransactionParsing
import com.example.model.TransactionType
import com.example.model.TransferItemKind
import com.example.model.UserRole
import com.example.model.WARUNG_ID
import com.example.model.WarungAttachment
import com.example.model.WarungCategories
import com.example.model.WarungCategory
import com.example.model.WarungNotification
import com.example.model.WarungTransaction
import com.example.model.WarungUser
import com.example.util.CompressedImageResult
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.abs

class WarungRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    internal val firestoreDb: FirebaseFirestore get() = db

    constructor(context: Context) : this(createOfflineReadyFirestore(context))

    companion object {
        const val TRANSACTIONS_PAGE_SIZE = 30L
        const val DEFAULT_RECENT_TX_LIMIT = 180L
        const val DEFAULT_STAF_TODAY_TX_LIMIT = 500L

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
        return ActiveUserDisplayName.resolve(user?.email, user?.displayName)
    }

    suspend fun ensureFirstCeoUserIfNeeded(): Result<Unit> {
        val docPath = "users/$FIRST_CEO_EMAIL"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            if (email != FIRST_CEO_EMAIL) return Result.success(Unit)

            val docRef = db.collection("users").document(FIRST_CEO_EMAIL)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val now = System.currentTimeMillis()
                docRef.set(
                    mapOf(
                        "email" to FIRST_CEO_EMAIL,
                        "role" to UserRole.CEO.value,
                        "displayName" to AccountValidation.sanitizeGoogleDisplayName(auth.currentUser?.displayName)
                            .ifBlank { FIRST_CEO_EMAIL.substringBefore("@") },
                        "active" to true,
                        "cabangIds" to emptyList<String>(),
                        "addedByEmail" to FIRST_CEO_EMAIL,
                        "hasSignedIn" to true,
                        "lastLoginAtMillis" to now,
                        "linkedUid" to requireUserId(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncSignInProfileIfNeeded(userDoc: WarungUser, googleDisplayName: String): Result<Unit> {
        val normalized = AccountValidation.normalizeEmail(userDoc.email)
        val path = "users/$normalized"
        return try {
            val uid = requireUserId()
            val callerEmail = requireVerifiedEmail()
            if (normalized.isBlank() || normalized != callerEmail || !userDoc.active) {
                return Result.success(Unit)
            }
            val needsSignInMark = !userDoc.hasSignedIn || userDoc.linkedUid != uid || userDoc.lastLoginAtMillis <= 0L
            val sanitizedGoogleName = AccountValidation.sanitizeGoogleDisplayName(googleDisplayName)
            val needsNameAutoFill = userDoc.displayName.isBlank() && sanitizedGoogleName.isNotBlank()
            if (!needsSignInMark && !needsNameAutoFill) return Result.success(Unit)

            val updates = mutableMapOf<String, Any>(
                "hasSignedIn" to true,
                "lastLoginAtMillis" to System.currentTimeMillis(),
                "linkedUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (needsNameAutoFill) {
                updates["displayName"] = sanitizedGoogleName
            }
            db.collection("users").document(normalized).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureDefaultCabangAndMigrateIfNeeded(actorRole: UserRole): Result<Unit> {
        if (actorRole != UserRole.CEO) return Result.success(Unit)
        return try {
            requireUserId()
            val c1Ref = db.collection("cabang").document(DEFAULT_CABANG_ID)
            val c2Ref = db.collection("cabang").document(SECOND_CABANG_ID)
            val c1Snap = c1Ref.get().await()
            if (!c1Snap.exists()) {
                c1Ref.set(
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "nama" to DEFAULT_CABANG_NAME,
                        "alamat" to "",
                        "telepon" to "",
                        "kepalaStruk" to "Warung Nyanyak - $DEFAULT_CABANG_NAME",
                        "aktif" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val c2Snap = c2Ref.get().await()
            if (!c2Snap.exists()) {
                c2Ref.set(
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "nama" to SECOND_CABANG_NAME,
                        "alamat" to "",
                        "telepon" to "",
                        "kepalaStruk" to "Warung Nyanyak - $SECOND_CABANG_NAME",
                        "aktif" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Salin modal laci lama ke dokumen cabang_1 bila belum ada
            val legacyDrawer = db.collection("warung_settings").document("drawer_float").get().await()
            val c1DrawerRef = db.collection("warung_settings").document("drawer_float_$DEFAULT_CABANG_ID")
            val c1Drawer = c1DrawerRef.get().await()
            if (legacyDrawer.exists() && !c1Drawer.exists()) {
                c1DrawerRef.set(
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "cabangId" to DEFAULT_CABANG_ID,
                        "initialAmount" to (legacyDrawer.getLong("initialAmount") ?: 0L),
                        "updatedByEmail" to (legacyDrawer.getString("updatedByEmail") ?: requireVerifiedEmail()),
                        "updatedByName" to (legacyDrawer.getString("updatedByName") ?: currentDisplayName()),
                        "updatedAtMillis" to (legacyDrawer.getLong("updatedAtMillis") ?: System.currentTimeMillis()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Backfill dokumen lama tanpa cabangId ke cabang_1 (best-effort & idempoten)
            val backfillCollections = listOf(
                "transactions",
                "sales_orders",
                "cash_closings",
                "debts",
                "drawer_movements",
                "notifications"
            )
            for (col in backfillCollections) {
                try {
                    val snap = db.collection(col).get().await()
                    val missing = snap.documents.filter { doc ->
                        doc.getString("cabangId").isNullOrBlank()
                    }
                    missing.chunked(200).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { doc ->
                            val updateMap = hashMapOf<String, Any>(
                                "cabangId" to DEFAULT_CABANG_ID,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (col == "notifications" || col == "sales_orders") {
                                updateMap["cabangName"] = DEFAULT_CABANG_NAME
                            }
                            batch.update(doc.reference, updateMap)
                        }
                        batch.commit().await()
                    }
                } catch (_: Exception) {
                    // Jangan gagalkan bootstrap jika sebagian koleksi tidak perlu di-backfill
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeCabangList(role: UserRole, assignedIds: List<String>): Flow<List<Cabang>> = flow {
        val uid = requireUserId()
        if (role == UserRole.CEO) {
            emitAll(
                db.collection("cabang")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            Cabang::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedWith(compareBy<Cabang> { it.id != DEFAULT_CABANG_ID }.thenBy { it.nama.lowercase() })
                    }
                    .catch { error ->
                        unwrapAndThrowFirestore(error, uid, OperationType.LIST, "cabang")
                    }
            )
        } else {
            val safeIds = assignedIds.filter { it.isNotBlank() }.distinct().ifEmpty { listOf(DEFAULT_CABANG_ID) }
            val docFlows = safeIds.map { cid ->
                db.collection("cabang").document(cid)
                    .snapshots()
                    .map { snap ->
                        if (!snap.exists()) null
                        else snap.toObject(
                            Cabang::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    .catch { emit(null) }
            }
            emitAll(
                combine(docFlows) { arr ->
                    arr.filterNotNull()
                        .sortedWith(compareBy<Cabang> { it.id != DEFAULT_CABANG_ID }.thenBy { it.nama.lowercase() })
                        .ifEmpty {
                            safeIds.map { cid ->
                                Cabang(
                                    id = cid,
                                    nama = when (cid) {
                                        DEFAULT_CABANG_ID -> DEFAULT_CABANG_NAME
                                        SECOND_CABANG_ID -> SECOND_CABANG_NAME
                                        else -> cid.replace('_', ' ').replaceFirstChar { it.uppercase() }
                                    },
                                    aktif = true
                                )
                            }
                        }
                }
            )
        }
    }

    suspend fun saveCabang(
        existingId: String?,
        nama: String,
        alamat: String,
        telepon: String,
        kepalaStruk: String,
        aktif: Boolean,
        actorRole: UserRole
    ): Result<Cabang> {
        var path = "cabang"
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO) { "Hanya CEO yang dapat mengelola cabang." }
            val cleanName = nama.trim().take(60)
            val cleanAlamat = alamat.trim().take(200)
            val cleanTelp = telepon.trim().take(40)
            val cleanHeader = kepalaStruk.trim().take(120).ifBlank { "Warung Nyanyak - $cleanName" }
            require(cleanName.isNotBlank()) { "Nama cabang wajib diisi." }

            val docRef = if (existingId.isNullOrBlank()) {
                val slug = cleanName.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .take(36)
                    .ifBlank { "cabang" }
                val candidate = db.collection("cabang").document(slug)
                val snap = candidate.get().await()
                if (!snap.exists()) candidate
                else db.collection("cabang").document("${slug}_${(System.currentTimeMillis() % 10000)}")
            } else {
                db.collection("cabang").document(existingId)
            }
            path = docRef.path

            val payload = hashMapOf<String, Any>(
                "warungId" to WARUNG_ID,
                "nama" to cleanName,
                "alamat" to cleanAlamat,
                "telepon" to cleanTelp,
                "kepalaStruk" to cleanHeader,
                "aktif" to aktif,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
                logActivity("KELOLA_CABANG", "Tambah cabang: $cleanName", actorRole, cabangId = docRef.id, cabangName = cleanName)
            } else {
                docRef.update(payload).await()
                logActivity(
                    "KELOLA_CABANG",
                    "Ubah cabang: $cleanName (${if (aktif) "Aktif" else "Nonaktif"})",
                    actorRole,
                    cabangId = docRef.id,
                    cabangName = cleanName
                )
            }
            Result.success(
                Cabang(
                    id = docRef.id,
                    warungId = WARUNG_ID,
                    nama = cleanName,
                    alamat = cleanAlamat,
                    telepon = cleanTelp,
                    kepalaStruk = cleanHeader,
                    aktif = aktif
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCabangIfEmpty(
        cabang: Cabang,
        actorRole: UserRole
    ): Result<Unit> {
        val path = "cabang/${cabang.id}"
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO) { "Hanya CEO yang dapat menghapus cabang." }
            require(cabang.id != DEFAULT_CABANG_ID) { "Cabang utama tidak dapat dihapus permanen." }
            require(!cabang.aktif) { "Nonaktifkan cabang terlebih dahulu sebelum menghapus." }

            val hasTx = !db.collection("transactions").whereEqualTo("cabangId", cabang.id).limit(1).get().await().isEmpty
            val hasOrders = !db.collection("sales_orders").whereEqualTo("cabangId", cabang.id).limit(1).get().await().isEmpty
            val hasClosings = !db.collection("cash_closings").whereEqualTo("cabangId", cabang.id).limit(1).get().await().isEmpty
            val hasDebts = !db.collection("debts").whereEqualTo("cabangId", cabang.id).limit(1).get().await().isEmpty
            require(!hasTx && !hasOrders && !hasClosings && !hasDebts) {
                "Cabang yang sudah memiliki transaksi tidak boleh dihapus permanen. Biarkan berstatus Nonaktif."
            }

            db.collection("cabang").document(cabang.id).delete().await()
            logActivity("KELOLA_CABANG", "Hapus cabang kosong: ${cabang.nama}", actorRole, cabangId = cabang.id, cabangName = cabang.nama)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureDefaultCategoriesAndPlatformsIfNeeded(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val catSnapshot = db.collection("categories").get().await()
            val existingNames = catSnapshot.documents.mapNotNull { it.getString("name")?.lowercase() }.toSet()

            val catBatch = db.batch()
            var catWrites = 0
            var order = 1
            WarungCategories.pemasukan.forEach { catName ->
                val idx = order++
                if (catName.lowercase() !in existingNames) {
                    val docId = "def_in_${catName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
                    catBatch.set(
                        db.collection("categories").document(docId),
                        mapOf(
                            "warungId" to WARUNG_ID,
                            "name" to catName,
                            "type" to TransactionType.PEMASUKAN.value,
                            "hidden" to false,
                            "sortOrder" to idx,
                            "createdByUid" to uid,
                            "createdByEmail" to email,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    catWrites++
                }
            }
            WarungCategories.pengeluaran.forEach { catName ->
                val idx = order++
                if (catName.lowercase() !in existingNames) {
                    val docId = "def_out_${catName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
                    catBatch.set(
                        db.collection("categories").document(docId),
                        mapOf(
                            "warungId" to WARUNG_ID,
                            "name" to catName,
                            "type" to TransactionType.PENGELUARAN.value,
                            "hidden" to false,
                            "sortOrder" to idx,
                            "createdByUid" to uid,
                            "createdByEmail" to email,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    catWrites++
                }
            }
            if (catWrites > 0) {
                catBatch.commit().await()
            }

            val platSnapshot = db.collection("platforms").limit(1).get().await()
            if (platSnapshot.isEmpty) {
                val platBatch = db.batch()
                WarungCategories.defaultPlatforms.forEach { platName ->
                    val docId = "def_plat_${platName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
                    platBatch.set(
                        db.collection("platforms").document(docId),
                        mapOf(
                            "warungId" to WARUNG_ID,
                            "name" to platName,
                            "hidden" to false,
                            "createdByUid" to uid,
                            "createdByEmail" to email,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                platBatch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "categories")
            Result.failure(e)
        }
    }

    fun observeCurrentUser(userEmail: String): Flow<WarungUser?> = flow {
        val uid = requireUserId()
        val normalized = userEmail.trim().lowercase()
        val path = "users/$normalized"
        emitAll(
            db.collection("users").document(normalized)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        WarungUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.GET, path)
                }
        )
    }

    fun observeAllUsers(): Flow<List<WarungUser>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WarungUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<WarungUser> {
                            when (it.userRole) {
                                UserRole.CEO -> 0
                                UserRole.OWNER -> 1
                                UserRole.STAF -> 2
                            }
                        }.thenBy { it.email }
                    )
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                }
        )
    }

    fun observePlatforms(): Flow<List<MakolPlatform>> = flow {
        val uid = requireUserId()
        val path = "platforms"
        emitAll(
            db.collection("platforms")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MakolPlatform::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                }
        )
    }

    fun observeCategories(): Flow<List<WarungCategory>> = flow {
        val uid = requireUserId()
        val path = "categories"
        emitAll(
            db.collection("categories")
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

    data class TransactionPage(
        val items: List<WarungTransaction>,
        val lastSnapshot: DocumentSnapshot?,
        val hasMore: Boolean
    )

    fun observeTransactions(
        role: UserRole,
        todayKey: String,
        cabangId: String = DEFAULT_CABANG_ID,
        limit: Long = DEFAULT_RECENT_TX_LIMIT
    ): Flow<List<WarungTransaction>> = flow {
        val uid = requireUserId()
        val path = "transactions"
        val baseCol = db.collection("transactions")
        val query = when {
            role == UserRole.STAF -> {
                baseCol
                    .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                    .whereEqualTo("dateKey", todayKey)
                    .whereEqualTo("deletedAtMillis", 0L)
                    .whereEqualTo("entryKind", EntryKind.OPERASIONAL.value)
                    .limit(maxOf(limit, DEFAULT_STAF_TODAY_TX_LIMIT))
            }
            cabangId != ALL_CABANG_ID -> {
                baseCol
                    .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                    .orderBy("transactionAtMillis", Query.Direction.DESCENDING)
                    .limit(limit.coerceAtLeast(30L))
            }
            else -> {
                baseCol
                    .orderBy("transactionAtMillis", Query.Direction.DESCENDING)
                    .limit(limit.coerceAtLeast(30L))
            }
        }

        emitAll(
            query
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc -> TransactionParsing.fromDocumentSnapshot(doc) }
                        .sortedWith(
                            compareByDescending<WarungTransaction> { it.dateKey }
                                .thenByDescending { it.transactionAtMillis }
                        )
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                }
        )
    }

    /**
     * Mengambil transaksi yang lebih lama atau sama dengan [beforeOrAtMillis] (khusus CEO/Owner)
     * agar saldo kumulatif Total Uang dan Per Dompet tidak terpotong batas 180 transaksi terbaru.
     * Base64 foto struk dikosongkan agar hemat memori untuk ribuan riwayat transaksi.
     */
    suspend fun fetchTransactionsOlderThan(
        role: UserRole,
        cabangId: String,
        beforeOrAtMillis: Long
    ): Result<List<WarungTransaction>> = try {
        requireUserId()
        if (role == UserRole.STAF || beforeOrAtMillis <= 0L) {
            return Result.success(emptyList())
        }
        val baseCol = db.collection("transactions")
        val query: Query = if (cabangId != ALL_CABANG_ID) {
            baseCol
                .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                .whereLessThanOrEqualTo("transactionAtMillis", beforeOrAtMillis)
                .orderBy("transactionAtMillis", Query.Direction.DESCENDING)
        } else {
            baseCol
                .whereLessThanOrEqualTo("transactionAtMillis", beforeOrAtMillis)
                .orderBy("transactionAtMillis", Query.Direction.DESCENDING)
        }
        val snap = query.get().await()
        val items = snap.documents.mapNotNull { doc ->
            TransactionParsing.fromDocumentSnapshot(doc)?.copy(receiptPhotoBase64 = "")
        }
        Result.success(items)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("WarungRepo", "Gagal memuat riwayat transaksi lama untuk saldo Total Uang", e)
        Result.failure(e)
    }

    /**
     * Ambil halaman transaksi secara bertahap (pagination 30 transaksi/halaman) untuk Riwayat.
     */
    suspend fun fetchTransactionsPage(
        role: UserRole,
        cabangId: String,
        todayKey: String,
        dateKeyFilter: String? = null,
        pageSize: Long = TRANSACTIONS_PAGE_SIZE,
        lastSnapshot: DocumentSnapshot? = null
    ): Result<TransactionPage> = try {
        requireUserId()
        val baseCol = db.collection("transactions")
        var query: Query = when {
            role == UserRole.STAF -> baseCol
                .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                .whereEqualTo("dateKey", todayKey)
                .whereEqualTo("deletedAtMillis", 0L)
                .whereEqualTo("entryKind", EntryKind.OPERASIONAL.value)
            cabangId != ALL_CABANG_ID && !dateKeyFilter.isNullOrBlank() -> baseCol
                .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                .whereEqualTo("dateKey", dateKeyFilter)
                .orderBy("transactionAtMillis", Query.Direction.DESCENDING)
            cabangId != ALL_CABANG_ID -> baseCol
                .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                .orderBy("transactionAtMillis", Query.Direction.DESCENDING)
            !dateKeyFilter.isNullOrBlank() -> baseCol
                .whereEqualTo("dateKey", dateKeyFilter)
                .orderBy("transactionAtMillis", Query.Direction.DESCENDING)
            else -> baseCol.orderBy("transactionAtMillis", Query.Direction.DESCENDING)
        }
        if (lastSnapshot != null) {
            query = query.startAfter(lastSnapshot)
        }
        val snap = query.limit(pageSize + 1L).get().await()
        val docs = snap.documents
        val hasMore = docs.size > pageSize
        val pageDocs = if (hasMore) docs.take(pageSize.toInt()) else docs
        val items = pageDocs.mapNotNull { doc ->
            TransactionParsing.fromDocumentSnapshot(doc)
        }.sortedWith(
            compareByDescending<WarungTransaction> { it.dateKey }
                .thenByDescending { it.transactionAtMillis }
        )
        Result.success(TransactionPage(items = items, lastSnapshot = pageDocs.lastOrNull(), hasMore = hasMore))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Pantau 1 dokumen `ringkasan_harian` (O(1)) untuk kartu Beranda.
     */
    fun observeDailySummary(
        role: UserRole,
        cabangId: String,
        dateKey: String
    ): Flow<DailySummaryRecord?> = flow {
        val uid = requireUserId()
        if (cabangId == ALL_CABANG_ID) {
            if (role == UserRole.STAF) {
                emit(null)
                return@flow
            }
            emitAll(
                db.collection("ringkasan_harian")
                    .whereEqualTo("dateKey", dateKey)
                    .snapshots()
                    .map { snap ->
                        val records = snap.documents.mapNotNull { DailySummaryRecord.fromSnapshot(it) }
                        if (records.isEmpty()) null else SummaryDeltaCalculator.mergeDailySummaries(records, dateKey)
                    }
                    .catch { error ->
                        Log.w("WarungRepo", "Gagal memuat ringkasan harian semua cabang ($dateKey)", error)
                        unwrapAndThrowFirestore(error, uid, OperationType.LIST, "ringkasan_harian")
                    }
            )
            return@flow
        }
        val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        val docId = DailySummaryRecord.docId(safeCabang, dateKey)
        emitAll(
            db.collection("ringkasan_harian")
                .document(docId)
                .snapshots()
                .map { snap ->
                    DailySummaryRecord.fromSnapshot(snap)
                }
                .catch { error ->
                    Log.w("WarungRepo", "Gagal memuat ringkasan harian ($docId)", error)
                    unwrapAndThrowFirestore(error, uid, OperationType.GET, "ringkasan_harian/$docId")
                }
        )
    }

    /**
     * Pantau ringkasan harian beberapa hari terakhir (maks 31 dokumen kecil) untuk geser hari Beranda.
     */
    fun observeRecentDailySummaries(
        role: UserRole,
        cabangId: String,
        startDateKey: String
    ): Flow<Map<String, DailySummaryRecord>> = flow {
        requireUserId()
        if (role == UserRole.STAF) {
            emit(emptyMap())
            return@flow
        }
        val query = if (cabangId == ALL_CABANG_ID) {
            db.collection("ringkasan_harian")
                .whereGreaterThanOrEqualTo("dateKey", startDateKey)
                .limit(120L)
        } else {
            db.collection("ringkasan_harian")
                .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                .whereGreaterThanOrEqualTo("dateKey", startDateKey)
                .limit(60L)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    val records = snap.documents.mapNotNull { DailySummaryRecord.fromSnapshot(it) }
                    if (cabangId == ALL_CABANG_ID) {
                        records.groupBy { it.dateKey }.mapValues { (dk, list) ->
                            SummaryDeltaCalculator.mergeDailySummaries(list, dk)
                        }
                    } else {
                        records.associateBy { it.dateKey }
                    }
                }
                .catch { error ->
                    Log.w("WarungRepo", "Gagal memuat riwayat ringkasan harian", error)
                    emit(emptyMap())
                }
        )
    }

    /**
     * Pantau 1 dokumen `ringkasan_bulanan` (O(1)) untuk halaman Laporan CEO/Owner.
     */
    fun observeMonthlySummary(
        role: UserRole,
        cabangId: String,
        monthKey: String
    ): Flow<MonthlySummaryRecord?> = flow {
        requireUserId()
        if (role == UserRole.STAF) {
            emit(null)
            return@flow
        }
        if (cabangId == ALL_CABANG_ID) {
            emitAll(
                db.collection("ringkasan_bulanan")
                    .whereEqualTo("monthKey", monthKey)
                    .snapshots()
                    .map { snap ->
                        val items = snap.toObjects(
                            MonthlySummaryRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        if (items.isEmpty()) null else items.reduce { a, b ->
                            a.copy(
                                cabangId = ALL_CABANG_ID,
                                masukTunai = a.masukTunai + b.masukTunai,
                                keluarTunai = a.keluarTunai + b.keluarTunai,
                                masukQris = a.masukQris + b.masukQris,
                                keluarQris = a.keluarQris + b.keluarQris,
                                masukTransfer = a.masukTransfer + b.masukTransfer,
                                keluarTransfer = a.keluarTransfer + b.keluarTransfer,
                                masukPlatform = a.masukPlatform + b.masukPlatform,
                                keluarPlatform = a.keluarPlatform + b.keluarPlatform,
                                totalMasuk = a.totalMasuk + b.totalMasuk,
                                totalKeluar = a.totalKeluar + b.totalKeluar,
                                laba = a.laba + b.laba,
                                txCount = a.txCount + b.txCount
                            )
                        }
                    }
                    .catch { emit(null) }
            )
            return@flow
        }
        val docId = MonthlySummaryRecord.docId(cabangId, monthKey)
        emitAll(
            db.collection("ringkasan_bulanan")
                .document(docId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        MonthlySummaryRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { emit(null) }
        )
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
            val dailyRef = db.collection("ringkasan_harian").document(dailyId)
            dailyRef.set(delta.toDailyFirestoreUpdates(safeCabang, dateKey, now), SetOptions.merge())
                .addOnFailureListener { err ->
                    Log.w("WarungRepo", "Gagal memperbarui ringkasan_harian/$dailyId", err)
                }
            val monthlyId = MonthlySummaryRecord.docId(safeCabang, monthKey)
            val monthlyRef = db.collection("ringkasan_bulanan").document(monthlyId)
            monthlyRef.set(delta.toMonthlyFirestoreUpdates(safeCabang, monthKey, now), SetOptions.merge())
                .addOnFailureListener { err ->
                    Log.w("WarungRepo", "Gagal memperbarui ringkasan_bulanan/$monthlyId", err)
                }
        } catch (err: Exception) {
            Log.w("WarungRepo", "Gagal menyiapkan pembaruan ringkasan ($safeCabang/$dateKey)", err)
        }
    }

    /**
     * Sinkronkan dokumen `ringkasan_harian` untuk satu cabang & tanggal bila belum ada
     * atau tidak cocok dengan transaksi aktif hari itu.
     */
    suspend fun syncDailySummaryFromTransactions(
        cabangId: String,
        dateKey: String,
        transactions: List<WarungTransaction>
    ): Result<DailySummaryRecord> = try {
        requireUserId()
        val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        val record = SummaryDeltaCalculator.aggregateDay(safeCabang, dateKey, transactions)
        val now = System.currentTimeMillis()
        db.collection("ringkasan_harian")
            .document(DailySummaryRecord.docId(safeCabang, dateKey))
            .set(record.toFirestoreMap(now))
            .await()
        Result.success(record)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("WarungRepo", "Gagal menyinkronkan ringkasan_harian ($cabangId/$dateKey)", e)
        Result.failure(e)
    }

    /**
     * Hitung ulang seluruh `ringkasan_harian` dan `ringkasan_bulanan` dari semua transaksi (khusus CEO).
     */
    suspend fun rebuildAllSummaries(actorRole: UserRole): Result<RebuildSummaryResult> = try {
        requireUserId()
        require(actorRole == UserRole.CEO) {
            "Hanya CEO yang dapat menghitung ulang seluruh ringkasan."
        }
        val txSnap = db.collection("transactions").get().await()
        val allTx = txSnap.documents.mapNotNull { TransactionParsing.fromDocumentSnapshot(it) }
        val (dailyRecords, monthlyRecords) = SummaryDeltaCalculator.rebuildAll(allTx)
        val dailyIds = dailyRecords.map { it.id }.toSet()
        val monthlyIds = monthlyRecords.map { it.id }.toSet()
        val now = System.currentTimeMillis()

        // Tulis ulang seluruh dokumen ringkasan harian dalam batch <= 400 operasi
        dailyRecords.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { rec ->
                batch.set(db.collection("ringkasan_harian").document(rec.id), rec.toFirestoreMap(now))
            }
            batch.commit().await()
        }

        // Tulis ulang seluruh dokumen ringkasan bulanan dalam batch <= 400 operasi
        monthlyRecords.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { rec ->
                batch.set(db.collection("ringkasan_bulanan").document(rec.id), rec.toFirestoreMap(now))
            }
            batch.commit().await()
        }

        // Hapus dokumen ringkasan lama yang sudah tidak punya transaksi aktif
        val existingDaily = db.collection("ringkasan_harian").get().await()
        existingDaily.documents.filter { it.id !in dailyIds }.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
        val existingMonthly = db.collection("ringkasan_bulanan").get().await()
        existingMonthly.documents.filter { it.id !in monthlyIds }.chunked(350).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        logActivity(
            action = "HITUNG_ULANG_RINGKASAN",
            detail = "Hitung ulang ${allTx.size} transaksi → ${dailyRecords.size} harian, ${monthlyRecords.size} bulanan",
            actorRole = actorRole
        )
        Result.success(
            RebuildSummaryResult(
                transactionCount = allTx.size,
                dailyCount = dailyRecords.size,
                monthlyCount = monthlyRecords.size
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("WarungRepo", "Gagal menghitung ulang ringkasan", e)
        Result.failure(e)
    }

    fun observeCashClosings(
        role: UserRole,
        todayKey: String,
        cabangId: String = DEFAULT_CABANG_ID
    ): Flow<List<CashClosingRecord>> = flow {
        val uid = requireUserId()
        val path = "cash_closings"
        val baseCol = db.collection("cash_closings")
        val query = when {
            role == UserRole.STAF -> {
                baseCol
                    .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                    .whereEqualTo("dateKey", todayKey)
            }
            cabangId != ALL_CABANG_ID -> {
                baseCol.whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
            }
            else -> baseCol
        }

        emitAll(
            query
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

    fun observeDebts(cabangId: String = DEFAULT_CABANG_ID): Flow<List<DebtRecord>> = flow {
        val uid = requireUserId()
        val path = "debts"
        val query = if (cabangId != ALL_CABANG_ID) {
            db.collection("debts").whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
        } else {
            db.collection("debts")
        }
        emitAll(
            query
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

    fun observeActivityLogs(cabangId: String = ALL_CABANG_ID): Flow<List<ActivityLogEntry>> = flow {
        val uid = requireUserId()
        val path = "activity_logs"
        val query = if (cabangId != ALL_CABANG_ID && cabangId.isNotBlank()) {
            db.collection("activity_logs").whereEqualTo("cabangId", cabangId)
        } else {
            db.collection("activity_logs")
        }
        emitAll(
            query
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ActivityLogEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.timestampMillis }.take(200)
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                }
        )
    }

    fun observeNotifications(
        role: UserRole,
        cabangId: String = ALL_CABANG_ID
    ): Flow<List<WarungNotification>> {
        return flow {
            val uid = requireUserId()
            val path = "notifications"
            val query = when {
                role == UserRole.STAF -> {
                    db.collection("notifications")
                        .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                        .whereEqualTo("kind", NotificationKind.SCHEDULED_ORDER_REMINDER.name)
                }
                role == UserRole.OWNER || (cabangId != ALL_CABANG_ID && cabangId.isNotBlank()) -> {
                    db.collection("notifications")
                        .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                }
                else -> db.collection("notifications")
            }
            emitAll(
                query
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            WarungNotification::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAtMillis }.take(120)
                    }
                    .catch { error ->
                        unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                    }
            )
        }
    }

    fun observeNotificationPrefs(): Flow<NotificationPreferences> = flow {
        val uid = requireUserId()
        val email = requireVerifiedEmail()
        val path = "notification_prefs/$email"
        emitAll(
            db.collection("notification_prefs").document(email)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        NotificationPreferences(id = email, email = email)
                    } else {
                        snapshot.toObject(
                            NotificationPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: NotificationPreferences(id = email, email = email)
                    }
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.GET, path)
                }
        )
    }

    suspend fun saveNotificationPrefs(prefs: NotificationPreferences): Result<Unit> {
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val now = System.currentTimeMillis()
            db.collection("notification_prefs").document(email).set(
                mapOf(
                    "email" to email,
                    "enableNewTx" to prefs.enableNewTx,
                    "enableEditDeleteTx" to prefs.enableEditDeleteTx,
                    "enableDebtDue" to prefs.enableDebtDue,
                    "enableCashClosingDiff" to prefs.enableCashClosingDiff,
                    "enableScheduledOrder" to prefs.enableScheduledOrder,
                    "showNominalInNotification" to prefs.showNominalInNotification,
                    "dndEnabled" to prefs.dndEnabled,
                    "dndStart" to prefs.dndStart,
                    "dndEnd" to prefs.dndEnd,
                    "soundEnabled" to prefs.soundEnabled,
                    "updatedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "notification_prefs")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        if (notificationId.isBlank()) return Result.success(Unit)
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            db.collection("notifications").document(notificationId)
                .update(
                    mapOf(
                        "readByEmails" to FieldValue.arrayUnion(email),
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

    suspend fun markAllNotificationsRead(notificationIds: List<String>): Result<Unit> {
        if (notificationIds.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val batch = db.batch()
            notificationIds.take(400).forEach { id ->
                if (id.isNotBlank()) {
                    val ref = db.collection("notifications").document(id)
                    batch.update(
                        ref,
                        mapOf(
                            "readByEmails" to FieldValue.arrayUnion(email),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications")
            Result.failure(e)
        }
    }

    suspend fun upsertFcmToken(
        token: String,
        role: UserRole,
        cabangId: String = DEFAULT_CABANG_ID
    ) {
        if (token.length < 10) return
        try {
            val user = auth.currentUser ?: return
            val email = requireVerifiedEmail()
            val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
            val deviceName = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim().take(80)
            val safeId = "${email}_${token.take(24)}".replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)
            db.collection("fcm_tokens").document(safeId).set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "userId" to user.uid,
                    "token" to token,
                    "email" to email,
                    "role" to role.value,
                    "cabangId" to safeCabang,
                    "deviceName" to deviceName,
                    "platform" to "android",
                    "updatedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Token FCM registrasi bersifat best-effort
        }
    }

    suspend fun deleteFcmToken(token: String) {
        if (token.isBlank()) return
        try {
            if (auth.currentUser == null) return
            val email = requireVerifiedEmail()
            val safeId = "${email}_${token.take(24)}".replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)
            db.collection("fcm_tokens").document(safeId).delete().await()
        } catch (_: Exception) {
            // Abaikan jika sudah terhapus
        }
    }

    suspend fun syncDueDebtNotifications(debts: List<DebtRecord>, actorRole: UserRole) {
        if (actorRole != UserRole.CEO && actorRole != UserRole.OWNER) return
        try {
            if (auth.currentUser == null) return
            val todayKey = Formatters.todayDateKey()
            val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
            val dueDebts = debts.filter {
                !it.settled &&
                    it.remainingAmount > 0L &&
                    dateRegex.matches(it.dueDateKey) &&
                    it.dueDateKey <= todayKey
            }
            for (debt in dueDebts) {
                val safeDebtId = debt.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64)
                val docId = "due_${safeDebtId}_${todayKey}"
                val ref = db.collection("notifications").document(docId)
                val snap = ref.get().await()
                if (!snap.exists()) {
                    emitNotification(
                        docId = docId,
                        kind = NotificationKind.DEBT_DUE,
                        title = "Kasbon Jatuh Tempo",
                        prefixText = "${debt.debtKind.label} ${debt.personName} sisa",
                        amount = debt.remainingAmount,
                        suffixText = "(Tempo ${Formatters.formatDateIndonesian(debt.dueDateKey)})",
                        targetKind = NotificationTargetKind.DEBT,
                        targetId = debt.id,
                        actorRole = actorRole,
                        cabangId = debt.effectiveCabangId,
                        cabangName = ""
                    )
                }
            }
        } catch (_: Exception) {
            // Sinkronisasi pengingat kasbon non-blocking
        }
    }

    internal suspend fun emitNotificationPublic(
        kind: NotificationKind,
        title: String,
        prefixText: String,
        amount: Long,
        suffixText: String,
        targetKind: NotificationTargetKind,
        targetId: String,
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ) {
        emitNotification(
            docId = null,
            kind = kind,
            title = title,
            prefixText = prefixText,
            amount = amount,
            suffixText = suffixText,
            targetKind = targetKind,
            targetId = targetId,
            actorRole = actorRole,
            cabangId = cabangId,
            cabangName = cabangName
        )
    }

    private suspend fun emitNotification(
        docId: String? = null,
        kind: NotificationKind,
        title: String,
        prefixText: String,
        amount: Long,
        suffixText: String,
        targetKind: NotificationTargetKind,
        targetId: String,
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ) {
        try {
            if (auth.currentUser == null) return
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            val now = System.currentTimeMillis()
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            val safeCabangName = cabangName.trim().take(60)
            val rawPrefix = prefixText.trim()
            val finalPrefix = if (safeCabangName.isNotBlank() && !rawPrefix.startsWith(safeCabangName)) {
                "$safeCabangName • $rawPrefix".take(120)
            } else {
                rawPrefix.take(120)
            }
            val ref = if (docId.isNullOrBlank()) {
                db.collection("notifications").document()
            } else {
                db.collection("notifications").document(docId)
            }
            ref.set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to safeCabangId,
                    "cabangName" to safeCabangName,
                    "kind" to kind.value,
                    "title" to title.trim().take(80),
                    "prefixText" to finalPrefix,
                    "amount" to amount.coerceIn(0L, 100_000_000_000L),
                    "suffixText" to suffixText.trim().take(160),
                    "targetKind" to targetKind.value,
                    "targetId" to targetId.trim().take(128),
                    "actorEmail" to email,
                    "actorName" to name,
                    "actorRole" to actorRole.value,
                    "readByEmails" to emptyList<String>(),
                    "createdAtMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Pembuatan notifikasi non-blocking agar pencatatan kas utama tetap mulus
        }
    }

    suspend fun uploadLampiran(
        image: CompressedImageResult,
        parentKind: String,
        category: String,
        dateKey: String,
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID
    ): Result<String> {
        var docPath = "lampiran"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            require(image.base64.isNotBlank()) { "Data foto tidak valid." }
            require(image.jpegByteSize in 1..409_600) { "Ukuran foto melebihi batas 400 KB." }
            require(image.base64.length <= 560_000) { "Ukuran data lampiran melebihi batas 700 KB." }
            val safeKind = if (parentKind == "ORDER") "ORDER" else "TRANSACTION"
            val effectiveDateKey = if (actorRole == UserRole.STAF) Formatters.todayDateKey() else dateKey
            val safeWidth = image.width.coerceIn(1, 1280)
            val safeHeight = image.height.coerceIn(1, 1280)
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            val now = System.currentTimeMillis()
            val docRef = db.collection("lampiran").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to safeCabangId,
                    "parentKind" to safeKind,
                    "category" to category.trim().take(40),
                    "mimeType" to "image/jpeg",
                    "dataBase64" to image.base64,
                    "byteSize" to image.jpegByteSize,
                    "width" to safeWidth,
                    "height" to safeHeight,
                    "dateKey" to effectiveDateKey,
                    "createdByUid" to uid,
                    "createdByEmail" to email,
                    "createdByName" to displayName,
                    "createdAtMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchLampiranById(
        lampiranId: String,
        actorRole: UserRole
    ): Result<WarungAttachment> {
        val docPath = "lampiran/$lampiranId"
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat melihat lampiran."
            }
            require(lampiranId.isNotBlank()) { "ID lampiran tidak valid." }
            val snap = db.collection("lampiran").document(lampiranId).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Lampiran tidak ditemukan atau sudah dihapus."))
            }
            val att = snap.toObject(
                WarungAttachment::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Format lampiran tidak valid."))
            Result.success(att)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLampiranDoc(
        lampiranId: String,
        actorRole: UserRole
    ): Result<Unit> {
        val docPath = "lampiran/$lampiranId"
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat menghapus lampiran."
            }
            require(lampiranId.isNotBlank()) { "ID lampiran tidak valid." }
            db.collection("lampiran").document(lampiranId).delete().await()
            logActivity("HAPUS_LAMPIRAN", "Hapus bukti lampiran ($lampiranId)", actorRole)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unlinkLampiranFromTransaction(
        transactionId: String,
        lampiranId: String?,
        removeLegacyReceipt: Boolean,
        actorRole: UserRole
    ): Result<Unit> {
        val docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat menghapus lampiran transaksi."
            }
            val updates = hashMapOf<String, Any>(
                "updatedByEmail" to requireVerifiedEmail(),
                "updatedByName" to currentDisplayName(),
                "updatedAtMillis" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!lampiranId.isNullOrBlank()) {
                updates["lampiranIds"] = FieldValue.arrayRemove(lampiranId)
            }
            if (removeLegacyReceipt) {
                updates["receiptPhotoBase64"] = ""
            }
            db.collection("transactions").document(transactionId).update(updates).await()
            if (!lampiranId.isNullOrBlank()) {
                deleteLampiranDoc(lampiranId, actorRole)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unlinkLampiranFromOrder(
        orderId: String,
        remainingLampiranIds: List<String>,
        lampiranIdToDelete: String,
        actorRole: UserRole
    ): Result<Unit> {
        val docPath = "sales_orders/$orderId"
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat menghapus lampiran pesanan."
            }
            val encoded = com.example.model.SalesOrder.encodeStringList(remainingLampiranIds.take(3))
            db.collection("sales_orders").document(orderId).update(
                mapOf(
                    "lampiranIdsJson" to encoded,
                    "updatedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (lampiranIdToDelete.isNotBlank()) {
                deleteLampiranDoc(lampiranIdToDelete, actorRole)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logActivity(
        action: String,
        detail: String,
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ) {
        try {
            if (auth.currentUser == null) return
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            val now = System.currentTimeMillis()
            db.collection("activity_logs").document().set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to cabangId.ifBlank { DEFAULT_CABANG_ID },
                    "cabangName" to cabangName.trim().take(60),
                    "action" to action.trim().take(50),
                    "detail" to detail.trim().take(300),
                    "actorEmail" to email,
                    "actorName" to name,
                    "actorRole" to actorRole.value,
                    "timestampMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Log aktivitas bersifat audit non-blocking
        }
    }

    suspend fun addUsersBatch(
        rawEmails: String,
        optionalDisplayName: String,
        role: UserRole,
        actorRole: UserRole,
        cabangIds: List<String> = listOf(DEFAULT_CABANG_ID)
    ): Result<List<String>> {
        val path = "users"
        return try {
            requireUserId()
            val callerEmail = requireVerifiedEmail()
            require(actorRole == UserRole.CEO) { "Hanya CEO yang dapat menambahkan akun." }

            val existingSnap = db.collection("users").get().await()
            val existingEmails = existingSnap.documents.map { it.id }
            val validation = AccountValidation.parseAndValidateEmails(rawEmails, existingEmails)
            val err = validation.firstErrorMessage()
            if (err != null) {
                throw IllegalArgumentException(err)
            }

            val cleanCabangIds = when (role) {
                UserRole.CEO -> emptyList()
                UserRole.STAF -> listOf(cabangIds.firstOrNull { it.isNotBlank() } ?: DEFAULT_CABANG_ID)
                UserRole.OWNER -> cabangIds.filter { it.isNotBlank() }.distinct().ifEmpty { listOf(DEFAULT_CABANG_ID) }
            }
            val cleanedName = if (validation.validEmails.size == 1) {
                optionalDisplayName.trim().take(MAX_USER_DISPLAY_NAME_LENGTH)
            } else {
                ""
            }
            if (cleanedName.length > MAX_USER_DISPLAY_NAME_LENGTH) {
                throw IllegalArgumentException("Nama tampilan maksimal $MAX_USER_DISPLAY_NAME_LENGTH karakter.")
            }

            val batch = db.batch()
            for (email in validation.validEmails) {
                val docRef = db.collection("users").document(email)
                batch.set(
                    docRef,
                    mapOf(
                        "email" to email,
                        "role" to role.value,
                        "displayName" to cleanedName,
                        "active" to true,
                        "cabangIds" to cleanCabangIds,
                        "addedByEmail" to callerEmail,
                        "hasSignedIn" to false,
                        "lastLoginAtMillis" to 0L,
                        "linkedUid" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            val branchLabel = if (cleanCabangIds.isEmpty()) "Semua Cabang" else cleanCabangIds.joinToString()
            val emailSummary = validation.validEmails.joinToString(", ")
            logActivity(
                "KELOLA_AKUN",
                "Tambah ${validation.validEmails.size} akun ($emailSummary) sebagai ${role.label} • Cabang: $branchLabel",
                actorRole
            )
            Result.success(validation.validEmails)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserRole(
        targetEmail: String,
        displayName: String,
        role: UserRole,
        active: Boolean = true,
        actorRole: UserRole,
        cabangIds: List<String> = listOf(DEFAULT_CABANG_ID)
    ): Result<Unit> {
        val cleanedEmail = AccountValidation.normalizeEmail(targetEmail)
        val path = "users/$cleanedEmail"
        return try {
            requireUserId()
            val callerEmail = requireVerifiedEmail()
            require(actorRole == UserRole.CEO) { "Hanya CEO yang dapat mengelola akun." }
            require(AccountValidation.isValidEmailFormat(cleanedEmail)) {
                "Format email Google tidak valid."
            }
            if (cleanedEmail == FIRST_CEO_EMAIL && (role != UserRole.CEO || !active)) {
                throw IllegalArgumentException("CEO utama tidak dapat diturunkan atau dinonaktifkan.")
            }
            val cleanCabangIds = when (role) {
                UserRole.CEO -> emptyList()
                UserRole.STAF -> listOf(cabangIds.firstOrNull { it.isNotBlank() } ?: DEFAULT_CABANG_ID)
                UserRole.OWNER -> cabangIds.filter { it.isNotBlank() }.distinct().ifEmpty { listOf(DEFAULT_CABANG_ID) }
            }

            val docRef = db.collection("users").document(cleanedEmail)
            val snap = docRef.get().await()

            if (snap.exists()) {
                val nameValidation = AccountValidation.validateDisplayName(displayName)
                val cleanName = when (nameValidation) {
                    is DisplayNameValidationResult.Valid -> nameValidation.cleaned
                    is DisplayNameValidationResult.Invalid -> throw IllegalArgumentException(nameValidation.message)
                }
                val existingUser = snap.toObject(WarungUser::class.java)
                val oldRole = existingUser?.userRole ?: UserRole.STAF
                val oldActive = existingUser?.active ?: true
                val oldName = existingUser?.effectiveDisplayName ?: cleanedEmail.substringBefore("@")

                if (oldRole == UserRole.CEO && oldActive && (role != UserRole.CEO || !active)) {
                    val allUsers = db.collection("users").get().await().toObjects(WarungUser::class.java)
                    if (AccountValidation.countActiveCeos(allUsers) <= 1) {
                        throw IllegalArgumentException("CEO terakhir tidak dapat diturunkan atau dinonaktifkan.")
                    }
                }

                docRef.update(
                    mapOf(
                        "role" to role.value,
                        "displayName" to cleanName,
                        "active" to active,
                        "cabangIds" to cleanCabangIds,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                val rawOldName = existingUser?.displayName?.trim().orEmpty()
                if (rawOldName != cleanName) {
                    logActivity(
                        "EDIT_NAMA_AKUN",
                        "Ubah nama $cleanedEmail: \"${oldName}\" -> \"$cleanName\"",
                        actorRole
                    )
                }
                if (oldRole != role || oldActive != active) {
                    logActivity(
                        "KELOLA_AKUN",
                        "Ubah akun $cleanedEmail ($cleanName): ${role.label} (${if (active) "Aktif" else "Nonaktif"}) • Cabang: ${if (cleanCabangIds.isEmpty()) "Semua" else cleanCabangIds.joinToString()}",
                        actorRole
                    )
                } else if (rawOldName == cleanName) {
                    logActivity(
                        "KELOLA_AKUN",
                        "Perbarui cabang $cleanedEmail ($cleanName): ${if (cleanCabangIds.isEmpty()) "Semua" else cleanCabangIds.joinToString()}",
                        actorRole
                    )
                }
            } else {
                val cleanName = displayName.trim().take(MAX_USER_DISPLAY_NAME_LENGTH)
                docRef.set(
                    mapOf(
                        "email" to cleanedEmail,
                        "role" to role.value,
                        "displayName" to cleanName,
                        "active" to active,
                        "cabangIds" to cleanCabangIds,
                        "addedByEmail" to callerEmail,
                        "hasSignedIn" to false,
                        "lastLoginAtMillis" to 0L,
                        "linkedUid" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logActivity(
                    "KELOLA_AKUN",
                    "Daftarkan $cleanedEmail sebagai ${role.label} • Cabang: ${if (cleanCabangIds.isEmpty()) "Semua" else cleanCabangIds.joinToString()}",
                    actorRole
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeUser(targetEmail: String, actorRole: UserRole): Result<Unit> {
        val cleaned = AccountValidation.normalizeEmail(targetEmail)
        val path = "users/$cleaned"
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO) { "Hanya CEO yang dapat menghapus akun." }
            require(cleaned != FIRST_CEO_EMAIL) { "Akun CEO utama tidak bisa dihapus." }

            val allUsers = db.collection("users").get().await().toObjects(WarungUser::class.java)
            val target = allUsers.firstOrNull { AccountValidation.normalizeEmail(it.email) == cleaned }
            if (target != null && !AccountValidation.canDeleteUser(target, allUsers)) {
                throw IllegalArgumentException("Satu-satunya CEO terakhir tidak dapat dihapus.")
            }

            db.collection("users").document(cleaned).delete().await()
            logActivity("KELOLA_AKUN", "Hapus akses akun $cleaned (${target?.effectiveDisplayName ?: cleaned})", actorRole)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addPlatform(name: String, actorRole: UserRole): Result<String> {
        val cleaned = name.trim().take(40)
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            require(cleaned.isNotBlank()) { "Nama platform tidak boleh kosong." }
            db.collection("platforms").document().set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "name" to cleaned,
                    "hidden" to false,
                    "createdByUid" to uid,
                    "createdByEmail" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logActivity("KELOLA_PLATFORM", "Tambah platform Makol: $cleaned", actorRole)
            Result.success(cleaned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "platforms")
            Result.failure(e)
        }
    }

    suspend fun updatePlatform(platformId: String, newName: String, hidden: Boolean, actorRole: UserRole): Result<Unit> {
        val cleaned = newName.trim().take(40)
        val path = "platforms/$platformId"
        return try {
            requireUserId()
            require(platformId.isNotBlank() && cleaned.isNotBlank()) { "Platform tidak valid." }
            db.collection("platforms").document(platformId)
                .update(
                    mapOf(
                        "name" to cleaned,
                        "hidden" to hidden,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            logActivity("KELOLA_PLATFORM", "Perbarui platform $cleaned (${if (hidden) "disembunyikan" else "aktif"})", actorRole)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCategory(
        name: String,
        type: TransactionType,
        actorRole: UserRole
    ): Result<Unit> {
        val cleaned = name.trim().take(40)
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            require(cleaned.isNotBlank()) { "Nama kategori tidak boleh kosong." }
            db.collection("categories").document().set(
                mapOf(
                    "warungId" to WARUNG_ID,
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
            logActivity("KELOLA_KATEGORI", "Tambah kategori ${type.label}: $cleaned", actorRole)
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
        hidden: Boolean,
        actorRole: UserRole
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
            logActivity("KELOLA_KATEGORI", "Perbarui kategori $cleaned (${if (hidden) "disembunyikan" else "aktif"})", actorRole)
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
        grossAmount: Long = amount,
        platformFee: Long = 0L,
        platformName: String = "",
        feeInputMode: FeeInputMode = FeeInputMode.NONE,
        feeInputValue: Long = 0L,
        category: String,
        paymentMethod: PaymentMethod,
        targetPaymentMethod: PaymentMethod? = null,
        note: String,
        receiptPhotoBase64: String = "",
        lampiranIds: List<String> = emptyList(),
        dateKey: String,
        transactionAtMillis: Long,
        actorRole: UserRole,
        viaStaffMode: Boolean = false,
        emitNotification: Boolean = true,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ): Result<WarungTransaction> {
        var docPath = "transactions"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            validateTransactionFields(amount, category, note, receiptPhotoBase64, dateKey, transactionAtMillis)

            val docRef = db.collection("transactions").document()
            docPath = docRef.path
            val nowMillis = System.currentTimeMillis()
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            val cleanCat = category.trim().take(40)
            val cleanNote = note.trim().take(200)
            val cleanPlat = platformName.trim().take(40)
            val cleanLampiranIds = lampiranIds.filter { it.isNotBlank() }.distinct().take(3)

            val payload = mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabangId,
                "createdByUid" to uid,
                "createdByEmail" to email,
                "createdByName" to displayName,
                "createdByRole" to actorRole.value,
                "updatedByEmail" to email,
                "updatedByName" to displayName,
                "entryKind" to entryKind.value,
                "type" to type.value,
                "amount" to amount,
                "grossAmount" to grossAmount.coerceAtLeast(amount),
                "platformFee" to platformFee.coerceAtLeast(0L),
                "platformName" to cleanPlat,
                "feeInputMode" to feeInputMode.value,
                "feeInputValue" to feeInputValue.coerceAtLeast(0L),
                "category" to cleanCat,
                "paymentMethod" to paymentMethod.label,
                "targetPaymentMethod" to (targetPaymentMethod?.label ?: ""),
                "note" to cleanNote,
                "receiptPhotoBase64" to receiptPhotoBase64,
                "lampiranIds" to cleanLampiranIds,
                "viaStaffMode" to viaStaffMode,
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
            applySummaryDeltaBestEffort(
                cabangId = safeCabangId,
                dateKey = dateKey,
                delta = SummaryDeltaCalculator.deltaFor(
                    entryKind = entryKind,
                    type = type,
                    paymentMethod = paymentMethod,
                    amount = amount,
                    sign = 1L
                )
            )

            val detailPlat = if (cleanPlat.isNotBlank()) " [$cleanPlat]" else ""
            val staffModeSuffix = if (viaStaffMode) " (via Mode Staf)" else ""
            logActivity(
                action = when (entryKind) {
                    EntryKind.PINDAH_DANA -> "PINDAH_DANA"
                    EntryKind.TRANSFER_CABANG -> "TRANSFER_CABANG"
                    EntryKind.PRIBADI -> "UANG_PRIBADI"
                    else -> "TAMBAH_TRANSAKSI"
                },
                detail = "${type.label} $cleanCat$detailPlat ${Formatters.formatRupiah(amount)} via ${paymentMethod.label}$staffModeSuffix",
                actorRole = actorRole,
                cabangId = safeCabangId,
                cabangName = cabangName
            )

            if (emitNotification && entryKind == EntryKind.OPERASIONAL) {
                val timeDot = Formatters.formatTimeDotFromMillis(nowMillis)
                val bracketInfo = when {
                    cleanPlat.isNotBlank() && paymentMethod == PaymentMethod.SALDO_PLATFORM -> cleanPlat
                    cleanPlat.isNotBlank() -> "$cleanPlat • ${paymentMethod.label}"
                    else -> paymentMethod.label
                }
                emitNotification(
                    kind = NotificationKind.NEW_TX,
                    title = if (type == TransactionType.PEMASUKAN) "Pemasukan Baru" else "Pengeluaran Baru",
                    prefixText = "${type.label} $cleanCat",
                    amount = amount,
                    suffixText = "($bracketInfo) oleh $displayName$staffModeSuffix, $timeDot",
                    targetKind = NotificationTargetKind.TRANSACTION,
                    targetId = docRef.id,
                    actorRole = actorRole,
                    cabangId = safeCabangId,
                    cabangName = cabangName
                )
            }

            Result.success(
                WarungTransaction(
                    id = docRef.id,
                    warungId = WARUNG_ID,
                    cabangId = safeCabangId,
                    createdByUid = uid,
                    createdByEmail = email,
                    createdByName = displayName,
                    createdByRole = actorRole.value,
                    updatedByEmail = email,
                    updatedByName = displayName,
                    entryKind = entryKind.value,
                    type = type.value,
                    amount = amount,
                    grossAmount = grossAmount.coerceAtLeast(amount),
                    platformFee = platformFee.coerceAtLeast(0L),
                    platformName = cleanPlat,
                    feeInputMode = feeInputMode.value,
                    feeInputValue = feeInputValue.coerceAtLeast(0L),
                    category = cleanCat,
                    paymentMethod = paymentMethod.label,
                    targetPaymentMethod = targetPaymentMethod?.label ?: "",
                    note = cleanNote,
                    receiptPhotoBase64 = receiptPhotoBase64,
                    lampiranIds = cleanLampiranIds,
                    viaStaffMode = viaStaffMode,
                    dateKey = dateKey,
                    transactionAtMillis = transactionAtMillis,
                    updatedAtMillis = nowMillis
                )
            )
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
        grossAmount: Long = amount,
        platformFee: Long = 0L,
        platformName: String = "",
        feeInputMode: FeeInputMode = FeeInputMode.NONE,
        feeInputValue: Long = 0L,
        category: String,
        paymentMethod: PaymentMethod,
        note: String,
        receiptPhotoBase64: String,
        lampiranIds: List<String> = emptyList(),
        dateKey: String,
        transactionAtMillis: Long,
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ): Result<Unit> {
        var docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            validateTransactionFields(amount, category, note, receiptPhotoBase64, dateKey, transactionAtMillis)
            val cleanLampiranIds = lampiranIds.filter { it.isNotBlank() }.distinct().take(3)
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }

            val docRef = db.collection("transactions").document(transactionId)
            docPath = docRef.path
            val previousTx = try {
                TransactionParsing.fromDocumentSnapshot(docRef.get().await())
            } catch (_: Exception) {
                null
            }

            docRef.update(
                mapOf(
                    "type" to type.value,
                    "amount" to amount,
                    "grossAmount" to grossAmount.coerceAtLeast(amount),
                    "platformFee" to platformFee.coerceAtLeast(0L),
                    "platformName" to platformName.trim().take(40),
                    "feeInputMode" to feeInputMode.value,
                    "feeInputValue" to feeInputValue.coerceAtLeast(0L),
                    "category" to category.trim().take(40),
                    "paymentMethod" to paymentMethod.label,
                    "note" to note.trim().take(200),
                    "receiptPhotoBase64" to receiptPhotoBase64,
                    "lampiranIds" to cleanLampiranIds,
                    "dateKey" to dateKey,
                    "transactionAtMillis" to transactionAtMillis,
                    "updatedByEmail" to email,
                    "updatedByName" to displayName,
                    "updatedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (previousTx != null && !previousTx.softDeleted) {
                applySummaryDeltaBestEffort(
                    cabangId = previousTx.effectiveCabangId,
                    dateKey = previousTx.dateKey,
                    delta = SummaryDeltaCalculator.deltaForTransaction(previousTx, sign = -1L)
                )
            }
            applySummaryDeltaBestEffort(
                cabangId = previousTx?.effectiveCabangId ?: safeCabangId,
                dateKey = dateKey,
                delta = SummaryDeltaCalculator.deltaFor(
                    entryKind = previousTx?.entryKindEnum ?: EntryKind.OPERASIONAL,
                    type = type,
                    paymentMethod = paymentMethod,
                    amount = amount,
                    sign = 1L
                )
            )
            logActivity(
                "UBAH_TRANSAKSI",
                "Ubah ${type.label} $category menjadi ${Formatters.formatRupiah(amount)}",
                actorRole,
                cabangId = safeCabangId,
                cabangName = cabangName
            )
            val nowMillis = System.currentTimeMillis()
            val timeDot = Formatters.formatTimeDotFromMillis(nowMillis)
            val cleanPlat = platformName.trim().take(40)
            val bracketInfo = if (cleanPlat.isNotBlank()) "$cleanPlat • ${paymentMethod.label}" else paymentMethod.label
            emitNotification(
                kind = NotificationKind.EDIT_TX,
                title = "Transaksi Diubah",
                prefixText = "Ubah ${type.label} ${category.trim().take(40)}",
                amount = amount,
                suffixText = "($bracketInfo) oleh $displayName, $timeDot",
                targetKind = NotificationTargetKind.TRANSACTION,
                targetId = transactionId,
                actorRole = actorRole,
                cabangId = safeCabangId,
                cabangName = cabangName
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun softDeleteTransaction(
        transactionId: String,
        summary: String,
        category: String = "Transaksi",
        amount: Long = 0L,
        paymentMethod: String = "",
        actorRole: UserRole,
        emitNotification: Boolean = true,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ): Result<Unit> {
        val docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            val now = System.currentTimeMillis()
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            val docRef = db.collection("transactions").document(transactionId)
            val prevTx = try {
                TransactionParsing.fromDocumentSnapshot(docRef.get().await())
            } catch (_: Exception) {
                null
            }
            docRef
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
            if (prevTx != null && !prevTx.softDeleted) {
                applySummaryDeltaBestEffort(
                    cabangId = prevTx.effectiveCabangId,
                    dateKey = prevTx.dateKey,
                    delta = SummaryDeltaCalculator.deltaForTransaction(prevTx, sign = -1L)
                )
            }
            logActivity("HAPUS_TRANSAKSI", "Hapus sementara: $summary", actorRole, cabangId = safeCabangId, cabangName = cabangName)
            if (emitNotification) {
                val timeDot = Formatters.formatTimeDotFromMillis(now)
                val bracketInfo = if (paymentMethod.isNotBlank()) "($paymentMethod) " else ""
                emitNotification(
                    kind = NotificationKind.DELETE_TX,
                    title = "Transaksi Dihapus",
                    prefixText = "Hapus ${category.trim().take(40)}",
                    amount = amount.coerceAtLeast(0L),
                    suffixText = "${bracketInfo}oleh $displayName, $timeDot",
                    targetKind = NotificationTargetKind.TRANSACTION,
                    targetId = transactionId,
                    actorRole = actorRole,
                    cabangId = safeCabangId,
                    cabangName = cabangName
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun restoreTransaction(
        transactionId: String,
        summary: String,
        category: String = "Transaksi",
        amount: Long = 0L,
        paymentMethod: String = "",
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ): Result<Unit> {
        val docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            val now = System.currentTimeMillis()
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            val docRef = db.collection("transactions").document(transactionId)
            val prevTx = try {
                TransactionParsing.fromDocumentSnapshot(docRef.get().await())
            } catch (_: Exception) {
                null
            }
            docRef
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
            if (prevTx != null && prevTx.softDeleted) {
                applySummaryDeltaBestEffort(
                    cabangId = prevTx.effectiveCabangId,
                    dateKey = prevTx.dateKey,
                    delta = SummaryDeltaCalculator.deltaFor(
                        entryKind = prevTx.entryKindEnum,
                        type = prevTx.transactionType,
                        paymentMethod = prevTx.paymentMethodEnum,
                        amount = prevTx.amount,
                        sign = 1L
                    )
                )
            }
            logActivity("PULIHKAN_TRANSAKSI", "Pulihkan: $summary", actorRole, cabangId = safeCabangId, cabangName = cabangName)
            val timeDot = Formatters.formatTimeDotFromMillis(now)
            val bracketInfo = if (paymentMethod.isNotBlank()) "($paymentMethod) " else ""
            emitNotification(
                kind = NotificationKind.RESTORE_TX,
                title = "Transaksi Dipulihkan",
                prefixText = "Pulihkan ${category.trim().take(40)}",
                amount = amount.coerceAtLeast(0L),
                suffixText = "${bracketInfo}oleh $displayName, $timeDot",
                targetKind = NotificationTargetKind.TRANSACTION,
                targetId = transactionId,
                actorRole = actorRole,
                cabangId = safeCabangId,
                cabangName = cabangName
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransactionPermanently(transactionId: String, summary: String, actorRole: UserRole): Result<Unit> {
        val docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            val docRef = db.collection("transactions").document(transactionId)
            val prevTx = try {
                TransactionParsing.fromDocumentSnapshot(docRef.get().await())
            } catch (_: Exception) {
                null
            }
            docRef.delete().await()
            if (prevTx != null && !prevTx.softDeleted) {
                applySummaryDeltaBestEffort(
                    cabangId = prevTx.effectiveCabangId,
                    dateKey = prevTx.dateKey,
                    delta = SummaryDeltaCalculator.deltaForTransaction(prevTx, sign = -1L)
                )
            }
            logActivity("HAPUS_PERMANEN", "Hapus permanen: $summary", actorRole)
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
        actorRole: UserRole,
        viaStaffMode: Boolean = false,
        drawerInitial: Long = openingCash,
        drawerAdjustmentNet: Long = 0L,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ): Result<CashClosingRecord> {
        val docRef = db.collection("cash_closings").document()
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            require(openingCash in 0L..100_000_000_000L) { "Modal awal tidak valid." }
            require(actualCash in 0L..100_000_000_000L) { "Uang fisik tidak valid." }
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            val diff = actualCash - expectedCash
            val now = System.currentTimeMillis()
            val staffModeSuffix = if (viaStaffMode) " (via Mode Staf)" else ""

            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to safeCabangId,
                    "dateKey" to dateKey,
                    "openingCash" to openingCash,
                    "cashInToday" to cashInToday.coerceAtLeast(0L),
                    "cashOutToday" to cashOutToday.coerceAtLeast(0L),
                    "drawerInitial" to drawerInitial.coerceAtLeast(0L),
                    "drawerAdjustmentNet" to drawerAdjustmentNet,
                    "expectedCash" to expectedCash,
                    "actualCash" to actualCash,
                    "difference" to diff,
                    "note" to note.trim().take(200),
                    "createdByUid" to uid,
                    "createdByEmail" to email,
                    "createdByName" to name,
                    "viaStaffMode" to viaStaffMode,
                    "recordedAtMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logActivity(
                "TUTUP_KAS",
                "Tutup kas $dateKey • Fisik ${Formatters.formatRupiah(actualCash)} (Selisih ${Formatters.formatRupiah(diff)})$staffModeSuffix",
                actorRole,
                cabangId = safeCabangId,
                cabangName = cabangName
            )

            if (diff != 0L) {
                val timeDot = Formatters.formatTimeDotFromMillis(now)
                emitNotification(
                    kind = NotificationKind.CASH_CLOSING_DIFF,
                    title = "Selisih Tutup Kas",
                    prefixText = if (diff > 0L) "Tutup kas lebih" else "Tutup kas kurang",
                    amount = abs(diff),
                    suffixText = "($dateKey) oleh $name$staffModeSuffix, $timeDot",
                    targetKind = NotificationTargetKind.CASH_CLOSING,
                    targetId = docRef.id,
                    actorRole = actorRole,
                    cabangId = safeCabangId,
                    cabangName = cabangName
                )
            }

            Result.success(
                CashClosingRecord(
                    id = docRef.id,
                    warungId = WARUNG_ID,
                    cabangId = safeCabangId,
                    dateKey = dateKey,
                    openingCash = openingCash,
                    cashInToday = cashInToday,
                    cashOutToday = cashOutToday,
                    drawerInitial = drawerInitial.coerceAtLeast(0L),
                    drawerAdjustmentNet = drawerAdjustmentNet,
                    expectedCash = expectedCash,
                    actualCash = actualCash,
                    difference = diff,
                    note = note.trim().take(200),
                    createdByUid = uid,
                    createdByEmail = email,
                    createdByName = name,
                    viaStaffMode = viaStaffMode,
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
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ): Result<Unit> {
        val docRef = db.collection("debts").document()
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            val cleanedName = personName.trim().take(80)
            require(cleanedName.isNotBlank()) { "Nama wajib diisi." }
            require(totalAmount in 1L..100_000_000_000L) { "Nominal harus lebih dari Rp 0." }
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            val now = System.currentTimeMillis()
            val disburseLabel = if (moveCashNow && kind == DebtKind.KASBON_KARYAWAN) wallet.label else ""

            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to safeCabangId,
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

            logActivity(
                "KASBON",
                "Catat ${kind.label}: $cleanedName (${Formatters.formatRupiah(totalAmount)})",
                actorRole,
                cabangId = safeCabangId,
                cabangName = cabangName
            )

            if (moveCashNow && kind == DebtKind.KASBON_KARYAWAN) {
                addTransaction(
                    type = TransactionType.PENGELUARAN,
                    entryKind = EntryKind.KASBON_MUTASI,
                    amount = totalAmount,
                    category = "Kasbon Karyawan",
                    paymentMethod = wallet,
                    note = "Pencairan kasbon: $cleanedName${if (note.isNotBlank()) " - $note" else ""}".take(200),
                    dateKey = Formatters.todayDateKey(),
                    transactionAtMillis = now,
                    actorRole = actorRole,
                    cabangId = safeCabangId,
                    cabangName = cabangName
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
        actorRole: UserRole
    ): Result<Unit> {
        val path = "debts/${debt.id}"
        return try {
            requireUserId()
            val name = currentDisplayName()
            val remaining = debt.remainingAmount
            require(paymentAmount in 1L..remaining) { "Nominal cicilan harus 1 s/d Rp $remaining." }

            val now = System.currentTimeMillis()
            val todayKey = Formatters.todayDateKey()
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
                actorRole = actorRole,
                cabangId = debt.effectiveCabangId
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDebtRecord(debtId: String, summary: String, actorRole: UserRole): Result<Unit> {
        val path = "debts/$debtId"
        return try {
            requireUserId()
            require(debtId.isNotBlank()) { "ID tidak valid." }
            db.collection("debts").document(debtId).delete().await()
            logActivity("HAPUS_PERMANEN", "Hapus catatan kasbon/utang: $summary", actorRole)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    data class QrisSettingData(
        val imageBase64: String = "",
        val qrisPayload: String = ""
    )

    fun observeQrisSetting(cabangId: String = DEFAULT_CABANG_ID): Flow<QrisSettingData?> = flow {
        val uid = requireUserId()
        val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }.let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
        val docId = "qris_$safeCabangId"
        val path = "warung_settings/$docId"
        val scopedFlow = db.collection("warung_settings").document(docId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else QrisSettingData(
                    imageBase64 = snapshot.getString("dataBase64").orEmpty(),
                    qrisPayload = snapshot.getString("qrisPayload").orEmpty()
                )
            }
            .catch { error ->
                unwrapAndThrowFirestore(error, uid, OperationType.GET, path)
            }
        if (safeCabangId == DEFAULT_CABANG_ID) {
            val legacyFlow = db.collection("warung_settings").document("qris")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else QrisSettingData(
                        imageBase64 = snapshot.getString("dataBase64").orEmpty(),
                        qrisPayload = snapshot.getString("qrisPayload").orEmpty()
                    )
                }
                .catch { emit(null) }
            emitAll(combine(scopedFlow, legacyFlow) { scoped, legacy -> scoped ?: legacy })
        } else {
            emitAll(scopedFlow)
        }
    }

    fun observeQrisImageBase64(cabangId: String = DEFAULT_CABANG_ID): Flow<String?> =
        observeQrisSetting(cabangId).map { it?.imageBase64?.takeIf { b -> b.isNotBlank() } }

    suspend fun saveQrisSetting(
        image: CompressedImageResult?,
        qrisPayload: String,
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID
    ): Result<Unit> {
        val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }.let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
        val docId = "qris_$safeCabangId"
        val path = "warung_settings/$docId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val cleanPayload = qrisPayload.replace(Regex("[\\r\\n\\t]+"), "").trim()
            val base64 = image?.base64.orEmpty()
            val byteSize = image?.jpegByteSize ?: 0
            require(cleanPayload.length <= 1024) { "Kode QRIS maksimal 1024 karakter." }
            require(base64.length <= 750_000) { "Ukuran gambar QRIS terlalu besar untuk disimpan." }
            require(byteSize in 0..524_288) { "Ukuran file gambar QRIS melebihi batas 512 KB." }
            require(base64.isNotBlank() || cleanPayload.length >= 20) {
                "Unggah gambar QRIS atau tempel kode QRIS Shopee Partner (000201...)."
            }
            val safeMime = when {
                base64.isBlank() -> "text/plain"
                image?.mimeType in listOf("image/jpeg", "image/png", "image/webp", "image/gif") -> image!!.mimeType
                else -> "image/jpeg"
            }
            val data = mutableMapOf<String, Any>(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabangId,
                "mimeType" to safeMime,
                "dataBase64" to base64,
                "byteSize" to byteSize,
                "qrisPayload" to cleanPayload,
                "updatedByEmail" to email,
                "updatedAtMillis" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("warung_settings").document(docId)
                .set(data)
                .await()
            logActivity(
                "QRIS",
                if (cleanPayload.isNotBlank()) "Memperbarui QRIS Dinamis ($safeCabangId)" else "Memperbarui gambar QRIS ($safeCabangId)",
                actorRole,
                cabangId = safeCabangId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveQrisImage(
        image: CompressedImageResult,
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID
    ): Result<Unit> = saveQrisSetting(image = image, qrisPayload = "", actorRole = actorRole, cabangId = cabangId)

    suspend fun saveQrisPayloadOnly(
        qrisPayload: String,
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID
    ): Result<Unit> {
        val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }.let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
        val docId = "qris_$safeCabangId"
        val path = "warung_settings/$docId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val cleanPayload = qrisPayload.replace(Regex("[\\r\\n\\t]+"), "").trim()
            require(cleanPayload.length in 20..1024) { "Kode QRIS tidak valid (20–1024 karakter)." }
            val docRef = db.collection("warung_settings").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val mergeData = mapOf(
                    "cabangId" to safeCabangId,
                    "qrisPayload" to cleanPayload,
                    "updatedByEmail" to email,
                    "updatedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(mergeData, SetOptions.merge()).await()
                logActivity("QRIS", "Memperbarui kode QRIS Dinamis ($safeCabangId)", actorRole, cabangId = safeCabangId)
                Result.success(Unit)
            } else {
                saveQrisSetting(image = null, qrisPayload = cleanPayload, actorRole = actorRole, cabangId = safeCabangId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQrisImage(
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID
    ): Result<Unit> {
        val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }.let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
        val docId = "qris_$safeCabangId"
        val path = "warung_settings/$docId"
        return try {
            requireUserId()
            db.collection("warung_settings").document(docId).delete().await()
            if (safeCabangId == DEFAULT_CABANG_ID) {
                try { db.collection("warung_settings").document("qris").delete().await() } catch (_: Exception) {}
            }
            logActivity("QRIS", "Menghapus gambar QRIS ($safeCabangId)", actorRole, cabangId = safeCabangId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeDrawerFloat(cabangId: String = DEFAULT_CABANG_ID): Flow<Long> = flow {
        val uid = requireUserId()
        val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }.let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
        val docId = "drawer_float_$safeCabangId"
        val path = "warung_settings/$docId"
        val scopedFlow = db.collection("warung_settings").document(docId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.getLong("initialAmount")?.coerceAtLeast(0L) ?: 0L
            }
            .catch { error ->
                unwrapAndThrowFirestore(error, uid, OperationType.GET, path)
            }
        if (safeCabangId == DEFAULT_CABANG_ID) {
            val legacyFlow = db.collection("warung_settings").document("drawer_float")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.getLong("initialAmount")?.coerceAtLeast(0L) ?: 0L
                }
                .catch { emit(null) }
            emitAll(combine(scopedFlow, legacyFlow) { scoped, legacy -> scoped ?: legacy ?: 0L })
        } else {
            emitAll(scopedFlow.map { it ?: 0L })
        }
    }

    suspend fun saveDrawerInitialAmount(
        amount: Long,
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID
    ): Result<Unit> {
        val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }.let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
        val docId = "drawer_float_$safeCabangId"
        val path = "warung_settings/$docId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName().take(80)
            require(amount in 0L..10_000_000_000L) { "Modal laci awal tidak valid." }
            db.collection("warung_settings").document(docId)
                .set(
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "cabangId" to safeCabangId,
                        "initialAmount" to amount,
                        "updatedByEmail" to email,
                        "updatedByName" to name,
                        "updatedAtMillis" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            logActivity(
                "UANG_LACI",
                "Atur modal laci awal menjadi ${Formatters.formatRupiah(amount)} ($safeCabangId)",
                actorRole,
                cabangId = safeCabangId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeDailyDrawerModals(cabangId: String): Flow<List<DailyDrawerModal>> = flow {
        val uid = requireUserId()
        val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            .let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
        val path = "uang_laci_harian"
        val query = db.collection("uang_laci_harian")
            .whereEqualTo("cabangId", safeCabangId)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyDrawerModal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateKey }
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                }
        )
    }

    suspend fun saveDailyDrawerModal(
        cabangId: String,
        dateKey: String,
        amount: Long,
        note: String,
        actorRole: UserRole,
        viaStaffMode: Boolean = false
    ): Result<DailyDrawerModal> {
        val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            .let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
        val docId = DailyDrawerModal.docId(safeCabangId, dateKey)
        val path = "uang_laci_harian/$docId"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName().take(80)
            val cleanedNote = note.trim().take(160)
            val todayKey = Formatters.todayDateKey()
            require(amount in 0L..10_000_000_000L) { "Nominal modal laci tidak valid." }
            require(dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Tanggal tidak valid." }

            if (actorRole == UserRole.STAF && dateKey != todayKey) {
                return Result.failure(Exception("Staf hanya dapat mengisi modal laci hari ini."))
            }

            val docRef = db.collection("uang_laci_harian").document(docId)
            val existingSnap = docRef.get().await()
            val exists = existingSnap.exists()
            val previousAmount = if (exists) existingSnap.getLong("modalAwal") ?: 0L else null

            if (exists && actorRole == UserRole.STAF) {
                return Result.failure(Exception("Modal laci hari ini sudah diisi. Hanya CEO atau Owner yang dapat mengubahnya."))
            }

            val now = System.currentTimeMillis()
            val payload = hashMapOf<String, Any>(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabangId,
                "dateKey" to dateKey,
                "modalAwal" to amount,
                "note" to cleanedNote,
                "updatedByUid" to uid,
                "updatedByEmail" to email,
                "updatedByName" to name,
                "updatedByRole" to actorRole.value,
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.set(payload, com.google.firebase.firestore.SetOptions.merge()).await()
            }

            val dateLabel = Formatters.formatDateIndonesian(dateKey)
            val pastTag = if (dateKey < todayKey) " (tanggal lalu)" else ""
            val staffModeTag = if (viaStaffMode) " [Mode Staf]" else ""
            val detail = buildString {
                if (exists && previousAmount != null) {
                    append("Ubah modal laci $dateLabel$pastTag: ")
                    append("${Formatters.formatRupiah(previousAmount)} → ${Formatters.formatRupiah(amount)}")
                } else {
                    append("Isi modal laci $dateLabel$pastTag: ${Formatters.formatRupiah(amount)}")
                }
                if (cleanedNote.isNotBlank()) append(" • $cleanedNote")
                append(staffModeTag)
            }
            logActivity("UANG_LACI", detail, actorRole, cabangId = safeCabangId)

            Result.success(
                DailyDrawerModal(
                    id = docId,
                    warungId = WARUNG_ID,
                    cabangId = safeCabangId,
                    dateKey = dateKey,
                    modalAwal = amount,
                    note = cleanedNote,
                    updatedByUid = uid,
                    updatedByEmail = email,
                    updatedByName = name,
                    updatedByRole = actorRole.value,
                    updatedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeDrawerMovements(
        role: UserRole,
        todayKey: String,
        cabangId: String = DEFAULT_CABANG_ID
    ): Flow<List<DrawerMovement>> = flow {
        val uid = requireUserId()
        val path = "drawer_movements"
        val baseCol = db.collection("drawer_movements")
        val query = when {
            role == UserRole.STAF -> {
                baseCol
                    .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                    .whereEqualTo("dateKey", todayKey)
            }
            cabangId != ALL_CABANG_ID -> {
                baseCol.whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
            }
            else -> baseCol
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DrawerMovement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                }
        )
    }

    suspend fun addDrawerMovement(
        kind: DrawerMovementKind,
        amount: Long,
        reason: String,
        dateKey: String,
        actorRole: UserRole,
        cabangId: String = DEFAULT_CABANG_ID
    ): Result<Unit> {
        val docRef = db.collection("drawer_movements").document()
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName().take(80)
            val cleanedReason = reason.trim().take(160)
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }.let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
            require(amount in 1L..10_000_000_000L) { "Nominal harus lebih dari Rp 0." }
            require(cleanedReason.isNotBlank()) { "Alasan mutasi laci wajib diisi." }
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat mengubah Uang Laci."
            }
            val now = System.currentTimeMillis()
            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to safeCabangId,
                    "kind" to kind.value,
                    "amount" to amount,
                    "reason" to cleanedReason,
                    "dateKey" to dateKey,
                    "actorUid" to uid,
                    "actorEmail" to email,
                    "actorName" to name,
                    "actorRole" to actorRole.value,
                    "createdAtMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logActivity(
                "UANG_LACI",
                "${kind.label} ${Formatters.formatRupiah(amount)} • $cleanedReason",
                actorRole,
                cabangId = safeCabangId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteDrawerMovement(movementId: String, summary: String, actorRole: UserRole): Result<Unit> {
        val path = "drawer_movements/$movementId"
        return try {
            requireUserId()
            require(movementId.isNotBlank()) { "ID mutasi tidak valid." }
            db.collection("drawer_movements").document(movementId).delete().await()
            logActivity("UANG_LACI", "Hapus mutasi laci: $summary", actorRole)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeInterBranchTransfers(
        role: UserRole,
        cabangId: String = ALL_CABANG_ID
    ): Flow<List<InterBranchTransfer>> {
        if (role != UserRole.CEO && role != UserRole.OWNER) return flowOf(emptyList())
        return flow {
            val uid = requireUserId()
            val path = "transfer_antar_cabang"
            if (role == UserRole.CEO || cabangId == ALL_CABANG_ID) {
                emitAll(
                    db.collection("transfer_antar_cabang")
                        .snapshots()
                        .map { snapshot ->
                            snapshot.toObjects(
                                InterBranchTransfer::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            ).sortedWith(
                                compareBy<InterBranchTransfer> { it.settled }
                                    .thenByDescending { it.createdAtMillis }
                            )
                        }
                        .catch { error ->
                            unwrapAndThrowFirestore(error, uid, OperationType.LIST, path)
                        }
                )
            } else {
                val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
                val outFlow = db.collection("transfer_antar_cabang")
                    .whereEqualTo("fromCabangId", safeCabangId)
                    .snapshots()
                    .map { it.toObjects(InterBranchTransfer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .catch { emit(emptyList()) }
                val inFlow = db.collection("transfer_antar_cabang")
                    .whereEqualTo("toCabangId", safeCabangId)
                    .snapshots()
                    .map { it.toObjects(InterBranchTransfer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .catch { emit(emptyList()) }
                emitAll(
                    combine(outFlow, inFlow) { outList, inList ->
                        (outList + inList)
                            .distinctBy { it.id }
                            .sortedWith(
                                compareBy<InterBranchTransfer> { it.settled }
                                    .thenByDescending { it.createdAtMillis }
                            )
                    }
                )
            }
        }
    }

    suspend fun createInterBranchTransfer(
        fromCabang: Cabang,
        toCabang: Cabang,
        fromWallet: PaymentMethod,
        toWallet: PaymentMethod,
        itemKind: TransferItemKind,
        amount: Long,
        reason: String,
        dateKey: String,
        actorRole: UserRole
    ): Result<InterBranchTransfer> {
        val transferRef = db.collection("transfer_antar_cabang").document()
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName().take(80)
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat melakukan transfer antar cabang."
            }
            require(fromCabang.id != toCabang.id) { "Cabang pengirim dan penerima harus berbeda." }
            require(amount in 1L..100_000_000_000L) { "Nominal transfer harus lebih dari Rp 0." }
            val cleanReason = reason.trim().take(200)
            require(cleanReason.isNotBlank()) { "Alasan transfer antar cabang wajib diisi." }
            val now = System.currentTimeMillis()
            val batch = db.batch()

            val transferPayload = mapOf(
                "warungId" to WARUNG_ID,
                "fromCabangId" to fromCabang.id,
                "toCabangId" to toCabang.id,
                "fromCabangName" to fromCabang.nama.take(60),
                "toCabangName" to toCabang.nama.take(60),
                "fromWallet" to fromWallet.label,
                "toWallet" to toWallet.label,
                "amount" to amount,
                "paidAmount" to 0L,
                "settled" to false,
                "itemKind" to itemKind.value,
                "reason" to cleanReason,
                "dateKey" to dateKey,
                "actorUid" to uid,
                "actorEmail" to email,
                "actorName" to name,
                "actorRole" to actorRole.value,
                "createdAtMillis" to now,
                "settledAtMillis" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(transferRef, transferPayload)

            // Transaksi keluar di cabang pengirim (bukan beban operasional / tidak masuk laba rugi)
            val outTxRef = db.collection("transactions").document()
            batch.set(
                outTxRef,
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to fromCabang.id,
                    "createdByUid" to uid,
                    "createdByEmail" to email,
                    "createdByName" to name,
                    "createdByRole" to actorRole.value,
                    "updatedByEmail" to email,
                    "updatedByName" to name,
                    "entryKind" to EntryKind.TRANSFER_CABANG.value,
                    "type" to TransactionType.PENGELUARAN.value,
                    "amount" to amount,
                    "grossAmount" to amount,
                    "platformFee" to 0L,
                    "platformName" to "",
                    "feeInputMode" to FeeInputMode.NONE.value,
                    "feeInputValue" to 0L,
                    "category" to "Transfer Antar Cabang",
                    "paymentMethod" to fromWallet.label,
                    "targetPaymentMethod" to toWallet.label,
                    "note" to "Kirim ke ${toCabang.nama} (${itemKind.label}): $cleanReason".take(200),
                    "receiptPhotoBase64" to "",
                    "lampiranIds" to emptyList<String>(),
                    "viaStaffMode" to false,
                    "dateKey" to dateKey,
                    "transactionAtMillis" to now,
                    "updatedAtMillis" to now,
                    "deletedAtMillis" to 0L,
                    "deletedByEmail" to "",
                    "deletedByName" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Transaksi masuk di cabang penerima (bukan pemasukan operasional / tidak masuk laba rugi)
            val inTxRef = db.collection("transactions").document()
            batch.set(
                inTxRef,
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to toCabang.id,
                    "createdByUid" to uid,
                    "createdByEmail" to email,
                    "createdByName" to name,
                    "createdByRole" to actorRole.value,
                    "updatedByEmail" to email,
                    "updatedByName" to name,
                    "entryKind" to EntryKind.TRANSFER_CABANG.value,
                    "type" to TransactionType.PEMASUKAN.value,
                    "amount" to amount,
                    "grossAmount" to amount,
                    "platformFee" to 0L,
                    "platformName" to "",
                    "feeInputMode" to FeeInputMode.NONE.value,
                    "feeInputValue" to 0L,
                    "category" to "Transfer Antar Cabang",
                    "paymentMethod" to toWallet.label,
                    "targetPaymentMethod" to fromWallet.label,
                    "note" to "Terima dari ${fromCabang.nama} (${itemKind.label}): $cleanReason".take(200),
                    "receiptPhotoBase64" to "",
                    "lampiranIds" to emptyList<String>(),
                    "viaStaffMode" to false,
                    "dateKey" to dateKey,
                    "transactionAtMillis" to now,
                    "updatedAtMillis" to now,
                    "deletedAtMillis" to 0L,
                    "deletedByEmail" to "",
                    "deletedByName" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()

            logActivity(
                "TRANSFER_CABANG",
                "${fromCabang.nama} → ${toCabang.nama} ${Formatters.formatRupiah(amount)} (${itemKind.label}): $cleanReason",
                actorRole,
                cabangId = fromCabang.id,
                cabangName = fromCabang.nama
            )
            Result.success(
                InterBranchTransfer(
                    id = transferRef.id,
                    fromCabangId = fromCabang.id,
                    toCabangId = toCabang.id,
                    fromCabangName = fromCabang.nama,
                    toCabangName = toCabang.nama,
                    fromWallet = fromWallet.label,
                    toWallet = toWallet.label,
                    amount = amount,
                    paidAmount = 0L,
                    settled = false,
                    itemKind = itemKind.value,
                    reason = cleanReason,
                    dateKey = dateKey,
                    actorUid = uid,
                    actorEmail = email,
                    actorName = name,
                    actorRole = actorRole.value,
                    createdAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, transferRef.path)
            Result.failure(e)
        }
    }

    suspend fun settleInterBranchTransfer(
        transfer: InterBranchTransfer,
        actorRole: UserRole
    ): Result<Unit> {
        val path = "transfer_antar_cabang/${transfer.id}"
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName().take(80)
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat melunasi pinjaman antar cabang."
            }
            require(!transfer.settled && transfer.remainingAmount > 0L) { "Transfer ini sudah lunas." }
            val remaining = transfer.remainingAmount
            val now = System.currentTimeMillis()
            val todayKey = Formatters.todayDateKey()
            val batch = db.batch()

            batch.update(
                db.collection("transfer_antar_cabang").document(transfer.id),
                mapOf(
                    "paidAmount" to transfer.amount,
                    "settled" to true,
                    "settledAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Arus balik: cabang penerima mengembalikan ke cabang pengirim
            val outTxRef = db.collection("transactions").document()
            batch.set(
                outTxRef,
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to transfer.toCabangId,
                    "createdByUid" to uid,
                    "createdByEmail" to email,
                    "createdByName" to name,
                    "createdByRole" to actorRole.value,
                    "updatedByEmail" to email,
                    "updatedByName" to name,
                    "entryKind" to EntryKind.TRANSFER_CABANG.value,
                    "type" to TransactionType.PENGELUARAN.value,
                    "amount" to remaining,
                    "grossAmount" to remaining,
                    "platformFee" to 0L,
                    "platformName" to "",
                    "feeInputMode" to FeeInputMode.NONE.value,
                    "feeInputValue" to 0L,
                    "category" to "Pelunasan Antar Cabang",
                    "paymentMethod" to transfer.toWallet,
                    "targetPaymentMethod" to transfer.fromWallet,
                    "note" to "Lunasi ke ${transfer.fromCabangName}: ${transfer.reason}".take(200),
                    "receiptPhotoBase64" to "",
                    "lampiranIds" to emptyList<String>(),
                    "viaStaffMode" to false,
                    "dateKey" to todayKey,
                    "transactionAtMillis" to now,
                    "updatedAtMillis" to now,
                    "deletedAtMillis" to 0L,
                    "deletedByEmail" to "",
                    "deletedByName" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val inTxRef = db.collection("transactions").document()
            batch.set(
                inTxRef,
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to transfer.fromCabangId,
                    "createdByUid" to uid,
                    "createdByEmail" to email,
                    "createdByName" to name,
                    "createdByRole" to actorRole.value,
                    "updatedByEmail" to email,
                    "updatedByName" to name,
                    "entryKind" to EntryKind.TRANSFER_CABANG.value,
                    "type" to TransactionType.PEMASUKAN.value,
                    "amount" to remaining,
                    "grossAmount" to remaining,
                    "platformFee" to 0L,
                    "platformName" to "",
                    "feeInputMode" to FeeInputMode.NONE.value,
                    "feeInputValue" to 0L,
                    "category" to "Pelunasan Antar Cabang",
                    "paymentMethod" to transfer.fromWallet,
                    "targetPaymentMethod" to transfer.toWallet,
                    "note" to "Pelunasan dari ${transfer.toCabangName}: ${transfer.reason}".take(200),
                    "receiptPhotoBase64" to "",
                    "lampiranIds" to emptyList<String>(),
                    "viaStaffMode" to false,
                    "dateKey" to todayKey,
                    "transactionAtMillis" to now,
                    "updatedAtMillis" to now,
                    "deletedAtMillis" to 0L,
                    "deletedByEmail" to "",
                    "deletedByName" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            logActivity(
                "TRANSFER_CABANG",
                "Lunasi ${transfer.toCabangName} → ${transfer.fromCabangName} ${Formatters.formatRupiah(remaining)}",
                actorRole,
                cabangId = transfer.toCabangId,
                cabangName = transfer.toCabangName
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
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

    private fun validateTransactionFields(
        amount: Long,
        category: String,
        note: String,
        receiptPhotoBase64: String,
        dateKey: String,
        transactionAtMillis: Long
    ) {
        require(amount in 1L..100_000_000_000L) { "Nominal bersih harus lebih dari Rp 0." }
        require(category.trim().length in 1..40) { "Kategori wajib diisi (maks 40 karakter)." }
        require(note.trim().length <= 200) { "Catatan maksimal 200 karakter." }
        require(receiptPhotoBase64.length <= 300_000) { "Ukuran foto nota terlalu besar." }
        require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateKey)) { "Format tanggal tidak valid." }
        require(transactionAtMillis > 0L) { "Waktu transaksi tidak valid." }
    }
}
