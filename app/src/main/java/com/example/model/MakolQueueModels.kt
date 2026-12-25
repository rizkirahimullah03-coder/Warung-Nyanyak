package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToLong

enum class MakolPlatformKey(
    val canonicalName: String,
    val shortLabel: String,
    val brandColorHex: Long,
    val softBgHex: Long
) {
    GRAB("GrabFood", "Grab", 0xFF00B14FL, 0xFFE6F7EDL),
    GOFOOD("GoFood", "GoFood", 0xFFEE2737L, 0xFFFCE8EAL),
    SHOPEEFOOD("ShopeeFood", "ShopeeFood", 0xFFEE4D2DL, 0xFFFDECE8L),
    LAINNYA("Makol", "Makol", 0xFFB3342FL, 0xFFF9EBEA);

    companion object {
        val primaryChoices: List<MakolPlatformKey> = listOf(GRAB, GOFOOD)

        fun fromRaw(raw: String): MakolPlatformKey {
            val clean = raw.trim().lowercase()
            return when {
                clean.contains("grab") -> GRAB
                clean.contains("go") -> GOFOOD
                clean.contains("shopee") -> SHOPEEFOOD
                else -> LAINNYA
            }
        }

        fun canonicalize(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return GRAB.canonicalName
            return when (fromRaw(trimmed)) {
                GRAB -> GRAB.canonicalName
                GOFOOD -> GOFOOD.canonicalName
                SHOPEEFOOD -> SHOPEEFOOD.canonicalName
                LAINNYA -> trimmed.take(40)
            }
        }
    }
}

enum class MakolOrderStatus(val value: String, val label: String) {
    BARU("BARU", "Baru"),
    DIPROSES("DIPROSES", "Diproses"),
    SIAP("SIAP", "Siap"),
    SELESAI("SELESAI", "Selesai"),
    BATAL("BATAL", "Batal");

    val isActiveQueue: Boolean get() = this == BARU || this == DIPROSES
    val isRecordedIncome: Boolean get() = this == SIAP || this == SELESAI

    companion object {
        fun fromRaw(raw: String): MakolOrderStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: BARU
    }
}

@Keep
@IgnoreExtraProperties
data class MakolOrderItemLine(
    val name: String = "",
    val qty: Int = 1,
    val price: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(80),
        "qty" to qty.coerceIn(1, 999),
        "price" to price.coerceAtLeast(0L)
    )
}

/**
 * Pesanan Antrian Makol (GrabFood / GoFood / dll.) pada koleksi `antrian_makol`.
 * Saat status berubah ke SIAP, sistem otomatis mencatat 1 transaksi pemasukan kategori "Makol"
 * ke dompet "Saldo Platform" sebesar `netAmount` dan menyimpan `linkedTransactionId`.
 * Jika dibatalkan setelah tercatat, transaksi tertaut otomatis dibalik (soft-delete).
 */
@Keep
@IgnoreExtraProperties
data class MakolQueueOrder(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val platform: String = MakolPlatformKey.GRAB.canonicalName,
    val orderNumber: String = "",
    val normalizedOrderNumber: String = "",
    val grossAmount: Long = 0L,
    val feeInputMode: String = FeeInputMode.PERSEN.value,
    val feeInputValue: Long = 20L,
    val platformFee: Long = 0L,
    val netAmount: Long = 0L,
    val items: List<MakolOrderItemLine> = emptyList(),
    val note: String = "",
    val status: String = MakolOrderStatus.BARU.value,
    val dateKey: String = "",
    val createdAtMillis: Long = 0L,
    val readyAtMillis: Long = 0L,
    val completedAtMillis: Long = 0L,
    val cancelledAtMillis: Long = 0L,
    val cancelReason: String = "",
    val cancelledByName: String = "",
    val cancelledByEmail: String = "",
    val linkedTransactionId: String = "",
    val source: String = "QUICK",
    val needsReview: Boolean = false,
    val uncertainFields: List<String> = emptyList(),
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val createdByRole: String = UserRole.STAF.value,
    val updatedByEmail: String = "",
    val updatedByName: String = "",
    val updatedAtMillis: Long = 0L,
    val viaStaffMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val platformKey: MakolPlatformKey get() = MakolPlatformKey.fromRaw(platform)
    val statusEnum: MakolOrderStatus get() = MakolOrderStatus.fromRaw(status)
    val feeModeEnum: FeeInputMode get() = FeeInputMode.fromRaw(feeInputMode)
    val effectiveCabangId: String get() = cabangId.ifBlank { DEFAULT_CABANG_ID }
    val hasRecordedTransaction: Boolean get() = linkedTransactionId.isNotBlank()
    val effectiveItemsSummary: String
        get() = items.filter { it.name.isNotBlank() }
            .joinToString(", ") { "${it.qty}x ${it.name}" }
}

