package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CardAppearanceRepository
import com.example.data.OperationsRepository
import com.example.model.AppThemeSettings
import com.example.model.CardAppearanceSetting
import com.example.model.CardAppearanceTarget
import com.example.model.CustomerRecord
import com.example.model.DiscountMode
import com.example.model.DiscountPromo
import com.example.model.PaymentMethod
import com.example.model.ReturnRecord
import com.example.model.StockItem
import com.example.model.SupplierRecord
import com.example.model.UserRole
import com.example.model.WarungThemePresets
import com.example.util.CardAppearanceCache
import com.example.util.ThemeSettingsManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class OperationsViewModel(
    private val repository: OperationsRepository,
    private val appContext: Context,
    private val cardAppearanceRepository: CardAppearanceRepository? = null
) : ViewModel() {

    private val _themeSettings = MutableStateFlow(ThemeSettingsManager.loadCached(appContext))
    val themeSettings: StateFlow<AppThemeSettings> = _themeSettings.asStateFlow()

    private val _warungPhotoCard = MutableStateFlow(
        CardAppearanceCache.loadFallback(appContext, CardAppearanceTarget.WARUNG_PHOTO, "cabang_1")
    )
    val warungPhotoCard: StateFlow<CardAppearanceSetting> = _warungPhotoCard.asStateFlow()

    private val _summaryCardTheme = MutableStateFlow(
        CardAppearanceCache.loadFallback(appContext, CardAppearanceTarget.SUMMARY_CARD, "cabang_1")
    )
    val summaryCardTheme: StateFlow<CardAppearanceSetting> = _summaryCardTheme.asStateFlow()

    private val _isSavingCardAppearance = MutableStateFlow(false)
    val isSavingCardAppearance: StateFlow<Boolean> = _isSavingCardAppearance.asStateFlow()

    private val _customers = MutableStateFlow<List<CustomerRecord>>(emptyList())
    val customers: StateFlow<List<CustomerRecord>> = _customers.asStateFlow()

    private val _suppliers = MutableStateFlow<List<SupplierRecord>>(emptyList())
    val suppliers: StateFlow<List<SupplierRecord>> = _suppliers.asStateFlow()

    private val _stockItems = MutableStateFlow<List<StockItem>>(emptyList())
    val stockItems: StateFlow<List<StockItem>> = _stockItems.asStateFlow()

    private val _returns = MutableStateFlow<List<ReturnRecord>>(emptyList())
    val returns: StateFlow<List<ReturnRecord>> = _returns.asStateFlow()

    private val _discounts = MutableStateFlow<List<DiscountPromo>>(emptyList())
    val discounts: StateFlow<List<DiscountPromo>> = _discounts.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var themeJob: Job? = null
    private var warungPhotoCardJob: Job? = null
    private var summaryCardThemeJob: Job? = null
    private var activeModuleJob: Job? = null
    private var discountsForKasirJob: Job? = null
    private var currentThemeCabang: String = ""
    private var currentCardAppearanceCabang: String = ""
    private var currentModuleKey: String = ""

    fun clearMessage() {
        _message.value = null
    }

    fun bindThemeScope(cabangId: String) {
        if (cabangId == currentThemeCabang && themeJob?.isActive == true) return
        currentThemeCabang = cabangId
        _themeSettings.value = ThemeSettingsManager.loadCached(appContext, cabangId)
        themeJob?.cancel()
        themeJob = viewModelScope.launch {
            repository.observeThemeSettings(cabangId).collect { remote ->
                if (remote != null) {
                    _themeSettings.value = remote
                    ThemeSettingsManager.saveCached(appContext, remote)
                }
            }
        }
    }

    fun saveThemeSettings(settings: AppThemeSettings, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveThemeSettings(settings)
            _isSaving.value = false
            res.onSuccess { saved ->
                _themeSettings.value = saved
                ThemeSettingsManager.saveCached(appContext, saved)
                _message.value = "Pengaturan warna berhasil disimpan!"
                onDone(true)
            }.onFailure { err ->
                _message.value = err.message ?: "Gagal menyimpan pengaturan warna."
                onDone(false)
            }
        }
    }

    fun resetThemeColors(cabangId: String, applyToAll: Boolean, onDone: (Boolean) -> Unit = {}) {
        val current = _themeSettings.value
        val reset = current.copy(
            cabangId = cabangId,
            primaryHex = WarungThemePresets.DEFAULT_PRIMARY_HEX,
            accentHex = WarungThemePresets.DEFAULT_ACCENT_HEX,
            applyToAllBranches = applyToAll
        )
        saveThemeSettings(reset, onDone)
    }

    fun bindCardAppearanceScope(cabangId: String) {
        val repo = cardAppearanceRepository ?: return
        if (cabangId == currentCardAppearanceCabang &&
            warungPhotoCardJob?.isActive == true &&
            summaryCardThemeJob?.isActive == true
        ) return
        currentCardAppearanceCabang = cabangId
        _warungPhotoCard.value = CardAppearanceCache.loadFallback(appContext, CardAppearanceTarget.WARUNG_PHOTO, cabangId)
        _summaryCardTheme.value = CardAppearanceCache.loadFallback(appContext, CardAppearanceTarget.SUMMARY_CARD, cabangId)

        warungPhotoCardJob?.cancel()
        warungPhotoCardJob = viewModelScope.launch {
            repo.observe(CardAppearanceTarget.WARUNG_PHOTO, cabangId).collect { remote ->
                if (remote != null) {
                    _warungPhotoCard.value = remote
                    CardAppearanceCache.saveFallback(appContext, CardAppearanceTarget.WARUNG_PHOTO, remote)
                } else {
                    _warungPhotoCard.value = CardAppearanceSetting.defaults(cabangId, CardAppearanceTarget.WARUNG_PHOTO)
                    CardAppearanceCache.clearFallback(appContext, CardAppearanceTarget.WARUNG_PHOTO, cabangId, true)
                }
            }
        }

        summaryCardThemeJob?.cancel()
        summaryCardThemeJob = viewModelScope.launch {
            repo.observe(CardAppearanceTarget.SUMMARY_CARD, cabangId).collect { remote ->
                if (remote != null) {
                    _summaryCardTheme.value = remote
                    CardAppearanceCache.saveFallback(appContext, CardAppearanceTarget.SUMMARY_CARD, remote)
                } else {
                    _summaryCardTheme.value = CardAppearanceSetting.defaults(cabangId, CardAppearanceTarget.SUMMARY_CARD)
                    CardAppearanceCache.clearFallback(appContext, CardAppearanceTarget.SUMMARY_CARD, cabangId, true)
                }
            }
        }
    }

    fun saveCardAppearance(
        target: CardAppearanceTarget,
        setting: CardAppearanceSetting,
        onDone: (Boolean) -> Unit = {}
    ) {
        val repo = cardAppearanceRepository ?: return
        viewModelScope.launch {
            _isSavingCardAppearance.value = true
            val res = repo.save(target, setting)
            _isSavingCardAppearance.value = false
            res.onSuccess { saved ->
                if (target == CardAppearanceTarget.WARUNG_PHOTO) {
                    _warungPhotoCard.value = saved
                } else {
                    _summaryCardTheme.value = saved
                }
                CardAppearanceCache.saveFallback(appContext, target, saved)
                _message.value = if (target == CardAppearanceTarget.WARUNG_PHOTO) {
                    "Tampilan kartu foto warung tersimpan!"
                } else {
                    "Tema kartu ringkasan tersimpan!"
                }
                onDone(true)
            }.onFailure { err ->
                _message.value = err.message ?: "Gagal menyimpan tampilan kartu."
                onDone(false)
            }
        }
    }

    fun resetCardAppearance(
        target: CardAppearanceTarget,
        cabangId: String,
        applyToAllBranches: Boolean,
        onDone: (Boolean) -> Unit = {}
    ) {
        val repo = cardAppearanceRepository ?: return
        viewModelScope.launch {
            _isSavingCardAppearance.value = true
            val res = repo.reset(target, cabangId, applyToAllBranches)
            _isSavingCardAppearance.value = false
            res.onSuccess {
                val defaults = CardAppearanceSetting.defaults(cabangId, target)
                if (target == CardAppearanceTarget.WARUNG_PHOTO) {
                    _warungPhotoCard.value = defaults
                } else {
                    _summaryCardTheme.value = defaults
                }
                CardAppearanceCache.clearFallback(appContext, target, cabangId, applyToAllBranches)
                _message.value = "Tema kartu dikembalikan ke bawaan."
                onDone(true)
            }.onFailure { err ->
                _message.value = err.message ?: "Gagal mereset tema kartu."
                onDone(false)
            }
        }
    }

    /** Lazy-load hanya modul yang sedang dibuka pengguna (hemat data & memori). */
    fun bindLazyModule(moduleKey: String, cabangId: String, userRole: UserRole) {
        if (userRole == UserRole.STAF && moduleKey != "DISKON_KASIR") {
            activeModuleJob?.cancel()
            currentModuleKey = ""
            return
        }
        val key = "$moduleKey|$cabangId"
        if (key == currentModuleKey && activeModuleJob?.isActive == true) return
        currentModuleKey = key
        activeModuleJob?.cancel()
        activeModuleJob = viewModelScope.launch {
            try {
                when (moduleKey) {
                    "PELANGGAN" -> repository.observeCustomers(cabangId).collect { _customers.value = it }
                    "SUPPLIER" -> repository.observeSuppliers(cabangId).collect { _suppliers.value = it }
                    "STOK" -> repository.observeStockItems(cabangId).collect { _stockItems.value = it }
                    "RETUR" -> repository.observeReturns(cabangId).collect { _returns.value = it }
                    "DISKON" -> repository.observeDiscounts(cabangId).collect { _discounts.value = it }
                    else -> Unit
                }
            } catch (_: Exception) {
                // Jangan crash bila offline/akses ditolak
            }
        }
    }

    fun bindDiscountsForKasir(cabangId: String) {
        if (discountsForKasirJob?.isActive == true) return
        discountsForKasirJob = viewModelScope.launch {
            try {
                repository.observeDiscounts(cabangId).collect { _discounts.value = it }
            } catch (_: Exception) {}
        }
    }

    fun saveCustomer(existing: CustomerRecord?, cabangId: String, name: String, phone: String, address: String, note: String) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveCustomer(existing, cabangId, name, phone, address, note)
                .onSuccess { _message.value = "Data pelanggan disimpan." }
                .onFailure { _message.value = it.message ?: "Gagal menyimpan pelanggan." }
            _isSaving.value = false
        }
    }

    fun deleteCustomer(id: String) {
        viewModelScope.launch {
            repository.deleteCustomer(id)
                .onSuccess { _message.value = "Pelanggan dihapus." }
                .onFailure { _message.value = it.message ?: "Gagal menghapus pelanggan." }
        }
    }

    fun saveSupplier(existing: SupplierRecord?, cabangId: String, name: String, contact: String, address: String, debtAmount: Long, note: String) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveSupplier(existing, cabangId, name, contact, address, debtAmount, note)
                .onSuccess { _message.value = "Data supplier disimpan." }
                .onFailure { _message.value = it.message ?: "Gagal menyimpan supplier." }
            _isSaving.value = false
        }
    }

    fun deleteSupplier(id: String) {
        viewModelScope.launch {
            repository.deleteSupplier(id)
                .onSuccess { _message.value = "Supplier dihapus." }
                .onFailure { _message.value = it.message ?: "Gagal menghapus supplier." }
        }
    }

    fun saveStockItem(existing: StockItem?, cabangId: String, name: String, unit: String, qty: Int, minQty: Int, note: String) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveStockItem(existing, cabangId, name, unit, qty, minQty, note)
                .onSuccess { _message.value = "Data stok disimpan." }
                .onFailure { _message.value = it.message ?: "Gagal menyimpan stok." }
            _isSaving.value = false
        }
    }

    fun adjustStockQty(item: StockItem, delta: Int) {
        viewModelScope.launch {
            repository.adjustStockQty(item, delta)
                .onFailure { _message.value = it.message ?: "Gagal memperbarui stok." }
        }
    }

    fun deleteStockItem(id: String) {
        viewModelScope.launch {
            repository.deleteStockItem(id)
                .onSuccess { _message.value = "Item stok dihapus." }
                .onFailure { _message.value = it.message ?: "Gagal menghapus stok." }
        }
    }

    fun createReturn(cabangId: String, itemName: String, qty: Int, refundAmount: Long, refundWallet: PaymentMethod, reason: String, actorRole: UserRole) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.createReturn(cabangId, itemName, qty, refundAmount, refundWallet, reason, actorRole)
                .onSuccess { _message.value = "Retur dicatat & pengembalian dana masuk ke transaksi." }
                .onFailure { _message.value = it.message ?: "Gagal mencatat retur." }
            _isSaving.value = false
        }
    }

    fun saveDiscount(existing: DiscountPromo?, cabangId: String, name: String, mode: DiscountMode, value: Long, startDateKey: String, endDateKey: String, targetMenuName: String, active: Boolean) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.saveDiscount(existing, cabangId, name, mode, value, startDateKey, endDateKey, targetMenuName, active)
                .onSuccess { _message.value = "Promo diskon disimpan." }
                .onFailure { _message.value = it.message ?: "Gagal menyimpan promo." }
            _isSaving.value = false
        }
    }

    fun deleteDiscount(id: String) {
        viewModelScope.launch {
            repository.deleteDiscount(id)
                .onSuccess { _message.value = "Promo dihapus." }
                .onFailure { _message.value = it.message ?: "Gagal menghapus promo." }
        }
    }

    fun loadSampleData(cabangId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.loadSampleData(cabangId)
                .onSuccess { _message.value = it }
                .onFailure { _message.value = it.message ?: "Gagal memuat data contoh." }
            _isSaving.value = false
        }
    }

    fun wipeAllData(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.wipeAllOperationalData()
                .onSuccess { count ->
                    _message.value = "Data operasional dikosongkan ($count dokumen)."
                    onComplete()
                }
                .onFailure { _message.value = it.message ?: "Gagal mengosongkan data." }
            _isSaving.value = false
        }
    }

    override fun onCleared() {
        themeJob?.cancel()
        warungPhotoCardJob?.cancel()
        summaryCardThemeJob?.cancel()
        activeModuleJob?.cancel()
        discountsForKasirJob?.cancel()
        super.onCleared()
    }
}
