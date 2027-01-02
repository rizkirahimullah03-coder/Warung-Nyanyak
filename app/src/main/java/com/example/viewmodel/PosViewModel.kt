package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PosGateway
import com.example.model.ALL_CABANG_ID
import com.example.model.AccessStatus
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DEFAULT_CABANG_NAME
import com.example.model.DefaultMenuCategories
import com.example.model.DiscountMode
import com.example.model.FeeInputMode
import com.example.model.MenuCabangOverride
import com.example.model.MenuCategory
import com.example.model.MenuItem
import com.example.model.OrderItemLine
import com.example.model.OrderPaymentSplit
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.util.Formatters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class PosViewModel(
    private val posRepository: PosGateway,
    private val accessStatusFlow: StateFlow<AccessStatus>,
    private val selectedCabangIdFlow: StateFlow<String> = MutableStateFlow(DEFAULT_CABANG_ID),
    private val selectedCabangNameFlow: StateFlow<String> = MutableStateFlow(DEFAULT_CABANG_NAME)
) : ViewModel() {

    private var menuSeedStarted = false
    private var lastCartCabangId: String? = null

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _menuFormError = MutableStateFlow<String?>(null)
    val menuFormError: StateFlow<String?> = _menuFormError.asStateFlow()

    // Keranjang Kasir aktif
    private val _cartItems = MutableStateFlow<List<OrderItemLine>>(emptyList())
    val cartItems: StateFlow<List<OrderItemLine>> = _cartItems.asStateFlow()

    private val _editingDraftOrder = MutableStateFlow<SalesOrder?>(null)
    val editingDraftOrder: StateFlow<SalesOrder?> = _editingDraftOrder.asStateFlow()

    private val _todayDateKey = MutableStateFlow(Formatters.todayDateKey())

    fun updateTodayDateKey(dateKey: String) {
        if (dateKey.isNotBlank() && _todayDateKey.value != dateKey) {
            _todayDateKey.value = dateKey
        }
    }

    init {
        viewModelScope.launch {
            accessStatusFlow.collect { status ->
                if (status is AccessStatus.Authorized &&
                    !menuSeedStarted &&
                    (status.role == UserRole.CEO || status.role == UserRole.OWNER)
                ) {
                    menuSeedStarted = true
                    posRepository.ensureDefaultMenuCategoriesIfNeeded()
                }
            }
        }
        viewModelScope.launch {
            selectedCabangIdFlow.collect { nextCabangId ->
                if (lastCartCabangId != null && lastCartCabangId != nextCabangId && _cartItems.value.isNotEmpty()) {
                    clearCart()
                }
                lastCartCabangId = nextCabangId
            }
        }
    }

    val menuCategoriesState: StateFlow<List<MenuCategory>> = accessStatusFlow
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                posRepository.observeMenuCategories()
                    .catch { e ->
                        Log.w(TAG, "Gagal memuat kategori menu", e)
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    /**
     * Daftar menu ringan — tidak lagi mengunduh seluruh koleksi `foto_menu` di awal.
     * Thumbnail kecil (<= 200 px, < 20 KB) sudah menempel pada dokumen `menu`,
     * sedangkan foto sedang (600 px) dimuat lazy lewat [loadMenuMediumPhoto].
     */
    val menusState: StateFlow<List<MenuItem>> = accessStatusFlow
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized) {
                posRepository.observeMenus()
                    .catch { e ->
                        Log.w(TAG, "Gagal memuat daftar menu", e)
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    suspend fun loadMenuMediumPhoto(menuId: String): String? =
        posRepository.fetchMenuMediumPhoto(menuId)

    val menuCabangOverridesState: StateFlow<Map<String, MenuCabangOverride>> = combine(
        accessStatusFlow,
        selectedCabangIdFlow
    ) { status, cabangId -> status to cabangId }
        .flatMapLatest { (status, cabangId) ->
            if (status is AccessStatus.Authorized && cabangId != ALL_CABANG_ID) {
                posRepository.observeMenuCabangOverrides(status.role, cabangId.ifBlank { DEFAULT_CABANG_ID })
                    .catch { e ->
                        Log.w(TAG, "Gagal memuat override menu cabang", e)
                        emit(emptyMap())
                    }
            } else {
                flowOf(emptyMap())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )

    /**
     * Daftar menu efektif untuk cabang yang sedang dipilih: menerapkan harga, status tersedia,
     * dan stok cabang jika diatur. Menu yang dinonaktifkan di cabang tetap ada di MenuProdukScreen
     * agar admin bisa mengaktifkannya kembali; layar Kasir memfilter `enabled == true`.
     */
    val effectiveMenusForBranch: StateFlow<List<MenuItem>> = combine(
        menusState,
        menuCabangOverridesState,
        selectedCabangIdFlow
    ) { menus, overrides, cabangId ->
        if (cabangId == ALL_CABANG_ID || overrides.isEmpty()) {
            menus
        } else {
            menus.map { item -> item.withBranchOverride(overrides[item.id]) }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    // Rahasia: hanya terisi jika CEO atau OWNER; Staf selalu menerima map kosong
    val menuCostsState: StateFlow<Map<String, Long>> = accessStatusFlow
        .flatMapLatest { status ->
            if (status is AccessStatus.Authorized && (status.role == UserRole.CEO || status.role == UserRole.OWNER)) {
                posRepository.observeMenuCosts(status.role)
            } else {
                flowOf(emptyMap())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )

    val menuCostsCabangState: StateFlow<Map<String, Long>> = combine(
        accessStatusFlow,
        selectedCabangIdFlow
    ) { status, cabangId -> status to cabangId }
        .flatMapLatest { (status, cabangId) ->
            if (status is AccessStatus.Authorized &&
                (status.role == UserRole.CEO || status.role == UserRole.OWNER) &&
                cabangId != ALL_CABANG_ID
            ) {
                posRepository.observeMenuCostsCabang(status.role, cabangId.ifBlank { DEFAULT_CABANG_ID })
            } else {
                flowOf(emptyMap())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )

    val effectiveMenuCostsState: StateFlow<Map<String, Long>> = combine(
        menuCostsState,
        menuCostsCabangState
    ) { base, branch ->
        if (branch.isEmpty()) base else base + branch
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyMap()
    )

    val salesOrdersState: StateFlow<List<SalesOrder>> = combine(
        accessStatusFlow,
        selectedCabangIdFlow,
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
                posRepository.observeSalesOrders(status.role, todayKey, queryCabang)
                    .catch { e ->
                        Log.w(TAG, "Gagal memuat pesanan kasir", e)
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private fun effectiveWriteCabangId(): String {
        val auth = accessStatusFlow.value as? AccessStatus.Authorized
        val selected = selectedCabangIdFlow.value
        return when {
            auth?.role == UserRole.STAF -> auth.currentUser.assignedCabangIds().firstOrNull() ?: DEFAULT_CABANG_ID
            selected == ALL_CABANG_ID || selected.isBlank() -> DEFAULT_CABANG_ID
            else -> selected
        }
    }

    private fun effectiveWriteCabangName(): String {
        val raw = selectedCabangNameFlow.value
        return if (raw.isBlank() || raw.equals("Semua Cabang", ignoreCase = true)) {
            if (effectiveWriteCabangId() == DEFAULT_CABANG_ID) DEFAULT_CABANG_NAME else effectiveWriteCabangId()
        } else {
            raw
        }
    }

    fun saveMenuCabangOverride(
        menuId: String,
        cabangId: String,
        enabled: Boolean,
        sellPriceOverride: Long,
        costPriceOverride: Long?,
        available: Boolean,
        trackStock: Boolean,
        stockQty: Int,
        lowStockThreshold: Int,
        onSaved: () -> Unit = {}
    ) {
        val role = currentRole()
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            _actionMessage.value = "Hanya CEO atau Owner yang dapat mengatur harga per cabang."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = posRepository.saveMenuCabangOverride(
                menuId = menuId,
                cabangId = cabangId,
                enabled = enabled,
                sellPriceOverride = sellPriceOverride,
                costPriceOverride = costPriceOverride,
                available = available,
                trackStock = trackStock,
                stockQty = stockQty,
                lowStockThreshold = lowStockThreshold,
                actorRole = role
            )
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = "Pengaturan menu cabang tersimpan"
                onSaved()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menyimpan pengaturan menu cabang"
            }
        }
    }

    private fun currentRole(): UserRole {
        return (accessStatusFlow.value as? AccessStatus.Authorized)?.role ?: UserRole.STAF
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun clearMenuFormError() {
        _menuFormError.value = null
    }

    fun visibleMenuCategories(list: List<MenuCategory>): List<String> {
        val active = list.filter { !it.hidden && it.name.isNotBlank() }.map { it.name }.distinct()
        return active.ifEmpty { DefaultMenuCategories.initial }
    }

    fun addMenuCategory(name: String, onAdded: (String) -> Unit = {}) {
        val cleaned = name.trim().take(40)
        if (cleaned.isBlank()) {
            _actionMessage.value = "Nama kategori menu tidak boleh kosong."
            return
        }
        if (menuCategoriesState.value.any { it.name.equals(cleaned, ignoreCase = true) }) {
            _actionMessage.value = "Kategori menu \"$cleaned\" sudah ada."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = posRepository.addMenuCategory(cleaned, currentRole())
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = "Kategori menu \"$it\" ditambahkan"
                onAdded(it)
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menambah kategori menu"
            }
        }
    }

    fun updateMenuCategory(catId: String, newName: String, hidden: Boolean) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = posRepository.updateMenuCategory(catId, newName, hidden, currentRole())
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = "Kategori menu diperbarui"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal memperbarui kategori menu"
            }
        }
    }

    fun saveMenuItem(
        existingId: String?,
        name: String,
        category: String,
        sellPrice: Long,
        costPrice: Long,
        available: Boolean,
        favorite: Boolean,
        bestSeller: Boolean,
        trackStock: Boolean,
        stockQty: Int,
        lowStockThreshold: Int,
        photoBase64: String,
        variantsJson: String,
        onSuccess: () -> Unit
    ) {
        val cleanedName = name.trim()
        if (cleanedName.isBlank()) {
            _menuFormError.value = "Nama menu tidak boleh kosong."
            return
        }
        if (sellPrice <= 0L) {
            _menuFormError.value = "Harga jual harus diisi angka lebih dari Rp 0."
            return
        }
        if (category.trim().isBlank()) {
            _menuFormError.value = "Kategori menu wajib dipilih."
            return
        }
        _menuFormError.value = null
        viewModelScope.launch {
            _isSaving.value = true
            val res = posRepository.saveMenuItemDetailed(
                existingId = existingId,
                name = cleanedName,
                category = category.trim(),
                sellPrice = sellPrice,
                costPrice = costPrice,
                available = available,
                favorite = favorite,
                bestSeller = bestSeller,
                trackStock = trackStock,
                stockQty = stockQty,
                lowStockThreshold = lowStockThreshold,
                photoBase64 = photoBase64,
                variantsJson = variantsJson,
                actorRole = currentRole()
            )
            _isSaving.value = false
            res.onSuccess { outcome ->
                _menuFormError.value = null
                _actionMessage.value = if (!outcome.photoSaved) {
                    val detailSuffix = outcome.photoErrorDetail?.takeIf { it.isNotBlank() }
                        ?.let { "\nDetail: $it" }
                        .orEmpty()
                    Log.e(TAG, "Menu tersimpan tanpa foto. Detail: ${outcome.photoErrorDetail}")
                    "Menu tersimpan, foto belum berhasil. Coba unggah lagi lewat Ubah Menu.$detailSuffix"
                } else if (existingId.isNullOrBlank()) {
                    "Menu baru disimpan"
                } else {
                    "Menu berhasil diperbarui"
                }
                onSuccess()
            }.onFailure { err ->
                val detail = com.example.util.ReceiptImageHelper.describeThrowable(err)
                Log.e(TAG, "Gagal menyimpan menu: $detail", err)
                val msg = (err.message ?: "Gagal menyimpan menu ke server") + "\nDetail: $detail"
                _menuFormError.value = msg
                _actionMessage.value = msg
            }
        }
    }

    fun quickUpdateMenuNameAndPrice(
        menu: MenuItem,
        newName: String,
        newSellPrice: Long,
        newCostPrice: Long? = null,
        applyToBranchOnly: Boolean = false,
        cabangId: String = selectedCabangIdFlow.value,
        branchLabel: String = selectedCabangNameFlow.value,
        oldCostPrice: Long = effectiveMenuCostsState.value[menu.id] ?: 0L,
        branchOverride: MenuCabangOverride? = menuCabangOverridesState.value[menu.id],
        onSuccess: () -> Unit = {}
    ) {
        val role = currentRole()
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            _actionMessage.value = "Hanya CEO atau Owner yang dapat mengubah menu."
            return
        }
        val cleanedName = newName.trim().take(60)
        if (cleanedName.isBlank()) {
            _actionMessage.value = "Nama menu tidak boleh kosong."
            return
        }
        val isDup = menusState.value.any {
            it.id != menu.id &&
                it.category.trim().equals(menu.category.trim(), ignoreCase = true) &&
                it.name.trim().equals(cleanedName, ignoreCase = true)
        }
        if (isDup) {
            _actionMessage.value = "Nama menu \"$cleanedName\" sudah ada di kategori ${menu.category}."
            return
        }
        if (newSellPrice <= 0L) {
            _actionMessage.value = "Harga jual harus lebih dari Rp 0."
            return
        }
        if (newCostPrice != null && newCostPrice <= 0L) {
            _actionMessage.value = "Harga modal harus lebih dari Rp 0."
            return
        }
        val validBranch = cabangId.isNotBlank() && cabangId != ALL_CABANG_ID
        val effectiveBranchLabel = branchLabel.ifBlank { cabangId }.ifBlank { "Cabang" }

        viewModelScope.launch {
            _isSaving.value = true
            val res: Result<Unit>
            var branchSyncError: String? = null
            if (applyToBranchOnly && validBranch) {
                // Jika nama berubah, perbarui nama secara global tanpa menimpa harga jual/modal global
                val rawGlobal = menusState.value.firstOrNull { it.id == menu.id } ?: menu
                if (cleanedName != rawGlobal.name) {
                    posRepository.updateMenuNameAndPrice(
                        menuId = menu.id,
                        name = cleanedName,
                        sellPrice = rawGlobal.sellPrice.coerceAtLeast(1L),
                        actorRole = role,
                        costPrice = null,
                        oldName = rawGlobal.name,
                        oldSellPrice = rawGlobal.sellPrice,
                        oldCostPrice = oldCostPrice,
                        scopeLabel = "Semua Cabang (nama)"
                    )
                }
                res = posRepository.saveMenuCabangOverride(
                    menuId = menu.id,
                    cabangId = cabangId,
                    enabled = branchOverride?.enabled ?: true,
                    sellPriceOverride = newSellPrice,
                    costPriceOverride = newCostPrice,
                    available = branchOverride?.available ?: menu.available,
                    trackStock = branchOverride?.trackStock ?: menu.trackStock,
                    stockQty = branchOverride?.stockQty ?: menu.stockQty,
                    lowStockThreshold = branchOverride?.lowStockThreshold ?: menu.lowStockThreshold,
                    actorRole = role
                )
            } else {
                res = posRepository.updateMenuNameAndPrice(
                    menuId = menu.id,
                    name = cleanedName,
                    sellPrice = newSellPrice,
                    actorRole = role,
                    costPrice = newCostPrice,
                    oldName = menu.name,
                    oldSellPrice = menu.sellPrice,
                    oldCostPrice = oldCostPrice,
                    scopeLabel = "Semua Cabang"
                )
                if (res.isSuccess &&
                    validBranch &&
                    branchOverride != null &&
                    branchOverride.sellPriceOverride > 0L &&
                    newSellPrice != menu.sellPrice
                ) {
                    val ovRes = posRepository.saveMenuCabangOverride(
                        menuId = menu.id,
                        cabangId = cabangId,
                        enabled = branchOverride.enabled,
                        sellPriceOverride = newSellPrice,
                        costPriceOverride = newCostPrice,
                        available = branchOverride.available,
                        trackStock = branchOverride.trackStock,
                        stockQty = branchOverride.stockQty,
                        lowStockThreshold = branchOverride.lowStockThreshold,
                        actorRole = role
                    )
                    ovRes.onFailure { branchSyncError = it.message }
                }
            }
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = when {
                    branchSyncError != null -> "Nama/harga utama disimpan, harga cabang gagal disinkronkan: $branchSyncError"
                    applyToBranchOnly && validBranch -> "Harga khusus $effectiveBranchLabel diperbarui: $cleanedName (${Formatters.formatRupiah(newSellPrice)})"
                    else -> "Menu diperbarui: $cleanedName (${Formatters.formatRupiah(newSellPrice)})"
                }
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal memperbarui nama dan harga menu"
            }
        }
    }

    fun toggleMenuAvailability(menu: MenuItem) {
        viewModelScope.launch {
            val res = posRepository.toggleMenuFlags(menu = menu, available = !menu.available, actorRole = currentRole())
            res.onSuccess {
                _actionMessage.value = if (!menu.available) "${menu.name} ditandai Tersedia" else "${menu.name} ditandai Habis"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal mengubah status menu"
            }
        }
    }

    fun toggleMenuFavorite(menu: MenuItem) {
        viewModelScope.launch {
            posRepository.toggleMenuFlags(menu = menu, favorite = !menu.favorite, actorRole = currentRole())
        }
    }

    fun toggleMenuBestSeller(menu: MenuItem) {
        viewModelScope.launch {
            posRepository.toggleMenuFlags(menu = menu, bestSeller = !menu.bestSeller, actorRole = currentRole())
        }
    }

    fun deleteMenuItem(menu: MenuItem) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = posRepository.deleteMenuItem(menu.id, menu.name, currentRole())
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = "Menu \"${menu.name}\" dihapus"
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menghapus menu"
            }
        }
    }

    // --- Keranjang Kasir ---

    fun addToCart(
        menu: MenuItem,
        qty: Int = 1,
        variantsExtraPrice: Long = 0L,
        variantsLabel: String = "",
        note: String = ""
    ) {
        if (menu.isOutOfStock) {
            _actionMessage.value = "${menu.name} sedang habis."
            return
        }
        val cleanNote = note.trim().take(100)
        val cleanVar = variantsLabel.trim().take(120)
        val key = "${menu.id}|$cleanVar|$cleanNote"

        val current = _cartItems.value.toMutableList()
        val idx = current.indexOfFirst { it.cartKey == key }
        val existingTotalForMenu = current.filter { it.menuId == menu.id }.sumOf { it.qty }
        if (menu.trackStock && existingTotalForMenu + qty > menu.stockQty) {
            _actionMessage.value = "Stok ${menu.name} tersisa ${menu.stockQty}."
            return
        }

        if (idx >= 0) {
            val prev = current[idx]
            current[idx] = prev.copy(qty = prev.qty + qty.coerceAtLeast(1))
        } else {
            current.add(
                OrderItemLine(
                    cartKey = key,
                    menuId = menu.id,
                    menuName = menu.name,
                    category = menu.category,
                    qty = qty.coerceAtLeast(1),
                    unitSellPrice = menu.sellPrice,
                    variantsExtraPrice = variantsExtraPrice.coerceAtLeast(0L),
                    variantsLabel = cleanVar,
                    note = cleanNote
                )
            )
        }
        _cartItems.value = current
    }

    fun updateCartItemQty(cartKey: String, delta: Int) {
        val current = _cartItems.value.toMutableList()
        val idx = current.indexOfFirst { it.cartKey == cartKey }
        if (idx < 0) return
        val item = current[idx]
        val nextQty = item.qty + delta
        if (nextQty <= 0) {
            current.removeAt(idx)
            _cartItems.value = current
            return
        }
        if (delta > 0) {
            val menu = effectiveMenusForBranch.value.firstOrNull { it.id == item.menuId }
            val existingTotalForMenu = current.filter { it.menuId == item.menuId }.sumOf { it.qty }
            if (menu != null && menu.trackStock && existingTotalForMenu + delta > menu.stockQty) {
                _actionMessage.value = "Stok ${menu.name} tersisa ${menu.stockQty}."
                return
            }
        }
        current[idx] = item.copy(qty = nextQty)
        _cartItems.value = current
    }

    fun setCartItemQty(cartKey: String, newQty: Int) {
        val current = _cartItems.value.toMutableList()
        val idx = current.indexOfFirst { it.cartKey == cartKey }
        if (idx < 0) return
        val item = current[idx]
        if (newQty <= 0) {
            current.removeAt(idx)
            _cartItems.value = current
            return
        }
        val delta = newQty - item.qty
        if (delta > 0) {
            val menu = effectiveMenusForBranch.value.firstOrNull { it.id == item.menuId }
            val existingTotalForMenu = current.filter { it.menuId == item.menuId }.sumOf { it.qty }
            if (menu != null && menu.trackStock && existingTotalForMenu + delta > menu.stockQty) {
                _actionMessage.value = "Stok ${menu.name} tersisa ${menu.stockQty}."
                return
            }
        }
        current[idx] = item.copy(qty = newQty.coerceAtLeast(1))
        _cartItems.value = current
    }

    fun decrementMenuFromCart(menuId: String) {
        val current = _cartItems.value
        val target = current.lastOrNull { it.menuId == menuId } ?: return
        updateCartItemQty(target.cartKey, -1)
    }

    fun updateCartItemNote(cartKey: String, note: String) {
        val clean = note.trim().take(100)
        _cartItems.value = _cartItems.value.map {
            if (it.cartKey == cartKey) it.copy(note = clean) else it
        }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _editingDraftOrder.value = null
    }

    fun loadDraftIntoCart(draft: SalesOrder) {
        _editingDraftOrder.value = draft
        _cartItems.value = draft.parseItems()
        _actionMessage.value = "Pesanan sementara ${draft.receiptNumber} dimuat ke keranjang"
    }

    private fun snapshotCostsIfAuthorized(
        items: List<OrderItemLine>,
        role: UserRole,
        viaStaffMode: Boolean
    ): List<OrderItemLine> {
        if (viaStaffMode || (role != UserRole.CEO && role != UserRole.OWNER)) {
            return items
        }
        val costs = effectiveMenuCostsState.value
        return items.map { line ->
            if (line.unitCostSnapshot != null && line.unitCostSnapshot > 0L) {
                line
            } else {
                val cost = costs[line.menuId]?.takeIf { it > 0L }
                line.copy(unitCostSnapshot = cost)
            }
        }
    }

    fun saveDraftOrder(
        orderType: OrderType,
        tableNumber: String,
        platformName: String,
        platformFee: Long,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        pickupDateKey: String,
        downPayment: Long,
        discountMode: DiscountMode,
        discountValue: Long,
        discountAmount: Long,
        subtotal: Long,
        finalTotal: Long,
        note: String,
        lampiranIds: List<String> = emptyList(),
        viaStaffMode: Boolean = false,
        onSaved: (SalesOrder) -> Unit
    ) {
        val rawItems = _cartItems.value
        if (rawItems.isEmpty()) {
            _actionMessage.value = "Keranjang masih kosong."
            return
        }
        val role = currentRole()
        val items = snapshotCostsIfAuthorized(rawItems, role, viaStaffMode)
        val draft = _editingDraftOrder.value
        viewModelScope.launch {
            _isSaving.value = true
            val res = posRepository.saveDraftOrder(
                existingDraftId = draft?.id,
                existingReceiptNumber = draft?.receiptNumber,
                orderType = orderType,
                tableNumber = tableNumber,
                platformName = platformName,
                platformFee = platformFee,
                feeInputMode = feeInputMode,
                feeInputValue = feeInputValue,
                pickupDateKey = pickupDateKey,
                downPayment = downPayment,
                items = items,
                subtotal = subtotal,
                discountMode = discountMode,
                discountValue = discountValue,
                discountAmount = discountAmount,
                finalTotal = finalTotal,
                note = note,
                lampiranIds = lampiranIds,
                actorRole = currentRole(),
                viaStaffMode = viaStaffMode,
                cabangId = effectiveWriteCabangId(),
                cabangName = effectiveWriteCabangName()
            )
            _isSaving.value = false
            res.onSuccess { savedDraft ->
                clearCart()
                _actionMessage.value = "Pesanan ${savedDraft.receiptNumber} disimpan sementara"
                onSaved(savedDraft)
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal menyimpan sementara"
            }
        }
    }

    fun completeOrderPayment(
        orderType: OrderType,
        tableNumber: String,
        platformName: String,
        platformFee: Long,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        pickupDateKey: String,
        downPayment: Long,
        discountMode: DiscountMode,
        discountValue: Long,
        discountAmount: Long,
        subtotal: Long,
        finalTotal: Long,
        cashTenderedOrPaid: Long,
        changeAmount: Long,
        paymentSummaryLabel: String,
        walletSplits: List<OrderPaymentSplit>,
        note: String,
        lampiranIds: List<String> = emptyList(),
        viaStaffMode: Boolean = false,
        onPaid: (SalesOrder) -> Unit
    ) {
        val rawItems = _cartItems.value
        if (rawItems.isEmpty()) {
            _actionMessage.value = "Keranjang masih kosong."
            return
        }
        val role = currentRole()
        val items = snapshotCostsIfAuthorized(rawItems, role, viaStaffMode)
        val draft = _editingDraftOrder.value
        viewModelScope.launch {
            _isSaving.value = true
            val res = posRepository.completeOrderPayment(
                existingDraftId = draft?.id,
                existingReceiptNumber = draft?.receiptNumber,
                orderType = orderType,
                tableNumber = tableNumber,
                platformName = platformName,
                platformFee = platformFee,
                feeInputMode = feeInputMode,
                feeInputValue = feeInputValue,
                pickupDateKey = pickupDateKey,
                downPayment = downPayment,
                items = items,
                subtotal = subtotal,
                discountMode = discountMode,
                discountValue = discountValue,
                discountAmount = discountAmount,
                finalTotal = finalTotal,
                cashTenderedOrPaid = cashTenderedOrPaid,
                changeAmount = changeAmount,
                paymentSummaryLabel = paymentSummaryLabel,
                walletSplits = walletSplits,
                note = note,
                lampiranIds = lampiranIds,
                menusSnapshot = effectiveMenusForBranch.value.ifEmpty { menusState.value },
                actorRole = role,
                viaStaffMode = viaStaffMode,
                cabangId = effectiveWriteCabangId(),
                cabangName = effectiveWriteCabangName()
            )
            _isSaving.value = false
            res.onSuccess { paidOrder ->
                clearCart()
                _actionMessage.value = if (role == UserRole.STAF || viaStaffMode) {
                    "Tersimpan"
                } else {
                    "Penjualan ${paidOrder.receiptNumber} berhasil dicatat"
                }
                onPaid(paidOrder)
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal memproses pembayaran"
            }
        }
    }

    fun cancelOrReturnOrder(
        order: SalesOrder,
        targetStatus: OrderStatus,
        reason: String,
        onDone: () -> Unit = {}
    ) {
        val role = currentRole()
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            _actionMessage.value = "Hanya CEO dan Owner yang boleh membatalkan atau meretur pesanan."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = posRepository.cancelOrReturnOrder(
                order = order,
                targetStatus = targetStatus,
                reason = reason,
                menusSnapshot = menusState.value,
                actorRole = role
            )
            _isSaving.value = false
            res.onSuccess {
                _actionMessage.value = "Pesanan ${order.receiptNumber} ${targetStatus.label.lowercase()}"
                onDone()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Gagal memproses pembatalan/retur"
            }
        }
    }

    private companion object {
        const val TAG = "PosVM"
    }
}
