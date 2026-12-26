package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RestaurantSuiteRepository
import com.example.data.WarungRepository
import com.example.messaging.DailyDigestScheduler
import com.example.model.ApprovalActionKind
import com.example.model.ApprovalAuditLog
import com.example.model.ApprovalGuard
import com.example.model.ApprovalPinHasher
import com.example.model.ApprovalPolicySettings
import com.example.model.ApprovalValidationResult
import com.example.model.BackupStatusSettings
import com.example.model.BillingSettings
import com.example.model.BranchTargetSettings
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DailyDigestSnapshot
import com.example.model.DiningTable
import com.example.model.KitchenStatus
import com.example.model.KitchenTicket
import com.example.model.MenuItem
import com.example.model.MenuRecipe
import com.example.model.OpenBill
import com.example.model.OrderItemLine
import com.example.model.OrderType
import com.example.model.PaymentMethod
import com.example.model.PurchasePaymentMode
import com.example.model.PurchaseRecord
import com.example.model.RecipeIngredientLine
import com.example.model.SalesOrder
import com.example.model.StockItem
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RestaurantSuiteUiState(
    val activeCabangId: String = DEFAULT_CABANG_ID,
    val kitchenTickets: List<KitchenTicket> = emptyList(),
    val tables: List<DiningTable> = emptyList(),
    val openBills: List<OpenBill> = emptyList(),
    val approvalPolicy: ApprovalPolicySettings = ApprovalPolicySettings(),
    val auditLogs: List<ApprovalAuditLog> = emptyList(),
    val recipes: List<MenuRecipe> = emptyList(),
    val purchases: List<PurchaseRecord> = emptyList(),
    val billingSettings: BillingSettings = BillingSettings(),
    val targetSettings: BranchTargetSettings = BranchTargetSettings(),
    val backupStatus: BackupStatusSettings = BackupStatusSettings(),
    val isSaving: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

class RestaurantSuiteViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = RestaurantSuiteRepository(
        db = WarungRepository.createOfflineReadyFirestore(application),
        auth = Firebase.auth
    )

    private val _uiState = MutableStateFlow(RestaurantSuiteUiState())
    val uiState: StateFlow<RestaurantSuiteUiState> = _uiState.asStateFlow()

    private val jobs = mutableListOf<Job>()
    private var boundCabangId: String = ""
    private var boundCanManage: Boolean = false

    fun bind(cabangId: String, canManage: Boolean) {
        val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        if (boundCabangId == safeCabang && boundCanManage == canManage && jobs.isNotEmpty()) return
        jobs.forEach { it.cancel() }
        jobs.clear()
        boundCabangId = safeCabang
        boundCanManage = canManage
        _uiState.update { it.copy(activeCabangId = safeCabang) }

        jobs += viewModelScope.launch {
            repo.observeKitchenTickets(safeCabang).collect { list ->
                _uiState.update { it.copy(kitchenTickets = list) }
            }
        }
        jobs += viewModelScope.launch {
            repo.observeTables(safeCabang).collect { list ->
                _uiState.update { it.copy(tables = list) }
            }
        }
        jobs += viewModelScope.launch {
            repo.observeOpenBills(safeCabang).collect { list ->
                _uiState.update { it.copy(openBills = list) }
            }
        }
        jobs += viewModelScope.launch {
            repo.observeApprovalPolicy(safeCabang).collect { policy ->
                _uiState.update { it.copy(approvalPolicy = policy) }
            }
        }
        jobs += viewModelScope.launch {
            repo.observeRecipes().collect { list ->
                _uiState.update { it.copy(recipes = list) }
            }
        }
        jobs += viewModelScope.launch {
            repo.observeBillingSettings(safeCabang).collect { billing ->
                _uiState.update { it.copy(billingSettings = billing) }
            }
        }
        jobs += viewModelScope.launch {
            repo.observeTargetSettings(safeCabang).collect { target ->
                _uiState.update { it.copy(targetSettings = target) }
            }
        }
        jobs += viewModelScope.launch {
            repo.observeBackupStatus(safeCabang).collect { status ->
                _uiState.update { it.copy(backupStatus = status) }
            }
        }
        if (canManage) {
            jobs += viewModelScope.launch {
                repo.observeAuditLogs(safeCabang).collect { logs ->
                    _uiState.update { it.copy(auditLogs = logs) }
                }
            }
            jobs += viewModelScope.launch {
                repo.observePurchases(safeCabang).collect { list ->
                    _uiState.update { it.copy(purchases = list) }
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(message = null, error = null) }
    }

    fun verifyApproval(
        action: ApprovalActionKind,
        enteredPin: String,
        reason: String,
        subtotal: Long = 0L,
        discountAmount: Long = 0L
    ): ApprovalValidationResult = ApprovalGuard.validate(
        action = action,
        policy = _uiState.value.approvalPolicy,
        enteredPin = enteredPin,
        reason = reason,
        subtotal = subtotal,
        discountAmount = discountAmount
    )

    fun createKitchenTicket(
        cabangName: String,
        orderType: OrderType,
        tableNumber: String,
        items: List<OrderItemLine>,
        note: String,
        sourceOrderId: String = "",
        existingQueueNumber: String = "",
        onCreated: (KitchenTicket) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repo.createKitchenTicket(
                cabangId = _uiState.value.activeCabangId,
                cabangName = cabangName,
                orderType = orderType,
                tableNumber = tableNumber,
                items = items,
                note = note,
                sourceOrderId = sourceOrderId,
                existingQueueNumber = existingQueueNumber
            ).onSuccess { ticket ->
                _uiState.update { it.copy(isSaving = false, message = "Tiket dapur ${ticket.queueNumber} dikirim.") }
                onCreated(ticket)
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false, error = err.message ?: "Gagal membuat tiket dapur.") }
            }
        }
    }

    fun updateKitchenStatus(ticket: KitchenTicket, next: KitchenStatus) {
        viewModelScope.launch {
            repo.updateKitchenStatus(ticket, next)
                .onSuccess {
                    _uiState.update { it.copy(message = "${ticket.queueNumber} -> ${next.label}") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(error = err.message ?: "Gagal ubah status dapur.") }
                }
        }
    }

    fun addTable(name: String, capacity: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repo.addTable(_uiState.value.activeCabangId, name, capacity)
                .onSuccess { _uiState.update { it.copy(isSaving = false, message = "Meja berhasil ditambahkan.") } }
                .onFailure { err -> _uiState.update { it.copy(isSaving = false, error = err.message) } }
        }
    }

    fun deleteTable(table: DiningTable) {
        viewModelScope.launch {
            repo.deleteTable(table)
                .onSuccess { _uiState.update { it.copy(message = "Meja dihapus.") } }
                .onFailure { err -> _uiState.update { it.copy(error = err.message) } }
        }
    }

    fun openOrAddToTableBill(
        table: DiningTable,
        existingBill: OpenBill?,
        cabangName: String,
        newItems: List<OrderItemLine>,
        customerName: String,
        customerPhone: String,
        note: String,
        sendToKitchen: Boolean,
        onDone: (OpenBill, KitchenTicket?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repo.openOrAddToTableBill(
                table = table,
                existingBill = existingBill,
                cabangName = cabangName,
                newItems = newItems,
                customerName = customerName,
                customerPhone = customerPhone,
                note = note,
                billingSettings = _uiState.value.billingSettings,
                sendToKitchen = sendToKitchen
            ).onSuccess { (bill, ticket) ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        message = "Bill ${table.name} (${bill.queueNumber}) tersimpan."
                    )
                }
                onDone(bill, ticket)
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false, error = err.message) }
            }
        }
    }

    fun removeItemFromBill(
        bill: OpenBill,
        lineId: String,
        approverName: String,
        approverRole: UserRole,
        reason: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repo.removeItemFromBill(bill, lineId, _uiState.value.billingSettings, approverName, approverRole, reason)
                .onSuccess { _uiState.update { it.copy(isSaving = false, message = "Item dihapus dari bill.") } }
                .onFailure { err -> _uiState.update { it.copy(isSaving = false, error = err.message) } }
        }
    }

    fun moveBillToTable(bill: OpenBill, fromTable: DiningTable, toTable: DiningTable) {
        viewModelScope.launch {
            repo.moveBillToTable(bill, fromTable, toTable)
                .onSuccess { _uiState.update { it.copy(message = "Bill dipindahkan ke ${toTable.name}.") } }
                .onFailure { err -> _uiState.update { it.copy(error = err.message) } }
        }
    }

    fun mergeBills(primary: OpenBill, secondary: OpenBill) {
        viewModelScope.launch {
            repo.mergeBills(primary, secondary, _uiState.value.billingSettings)
                .onSuccess { _uiState.update { it.copy(message = "Bill berhasil digabung ke ${primary.tableName}.") } }
                .onFailure { err -> _uiState.update { it.copy(error = err.message) } }
        }
    }

    fun payOpenBill(
        bill: OpenBill,
        paymentMethod: PaymentMethod,
        amountToPay: Long,
        qtyByLineId: Map<String, Int>?,
        role: UserRole,
        stockItems: List<StockItem>,
        menus: List<MenuItem>,
        onPaid: (SalesOrder) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val recipesByMenuId = _uiState.value.recipes.associateBy { it.menuId }
            repo.payOpenBill(
                bill = bill,
                paymentMethod = paymentMethod,
                amountToPay = amountToPay,
                qtyByLineId = qtyByLineId,
                role = role,
                recipesByMenuId = recipesByMenuId,
                stockItems = stockItems,
                menus = menus,
                billingSettings = _uiState.value.billingSettings
            ).onSuccess { order ->
                _uiState.update { it.copy(isSaving = false, message = "Pembayaran bill ${bill.tableName} berhasil.") }
                onPaid(order)
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false, error = err.message) }
            }
        }
    }

    fun cancelOpenBill(bill: OpenBill, approverName: String, approverRole: UserRole, reason: String) {
        viewModelScope.launch {
            repo.cancelOpenBill(bill, approverName, approverRole, reason)
                .onSuccess { _uiState.update { it.copy(message = "Bill ${bill.tableName} dibatalkan.") } }
                .onFailure { err -> _uiState.update { it.copy(error = err.message) } }
        }
    }

    fun saveApprovalPolicy(
        newPinRaw: String?,
        discountPercent: Int,
        discountNominal: Long,
        requireCancel: Boolean,
        requireReturn: Boolean,
        requireKitchenDelete: Boolean
    ) {
        viewModelScope.launch {
            val current = _uiState.value.approvalPolicy
            val (salt, hash) = if (!newPinRaw.isNullOrBlank()) {
                val s = ApprovalPinHasher.generateSalt()
                s to ApprovalPinHasher.hashPin(newPinRaw, s)
            } else {
                current.pinSalt to current.pinHash
            }
            val updated = current.copy(
                cabangId = _uiState.value.activeCabangId,
                pinSalt = salt,
                pinHash = hash,
                discountThresholdPercent = discountPercent.coerceIn(0, 100),
                discountThresholdNominal = discountNominal.coerceAtLeast(0L),
                requirePinCancel = requireCancel,
                requirePinReturn = requireReturn,
                requirePinKitchenDelete = requireKitchenDelete
            )
            _uiState.update { it.copy(isSaving = true) }
            repo.saveApprovalPolicy(updated)
                .onSuccess { _uiState.update { it.copy(isSaving = false, message = "Pengaturan PIN persetujuan disimpan.") } }
                .onFailure { err -> _uiState.update { it.copy(isSaving = false, error = err.message) } }
        }
    }

    fun logApprovalAction(
        actionKind: ApprovalActionKind,
        referenceLabel: String,
        reason: String,
        amount: Long,
        discountAmount: Long,
        approverName: String,
        approverRole: UserRole
    ) {
        viewModelScope.launch {
            repo.recordAuditLog(
                cabangId = _uiState.value.activeCabangId,
                actionKind = actionKind,
                referenceLabel = referenceLabel,
                reason = reason,
                amount = amount,
                discountAmount = discountAmount,
                approverName = approverName,
                approverRole = approverRole
            )
        }
    }

    fun saveRecipe(
        menuId: String,
        menuName: String,
        ingredients: List<RecipeIngredientLine>,
        stockItems: List<StockItem>
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repo.saveRecipe(menuId, menuName, ingredients, stockItems, _uiState.value.activeCabangId)
                .onSuccess { _uiState.update { it.copy(isSaving = false, message = "Resep $menuName disimpan & HPP diperbarui.") } }
                .onFailure { err -> _uiState.update { it.copy(isSaving = false, error = err.message) } }
        }
    }

    fun recordRecipeDeductionForCheckout(
        cabangName: String,
        soldItems: List<OrderItemLine>,
        stockItems: List<StockItem>,
        menus: List<MenuItem>
    ) {
        val recipesMap = _uiState.value.recipes.associateBy { it.menuId }
        if (recipesMap.isEmpty()) return
        viewModelScope.launch {
            repo.applyRecipeStockDeduction(
                cabangId = _uiState.value.activeCabangId,
                cabangName = cabangName,
                soldItems = soldItems,
                recipesByMenuId = recipesMap,
                stockItems = stockItems,
                menus = menus
            )
        }
    }

    fun recordPurchase(
        supplierId: String,
        supplierName: String,
        stockItem: StockItem,
        qty: Double,
        unitPrice: Long,
        paymentMode: PurchasePaymentMode,
        note: String,
        role: UserRole
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repo.recordPurchase(
                cabangId = _uiState.value.activeCabangId,
                supplierId = supplierId,
                supplierName = supplierName,
                stockItem = stockItem,
                qty = qty,
                unitPrice = unitPrice,
                paymentMode = paymentMode,
                note = note,
                role = role
            ).onSuccess {
                _uiState.update { it.copy(isSaving = false, message = "Pembelian ${stockItem.name} dicatat & stok ditambah.") }
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false, error = err.message) }
            }
        }
    }

    fun saveBillingSettings(settings: BillingSettings, cabangName: String, webhookUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val updated = settings.copy(cabangId = _uiState.value.activeCabangId)
            repo.saveBillingSettings(updated)
                .onSuccess {
                    DailyDigestScheduler.syncAlarms(
                        context = getApplication(),
                        settings = it,
                        cabangId = _uiState.value.activeCabangId,
                        cabangName = cabangName,
                        webhookUrl = webhookUrl
                    )
                    _uiState.update { s -> s.copy(isSaving = false, message = "Pengaturan pajak, layanan & jadwal disimpan.") }
                }
                .onFailure { err -> _uiState.update { it.copy(isSaving = false, error = err.message) } }
        }
    }

    fun saveTargetSettings(dailyTarget: Long, monthlyTarget: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repo.saveTargetSettings(
                BranchTargetSettings(
                    cabangId = _uiState.value.activeCabangId,
                    dailyTarget = dailyTarget.coerceAtLeast(0L),
                    monthlyTarget = monthlyTarget.coerceAtLeast(0L)
                )
            ).onSuccess {
                _uiState.update { it.copy(isSaving = false, message = "Target penjualan disimpan.") }
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false, error = err.message) }
            }
        }
    }

    fun runBackupNow(webhookUrl: String, snapshot: DailyDigestSnapshot) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            repo.runDailySheetsBackup(webhookUrl, _uiState.value.activeCabangId, snapshot)
                .onSuccess { status ->
                    DailyDigestScheduler.recordBackupOutcome(getApplication(), status.lastBackupStatus, status.lastBackupAtMillis)
                    _uiState.update { it.copy(isSaving = false, message = "Cadangan Google Sheets berhasil.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isSaving = false, error = err.message ?: "Gagal mencadangkan.") }
                }
        }
    }

    override fun onCleared() {
        jobs.forEach { it.cancel() }
        super.onCleared()
    }
}
