package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.outlined.AssignmentReturn
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TableRestaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ActivityLogEntry
import com.example.model.AppThemeSettings
import com.example.model.CashClosingRecord
import com.example.model.CustomerRecord
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.DiscountMode
import com.example.model.DiscountPromo
import com.example.model.DrawerMovement
import com.example.model.EntryKind
import com.example.model.InterBranchTransfer
import com.example.model.MakolPlatform
import com.example.model.MenuCabangOverride
import com.example.model.MenuCategory
import com.example.model.MenuItem
import com.example.model.PaymentMethod
import com.example.model.ReturnRecord
import com.example.model.SalesOrder
import com.example.model.StockItem
import com.example.model.SupplierRecord
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungCategory
import com.example.model.WarungTransaction
import com.example.ui.components.CollapsingHeaderLayout
import com.example.ui.components.LocalCompactLandscape
import com.example.ui.components.ModernAccent
import com.example.ui.components.ModernBadgePill
import com.example.ui.components.ModernEmptyCard
import com.example.ui.components.ModernGradientButton
import com.example.ui.components.ModernIconBadge
import com.example.ui.components.ModernListCard
import com.example.ui.components.ModernSectionHeroHeader
import com.example.ui.components.RoleBadgePill
import com.example.ui.components.rememberModernAccentColors
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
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
    HARI_PALING_RAMAI("Hari Paling Ramai"),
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
    lastBackupInfo: com.example.util.LastBackupInfo = com.example.util.LastBackupInfo(),
    includeReceiptPhotosInBackup: Boolean = true,
    isBackupBusy: Boolean = false,
    backupBusyMessage: String = "",
    onToggleIncludeReceiptPhotos: (Boolean) -> Unit = {},
    onSaveBackupToDrive: () -> Unit = {},
    onSaveBackupToFolder: () -> Unit = {},
    onRestoreBackupFromDrive: () -> Unit = {},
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
    hariPalingRamaiContent: (@Composable () -> Unit)? = null,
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
                KelolaSubTab.HARI_PALING_RAMAI,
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

    val lowPower = LocalLowPowerMode.current
    val compact = LocalCompactLandscape.current
    CollapsingHeaderLayout(
        modifier = modifier.fillMaxSize(),
        resetKey = activeTab,
        pinnedContent = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (lowPower) 0.dp else 2.dp,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    allowedTabs.forEach { tab ->
                        val (tabIcon, tabAccent) = kelolaTabVisual(tab)
                        val colors = rememberModernAccentColors(tabAccent)
                        val isSelected = activeTab == tab
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) colors.start else colors.tintBg,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) PutihBersih.copy(alpha = 0.22f) else colors.tintContent.copy(alpha = 0.20f)
                            ),
                            shadowElevation = if (isSelected && !lowPower) 2.dp else 0.dp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectTab(tab) }
                                .testTag("kelola_tab_${tab.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .then(
                                        if (isSelected) Modifier.background(Brush.horizontalGradient(listOf(colors.start, colors.end)))
                                        else Modifier
                                    )
                                    .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 8.dp else 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = tabIcon,
                                    contentDescription = null,
                                    tint = if (isSelected) PutihBersih else colors.tintContent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = if (compact) 12.sp else 12.5.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                                    ),
                                    color = if (isSelected) PutihBersih else colors.tintContent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        collapsibleContent = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Akses cepat Akun & Peran + Mode Gelap di menu Lainnya (ikut mengempis saat digulir)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isStaffModeActive && onExitStaffMode != null) {
                        ModernGradientButton(
                            label = "Kembali ke Mode ${realRoleLabel.ifBlank { "CEO/Owner" }}",
                            icon = Icons.Outlined.LockOpen,
                            accent = ModernAccent.BRAND,
                            testTag = "lainnya_exit_staff_mode_button",
                            modifier = Modifier.weight(1f),
                            onClick = onExitStaffMode
                        )
                    } else {
                        val accColors = rememberModernAccentColors(ModernAccent.INDIGO)
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = accColors.tintBg,
                            border = BorderStroke(1.dp, accColors.tintContent.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .clickable(onClick = onOpenAccountManager)
                                .testTag("lainnya_account_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Outlined.Group, contentDescription = null, tint = accColors.tintContent, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (userRole.canManageUsers) "Kelola Akun & Peran" else "Profil & Keluar",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                    color = accColors.tintContent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    val modeColors = rememberModernAccentColors(if (darkMode) ModernAccent.AMBER else ModernAccent.SLATE)
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = modeColors.tintBg,
                        border = BorderStroke(1.dp, modeColors.tintContent.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .clickable { onToggleDarkMode(!darkMode) }
                            .testTag("lainnya_dark_mode_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = modeColors.tintContent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (darkMode) "Terang" else "Gelap",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                color = modeColors.tintContent
                            )
                        }
                    }
                }

                if (canUseStaffMode && !isStaffModeActive && onEnterStaffMode != null) {
                    ModernGradientButton(
                        label = "Ganti ke Mode Staf",
                        icon = Icons.Outlined.Badge,
                        accent = ModernAccent.TEAL,
                        testTag = "lainnya_staff_mode_button",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        onClick = onEnterStaffMode
                    )
                }
            }
            }
        },
        content = {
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

            KelolaSubTab.HARI_PALING_RAMAI -> hariPalingRamaiContent?.invoke()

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
                lastBackupInfo = lastBackupInfo,
                includeReceiptPhotosInBackup = includeReceiptPhotosInBackup,
                isBackupBusy = isBackupBusy,
                backupBusyMessage = backupBusyMessage,
                onToggleIncludeReceiptPhotos = onToggleIncludeReceiptPhotos,
                onSaveBackupToDrive = onSaveBackupToDrive,
                onSaveBackupToFolder = onSaveBackupToFolder,
                onRestoreBackupFromDrive = onRestoreBackupFromDrive,
                extraContent = pengaturanExtraContent
            )
        }
    })
}

