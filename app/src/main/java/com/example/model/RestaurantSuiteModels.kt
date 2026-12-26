package com.example.model

import androidx.annotation.Keep
import com.example.util.Formatters
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

// ============================================================================
// 1. TIKET DAPUR DAN NOMOR ANTRIAN
// ============================================================================

enum class KitchenStatus(val value: String, val label: String) {
    BARU("BARU", "Baru"),
    DIMASAK("DIMASAK", "Dimasak"),
    SIAP("SIAP", "Siap");

    val next: KitchenStatus?
        get() = when (this) {
            BARU -> DIMASAK
            DIMASAK -> SIAP
            SIAP -> null
        }

    companion object {
        fun fromRaw(raw: String): KitchenStatus =
            entries.firstOrNull {
                it.value.equals(raw.trim(), ignoreCase = true) ||
                    it.label.equals(raw.trim(), ignoreCase = true)
            } ?: BARU
    }
}

@Keep
@IgnoreExtraProperties
data class KitchenTicket(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val cabangName: String = "",
    val dateKey: String = "",
    val queueNumber: String = "A-001",
    val queueSeq: Int = 1,
    val orderType: String = OrderType.MAKAN_DI_TEMPAT.value,
    val tableNumber: String = "",
    val sourceOrderId: String = "",
    val sourceBillId: String = "",
    val itemsJson: String = "[]",
    val note: String = "",
    val status: String = KitchenStatus.BARU.value,
    val isAddition: Boolean = false,
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val createdAtMillis: Long = 0L,
    val cookingAtMillis: Long = 0L,
    val readyAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: KitchenStatus get() = KitchenStatus.fromRaw(status)
    val orderTypeEnum: OrderType get() = OrderType.fromRaw(orderType)
    val effectiveCabangId: String get() = cabangId.ifBlank { DEFAULT_CABANG_ID }

    fun parseItems(): List<OrderItemLine> = SalesOrder(itemsJson = itemsJson).parseItems()

    fun waitingMinutes(nowMillis: Long = System.currentTimeMillis()): Int {
        if (createdAtMillis <= 0L) return 0
        return ((nowMillis - createdAtMillis) / 60_000L).toInt().coerceAtLeast(0)
    }

    /** Warna peringatan kuning setelah 10 menit belum siap. */
    fun isWaitingWarning(nowMillis: Long = System.currentTimeMillis()): Boolean =
        statusEnum != KitchenStatus.SIAP && waitingMinutes(nowMillis) >= 10

    /** Warna peringatan merah setelah 20 menit belum siap. */
    fun isWaitingCritical(nowMillis: Long = System.currentTimeMillis()): Boolean =
        statusEnum != KitchenStatus.SIAP && waitingMinutes(nowMillis) >= 20
}

object QueueNumberFormatter {
    fun format(seq: Int): String = "A-%03d".format(Locale.US, seq.coerceAtLeast(1))

    fun counterDocId(cabangId: String, dateKey: String): String =
        "${cabangId.ifBlank { DEFAULT_CABANG_ID }}__${dateKey}"
}

// ============================================================================
// 2. MEJA DAN BILL TERBUKA
// ============================================================================

enum class DiningTableStatus(val value: String, val label: String) {
    KOSONG("KOSONG", "Kosong"),
    TERISI("TERISI", "Terisi");

    companion object {
        fun fromRaw(raw: String): DiningTableStatus =
            entries.firstOrNull { it.value.equals(raw.trim(), ignoreCase = true) } ?: KOSONG
    }
}

@Keep
@IgnoreExtraProperties
data class DiningTable(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val name: String = "",
    val capacity: Int = 4,
    val sortOrder: Int = 0,
    val status: String = DiningTableStatus.KOSONG.value,
    val activeBillId: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: DiningTableStatus
        get() = if (activeBillId.isNotBlank()) DiningTableStatus.TERISI else DiningTableStatus.fromRaw(status)
    val isOccupied: Boolean get() = statusEnum == DiningTableStatus.TERISI
    val effectiveCabangId: String get() = cabangId.ifBlank { DEFAULT_CABANG_ID }
}

