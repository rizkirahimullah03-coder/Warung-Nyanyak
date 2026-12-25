package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MakolQueueRepository
import com.example.model.ALL_CABANG_ID
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.FeeInputMode
import com.example.model.MakolCalculations
import com.example.model.MakolFeeSettings
import com.example.model.MakolOrderItemLine
import com.example.model.MakolOrderStatus
import com.example.model.MakolPlatformFeeRule
import com.example.model.MakolQueueOrder
import com.example.model.MakolScreenshotDraft
import com.example.model.UserRole
import com.example.util.Formatters
import com.example.util.MakolScreenshotParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MakolScreenshotScanState {
    data object Idle : MakolScreenshotScanState
    data class Scanning(val count: Int, val fromShare: Boolean = false) : MakolScreenshotScanState
    data class Ready(val drafts: List<MakolScreenshotDraft>, val fromShare: Boolean = false) : MakolScreenshotScanState
    data class Error(val message: String) : MakolScreenshotScanState
}

class MakolQueueViewModel(
    private val repository: MakolQueueRepository
) : ViewModel() {

    private val _orders = MutableStateFlow<List<MakolQueueOrder>>(emptyList())
    val orders: StateFlow<List<MakolQueueOrder>> = _orders.asStateFlow()

    private val _feeSettings = MutableStateFlow(MakolFeeSettings())
    val feeSettings: StateFlow<MakolFeeSettings> = _feeSettings.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _screenshotScanState = MutableStateFlow<MakolScreenshotScanState>(MakolScreenshotScanState.Idle)
    val screenshotScanState: StateFlow<MakolScreenshotScanState> = _screenshotScanState.asStateFlow()

    private val _newOrderAlert = MutableSharedFlow<MakolQueueOrder>(extraBufferCapacity = 4)
    val newOrderAlert: SharedFlow<MakolQueueOrder> = _newOrderAlert.asSharedFlow()

    val activeQueueCount: StateFlow<Int> = _orders
        .map { list -> list.count { it.statusEnum.isActiveQueue } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private var ordersJob: Job? = null
    private var feesJob: Job? = null
    private var activeCabangId: String = DEFAULT_CABANG_ID
    private var activeCabangName: String = ""
    private var activeDateKey: String = Formatters.todayDateKey()
    private var initialSnapshotReceived = false
    private val knownOrderIds = mutableSetOf<String>()

    fun bindScope(
        cabangId: String,
        cabangName: String,
        dateKey: String = Formatters.todayDateKey()
    ) {
        val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        val sameOrdersScope = safeCabang == activeCabangId && dateKey == activeDateKey && ordersJob?.isActive == true
        activeCabangName = cabangName
        if (sameOrdersScope) return

        activeCabangId = safeCabang
        activeDateKey = dateKey
        initialSnapshotReceived = false
        knownOrderIds.clear()

        ordersJob?.cancel()
        ordersJob = viewModelScope.launch {
            try {
                repository.observeOrders(safeCabang, dateKey).collect { list ->
                    if (initialSnapshotReceived) {
                        val added = list.filter {
                            it.id.isNotBlank() &&
                                it.id !in knownOrderIds &&
                                it.statusEnum == MakolOrderStatus.BARU
                        }
                        added.forEach { _newOrderAlert.tryEmit(it) }
                    }
                    knownOrderIds.addAll(list.mapNotNull { it.id.takeIf(String::isNotBlank) })
                    initialSnapshotReceived = true
                    _orders.value = list
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.localizedMessage ?: "Gagal memuat antrian Makol."
            }
        }

        feesJob?.cancel()
        feesJob = viewModelScope.launch {
            try {
                val feeCabang = if (safeCabang == ALL_CABANG_ID) DEFAULT_CABANG_ID else safeCabang
                repository.observeFeeSettings(feeCabang).collect { settings ->
                    _feeSettings.value = settings
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Gunakan default potongan 20% bila pengaturan belum terbaca
            }
        }
    }

    fun checkDuplicateOrderNumber(orderNumber: String): MakolQueueOrder? {
        return MakolCalculations.findDuplicateOrder(
            existingOrders = _orders.value,
            orderNumber = orderNumber,
            cabangId = if (activeCabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else activeCabangId
        )
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun createOrder(
        platform: String,
        orderNumber: String,
        grossAmount: Long,
        feeMode: FeeInputMode,
        feeValue: Long,
        items: List<MakolOrderItemLine>,
        note: String,
        source: String,
        needsReview: Boolean,
        uncertainFields: List<String>,
        markReadyImmediately: Boolean,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        onResult: (Result<MakolQueueOrder>) -> Unit = {}
    ) {
        if (grossAmount <= 0L) {
            val err = IllegalArgumentException("Nominal pesanan harus lebih dari Rp0.")
            onResult(Result.failure(err))
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val targetCabang = if (activeCabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else activeCabangId
                val result = repository.createOrder(
                    cabangId = targetCabang,
                    cabangName = activeCabangName,
                    platform = platform,
                    orderNumber = orderNumber,
                    grossAmount = grossAmount,
                    feeMode = feeMode,
                    feeValue = feeValue,
                    items = items,
                    note = note,
                    source = source,
                    needsReview = needsReview,
                    uncertainFields = uncertainFields,
                    markReadyImmediately = markReadyImmediately,
                    actorRole = actorRole,
                    viaStaffMode = viaStaffMode,
                    dateKey = activeDateKey
                )
                result.onSuccess { created ->
                    if (!markReadyImmediately && created.id.isNotBlank() && knownOrderIds.add(created.id)) {
                        _newOrderAlert.tryEmit(created)
                    }
                }.onFailure {
                    _errorMessage.value = it.localizedMessage ?: "Gagal menyimpan pesanan Makol."
                }
                onResult(result)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun updateOrderStatus(
        order: MakolQueueOrder,
        targetStatus: MakolOrderStatus,
        cancelReason: String = "",
        actorRole: UserRole,
        viaStaffMode: Boolean,
        onResult: (Result<MakolQueueOrder>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val result = repository.updateOrderStatus(
                    order = order,
                    targetStatus = targetStatus,
                    cancelReason = cancelReason,
                    actorRole = actorRole,
                    viaStaffMode = viaStaffMode,
                    cabangName = activeCabangName
                )
                result.onFailure {
                    _errorMessage.value = it.localizedMessage ?: "Gagal memperbarui status pesanan."
                }
                onResult(result)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun saveFeeSettings(
        rules: Map<String, MakolPlatformFeeRule>,
        actorRole: UserRole,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val targetCabang = if (activeCabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else activeCabangId
                val result = repository.saveFeeSettings(targetCabang, rules, actorRole)
                result.onFailure {
                    _errorMessage.value = it.localizedMessage ?: "Gagal menyimpan potongan platform."
                }
                onResult(result)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun scanScreenshots(
        context: Context,
        uris: List<Uri>,
        fromShare: Boolean = false
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _screenshotScanState.value = MakolScreenshotScanState.Scanning(uris.size, fromShare = fromShare)
            try {
                val result = MakolScreenshotParser.parseScreenshots(context, uris)
                result.onSuccess { drafts ->
                    _screenshotScanState.value = MakolScreenshotScanState.Ready(drafts, fromShare = fromShare)
                }.onFailure { err ->
                    _screenshotScanState.value = MakolScreenshotScanState.Error(
                        err.localizedMessage ?: "Gagal membaca screenshot dengan Gemini AI."
                    )
                }
            } catch (e: CancellationException) {
                _screenshotScanState.value = MakolScreenshotScanState.Idle
                throw e
            }
        }
    }

    fun consumeScreenshotScanState() {
        _screenshotScanState.value = MakolScreenshotScanState.Idle
    }
}
