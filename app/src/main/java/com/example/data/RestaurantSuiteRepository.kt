package com.example.data

import android.util.Log
import com.example.messaging.DailyDigestReceiver
import com.example.model.ALL_CABANG_ID
import com.example.model.ApprovalActionKind
import com.example.model.ApprovalAuditLog
import com.example.model.ApprovalPolicySettings
import com.example.model.BackupStatusSettings
import com.example.model.BillItemLine
import com.example.model.BillingSettings
import com.example.model.BranchTargetSettings
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DEFAULT_CABANG_NAME
import com.example.model.DailyDigestSnapshot
import com.example.model.DailySummaryRecord
import com.example.model.DebtKind
import com.example.model.DiningTable
import com.example.model.DiningTableStatus
import com.example.model.EntryKind
import com.example.model.KitchenStatus
import com.example.model.KitchenTicket
import com.example.model.MenuItem
import com.example.model.MenuRecipe
import com.example.model.MonthlySummaryRecord
import com.example.model.NotificationKind
import com.example.model.NotificationTargetKind
import com.example.model.OpenBill
import com.example.model.OpenBillPlanner
import com.example.model.OpenBillStatus
import com.example.model.OrderItemLine
import com.example.model.OrderPaymentSplit
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.PaymentMethod
import com.example.model.PurchasePaymentMode
import com.example.model.PurchaseRecord
import com.example.model.QueueNumberFormatter
import com.example.model.RecipeEngine
import com.example.model.RecipeIngredientLine
import com.example.model.SalesOrder
import com.example.model.StockItem
import com.example.model.SummaryDelta
import com.example.model.SummaryDeltaCalculator
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WARUNG_ID
import com.example.util.Formatters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

class RestaurantSuiteRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun uid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")

    private fun email(): String =
        auth.currentUser?.email?.trim()?.lowercase().orEmpty()

    private fun displayName(): String =
        auth.currentUser?.displayName?.trim()?.take(80)?.ifBlank {
            email().substringBefore("@").ifBlank { "Pengguna" }
        } ?: "Pengguna"

    private fun cleanCabang(cabangId: String): String =
        if (cabangId == ALL_CABANG_ID || cabangId.isBlank()) DEFAULT_CABANG_ID else cabangId.trim()

    private fun applySummaryDeltaBestEffort(cabangId: String, dateKey: String, delta: SummaryDelta) {
        if (delta.isZero || dateKey.length < 7) return
        val safeCabang = cleanCabang(cabangId)
        val monthKey = DailySummaryRecord.monthKeyOf(dateKey)
        val now = System.currentTimeMillis()
        try {
            db.collection("ringkasan_harian")
                .document(DailySummaryRecord.docId(safeCabang, dateKey))
                .set(delta.toDailyFirestoreUpdates(safeCabang, dateKey, now), SetOptions.merge())
            db.collection("ringkasan_bulanan")
                .document(MonthlySummaryRecord.docId(safeCabang, monthKey))
                .set(delta.toMonthlyFirestoreUpdates(safeCabang, monthKey, now), SetOptions.merge())
        } catch (err: Exception) {
            Log.w("SuiteRepo", "Gagal memperbarui ringkasan ($safeCabang/$dateKey)", err)
        }
    }

    // ========================================================================
    // 1. NOMOR ANTRIAN & TIKET DAPUR
    // ========================================================================

    suspend fun allocateNextQueueNumber(cabangId: String, dateKey: String = Formatters.todayDateKey()): Pair<Int, String> {
        val safeCabang = cleanCabang(cabangId)
        val counterRef = db.collection("antrian_dapur_counter")
            .document(QueueNumberFormatter.counterDocId(safeCabang, dateKey))
        val seq = db.runTransaction { tx ->
            val snap = tx.get(counterRef)
            val current = (snap.getLong("lastSeq") ?: 0L).toInt()
            val next = current + 1
            tx.set(
                counterRef,
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to safeCabang,
                    "dateKey" to dateKey,
                    "lastSeq" to next,
                    "updatedAtMillis" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            )
            next
        }.await()
        return seq to QueueNumberFormatter.format(seq)
    }

    fun observeKitchenTickets(cabangId: String, dateKey: String = Formatters.todayDateKey()): Flow<List<KitchenTicket>> {
        val safeCabang = cleanCabang(cabangId)
        return db.collection("tiket_dapur")
            .whereEqualTo("cabangId", safeCabang)
            .whereEqualTo("dateKey", dateKey)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(KitchenTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.sortedBy { it.queueSeq }
            }
            .catch { err ->
                Log.w("SuiteRepo", "Gagal memuat tiket_dapur", err)
                emit(emptyList())
            }
    }

    suspend fun createKitchenTicket(
        cabangId: String,
        cabangName: String,
        orderType: OrderType,
        tableNumber: String,
        items: List<OrderItemLine>,
        note: String,
        sourceOrderId: String = "",
        sourceBillId: String = "",
        existingQueueNumber: String = "",
        isAddition: Boolean = false,
        dateKey: String = Formatters.todayDateKey()
    ): Result<KitchenTicket> = runCatching {
        require(items.isNotEmpty()) { "Pilih minimal 1 menu untuk tiket dapur." }
        val safeCabang = cleanCabang(cabangId)
        val (seq, queueNo) = if (existingQueueNumber.isNotBlank()) {
            val parsed = existingQueueNumber.substringAfter("-", "1").toIntOrNull() ?: 1
            parsed to existingQueueNumber
        } else {
            allocateNextQueueNumber(safeCabang, dateKey)
        }
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val itemsJson = SalesOrder.encodeOrderItems(items)
        val payload = mapOf(
            "warungId" to WARUNG_ID,
            "cabangId" to safeCabang,
            "cabangName" to cabangName.ifBlank { DEFAULT_CABANG_NAME },
            "dateKey" to dateKey,
            "queueNumber" to queueNo,
            "queueSeq" to seq,
            "orderType" to orderType.value,
            "tableNumber" to tableNumber.trim().take(24),
            "sourceOrderId" to sourceOrderId,
            "sourceBillId" to sourceBillId,
            "itemsJson" to itemsJson,
            "note" to note.trim().take(240),
            "status" to KitchenStatus.BARU.value,
            "isAddition" to isAddition,
            "createdByUid" to uid(),
            "createdByEmail" to email(),
            "createdByName" to displayName(),
            "createdAtMillis" to now,
            "cookingAtMillis" to 0L,
            "readyAtMillis" to 0L,
            "updatedAtMillis" to now,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("tiket_dapur").document(id).set(payload).await()
        KitchenTicket(
            id = id,
            cabangId = safeCabang,
            cabangName = cabangName.ifBlank { DEFAULT_CABANG_NAME },
            dateKey = dateKey,
            queueNumber = queueNo,
            queueSeq = seq,
            orderType = orderType.value,
            tableNumber = tableNumber.trim(),
            sourceOrderId = sourceOrderId,
            sourceBillId = sourceBillId,
            itemsJson = itemsJson,
            note = note.trim(),
            status = KitchenStatus.BARU.value,
            isAddition = isAddition,
            createdByUid = uid(),
            createdByEmail = email(),
            createdByName = displayName(),
            createdAtMillis = now,
            updatedAtMillis = now
        )
    }

    suspend fun updateKitchenStatus(ticket: KitchenTicket, nextStatus: KitchenStatus): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val updates = mutableMapOf<String, Any>(
            "warungId" to WARUNG_ID,
            "cabangId" to ticket.effectiveCabangId,
            "dateKey" to ticket.dateKey.ifBlank { Formatters.todayDateKey() },
            "status" to nextStatus.value,
            "updatedAtMillis" to now,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (nextStatus == KitchenStatus.DIMASAK) updates["cookingAtMillis"] = now
        if (nextStatus == KitchenStatus.SIAP) updates["readyAtMillis"] = now
        db.collection("tiket_dapur").document(ticket.id).set(updates, SetOptions.merge()).await()
    }

    // ========================================================================
    // 2. MEJA & BILL TERBUKA
    // ========================================================================

    fun observeTables(cabangId: String): Flow<List<DiningTable>> {
        val safeCabang = cleanCabang(cabangId)
        return db.collection("meja_warung")
            .whereEqualTo("cabangId", safeCabang)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(DiningTable::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.sortedWith(compareBy<DiningTable> { it.sortOrder }.thenBy { it.name.lowercase() })
            }
            .catch { emit(emptyList()) }
    }

    suspend fun addTable(cabangId: String, name: String, capacity: Int): Result<DiningTable> = runCatching {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= 40) { "Nama meja wajib 1–40 karakter." }
        val safeCabang = cleanCabang(cabangId)
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val sortOrder = trimmed.filter { it.isDigit() }.toIntOrNull() ?: 99
        val payload = mapOf(
            "warungId" to WARUNG_ID,
            "cabangId" to safeCabang,
            "name" to trimmed,
            "capacity" to capacity.coerceIn(1, 50),
            "sortOrder" to sortOrder,
            "status" to DiningTableStatus.KOSONG.value,
            "activeBillId" to "",
            "updatedAtMillis" to now,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("meja_warung").document(id).set(payload).await()
        DiningTable(
            id = id,
            cabangId = safeCabang,
            name = trimmed,
            capacity = capacity.coerceIn(1, 50),
            sortOrder = sortOrder,
            status = DiningTableStatus.KOSONG.value,
            updatedAtMillis = now
        )
    }

    suspend fun deleteTable(table: DiningTable): Result<Unit> = runCatching {
        require(!table.isOccupied) { "Kosongkan / bayar bill meja terlebih dahulu sebelum menghapus." }
        db.collection("meja_warung").document(table.id).delete().await()
    }

    fun observeOpenBills(cabangId: String): Flow<List<OpenBill>> {
        val safeCabang = cleanCabang(cabangId)
        return db.collection("bill_terbuka")
            .whereEqualTo("cabangId", safeCabang)
            .whereEqualTo("status", OpenBillStatus.OPEN.value)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(OpenBill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.sortedBy { it.openedAtMillis }
            }
            .catch { emit(emptyList()) }
    }

    suspend fun openOrAddToTableBill(
        table: DiningTable,
        existingBill: OpenBill?,
        cabangName: String,
        newItems: List<OrderItemLine>,
        customerName: String,
        customerPhone: String,
        note: String,
        billingSettings: BillingSettings,
        sendToKitchen: Boolean
    ): Result<Pair<OpenBill, KitchenTicket?>> = runCatching {
        require(newItems.isNotEmpty()) { "Pilih minimal 1 menu." }
        val safeCabang = cleanCabang(table.effectiveCabangId)
        val dateKey = Formatters.todayDateKey()
        val now = System.currentTimeMillis()
        val isAddition = existingBill != null

        val queueNo = existingBill?.queueNumber?.takeIf { it.isNotBlank() }
            ?: allocateNextQueueNumber(safeCabang, dateKey).second

        val addedLines = newItems.map { item ->
            BillItemLine(
                lineId = UUID.randomUUID().toString(),
                menuId = item.menuId,
                menuName = item.menuName,
                category = item.category,
                qty = item.qty.coerceAtLeast(1),
                paidQty = 0,
                unitSellPrice = item.unitSellPrice,
                variantsExtraPrice = item.variantsExtraPrice,
                variantsLabel = item.variantsLabel,
                note = item.note,
                sentToKitchen = sendToKitchen,
                addedAtMillis = now
            )
        }
        val mergedItems = existingBill?.parseItems().orEmpty() + addedLines
        val breakdown = OpenBillPlanner.recalculateTotals(
            items = mergedItems,
            discountAmount = existingBill?.discountAmount ?: 0L,
            billingSettings = billingSettings
        )

        val billId = existingBill?.id ?: UUID.randomUUID().toString()
        val billMap = mapOf(
            "warungId" to WARUNG_ID,
            "cabangId" to safeCabang,
            "cabangName" to cabangName.ifBlank { DEFAULT_CABANG_NAME },
            "tableId" to table.id,
            "tableName" to table.name,
            "queueNumber" to queueNo,
            "customerName" to customerName.ifBlank { existingBill?.customerName.orEmpty() }.take(80),
            "customerPhone" to customerPhone.ifBlank { existingBill?.customerPhone.orEmpty() }.take(30),
            "itemsJson" to OpenBill.encodeItems(mergedItems),
            "subtotal" to breakdown.subtotal,
            "discountAmount" to breakdown.discountAmount,
            "taxAmount" to breakdown.taxAmount,
            "serviceChargeAmount" to breakdown.serviceChargeAmount,
            "roundingAmount" to breakdown.roundingAmount,
            "grandTotal" to breakdown.finalTotal,
            "paidAmount" to (existingBill?.paidAmount ?: 0L),
            "paymentsJson" to (existingBill?.paymentsJson ?: "[]"),
            "linkedOrderIdsJson" to (existingBill?.linkedOrderIdsJson ?: "[]"),
            "note" to note.ifBlank { existingBill?.note.orEmpty() }.take(240),
            "status" to OpenBillStatus.OPEN.value,
            "dateKey" to (existingBill?.dateKey?.ifBlank { dateKey } ?: dateKey),
            "openedByUid" to (existingBill?.openedByUid?.ifBlank { uid() } ?: uid()),
            "openedByEmail" to (existingBill?.openedByEmail?.ifBlank { email() } ?: email()),
            "openedByName" to (existingBill?.openedByName?.ifBlank { displayName() } ?: displayName()),
            "openedAtMillis" to (existingBill?.openedAtMillis?.takeIf { it > 0L } ?: now),
            "updatedAtMillis" to now,
            "closedAtMillis" to 0L,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val batch = db.batch()
        batch.set(db.collection("bill_terbuka").document(billId), billMap, SetOptions.merge())
        batch.set(
            db.collection("meja_warung").document(table.id),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabang,
                "status" to DiningTableStatus.TERISI.value,
                "activeBillId" to billId,
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        batch.commit().await()

        val savedBill = OpenBill(
            id = billId,
            cabangId = safeCabang,
            cabangName = cabangName.ifBlank { DEFAULT_CABANG_NAME },
            tableId = table.id,
            tableName = table.name,
            queueNumber = queueNo,
            customerName = customerName.ifBlank { existingBill?.customerName.orEmpty() },
            customerPhone = customerPhone.ifBlank { existingBill?.customerPhone.orEmpty() },
            itemsJson = OpenBill.encodeItems(mergedItems),
            subtotal = breakdown.subtotal,
            discountAmount = breakdown.discountAmount,
            taxAmount = breakdown.taxAmount,
            serviceChargeAmount = breakdown.serviceChargeAmount,
            roundingAmount = breakdown.roundingAmount,
            grandTotal = breakdown.finalTotal,
            paidAmount = existingBill?.paidAmount ?: 0L,
            paymentsJson = existingBill?.paymentsJson ?: "[]",
            linkedOrderIdsJson = existingBill?.linkedOrderIdsJson ?: "[]",
            note = note.ifBlank { existingBill?.note.orEmpty() },
            status = OpenBillStatus.OPEN.value,
            dateKey = existingBill?.dateKey?.ifBlank { dateKey } ?: dateKey,
            openedByUid = existingBill?.openedByUid?.ifBlank { uid() } ?: uid(),
            openedByEmail = existingBill?.openedByEmail?.ifBlank { email() } ?: email(),
            openedByName = existingBill?.openedByName?.ifBlank { displayName() } ?: displayName(),
            openedAtMillis = existingBill?.openedAtMillis?.takeIf { it > 0L } ?: now,
            updatedAtMillis = now
        )

        val ticket = if (sendToKitchen) {
            createKitchenTicket(
                cabangId = safeCabang,
                cabangName = cabangName,
                orderType = OrderType.MAKAN_DI_TEMPAT,
                tableNumber = table.name,
                items = newItems,
                note = note,
                sourceBillId = billId,
                existingQueueNumber = queueNo,
                isAddition = isAddition,
                dateKey = dateKey
            ).getOrNull()
        } else null

        savedBill to ticket
    }

    suspend fun removeItemFromBill(
        bill: OpenBill,
        lineId: String,
        billingSettings: BillingSettings,
        approverName: String = "",
        approverRole: UserRole = UserRole.OWNER,
        reason: String = ""
    ): Result<OpenBill> = runCatching {
        val current = bill.parseItems()
        val removed = current.firstOrNull { it.lineId == lineId }
            ?: throw IllegalArgumentException("Item tidak ditemukan.")
        val remaining = current.filterNot { it.lineId == lineId }
        val breakdown = OpenBillPlanner.recalculateTotals(remaining, bill.discountAmount, billingSettings)
        val now = System.currentTimeMillis()
        db.collection("bill_terbuka").document(bill.id)
            .set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to bill.effectiveCabangId,
                    "itemsJson" to OpenBill.encodeItems(remaining),
                    "subtotal" to breakdown.subtotal,
                    "taxAmount" to breakdown.taxAmount,
                    "serviceChargeAmount" to breakdown.serviceChargeAmount,
                    "roundingAmount" to breakdown.roundingAmount,
                    "grandTotal" to breakdown.finalTotal,
                    "updatedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

        if (removed.sentToKitchen) {
            recordAuditLog(
                cabangId = bill.effectiveCabangId,
                actionKind = ApprovalActionKind.HAPUS_ITEM_DAPUR,
                referenceLabel = "${bill.tableName} • ${bill.queueNumber} • ${removed.menuName}",
                reason = reason.ifBlank { "Hapus item dapur" },
                amount = removed.lineTotal,
                approverName = approverName.ifBlank { displayName() },
                approverRole = approverRole
            )
        }
        bill.copy(
            itemsJson = OpenBill.encodeItems(remaining),
            subtotal = breakdown.subtotal,
            taxAmount = breakdown.taxAmount,
            serviceChargeAmount = breakdown.serviceChargeAmount,
            roundingAmount = breakdown.roundingAmount,
            grandTotal = breakdown.finalTotal,
            updatedAtMillis = now
        )
    }

    suspend fun moveBillToTable(bill: OpenBill, fromTable: DiningTable, toTable: DiningTable): Result<Unit> = runCatching {
        require(!toTable.isOccupied) { "Meja ${toTable.name} sedang terisi. Gunakan Gabung Bill jika ingin menggabungkan." }
        val now = System.currentTimeMillis()
        val batch = db.batch()
        batch.set(
            db.collection("bill_terbuka").document(bill.id),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to bill.effectiveCabangId,
                "tableId" to toTable.id,
                "tableName" to toTable.name,
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        batch.set(
            db.collection("meja_warung").document(fromTable.id),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to fromTable.effectiveCabangId,
                "status" to DiningTableStatus.KOSONG.value,
                "activeBillId" to "",
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        batch.set(
            db.collection("meja_warung").document(toTable.id),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to toTable.effectiveCabangId,
                "status" to DiningTableStatus.TERISI.value,
                "activeBillId" to bill.id,
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        batch.commit().await()
    }

    suspend fun mergeBills(
        primary: OpenBill,
        secondary: OpenBill,
        billingSettings: BillingSettings
    ): Result<Unit> = runCatching {
        require(primary.id != secondary.id) { "Pilih dua bill berbeda untuk digabung." }
        val mergedItems = OpenBillPlanner.mergeBills(primary, secondary)
        val mergedDiscount = primary.discountAmount + secondary.discountAmount
        val breakdown = OpenBillPlanner.recalculateTotals(mergedItems, mergedDiscount, billingSettings)
        val mergedPaid = primary.paidAmount + secondary.paidAmount
        val now = System.currentTimeMillis()
        val batch = db.batch()
        batch.set(
            db.collection("bill_terbuka").document(primary.id),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to primary.effectiveCabangId,
                "itemsJson" to OpenBill.encodeItems(mergedItems),
                "subtotal" to breakdown.subtotal,
                "discountAmount" to breakdown.discountAmount,
                "taxAmount" to breakdown.taxAmount,
                "serviceChargeAmount" to breakdown.serviceChargeAmount,
                "roundingAmount" to breakdown.roundingAmount,
                "grandTotal" to breakdown.finalTotal,
                "paidAmount" to mergedPaid,
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        batch.set(
            db.collection("bill_terbuka").document(secondary.id),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to secondary.effectiveCabangId,
                "status" to OpenBillStatus.CANCELLED.value,
                "note" to "Digabung ke ${primary.tableName} (${primary.queueNumber})",
                "closedAtMillis" to now,
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        if (secondary.tableId.isNotBlank()) {
            batch.set(
                db.collection("meja_warung").document(secondary.tableId),
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to secondary.effectiveCabangId,
                    "status" to DiningTableStatus.KOSONG.value,
                    "activeBillId" to "",
                    "updatedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
        }
        batch.commit().await()
    }

    /**
     * Pembayaran bill terbuka (penuh, pisah per orang, atau sebagian per menu).
     * Otomatis membuat sales_orders, transactions, dan memperbarui ringkasan_harian/bulanan.
     */
    suspend fun payOpenBill(
        bill: OpenBill,
        paymentMethod: PaymentMethod,
        amountToPay: Long,
        qtyByLineId: Map<String, Int>? = null,
        role: UserRole,
        recipesByMenuId: Map<String, MenuRecipe> = emptyMap(),
        stockItems: List<StockItem> = emptyList(),
        menus: List<MenuItem> = emptyList(),
        discountOverride: Long = bill.discountAmount,
        billingSettings: BillingSettings = BillingSettings(),
        discountApprovedBy: String = ""
    ): Result<SalesOrder> = runCatching {
        val currentItems = bill.parseItems()
        val (updatedItems, computedItemPay) = if (!qtyByLineId.isNullOrEmpty()) {
            OpenBillPlanner.applyPartialItemPayment(currentItems, qtyByLineId)
        } else {
            currentItems to amountToPay
        }
        val effectivePay = (if (!qtyByLineId.isNullOrEmpty()) computedItemPay else amountToPay)
            .coerceIn(0L, bill.remainingAmount.coerceAtLeast(amountToPay))
        require(effectivePay > 0L) { "Nominal pembayaran harus lebih dari Rp 0." }

        val breakdown = OpenBillPlanner.recalculateTotals(updatedItems, discountOverride, billingSettings)
        val newPaidTotal = (bill.paidAmount + effectivePay).coerceAtMost(breakdown.finalTotal)
        val fullPaid = qtyByLineId.isNullOrEmpty() && effectivePay >= bill.remainingAmount ||
            OpenBillPlanner.isFullyPaid(updatedItems, breakdown.finalTotal, newPaidTotal)
        val finalItems = if (fullPaid) updatedItems.map { it.copy(paidQty = it.qty) } else updatedItems

        val safeCabang = cleanCabang(bill.effectiveCabangId)
        val dateKey = Formatters.todayDateKey()
        val now = System.currentTimeMillis()
        val txId = UUID.randomUUID().toString()
        val orderId = UUID.randomUUID().toString()
        val receiptNo = "WN-${dateKey.replace("-", "")}-${bill.queueNumber.replace("-", "")}-${txId.take(3).uppercase()}"

        val soldOrderItems = if (!qtyByLineId.isNullOrEmpty()) {
            currentItems.mapNotNull { line ->
                val q = qtyByLineId[line.lineId] ?: 0
                if (q > 0) line.toOrderItemLine(q) else null
            }
        } else {
            currentItems.filter { it.remainingQty > 0 }.map { it.toOrderItemLine(it.remainingQty) }
        }

        val orderPayments = bill.parsePayments() + OrderPaymentSplit(paymentMethod.label, effectivePay)
        val linkedOrderIds = bill.parseLinkedOrderIds() + orderId

        val batch = db.batch()
        batch.set(
            db.collection("transactions").document(txId),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabang,
                "createdByUid" to uid(),
                "createdByEmail" to email(),
                "createdByRole" to role.value,
                "entryKind" to EntryKind.OPERASIONAL.value,
                "type" to TransactionType.PEMASUKAN.value,
                "amount" to effectivePay,
                "grossAmount" to effectivePay,
                "platformFee" to 0L,
                "platformName" to "",
                "feeInputMode" to "",
                "feeInputValue" to 0L,
                "category" to "Penjualan Kasir",
                "paymentMethod" to paymentMethod.label,
                "targetPaymentMethod" to "",
                "note" to "Bill ${bill.tableName} (${bill.queueNumber})${if (!fullPaid) " [Sebagian]" else ""}".take(200),
                "receiptPhotoBase64" to "",
                "lampiranIds" to emptyList<String>(),
                "viaStaffMode" to (role == UserRole.STAF),
                "dateKey" to dateKey,
                "transactionAtMillis" to now,
                "deletedAtMillis" to 0L,
                "softDeleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val orderMap = mapOf(
            "warungId" to WARUNG_ID,
            "cabangId" to safeCabang,
            "cabangName" to bill.cabangName,
            "receiptNumber" to receiptNo,
            "status" to OrderStatus.PAID.value,
            "orderType" to OrderType.MAKAN_DI_TEMPAT.value,
            "tableNumber" to bill.tableName,
            "platformName" to "",
            "platformFee" to 0L,
            "feeInputMode" to "",
            "feeInputValue" to 0L,
            "pickupDateKey" to "",
            "downPayment" to 0L,
            "itemsJson" to SalesOrder.encodeOrderItems(soldOrderItems),
            "subtotal" to if (fullPaid) breakdown.subtotal else effectivePay,
            "discountMode" to if (discountOverride > 0L) "NOMINAL" else "",
            "discountValue" to discountOverride,
            "discountAmount" to if (fullPaid) breakdown.discountAmount else 0L,
            "taxAmount" to if (fullPaid) breakdown.taxAmount else 0L,
            "serviceChargeAmount" to if (fullPaid) breakdown.serviceChargeAmount else 0L,
            "roundingAmount" to if (fullPaid) breakdown.roundingAmount else 0L,
            "finalTotal" to effectivePay,
            "queueNumber" to bill.queueNumber,
            "sourceBillId" to bill.id,
            "discountApprovedBy" to discountApprovedBy,
            "paidAmount" to effectivePay,
            "changeAmount" to 0L,
            "paymentMethod" to paymentMethod.label,
            "paymentsJson" to SalesOrder.encodePaymentSplits(listOf(OrderPaymentSplit(paymentMethod.label, effectivePay))),
            "linkedTransactionIdsJson" to SalesOrder.encodeStringList(listOf(txId)),
            "lampiranIdsJson" to "[]",
            "note" to bill.note,
            "cashierUid" to uid(),
            "cashierEmail" to email(),
            "cashierName" to displayName(),
            "cashierRole" to role.value,
            "viaStaffMode" to (role == UserRole.STAF),
            "dateKey" to dateKey,
            "orderAtMillis" to now,
            "updatedAtMillis" to now,
            "cancelledByName" to "",
            "cancelReason" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        batch.set(db.collection("sales_orders").document(orderId), orderMap)

        batch.set(
            db.collection("bill_terbuka").document(bill.id),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabang,
                "itemsJson" to OpenBill.encodeItems(finalItems),
                "subtotal" to breakdown.subtotal,
                "discountAmount" to breakdown.discountAmount,
                "taxAmount" to breakdown.taxAmount,
                "serviceChargeAmount" to breakdown.serviceChargeAmount,
                "roundingAmount" to breakdown.roundingAmount,
                "grandTotal" to breakdown.finalTotal,
                "paidAmount" to newPaidTotal,
                "paymentsJson" to SalesOrder.encodePaymentSplits(orderPayments),
                "linkedOrderIdsJson" to SalesOrder.encodeStringList(linkedOrderIds),
                "status" to if (fullPaid) OpenBillStatus.PAID.value else OpenBillStatus.OPEN.value,
                "closedAtMillis" to if (fullPaid) now else 0L,
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )

        if (fullPaid && bill.tableId.isNotBlank()) {
            batch.set(
                db.collection("meja_warung").document(bill.tableId),
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to safeCabang,
                    "status" to DiningTableStatus.KOSONG.value,
                    "activeBillId" to "",
                    "updatedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
        }
        batch.commit().await()

        val delta = SummaryDeltaCalculator.deltaFor(EntryKind.OPERASIONAL, TransactionType.PEMASUKAN, paymentMethod, effectivePay)
        applySummaryDeltaBestEffort(safeCabang, dateKey, delta)

        if (soldOrderItems.isNotEmpty() && recipesByMenuId.isNotEmpty()) {
            applyRecipeStockDeduction(
                cabangId = safeCabang,
                cabangName = bill.cabangName,
                soldItems = soldOrderItems,
                recipesByMenuId = recipesByMenuId,
                stockItems = stockItems,
                menus = menus
            )
        }

        SalesOrder(
            id = orderId,
            cabangId = safeCabang,
            cabangName = bill.cabangName,
            receiptNumber = receiptNo,
            status = OrderStatus.PAID.value,
            orderType = OrderType.MAKAN_DI_TEMPAT.value,
            tableNumber = bill.tableName,
            itemsJson = SalesOrder.encodeOrderItems(soldOrderItems),
            subtotal = if (fullPaid) breakdown.subtotal else effectivePay,
            discountAmount = if (fullPaid) breakdown.discountAmount else 0L,
            taxAmount = if (fullPaid) breakdown.taxAmount else 0L,
            serviceChargeAmount = if (fullPaid) breakdown.serviceChargeAmount else 0L,
            roundingAmount = if (fullPaid) breakdown.roundingAmount else 0L,
            finalTotal = effectivePay,
            queueNumber = bill.queueNumber,
            sourceBillId = bill.id,
            discountApprovedBy = discountApprovedBy,
            paidAmount = effectivePay,
            paymentMethod = paymentMethod.label,
            dateKey = dateKey,
            orderAtMillis = now
        )
    }

    suspend fun cancelOpenBill(
        bill: OpenBill,
        approverName: String,
        approverRole: UserRole,
        reason: String
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val batch = db.batch()
        batch.set(
            db.collection("bill_terbuka").document(bill.id),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to bill.effectiveCabangId,
                "status" to OpenBillStatus.CANCELLED.value,
                "note" to "Batal: ${reason.trim().take(180)}",
                "closedAtMillis" to now,
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        if (bill.tableId.isNotBlank()) {
            batch.set(
                db.collection("meja_warung").document(bill.tableId),
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to bill.effectiveCabangId,
                    "status" to DiningTableStatus.KOSONG.value,
                    "activeBillId" to "",
                    "updatedAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
        }
        batch.commit().await()
        recordAuditLog(
            cabangId = bill.effectiveCabangId,
            actionKind = ApprovalActionKind.BATAL_PESANAN,
            referenceLabel = "Bill ${bill.tableName} (${bill.queueNumber})",
            reason = reason,
            amount = bill.remainingAmount,
            approverName = approverName,
            approverRole = approverRole
        )
    }

    // ========================================================================
    // 3. PIN PERSETUJUAN & AUDIT LOG
    // ========================================================================

    fun observeApprovalPolicy(cabangId: String): Flow<ApprovalPolicySettings> {
        val safeCabang = cleanCabang(cabangId)
        return db.collection("warung_settings")
            .document(ApprovalPolicySettings.docId(safeCabang))
            .snapshots()
            .map { snap ->
                snap.toObject(ApprovalPolicySettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: ApprovalPolicySettings(cabangId = safeCabang)
            }
            .catch { emit(ApprovalPolicySettings(cabangId = safeCabang)) }
    }

    suspend fun saveApprovalPolicy(policy: ApprovalPolicySettings): Result<ApprovalPolicySettings> = runCatching {
        val now = System.currentTimeMillis()
        val data = policy.toFirestoreMap(email(), displayName(), now) + mapOf(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("warung_settings")
            .document(ApprovalPolicySettings.docId(policy.cabangId))
            .set(data, SetOptions.merge())
            .await()
        policy.copy(updatedByEmail = email(), updatedByName = displayName(), updatedAtMillis = now)
    }

    suspend fun recordAuditLog(
        cabangId: String,
        actionKind: ApprovalActionKind,
        referenceLabel: String,
        reason: String,
        amount: Long = 0L,
        discountAmount: Long = 0L,
        approverName: String,
        approverRole: UserRole
    ): Result<Unit> = runCatching {
        val safeCabang = cleanCabang(cabangId)
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        db.collection("approval_audit_logs").document(id).set(
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabang,
                "actionKind" to actionKind.value,
                "referenceLabel" to referenceLabel.take(120),
                "cashierName" to displayName(),
                "cashierEmail" to email(),
                "approverName" to approverName.take(80),
                "approverRole" to approverRole.value,
                "reason" to reason.trim().take(240),
                "amount" to amount.coerceAtLeast(0L),
                "discountAmount" to discountAmount.coerceAtLeast(0L),
                "dateKey" to Formatters.todayDateKey(),
                "timestampMillis" to now,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    fun observeAuditLogs(cabangId: String): Flow<List<ApprovalAuditLog>> {
        val safeCabang = cleanCabang(cabangId)
        return db.collection("approval_audit_logs")
            .whereEqualTo("cabangId", safeCabang)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(ApprovalAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.sortedByDescending { it.timestampMillis }
            }
            .catch { emit(emptyList()) }
    }

    // ========================================================================
    // 4. RESEP MENU, STOK OTOMATIS & PEMBELIAN BAHAN
    // ========================================================================

    fun observeRecipes(): Flow<List<MenuRecipe>> =
        db.collection("resep_menu")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(MenuRecipe::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id, menuId = doc.id)
                }.sortedBy { it.menuName.lowercase() }
            }
            .catch { emit(emptyList()) }

    suspend fun saveRecipe(
        menuId: String,
        menuName: String,
        ingredients: List<RecipeIngredientLine>,
        stockItems: List<StockItem>,
        cabangId: String
    ): Result<MenuRecipe> = runCatching {
        require(menuId.isNotBlank()) { "Menu tidak valid." }
        val stockById = stockItems.associateBy { it.id }
        val computedHpp = RecipeEngine.computeHpp(ingredients, stockById)
        val now = System.currentTimeMillis()
        val encoded = MenuRecipe.encodeIngredients(ingredients)
        db.collection("resep_menu").document(menuId).set(
            mapOf(
                "warungId" to WARUNG_ID,
                "menuId" to menuId,
                "menuName" to menuName.take(80),
                "ingredientsJson" to encoded,
                "computedHpp" to computedHpp,
                "updatedByEmail" to email(),
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()

        // Sinkronkan HPP menu otomatis ke menu_costs cabang aktif
        val safeCabang = cleanCabang(cabangId)
        try {
            db.collection("menu_costs").document("${menuId}__${safeCabang}").set(
                mapOf(
                    "warungId" to WARUNG_ID,
                    "menuId" to menuId,
                    "cabangId" to safeCabang,
                    "costPrice" to computedHpp,
                    "updatedAtMillis" to now
                ),
                SetOptions.merge()
            ).await()
        } catch (_: Exception) {
        }

        MenuRecipe(
            id = menuId,
            menuId = menuId,
            menuName = menuName,
            ingredientsJson = encoded,
            computedHpp = computedHpp,
            updatedByEmail = email(),
            updatedAtMillis = now
        )
    }

    suspend fun applyRecipeStockDeduction(
        cabangId: String,
        cabangName: String,
        soldItems: List<OrderItemLine>,
        recipesByMenuId: Map<String, MenuRecipe>,
        stockItems: List<StockItem>,
        menus: List<MenuItem>
    ) {
        val deductions = RecipeEngine.computeDeductions(soldItems, recipesByMenuId)
        if (deductions.isEmpty()) return
        val safeCabang = cleanCabang(cabangId)
        val now = System.currentTimeMillis()
        val stockById = stockItems.associateBy { it.id }.toMutableMap()
        val lowAlerts = mutableListOf<StockItem>()

        deductions.forEach { (stockId, used) ->
            val current = stockById[stockId] ?: return@forEach
            val newQty = (current.effectiveQty - used).coerceAtLeast(0.0)
            val updated = current.copy(qtyDecimal = newQty, qty = newQty.toInt())
            stockById[stockId] = updated
            try {
                db.collection("stok_gudang").document(stockId).set(
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "cabangId" to current.cabangId.ifBlank { safeCabang },
                        "name" to current.name,
                        "qtyDecimal" to newQty,
                        "qty" to newQty.toInt(),
                        "updatedByEmail" to email(),
                        "updatedAtMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (e: Exception) {
                Log.w("SuiteRepo", "Gagal mengurangi stok $stockId", e)
            }
            if (updated.isLow) {
                lowAlerts += updated
            }
        }

        // Tandai otomatis menu habis bila bahan resep kurang
        val depletedIds = RecipeEngine.findDepletedMenuIds(stockById, recipesByMenuId.values.toList())
        depletedIds.forEach { menuId ->
            val menu = menus.firstOrNull { it.id == menuId }
            if (menu != null && menu.available) {
                try {
                    db.collection("menu_cabang").document("${menuId}__${safeCabang}").set(
                        mapOf(
                            "warungId" to WARUNG_ID,
                            "menuId" to menuId,
                            "cabangId" to safeCabang,
                            "enabled" to true,
                            "sellPriceOverride" to 0L,
                            "available" to false,
                            "trackStock" to menu.trackStock,
                            "stockQty" to 0,
                            "lowStockThreshold" to menu.lowStockThreshold,
                            "updatedAtMillis" to now
                        ),
                        SetOptions.merge()
                    ).await()
                } catch (_: Exception) {
                }
            }
        }

        // Kirim notifikasi stok menipis ke CEO/Owner
        if (lowAlerts.isNotEmpty()) {
            val summaryNames = lowAlerts.take(3).joinToString(", ") {
                "${it.name} (${Formatters.formatQty(it.effectiveQty)} ${it.unit})"
            }
            try {
                val notifId = UUID.randomUUID().toString()
                db.collection("notifications").document(notifId).set(
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "cabangId" to safeCabang,
                        "cabangName" to cabangName.ifBlank { DEFAULT_CABANG_NAME },
                        "kind" to NotificationKind.LOW_STOCK.value,
                        "title" to "Stok Bahan Menipis",
                        "prefixText" to "Segera restock: $summaryNames".take(160),
                        "amount" to 0L,
                        "suffixText" to if (depletedIds.isNotEmpty()) "${depletedIds.size} menu otomatis ditandai Habis" else "",
                        "targetKind" to NotificationTargetKind.STOCK.value,
                        "targetId" to lowAlerts.first().id,
                        "actorEmail" to email(),
                        "actorName" to displayName(),
                        "actorRole" to UserRole.STAF.value,
                        "readByEmails" to emptyList<String>(),
                        "createdAtMillis" to now,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: Exception) {
                Log.w("SuiteRepo", "Gagal mengirim notif stok menipis", e)
            }
        }
    }

    fun observePurchases(cabangId: String): Flow<List<PurchaseRecord>> {
        val safeCabang = cleanCabang(cabangId)
        return db.collection("pembelian_bahan")
            .whereEqualTo("cabangId", safeCabang)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(PurchaseRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.copy(id = doc.id)
                }.sortedByDescending { it.createdAtMillis }
            }
            .catch { emit(emptyList()) }
    }

    suspend fun recordPurchase(
        cabangId: String,
        supplierId: String,
        supplierName: String,
        stockItem: StockItem,
        qty: Double,
        unitPrice: Long,
        paymentMode: PurchasePaymentMode,
        note: String,
        role: UserRole
    ): Result<PurchaseRecord> = runCatching {
        require(qty > 0.0) { "Jumlah pembelian harus lebih dari 0." }
        require(unitPrice > 0L) { "Harga satuan harus lebih dari Rp 0." }
        val safeCabang = cleanCabang(cabangId)
        val totalPrice = (qty * unitPrice.toDouble()).toLong().coerceAtLeast(1L)
        val dateKey = Formatters.todayDateKey()
        val now = System.currentTimeMillis()
        val purchaseId = UUID.randomUUID().toString()
        val newQty = stockItem.effectiveQty + qty
        var txId = ""
        var debtId = ""

        val batch = db.batch()
        // 1. Tambah stok & perbarui harga satuan bahan
        batch.set(
            db.collection("stok_gudang").document(stockItem.id),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to stockItem.cabangId.ifBlank { safeCabang },
                "name" to stockItem.name,
                "qtyDecimal" to newQty,
                "qty" to newQty.toInt(),
                "unitCost" to unitPrice,
                "updatedByEmail" to email(),
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )

        // 2. Pengeluaran operasional (atau Utang Supplier)
        if (paymentMode == PurchasePaymentMode.UTANG) {
            debtId = UUID.randomUUID().toString()
            batch.set(
                db.collection("debts").document(debtId),
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to safeCabang,
                    "kind" to DebtKind.UTANG_PEMASOK.value,
                    "personName" to supplierName.ifBlank { "Supplier" }.take(80),
                    "phone" to "",
                    "totalAmount" to totalPrice,
                    "paidAmount" to 0L,
                    "dueDateKey" to dateKey,
                    "note" to "Pembelian ${stockItem.name} (${Formatters.formatQty(qty)} ${stockItem.unit})".take(200),
                    "settled" to false,
                    "disburseWallet" to "",
                    "paymentsJson" to "[]",
                    "createdByUid" to uid(),
                    "createdByEmail" to email(),
                    "createdByName" to displayName(),
                    "createdAtMillis" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (supplierId.isNotBlank()) {
                batch.set(
                    db.collection("suppliers").document(supplierId),
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "cabangId" to safeCabang,
                        "name" to supplierName.ifBlank { "Supplier" }.take(80),
                        "debtAmount" to FieldValue.increment(totalPrice),
                        "updatedByEmail" to email(),
                        "updatedAtMillis" to now
                    ),
                    SetOptions.merge()
                )
            }
        } else {
            val wallet = when (paymentMode) {
                PurchasePaymentMode.QRIS -> PaymentMethod.QRIS
                PurchasePaymentMode.TRANSFER -> PaymentMethod.TRANSFER
                else -> PaymentMethod.TUNAI
            }
            txId = UUID.randomUUID().toString()
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "warungId" to WARUNG_ID,
                    "cabangId" to safeCabang,
                    "createdByUid" to uid(),
                    "createdByEmail" to email(),
                    "createdByRole" to role.value,
                    "entryKind" to EntryKind.OPERASIONAL.value,
                    "type" to TransactionType.PENGELUARAN.value,
                    "amount" to totalPrice,
                    "grossAmount" to totalPrice,
                    "platformFee" to 0L,
                    "platformName" to "",
                    "feeInputMode" to "",
                    "feeInputValue" to 0L,
                    "category" to "Belanja Bahan",
                    "paymentMethod" to wallet.label,
                    "targetPaymentMethod" to "",
                    "note" to "Beli ${stockItem.name} (${Formatters.formatQty(qty)} ${stockItem.unit}) - ${supplierName.ifBlank { "Supplier" }}".take(200),
                    "receiptPhotoBase64" to "",
                    "lampiranIds" to emptyList<String>(),
                    "viaStaffMode" to false,
                    "dateKey" to dateKey,
                    "transactionAtMillis" to now,
                    "deletedAtMillis" to 0L,
                    "softDeleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            applySummaryDeltaBestEffort(
                safeCabang,
                dateKey,
                SummaryDeltaCalculator.deltaFor(EntryKind.OPERASIONAL, TransactionType.PENGELUARAN, wallet, totalPrice)
            )
        }

        // 3. Catat riwayat pembelian
        batch.set(
            db.collection("pembelian_bahan").document(purchaseId),
            mapOf(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabang,
                "supplierId" to supplierId,
                "supplierName" to supplierName.ifBlank { "Supplier" }.take(80),
                "stockItemId" to stockItem.id,
                "ingredientName" to stockItem.name,
                "unit" to stockItem.unit,
                "qty" to qty,
                "unitPrice" to unitPrice,
                "totalPrice" to totalPrice,
                "paymentMode" to paymentMode.value,
                "linkedTransactionId" to txId,
                "linkedDebtId" to debtId,
                "note" to note.trim().take(200),
                "dateKey" to dateKey,
                "createdByUid" to uid(),
                "createdByEmail" to email(),
                "createdByName" to displayName(),
                "createdAtMillis" to now,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()

        PurchaseRecord(
            id = purchaseId,
            cabangId = safeCabang,
            supplierId = supplierId,
            supplierName = supplierName.ifBlank { "Supplier" },
            stockItemId = stockItem.id,
            ingredientName = stockItem.name,
            unit = stockItem.unit,
            qty = qty,
            unitPrice = unitPrice,
            totalPrice = totalPrice,
            paymentMode = paymentMode.value,
            linkedTransactionId = txId,
            linkedDebtId = debtId,
            note = note.trim(),
            dateKey = dateKey,
            createdByUid = uid(),
            createdByEmail = email(),
            createdByName = displayName(),
            createdAtMillis = now
        )
    }

    // ========================================================================
    // 5. PAJAK, LAYANAN, PEMBULATAN, TARGET & STATUS CADANGAN
    // ========================================================================

    fun observeBillingSettings(cabangId: String): Flow<BillingSettings> {
        val safeCabang = cleanCabang(cabangId)
        return db.collection("warung_settings")
            .document(BillingSettings.docId(safeCabang))
            .snapshots()
            .map { snap ->
                snap.toObject(BillingSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: BillingSettings(cabangId = safeCabang)
            }
            .catch { emit(BillingSettings(cabangId = safeCabang)) }
    }

    suspend fun saveBillingSettings(settings: BillingSettings): Result<BillingSettings> = runCatching {
        val now = System.currentTimeMillis()
        val data = settings.toFirestoreMap(email(), now) + mapOf("updatedAt" to FieldValue.serverTimestamp())
        db.collection("warung_settings")
            .document(BillingSettings.docId(settings.cabangId))
            .set(data, SetOptions.merge())
            .await()
        settings.copy(updatedByEmail = email(), updatedAtMillis = now)
    }

    fun observeTargetSettings(cabangId: String): Flow<BranchTargetSettings> {
        val safeCabang = cleanCabang(cabangId)
        return db.collection("warung_settings")
            .document(BranchTargetSettings.docId(safeCabang))
            .snapshots()
            .map { snap ->
                snap.toObject(BranchTargetSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: BranchTargetSettings(cabangId = safeCabang)
            }
            .catch { emit(BranchTargetSettings(cabangId = safeCabang)) }
    }

    suspend fun saveTargetSettings(settings: BranchTargetSettings): Result<BranchTargetSettings> = runCatching {
        val now = System.currentTimeMillis()
        val data = settings.toFirestoreMap(email(), now) + mapOf("updatedAt" to FieldValue.serverTimestamp())
        db.collection("warung_settings")
            .document(BranchTargetSettings.docId(settings.cabangId))
            .set(data, SetOptions.merge())
            .await()
        settings.copy(updatedByEmail = email(), updatedAtMillis = now)
    }

    fun observeBackupStatus(cabangId: String): Flow<BackupStatusSettings> {
        val safeCabang = cleanCabang(cabangId)
        return db.collection("warung_settings")
            .document(BackupStatusSettings.docId(safeCabang))
            .snapshots()
            .map { snap ->
                snap.toObject(BackupStatusSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: BackupStatusSettings(cabangId = safeCabang)
            }
            .catch { emit(BackupStatusSettings(cabangId = safeCabang)) }
    }

    suspend fun runDailySheetsBackup(
        webhookUrl: String,
        cabangId: String,
        snapshot: DailyDigestSnapshot
    ): Result<BackupStatusSettings> = runCatching {
        require(webhookUrl.trim().startsWith("https://")) {
            "Isi URL webhook Google Sheets (https://...) terlebih dahulu di Pengaturan."
        }
        val safeCabang = cleanCabang(cabangId)
        val ok = withContext(Dispatchers.IO) {
            DailyDigestReceiver.postDailyBackup(
                webhookUrl = webhookUrl,
                cabangId = safeCabang,
                cabangName = snapshot.branchName,
                dateKey = snapshot.dateKey,
                totalSales = snapshot.salesTotal,
                totalExpense = snapshot.expenseTotal,
                netProfit = snapshot.profit,
                closingDiff = snapshot.cashDifference ?: 0L,
                cancelledCount = snapshot.cancelCount
            )
        }
        val now = System.currentTimeMillis()
        val statusMsg = if (ok) "Berhasil" else "Gagal menghubungi webhook"
        val updated = BackupStatusSettings(
            cabangId = safeCabang,
            lastBackupStatus = statusMsg,
            lastBackupAtMillis = now,
            lastBackupDetail = if (ok) "Tercadang ${snapshot.dateKey} (${Formatters.formatRupiah(snapshot.salesTotal)})" else "Periksa URL webhook Google Sheets",
            updatedByEmail = email(),
            updatedAtMillis = now
        )
        db.collection("warung_settings")
            .document(BackupStatusSettings.docId(safeCabang))
            .set(
                updated.toFirestoreMap(email(), now) + mapOf("updatedAt" to FieldValue.serverTimestamp()),
                SetOptions.merge()
            ).await()
        if (!ok) {
            throw IllegalStateException("Gagal mengirim cadangan ke Google Sheets.")
        }
        updated
    }
}
