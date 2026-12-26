package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CustomerRecord(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val note: String = "",
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupplierRecord(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val name: String = "",
    val contact: String = "",
    val address: String = "",
    val debtAmount: Long = 0L,
    val note: String = "",
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockItem(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val name: String = "",
    val unit: String = "pcs",
    val qty: Int = 0,
    val qtyDecimal: Double = -1.0,
    val minQty: Int = 5,
    val unitCost: Long = 0L,
    val menuId: String = "",
    val note: String = "",
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveQty: Double get() = if (qtyDecimal >= 0.0) qtyDecimal else qty.toDouble()
    val isLow: Boolean get() = effectiveQty <= minQty.toDouble()
    val isDepleted: Boolean get() = effectiveQty <= 0.0
}

@Keep
@IgnoreExtraProperties
data class ReturnRecord(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val itemName: String = "",
    val qty: Int = 1,
    val refundAmount: Long = 0L,
    val refundWallet: String = PaymentMethod.TUNAI.label,
    val reason: String = "",
    val dateKey: String = "",
    val linkedTransactionId: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DiscountPromo(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val name: String = "",
    val mode: String = DiscountMode.NOMINAL.value,
    val value: Long = 0L,
    val startDateKey: String = "",
    val endDateKey: String = "",
    val targetMenuName: String = "",
    val active: Boolean = true,
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val modeEnum: DiscountMode get() = DiscountMode.fromRaw(mode)

    fun isActiveOn(todayKey: String): Boolean {
        if (!active) return false
        if (startDateKey.isNotBlank() && todayKey < startDateKey) return false
        if (endDateKey.isNotBlank() && todayKey > endDateKey) return false
        return true
    }

    fun calculateDiscount(subtotal: Long): Long {
        if (subtotal <= 0L || value <= 0L) return 0L
        return when (modeEnum) {
            DiscountMode.NONE -> 0L
            DiscountMode.PERSEN -> (subtotal * value.coerceIn(0L, 100L) / 100L).coerceIn(0L, subtotal)
            DiscountMode.NOMINAL -> value.coerceIn(0L, subtotal)
        }
    }
}
