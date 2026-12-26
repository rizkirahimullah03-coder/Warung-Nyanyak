package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ActivityLogEntry
import com.example.model.CashClosingRecord
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.DrawerMovement
import com.example.model.EntryKind
import com.example.model.InterBranchTransfer
import com.example.model.MakolPlatform
import com.example.model.MenuCabangOverride
import com.example.model.MenuCategory
import com.example.model.MenuItem
import com.example.model.PaymentMethod
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungCategory
import com.example.model.WarungTransaction
import com.example.model.AppThemeSettings
import com.example.model.CustomerRecord
import com.example.model.DiscountMode
import com.example.model.DiscountPromo
import com.example.model.ReturnRecord
import com.example.model.StockItem
import com.example.model.SupplierRecord
import com.example.ui.components.RoleBadgePill
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters

enum class KelolaSubTab(val label: String) {
    TUTUP_KAS("Tutup Kas"),
    DAPUR("Dapur"),
    MEJA("Meja & Bill"),
    PESANAN_TERJADWAL("Pesanan Terjadwal"),
    BON_FAKTUR("Bon / Faktur"),
    UANG_LACI("Uang Laci"),
    MENU_PRODUK("Menu Produk"),
    RESEP("Resep & HPP"),
    PEMBELIAN("Pembelian"),
    PELANGGAN("Pelanggan"),
    SUPPLIER("Supplier"),
    STOK("Stok (Gudang)"),
    RETUR("Retur"),
    DISKON("Diskon"),
    LABA_RUGI("Laba Rugi"),
    PEMBATALAN_DISKON("Batal & Diskon"),
    KASBON("Kasbon & Utang"),
    PINDAH_PRIBADI("Pindah & Cairkan"),
    KATEGORI("Kategori & Platform"),
    LOG_AKTIVITAS("Log Aktivitas"),
    PENGATURAN("Pengaturan")
}

