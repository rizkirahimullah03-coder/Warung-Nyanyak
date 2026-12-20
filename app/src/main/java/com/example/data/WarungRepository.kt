package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ActivityLogEntry
import com.example.model.CashClosingRecord
import com.example.model.DebtKind
import com.example.model.DebtPaymentEntry
import com.example.model.DebtRecord
import com.example.model.DrawerFloatSetting
import com.example.model.DrawerMovement
import com.example.model.DrawerMovementKind
import com.example.model.EntryKind
import com.example.model.FIRST_CEO_EMAIL
import com.example.model.FeeInputMode
import com.example.model.MakolPlatform
import com.example.model.NotificationKind
import com.example.model.NotificationPreferences
import com.example.model.NotificationTargetKind
import com.example.model.PaymentMethod
import com.example.model.TransactionType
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
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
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

    suspend fun ensureFirstCeoUserIfNeeded(): Result<Unit> {
        val docPath = "users/$FIRST_CEO_EMAIL"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            if (email != FIRST_CEO_EMAIL) return Result.success(Unit)

            val docRef = db.collection("users").document(FIRST_CEO_EMAIL)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                docRef.set(
                    mapOf(
                        "email" to FIRST_CEO_EMAIL,
                        "role" to UserRole.CEO.value,
                        "displayName" to currentDisplayName(),
                        "active" to true,
                        "addedByEmail" to FIRST_CEO_EMAIL,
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

    fun observeTransactions(role: UserRole, todayKey: String): Flow<List<WarungTransaction>> = flow {
        val uid = requireUserId()
        val path = "transactions"
        val query = if (role == UserRole.STAF) {
            db.collection("transactions")
                .whereEqualTo("dateKey", todayKey)
                .whereEqualTo("deletedAtMillis", 0L)
                .whereEqualTo("entryKind", EntryKind.OPERASIONAL.value)
        } else {
            db.collection("transactions")
        }

        emitAll(
            query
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

    fun observeCashClosings(role: UserRole, todayKey: String): Flow<List<CashClosingRecord>> = flow {
        val uid = requireUserId()
        val path = "cash_closings"
        val query = if (role == UserRole.STAF) {
            db.collection("cash_closings").whereEqualTo("dateKey", todayKey)
        } else {
            db.collection("cash_closings")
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

    fun observeDebts(): Flow<List<DebtRecord>> = flow {
        val uid = requireUserId()
        val path = "debts"
        emitAll(
            db.collection("debts")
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

    fun observeActivityLogs(): Flow<List<ActivityLogEntry>> = flow {
        val uid = requireUserId()
        val path = "activity_logs"
        emitAll(
            db.collection("activity_logs")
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

    fun observeNotifications(role: UserRole): Flow<List<WarungNotification>> {
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            return flowOf(emptyList())
        }
        return flow {
            val uid = requireUserId()
            val path = "notifications"
            emitAll(
                db.collection("notifications")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            WarungNotification::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAtMillis }.take(100)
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

    suspend fun upsertFcmToken(token: String, role: UserRole) {
        if (token.length < 10) return
        if (role != UserRole.CEO && role != UserRole.OWNER) return
        try {
            if (auth.currentUser == null) return
            val email = requireVerifiedEmail()
            val safeId = "${email}_${token.take(24)}".replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)
            db.collection("fcm_tokens").document(safeId).set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "token" to token,
                    "email" to email,
                    "role" to role.value,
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
                        actorRole = actorRole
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
        actorRole: UserRole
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
            actorRole = actorRole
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
        actorRole: UserRole
    ) {
        try {
            if (auth.currentUser == null) return
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            val now = System.currentTimeMillis()
            val ref = if (docId.isNullOrBlank()) {
                db.collection("notifications").document()
            } else {
                db.collection("notifications").document(docId)
            }
            ref.set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "kind" to kind.value,
                    "title" to title.trim().take(80),
                    "prefixText" to prefixText.trim().take(120),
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
        actorRole: UserRole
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
            val now = System.currentTimeMillis()
            val docRef = db.collection("lampiran").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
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

    suspend fun logActivity(action: String, detail: String, actorRole: UserRole) {
        try {
            if (auth.currentUser == null) return
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            val now = System.currentTimeMillis()
            db.collection("activity_logs").document().set(
                mapOf(
                    "warungId" to WARUNG_ID,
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

    suspend fun saveUserRole(
        targetEmail: String,
        displayName: String,
        role: UserRole,
        active: Boolean = true,
        actorRole: UserRole
    ): Result<Unit> {
        val cleanedEmail = targetEmail.trim().lowercase()
        val path = "users/$cleanedEmail"
        return try {
            requireUserId()
            val callerEmail = requireVerifiedEmail()
            require(cleanedEmail.contains("@") && cleanedEmail.contains(".") && cleanedEmail.length in 5..120) {
                "Format email Google tidak valid."
            }
            if (cleanedEmail == FIRST_CEO_EMAIL && (role != UserRole.CEO || !active)) {
                throw IllegalArgumentException("CEO utama tidak dapat diturunkan atau dinonaktifkan.")
            }

            val docRef = db.collection("users").document(cleanedEmail)
            val snap = docRef.get().await()
            val cleanName = displayName.trim().take(80).ifBlank { cleanedEmail.substringBefore("@") }

            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "role" to role.value,
                        "displayName" to cleanName,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logActivity("KELOLA_AKUN", "Ubah peran $cleanedEmail menjadi ${role.label} (${if (active) "Aktif" else "Nonaktif"})", actorRole)
            } else {
                docRef.set(
                    mapOf(
                        "email" to cleanedEmail,
                        "role" to role.value,
                        "displayName" to cleanName,
                        "active" to active,
                        "addedByEmail" to callerEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logActivity("KELOLA_AKUN", "Daftarkan $cleanedEmail sebagai ${role.label}", actorRole)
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
        val cleaned = targetEmail.trim().lowercase()
        val path = "users/$cleaned"
        return try {
            requireUserId()
            require(cleaned != FIRST_CEO_EMAIL) { "Akun CEO utama tidak bisa dihapus." }
            db.collection("users").document(cleaned).delete().await()
            logActivity("KELOLA_AKUN", "Hapus akses akun $cleaned", actorRole)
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
        emitNotification: Boolean = true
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
            val cleanCat = category.trim().take(40)
            val cleanNote = note.trim().take(200)
            val cleanPlat = platformName.trim().take(40)
            val cleanLampiranIds = lampiranIds.filter { it.isNotBlank() }.distinct().take(3)

            val payload = mapOf(
                "warungId" to WARUNG_ID,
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

            val detailPlat = if (cleanPlat.isNotBlank()) " [$cleanPlat]" else ""
            val staffModeSuffix = if (viaStaffMode) " (via Mode Staf)" else ""
            logActivity(
                action = when (entryKind) {
                    EntryKind.PINDAH_DANA -> "PINDAH_DANA"
                    EntryKind.PRIBADI -> "UANG_PRIBADI"
                    else -> "TAMBAH_TRANSAKSI"
                },
                detail = "${type.label} $cleanCat$detailPlat ${Formatters.formatRupiah(amount)} via ${paymentMethod.label}$staffModeSuffix",
                actorRole = actorRole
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
                    actorRole = actorRole
                )
            }

            Result.success(
                WarungTransaction(
                    id = docRef.id,
                    warungId = WARUNG_ID,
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
        actorRole: UserRole
    ): Result<Unit> {
        var docPath = "transactions/$transactionId"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val displayName = currentDisplayName()
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            validateTransactionFields(amount, category, note, receiptPhotoBase64, dateKey, transactionAtMillis)
            val cleanLampiranIds = lampiranIds.filter { it.isNotBlank() }.distinct().take(3)

            val docRef = db.collection("transactions").document(transactionId)
            docPath = docRef.path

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
            logActivity(
                "UBAH_TRANSAKSI",
                "Ubah ${type.label} $category menjadi ${Formatters.formatRupiah(amount)}",
                actorRole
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
                actorRole = actorRole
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
        emitNotification: Boolean = true
    ): Result<Unit> {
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
            logActivity("HAPUS_TRANSAKSI", "Hapus sementara: $summary", actorRole)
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
                    actorRole = actorRole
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
        actorRole: UserRole
    ): Result<Unit> {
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
            logActivity("PULIHKAN_TRANSAKSI", "Pulihkan: $summary", actorRole)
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
                actorRole = actorRole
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
            db.collection("transactions").document(transactionId).delete().await()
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
        drawerAdjustmentNet: Long = 0L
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
            val staffModeSuffix = if (viaStaffMode) " (via Mode Staf)" else ""

            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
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
                actorRole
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
                    actorRole = actorRole
                )
            }

            Result.success(
                CashClosingRecord(
                    id = docRef.id,
                    warungId = WARUNG_ID,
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
        actorRole: UserRole
    ): Result<Unit> {
        val docRef = db.collection("debts").document()
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            val cleanedName = personName.trim().take(80)
            require(cleanedName.isNotBlank()) { "Nama wajib diisi." }
            require(totalAmount in 1L..100_000_000_000L) { "Nominal harus lebih dari Rp 0." }
            val now = System.currentTimeMillis()
            val disburseLabel = if (moveCashNow && kind == DebtKind.KASBON_KARYAWAN) wallet.label else ""

            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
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

            logActivity("KASBON", "Catat ${kind.label}: $cleanedName (${Formatters.formatRupiah(totalAmount)})", actorRole)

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
                    actorRole = actorRole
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
                actorRole = actorRole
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

    fun observeQrisSetting(): Flow<QrisSettingData?> = flow {
        val uid = requireUserId()
        val path = "warung_settings/qris"
        emitAll(
            db.collection("warung_settings").document("qris")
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
        )
    }

    fun observeQrisImageBase64(): Flow<String?> =
        observeQrisSetting().map { it?.imageBase64?.takeIf { b -> b.isNotBlank() } }

    suspend fun saveQrisSetting(
        image: CompressedImageResult?,
        qrisPayload: String,
        actorRole: UserRole
    ): Result<Unit> {
        val path = "warung_settings/qris"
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
                "mimeType" to safeMime,
                "dataBase64" to base64,
                "byteSize" to byteSize,
                "qrisPayload" to cleanPayload,
                "updatedByEmail" to email,
                "updatedAtMillis" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("warung_settings").document("qris")
                .set(data)
                .await()
            logActivity(
                "QRIS",
                if (cleanPayload.isNotBlank()) "Memperbarui QRIS Dinamis Warung Nyanyak" else "Memperbarui gambar QRIS Warung Nyanyak",
                actorRole
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveQrisImage(image: CompressedImageResult, actorRole: UserRole): Result<Unit> =
        saveQrisSetting(image = image, qrisPayload = "", actorRole = actorRole)

    suspend fun saveQrisPayloadOnly(qrisPayload: String, actorRole: UserRole): Result<Unit> {
        val path = "warung_settings/qris"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val cleanPayload = qrisPayload.replace(Regex("[\\r\\n\\t]+"), "").trim()
            require(cleanPayload.length in 20..1024) { "Kode QRIS tidak valid (20–1024 karakter)." }
            val docRef = db.collection("warung_settings").document("qris")
            val existing = docRef.get().await()
            if (existing.exists()) {
                val mergeData = mapOf(
                    "qrisPayload" to cleanPayload,
                    "updatedByEmail" to email,
                    "updatedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(mergeData, SetOptions.merge()).await()
                logActivity("QRIS", "Memperbarui kode QRIS Dinamis Warung Nyanyak", actorRole)
                Result.success(Unit)
            } else {
                saveQrisSetting(image = null, qrisPayload = cleanPayload, actorRole = actorRole)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQrisImage(actorRole: UserRole): Result<Unit> {
        val path = "warung_settings/qris"
        return try {
            requireUserId()
            db.collection("warung_settings").document("qris").delete().await()
            logActivity("QRIS", "Menghapus gambar QRIS Warung Nyanyak", actorRole)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeDrawerFloat(): Flow<Long> = flow {
        val uid = requireUserId()
        val path = "warung_settings/drawer_float"
        emitAll(
            db.collection("warung_settings").document("drawer_float")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) 0L
                    else snapshot.getLong("initialAmount")?.coerceAtLeast(0L) ?: 0L
                }
                .catch { error ->
                    unwrapAndThrowFirestore(error, uid, OperationType.GET, path)
                }
        )
    }

    suspend fun saveDrawerInitialAmount(amount: Long, actorRole: UserRole): Result<Unit> {
        val path = "warung_settings/drawer_float"
        return try {
            requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName().take(80)
            require(amount in 0L..10_000_000_000L) { "Modal laci awal tidak valid." }
            db.collection("warung_settings").document("drawer_float")
                .set(
                    mapOf(
                        "warungId" to WARUNG_ID,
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
                "Atur modal laci awal menjadi ${Formatters.formatRupiah(amount)}",
                actorRole
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeDrawerMovements(role: UserRole, todayKey: String): Flow<List<DrawerMovement>> = flow {
        val uid = requireUserId()
        val path = "drawer_movements"
        val query = if (role == UserRole.STAF) {
            db.collection("drawer_movements").whereEqualTo("dateKey", todayKey)
        } else {
            db.collection("drawer_movements")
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
        actorRole: UserRole
    ): Result<Unit> {
        val docRef = db.collection("drawer_movements").document()
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName().take(80)
            val cleanedReason = reason.trim().take(160)
            require(amount in 1L..10_000_000_000L) { "Nominal harus lebih dari Rp 0." }
            require(cleanedReason.isNotBlank()) { "Alasan mutasi laci wajib diisi." }
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat mengubah Uang Laci."
            }
            val now = System.currentTimeMillis()
            docRef.set(
                mapOf(
                    "warungId" to WARUNG_ID,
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
                actorRole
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
