package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.WarungRepository
import com.example.model.AccessStatus
import com.example.model.OWNER_EMAIL
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.UiState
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
    PENGELUARAN("Pengeluaran")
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

data class DashboardSummary(
    val saldoTotal: Long,
    val pemasukanHariIni: Long,
    val pengeluaranHariIni: Long,
    val labaHariIni: Long,
    val transaksiHariIniCount: Int,
    val tunaiHariIni: Long,
    val qrisHariIni: Long,
    val transferHariIni: Long,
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
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Gagal memuat transaksi", rootError)
                        emit(UiState.Error(rootError.message ?: "Gagal memuat data transaksi."))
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

    fun saveTransaction(
        existingId: String?,
        type: TransactionType,
        amount: Long,
        category: String,
        paymentMethod: PaymentMethod,
        note: String,
        dateKey: String,
        onSuccess: () -> Unit
    ) {
        val allowedEmails = (accessStatus.value as? AccessStatus.Authorized)?.config?.allowedEmails
            ?: listOf(OWNER_EMAIL)

        viewModelScope.launch {
            _isSaving.value = true
            val transactionMillis = Formatters.millisFromDateKey(dateKey)
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(
                    type = type,
                    amount = amount,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
                    dateKey = dateKey,
                    transactionAtMillis = transactionMillis,
                    allowedEmails = allowedEmails
                )
            } else {
                repository.updateTransaction(
                    transactionId = existingId,
                    type = type,
                    amount = amount,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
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

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteTransaction(transactionId)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Transaksi berhasil dihapus"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus transaksi"
            }
        }
    }

    fun addAllowedEmail(newEmail: String) {
        val cleaned = newEmail.trim().lowercase()
        if (!cleaned.contains("@") || !cleaned.contains(".") || cleaned.length < 5) {
            _actionMessage.value = "Format email tidak valid."
            return
        }
        val currentList = (accessStatus.value as? AccessStatus.Authorized)?.config?.allowedEmails
            ?: listOf(OWNER_EMAIL)
        if (cleaned in currentList.map { it.lowercase() }) {
            _actionMessage.value = "Email sudah terdaftar."
            return
        }
        if (currentList.size >= 10) {
            _actionMessage.value = "Maksimal 10 email terdaftar."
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
        val currentList = (accessStatus.value as? AccessStatus.Authorized)?.config?.allowedEmails
            ?: listOf(OWNER_EMAIL)
        val updated = currentList.filterNot { it.lowercase() == target }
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

    fun computeDashboardSummary(transactions: List<WarungTransaction>): DashboardSummary {
        val todayKey = Formatters.todayDateKey()
        val totalMasuk = transactions.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount }
        val totalKeluar = transactions.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
        val todayList = transactions.filter { it.dateKey == todayKey }
        val todayMasuk = todayList.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount }
        val todayKeluar = todayList.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }

        val tunaiMasuk = todayList.filter {
            it.transactionType == TransactionType.PEMASUKAN && it.paymentMethodEnum == PaymentMethod.TUNAI
        }.sumOf { it.amount }
        val qrisMasuk = todayList.filter {
            it.transactionType == TransactionType.PEMASUKAN && it.paymentMethodEnum == PaymentMethod.QRIS
        }.sumOf { it.amount }
        val transferMasuk = todayList.filter {
            it.transactionType == TransactionType.PEMASUKAN && it.paymentMethodEnum == PaymentMethod.TRANSFER
        }.sumOf { it.amount }

        return DashboardSummary(
            saldoTotal = totalMasuk - totalKeluar,
            pemasukanHariIni = todayMasuk,
            pengeluaranHariIni = todayKeluar,
            labaHariIni = todayMasuk - todayKeluar,
            transaksiHariIniCount = todayList.size,
            tunaiHariIni = tunaiMasuk,
            qrisHariIni = qrisMasuk,
            transferHariIni = transferMasuk,
            transaksiTerbaru = transactions.take(5)
        )
    }

    fun filterHistory(transactions: List<WarungTransaction>): List<WarungTransaction> {
        val q = _searchQuery.value.trim().lowercase()
        val typeF = _typeFilter.value
        val payF = _paymentFilter.value
        val catF = _categoryFilter.value

        return transactions.filter { tx ->
            val matchesType = when (typeF) {
                HistoryTypeFilter.SEMUA -> true
                HistoryTypeFilter.PEMASUKAN -> tx.transactionType == TransactionType.PEMASUKAN
                HistoryTypeFilter.PENGELUARAN -> tx.transactionType == TransactionType.PENGELUARAN
            }
            val matchesPayment = payF == null || tx.paymentMethodEnum == payF
            val matchesCategory = catF == null || tx.category == catF
            val matchesQuery = q.isEmpty() ||
                tx.category.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                tx.paymentMethod.lowercase().contains(q) ||
                tx.amount.toString().contains(q) ||
                tx.dateKey.contains(q)
            matchesType && matchesPayment && matchesCategory && matchesQuery
        }
    }

    fun filterForReport(transactions: List<WarungTransaction>): List<WarungTransaction> {
        return when (_reportPeriod.value) {
            ReportPeriod.HARIAN -> {
                val target = _selectedDateKey.value
                transactions.filter { it.dateKey == target }
            }
            ReportPeriod.BULANAN -> {
                val (y, m) = _selectedMonthYear.value
                val prefix = Formatters.monthPrefix(y, m)
                transactions.filter { it.dateKey.startsWith(prefix) }
            }
            ReportPeriod.TAHUNAN -> {
                val y = _selectedYear.value.toString()
                transactions.filter { it.dateKey.startsWith("$y-") }
            }
        }
    }

    fun buildChartPoints(allTransactions: List<WarungTransaction>): List<ChartBarPoint> {
        return when (_reportPeriod.value) {
            ReportPeriod.HARIAN -> {
                // 7 hari terakhir hingga tanggal terpilih
                val baseMillis = Formatters.millisFromDateKey(_selectedDateKey.value)
                val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
                val days = (6 downTo 0).map { offset ->
                    val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -offset) }
                    val key = Formatters.dateKeyFromMillis(c.timeInMillis)
                    val label = String.format(Locale.US, "%02d/%02d", c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1)
                    key to label
                }
                days.map { (key, label) ->
                    val list = allTransactions.filter { it.dateKey == key }
                    ChartBarPoint(
                        label = label,
                        pemasukan = list.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount },
                        pengeluaran = list.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
                    )
                }
            }
            ReportPeriod.BULANAN -> {
                // 4/5 kelompok minggu dalam bulan terpilih (1-7, 8-14, 15-21, 22-31)
                val (y, m) = _selectedMonthYear.value
                val prefix = Formatters.monthPrefix(y, m)
                val monthTx = allTransactions.filter { it.dateKey.startsWith(prefix) }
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
                    val list = allTransactions.filter { it.dateKey.startsWith(prefix) }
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
        val filtered = periodTransactions.filter { it.transactionType == type }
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
