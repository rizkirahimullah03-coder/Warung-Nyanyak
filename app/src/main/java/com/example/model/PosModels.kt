package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

object DefaultMenuCategories {
    val initial = listOf("Makanan", "Minuman", "Paket", "Tambahan")
}

@Keep
@IgnoreExtraProperties
data class MenuCategory(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val name: String = "",
    val hidden: Boolean = false,
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class MenuOptionChoice(
    val label: String = "",
    val extraPrice: Long = 0L
)

data class MenuOptionGroup(
    val title: String = "",
    val multiSelect: Boolean = false,
    val options: List<MenuOptionChoice> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class MenuItem(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val name: String = "",
    val category: String = "Makanan",
    val sellPrice: Long = 0L,
    val available: Boolean = true,
    val favorite: Boolean = false,
    val bestSeller: Boolean = false,
    val trackStock: Boolean = false,
    val stockQty: Int = 0,
    val lowStockThreshold: Int = 5,
    val foto: String = "",
    val thumbBase64: String = "",
    val photoBase64: String = "",
    val variantsJson: String = "[]",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectivePhotoBase64: String
        get() = foto.ifBlank { photoBase64 }

    /** Foto ringan untuk daftar menu & Kasir (memprioritaskan thumbnail 200 px < 20 KB). */
    val listThumbBase64: String
        get() = thumbBase64.ifBlank { effectivePhotoBase64 }

    val isLowStock: Boolean
        get() = available && trackStock && stockQty in 1..lowStockThreshold

    val isOutOfStock: Boolean
        get() = !available || (trackStock && stockQty <= 0)

    fun withBranchOverride(override: MenuCabangOverride?): MenuItem {
        if (override == null) return this
        return copy(
            sellPrice = if (override.sellPriceOverride > 0L) override.sellPriceOverride else sellPrice,
            available = override.available,
            trackStock = override.trackStock,
            stockQty = override.stockQty,
            lowStockThreshold = override.lowStockThreshold
        )
    }

    fun parseVariantGroups(): List<MenuOptionGroup> {
        return try {
            val arr = JSONArray(variantsJson.ifBlank { "[]" })
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    if (title.isBlank()) continue
                    val multiSelect = obj.optBoolean("multiSelect", false)
                    val optArr = obj.optJSONArray("options") ?: JSONArray()
                    val choices = buildList {
                        for (j in 0 until optArr.length()) {
                            val optObj = optArr.optJSONObject(j) ?: continue
                            val lbl = optObj.optString("label").trim()
                            if (lbl.isNotBlank()) {
                                add(MenuOptionChoice(label = lbl, extraPrice = optObj.optLong("extraPrice", 0L)))
                            }
                        }
                    }
                    if (choices.isNotEmpty()) {
                        add(MenuOptionGroup(title = title, multiSelect = multiSelect, options = choices))
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        fun encodeVariantGroups(groups: List<MenuOptionGroup>): String {
            val arr = JSONArray()
            groups.filter { it.title.isNotBlank() && it.options.isNotEmpty() }.forEach { g ->
                val optArr = JSONArray()
                g.options.filter { it.label.isNotBlank() }.forEach { o ->
                    optArr.put(
                        JSONObject().apply {
                            put("label", o.label.trim())
                            put("extraPrice", o.extraPrice.coerceAtLeast(0L))
                        }
                    )
                }
                arr.put(
                    JSONObject().apply {
                        put("title", g.title.trim())
                        put("multiSelect", g.multiSelect)
                        put("options", optArr)
                    }
                )
            }
            return arr.toString()
        }
    }
}

@Keep
@IgnoreExtraProperties
data class MenuCost(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val menuId: String = "",
    val costPrice: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class OrderType(val value: String, val label: String) {
    MAKAN_DI_TEMPAT("MAKAN_DI_TEMPAT", "Makan di Tempat"),
    BAWA_PULANG("BAWA_PULANG", "Bawa Pulang"),
    MAKOL("MAKOL", "Makol"),
    PRE_ORDER("PRE_ORDER", "Pre-Order");

    companion object {
        fun fromRaw(raw: String): OrderType =
            entries.firstOrNull { it.value == raw } ?: MAKAN_DI_TEMPAT
    }
}

enum class OrderStatus(val value: String, val label: String) {
    DRAFT("DRAFT", "Disimpan Sementara"),
    PAID("PAID", "Lunas"),
    CANCELLED("CANCELLED", "Dibatalkan"),
    RETURNED("RETURNED", "Diretur");

    companion object {
        fun fromRaw(raw: String): OrderStatus =
            entries.firstOrNull { it.value == raw } ?: PAID
    }
}

enum class DiscountMode(val value: String, val label: String) {
    NONE("", "Tanpa Diskon"),
    NOMINAL("NOMINAL", "Nominal (Rp)"),
    PERSEN("PERSEN", "Persen (%)");

    companion object {
        fun fromRaw(raw: String): DiscountMode =
            entries.firstOrNull { it.value == raw } ?: NONE
    }
}

data class OrderPaymentSplit(
    val method: String = PaymentMethod.TUNAI.label,
    val amount: Long = 0L
) {
    val paymentMethodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(method)
}

data class OrderItemLine(
    val cartKey: String = "",
    val menuId: String = "",
    val menuName: String = "",
    val category: String = "Makanan",
    val qty: Int = 1,
    val unitSellPrice: Long = 0L,
    val variantsExtraPrice: Long = 0L,
    val variantsLabel: String = "",
    val note: String = "",
    val unitCostSnapshot: Long? = null
) {
    val effectiveUnitPrice: Long get() = unitSellPrice + variantsExtraPrice
    val lineTotal: Long get() = effectiveUnitPrice * qty
}

@Keep
@IgnoreExtraProperties
data class SalesOrder(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val cabangName: String = "",
    val receiptNumber: String = "",
    val status: String = OrderStatus.PAID.value,
    val orderType: String = OrderType.MAKAN_DI_TEMPAT.value,
    val tableNumber: String = "",
    val platformName: String = "",
    val platformFee: Long = 0L,
    val feeInputMode: String = FeeInputMode.NONE.value,
    val feeInputValue: Long = 0L,
    val pickupDateKey: String = "",
    val downPayment: Long = 0L,
    val itemsJson: String = "[]",
    val subtotal: Long = 0L,
    val discountMode: String = DiscountMode.NONE.value,
    val discountValue: Long = 0L,
    val discountAmount: Long = 0L,
    val taxAmount: Long = 0L,
    val serviceChargeAmount: Long = 0L,
    val roundingAmount: Long = 0L,
    val finalTotal: Long = 0L,
    val queueNumber: String = "",
    val sourceBillId: String = "",
    val discountApprovedBy: String = "",
    val paidAmount: Long = 0L,
    val changeAmount: Long = 0L,
    val paymentMethod: String = PaymentMethod.TUNAI.label,
    val paymentsJson: String = "[]",
    val linkedTransactionIdsJson: String = "[]",
    val lampiranIdsJson: String = "[]",
    val note: String = "",
    val cashierUid: String = "",
    val cashierEmail: String = "",
    val cashierName: String = "",
    val cashierRole: String = UserRole.STAF.value,
    val viaStaffMode: Boolean = false,
    val dateKey: String = "",
    val orderAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val cancelledByName: String = "",
    val cancelReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val orderStatusEnum: OrderStatus get() = OrderStatus.fromRaw(status)
    val orderTypeEnum: OrderType get() = OrderType.fromRaw(orderType)
    val discountModeEnum: DiscountMode get() = DiscountMode.fromRaw(discountMode)
    val feeModeEnum: FeeInputMode get() = FeeInputMode.fromRaw(feeInputMode)
    val effectiveCabangId: String get() = cabangId.ifBlank { DEFAULT_CABANG_ID }

    val netAfterPlatformFee: Long
        get() = (finalTotal - platformFee).coerceAtLeast(0L)

    val remainingPreOrderDue: Long
        get() = if (orderTypeEnum == OrderType.PRE_ORDER) (finalTotal - paidAmount).coerceAtLeast(0L) else 0L

    fun hourOfDayJakarta(): Int {
        if (orderAtMillis <= 0L) return 12
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply {
            timeInMillis = orderAtMillis
        }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun parseItems(): List<OrderItemLine> = parseOrderItems(itemsJson)
    fun parsePayments(): List<OrderPaymentSplit> = parsePaymentSplits(paymentsJson)
    fun parseLinkedTxIds(): List<String> = parseStringList(linkedTransactionIdsJson)
    fun parseLampiranIds(): List<String> = parseStringList(lampiranIdsJson)

    companion object {
        fun encodeOrderItems(items: List<OrderItemLine>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("cartKey", item.cartKey)
                        put("menuId", item.menuId)
                        put("menuName", item.menuName)
                        put("category", item.category)
                        put("qty", item.qty)
                        put("unitSellPrice", item.unitSellPrice)
                        put("variantsExtraPrice", item.variantsExtraPrice)
                        put("variantsLabel", item.variantsLabel)
                        put("note", item.note)
                        if (item.unitCostSnapshot != null && item.unitCostSnapshot >= 0L) {
                            put("unitCostSnapshot", item.unitCostSnapshot)
                        }
                    }
                )
            }
            return arr.toString()
        }

        fun parseOrderItems(json: String): List<OrderItemLine> {
            return try {
                val arr = JSONArray(json.ifBlank { "[]" })
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val costSnap = if (obj.has("unitCostSnapshot") && !obj.isNull("unitCostSnapshot")) {
                            obj.optLong("unitCostSnapshot", -1L).takeIf { it >= 0L }
                        } else null
                        add(
                            OrderItemLine(
                                cartKey = obj.optString("cartKey"),
                                menuId = obj.optString("menuId"),
                                menuName = obj.optString("menuName"),
                                category = obj.optString("category", "Makanan"),
                                qty = obj.optInt("qty", 1).coerceAtLeast(1),
                                unitSellPrice = obj.optLong("unitSellPrice", 0L),
                                variantsExtraPrice = obj.optLong("variantsExtraPrice", 0L),
                                variantsLabel = obj.optString("variantsLabel"),
                                note = obj.optString("note"),
                                unitCostSnapshot = costSnap
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun encodePaymentSplits(splits: List<OrderPaymentSplit>): String {
            val arr = JSONArray()
            splits.filter { it.amount > 0L }.forEach { sp ->
                arr.put(
                    JSONObject().apply {
                        put("method", sp.method)
                        put("amount", sp.amount)
                    }
                )
            }
            return arr.toString()
        }

        fun parsePaymentSplits(json: String): List<OrderPaymentSplit> {
            return try {
                val arr = JSONArray(json.ifBlank { "[]" })
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            OrderPaymentSplit(
                                method = obj.optString("method", PaymentMethod.TUNAI.label),
                                amount = obj.optLong("amount", 0L)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun encodeStringList(list: List<String>): String {
            val arr = JSONArray()
            list.filter { it.isNotBlank() }.forEach { arr.put(it) }
            return arr.toString()
        }

        fun parseStringList(json: String): List<String> {
            return try {
                val arr = JSONArray(json.ifBlank { "[]" })
                buildList {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i)
                        if (s.isNotBlank()) add(s)
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
