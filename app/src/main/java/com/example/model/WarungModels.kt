package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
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
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.value == raw } ?: PEMASUKAN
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

        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull {
                it.label.equals(raw, ignoreCase = true) ||
                    it.walletTitle.equals(raw, ignoreCase = true)
            } ?: TUNAI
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
        fun fromRaw(raw: String): EntryKind =
            entries.firstOrNull { it.value == raw } ?: OPERASIONAL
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val userRole: UserRole
        get() = if (email.equals(FIRST_CEO_EMAIL, ignoreCase = true)) {
            UserRole.CEO
        } else {
            UserRole.fromRaw(role)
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
    SCHEDULED_ORDER_REMINDER("SCHEDULED_ORDER_REMINDER", "Pengingat Pesanan Terjadwal");

    val isFinancial: Boolean
        get() = this != SCHEDULED_ORDER_REMINDER

    companion object {
        fun fromRaw(raw: String): NotificationKind =
            entries.firstOrNull { it.value == raw } ?: NEW_TX
    }
}

enum class NotificationTargetKind(val value: String) {
    TRANSACTION("TRANSACTION"),
    DEBT("DEBT"),
    CASH_CLOSING("CASH_CLOSING"),
    SCHEDULED_ORDER("SCHEDULED_ORDER");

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
