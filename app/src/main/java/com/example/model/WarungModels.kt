package com.example.model

import androidx.annotation.Keep
import com.example.util.Formatters
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

const val OWNER_EMAIL = "rizkirahimullah03@gmail.com"
const val FIRST_CEO_EMAIL = OWNER_EMAIL
const val WARUNG_ID = "warung_nyanyak"

enum class UserRole(val value: String, val label: String, val subtitle: String) {
    CEO(
        value = "CEO",
        label = "CEO",
        subtitle = "Akses penuh, kelola akun & peran, hapus permanen, log aktivitas, cadangan"
    ),
    OWNER(
        value = "OWNER",
        label = "Owner",
        subtitle = "Lihat & kelola transaksi, laporan, kasbon, tutup kas, ekspor & cetak"
    ),
    STAF(
        value = "STAF",
        label = "Staf",
        subtitle = "Catat pemasukan/pengeluaran, lihat saldo hari ini, tutup kas & cetak hari ini"
    );

    val canManageUsers: Boolean get() = this == CEO
    val canDeletePermanently: Boolean get() = this == CEO
    val canViewActivityLogs: Boolean get() = this == CEO
    val canBackupData: Boolean get() = this == CEO
    val canViewReportsAndHistory: Boolean get() = this == CEO || this == OWNER
    val canEditOrSoftDelete: Boolean get() = this == CEO || this == OWNER
    val canManageCategoriesAndPlatforms: Boolean get() = this == CEO || this == OWNER
    val canManageDebtsAndTransfers: Boolean get() = this == CEO || this == OWNER

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: STAF
    }
}

enum class TransactionType(val value: String, val label: String) {
    PEMASUKAN("PEMASUKAN", "Pemasukan"),
    PENGELUARAN("PENGELUARAN", "Pengeluaran");

    companion object {
        fun fromRaw(raw: String): TransactionType {
            val clean = raw.trim()
            return entries.firstOrNull {
                it.value.equals(clean, ignoreCase = true) ||
                    it.label.equals(clean, ignoreCase = true)
            } ?: PEMASUKAN
        }
    }
}

enum class PaymentMethod(val label: String, val walletTitle: String) {
    TUNAI("Tunai", "Tunai"),
    QRIS("QRIS", "QRIS"),
    TRANSFER("Transfer", "Rekening"),
    SALDO_PLATFORM("Saldo Platform", "Saldo Platform"),
    UANG_LACI("Uang Laci", "Uang Laci");

    companion object {
        val operationalMethods: List<PaymentMethod> = listOf(TUNAI, QRIS, TRANSFER, SALDO_PLATFORM)

        fun fromRaw(raw: String): PaymentMethod {
            val clean = raw.trim()
            return entries.firstOrNull {
                it.label.equals(clean, ignoreCase = true) ||
                    it.walletTitle.equals(clean, ignoreCase = true) ||
                    it.name.equals(clean, ignoreCase = true)
            } ?: TUNAI
        }
    }
}

enum class FeeInputMode(val value: String, val label: String) {
    NONE("", "Tanpa Potongan"),
    NOMINAL("NOMINAL", "Nominal (Rp)"),
    PERSEN("PERSEN", "Persen (%)");

