package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Check
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.PinVerifyResult
import com.example.auth.StaffBiometricHelper
import com.example.auth.StaffModeManager
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.InvoiceRepository
import com.example.data.PosRepository
import com.example.data.WarungRepository
import com.example.messaging.NotificationHelper
import com.example.model.ALL_CABANG_ID
import com.example.model.AccessStatus
import com.example.model.Cabang
import com.example.model.DrawerMovementKind
import com.example.model.EntryKind
import com.example.model.NotificationTargetKind
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.UserRole
import com.example.model.WarungNotification
import com.example.model.WarungTransaction
import com.example.model.InvoiceRecord
import com.example.ui.components.AccessManagerSheet
import com.example.ui.components.BonBankSettingsDialog
import com.example.ui.components.CabangManagerDialog
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DailyDrawerModal
import com.example.ui.components.DailyDrawerModalReminderDialog
import com.example.ui.components.DrawerInitialModalDialog
import com.example.ui.components.DrawerMovementDialog
import com.example.ui.components.KasirCartSheet
import com.example.ui.components.KasirOrdersSheet
import com.example.ui.components.LampiranViewerDialog
import com.example.ui.components.NotificationCenterSheet
import com.example.ui.components.PrintFormatDialog
import com.example.ui.components.PrintTarget
import com.example.ui.components.PrinterSettingsDialog
import com.example.ui.components.BerandaHeaderState
import com.example.ui.components.NyanyakPalette
import com.example.ui.components.StaffModeBadgePill
import com.example.ui.components.rememberWaveCardColors
import com.example.ui.components.StaffModeChangePinDialog
import com.example.ui.components.StaffModePinSetupDialog
import com.example.ui.components.StaffModeUnlockDialog
import com.example.ui.components.TransactionFormSheet
import com.example.ui.components.TransferAntarCabangDialog
import com.example.ui.components.ViewerAttachmentItem
import com.example.ui.screens.AccessDeniedScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BerandaScreen
import com.example.ui.screens.HariPalingRamaiScreen
import com.example.ui.screens.KasirScreen
import com.example.ui.screens.KelolaScreen
import com.example.ui.screens.KelolaSubTab
import com.example.ui.screens.LaporanScreen
import com.example.ui.screens.RiwayatScreen
import com.example.ui.theme.KasWarungTheme
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.WarungColorVars
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.BluetoothPrinterHelper
import com.example.util.Formatters
import com.example.util.OrderSuccessSoundPlayer
import com.example.util.PrintHelper
import com.example.util.PrintPaperFormat
import com.example.util.PrinterSettingsManager
import com.example.util.ReceiptImageHelper
import com.example.viewmodel.BranchAnalytics
import com.example.viewmodel.HistoryTypeFilter
import com.example.viewmodel.InvoiceViewModel
import com.example.viewmodel.PosAnalytics
import com.example.viewmodel.PosViewModel
import com.example.viewmodel.ReportPeriod
import com.example.viewmodel.WarungViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

import com.example.data.MakolQueueRepository
import com.example.model.MakolCalculations
import com.example.model.MakolOrderStatus
import com.example.model.MakolQueueOrder
import com.example.model.MakolScreenshotDraft
import com.example.ui.components.MakolCancelOrderDialog
import com.example.ui.components.MakolFeeSettingsDialog
import com.example.ui.components.MakolQuickInputSheet
import com.example.ui.screens.AntrianMakolContent
import com.example.util.configureAppCheck
import com.example.viewmodel.MakolQueueViewModel
import com.example.viewmodel.MakolScreenshotScanState
import com.example.data.OperationsRepository
import com.example.data.ScheduledOrderRepository
import com.example.model.AppThemeSettings
import com.example.model.DashboardKpiSummary
import com.example.model.ScheduledOrder
import com.example.model.ScheduledOrderCalculations
import com.example.model.ScheduledOrderStatus
import com.example.model.ThemeColorMath
import com.example.model.ThemeMode
import com.example.ui.components.ScheduledOrderFormSheet
import com.example.ui.components.WarungSideDrawerContent
import com.example.data.BackupExportResult
import com.example.data.FullBackupRepository
import com.example.util.BackupFilePreview
import com.example.util.GoogleDriveBackupHelper
import com.example.util.LastBackupInfo
import com.example.util.ReportExporter
import com.example.util.ThemeSettingsManager
import com.example.viewmodel.OperationsViewModel
import com.example.viewmodel.ScheduledOrderViewModel
import com.example.messaging.DailyDigestScheduler
import com.example.model.ApprovalActionKind
import com.example.model.BillItemLine
import com.example.model.DailyDigestCalculator
import com.example.model.KitchenStatus
import com.example.model.OpenBill
import com.example.model.OrderStatus
import com.example.model.TransactionType as TxTypeCheck
import com.example.ui.screens.ApprovalPinDialog
import com.example.ui.screens.ApprovalPolicyCard
import com.example.ui.screens.DapurSection
import com.example.ui.screens.LabaRugiSection
import com.example.ui.screens.MejaBillSection
import com.example.ui.screens.PembatalanDiskonSection
import com.example.ui.screens.PembelianBahanSection
import com.example.ui.screens.ResepMenuSection
import com.example.ui.screens.RestaurantSettingsCard
import com.example.ui.screens.SalesTargetBerandaCard
import com.example.util.KitchenTicketPrinter
import com.example.viewmodel.RestaurantSuiteViewModel

private const val ROUTE_BERANDA = "beranda"
private const val ROUTE_KASIR = "kasir"
private const val ROUTE_MAKOL = "makol"
private const val ROUTE_TRANSAKSI = "transaksi"
private const val ROUTE_LAPORAN = "laporan"
private const val ROUTE_LAINNYA = "lainnya"

data class PushLaunchTarget(
    val notificationId: String,
    val targetKind: String,
    val targetId: String
)

class MainActivity : ComponentActivity() {
    private var pendingPushTarget by mutableStateOf<PushLaunchTarget?>(null)
    private var pendingSharedMakolUris by mutableStateOf<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Wajib dipanggil sebelum UI, ViewModel, atau panggilan Firebase AI apa pun
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        extractPushTarget(intent)?.let { pendingPushTarget = it }
        extractSharedImageUris(intent).takeIf { it.isNotEmpty() }?.let { pendingSharedMakolUris = it }
        setContent {
            val prefs = remember { getSharedPreferences("kas_warung_prefs", Context.MODE_PRIVATE) }
            var darkMode by remember { mutableStateOf(prefs.getBoolean("dark_mode", false)) }
            val deviceProfile = remember { com.example.util.PerformanceModeManager.inspectDevice(this) }
            var lowPowerMode by remember {
                mutableStateOf(
                    com.example.util.PerformanceModeManager.isLowPowerModeEnabled(this, deviceProfile)
                )
            }
            val lowPowerAutoNote = remember(deviceProfile, lowPowerMode) {
                if (deviceProfile.recommendLowPowerMode) {
                    "Aktif otomatis untuk perangkat ringan / animasi sistem dimatikan"
                } else {
                    "Matikan animasi & bayangan agar lebih ringan di HP kelas menengah ke bawah"
                }
            }

            var themeSettings by remember { mutableStateOf(ThemeSettingsManager.loadCached(this)) }
            val systemDark = isSystemInDarkTheme()
            val effectiveDarkMode = remember(themeSettings.mode, darkMode, systemDark) {
                when (themeSettings.themeModeEnum) {
                    ThemeMode.TERANG -> false
                    ThemeMode.GELAP -> true
                    ThemeMode.OTOMATIS -> systemDark
                }
            }

            KasWarungTheme(
                darkTheme = effectiveDarkMode,
                lowPowerMode = lowPowerMode,
                themeSettings = themeSettings
            ) {
                AppNavigation(
                    darkMode = effectiveDarkMode,
                    lowPowerMode = lowPowerMode,
                    lowPowerAutoNote = lowPowerAutoNote,
                    pendingPushTarget = pendingPushTarget,
                    onConsumePushTarget = { pendingPushTarget = null },
                    pendingSharedMakolUris = pendingSharedMakolUris,
                    onConsumeSharedMakolUris = { pendingSharedMakolUris = emptyList() },
                    onThemeSettingsChanged = { updated ->
                        themeSettings = updated
                        val explicitDark = when (updated.themeModeEnum) {
                            ThemeMode.TERANG -> false
                            ThemeMode.GELAP -> true
                            ThemeMode.OTOMATIS -> systemDark
                        }
                        darkMode = explicitDark
                        prefs.edit().putBoolean("dark_mode", explicitDark).apply()
                    },
                    onDarkModeChanged = { enabled ->
                        darkMode = enabled
                        prefs.edit().putBoolean("dark_mode", enabled).apply()
                        val syncedMode = if (enabled) ThemeMode.GELAP.value else ThemeMode.TERANG.value
                        val updated = themeSettings.copy(mode = syncedMode)
                        themeSettings = updated
                        ThemeSettingsManager.saveCached(this, updated)
                    },
                    onLowPowerModeChanged = { enabled ->
                        lowPowerMode = enabled
                        com.example.util.PerformanceModeManager.setLowPowerMode(this, enabled)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractPushTarget(intent)?.let { pendingPushTarget = it }
        extractSharedImageUris(intent).takeIf { it.isNotEmpty() }?.let { pendingSharedMakolUris = it }
    }

    private fun extractPushTarget(intent: Intent?): PushLaunchTarget? {
        if (intent == null) return null
        val targetKind = intent.getStringExtra(NotificationHelper.EXTRA_TARGET_KIND) ?: return null
        val notifId = intent.getStringExtra(NotificationHelper.EXTRA_NOTIF_ID).orEmpty()
        val targetId = intent.getStringExtra(NotificationHelper.EXTRA_TARGET_ID).orEmpty()
        return PushLaunchTarget(notificationId = notifId, targetKind = targetKind, targetId = targetId)
    }

    @Suppress("DEPRECATION")
    private fun extractSharedImageUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val type = intent.type ?: return emptyList()
        if (!type.startsWith("image/")) return emptyList()
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                }
                list.orEmpty().filterNotNull()
            }
            else -> emptyList()
        }
    }
}

