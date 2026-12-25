package com.example.model

import androidx.annotation.Keep
import com.example.util.Formatters
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ScheduledOrderStatus(val value: String, val label: String) {
    DIJADWALKAN("DIJADWALKAN", "Dijadwalkan"),
    DIPROSES("DIPROSES", "Diproses"),
    SIAP("SIAP", "Siap"),
    SELESAI("SELESAI", "Selesai"),
    BATAL("BATAL", "Batal");

    val isActive: Boolean get() = this != BATAL && this != SELESAI

    companion object {
        fun fromRaw(raw: String): ScheduledOrderStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: DIJADWALKAN
    }
}

enum class ScheduledOrderType(val value: String, val label: String) {
    AMBIL("AMBIL", "Ambil"),
    ANTAR("ANTAR", "Antar");

    companion object {
        fun fromRaw(raw: String): ScheduledOrderType =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: AMBIL
    }
}

enum class ScheduledOrderTab(val label: String) {
    HARI_INI("Hari Ini"),
    BESOK("Besok"),
    MINGGU_INI("Minggu Ini"),
    SEMUA("Semua")
}

@Keep
@IgnoreExtraProperties
data class ScheduledOrderItemLine(
    val menuId: String = "",
    val name: String = "",
    val qty: Int = 1,
    val price: Long = 0L,
    val note: String = ""
) {
    val lineTotal: Long get() = qty.coerceAtLeast(0).toLong() * price.coerceAtLeast(0L)

    fun toMap(): Map<String, Any> = mapOf(
        "menuId" to menuId.trim().take(128),
        "name" to name.trim().take(80),
        "qty" to qty.coerceIn(1, 9999),
        "price" to price.coerceAtLeast(0L),
        "note" to note.trim().take(120)
    )
}

@Keep
@IgnoreExtraProperties
data class ScheduledOrder(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val customerName: String = "",
    val customerPhone: String = "",
    val dateKey: String = "",
    val timeSlot: String = "10:00",
    val orderType: String = ScheduledOrderType.AMBIL.value,
    val deliveryAddress: String = "",
    val items: List<ScheduledOrderItemLine> = emptyList(),
    val subtotal: Long = 0L,
    val discountAmount: Long = 0L,
    val totalAmount: Long = 0L,
    val dpAmount: Long = 0L,
    val dpWallet: String = PaymentMethod.TUNAI.label,
    val dpTransactionId: String = "",
    val dpRecordedAtMillis: Long = 0L,
    val settlementAmount: Long = 0L,
    val settlementWallet: String = "",
    val settlementTransactionId: String = "",
    val settledAtMillis: Long = 0L,
    val note: String = "",
    val status: String = ScheduledOrderStatus.DIJADWALKAN.value,
    val remindMorningH: Boolean = true,
    val remindMorningTime: String = "07:00",
    val remindHMinusOne: Boolean = true,
    val remindHMinusOneTime: String = "17:00",
    val remindBeforeHoursEnabled: Boolean = true,
    val remindBeforeHours: Int = 2,
    val sentReminderKeys: List<String> = emptyList(),
    val createdByUid: String = "",
    val createdByEmail: String = "",
    val createdByName: String = "",
    val createdByRole: String = UserRole.STAF.value,
    val updatedByEmail: String = "",
    val updatedByName: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val viaStaffMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ScheduledOrderStatus get() = ScheduledOrderStatus.fromRaw(status)
    val orderTypeEnum: ScheduledOrderType get() = ScheduledOrderType.fromRaw(orderType)
    val effectiveCabangId: String get() = cabangId.ifBlank { DEFAULT_CABANG_ID }
    val remainingAmount: Long get() = (totalAmount - dpAmount).coerceAtLeast(0L)
    val isPaidOff: Boolean get() = remainingAmount <= 0L || settlementTransactionId.isNotBlank() || settledAtMillis > 0L

    val itemsSummary: String
        get() = items.filter { it.name.isNotBlank() }
            .joinToString(", ") { "${it.name} x${it.qty}" }

    val shortItemsSummary: String
        get() {
            val clean = items.filter { it.name.isNotBlank() }
            if (clean.isEmpty()) return "Belum ada rincian menu"
            val head = clean.take(3).joinToString(", ") { "${it.name} x${it.qty}" }
            return if (clean.size > 3) "$head (+${clean.size - 3} menu)" else head
        }
}