    companion object {
        fun fromRaw(raw: String): FeeInputMode =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class EntryKind(val value: String, val label: String) {
    OPERASIONAL("OPERASIONAL", "Operasional"),
    PINDAH_DANA("PINDAH_DANA", "Pindah Dana"),
    TRANSFER_CABANG("TRANSFER_CABANG", "Transfer Antar Cabang"),
    PRIBADI("PRIBADI", "Uang Pribadi"),
    KASBON_MUTASI("KASBON_MUTASI", "Mutasi Kasbon/Utang");

    companion object {
        fun fromRaw(raw: String): EntryKind {
            val clean = raw.trim()
            return entries.firstOrNull {
                it.value.equals(clean, ignoreCase = true) ||
                    it.label.equals(clean, ignoreCase = true)
            } ?: OPERASIONAL
        }
    }
}

enum class DebtKind(val value: String, val label: String) {
    PIUTANG_PELANGGAN("PIUTANG_PELANGGAN", "Piutang Pelanggan"),
    UTANG_PEMASOK("UTANG_PEMASOK", "Utang Pemasok"),
    KASBON_KARYAWAN("KASBON_KARYAWAN", "Kasbon Karyawan");

    companion object {
        fun fromRaw(raw: String): DebtKind =
            entries.firstOrNull { it.value == raw } ?: PIUTANG_PELANGGAN
    }
}

object WarungCategories {
    val pemasukan = listOf("Makanan", "Minuman", "Pesanan", "Makol", "Lainnya")
    val pengeluaran = listOf("Bahan Baku", "Gas", "Gaji", "Listrik & Air", "Sewa", "Kemasan", "Lainnya")
    val defaultPlatforms = listOf("GoFood", "GrabFood", "ShopeeFood")

    fun forType(type: TransactionType): List<String> = when (type) {
        TransactionType.PEMASUKAN -> pemasukan
        TransactionType.PENGELUARAN -> pengeluaran
    }
}

@Keep
@IgnoreExtraProperties
data class WarungUser(
    @DocumentId val id: String = "",
    val email: String = "",
    val role: String = UserRole.STAF.value,
    val displayName: String = "",
    val active: Boolean = true,
    val cabangIds: List<String> = listOf(DEFAULT_CABANG_ID),
    val addedByEmail: String = "",
    val hasSignedIn: Boolean = false,
    val lastLoginAtMillis: Long = 0L,
    val linkedUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val userRole: UserRole
        get() = if (email.equals(FIRST_CEO_EMAIL, ignoreCase = true)) {
            UserRole.CEO
        } else {
            UserRole.fromRaw(role)
        }

    val effectiveDisplayName: String
        get() = displayName.trim().ifBlank {
            email.trim().substringBefore("@").ifBlank { "Pengguna" }
        }

    val hasEverSignedIn: Boolean
        get() = hasSignedIn || lastLoginAtMillis > 0L || linkedUid.isNotBlank() ||
            email.equals(FIRST_CEO_EMAIL, ignoreCase = true)

    val accountStatus: AccountStatus
        get() = when {
            !active && !email.equals(FIRST_CEO_EMAIL, ignoreCase = true) -> AccountStatus.NONAKTIF
            hasEverSignedIn -> AccountStatus.AKTIF
            else -> AccountStatus.BELUM_PERNAH_MASUK
        }

    fun assignedCabangIds(): List<String> {
        val clean = cabangIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        return when (userRole) {
            UserRole.CEO -> clean
            UserRole.OWNER -> clean.ifEmpty { listOf(DEFAULT_CABANG_ID) }
            UserRole.STAF -> listOf(clean.firstOrNull() ?: DEFAULT_CABANG_ID)
        }
    }

    fun canAccessCabang(cabangId: String): Boolean {
        if (userRole == UserRole.CEO) return true
        val normalized = cabangId.ifBlank { DEFAULT_CABANG_ID }
        return normalized in assignedCabangIds()
    }
}

@Keep
@IgnoreExtraProperties
data class MakolPlatform(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val name: String = "",
    val hidden: Boolean = false,
    val createdByUid: String = "",
    val createdByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WarungCategory(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val name: String = "",
    val type: String = TransactionType.PEMASUKAN.value,
    val hidden: Boolean = false,
    val sortOrder: Int = 0,
    val createdByUid: String = "",
    val createdByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val transactionType: TransactionType
        get() = TransactionType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class WarungTransaction(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val createdByRole: String = UserRole.CEO.value,
    val updatedByEmail: String = "",
    val updatedByName: String = "",
    val entryKind: String = EntryKind.OPERASIONAL.value,
    val type: String = TransactionType.PEMASUKAN.value,
    val amount: Long = 0L, // Pemasukan bersih (untuk Makol = grossAmount - platformFee)
    val grossAmount: Long = 0L,
    val platformFee: Long = 0L,
    val platformName: String = "",
    val feeInputMode: String = FeeInputMode.NONE.value,
    val feeInputValue: Long = 0L,
    val category: String = "Makanan",
    val paymentMethod: String = PaymentMethod.TUNAI.label,
    val targetPaymentMethod: String = "",
    val note: String = "",
    val receiptPhotoBase64: String = "",
    val lampiranIds: List<String> = emptyList(),
    val viaStaffMode: Boolean = false,
    val dateKey: String = "",
    val transactionAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val deletedAtMillis: Long = 0L,
    val deletedByEmail: String = "",
    val deletedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val transactionType: TransactionType
        get() = TransactionType.fromRaw(type)

    val paymentMethodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)

    val targetPaymentMethodEnum: PaymentMethod?
        get() = if (targetPaymentMethod.isBlank()) null else PaymentMethod.fromRaw(targetPaymentMethod)

    val entryKindEnum: EntryKind
        get() = EntryKind.fromRaw(entryKind)

    val feeModeEnum: FeeInputMode
        get() = FeeInputMode.fromRaw(feeInputMode)

    val isMakol: Boolean
        get() = category.equals("Makol", ignoreCase = true) || platformName.isNotBlank() || platformFee > 0L

    val effectiveGrossAmount: Long
        get() = if (grossAmount > 0L) grossAmount else (amount + platformFee)

    val softDeleted: Boolean
        get() = deletedAtMillis > 0L

    val recorderDisplayName: String
        get() = createdByName.ifBlank { createdByEmail.substringBefore("@").ifBlank { "Pengguna" } }

    val editorDisplayName: String
        get() = updatedByName.ifBlank { updatedByEmail.substringBefore("@") }

    val hasAttachments: Boolean
        get() = lampiranIds.isNotEmpty() || receiptPhotoBase64.isNotBlank()

    val attachmentCount: Int
        get() = lampiranIds.size + if (receiptPhotoBase64.isNotBlank()) 1 else 0

    val effectiveCabangId: String
        get() = cabangId.ifBlank { DEFAULT_CABANG_ID }
}

/**
 * Helper deserialisasi & normalisasi transaksi tahan banting terhadap dokumen lama:
 * - Nominal bertipe teks bertitik/berspasi (mis. "1.000.000" atau "Rp 300 000") diubah jadi Long.
 * - `type` dan `entryKind` dinormalisasi tanpa membedakan huruf besar/kecil.
 * - `cabangId` kosong/hilang dianggap milik `cabang_1`.
 * - `dateKey` divalidasi `yyyy-MM-dd` dan dihitung ulang memakai zona waktu Asia/Jakarta bila kosong.
 */
object TransactionParsing {
    private val DATE_KEY_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun parseAmountLong(raw: Any?): Long = when (raw) {
        null -> 0L
        is Long -> raw
        is Int -> raw.toLong()
        is Short -> raw.toLong()
        is Byte -> raw.toLong()
        is Double -> if (raw.isFinite()) kotlin.math.round(raw).toLong() else 0L
        is Float -> if (raw.isFinite()) kotlin.math.round(raw.toDouble()).toLong() else 0L
        is Number -> raw.toLong()
        is String -> parseFormattedAmountString(raw)
        else -> 0L
    }

    fun parseFormattedAmountString(raw: String): Long {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0L
        val isNegative = trimmed.startsWith("-")
        // Abaikan pemisah ribuan titik/spasi/koma serta awalan "Rp"
        val digitsOnly = buildString {
            for (ch in trimmed) {
                if (ch in '0'..'9') append(ch)
            }
        }
        val value = digitsOnly.toLongOrNull() ?: return 0L
        return if (isNegative) -value else value
    }

    fun normalizeDateKey(raw: String?, fallbackMillis: Long): String {
        val clean = raw?.trim().orEmpty()
        if (DATE_KEY_REGEX.matches(clean)) return clean
        val millis = if (fallbackMillis > 0L) fallbackMillis else System.currentTimeMillis()
        return Formatters.dateKeyFromMillis(millis)
    }

    fun normalizeCabangId(raw: String?): String =
        raw?.trim().orEmpty().ifBlank { DEFAULT_CABANG_ID }

    fun fromDocumentSnapshot(doc: DocumentSnapshot): WarungTransaction? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        val rawCreatedAt = data["createdAt"] as? Timestamp
        val rawUpdatedAt = data["updatedAt"] as? Timestamp
        val fallbackMillis = parseAmountLong(data["transactionAtMillis"]).let {
            if (it > 0L) it else rawCreatedAt?.toDate()?.time ?: 0L
        }
        val rawDateKey = data["dateKey"] as? String
        val normalizedDateKey = normalizeDateKey(rawDateKey, fallbackMillis)
        val rawLampiran = (data["lampiranIds"] as? List<*>)
            ?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } }
            ?: emptyList()
        val parsedType = TransactionType.fromRaw((data["type"] as? String).orEmpty())
        val parsedEntryKind = EntryKind.fromRaw((data["entryKind"] as? String).orEmpty())
        val parsedMethod = PaymentMethod.fromRaw((data["paymentMethod"] as? String).orEmpty())
        val rawTargetMethod = (data["targetPaymentMethod"] as? String).orEmpty().trim()
        val parsedTarget = if (rawTargetMethod.isBlank()) "" else PaymentMethod.fromRaw(rawTargetMethod).label

        return WarungTransaction(
            id = doc.id,
            warungId = (data["warungId"] as? String).orEmpty().ifBlank { WARUNG_ID },
            cabangId = normalizeCabangId(data["cabangId"] as? String),
            createdByUid = (data["createdByUid"] as? String).orEmpty(),
            createdByEmail = (data["createdByEmail"] as? String).orEmpty(),
            createdByName = (data["createdByName"] as? String).orEmpty(),
            createdByRole = (data["createdByRole"] as? String).orEmpty().ifBlank { UserRole.CEO.value },
            updatedByEmail = (data["updatedByEmail"] as? String).orEmpty(),
            updatedByName = (data["updatedByName"] as? String).orEmpty(),
            entryKind = parsedEntryKind.value,
            type = parsedType.value,
            amount = parseAmountLong(data["amount"]).coerceAtLeast(0L),
            grossAmount = parseAmountLong(data["grossAmount"]).coerceAtLeast(0L),
            platformFee = parseAmountLong(data["platformFee"]).coerceAtLeast(0L),
            platformName = (data["platformName"] as? String).orEmpty(),
            feeInputMode = (data["feeInputMode"] as? String).orEmpty(),
            feeInputValue = parseAmountLong(data["feeInputValue"]).coerceAtLeast(0L),
            category = (data["category"] as? String).orEmpty().ifBlank { "Lainnya" },
            paymentMethod = parsedMethod.label,
            targetPaymentMethod = parsedTarget,
            note = (data["note"] as? String).orEmpty(),
            receiptPhotoBase64 = (data["receiptPhotoBase64"] as? String).orEmpty(),
            lampiranIds = rawLampiran,
            viaStaffMode = (data["viaStaffMode"] as? Boolean) ?: false,
            dateKey = normalizedDateKey,
            transactionAtMillis = fallbackMillis,
            updatedAtMillis = parseAmountLong(data["updatedAtMillis"]).coerceAtLeast(0L),
            deletedAtMillis = parseAmountLong(data["deletedAtMillis"]).coerceAtLeast(0L),
            deletedByEmail = (data["deletedByEmail"] as? String).orEmpty(),
            deletedByName = (data["deletedByName"] as? String).orEmpty(),
            createdAt = rawCreatedAt,
            updatedAt = rawUpdatedAt
        )
    }
}

