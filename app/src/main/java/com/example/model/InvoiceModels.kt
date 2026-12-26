package com.example.model

import androidx.annotation.Keep
import com.example.util.Formatters
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class InvoiceStatus(val value: String, val label: String) {
    BELUM_LUNAS("BELUM_LUNAS", "Belum Lunas"),
    LUNAS("LUNAS", "Lunas");

    companion object {
        fun fromRaw(raw: String): InvoiceStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: BELUM_LUNAS
    }
}

enum class InvoiceModelType(val label: String, val subtitle: String) {
    NOTA_WARUNG_NYANYAK(
        label = "Nota Warung Nyanyak",
        subtitle = "Hitam putih hemat tinta, tabel minimal 6 baris & kotak rekening"
    ),
    BON_BIASA(
        label = "Bon Biasa",
        subtitle = "Format ringkas harian dengan status Lunas / Belum Lunas"
    )
}

enum class NotaPageLayout(val label: String, val subtitle: String) {
    A4_TWO_UP("2 Salinan / A4 Landscape", "Dua nota identik berdampingan dengan garis potong"),
    A5_SINGLE("1 Salinan A5", "Satu nota per lembar A5 portrait")
}

enum class BonBiasaSize(val label: String, val subtitle: String) {
    A5("A5", "Ukuran setengah A4 (148 x 210 mm)"),
    A4("A4", "Ukuran penuh (210 x 297 mm)"),
    THERMAL_80MM("Struk 80 mm", "Gulung kasir thermal lebar 80 mm")
}

data class InvoiceItem(
    val name: String = "",
    val qty: Int = 1,
    val unitPrice: Long = 0L,
    val menuId: String = ""
) {
    val safeQty: Int get() = qty.coerceAtLeast(0)
    val safeUnitPrice: Long get() = unitPrice.coerceAtLeast(0L)
    val lineTotal: Long get() = safeQty.toLong() * safeUnitPrice
}

object InvoiceItemsCodec {
    fun encode(items: List<InvoiceItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("name", item.name.trim())
                    put("qty", item.safeQty)
                    put("unitPrice", item.safeUnitPrice)
                    if (item.menuId.isNotBlank()) put("menuId", item.menuId)
                }
            )
        }
        return arr.toString()
    }

    fun decode(raw: String): List<InvoiceItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "")
                    val qty = obj.optInt("qty", 1)
                    val unitPrice = obj.optLong("unitPrice", 0L)
                    val menuId = obj.optString("menuId", "")
                    add(InvoiceItem(name = name, qty = qty, unitPrice = unitPrice, menuId = menuId))
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}

data class SignatureTransform(
    val scale: Float = DEFAULT_SCALE,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotationDeg: Float = 0f
) {
    fun clamped(): SignatureTransform = copy(
        scale = scale.coerceIn(MIN_SCALE, MAX_SCALE),
        offsetX = offsetX.coerceIn(-0.75f, 0.75f),
        offsetY = offsetY.coerceIn(-0.75f, 0.75f),
        rotationDeg = rotationDeg.coerceIn(-45f, 45f)
    )

    companion object {
        const val MIN_SCALE = 0.20f
        const val MAX_SCALE = 2.00f
        const val DEFAULT_SCALE = 1.00f
    }
}