data class KitchenItemSummary(
    val name: String,
    val totalQty: Int,
    val orderCount: Int
)

data class ScheduledOrderReminderEvent(
    val reminderKey: String,
    val orderId: String,
    val cabangId: String,
    val triggerAtMillis: Long,
    val title: String,
    val body: String
)

object ScheduledOrderCalculations {
    private val JAKARTA_TZ: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    fun calculateTotals(
        items: List<ScheduledOrderItemLine>,
        discountAmount: Long
    ): Pair<Long, Long> {
        val subtotal = items.sumOf { it.lineTotal }.coerceAtLeast(0L)
        val safeDiscount = discountAmount.coerceIn(0L, subtotal)
        val total = (subtotal - safeDiscount).coerceAtLeast(0L)
        return subtotal to total
    }

    fun calculateRemaining(totalAmount: Long, dpAmount: Long): Long =
        (totalAmount - dpAmount).coerceAtLeast(0L)

    fun filterOrders(
        orders: List<ScheduledOrder>,
        tab: ScheduledOrderTab,
        todayKey: String,
        tomorrowKey: String,
        weekEndKey: String,
        selectedCalendarDateKey: String? = null,
        searchQuery: String = ""
    ): List<ScheduledOrder> {
        val q = searchQuery.trim().lowercase()
        return orders.filter { order ->
            val dateOk = if (!selectedCalendarDateKey.isNullOrBlank()) {
                order.dateKey == selectedCalendarDateKey
            } else {
                when (tab) {
                    ScheduledOrderTab.HARI_INI -> order.dateKey == todayKey
                    ScheduledOrderTab.BESOK -> order.dateKey == tomorrowKey
                    ScheduledOrderTab.MINGGU_INI -> order.dateKey in todayKey..weekEndKey
                    ScheduledOrderTab.SEMUA -> true
                }
            }
            val queryOk = q.isEmpty() ||
                order.customerName.lowercase().contains(q) ||
                order.customerPhone.lowercase().contains(q) ||
                order.itemsSummary.lowercase().contains(q) ||
                order.note.lowercase().contains(q)
            dateOk && queryOk
        }.sortedWith(
            compareBy<ScheduledOrder> { it.dateKey }
                .thenBy { normalizeTimeSlot(it.timeSlot) }
                .thenByDescending { it.createdAtMillis }
        )
    }

    fun computeKitchenSummary(
        orders: List<ScheduledOrder>,
        targetDateKey: String
    ): List<KitchenItemSummary> {
        val dayOrders = orders.filter {
            it.dateKey == targetDateKey && it.statusEnum != ScheduledOrderStatus.BATAL
        }
        val qtyMap = mutableMapOf<String, Int>()
        val orderSetMap = mutableMapOf<String, MutableSet<String>>()
        val labelMap = mutableMapOf<String, String>()

        dayOrders.forEach { order ->
            order.items.filter { it.name.isNotBlank() && it.qty > 0 }.forEach { line ->
                val normKey = line.name.trim().lowercase()
                labelMap.putIfAbsent(normKey, line.name.trim())
                qtyMap[normKey] = (qtyMap[normKey] ?: 0) + line.qty
                orderSetMap.getOrPut(normKey) { mutableSetOf() }.add(order.id.ifBlank { order.customerName + order.timeSlot })
            }
        }

        return qtyMap.entries.map { (key, qty) ->
            KitchenItemSummary(
                name = labelMap[key] ?: key,
                totalQty = qty,
                orderCount = orderSetMap[key]?.size ?: 1
            )
        }.sortedWith(compareByDescending<KitchenItemSummary> { it.totalQty }.thenBy { it.name.lowercase() })
    }

    fun orderCountsByDate(orders: List<ScheduledOrder>): Map<String, Int> {
        return orders
            .filter { it.statusEnum != ScheduledOrderStatus.BATAL && it.dateKey.isNotBlank() }
            .groupingBy { it.dateKey }
            .eachCount()
    }