data class BillItemLine(
    val lineId: String = "",
    val menuId: String = "",
    val menuName: String = "",
    val category: String = "Makanan",
    val qty: Int = 1,
    val paidQty: Int = 0,
    val unitSellPrice: Long = 0L,
    val variantsExtraPrice: Long = 0L,
    val variantsLabel: String = "",
    val note: String = "",
    val sentToKitchen: Boolean = false,
    val addedAtMillis: Long = 0L
) {
    val effectiveUnitPrice: Long get() = unitSellPrice + variantsExtraPrice
    val lineTotal: Long get() = effectiveUnitPrice * qty.coerceAtLeast(0)
    val remainingQty: Int get() = (qty - paidQty).coerceAtLeast(0)
    val remainingTotal: Long get() = effectiveUnitPrice * remainingQty
    val isFullyPaid: Boolean get() = remainingQty == 0

    fun toOrderItemLine(overrideQty: Int = qty): OrderItemLine = OrderItemLine(
        cartKey = lineId,
        menuId = menuId,
        menuName = menuName,
        category = category,
        qty = overrideQty,
        unitSellPrice = unitSellPrice,
        variantsExtraPrice = variantsExtraPrice,
        variantsLabel = variantsLabel,
        note = note
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("lineId", lineId)
        put("menuId", menuId)
        put("menuName", menuName)
        put("category", category)
        put("qty", qty.coerceAtLeast(1))
        put("paidQty", paidQty.coerceIn(0, qty.coerceAtLeast(1)))
        put("unitSellPrice", unitSellPrice.coerceAtLeast(0L))
        put("variantsExtraPrice", variantsExtraPrice.coerceAtLeast(0L))
        put("variantsLabel", variantsLabel)
        put("note", note)
        put("sentToKitchen", sentToKitchen)
        put("addedAtMillis", addedAtMillis)
    }

    companion object {
        fun fromJson(obj: JSONObject): BillItemLine = BillItemLine(
            lineId = obj.optString("lineId"),
            menuId = obj.optString("menuId"),
            menuName = obj.optString("menuName"),
            category = obj.optString("category", "Makanan"),
            qty = obj.optInt("qty", 1).coerceAtLeast(1),
            paidQty = obj.optInt("paidQty", 0).coerceAtLeast(0),
            unitSellPrice = obj.optLong("unitSellPrice", 0L).coerceAtLeast(0L),
            variantsExtraPrice = obj.optLong("variantsExtraPrice", 0L).coerceAtLeast(0L),
            variantsLabel = obj.optString("variantsLabel"),
            note = obj.optString("note"),
            sentToKitchen = obj.optBoolean("sentToKitchen", false),
            addedAtMillis = obj.optLong("addedAtMillis", 0L)
        )
    }
}

enum class OpenBillStatus(val value: String, val label: String) {
    OPEN("OPEN", "Terbuka"),
    PAID("PAID", "Lunas"),
    CANCELLED("CANCELLED", "Dibatalkan");

