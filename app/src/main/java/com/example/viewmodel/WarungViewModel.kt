package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.WarungRepository
import com.example.model.AccessStatus
import com.example.model.CashClosingRecord
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.EntryKind
import com.example.model.MAX_ALLOWED_EMAILS
import com.example.model.OWNER_EMAIL
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.WarungCategories
import com.example.model.WarungCategory
import com.example.model.WarungConfig
import com.example.model.WarungTransaction
import com.example.util.Formatters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

enum class ReportPeriod(val label: String) {
    HARIAN("Harian"),
    BULANAN("Bulanan"),
    TAHUNAN("Tahunan")
}

enum class HistoryTypeFilter(val label: String) {
    SEMUA("Semua"),
    PEMASUKAN("Pemasukan"),
    PENGELUARAN("Pengeluaran"),
    NON_LABA("Pindah & Pribadi"),
    SAMPAH("Terhapus")
}

data class ChartBarPoint(
    val label: String,
    val pemasukan: Long,
    val pengeluaran: Long
)

data class CategoryBreakdown(
    val category: String,
    val total: Long,
    val percentage: Float
)

data class WalletBalances(
    val tunai: Long = 0L,
    val qris: Long = 0L,
    val rekening: Long = 0L
) {
    val total: Long get() = tunai + qris + rekening
}

data class DashboardSummary(
    val wallets: WalletBalances,
    val pemasukanHariIni: Long,
    val pengeluaranHariIni: Long,
    val labaHariIni: Long,
    val transaksiHariIniCount: Int,
    val transaksiTerbaru: List<WarungTransaction>
)