    fun normalizeTimeSlot(raw: String): String {
        val m = Regex("^(\\d{1,2}):(\\d{2})$").find(raw.trim()) ?: return "10:00"
        val hour = m.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: 10
        val minute = m.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    fun dateKeyToEpochMillis(dateKey: String, timeSlot: String): Long {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                timeZone = JAKARTA_TZ
            }
            sdf.parse("$dateKey ${normalizeTimeSlot(timeSlot)}")?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun offsetDateKey(baseDateKey: String, daysOffset: Int): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = JAKARTA_TZ
            }
            val cal = Calendar.getInstance(JAKARTA_TZ).apply {
                time = sdf.parse(baseDateKey) ?: Date()
                add(Calendar.DAY_OF_MONTH, daysOffset)
            }
            sdf.format(cal.time)
        } catch (_: Exception) {
            baseDateKey
        }
    }

    fun computeReminderEvents(
        order: ScheduledOrder,
        branchLabel: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScheduledOrderReminderEvent> {
        if (!order.statusEnum.isActive || order.dateKey.isBlank() || order.id.isBlank()) {
            return emptyList()
        }
        val pickupMillis = dateKeyToEpochMillis(order.dateKey, order.timeSlot)
        if (pickupMillis <= 0L) return emptyList()

        val labelBranch = branchLabel.ifBlank { "Cabang 1" }
        val baseBody = "${order.customerName.ifBlank { "Pelanggan" }} • ${normalizeTimeSlot(order.timeSlot)} • ${order.shortItemsSummary}"
        val candidates = mutableListOf<ScheduledOrderReminderEvent>()

        if (order.remindHMinusOne) {
            val hMinusOneDate = offsetDateKey(order.dateKey, -1)
            val trigger = dateKeyToEpochMillis(hMinusOneDate, order.remindHMinusOneTime)
            if (trigger > nowMillis) {
                candidates.add(
                    ScheduledOrderReminderEvent(
                        reminderKey = "${order.id}_h_minus_1_${hMinusOneDate}_${normalizeTimeSlot(order.remindHMinusOneTime)}",
                        orderId = order.id,
                        cabangId = order.effectiveCabangId,
                        triggerAtMillis = trigger,
                        title = "Persiapan Besok • $labelBranch",
                        body = "Besok ${order.timeSlot}: $baseBody"
                    )
                )
            }
        }

        if (order.remindMorningH) {
            val trigger = dateKeyToEpochMillis(order.dateKey, order.remindMorningTime)
            if (trigger > nowMillis && trigger < pickupMillis) {
                candidates.add(
                    ScheduledOrderReminderEvent(
                        reminderKey = "${order.id}_morning_${order.dateKey}_${normalizeTimeSlot(order.remindMorningTime)}",
                        orderId = order.id,
                        cabangId = order.effectiveCabangId,
                        triggerAtMillis = trigger,
                        title = "Pesanan Hari Ini • $labelBranch",
                        body = baseBody
                    )
                )
            }
        }

        if (order.remindBeforeHoursEnabled && order.remindBeforeHours > 0) {
            val trigger = pickupMillis - order.remindBeforeHours * 60L * 60L * 1000L
            if (trigger > nowMillis) {
                candidates.add(
                    ScheduledOrderReminderEvent(
                        reminderKey = "${order.id}_before_${order.remindBeforeHours}h_${order.dateKey}_${normalizeTimeSlot(order.timeSlot)}",
                        orderId = order.id,
                        cabangId = order.effectiveCabangId,
                        triggerAtMillis = trigger,
                        title = "${order.remindBeforeHours} Jam Lagi • $labelBranch",
                        body = baseBody
                    )
                )
            }
        }

        return candidates.filter { it.reminderKey !in order.sentReminderKeys }
    }

    fun formatPhoneForWhatsApp(rawPhone: String): String {
        val digits = rawPhone.filter(Char::isDigit)
        if (digits.isBlank()) return ""
        return when {
            digits.startsWith("0") -> "62" + digits.drop(1)
            digits.startsWith("62") -> digits
            digits.startsWith("8") -> "62$digits"
            else -> digits
        }
    }

    fun buildWhatsAppUrl(phone: String, message: String = ""): String {
        val cleanPhone = formatPhoneForWhatsApp(phone)
        val encoded = if (message.isNotBlank()) URLEncoder.encode(message, "UTF-8") else ""
        return if (cleanPhone.isNotBlank()) {
            if (encoded.isNotBlank()) "https://wa.me/$cleanPhone?text=$encoded" else "https://wa.me/$cleanPhone"
        } else {
            if (encoded.isNotBlank()) "https://wa.me/?text=$encoded" else "https://wa.me/"
        }
    }

    fun buildWhatsAppShareText(order: ScheduledOrder, branchLabel: String): String = buildString {
        appendLine("*PESANAN TERJADWAL - WARUNG NYANYAK*")
        if (branchLabel.isNotBlank()) appendLine("Cabang: $branchLabel")
        appendLine("Pelanggan: ${order.customerName}")
        if (order.customerPhone.isNotBlank()) appendLine("HP: ${order.customerPhone}")
        appendLine("Jadwal: ${Formatters.formatDateIndonesian(order.dateKey)} pukul ${normalizeTimeSlot(order.timeSlot)}")
        appendLine("Jenis: ${order.orderTypeEnum.label}")
        if (order.orderTypeEnum == ScheduledOrderType.ANTAR && order.deliveryAddress.isNotBlank()) {
            appendLine("Alamat: ${order.deliveryAddress}")
        }
        appendLine("Status: ${order.statusEnum.label}")
        appendLine()
        appendLine("*Daftar Menu:*")
        if (order.items.isEmpty()) {
            appendLine("- (belum dirinci)")
        } else {
            order.items.forEach { item ->
                val notePart = if (item.note.isNotBlank()) " (${item.note})" else ""
                appendLine("- ${item.name} x${item.qty}$notePart = ${Formatters.formatRupiah(item.lineTotal)}")
            }
        }
        appendLine()
        appendLine("Total: ${Formatters.formatRupiah(order.totalAmount)}")
        if (order.dpAmount > 0L) {
            appendLine("DP (${order.dpWallet}): ${Formatters.formatRupiah(order.dpAmount)}")
            appendLine("Sisa Bayar: ${Formatters.formatRupiah(order.remainingAmount)}")
        }
        if (order.note.isNotBlank()) appendLine("Catatan: ${order.note}")
    }.trim()

    fun buildIcsContent(order: ScheduledOrder, branchLabel: String): String {
        val startMillis = dateKeyToEpochMillis(order.dateKey, order.timeSlot).let {
            if (it > 0L) it else System.currentTimeMillis()
        }
        val endMillis = startMillis + 60L * 60L * 1000L
        val utcFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val dtStamp = utcFmt.format(Date())
        val dtStart = utcFmt.format(Date(startMillis))
        val dtEnd = utcFmt.format(Date(endMillis))
        val uid = "wn-scheduled-${order.id.ifBlank { startMillis.toString() }}@warungnyanyak"
        val summary = escapeIcs("Pesanan: ${order.customerName} (${order.orderTypeEnum.label})")
        val desc = escapeIcs(
            buildString {
                append("Cabang: ${branchLabel.ifBlank { "Cabang 1" }}\\n")
                if (order.customerPhone.isNotBlank()) append("HP: ${order.customerPhone}\\n")
                if (order.itemsSummary.isNotBlank()) append("Menu: ${order.itemsSummary}\\n")
                if (order.dpAmount > 0L) append("DP: ${Formatters.formatRupiah(order.dpAmount)} | Sisa: ${Formatters.formatRupiah(order.remainingAmount)}\\n")
                if (order.note.isNotBlank()) append("Catatan: ${order.note}")
            }
        )
        val location = escapeIcs(
            if (order.orderTypeEnum == ScheduledOrderType.ANTAR && order.deliveryAddress.isNotBlank()) {
                order.deliveryAddress
            } else {
                "Warung Nyanyak ${branchLabel.ifBlank { "Cabang 1" }}"
            }
        )

        return buildString {
            append("BEGIN:VCALENDAR\r\n")
            append("VERSION:2.0\r\n")
            append("PRODID:-//Warung Nyanyak//Kas Warung//ID\r\n")
            append("CALSCALE:GREGORIAN\r\n")
            append("BEGIN:VEVENT\r\n")
            append("UID:$uid\r\n")
            append("DTSTAMP:$dtStamp\r\n")
            append("DTSTART:$dtStart\r\n")
            append("DTEND:$dtEnd\r\n")
            append("SUMMARY:$summary\r\n")
            append("DESCRIPTION:$desc\r\n")
            append("LOCATION:$location\r\n")
            append("BEGIN:VALARM\r\n")
            append("TRIGGER:-PT2H\r\n")
            append("ACTION:DISPLAY\r\n")
            append("DESCRIPTION:2 jam lagi - $summary\r\n")
            append("END:VALARM\r\n")
            append("BEGIN:VALARM\r\n")
            append("TRIGGER:-P1D\r\n")
            append("ACTION:DISPLAY\r\n")
            append("DESCRIPTION:Besok - $summary\r\n")
            append("END:VALARM\r\n")
            append("END:VEVENT\r\n")
            append("END:VCALENDAR\r\n")
        }
    }

    fun buildGoogleCalendarUrl(order: ScheduledOrder, branchLabel: String): String {
        val startMillis = dateKeyToEpochMillis(order.dateKey, order.timeSlot).let {
            if (it > 0L) it else System.currentTimeMillis()
        }
        val endMillis = startMillis + 60L * 60L * 1000L
        val utcFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val title = URLEncoder.encode("Pesanan: ${order.customerName} (${order.orderTypeEnum.label})", "UTF-8")
        val details = URLEncoder.encode(buildWhatsAppShareText(order, branchLabel), "UTF-8")
        val location = URLEncoder.encode(
            if (order.orderTypeEnum == ScheduledOrderType.ANTAR && order.deliveryAddress.isNotBlank()) order.deliveryAddress
            else "Warung Nyanyak $branchLabel",
            "UTF-8"
        )
        return "https://calendar.google.com/calendar/render?action=TEMPLATE&text=$title&dates=${utcFmt.format(Date(startMillis))}/${utcFmt.format(Date(endMillis))}&details=$details&location=$location"
    }

    fun toInvoiceRecord(
        order: ScheduledOrder,
        nextInvoiceNumber: String,
        branchLabel: String
    ): InvoiceRecord {
        val invoiceItems = order.items.filter { it.name.isNotBlank() }.map { line ->
            InvoiceItem(
                name = if (line.note.isNotBlank()) "${line.name} (${line.note})" else line.name,
                qty = line.qty.coerceAtLeast(1),
                unitPrice = line.price.coerceAtLeast(0L),
                menuId = line.menuId
            )
        }
        val (subtotal, total) = InvoiceRecord.calculateTotals(invoiceItems, order.discountAmount)
        val noteLines = buildList {
            add("Jadwal ${order.orderTypeEnum.label}: ${Formatters.formatDateIndonesian(order.dateKey)} ${normalizeTimeSlot(order.timeSlot)}")
            if (order.dpAmount > 0L) add("DP (${order.dpWallet}): ${Formatters.formatRupiah(order.dpAmount)}")
            if (order.remainingAmount > 0L && !order.isPaidOff) add("Sisa: ${Formatters.formatRupiah(order.remainingAmount)}")
            if (order.note.isNotBlank()) add(order.note)
        }
        return InvoiceRecord(
            cabangId = order.effectiveCabangId,
            cabangName = branchLabel.ifBlank { DEFAULT_CABANG_NAME },
            invoiceNumber = nextInvoiceNumber,
            dateKey = order.dateKey.ifBlank { Formatters.todayDateKey() },
            customerName = order.customerName.ifBlank { "Pelanggan" },
            customerAddress = if (order.orderTypeEnum == ScheduledOrderType.ANTAR) order.deliveryAddress else order.customerPhone,
            itemsJson = InvoiceItemsCodec.encode(invoiceItems),
            subtotal = subtotal,
            discountAmount = order.discountAmount.coerceIn(0L, subtotal),
            totalAmount = total,
            note = noteLines.joinToString(" • ").take(280),
            showBankBox = true,
            status = if (order.isPaidOff) InvoiceStatus.LUNAS.value else InvoiceStatus.BELUM_LUNAS.value,
            paymentMethod = order.settlementWallet.ifBlank { order.dpWallet },
            dueDateKey = order.dateKey
        )
    }

    private fun escapeIcs(raw: String): String =
        raw.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n")
}
