package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val OWNER_EMAIL = "rizkirahimullah03@gmail.com"
const val WARUNG_ID = "warung_nyanyak"
const val WARUNG_CONFIG_DOC_ID = "main"

enum class TransactionType(val value: String, val label: String) {
    PEMASUKAN("PEMASUKAN", "Pemasukan"),
    PENGELUARAN("PENGELUARAN", "Pengeluaran");

    companion object {
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.value == raw } ?: PEMASUKAN
    }
}

enum class PaymentMethod(val label: String) {
    TUNAI("Tunai"),
    QRIS("QRIS"),
    TRANSFER("Transfer");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.label == raw } ?: TUNAI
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
data class WarungTransaction(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val allowedEmails: List<String> = listOf(OWNER_EMAIL),
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val type: String = TransactionType.PEMASUKAN.value,
    val amount: Long = 0L,
    val category: String = "Makanan",
    val paymentMethod: String = PaymentMethod.TUNAI.label,
    val note: String = "",
    val dateKey: String = "",
    val transactionAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val transactionType: TransactionType
        get() = TransactionType.fromRaw(type)

    val paymentMethodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)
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
