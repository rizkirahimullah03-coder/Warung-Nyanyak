package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.data.PosGateway
import com.example.model.AccessStatus
import com.example.model.DefaultMenuCategories
import com.example.model.DiscountMode
import com.example.model.EntryKind
import com.example.model.FeeInputMode
import com.example.model.MenuCategory
import com.example.model.MenuItem
import com.example.model.OrderItemLine
import com.example.model.OrderPaymentSplit
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.PaymentMethod
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WARUNG_ID
import com.example.model.WarungTransaction
import com.example.model.WarungUser
import com.example.ui.components.KasirCartSheet
import com.example.ui.components.KasirOrderPanel
import com.example.ui.screens.KasirScreen
import com.example.ui.screens.KelolaScreen
import com.example.ui.screens.KelolaSubTab
import com.example.ui.screens.MenuProdukScreen
import com.example.ui.theme.KasWarungTheme
import com.example.util.Formatters
import com.example.viewmodel.PosAnalytics
import com.example.viewmodel.PosViewModel
import com.example.viewmodel.ReportPeriod
import com.example.viewmodel.WarungViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class MenuAndKasirFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun menuValidation_rejectsBlankNameAndZeroPrice() {
        val gateway = FakePosGateway()
        val accessFlow = MutableStateFlow<AccessStatus>(
            AccessStatus.Authorized(
                currentUser = WarungUser(
                    id = "ceo@warung.test",
                    email = "ceo@warung.test",
                    role = UserRole.CEO.value,
                    displayName = "CEO Nyanyak",
                    active = true
                ),
                role = UserRole.CEO
            )
        )
        val viewModel = PosViewModel(gateway, accessFlow)

        composeRule.setContent {
            KasWarungTheme {
                val menus by viewModel.menusState.collectAsState()
                val menuCosts by viewModel.menuCostsState.collectAsState()
                val menuCategories by viewModel.menuCategoriesState.collectAsState()
                val orders by viewModel.salesOrdersState.collectAsState()
                val isSaving by viewModel.isSaving.collectAsState()
                val menuFormError by viewModel.menuFormError.collectAsState()

                MenuProdukScreen(
                    userRole = UserRole.CEO,
                    menus = menus,
                    menuCosts = menuCosts,
                    menuCategories = menuCategories,
                    visibleCategories = viewModel.visibleMenuCategories(menuCategories),
                    salesOrders = orders,
                    isSaving = isSaving,
                    saveError = menuFormError,
                    onClearSaveError = viewModel::clearMenuFormError,
                    onAddCategory = viewModel::addMenuCategory,
                    onUpdateCategory = viewModel::updateMenuCategory,
                    onSaveMenu = viewModel::saveMenuItem,
                    onToggleAvailability = viewModel::toggleMenuAvailability,
                    onToggleFavorite = viewModel::toggleMenuFavorite,
                    onToggleBestSeller = viewModel::toggleMenuBestSeller,
                    onDeleteMenu = viewModel::deleteMenuItem
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("add_first_menu_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("save_menu_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_form_error").assertIsDisplayed()
        composeRule.onNodeWithText("Nama menu tidak boleh kosong.").assertIsDisplayed()

        composeRule.onNodeWithTag("menu_name_input").performScrollTo().performTextInput("Nasi Uduk")
        composeRule.onNodeWithTag("save_menu_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_form_error").assertIsDisplayed()
        composeRule.onNodeWithText("Harga jual harus diisi angka lebih dari Rp 0.").assertIsDisplayed()
        assertTrue(gateway.menusFlow.value.isEmpty())
    }

    @Test
    fun endToEnd_tambahMenu_ubahHarga_tandaiHabis_jualKasir_masukPemasukanDanSaldo_hapusMenu() {
        val gateway = FakePosGateway()
        val accessFlow = MutableStateFlow<AccessStatus>(
            AccessStatus.Authorized(
                currentUser = WarungUser(
                    id = "ceo@warung.test",
                    email = "ceo@warung.test",
                    role = UserRole.CEO.value,
                    displayName = "CEO Nyanyak",
                    active = true
                ),
                role = UserRole.CEO
            )
        )
        val viewModel = PosViewModel(gateway, accessFlow)

        composeRule.setContent {
            PosAndMenuHarness(viewModel = viewModel, userRole = UserRole.CEO)
        }
        composeRule.waitForIdle()

        // 1. Awal kosong, lalu Tambah Menu
        composeRule.onNodeWithText("Belum ada menu").assertIsDisplayed()
        composeRule.onNodeWithTag("add_first_menu_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("menu_name_input").performScrollTo().performTextInput("Nasi Ayam Geprek")
        composeRule.onNodeWithTag("menu_sell_price_input").performScrollTo().performTextInput("20000")
        composeRule.onNodeWithTag("menu_cost_price_input").performScrollTo().performTextInput("12000")
        composeRule.onNodeWithTag("save_menu_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        val savedMenu = gateway.menusFlow.value.single()
        assertEquals("Nasi Ayam Geprek", savedMenu.name)
        assertEquals(20_000L, savedMenu.sellPrice)
        assertEquals(12_000L, gateway.menuCostsFlow.value[savedMenu.id])

        // Muncul langsung di Menu dan di Kasir tanpa reload
        composeRule.onNodeWithText("Nasi Ayam Geprek").assertIsDisplayed()
        composeRule.onNodeWithText("Rp 20.000").assertIsDisplayed()

        composeRule.onNodeWithTag("switch_to_kasir").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("kasir_menu_tile_${savedMenu.id}").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("Rp 20.000").assertIsDisplayed()

        // 2. Ubah Harga Menu menjadi Rp 22.000
        composeRule.onNodeWithTag("switch_to_menu").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_menu_${savedMenu.id}").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("menu_sell_price_input").performScrollTo().performTextReplacement("22000")
        composeRule.onNodeWithTag("save_menu_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(22_000L, gateway.menusFlow.value.single().sellPrice)
        composeRule.onNodeWithText("Rp 22.000").assertIsDisplayed()

        // 3. Tandai Habis -> abu-abu & nonaktif di Kasir -> kembalikan Tersedia
        composeRule.onNodeWithTag("toggle_available_${savedMenu.id}").performClick()
        composeRule.waitForIdle()
        assertEquals(false, gateway.menusFlow.value.single().available)
        composeRule.onAllNodesWithText("Habis").assertCountEquals(2)

        composeRule.onNodeWithTag("switch_to_kasir").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("kasir_menu_tile_${savedMenu.id}").assertIsNotEnabled()
        composeRule.onNodeWithText("HABIS").assertIsDisplayed()

        composeRule.onNodeWithTag("switch_to_menu").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_available_${savedMenu.id}").performClick()
        composeRule.waitForIdle()
        assertEquals(true, gateway.menusFlow.value.single().available)

        // 4. Jual 2 porsi lewat Kasir -> bayar Tunai Rp 50.000 -> kembalian Rp 6.000
        composeRule.onNodeWithTag("switch_to_kasir").performClick()
        composeRule.waitForIdle()
        val tile = composeRule.onNodeWithTag("kasir_menu_tile_${savedMenu.id}")
        tile.assertIsEnabled()
        tile.performClick()
        composeRule.waitForIdle()
        tile.performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("kasir_cart_bar").assertIsDisplayed()
        composeRule.onNodeWithText("2 item di keranjang").assertIsDisplayed()
        composeRule.onNodeWithText("Rp 44.000").assertIsDisplayed()

        composeRule.onNodeWithTag("open_kasir_cart_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("kasir_cash_received_input").performScrollTo().performTextInput("50000")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Rp 6.000").assertIsDisplayed()

        composeRule.onNodeWithTag("kasir_pay_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // 5. Cek pesanan, pemasukan, saldo dompet, dan laporan laba kotor
        val paidOrder = gateway.ordersFlow.value.single()
        assertEquals(OrderStatus.PAID, paidOrder.orderStatusEnum)
        assertEquals(44_000L, paidOrder.finalTotal)
        assertEquals(50_000L, paidOrder.paidAmount)
        assertEquals(6_000L, paidOrder.changeAmount)
        assertEquals(PaymentMethod.TUNAI.label, paidOrder.paymentMethod)

        val recordedTx = gateway.transactionsFlow.value.single()
        assertEquals(TransactionType.PEMASUKAN, recordedTx.transactionType)
        assertEquals(EntryKind.OPERASIONAL, recordedTx.entryKindEnum)
        assertEquals("Makanan", recordedTx.category)
        assertEquals(PaymentMethod.TUNAI, recordedTx.paymentMethodEnum)
        assertEquals(44_000L, recordedTx.amount)

        val summary = WarungViewModel.calculateDashboardSummary(
            transactions = gateway.transactionsFlow.value,
            todayKey = Formatters.todayDateKey()
        )
        assertEquals(44_000L, summary.pemasukanHariIni)
        assertEquals(0L, summary.pengeluaranHariIni)
        assertEquals(44_000L, summary.labaHariIni)
        assertEquals(44_000L, summary.wallets.tunai)
        assertEquals(44_000L, summary.wallets.total)

        val report = PosAnalytics.buildSalesReport(
            orders = gateway.ordersFlow.value,
            menuCosts = gateway.menuCostsFlow.value,
            period = ReportPeriod.HARIAN,
            selectedDateKey = Formatters.todayDateKey(),
            selectedMonthYear = 2026 to 11,
            selectedYear = 2026
        )
        assertEquals(1, report.paidOrdersCount)
        assertEquals(2, report.totalItemsSold)
        assertEquals(44_000L, report.netRevenue)
        assertEquals(24_000L, report.totalCost)
        assertEquals(20_000L, report.grossProfit)

        // 6. Hapus Menu -> hilang dari Menu dan Kasir
        composeRule.onNodeWithTag("switch_to_menu").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("delete_menu_${savedMenu.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_menu_button").performClick()
        composeRule.waitForIdle()

        assertTrue(gateway.menusFlow.value.isEmpty())
        composeRule.onNodeWithText("Belum ada menu").assertIsDisplayed()

        composeRule.onNodeWithTag("switch_to_kasir").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithText("Nasi Ayam Geprek").fetchSemanticsNodes().size)
    }

    @Test
    fun stafRole_hidesMenuCostsAndKelolaMenu_butAllowsKasirCheckout() {
        val gateway = FakePosGateway()
        gateway.menusFlow.value = listOf(
            MenuItem(
                id = "menu_1",
                name = "Es Teh Manis",
                category = "Minuman",
                sellPrice = 5_000L,
                available = true
            )
        )
        gateway.menuCostsFlow.value = mapOf("menu_1" to 1_500L)

        val accessFlow = MutableStateFlow<AccessStatus>(
            AccessStatus.Authorized(
                currentUser = WarungUser(
                    id = "staf@warung.test",
                    email = "staf@warung.test",
                    role = UserRole.STAF.value,
                    displayName = "Kasir Siti",
                    active = true
                ),
                role = UserRole.STAF
            )
        )
        val viewModel = PosViewModel(gateway, accessFlow)

        composeRule.setContent {
            var showKelola by remember { mutableStateOf(true) }
            KasWarungTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { showKelola = !showKelola },
                            modifier = Modifier.testTag("toggle_staf_view")
                        ) {
                            Text(if (showKelola) "Ke Kasir" else "Ke Kelola")
                        }
                    }
                    if (showKelola) {
                        KelolaScreen(
                            userRole = UserRole.STAF,
                            darkMode = false,
                            selectedTab = KelolaSubTab.TUTUP_KAS,
                            onSelectTab = {},
                            onToggleDarkMode = {},
                            onOpenAccountManager = {},
                            todayTunaiInOut = 0L to 0L,
                            cashClosings = emptyList(),
                            debts = emptyList(),
                            allTransactions = emptyList(),
                            categories = emptyList(),
                            platforms = emptyList(),
                            activityLogs = emptyList(),
                            isSaving = false,
                            onSaveCashClosing = { _, _, _, _, _, _, _ -> },
                            onPrintCashClosing = {},
                            onAddDebt = { _, _, _, _, _, _, _, _, _ -> },
                            onRecordDebtPayment = { _, _, _, _, _ -> },
                            onDeleteDebt = {},
                            onPrintDebt = {},
                            onTransfer = { _, _, _, _, _, _ -> },
                            onPersonalCash = { _, _, _, _, _, _ -> },
                            onPrintTransaction = {},
                            onDeleteTransaction = {},
                            onAddCategory = { _, _ -> },
                            onUpdateCategory = { _, _, _ -> },
                            onAddPlatform = {},
                            onUpdatePlatform = { _, _, _ -> },
                            menus = viewModel.menusState.collectAsState().value,
                            menuCosts = viewModel.menuCostsState.collectAsState().value,
                            menuCategories = viewModel.menuCategoriesState.collectAsState().value,
                            visibleMenuCategories = viewModel.visibleMenuCategories(emptyList()),
                            salesOrders = viewModel.salesOrdersState.collectAsState().value,
                            onAddMenuCategory = viewModel::addMenuCategory,
                            onUpdateMenuCategory = viewModel::updateMenuCategory,
                            onSaveMenu = viewModel::saveMenuItem,
                            onToggleMenuAvailability = viewModel::toggleMenuAvailability,
                            onToggleMenuFavorite = viewModel::toggleMenuFavorite,
                            onToggleMenuBestSeller = viewModel::toggleMenuBestSeller,
                            onDeleteMenu = viewModel::deleteMenuItem
                        )
                    } else {
                        PosAndMenuHarness(viewModel = viewModel, userRole = UserRole.STAF, startOnKasir = true)
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Staf tidak melihat tab Menu Produk dan tidak menerima harga modal
        composeRule.onNodeWithTag("kelola_tab_menu_produk").assertDoesNotExist()
        assertTrue(viewModel.menuCostsState.value.isEmpty())

        // Staf bisa jual lewat Kasir dan menerima pesan "Tersimpan"
        composeRule.onNodeWithTag("toggle_staf_view").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("kasir_manage_menu_button").assertDoesNotExist()
        composeRule.onNodeWithTag("kasir_menu_tile_menu_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_kasir_cart_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("kasir_pay_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("Tersimpan", viewModel.actionMessage.value)
        assertEquals("Minuman", gateway.transactionsFlow.value.single().category)
        assertEquals(5_000L, gateway.transactionsFlow.value.single().amount)
    }

    @Test
    fun editableQtyField_supportsTypingMultiDigitTwentySequentially() {
        val initialItem = OrderItemLine(
            menuId = "m3",
            menuName = "Ayam Penyet",
            qty = 1,
            unitSellPrice = 15_000L
        )
        composeRule.setContent {
            KasWarungTheme {
                var items by remember { mutableStateOf(listOf(initialItem)) }
                KasirOrderPanel(
                    cartItems = items,
                    totalCartCount = items.sumOf { it.qty },
                    cartSubtotal = items.sumOf { it.lineTotal },
                    onUpdateQty = { key, delta ->
                        items = items.mapNotNull { line ->
                            if (line.cartKey != key) line
                            else {
                                val next = line.qty + delta
                                if (next <= 0) null else line.copy(qty = next)
                            }
                        }
                    },
                    onSetQty = { key, newQty ->
                        items = items.map { if (it.cartKey == key) it.copy(qty = newQty) else it }
                    },
                    onUpdateItemNote = { _, _ -> },
                    onClearCart = { items = emptyList() },
                    onHoldOrDraft = {},
                    onCheckout = {}
                )
            }
        }

        val input = composeRule.onNodeWithTag("kasir_split_qty_input_m3")
        input.performClick()
        input.performTextClearance()
        composeRule.waitForIdle()
        // Mid-edit empty input must NOT delete item or mutate subtotal to 0
        assertTrue(composeRule.onAllNodesWithText("Ayam Penyet", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Rp 15.000", substring = true).fetchSemanticsNodes().isNotEmpty())
        input.performTextInput("2")
        composeRule.waitForIdle()
        input.performTextInput("0")
        composeRule.waitForIdle()
        // Subtotal should not update before Done/focus-loss
        assertTrue(composeRule.onAllNodesWithText("Rp 15.000", substring = true).fetchSemanticsNodes().isNotEmpty())
        input.performImeAction()
        composeRule.waitForIdle()

        input.assertTextEquals("20")
        assertTrue(composeRule.onAllNodesWithText("Rp 300.000", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun editableQtyField_focusThenTypeTwenty_replacesInitialOneDirectly() {
        val initialItem = OrderItemLine(
            menuId = "m4",
            menuName = "Es Teh",
            qty = 1,
            unitSellPrice = 5_000L
        )
        composeRule.setContent {
            KasWarungTheme {
                var items by remember { mutableStateOf(listOf(initialItem)) }
                KasirOrderPanel(
                    cartItems = items,
                    totalCartCount = items.sumOf { it.qty },
                    cartSubtotal = items.sumOf { it.lineTotal },
                    onUpdateQty = { key, delta ->
                        items = items.mapNotNull { line ->
                            if (line.cartKey != key) line
                            else {
                                val next = line.qty + delta
                                if (next <= 0) null else line.copy(qty = next)
                            }
                        }
                    },
                    onSetQty = { key, newQty ->
                        items = items.map { if (it.cartKey == key) it.copy(qty = newQty) else it }
                    },
                    onUpdateItemNote = { _, _ -> },
                    onClearCart = { items = emptyList() },
                    onHoldOrDraft = {},
                    onCheckout = {}
                )
            }
        }

        val input = composeRule.onNodeWithTag("kasir_split_qty_input_m4")
        input.performTextReplacement("20")
        input.performImeAction()
        composeRule.waitForIdle()
        input.assertTextEquals("20")
        assertTrue(composeRule.onAllNodesWithText("Rp 100.000", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun editableQtyField_emptyOrZeroOnCommit_restoresPreviousQty() {
        val initialItem = OrderItemLine(
            menuId = "m5",
            menuName = "Mie Goreng",
            qty = 4,
            unitSellPrice = 10_000L
        )
        composeRule.setContent {
            KasWarungTheme {
                var items by remember { mutableStateOf(listOf(initialItem)) }
                KasirOrderPanel(
                    cartItems = items,
                    totalCartCount = items.sumOf { it.qty },
                    cartSubtotal = items.sumOf { it.lineTotal },
                    onUpdateQty = { _, _ -> },
                    onSetQty = { key, newQty ->
                        items = items.map { if (it.cartKey == key) it.copy(qty = newQty) else it }
                    },
                    onUpdateItemNote = { _, _ -> },
                    onClearCart = { items = emptyList() },
                    onHoldOrDraft = {},
                    onCheckout = {}
                )
            }
        }

        val input = composeRule.onNodeWithTag("kasir_split_qty_input_m5")
        input.performClick()
        input.performTextClearance()
        input.performImeAction()
        composeRule.waitForIdle()
        input.assertTextEquals("4")
        assertTrue(composeRule.onAllNodesWithText("Rp 40.000", substring = true).fetchSemanticsNodes().isNotEmpty())
    }
}

@Composable
private fun PosAndMenuHarness(
    viewModel: PosViewModel,
    userRole: UserRole,
    startOnKasir: Boolean = false
) {
    var onKasirTab by remember { mutableStateOf(startOnKasir) }
    var showCartSheet by remember { mutableStateOf(false) }

    val menus by viewModel.menusState.collectAsState()
    val menuCosts by viewModel.menuCostsState.collectAsState()
    val menuCategories by viewModel.menuCategoriesState.collectAsState()
    val visibleCats = viewModel.visibleMenuCategories(menuCategories)
    val cartItems by viewModel.cartItems.collectAsState()
    val editingDraft by viewModel.editingDraftOrder.collectAsState()
    val orders by viewModel.salesOrdersState.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val menuFormError by viewModel.menuFormError.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onKasirTab = false },
                modifier = Modifier.testTag("switch_to_menu")
            ) { Text("Menu") }
            Button(
                onClick = { onKasirTab = true },
                modifier = Modifier.testTag("switch_to_kasir")
            ) { Text("Kasir") }
        }

        if (onKasirTab) {
            KasirScreen(
                userRole = userRole,
                menus = menus,
                visibleMenuCategories = visibleCats,
                cartItems = cartItems,
                editingDraftOrder = editingDraft,
                salesOrders = orders,
                onAddToCart = viewModel::addToCart,
                onClearDraft = viewModel::clearCart,
                onOpenCartSheet = { showCartSheet = true },
                onOpenOrdersSheet = {},
                onOpenMenuProduk = { onKasirTab = false }
            )
        } else {
            MenuProdukScreen(
                userRole = userRole,
                menus = menus,
                menuCosts = menuCosts,
                menuCategories = menuCategories,
                visibleCategories = visibleCats,
                salesOrders = orders,
                isSaving = isSaving,
                saveError = menuFormError,
                onClearSaveError = viewModel::clearMenuFormError,
                onAddCategory = viewModel::addMenuCategory,
                onUpdateCategory = viewModel::updateMenuCategory,
                onSaveMenu = viewModel::saveMenuItem,
                onToggleAvailability = viewModel::toggleMenuAvailability,
                onToggleFavorite = viewModel::toggleMenuFavorite,
                onToggleBestSeller = viewModel::toggleMenuBestSeller,
                onDeleteMenu = viewModel::deleteMenuItem
            )
        }
    }

    if (showCartSheet) {
        KasirCartSheet(
            userRole = userRole,
            cartItems = cartItems,
            editingDraft = editingDraft,
            visiblePlatforms = listOf("GoFood", "GrabFood", "ShopeeFood"),
            isSaving = isSaving,
            onUpdateQty = viewModel::updateCartItemQty,
            onUpdateItemNote = viewModel::updateCartItemNote,
            onAddPlatform = { _, _ -> },
            onSaveDraft = { ot, tbl, plat, fee, fMode, fVal, pick, dp, dMode, dVal, dAmt, sub, tot, note, lampiranIds ->
                viewModel.saveDraftOrder(
                    ot, tbl, plat, fee, fMode, fVal, pick, dp, dMode, dVal, dAmt, sub, tot, note, lampiranIds
                ) {
                    showCartSheet = false
                }
            },
            onCompletePayment = { ot, tbl, plat, fee, fMode, fVal, pick, dp, dMode, dVal, dAmt, sub, tot, paid, chg, lbl, splits, note, lampiranIds ->
                viewModel.completeOrderPayment(
                    ot, tbl, plat, fee, fMode, fVal, pick, dp, dMode, dVal, dAmt, sub, tot, paid, chg, lbl, splits, note, lampiranIds
                ) {
                    showCartSheet = false
                }
            },
            onDismiss = { showCartSheet = false }
        )
    }
}

private class FakePosGateway : PosGateway {
    private var nextId = 1

    val categoriesFlow = MutableStateFlow(
        DefaultMenuCategories.initial.mapIndexed { idx, name ->
            MenuCategory(
                id = "cat_${idx + 1}",
                warungId = WARUNG_ID,
                name = name,
                hidden = false,
                sortOrder = idx + 1
            )
        }
    )
    val menusFlow = MutableStateFlow<List<MenuItem>>(emptyList())
    val menuCostsFlow = MutableStateFlow<Map<String, Long>>(emptyMap())
    val ordersFlow = MutableStateFlow<List<SalesOrder>>(emptyList())
    val transactionsFlow = MutableStateFlow<List<WarungTransaction>>(emptyList())

    override suspend fun ensureDefaultMenuCategoriesIfNeeded() = Unit

    override fun observeMenuCategories(): Flow<List<MenuCategory>> = categoriesFlow

    override fun observeMenus(): Flow<List<MenuItem>> = menusFlow

    override fun observeMenuCosts(role: UserRole): Flow<Map<String, Long>> =
        menuCostsFlow.map { costs ->
            if (role == UserRole.CEO || role == UserRole.OWNER) costs else emptyMap()
        }

    override fun observeSalesOrders(role: UserRole, todayKey: String, cabangId: String): Flow<List<SalesOrder>> = ordersFlow

    override suspend fun addMenuCategory(name: String, actorRole: UserRole): Result<String> {
        val cleaned = name.trim()
        if (actorRole != UserRole.CEO && actorRole != UserRole.OWNER) {
            return Result.failure(IllegalArgumentException("Tidak diizinkan"))
        }
        val cat = MenuCategory(
            id = "cat_${nextId++}",
            warungId = WARUNG_ID,
            name = cleaned,
            hidden = false,
            sortOrder = categoriesFlow.value.size + 1
        )
        categoriesFlow.value = categoriesFlow.value + cat
        return Result.success(cleaned)
    }

    override suspend fun updateMenuCategory(
        catId: String,
        newName: String,
        hidden: Boolean,
        actorRole: UserRole
    ): Result<Unit> {
        categoriesFlow.value = categoriesFlow.value.map {
            if (it.id == catId) it.copy(name = newName.trim(), hidden = hidden) else it
        }
        return Result.success(Unit)
    }

    override suspend fun saveMenuItem(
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
        actorRole: UserRole
    ): Result<Unit> {
        if (actorRole != UserRole.CEO && actorRole != UserRole.OWNER) {
            return Result.failure(IllegalArgumentException("Tidak diizinkan"))
        }
        if (name.isBlank() || sellPrice <= 0L) {
            return Result.failure(IllegalArgumentException("Nama dan harga jual wajib diisi"))
        }
        val id = existingId?.takeIf { it.isNotBlank() } ?: "menu_${nextId++}"
        val item = MenuItem(
            id = id,
            warungId = WARUNG_ID,
            name = name.trim(),
            category = category.trim(),
            sellPrice = sellPrice,
            available = available,
            favorite = favorite,
            bestSeller = bestSeller,
            trackStock = trackStock,
            stockQty = stockQty,
            lowStockThreshold = lowStockThreshold,
            photoBase64 = photoBase64,
            variantsJson = variantsJson,
            updatedAtMillis = System.currentTimeMillis()
        )
        val existingList = menusFlow.value
        menusFlow.value = if (existingList.any { it.id == id }) {
            existingList.map { if (it.id == id) item else it }
        } else {
            existingList + item
        }
        menuCostsFlow.value = menuCostsFlow.value + (id to costPrice)
        return Result.success(Unit)
    }

    override suspend fun toggleMenuFlags(
        menu: MenuItem,
        available: Boolean,
        favorite: Boolean,
        bestSeller: Boolean,
        actorRole: UserRole
    ): Result<Unit> {
        menusFlow.value = menusFlow.value.map {
            if (it.id == menu.id) {
                it.copy(available = available, favorite = favorite, bestSeller = bestSeller)
            } else {
                it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteMenuItem(menuId: String, menuName: String, actorRole: UserRole): Result<Unit> {
        menusFlow.value = menusFlow.value.filterNot { it.id == menuId }
        menuCostsFlow.value = menuCostsFlow.value - menuId
        return Result.success(Unit)
    }

    override suspend fun saveDraftOrder(
        existingDraftId: String?,
        existingReceiptNumber: String?,
        orderType: OrderType,
        tableNumber: String,
        platformName: String,
        platformFee: Long,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        pickupDateKey: String,
        downPayment: Long,
        items: List<OrderItemLine>,
        subtotal: Long,
        discountMode: DiscountMode,
        discountValue: Long,
        discountAmount: Long,
        finalTotal: Long,
        note: String,
        lampiranIds: List<String>,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        cabangId: String,
        cabangName: String
    ): Result<SalesOrder> {
        val draft = SalesOrder(
            id = existingDraftId ?: "ord_${nextId++}",
            receiptNumber = existingReceiptNumber ?: "WN-TEST-${nextId}",
            status = OrderStatus.DRAFT.value,
            orderType = orderType.value,
            itemsJson = SalesOrder.encodeOrderItems(items),
            subtotal = subtotal,
            finalTotal = finalTotal,
            lampiranIdsJson = SalesOrder.encodeStringList(lampiranIds),
            viaStaffMode = viaStaffMode,
            dateKey = Formatters.todayDateKey(),
            orderAtMillis = System.currentTimeMillis()
        )
        ordersFlow.value = listOf(draft) + ordersFlow.value.filterNot { it.id == draft.id }
        return Result.success(draft)
    }

    override suspend fun completeOrderPayment(
        existingDraftId: String?,
        existingReceiptNumber: String?,
        orderType: OrderType,
        tableNumber: String,
        platformName: String,
        platformFee: Long,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        pickupDateKey: String,
        downPayment: Long,
        items: List<OrderItemLine>,
        subtotal: Long,
        discountMode: DiscountMode,
        discountValue: Long,
        discountAmount: Long,
        finalTotal: Long,
        cashTenderedOrPaid: Long,
        changeAmount: Long,
        paymentSummaryLabel: String,
        walletSplits: List<OrderPaymentSplit>,
        note: String,
        lampiranIds: List<String>,
        menusSnapshot: List<MenuItem>,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        cabangId: String,
        cabangName: String
    ): Result<SalesOrder> {
        val todayKey = Formatters.todayDateKey()
        val now = System.currentTimeMillis()
        val txCategory = when (orderType) {
            OrderType.MAKOL -> "Makol"
            OrderType.PRE_ORDER -> "Pesanan"
            OrderType.MAKAN_DI_TEMPAT, OrderType.BAWA_PULANG -> {
                if (items.all { it.category.equals("Minuman", ignoreCase = true) }) "Minuman" else "Makanan"
            }
        }
        val createdTx = walletSplits.filter { it.amount > 0L }.mapIndexed { idx, split ->
            WarungTransaction(
                id = "tx_${nextId++}",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = split.amount,
                grossAmount = split.amount,
                category = txCategory,
                paymentMethod = split.paymentMethodEnum.label,
                lampiranIds = if (idx == 0) lampiranIds else emptyList(),
                viaStaffMode = viaStaffMode,
                dateKey = todayKey,
                transactionAtMillis = now
            )
        }
        transactionsFlow.value = createdTx + transactionsFlow.value

        val order = SalesOrder(
            id = existingDraftId ?: "ord_${nextId++}",
            receiptNumber = existingReceiptNumber ?: "WN-TEST-${nextId}",
            status = OrderStatus.PAID.value,
            orderType = orderType.value,
            tableNumber = tableNumber,
            platformName = platformName,
            platformFee = platformFee,
            itemsJson = SalesOrder.encodeOrderItems(items),
            subtotal = subtotal,
            discountMode = discountMode.value,
            discountValue = discountValue,
            discountAmount = discountAmount,
            finalTotal = finalTotal,
            paidAmount = cashTenderedOrPaid,
            changeAmount = changeAmount,
            paymentMethod = paymentSummaryLabel,
            paymentsJson = SalesOrder.encodePaymentSplits(walletSplits),
            linkedTransactionIdsJson = SalesOrder.encodeStringList(createdTx.map { it.id }),
            lampiranIdsJson = SalesOrder.encodeStringList(lampiranIds),
            viaStaffMode = viaStaffMode,
            dateKey = todayKey,
            orderAtMillis = now
        )
        ordersFlow.value = listOf(order) + ordersFlow.value.filterNot { it.id == order.id }
        return Result.success(order)
    }

    override suspend fun cancelOrReturnOrder(
        order: SalesOrder,
        targetStatus: OrderStatus,
        reason: String,
        menusSnapshot: List<MenuItem>,
        actorRole: UserRole
    ): Result<Unit> = Result.success(Unit)
}
