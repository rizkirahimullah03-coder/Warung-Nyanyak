package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ScheduledOrderRepository
import com.example.messaging.ScheduledOrderReminderScheduler
import com.example.model.PaymentMethod
import com.example.model.ScheduledOrder
import com.example.model.ScheduledOrderItemLine
import com.example.model.ScheduledOrderStatus
import com.example.model.ScheduledOrderType
import com.example.model.UserRole
import com.example.util.Formatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ScheduledOrderViewModel(
    private val repository: ScheduledOrderRepository,
    private val appContext: Context
) : ViewModel() {

    private val _orders = MutableStateFlow<List<ScheduledOrder>>(emptyList())
    val orders: StateFlow<List<ScheduledOrder>> = _orders.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var observeJob: Job? = null
    private var currentScopeKey: String = ""
    private var currentCabangName: String = ""

    fun bindScope(
        cabangId: String,
        cabangName: String,
        userRole: UserRole,
        todayKey: String,
        tomorrowKey: String
    ) {
        currentCabangName = cabangName
        val key = "${cabangId}|${userRole.value}|$todayKey|$tomorrowKey"
        if (key == currentScopeKey && observeJob?.isActive == true) return
        currentScopeKey = key
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            try {
                repository.observeOrders(cabangId, userRole, todayKey, tomorrowKey)
                    .collect { list ->
                        _orders.value = list
                        _errorMessage.value = null
                        ScheduledOrderReminderScheduler.syncAlarms(
                            context = appContext,
                            orders = list,
                            branchLabel = currentCabangName
                        )
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Gagal memuat pesanan terjadwal."
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun createOrder(
        cabangId: String,
        cabangName: String,
        customerName: String,
        customerPhone: String,
        dateKey: String,
        timeSlot: String,
        orderType: ScheduledOrderType,
        deliveryAddress: String,
        items: List<ScheduledOrderItemLine>,
        discountAmount: Long,
        dpAmount: Long,
        dpWallet: PaymentMethod,
        note: String,
        remindMorningH: Boolean,
        remindMorningTime: String,
        remindHMinusOne: Boolean,
        remindHMinusOneTime: String,
        remindBeforeHoursEnabled: Boolean,
        remindBeforeHours: Int,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        onComplete: (Result<ScheduledOrder>) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            val res = repository.createOrder(
                cabangId = cabangId,
                cabangName = cabangName,
                customerName = customerName,
                customerPhone = customerPhone,
                dateKey = dateKey,
                timeSlot = timeSlot,
                orderType = orderType,
                deliveryAddress = deliveryAddress,
                items = items,
                discountAmount = discountAmount,
                dpAmount = dpAmount,
                dpWallet = dpWallet,
                note = note,
                remindMorningH = remindMorningH,
                remindMorningTime = remindMorningTime,
                remindHMinusOne = remindHMinusOne,
                remindHMinusOneTime = remindHMinusOneTime,
                remindBeforeHoursEnabled = remindBeforeHoursEnabled,
                remindBeforeHours = remindBeforeHours,
                actorRole = actorRole,
                viaStaffMode = viaStaffMode
            )
            _isSaving.value = false
            res.onFailure { _errorMessage.value = it.message }
            onComplete(res)
        }
    }

    fun updateOrder(
        existing: ScheduledOrder,
        cabangName: String,
        customerName: String,
        customerPhone: String,
        dateKey: String,
        timeSlot: String,
        orderType: ScheduledOrderType,
        deliveryAddress: String,
        items: List<ScheduledOrderItemLine>,
        discountAmount: Long,
        dpAmount: Long,
        dpWallet: PaymentMethod,
        note: String,
        remindMorningH: Boolean,
        remindMorningTime: String,
        remindHMinusOne: Boolean,
        remindHMinusOneTime: String,
        remindBeforeHoursEnabled: Boolean,
        remindBeforeHours: Int,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        onComplete: (Result<ScheduledOrder>) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            val res = repository.updateOrder(
                existing = existing,
                cabangName = cabangName,
                customerName = customerName,
                customerPhone = customerPhone,
                dateKey = dateKey,
                timeSlot = timeSlot,
                orderType = orderType,
                deliveryAddress = deliveryAddress,
                items = items,
                discountAmount = discountAmount,
                dpAmount = dpAmount,
                dpWallet = dpWallet,
                note = note,
                remindMorningH = remindMorningH,
                remindMorningTime = remindMorningTime,
                remindHMinusOne = remindHMinusOne,
                remindHMinusOneTime = remindHMinusOneTime,
                remindBeforeHoursEnabled = remindBeforeHoursEnabled,
                remindBeforeHours = remindBeforeHours,
                actorRole = actorRole,
                viaStaffMode = viaStaffMode
            )
            _isSaving.value = false
            res.onFailure { _errorMessage.value = it.message }
            onComplete(res)
        }
    }

    fun updateOrderStatus(
        order: ScheduledOrder,
        targetStatus: ScheduledOrderStatus,
        settlementWallet: PaymentMethod = PaymentMethod.TUNAI,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        cabangName: String,
        onComplete: (Result<ScheduledOrder>) -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            val res = repository.updateOrderStatus(
                order = order,
                targetStatus = targetStatus,
                settlementWallet = settlementWallet,
                actorRole = actorRole,
                viaStaffMode = viaStaffMode,
                cabangName = cabangName
            )
            _isSaving.value = false
            res.onFailure { _errorMessage.value = it.message }
            onComplete(res)
        }
    }

    fun duplicateOrder(
        source: ScheduledOrder,
        cabangName: String,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        onComplete: (Result<ScheduledOrder>) -> Unit
    ) {
        val tomorrowKey = com.example.model.ScheduledOrderCalculations.offsetDateKey(Formatters.todayDateKey(), 1)
        createOrder(
            cabangId = source.effectiveCabangId,
            cabangName = cabangName,
            customerName = source.customerName,
            customerPhone = source.customerPhone,
            dateKey = if (source.dateKey >= Formatters.todayDateKey()) source.dateKey else tomorrowKey,
            timeSlot = source.timeSlot,
            orderType = source.orderTypeEnum,
            deliveryAddress = source.deliveryAddress,
            items = source.items,
            discountAmount = source.discountAmount,
            dpAmount = 0L, // Reset DP agar tidak tercatat ganda
            dpWallet = PaymentMethod.fromRaw(source.dpWallet),
            note = source.note,
            remindMorningH = source.remindMorningH,
            remindMorningTime = source.remindMorningTime,
            remindHMinusOne = source.remindHMinusOne,
            remindHMinusOneTime = source.remindHMinusOneTime,
            remindBeforeHoursEnabled = source.remindBeforeHoursEnabled,
            remindBeforeHours = source.remindBeforeHours,
            actorRole = actorRole,
            viaStaffMode = viaStaffMode,
            onComplete = onComplete
        )
    }

    override fun onCleared() {
        observeJob?.cancel()
        super.onCleared()
    }
}
