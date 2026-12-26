package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.InvoiceRepository
import com.example.model.ALL_CABANG_ID
import com.example.model.AccessStatus
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.InvoiceBankSettings
import com.example.model.InvoiceItem
import com.example.model.InvoiceNumbering
import com.example.model.InvoiceRecord
import com.example.model.InvoiceStatus
import com.example.model.PaymentMethod
import com.example.model.UserRole
import com.example.util.Formatters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class InvoiceViewModel(
    private val repository: InvoiceRepository,
    accessStatusFlow: StateFlow<AccessStatus>,
    private val selectedCabangIdFlow: StateFlow<String>,
    private val selectedCabangNameFlow: StateFlow<String>
) : ViewModel() {

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _suggestedNumber = MutableStateFlow(
        InvoiceNumbering.formatInvoiceNumber(DEFAULT_CABANG_ID, InvoiceNumbering.yearFromDateKey(Formatters.todayDateKey()), 1)
    )
    val suggestedNumber: StateFlow<String> = _suggestedNumber.asStateFlow()

    val invoices: StateFlow<List<InvoiceRecord>> = combine(
        accessStatusFlow,
        selectedCabangIdFlow
    ) { access, cabangId -> access to cabangId }
        .flatMapLatest { (access, cabangId) ->
            if (access is AccessStatus.Authorized && (access.role == UserRole.CEO || access.role == UserRole.OWNER)) {
                repository.observeInvoices(cabangId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bankSettings: StateFlow<InvoiceBankSettings> = combine(
        accessStatusFlow,
        selectedCabangIdFlow
    ) { access, cabangId -> access to cabangId }
        .flatMapLatest { (access, cabangId) ->
            val targetCabang = if (cabangId.isBlank() || cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId
            if (access is AccessStatus.Authorized) {
                repository.observeBankSettings(targetCabang)
            } else {
                flowOf(InvoiceBankSettings.defaults(targetCabang))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InvoiceBankSettings.defaults())

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun refreshNextInvoiceNumber(dateKey: String = Formatters.todayDateKey()) {
        val cabangId = effectiveWriteCabangId()
        viewModelScope.launch {
            _suggestedNumber.value = repository.peekNextInvoiceNumber(cabangId, dateKey)
        }
    }

    suspend fun getNextInvoiceNumberNow(cabangId: String, dateKey: String): String {
        val effective = if (cabangId.isBlank() || cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId
        return repository.peekNextInvoiceNumber(effective, dateKey)
    }

    fun saveBankSettings(
        cabangId: String,
        bankName: String,
        accountNumber: String,
        accountOwner: String,
        ownerSignatureBase64: String = "",
        ownerSignatureLabel: String = "",
        ownerSignatureScale: Float = 1.0f,
        ownerSignatureOffsetX: Float = 0f,
        ownerSignatureOffsetY: Float = 0f,
        ownerSignatureRotation: Float = 0f,
        onSuccess: () -> Unit = {}
    ) {
        val effective = if (cabangId.isBlank() || cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveBankSettings(
                cabangId = effective,
                bankName = bankName,
                accountNumber = accountNumber,
                accountOwner = accountOwner,
                ownerSignatureBase64 = ownerSignatureBase64,
                ownerSignatureLabel = ownerSignatureLabel,
                ownerSignatureScale = ownerSignatureScale,
                ownerSignatureOffsetX = ownerSignatureOffsetX,
                ownerSignatureOffsetY = ownerSignatureOffsetY,
                ownerSignatureRotation = ownerSignatureRotation
            )
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = "Pengaturan rekening & TTD Bon disimpan."
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menyimpan pengaturan Bon."
            }
        }
    }

    fun saveInvoice(
        existing: InvoiceRecord?,
        invoiceNumber: String,
        dateKey: String,
        customerName: String,
        customerAddress: String,
        items: List<InvoiceItem>,
        discountAmount: Long,
        note: String,
        showBankBox: Boolean,
        status: InvoiceStatus,
        paymentMethod: PaymentMethod,
        dueDateKey: String,
        sourceOrderId: String,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        onSaved: (InvoiceRecord) -> Unit
    ) {
        val cabangId = existing?.effectiveCabangId ?: effectiveWriteCabangId()
        val cabangName = selectedCabangNameFlow.value.ifBlank { "Cabang 1" }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveInvoice(
                existing = existing,
                cabangId = cabangId,
                cabangName = cabangName,
                invoiceNumber = invoiceNumber,
                dateKey = dateKey,
                customerName = customerName,
                customerAddress = customerAddress,
                items = items,
                discountAmount = discountAmount,
                note = note,
                showBankBox = showBankBox,
                status = status,
                paymentMethod = paymentMethod,
                dueDateKey = dueDateKey,
                sourceOrderId = sourceOrderId,
                actorRole = actorRole,
                viaStaffMode = viaStaffMode
            )
            _isSaving.value = false
            res.onSuccess { saved ->
                _actionMessage.value = if (existing == null) "Bon ${saved.invoiceNumber} berhasil dibuat." else "Bon ${saved.invoiceNumber} diperbarui."
                refreshNextInvoiceNumber(dateKey)
                onSaved(saved)
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menyimpan Bon."
            }
        }
    }

    fun markSettled(
        invoice: InvoiceRecord,
        paymentMethod: PaymentMethod,
        actorRole: UserRole,
        onSuccess: (InvoiceRecord) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.markInvoiceSettled(invoice, paymentMethod, actorRole)
            _isSaving.value = false
            res.onSuccess { updated ->
                _actionMessage.value = "Bon ${updated.invoiceNumber} lunas & dicatat ke Pemasukan (Pesanan)."
                onSuccess(updated)
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menandai lunas."
            }
        }
    }

    fun deleteInvoice(invoice: InvoiceRecord) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteInvoice(invoice)
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = "Bon ${invoice.invoiceNumber} dihapus."
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus Bon."
            }
        }
    }

    private fun effectiveWriteCabangId(): String {
        val raw = selectedCabangIdFlow.value
        return if (raw.isBlank() || raw == ALL_CABANG_ID) DEFAULT_CABANG_ID else raw
    }
}