data class ResolvedBonSignature(
    val base64: String,
    val label: String,
    val transform: SignatureTransform
) {
    val hasSignature: Boolean get() = base64.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class InvoiceBankSettings(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val bankName: String = DEFAULT_BANK_NAME,
    val accountNumber: String = DEFAULT_ACCOUNT_NUMBER,
    val accountOwner: String = DEFAULT_ACCOUNT_OWNER,
    val ownerSignatureBase64: String = "",
    val ownerSignatureLabel: String = "",
    val ownerSignatureScale: Float = SignatureTransform.DEFAULT_SCALE,
    val ownerSignatureOffsetX: Float = 0f,
    val ownerSignatureOffsetY: Float = 0f,
    val ownerSignatureRotation: Float = 0f,
    val updatedByEmail: String = "",
    val updatedByName: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasOwnerSignature: Boolean
        get() = ownerSignatureBase64.isNotBlank()

    val defaultSignatureTransform: SignatureTransform
        get() = SignatureTransform(
            scale = if (ownerSignatureScale > 0f) ownerSignatureScale else SignatureTransform.DEFAULT_SCALE,
            offsetX = ownerSignatureOffsetX,
            offsetY = ownerSignatureOffsetY,
            rotationDeg = ownerSignatureRotation
        ).clamped()

    companion object {
        const val DEFAULT_BANK_NAME = "Bank Syariah Indonesia"
        const val DEFAULT_ACCOUNT_NUMBER = "7363489251"
        const val DEFAULT_ACCOUNT_OWNER = "RAITA JUWITA PUTRI"

        fun docIdForCabang(cabangId: String): String {
            val normalized = cabangId.ifBlank { DEFAULT_CABANG_ID }
            return if (normalized == DEFAULT_CABANG_ID) "bon_bank_cabang_1" else "bon_bank_$normalized"
        }

        fun defaults(cabangId: String = DEFAULT_CABANG_ID): InvoiceBankSettings =
            InvoiceBankSettings(
                id = docIdForCabang(cabangId),
                cabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            )
    }
}

@Keep
@IgnoreExtraProperties
data class InvoiceRecord(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val cabangName: String = DEFAULT_CABANG_NAME,
    val invoiceNumber: String = "",
    val dateKey: String = "",
    val customerName: String = "",
    val customerAddress: String = "",
    val itemsJson: String = "[]",
    val subtotal: Long = 0L,
    val discountAmount: Long = 0L,
    val totalAmount: Long = 0L,
    val note: String = "",
    val showBankBox: Boolean = true,
    val status: String = InvoiceStatus.BELUM_LUNAS.value,
    val paymentMethod: String = "",
    val dueDateKey: String = "",
    val linkedDebtId: String = "",
    val linkedTransactionId: String = "",
    val sourceOrderId: String = "",
    val settledAtMillis: Long = 0L,
    val viaStaffMode: Boolean = false,
    val signatureOverrideSet: Boolean = false,
    val signatureBase64: String = "",
    val signatureLabel: String = "",
    val signatureScale: Float = 0f,
    val signatureOffsetX: Float = 0f,
    val signatureOffsetY: Float = 0f,
    val signatureRotation: Float = 0f,
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val createdByRole: String = UserRole.STAF.value,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: InvoiceStatus
        get() = InvoiceStatus.fromRaw(status)

    val isSettled: Boolean
        get() = statusEnum == InvoiceStatus.LUNAS

    val effectiveCabangId: String
        get() = cabangId.ifBlank { DEFAULT_CABANG_ID }

    fun resolveSignature(bank: InvoiceBankSettings): ResolvedBonSignature {
        return if (signatureOverrideSet) {
            ResolvedBonSignature(
                base64 = signatureBase64.trim(),
                label = signatureLabel.trim().ifBlank { bank.ownerSignatureLabel.ifBlank { bank.accountOwner } },
                transform = SignatureTransform(
                    scale = if (signatureScale > 0f) signatureScale else bank.defaultSignatureTransform.scale,
                    offsetX = signatureOffsetX,
                    offsetY = signatureOffsetY,
                    rotationDeg = signatureRotation
                ).clamped()
            )
        } else {
            ResolvedBonSignature(
                base64 = bank.ownerSignatureBase64.trim(),
                label = bank.ownerSignatureLabel.trim().ifBlank { bank.accountOwner },
                transform = bank.defaultSignatureTransform
            )
        }
    }

    fun parseItems(): List<InvoiceItem> = InvoiceItemsCodec.decode(itemsJson)

    fun fileBaseName(isBlankTemplate: Boolean = false): String {
        if (isBlankTemplate) {
            val code = InvoiceNumbering.branchCode(effectiveCabangId)
            return "Bon-Kosong-$code"
        }
        val numClean = sanitizeFilePart(invoiceNumber.ifBlank { "WN" })
        val custClean = sanitizeFilePart(customerName.ifBlank { "Pelanggan" })
        return "Bon-$numClean-$custClean"
    }

    companion object {
        fun calculateTotals(items: List<InvoiceItem>, discountAmount: Long): Pair<Long, Long> {
            val subtotal = items.sumOf { it.lineTotal }.coerceAtLeast(0L)
            val safeDiscount = discountAmount.coerceIn(0L, subtotal)
            val total = (subtotal - safeDiscount).coerceAtLeast(0L)
            return subtotal to total
        }

        fun sanitizeFilePart(raw: String): String {
            return raw.trim()
                .replace(Regex("[^A-Za-z0-9\\-_\\s]"), "")
                .replace(Regex("\\s+"), "-")
                .trim('-')
                .take(40)
                .ifBlank { "file" }
        }

        fun fromSalesOrder(
            order: SalesOrder,
            nextInvoiceNumber: String,
            cabangNameFallback: String = ""
        ): InvoiceRecord {
            val mappedItems = order.parseItems().map { cartItem ->
                val displayName = if (cartItem.variantsLabel.isNotBlank()) {
                    "${cartItem.menuName} (${cartItem.variantsLabel})"
                } else {
                    cartItem.menuName
                }
                InvoiceItem(
                    name = displayName,
                    qty = cartItem.qty.coerceAtLeast(1),
                    unitPrice = cartItem.effectiveUnitPrice,
                    menuId = cartItem.menuId
                )
            }
            val (subtotal, total) = calculateTotals(mappedItems, order.discountAmount)
            val customerLabel = when {
                order.tableNumber.isNotBlank() -> "Meja ${order.tableNumber}"
                order.orderTypeEnum == OrderType.PRE_ORDER -> "Pelanggan PO"
                order.orderTypeEnum == OrderType.MAKOL -> order.platformName.ifBlank { "Pelanggan Makol" }
                else -> "Pelanggan"
            }
            val isPaid = order.orderStatusEnum == OrderStatus.PAID && order.remainingPreOrderDue <= 0L
            val payMethod = when {
                order.paymentMethod.contains("QRIS", ignoreCase = true) -> PaymentMethod.QRIS.label
                order.paymentMethod.contains("Transfer", ignoreCase = true) -> PaymentMethod.TRANSFER.label
                else -> PaymentMethod.TUNAI.label
            }
            return InvoiceRecord(
                cabangId = order.effectiveCabangId,
                cabangName = order.cabangName.ifBlank { cabangNameFallback.ifBlank { DEFAULT_CABANG_NAME } },
                invoiceNumber = nextInvoiceNumber,
                dateKey = order.dateKey.ifBlank { Formatters.todayDateKey() },
                customerName = customerLabel,
                customerAddress = "",
                itemsJson = InvoiceItemsCodec.encode(mappedItems),
                subtotal = subtotal,
                discountAmount = order.discountAmount.coerceAtLeast(0L),
                totalAmount = total,
                note = "",
                showBankBox = true,
                status = if (isPaid) InvoiceStatus.LUNAS.value else InvoiceStatus.BELUM_LUNAS.value,
                paymentMethod = if (isPaid) payMethod else "",
                dueDateKey = if (order.orderTypeEnum == OrderType.PRE_ORDER) order.pickupDateKey else "",
                sourceOrderId = order.id,
                linkedTransactionId = order.parseLinkedTxIds().firstOrNull().orEmpty()
            )
        }
    }
}

object InvoiceNumbering {
    fun branchCode(cabangId: String): String {
        val norm = cabangId.trim().ifBlank { DEFAULT_CABANG_ID }
        val digits = Regex("(\\d+)").find(norm)?.value
        if (!digits.isNullOrBlank()) return "C$digits"
        val alpha = norm.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }.take(3)
        return alpha.ifBlank { "C1" }
    }

    fun yearFromDateKey(dateKey: String): Int {
        val y = dateKey.take(4).toIntOrNull()
        return if (y != null && y in 2020..2100) y else Formatters.todayDateKey().take(4).toIntOrNull() ?: 2026
    }

    fun counterDocId(cabangId: String, year: Int): String {
        val norm = cabangId.trim().ifBlank { DEFAULT_CABANG_ID }
        return "${norm}_$year"
    }

    fun formatInvoiceNumber(cabangId: String, year: Int, sequence: Int): String {
        val code = branchCode(cabangId)
        val seqPadded = sequence.coerceAtLeast(1).toString().padStart(4, '0')
        return "WN-$code-$year-$seqPadded"
    }
}
