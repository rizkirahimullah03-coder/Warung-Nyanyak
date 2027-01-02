package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.WarungRepository
import com.example.messaging.NotificationHelper
import com.example.model.ALL_CABANG_ID
import com.example.model.AccessStatus
import com.example.model.AccountValidation
import com.example.model.ActiveUserDisplayName
import com.example.model.ActivityLogEntry
import com.example.model.Cabang
import com.example.model.CashClosingRecord
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DEFAULT_CABANG_NAME
import com.example.model.DailyDrawerModal
import com.example.model.DailySummaryRecord
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.DrawerMovement
import com.example.model.DrawerMovementKind
import com.example.model.ResolvedDailyDrawerModal
import com.example.model.EntryKind
import com.example.model.FIRST_CEO_EMAIL
import com.example.model.FeeInputMode
import com.example.model.SummaryDeltaCalculator
import com.example.model.InterBranchTransfer
import com.example.model.MakolPlatform
import com.example.model.NotificationKind
import com.example.model.NotificationPreferences
import com.example.model.PaymentMethod
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.TransferItemKind
import com.example.model.UiState
import com.example.model.UserRole
import com.example.model.WarungAttachment
import com.example.model.WarungCategories
import com.example.model.WarungCategory
import com.example.model.WarungNotification
import com.example.model.WarungTransaction
import com.example.model.WarungUser
import com.example.util.CompressedImageResult
import com.example.util.Formatters
import com.example.model.SpreadsheetWebhookHelper
import com.example.util.OrderSuccessSoundPlayer
import com.example.util.QrisDynamicHelper
import com.example.util.ThemeSettingsManager
import kotlinx.coroutines.Dispatchers
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

enum class ReportPeriod(val label: String) {
    HARIAN("Harian"),
    BULANAN("Bulanan"),
    TAHUNAN("Tahunan"),
    RENTANG("Rentang")
}

