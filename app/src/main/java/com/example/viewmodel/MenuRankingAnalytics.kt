package com.example.viewmodel

import com.example.model.ALL_CABANG_ID
import com.example.model.MakolOrderStatus
import com.example.model.MakolQueueOrder
import com.example.model.MenuItem
import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class BestSellerPeriod(val label: String) {
    HARI_INI("Hari Ini"),
    MINGGU_INI("Minggu Ini"),
    BULAN_INI("Bulan Ini"),
    SEMUA("Semua")
}

enum class MenuStockStatus(val label: String) {
    TERSEDIA("Tersedia"),
    MENIPIS("Menipis"),
    HABIS("Habis")
}

data class MenuRankingRow(
    val rank: Int,
    val menu: MenuItem,
    val qtySold: Int,
    val stockStatus: MenuStockStatus,
    val shareFraction: Float,
    val isMostPopular: Boolean
)

object MenuRankingAnalytics {
    private val jakartaTz: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val ymdTl = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = jakartaTz
        }
    }

    fun weekStartDateKey(todayDateKey: String): String {
        return try {
            val fmt = ymdTl.get()!!
            val parsed = fmt.parse(todayDateKey) ?: return todayDateKey
            val cal = Calendar.getInstance(jakartaTz).apply {
                time = parsed
                firstDayOfWeek = Calendar.MONDAY
                val dayOfWeek = get(Calendar.DAY_OF_WEEK)
                val daysFromMonday = when (dayOfWeek) {
                    Calendar.SUNDAY -> 6
                    else -> dayOfWeek - Calendar.MONDAY
                }
                add(Calendar.DAY_OF_MONTH, -daysFromMonday)
            }
            fmt.format(cal.time)
        } catch (_: Exception) {
            todayDateKey
        }
    }

    fun isInPeriod(
        dateKey: String,
        period: BestSellerPeriod,
        todayDateKey: String
    ): Boolean {
        if (period == BestSellerPeriod.SEMUA) return true
        val normalized = dateKey.trim()
        if (normalized.isEmpty()) return false
        return when (period) {
            BestSellerPeriod.HARI_INI -> normalized == todayDateKey
            BestSellerPeriod.MINGGU_INI -> {
                val startKey = weekStartDateKey(todayDateKey)
                normalized >= startKey && normalized <= todayDateKey
            }
            BestSellerPeriod.BULAN_INI -> {
                normalized.length >= 7 &&
                    todayDateKey.length >= 7 &&
                    normalized.take(7) == todayDateKey.take(7)
            }
            BestSellerPeriod.SEMUA -> true
        }
    }

    fun computeSoldQtyByMenuId(
        menus: List<MenuItem>,
        salesOrders: List<SalesOrder>,
        makolOrders: List<MakolQueueOrder>,
        period: BestSellerPeriod,
        todayDateKey: String,
        selectedCabangId: String,
        isAllCabangSelected: Boolean
    ): Map<String, Int> {
        if (menus.isEmpty()) return emptyMap()
        val matchAllBranches = isAllCabangSelected || selectedCabangId.isBlank() || selectedCabangId == ALL_CABANG_ID
        val menuIds = HashSet<String>(menus.size * 2)
        val menuIdByLowerName = HashMap<String, String>(menus.size * 2)
        for (menu in menus) {
            if (menu.id.isNotBlank()) menuIds.add(menu.id)
            val normName = menu.name.trim().lowercase(Locale.ROOT)
            if (normName.isNotEmpty() && !menuIdByLowerName.containsKey(normName)) {
                menuIdByLowerName[normName] = menu.id
            }
        }

        val totals = HashMap<String, Int>(menus.size * 2)

        for (order in salesOrders) {
            if (order.orderStatusEnum != OrderStatus.PAID) continue
            if (!matchAllBranches && order.effectiveCabangId != selectedCabangId) continue
            val effectiveDateKey = order.dateKey.ifBlank {
                if (order.orderAtMillis > 0L) Formatters.dateKeyFromMillis(order.orderAtMillis) else ""
            }
            if (!isInPeriod(effectiveDateKey, period, todayDateKey)) continue
            for (line in order.parseItems()) {
                val qty = line.qty
                if (qty <= 0) continue
                val resolvedId = when {
                    line.menuId in menuIds -> line.menuId
                    else -> menuIdByLowerName[line.menuName.trim().lowercase(Locale.ROOT)]
                } ?: continue
                totals[resolvedId] = (totals[resolvedId] ?: 0) + qty
            }
        }

        for (order in makolOrders) {
            if (order.statusEnum == MakolOrderStatus.BATAL) continue
            if (!matchAllBranches && order.effectiveCabangId != selectedCabangId) continue
            val effectiveDateKey = order.dateKey.ifBlank {
                if (order.createdAtMillis > 0L) Formatters.dateKeyFromMillis(order.createdAtMillis) else ""
            }
            if (!isInPeriod(effectiveDateKey, period, todayDateKey)) continue
            for (line in order.items) {
                val qty = line.qty
                if (qty <= 0) continue
                val resolvedId = menuIdByLowerName[line.name.trim().lowercase(Locale.ROOT)] ?: continue
                totals[resolvedId] = (totals[resolvedId] ?: 0) + qty
            }
        }

        return totals
    }

    fun computeRanking(
        menus: List<MenuItem>,
        salesOrders: List<SalesOrder>,
        makolOrders: List<MakolQueueOrder>,
        period: BestSellerPeriod,
        todayDateKey: String,
        selectedCabangId: String,
        isAllCabangSelected: Boolean
    ): List<MenuRankingRow> {
        if (menus.isEmpty()) return emptyList()
        val soldMap = computeSoldQtyByMenuId(
            menus = menus,
            salesOrders = salesOrders,
            makolOrders = makolOrders,
            period = period,
            todayDateKey = todayDateKey,
            selectedCabangId = selectedCabangId,
            isAllCabangSelected = isAllCabangSelected
        )
        val sorted = menus
            .map { it to (soldMap[it.id] ?: 0) }
            .sortedWith(
                compareByDescending<Pair<MenuItem, Int>> { it.second }
                    .thenBy { it.first.name.lowercase(Locale.ROOT) }
            )
        val maxQty = sorted.firstOrNull()?.second ?: 0
        return sorted.mapIndexed { idx, (menu, qty) ->
            val stockStatus = when {
                menu.isOutOfStock -> MenuStockStatus.HABIS
                menu.isLowStock -> MenuStockStatus.MENIPIS
                else -> MenuStockStatus.TERSEDIA
            }
            MenuRankingRow(
                rank = idx + 1,
                menu = menu,
                qtySold = qty,
                stockStatus = stockStatus,
                shareFraction = if (maxQty > 0) (qty.toFloat() / maxQty.toFloat()).coerceIn(0f, 1f) else 0f,
                isMostPopular = idx == 0 && qty > 0
            )
        }
    }

    fun topThreeMenuIds(soldQtyByMenuId: Map<String, Int>): Set<String> {
        return soldQtyByMenuId.entries
            .filter { it.value > 0 }
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy { it.key }
            )
            .take(3)
            .map { it.key }
            .toSet()
    }
}