@Composable
fun AppNavigation(
    darkMode: Boolean,
    lowPowerMode: Boolean = false,
    lowPowerAutoNote: String = "",
    pendingPushTarget: PushLaunchTarget?,
    onConsumePushTarget: () -> Unit,
    pendingSharedMakolUris: List<Uri> = emptyList(),
    onConsumeSharedMakolUris: () -> Unit = {},
    onThemeSettingsChanged: (AppThemeSettings) -> Unit = {},
    onDarkModeChanged: (Boolean) -> Unit,
    onLowPowerModeChanged: (Boolean) -> Unit = {}
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var authDeniedMessage by remember { mutableStateOf<String?>(null) }
    val user = currentUser

    if (user == null) {
        AuthScreen(
            initialErrorMessage = authDeniedMessage,
            onConsumeInitialError = { authDeniedMessage = null },
            onAuthSuccess = { authDeniedMessage = null }
        )
    } else {
        val uid = user.uid
        val email = user.email ?: ""
        val displayName = user.displayName ?: ""
        val photoUrl = user.photoUrl?.toString()
        key(uid) {
            WarungAuthenticatedShell(
                currentUserId = uid,
                currentUserEmail = email,
                currentUserName = displayName,
                currentUserPhotoUrl = photoUrl,
                effectiveDarkMode = darkMode,
                lowPowerMode = lowPowerMode,
                lowPowerAutoNote = lowPowerAutoNote,
                pendingPushTarget = pendingPushTarget,
                onConsumePushTarget = onConsumePushTarget,
                pendingSharedMakolUris = pendingSharedMakolUris,
                onConsumeSharedMakolUris = onConsumeSharedMakolUris,
                onThemeSettingsChanged = onThemeSettingsChanged,
                onSyncDarkMode = onDarkModeChanged,
                onLowPowerModeChanged = onLowPowerModeChanged,
                onAccessRevoked = { message ->
                    authDeniedMessage = message
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WarungAuthenticatedShell(
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String,
    currentUserPhotoUrl: String?,
    effectiveDarkMode: Boolean = false,
    lowPowerMode: Boolean = false,
    lowPowerAutoNote: String = "",
    pendingPushTarget: PushLaunchTarget?,
    onConsumePushTarget: () -> Unit,
    pendingSharedMakolUris: List<Uri> = emptyList(),
    onConsumeSharedMakolUris: () -> Unit = {},
    onThemeSettingsChanged: (AppThemeSettings) -> Unit = {},
    onSyncDarkMode: (Boolean) -> Unit,
    onLowPowerModeChanged: (Boolean) -> Unit = {},
    onAccessRevoked: (String) -> Unit = {}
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
                    appContext = app,
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserName = currentUserName
                )
            }
        }
    )

    val posViewModel: PosViewModel = viewModel(
        key = "pos_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY tidak ditemukan"
                }
                val db = WarungRepository.createOfflineReadyFirestore(app)
                PosViewModel(
                    posRepository = PosRepository(WarungRepository(db), db),
                    accessStatusFlow = viewModel.accessStatus,
                    selectedCabangIdFlow = viewModel.selectedCabangId,
                    selectedCabangNameFlow = viewModel.selectedCabangLabel
                )
            }
        }
    )

    val invoiceViewModel: InvoiceViewModel = viewModel(
        key = "bon_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY tidak ditemukan"
                }
                val db = WarungRepository.createOfflineReadyFirestore(app)
                InvoiceViewModel(
                    repository = InvoiceRepository(db),
                    accessStatusFlow = viewModel.accessStatus,
                    selectedCabangIdFlow = viewModel.selectedCabangId,
                    selectedCabangNameFlow = viewModel.selectedCabangLabel
                )
            }
        }
    )

    val makolViewModel: MakolQueueViewModel = viewModel(
        key = "makol_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY tidak ditemukan"
                }
                val db = WarungRepository.createOfflineReadyFirestore(app)
                MakolQueueViewModel(
                    repository = MakolQueueRepository(db, Firebase.auth)
                )
            }
        }
    )

    val scheduledOrderViewModel: ScheduledOrderViewModel = viewModel(
        key = "scheduled_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY tidak ditemukan"
                }
                val db = WarungRepository.createOfflineReadyFirestore(app)
                ScheduledOrderViewModel(
                    repository = ScheduledOrderRepository(db, Firebase.auth),
                    appContext = app
                )
            }
        }
    )

    val opsViewModel: OperationsViewModel = viewModel(
        key = "ops_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY tidak ditemukan"
                }
                val db = WarungRepository.createOfflineReadyFirestore(app)
                OperationsViewModel(
                    repository = OperationsRepository(db, Firebase.auth),
                    appContext = app,
                    cardAppearanceRepository = com.example.data.CardAppearanceRepository(db, Firebase.auth)
                )
            }
        }
    )

    val suiteViewModel: RestaurantSuiteViewModel = viewModel(key = "suite_$currentUserId")
    val suiteState by suiteViewModel.uiState.collectAsStateWithLifecycle()

    // Otomatis sembunyikan saldo ketika aplikasi ditutup atau masuk background
    // dan tandai status foreground untuk banner notifikasi dalam aplikasi
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> NotificationHelper.isAppInForeground = true
                Lifecycle.Event.ON_STOP -> {
                    NotificationHelper.isAppInForeground = false
                    viewModel.hideBalancesNow()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val darkMode by viewModel.darkMode.collectAsStateWithLifecycle()
    LaunchedEffect(darkMode) {
        onSyncDarkMode(darkMode)
    }

    val accessStatus by viewModel.accessStatus.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val olderTransactions by viewModel.olderTransactionsState.collectAsStateWithLifecycle()
    val todayDailySummaryUiState by viewModel.todayDailySummaryUiState.collectAsStateWithLifecycle()
    val isRebuildingSummaries by viewModel.isRebuildingSummaries.collectAsStateWithLifecycle()
    val categories by viewModel.categoriesState.collectAsStateWithLifecycle()
    val platforms by viewModel.platformsState.collectAsStateWithLifecycle()
    val cashClosings by viewModel.cashClosingsState.collectAsStateWithLifecycle()
    val debts by viewModel.debtsState.collectAsStateWithLifecycle()
    val users by viewModel.usersState.collectAsStateWithLifecycle()
    val activityLogs by viewModel.activityLogsState.collectAsStateWithLifecycle()
    val notifications by viewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val notificationPrefs by viewModel.notificationPrefsState.collectAsStateWithLifecycle()
    val cabangList by viewModel.cabangListState.collectAsStateWithLifecycle()
    val selectedCabangId by viewModel.selectedCabangId.collectAsStateWithLifecycle()
    val selectedCabang by viewModel.selectedCabang.collectAsStateWithLifecycle()
    val isAllCabangSelected by viewModel.isAllCabangSelected.collectAsStateWithLifecycle()
    val selectedCabangLabel by viewModel.selectedCabangLabel.collectAsStateWithLifecycle()
    val interBranchTransfers by viewModel.interBranchTransfersState.collectAsStateWithLifecycle()
    val notificationBranchFilter by viewModel.notificationBranchFilter.collectAsStateWithLifecycle()

    val balancesVisible by viewModel.balancesVisible.collectAsStateWithLifecycle()
    val balanceCountdown by viewModel.balanceCountdownSeconds.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val posActionMessage by posViewModel.actionMessage.collectAsStateWithLifecycle()
    val isPosSaving by posViewModel.isSaving.collectAsStateWithLifecycle()
    val menuFormError by posViewModel.menuFormError.collectAsStateWithLifecycle()
    val menus by posViewModel.effectiveMenusForBranch.collectAsStateWithLifecycle()
    val menuCabangOverrides by posViewModel.menuCabangOverridesState.collectAsStateWithLifecycle()
    val menuCosts by posViewModel.effectiveMenuCostsState.collectAsStateWithLifecycle()
    val menuCategories by posViewModel.menuCategoriesState.collectAsStateWithLifecycle()
    val salesOrders by posViewModel.salesOrdersState.collectAsStateWithLifecycle()
    val cartItems by posViewModel.cartItems.collectAsStateWithLifecycle()
    val editingDraftOrder by posViewModel.editingDraftOrder.collectAsStateWithLifecycle()

    val bonInvoices by invoiceViewModel.invoices.collectAsStateWithLifecycle()
    val bonBankSettings by invoiceViewModel.bankSettings.collectAsStateWithLifecycle()
    val bonSuggestedNumber by invoiceViewModel.suggestedNumber.collectAsStateWithLifecycle()
    val bonIsSaving by invoiceViewModel.isSaving.collectAsStateWithLifecycle()
    val bonActionMessage by invoiceViewModel.actionMessage.collectAsStateWithLifecycle()

    val makolOrders by makolViewModel.orders.collectAsStateWithLifecycle()
    val makolFeeSettings by makolViewModel.feeSettings.collectAsStateWithLifecycle()
    val makolActiveCount by makolViewModel.activeQueueCount.collectAsStateWithLifecycle()
    val makolIsSaving by makolViewModel.isSaving.collectAsStateWithLifecycle()
    val makolScanState by makolViewModel.screenshotScanState.collectAsStateWithLifecycle()
    val makolErrorMessage by makolViewModel.errorMessage.collectAsStateWithLifecycle()

    val scheduledOrders by scheduledOrderViewModel.orders.collectAsStateWithLifecycle()
    val scheduledIsSaving by scheduledOrderViewModel.isSaving.collectAsStateWithLifecycle()
    val scheduledErrorMessage by scheduledOrderViewModel.errorMessage.collectAsStateWithLifecycle()

    val opsThemeSettings by opsViewModel.themeSettings.collectAsStateWithLifecycle()
    val warungPhotoCardSetting by opsViewModel.warungPhotoCard.collectAsStateWithLifecycle()
    val summaryCardThemeSetting by opsViewModel.summaryCardTheme.collectAsStateWithLifecycle()
    val isSavingCardAppearance by opsViewModel.isSavingCardAppearance.collectAsStateWithLifecycle()
    val opsCustomers by opsViewModel.customers.collectAsStateWithLifecycle()
    val opsSuppliers by opsViewModel.suppliers.collectAsStateWithLifecycle()
    val opsStockItems by opsViewModel.stockItems.collectAsStateWithLifecycle()
    val opsReturns by opsViewModel.returns.collectAsStateWithLifecycle()
    val opsDiscounts by opsViewModel.discounts.collectAsStateWithLifecycle()
    val opsIsSaving by opsViewModel.isSaving.collectAsStateWithLifecycle()
    val opsMessage by opsViewModel.message.collectAsStateWithLifecycle()

    LaunchedEffect(opsThemeSettings) {
        onThemeSettingsChanged(opsThemeSettings)
    }

    val fullBackupRepository = remember(context) {
        FullBackupRepository(WarungRepository.createOfflineReadyFirestore(context.applicationContext))
    }
    var lastBackupInfo by remember(context) {
        mutableStateOf(GoogleDriveBackupHelper.loadLastBackupInfo(context))
    }
    var includeReceiptPhotosInBackup by remember(context) {
        mutableStateOf(GoogleDriveBackupHelper.getIncludeReceiptPhotos(context))
    }
    var isBackupBusy by remember { mutableStateOf(false) }
    var backupBusyMessage by remember { mutableStateOf("") }
    var pendingBackupExportToSave by remember { mutableStateOf<BackupExportResult?>(null) }
    var pendingRestorePayload by remember { mutableStateOf<Pair<BackupFilePreview, String>?>(null) }

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val typeFilter by viewModel.typeFilter.collectAsStateWithLifecycle()
    val paymentFilter by viewModel.paymentFilter.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val historyDateFilter by viewModel.historyDateFilter.collectAsStateWithLifecycle()

    val reportPeriod by viewModel.reportPeriod.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val selectedMonthYear by viewModel.selectedMonthYear.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val reportRangeStart by viewModel.reportRangeStart.collectAsStateWithLifecycle()
    val reportRangeEnd by viewModel.reportRangeEnd.collectAsStateWithLifecycle()
    val reportRangeError by viewModel.reportRangeError.collectAsStateWithLifecycle()
    val qrisSetting by viewModel.qrisSetting.collectAsStateWithLifecycle()
    val qrisImageBase64 by viewModel.qrisImageBase64.collectAsStateWithLifecycle()
    val orderSuccessMusicEnabled by viewModel.orderSuccessMusicEnabled.collectAsStateWithLifecycle()
    val dailyDrawerModals by viewModel.dailyDrawerModals.collectAsStateWithLifecycle()
    val todayResolvedDrawerModal by viewModel.todayResolvedDrawerModal.collectAsStateWithLifecycle()
    val shouldShowDailyModalReminder by viewModel.shouldShowDailyModalReminder.collectAsStateWithLifecycle()
    val drawerInitialAmount by viewModel.drawerInitialAmount.collectAsStateWithLifecycle()
    val drawerInitialByCabang by viewModel.drawerInitialByCabang.collectAsStateWithLifecycle()
    val drawerMovements by viewModel.drawerMovements.collectAsStateWithLifecycle()
    val currentTodayKey by viewModel.todayDateKey.collectAsStateWithLifecycle()

    LaunchedEffect(currentTodayKey) {
        posViewModel.updateTodayDateKey(currentTodayKey)
    }

    val palette = LocalWarungColors.current

    var hasPushPermission by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPushPermission = NotificationHelper.hasNotificationPermission(context)
                viewModel.refreshTodayDateKey()
                posViewModel.updateTodayDateKey(Formatters.todayDateKey())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val enabled = granted && NotificationHelper.hasNotificationPermission(context)
        hasPushPermission = enabled
        if (enabled) {
            viewModel.refreshFcmToken()
        }
    }
    var pushPermissionRequestedOnce by remember { mutableStateOf(false) }

    when (val status = accessStatus) {
        AccessStatus.Checking -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Memeriksa izin akses warung...", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        is AccessStatus.Denied -> {
            LaunchedEffect(status.email, status.message) {
                com.example.model.ActiveUserDisplayName.clear()
                NotificationHelper.clearSessionRole(context)
                onAccessRevoked(status.message)
                signOut(credentialManager, scope)
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Keluar dari akun...", style = MaterialTheme.typography.titleMedium)
                }
            }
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
            val realRole = status.role
            val canUseStaffMode = realRole == UserRole.CEO || realRole == UserRole.OWNER
            val staffModeManager = remember(context, currentUserEmail) {
                StaffModeManager(context = context, userEmail = currentUserEmail)
            }
            val staffModeState by staffModeManager.state.collectAsStateWithLifecycle()
            val isStaffModeActive = canUseStaffMode && staffModeState.isActive
            val role = if (isStaffModeActive) UserRole.STAF else realRole
            val isExecutive = role == UserRole.CEO || role == UserRole.OWNER
            val biometricAvailable = remember(context) {
                StaffBiometricHelper.canAuthenticate(context)
            }

            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_BERANDA
            val snackbarHostState = remember { SnackbarHostState() }

            var showFormSheet by remember { mutableStateOf(false) }
            var formInitialType by remember { mutableStateOf(TransactionType.PEMASUKAN) }
            var editingTransaction by remember { mutableStateOf<WarungTransaction?>(null) }
            var showAccessSheet by remember { mutableStateOf(false) }
            var showNotificationsSheet by remember { mutableStateOf(false) }
            var kelolaSubTab by remember { mutableStateOf(KelolaSubTab.TUTUP_KAS) }
            var printTarget by remember { mutableStateOf<PrintTarget?>(null) }
            var viewingPhotoTx by remember { mutableStateOf<WarungTransaction?>(null) }
            var viewingOrderLampiran by remember { mutableStateOf<SalesOrder?>(null) }
            var showKasirCartSheet by remember { mutableStateOf(false) }
            var showKasirOrdersSheet by remember { mutableStateOf(false) }
            var selectedKasirOrderType by remember { mutableStateOf(OrderType.MAKAN_DI_TEMPAT) }
            var justPaidOrder by remember { mutableStateOf<SalesOrder?>(null) }
            var isKasirFullscreen by remember { mutableStateOf(false) }
            var showPrinterSettingsDialog by remember { mutableStateOf(false) }
            var showBonBankDialog by remember { mutableStateOf(false) }
            var pendingBonPrefillDraft by remember { mutableStateOf<InvoiceRecord?>(null) }
            var drawerModalDialogDateKey by remember { mutableStateOf<String?>(null) }
            var tutupKasDateKey by remember(currentTodayKey) { mutableStateOf(currentTodayKey) }
            var activeDrawerMovementKind by remember { mutableStateOf<DrawerMovementKind?>(null) }
            var unprintedOrderBanner by remember { mutableStateOf<SalesOrder?>(null) }

            var showStaffPinSetupDialog by remember { mutableStateOf(false) }
            var pendingActionAfterPinSetup by remember { mutableStateOf<String?>(null) } // "ENTER", "ALWAYS_ON", or null
            var showStaffPinChangeDialog by remember { mutableStateOf(false) }
            var showStaffUnlockDialog by remember { mutableStateOf(false) }
            var showBranchMenu by remember { mutableStateOf(false) }
            var showCabangManagerDialog by remember { mutableStateOf(false) }
            var showTransferCabangDialog by remember { mutableStateOf(false) }

            LaunchedEffect(currentRoute) {
                if (currentRoute != ROUTE_KASIR && isKasirFullscreen) {
                    isKasirFullscreen = false
                }
            }

            val hostActivity = remember(context) { context.findActivity() }
            DisposableEffect(isKasirFullscreen, currentRoute, hostActivity) {
                val window = hostActivity?.window
                val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
                if (controller != null) {
                    if (isKasirFullscreen && currentRoute == ROUTE_KASIR) {
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }
                onDispose {
                    if (isKasirFullscreen && controller != null) {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }
            }

            val requestEnterStaffMode: () -> Unit = {
                if (canUseStaffMode) {
                    showAccessSheet = false
                    if (!staffModeState.hasPin) {
                        pendingActionAfterPinSetup = "ENTER"
                        showStaffPinSetupDialog = true
                    } else if (staffModeManager.activateStaffMode()) {
                        viewModel.logStaffModeEvent(
                            action = "AKTIFKAN_MODE_STAF",
                            detail = "${status.currentUser.displayName.ifBlank { currentUserName }} (${realRole.label}) beralih ke Mode Staf"
                        )
                    }
                }
            }

            LaunchedEffect(isStaffModeActive) {
                viewModel.setStaffModeActive(isStaffModeActive)
                if (isStaffModeActive) {
                    showNotificationsSheet = false
                    showAccessSheet = false
                    viewingPhotoTx = null
                    viewingOrderLampiran = null
                    editingTransaction = null
                    kelolaSubTab = KelolaSubTab.TUTUP_KAS
                    if (currentRoute == ROUTE_LAPORAN) {
                        navController.navigate(ROUTE_BERANDA) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = false
                            }
                            launchSingleTop = true
                        }
                    }
                }
            }

            LaunchedEffect(isExecutive) {
                if (isExecutive && !pushPermissionRequestedOnce &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !NotificationHelper.hasNotificationPermission(context)
                ) {
                    pushPermissionRequestedOnce = true
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            LaunchedEffect(actionMessage) {
                val msg = actionMessage ?: return@LaunchedEffect
                snackbarHostState.showSnackbar(msg)
                viewModel.clearMessage()
            }

            LaunchedEffect(posActionMessage) {
                val msg = posActionMessage ?: return@LaunchedEffect
                snackbarHostState.showSnackbar(msg)
                posViewModel.clearMessage()
            }

            LaunchedEffect(bonActionMessage) {
                val msg = bonActionMessage ?: return@LaunchedEffect
                snackbarHostState.showSnackbar(msg)
                invoiceViewModel.clearMessage()
            }

            val saveBackupFolderLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument(GoogleDriveBackupHelper.MIME_JSON)
            ) { destinationUri ->
                val exported = pendingBackupExportToSave
                pendingBackupExportToSave = null
                if (destinationUri == null || exported == null) return@rememberLauncherForActivityResult
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            GoogleDriveBackupHelper.copyFileToUri(context, exported.file, destinationUri)
                        }
                        val info = LastBackupInfo(
                            timestampMillis = System.currentTimeMillis(),
                            fileName = exported.file.name,
                            totalRecords = exported.totalRecords,
                            destinationLabel = "Google Drive / Folder",
                            fileSizeBytes = exported.fileSizeBytes
                        )
                        GoogleDriveBackupHelper.saveLastBackupInfo(context, info)
                        lastBackupInfo = info
                        viewModel.logBackupSaved(info.destinationLabel, exported.totalRecords)
                        snackbarHostState.showSnackbar("Cadangan berhasil disimpan (${exported.totalRecords} data).")
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar("Gagal menyimpan file cadangan: ${e.message}")
                    }
                }
            }

            val openBackupRestoreLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { sourceUri ->
                if (sourceUri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    try {
                        val jsonText = withContext(Dispatchers.IO) {
                            GoogleDriveBackupHelper.readTextFromUriSafely(context, sourceUri)
                        }
                        val preview = GoogleDriveBackupHelper.parseBackupPreview(jsonText).getOrThrow()
                        pendingRestorePayload = preview to jsonText
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar("File cadangan tidak valid: ${e.message}")
                    }
                }
            }

            LaunchedEffect(pendingBackupExportToSave) {
                val exported = pendingBackupExportToSave ?: return@LaunchedEffect
                saveBackupFolderLauncher.launch(exported.file.name)
            }

            var showMakolQuickSheet by remember { mutableStateOf(false) }
            var makolCancellingOrder by remember { mutableStateOf<MakolQueueOrder?>(null) }
            var showMakolFeeSettingsDialog by remember { mutableStateOf(false) }
            var makolPendingDrafts by remember { mutableStateOf<List<MakolScreenshotDraft>>(emptyList()) }
            var makolActiveDraftIndex by remember { mutableStateOf(0) }
            var makolSoundEnabled by remember { mutableStateOf(OrderSuccessSoundPlayer.isEnabled(context)) }

            val makolScreenshotPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
            ) { uris ->
                if (uris.isNotEmpty()) {
                    showMakolQuickSheet = false
                    makolViewModel.scanScreenshots(context, uris, fromShare = false)
                }
            }

            LaunchedEffect(selectedCabangId, selectedCabangLabel, currentTodayKey) {
                makolViewModel.bindScope(selectedCabangId, selectedCabangLabel, currentTodayKey)
            }

            LaunchedEffect(makolViewModel) {
                makolViewModel.newOrderAlert.collect { order ->
                    if (makolSoundEnabled) {
                        OrderSuccessSoundPlayer.playMakolAlert(context, force = true)
                    }
                    val orderTag = if (order.orderNumber.isNotBlank()) " #${order.orderNumber}" else ""
                    snackbarHostState.showSnackbar("Pesanan Makol baru: ${order.platform}$orderTag")
                }
            }

            var showScheduledOrderSheet by remember { mutableStateOf(false) }
            var editingScheduledOrder by remember { mutableStateOf<ScheduledOrder?>(null) }
            var scheduledDefaultDateKey by remember { mutableStateOf(currentTodayKey) }
            val currentTomorrowKey = remember(currentTodayKey) { Formatters.shiftDateKey(currentTodayKey, 1) }

            LaunchedEffect(selectedCabangId, selectedCabangLabel, role, currentTodayKey, currentTomorrowKey) {
                scheduledOrderViewModel.bindScope(
                    cabangId = selectedCabangId,
                    cabangName = selectedCabangLabel,
                    userRole = role,
                    todayKey = currentTodayKey,
                    tomorrowKey = currentTomorrowKey
                )
            }

            LaunchedEffect(scheduledErrorMessage) {
                val msg = scheduledErrorMessage ?: return@LaunchedEffect
                snackbarHostState.showSnackbar(msg)
                scheduledOrderViewModel.clearError()
            }

            LaunchedEffect(makolErrorMessage) {
                val msg = makolErrorMessage ?: return@LaunchedEffect
                snackbarHostState.showSnackbar(msg)
                makolViewModel.clearError()
            }

            LaunchedEffect(selectedCabangId) {
                opsViewModel.bindThemeScope(selectedCabangId)
                opsViewModel.bindCardAppearanceScope(selectedCabangId)
                opsViewModel.bindDiscountsForKasir(selectedCabangId)
            }

            var pendingApprovalPrompt by remember {
                mutableStateOf<Triple<ApprovalActionKind, String, (String) -> Unit>?>(null)
            }

            LaunchedEffect(selectedCabangId, role, isStaffModeActive) {
                suiteViewModel.bind(
                    cabangId = if (selectedCabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else selectedCabangId,
                    canManage = !isStaffModeActive && role.canManageCategoriesAndPlatforms
                )
            }

            LaunchedEffect(suiteState.message, suiteState.error) {
                val msg = suiteState.message ?: suiteState.error ?: return@LaunchedEffect
                snackbarHostState.showSnackbar(msg)
                suiteViewModel.clearFeedback()
            }

            LaunchedEffect(suiteState.billingSettings, transactionsState, cashClosings, salesOrders, selectedCabangId, opsThemeSettings.spreadsheetWebhookUrl) {
                val safeCabang = if (selectedCabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else selectedCabangId
                val currentTxList = (transactionsState as? UiState.Success)?.data.orEmpty()
                val snap = DailyDigestCalculator.build(
                    dateKey = currentTodayKey,
                    branchName = selectedCabangLabel,
                    transactions = currentTxList,
                    cashClosings = cashClosings,
                    salesOrders = salesOrders
                )
                DailyDigestScheduler.saveSnapshot(
                    context = context,
                    snapshot = snap,
                    cabangId = safeCabang,
                    cabangName = selectedCabangLabel,
                    webhookUrl = opsThemeSettings.spreadsheetWebhookUrl
                )
                DailyDigestScheduler.syncAlarms(
                    context = context,
                    settings = suiteState.billingSettings,
                    cabangId = safeCabang,
                    cabangName = selectedCabangLabel,
                    webhookUrl = opsThemeSettings.spreadsheetWebhookUrl
                )
            }

            LaunchedEffect(currentRoute, kelolaSubTab, selectedCabangId, role) {
                if (currentRoute == ROUTE_LAINNYA) {
                    val lazyKey = when (kelolaSubTab) {
                        KelolaSubTab.PELANGGAN -> "PELANGGAN"
                        KelolaSubTab.SUPPLIER -> "SUPPLIER"
                        KelolaSubTab.STOK, KelolaSubTab.RESEP -> "STOK"
                        KelolaSubTab.PEMBELIAN -> "SUPPLIER"
                        KelolaSubTab.RETUR -> "RETUR"
                        KelolaSubTab.DISKON -> "DISKON"
                        else -> ""
                    }
                    if (lazyKey.isNotEmpty()) {
                        opsViewModel.bindLazyModule(lazyKey, selectedCabangId, role)
                    }
                    if (kelolaSubTab == KelolaSubTab.PEMBELIAN) {
                        opsViewModel.bindLazyModule("STOK", selectedCabangId, role)
                    }
                }
            }

            LaunchedEffect(opsMessage) {
                val msg = opsMessage ?: return@LaunchedEffect
                snackbarHostState.showSnackbar(msg)
                opsViewModel.clearMessage()
            }

            LaunchedEffect(makolScanState) {
                when (val s = makolScanState) {
                    is MakolScreenshotScanState.Ready -> {
                        if (s.drafts.isNotEmpty()) {
                            makolPendingDrafts = s.drafts
                            makolActiveDraftIndex = 0
                            showMakolQuickSheet = true
                        }
                        makolViewModel.consumeScreenshotScanState()
                    }
                    is MakolScreenshotScanState.Error -> {
                        snackbarHostState.showSnackbar(s.message)
                        makolViewModel.consumeScreenshotScanState()
                    }
                    else -> Unit
                }
            }

            val navigateTo: (String) -> Unit = { route ->
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            LaunchedEffect(pendingSharedMakolUris) {
                if (pendingSharedMakolUris.isNotEmpty()) {
                    val uris = pendingSharedMakolUris
                    onConsumeSharedMakolUris()
                    navigateTo(ROUTE_MAKOL)
                    makolViewModel.scanScreenshots(context, uris, fromShare = true)
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 600.dp
                val isCompactLandscape = maxWidth >= 760.dp && maxHeight < 680.dp
                val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                val openDrawerAction: () -> Unit = { scope.launch { drawerState.open() } }

                val activeDrawerMenuId = remember(currentRoute, kelolaSubTab) {
                    when (currentRoute) {
                        ROUTE_BERANDA -> "dasbor"
                        ROUTE_KASIR -> "kasir"
                        ROUTE_MAKOL -> "makol"
                        ROUTE_TRANSAKSI -> "transaksi"
                        ROUTE_LAPORAN -> "laporan"
                        ROUTE_LAINNYA -> when (kelolaSubTab) {
                            KelolaSubTab.PESANAN_TERJADWAL -> "terjadwal"
                            KelolaSubTab.TUTUP_KAS -> "closing"
                            KelolaSubTab.MENU_PRODUK -> "menu_produk"
                            KelolaSubTab.PELANGGAN -> "pelanggan"
                            KelolaSubTab.SUPPLIER -> "supplier"
                            KelolaSubTab.STOK -> "stok"
                            KelolaSubTab.RETUR -> "retur"
                            KelolaSubTab.DISKON -> "diskon"
                            KelolaSubTab.BON_FAKTUR -> "bon"
                            KelolaSubTab.HARI_PALING_RAMAI -> "hari_paling_ramai"
                            KelolaSubTab.PENGATURAN -> "pengaturan"
                            else -> "closing"
                        }
                        else -> "dasbor"
                    }
                }

                val handleDrawerSelect: (String) -> Unit = { menuId ->
                    scope.launch { drawerState.close() }
                    when (menuId) {
                        "dasbor" -> navigateTo(ROUTE_BERANDA)
                        "kasir" -> navigateTo(ROUTE_KASIR)
                        "makol" -> navigateTo(ROUTE_MAKOL)
                        "transaksi" -> navigateTo(ROUTE_TRANSAKSI)
                        "terjadwal" -> {
                            kelolaSubTab = KelolaSubTab.PESANAN_TERJADWAL
                            navigateTo(ROUTE_LAINNYA)
                        }
                        "closing" -> {
                            kelolaSubTab = KelolaSubTab.TUTUP_KAS
                            navigateTo(ROUTE_LAINNYA)
                        }
                        "menu_produk" -> {
                            kelolaSubTab = KelolaSubTab.MENU_PRODUK
                            navigateTo(ROUTE_LAINNYA)
                        }
                        "pelanggan" -> {
                            kelolaSubTab = KelolaSubTab.PELANGGAN
                            navigateTo(ROUTE_LAINNYA)
                        }
                        "supplier" -> {
                            kelolaSubTab = KelolaSubTab.SUPPLIER
                            navigateTo(ROUTE_LAINNYA)
                        }
                        "stok" -> {
                            kelolaSubTab = KelolaSubTab.STOK
                            navigateTo(ROUTE_LAINNYA)
                        }
                        "retur" -> {
                            kelolaSubTab = KelolaSubTab.RETUR
                            navigateTo(ROUTE_LAINNYA)
                        }
                        "diskon" -> {
                            kelolaSubTab = KelolaSubTab.DISKON
                            navigateTo(ROUTE_LAINNYA)
                        }
                        "bon" -> {
                            kelolaSubTab = KelolaSubTab.BON_FAKTUR
                            navigateTo(ROUTE_LAINNYA)
                        }
                        "laporan" -> navigateTo(ROUTE_LAPORAN)
                        "hari_paling_ramai" -> {
                            if (role.canManageCategoriesAndPlatforms && !isStaffModeActive) {
                                kelolaSubTab = KelolaSubTab.HARI_PALING_RAMAI
                                navigateTo(ROUTE_LAINNYA)
                            }
                        }
                        "pengguna" -> showAccessSheet = true
                        "pengaturan" -> {
                            kelolaSubTab = KelolaSubTab.PENGATURAN
                            navigateTo(ROUTE_LAINNYA)
                        }
                    }
                }

                val navItems = remember(role, isStaffModeActive) {
                    buildList {
                        add(Triple(ROUTE_BERANDA, "Beranda", Icons.Outlined.Home to Icons.Outlined.Home))
                        add(Triple(ROUTE_KASIR, "Kasir", Icons.Outlined.PointOfSale to Icons.Outlined.PointOfSale))
                        add(Triple(ROUTE_MAKOL, "Makol", Icons.Outlined.DeliveryDining to Icons.Outlined.DeliveryDining))
                        add(Triple(ROUTE_TRANSAKSI, "Transaksi", Icons.AutoMirrored.Outlined.ReceiptLong to Icons.AutoMirrored.Outlined.ReceiptLong))
                        if (role.canViewReportsAndHistory) {
                            add(Triple(ROUTE_LAPORAN, "Laporan", Icons.Outlined.BarChart to Icons.Outlined.BarChart))
                        }
                        add(Triple(ROUTE_LAINNYA, "Lainnya", Icons.Outlined.MoreHoriz to Icons.Outlined.MoreHoriz))
                    }
                }

                val hideShellBars = isKasirFullscreen && currentRoute == ROUTE_KASIR
                val isBerandaRoute = currentRoute == ROUTE_BERANDA
                val isKasirRoute = currentRoute == ROUTE_KASIR || currentRoute == ROUTE_MAKOL
                val berandaWaveColors = rememberWaveCardColors(effectiveDarkMode)
                val onPrimaryHeaderFg = MaterialTheme.colorScheme.onPrimary
                val assignedBranchIds = status.currentUser.assignedCabangIds()
                val switchableBranches = remember(cabangList, realRole, assignedBranchIds) {
                    when (realRole) {
                        UserRole.CEO -> cabangList
                        UserRole.OWNER -> cabangList.filter { it.effectiveId in assignedBranchIds }
                        UserRole.STAF -> emptyList()
                    }
                }
                val canSwitchBranch = !isStaffModeActive && (
                    realRole == UserRole.CEO || (realRole == UserRole.OWNER && switchableBranches.size >= 2)
                )

                val view = LocalView.current
                val primaryColorForStatusBar = MaterialTheme.colorScheme.primary
                SideEffect {
                    val window = (context.findActivity())?.window ?: return@SideEffect
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = ThemeColorMath.relativeLuminance(primaryColorForStatusBar) > 0.5
                }

                val berandaHeaderState = BerandaHeaderState(
                    userDisplayName = status.currentUser.displayName.ifBlank {
                        currentUserName.ifBlank { currentUserEmail.substringBefore("@") }
                    },
                    userPhotoUrl = currentUserPhotoUrl,
                    roleLabel = if (isStaffModeActive) "Staf" else realRole.label,
                    branchLabel = selectedCabangLabel,
                    canSwitchBranch = canSwitchBranch,
                    switchableBranches = switchableBranches,
                    selectedCabangId = selectedCabangId,
                    isAllBranchesAllowed = realRole == UserRole.CEO,
                    onSelectCabang = { branchId -> viewModel.selectCabang(branchId) },
                    showBell = isExecutive,
                    unreadNotificationCount = unreadNotificationCount,
                    onOpenNotifications = { showNotificationsSheet = true },
                    isStaffModeActive = isStaffModeActive,
                    onExitAction = {
                        if (isStaffModeActive) {
                            showStaffUnlockDialog = true
                        } else {
                            showAccessSheet = true
                        }
                    },
                    exitContentDescription = if (isStaffModeActive) {
                        "Kembali ke Mode ${realRole.label}"
                    } else {
                        "Akun dan Keluar"
                    },
                    exitTestTag = if (isStaffModeActive) {
                        "header_exit_staff_mode_button"
                    } else {
                        "open_access_sheet_button"
                    },
                    onOpenDrawer = if (isWideScreen && !hideShellBars) null else openDrawerAction
                )

                val drawerContentBlock: @Composable () -> Unit = {
                    WarungSideDrawerContent(
                        userRole = role,
                        branchLabel = selectedCabangLabel,
                        activeMenuId = activeDrawerMenuId,
                        makolActiveCount = makolActiveCount,
                        onSelectItem = handleDrawerSelect,
                        onLogout = {
                            scope.launch { drawerState.close() }
                            if (isStaffModeActive) {
                                showStaffUnlockDialog = true
                            } else {
                                showAccessSheet = true
                            }
                        },
                        onClose = { scope.launch { drawerState.close() } }
                    )
                }

                val collapsibleBranchHeaderRow: @Composable () -> Unit = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(
                                    horizontal = 16.dp,
                                    vertical = if (isCompactLandscape) 0.dp else 2.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box {
                                Surface(
                                    onClick = { if (canSwitchBranch) showBranchMenu = true },
                                    enabled = canSwitchBranch,
                                    color = PutihBersih.copy(alpha = 0.16f),
                                    contentColor = PutihBersih,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("header_branch_switcher")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Storefront,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = selectedCabangLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (canSwitchBranch) {
                                            Icon(
                                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                                contentDescription = "Pilih cabang",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                DropdownMenu(
                                    expanded = showBranchMenu && canSwitchBranch,
                                    onDismissRequest = { showBranchMenu = false }
                                ) {
                                    if (realRole == UserRole.CEO) {
                                        DropdownMenuItem(
                                            text = { Text("Semua Cabang") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.Storefront,
                                                    contentDescription = null
                                                )
                                            },
                                            trailingIcon = if (selectedCabangId == ALL_CABANG_ID) {
                                                { Icon(Icons.Outlined.Check, contentDescription = null) }
                                            } else null,
                                            onClick = {
                                                viewModel.selectCabang(ALL_CABANG_ID)
                                                showBranchMenu = false
                                            },
                                            modifier = Modifier.testTag("branch_option_all")
                                        )
                                        HorizontalDivider()
                                    }
                                    switchableBranches.forEach { cabang ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        text = cabang.displayName,
                                                        fontWeight = if (cabang.effectiveId == selectedCabangId) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                    if (!cabang.aktif) {
                                                        Text(
                                                            text = "Nonaktif",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            },
                                            trailingIcon = if (cabang.effectiveId == selectedCabangId) {
                                                { Icon(Icons.Outlined.Check, contentDescription = null) }
                                            } else null,
                                            onClick = {
                                                viewModel.selectCabang(cabang.effectiveId)
                                                showBranchMenu = false
                                            },
                                            modifier = Modifier.testTag("branch_option_${cabang.effectiveId}")
                                        )
                                    }
                                }
                            }
                            if (realRole == UserRole.CEO && !isStaffModeActive && cabangList.size >= 2) {
                                TextButton(
                                    onClick = { showCabangManagerDialog = true },
                                    modifier = Modifier.testTag("header_manage_branches_button")
                                ) {
                                    Text(
                                        text = "Kelola",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = PutihBersih.copy(alpha = 0.92f)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(thickness = 2.dp, color = palette.goldAccent)
                    }
                }

                val mainScaffoldContent: @Composable () -> Unit = {
                Scaffold(
                    containerColor = if (isBerandaRoute || isKasirRoute) berandaWaveColors.screenBg else MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        if (!hideShellBars && !isBerandaRoute && !isKasirRoute) {
                        Column {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    titleContentColor = onPrimaryHeaderFg,
                                    navigationIconContentColor = onPrimaryHeaderFg,
                                    actionIconContentColor = onPrimaryHeaderFg
                                ),
                                navigationIcon = {
                                    if (!isWideScreen) {
                                        IconButton(
                                            onClick = openDrawerAction,
                                            modifier = Modifier.testTag("topbar_open_drawer_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Menu,
                                                contentDescription = "Buka menu samping"
                                            )
                                        }
                                    }
                                },
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_warung_logo_nyanyak),
                                            contentDescription = "Logo Warung Nyanyak",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(PutihBersih)
                                                .testTag("topbar_warung_logo")
                                        )
                                        Column {
                                            Text(
                                                text = "Kas Warung Nyanyak",
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (isStaffModeActive) {
                                                    StaffModeBadgePill(label = "Mode Staf")
                                                } else {
                                                    Text(
                                                        text = role.label,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = PutihBersih.copy(alpha = 0.94f)
                                                    )
                                                }
                                                Text(
                                                    text = "• Offline Siap",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PutihBersih.copy(alpha = 0.82f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                },
                                actions = {
                                    if (canUseStaffMode && !isStaffModeActive) {
                                        IconButton(
                                            onClick = requestEnterStaffMode,
                                            modifier = Modifier.testTag("header_staff_mode_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Badge,
                                                contentDescription = "Ganti ke Mode Staf"
                                            )
                                        }
                                    }
                                    if (isStaffModeActive) {
                                        IconButton(
                                            onClick = { showStaffUnlockDialog = true },
                                            modifier = Modifier.testTag("header_exit_staff_mode_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.LockOpen,
                                                contentDescription = "Kembali ke Mode ${realRole.label}"
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { showNotificationsSheet = true },
                                        modifier = Modifier.testTag("open_notifications_button")
                                    ) {
                                            BadgedBox(
                                                badge = {
                                                    if (unreadNotificationCount > 0) {
                                                        Badge(
                                                            containerColor = palette.goldAccent,
                                                            contentColor = WarungColorVars.LightTextPrimary
                                                        ) {
                                                            Text(
                                                                text = if (unreadNotificationCount > 99) "99+" else unreadNotificationCount.toString(),
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                                            )
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Notifications,
                                                    contentDescription = if (unreadNotificationCount > 0) {
                                                        "Notifikasi ($unreadNotificationCount belum dibaca)"
                                                    } else {
                                                        "Notifikasi"
                                                    }
                                                )
                                            }
                                        }
                                    IconButton(
                                        onClick = { viewModel.toggleDarkMode(!darkMode) },
                                        modifier = Modifier.testTag("toggle_dark_mode_button")
                                    ) {
                                        Icon(
                                            imageVector = if (darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                            contentDescription = if (darkMode) "Aktifkan Mode Terang" else "Aktifkan Mode Gelap"
                                        )
                                    }
                                    if (!isStaffModeActive) {
                                        IconButton(
                                            onClick = { showAccessSheet = true },
                                            modifier = Modifier.testTag("open_access_sheet_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Group,
                                                contentDescription = if (role.canManageUsers) "Kelola Akun dan Peran" else "Profil Akun"
                                            )
                                        }
                                    }
                                }
                            )
                        }
                        }
                    },
                    bottomBar = {
                        if (!isWideScreen && !hideShellBars) {
                            Column {
                                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    navItems.forEach { (route, label, icons) ->
                                        val selected = currentRoute == route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTo(route) },
                                            icon = {
                                                val iconContent: @Composable () -> Unit = {
                                                    Icon(
                                                        imageVector = if (selected) icons.first else icons.second,
                                                        contentDescription = label
                                                    )
                                                }
                                                if (route == ROUTE_MAKOL && makolActiveCount > 0) {
                                                    BadgedBox(
                                                        badge = {
                                                            Badge(
                                                                containerColor = NyanyakPalette.BellDotRed,
                                                                contentColor = PutihBersih
                                                            ) {
                                                                Text(makolActiveCount.toString())
                                                            }
                                                        }
                                                    ) {
                                                        iconContent()
                                                    }
                                                } else {
                                                    iconContent()
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontSize = if (navItems.size >= 6) 10.sp else 11.sp
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag("nav_$route")
                                        )
                                    }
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
                        if (isWideScreen && !hideShellBars) {
                            val railInsets = if (isBerandaRoute || isKasirRoute) {
                                WindowInsets.statusBars
                                    .union(WindowInsets.navigationBars)
                                    .only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
                            } else {
                                WindowInsets.navigationBars
                                    .only(WindowInsetsSides.Bottom + WindowInsetsSides.Start)
                            }
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = railInsets,
                                header = {
                                    IconButton(
                                        onClick = openDrawerAction,
                                        modifier = Modifier
                                            .padding(top = 6.dp, bottom = 2.dp)
                                            .testTag("open_side_drawer_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Menu,
                                            contentDescription = "Buka menu samping",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            ) {
                                Spacer(modifier = Modifier.height(6.dp))
                                navItems.forEach { (route, label, icons) ->
                                    val selected = currentRoute == route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTo(route) },
                                        icon = {
                                            if (route == ROUTE_MAKOL && makolActiveCount > 0) {
                                                BadgedBox(
                                                    badge = {
                                                        Badge(
                                                            containerColor = NyanyakPalette.BellDotRed,
                                                            contentColor = PutihBersih
                                                        ) {
                                                            Text(makolActiveCount.toString())
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) icons.first else icons.second,
                                                        contentDescription = label
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = if (selected) icons.first else icons.second,
                                                    contentDescription = label
                                                )
                                            }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        val shellMainContentBox: @Composable () -> Unit = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            when (val txState = transactionsState) {
                                UiState.Loading -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        com.example.ui.components.BerandaCardsSkeleton()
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
                                            color = MaterialTheme.colorScheme.primaryContainer,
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
                                    LaunchedEffect(txState.data, selectedCabangId, accessStatus) {
                                        viewModel.ensureFullHistoryLoaded(txState.data)
                                    }
                                    val allTransactions = remember(txState.data, olderTransactions) {
                                        com.example.viewmodel.DailyWalletAnalytics.mergeFullTransactions(
                                            olderTransactions = olderTransactions,
                                            recentTransactions = txState.data
                                        )
                                    }
                                    LaunchedEffect(allTransactions, todayDailySummaryUiState, currentTodayKey) {
                                        viewModel.reconcileTodaySummaryIfNeeded(
                                            transactions = allTransactions,
                                            dailySummaryState = todayDailySummaryUiState,
                                            todayKey = currentTodayKey
                                        )
                                    }
                                    val deletedCount = remember(allTransactions) {
                                        allTransactions.count { it.softDeleted }
                                    }
                                    val summary = remember(allTransactions, currentTodayKey) {
                                        viewModel.computeDashboardSummary(allTransactions, currentTodayKey)
                                    }
                                    val labaErrorMessage = remember(todayDailySummaryUiState, summary.transaksiHariIniCount) {
                                        if (todayDailySummaryUiState is UiState.Error && summary.transaksiHariIniCount == 0) {
                                            "Gagal memuat laba, coba lagi"
                                        } else {
                                            null
                                        }
                                    }
                                    val todayTunaiInOut = remember(allTransactions, currentTodayKey) {
                                        viewModel.computeTodayTunaiInOut(allTransactions, currentTodayKey)
                                    }
                                    val filteredHistory = remember(
                                        allTransactions,
                                        searchQuery,
                                        typeFilter,
                                        paymentFilter,
                                        categoryFilter,
                                        historyDateFilter
                                    ) {
                                        viewModel.filterHistory(allTransactions)
                                    }
                                    val reportTransactions = remember(
                                        allTransactions,
                                        reportPeriod,
                                        selectedDateKey,
                                        selectedMonthYear,
                                        selectedYear,
                                        reportRangeStart,
                                        reportRangeEnd
                                    ) {
                                        viewModel.filterForReport(allTransactions)
                                    }
                                    val reportComparison = remember(
                                        allTransactions,
                                        reportPeriod,
                                        selectedDateKey,
                                        selectedMonthYear,
                                        selectedYear,
                                        reportRangeStart,
                                        reportRangeEnd
                                    ) {
                                        viewModel.buildReportComparison(allTransactions)
                                    }
                                    val chartPoints = remember(
                                        allTransactions,
                                        reportPeriod,
                                        selectedDateKey,
                                        selectedMonthYear,
                                        selectedYear,
                                        reportRangeStart,
                                        reportRangeEnd
                                    ) {
                                        viewModel.buildChartPoints(allTransactions)
                                    }
                                    val reportChartTitleOverride = remember(
                                        reportPeriod,
                                        reportRangeStart,
                                        reportRangeEnd
                                    ) {
                                        if (reportPeriod == ReportPeriod.RENTANG) {
                                            com.example.viewmodel.ReportDateRangeHelper.buildRangeChartPoints(
                                                emptyList(),
                                                reportRangeStart,
                                                reportRangeEnd
                                            ).first
                                        } else null
                                    }
                                    val incomeBreakdown = remember(reportTransactions) {
                                        viewModel.buildCategoryBreakdown(reportTransactions, TransactionType.PEMASUKAN)
                                    }
                                    val expenseBreakdown = remember(reportTransactions) {
                                        viewModel.buildCategoryBreakdown(reportTransactions, TransactionType.PENGELUARAN)
                                    }
                                    val makolBreakdown = remember(reportTransactions) {
                                        viewModel.buildMakolBreakdown(reportTransactions)
                                    }
                                    val visibleMenuCats = remember(menuCategories) {
                                        posViewModel.visibleMenuCategories(menuCategories)
                                    }
                                    val salesReportSummary = remember(
                                        salesOrders,
                                        menuCosts,
                                        reportPeriod,
                                        selectedDateKey,
                                        selectedMonthYear,
                                        selectedYear,
                                        reportRangeStart,
                                        reportRangeEnd
                                    ) {
                                        PosAnalytics.buildSalesReport(
                                            orders = salesOrders,
                                            menuCosts = menuCosts,
                                            period = reportPeriod,
                                            selectedDateKey = selectedDateKey,
                                            selectedMonthYear = selectedMonthYear,
                                            selectedYear = selectedYear,
                                            rangeStartKey = reportRangeStart,
                                            rangeEndKey = reportRangeEnd
                                        )
                                    }

                                    val uangLaciBalance = remember(drawerInitialAmount, drawerMovements, allTransactions) {
                                        WarungViewModel.calculateUangLaciBalance(
                                            initialAmount = drawerInitialAmount,
                                            movements = drawerMovements,
                                            transactions = allTransactions
                                        )
                                    }
                                    val todayDrawerAdjustmentNet = remember(drawerMovements, currentTodayKey) {
                                        WarungViewModel.calculateTodayDrawerMovementNet(drawerMovements, currentTodayKey)
                                    }

                                    NavHost(
                                        navController = navController,
                                        startDestination = ROUTE_BERANDA,
                                        enterTransition = { fadeIn(tween(200)) },
                                        exitTransition = { fadeOut(tween(180)) },
                                        popEnterTransition = { fadeIn(tween(200)) },
                                        popExitTransition = { fadeOut(tween(180)) },
                                        modifier = if (currentRoute == ROUTE_KASIR || currentRoute == ROUTE_BERANDA || currentRoute == ROUTE_TRANSAKSI) {
                                            Modifier.fillMaxSize()
                                        } else {
                                            Modifier
                                                .widthIn(max = 780.dp)
                                                .fillMaxSize()
                                        }
                                    ) {
                                        composable(ROUTE_BERANDA) {
                                            val dashboardKpi = remember(currentTodayKey, salesOrders, scheduledOrders, menus, isStaffModeActive) {
                                                if (isStaffModeActive || role == UserRole.STAF) null
                                                else DashboardKpiSummary.compute(currentTodayKey, salesOrders, scheduledOrders, menus)
                                            }
                                            BerandaScreen(
                                                userRole = role,
                                                summary = summary,
                                                balancesVisible = balancesVisible,
                                                balanceCountdownSeconds = balanceCountdown,
                                                onToggleBalances = viewModel::toggleBalancesVisible,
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
                                                    if (role.canEditOrSoftDelete) {
                                                        editingTransaction = tx
                                                        formInitialType = tx.transactionType
                                                        showFormSheet = true
                                                    }
                                                },
                                                onSoftDeleteTransaction = viewModel::softDeleteTransaction,
                                                onPrintTransaction = { tx ->
                                                    printTarget = PrintTarget.Transaction(tx)
                                                },
                                                onViewPhoto = { tx ->
                                                    viewingPhotoTx = tx
                                                },
                                                onSeeAllHistory = { navigateTo(ROUTE_TRANSAKSI) },
                                                onOpenKasir = { navigateTo(ROUTE_KASIR) },
                                                onOpenKelolaTab = { sub ->
                                                    kelolaSubTab = if (
                                                        isStaffModeActive &&
                                                        sub != KelolaSubTab.DAPUR &&
                                                        sub != KelolaSubTab.MEJA &&
                                                        sub != KelolaSubTab.BON_FAKTUR &&
                                                        sub != KelolaSubTab.UANG_LACI &&
                                                        sub != KelolaSubTab.PESANAN_TERJADWAL
                                                    ) KelolaSubTab.TUTUP_KAS else sub
                                                    navigateTo(ROUTE_LAINNYA)
                                                },
                                                uangLaciBalance = uangLaciBalance,
                                                drawerInitialAmount = drawerInitialAmount,
                                                onEditDrawerInitial = if (isExecutive && !isStaffModeActive) {
                                                    { drawerModalDialogDateKey = currentTodayKey }
                                                } else null,
                                                onAddToDrawer = if (isExecutive && !isStaffModeActive) {
                                                    { activeDrawerMovementKind = DrawerMovementKind.TAMBAH }
                                                } else null,
                                                onTakeFromDrawer = if (isExecutive && !isStaffModeActive) {
                                                    { activeDrawerMovementKind = DrawerMovementKind.AMBIL }
                                                } else null,
                                                hideRecentHistory = isStaffModeActive,
                                                allTransactions = allTransactions,
                                                drawerMovements = drawerMovements,
                                                cabangList = cabangList,
                                                isAllCabangSelected = isAllCabangSelected,
                                                drawerInitialByCabang = drawerInitialByCabang,
                                                onHideBalances = viewModel::hideBalancesNow,
                                                onOpenWalletDayTransactions = if (!isStaffModeActive && role.canViewReportsAndHistory) {
                                                    { dateKey, paymentMethod ->
                                                        viewModel.setTypeFilter(HistoryTypeFilter.SEMUA)
                                                        viewModel.setPaymentFilter(paymentMethod)
                                                        viewModel.setCategoryFilter(null)
                                                        viewModel.setSearchQuery("")
                                                        viewModel.setHistoryDateFilter(dateKey)
                                                        navigateTo(ROUTE_TRANSAKSI)
                                                    }
                                                } else null,
                                                headerState = berandaHeaderState,
                                                todayDateKey = currentTodayKey,
                                                dashboardKpi = dashboardKpi,
                                                salesTargetSlot = if (!isStaffModeActive && role.canManageCategoriesAndPlatforms) {
                                                    {
                                                        val monthPrefix = currentTodayKey.take(7)
                                                        val monthlySales = remember(allTransactions, monthPrefix) {
                                                            allTransactions.filter {
                                                                !it.softDeleted &&
                                                                    it.dateKey.startsWith(monthPrefix) &&
                                                                    it.entryKindEnum == EntryKind.OPERASIONAL &&
                                                                    it.transactionType == TxTypeCheck.PEMASUKAN
                                                            }.sumOf { it.amount }
                                                        }
                                                        SalesTargetBerandaCard(
                                                            dailySales = summary.pemasukanHariIni,
                                                            monthlySales = monthlySales,
                                                            target = suiteState.targetSettings
                                                        )
                                                    }
                                                } else null,
                                                labaErrorMessage = labaErrorMessage,
                                                onRetryLaba = {
                                                    viewModel.retryTodaySummary()
                                                    viewModel.retryAccessCheck()
                                                },
                                                onOpenMakol = { navigateTo(ROUTE_MAKOL) },
                                                onOpenLaporan = if (!isStaffModeActive && role.canViewReportsAndHistory) {
                                                    { navigateTo(ROUTE_LAPORAN) }
                                                } else null,
                                                lowStockCount = remember(opsStockItems, menus) {
                                                    opsStockItems.count { it.isLow } + menus.count { it.isLowStock }
                                                },
                                                readyMenuCount = remember(menus) {
                                                    menus.count { it.available }
                                                },
                                                menus = menus,
                                                salesOrders = salesOrders,
                                                makolOrders = makolOrders,
                                                selectedCabangId = selectedCabangId,
                                                selectedBranchLabel = selectedCabangLabel,
                                                menuCabangOverrides = menuCabangOverrides,
                                                menuCosts = if (!isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) menuCosts else emptyMap(),
                                                isMenuSaving = isPosSaving,
                                                onQuickUpdateMenu = if (!isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) {
                                                    { targetMenu, newName, newSellPrice, onDone ->
                                                        posViewModel.quickUpdateMenuNameAndPrice(
                                                            menu = targetMenu,
                                                            newName = newName,
                                                            newSellPrice = newSellPrice,
                                                            cabangId = selectedCabangId,
                                                            branchLabel = selectedCabangLabel,
                                                            oldCostPrice = menuCosts[targetMenu.id] ?: 0L,
                                                            branchOverride = menuCabangOverrides[targetMenu.id],
                                                            onSuccess = onDone
                                                        )
                                                    }
                                                } else null,
                                                onQuickUpdateMenuDetailed = if (!isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) {
                                                    { targetMenu, newName, newSellPrice, newCostPrice, applyToBranchOnly, onDone ->
                                                        posViewModel.quickUpdateMenuNameAndPrice(
                                                            menu = targetMenu,
                                                            newName = newName,
                                                            newSellPrice = newSellPrice,
                                                            newCostPrice = newCostPrice,
                                                            applyToBranchOnly = applyToBranchOnly,
                                                            cabangId = selectedCabangId,
                                                            branchLabel = selectedCabangLabel,
                                                            oldCostPrice = menuCosts[targetMenu.id] ?: 0L,
                                                            branchOverride = menuCabangOverrides[targetMenu.id],
                                                            onSuccess = onDone
                                                        )
                                                    }
                                                } else null,
                                                selectedBranchAddress = selectedCabang?.alamat.orEmpty(),
                                                warungPhotoCardSetting = warungPhotoCardSetting,
                                                summaryCardThemeSetting = summaryCardThemeSetting,
                                                isSavingCardAppearance = isSavingCardAppearance,
                                                onSaveCardAppearance = if (!isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) {
                                                    { target, setting, onDone ->
                                                        opsViewModel.saveCardAppearance(target, setting, onDone)
                                                    }
                                                } else null,
                                                onResetCardAppearance = if (!isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) {
                                                    { target, applyAll, onDone ->
                                                        opsViewModel.resetCardAppearance(target, selectedCabangId, applyAll, onDone)
                                                    }
                                                } else null
                                            )
                                        }

                                        composable(ROUTE_KASIR) {
                                            Column(modifier = Modifier.fillMaxSize()) {
                                                unprintedOrderBanner?.let { pendingOrder ->
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(berandaWaveColors.headerTop)
                                                            .statusBarsPadding()
                                                    ) {
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.errorContainer,
                                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                                            .testTag("printer_not_connected_banner")
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.Print,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            Text(
                                                                text = "Printer belum terhubung (${pendingOrder.receiptNumber})",
                                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            TextButton(
                                                                onClick = {
                                                                    showPrinterSettingsDialog = true
                                                                },
                                                                modifier = Modifier.testTag("banner_connect_printer_button")
                                                            ) {
                                                                Text("Hubungkan", maxLines = 1)
                                                            }
                                                            TextButton(
                                                                onClick = { unprintedOrderBanner = null },
                                                                modifier = Modifier.testTag("banner_print_later_button")
                                                            ) {
                                                                Text("Cetak Nanti", maxLines = 1)
                                                            }
                                                        }
                                                    }
                                                    }
                                                }
                                                val kasirMenus = remember(menus, menuCabangOverrides, isAllCabangSelected) {
                                                    if (isAllCabangSelected || menuCabangOverrides.isEmpty()) {
                                                        menus
                                                    } else {
                                                        menus.filter { menuCabangOverrides[it.id]?.enabled != false }
                                                    }
                                                }
                                                val makolPlatformBalances = remember(allTransactions) {
                                                    MakolCalculations.computePlatformBalances(allTransactions)
                                                }
                                                val makolDailyReport = remember(allTransactions, currentTodayKey) {
                                                    MakolCalculations.computeDailyReport(currentTodayKey, allTransactions)
                                                }
                                                val makolQueueComposable: @Composable (Boolean) -> Unit = { embedded ->
                                                    AntrianMakolContent(
                                                        userRole = role,
                                                        branchName = selectedCabangLabel,
                                                        orders = makolOrders,
                                                        platformBalances = makolPlatformBalances,
                                                        dailyReport = makolDailyReport,
                                                        soundEnabled = makolSoundEnabled,
                                                        isSaving = makolIsSaving,
                                                        isScanningScreenshot = makolScanState is MakolScreenshotScanState.Scanning,
                                                        embeddedInKasir = embedded,
                                                        onToggleSound = {
                                                            makolSoundEnabled = !makolSoundEnabled
                                                            OrderSuccessSoundPlayer.setEnabled(context, makolSoundEnabled)
                                                        },
                                                        onOpenQuickAdd = {
                                                            makolPendingDrafts = emptyList()
                                                            makolActiveDraftIndex = 0
                                                            showMakolQuickSheet = true
                                                        },
                                                        onPickScreenshots = {
                                                            makolScreenshotPicker.launch(
                                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                            )
                                                        },
                                                        onOpenFeeSettings = { showMakolFeeSettingsDialog = true },
                                                        onOpenPindahDana = {
                                                            kelolaSubTab = KelolaSubTab.PINDAH_PRIBADI
                                                            navigateTo(ROUTE_LAINNYA)
                                                        },
                                                        onOpenPenyesuaianSaldo = {
                                                            editingTransaction = null
                                                            formInitialType = TransactionType.PEMASUKAN
                                                            showFormSheet = true
                                                        },
                                                        onMarkStatus = { order, statusTarget ->
                                                            makolViewModel.updateOrderStatus(
                                                                order = order,
                                                                targetStatus = statusTarget,
                                                                actorRole = role,
                                                                viaStaffMode = isStaffModeActive
                                                            ) { res ->
                                                                res.onSuccess {
                                                                    if (statusTarget == MakolOrderStatus.SIAP) {
                                                                        scope.launch {
                                                                            snackbarHostState.showSnackbar(
                                                                                "${order.platform} SIAP — ${Formatters.formatRupiah(order.netAmount)} tercatat ke Saldo Platform!"
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        onRequestCancel = { order -> makolCancellingOrder = order }
                                                    )
                                                }
                                                val kasirSoldQtyMap = remember(kasirMenus, salesOrders, makolOrders, currentTodayKey, selectedCabangId, isAllCabangSelected) {
                                                    com.example.viewmodel.MenuRankingAnalytics.computeSoldQtyByMenuId(
                                                        menus = kasirMenus,
                                                        salesOrders = salesOrders,
                                                        makolOrders = makolOrders,
                                                        period = com.example.viewmodel.BestSellerPeriod.SEMUA,
                                                        todayDateKey = currentTodayKey,
                                                        selectedCabangId = selectedCabangId,
                                                        isAllCabangSelected = isAllCabangSelected
                                                    )
                                                }
                                                val kasirTopThreeIds = remember(kasirSoldQtyMap) {
                                                    com.example.viewmodel.MenuRankingAnalytics.topThreeMenuIds(kasirSoldQtyMap)
                                                }
                                                KasirScreen(
                                                    userRole = role,
                                                    menus = kasirMenus,
                                                    visibleMenuCategories = visibleMenuCats,
                                                    cartItems = cartItems,
                                                    editingDraftOrder = editingDraftOrder,
                                                    salesOrders = salesOrders,
                                                    onAddToCart = posViewModel::addToCart,
                                                    onClearDraft = posViewModel::clearCart,
                                                    onOpenCartSheet = { showKasirCartSheet = true },
                                                    onOpenOrdersSheet = { showKasirOrdersSheet = true },
                                                    onOpenMenuProduk = {
                                                        kelolaSubTab = KelolaSubTab.MENU_PRODUK
                                                        navigateTo(ROUTE_LAINNYA)
                                                    },
                                                    onOpenScheduledOrders = {
                                                        kelolaSubTab = KelolaSubTab.PESANAN_TERJADWAL
                                                        navigateTo(ROUTE_LAINNYA)
                                                    },
                                                    onOpenDapur = {
                                                        kelolaSubTab = KelolaSubTab.DAPUR
                                                        navigateTo(ROUTE_LAINNYA)
                                                    },
                                                    dapurActiveCount = suiteState.kitchenTickets.count { it.statusEnum != KitchenStatus.SIAP },
                                                    onOpenMeja = {
                                                        kelolaSubTab = KelolaSubTab.MEJA
                                                        navigateTo(ROUTE_LAINNYA)
                                                    },
                                                    mejaOccupiedCount = suiteState.tables.count { it.isOccupied },
                                                    selectedOrderType = selectedKasirOrderType,
                                                    onSelectOrderType = { selectedKasirOrderType = it },
                                                    onUpdateCartQty = posViewModel::updateCartItemQty,
                                                    onSetCartItemQty = posViewModel::setCartItemQty,
                                                    onUpdateCartItemNote = posViewModel::updateCartItemNote,
                                                    onDecrementMenuFromCart = posViewModel::decrementMenuFromCart,
                                                    isFullscreen = isKasirFullscreen,
                                                    onToggleFullscreen = { isKasirFullscreen = !isKasirFullscreen },
                                                    branchName = selectedCabangLabel,
                                                    makolActiveQueueCount = makolActiveCount,
                                                    makolTabContent = { makolQueueComposable(true) },
                                                    onOpenDrawer = if (isWideScreen && !hideShellBars) null else openDrawerAction,
                                                    topSellerMenuIds = kasirTopThreeIds,
                                                    soldQtyByMenuId = kasirSoldQtyMap,
                                                    menuCosts = if (!isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) menuCosts else emptyMap(),
                                                    branchOverrideByMenuId = menuCabangOverrides,
                                                    isAllCabangSelected = isAllCabangSelected,
                                                    isMenuSaving = isPosSaving,
                                                    onQuickUpdateMenuDetailed = if (!isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) {
                                                        { targetMenu, newName, newSellPrice, newCostPrice, applyToBranchOnly, onDone ->
                                                            posViewModel.quickUpdateMenuNameAndPrice(
                                                                menu = targetMenu,
                                                                newName = newName,
                                                                newSellPrice = newSellPrice,
                                                                newCostPrice = newCostPrice,
                                                                applyToBranchOnly = applyToBranchOnly,
                                                                cabangId = selectedCabangId,
                                                                branchLabel = selectedCabangLabel,
                                                                oldCostPrice = menuCosts[targetMenu.id] ?: 0L,
                                                                branchOverride = menuCabangOverrides[targetMenu.id],
                                                                onSuccess = onDone
                                                            )
                                                        }
                                                    } else null,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }

                                        composable(ROUTE_MAKOL) {
                                            val makolPlatformBalances = remember(allTransactions) {
                                                MakolCalculations.computePlatformBalances(allTransactions)
                                            }
                                            val makolDailyReport = remember(allTransactions, currentTodayKey) {
                                                MakolCalculations.computeDailyReport(currentTodayKey, allTransactions)
                                            }
                                            AntrianMakolContent(
                                                userRole = role,
                                                branchName = selectedCabangLabel,
                                                orders = makolOrders,
                                                platformBalances = makolPlatformBalances,
                                                dailyReport = makolDailyReport,
                                                soundEnabled = makolSoundEnabled,
                                                isSaving = makolIsSaving,
                                                isScanningScreenshot = makolScanState is MakolScreenshotScanState.Scanning,
                                                embeddedInKasir = false,
                                                onToggleSound = {
                                                    makolSoundEnabled = !makolSoundEnabled
                                                    OrderSuccessSoundPlayer.setEnabled(context, makolSoundEnabled)
                                                },
                                                onOpenQuickAdd = {
                                                    makolPendingDrafts = emptyList()
                                                    makolActiveDraftIndex = 0
                                                    showMakolQuickSheet = true
                                                },
                                                onPickScreenshots = {
                                                    makolScreenshotPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                onOpenFeeSettings = { showMakolFeeSettingsDialog = true },
                                                onOpenPindahDana = {
                                                    kelolaSubTab = KelolaSubTab.PINDAH_PRIBADI
                                                    navigateTo(ROUTE_LAINNYA)
                                                },
                                                onOpenPenyesuaianSaldo = {
                                                    editingTransaction = null
                                                    formInitialType = TransactionType.PEMASUKAN
                                                    showFormSheet = true
                                                },
                                                onMarkStatus = { order, statusTarget ->
                                                    makolViewModel.updateOrderStatus(
                                                        order = order,
                                                        targetStatus = statusTarget,
                                                        actorRole = role,
                                                        viaStaffMode = isStaffModeActive
                                                    ) { res ->
                                                        res.onSuccess {
                                                            if (statusTarget == MakolOrderStatus.SIAP) {
                                                                scope.launch {
                                                                    snackbarHostState.showSnackbar(
                                                                        "${order.platform} SIAP — ${Formatters.formatRupiah(order.netAmount)} tercatat ke Saldo Platform!"
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                                onRequestCancel = { order -> makolCancellingOrder = order },
                                                onOpenDrawer = if (isWideScreen && !hideShellBars) null else openDrawerAction
                                            )
                                        }

                                        composable(ROUTE_TRANSAKSI) {
                                            RiwayatScreen(
                                                userRole = role,
                                                transactions = if (role == UserRole.STAF) allTransactions else filteredHistory,
                                                deletedCount = deletedCount,
                                                allCategories = categories,
                                                searchQuery = searchQuery,
                                                typeFilter = typeFilter,
                                                paymentFilter = paymentFilter,
                                                categoryFilter = categoryFilter,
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
                                                onSearchQueryChange = viewModel::setSearchQuery,
                                                onTypeFilterChange = viewModel::setTypeFilter,
                                                onPaymentFilterChange = viewModel::setPaymentFilter,
                                                onCategoryFilterChange = viewModel::setCategoryFilter,
                                                onEditTransaction = { tx ->
                                                    if (role.canEditOrSoftDelete) {
                                                        editingTransaction = tx
                                                        formInitialType = tx.transactionType
                                                        showFormSheet = true
                                                    }
                                                },
                                                onSoftDeleteTransaction = viewModel::softDeleteTransaction,
                                                onRestoreTransaction = viewModel::restoreTransaction,
                                                onDeletePermanentTransaction = viewModel::deleteTransactionPermanently,
                                                onPrintTransaction = { tx ->
                                                    printTarget = PrintTarget.Transaction(tx)
                                                },
                                                onViewPhoto = { tx ->
                                                    viewingPhotoTx = tx
                                                },
                                                dateFilter = historyDateFilter,
                                                onClearDateFilter = { viewModel.setHistoryDateFilter(null) }
                                            )
                                        }

                                        composable(ROUTE_LAPORAN) {
                                            if (role.canViewReportsAndHistory) {
                                                val multiBranchSummary = remember(
                                                    realRole,
                                                    isAllCabangSelected,
                                                    isStaffModeActive,
                                                    cabangList,
                                                    allTransactions,
                                                    salesOrders,
                                                    interBranchTransfers,
                                                    reportPeriod,
                                                    selectedDateKey,
                                                    selectedMonthYear,
                                                    selectedYear,
                                                    reportRangeStart,
                                                    reportRangeEnd
                                                ) {
                                                    if (realRole == UserRole.CEO && isAllCabangSelected && !isStaffModeActive) {
                                                        BranchAnalytics.buildMultiBranchSummary(
                                                            cabangList = cabangList,
                                                            allTransactions = allTransactions,
                                                            allSalesOrders = salesOrders,
                                                            interBranchTransfers = interBranchTransfers,
                                                            period = reportPeriod,
                                                            selectedDateKey = selectedDateKey,
                                                            selectedMonthYear = selectedMonthYear,
                                                            selectedYear = selectedYear,
                                                            rangeStartKey = reportRangeStart,
                                                            rangeEndKey = reportRangeEnd
                                                        )
                                                    } else {
                                                        null
                                                    }
                                                }
                                                LaporanScreen(
                                                    userRole = role,
                                                    period = reportPeriod,
                                                    selectedDateKey = selectedDateKey,
                                                    selectedMonthYear = selectedMonthYear,
                                                    selectedYear = selectedYear,
                                                    periodTransactions = reportTransactions,
                                                    chartPoints = chartPoints,
                                                    incomeBreakdown = incomeBreakdown,
                                                    expenseBreakdown = expenseBreakdown,
                                                    makolBreakdown = makolBreakdown,
                                                    users = users,
                                                    platforms = platforms,
                                                    allCategories = categories,
                                                    allTransactions = allTransactions,
                                                    cashClosings = cashClosings,
                                                    debts = debts,
                                                    activityLogs = activityLogs,
                                                    salesReportSummary = salesReportSummary,
                                                    onPeriodChange = viewModel::setReportPeriod,
                                                    onDateKeyChange = viewModel::setSelectedDateKey,
                                                    onShiftMonth = viewModel::shiftSelectedMonth,
                                                    onShiftYear = viewModel::shiftSelectedYear,
                                                    rangeStartDateKey = reportRangeStart,
                                                    rangeEndDateKey = reportRangeEnd,
                                                    rangeError = reportRangeError,
                                                    todayDateKey = currentTodayKey,
                                                    periodComparison = reportComparison,
                                                    salesOrders = salesOrders,
                                                    menuCosts = if (!isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) menuCosts else emptyMap(),
                                                    balancesVisible = balancesVisible,
                                                    onToggleBalances = viewModel::toggleBalancesVisible,
                                                    onSelectDateRange = { s, e -> viewModel.setReportDateRange(s, e) },
                                                    onSelectDateRangePreset = viewModel::applyReportDateRangePreset,
                                                    chartTitleOverride = reportChartTitleOverride,
                                                    onPrintReport = { title, subtitle ->
                                                        printTarget = PrintTarget.Report(title, subtitle, reportTransactions)
                                                    },
                                                    onPrintPosOrder = { order ->
                                                        printTarget = PrintTarget.PosReceipt(order)
                                                    },
                                                    onCancelOrReturnPosOrder = { order, targetStatus, reason ->
                                                        val actionKind = if (targetStatus == OrderStatus.RETURNED) {
                                                            ApprovalActionKind.RETUR
                                                        } else {
                                                            ApprovalActionKind.BATAL_PESANAN
                                                        }
                                                        val policy = suiteState.approvalPolicy
                                                        val needsPin = (actionKind == ApprovalActionKind.BATAL_PESANAN && policy.requirePinCancel) ||
                                                            (actionKind == ApprovalActionKind.RETUR && policy.requirePinReturn)
                                                        if (needsPin) {
                                                            pendingApprovalPrompt = Triple(
                                                                actionKind,
                                                                "Struk ${order.receiptNumber} • ${Formatters.formatRupiah(order.finalTotal)}"
                                                            ) { approvedReason ->
                                                                posViewModel.cancelOrReturnOrder(order, targetStatus, approvedReason)
                                                                suiteViewModel.logApprovalAction(
                                                                    actionKind = actionKind,
                                                                    referenceLabel = order.receiptNumber,
                                                                    reason = approvedReason,
                                                                    amount = order.finalTotal,
                                                                    discountAmount = order.discountAmount,
                                                                    approverName = status.currentUser.displayName,
                                                                    approverRole = realRole
                                                                )
                                                            }
                                                        } else {
                                                            posViewModel.cancelOrReturnOrder(order, targetStatus, reason)
                                                        }
                                                    },
                                                    onLogBackupDownload = viewModel::logBackupDownload,
                                                    onSaveBackupToDrive = if (realRole.canBackupData && !isStaffModeActive) {
                                                        {
                                                            if (!isBackupBusy) {
                                                                isBackupBusy = true
                                                                backupBusyMessage = "Menyiapkan cadangan..."
                                                                scope.launch {
                                                                    val res = fullBackupRepository.exportCompleteBackupJson(
                                                                        context = context,
                                                                        exportedByEmail = currentUserEmail,
                                                                        exportedByName = currentUserName,
                                                                        activeCabangId = selectedCabangId,
                                                                        includeReceiptPhotos = includeReceiptPhotosInBackup
                                                                    )
                                                                    isBackupBusy = false
                                                                    backupBusyMessage = ""
                                                                    res.onSuccess { exported ->
                                                                        val driveIntent = GoogleDriveBackupHelper.buildSaveToDriveIntent(context, exported.file)
                                                                        val info = LastBackupInfo(
                                                                            timestampMillis = System.currentTimeMillis(),
                                                                            fileName = exported.file.name,
                                                                            totalRecords = exported.totalRecords,
                                                                            destinationLabel = if (driveIntent != null) "Google Drive" else "File Cadangan",
                                                                            fileSizeBytes = exported.fileSizeBytes
                                                                        )
                                                                        GoogleDriveBackupHelper.saveLastBackupInfo(context, info)
                                                                        lastBackupInfo = info
                                                                        viewModel.logBackupSaved(info.destinationLabel, exported.totalRecords)
                                                                        if (driveIntent != null) {
                                                                            context.startActivity(driveIntent)
                                                                            snackbarHostState.showSnackbar("Membuka Google Drive (${exported.totalRecords} data siap disimpan).")
                                                                        } else {
                                                                            pendingBackupExportToSave = exported
                                                                            snackbarHostState.showSnackbar("Pilih folder Google Drive atau penyimpanan HP.")
                                                                        }
                                                                    }.onFailure { err ->
                                                                        snackbarHostState.showSnackbar("Gagal menyiapkan cadangan: ${err.message}")
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    } else null,
                                                    branchLabel = selectedCabangLabel,
                                                    multiBranchSummary = multiBranchSummary,
                                                    interBranchTransfers = interBranchTransfers,
                                                    onSettleInterBranchTransfer = if ((realRole == UserRole.CEO || realRole == UserRole.OWNER) && !isStaffModeActive) {
                                                        viewModel::settleInterBranchTransfer
                                                    } else null
                                                )
                                            }
                                        }

                                        composable(ROUTE_LAINNYA) {
                                            val effectiveTutupKasDateKey = if (isExecutive && !isStaffModeActive) tutupKasDateKey else currentTodayKey
                                            val effectiveModalBranchId = if (selectedCabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else selectedCabangId.ifBlank { DEFAULT_CABANG_ID }
                                            val tutupKasTunaiInOut = remember(allTransactions, effectiveTutupKasDateKey) {
                                                viewModel.computeTodayTunaiInOut(allTransactions, effectiveTutupKasDateKey)
                                            }
                                            val tutupKasAdjNet = remember(drawerMovements, effectiveTutupKasDateKey) {
                                                WarungViewModel.calculateTodayDrawerMovementNet(drawerMovements, effectiveTutupKasDateKey)
                                            }
                                            val tutupKasResolvedModal = remember(
                                                dailyDrawerModals,
                                                effectiveModalBranchId,
                                                effectiveTutupKasDateKey,
                                                todayResolvedDrawerModal
                                            ) {
                                                val legacyFallback = if (todayResolvedDrawerModal.sourceDateKey == null && !todayResolvedDrawerModal.isExplicitForDate) {
                                                    todayResolvedDrawerModal.amount
                                                } else {
                                                    0L
                                                }
                                                DailyDrawerModal.resolveForDate(
                                                    records = dailyDrawerModals,
                                                    cabangId = effectiveModalBranchId,
                                                    targetDateKey = effectiveTutupKasDateKey,
                                                    legacyFallbackAmount = legacyFallback
                                                )
                                            }
                                            KelolaScreen(
                                                userRole = role,
                                                darkMode = darkMode,
                                                selectedTab = kelolaSubTab,
                                                onSelectTab = { kelolaSubTab = it },
                                                onToggleDarkMode = viewModel::toggleDarkMode,
                                                onLoadFullMenuPhoto = posViewModel::loadMenuMediumPhoto,
                                                onOpenAccountManager = { showAccessSheet = true },
                                                todayTunaiInOut = tutupKasTunaiInOut,
                                                cashClosings = cashClosings,
                                                debts = debts,
                                                allTransactions = allTransactions,
                                                categories = categories,
                                                platforms = platforms,
                                                activityLogs = activityLogs,
                                                isSaving = isSaving || isPosSaving,
                                                onSaveCashClosing = { dateKey, opening, cashIn, cashOut, actual, note, drawerAdjNet ->
                                                    viewModel.saveCashClosing(
                                                        dateKey = dateKey,
                                                        openingCash = opening,
                                                        cashInToday = cashIn,
                                                        cashOutToday = cashOut,
                                                        actualCash = actual,
                                                        note = note,
                                                        viaStaffMode = isStaffModeActive,
                                                        drawerAdjustmentNet = drawerAdjNet
                                                    )
                                                },
                                                onPrintCashClosing = { record ->
                                                    printTarget = PrintTarget.CashClosing(record)
                                                },
                                                drawerInitialAmount = drawerInitialAmount,
                                                drawerAdjustmentNetToday = todayDrawerAdjustmentNet,
                                                drawerMovements = drawerMovements,
                                                uangLaciBalance = uangLaciBalance,
                                                balancesVisible = balancesVisible,
                                                onToggleBalances = viewModel::toggleBalancesVisible,
                                                onEditDrawerInitial = if (
                                                    (isExecutive && !isStaffModeActive) ||
                                                    !todayResolvedDrawerModal.isExplicitForDate
                                                ) {
                                                    { drawerModalDialogDateKey = effectiveTutupKasDateKey }
                                                } else null,
                                                onAddToDrawer = if (isExecutive && !isStaffModeActive) {
                                                    { activeDrawerMovementKind = DrawerMovementKind.TAMBAH }
                                                } else null,
                                                onTakeFromDrawer = if (isExecutive && !isStaffModeActive) {
                                                    { activeDrawerMovementKind = DrawerMovementKind.AMBIL }
                                                } else null,
                                                onDeleteDrawerMovement = if (role == UserRole.CEO && !isStaffModeActive) {
                                                    viewModel::deleteDrawerMovement
                                                } else null,
                                                dailyDrawerModals = dailyDrawerModals,
                                                todayResolvedDrawerModal = todayResolvedDrawerModal,
                                                onEditDrawerModalForDate = { dKey ->
                                                    if ((isExecutive && !isStaffModeActive) || (dKey == currentTodayKey && !todayResolvedDrawerModal.isExplicitForDate)) {
                                                        drawerModalDialogDateKey = dKey
                                                    }
                                                },
                                                tutupKasDateKey = effectiveTutupKasDateKey,
                                                onSelectTutupKasDateKey = if (isExecutive && !isStaffModeActive) {
                                                    { dKey -> tutupKasDateKey = dKey }
                                                } else null,
                                                tutupKasModalAmount = tutupKasResolvedModal.amount,
                                                tutupKasModalExplicit = tutupKasResolvedModal.isExplicitForDate,
                                                tutupKasModalSourceDateKey = tutupKasResolvedModal.sourceDateKey,
                                                tutupKasAdjustmentNet = tutupKasAdjNet,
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
                                                onUpdateCategory = viewModel::updateCategory,
                                                onAddPlatform = { name ->
                                                    viewModel.addPlatform(name)
                                                },
                                                onUpdatePlatform = viewModel::updatePlatform,
                                                menus = menus,
                                                menuCosts = if (isStaffModeActive) emptyMap() else menuCosts,
                                                menuCategories = menuCategories,
                                                visibleMenuCategories = visibleMenuCats,
                                                salesOrders = salesOrders,
                                                menuFormError = menuFormError,
                                                onClearMenuFormError = posViewModel::clearMenuFormError,
                                                onAddMenuCategory = { name, onAdded ->
                                                    posViewModel.addMenuCategory(name, onAdded)
                                                },
                                                onUpdateMenuCategory = posViewModel::updateMenuCategory,
                                                onSaveMenu = { existingId, name, category, sellPrice, costPrice, available, favorite, bestSeller, trackStock, stockQty, lowStockThreshold, photoBase64, variantsJson, onSuccess ->
                                                    posViewModel.saveMenuItem(
                                                        existingId = existingId,
                                                        name = name,
                                                        category = category,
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
                                                        onSuccess = onSuccess
                                                    )
                                                },
                                                onToggleMenuAvailability = posViewModel::toggleMenuAvailability,
                                                onToggleMenuFavorite = posViewModel::toggleMenuFavorite,
                                                onToggleMenuBestSeller = posViewModel::toggleMenuBestSeller,
                                                onDeleteMenu = posViewModel::deleteMenuItem,
                                                canUseStaffMode = canUseStaffMode,
                                                isStaffModeActive = isStaffModeActive,
                                                realRoleLabel = realRole.label,
                                                onEnterStaffMode = requestEnterStaffMode,
                                                onExitStaffMode = { showStaffUnlockDialog = true },
                                                branchName = selectedCabangLabel,
                                                menuCabangOverrides = menuCabangOverrides,
                                                onSaveBranchOverride = if (!isAllCabangSelected && !isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) {
                                                    { menuId, enabled, sellOv, costOv, avail, trackStk, stkQty, lowThr ->
                                                        posViewModel.saveMenuCabangOverride(
                                                            menuId = menuId,
                                                            cabangId = selectedCabangId,
                                                            enabled = enabled,
                                                            sellPriceOverride = sellOv,
                                                            costPriceOverride = if (costOv > 0L) costOv else null,
                                                            available = avail,
                                                            trackStock = trackStk,
                                                            stockQty = stkQty,
                                                            lowStockThreshold = lowThr
                                                        )
                                                    }
                                                } else null,
                                                canTransferBetweenBranches = !isStaffModeActive && cabangList.size >= 2 && (
                                                    realRole == UserRole.CEO || status.currentUser.assignedCabangIds().size >= 2
                                                ),
                                                interBranchTransfers = interBranchTransfers,
                                                onOpenInterBranchTransfer = { showTransferCabangDialog = true },
                                                onSettleInterBranchTransfer = if (!isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) {
                                                    viewModel::settleInterBranchTransfer
                                                } else null,
                                                bonInvoices = if (isStaffModeActive) emptyList() else bonInvoices,
                                                bonBankSettings = bonBankSettings,
                                                bonSuggestedNumber = bonSuggestedNumber,
                                                bonPrefillDraft = pendingBonPrefillDraft,
                                                onConsumeBonPrefillDraft = { pendingBonPrefillDraft = null },
                                                bonIsSaving = bonIsSaving,
                                                onSaveBon = { existing, invNum, dKey, cust, addr, items, disc, note, showBank, st, pm, due, srcOrder, onSaved ->
                                                    invoiceViewModel.saveInvoice(
                                                        existing = existing,
                                                        invoiceNumber = invNum,
                                                        dateKey = dKey,
                                                        customerName = cust,
                                                        customerAddress = addr,
                                                        items = items,
                                                        discountAmount = disc,
                                                        note = note,
                                                        showBankBox = showBank,
                                                        status = st,
                                                        paymentMethod = pm,
                                                        dueDateKey = due,
                                                        sourceOrderId = srcOrder,
                                                        actorRole = role,
                                                        viaStaffMode = isStaffModeActive,
                                                        onSaved = onSaved
                                                    )
                                                },
                                                onMarkBonSettled = { inv, pm ->
                                                    invoiceViewModel.markSettled(inv, pm, role)
                                                },
                                                onDeleteBon = { inv ->
                                                    invoiceViewModel.deleteInvoice(inv)
                                                },
                                                onSaveBonBankSettings = { bankName, accNum, accOwner, sigBase64, sigLabel, sigScale, sigOx, sigOy, sigRot, onSuccess ->
                                                    invoiceViewModel.saveBankSettings(
                                                        cabangId = selectedCabangId,
                                                        bankName = bankName,
                                                        accountNumber = accNum,
                                                        accountOwner = accOwner,
                                                        ownerSignatureBase64 = sigBase64,
                                                        ownerSignatureLabel = sigLabel,
                                                        ownerSignatureScale = sigScale,
                                                        ownerSignatureOffsetX = sigOx,
                                                        ownerSignatureOffsetY = sigOy,
                                                        ownerSignatureRotation = sigRot,
                                                        onSuccess = onSuccess
                                                    )
                                                },
                                                onRefreshBonNumber = {
                                                    invoiceViewModel.refreshNextInvoiceNumber(currentTodayKey)
                                                },
                                                onBonFeedback = { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                },
                                                selectedCabang = selectedCabang,
                                                scheduledOrders = scheduledOrders,
                                                scheduledIsSaving = scheduledIsSaving,
                                                onCreateScheduledOrder = { defaultDate ->
                                                    editingScheduledOrder = null
                                                    scheduledDefaultDateKey = defaultDate
                                                    showScheduledOrderSheet = true
                                                },
                                                onEditScheduledOrder = { order ->
                                                    editingScheduledOrder = order
                                                    scheduledDefaultDateKey = order.dateKey
                                                    showScheduledOrderSheet = true
                                                },
                                                onDuplicateScheduledOrder = { order ->
                                                    scheduledOrderViewModel.duplicateOrder(
                                                        source = order,
                                                        cabangName = selectedCabangLabel,
                                                        actorRole = role,
                                                        viaStaffMode = isStaffModeActive
                                                    ) { res ->
                                                        res.onSuccess {
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar("Pesanan berhasil diduplikasi (DP direset Rp 0).")
                                                            }
                                                        }
                                                    }
                                                },
                                                onUpdateScheduledOrderStatus = { order, targetStatus, settlementMethod ->
                                                    scheduledOrderViewModel.updateOrderStatus(
                                                        order = order,
                                                        targetStatus = targetStatus,
                                                        settlementWallet = settlementMethod,
                                                        actorRole = role,
                                                        viaStaffMode = isStaffModeActive,
                                                        cabangName = selectedCabangLabel
                                                    ) { res ->
                                                        res.onSuccess {
                                                            val msg = when (targetStatus) {
                                                                ScheduledOrderStatus.SELESAI -> "Pesanan selesai & pelunasan tercatat."
                                                                ScheduledOrderStatus.BATAL -> "Pesanan dibatalkan."
                                                                else -> "Status pesanan diubah ke ${targetStatus.label}."
                                                            }
                                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                                        }
                                                    }
                                                },
                                                onCreateBonFromScheduledOrder = { order ->
                                                    pendingBonPrefillDraft = ScheduledOrderCalculations.toInvoiceRecord(
                                                        order = order,
                                                        nextInvoiceNumber = bonSuggestedNumber.ifBlank { "WN-C1-BON" },
                                                        branchLabel = selectedCabangLabel
                                                    )
                                                    kelolaSubTab = KelolaSubTab.BON_FAKTUR
                                                },
                                                onScheduledFeedback = { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                },
                                                themeSettings = opsThemeSettings,
                                                cabangId = selectedCabangId,
                                                lowPowerMode = lowPowerMode,
                                                lowPowerAutoNote = lowPowerAutoNote,
                                                opsIsSaving = opsIsSaving,
                                                onToggleLowPowerMode = onLowPowerModeChanged,
                                                onSaveThemeSettings = { newSettings ->
                                                    opsViewModel.saveThemeSettings(newSettings)
                                                },
                                                onResetThemeColors = { applyAll ->
                                                    opsViewModel.resetThemeColors(selectedCabangId, applyAll)
                                                },
                                                onLoadSampleData = {
                                                    opsViewModel.loadSampleData(selectedCabangId)
                                                },
                                                onDownloadBackupJson = {
                                                    if (!isBackupBusy) {
                                                        isBackupBusy = true
                                                        backupBusyMessage = "Menyiapkan cadangan..."
                                                        scope.launch {
                                                            val res = fullBackupRepository.exportCompleteBackupJson(
                                                                context = context,
                                                                exportedByEmail = currentUserEmail,
                                                                exportedByName = currentUserName,
                                                                activeCabangId = selectedCabangId,
                                                                includeReceiptPhotos = includeReceiptPhotosInBackup
                                                            )
                                                            isBackupBusy = false
                                                            backupBusyMessage = ""
                                                            res.onSuccess { exported ->
                                                                val info = LastBackupInfo(
                                                                    timestampMillis = System.currentTimeMillis(),
                                                                    fileName = exported.file.name,
                                                                    totalRecords = exported.totalRecords,
                                                                    destinationLabel = "Bagikan JSON",
                                                                    fileSizeBytes = exported.fileSizeBytes
                                                                )
                                                                GoogleDriveBackupHelper.saveLastBackupInfo(context, info)
                                                                lastBackupInfo = info
                                                                viewModel.logBackupSaved("Bagikan JSON", exported.totalRecords)
                                                                context.startActivity(
                                                                    GoogleDriveBackupHelper.buildShareBackupIntent(context, exported.file)
                                                                )
                                                                snackbarHostState.showSnackbar("Cadangan lengkap (${exported.totalRecords} data) siap disimpan/dibagikan.")
                                                            }.onFailure { err ->
                                                                snackbarHostState.showSnackbar("Gagal membuat cadangan: ${err.message}")
                                                            }
                                                        }
                                                    }
                                                },
                                                lastBackupInfo = lastBackupInfo,
                                                includeReceiptPhotosInBackup = includeReceiptPhotosInBackup,
                                                isBackupBusy = isBackupBusy,
                                                backupBusyMessage = backupBusyMessage,
                                                onToggleIncludeReceiptPhotos = { enabled ->
                                                    includeReceiptPhotosInBackup = enabled
                                                    GoogleDriveBackupHelper.setIncludeReceiptPhotos(context, enabled)
                                                },
                                                onSaveBackupToDrive = {
                                                    if (!isBackupBusy) {
                                                        isBackupBusy = true
                                                        backupBusyMessage = "Menyiapkan cadangan..."
                                                        scope.launch {
                                                            val res = fullBackupRepository.exportCompleteBackupJson(
                                                                context = context,
                                                                exportedByEmail = currentUserEmail,
                                                                exportedByName = currentUserName,
                                                                activeCabangId = selectedCabangId,
                                                                includeReceiptPhotos = includeReceiptPhotosInBackup
                                                            )
                                                            isBackupBusy = false
                                                            backupBusyMessage = ""
                                                            res.onSuccess { exported ->
                                                                val driveIntent = GoogleDriveBackupHelper.buildSaveToDriveIntent(context, exported.file)
                                                                val info = LastBackupInfo(
                                                                    timestampMillis = System.currentTimeMillis(),
                                                                    fileName = exported.file.name,
                                                                    totalRecords = exported.totalRecords,
                                                                    destinationLabel = if (driveIntent != null) "Google Drive" else "File Cadangan",
                                                                    fileSizeBytes = exported.fileSizeBytes
                                                                )
                                                                GoogleDriveBackupHelper.saveLastBackupInfo(context, info)
                                                                lastBackupInfo = info
                                                                viewModel.logBackupSaved(info.destinationLabel, exported.totalRecords)
                                                                if (driveIntent != null) {
                                                                    context.startActivity(driveIntent)
                                                                    snackbarHostState.showSnackbar("Membuka Google Drive (${exported.totalRecords} data siap disimpan).")
                                                                } else {
                                                                    pendingBackupExportToSave = exported
                                                                }
                                                            }.onFailure { err ->
                                                                snackbarHostState.showSnackbar("Gagal menyiapkan cadangan: ${err.message}")
                                                            }
                                                        }
                                                    }
                                                },
                                                onSaveBackupToFolder = {
                                                    if (!isBackupBusy) {
                                                        isBackupBusy = true
                                                        backupBusyMessage = "Menyiapkan file..."
                                                        scope.launch {
                                                            val res = fullBackupRepository.exportCompleteBackupJson(
                                                                context = context,
                                                                exportedByEmail = currentUserEmail,
                                                                exportedByName = currentUserName,
                                                                activeCabangId = selectedCabangId,
                                                                includeReceiptPhotos = includeReceiptPhotosInBackup
                                                            )
                                                            isBackupBusy = false
                                                            backupBusyMessage = ""
                                                            res.onSuccess { exported ->
                                                                pendingBackupExportToSave = exported
                                                            }.onFailure { err ->
                                                                snackbarHostState.showSnackbar("Gagal menyiapkan cadangan: ${err.message}")
                                                            }
                                                        }
                                                    }
                                                },
                                                onRestoreBackupFromDrive = {
                                                    if (!isBackupBusy && realRole == UserRole.CEO && !isStaffModeActive) {
                                                        openBackupRestoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                                    }
                                                },
                                                onWipeAllData = {
                                                    opsViewModel.wipeAllData()
                                                },
                                                isRebuildingSummaries = isRebuildingSummaries,
                                                onRebuildSummaries = {
                                                    viewModel.rebuildAllSummaries()
                                                },
                                                customers = opsCustomers,
                                                onSaveCustomer = { existing, name, phone, address, note ->
                                                    opsViewModel.saveCustomer(existing, selectedCabangId, name, phone, address, note)
                                                },
                                                onDeleteCustomer = { id ->
                                                    opsViewModel.deleteCustomer(id)
                                                },
                                                suppliers = opsSuppliers,
                                                onSaveSupplier = { existing, name, contact, address, debtAmount, note ->
                                                    opsViewModel.saveSupplier(existing, selectedCabangId, name, contact, address, debtAmount, note)
                                                },
                                                onDeleteSupplier = { id ->
                                                    opsViewModel.deleteSupplier(id)
                                                },
                                                stockItems = opsStockItems,
                                                onSaveStockItem = { existing, name, unit, qty, minQty, note ->
                                                    opsViewModel.saveStockItem(existing, selectedCabangId, name, unit, qty, minQty, note)
                                                },
                                                onAdjustStockQty = { item, delta ->
                                                    opsViewModel.adjustStockQty(item, delta)
                                                },
                                                onDeleteStockItem = { id ->
                                                    opsViewModel.deleteStockItem(id)
                                                },
                                                returns = opsReturns,
                                                onRecordReturn = { itemName, qty, refundAmount, wallet, reason ->
                                                    opsViewModel.createReturn(selectedCabangId, itemName, qty, refundAmount, wallet, reason, role)
                                                },
                                                discounts = opsDiscounts,
                                                onSaveDiscount = { existing, name, mode, value, startKey, endKey, targetMenu, active ->
                                                    opsViewModel.saveDiscount(existing, selectedCabangId, name, mode, value, startKey, endKey, targetMenu, active)
                                                },
                                                onDeleteDiscount = { id ->
                                                    opsViewModel.deleteDiscount(id)
                                                },
                                                dapurContent = {
                                                    DapurSection(
                                                        tickets = suiteState.kitchenTickets,
                                                        onAdvanceStatus = { ticket, next ->
                                                            suiteViewModel.updateKitchenStatus(ticket, next)
                                                        },
                                                        onPrintTicket = { ticket ->
                                                            KitchenTicketPrinter.printKitchenTicket(context, ticket)
                                                        }
                                                    )
                                                },
                                                mejaContent = {
                                                    MejaBillSection(
                                                        userRole = role,
                                                        tables = suiteState.tables,
                                                        openBills = suiteState.openBills,
                                                        menus = menus,
                                                        onAddTable = { name, cap ->
                                                            suiteViewModel.addTable(name, cap)
                                                        },
                                                        onDeleteTable = { tbl ->
                                                            suiteViewModel.deleteTable(tbl)
                                                        },
                                                        onOpenOrAddItems = { tbl, existingBill, items, cust, phone, note, sendKitchen ->
                                                            suiteViewModel.openOrAddToTableBill(
                                                                table = tbl,
                                                                existingBill = existingBill,
                                                                cabangName = selectedCabangLabel,
                                                                newItems = items,
                                                                customerName = cust,
                                                                customerPhone = phone,
                                                                note = note,
                                                                sendToKitchen = sendKitchen
                                                            ) { _, ticket ->
                                                                if (ticket != null && suiteState.billingSettings.autoPrintKitchenTicket) {
                                                                    KitchenTicketPrinter.printKitchenTicket(context, ticket)
                                                                }
                                                            }
                                                        },
                                                        onRequestRemoveItem = { bill, line ->
                                                            if (line.sentToKitchen && suiteState.approvalPolicy.requirePinKitchenDelete) {
                                                                pendingApprovalPrompt = Triple(
                                                                    ApprovalActionKind.HAPUS_ITEM_DAPUR,
                                                                    "${bill.tableName} • ${line.qty}x ${line.menuName}"
                                                                ) { reason ->
                                                                    suiteViewModel.removeItemFromBill(bill, line.lineId, status.currentUser.displayName, realRole, reason)
                                                                }
                                                            } else {
                                                                suiteViewModel.removeItemFromBill(bill, line.lineId, status.currentUser.displayName, realRole, "Hapus item")
                                                            }
                                                        },
                                                        onMoveBill = { bill, fromTbl, toTbl ->
                                                            suiteViewModel.moveBillToTable(bill, fromTbl, toTbl)
                                                        },
                                                        onMergeBills = { primary, secondary ->
                                                            suiteViewModel.mergeBills(primary, secondary)
                                                        },
                                                        onPayBill = { bill, method, amount, qtyMap ->
                                                            suiteViewModel.payOpenBill(
                                                                bill = bill,
                                                                paymentMethod = method,
                                                                amountToPay = amount,
                                                                qtyByLineId = qtyMap,
                                                                role = role,
                                                                stockItems = opsStockItems,
                                                                menus = menus
                                                            ) { paidOrder ->
                                                                if (PrinterSettingsManager.isAutoPrintEnabled(context)) {
                                                                    val targetPrinter = BluetoothPrinterHelper.getSavedPrinter(context)
                                                                    if (targetPrinter == null) {
                                                                        unprintedOrderBanner = paidOrder
                                                                        scope.launch { snackbarHostState.showSnackbar("Printer belum terhubung") }
                                                                    } else {
                                                                        scope.launch {
                                                                            val res = withContext(Dispatchers.IO) {
                                                                                BluetoothPrinterHelper.printPosOrderDirect(context, paidOrder, cabang = selectedCabang)
                                                                            }
                                                                            if (res.isSuccess) {
                                                                                unprintedOrderBanner = null
                                                                                snackbarHostState.showSnackbar("Struk dicetak ke ${targetPrinter.name}")
                                                                            } else {
                                                                                unprintedOrderBanner = paidOrder
                                                                                snackbarHostState.showSnackbar("Gagal terhubung ke ${targetPrinter.name}. Periksa printer Bluetooth.")
                                                                            }
                                                                        }
                                                                    }
                                                                } else {
                                                                    justPaidOrder = paidOrder
                                                                }
                                                            }
                                                        },
                                                        onRequestCancelBill = { bill ->
                                                            if (suiteState.approvalPolicy.requirePinCancel) {
                                                                pendingApprovalPrompt = Triple(
                                                                    ApprovalActionKind.BATAL_PESANAN,
                                                                    "Bill ${bill.tableName} (${bill.queueNumber})"
                                                                ) { reason ->
                                                                    suiteViewModel.cancelOpenBill(bill, status.currentUser.displayName, realRole, reason)
                                                                }
                                                            } else {
                                                                suiteViewModel.cancelOpenBill(bill, status.currentUser.displayName, realRole, "Dibatalkan")
                                                            }
                                                        },
                                                        onPrintKitchenTicketForBill = { bill ->
                                                            suiteViewModel.createKitchenTicket(
                                                                cabangName = selectedCabangLabel,
                                                                orderType = OrderType.MAKAN_DI_TEMPAT,
                                                                tableNumber = bill.tableName,
                                                                items = bill.parseItems().map { it.toOrderItemLine() },
                                                                note = bill.note,
                                                                existingQueueNumber = bill.queueNumber
                                                            ) { ticket ->
                                                                KitchenTicketPrinter.printKitchenTicket(context, ticket)
                                                            }
                                                        }
                                                    )
                                                },
                                                resepContent = {
                                                    ResepMenuSection(
                                                        userRole = role,
                                                        menus = menus,
                                                        stockItems = opsStockItems,
                                                        recipes = suiteState.recipes,
                                                        onSaveRecipe = { menuId, menuName, ingredients ->
                                                            suiteViewModel.saveRecipe(menuId, menuName, ingredients, opsStockItems)
                                                        }
                                                    )
                                                },
                                                pembelianContent = {
                                                    PembelianBahanSection(
                                                        userRole = role,
                                                        suppliers = opsSuppliers,
                                                        stockItems = opsStockItems,
                                                        purchases = suiteState.purchases,
                                                        onRecordPurchase = { supId, supName, stock, qty, price, pm, note ->
                                                            suiteViewModel.recordPurchase(supId, supName, stock, qty, price, pm, note, role)
                                                        }
                                                    )
                                                },
                                                labaRugiContent = {
                                                    LabaRugiSection(
                                                        userRole = role,
                                                        branchLabel = selectedCabangLabel,
                                                        periodTitle = currentTodayKey.take(7),
                                                        periodSubtitle = selectedCabangLabel,
                                                        transactions = allTransactions,
                                                        salesOrders = salesOrders,
                                                        menuCostsByMenuId = menuCosts,
                                                        recipes = suiteState.recipes,
                                                        stockItems = opsStockItems,
                                                        onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                                    )
                                                },
                                                hariPalingRamaiContent = {
                                                    if (role.canManageCategoriesAndPlatforms && !isStaffModeActive) {
                                                        HariPalingRamaiScreen(
                                                            branchLabel = selectedCabangLabel,
                                                            salesOrders = salesOrders,
                                                            transactions = allTransactions,
                                                            todayDateKey = currentTodayKey
                                                        )
                                                    }
                                                },
                                                pembatalanDiskonContent = {
                                                    PembatalanDiskonSection(
                                                        userRole = role,
                                                        logs = suiteState.auditLogs
                                                    )
                                                },
                                                pengaturanExtraContent = {
                                                    ApprovalPolicyCard(
                                                        policy = suiteState.approvalPolicy,
                                                        isSaving = suiteState.isSaving,
                                                        onSave = { pinRaw, pct, nom, reqC, reqR, reqK ->
                                                            suiteViewModel.saveApprovalPolicy(pinRaw, pct, nom, reqC, reqR, reqK)
                                                        }
                                                    )
                                                    RestaurantSettingsCard(
                                                        billing = suiteState.billingSettings,
                                                        target = suiteState.targetSettings,
                                                        backupStatus = suiteState.backupStatus,
                                                        isSaving = suiteState.isSaving,
                                                        onSaveBilling = { updated ->
                                                            suiteViewModel.saveBillingSettings(updated, selectedCabangLabel, opsThemeSettings.spreadsheetWebhookUrl)
                                                        },
                                                        onSaveTarget = { daily, monthly ->
                                                            suiteViewModel.saveTargetSettings(daily, monthly)
                                                        },
                                                        onBackupNow = {
                                                            val snap = DailyDigestCalculator.build(
                                                                dateKey = currentTodayKey,
                                                                branchName = selectedCabangLabel,
                                                                transactions = allTransactions,
                                                                cashClosings = cashClosings,
                                                                salesOrders = salesOrders
                                                            )
                                                            suiteViewModel.runBackupNow(opsThemeSettings.spreadsheetWebhookUrl, snap)
                                                        }
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                        if (!hideShellBars && !isBerandaRoute && !isKasirRoute) {
                            com.example.ui.components.CollapsingHeaderLayout(
                                modifier = Modifier.fillMaxSize(),
                                pinnedContent = {},
                                collapsibleContent = collapsibleBranchHeaderRow,
                                resetKey = currentRoute
                            ) {
                                shellMainContentBox()
                            }
                        } else {
                            shellMainContentBox()
                        }
                    }
                }
                }

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = !hideShellBars,
                    drawerContent = drawerContentBlock
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.example.ui.components.LocalCompactLandscape provides isCompactLandscape
                    ) {
                        mainScaffoldContent()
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
                val visiblePlatforms = remember(platforms) {
                    viewModel.visiblePlatforms(platforms)
                }
                TransactionFormSheet(
                    userRole = role,
                    initialType = formInitialType,
                    editingTransaction = editingTransaction,
                    visibleIncomeCategories = visibleIncome,
                    visibleExpenseCategories = visibleExpense,
                    visiblePlatforms = visiblePlatforms,
                    allCategories = categories,
                    isSaving = isSaving,
                    onAddCategory = { name, type, onAdded ->
                        viewModel.addCategory(name, type, onAdded)
                    },
                    onUpdateCategory = viewModel::updateCategory,
                    onAddPlatform = { name, onAdded ->
                        viewModel.addPlatform(name, onAdded)
                    },
                    onUploadLampiran = { image, category, dateKey ->
                        viewModel.uploadLampiran(
                            image = image,
                            parentKind = "TRANSACTION",
                            category = category,
                            dateKey = dateKey
                        )
                    },
                    onDismiss = {
                        showFormSheet = false
                        editingTransaction = null
                    },
                    onSave = { existingId, type, netAmount, grossAmount, platformFee, platformName, feeInputMode, feeInputValue, category, paymentMethod, note, receiptPhotoBase64, lampiranIds, dateKey ->
                        viewModel.saveTransaction(
                            existingId = existingId,
                            type = type,
                            netAmount = netAmount,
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
                            dateKey = dateKey,
                            viaStaffMode = isStaffModeActive,
                            onSuccess = {
                                showFormSheet = false
                                editingTransaction = null
                            }
                        )
                    }
                )
            }

            if (showAccessSheet && !isStaffModeActive) {
                AccessManagerSheet(
                    currentUserName = status.currentUser.displayName.ifBlank {
                        currentUserName.ifBlank { currentUserEmail.substringBefore("@") }
                    },
                    currentUserEmail = currentUserEmail,
                    currentRole = realRole,
                    users = users,
                    darkMode = darkMode,
                    isSaving = isSaving,
                    onToggleDarkMode = viewModel::toggleDarkMode,
                    lowPowerMode = lowPowerMode,
                    lowPowerAutoNote = lowPowerAutoNote,
                    onToggleLowPowerMode = onLowPowerModeChanged,
                    onSaveUserRole = viewModel::saveUserRole,
                    onRemoveUser = viewModel::removeUser,
                    onSignOut = {
                        showAccessSheet = false
                        com.example.model.ActiveUserDisplayName.clear()
                        NotificationHelper.clearSessionRole(context)
                        signOut(credentialManager, scope)
                    },
                    staffModeState = if (canUseStaffMode) staffModeState else null,
                    onEnterStaffMode = if (canUseStaffMode) requestEnterStaffMode else null,
                    onManageStaffPin = if (canUseStaffMode) {
                        {
                            showAccessSheet = false
                            if (staffModeState.hasPin) {
                                showStaffPinChangeDialog = true
                            } else {
                                pendingActionAfterPinSetup = null
                                showStaffPinSetupDialog = true
                            }
                        }
                    } else null,
                    onToggleAlwaysStartStaffMode = if (canUseStaffMode) {
                        { enabled ->
                            if (enabled && !staffModeState.hasPin) {
                                showAccessSheet = false
                                pendingActionAfterPinSetup = "ALWAYS_ON"
                                showStaffPinSetupDialog = true
                            } else {
                                staffModeManager.setAlwaysStartInStaffMode(enabled)
                                viewModel.logStaffModeEvent(
                                    action = "PENGATURAN_MODE_STAF",
                                    detail = if (enabled) "Mengaktifkan selalu mulai di Mode Staf" else "Menonaktifkan selalu mulai di Mode Staf"
                                )
                            }
                        }
                    } else null,
                    qrisImageBase64 = qrisImageBase64,
                    qrisPayload = qrisSetting?.qrisPayload,
                    onSaveQrisImage = if (realRole == UserRole.CEO || realRole == UserRole.OWNER) {
                        viewModel::saveQrisImage
                    } else null,
                    onSaveQrisSetting = if (realRole == UserRole.CEO || realRole == UserRole.OWNER) {
                        viewModel::saveQrisSetting
                    } else null,
                    onSaveQrisPayloadOnly = if (realRole == UserRole.CEO || realRole == UserRole.OWNER) {
                        viewModel::saveQrisPayloadOnly
                    } else null,
                    onDeleteQrisImage = if (realRole == UserRole.CEO || realRole == UserRole.OWNER) {
                        viewModel::deleteQrisImage
                    } else null,
                    orderSuccessMusicEnabled = orderSuccessMusicEnabled,
                    onToggleOrderSuccessMusic = viewModel::toggleOrderSuccessMusic,
                    onOpenPrinterSettings = {
                        showAccessSheet = false
                        showPrinterSettingsDialog = true
                    },
                    onOpenBonBankSettings = if (realRole == UserRole.CEO || realRole == UserRole.OWNER) {
                        {
                            showAccessSheet = false
                            showBonBankDialog = true
                        }
                    } else null,
                    bonBankSummary = "${bonBankSettings.bankName} • ${bonBankSettings.accountNumber} • a/n ${bonBankSettings.accountOwner} • ${if (bonBankSettings.hasOwnerSignature) "TTD siap" else "Belum ada TTD"}",
                    cabangList = cabangList,
                    defaultCabangId = selectedCabangId,
                    onOpenCabangManager = if (realRole == UserRole.CEO) {
                        {
                            showAccessSheet = false
                            showCabangManagerDialog = true
                        }
                    } else null,
                    onSaveUserRoleWithBranches = { email, displayName, targetRole, active, cIds ->
                        viewModel.saveUserRole(
                            email = email,
                            displayName = displayName,
                            role = targetRole,
                            active = active,
                            cabangIds = cIds
                        )
                    },
                    onAddUsersBatch = { rawEmails, optionalName, targetRole, cIds, onResult ->
                        viewModel.addUsersBatch(
                            rawEmails = rawEmails,
                            optionalDisplayName = optionalName,
                            role = targetRole,
                            cabangIds = cIds,
                            onResult = onResult
                        )
                    },
                    onDismiss = { showAccessSheet = false }
                )
            }

            val handleOpenNotificationTarget: (String, String, String, List<WarungTransaction>) -> Unit =
                { notifId, targetKindRaw, targetId, allTx ->
                    if (notifId.isNotBlank()) {
                        viewModel.markNotificationRead(notifId)
                    }
                    showNotificationsSheet = false
                    when (NotificationTargetKind.fromRaw(targetKindRaw)) {
                        NotificationTargetKind.TRANSACTION -> {
                            val found = allTx.firstOrNull { it.id == targetId }
                            if (found != null && !found.softDeleted && found.entryKindEnum == EntryKind.OPERASIONAL) {
                                editingTransaction = found
                                formInitialType = found.transactionType
                                showFormSheet = true
                            } else if (found != null && found.softDeleted) {
                                viewModel.setTypeFilter(HistoryTypeFilter.SAMPAH)
                                navigateTo(ROUTE_TRANSAKSI)
                            } else {
                                viewModel.setTypeFilter(HistoryTypeFilter.SEMUA)
                                navigateTo(ROUTE_TRANSAKSI)
                            }
                        }
                        NotificationTargetKind.DEBT -> {
                            kelolaSubTab = KelolaSubTab.KASBON
                            navigateTo(ROUTE_LAINNYA)
                        }
                        NotificationTargetKind.CASH_CLOSING -> {
                            kelolaSubTab = KelolaSubTab.TUTUP_KAS
                            navigateTo(ROUTE_LAINNYA)
                        }
                        NotificationTargetKind.SCHEDULED_ORDER -> {
                            kelolaSubTab = KelolaSubTab.PESANAN_TERJADWAL
                            navigateTo(ROUTE_LAINNYA)
                        }
                        NotificationTargetKind.STOCK -> {
                            kelolaSubTab = KelolaSubTab.STOK
                            navigateTo(ROUTE_LAINNYA)
                        }
                        NotificationTargetKind.SUMMARY -> {
                            kelolaSubTab = KelolaSubTab.LABA_RUGI
                            navigateTo(ROUTE_LAINNYA)
                        }
                    }
                }

            LaunchedEffect(NotificationHelper.inAppBannerEvents, transactionsState) {
                NotificationHelper.inAppBannerEvents.collect { event ->
                    val res = snackbarHostState.showSnackbar(
                        message = "${event.title}: ${event.body}",
                        actionLabel = "Buka",
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        val loadedTx = (transactionsState as? UiState.Success)?.data.orEmpty()
                        handleOpenNotificationTarget(
                            event.notificationId,
                            event.targetKind,
                            event.targetId,
                            loadedTx
                        )
                    }
                }
            }

            LaunchedEffect(pendingPushTarget, transactionsState, isExecutive) {
                val pushTarget = pendingPushTarget ?: return@LaunchedEffect
                if (NotificationTargetKind.fromRaw(pushTarget.targetKind) == NotificationTargetKind.SCHEDULED_ORDER) {
                    handleOpenNotificationTarget(
                        pushTarget.notificationId,
                        pushTarget.targetKind,
                        pushTarget.targetId,
                        emptyList()
                    )
                    onConsumePushTarget()
                    return@LaunchedEffect
                }
                if (!isExecutive) {
                    onConsumePushTarget()
                    return@LaunchedEffect
                }
                val loadedTx = (transactionsState as? UiState.Success)?.data ?: return@LaunchedEffect
                handleOpenNotificationTarget(
                    pushTarget.notificationId,
                    pushTarget.targetKind,
                    pushTarget.targetId,
                    loadedTx
                )
                onConsumePushTarget()
            }

            if (showNotificationsSheet) {
                val currentTxList = (transactionsState as? UiState.Success)?.data.orEmpty()
                NotificationCenterSheet(
                    notifications = notifications,
                    unreadCount = unreadNotificationCount,
                    currentUserEmail = currentUserEmail,
                    balancesVisible = balancesVisible,
                    balanceCountdownSeconds = balanceCountdown,
                    notificationPrefs = notificationPrefs,
                    hasPushPermission = hasPushPermission,
                    userRole = role,
                    onToggleBalances = viewModel::toggleBalancesVisible,
                    onMarkRead = viewModel::markNotificationRead,
                    onMarkAllRead = viewModel::markAllNotificationsRead,
                    onOpenNotification = { notif: WarungNotification ->
                        handleOpenNotificationTarget(
                            notif.id,
                            notif.targetKind,
                            notif.targetId,
                            currentTxList
                        )
                    },
                    onUpdatePrefs = viewModel::updateNotificationPrefs,
                    onRequestPushPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenSystemSettings = {
                        NotificationHelper.openSystemNotificationSettings(context)
                    },
                    onSendTestNotification = {
                        val sent = NotificationHelper.showTestNotification(
                            context = context,
                            soundEnabled = notificationPrefs.soundEnabled
                        )
                        if (sent) {
                            scope.launch {
                                snackbarHostState.showSnackbar("Notifikasi tes dikirim ke layar HP")
                            }
                        } else {
                            NotificationHelper.openSystemNotificationSettings(context)
                        }
                    },
                    cabangList = cabangList,
                    selectedBranchFilter = notificationBranchFilter,
                    onSelectBranchFilter = if (realRole == UserRole.CEO && !isStaffModeActive) viewModel::setNotificationBranchFilter else null,
                    onDismiss = { showNotificationsSheet = false }
                )
            }

            pendingRestorePayload?.let { (preview, rawJson) ->
                AlertDialog(
                    onDismissRequest = { if (!isBackupBusy) pendingRestorePayload = null },
                    title = {
                        Text(
                            text = "Pulihkan Data Cadangan?",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Tanggal cadangan: ${preview.exportedAt}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Dibuat oleh: ${preview.exportedBy} (v${preview.version})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = "Total ${preview.totalRecords} data akan dipulihkan:",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text("• Transaksi: ${preview.transactionsCount}", style = MaterialTheme.typography.bodySmall)
                            Text("• Menu: ${preview.menusCount}", style = MaterialTheme.typography.bodySmall)
                            Text("• Pelanggan: ${preview.customersCount}", style = MaterialTheme.typography.bodySmall)
                            Text("• Kasbon / Utang: ${preview.debtsCount}", style = MaterialTheme.typography.bodySmall)
                            Text("• Pesanan / Makol / Jadwal: ${preview.ordersCount}", style = MaterialTheme.typography.bodySmall)
                            if (preview.isLegacyV1) {
                                Text(
                                    text = "File cadangan versi lama (v1) akan disesuaikan otomatis.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Akun CEO yang sedang aktif tidak akan ditimpa demi keamanan akses.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            enabled = !isBackupBusy,
                            onClick = {
                                isBackupBusy = true
                                backupBusyMessage = "Memulihkan data..."
                                pendingRestorePayload = null
                                scope.launch {
                                    val res = fullBackupRepository.restoreFromBackupJson(rawJson)
                                    isBackupBusy = false
                                    backupBusyMessage = ""
                                    res.onSuccess { restored ->
                                        viewModel.logBackupRestored(restored.restoredRecords)
                                        viewModel.invalidateFullHistoryCache()
                                        viewModel.rebuildAllSummaries()
                                        val skipInfo = if (restored.skippedRecords > 0) ", ${restored.skippedRecords} dilewati" else ""
                                        snackbarHostState.showSnackbar("Berhasil memulihkan ${restored.restoredRecords} data$skipInfo.")
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar("Gagal memulihkan cadangan: ${err.message}")
                                    }
                                }
                            },
                            modifier = Modifier.testTag("confirm_restore_backup_button")
                        ) {
                            Text("Pulihkan Sekarang")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = !isBackupBusy,
                            onClick = { pendingRestorePayload = null }
                        ) {
                            Text("Batal")
                        }
                    }
                )
            }

            if (showScheduledOrderSheet) {
                ScheduledOrderFormSheet(
                    menus = menus,
                    existingOrder = editingScheduledOrder,
                    isSaving = scheduledIsSaving,
                    defaultDateKey = scheduledDefaultDateKey,
                    onDismiss = {
                        showScheduledOrderSheet = false
                        editingScheduledOrder = null
                    },
                    onSave = { cName, cPhone, dKey, tSlot, oType, addr, items, disc, dpAmt, dpWallet, note, remMorn, remMornTime, remH1, remH1Time, remBefore, remBeforeHours ->
                        val existingOrder = editingScheduledOrder
                        if (existingOrder == null) {
                            scheduledOrderViewModel.createOrder(
                                cabangId = selectedCabangId,
                                cabangName = selectedCabangLabel,
                                customerName = cName,
                                customerPhone = cPhone,
                                dateKey = dKey,
                                timeSlot = tSlot,
                                orderType = oType,
                                deliveryAddress = addr,
                                items = items,
                                discountAmount = disc,
                                dpAmount = dpAmt,
                                dpWallet = dpWallet,
                                note = note,
                                remindMorningH = remMorn,
                                remindMorningTime = remMornTime,
                                remindHMinusOne = remH1,
                                remindHMinusOneTime = remH1Time,
                                remindBeforeHoursEnabled = remBefore,
                                remindBeforeHours = remBeforeHours,
                                actorRole = role,
                                viaStaffMode = isStaffModeActive
                            ) { res ->
                                res.onSuccess {
                                    showScheduledOrderSheet = false
                                    editingScheduledOrder = null
                                    scope.launch {
                                        val dpInfo = if (dpAmt > 0L) " & DP tercatat" else ""
                                        snackbarHostState.showSnackbar("Pesanan terjadwal disimpan$dpInfo.")
                                    }
                                }
                            }
                        } else {
                            scheduledOrderViewModel.updateOrder(
                                existing = existingOrder,
                                cabangName = selectedCabangLabel,
                                customerName = cName,
                                customerPhone = cPhone,
                                dateKey = dKey,
                                timeSlot = tSlot,
                                orderType = oType,
                                deliveryAddress = addr,
                                items = items,
                                discountAmount = disc,
                                dpAmount = dpAmt,
                                dpWallet = dpWallet,
                                note = note,
                                remindMorningH = remMorn,
                                remindMorningTime = remMornTime,
                                remindHMinusOne = remH1,
                                remindHMinusOneTime = remH1Time,
                                remindBeforeHoursEnabled = remBefore,
                                remindBeforeHours = remBeforeHours,
                                actorRole = role,
                                viaStaffMode = isStaffModeActive
                            ) { res ->
                                res.onSuccess {
                                    showScheduledOrderSheet = false
                                    editingScheduledOrder = null
                                    scope.launch { snackbarHostState.showSnackbar("Pesanan terjadwal diperbarui.") }
                                }
                            }
                        }
                    }
                )
            }

            if (showKasirCartSheet) {
                val visiblePlatforms = remember(platforms) { viewModel.visiblePlatforms(platforms) }
                val activeKasirDiscounts = remember(opsDiscounts, currentTodayKey) {
                    opsDiscounts.filter { it.isActiveOn(currentTodayKey) }
                }
                KasirCartSheet(
                    userRole = role,
                    cartItems = cartItems,
                    editingDraft = editingDraftOrder,
                    visiblePlatforms = visiblePlatforms,
                    isSaving = isPosSaving,
                    initialOrderType = selectedKasirOrderType,
                    activeDiscounts = activeKasirDiscounts,
                    onUpdateQty = posViewModel::updateCartItemQty,
                    onSetQty = posViewModel::setCartItemQty,
                    onUpdateItemNote = posViewModel::updateCartItemNote,
                    onAddPlatform = { name, onAdded -> viewModel.addPlatform(name, onAdded) },
                    onUploadLampiran = { image, category, dateKey ->
                        viewModel.uploadLampiran(
                            image = image,
                            parentKind = "ORDER",
                            category = category,
                            dateKey = dateKey
                        )
                    },
                    qrisImageBase64 = qrisImageBase64,
                    qrisPayload = qrisSetting?.qrisPayload,
                    onSaveQrisImage = if (realRole == UserRole.CEO || realRole == UserRole.OWNER) {
                        viewModel::saveQrisImage
                    } else null,
                    onSaveQrisSetting = if (realRole == UserRole.CEO || realRole == UserRole.OWNER) {
                        viewModel::saveQrisSetting
                    } else null,
                    onSaveDraft = { orderType, tableNumber, platformName, platformFee, feeInputMode, feeInputValue, pickupDateKey, downPayment, discountMode, discountValue, discountAmount, subtotal, finalTotal, note, lampiranIds ->
                        posViewModel.saveDraftOrder(
                            orderType = orderType,
                            tableNumber = tableNumber,
                            platformName = platformName,
                            platformFee = platformFee,
                            feeInputMode = feeInputMode,
                            feeInputValue = feeInputValue,
                            pickupDateKey = pickupDateKey,
                            downPayment = downPayment,
                            discountMode = discountMode,
                            discountValue = discountValue,
                            discountAmount = discountAmount,
                            subtotal = subtotal,
                            finalTotal = finalTotal,
                            note = note,
                            lampiranIds = lampiranIds,
                            viaStaffMode = isStaffModeActive,
                            onSaved = { showKasirCartSheet = false }
                        )
                    },
                    onCompletePayment = { orderType, tableNumber, platformName, platformFee, feeInputMode, feeInputValue, pickupDateKey, downPayment, discountMode, discountValue, discountAmount, subtotal, finalTotal, cashTenderedOrPaid, changeAmount, paymentSummaryLabel, walletSplits, note, lampiranIds ->
                        posViewModel.completeOrderPayment(
                            orderType = orderType,
                            tableNumber = tableNumber,
                            platformName = platformName,
                            platformFee = platformFee,
                            feeInputMode = feeInputMode,
                            feeInputValue = feeInputValue,
                            pickupDateKey = pickupDateKey,
                            downPayment = downPayment,
                            discountMode = discountMode,
                            discountValue = discountValue,
                            discountAmount = discountAmount,
                            subtotal = subtotal,
                            finalTotal = finalTotal,
                            cashTenderedOrPaid = cashTenderedOrPaid,
                            changeAmount = changeAmount,
                            paymentSummaryLabel = paymentSummaryLabel,
                            walletSplits = walletSplits,
                            note = note,
                            lampiranIds = lampiranIds,
                            viaStaffMode = isStaffModeActive,
                            onPaid = { paidOrder ->
                                OrderSuccessSoundPlayer.play(context)
                                showKasirCartSheet = false
                                suiteViewModel.recordRecipeDeductionForCheckout(
                                    cabangName = selectedCabangLabel,
                                    soldItems = paidOrder.parseItems(),
                                    stockItems = opsStockItems,
                                    menus = menus
                                )
                                val queueDeferred = CompletableDeferred<String>()
                                suiteViewModel.createKitchenTicket(
                                    cabangName = selectedCabangLabel,
                                    orderType = paidOrder.orderTypeEnum,
                                    tableNumber = paidOrder.tableNumber,
                                    items = paidOrder.parseItems(),
                                    note = paidOrder.note,
                                    sourceOrderId = paidOrder.id,
                                    existingQueueNumber = paidOrder.queueNumber
                                ) { ticket ->
                                    if (!queueDeferred.isCompleted) {
                                        queueDeferred.complete(ticket.queueNumber)
                                    }
                                    if (suiteState.billingSettings.autoPrintKitchenTicket) {
                                        KitchenTicketPrinter.printKitchenTicket(context, ticket)
                                    }
                                }
                                scope.launch {
                                    val resolvedQueue = paidOrder.queueNumber.ifBlank {
                                        withTimeoutOrNull(900L) { queueDeferred.await() }
                                            ?: suiteState.kitchenTickets.firstOrNull { it.sourceOrderId == paidOrder.id }?.queueNumber
                                            ?: ""
                                    }
                                    val orderWithQueue = if (resolvedQueue.isNotBlank() && paidOrder.queueNumber != resolvedQueue) {
                                        paidOrder.copy(queueNumber = resolvedQueue)
                                    } else {
                                        paidOrder
                                    }
                                    if (PrinterSettingsManager.isAutoPrintEnabled(context)) {
                                        val savedPrinter = BluetoothPrinterHelper.getSavedPrinter(context)
                                        if (savedPrinter == null) {
                                            unprintedOrderBanner = orderWithQueue
                                            snackbarHostState.showSnackbar("Printer belum terhubung")
                                        } else {
                                            val printRes = withContext(Dispatchers.IO) {
                                                BluetoothPrinterHelper.printPosOrderDirect(context, orderWithQueue, cabang = selectedCabang)
                                            }
                                            if (printRes.isSuccess) {
                                                unprintedOrderBanner = null
                                                snackbarHostState.showSnackbar("Struk dicetak ke ${savedPrinter.name}")
                                            } else {
                                                unprintedOrderBanner = orderWithQueue
                                                snackbarHostState.showSnackbar("Gagal terhubung ke ${savedPrinter.name}. Periksa printer Bluetooth.")
                                            }
                                        }
                                    } else {
                                        unprintedOrderBanner = null
                                        justPaidOrder = orderWithQueue
                                    }
                                }
                            }
                        )
                    },
                    onDismiss = { showKasirCartSheet = false }
                )
            }

            if (showKasirOrdersSheet) {
                KasirOrdersSheet(
                    userRole = role,
                    orders = salesOrders,
                    onResumeDraft = { draft ->
                        posViewModel.loadDraftIntoCart(draft)
                        showKasirOrdersSheet = false
                        showKasirCartSheet = true
                    },
                    onPrintOrder = { order ->
                        showKasirOrdersSheet = false
                        val resolvedQueue = order.queueNumber.ifBlank {
                            suiteState.kitchenTickets.firstOrNull { it.sourceOrderId == order.id }?.queueNumber.orEmpty()
                        }
                        val orderWithQueue = if (resolvedQueue.isNotBlank() && order.queueNumber != resolvedQueue) {
                            order.copy(queueNumber = resolvedQueue)
                        } else {
                            order
                        }
                        val savedPrinter = BluetoothPrinterHelper.getSavedPrinter(context)
                        if (savedPrinter != null) {
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    BluetoothPrinterHelper.printPosOrderDirect(context, orderWithQueue, cabang = selectedCabang)
                                }
                                if (res.isSuccess) {
                                    unprintedOrderBanner = null
                                    snackbarHostState.showSnackbar("Struk dicetak ke ${savedPrinter.name}")
                                } else {
                                    unprintedOrderBanner = orderWithQueue
                                    snackbarHostState.showSnackbar("Gagal terhubung ke ${savedPrinter.name}. Periksa printer Bluetooth.")
                                }
                            }
                        } else {
                            unprintedOrderBanner = orderWithQueue
                            printTarget = PrintTarget.PosReceipt(orderWithQueue)
                        }
                    },
                    onCancelOrReturnOrder = { order, targetStatus, reason ->
                        val actionKind = if (targetStatus == OrderStatus.RETURNED) {
                            ApprovalActionKind.RETUR
                        } else {
                            ApprovalActionKind.BATAL_PESANAN
                        }
                        val policy = suiteState.approvalPolicy
                        val needsPin = (actionKind == ApprovalActionKind.BATAL_PESANAN && policy.requirePinCancel) ||
                            (actionKind == ApprovalActionKind.RETUR && policy.requirePinReturn)
                        if (needsPin) {
                            pendingApprovalPrompt = Triple(
                                actionKind,
                                "Struk ${order.receiptNumber} • ${Formatters.formatRupiah(order.finalTotal)}"
                            ) { approvedReason ->
                                posViewModel.cancelOrReturnOrder(order, targetStatus, approvedReason)
                                suiteViewModel.logApprovalAction(
                                    actionKind = actionKind,
                                    referenceLabel = order.receiptNumber,
                                    reason = approvedReason,
                                    amount = order.finalTotal,
                                    discountAmount = order.discountAmount,
                                    approverName = status.currentUser.displayName,
                                    approverRole = realRole
                                )
                            }
                        } else {
                            posViewModel.cancelOrReturnOrder(order, targetStatus, reason)
                        }
                    },
                    onViewOrderLampiran = { order ->
                        viewingOrderLampiran = order
                    },
                    onCreateBonFromOrder = { order ->
                        showKasirOrdersSheet = false
                        scope.launch {
                            val nextNum = invoiceViewModel.getNextInvoiceNumberNow(
                                cabangId = order.effectiveCabangId,
                                dateKey = order.dateKey.ifBlank { currentTodayKey }
                            )
                            pendingBonPrefillDraft = InvoiceRecord.fromSalesOrder(
                                order = order,
                                nextInvoiceNumber = nextNum,
                                cabangNameFallback = selectedCabangLabel
                            )
                            kelolaSubTab = KelolaSubTab.BON_FAKTUR
                            navigateTo(ROUTE_LAINNYA)
                        }
                    },
                    onDismiss = { showKasirOrdersSheet = false }
                )
            }

            var pendingPdfOrder by remember { mutableStateOf<SalesOrder?>(null) }
            val saveReceiptPdfLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/pdf")
            ) { destUri ->
                val targetOrder = pendingPdfOrder
                pendingPdfOrder = null
                if (destUri != null && targetOrder != null) {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                val printerSettings = PrinterSettingsManager.load(context)
                                val pdfFormat = if (printerSettings.is80mm) PrintPaperFormat.THERMAL_80MM else PrintPaperFormat.THERMAL_58MM
                                val tempPdf = PrintHelper.generatePosOrderPdf(
                                    context = context,
                                    order = targetOrder,
                                    format = pdfFormat,
                                    cabang = selectedCabang
                                )
                                context.contentResolver.openOutputStream(destUri)?.use { out ->
                                    tempPdf.inputStream().use { input -> input.copyTo(out) }
                                }
                            }
                            Toast.makeText(context, "Struk PDF berhasil disimpan.", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Gagal menyimpan PDF: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }

            justPaidOrder?.let { rawOrder ->
                val resolvedQueue = rawOrder.queueNumber.ifBlank {
                    suiteState.kitchenTickets.firstOrNull { it.sourceOrderId == rawOrder.id }?.queueNumber.orEmpty()
                }
                val order = if (resolvedQueue.isNotBlank() && rawOrder.queueNumber != resolvedQueue) {
                    rawOrder.copy(queueNumber = resolvedQueue)
                } else rawOrder
                val receiptPrinterSettings = remember(showPrinterSettingsDialog, rawOrder.id) {
                    PrinterSettingsManager.load(context)
                }
                val pdfThermalFormat = if (receiptPrinterSettings.is80mm) {
                    PrintPaperFormat.THERMAL_80MM
                } else {
                    PrintPaperFormat.THERMAL_58MM
                }
                val (headerTitle, headerAddress, headerPhone) = remember(selectedCabang, receiptPrinterSettings, order.cabangName) {
                    BluetoothPrinterHelper.resolveBranchHeader(selectedCabang, receiptPrinterSettings, order.cabangName)
                }
                val receiptItems = remember(order.id, order.itemsJson) { order.parseItems() }
                val totalQty = remember(receiptItems) { receiptItems.sumOf { it.qty } }
                val typeLabel = remember(order) { BluetoothPrinterHelper.formatOrderTypeLabel(order) }
                val isCash = order.paymentMethod.contains("Tunai", ignoreCase = true)
                val isPaidNonCash = BluetoothPrinterHelper.isOrderPaidNonCash(order)

                val sendDirectBluetoothPrint: (Boolean) -> Unit = { closeAfter ->
                    val savedPrinter = BluetoothPrinterHelper.getSavedPrinter(context)
                    if (savedPrinter == null) {
                        unprintedOrderBanner = order
                        scope.launch { snackbarHostState.showSnackbar("Printer belum terhubung") }
                        if (closeAfter) justPaidOrder = null
                    } else {
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                BluetoothPrinterHelper.printPosOrderDirect(context, order, cabang = selectedCabang)
                            }
                            if (res.isSuccess) {
                                unprintedOrderBanner = null
                                snackbarHostState.showSnackbar("Struk dicetak ke ${savedPrinter.name}")
                            } else {
                                unprintedOrderBanner = order
                                snackbarHostState.showSnackbar("Gagal terhubung ke ${savedPrinter.name}. Periksa printer Bluetooth.")
                            }
                        }
                        if (closeAfter) justPaidOrder = null
                    }
                }

                AlertDialog(
                    onDismissRequest = { justPaidOrder = null },
                    title = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (receiptPrinterSettings.printLogo) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_warung_logo_thermal),
                                    contentDescription = "Logo Warung Nyanyak",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(width = 76.dp, height = 56.dp)
                                        .testTag("receipt_dialog_warung_logo")
                                )
                            }
                            Text(
                                text = headerTitle.uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                textAlign = TextAlign.Center
                            )
                            if (headerAddress.isNotBlank()) {
                                Text(
                                    text = headerAddress,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (headerPhone.isNotBlank()) {
                                Text(
                                    text = "Telp: $headerPhone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            HorizontalDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("No. Struk", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(order.receiptNumber, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Tanggal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${Formatters.formatDateIndonesian(order.dateKey)} ${Formatters.formatTimeFromMillis(order.orderAtMillis)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Jenis", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(typeLabel, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Kasir", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(order.cashierName.ifBlank { "-" }, style = MaterialTheme.typography.bodySmall)
                            }
                            if (order.queueNumber.isNotBlank()) {
                                HorizontalDivider()
                                Text(
                                    text = "ANTRIAN ${order.queueNumber.trim().uppercase()}",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            HorizontalDivider()
                            receiptItems.forEach { item ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = item.menuName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    if (item.variantsLabel.isNotBlank()) {
                                        Text(
                                            text = item.variantsLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (item.note.isNotBlank()) {
                                        Text(
                                            text = "Catatan: ${item.note}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${item.qty} x ${Formatters.formatRupiah(item.effectiveUnitPrice, withPrefix = false)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = Formatters.formatRupiah(item.lineTotal),
                                            style = rupiahTextStyle(
                                                fontSize = MaterialTheme.typography.bodySmall.fontSize,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                }
                            }
                            HorizontalDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Jumlah Item", style = MaterialTheme.typography.bodySmall)
                                Text("$totalQty item", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Subtotal", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = Formatters.formatRupiah(order.subtotal),
                                    style = rupiahTextStyle(fontSize = MaterialTheme.typography.bodySmall.fontSize, fontWeight = FontWeight.SemiBold)
                                )
                            }
                            if (order.discountAmount > 0L) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Diskon", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = "-${Formatters.formatRupiah(order.discountAmount)}",
                                        style = rupiahTextStyle(fontSize = MaterialTheme.typography.bodySmall.fontSize, fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total", fontWeight = FontWeight.ExtraBold)
                                Text(
                                    text = Formatters.formatRupiah(order.finalTotal),
                                    style = rupiahTextStyle(fontWeight = FontWeight.ExtraBold)
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Metode Bayar", style = MaterialTheme.typography.bodySmall)
                                Text(order.paymentMethod, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Dibayar", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = Formatters.formatRupiah(order.paidAmount),
                                    style = rupiahTextStyle(fontSize = MaterialTheme.typography.bodySmall.fontSize, fontWeight = FontWeight.SemiBold)
                                )
                            }
                            if (isCash && order.changeAmount > 0L) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Kembalian", fontWeight = FontWeight.Bold, color = palette.incomeText)
                                    Text(
                                        text = Formatters.formatRupiah(order.changeAmount),
                                        style = rupiahTextStyle(fontWeight = FontWeight.Bold),
                                        color = palette.incomeText
                                    )
                                }
                            }
                            if (isPaidNonCash) {
                                Surface(
                                    color = palette.incomeContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "LUNAS - ${order.paymentMethod.uppercase()}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = palette.incomeText,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                            }
                            HorizontalDivider()
                            Text(
                                text = "Terima kasih, selamat menikmati!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (receiptPrinterSettings.footerText.isNotBlank()) {
                                Text(
                                    text = receiptPrinterSettings.footerText.trim(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = { sendDirectBluetoothPrint(false) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("receipt_print_58mm_button")
                            ) {
                                Text("Cetak Struk (${receiptPrinterSettings.paperWidthMm} mm)")
                            }
                            OutlinedButton(
                                onClick = {
                                    pendingPdfOrder = order
                                    saveReceiptPdfLauncher.launch("Struk_${order.receiptNumber}.pdf")
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("receipt_save_pdf_button")
                            ) {
                                Text("Simpan PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    suiteViewModel.createKitchenTicket(
                                        cabangName = selectedCabangLabel,
                                        orderType = order.orderTypeEnum,
                                        tableNumber = order.tableNumber,
                                        items = order.parseItems(),
                                        note = order.note,
                                        sourceOrderId = order.id,
                                        existingQueueNumber = order.queueNumber
                                    ) { ticket ->
                                        KitchenTicketPrinter.printKitchenTicket(context, ticket)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("receipt_print_kitchen_ticket_button")
                            ) {
                                Text("Cetak Tiket Dapur")
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        try {
                                            val pdf = withContext(Dispatchers.IO) {
                                                PrintHelper.generatePosOrderPdf(context, order, pdfThermalFormat, selectedCabang)
                                            }
                                            KitchenTicketPrinter.shareFileToWhatsAppOrChooser(
                                                context = context,
                                                file = pdf,
                                                mimeType = KitchenTicketPrinter.MIME_PDF,
                                                captionText = "Struk Warung Nyanyak ${order.receiptNumber} - ${Formatters.formatRupiah(order.finalTotal)}"
                                            )
                                        } catch (e: Exception) {
                                            snackbarHostState.showSnackbar("Gagal membagikan struk: ${e.message}")
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("receipt_share_wa_button")
                            ) {
                                Text("Bagikan Struk (WhatsApp)")
                            }
                            TextButton(
                                onClick = {
                                    printTarget = PrintTarget.PosReceipt(order)
                                    justPaidOrder = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Printer Bluetooth / Format A4")
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { sendDirectBluetoothPrint(true) },
                            modifier = Modifier.testTag("receipt_done_button")
                        ) {
                            Text("Selesai")
                        }
                    }
                )
            }

            pendingApprovalPrompt?.let { (actionKind, refLabel, onApprovedAction) ->
                ApprovalPinDialog(
                    action = actionKind,
                    referenceLabel = refLabel,
                    policy = suiteState.approvalPolicy,
                    onDismiss = { pendingApprovalPrompt = null },
                    onApproved = { approvedReason ->
                        pendingApprovalPrompt = null
                        onApprovedAction(approvedReason)
                    }
                )
            }

            printTarget?.let { target ->
                PrintFormatDialog(
                    target = target,
                    cabang = selectedCabang,
                    branchLabel = selectedCabangLabel,
                    onOpenPrinterSettings = { showPrinterSettingsDialog = true },
                    onDismiss = { printTarget = null }
                )
            }

            if (showPrinterSettingsDialog) {
                PrinterSettingsDialog(
                    cabang = selectedCabang,
                    onDismiss = { showPrinterSettingsDialog = false }
                )
            }

            if (showBonBankDialog && !isStaffModeActive && (realRole == UserRole.CEO || realRole == UserRole.OWNER)) {
                BonBankSettingsDialog(
                    branchLabel = selectedCabangLabel,
                    current = bonBankSettings,
                    isSaving = bonIsSaving,
                    onSave = { bankName, accNum, accOwner, sigBase64, sigLabel, sigScale, sigOx, sigOy, sigRot ->
                        invoiceViewModel.saveBankSettings(
                            cabangId = selectedCabangId,
                            bankName = bankName,
                            accountNumber = accNum,
                            accountOwner = accOwner,
                            ownerSignatureBase64 = sigBase64,
                            ownerSignatureLabel = sigLabel,
                            ownerSignatureScale = sigScale,
                            ownerSignatureOffsetX = sigOx,
                            ownerSignatureOffsetY = sigOy,
                            ownerSignatureRotation = sigRot,
                            onSuccess = { showBonBankDialog = false }
                        )
                    },
                    onDismiss = { showBonBankDialog = false }
                )
            }

            if (showCabangManagerDialog && realRole == UserRole.CEO && !isStaffModeActive) {
                CabangManagerDialog(
                    cabangList = cabangList,
                    isBusy = isSaving,
                    onSaveCabang = { existingId, nama, alamat, telepon, kepalaStruk, aktif ->
                        viewModel.saveCabang(
                            existingId = existingId,
                            nama = nama,
                            alamat = alamat,
                            telepon = telepon,
                            kepalaStruk = kepalaStruk,
                            aktif = aktif
                        )
                    },
                    onDeleteCabang = { cabang ->
                        viewModel.deleteCabang(cabang)
                    },
                    onDismiss = { showCabangManagerDialog = false }
                )
            }

            if (showTransferCabangDialog && !isStaffModeActive && cabangList.size >= 2) {
                val allowedTransferBranches = remember(cabangList, realRole, status.currentUser) {
                    if (realRole == UserRole.CEO) {
                        cabangList
                    } else {
                        val ids = status.currentUser.assignedCabangIds()
                        cabangList.filter { it.effectiveId in ids }
                    }
                }
                TransferAntarCabangDialog(
                    cabangList = allowedTransferBranches,
                    existingTransfers = interBranchTransfers,
                    initialFromCabangId = selectedCabang?.effectiveId,
                    isBusy = isSaving,
                    onCreateTransfer = { fromCabang, toCabang, fromWallet, toWallet, itemKind, amount, reason, dateKey ->
                        viewModel.recordInterBranchTransfer(
                            fromCabang = fromCabang,
                            toCabang = toCabang,
                            fromWallet = fromWallet,
                            toWallet = toWallet,
                            itemKind = itemKind,
                            amount = amount,
                            reason = reason,
                            dateKey = dateKey
                        ) {
                            showTransferCabangDialog = false
                        }
                    },
                    onSettleTransfer = { transfer ->
                        viewModel.settleInterBranchTransfer(transfer)
                    },
                    onDismiss = { showTransferCabangDialog = false }
                )
            }

            if (shouldShowDailyModalReminder && drawerModalDialogDateKey == null) {
                DailyDrawerModalReminderDialog(
                    amount = todayResolvedDrawerModal.amount,
                    sourceDateKey = todayResolvedDrawerModal.sourceDateKey,
                    isSaving = isSaving,
                    onConfirmYes = {
                        viewModel.confirmTodayDrawerModalInherited(viaStaffMode = isStaffModeActive)
                    },
                    onTapEdit = {
                        viewModel.dismissDailyModalReminderForNow()
                        drawerModalDialogDateKey = currentTodayKey
                    },
                    onDismiss = {
                        viewModel.dismissDailyModalReminderForNow()
                    }
                )
            }

            if (showMakolQuickSheet) {
                val activeDraft = makolPendingDrafts.getOrNull(makolActiveDraftIndex)
                val draftLabel = if (makolPendingDrafts.size > 1) {
                    "Screenshot ${makolActiveDraftIndex + 1} dari ${makolPendingDrafts.size}"
                } else {
                    ""
                }
                val advanceOrCloseDraft: () -> Unit = {
                    if (makolActiveDraftIndex + 1 < makolPendingDrafts.size) {
                        makolActiveDraftIndex += 1
                    } else {
                        makolPendingDrafts = emptyList()
                        makolActiveDraftIndex = 0
                        showMakolQuickSheet = false
                    }
                }
                MakolQuickInputSheet(
                    feeSettings = makolFeeSettings,
                    menus = menus,
                    isSaving = makolIsSaving,
                    initialDraft = activeDraft,
                    draftPositionLabel = draftLabel,
                    onCheckDuplicate = { num -> makolViewModel.checkDuplicateOrderNumber(num) },
                    onPickScreenshot = {
                        showMakolQuickSheet = false
                        makolScreenshotPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onDismiss = advanceOrCloseDraft,
                    onSave = { platform, orderNum, gross, feeMode, feeVal, items, note, source, needsReview, uncertain, markReady ->
                        makolViewModel.createOrder(
                            platform = platform,
                            orderNumber = orderNum,
                            grossAmount = gross,
                            feeMode = feeMode,
                            feeValue = feeVal,
                            items = items,
                            note = note,
                            source = source,
                            needsReview = needsReview,
                            uncertainFields = uncertain,
                            markReadyImmediately = markReady,
                            actorRole = role,
                            viaStaffMode = isStaffModeActive
                        ) { res ->
                            res.onSuccess { saved ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (markReady) {
                                            "${saved.platform} langsung SIAP — ${Formatters.formatRupiah(saved.netAmount)} tercatat!"
                                        } else {
                                            "Pesanan ${saved.platform} ditambahkan ke Antrian."
                                        }
                                    )
                                }
                                advanceOrCloseDraft()
                            }
                        }
                    }
                )
            }

            makolCancellingOrder?.let { targetOrder ->
                MakolCancelOrderDialog(
                    order = targetOrder,
                    isSaving = makolIsSaving,
                    onConfirmCancel = { reason ->
                        makolViewModel.updateOrderStatus(
                            order = targetOrder,
                            targetStatus = MakolOrderStatus.BATAL,
                            cancelReason = reason,
                            actorRole = role,
                            viaStaffMode = isStaffModeActive
                        ) { res ->
                            res.onSuccess {
                                makolCancellingOrder = null
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (targetOrder.hasRecordedTransaction) {
                                            "Pesanan dibatalkan & saldo ${Formatters.formatRupiah(targetOrder.netAmount)} dikembalikan."
                                        } else {
                                            "Pesanan dibatalkan."
                                        }
                                    )
                                }
                            }
                        }
                    },
                    onDismiss = { makolCancellingOrder = null }
                )
            }

            if (showMakolFeeSettingsDialog) {
                MakolFeeSettingsDialog(
                    currentSettings = makolFeeSettings,
                    isSaving = makolIsSaving,
                    onSave = { rules ->
                        makolViewModel.saveFeeSettings(rules, actorRole = role) { res ->
                            res.onSuccess {
                                showMakolFeeSettingsDialog = false
                                scope.launch {
                                    snackbarHostState.showSnackbar("Potongan otomatis platform disimpan.")
                                }
                            }
                        }
                    },
                    onDismiss = { showMakolFeeSettingsDialog = false }
                )
            }

            drawerModalDialogDateKey?.let { targetDateKey ->
                val effectiveModalBranchId = if (selectedCabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else selectedCabangId.ifBlank { DEFAULT_CABANG_ID }
                val targetResolved = remember(dailyDrawerModals, effectiveModalBranchId, targetDateKey, todayResolvedDrawerModal) {
                    val legacyFallback = if (targetDateKey == currentTodayKey && todayResolvedDrawerModal.sourceDateKey == null && !todayResolvedDrawerModal.isExplicitForDate) {
                        todayResolvedDrawerModal.amount
                    } else {
                        0L
                    }
                    DailyDrawerModal.resolveForDate(
                        records = dailyDrawerModals,
                        cabangId = effectiveModalBranchId,
                        targetDateKey = targetDateKey,
                        legacyFallbackAmount = legacyFallback
                    )
                }
                DrawerInitialModalDialog(
                    currentInitialAmount = targetResolved.amount,
                    currentNote = if (targetResolved.isExplicitForDate) targetResolved.note else "",
                    dateKey = targetDateKey,
                    todayDateKey = currentTodayKey,
                    isExistingRecord = targetResolved.isExplicitForDate,
                    isSaving = isSaving,
                    onSave = { amount, note ->
                        viewModel.saveDailyDrawerModal(
                            dateKey = targetDateKey,
                            amount = amount,
                            note = note,
                            viaStaffMode = isStaffModeActive
                        ) {
                            drawerModalDialogDateKey = null
                        }
                    },
                    onDismiss = { drawerModalDialogDateKey = null }
                )
            }

            activeDrawerMovementKind?.let { kind ->
                DrawerMovementDialog(
                    kind = kind,
                    isSaving = isSaving,
                    onSave = { amount, reason ->
                        viewModel.addDrawerMovement(kind, amount, reason) {
                            activeDrawerMovementKind = null
                        }
                    },
                    onDismiss = { activeDrawerMovementKind = null }
                )
            }

            viewingPhotoTx?.let { tx ->
                LampiranViewerDialog(
                    title = "Bukti • ${tx.category}",
                    canDelete = isExecutive,
                    onLoadItems = {
                        val loaded = mutableListOf<ViewerAttachmentItem>()
                        var firstError: Throwable? = null
                        for ((idx, id) in tx.lampiranIds.withIndex()) {
                            val res = viewModel.fetchLampiranById(id)
                            res.onSuccess { att ->
                                val bmp = withContext(Dispatchers.Default) {
                                    ReceiptImageHelper.decodeBase64ToImageBitmap(att.dataBase64)
                                }
                                if (bmp != null) {
                                    loaded.add(
                                        ViewerAttachmentItem(
                                            key = "lampiran_$id",
                                            lampiranId = id,
                                            isLegacyReceipt = false,
                                            imageBitmap = bmp,
                                            subtitle = if (att.width > 0 && att.height > 0) {
                                                "Lampiran ${idx + 1} • ${att.width}×${att.height} px"
                                            } else {
                                                "Lampiran ${idx + 1}"
                                            }
                                        )
                                    )
                                }
                            }.onFailure { err ->
                                if (firstError == null) firstError = err
                            }
                        }
                        if (tx.receiptPhotoBase64.isNotBlank()) {
                            val legacyBmp = withContext(Dispatchers.Default) {
                                ReceiptImageHelper.decodeBase64ToImageBitmap(tx.receiptPhotoBase64)
                            }
                            if (legacyBmp != null) {
                                loaded.add(
                                    ViewerAttachmentItem(
                                        key = "legacy_${tx.id}",
                                        lampiranId = null,
                                        isLegacyReceipt = true,
                                        imageBitmap = legacyBmp,
                                        subtitle = "Foto nota lama"
                                    )
                                )
                            }
                        }
                        if (loaded.isEmpty() && firstError != null) {
                            Result.failure(firstError!!)
                        } else {
                            Result.success(loaded)
                        }
                    },
                    onDeleteItem = { item ->
                        viewModel.deleteAttachmentFromTransaction(
                            tx = tx,
                            lampiranId = item.lampiranId,
                            removeLegacyReceipt = item.isLegacyReceipt
                        ).onSuccess {
                            viewingPhotoTx = tx.copy(
                                lampiranIds = if (item.lampiranId != null) {
                                    tx.lampiranIds.filterNot { it == item.lampiranId }
                                } else {
                                    tx.lampiranIds
                                },
                                receiptPhotoBase64 = if (item.isLegacyReceipt) "" else tx.receiptPhotoBase64
                            )
                        }
                    },
                    onDismiss = { viewingPhotoTx = null }
                )
            }

            viewingOrderLampiran?.let { order ->
                LampiranViewerDialog(
                    title = "Bukti Pesanan • ${order.receiptNumber}",
                    canDelete = isExecutive,
                    onLoadItems = {
                        val ids = order.parseLampiranIds()
                        val loaded = mutableListOf<ViewerAttachmentItem>()
                        var firstError: Throwable? = null
                        for ((idx, id) in ids.withIndex()) {
                            val res = viewModel.fetchLampiranById(id)
                            res.onSuccess { att ->
                                val bmp = withContext(Dispatchers.Default) {
                                    ReceiptImageHelper.decodeBase64ToImageBitmap(att.dataBase64)
                                }
                                if (bmp != null) {
                                    loaded.add(
                                        ViewerAttachmentItem(
                                            key = "order_lampiran_$id",
                                            lampiranId = id,
                                            isLegacyReceipt = false,
                                            imageBitmap = bmp,
                                            subtitle = if (att.width > 0 && att.height > 0) {
                                                "Bukti ${idx + 1} • ${att.width}×${att.height} px"
                                            } else {
                                                "Bukti ${idx + 1}"
                                            }
                                        )
                                    )
                                }
                            }.onFailure { err ->
                                if (firstError == null) firstError = err
                            }
                        }
                        if (loaded.isEmpty() && firstError != null) {
                            Result.failure(firstError!!)
                        } else {
                            Result.success(loaded)
                        }
                    },
                    onDeleteItem = { item ->
                        val targetId = item.lampiranId
                            ?: return@LampiranViewerDialog Result.failure(IllegalArgumentException("ID lampiran tidak valid"))
                        viewModel.deleteAttachmentFromOrder(
                            order = order,
                            lampiranIdToDelete = targetId
                        ).onSuccess {
                            val nextIds = order.parseLampiranIds().filterNot { it == targetId }
                            viewingOrderLampiran = order.copy(
                                lampiranIdsJson = SalesOrder.encodeStringList(nextIds)
                            )
                        }
                    },
                    onDismiss = { viewingOrderLampiran = null }
                )
            }

            if (showStaffPinSetupDialog && canUseStaffMode) {
                StaffModePinSetupDialog(
                    onSavePin = { newPin ->
                        staffModeManager.setPin(newPin).onSuccess {
                            viewModel.logStaffModeEvent(
                                action = "BUAT_PIN_MODE_STAF",
                                detail = "${status.currentUser.displayName.ifBlank { currentUserName }} (${realRole.label}) membuat PIN 6 angka Mode Staf"
                            )
                            val action = pendingActionAfterPinSetup
                            pendingActionAfterPinSetup = null
                            showStaffPinSetupDialog = false
                            when (action) {
                                "ENTER" -> {
                                    if (staffModeManager.activateStaffMode()) {
                                        viewModel.logStaffModeEvent(
                                            action = "AKTIFKAN_MODE_STAF",
                                            detail = "${status.currentUser.displayName.ifBlank { currentUserName }} (${realRole.label}) beralih ke Mode Staf"
                                        )
                                    }
                                }
                                "ALWAYS_ON" -> {
                                    staffModeManager.setAlwaysStartInStaffMode(true)
                                    viewModel.logStaffModeEvent(
                                        action = "PENGATURAN_MODE_STAF",
                                        detail = "Mengaktifkan selalu mulai di Mode Staf"
                                    )
                                }
                            }
                        }
                    },
                    onDismiss = {
                        pendingActionAfterPinSetup = null
                        showStaffPinSetupDialog = false
                    }
                )
            }

            if (showStaffPinChangeDialog && canUseStaffMode) {
                StaffModeChangePinDialog(
                    state = staffModeState,
                    onChangePin = { oldPin, newPin ->
                        val res = staffModeManager.changePin(oldPin, newPin)
                        if (res is PinVerifyResult.Success) {
                            viewModel.logStaffModeEvent(
                                action = "GANTI_PIN_MODE_STAF",
                                detail = "${status.currentUser.displayName.ifBlank { currentUserName }} (${realRole.label}) mengganti PIN Mode Staf"
                            )
                            Toast.makeText(context, "PIN Mode Staf diperbarui", Toast.LENGTH_SHORT).show()
                        } else if (res is PinVerifyResult.LockedOut) {
                            viewModel.logStaffModeEvent(
                                action = "MODE_STAF_TERKUNCI",
                                detail = "PIN salah 5 kali saat mengganti PIN (terkunci 5 menit)"
                            )
                        }
                        res
                    },
                    onRefreshLockout = { staffModeManager.refreshLockout() },
                    onDismiss = { showStaffPinChangeDialog = false }
                )
            }

            if (showStaffUnlockDialog && isStaffModeActive) {
                StaffModeUnlockDialog(
                    targetRoleLabel = realRole.label,
                    state = staffModeState,
                    biometricAvailable = biometricAvailable,
                    onVerifyPin = { pin ->
                        val res = staffModeManager.verifyPinAndExitStaffMode(pin)
                        when (res) {
                            PinVerifyResult.Success -> {
                                viewModel.logStaffModeEvent(
                                    action = "KELUAR_MODE_STAF",
                                    detail = "${status.currentUser.displayName.ifBlank { currentUserName }} kembali ke mode ${realRole.label} (dengan PIN)"
                                )
                            }
                            is PinVerifyResult.LockedOut -> {
                                viewModel.logStaffModeEvent(
                                    action = "MODE_STAF_TERKUNCI",
                                    detail = "Salah memasukkan PIN 5 kali (terkunci 5 menit)"
                                )
                            }
                            else -> Unit
                        }
                        res
                    },
                    onRequestBiometric = if (biometricAvailable) {
                        { onError ->
                            StaffBiometricHelper.authenticate(
                                context = context,
                                title = "Kembali ke Mode ${realRole.label}",
                                onSuccess = {
                                    if (staffModeManager.exitStaffModeWithBiometric()) {
                                        showStaffUnlockDialog = false
                                        viewModel.logStaffModeEvent(
                                            action = "KELUAR_MODE_STAF",
                                            detail = "${status.currentUser.displayName.ifBlank { currentUserName }} kembali ke mode ${realRole.label} (dengan sidik jari)"
                                        )
                                    }
                                },
                                onError = onError
                            )
                        }
                    } else null,
                    onRefreshLockout = { staffModeManager.refreshLockout() },
                    onDismiss = { showStaffUnlockDialog = false }
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