enum class HistoryTypeFilter(val label: String) {
    SEMUA("Semua"),
    PEMASUKAN("Pemasukan"),
    PENGELUARAN("Pengeluaran"),
    MAKOL("Makol"),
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

data class MakolPlatformBreakdown(
    val platformName: String,
    val count: Int,
    val grossTotal: Long,
    val feeTotal: Long,
    val netTotal: Long
)

data class WalletBalances(
    val tunai: Long = 0L,
    val qris: Long = 0L,
    val rekening: Long = 0L,
    val saldoPlatform: Long = 0L,
    val uangLaci: Long = 0L
) {
    /**
     * Total saldo operasional warung — TIDAK termasuk Uang Laci (modal kembalian).
     */
    val total: Long get() = tunai + qris + rekening + saldoPlatform
}

data class DashboardSummary(
    val wallets: WalletBalances,
    val todayWallets: WalletBalances,
    val pemasukanHariIni: Long,
    val pengeluaranHariIni: Long,
    val labaHariIni: Long,
    val transaksiHariIniCount: Int,
    val transaksiTerbaru: List<WarungTransaction>
)

@OptIn(ExperimentalCoroutinesApi::class)
class WarungViewModel(
    private val repository: WarungRepository,
    appContext: Context,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    private val applicationContext = appContext.applicationContext
    private val normalizedEmail = currentUserEmail.trim().lowercase()
    private val isFirstCeo = normalizedEmail == FIRST_CEO_EMAIL
    private val prefs = applicationContext.getSharedPreferences("kas_warung_prefs", Context.MODE_PRIVATE)

    private val _retryTrigger = MutableStateFlow(0)
    private var defaultSeedStarted = false
    private var loginAuditLogged = false
    private var fcmSyncedForRole: UserRole? = null
    private var lastSyncedDebtSignature: String = ""
    private val _staffModeActive = MutableStateFlow(false)
    private var autoHideJob: Job? = null

    private val _darkMode = MutableStateFlow(prefs.getBoolean("dark_mode", false))
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

    private val _orderSuccessMusicEnabled = MutableStateFlow(OrderSuccessSoundPlayer.isEnabled(applicationContext))
    val orderSuccessMusicEnabled: StateFlow<Boolean> = _orderSuccessMusicEnabled.asStateFlow()

    private val _balancesVisible = MutableStateFlow(false)
    val balancesVisible: StateFlow<Boolean> = _balancesVisible.asStateFlow()

    private val _balanceCountdownSeconds = MutableStateFlow(0)
    val balanceCountdownSeconds: StateFlow<Int> = _balanceCountdownSeconds.asStateFlow()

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

    private val _historyDateFilter = MutableStateFlow<String?>(null)
    val historyDateFilter: StateFlow<String?> = _historyDateFilter.asStateFlow()

    // Filter laporan
    private val _reportPeriod = MutableStateFlow(ReportPeriod.HARIAN)
    val reportPeriod: StateFlow<ReportPeriod> = _reportPeriod.asStateFlow()

    private val _selectedDateKey = MutableStateFlow(Formatters.todayDateKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _selectedMonthYear = MutableStateFlow(Formatters.currentYear() to Formatters.currentMonthZeroBased())
    val selectedMonthYear: StateFlow<Pair<Int, Int>> = _selectedMonthYear.asStateFlow()

    private val _selectedYear = MutableStateFlow(Formatters.currentYear())
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val defaultMonthRange = ReportDateRangeHelper.presetRange(DateRangePreset.BULAN_INI)
    private val _reportRangeStart = MutableStateFlow(
        prefs.getString("report_range_start_$normalizedEmail", defaultMonthRange.first)
            ?.takeIf { it.length == 10 } ?: defaultMonthRange.first
    )
    val reportRangeStart: StateFlow<String> = _reportRangeStart.asStateFlow()

    private val _reportRangeEnd = MutableStateFlow(
        prefs.getString("report_range_end_$normalizedEmail", defaultMonthRange.second)
            ?.takeIf { it.length == 10 } ?: defaultMonthRange.second
    )
    val reportRangeEnd: StateFlow<String> = _reportRangeEnd.asStateFlow()

    private val _reportRangeError = MutableStateFlow<String?>(null)
    val reportRangeError: StateFlow<String?> = _reportRangeError.asStateFlow()

    private val _selectedCabangId = MutableStateFlow(
        prefs.getString("selected_cabang_$normalizedEmail", DEFAULT_CABANG_ID)
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_CABANG_ID
    )
    val selectedCabangId: StateFlow<String> = _selectedCabangId.asStateFlow()

    private val _notificationBranchFilter = MutableStateFlow(ALL_CABANG_ID)
    val notificationBranchFilter: StateFlow<String> = _notificationBranchFilter.asStateFlow()

    private var cabangSeedStarted = false
    private var signInProfileSyncAttempted = false

    // Tanggal "Hari Ini" aktif (WIB / Asia/Jakarta) — otomatis berganti tepat jam 00:00
    private val _todayDateKey = MutableStateFlow(Formatters.todayDateKey())
    val todayDateKey: StateFlow<String> = _todayDateKey.asStateFlow()

    private val _summaryRetryTrigger = MutableStateFlow(0)
    private val _isRebuildingSummaries = MutableStateFlow(false)
    val isRebuildingSummaries: StateFlow<Boolean> = _isRebuildingSummaries.asStateFlow()
    private var lastReconciledSignature: String = ""

    // Cache transaksi lama (di luar batas 180 transaksi real-time) agar Total Uang tidak turun seiring waktu
    private val _olderTransactionsState = MutableStateFlow<List<WarungTransaction>>(emptyList())
    val olderTransactionsState: StateFlow<List<WarungTransaction>> = _olderTransactionsState.asStateFlow()
    private val olderLedgerById = LinkedHashMap<String, WarungTransaction>()
    private var loadedOlderCabangKey: String = ""
    private var olderHistoryFetchedForKey: Boolean = false
    private var olderHistoryRefreshPending: Boolean = false
    private var olderHistoryLoadInFlight: Boolean = false

    init {
        if (isFirstCeo) {
            viewModelScope.launch {
                repository.ensureFirstCeoUserIfNeeded()
            }
        }
        viewModelScope.launch {
            while (true) {
                val waitMillis = Formatters.millisUntilNextJakartaMidnight()
                delay(waitMillis)
                refreshTodayDateKey()
            }
        }
    }

    /**
     * Segarkan penanda tanggal "Hari Ini" (dipanggil saat jam 00:00 WIB maupun ON_RESUME).
     * Begitu hari berganti, Laba Hari Ini & Saldo Dompet hari ini otomatis kembali ke 0.
     */
    fun refreshTodayDateKey(nowDateKey: String = Formatters.todayDateKey()) {
        val previous = _todayDateKey.value
        if (nowDateKey != previous) {
            _todayDateKey.value = nowDateKey
            if (_selectedDateKey.value == previous) {
                _selectedDateKey.value = nowDateKey
            }
        }
    }

    val accessStatus: StateFlow<AccessStatus> = _retryTrigger
        .flatMapLatest {
            repository.observeCurrentUser(normalizedEmail)
                .map { userDoc ->
                    when {
                        userDoc == null && isFirstCeo -> {
                            repository.ensureFirstCeoUserIfNeeded()
                            val bootstrapName = AccountValidation.sanitizeGoogleDisplayName(currentUserName)
                                .ifBlank { FIRST_CEO_EMAIL.substringBefore("@") }
                            ActiveUserDisplayName.update(FIRST_CEO_EMAIL, bootstrapName)
                            val bootstrapUser = WarungUser(
                                id = FIRST_CEO_EMAIL,
                                email = FIRST_CEO_EMAIL,
                                role = UserRole.CEO.value,
                                displayName = bootstrapName,
                                active = true,
                                addedByEmail = FIRST_CEO_EMAIL,
                                hasSignedIn = true
                            )
                            onAuthorizedBootstrap(UserRole.CEO)
                            AccessStatus.Authorized(currentUser = bootstrapUser, role = UserRole.CEO)
                        }
                        userDoc == null -> {
                            ActiveUserDisplayName.clear()
                            AccessStatus.Denied(
                                email = normalizedEmail,
                                message = "Email $normalizedEmail belum didaftarkan atau telah dihapus oleh CEO ($FIRST_CEO_EMAIL)."
                            )
                        }
                        !userDoc.active && !isFirstCeo -> {
                            ActiveUserDisplayName.clear()
                            AccessStatus.Denied(
                                email = normalizedEmail,
                                message = "Akun $normalizedEmail sedang dinonaktifkan oleh CEO."
                            )
                        }
                        else -> {
                            val resolvedRole = userDoc.userRole
                            val resolvedName = userDoc.displayName.trim()
                                .ifBlank { AccountValidation.sanitizeGoogleDisplayName(currentUserName) }
                                .ifBlank { normalizedEmail.substringBefore("@") }
                            ActiveUserDisplayName.update(normalizedEmail, resolvedName)
                            val needsSync = !userDoc.hasSignedIn ||
                                userDoc.linkedUid != currentUserId ||
                                (userDoc.displayName.isBlank() && currentUserName.isNotBlank())
                            if (needsSync && !signInProfileSyncAttempted) {
                                signInProfileSyncAttempted = true
                                viewModelScope.launch {
                                    repository.syncSignInProfileIfNeeded(userDoc, currentUserName)
                                }
                            }
                            onAuthorizedBootstrap(resolvedRole)
                            AccessStatus.Authorized(currentUser = userDoc, role = resolvedRole)
                        }
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        ActiveUserDisplayName.clear()
                        emit(
                            AccessStatus.Denied(
                                email = normalizedEmail,
                                message = "Email $normalizedEmail belum terdaftar atau tidak lagi memiliki akses. Hubungi CEO ($FIRST_CEO_EMAIL)."
                            )
                        )
                    } else {
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Gagal memeriksa izin akses", rootError)
                        emit(AccessStatus.Error(rootError.message ?: "Gagal memeriksa izin akses."))
                    }
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = AccessStatus.Checking
        )

    private fun onAuthorizedBootstrap(role: UserRole) {
        if (!defaultSeedStarted && (role == UserRole.CEO || role == UserRole.OWNER)) {
            defaultSeedStarted = true
            viewModelScope.launch {
                repository.ensureDefaultCategoriesAndPlatformsIfNeeded()
            }
        }
        if (!cabangSeedStarted && role == UserRole.CEO) {
            cabangSeedStarted = true
            viewModelScope.launch {
                repository.ensureDefaultCabangAndMigrateIfNeeded(role)
            }
        }
        val auth = accessStatus.value as? AccessStatus.Authorized
        if (auth != null) {
            ensureValidSelectedCabang(auth.currentUser, role)
        }
        if (fcmSyncedForRole != role) {
            fcmSyncedForRole = role
            syncFcmForRole(role)
        }
        if (!loginAuditLogged) {
            loginAuditLogged = true
            viewModelScope.launch {
                repository.logActivity(
                    action = "LOGIN",
                    detail = "Masuk ke aplikasi sebagai ${role.label}",
                    actorRole = role,
                    cabangId = effectiveWriteCabangId(),
                    cabangName = effectiveWriteCabangName()
                )
            }
        }
    }

    private fun ensureValidSelectedCabang(user: WarungUser, role: UserRole) {
        val current = _selectedCabangId.value
        when (role) {
            UserRole.CEO -> {
                if (current.isBlank()) {
                    _selectedCabangId.value = DEFAULT_CABANG_ID
                }
            }
            UserRole.STAF -> {
                val fixed = user.assignedCabangIds().firstOrNull() ?: DEFAULT_CABANG_ID
                if (current != fixed) {
                    _selectedCabangId.value = fixed
                    prefs.edit().putString("selected_cabang_$normalizedEmail", fixed).apply()
                    hideBalancesNow()
                }
            }
            UserRole.OWNER -> {
                val allowed = user.assignedCabangIds()
                if (current !in allowed) {
                    val fallback = allowed.firstOrNull() ?: DEFAULT_CABANG_ID
                    _selectedCabangId.value = fallback
                    prefs.edit().putString("selected_cabang_$normalizedEmail", fallback).apply()
                    hideBalancesNow()
                }
            }
        }
    }

    private fun syncFcmForRole(role: UserRole) {
        try {
            val messaging = FirebaseMessaging.getInstance()
            NotificationHelper.ensureChannels(applicationContext)
            if (role == UserRole.CEO || role == UserRole.OWNER) {
                messaging.subscribeToTopic(FCM_ALERTS_TOPIC)
            } else {
                // Staf tidak berlangganan topik notifikasi keuangan
                messaging.unsubscribeFromTopic(FCM_ALERTS_TOPIC)
            }
            val cabangId = _selectedCabangId.value.ifBlank { DEFAULT_CABANG_ID }
            messaging.token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    NotificationHelper.saveLastToken(applicationContext, token)
                    viewModelScope.launch {
                        repository.upsertFcmToken(token, role, cabangId)
                    }
                }
            }
        } catch (_: Exception) {
            // FCM mungkin belum tersedia di lingkungan test/tanpa Play Services
        }
    }

    fun refreshFcmToken() {
        syncFcmForRole(currentRole())
    }

    val cabangListState: StateFlow<List<Cabang>> = accessStatus
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                repository.observeCabangList(status.role, status.currentUser.assignedCabangIds())
                    .onEach { list ->
                        if (status.role != UserRole.CEO && list.isNotEmpty()) {
                            val allowed = list.map { it.id }
                            if (_selectedCabangId.value !in allowed) {
                                _selectedCabangId.value = allowed.first()
                                hideBalancesNow()
                            }
                        }
                    }
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat daftar cabang", error)
                        emit(listOf(Cabang(id = DEFAULT_CABANG_ID, nama = DEFAULT_CABANG_NAME, aktif = true)))
                    }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val selectedCabang: StateFlow<Cabang?> = combine(cabangListState, _selectedCabangId) { list, id ->
        if (id == ALL_CABANG_ID) null else list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    val isAllCabangSelected: StateFlow<Boolean> = combine(accessStatus, _selectedCabangId) { status, id ->
        status is AccessStatus.Authorized && status.role == UserRole.CEO && id == ALL_CABANG_ID
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    val selectedCabangLabel: StateFlow<String> = combine(
        accessStatus,
        cabangListState,
        _selectedCabangId
    ) { status, list, id ->
        val auth = status as? AccessStatus.Authorized
        when {
            auth?.role == UserRole.CEO && id == ALL_CABANG_ID -> "Semua Cabang"
            else -> list.firstOrNull { it.id == id }?.nama
                ?: if (id == DEFAULT_CABANG_ID) DEFAULT_CABANG_NAME else id
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = DEFAULT_CABANG_NAME
    )

    fun effectiveWriteCabangId(): String {
        val id = _selectedCabangId.value
        val auth = accessStatus.value as? AccessStatus.Authorized
        return when {
            auth?.role == UserRole.STAF -> auth.currentUser.assignedCabangIds().firstOrNull() ?: DEFAULT_CABANG_ID
            id == ALL_CABANG_ID || id.isBlank() -> cabangListState.value.firstOrNull { it.aktif }?.id ?: DEFAULT_CABANG_ID
            else -> id
        }
    }

    fun effectiveWriteCabangName(): String {
        val id = effectiveWriteCabangId()
        return cabangListState.value.firstOrNull { it.id == id }?.nama
            ?: if (id == DEFAULT_CABANG_ID) DEFAULT_CABANG_NAME else id
    }

    val transactionsState: StateFlow<UiState<List<WarungTransaction>>> = combine(
        accessStatus,
        _selectedCabangId,
        _todayDateKey
    ) { status, cabangId, todayKey -> Triple(status, cabangId, todayKey) }
        .flatMapLatest { (status, cabangId, todayKey) ->
            if (status is AccessStatus.Authorized) {
                val queryCabang = when (status.role) {
                    UserRole.STAF -> status.currentUser.assignedCabangIds().firstOrNull() ?: DEFAULT_CABANG_ID
                    UserRole.OWNER -> cabangId.takeIf { it in status.currentUser.assignedCabangIds() }
                        ?: status.currentUser.assignedCabangIds().firstOrNull()
                        ?: DEFAULT_CABANG_ID
                    UserRole.CEO -> cabangId.ifBlank { DEFAULT_CABANG_ID }
                }
                repository.observeTransactions(status.role, todayKey, queryCabang)
                    .map<List<WarungTransaction>, UiState<List<WarungTransaction>>> { UiState.Success(it) }
                    .catch { error ->
                        emitFirestoreError("Gagal memuat catatan transaksi.", error)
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

    /** Status ringkasan harian O(1) dari `ringkasan_harian` (menjaga status error agar tidak tampil 0). */
    val todayDailySummaryUiState: StateFlow<UiState<DailySummaryRecord?>> = combine(
        accessStatus,
        _selectedCabangId,
        _todayDateKey,
        _summaryRetryTrigger
    ) { status, cabangId, todayKey, _ -> Triple(status, cabangId, todayKey) }
        .flatMapLatest { (status, cabangId, todayKey) ->
            if (status is AccessStatus.Authorized) {
                val queryCabang = when (status.role) {
                    UserRole.STAF -> status.currentUser.assignedCabangIds().firstOrNull() ?: DEFAULT_CABANG_ID
                    UserRole.OWNER -> cabangId.takeIf { it in status.currentUser.assignedCabangIds() }
                        ?: status.currentUser.assignedCabangIds().firstOrNull()
                        ?: DEFAULT_CABANG_ID
                    UserRole.CEO -> cabangId.ifBlank { DEFAULT_CABANG_ID }
                }
                repository.observeDailySummary(status.role, queryCabang, todayKey)
                    .map<DailySummaryRecord?, UiState<DailySummaryRecord?>> { UiState.Success(it) }
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat ringkasan harian", error)
                        emit(UiState.Error("Gagal memuat laba, coba lagi"))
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

    /** Ringkasan harian O(1) dari `ringkasan_harian` untuk kartu Beranda. */
    val todayDailySummaryState: StateFlow<DailySummaryRecord?> = todayDailySummaryUiState
        .map { (it as? UiState.Success)?.data }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    fun retryTodaySummary() {
        _summaryRetryTrigger.value += 1
    }

    /**
     * Jika `ringkasan_harian` hari ini belum ada atau tidak cocok dengan transaksi aktif hari ini
     * (misalnya dokumen lama sebelum sinkronisasi ringkasan), sinkronkan ulang secara otomatis.
     */
    fun reconcileTodaySummaryIfNeeded(
        transactions: List<WarungTransaction>,
        dailySummaryState: UiState<DailySummaryRecord?>,
        todayKey: String = _todayDateKey.value
    ) {
        val status = accessStatus.value as? AccessStatus.Authorized ?: return
        val successState = dailySummaryState as? UiState.Success ?: return
        val queryCabang = when (status.role) {
            UserRole.STAF -> status.currentUser.assignedCabangIds().firstOrNull() ?: DEFAULT_CABANG_ID
            UserRole.OWNER -> _selectedCabangId.value.takeIf { it in status.currentUser.assignedCabangIds() }
                ?: status.currentUser.assignedCabangIds().firstOrNull()
                ?: DEFAULT_CABANG_ID
            UserRole.CEO -> _selectedCabangId.value.ifBlank { DEFAULT_CABANG_ID }
        }
        if (queryCabang == ALL_CABANG_ID) return
        val expected = SummaryDeltaCalculator.aggregateDay(queryCabang, todayKey, transactions)
        if (expected.txCount == 0L && successState.data == null) return
        val actual = successState.data
        val isOutOfSync = actual == null ||
            actual.totalMasuk != expected.totalMasuk ||
            actual.totalKeluar != expected.totalKeluar ||
            actual.laba != expected.laba ||
            actual.txCount != expected.txCount
        if (!isOutOfSync) return
        val sig = "$queryCabang|$todayKey|${expected.totalMasuk}|${expected.totalKeluar}|${expected.txCount}"
        if (sig == lastReconciledSignature) return
        lastReconciledSignature = sig
        viewModelScope.launch {
            repository.syncDailySummaryFromTransactions(queryCabang, todayKey, transactions)
                .onFailure { lastReconciledSignature = "" }
        }
    }

    fun rebuildAllSummaries() {
        val role = currentRole()
        if (role != UserRole.CEO) {
            _actionMessage.value = "Hanya CEO yang dapat menghitung ulang ringkasan."
            return
        }
        if (_isRebuildingSummaries.value) return
        viewModelScope.launch {
            _isRebuildingSummaries.value = true
            val result = repository.rebuildAllSummaries(role)
            _isRebuildingSummaries.value = false
            result.onSuccess { stats ->
                lastReconciledSignature = ""
                _summaryRetryTrigger.value += 1
                invalidateFullHistoryCache()
                _actionMessage.value =
                    "Ringkasan berhasil dihitung ulang (${stats.transactionCount} transaksi → ${stats.dailyCount} harian, ${stats.monthlyCount} bulanan)."
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghitung ulang ringkasan."
            }
        }
    }

    private fun resolveActiveTxQueryCabang(status: AccessStatus.Authorized): String = when (status.role) {
        UserRole.STAF -> status.currentUser.assignedCabangIds().firstOrNull() ?: DEFAULT_CABANG_ID
        UserRole.OWNER -> _selectedCabangId.value.takeIf { it in status.currentUser.assignedCabangIds() }
            ?: status.currentUser.assignedCabangIds().firstOrNull()
            ?: DEFAULT_CABANG_ID
        UserRole.CEO -> _selectedCabangId.value.ifBlank { DEFAULT_CABANG_ID }
    }

    fun invalidateFullHistoryCache() {
        olderHistoryRefreshPending = true
        olderHistoryFetchedForKey = false
    }

    /**
     * Memastikan seluruh transaksi di luar batas 180 terbaru dimuat ke cache memori
     * khusus CEO/Owner sehingga Total Uang dan Per Dompet selalu akurat lintas hari.
     */
    fun ensureFullHistoryLoaded(recentTransactions: List<WarungTransaction>) {
        val status = accessStatus.value as? AccessStatus.Authorized ?: return
        if (status.role == UserRole.STAF) {
            if (loadedOlderCabangKey.isNotEmpty() || olderLedgerById.isNotEmpty()) {
                loadedOlderCabangKey = ""
                olderHistoryFetchedForKey = false
                olderHistoryRefreshPending = false
                olderLedgerById.clear()
                _olderTransactionsState.value = emptyList()
            }
            return
        }
        val queryCabang = resolveActiveTxQueryCabang(status)
        val key = "${status.role.value}|$queryCabang"
        if (key != loadedOlderCabangKey) {
            loadedOlderCabangKey = key
            olderHistoryFetchedForKey = false
            olderHistoryRefreshPending = false
            olderLedgerById.clear()
            _olderTransactionsState.value = emptyList()
        }

        // Simpan seluruh transaksi terbaru ke ledger tanpa foto agar yang tergeser keluar dari batas 180 tetap terjaga
        var ledgerChanged = false
        for (tx in recentTransactions) {
            if (tx.id.isBlank()) continue
            val compact = if (tx.receiptPhotoBase64.isNotEmpty()) tx.copy(receiptPhotoBase64 = "") else tx
            val prev = olderLedgerById[tx.id]
            if (prev != compact) {
                olderLedgerById[tx.id] = compact
                ledgerChanged = true
            }
        }
        if (ledgerChanged) {
            _olderTransactionsState.value = olderLedgerById.values.toList()
        }

        val hitWindowCap = recentTransactions.size >= WarungRepository.DEFAULT_RECENT_TX_LIMIT
        if (!hitWindowCap && !olderHistoryRefreshPending) return
        if (olderHistoryFetchedForKey && !olderHistoryRefreshPending) return
        if (olderHistoryLoadInFlight) return

        val oldestMillis = recentTransactions
            .map { it.transactionAtMillis }
            .filter { it > 0L }
            .minOrNull() ?: return

        olderHistoryLoadInFlight = true
        olderHistoryRefreshPending = false
        val requestedKey = key
        viewModelScope.launch {
            val result = repository.fetchTransactionsOlderThan(
                role = status.role,
                cabangId = queryCabang,
                beforeOrAtMillis = oldestMillis
            )
            olderHistoryLoadInFlight = false
            if (requestedKey != loadedOlderCabangKey) return@launch
            result.onSuccess { olderItems ->
                olderHistoryFetchedForKey = true
                for (tx in olderItems) {
                    if (tx.id.isNotBlank() && tx.id !in olderLedgerById) {
                        olderLedgerById[tx.id] = tx
                    }
                }
                _olderTransactionsState.value = olderLedgerById.values.toList()
            }.onFailure {
                olderHistoryFetchedForKey = false
            }
        }
    }

    /** Ringkasan harian 30 hari terakhir (maks 60 dok kecil) untuk geser hari Beranda. */
    val recentDailySummariesState: StateFlow<Map<String, com.example.model.DailySummaryRecord>> = combine(
        accessStatus,
        _selectedCabangId,
        _todayDateKey
    ) { status, cabangId, todayKey -> Triple(status, cabangId, todayKey) }
        .flatMapLatest { (status, cabangId, todayKey) ->
            if (status is AccessStatus.Authorized && status.role != UserRole.STAF) {
                val startKey = Formatters.shiftDateKey(todayKey, -30)
                repository.observeRecentDailySummaries(status.role, cabangId.ifBlank { DEFAULT_CABANG_ID }, startKey)
                    .catch { emit(emptyMap()) }
            } else {
                flowOf(emptyMap())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    /** Ringkasan bulanan O(1) dari `ringkasan_bulanan` untuk laporan. */
    val selectedMonthlySummaryState: StateFlow<com.example.model.MonthlySummaryRecord?> = combine(
        accessStatus,
        _selectedCabangId,
        _selectedMonthYear
    ) { status, cabangId, (year, monthZero) -> Triple(status, cabangId, "%04d-%02d".format(year, monthZero + 1)) }
        .flatMapLatest { (status, cabangId, monthKey) ->
            if (status is AccessStatus.Authorized && status.role != UserRole.STAF) {
                repository.observeMonthlySummary(status.role, cabangId.ifBlank { DEFAULT_CABANG_ID }, monthKey)
                    .catch { emit(null) }
            } else {
                flowOf(null)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val categoriesState: StateFlow<List<WarungCategory>> = accessStatus
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                repository.observeCategories()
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

    val platformsState: StateFlow<List<MakolPlatform>> = accessStatus
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                repository.observePlatforms()
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat platform Makol", error)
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

    val cashClosingsState: StateFlow<List<CashClosingRecord>> = combine(
        accessStatus,
        _selectedCabangId,
        _todayDateKey
    ) { status, cabangId, todayKey -> Triple(status, cabangId, todayKey) }
        .flatMapLatest { (status, cabangId, todayKey) ->
            if (status is AccessStatus.Authorized) {
                val queryCabang = if (status.role == UserRole.STAF) {
                    status.currentUser.assignedCabangIds().firstOrNull() ?: DEFAULT_CABANG_ID
                } else cabangId.ifBlank { DEFAULT_CABANG_ID }
                repository.observeCashClosings(status.role, todayKey, queryCabang)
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

    val debtsState: StateFlow<List<DebtRecord>> = combine(
        accessStatus,
        _selectedCabangId
    ) { status, cabangId -> status to cabangId }
        .flatMapLatest { (status, cabangId) ->
            if (status is AccessStatus.Authorized && status.role.canManageDebtsAndTransfers) {
                repository.observeDebts(cabangId.ifBlank { DEFAULT_CABANG_ID })
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat kasbon", error)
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

    val interBranchTransfersState: StateFlow<List<InterBranchTransfer>> = combine(
        accessStatus,
        _selectedCabangId
    ) { status, cabangId -> status to cabangId }
        .flatMapLatest { (status, cabangId) ->
            if (status is AccessStatus.Authorized && (status.role == UserRole.CEO || status.role == UserRole.OWNER)) {
                repository.observeInterBranchTransfers(status.role, cabangId.ifBlank { DEFAULT_CABANG_ID })
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat transfer antar cabang", error)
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

    val usersState: StateFlow<List<WarungUser>> = accessStatus
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized && status.role.canManageUsers) {
                repository.observeAllUsers()
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat daftar akun", error)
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

    val activityLogsState: StateFlow<List<ActivityLogEntry>> = combine(
        accessStatus,
        _selectedCabangId
    ) { status, cabangId -> status to cabangId }
        .flatMapLatest { (status, cabangId) ->
            if (status is AccessStatus.Authorized && status.role.canViewActivityLogs) {
                repository.observeActivityLogs(cabangId.ifBlank { ALL_CABANG_ID })
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat log aktivitas", error)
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

    val notificationPrefsState: StateFlow<NotificationPreferences> = combine(
        accessStatus,
        _selectedCabangId,
        selectedCabangLabel
    ) { status, cabangId, cabangName -> Triple(status, cabangId, cabangName) }
        .flatMapLatest { (status, cabangId, cabangName) ->
            if (status is AccessStatus.Authorized) {
                repository.observeNotificationPrefs()
                    .onEach { notifPrefs ->
                        NotificationHelper.syncPreferences(
                            context = applicationContext,
                            role = status.role,
                            email = normalizedEmail,
                            prefs = notifPrefs,
                            cabangId = cabangId,
                            cabangName = cabangName
                        )
                    }
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat preferensi notifikasi", error)
                        emit(NotificationPreferences(id = normalizedEmail, email = normalizedEmail))
                    }
            } else {
                flowOf(NotificationPreferences(id = normalizedEmail, email = normalizedEmail))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = NotificationPreferences(id = normalizedEmail, email = normalizedEmail)
        )

    private val rawNotificationsFlow = combine(
        accessStatus,
        _selectedCabangId
    ) { status, cabangId -> status to cabangId }
        .flatMapLatest { (status, cabangId) ->
            if (status is AccessStatus.Authorized) {
                val notifScope = when (status.role) {
                    UserRole.CEO -> ALL_CABANG_ID
                    else -> cabangId.takeIf { it != ALL_CABANG_ID } ?: status.currentUser.assignedCabangIds().firstOrNull() ?: DEFAULT_CABANG_ID
                }
                repository.observeNotifications(status.role, notifScope)
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat notifikasi", error)
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }
        }

    val notificationsState: StateFlow<List<WarungNotification>> = combine(
        rawNotificationsFlow,
        notificationPrefsState,
        accessStatus,
        _staffModeActive,
        _notificationBranchFilter
    ) { notifications, notifPrefs, status, staffMode, branchFilter ->
        val authStatus = status as? AccessStatus.Authorized
        if (authStatus == null) {
            emptyList()
        } else {
            val roleScoped = if (authStatus.role == UserRole.STAF || staffMode) {
                notifications.filter { it.kindEnum == NotificationKind.SCHEDULED_ORDER_REMINDER }
            } else {
                notifications
            }
            val branchFiltered = if (authStatus.role == UserRole.CEO && !staffMode && branchFilter != ALL_CABANG_ID) {
                roleScoped.filter { it.effectiveCabangId == branchFilter }
            } else {
                roleScoped
            }
            val filtered = branchFiltered.filter { notifPrefs.isEnabledFor(it.kindEnum) }
            NotificationHelper.dispatchIncomingAlerts(
                context = applicationContext,
                role = authStatus.role,
                currentUserEmail = normalizedEmail,
                staffModeActive = staffMode,
                notifications = roleScoped,
                prefs = notifPrefs
            )
            filtered
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val unreadNotificationCount: StateFlow<Int> = notificationsState
        .map { list -> list.count { !it.isReadBy(normalizedEmail) } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0
        )

    val qrisSetting: StateFlow<WarungRepository.QrisSettingData?> = combine(
        accessStatus,
        _selectedCabangId
    ) { status, cabangId -> status to cabangId }
        .flatMapLatest { (status, cabangId) ->
            if (status is AccessStatus.Authorized) {
                val targetCabang = if (cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId.ifBlank { DEFAULT_CABANG_ID }
                repository.observeQrisSetting(targetCabang)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Gagal memuat pengaturan QRIS", firestoreError ?: error)
                        emit(null)
                    }
            } else {
                flowOf(null)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val qrisImageBase64: StateFlow<String?> = qrisSetting
        .map { it?.imageBase64?.takeIf { b -> b.isNotBlank() } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    private val drawerReminderPrefs by lazy {
        applicationContext.getSharedPreferences("warung_drawer_reminder", Context.MODE_PRIVATE)
    }

    private val _dailyModalReminderDismissedKeys = MutableStateFlow(
        drawerReminderPrefs.getStringSet("dismissed_keys", emptySet())?.toSet() ?: emptySet()
    )

    private fun markDailyModalReminderDismissed(cabangId: String, dateKey: String) {
        val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
            .let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
        val key = "${safeCabang}_${dateKey}"
        val updated = _dailyModalReminderDismissedKeys.value + key
        _dailyModalReminderDismissedKeys.value = updated
        // Keep only recent keys to avoid unbounded prefs growth
        val trimmed = if (updated.size > 30) updated.sortedDescending().take(30).toSet() else updated
        drawerReminderPrefs.edit().putStringSet("dismissed_keys", trimmed).apply()
    }

    private val legacyDrawerFloatAmount: StateFlow<Long> = combine(
        accessStatus,
        _selectedCabangId
    ) { status, cabangId -> status to cabangId }
        .flatMapLatest { (status, cabangId) ->
            if (status is AccessStatus.Authorized) {
                val targetCabang = if (cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId.ifBlank { DEFAULT_CABANG_ID }
                repository.observeDrawerFloat(targetCabang)
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat modal laci awal lama", error)
                        emit(0L)
                    }
            } else {
                flowOf(0L)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0L
        )

    private val _dailyDrawerModalsLoadedForBranch = MutableStateFlow<String?>(null)

    val dailyDrawerModals: StateFlow<List<DailyDrawerModal>> = combine(
        accessStatus,
        _selectedCabangId
    ) { status, cabangId -> status to cabangId }
        .flatMapLatest { (status, cabangId) ->
            if (status is AccessStatus.Authorized) {
                val targetCabang = if (cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId.ifBlank { DEFAULT_CABANG_ID }
                repository.observeDailyDrawerModals(targetCabang)
                    .onEach { _dailyDrawerModalsLoadedForBranch.value = targetCabang }
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat modal laci harian", error)
                        _dailyDrawerModalsLoadedForBranch.value = targetCabang
                        emit(emptyList())
                    }
            } else {
                _dailyDrawerModalsLoadedForBranch.value = null
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val todayResolvedDrawerModal: StateFlow<ResolvedDailyDrawerModal> = combine(
        dailyDrawerModals,
        _selectedCabangId,
        _todayDateKey,
        legacyDrawerFloatAmount
    ) { modals, cabangId, todayKey, legacyAmount ->
        val safeCabang = if (cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId.ifBlank { DEFAULT_CABANG_ID }
        DailyDrawerModal.resolveForDate(
            records = modals,
            cabangId = safeCabang,
            targetDateKey = todayKey,
            legacyFallbackAmount = legacyAmount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ResolvedDailyDrawerModal(
            dateKey = Formatters.todayDateKey(),
            amount = 0L,
            isExplicitForDate = false
        )
    )

    val shouldShowDailyModalReminder: StateFlow<Boolean> = combine(
        accessStatus,
        todayResolvedDrawerModal,
        _selectedCabangId,
        _dailyModalReminderDismissedKeys,
        _dailyDrawerModalsLoadedForBranch
    ) { status, resolved, cabangId, dismissedKeys, loadedBranch ->
        if (status !is AccessStatus.Authorized) return@combine false
        val safeCabang = if (cabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else cabangId.ifBlank { DEFAULT_CABANG_ID }
        if (loadedBranch != safeCabang) return@combine false
        val key = "${safeCabang}_${resolved.dateKey}"
        !resolved.isExplicitForDate && resolved.amount > 0L && key !in dismissedKeys
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = false
    )

    val drawerInitialAmount: StateFlow<Long> = todayResolvedDrawerModal
        .map { it.amount }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0L
        )

    val drawerInitialByCabang: StateFlow<Map<String, Long>> = combine(
        accessStatus,
        cabangListState
    ) { status, branches -> status to branches }
        .flatMapLatest { (status, branches) ->
            if (status is AccessStatus.Authorized && status.role == UserRole.CEO && branches.isNotEmpty()) {
                val branchFlows = branches.map { cabang ->
                    val branchId = cabang.effectiveId
                    repository.observeDrawerFloat(branchId)
                        .catch { emit(0L) }
                        .map { amount -> branchId to amount }
                }
                combine(branchFlows) { pairs -> pairs.toMap() }
            } else {
                flowOf(emptyMap())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    val drawerMovements: StateFlow<List<DrawerMovement>> = combine(
        accessStatus,
        _selectedCabangId,
        _todayDateKey
    ) { status, cabangId, todayKey -> Triple(status, cabangId, todayKey) }
        .flatMapLatest { (status, cabangId, todayKey) ->
            if (status is AccessStatus.Authorized) {
                val targetCabang = if (status.role == UserRole.STAF) {
                    status.currentUser.assignedCabangIds().firstOrNull() ?: DEFAULT_CABANG_ID
                } else cabangId.ifBlank { DEFAULT_CABANG_ID }
                repository.observeDrawerMovements(status.role, todayKey, targetCabang)
                    .catch { error ->
                        Log.w(TAG, "Gagal memuat mutasi uang laci", error)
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

    init {
        viewModelScope.launch {
            debtsState.collect { debts ->
                val role = (accessStatus.value as? AccessStatus.Authorized)?.role ?: return@collect
                if (role == UserRole.CEO || role == UserRole.OWNER) {
                    val todayKey = Formatters.todayDateKey()
                    val dueSig = debts
                        .filter { !it.settled && it.dueDateKey.isNotBlank() && it.dueDateKey <= todayKey }
                        .joinToString("|") { "${it.id}:${it.dueDateKey}:$todayKey" }
                    if (dueSig.isNotBlank() && dueSig != lastSyncedDebtSignature) {
                        lastSyncedDebtSignature = dueSig
                        repository.syncDueDebtNotifications(debts, role)
                    }
                }
            }
        }
    }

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

    private fun currentRole(): UserRole {
        return (accessStatus.value as? AccessStatus.Authorized)?.role
            ?: if (isFirstCeo) UserRole.CEO else UserRole.STAF
    }

    fun toggleDarkMode(enabled: Boolean) {
        _darkMode.value = enabled
        prefs.edit().putBoolean("dark_mode", enabled).apply()
    }

    fun toggleBalancesVisible() {
        if (_balancesVisible.value) {
            hideBalancesNow()
        } else {
            _balancesVisible.value = true
            autoHideJob?.cancel()
            autoHideJob = viewModelScope.launch {
                for (sec in 10 downTo 1) {
                    _balanceCountdownSeconds.value = sec
                    delay(1000L)
                }
                _balancesVisible.value = false
                _balanceCountdownSeconds.value = 0
            }
        }
    }

    fun hideBalancesNow() {
        autoHideJob?.cancel()
        autoHideJob = null
        _balancesVisible.value = false
        _balanceCountdownSeconds.value = 0
    }

    fun retryAccessCheck() {
        viewModelScope.launch {
            if (isFirstCeo) {
                repository.ensureFirstCeoUserIfNeeded()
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

    fun toggleOrderSuccessMusic(enabled: Boolean) {
        _orderSuccessMusicEnabled.value = enabled
        OrderSuccessSoundPlayer.setEnabled(applicationContext, enabled)
    }

    fun selectCabang(cabangId: String) {
        val auth = accessStatus.value as? AccessStatus.Authorized ?: return
        when (auth.role) {
            UserRole.STAF -> return
            UserRole.OWNER -> {
                if (cabangId !in auth.currentUser.assignedCabangIds()) return
            }
            UserRole.CEO -> {
                // CEO bebas memilih cabang mana saja atau SEMUA_CABANG
            }
        }
        if (_selectedCabangId.value != cabangId) {
            _selectedCabangId.value = cabangId
            prefs.edit().putString("selected_cabang_$normalizedEmail", cabangId).apply()
            // Saldo wajib kembali tersembunyi setiap berpindah cabang
            hideBalancesNow()
        }
    }

    fun setNotificationBranchFilter(cabangId: String) {
        _notificationBranchFilter.value = cabangId.ifBlank { ALL_CABANG_ID }
    }

    fun saveCabang(
        existingId: String?,
        nama: String,
        alamat: String,
        telepon: String,
        kepalaStruk: String,
        aktif: Boolean,
        onSaved: () -> Unit = {}
    ) {
        val role = currentRole()
        if (role != UserRole.CEO) {
            _actionMessage.value = "Hanya CEO yang dapat mengelola cabang."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveCabang(
                existingId = existingId,
                nama = nama,
                alamat = alamat,
                telepon = telepon,
                kepalaStruk = kepalaStruk,
                aktif = aktif,
                actorRole = role
            )
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = if (existingId.isNullOrBlank()) {
                    "Cabang \"${it.nama}\" ditambahkan"
                } else {
                    "Cabang \"${it.nama}\" diperbarui"
                }
                onSaved()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menyimpan cabang"
            }
        }
    }

    fun deleteCabang(cabang: Cabang, onDeleted: () -> Unit = {}) {
        val role = currentRole()
        if (role != UserRole.CEO) {
            _actionMessage.value = "Hanya CEO yang dapat menghapus cabang."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.deleteCabangIfEmpty(cabang, role)
            _isSaving.value = false
            res.onSuccess {
                if (_selectedCabangId.value == cabang.id) {
                    selectCabang(DEFAULT_CABANG_ID)
                }
                _actionMessage.value = "Cabang \"${cabang.nama}\" dihapus"
                onDeleted()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus cabang"
            }
        }
    }

    fun recordInterBranchTransfer(
        fromCabang: Cabang,
        toCabang: Cabang,
        fromWallet: PaymentMethod,
        toWallet: PaymentMethod,
        itemKind: TransferItemKind,
        amount: Long,
        reason: String,
        dateKey: String,
        onSuccess: () -> Unit = {}
    ) {
        val role = currentRole()
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            _actionMessage.value = "Hanya CEO atau Owner yang dapat mencatat transfer antar cabang."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.createInterBranchTransfer(
                fromCabang = fromCabang,
                toCabang = toCabang,
                fromWallet = fromWallet,
                toWallet = toWallet,
                itemKind = itemKind,
                amount = amount,
                reason = reason,
                dateKey = dateKey,
                actorRole = role
            )
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = "Transfer antar cabang dicatat (${fromCabang.nama} → ${toCabang.nama})"
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal mencatat transfer antar cabang"
            }
        }
    }

    fun settleInterBranchTransfer(transfer: InterBranchTransfer) {
        val role = currentRole()
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            _actionMessage.value = "Hanya CEO atau Owner yang dapat melunasi pinjaman antar cabang."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.settleInterBranchTransfer(transfer, role)
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = "Pinjaman antar cabang lunas & saldo kedua cabang diperbarui"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal melunasi transfer antar cabang"
            }
        }
    }

    fun saveQrisSetting(image: CompressedImageResult?, qrisPayload: String) {
        val role = currentRole()
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            _actionMessage.value = "Hanya CEO atau Owner yang dapat mengubah QRIS."
            return
        }
        val cleanPayload = QrisDynamicHelper.sanitizePayload(qrisPayload)
        if (cleanPayload.isNotBlank() && !QrisDynamicHelper.isValidQrisPayload(cleanPayload)) {
            _actionMessage.value = "Kode QRIS tidak valid. Pastikan diawali 000201 dan lengkap."
            return
        }
        val targetCabangId = effectiveWriteCabangId()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveQrisSetting(image, cleanPayload, role, targetCabangId)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = if (cleanPayload.isNotBlank()) {
                    val meta = QrisDynamicHelper.extractMetadata(cleanPayload)
                    val label = if (meta.merchantName.isNotBlank()) meta.merchantName else meta.acquirerLabel
                    "QRIS Dinamis ${effectiveWriteCabangName()} tersimpan ($label)."
                } else {
                    "Gambar QRIS ${effectiveWriteCabangName()} berhasil disimpan."
                }
            }.onFailure { err ->
                _actionMessage.value = "Gagal menyimpan QRIS: ${err.message ?: "periksa koneksi/izin"}"
            }
        }
    }

    fun saveQrisImage(image: CompressedImageResult) {
        saveQrisSetting(image = image, qrisPayload = qrisSetting.value?.qrisPayload.orEmpty())
    }

    fun saveQrisPayloadOnly(qrisPayload: String) {
        val role = currentRole()
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            _actionMessage.value = "Hanya CEO atau Owner yang dapat mengubah QRIS."
            return
        }
        val cleanPayload = QrisDynamicHelper.sanitizePayload(qrisPayload)
        if (!QrisDynamicHelper.isValidQrisPayload(cleanPayload)) {
            _actionMessage.value = "Kode QRIS tidak valid. Pastikan diawali 000201 dan lengkap."
            return
        }
        val targetCabangId = effectiveWriteCabangId()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveQrisPayloadOnly(cleanPayload, role, targetCabangId)
            _isSaving.value = false
            result.onSuccess {
                val meta = QrisDynamicHelper.extractMetadata(cleanPayload)
                val label = if (meta.merchantName.isNotBlank()) meta.merchantName else meta.acquirerLabel
                _actionMessage.value = "QRIS Dinamis ${effectiveWriteCabangName()} tersimpan ($label)."
            }.onFailure { err ->
                _actionMessage.value = "Gagal menyimpan kode QRIS: ${err.message ?: "periksa koneksi/izin"}"
            }
        }
    }

    fun deleteQrisImage() {
        val role = currentRole()
        if (role != UserRole.CEO && role != UserRole.OWNER) return
        val targetCabangId = effectiveWriteCabangId()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteQrisImage(role, targetCabangId)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Gambar QRIS ${effectiveWriteCabangName()} dihapus."
            }.onFailure { err ->
                _actionMessage.value = "Gagal menghapus QRIS: ${err.message ?: "coba lagi"}"
            }
        }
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

    fun setHistoryDateFilter(dateKey: String?) {
        _historyDateFilter.value = dateKey?.takeIf { it.isNotBlank() }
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

    fun setReportDateRange(startDateKey: String, endDateKey: String): String? {
        val check = ReportDateRangeHelper.validate(startDateKey, endDateKey)
        if (!check.isValid) {
            _reportRangeError.value = check.errorMessage
            return check.errorMessage
        }
        _reportRangeError.value = null
        _reportRangeStart.value = startDateKey
        _reportRangeEnd.value = endDateKey
        prefs.edit()
            .putString("report_range_start_$normalizedEmail", startDateKey)
            .putString("report_range_end_$normalizedEmail", endDateKey)
            .apply()
        return null
    }

    fun applyReportDateRangePreset(preset: DateRangePreset) {
        val (start, end) = ReportDateRangeHelper.presetRange(preset, _todayDateKey.value)
        setReportDateRange(start, end)
    }

    fun clearReportRangeError() {
        _reportRangeError.value = null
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

    fun visiblePlatforms(platforms: List<MakolPlatform>): List<String> {
        val matching = platforms.filter { !it.hidden && it.name.isNotBlank() }.map { it.name }.distinct()
        return matching.ifEmpty { WarungCategories.defaultPlatforms }
    }

    fun addPlatform(name: String, onAdded: (String) -> Unit = {}) {
        val cleaned = name.trim().take(40)
        if (cleaned.isBlank()) {
            _actionMessage.value = "Nama platform tidak boleh kosong."
            return
        }
        if (platformsState.value.any { it.name.equals(cleaned, ignoreCase = true) }) {
            _actionMessage.value = "Platform \"$cleaned\" sudah ada."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addPlatform(cleaned, currentRole())
            _isSaving.value = false
            result.onSuccess { created ->
                _actionMessage.value = "Platform \"$created\" ditambahkan"
                onAdded(created)
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menambahkan platform"
            }
        }
    }

    fun updatePlatform(platformId: String, newName: String, hidden: Boolean) {
        val cleaned = newName.trim().take(40)
        if (cleaned.isBlank()) {
            _actionMessage.value = "Nama platform tidak boleh kosong."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updatePlatform(platformId, cleaned, hidden, currentRole())
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Platform diperbarui"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal memperbarui platform"
            }
        }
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
        if (categoriesState.value.any { it.transactionType == type && it.name.equals(cleaned, ignoreCase = true) }) {
            _actionMessage.value = "Kategori \"$cleaned\" sudah ada."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addCategory(cleaned, type, currentRole())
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
            val result = repository.updateCategory(categoryId, cleaned, hidden, currentRole())
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Kategori diperbarui"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal memperbarui kategori"
            }
        }
    }

    suspend fun uploadLampiran(
        image: CompressedImageResult,
        parentKind: String,
        category: String,
        dateKey: String
    ): Result<String> {
        val role = currentRole()
        val effectiveDateKey = if (role == UserRole.STAF) Formatters.todayDateKey() else dateKey
        return repository.uploadLampiran(
            image = image,
            parentKind = parentKind,
            category = category,
            dateKey = effectiveDateKey,
            actorRole = role,
            cabangId = effectiveWriteCabangId()
        )
    }

    suspend fun fetchLampiranById(lampiranId: String): Result<WarungAttachment> {
        return repository.fetchLampiranById(lampiranId, currentRole())
    }

    suspend fun deleteAttachmentFromTransaction(
        tx: WarungTransaction,
        lampiranId: String?,
        removeLegacyReceipt: Boolean
    ): Result<Unit> {
        val res = repository.unlinkLampiranFromTransaction(
            transactionId = tx.id,
            lampiranId = lampiranId,
            removeLegacyReceipt = removeLegacyReceipt,
            actorRole = currentRole()
        )
        res.onSuccess {
            _actionMessage.value = "Bukti lampiran dihapus"
        }.onFailure { err ->
            _actionMessage.value = err.message ?: "Gagal menghapus lampiran"
        }
        return res
    }

    suspend fun deleteAttachmentFromOrder(
        order: SalesOrder,
        lampiranIdToDelete: String
    ): Result<Unit> {
        val remaining = order.parseLampiranIds().filter { it != lampiranIdToDelete }
        val res = repository.unlinkLampiranFromOrder(
            orderId = order.id,
            remainingLampiranIds = remaining,
            lampiranIdToDelete = lampiranIdToDelete,
            actorRole = currentRole()
        )
        res.onSuccess {
            _actionMessage.value = "Bukti lampiran dihapus"
        }.onFailure { err ->
            _actionMessage.value = err.message ?: "Gagal menghapus lampiran"
        }
        return res
    }

    fun saveTransaction(
        existingId: String?,
        type: TransactionType,
        netAmount: Long,
        grossAmount: Long,
        platformFee: Long,
        platformName: String,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        category: String,
        paymentMethod: PaymentMethod,
        note: String,
        receiptPhotoBase64: String,
        lampiranIds: List<String> = emptyList(),
        dateKey: String,
        viaStaffMode: Boolean = false,
        onSuccess: (WarungTransaction?) -> Unit
    ) {
        val role = currentRole()
        val effectiveDateKey = if (role == UserRole.STAF || viaStaffMode) Formatters.todayDateKey() else dateKey
        viewModelScope.launch {
            _isSaving.value = true
            val transactionMillis = Formatters.millisFromDateKey(effectiveDateKey)
            if (existingId.isNullOrBlank()) {
                val result = repository.addTransaction(
                    type = type,
                    entryKind = EntryKind.OPERASIONAL,
                    amount = netAmount,
                    grossAmount = grossAmount,
                    platformFee = platformFee,
                    platformName = platformName,
                    feeInputMode = feeInputMode,
                    feeInputValue = feeInputValue,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
                    receiptPhotoBase64 = receiptPhotoBase64,
                    lampiranIds = lampiranIds,
                    dateKey = effectiveDateKey,
                    transactionAtMillis = transactionMillis,
                    actorRole = role,
                    viaStaffMode = viaStaffMode,
                    cabangId = effectiveWriteCabangId(),
                    cabangName = effectiveWriteCabangName()
                )
                _isSaving.value = false
                result.onSuccess { savedTx ->
                    _actionMessage.value = if (role == UserRole.STAF || viaStaffMode) "Tersimpan" else "${type.label} berhasil disimpan"
                    val webhookUrl = ThemeSettingsManager.getCachedWebhookUrl(applicationContext)
                    if (webhookUrl.isNotBlank()) {
                        viewModelScope.launch(Dispatchers.IO) {
                            SpreadsheetWebhookHelper.postTransactionBestEffort(
                                webhookUrl = webhookUrl,
                                cabangId = savedTx.effectiveCabangId,
                                cabangName = effectiveWriteCabangName(),
                                txId = savedTx.id,
                                type = savedTx.type,
                                category = savedTx.category,
                                paymentMethod = savedTx.paymentMethod,
                                amount = savedTx.amount,
                                note = savedTx.note,
                                dateKey = savedTx.dateKey,
                                actorName = currentUserName.ifBlank { currentUserEmail },
                                actorRole = role.label
                            )
                        }
                    }
                    onSuccess(savedTx)
                }.onFailure { err ->
                    _actionMessage.value = err.message ?: "Gagal menyimpan transaksi"
                }
            } else {
                val result = repository.updateTransaction(
                    transactionId = existingId,
                    type = type,
                    amount = netAmount,
                    grossAmount = grossAmount,
                    platformFee = platformFee,
                    platformName = platformName,
                    feeInputMode = feeInputMode,
                    feeInputValue = feeInputValue,
                    category = category,
                    paymentMethod = paymentMethod,
                    note = note,
                    receiptPhotoBase64 = receiptPhotoBase64,
                    lampiranIds = lampiranIds,
                    dateKey = effectiveDateKey,
                    transactionAtMillis = transactionMillis,
                    actorRole = role,
                    cabangId = effectiveWriteCabangId(),
                    cabangName = effectiveWriteCabangName()
                )
                _isSaving.value = false
                result.onSuccess {
                    invalidateFullHistoryCache()
                    olderLedgerById[existingId]?.let { prev ->
                        olderLedgerById[existingId] = prev.copy(
                            type = type.value,
                            amount = netAmount,
                            grossAmount = grossAmount.coerceAtLeast(netAmount),
                            platformFee = platformFee.coerceAtLeast(0L),
                            platformName = platformName.trim().take(40),
                            feeInputMode = feeInputMode.value,
                            feeInputValue = feeInputValue.coerceAtLeast(0L),
                            category = category.trim().take(40),
                            paymentMethod = paymentMethod.label,
                            note = note.trim().take(200),
                            dateKey = effectiveDateKey,
                            transactionAtMillis = transactionMillis
                        )
                        _olderTransactionsState.value = olderLedgerById.values.toList()
                    }
                    _actionMessage.value = "Transaksi berhasil diperbarui"
                    onSuccess(null)
                }.onFailure { err ->
                    _actionMessage.value = err.message ?: "Gagal memperbarui transaksi"
                }
            }
        }
    }

    fun softDeleteTransaction(tx: WarungTransaction) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.softDeleteTransaction(
                transactionId = tx.id,
                summary = "${tx.category} ${Formatters.formatRupiah(tx.amount)}",
                category = tx.category,
                amount = tx.amount,
                paymentMethod = tx.paymentMethod,
                actorRole = currentRole(),
                cabangId = tx.effectiveCabangId,
                cabangName = cabangListState.value.firstOrNull { it.id == tx.effectiveCabangId }?.nama.orEmpty()
            )
            _isSaving.value = false
            result.onSuccess {
                olderLedgerById[tx.id]?.let { prev ->
                    olderLedgerById[tx.id] = prev.copy(deletedAtMillis = System.currentTimeMillis())
                    _olderTransactionsState.value = olderLedgerById.values.toList()
                }
                _actionMessage.value = "Dipindahkan ke Terhapus (bisa dipulihkan)"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus transaksi"
            }
        }
    }

    fun restoreTransaction(tx: WarungTransaction) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.restoreTransaction(
                transactionId = tx.id,
                summary = "${tx.category} ${Formatters.formatRupiah(tx.amount)}",
                category = tx.category,
                amount = tx.amount,
                paymentMethod = tx.paymentMethod,
                actorRole = currentRole(),
                cabangId = tx.effectiveCabangId,
                cabangName = cabangListState.value.firstOrNull { it.id == tx.effectiveCabangId }?.nama.orEmpty()
            )
            _isSaving.value = false
            result.onSuccess {
                olderLedgerById[tx.id]?.let { prev ->
                    olderLedgerById[tx.id] = prev.copy(deletedAtMillis = 0L)
                    _olderTransactionsState.value = olderLedgerById.values.toList()
                }
                _actionMessage.value = "Transaksi berhasil dipulihkan"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal memulihkan transaksi"
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead() {
        val unreadIds = notificationsState.value
            .filter { !it.isReadBy(normalizedEmail) }
            .map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(unreadIds)
                .onSuccess { _actionMessage.value = "Semua notifikasi ditandai dibaca" }
        }
    }

    fun updateNotificationPrefs(updated: NotificationPreferences) {
        val role = currentRole()
        val sanitized = if (role == UserRole.STAF) {
            updated.copy(
                enableNewTx = false,
                enableEditDeleteTx = false,
                enableDebtDue = false,
                enableCashClosingDiff = false,
                showNominalInNotification = false
            )
        } else updated
        NotificationHelper.syncPreferences(
            context = applicationContext,
            role = role,
            email = normalizedEmail,
            prefs = sanitized,
            cabangId = _selectedCabangId.value,
            cabangName = selectedCabangLabel.value
        )
        viewModelScope.launch {
            repository.saveNotificationPrefs(sanitized)
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Gagal menyimpan pengaturan notifikasi"
                }
        }
    }

    fun deleteTransactionPermanently(tx: WarungTransaction) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteTransactionPermanently(
                transactionId = tx.id,
                summary = "${tx.category} ${Formatters.formatRupiah(tx.amount)}",
                actorRole = currentRole()
            )
            _isSaving.value = false
            result.onSuccess {
                if (olderLedgerById.remove(tx.id) != null) {
                    _olderTransactionsState.value = olderLedgerById.values.toList()
                }
                _actionMessage.value = "Transaksi dihapus permanen"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus permanen"
            }
        }
    }

    fun setStaffModeActive(active: Boolean) {
        _staffModeActive.value = active
        NotificationHelper.setStaffModeActive(applicationContext, active)
    }

    fun logStaffModeEvent(action: String, detail: String) {
        val role = currentRole()
        viewModelScope.launch {
            repository.logActivity(
                action = action,
                detail = detail,
                actorRole = role
            )
        }
    }

    fun dismissDailyModalReminderForNow() {
        val safeCabang = effectiveWriteCabangId()
        markDailyModalReminderDismissed(safeCabang, _todayDateKey.value)
    }

    fun confirmTodayDrawerModalInherited(viaStaffMode: Boolean = false) {
        val resolved = todayResolvedDrawerModal.value
        val safeCabang = effectiveWriteCabangId()
        markDailyModalReminderDismissed(safeCabang, resolved.dateKey)
        if (resolved.isExplicitForDate || resolved.amount <= 0L) return
        saveDailyDrawerModal(
            dateKey = resolved.dateKey,
            amount = resolved.amount,
            note = "Dikonfirmasi sesuai hari sebelumnya",
            viaStaffMode = viaStaffMode
        )
    }

    fun saveDailyDrawerModal(
        dateKey: String,
        amount: Long,
        note: String = "",
        viaStaffMode: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        val role = currentRole()
        val todayKey = _todayDateKey.value
        val effectiveCabangId = effectiveWriteCabangId()
        val isStaffRestricted = role == UserRole.STAF || viaStaffMode
        if (isStaffRestricted && dateKey != todayKey) {
            _actionMessage.value = "Staf hanya dapat mengisi modal laci hari ini."
            return
        }
        val existingToday = dailyDrawerModals.value.firstOrNull {
            it.effectiveCabangId == effectiveCabangId && it.dateKey == dateKey
        }
        if (isStaffRestricted && existingToday != null) {
            _actionMessage.value = "Modal laci hari ini sudah diisi. Hanya CEO atau Owner yang dapat mengubahnya."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveDailyDrawerModal(
                cabangId = effectiveCabangId,
                dateKey = dateKey,
                amount = amount.coerceAtLeast(0L),
                note = note,
                actorRole = role,
                viaStaffMode = viaStaffMode
            )
            _isSaving.value = false
            result.onSuccess {
                if (dateKey == todayKey) {
                    markDailyModalReminderDismissed(effectiveCabangId, todayKey)
                }
                _actionMessage.value = "Modal laci ${Formatters.formatDateIndonesian(dateKey)} (${effectiveWriteCabangName()}) disimpan: ${Formatters.formatRupiah(amount)}"
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menyimpan modal Uang Laci"
            }
        }
    }

    fun saveDrawerInitialAmount(amount: Long, onSuccess: () -> Unit = {}) {
        saveDailyDrawerModal(
            dateKey = _todayDateKey.value,
            amount = amount,
            note = "",
            viaStaffMode = false,
            onSuccess = onSuccess
        )
    }

    fun addDrawerMovement(
        kind: DrawerMovementKind,
        amount: Long,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        val role = currentRole()
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            _actionMessage.value = "Hanya CEO atau Owner yang dapat mengubah Uang Laci."
            return
        }
        if (amount <= 0L) {
            _actionMessage.value = "Nominal harus lebih dari Rp 0."
            return
        }
        if (reason.trim().isBlank()) {
            _actionMessage.value = "Alasan wajib diisi."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addDrawerMovement(
                kind = kind,
                amount = amount,
                reason = reason,
                dateKey = Formatters.todayDateKey(),
                actorRole = role,
                cabangId = effectiveWriteCabangId()
            )
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "${kind.label} ${Formatters.formatRupiah(amount)} tersimpan"
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menyimpan mutasi Uang Laci"
            }
        }
    }

    fun deleteDrawerMovement(movement: DrawerMovement) {
        val role = currentRole()
        if (role != UserRole.CEO) {
            _actionMessage.value = "Hanya CEO yang dapat menghapus mutasi laci."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteDrawerMovement(
                movementId = movement.id,
                summary = "${movement.kindEnum.label} ${Formatters.formatRupiah(movement.amount)}",
                actorRole = role
            )
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Mutasi laci dihapus"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus mutasi laci"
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
        viaStaffMode: Boolean = false,
        drawerAdjustmentNet: Long = 0L,
        onSaved: (CashClosingRecord) -> Unit = {}
    ) {
        val role = currentRole()
        val effectiveDateKey = if (role == UserRole.STAF || viaStaffMode) Formatters.todayDateKey() else dateKey
        val expectedCash = openingCash + cashInToday - cashOutToday + drawerAdjustmentNet
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveCashClosing(
                dateKey = effectiveDateKey,
                openingCash = openingCash,
                cashInToday = cashInToday,
                cashOutToday = cashOutToday,
                expectedCash = expectedCash,
                actualCash = actualCash,
                note = note,
                actorRole = role,
                viaStaffMode = viaStaffMode,
                drawerInitial = openingCash,
                drawerAdjustmentNet = drawerAdjustmentNet,
                cabangId = effectiveWriteCabangId(),
                cabangName = effectiveWriteCabangName()
            )
            _isSaving.value = false
            result.onSuccess { record ->
                _actionMessage.value = if (role == UserRole.STAF || viaStaffMode) "Tersimpan" else "Riwayat Tutup Kas berhasil disimpan"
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
                actorRole = currentRole(),
                cabangId = effectiveWriteCabangId(),
                cabangName = effectiveWriteCabangName()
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
                actorRole = currentRole()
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

    fun deleteDebtRecord(debt: DebtRecord) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteDebtRecord(
                debtId = debt.id,
                summary = "${debt.debtKind.label} ${debt.personName}",
                actorRole = currentRole()
            )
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
            val isPlatformPayout = from == PaymentMethod.SALDO_PLATFORM
            val defaultLabel = if (isPlatformPayout) {
                "Pencairan Saldo Platform ke ${to.walletTitle}"
            } else {
                "Dari ${from.walletTitle} ke ${to.walletTitle}"
            }
            val combinedNote = defaultLabel + if (note.isNotBlank()) " • $note" else ""
            val result = repository.addTransaction(
                type = TransactionType.PENGELUARAN,
                entryKind = EntryKind.PINDAH_DANA,
                amount = amount,
                category = if (isPlatformPayout) "Cairkan Platform" else "Pindah Dana",
                paymentMethod = from,
                targetPaymentMethod = to,
                note = combinedNote.take(200),
                dateKey = dateKey,
                transactionAtMillis = millis,
                actorRole = currentRole(),
                cabangId = effectiveWriteCabangId(),
                cabangName = effectiveWriteCabangName()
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
                actorRole = currentRole(),
                cabangId = effectiveWriteCabangId(),
                cabangName = effectiveWriteCabangName()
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

    fun addUsersBatch(
        rawEmails: String,
        optionalDisplayName: String,
        role: UserRole,
        cabangIds: List<String> = listOf(DEFAULT_CABANG_ID),
        onResult: (Result<List<String>>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addUsersBatch(
                rawEmails = rawEmails,
                optionalDisplayName = optionalDisplayName,
                role = role,
                actorRole = currentRole(),
                cabangIds = cabangIds
            )
            _isSaving.value = false
            result.onSuccess { added ->
                _actionMessage.value = if (added.size == 1) {
                    "Akun ${added.first()} ditambahkan sebagai ${role.label}"
                } else {
                    "${added.size} akun berhasil ditambahkan sebagai ${role.label}"
                }
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menambahkan akun"
            }
            onResult(result)
        }
    }

    fun saveUserRole(
        email: String,
        displayName: String,
        role: UserRole,
        active: Boolean = true,
        cabangIds: List<String> = listOf(DEFAULT_CABANG_ID)
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveUserRole(
                targetEmail = email,
                displayName = displayName,
                role = role,
                active = active,
                actorRole = currentRole(),
                cabangIds = cabangIds
            )
            _isSaving.value = false
            result.onSuccess {
                if (AccountValidation.normalizeEmail(email) == normalizedEmail && displayName.trim().isNotBlank()) {
                    ActiveUserDisplayName.update(normalizedEmail, displayName.trim())
                }
                _actionMessage.value = "Akun $email berhasil diperbarui"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menyimpan akun & peran"
            }
        }
    }

    fun removeUser(email: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.removeUser(email, currentRole())
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = "Akses $email telah dihapus"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus akun"
            }
        }
    }

    fun logBackupDownload() {
        viewModelScope.launch {
            repository.logActivity(
                action = "CADANGAN_DATA",
                detail = "Mengunduh cadangan lengkap JSON",
                actorRole = currentRole()
            )
        }
    }

    fun logBackupSaved(destination: String, recordCount: Int) {
        viewModelScope.launch {
            repository.logActivity(
                action = "CADANGAN_DATA",
                detail = "Menyimpan cadangan ke $destination ($recordCount data)",
                actorRole = currentRole()
            )
        }
    }

    fun logBackupRestored(recordCount: Int) {
        viewModelScope.launch {
            repository.logActivity(
                action = "PULIHKAN_CADANGAN",
                detail = "Memulihkan $recordCount data dari file cadangan",
                actorRole = currentRole()
            )
        }
    }

    fun computeWalletBalances(transactions: List<WarungTransaction>): WalletBalances =
        calculateWalletBalances(transactions)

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

    fun computeDashboardSummary(
        transactions: List<WarungTransaction>,
        todayKey: String = _todayDateKey.value
    ): DashboardSummary = calculateDashboardSummary(transactions, todayKey)

    fun filterHistory(transactions: List<WarungTransaction>): List<WarungTransaction> {
        val q = _searchQuery.value.trim().lowercase()
        val typeF = _typeFilter.value
        val payF = _paymentFilter.value
        val catF = _categoryFilter.value
        val dateF = _historyDateFilter.value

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
                HistoryTypeFilter.MAKOL ->
                    tx.entryKindEnum == EntryKind.OPERASIONAL && tx.isMakol
                HistoryTypeFilter.NON_LABA ->
                    tx.entryKindEnum != EntryKind.OPERASIONAL
            }
            val matchesPayment = payF == null || tx.paymentMethodEnum == payF || tx.targetPaymentMethodEnum == payF
            val matchesCategory = catF == null || tx.category == catF
            val matchesDate = dateF.isNullOrBlank() || tx.dateKey == dateF
            val matchesQuery = q.isEmpty() ||
                tx.category.lowercase().contains(q) ||
                tx.platformName.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                tx.paymentMethod.lowercase().contains(q) ||
                tx.recorderDisplayName.lowercase().contains(q) ||
                tx.amount.toString().contains(q) ||
                tx.dateKey.contains(q)
            matchesType && matchesPayment && matchesCategory && matchesDate && matchesQuery
        }
    }

    fun filterForReport(transactions: List<WarungTransaction>): List<WarungTransaction> {
        val op = transactions.filter { !it.softDeleted && it.entryKindEnum == EntryKind.OPERASIONAL }
        return when (_reportPeriod.value) {
            ReportPeriod.HARIAN -> op.filter { it.dateKey == _selectedDateKey.value }
            ReportPeriod.BULANAN -> {
                val (y, m) = _selectedMonthYear.value
                op.filter { it.dateKey.startsWith(Formatters.monthPrefix(y, m)) }
            }
            ReportPeriod.TAHUNAN -> op.filter { it.dateKey.startsWith("${_selectedYear.value}-") }
            ReportPeriod.RENTANG -> op.filter {
                ReportDateRangeHelper.matchesDateRange(it.dateKey, _reportRangeStart.value, _reportRangeEnd.value)
            }
        }
    }

    fun buildReportComparison(allTransactions: List<WarungTransaction>): ReportFinancialComparison {
        val (start, end) = ReportDateRangeHelper.resolveEffectiveRange(
            period = _reportPeriod.value,
            selectedDateKey = _selectedDateKey.value,
            selectedMonthYear = _selectedMonthYear.value,
            selectedYear = _selectedYear.value,
            customStart = _reportRangeStart.value,
            customEnd = _reportRangeEnd.value
        )
        return ReportDateRangeHelper.buildComparison(allTransactions, start, end)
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
            ReportPeriod.RENTANG -> {
                ReportDateRangeHelper.buildRangeChartPoints(
                    allTransactions = allTransactions,
                    startDateKey = _reportRangeStart.value,
                    endDateKey = _reportRangeEnd.value
                ).second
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

    fun buildMakolBreakdown(periodTransactions: List<WarungTransaction>): List<MakolPlatformBreakdown> {
        val makolTx = periodTransactions.filter {
            !it.softDeleted &&
                it.entryKindEnum == EntryKind.OPERASIONAL &&
                it.transactionType == TransactionType.PEMASUKAN &&
                it.isMakol
        }
        if (makolTx.isEmpty()) return emptyList()
        return makolTx
            .groupBy { it.platformName.ifBlank { "Lainnya" } }
            .map { (plat, list) ->
                MakolPlatformBreakdown(
                    platformName = plat,
                    count = list.size,
                    grossTotal = list.sumOf { it.effectiveGrossAmount },
                    feeTotal = list.sumOf { it.platformFee },
                    netTotal = list.sumOf { it.amount }
                )
            }
            .sortedByDescending { it.netTotal }
    }

    companion object {
        private const val TAG = "WarungVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
        private const val FCM_ALERTS_TOPIC = "warung_nyanyak_alerts"

        fun calculateUangLaciBalance(
            initialAmount: Long,
            movements: List<DrawerMovement>,
            transactions: List<WarungTransaction>
        ): Long {
            val movementNet = movements.sumOf { it.signedAmount }
            var transferNet = 0L
            transactions.filter { !it.softDeleted }.forEach { tx ->
                if (tx.entryKindEnum == EntryKind.PINDAH_DANA) {
                    if (tx.targetPaymentMethodEnum == PaymentMethod.UANG_LACI) transferNet += tx.amount
                    if (tx.paymentMethodEnum == PaymentMethod.UANG_LACI) transferNet -= tx.amount
                } else if (tx.paymentMethodEnum == PaymentMethod.UANG_LACI) {
                    val sign = if (tx.transactionType == TransactionType.PEMASUKAN) 1L else -1L
                    transferNet += tx.amount * sign
                }
            }
            return initialAmount + movementNet + transferNet
        }

        fun calculateTodayDrawerMovementNet(
            movements: List<DrawerMovement>,
            todayKey: String = Formatters.todayDateKey()
        ): Long = movements
            .filter { it.dateKey == todayKey }
            .sumOf { it.signedAmount }

        fun calculateWalletBalances(transactions: List<WarungTransaction>): WalletBalances {
            var tunai = 0L
            var qris = 0L
            var rekening = 0L
            var saldoPlatform = 0L
            var uangLaci = 0L

            fun applyDelta(method: PaymentMethod, delta: Long) {
                when (method) {
                    PaymentMethod.TUNAI -> tunai += delta
                    PaymentMethod.QRIS -> qris += delta
                    PaymentMethod.TRANSFER -> rekening += delta
                    PaymentMethod.SALDO_PLATFORM -> saldoPlatform += delta
                    PaymentMethod.UANG_LACI -> uangLaci += delta
                }
            }

            transactions.filter { !it.softDeleted }.forEach { tx ->
                if (tx.entryKindEnum == EntryKind.PINDAH_DANA) {
                    val target = tx.targetPaymentMethodEnum
                    if (target != null && target != tx.paymentMethodEnum) {
                        applyDelta(tx.paymentMethodEnum, -tx.amount)
                        applyDelta(target, tx.amount)
                    }
                } else {
                    val sign = if (tx.transactionType == TransactionType.PEMASUKAN) 1L else -1L
                    applyDelta(tx.paymentMethodEnum, tx.amount * sign)
                }
            }
            return WalletBalances(
                tunai = tunai,
                qris = qris,
                rekening = rekening,
                saldoPlatform = saldoPlatform,
                uangLaci = uangLaci
            )
        }

        fun calculateDashboardSummary(
            transactions: List<WarungTransaction>,
            todayKey: String = Formatters.todayDateKey()
        ): DashboardSummary {
            val active = transactions.filter { !it.softDeleted }
            val wallets = calculateWalletBalances(active)
            val todayActive = active.filter { it.dateKey == todayKey }
            val todayWallets = calculateWalletBalances(todayActive)
            val todayOperational = todayActive.filter {
                it.entryKindEnum == EntryKind.OPERASIONAL && it.paymentMethodEnum != PaymentMethod.UANG_LACI
            }

            val todayMasuk = todayOperational
                .filter { it.transactionType == TransactionType.PEMASUKAN }
                .sumOf { it.amount }
            val todayKeluar = todayOperational
                .filter { it.transactionType == TransactionType.PENGELUARAN }
                .sumOf { it.amount }

            return DashboardSummary(
                wallets = wallets,
                todayWallets = todayWallets,
                pemasukanHariIni = todayMasuk,
                pengeluaranHariIni = todayKeluar,
                labaHariIni = todayMasuk - todayKeluar,
                transaksiHariIniCount = todayOperational.size,
                transaksiTerbaru = active.take(6)
            )
        }
    }
}
