package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val DEFAULT_CABANG_ID = "cabang_1"
const val SECOND_CABANG_ID = "cabang_2"
const val ALL_CABANG_ID = "SEMUA_CABANG"
const val DEFAULT_CABANG_NAME = "Cabang 1"
const val SECOND_CABANG_NAME = "Cabang 2"

@Keep
@IgnoreExtraProperties
data class Cabang(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val nama: String = "",
    val alamat: String = "",
    val telepon: String = "",
    val kepalaStruk: String = "",
    val aktif: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveId: String get() = id.ifBlank { DEFAULT_CABANG_ID }
    val displayName: String get() = nama.ifBlank { "Cabang" }
    val effectiveReceiptHeader: String
        get() = kepalaStruk.ifBlank { "Warung Nyanyak - $displayName" }

    companion object {
        val defaultPrimary = Cabang(
            id = DEFAULT_CABANG_ID,
            nama = DEFAULT_CABANG_NAME,
            kepalaStruk = "Warung Nyanyak - Cabang 1",
            aktif = true
        )
        val defaultSecondary = Cabang(
            id = SECOND_CABANG_ID,
            nama = SECOND_CABANG_NAME,
            kepalaStruk = "Warung Nyanyak - Cabang 2",
            aktif = true
        )
    }
}

@Keep
@IgnoreExtraProperties
data class MenuCabangOverride(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val menuId: String = "",
    val cabangId: String = DEFAULT_CABANG_ID,
    val enabled: Boolean = true,
    val sellPriceOverride: Long = 0L, // 0 = ikut harga umum di dokumen menu
    val available: Boolean = true,
    val trackStock: Boolean = false,
    val stockQty: Int = 0,
    val lowStockThreshold: Int = 5,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun docId(menuId: String, cabangId: String): String =
            "${menuId.trim()}__${cabangId.trim()}"
    }
}

@Keep
@IgnoreExtraProperties
data class MenuCostCabang(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val menuId: String = "",
    val cabangId: String = DEFAULT_CABANG_ID,
    val costPrice: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun docId(menuId: String, cabangId: String): String =
            "${menuId.trim()}__${cabangId.trim()}"
    }
}

enum class TransferItemKind(val value: String, val label: String) {
    UANG("UANG", "Uang"),
    BARANG("BARANG", "Barang / Bahan");

    companion object {
        fun fromRaw(raw: String): TransferItemKind =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: UANG
    }
}

@Keep
@IgnoreExtraProperties
data class InterBranchTransfer(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val fromCabangId: String = DEFAULT_CABANG_ID,
    val fromCabangName: String = DEFAULT_CABANG_NAME,
    val toCabangId: String = SECOND_CABANG_ID,
    val toCabangName: String = SECOND_CABANG_NAME,
    val fromWallet: String = PaymentMethod.TUNAI.label,
    val toWallet: String = PaymentMethod.TUNAI.label,
    val amount: Long = 0L,
    val paidAmount: Long = 0L,
    val settled: Boolean = false,
    val itemKind: String = TransferItemKind.UANG.value,
    val reason: String = "",
    val fromTxId: String = "",
    val toTxId: String = "",
    val dateKey: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorName: String = "",
    val actorRole: String = UserRole.CEO.value,
    val createdAtMillis: Long = 0L,
    val settledAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val itemKindEnum: TransferItemKind get() = TransferItemKind.fromRaw(itemKind)
    val fromWalletEnum: PaymentMethod get() = PaymentMethod.fromRaw(fromWallet)
    val toWalletEnum: PaymentMethod get() = PaymentMethod.fromRaw(toWallet)
    val remainingAmount: Long get() = (amount - paidAmount).coerceAtLeast(0L)
}