@OptIn(ExperimentalCoroutinesApi::class)
class WarungViewModel(
    private val repository: WarungRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    private val normalizedEmail = currentUserEmail.trim().lowercase()
    private val isOwner = normalizedEmail == OWNER_EMAIL

    private val _retryTrigger = MutableStateFlow(0)
    private var defaultCategoriesSeeded = false

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    // Filter riwayat
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _typeFilter = MutableStateFlow(HistoryTypeFilter.SEMUA)
    val typeFilter: StateFlow<HistoryTypeFilter> = _typeFilter.asStateFlow()

    private val _paymentFilter = MutableStateFlow<PaymentMethod?>(null)
    val paymentFilter: StateFlow<PaymentMethod?> = _paymentFilter.asStateFlow()

    private val _categoryFilter = MutableStateFlow<String?>(null)
    val categoryFilter: StateFlow<String?> = _categoryFilter.asStateFlow()

    // Filter laporan
    private val _reportPeriod = MutableStateFlow(ReportPeriod.HARIAN)
    val reportPeriod: StateFlow<ReportPeriod> = _reportPeriod.asStateFlow()

    private val _selectedDateKey = MutableStateFlow(Formatters.todayDateKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _selectedMonthYear = MutableStateFlow(Formatters.currentYear() to Formatters.currentMonthZeroBased())
    val selectedMonthYear: StateFlow<Pair<Int, Int>> = _selectedMonthYear.asStateFlow()

    private val _selectedYear = MutableStateFlow(Formatters.currentYear())
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    init {
        if (isOwner) {
            viewModelScope.launch {
                repository.ensureOwnerConfigIfNeeded()
            }
        }
    }

    val accessStatus: StateFlow<AccessStatus> = _retryTrigger
        .flatMapLatest {
            repository.observeConfig()
                .map { config ->
                    when {
                        config == null && isOwner -> {
                            repository.ensureOwnerConfigIfNeeded()
                            AccessStatus.Authorized(
                                config = WarungConfig(allowedEmails = listOf(OWNER_EMAIL)),
                                isOwner = true
                            )
                        }
                        config == null -> {
                            AccessStatus.Denied(
                                email = normalizedEmail,
                                message = "Email $normalizedEmail belum didaftarkan oleh pemilik warung ($OWNER_EMAIL)."
                            )
                        }
                        isOwner || normalizedEmail in config.allowedEmails.map { it.lowercase() } -> {
                            if (!defaultCategoriesSeeded) {
                                defaultCategoriesSeeded = true
                                viewModelScope.launch {
                                    repository.ensureDefaultCategoriesIfNeeded(config.allowedEmails)
                                }
                            }
                            AccessStatus.Authorized(config = config, isOwner = isOwner)
                        }
                        else -> {
                            AccessStatus.Denied(
                                email = normalizedEmail,
                                message = "Email $normalizedEmail tidak memiliki izin akses Kas Warung Nyanyak."
                            )
                        }
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        emit(
                            AccessStatus.Denied(
                                email = normalizedEmail,
                                message = "Email $normalizedEmail belum didaftarkan. Hubungi $OWNER_EMAIL untuk mendaftarkan email ini."
                            )
                        )
                    } else {
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Gagal memeriksa akses warung", rootError)
                        emit(AccessStatus.Error(rootError.message ?: "Gagal memeriksa izin akses."))
                    }
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AccessStatus.Checking
        )

    val transactionsState: StateFlow<UiState<List<WarungTransaction>>> = accessStatus
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                repository.observeTransactions(normalizedEmail)
                    .map<List<WarungTransaction>, UiState<List<WarungTransaction>>> { UiState.Success(it) }
                    .catch { error ->
                        emitFirestoreError("Gagal memuat data transaksi.", error)
                    }
            } else {
                flowOf(UiState.Loading)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val categoriesState: StateFlow<List<WarungCategory>> = accessStatus
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                repository.observeCategories(normalizedEmail)
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat kategori", error)
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val cashClosingsState: StateFlow<List<CashClosingRecord>> = accessStatus
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                repository.observeCashClosings(normalizedEmail)
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat riwayat tutup kas", error)
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val debtsState: StateFlow<List<DebtRecord>> = accessStatus
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                repository.observeDebts(normalizedEmail)
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat data kasbon", error)
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<UiState<T>>.emitFirestoreError(
        fallbackMessage: String,
        error: Throwable
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallbackMessage, rootError)
        emit(UiState.Error(rootError.message ?: fallbackMessage))
    }

    private fun currentAllowedEmails(): List<String> {
        return (accessStatus.value as? AccessStatus.Authorized)?.config?.allowedEmails
            ?: listOf(OWNER_EMAIL)
    }

    fun retryAccessCheck() {
        viewModelScope.launch {
            if (isOwner) {
                repository.ensureOwnerConfigIfNeeded()
            }
            _retryTrigger.value += 1
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun showMessage(msg: String) {
        _actionMessage.value = msg
    }

    fun setSearchQuery(value: String) {
        _searchQuery.value = value
    }

    fun setTypeFilter(filter: HistoryTypeFilter) {
        _typeFilter.value = filter
        _categoryFilter.value = null
    }

    fun setPaymentFilter(method: PaymentMethod?) {
        _paymentFilter.value = method
    }

    fun setCategoryFilter(category: String?) {
        _categoryFilter.value = category
    }

    fun setReportPeriod(period: ReportPeriod) {
        _reportPeriod.value = period
    }

    fun setSelectedDateKey(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun shiftSelectedMonth(delta: Int) {
        val (year, month) = _selectedMonthYear.value
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            add(Calendar.MONTH, delta)
        }
        _selectedMonthYear.value = cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun shiftSelectedYear(delta: Int) {
        _selectedYear.value = (_selectedYear.value + delta).coerceIn(2020, 2099)
    }

    fun visibleCategoriesFor(
        categories: List<WarungCategory>,
        type: TransactionType
    ): List<String> {
        val matching = categories
            .filter { it.transactionType == type && !it.hidden && it.name.isNotBlank() }
            .map { it.name }
            .distinct()
        return matching.ifEmpty { WarungCategories.forType(type) }
    }

    fun addCategory(
        name: String,
        type: TransactionType,
        onAdded: (String) -> Unit = {}
    ) {
        val cleaned = name.trim().take(40)
        if (cleaned.isBlank()) {
            _actionMessage.value = "Nama kategori tidak boleh kosong."
            return
        }
        val exists = categoriesState.value.any {
            it.transactionType == type && it.name.equals(cleaned, ignoreCase = true)
        }
        if (exists) {
            _actionMessage.value = "Kategori \"$cleaned\" sudah ada."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addCategory(cleaned, type, currentAllowedEmails())
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Kategori \"$cleaned\" ditambahkan"
                onAdded(cleaned)
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menambahkan kategori"
            }
        }
    }

    fun updateCategory(
        categoryId: String,
        newName: String,
        hidden: Boolean
    ) {
        val cleaned = newName.trim().take(40)
        if (cleaned.isBlank()) {
            _actionMessage.value = "Nama kategori tidak boleh kosong."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateCategory(categoryId, cleaned, hidden)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Kategori diperbarui"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal memperbarui kategori"
            }
        }
    }

    fun saveTransaction(
        existingId: String?,
        type: TransactionType,
        amount: Long,
        category: String,
        paymentMethod: PaymentMethod,
        note: String,
        receiptPhotoBase64: String,
        dateKey: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val transactionMillis = Formatters.millisFromDateKey(dateKey)
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(
                    type = type,
                    entryKind = EntryKind.OPERASIONAL,
                    amount = amount,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
                    receiptPhotoBase64 = receiptPhotoBase64,
                    dateKey = dateKey,
                    transactionAtMillis = transactionMillis,
                    allowedEmails = currentAllowedEmails()
                )
            } else {
                repository.updateTransaction(
                    transactionId = existingId,
                    type = type,
                    amount = amount,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
                    receiptPhotoBase64 = receiptPhotoBase64,
                    dateKey = dateKey,
                    transactionAtMillis = transactionMillis
                )
            }
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = if (existingId.isNullOrBlank()) {
                    "${type.label} berhasil disimpan"
                } else {
                    "Transaksi berhasil diperbarui"
                }
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menyimpan transaksi"
            }
        }
    }

    fun softDeleteTransaction(transactionId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.softDeleteTransaction(transactionId)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Dipindahkan ke Sampah (bisa dipulihkan)"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus transaksi"
            }
        }
    }

    fun restoreTransaction(transactionId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.restoreTransaction(transactionId)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Transaksi berhasil dipulihkan"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal memulihkan transaksi"
            }
        }
    }

    fun deleteTransactionPermanently(transactionId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteTransactionPermanently(transactionId)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Transaksi dihapus permanen"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus permanen"
            }
        }
    }

    fun saveCashClosing(
        dateKey: String,
        openingCash: Long,
        cashInToday: Long,
        cashOutToday: Long,
        actualCash: Long,
        note: String,
        onSaved: (CashClosingRecord) -> Unit = {}
    ) {
        val expectedCash = openingCash + cashInToday - cashOutToday
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveCashClosing(
                dateKey = dateKey,
                openingCash = openingCash,
                cashInToday = cashInToday,
                cashOutToday = cashOutToday,
                expectedCash = expectedCash,
                actualCash = actualCash,
                note = note,
                allowedEmails = currentAllowedEmails()
            )
            _isSaving.value = false
            result.onSuccess { record ->
                _actionMessage.value = "Riwayat Tutup Kas berhasil disimpan"
                onSaved(record)
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menyimpan tutup kas"
            }
        }
    }

    fun addDebtRecord(
        kind: DebtKind,
        personName: String,
        phone: String,
        totalAmount: Long,
        dueDateKey: String,
        note: String,
        moveCashNow: Boolean,
        wallet: PaymentMethod,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addDebtRecord(
                kind = kind,
                personName = personName,
                phone = phone,
                totalAmount = totalAmount,
                dueDateKey = dueDateKey,
                note = note,
                moveCashNow = moveCashNow,
                wallet = wallet,
                allowedEmails = currentAllowedEmails()
            )
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "${kind.label} berhasil dicatat"
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal mencatat kasbon/utang"
            }
        }
    }

    fun recordDebtPayment(
        debt: DebtRecord,
        paymentAmount: Long,
        paymentMethod: PaymentMethod,
        note: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.recordDebtPayment(
                debt = debt,
                paymentAmount = paymentAmount,
                paymentMethod = paymentMethod,
                note = note,
                allowedEmails = currentAllowedEmails()
            )
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Cicilan berhasil dicatat & saldo diperbarui"
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal mencatat cicilan"
            }
        }
    }

    fun deleteDebtRecord(debtId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteDebtRecord(debtId)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Catatan kasbon dihapus"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus catatan kasbon"
            }
        }
    }

    fun recordFundTransfer(
        from: PaymentMethod,
        to: PaymentMethod,
        amount: Long,
        note: String,
        dateKey: String,
        onSuccess: () -> Unit
    ) {
        if (from == to) {
            _actionMessage.value = "Dompet asal dan tujuan harus berbeda."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val millis = Formatters.millisFromDateKey(dateKey)
            val combinedNote = "Dari ${from.walletTitle} ke ${to.walletTitle}" +
                if (note.isNotBlank()) " • $note" else ""
            val result = repository.addTransaction(
                type = TransactionType.PENGELUARAN,
                entryKind = EntryKind.PINDAH_DANA,
                amount = amount,
                category = "Pindah Dana",
                paymentMethod = from,
                targetPaymentMethod = to,
                note = combinedNote.take(200),
                dateKey = dateKey,
                transactionAtMillis = millis,
                allowedEmails = currentAllowedEmails()
            )
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Pindah dana berhasil dicatat (tidak masuk laba rugi)"
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal mencatat pindah dana"
            }
        }
    }

    fun recordPersonalCash(
        isDeposit: Boolean,
        wallet: PaymentMethod,
        amount: Long,
        note: String,
        dateKey: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val millis = Formatters.millisFromDateKey(dateKey)
            val type = if (isDeposit) TransactionType.PEMASUKAN else TransactionType.PENGELUARAN
            val label = if (isDeposit) "Setoran Pribadi" else "Pengambilan Pribadi"
            val result = repository.addTransaction(
                type = type,
                entryKind = EntryKind.PRIBADI,
                amount = amount,
                category = label,
                paymentMethod = wallet,
                note = note.ifBlank { label }.take(200),
                dateKey = dateKey,
                transactionAtMillis = millis,
                allowedEmails = currentAllowedEmails()
            )
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "$label berhasil dicatat (tidak masuk laba rugi)"
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal mencatat transaksi pribadi"
            }
        }
    }

    fun addAllowedEmail(newEmail: String) {
        val cleaned = newEmail.trim().lowercase()
        if (!cleaned.contains("@") || !cleaned.contains(".") || cleaned.length < 5) {
            _actionMessage.value = "Format email tidak valid."
            return
        }
        val currentList = currentAllowedEmails()
        if (cleaned in currentList.map { it.lowercase() }) {
            _actionMessage.value = "Email sudah terdaftar."
            return
        }
        if (currentList.size >= MAX_ALLOWED_EMAILS) {
            _actionMessage.value = "Maksimal $MAX_ALLOWED_EMAILS email terdaftar (Anda dan Istri)."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateAllowedEmails(currentList + cleaned)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "$cleaned berhasil didaftarkan"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal mendaftarkan email"
            }
        }
    }

    fun removeAllowedEmail(emailToRemove: String) {
        val target = emailToRemove.trim().lowercase()
        if (target == OWNER_EMAIL) {
            _actionMessage.value = "Email pemilik utama tidak bisa dihapus."
            return
        }
        val updated = currentAllowedEmails().filterNot { it.lowercase() == target }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateAllowedEmails(updated)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Akses $target telah dicabut"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus akses email"
            }
        }
    }

    fun computeWalletBalances(transactions: List<WarungTransaction>): WalletBalances {
        var tunai = 0L
        var qris = 0L
        var rekening = 0L

        fun applyDelta(method: PaymentMethod, delta: Long) {
            when (method) {
                PaymentMethod.TUNAI -> tunai += delta
                PaymentMethod.QRIS -> qris += delta
                PaymentMethod.TRANSFER -> rekening += delta
            }
        }

        transactions.filter { !it.softDeleted }.forEach { tx ->
            if (tx.entryKindEnum == EntryKind.PINDAH_DANA) {
                applyDelta(tx.paymentMethodEnum, -tx.amount)
                tx.targetPaymentMethodEnum?.let { target ->
                    applyDelta(target, tx.amount)
                }
            } else {
                val sign = if (tx.transactionType == TransactionType.PEMASUKAN) 1L else -1L
                applyDelta(tx.paymentMethodEnum, tx.amount * sign)
            }
        }
        return WalletBalances(tunai = tunai, qris = qris, rekening = rekening)
    }

    fun computeTodayTunaiInOut(
        transactions: List<WarungTransaction>,
        dateKey: String = Formatters.todayDateKey()
    ): Pair<Long, Long> {
        var tunaiIn = 0L
        var tunaiOut = 0L
        transactions.filter { !it.softDeleted && it.dateKey == dateKey }.forEach { tx ->
            if (tx.entryKindEnum == EntryKind.PINDAH_DANA) {
                if (tx.paymentMethodEnum == PaymentMethod.TUNAI) tunaiOut += tx.amount
                if (tx.targetPaymentMethodEnum == PaymentMethod.TUNAI) tunaiIn += tx.amount
            } else if (tx.paymentMethodEnum == PaymentMethod.TUNAI) {
                if (tx.transactionType == TransactionType.PEMASUKAN) tunaiIn += tx.amount
                else tunaiOut += tx.amount
            }
        }
        return tunaiIn to tunaiOut
    }

    fun computeDashboardSummary(transactions: List<WarungTransaction>): DashboardSummary {
        val active = transactions.filter { !it.softDeleted }
        val wallets = computeWalletBalances(active)
        val todayKey = Formatters.todayDateKey()
        val todayOperational = active.filter {
            it.dateKey == todayKey && it.entryKindEnum == EntryKind.OPERASIONAL
        }
        val todayMasuk = todayOperational
            .filter { it.transactionType == TransactionType.PEMASUKAN }
            .sumOf { it.amount }
        val todayKeluar = todayOperational
            .filter { it.transactionType == TransactionType.PENGELUARAN }
            .sumOf { it.amount }

        return DashboardSummary(
            wallets = wallets,
            pemasukanHariIni = todayMasuk,
            pengeluaranHariIni = todayKeluar,
            labaHariIni = todayMasuk - todayKeluar,
            transaksiHariIniCount = todayOperational.size,
            transaksiTerbaru = active.take(5)
        )
    }

    fun filterHistory(transactions: List<WarungTransaction>): List<WarungTransaction> {
        val q = _searchQuery.value.trim().lowercase()
        val typeF = _typeFilter.value
        val payF = _paymentFilter.value
        val catF = _categoryFilter.value

        val baseList = if (typeF == HistoryTypeFilter.SAMPAH) {
            transactions.filter { it.softDeleted }.sortedByDescending { it.deletedAtMillis }
        } else {
            transactions.filter { !it.softDeleted }
        }

        return baseList.filter { tx ->
            val matchesType = when (typeF) {
                HistoryTypeFilter.SEMUA, HistoryTypeFilter.SAMPAH -> true
                HistoryTypeFilter.PEMASUKAN ->
                    tx.entryKindEnum == EntryKind.OPERASIONAL && tx.transactionType == TransactionType.PEMASUKAN
                HistoryTypeFilter.PENGELUARAN ->
                    tx.entryKindEnum == EntryKind.OPERASIONAL && tx.transactionType == TransactionType.PENGELUARAN
                HistoryTypeFilter.NON_LABA ->
                    tx.entryKindEnum != EntryKind.OPERASIONAL
            }
            val matchesPayment = payF == null || tx.paymentMethodEnum == payF || tx.targetPaymentMethodEnum == payF
            val matchesCategory = catF == null || tx.category == catF
            val matchesQuery = q.isEmpty() ||
                tx.category.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                tx.paymentMethod.lowercase().contains(q) ||
                tx.recorderDisplayName.lowercase().contains(q) ||
                tx.amount.toString().contains(q) ||
                tx.dateKey.contains(q)
            matchesType && matchesPayment && matchesCategory && matchesQuery
        }
    }

    fun filterForReport(transactions: List<WarungTransaction>): List<WarungTransaction> {
        // Hanya transaksi operasional (bukan pindah dana / pribadi / akrual kasbon) yang masuk laporan Laba Rugi
        val op = transactions.filter { !it.softDeleted && it.entryKindEnum == EntryKind.OPERASIONAL }
        return when (_reportPeriod.value) {
            ReportPeriod.HARIAN -> {
                val target = _selectedDateKey.value
                op.filter { it.dateKey == target }
            }
            ReportPeriod.BULANAN -> {
                val (y, m) = _selectedMonthYear.value
                val prefix = Formatters.monthPrefix(y, m)
                op.filter { it.dateKey.startsWith(prefix) }
            }
            ReportPeriod.TAHUNAN -> {
                val y = _selectedYear.value.toString()
                op.filter { it.dateKey.startsWith("$y-") }
            }
        }
    }

    fun buildChartPoints(allTransactions: List<WarungTransaction>): List<ChartBarPoint> {
        val op = allTransactions.filter { !it.softDeleted && it.entryKindEnum == EntryKind.OPERASIONAL }
        return when (_reportPeriod.value) {
            ReportPeriod.HARIAN -> {
                val baseMillis = Formatters.millisFromDateKey(_selectedDateKey.value)
                val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
                val days = (6 downTo 0).map { offset ->
                    val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -offset) }
                    val key = Formatters.dateKeyFromMillis(c.timeInMillis)
                    val label = String.format(Locale.US, "%02d/%02d", c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1)
                    key to label
                }
                days.map { (key, label) ->
                    val list = op.filter { it.dateKey == key }
                    ChartBarPoint(
                        label = label,
                        pemasukan = list.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount },
                        pengeluaran = list.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
                    )
                }
            }
            ReportPeriod.BULANAN -> {
                val (y, m) = _selectedMonthYear.value
                val prefix = Formatters.monthPrefix(y, m)
                val monthTx = op.filter { it.dateKey.startsWith(prefix) }
                val buckets = listOf(
                    "Mgg 1" to (1..7),
                    "Mgg 2" to (8..14),
                    "Mgg 3" to (15..21),
                    "Mgg 4" to (22..31)
                )
                buckets.map { (label, range) ->
                    val list = monthTx.filter { tx ->
                        val day = tx.dateKey.takeLast(2).toIntOrNull() ?: 0
                        day in range
                    }
                    ChartBarPoint(
                        label = label,
                        pemasukan = list.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount },
                        pengeluaran = list.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
                    )
                }
            }
            ReportPeriod.TAHUNAN -> {
                val y = _selectedYear.value
                (0..11).map { monthIdx ->
                    val prefix = Formatters.monthPrefix(y, monthIdx)
                    val list = op.filter { it.dateKey.startsWith(prefix) }
                    ChartBarPoint(
                        label = Formatters.shortMonthLabel(monthIdx),
                        pemasukan = list.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount },
                        pengeluaran = list.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
                    )
                }
            }
        }
    }

    fun buildCategoryBreakdown(
        periodTransactions: List<WarungTransaction>,
        type: TransactionType
    ): List<CategoryBreakdown> {
        val filtered = periodTransactions.filter {
            !it.softDeleted && it.entryKindEnum == EntryKind.OPERASIONAL && it.transactionType == type
        }
        val total = filtered.sumOf { it.amount }
        if (total <= 0L) return emptyList()
        return filtered
            .groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                CategoryBreakdown(
                    category = cat,
                    total = sum,
                    percentage = (sum.toFloat() / total.toFloat())
                )
            }
            .sortedByDescending { it.total }
    }

    private companion object {
        const val TAG = "WarungVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