data class MakolPlatformFeeRule(
    val platform: String = MakolPlatformKey.GRAB.canonicalName,
    val feeMode: FeeInputMode = FeeInputMode.PERSEN,
    val feeValue: Long = 20L
) {
    fun feeLabel(): String = when (feeMode) {
        FeeInputMode.NONE -> "Tanpa potongan"
        FeeInputMode.PERSEN -> "$feeValue%"
        FeeInputMode.NOMINAL -> "Rp $feeValue"
    }
}

data class MakolFeeSettings(
    val cabangId: String = DEFAULT_CABANG_ID,
    val rules: Map<String, MakolPlatformFeeRule> = defaultRules(),
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L
) {
    fun ruleFor(platform: String): MakolPlatformFeeRule {
        val canonical = MakolPlatformKey.canonicalize(platform)
        val matched = rules.entries.firstOrNull {
            it.key.equals(canonical, ignoreCase = true) ||
                it.key.equals(platform.trim(), ignoreCase = true)
        }?.value
        return matched ?: MakolPlatformFeeRule(
            platform = canonical,
            feeMode = FeeInputMode.PERSEN,
            feeValue = 20L
        )
    }

    companion object {
        const val DOC_PREFIX = "makol_fees"

        fun docId(cabangId: String): String {
            val safe = cabangId.ifBlank { DEFAULT_CABANG_ID }
            return "${DOC_PREFIX}_$safe"
        }

        fun defaultRules(): Map<String, MakolPlatformFeeRule> = mapOf(
            MakolPlatformKey.GRAB.canonicalName to MakolPlatformFeeRule(
                platform = MakolPlatformKey.GRAB.canonicalName,
                feeMode = FeeInputMode.PERSEN,
                feeValue = 20L
            ),
            MakolPlatformKey.GOFOOD.canonicalName to MakolPlatformFeeRule(
                platform = MakolPlatformKey.GOFOOD.canonicalName,
                feeMode = FeeInputMode.PERSEN,
                feeValue = 20L
            ),
            MakolPlatformKey.SHOPEEFOOD.canonicalName to MakolPlatformFeeRule(
                platform = MakolPlatformKey.SHOPEEFOOD.canonicalName,
                feeMode = FeeInputMode.PERSEN,
                feeValue = 20L
            )
        )
    }
}

data class MakolPlatformBalanceRow(
    val platform: String,
    val masuk: Long = 0L,
    val keluar: Long = 0L,
    val orderCount: Int = 0,
    val grossTotal: Long = 0L,
    val feeTotal: Long = 0L,
    val netTotal: Long = 0L
) {
    val saldo: Long get() = masuk - keluar
}

data class MakolDailyReportSummary(
    val dateKey: String,
    val orderCount: Int = 0,
    val grossTotal: Long = 0L,
    val feeTotal: Long = 0L,
    val netTotal: Long = 0L,
    val byPlatform: List<MakolPlatformBalanceRow> = emptyList()
)

data class MakolScreenshotDraft(
    val id: String = "",
    val sourceUriString: String = "",
    val platform: String = MakolPlatformKey.GRAB.canonicalName,
    val orderNumber: String = "",
    val grossAmount: Long = 0L,
    val items: List<MakolOrderItemLine> = emptyList(),
    val uncertainFields: List<String> = emptyList(),
    val warningNote: String = ""
) {
    val needsReview: Boolean get() = uncertainFields.isNotEmpty() || grossAmount <= 0L
}

object MakolCalculations {
    const val DEFAULT_DELAY_WARNING_MINUTES = 10L
    const val DEFAULT_DELAY_URGENT_MINUTES = 20L

    fun normalizeOrderNumber(raw: String): String =
        raw.trim().uppercase().replace(Regex("\\s+"), "")

    fun calculateFee(grossAmount: Long, mode: FeeInputMode, value: Long): Long {
        if (grossAmount <= 0L || value <= 0L) return 0L
        return when (mode) {
            FeeInputMode.NONE -> 0L
            FeeInputMode.NOMINAL -> value.coerceAtMost(grossAmount)
            FeeInputMode.PERSEN -> {
                val pct = value.coerceIn(0L, 100L)
                ((grossAmount * pct) / 100.0).roundToLong().coerceIn(0L, grossAmount)
            }
        }
    }

    fun calculateNet(grossAmount: Long, mode: FeeInputMode, value: Long): Long {
        if (grossAmount <= 0L) return 0L
        return (grossAmount - calculateFee(grossAmount, mode, value)).coerceAtLeast(0L)
    }

    fun findDuplicateOrder(
        existingOrders: List<MakolQueueOrder>,
        orderNumber: String,
        cabangId: String,
        excludeOrderId: String? = null
    ): MakolQueueOrder? {
        val norm = normalizeOrderNumber(orderNumber)
        if (norm.isBlank()) return null
        val targetCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        return existingOrders.firstOrNull { order ->
            order.id != excludeOrderId &&
                order.effectiveCabangId == targetCabang &&
                order.statusEnum != MakolOrderStatus.BATAL &&
                normalizeOrderNumber(order.orderNumber) == norm
        }
    }

    fun elapsedMinutes(createdAtMillis: Long, nowMillis: Long): Long {
        if (createdAtMillis <= 0L || nowMillis <= createdAtMillis) return 0L
        return (nowMillis - createdAtMillis) / 60_000L
    }