@Keep
@IgnoreExtraProperties
data class WarungAttachment(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val parentKind: String = "TRANSACTION",
    val category: String = "",
    val mimeType: String = "image/jpeg",
    val dataBase64: String = "",
    val byteSize: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val dateKey: String = "",
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CashClosingRecord(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val dateKey: String = "",
    val openingCash: Long = 0L,
    val cashInToday: Long = 0L,
    val cashOutToday: Long = 0L,
    val drawerInitial: Long = 0L,
    val drawerAdjustmentNet: Long = 0L,
    val expectedCash: Long = 0L,
    val actualCash: Long = 0L,
    val difference: Long = 0L,
    val note: String = "",
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val viaStaffMode: Boolean = false,
    val recordedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class DrawerMovementKind(val value: String, val label: String) {
    TAMBAH("TAMBAH", "Tambah ke Laci"),
    AMBIL("AMBIL", "Ambil dari Laci");

    companion object {
        fun fromRaw(raw: String): DrawerMovementKind =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: TAMBAH
    }
}

@Keep
@IgnoreExtraProperties
data class DrawerMovement(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val kind: String = DrawerMovementKind.TAMBAH.value,
    val amount: Long = 0L,
    val reason: String = "",
    val dateKey: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorName: String = "",
    val actorRole: String = UserRole.CEO.value,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val kindEnum: DrawerMovementKind
        get() = DrawerMovementKind.fromRaw(kind)

    val signedAmount: Long
        get() = if (kindEnum == DrawerMovementKind.TAMBAH) amount else -amount
}

@Keep
@IgnoreExtraProperties
data class DrawerFloatSetting(
    @DocumentId val id: String = "drawer_float",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val initialAmount: Long = 0L,
    val updatedByEmail: String = "",
    val updatedByName: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ResolvedDailyDrawerModal(
    val dateKey: String,
    val amount: Long,
    val isExplicitForDate: Boolean,
    val sourceDateKey: String? = null,
    val note: String = "",
    val record: DailyDrawerModal? = null
)

@Keep
@IgnoreExtraProperties
data class DailyDrawerModal(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val dateKey: String = "",
    val modalAwal: Long = 0L,
    val note: String = "",
    val updatedByUid: String = "",
    val updatedByEmail: String = "",
    val updatedByName: String = "",
    val updatedByRole: String = UserRole.CEO.value,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: UserRole
        get() = UserRole.fromRaw(updatedByRole)

    val effectiveCabangId: String
        get() = cabangId.ifBlank { DEFAULT_CABANG_ID }

    companion object {
        fun docId(cabangId: String, dateKey: String): String {
            val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
                .let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
            return "${safeCabang}_${dateKey}"
        }

        /**
         * Resolves the effective drawer opening modal for [targetDateKey] within [cabangId].
         * - If an explicit record exists for [targetDateKey], returns it directly.
         * - Otherwise inherits the most recent earlier record (`dateKey < targetDateKey`) for the same branch.
         * - Otherwise falls back to [legacyFallbackAmount].
         */
        fun resolveForDate(
            records: List<DailyDrawerModal>,
            cabangId: String,
            targetDateKey: String,
            legacyFallbackAmount: Long = 0L
        ): ResolvedDailyDrawerModal {
            val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
                .let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
            val branchRecords = records.filter { it.effectiveCabangId == safeCabang }
            val exact = branchRecords.firstOrNull { it.dateKey == targetDateKey }
            if (exact != null) {
                return ResolvedDailyDrawerModal(
                    dateKey = targetDateKey,
                    amount = exact.modalAwal.coerceAtLeast(0L),
                    isExplicitForDate = true,
                    sourceDateKey = exact.dateKey,
                    note = exact.note,
                    record = exact
                )
            }
            val inherited = branchRecords
                .filter { it.dateKey < targetDateKey }
                .maxByOrNull { it.dateKey }
            if (inherited != null) {
                return ResolvedDailyDrawerModal(
                    dateKey = targetDateKey,
                    amount = inherited.modalAwal.coerceAtLeast(0L),
                    isExplicitForDate = false,
                    sourceDateKey = inherited.dateKey,
                    note = "",
                    record = inherited
                )
            }
            return ResolvedDailyDrawerModal(
                dateKey = targetDateKey,
                amount = legacyFallbackAmount.coerceAtLeast(0L),
                isExplicitForDate = false,
                sourceDateKey = null,
                note = "",
                record = null
            )
        }
    }
}

data class DebtPaymentEntry(
    val id: String = "",
    val amount: Long = 0L,
    val paymentMethod: String = PaymentMethod.TUNAI.label,
    val dateKey: String = "",
    val note: String = "",
    val recordedByName: String = "",
    val recordedAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class DebtRecord(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val kind: String = DebtKind.PIUTANG_PELANGGAN.value,
    val personName: String = "",
    val phone: String = "",
    val totalAmount: Long = 0L,
    val paidAmount: Long = 0L,
    val dueDateKey: String = "",
    val note: String = "",
    val settled: Boolean = false,
    val disburseWallet: String = "",
    val paymentsJson: String = "[]",
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val debtKind: DebtKind
        get() = DebtKind.fromRaw(kind)

    val effectiveCabangId: String
        get() = cabangId.ifBlank { DEFAULT_CABANG_ID }

    val remainingAmount: Long
        get() = (totalAmount - paidAmount).coerceAtLeast(0L)

    fun parsePayments(): List<DebtPaymentEntry> {
        return try {
            val arr = JSONArray(paymentsJson.ifBlank { "[]" })
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        DebtPaymentEntry(
                            id = obj.optString("id"),
                            amount = obj.optLong("amount", 0L),
                            paymentMethod = obj.optString("paymentMethod", PaymentMethod.TUNAI.label),
                            dateKey = obj.optString("dateKey"),
                            note = obj.optString("note"),
                            recordedByName = obj.optString("recordedByName"),
                            recordedAtMillis = obj.optLong("recordedAtMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        fun encodePayments(entries: List<DebtPaymentEntry>): String {
            val arr = JSONArray()
            entries.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("amount", item.amount)
                        put("paymentMethod", item.paymentMethod)
                        put("dateKey", item.dateKey)
                        put("note", item.note)
                        put("recordedByName", item.recordedByName)
                        put("recordedAtMillis", item.recordedAtMillis)
                    }
                )
            }
            return arr.toString()
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ActivityLogEntry(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val cabangName: String = "",
    val action: String = "",
    val detail: String = "",
    val actorEmail: String = "",
    val actorName: String = "",
    val actorRole: String = UserRole.STAF.value,
    val timestampMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val roleEnum: UserRole
        get() = UserRole.fromRaw(actorRole)
}

enum class NotificationKind(val value: String, val label: String) {
    NEW_TX("NEW_TX", "Pemasukan & Pengeluaran Baru"),
    EDIT_TX("EDIT_TX", "Transaksi Diubah"),
    DELETE_TX("DELETE_TX", "Transaksi Dihapus"),
    RESTORE_TX("RESTORE_TX", "Transaksi Dipulihkan"),
    DEBT_DUE("DEBT_DUE", "Kasbon Jatuh Tempo"),
    CASH_CLOSING_DIFF("CASH_CLOSING_DIFF", "Selisih Tutup Kas"),
    SCHEDULED_ORDER_REMINDER("SCHEDULED_ORDER_REMINDER", "Pengingat Pesanan Terjadwal"),
    LOW_STOCK("LOW_STOCK", "Stok Bahan Menipis"),
    DAILY_DIGEST("DAILY_DIGEST", "Ringkasan Harian");

    val isFinancial: Boolean
        get() = this != SCHEDULED_ORDER_REMINDER && this != LOW_STOCK

    companion object {
        fun fromRaw(raw: String): NotificationKind =
            entries.firstOrNull { it.value == raw } ?: NEW_TX
    }
}

enum class NotificationTargetKind(val value: String) {
    TRANSACTION("TRANSACTION"),
    DEBT("DEBT"),
    CASH_CLOSING("CASH_CLOSING"),
    SCHEDULED_ORDER("SCHEDULED_ORDER"),
    STOCK("STOCK"),
    SUMMARY("SUMMARY");

    companion object {
        fun fromRaw(raw: String): NotificationTargetKind =
            entries.firstOrNull { it.value == raw } ?: TRANSACTION
    }
}

@Keep
@IgnoreExtraProperties
data class WarungNotification(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val cabangName: String = "",
    val kind: String = NotificationKind.NEW_TX.value,
    val title: String = "",
    val prefixText: String = "",
    val amount: Long = 0L,
    val suffixText: String = "",
    val targetKind: String = NotificationTargetKind.TRANSACTION.value,
    val targetId: String = "",
    val actorEmail: String = "",
    val actorName: String = "",
    val actorRole: String = UserRole.CEO.value,
    val readByEmails: List<String> = emptyList(),
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val kindEnum: NotificationKind
        get() = NotificationKind.fromRaw(kind)

    val targetKindEnum: NotificationTargetKind
        get() = NotificationTargetKind.fromRaw(targetKind)

    fun isReadBy(email: String): Boolean =
        readByEmails.any { it.equals(email.trim(), ignoreCase = true) }

    fun formattedBody(showNominal: Boolean): String {
        if (kindEnum == NotificationKind.SCHEDULED_ORDER_REMINDER) {
            return listOf(prefixText.trim(), suffixText.trim())
                .filter { it.isNotBlank() }
                .joinToString(" ")
        }
        val nominalText = if (showNominal) {
            com.example.util.Formatters.formatRupiahNoSpace(amount)
        } else {
            "Rp •••••"
        }
        val body = listOf(prefixText.trim(), nominalText, suffixText.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
        return if (cabangName.isNotBlank() && !body.startsWith(cabangName, ignoreCase = true)) {
            "$cabangName • $body"
        } else {
            body
        }
    }

    val effectiveCabangId: String
        get() = cabangId.ifBlank { DEFAULT_CABANG_ID }
}

@Keep
@IgnoreExtraProperties
data class NotificationPreferences(
    @DocumentId val id: String = "",
    val email: String = "",
    val enableNewTx: Boolean = true,
    val enableEditDeleteTx: Boolean = true,
    val enableDebtDue: Boolean = true,
    val enableCashClosingDiff: Boolean = true,
    val enableScheduledOrder: Boolean = true,
    val showNominalInNotification: Boolean = false,
    val dndEnabled: Boolean = false,
    val dndStart: String = "22:00",
    val dndEnd: String = "06:00",
    val soundEnabled: Boolean = true,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isEnabledFor(kind: NotificationKind): Boolean = when (kind) {
        NotificationKind.NEW_TX -> enableNewTx
        NotificationKind.EDIT_TX, NotificationKind.DELETE_TX, NotificationKind.RESTORE_TX -> enableEditDeleteTx
        NotificationKind.DEBT_DUE -> enableDebtDue
        NotificationKind.CASH_CLOSING_DIFF -> enableCashClosingDiff
        NotificationKind.SCHEDULED_ORDER_REMINDER -> enableScheduledOrder
        NotificationKind.LOW_STOCK -> enableCashClosingDiff
        NotificationKind.DAILY_DIGEST -> enableNewTx
    }

    fun isInDndWindow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!dndEnabled) return false
        val startMin = parseMinutesOfDay(dndStart) ?: return false
        val endMin = parseMinutesOfDay(dndEnd) ?: return false
        if (startMin == endMin) return false
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Jakarta")).apply {
            timeInMillis = nowMillis
        }
        val currentMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        return if (startMin < endMin) {
            currentMin in startMin until endMin
        } else {
            // Rentang lintas tengah malam (mis. 22:00 - 06:00)
            currentMin >= startMin || currentMin < endMin
        }
    }

    companion object {
        fun parseMinutesOfDay(hhmm: String): Int? {
            val match = Regex("^(\\d{1,2}):(\\d{2})$").find(hhmm.trim()) ?: return null
            val h = match.groupValues[1].toIntOrNull() ?: return null
            val m = match.groupValues[2].toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return h * 60 + m
        }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AccessStatus {
    data object Checking : AccessStatus
    data class Authorized(
        val currentUser: WarungUser,
        val role: UserRole
    ) : AccessStatus
    data class Denied(
        val email: String,
        val message: String
    ) : AccessStatus
    data class Error(val message: String) : AccessStatus
}