private fun kelolaTabVisual(tab: KelolaSubTab): Pair<ImageVector, ModernAccent> = when (tab) {
    KelolaSubTab.TUTUP_KAS -> Icons.Outlined.LockClock to ModernAccent.PURPLE
    KelolaSubTab.DAPUR -> Icons.Outlined.Kitchen to ModernAccent.ROSE
    KelolaSubTab.MEJA -> Icons.Outlined.TableRestaurant to ModernAccent.AMBER
    KelolaSubTab.PESANAN_TERJADWAL -> Icons.AutoMirrored.Outlined.EventNote to ModernAccent.TEAL
    KelolaSubTab.BON_FAKTUR -> Icons.Outlined.Description to ModernAccent.TERRACOTTA
    KelolaSubTab.UANG_LACI -> Icons.Outlined.AccountBalanceWallet to ModernAccent.TEAL
    KelolaSubTab.MENU_PRODUK -> Icons.Outlined.RestaurantMenu to ModernAccent.INDIGO
    KelolaSubTab.RESEP -> Icons.AutoMirrored.Outlined.MenuBook to ModernAccent.EMERALD
    KelolaSubTab.PEMBELIAN -> Icons.Outlined.ShoppingBag to ModernAccent.BLUE
    KelolaSubTab.PELANGGAN -> Icons.Outlined.People to ModernAccent.INDIGO
    KelolaSubTab.SUPPLIER -> Icons.Outlined.LocalShipping to ModernAccent.AMBER
    KelolaSubTab.STOK -> Icons.Outlined.Inventory2 to ModernAccent.TEAL
    KelolaSubTab.RETUR -> Icons.AutoMirrored.Outlined.AssignmentReturn to ModernAccent.ROSE
    KelolaSubTab.DISKON -> Icons.Outlined.Percent to ModernAccent.EMERALD
    KelolaSubTab.LABA_RUGI -> Icons.Outlined.Assessment to ModernAccent.PURPLE
    KelolaSubTab.HARI_PALING_RAMAI -> Icons.Outlined.CalendarMonth to ModernAccent.AMBER
    KelolaSubTab.PEMBATALAN_DISKON -> Icons.Outlined.ReportProblem to ModernAccent.TERRACOTTA
    KelolaSubTab.KASBON -> Icons.Outlined.CreditScore to ModernAccent.AMBER
    KelolaSubTab.PINDAH_PRIBADI -> Icons.Outlined.SwapHoriz to ModernAccent.BLUE
    KelolaSubTab.KATEGORI -> Icons.Outlined.Category to ModernAccent.INDIGO
    KelolaSubTab.LOG_AKTIVITAS -> Icons.Outlined.History to ModernAccent.SLATE
    KelolaSubTab.PENGATURAN -> Icons.Outlined.Settings to ModernAccent.SLATE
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
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ModernSectionHeroHeader(
                title = "Kategori & Platform",
                subtitle = "Atur kategori pemasukan, pengeluaran & platform Makol.",
                icon = Icons.Outlined.Category,
                accent = ModernAccent.INDIGO,
                badgeText = "${categories.size} kat • ${platforms.size} plat"
            )
        }

        item {
            ModernListCard(accent = if (selectedType == TransactionType.PEMASUKAN) ModernAccent.EMERALD else ModernAccent.TERRACOTTA, showStrip = false) {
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
                    ModernGradientButton(
                        label = "Tambah",
                        icon = Icons.Outlined.Add,
                        accent = if (selectedType == TransactionType.PEMASUKAN) ModernAccent.EMERALD else ModernAccent.TERRACOTTA,
                        enabled = !isSaving && newName.isNotBlank(),
                        onClick = {
                            if (newName.isNotBlank()) {
                                onAddCategory(newName.trim(), selectedType)
                                newName = ""
                            }
                        }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { cat ->
            val accent = when {
                cat.hidden -> ModernAccent.SLATE
                selectedType == TransactionType.PEMASUKAN -> ModernAccent.EMERALD
                else -> ModernAccent.TERRACOTTA
            }
            ModernListCard(accent = accent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModernIconBadge(icon = Icons.Outlined.Category, accent = accent, sizeDp = 38)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        ModernBadgePill(
                            label = if (cat.hidden) "Disembunyikan" else "Aktif saat catat transaksi",
                            accent = if (cat.hidden) ModernAccent.TERRACOTTA else ModernAccent.EMERALD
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
                            imageVector = if (cat.hidden) Icons.Outlined.DoNotDisturbOn else Icons.Outlined.CheckCircle,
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
            Spacer(modifier = Modifier.height(6.dp))
            ModernSectionHeroHeader(
                title = "Platform Makol (Makan Online)",
                subtitle = "Daftar platform pesan-antar untuk kategori Makol.",
                icon = Icons.Outlined.DeliveryDining,
                accent = ModernAccent.AMBER,
                badgeText = "${platforms.size} platform"
            )
        }

        item {
            ModernListCard(accent = ModernAccent.AMBER, showStrip = false) {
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
                    ModernGradientButton(
                        label = "Tambah",
                        icon = Icons.Outlined.Add,
                        accent = ModernAccent.AMBER,
                        enabled = !isSaving && newPlatformName.isNotBlank(),
                        onClick = {
                            if (newPlatformName.isNotBlank()) {
                                onAddPlatform(newPlatformName.trim())
                                newPlatformName = ""
                            }
                        }
                    )
                }
            }
        }

        items(platforms, key = { "plat_${it.id}" }) { plat ->
            val accent = if (plat.hidden) ModernAccent.SLATE else ModernAccent.AMBER
            ModernListCard(accent = accent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModernIconBadge(icon = Icons.Outlined.DeliveryDining, accent = accent, sizeDp = 38)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = plat.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        ModernBadgePill(
                            label = if (plat.hidden) "Disembunyikan" else "Aktif untuk Makol",
                            accent = if (plat.hidden) ModernAccent.TERRACOTTA else ModernAccent.EMERALD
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
                            imageVector = if (plat.hidden) Icons.Outlined.DoNotDisturbOn else Icons.Outlined.CheckCircle,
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
                    shape = RoundedCornerShape(14.dp),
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
                    shape = RoundedCornerShape(14.dp),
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
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ModernSectionHeroHeader(
                title = "Log Aktivitas (CEO)",
                subtitle = "Jejak login, transaksi, tutup kas, kasbon, dan cadangan.",
                icon = Icons.Outlined.History,
                accent = ModernAccent.SLATE,
                badgeText = "${logs.size} log"
            )
        }

        if (logs.isEmpty()) {
            item {
                ModernEmptyCard(
                    icon = Icons.Outlined.History,
                    title = "Belum ada aktivitas",
                    subtitle = "Semua aktivitas penting akan otomatis tercatat di sini.",
                    accent = ModernAccent.SLATE
                )
            }
        } else {
            items(logs, key = { it.id }) { entry ->
                val accent = when {
                    entry.action.contains("HAPUS", ignoreCase = true) || entry.action.contains("DELETE", ignoreCase = true) -> ModernAccent.TERRACOTTA
                    entry.action.contains("TAMBAH", ignoreCase = true) || entry.action.contains("ADD", ignoreCase = true) -> ModernAccent.EMERALD
                    entry.action.contains("LOGIN", ignoreCase = true) -> ModernAccent.BLUE
                    else -> ModernAccent.INDIGO
                }
                ModernListCard(accent = accent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ModernBadgePill(
                            label = entry.action.replace('_', ' '),
                            accent = accent
                        )
                        RoleBadgePill(role = entry.roleEnum)
                    }
                    Text(
                        text = entry.detail,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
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