    companion object {
        fun fromRaw(raw: String): OpenBillStatus =
            entries.firstOrNull { it.value.equals(raw.trim(), ignoreCase = true) } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class OpenBill(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val cabangName: String = "",
    val tableId: String = "",
    val tableName: String = "",
    val queueNumber: String = "A-001",
    val customerName: String = "",
    val customerPhone: String = "",
    val itemsJson: String = "[]",
    val subtotal: Long = 0L,
    val discountAmount: Long = 0L,
    val taxAmount: Long = 0L,
    val serviceChargeAmount: Long = 0L,
    val roundingAmount: Long = 0L,
    val grandTotal: Long = 0L,
    val paidAmount: Long = 0L,
    val paymentsJson: String = "[]",
    val linkedOrderIdsJson: String = "[]",
    val note: String = "",
    val status: String = OpenBillStatus.OPEN.value,
    val dateKey: String = "",
    val openedByUid: String = "",
    val openedByEmail: String = "",
    val openedByName: String = "",
    val openedAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val closedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: OpenBillStatus get() = OpenBillStatus.fromRaw(status)
    val effectiveCabangId: String get() = cabangId.ifBlank { DEFAULT_CABANG_ID }
    val remainingAmount: Long get() = (grandTotal - paidAmount).coerceAtLeast(0L)

    fun parseItems(): List<BillItemLine> = try {
        val arr = JSONArray(itemsJson.ifBlank { "[]" })
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(BillItemLine.fromJson(obj))
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    fun parsePayments(): List<OrderPaymentSplit> = SalesOrder.parsePaymentSplits(paymentsJson)
    fun parseLinkedOrderIds(): List<String> = SalesOrder.parseStringList(linkedOrderIdsJson)

    companion object {
        fun encodeItems(items: List<BillItemLine>): String {
            val arr = JSONArray()
            items.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}

object OpenBillPlanner {
    fun computeSubtotal(items: List<BillItemLine>): Long =
        items.sumOf { it.lineTotal }

    fun computeUnpaidSubtotal(items: List<BillItemLine>): Long =
        items.sumOf { it.remainingTotal }

    fun computeSplitPerPerson(remainingAmount: Long, peopleCount: Int): List<Long> {
        val n = peopleCount.coerceIn(1, 50)
        val safeTotal = remainingAmount.coerceAtLeast(0L)
        val base = safeTotal / n
        val rem = (safeTotal % n).toInt()
        return List(n) { idx -> if (idx < rem) base + 1L else base }
    }

    /**
     * Hitung pembayaran sebagian per menu yang dipilih (lineId -> qtyDibayar).
     * Mengembalikan daftar item yang diperbarui dan nominal yang dibayar pada cicilan ini.
     */
    fun applyPartialItemPayment(
        items: List<BillItemLine>,
        qtyToPayByLineId: Map<String, Int>
    ): Pair<List<BillItemLine>, Long> {
        var amountPaidNow = 0L
        val updated = items.map { line ->
            val req = qtyToPayByLineId[line.lineId] ?: 0
            val actual = req.coerceIn(0, line.remainingQty)
            if (actual > 0) {
                amountPaidNow += line.effectiveUnitPrice * actual
                line.copy(paidQty = line.paidQty + actual)
            } else {
                line
            }
        }
        return updated to amountPaidNow
    }

    fun mergeBills(primary: OpenBill, secondary: OpenBill): List<BillItemLine> =
        primary.parseItems() + secondary.parseItems()

    fun isFullyPaid(items: List<BillItemLine>, grandTotal: Long, paidAmount: Long): Boolean =
        items.all { it.isFullyPaid } || (grandTotal > 0L && paidAmount >= grandTotal)

    fun recalculateTotals(
        items: List<BillItemLine>,
        discountAmount: Long,
        billingSettings: BillingSettings
    ): BillingBreakdown {
        val subtotal = computeSubtotal(items)
        return BillingCalculator.calculate(
            subtotal = subtotal,
            discountAmount = discountAmount,
            orderType = OrderType.MAKAN_DI_TEMPAT,
            settings = billingSettings
        )
    }
}

// ============================================================================
// 3. PIN PERSETUJUAN DAN AUDIT PEMBATALAN/DISKON
// ============================================================================

enum class ApprovalActionKind(val value: String, val label: String) {
    BATAL_PESANAN("BATAL_PESANAN", "Batal Pesanan"),
    RETUR("RETUR", "Retur"),
    HAPUS_ITEM_DAPUR("HAPUS_ITEM_DAPUR", "Hapus Item Dapur"),
    DISKON_BESAR("DISKON_BESAR", "Diskon di Atas Batas");

    companion object {
        fun fromRaw(raw: String): ApprovalActionKind =
            entries.firstOrNull { it.value.equals(raw.trim(), ignoreCase = true) } ?: BATAL_PESANAN
    }
}

@Keep
@IgnoreExtraProperties
data class ApprovalPolicySettings(
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val pinHash: String = "",
    val pinSalt: String = "",
    val discountThresholdPercent: Int = 10,
    val discountThresholdNominal: Long = 20_000L,
    val requirePinCancel: Boolean = true,
    val requirePinReturn: Boolean = true,
    val requirePinKitchenDelete: Boolean = true,
    val updatedByEmail: String = "",
    val updatedByName: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasPin: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()

    fun requiresPinForDiscount(subtotal: Long, discountAmount: Long): Boolean {
        if (discountAmount <= 0L) return false
        if (discountThresholdNominal > 0L && discountAmount > discountThresholdNominal) return true
        if (subtotal > 0L && discountThresholdPercent > 0) {
            val pct = discountAmount.toDouble() * 100.0 / subtotal.toDouble()
            if (pct > discountThresholdPercent.toDouble()) return true
        }
        return false
    }

    fun toFirestoreMap(actorEmail: String, actorName: String, nowMillis: Long): Map<String, Any> = mapOf(
        "warungId" to WARUNG_ID,
        "cabangId" to cabangId.ifBlank { DEFAULT_CABANG_ID },
        "pinHash" to pinHash,
        "pinSalt" to pinSalt,
        "discountThresholdPercent" to discountThresholdPercent.coerceIn(0, 100),
        "discountThresholdNominal" to discountThresholdNominal.coerceAtLeast(0L),
        "requirePinCancel" to requirePinCancel,
        "requirePinReturn" to requirePinReturn,
        "requirePinKitchenDelete" to requirePinKitchenDelete,
        "updatedByEmail" to actorEmail.trim().lowercase(),
        "updatedByName" to actorName.take(80),
        "updatedAtMillis" to nowMillis
    )

    companion object {
        fun docId(cabangId: String): String = "approval_policy_${cabangId.ifBlank { DEFAULT_CABANG_ID }}"
    }
}

object ApprovalPinHasher {
    private const val SALT_BYTES = 16

    fun generateSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:${pin.trim()}".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, salt: String, expectedHash: String): Boolean {
        if (pin.isBlank() || salt.isBlank() || expectedHash.isBlank()) return false
        val actual = hashPin(pin, salt)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }
}

sealed class ApprovalValidationResult {
    data object Allowed : ApprovalValidationResult()
    data class Rejected(val message: String) : ApprovalValidationResult()
}

object ApprovalGuard {
    /**
     * Memvalidasi izin tindakan sensitif (batal pesanan, retur, hapus item dapur, diskon besar).
     * Tindakan batal TANPA PIN akan selalu ditolak apabila PIN aktif atau wajib.
     */
    fun validate(
        action: ApprovalActionKind,
        policy: ApprovalPolicySettings,
        enteredPin: String,
        reason: String,
        subtotal: Long = 0L,
        discountAmount: Long = 0L,
        requireReason: Boolean = true
    ): ApprovalValidationResult {
        val needsPin = when (action) {
            ApprovalActionKind.BATAL_PESANAN -> policy.requirePinCancel
            ApprovalActionKind.RETUR -> policy.requirePinReturn
            ApprovalActionKind.HAPUS_ITEM_DAPUR -> policy.requirePinKitchenDelete
            ApprovalActionKind.DISKON_BESAR -> policy.requiresPinForDiscount(subtotal, discountAmount)
        }
        if (requireReason && reason.trim().isEmpty()) {
            return ApprovalValidationResult.Rejected("Alasan wajib diisi untuk tindakan ${action.label}.")
        }
        if (!needsPin) return ApprovalValidationResult.Allowed
        if (enteredPin.trim().isEmpty()) {
            return ApprovalValidationResult.Rejected("PIN persetujuan CEO/Owner wajib diisi.")
        }
        if (!policy.hasPin) {
            return ApprovalValidationResult.Rejected(
                "PIN persetujuan belum diatur. CEO/Owner perlu membuat PIN di Pengaturan."
            )
        }
        val ok = ApprovalPinHasher.verifyPin(enteredPin, policy.pinSalt, policy.pinHash)
        return if (ok) ApprovalValidationResult.Allowed
        else ApprovalValidationResult.Rejected("PIN persetujuan salah.")
    }
}

@Keep
@IgnoreExtraProperties
data class ApprovalAuditLog(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val actionKind: String = ApprovalActionKind.BATAL_PESANAN.value,
    val referenceLabel: String = "",
    val cashierName: String = "",
    val cashierEmail: String = "",
    val approverName: String = "",
    val approverRole: String = UserRole.OWNER.value,
    val reason: String = "",
    val amount: Long = 0L,
    val discountAmount: Long = 0L,
    val dateKey: String = "",
    val timestampMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val actionEnum: ApprovalActionKind get() = ApprovalActionKind.fromRaw(actionKind)
}

data class CashierAuditSummary(
    val cashierName: String,
    val cancelCount: Int,
    val cancelAmount: Long,
    val returnCount: Int,
    val returnAmount: Long,
    val kitchenDeleteCount: Int,
    val largeDiscountCount: Int,
    val totalDiscountAmount: Long
)

object AuditReportBuilder {
    fun summarizeByCashier(logs: List<ApprovalAuditLog>): List<CashierAuditSummary> =
        logs.groupBy { it.cashierName.ifBlank { it.cashierEmail.ifBlank { "Kasir" } } }
            .map { (name, items) ->
                CashierAuditSummary(
                    cashierName = name,
                    cancelCount = items.count { it.actionEnum == ApprovalActionKind.BATAL_PESANAN },
                    cancelAmount = items.filter { it.actionEnum == ApprovalActionKind.BATAL_PESANAN }.sumOf { it.amount },
                    returnCount = items.count { it.actionEnum == ApprovalActionKind.RETUR },
                    returnAmount = items.filter { it.actionEnum == ApprovalActionKind.RETUR }.sumOf { it.amount },
                    kitchenDeleteCount = items.count { it.actionEnum == ApprovalActionKind.HAPUS_ITEM_DAPUR },
                    largeDiscountCount = items.count { it.actionEnum == ApprovalActionKind.DISKON_BESAR },
                    totalDiscountAmount = items.filter { it.actionEnum == ApprovalActionKind.DISKON_BESAR }.sumOf { it.discountAmount }
                )
            }
            .sortedByDescending { it.cancelAmount + it.returnAmount + it.totalDiscountAmount }
}

// ============================================================================
// 4. STOK OTOMATIS, RESEP DAN PEMBELIAN BAHAN
// ============================================================================

data class RecipeIngredientLine(
    val stockItemId: String = "",
    val ingredientName: String = "",
    val unit: String = "pcs",
    val qtyPerServing: Double = 1.0,
    val unitCost: Long = 0L
) {
    fun lineCost(latestUnitCost: Long? = null): Long {
        val cost = (latestUnitCost ?: unitCost).coerceAtLeast(0L)
        return (qtyPerServing.coerceAtLeast(0.0) * cost.toDouble()).roundToLong()
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("stockItemId", stockItemId)
        put("ingredientName", ingredientName)
        put("unit", unit)
        put("qtyPerServing", qtyPerServing.coerceAtLeast(0.0))
        put("unitCost", unitCost.coerceAtLeast(0L))
    }

    companion object {
        fun fromJson(obj: JSONObject): RecipeIngredientLine = RecipeIngredientLine(
            stockItemId = obj.optString("stockItemId"),
            ingredientName = obj.optString("ingredientName"),
            unit = obj.optString("unit", "pcs"),
            qtyPerServing = obj.optDouble("qtyPerServing", 1.0).coerceAtLeast(0.0),
            unitCost = obj.optLong("unitCost", 0L).coerceAtLeast(0L)
        )
    }
}

@Keep
@IgnoreExtraProperties
data class MenuRecipe(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val menuId: String = "",
    val menuName: String = "",
    val ingredientsJson: String = "[]",
    val computedHpp: Long = 0L,
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parseIngredients(): List<RecipeIngredientLine> = try {
        val arr = JSONArray(ingredientsJson.ifBlank { "[]" })
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(RecipeIngredientLine.fromJson(obj))
            }
        }
    } catch (_: Exception) {
        emptyList()
    }

    companion object {
        fun encodeIngredients(list: List<RecipeIngredientLine>): String {
            val arr = JSONArray()
            list.filter { it.stockItemId.isNotBlank() && it.qtyPerServing > 0.0 }
                .forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}

enum class PurchasePaymentMode(val value: String, val label: String) {
    TUNAI("TUNAI", "Tunai"),
    QRIS("QRIS", "QRIS"),
    TRANSFER("TRANSFER", "Transfer"),
    UTANG("UTANG", "Utang Supplier");

    companion object {
        fun fromRaw(raw: String): PurchasePaymentMode =
            entries.firstOrNull { it.value.equals(raw.trim(), ignoreCase = true) || it.label.equals(raw.trim(), ignoreCase = true) } ?: TUNAI
    }
}

@Keep
@IgnoreExtraProperties
data class PurchaseRecord(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val supplierId: String = "",
    val supplierName: String = "",
    val stockItemId: String = "",
    val ingredientName: String = "",
    val unit: String = "pcs",
    val qty: Double = 0.0,
    val unitPrice: Long = 0L,
    val totalPrice: Long = 0L,
    val paymentMode: String = PurchasePaymentMode.TUNAI.value,
    val linkedTransactionId: String = "",
    val linkedDebtId: String = "",
    val note: String = "",
    val dateKey: String = "",
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val paymentModeEnum: PurchasePaymentMode get() = PurchasePaymentMode.fromRaw(paymentMode)
}

object RecipeEngine {
    fun computeHpp(
        ingredients: List<RecipeIngredientLine>,
        stockById: Map<String, StockItem>
    ): Long = ingredients.sumOf { line ->
        val stockUnitCost = stockById[line.stockItemId]?.unitCost?.takeIf { it > 0L }
        line.lineCost(stockUnitCost)
    }

    /**
     * Menghitung total pengurangan stok tiap bahan berdasarkan daftar item terjual & resep menu.
     */
    fun computeDeductions(
        soldItems: List<OrderItemLine>,
        recipesByMenuId: Map<String, MenuRecipe>
    ): Map<String, Double> {
        val deductions = mutableMapOf<String, Double>()
        soldItems.forEach { line ->
            val recipe = recipesByMenuId[line.menuId] ?: return@forEach
            if (line.qty <= 0) return@forEach
            recipe.parseIngredients().forEach { ing ->
                if (ing.stockItemId.isBlank() || ing.qtyPerServing <= 0.0) return@forEach
                val used = ing.qtyPerServing * line.qty.toDouble()
                deductions[ing.stockItemId] = (deductions[ing.stockItemId] ?: 0.0) + used
            }
        }
        return deductions
    }

    /**
     * Mengembalikan daftar menu yang otomatis harus ditandai Habis (available = false)
     * karena ada bahan resepnya yang habis (<= 0).
     */
    fun findDepletedMenuIds(
        updatedStockById: Map<String, StockItem>,
        recipes: List<MenuRecipe>
    ): Set<String> = buildSet {
        recipes.forEach { recipe ->
            val hasDepleted = recipe.parseIngredients().any { ing ->
                val item = updatedStockById[ing.stockItemId]
                item != null && item.effectiveQty < ing.qtyPerServing
            }
            if (hasDepleted && recipe.menuId.isNotBlank()) {
                add(recipe.menuId)
            }
        }
    }

    fun findLowStockItems(stockItems: List<StockItem>): List<StockItem> =
        stockItems.filter { it.isLow }
}

// ============================================================================
// 5. PAJAK, BIAYA LAYANAN, PEMBULATAN & TARGET PENJUALAN
// ============================================================================

@Keep
@IgnoreExtraProperties
data class BillingSettings(
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val ppnEnabled: Boolean = false,
    val ppnPercent: Double = 11.0,
    val serviceChargeEnabled: Boolean = false,
    val serviceChargePercent: Double = 5.0,
    val serviceChargeDineInOnly: Boolean = true,
    val roundingEnabled: Boolean = false,
    val roundingStep: Long = 100L,
    val autoPrintKitchenTicket: Boolean = false,
    val dailySummaryEnabled: Boolean = true,
    val dailySummaryTime: String = "22:00",
    val autoBackupEnabled: Boolean = false,
    val autoBackupTime: String = "22:30",
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(actorEmail: String, nowMillis: Long): Map<String, Any> = mapOf(
        "warungId" to WARUNG_ID,
        "cabangId" to cabangId.ifBlank { DEFAULT_CABANG_ID },
        "ppnEnabled" to ppnEnabled,
        "ppnPercent" to ppnPercent.coerceIn(0.0, 50.0),
        "serviceChargeEnabled" to serviceChargeEnabled,
        "serviceChargePercent" to serviceChargePercent.coerceIn(0.0, 50.0),
        "serviceChargeDineInOnly" to serviceChargeDineInOnly,
        "roundingEnabled" to roundingEnabled,
        "roundingStep" to roundingStep.coerceIn(1L, 10_000L),
        "autoPrintKitchenTicket" to autoPrintKitchenTicket,
        "dailySummaryEnabled" to dailySummaryEnabled,
        "dailySummaryTime" to normalizeTime(dailySummaryTime, "22:00"),
        "autoBackupEnabled" to autoBackupEnabled,
        "autoBackupTime" to normalizeTime(autoBackupTime, "22:30"),
        "updatedByEmail" to actorEmail.trim().lowercase(),
        "updatedAtMillis" to nowMillis
    )

    companion object {
        fun docId(cabangId: String): String = "billing_${cabangId.ifBlank { DEFAULT_CABANG_ID }}"

        fun normalizeTime(raw: String, fallback: String): String {
            val clean = raw.trim()
            val match = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(clean) ?: return fallback
            val h = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: return fallback
            val m = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: return fallback
            return "%02d:%02d".format(Locale.US, h, m)
        }
    }
}

data class BillingBreakdown(
    val subtotal: Long,
    val discountAmount: Long,
    val taxableBase: Long,
    val serviceChargeAmount: Long,
    val taxAmount: Long,
    val roundingAmount: Long,
    val finalTotal: Long
)

object BillingCalculator {
    fun calculate(
        subtotal: Long,
        discountAmount: Long,
        orderType: OrderType,
        settings: BillingSettings
    ): BillingBreakdown {
        val safeSubtotal = subtotal.coerceAtLeast(0L)
        val safeDiscount = discountAmount.coerceIn(0L, safeSubtotal)
        val base = (safeSubtotal - safeDiscount).coerceAtLeast(0L)

        val applyService = settings.serviceChargeEnabled &&
            settings.serviceChargePercent > 0.0 &&
            (!settings.serviceChargeDineInOnly || orderType == OrderType.MAKAN_DI_TEMPAT)
        val serviceAmt = if (applyService) {
            (base.toDouble() * settings.serviceChargePercent / 100.0).roundToLong()
        } else 0L

        val taxAmt = if (settings.ppnEnabled && settings.ppnPercent > 0.0) {
            ((base + serviceAmt).toDouble() * settings.ppnPercent / 100.0).roundToLong()
        } else 0L

        val preRound = base + serviceAmt + taxAmt
        val step = settings.roundingStep.coerceAtLeast(1L)
        val roundedTotal = if (settings.roundingEnabled && step > 1L) {
            ((preRound + step / 2L) / step) * step
        } else preRound
        val roundingAdj = roundedTotal - preRound

        return BillingBreakdown(
            subtotal = safeSubtotal,
            discountAmount = safeDiscount,
            taxableBase = base,
            serviceChargeAmount = serviceAmt,
            taxAmount = taxAmt,
            roundingAmount = roundingAdj,
            finalTotal = roundedTotal.coerceAtLeast(0L)
        )
    }
}

@Keep
@IgnoreExtraProperties
data class BranchTargetSettings(
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val dailyTarget: Long = 0L,
    val monthlyTarget: Long = 0L,
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(actorEmail: String, nowMillis: Long): Map<String, Any> = mapOf(
        "warungId" to WARUNG_ID,
        "cabangId" to cabangId.ifBlank { DEFAULT_CABANG_ID },
        "dailyTarget" to dailyTarget.coerceAtLeast(0L),
        "monthlyTarget" to monthlyTarget.coerceAtLeast(0L),
        "updatedByEmail" to actorEmail.trim().lowercase(),
        "updatedAtMillis" to nowMillis
    )

    companion object {
        fun docId(cabangId: String): String = "target_${cabangId.ifBlank { DEFAULT_CABANG_ID }}"
    }
}

@Keep
@IgnoreExtraProperties
data class BackupStatusSettings(
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val lastBackupAtMillis: Long = 0L,
    val lastBackupStatus: String = "BELUM",
    val lastBackupDetail: String = "",
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(actorEmail: String, nowMillis: Long): Map<String, Any> = mapOf(
        "warungId" to WARUNG_ID,
        "cabangId" to cabangId.ifBlank { DEFAULT_CABANG_ID },
        "lastBackupAtMillis" to lastBackupAtMillis,
        "lastBackupStatus" to lastBackupStatus.take(40),
        "lastBackupDetail" to lastBackupDetail.take(200),
        "updatedByEmail" to actorEmail.trim().lowercase(),
        "updatedAtMillis" to nowMillis
    )

    companion object {
        fun docId(cabangId: String): String = "backup_status_${cabangId.ifBlank { DEFAULT_CABANG_ID }}"
    }
}

// ============================================================================
// 6. LAPORAN LABA RUGI
// ============================================================================

data class ProfitAndLossReport(
    val periodTitle: String,
    val periodSubtitle: String,
    val grossSales: Long,
    val discounts: Long,
    val taxCollected: Long,
    val serviceChargeCollected: Long,
    val roundingAdjustment: Long,
    val platformFees: Long,
    val hpp: Long,
    val operatingExpensesByCategory: List<Pair<String, Long>>
) {
    val netSales: Long get() = (grossSales - discounts).coerceAtLeast(0L)
    val grossProfit: Long get() = netSales - platformFees - hpp
    val totalOperatingExpenses: Long get() = operatingExpensesByCategory.sumOf { it.second }
    val netProfit: Long get() = grossProfit - totalOperatingExpenses
}

object ProfitAndLossCalculator {
    fun compute(
        periodTitle: String,
        periodSubtitle: String,
        periodTransactions: List<WarungTransaction>,
        periodOrders: List<SalesOrder>,
        menuCostsByMenuId: Map<String, Long>,
        recipesByMenuId: Map<String, MenuRecipe> = emptyMap(),
        stockById: Map<String, StockItem> = emptyMap()
    ): ProfitAndLossReport {
        val opTx = periodTransactions.filter {
            !it.softDeleted &&
                it.entryKindEnum == EntryKind.OPERASIONAL &&
                it.paymentMethodEnum != PaymentMethod.UANG_LACI
        }
        val paidOrders = periodOrders.filter { it.orderStatusEnum == OrderStatus.PAID }

        val incomeTxTotal = opTx
            .filter { it.transactionType == TransactionType.PEMASUKAN }
            .sumOf { it.amount }
        val platformFeeTx = opTx
            .filter { it.transactionType == TransactionType.PEMASUKAN }
            .sumOf { it.platformFee.coerceAtLeast(0L) }

        val orderGrossSales = paidOrders.sumOf { it.subtotal.coerceAtLeast(0L) }
        val orderDiscounts = paidOrders.sumOf { it.discountAmount.coerceAtLeast(0L) }
        val taxCollected = paidOrders.sumOf { it.taxAmount.coerceAtLeast(0L) }
        val serviceCollected = paidOrders.sumOf { it.serviceChargeAmount.coerceAtLeast(0L) }
        val roundingAdj = paidOrders.sumOf { it.roundingAmount }

        // Penjualan kotor menggabungkan transaksi pemasukan operasional + diskon agar net sales selaras
        val effectiveGross = if (orderGrossSales > incomeTxTotal + orderDiscounts) {
            orderGrossSales
        } else {
            incomeTxTotal + orderDiscounts
        }

        // HPP dihitung dari resep menu (jika ada) atau menu_costs manual
        val hpp = paidOrders.sumOf { order ->
            order.parseItems().sumOf { line ->
                val recipe = recipesByMenuId[line.menuId]
                val unitHpp = if (recipe != null) {
                    val computed = RecipeEngine.computeHpp(recipe.parseIngredients(), stockById)
                    if (computed > 0L) computed else (menuCostsByMenuId[line.menuId] ?: 0L)
                } else {
                    menuCostsByMenuId[line.menuId] ?: 0L
                }
                unitHpp * line.qty.coerceAtLeast(0)
            }
        }

        val expenseByCat = opTx
            .filter { it.transactionType == TransactionType.PENGELUARAN }
            .groupBy { it.category.ifBlank { "Lainnya" } }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .map { it.key to it.value }
            .sortedByDescending { it.second }

        return ProfitAndLossReport(
            periodTitle = periodTitle,
            periodSubtitle = periodSubtitle,
            grossSales = effectiveGross,
            discounts = orderDiscounts,
            taxCollected = taxCollected,
            serviceChargeCollected = serviceCollected,
            roundingAdjustment = roundingAdj,
            platformFees = platformFeeTx,
            hpp = hpp,
            operatingExpensesByCategory = expenseByCat
        )
    }
}

// ============================================================================
// 7. RINGKASAN HARIAN & WHATSAPP HELPER
// ============================================================================

data class DailyDigestSnapshot(
    val dateKey: String,
    val branchName: String,
    val salesTotal: Long,
    val expenseTotal: Long,
    val profit: Long,
    val cashDifference: Long?,
    val cancelCount: Int
) {
    fun formatNotificationBody(): String = buildString {
        append("Penjualan ${Formatters.formatRupiah(salesTotal)}")
        append(" • Keluar ${Formatters.formatRupiah(expenseTotal)}")
        append(" • Laba ${Formatters.formatRupiah(profit)}")
        if (cashDifference != null) {
            append(" • Selisih Kas ${Formatters.formatRupiah(cashDifference)}")
        }
        append(" • Batal $cancelCount")
    }
}

object DailyDigestCalculator {
    fun build(
        dateKey: String,
        branchName: String,
        transactions: List<WarungTransaction>,
        cashClosings: List<CashClosingRecord>,
        salesOrders: List<SalesOrder>
    ): DailyDigestSnapshot {
        val opDay = transactions.filter {
            !it.softDeleted &&
                it.dateKey == dateKey &&
                it.entryKindEnum == EntryKind.OPERASIONAL &&
                it.paymentMethodEnum != PaymentMethod.UANG_LACI
        }
        val sales = opDay.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount }
        val expense = opDay.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
        val latestClosing = cashClosings
            .filter { it.dateKey == dateKey }
            .maxByOrNull { it.recordedAtMillis }
        val cancelCount = salesOrders.count {
            it.dateKey == dateKey &&
                (it.orderStatusEnum == OrderStatus.CANCELLED || it.orderStatusEnum == OrderStatus.RETURNED)
        }
        return DailyDigestSnapshot(
            dateKey = dateKey,
            branchName = branchName.ifBlank { DEFAULT_CABANG_NAME },
            salesTotal = sales,
            expenseTotal = expense,
            profit = sales - expense,
            cashDifference = latestClosing?.difference,
            cancelCount = cancelCount
        )
    }

    fun nextTriggerMillis(timeHHmm: String, nowMillis: Long = System.currentTimeMillis()): Long {
        val clean = BillingSettings.normalizeTime(timeHHmm, "22:00")
        val (h, m) = clean.split(":").map { it.toInt() }
        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis + 5_000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }
}

object WhatsAppPhoneFormatter {
    fun normalizeForWa(rawPhone: String): String {
        val digits = rawPhone.filter { it in '0'..'9' }
        if (digits.isBlank()) return ""
        return when {
            digits.startsWith("62") -> digits
            digits.startsWith("0") -> "62${digits.substring(1)}"
            digits.startsWith("8") -> "62$digits"
            else -> digits
        }
    }

    fun buildDirectWaUrl(rawPhone: String, message: String): String? {
        val waNumber = normalizeForWa(rawPhone)
        if (waNumber.length < 9) return null
        val encoded = java.net.URLEncoder.encode(message, "UTF-8")
        return "https://wa.me/$waNumber?text=$encoded"
    }
}
