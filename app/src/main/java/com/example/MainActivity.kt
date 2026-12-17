package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.WarungRepository
import com.example.model.AccessStatus
import com.example.model.MAX_ALLOWED_EMAILS
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.WarungTransaction
import com.example.ui.components.AccessManagerSheet
import com.example.ui.components.PrintFormatDialog
import com.example.ui.components.PrintTarget
import com.example.ui.components.ReceiptPhotoDialog
import com.example.ui.components.TransactionFormSheet
import com.example.ui.screens.AccessDeniedScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BerandaScreen
import com.example.ui.screens.KelolaScreen
import com.example.ui.screens.KelolaSubTab
import com.example.ui.screens.LaporanScreen
import com.example.ui.screens.RiwayatScreen
import com.example.ui.theme.KasWarungTheme
import com.example.ui.theme.MerahLembut
import com.example.ui.theme.MerahUtama
import com.example.ui.theme.PutihBersih
import com.example.util.ReceiptImageHelper
import com.example.viewmodel.WarungViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private const val ROUTE_BERANDA = "beranda"
private const val ROUTE_RIWAYAT = "riwayat"
private const val ROUTE_KELOLA = "kelola"
private const val ROUTE_LAPORAN = "laporan"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KasWarungTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        val uid = user.uid
        val email = user.email ?: ""
        val displayName = user.displayName ?: ""
        key(uid) {
            WarungAuthenticatedShell(
                currentUserId = uid,
                currentUserEmail = email,
                currentUserName = displayName
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WarungAuthenticatedShell(
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: WarungViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY tidak ditemukan"
                }
                val db = WarungRepository.createOfflineReadyFirestore(app)
                WarungViewModel(
                    repository = WarungRepository(db),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserName = currentUserName
                )
            }
        }
    )

    val accessStatus by viewModel.accessStatus.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val categories by viewModel.categoriesState.collectAsStateWithLifecycle()
    val cashClosings by viewModel.cashClosingsState.collectAsStateWithLifecycle()
    val debts by viewModel.debtsState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val typeFilter by viewModel.typeFilter.collectAsStateWithLifecycle()
    val paymentFilter by viewModel.paymentFilter.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()

    val reportPeriod by viewModel.reportPeriod.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val selectedMonthYear by viewModel.selectedMonthYear.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()

    when (val status = accessStatus) {
        AccessStatus.Checking -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MerahUtama)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Memeriksa izin akses warung...", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        is AccessStatus.Denied -> {
            AccessDeniedScreen(
                email = status.email,
                message = status.message,
                onRetry = { viewModel.retryAccessCheck() },
                onSignedOut = {}
            )
        }

        is AccessStatus.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = status.message,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { viewModel.retryAccessCheck() }) {
                        Text("Coba Lagi")
                    }
                }
            }
        }

        is AccessStatus.Authorized -> {
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_BERANDA
            val snackbarHostState = remember { SnackbarHostState() }

            var showFormSheet by remember { mutableStateOf(false) }
            var formInitialType by remember { mutableStateOf(TransactionType.PEMASUKAN) }
            var editingTransaction by remember { mutableStateOf<WarungTransaction?>(null) }
            var showAccessSheet by remember { mutableStateOf(false) }
            var kelolaSubTab by remember { mutableStateOf(KelolaSubTab.TUTUP_KAS) }
            var printTarget by remember { mutableStateOf<PrintTarget?>(null) }
            var viewingPhotoTx by remember { mutableStateOf<WarungTransaction?>(null) }

            LaunchedEffect(actionMessage) {
                val msg = actionMessage ?: return@LaunchedEffect
                snackbarHostState.showSnackbar(msg)
                viewModel.clearMessage()
            }

            androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 600.dp

                val navItems = listOf(
                    Triple(ROUTE_BERANDA, "Beranda", Icons.Filled.Home to Icons.Outlined.Home),
                    Triple(ROUTE_RIWAYAT, "Riwayat", Icons.Filled.ReceiptLong to Icons.Outlined.ReceiptLong),
                    Triple(ROUTE_KELOLA, "Kelola", Icons.Filled.DashboardCustomize to Icons.Outlined.DashboardCustomize),
                    Triple(ROUTE_LAPORAN, "Laporan", Icons.Filled.BarChart to Icons.Outlined.BarChart)
                )

                val navigateTo: (String) -> Unit = { route ->
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MerahUtama,
                                titleContentColor = PutihBersih,
                                actionIconContentColor = PutihBersih
                            ),
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_warung_logo_nyanyak),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Kas Warung Nyanyak",
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${status.config.allowedEmails.size}/$MAX_ALLOWED_EMAILS akun terhubung • Offline siap",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PutihBersih.copy(alpha = 0.88f)
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { showAccessSheet = true },
                                    modifier = Modifier.testTag("open_access_sheet_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Group,
                                        contentDescription = "Kelola Akun dan Akses Email"
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!isWideScreen) {
                            NavigationBar(
                                containerColor = PutihBersih,
                                tonalElevation = 4.dp
                            ) {
                                navItems.forEach { (route, label, icons) ->
                                    val selected = currentRoute == route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) icons.first else icons.second,
                                                contentDescription = label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MerahUtama,
                                            selectedTextColor = MerahUtama,
                                            indicatorColor = MerahLembut,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_$route")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isWideScreen) {
                            NavigationRail(containerColor = PutihBersih) {
                                Spacer(modifier = Modifier.height(12.dp))
                                navItems.forEach { (route, label, icons) ->
                                    val selected = currentRoute == route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTo(route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) icons.first else icons.second,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            when (val txState = transactionsState) {
                                UiState.Loading -> {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(color = MerahUtama)
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text("Memuat catatan kas...", style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                }

                                is UiState.Error -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            color = MerahLembut,
                                            shape = RoundedCornerShape(18.dp),
                                            modifier = Modifier.widthIn(max = 500.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(20.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = txState.message,
                                                    style = MaterialTheme.typography.bodyLarge
                                                )
                                                Spacer(modifier = Modifier.height(12.dp))
                                                Button(onClick = { viewModel.retryAccessCheck() }) {
                                                    Text("Muat Ulang")
                                                }
                                            }
                                        }
                                    }
                                }

                                is UiState.Success -> {
                                    val allTransactions = txState.data
                                    val deletedCount = remember(allTransactions) {
                                        allTransactions.count { it.softDeleted }
                                    }
                                    val summary = remember(allTransactions) {
                                        viewModel.computeDashboardSummary(allTransactions)
                                    }
                                    val todayTunaiInOut = remember(allTransactions) {
                                        viewModel.computeTodayTunaiInOut(allTransactions)
                                    }
                                    val filteredHistory = remember(
                                        allTransactions,
                                        searchQuery,
                                        typeFilter,
                                        paymentFilter,
                                        categoryFilter
                                    ) {
                                        viewModel.filterHistory(allTransactions)
                                    }
                                    val reportTransactions = remember(
                                        allTransactions,
                                        reportPeriod,
                                        selectedDateKey,
                                        selectedMonthYear,
                                        selectedYear
                                    ) {
                                        viewModel.filterForReport(allTransactions)
                                    }
                                    val chartPoints = remember(
                                        allTransactions,
                                        reportPeriod,
                                        selectedDateKey,
                                        selectedMonthYear,
                                        selectedYear
                                    ) {
                                        viewModel.buildChartPoints(allTransactions)
                                    }
                                    val incomeBreakdown = remember(reportTransactions) {
                                        viewModel.buildCategoryBreakdown(reportTransactions, TransactionType.PEMASUKAN)
                                    }
                                    val expenseBreakdown = remember(reportTransactions) {
                                        viewModel.buildCategoryBreakdown(reportTransactions, TransactionType.PENGELUARAN)
                                    }

                                    NavHost(
                                        navController = navController,
                                        startDestination = ROUTE_BERANDA,
                                        modifier = Modifier
                                            .widthIn(max = 720.dp)
                                            .fillMaxSize()
                                    ) {
                                        composable(ROUTE_BERANDA) {
                                            BerandaScreen(
                                                summary = summary,
                                                onAddPemasukan = {
                                                    editingTransaction = null
                                                    formInitialType = TransactionType.PEMASUKAN
                                                    showFormSheet = true
                                                },
                                                onAddPengeluaran = {
                                                    editingTransaction = null
                                                    formInitialType = TransactionType.PENGELUARAN
                                                    showFormSheet = true
                                                },
                                                onEditTransaction = { tx ->
                                                    editingTransaction = tx
                                                    formInitialType = tx.transactionType
                                                    showFormSheet = true
                                                },
                                                onPrintTransaction = { tx ->
                                                    printTarget = PrintTarget.Transaction(tx)
                                                },
                                                onViewPhoto = { tx ->
                                                    viewingPhotoTx = tx
                                                },
                                                onSeeAllHistory = { navigateTo(ROUTE_RIWAYAT) },
                                                onOpenKelolaTab = { sub ->
                                                    kelolaSubTab = sub
                                                    navigateTo(ROUTE_KELOLA)
                                                }
                                            )
                                        }

                                        composable(ROUTE_RIWAYAT) {
                                            RiwayatScreen(
                                                transactions = filteredHistory,
                                                deletedCount = deletedCount,
                                                allCategories = categories,
                                                searchQuery = searchQuery,
                                                typeFilter = typeFilter,
                                                paymentFilter = paymentFilter,
                                                categoryFilter = categoryFilter,
                                                onSearchQueryChange = viewModel::setSearchQuery,
                                                onTypeFilterChange = viewModel::setTypeFilter,
                                                onPaymentFilterChange = viewModel::setPaymentFilter,
                                                onCategoryFilterChange = viewModel::setCategoryFilter,
                                                onEditTransaction = { tx ->
                                                    editingTransaction = tx
                                                    formInitialType = tx.transactionType
                                                    showFormSheet = true
                                                },
                                                onSoftDeleteTransaction = viewModel::softDeleteTransaction,
                                                onRestoreTransaction = viewModel::restoreTransaction,
                                                onDeletePermanentTransaction = viewModel::deleteTransactionPermanently,
                                                onPrintTransaction = { tx ->
                                                    printTarget = PrintTarget.Transaction(tx)
                                                },
                                                onViewPhoto = { tx ->
                                                    viewingPhotoTx = tx
                                                }
                                            )
                                        }

                                        composable(ROUTE_KELOLA) {
                                            KelolaScreen(
                                                selectedTab = kelolaSubTab,
                                                onSelectTab = { kelolaSubTab = it },
                                                todayTunaiInOut = todayTunaiInOut,
                                                cashClosings = cashClosings,
                                                debts = debts,
                                                allTransactions = allTransactions,
                                                categories = categories,
                                                isSaving = isSaving,
                                                onSaveCashClosing = { dateKey, opening, cashIn, cashOut, actual, note ->
                                                    viewModel.saveCashClosing(dateKey, opening, cashIn, cashOut, actual, note)
                                                },
                                                onPrintCashClosing = { record ->
                                                    printTarget = PrintTarget.CashClosing(record)
                                                },
                                                onAddDebt = viewModel::addDebtRecord,
                                                onRecordDebtPayment = viewModel::recordDebtPayment,
                                                onDeleteDebt = viewModel::deleteDebtRecord,
                                                onPrintDebt = { debt ->
                                                    printTarget = PrintTarget.Debt(debt)
                                                },
                                                onTransfer = viewModel::recordFundTransfer,
                                                onPersonalCash = viewModel::recordPersonalCash,
                                                onPrintTransaction = { tx ->
                                                    printTarget = PrintTarget.Transaction(tx)
                                                },
                                                onDeleteTransaction = viewModel::softDeleteTransaction,
                                                onAddCategory = { name, type ->
                                                    viewModel.addCategory(name, type)
                                                },
                                                onUpdateCategory = viewModel::updateCategory
                                            )
                                        }

                                        composable(ROUTE_LAPORAN) {
                                            LaporanScreen(
                                                period = reportPeriod,
                                                selectedDateKey = selectedDateKey,
                                                selectedMonthYear = selectedMonthYear,
                                                selectedYear = selectedYear,
                                                periodTransactions = reportTransactions,
                                                chartPoints = chartPoints,
                                                incomeBreakdown = incomeBreakdown,
                                                expenseBreakdown = expenseBreakdown,
                                                warungConfig = status.config,
                                                allCategories = categories,
                                                allTransactions = allTransactions,
                                                cashClosings = cashClosings,
                                                debts = debts,
                                                onPeriodChange = viewModel::setReportPeriod,
                                                onDateKeyChange = viewModel::setSelectedDateKey,
                                                onShiftMonth = viewModel::shiftSelectedMonth,
                                                onShiftYear = viewModel::shiftSelectedYear,
                                                onPrintReport = { title, subtitle ->
                                                    printTarget = PrintTarget.Report(title, subtitle, reportTransactions)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showFormSheet) {
                val visibleIncome = remember(categories) {
                    viewModel.visibleCategoriesFor(categories, TransactionType.PEMASUKAN)
                }
                val visibleExpense = remember(categories) {
                    viewModel.visibleCategoriesFor(categories, TransactionType.PENGELUARAN)
                }
                TransactionFormSheet(
                    initialType = formInitialType,
                    editingTransaction = editingTransaction,
                    visibleIncomeCategories = visibleIncome,
                    visibleExpenseCategories = visibleExpense,
                    allCategories = categories,
                    isSaving = isSaving,
                    onAddCategory = { name, type, onAdded ->
                        viewModel.addCategory(name, type, onAdded)
                    },
                    onUpdateCategory = viewModel::updateCategory,
                    onDismiss = {
                        showFormSheet = false
                        editingTransaction = null
                    },
                    onSave = { existingId, type, amount, category, paymentMethod, note, receiptPhotoBase64, dateKey ->
                        viewModel.saveTransaction(
                            existingId = existingId,
                            type = type,
                            amount = amount,
                            category = category,
                            paymentMethod = paymentMethod,
                            note = note,
                            receiptPhotoBase64 = receiptPhotoBase64,
                            dateKey = dateKey,
                            onSuccess = {
                                showFormSheet = false
                                editingTransaction = null
                            }
                        )
                    }
                )
            }

            if (showAccessSheet) {
                AccessManagerSheet(
                    currentUserName = currentUserName,
                    currentUserEmail = currentUserEmail,
                    isOwner = status.isOwner,
                    allowedEmails = status.config.allowedEmails,
                    isSaving = isSaving,
                    onAddEmail = viewModel::addAllowedEmail,
                    onRemoveEmail = viewModel::removeAllowedEmail,
                    onSignOut = {
                        showAccessSheet = false
                        signOut(credentialManager, scope)
                    },
                    onDismiss = { showAccessSheet = false }
                )
            }

            printTarget?.let { target ->
                PrintFormatDialog(
                    target = target,
                    onDismiss = { printTarget = null }
                )
            }

            viewingPhotoTx?.let { tx ->
                val bmp = remember(tx.receiptPhotoBase64) {
                    ReceiptImageHelper.decodeBase64ToImageBitmap(tx.receiptPhotoBase64)
                }
                if (bmp != null) {
                    ReceiptPhotoDialog(
                        imageBitmap = bmp,
                        title = "Foto Nota • ${tx.category}",
                        onDismiss = { viewingPhotoTx = null }
                    )
                } else {
                    viewingPhotoTx = null
                }
            }
        }
    }
}
