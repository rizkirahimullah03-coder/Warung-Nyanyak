package com.example.data

import com.example.model.ALL_CABANG_ID
import com.example.model.CardAppearanceSetting
import com.example.model.CardAppearanceTarget
import com.example.model.DEFAULT_CABANG_ID
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CardAppearanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun email(): String = auth.currentUser?.email?.trim()?.lowercase().orEmpty()

    private fun cleanCabang(cabangId: String): String =
        if (cabangId == ALL_CABANG_ID || cabangId.isBlank()) DEFAULT_CABANG_ID else cabangId.trim()

    /**
     * Mengamati pengaturan kartu secara real-time:
     * bila ada override khusus cabang (applyToAllBranches == false), pakai dokumen cabang;
     * selain itu pakai dokumen global.
     */
    fun observe(
        target: CardAppearanceTarget,
        cabangId: String
    ): Flow<CardAppearanceSetting?> {
        val safeCabang = cleanCabang(cabangId)
        val branchRef = db.collection("warung_settings").document(target.branchDocId(safeCabang))
        val globalRef = db.collection("warung_settings").document(target.globalDocId)

        val branchFlow = branchRef.snapshots()
            .map { snap -> parseSnap(snap) }
            .catch { emit(null) }
        val globalFlow = globalRef.snapshots()
            .map { snap -> parseSnap(snap) }
            .catch { emit(null) }

        return combine(branchFlow, globalFlow) { branch, global ->
            when {
                branch != null && !branch.applyToAllBranches -> branch
                global != null -> global
                else -> branch
            }
        }
    }

    private fun parseSnap(snap: DocumentSnapshot): CardAppearanceSetting? {
        if (!snap.exists()) return null
        return try {
            snap.toObject(CardAppearanceSetting::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun save(
        target: CardAppearanceTarget,
        setting: CardAppearanceSetting
    ): Result<CardAppearanceSetting> = runCatching {
        val actorEmail = email()
        val now = System.currentTimeMillis()
        val safeCabang = cleanCabang(setting.cabangId)
        require(setting.photoBase64.length <= CardAppearanceSetting.MAX_PHOTO_BASE64_LENGTH) {
            "Ukuran foto melebihi batas penyimpanan. Coba pilih foto lain."
        }
        val clean = setting.copy(
            cabangId = safeCabang,
            customHex = setting.safeCustomHex,
            dimPercent = setting.safeDimPercent,
            photoCropOffsetX = setting.safeOffsetX.toDouble(),
            photoCropOffsetY = setting.safeOffsetY.toDouble(),
            photoZoom = setting.safeZoom.toDouble(),
            updatedByEmail = actorEmail,
            updatedAtMillis = now
        )
        val payload = clean.toFirestoreMap(actorEmail, now) + mapOf("updatedAt" to FieldValue.serverTimestamp())
        val docId = target.docIdFor(safeCabang, clean.applyToAllBranches)
        db.collection("warung_settings").document(docId).set(payload).await()
        if (clean.applyToAllBranches) {
            // Hapus override cabang ini agar semua cabang konsisten memakai tampilan global
            try {
                db.collection("warung_settings").document(target.branchDocId(safeCabang)).delete().await()
            } catch (_: Exception) {
            }
        }
        clean
    }

    suspend fun reset(
        target: CardAppearanceTarget,
        cabangId: String,
        allBranches: Boolean
    ): Result<Unit> = runCatching {
        val safeCabang = cleanCabang(cabangId)
        val docId = target.docIdFor(safeCabang, allBranches)
        db.collection("warung_settings").document(docId).delete().await()
        if (allBranches) {
            try {
                db.collection("warung_settings").document(target.branchDocId(safeCabang)).delete().await()
            } catch (_: Exception) {
            }
        }
    }
}