@Composable
fun KelolaScreen(
    userRole: UserRole,
    darkMode: Boolean,
    selectedTab: KelolaSubTab,
    onSelectTab: (KelolaSubTab) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onOpenAccountManager: () -> Unit,
    todayTunaiInOut: Pair<Long, Long>,
    cashClosings: List<CashClosingRecord>,
    debts: List<DebtRecord>,
    allTransactions: List<WarungTransaction>,
    categories: List<WarungCategory>,
    platforms: List<MakolPlatform>,
    activityLogs: List<ActivityLogEntry>,
    isSaving: Boolean,
    onSaveCashClosing: (
        dateKey: String,
        openingCash: Long,
        cashInToday: Long,
        cashOutToday: Long,
        actualCash: Long,
        note: String,
        drawerAdjustmentNet: Long
    ) -> Unit,
    onPrintCashClosing: (CashClosingRecord) -> Unit,
    drawerInitialAmount: Long = 0L,
    drawerAdjustmentNetToday: Long = 0L,
    drawerMovements: List<DrawerMovement> = emptyList(),
    uangLaciBalance: Long = 0L,
    balancesVisible: Boolean = false,
    onToggleBalances: () -> Unit = {},
    onEditDrawerInitial: (() -> Unit)? = null,
    onAddToDrawer: (() -> Unit)? = null,
    onTakeFromDrawer: (() -> Unit)? = null,
    onDeleteDrawerMovement: ((DrawerMovement) -> Unit)? = null,
    dailyDrawerModals: List<com.example.model.DailyDrawerModal> = emptyList(),
    todayResolvedDrawerModal: com.example.model.ResolvedDailyDrawerModal? = null,
    onEditDrawerModalForDate: ((String) -> Unit)? = null,
    tutupKasDateKey: String = Formatters.todayDateKey(),
    onSelectTutupKasDateKey: ((String) -> Unit)? = null,
    tutupKasModalAmount: Long = drawerInitialAmount,
    tutupKasModalExplicit: Boolean = false,
    tutupKasModalSourceDateKey: String? = null,
    tutupKasAdjustmentNet: Long = drawerAdjustmentNetToday,
    onAddDebt: (
        kind: DebtKind,
        personName: String,
        phone: String,
        totalAmount: Long,
        dueDateKey: String,
        note: String,
        moveCashNow: Boolean,
        wallet: PaymentMethod,
        onSuccess: () -> Unit
    ) -> Unit,
    onRecordDebtPayment: (
        debt: DebtRecord,
        amount: Long,
        method: PaymentMethod,
        note: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteDebt: (DebtRecord) -> Unit,
    onPrintDebt: (DebtRecord) -> Unit,
    onTransfer: (
        from: PaymentMethod,
        to: PaymentMethod,
        amount: Long,
        note: String,
        dateKey: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onPersonalCash: (
        isDeposit: Boolean,
        wallet: PaymentMethod,
        amount: Long,
        note: String,
        dateKey: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onPrintTransaction: (WarungTransaction) -> Unit,
    onDeleteTransaction: (WarungTransaction) -> Unit,
    onAddCategory: (String, TransactionType) -> Unit,
    onUpdateCategory: (categoryId: String, newName: String, hidden: Boolean) -> Unit,
    onAddPlatform: (String) -> Unit,
    onUpdatePlatform: (platformId: String, newName: String, hidden: Boolean) -> Unit,
    menus: List<MenuItem>,
    menuCosts: Map<String, Long>,
    menuCategories: List<MenuCategory>,
    visibleMenuCategories: List<String>,
    salesOrders: List<SalesOrder> = emptyList(),
    menuFormError: String? = null,
    onClearMenuFormError: () -> Unit = {},
    onAddMenuCategory: (String, (String) -> Unit) -> Unit,
    onUpdateMenuCategory: (catId: String, newName: String, hidden: Boolean) -> Unit,
    onSaveMenu: (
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
    ) -> Unit,
    onToggleMenuAvailability: (MenuItem) -> Unit,
    onToggleMenuFavorite: (MenuItem) -> Unit,
    onToggleMenuBestSeller: (MenuItem) -> Unit,
    onDeleteMenu: (MenuItem) -> Unit,
    canUseStaffMode: Boolean = false,
    isStaffModeActive: Boolean = false,
    realRoleLabel: String = "",
    onEnterStaffMode: (() -> Unit)? = null,
    onExitStaffMode: (() -> Unit)? = null,
    branchName: String = "",
    menuCabangOverrides: Map<String, MenuCabangOverride> = emptyMap(),
    onSaveBranchOverride: ((
        menuId: String,
        enabled: Boolean,
        sellPriceOverride: Long,
        costPriceOverride: Long,
        available: Boolean,
        trackStock: Boolean,
        stockQty: Int,
        lowStockThreshold: Int
    ) -> Unit)? = null,
    canTransferBetweenBranches: Boolean = false,
    interBranchTransfers: List<InterBranchTransfer> = emptyList(),
    onOpenInterBranchTransfer: (() -> Unit)? = null,
    onSettleInterBranchTransfer: ((InterBranchTransfer) -> Unit)? = null,
    bonInvoices: List<com.example.model.InvoiceRecord> = emptyList(),
    bonBankSettings: com.example.model.InvoiceBankSettings = com.example.model.InvoiceBankSettings.defaults(),
    bonSuggestedNumber: String = "",
    bonPrefillDraft: com.example.model.InvoiceRecord? = null,
    onConsumeBonPrefillDraft: () -> Unit = {},
    bonIsSaving: Boolean = false,
    onSaveBon: (
        existing: com.example.model.InvoiceRecord?,
        invoiceNumber: String,
        dateKey: String,
        customerName: String,
        customerAddress: String,
        items: List<com.example.model.InvoiceItem>,
        discountAmount: Long,
        note: String,
        showBankBox: Boolean,
        status: com.example.model.InvoiceStatus,
        paymentMethod: PaymentMethod,
        dueDateKey: String,
        sourceOrderId: String,
        onSaved: (com.example.model.InvoiceRecord) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onMarkBonSettled: (com.example.model.InvoiceRecord, PaymentMethod) -> Unit = { _, _ -> },
    onDeleteBon: (com.example.model.InvoiceRecord) -> Unit = {},
    onSaveBonBankSettings: (
        bankName: String,
        accountNumber: String,
        accountOwner: String,
        ownerSignatureBase64: String,
        ownerSignatureLabel: String,
        ownerSignatureScale: Float,
        ownerSignatureOffsetX: Float,
        ownerSignatureOffsetY: Float,
        ownerSignatureRotation: Float,
        onSuccess: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onRefreshBonNumber: () -> Unit = {},
    onBonFeedback: (String) -> Unit = {},
    onLoadFullMenuPhoto: (suspend (String) -> String?)? = null,
    selectedCabang: com.example.model.Cabang? = null,
    scheduledOrders: List<com.example.model.ScheduledOrder> = emptyList(),
    scheduledIsSaving: Boolean = false,
    onCreateScheduledOrder: (String) -> Unit = {},
    onEditScheduledOrder: (com.example.model.ScheduledOrder) -> Unit = {},
    onDuplicateScheduledOrder: (com.example.model.ScheduledOrder) -> Unit = {},
    onUpdateScheduledOrderStatus: (com.example.model.ScheduledOrder, com.example.model.ScheduledOrderStatus, PaymentMethod) -> Unit = { _, _, _ -> },
    onCreateBonFromScheduledOrder: (com.example.model.ScheduledOrder) -> Unit = {},
    onScheduledFeedback: (String) -> Unit = {},
    themeSettings: AppThemeSettings = AppThemeSettings.defaults(),
    cabangId: String = "",
    lowPowerMode: Boolean = false,
    lowPowerAutoNote: String = "",
    opsIsSaving: Boolean = false,
    onToggleLowPowerMode: (Boolean) -> Unit = {},
    onSaveThemeSettings: (AppThemeSettings) -> Unit = {},
    onResetThemeColors: (Boolean) -> Unit = {},
    onLoadSampleData: () -> Unit = {},
    onDownloadBackupJson: () -> Unit = {},
    onWipeAllData: () -> Unit = {},
    isRebuildingSummaries: Boolean = false,
    onRebuildSummaries: () -> Unit = {},
    customers: List<CustomerRecord> = emptyList(),
    onSaveCustomer: (CustomerRecord?, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onDeleteCustomer: (String) -> Unit = {},
    suppliers: List<SupplierRecord> = emptyList(),
    onSaveSupplier: (SupplierRecord?, String, String, String, Long, String) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteSupplier: (String) -> Unit = {},
    stockItems: List<StockItem> = emptyList(),
    onSaveStockItem: (StockItem?, String, String, Int, Int, String) -> Unit = { _, _, _, _, _, _ -> },
    onAdjustStockQty: (StockItem, Int) -> Unit = { _, _ -> },
    onDeleteStockItem: (String) -> Unit = {},
    returns: List<ReturnRecord> = emptyList(),
    onRecordReturn: (String, Int, Long, PaymentMethod, String) -> Unit = { _, _, _, _, _ -> },
    discounts: List<DiscountPromo> = emptyList(),
    onSaveDiscount: (DiscountPromo?, String, DiscountMode, Long, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteDiscount: (String) -> Unit = {},
    dapurContent: (@Composable () -> Unit)? = null,
    mejaContent: (@Composable () -> Unit)? = null,
    resepContent: (@Composable () -> Unit)? = null,
    pembelianContent: (@Composable () -> Unit)? = null,
    labaRugiContent: (@Composable () -> Unit)? = null,
    pembatalanDiskonContent: (@Composable () -> Unit)? = null,
    pengaturanExtraContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val allowedTabs = remember(userRole) {
        KelolaSubTab.entries.filter { tab ->
            when (tab) {
                KelolaSubTab.TUTUP_KAS,
                KelolaSubTab.DAPUR,
                KelolaSubTab.MEJA,
                KelolaSubTab.PESANAN_TERJADWAL,
                KelolaSubTab.BON_FAKTUR,
                KelolaSubTab.UANG_LACI -> true
                KelolaSubTab.KASBON, KelolaSubTab.PINDAH_PRIBADI -> userRole.canManageDebtsAndTransfers
                KelolaSubTab.MENU_PRODUK,
                KelolaSubTab.RESEP,
                KelolaSubTab.PEMBELIAN,
                KelolaSubTab.PELANGGAN,
                KelolaSubTab.SUPPLIER,
                KelolaSubTab.STOK,
                KelolaSubTab.RETUR,
                KelolaSubTab.DISKON,
                KelolaSubTab.LABA_RUGI,
                KelolaSubTab.PEMBATALAN_DISKON,
                KelolaSubTab.KATEGORI,
                KelolaSubTab.PENGATURAN -> userRole.canManageCategoriesAndPlatforms
                KelolaSubTab.LOG_AKTIVITAS -> userRole.canViewActivityLogs
            }
        }
    }
    val activeTab = if (selectedTab in allowedTabs) selectedTab else KelolaSubTab.TUTUP_KAS

    val nonLabaTx = remember(allTransactions) {
        allTransactions.filter {
            !it.softDeleted &&
                (it.entryKindEnum == EntryKind.PINDAH_DANA || it.entryKindEnum == EntryKind.PRIBADI)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allowedTabs.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { onSelectTab(tab) },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("kelola_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                // Akses cepat Akun & Peran + Mode Gelap di menu Lainnya
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isStaffModeActive && onExitStaffMode != null) {
                        Button(
                            onClick = onExitStaffMode,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("lainnya_exit_staff_mode_button")
                        ) {
                            Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Kembali ke Mode ${realRoleLabel.ifBlank { "CEO/Owner" }}",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onOpenAccountManager,
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("lainnya_account_button")
                        ) {
                            Icon(Icons.Outlined.Group, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (userRole.canManageUsers) "Kelola Akun & Peran" else "Profil & Keluar",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onToggleDarkMode(!darkMode) },
                        shape = RoundedCornerShape(12.dp),
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("lainnya_dark_mode_button")
                    ) {
                        Icon(Icons.Outlined.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (darkMode) "Terang" else "Gelap", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (canUseStaffMode && !isStaffModeActive && onEnterStaffMode != null) {
                    Button(
                        onClick = onEnterStaffMode,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                            .heightIn(min = 48.dp)
                            .testTag("lainnya_staff_mode_button")
                    ) {
                        Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ganti ke Mode Staf",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        when (activeTab) {
            KelolaSubTab.TUTUP_KAS -> TutupKasSection(
                canViewFullHistory = userRole.canViewReportsAndHistory,
                todayDateKey = Formatters.todayDateKey(),
                cashInToday = todayTunaiInOut.first,
                cashOutToday = todayTunaiInOut.second,
                history = cashClosings,
                isSaving = isSaving,
                onSaveClosing = onSaveCashClosing,
                onPrintClosing = onPrintCashClosing,
                drawerInitialAmount = tutupKasModalAmount,
                drawerAdjustmentNetToday = tutupKasAdjustmentNet,
                drawerMovements = drawerMovements,
                canDeleteDrawerMovement = userRole == UserRole.CEO,
                onDeleteDrawerMovement = onDeleteDrawerMovement,
                onEditDrawerInitial = if (userRole.canManageDebtsAndTransfers || !(todayResolvedDrawerModal?.isExplicitForDate ?: false)) {
                    onEditDrawerInitial
                } else null,
                onAddToDrawer = if (userRole.canManageDebtsAndTransfers) onAddToDrawer else null,
                onTakeFromDrawer = if (userRole.canManageDebtsAndTransfers) onTakeFromDrawer else null,
                branchName = branchName,
                selectedDateKey = tutupKasDateKey,
                onSelectDateKey = if (userRole.canViewReportsAndHistory) onSelectTutupKasDateKey else null,
                isModalExplicitForDate = tutupKasModalExplicit,
                modalSourceDateKey = tutupKasModalSourceDateKey
            )

            KelolaSubTab.PESANAN_TERJADWAL -> PesananTerjadwalSection(
                userRole = userRole,
                branchName = branchName,
                orders = scheduledOrders,
                isSaving = scheduledIsSaving,
                onCreateNew = onCreateScheduledOrder,
                onEdit = onEditScheduledOrder,
                onDuplicate = onDuplicateScheduledOrder,
                onUpdateStatus = onUpdateScheduledOrderStatus,
                onCreateBon = onCreateBonFromScheduledOrder,
                onFeedback = onScheduledFeedback
            )

            KelolaSubTab.BON_FAKTUR -> BonFakturScreen(
                userRole = userRole,
                isStaffModeActive = isStaffModeActive,
                branchLabel = branchName,
                cabang = selectedCabang,
                invoices = bonInvoices,
                debts = debts,
                menus = menus,
                bankSettings = bonBankSettings,
                suggestedInvoiceNumber = bonSuggestedNumber,
                pendingPrefillDraft = bonPrefillDraft,
                onConsumePrefillDraft = onConsumeBonPrefillDraft,
                isSaving = bonIsSaving,
                onSaveInvoice = onSaveBon,
                onMarkSettled = onMarkBonSettled,
                onDeleteInvoice = onDeleteBon,
                onSaveBankSettings = onSaveBonBankSettings,
                onRefreshNumber = onRefreshBonNumber,
                onFeedback = onBonFeedback
            )

            KelolaSubTab.UANG_LACI -> UangLaciSection(
                uangLaciBalance = uangLaciBalance,
                drawerInitialAmount = drawerInitialAmount,
                drawerMovements = drawerMovements,
                balancesVisible = balancesVisible,
                onToggleBalances = onToggleBalances,
                canManageDrawer = userRole.canManageDebtsAndTransfers,
                canDeleteDrawerMovement = userRole == UserRole.CEO,
                onEditDrawerInitial = onEditDrawerInitial,
                onAddToDrawer = onAddToDrawer,
                onTakeFromDrawer = onTakeFromDrawer,
                onDeleteDrawerMovement = onDeleteDrawerMovement,
                onOpenTutupKas = { onSelectTab(KelolaSubTab.TUTUP_KAS) },
                onOpenPindahDana = if (userRole.canManageDebtsAndTransfers) {
                    { onSelectTab(KelolaSubTab.PINDAH_PRIBADI) }
                } else null,
                branchName = branchName,
                todayDateKey = Formatters.todayDateKey(),
                dailyModals = dailyDrawerModals,
                todayResolvedModal = todayResolvedDrawerModal,
                canStaffFillTodayOnce = !userRole.canManageDebtsAndTransfers,
                onEditModalForDate = onEditDrawerModalForDate
            )

            KelolaSubTab.MENU_PRODUK -> MenuProdukScreen(
                userRole = userRole,
                menus = menus,
                menuCosts = menuCosts,
                menuCategories = menuCategories,
                visibleCategories = visibleMenuCategories,
                salesOrders = salesOrders,
                isSaving = isSaving,
                saveError = menuFormError,
                onClearSaveError = onClearMenuFormError,
                onAddCategory = onAddMenuCategory,
                onUpdateCategory = onUpdateMenuCategory,
                onSaveMenu = onSaveMenu,
                onToggleAvailability = onToggleMenuAvailability,
                onToggleFavorite = onToggleMenuFavorite,
                onToggleBestSeller = onToggleMenuBestSeller,
                onDeleteMenu = onDeleteMenu,
                branchName = branchName,
                menuCabangOverrides = menuCabangOverrides,
                onSaveBranchOverride = onSaveBranchOverride,
                onLoadFullPhoto = onLoadFullMenuPhoto
            )

            KelolaSubTab.KASBON -> KasbonSection(
                debts = debts,
                isSaving = isSaving,
                onAddDebt = onAddDebt,
                onRecordPayment = onRecordDebtPayment,
                onDeleteDebt = onDeleteDebt,
                onPrintDebt = onPrintDebt
            )

            KelolaSubTab.PINDAH_PRIBADI -> PindahDanaSection(
                nonLabaTransactions = nonLabaTx,
                isSaving = isSaving,
                onTransfer = onTransfer,
                onPersonalCash = onPersonalCash,
                onPrintTransaction = onPrintTransaction,
                onDeleteTransaction = onDeleteTransaction,
                canTransferBetweenBranches = canTransferBetweenBranches,
                interBranchTransfers = interBranchTransfers,
                onOpenInterBranchTransfer = onOpenInterBranchTransfer,
                onSettleInterBranchTransfer = onSettleInterBranchTransfer
            )

            KelolaSubTab.KATEGORI -> InlineKategoriDanPlatformSection(
                categories = categories,
                platforms = platforms,
                isSaving = isSaving,
                onAddCategory = onAddCategory,
                onUpdateCategory = onUpdateCategory,
                onAddPlatform = onAddPlatform,
                onUpdatePlatform = onUpdatePlatform
            )

            KelolaSubTab.PELANGGAN -> PelangganSection(
                customers = customers,
                invoices = bonInvoices,
                onSave = onSaveCustomer,
                onDelete = onDeleteCustomer
            )

            KelolaSubTab.SUPPLIER -> SupplierSection(
                suppliers = suppliers,
                onSave = onSaveSupplier,
                onDelete = onDeleteSupplier
            )

            KelolaSubTab.STOK -> StokGudangSection(
                stockItems = stockItems,
                onSave = onSaveStockItem,
                onAdjustQty = onAdjustStockQty,
                onDelete = onDeleteStockItem
            )

            KelolaSubTab.RETUR -> ReturBarangSection(
                returns = returns,
                onCreateReturn = onRecordReturn
            )

            KelolaSubTab.DISKON -> DiskonPromoSection(
                discounts = discounts,
                onSave = onSaveDiscount,
                onDelete = onDeleteDiscount
            )

            KelolaSubTab.DAPUR -> dapurContent?.invoke()

            KelolaSubTab.MEJA -> mejaContent?.invoke()

            KelolaSubTab.RESEP -> resepContent?.invoke()

            KelolaSubTab.PEMBELIAN -> pembelianContent?.invoke()

            KelolaSubTab.LABA_RUGI -> labaRugiContent?.invoke()

            KelolaSubTab.PEMBATALAN_DISKON -> pembatalanDiskonContent?.invoke()

            KelolaSubTab.LOG_AKTIVITAS -> ActivityLogsSection(logs = activityLogs)

            KelolaSubTab.PENGATURAN -> PengaturanSection(
                userRole = userRole,
                cabangId = cabangId,
                currentTheme = themeSettings,
                lowPowerMode = lowPowerMode,
                lowPowerNote = lowPowerAutoNote,
                isSaving = opsIsSaving,
                onSaveTheme = onSaveThemeSettings,
                onResetTheme = onResetThemeColors,
                onToggleLowPowerMode = onToggleLowPowerMode,
                onLoadSampleData = onLoadSampleData,
                onDownloadBackup = onDownloadBackupJson,
                onWipeAllData = onWipeAllData,
                isRebuildingSummaries = isRebuildingSummaries,
                onRebuildSummaries = onRebuildSummaries,
                extraContent = pengaturanExtraContent
            )
        }
    }
}

@Composable
private fun InlineKategoriDanPlatformSection(
    categories: List<WarungCategory>,
    platforms: List<MakolPlatform>,
    isSaving: Boolean,
    onAddCategory: (String, TransactionType) -> Unit,
    onUpdateCategory: (categoryId: String, newName: String, hidden: Boolean) -> Unit,
    onAddPlatform: (String) -> Unit,
    onUpdatePlatform: (platformId: String, newName: String, hidden: Boolean) -> Unit
) {
    val palette = LocalWarungColors.current
    var selectedType by remember { mutableStateOf(TransactionType.PEMASUKAN) }
    var newName by remember { mutableStateOf("") }
    var editingCat by remember { mutableStateOf<WarungCategory?>(null) }
    var editName by remember { mutableStateOf("") }

    var newPlatformName by remember { mutableStateOf("") }
    var editingPlatform by remember { mutableStateOf<MakolPlatform?>(null) }
    var editPlatformName by remember { mutableStateOf("") }

    val filtered = remember(categories, selectedType) {
        categories.filter { it.transactionType == selectedType }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Kategori Transaksi",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Tambah, ubah nama, atau sembunyikan kategori pemasukan & pengeluaran.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { idx, type ->
                    SegmentedButton(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        shape = SegmentedButtonDefaults.itemShape(idx, TransactionType.entries.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = if (type == TransactionType.PEMASUKAN) palette.income else MaterialTheme.colorScheme.primary,
                            activeContentColor = PutihBersih
                        )
                    ) {
                        Text(type.label)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(40) },
                    placeholder = { Text("Tambah kategori ${selectedType.label.lowercase()}...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onAddCategory(newName.trim(), selectedType)
                            newName = ""
                        }
                    },
                    enabled = !isSaving && newName.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 54.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah kategori")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        items(filtered, key = { it.id }) { cat ->
            Surface(
                color = if (cat.hidden) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (cat.hidden) "Disembunyikan" else "Aktif saat catat transaksi",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cat.hidden) palette.expenseText else palette.incomeText
                        )
                    }
                    IconButton(
                        onClick = {
                            editingCat = cat
                            editName = cat.name
                        }
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Ubah nama kategori", modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { onUpdateCategory(cat.id, cat.name, !cat.hidden) }
                    ) {
                        Icon(
                            imageVector = if (cat.hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (cat.hidden) "Tampilkan" else "Sembunyikan",
                            tint = if (cat.hidden) palette.expense else palette.income,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Pengaturan Platform Makol (GoFood, GrabFood, ShopeeFood, dll)
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.DeliveryDining, contentDescription = null, tint = palette.goldAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Platform Makol (Makan Online)",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
            Text(
                text = "Tambah atau atur daftar platform pesan-antar yang muncul saat memilih kategori Makol.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newPlatformName,
                    onValueChange = { newPlatformName = it.take(40) },
                    placeholder = { Text("Contoh: MaximFood / Traveloka Eats") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newPlatformName.isNotBlank()) {
                            onAddPlatform(newPlatformName.trim())
                            newPlatformName = ""
                        }
                    },
                    enabled = !isSaving && newPlatformName.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 54.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah platform")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        items(platforms, key = { "plat_${it.id}" }) { plat ->
            Surface(
                color = if (plat.hidden) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = plat.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (plat.hidden) "Disembunyikan" else "Aktif untuk Makol",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (plat.hidden) palette.expenseText else palette.incomeText
                        )
                    }
                    IconButton(
                        onClick = {
                            editingPlatform = plat
                            editPlatformName = plat.name
                        }
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Ubah nama platform", modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { onUpdatePlatform(plat.id, plat.name, !plat.hidden) }
                    ) {
                        Icon(
                            imageVector = if (plat.hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (plat.hidden) "Tampilkan platform" else "Sembunyikan platform",
                            tint = if (plat.hidden) palette.expense else palette.income,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    editingCat?.let { target ->
        AlertDialog(
            onDismissRequest = { editingCat = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Ubah Nama Kategori") },
            text = {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it.take(40) },
                    label = { Text("Nama Kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editName.isNotBlank()) {
                            onUpdateCategory(target.id, editName.trim(), target.hidden)
                            editingCat = null
                        }
                    },
                    enabled = editName.isNotBlank() && !isSaving
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingCat = null }) { Text("Batal") }
            }
        )
    }

    editingPlatform?.let { target ->
        AlertDialog(
            onDismissRequest = { editingPlatform = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Ubah Nama Platform") },
            text = {
                OutlinedTextField(
                    value = editPlatformName,
                    onValueChange = { editPlatformName = it.take(40) },
                    label = { Text("Nama Platform") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editPlatformName.isNotBlank()) {
                            onUpdatePlatform(target.id, editPlatformName.trim(), target.hidden)
                            editingPlatform = null
                        }
                    },
                    enabled = editPlatformName.isNotBlank() && !isSaving
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingPlatform = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun ActivityLogsSection(logs: List<ActivityLogEntry>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Log Aktivitas (Khusus CEO)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Mencatat login, penambahan, perubahan, penghapusan, tutup kas, kasbon, dan cadangan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada aktivitas tercatat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(logs, key = { it.id }) { entry ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = 1.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = entry.action.replace('_', ' '),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            RoleBadgePill(role = entry.roleEnum)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = entry.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = buildString {
                                if (entry.cabangName.isNotBlank()) {
                                    append(entry.cabangName)
                                    append(" • ")
                                }
                                append(entry.actorName.ifBlank { entry.actorEmail })
                                append(" (${entry.actorEmail}) • ")
                                append(Formatters.formatDateTimeFromMillis(entry.timestampMillis))
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
