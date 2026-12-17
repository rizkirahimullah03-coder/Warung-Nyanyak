package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

const val OWNER_EMAIL = "rizkirahimullah03@gmail.com"
const val WARUNG_ID = "warung_nyanyak"
const val WARUNG_CONFIG_DOC_ID = "main"
const val MAX_ALLOWED_EMAILS = 2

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
    TRANSFER("Transfer", "Rekening");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.walletTitle.equals(raw, ignoreCase = true) }
                ?: TUNAI
    }
}

enum class EntryKind(val value: String, val label: String) {
    OPERASIONAL("OPERASIONAL", "Operasional"),
    PINDAH_DANA("PINDAH_DANA", "Pindah Dana"),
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
    val pemasukan = listOf("Makanan", "Minuman", "Pesanan", "Lainnya")
    val pengeluaran = listOf("Bahan Baku", "Gas", "Gaji", "Listrik & Air", "Sewa", "Kemasan", "Lainnya")

    fun forType(type: TransactionType): List<String> = when (type) {
        TransactionType.PEMASUKAN -> pemasukan
        TransactionType.PENGELUARAN -> pengeluaran
    }
}

@Keep
@IgnoreExtraProperties
data class WarungConfig(
    @DocumentId val id: String = "",
    val ownerEmail: String = OWNER_EMAIL,
    val allowedEmails: List<String> = listOf(OWNER_EMAIL),
    val warungName: String = "Warung Nyanyak",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WarungCategory(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val allowedEmails: List<String> = listOf(OWNER_EMAIL),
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
    val allowedEmails: List<String> = listOf(OWNER_EMAIL),
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val updatedByEmail: String = "",
    val updatedByName: String = "",
    val entryKind: String = EntryKind.OPERASIONAL.value,
    val type: String = TransactionType.PEMASUKAN.value,
    val amount: Long = 0L,
    val category: String = "Makanan",
    val paymentMethod: String = PaymentMethod.TUNAI.label,
    val targetPaymentMethod: String = "",
    val note: String = "",
    val receiptPhotoBase64: String = "",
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

    val softDeleted: Boolean
        get() = deletedAtMillis > 0L

    val recorderDisplayName: String
        get() = createdByName.ifBlank { createdByEmail.substringBefore("@").ifBlank { "Pengguna" } }

    val editorDisplayName: String
        get() = updatedByName.ifBlank { updatedByEmail.substringBefore("@") }
}

@Keep
@IgnoreExtraProperties
data class CashClosingRecord(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val allowedEmails: List<String> = listOf(OWNER_EMAIL),
    val dateKey: String = "",
    val openingCash: Long = 0L,
    val cashInToday: Long = 0L,
    val cashOutToday: Long = 0L,
    val expectedCash: Long = 0L,
    val actualCash: Long = 0L,
    val difference: Long = 0L,
    val note: String = "",
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val recordedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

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
    val allowedEmails: List<String> = listOf(OWNER_EMAIL),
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

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AccessStatus {
    data object Checking : AccessStatus
    data class Authorized(
        val config: WarungConfig,
        val isOwner: Boolean
    ) : AccessStatus
    data class Denied(
        val email: String,
        val message: String
    ) : AccessStatus
    data class Error(val message: String) : AccessStatus
}