    /**
     * Menghitung saldo per platform (GrabFood, GoFood, dll.) dari seluruh transaksi aktif
     * pada metode bayar `Saldo Platform` (termasuk pemasukan Makol & pencairan/pengeluaran).
     */
    fun computePlatformBalances(transactions: List<WarungTransaction>): List<MakolPlatformBalanceRow> {
        val active = transactions.filter { !it.softDeleted }
        val masuk = mutableMapOf<String, Long>()
        val keluar = mutableMapOf<String, Long>()
        val count = mutableMapOf<String, Int>()
        val gross = mutableMapOf<String, Long>()
        val fee = mutableMapOf<String, Long>()
        val net = mutableMapOf<String, Long>()

        fun keyOf(raw: String): String {
            val trimmed = raw.trim()
            return if (trimmed.isBlank()) "Lainnya" else MakolPlatformKey.canonicalize(trimmed)
        }

        // Pastikan GrabFood & GoFood selalu tampil meskipun saldo 0
        listOf(MakolPlatformKey.GRAB.canonicalName, MakolPlatformKey.GOFOOD.canonicalName).forEach {
            masuk[it] = 0L
            keluar[it] = 0L
        }

        active.forEach { tx ->
            if (tx.entryKindEnum == EntryKind.PINDAH_DANA) {
                if (tx.paymentMethodEnum == PaymentMethod.SALDO_PLATFORM) {
                    val p = keyOf(tx.platformName)
                    keluar[p] = (keluar[p] ?: 0L) + tx.amount
                }
                if (tx.targetPaymentMethodEnum == PaymentMethod.SALDO_PLATFORM) {
                    val p = keyOf(tx.platformName)
                    masuk[p] = (masuk[p] ?: 0L) + tx.amount
                }
                return@forEach
            }
            if (tx.paymentMethodEnum == PaymentMethod.SALDO_PLATFORM) {
                val p = keyOf(tx.platformName)
                if (tx.transactionType == TransactionType.PEMASUKAN) {
                    masuk[p] = (masuk[p] ?: 0L) + tx.amount
                    if (tx.isMakol) {
                        count[p] = (count[p] ?: 0) + 1
                        gross[p] = (gross[p] ?: 0L) + tx.effectiveGrossAmount
                        fee[p] = (fee[p] ?: 0L) + tx.platformFee
                        net[p] = (net[p] ?: 0L) + tx.amount
                    }
                } else {
                    keluar[p] = (keluar[p] ?: 0L) + tx.amount
                }
            }
        }

        val allKeys = (masuk.keys + keluar.keys + count.keys).distinct()
        return allKeys.map { p ->
            MakolPlatformBalanceRow(
                platform = p,
                masuk = masuk[p] ?: 0L,
                keluar = keluar[p] ?: 0L,
                orderCount = count[p] ?: 0,
                grossTotal = gross[p] ?: 0L,
                feeTotal = fee[p] ?: 0L,
                netTotal = net[p] ?: 0L
            )
        }.sortedWith(
            compareBy<MakolPlatformBalanceRow> {
                when (MakolPlatformKey.fromRaw(it.platform)) {
                    MakolPlatformKey.GRAB -> 0
                    MakolPlatformKey.GOFOOD -> 1
                    MakolPlatformKey.SHOPEEFOOD -> 2
                    MakolPlatformKey.LAINNYA -> 3
                }
            }.thenBy { it.platform.lowercase() }
        )
    }

    /**
     * Laporan Makol harian berdasarkan pesanan yang tercatat (SIAP / SELESAI) dan/atau
     * transaksi Makol aktif pada tanggal tersebut.
     */
    fun computeDailyReport(
        dateKey: String,
        transactions: List<WarungTransaction>
    ): MakolDailyReportSummary {
        val dayMakolTx = transactions.filter {
            !it.softDeleted &&
                it.dateKey == dateKey &&
                it.entryKindEnum == EntryKind.OPERASIONAL &&
                it.transactionType == TransactionType.PEMASUKAN &&
                it.isMakol
        }
        val grouped = dayMakolTx.groupBy {
            val raw = it.platformName.trim()
            if (raw.isBlank()) "Lainnya" else MakolPlatformKey.canonicalize(raw)
        }
        val rows = grouped.entries.map { (platform, list) ->
            MakolPlatformBalanceRow(
                platform = platform,
                masuk = list.sumOf { it.amount },
                keluar = 0L,
                orderCount = list.size,
                grossTotal = list.sumOf { it.effectiveGrossAmount },
                feeTotal = list.sumOf { it.platformFee },
                netTotal = list.sumOf { it.amount }
            )
        }.sortedByDescending { it.netTotal }

        return MakolDailyReportSummary(
            dateKey = dateKey,
            orderCount = rows.sumOf { it.orderCount },
            grossTotal = rows.sumOf { it.grossTotal },
            feeTotal = rows.sumOf { it.feeTotal },
            netTotal = rows.sumOf { it.netTotal },
            byPlatform = rows
        )
    }
}
