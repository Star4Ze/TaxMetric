package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.backup.ParsedBackup
import com.example.domain.TaxiCalculations
import com.example.domain.ThemeMode
import com.example.ui.MainViewModel
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.EntryEditorScreen
import com.example.ui.screens.GoalsBottomSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingFuelScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.TaxiTheme
import com.example.ui.theme.TaxiTrackerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private object Routes {
    const val HOME = "home"
    const val ANALYTICS = "analytics"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val EDITOR = "editor"
    const val EDITOR_PATTERN = "editor?entryId={entryId}"

    fun editorRoute(entryId: Long? = null): String {
        return if (entryId != null && entryId > 0L) "$EDITOR?entryId=$entryId" else EDITOR
    }
}

private data class BottomNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomNavItems = listOf(
    BottomNavItem(Routes.HOME, "Главная", Icons.Rounded.Wallet, Icons.Outlined.Wallet, "nav_home"),
    BottomNavItem(Routes.ANALYTICS, "Аналитика", Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_analytics"),
    BottomNavItem(Routes.HISTORY, "История", Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    BottomNavItem(Routes.SETTINGS, "Настройки", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

private sealed interface PendingDbCreateAction {
    data class WithFuel(val price: Double, val consumption: Double) : PendingDbCreateAction
    data class FromJsonBackup(val parsed: ParsedBackup) : PendingDbCreateAction
    data object FromCurrentData : PendingDbCreateAction
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TaxiTrackerApp()
        }
    }
}

@Composable
fun TaxiTrackerApp(
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh clock on launch and whenever returning from background (for "Авто по времени" theme)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshClock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Collect only app-wide state at the root so tab-specific updates don't recompose the entire shell
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val loadedSettings by viewModel.loadedSettings.collectAsStateWithLifecycle()
    val nowClock by viewModel.nowClock.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var pendingDbCreateAction by remember { mutableStateOf<PendingDbCreateAction?>(null) }
    var pendingJsonBackup by remember { mutableStateOf<ParsedBackup?>(null) }
    var isDbBusy by remember { mutableStateOf(false) }

    val effectiveSettings = loadedSettings ?: settings
    val isSystemDark = isSystemInDarkTheme()
    val darkTheme = when (effectiveSettings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemDark
        ThemeMode.AUTO_TIME -> TaxiCalculations.isAutoNightThemeActive(
            nowTime = nowClock,
            nightStartMinuteOfDay = effectiveSettings.nightStartMinuteOfDay,
            nightEndMinuteOfDay = effectiveSettings.nightEndMinuteOfDay
        )
    }

    // Keep system status/nav bar icons readable in both themes
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    // SAF launcher: Create a new linked SQLite .db file
    val createDbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val action = pendingDbCreateAction
        pendingDbCreateAction = null
        if (uri != null && action != null) {
            scope.launch {
                isDbBusy = true
                try {
                    when (action) {
                        is PendingDbCreateAction.WithFuel -> {
                            viewModel.createAndLinkDatabaseWithFuel(uri, action.price, action.consumption)
                                .onSuccess { name ->
                                    viewModel.showStatusMessage("База данных создана: $name")
                                }
                                .onFailure { err ->
                                    viewModel.showStatusMessage(
                                        err.message ?: "Не удалось создать файл базы данных"
                                    )
                                }
                        }

                        is PendingDbCreateAction.FromJsonBackup -> {
                            viewModel.createAndLinkDatabaseFromParsedBackup(uri, action.parsed)
                                .onSuccess { (name, count) ->
                                    pendingJsonBackup = null
                                    viewModel.showStatusMessage("Перенесено записей: $count в $name")
                                }
                                .onFailure { err ->
                                    viewModel.showStatusMessage(
                                        err.message ?: "Не удалось создать базу из резервной копии"
                                    )
                                }
                        }

                        is PendingDbCreateAction.FromCurrentData -> {
                            viewModel.createAndLinkNewDatabaseFromCurrentData(uri)
                                .onSuccess { name ->
                                    viewModel.showStatusMessage("Создан новый файл базы: $name")
                                }
                                .onFailure { err ->
                                    viewModel.showStatusMessage(
                                        err.message ?: "Не удалось создать файл базы данных"
                                    )
                                }
                        }
                    }
                } finally {
                    isDbBusy = false
                }
            }
        }
    }

    // SAF launcher: Open and link an existing SQLite .db file
    val openDbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isDbBusy = true
                try {
                    viewModel.openAndLinkExistingDatabase(uri)
                        .onSuccess { (name, count) ->
                            pendingJsonBackup = null
                            viewModel.showStatusMessage("Подключена база $name (записей: $count)")
                        }
                        .onFailure { err ->
                            viewModel.showStatusMessage(
                                err.message ?: "Не удалось открыть файл базы данных"
                            )
                        }
                } finally {
                    isDbBusy = false
                }
            }
        }
    }

    // SAF launcher: Pick a legacy JSON backup during onboarding (step 1 of 2 -> then create .db)
    val onboardingJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isDbBusy = true
                try {
                    val readResult = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                stream.bufferedReader(Charsets.UTF_8).readText()
                            } ?: error("Не удалось прочитать выбранный файл")
                        }
                    }
                    readResult.onSuccess { json ->
                        viewModel.validateBackupJson(json)
                            .onSuccess { parsed ->
                                pendingJsonBackup = parsed
                            }
                            .onFailure { err ->
                                viewModel.showStatusMessage(
                                    err.message ?: "Ошибка проверки резервной копии JSON"
                                )
                            }
                    }.onFailure { err ->
                        viewModel.showStatusMessage(
                            "Ошибка чтения файла: ${err.localizedMessage ?: "неизвестно"}"
                        )
                    }
                } finally {
                    isDbBusy = false
                }
            }
        }
    }

    // Storage Access Framework launchers for JSON backup export & import (Settings)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val jsonResult = viewModel.buildExportBackupJson(BuildConfig.VERSION_NAME)
                jsonResult.onSuccess { json ->
                    val writeResult = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { stream ->
                                stream.write(json.toByteArray(Charsets.UTF_8))
                            } ?: error("Не удалось открыть файл для записи")
                        }
                    }
                    writeResult.onSuccess {
                        viewModel.showStatusMessage("Резервная копия успешно сохранена")
                    }.onFailure { err ->
                        viewModel.showStatusMessage("Ошибка сохранения файла: ${err.localizedMessage ?: "неизвестно"}")
                    }
                }.onFailure { err ->
                    viewModel.showStatusMessage("Ошибка создания копии: ${err.localizedMessage ?: "неизвестно"}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Не удалось прочитать выбранный файл")
                    }
                }
                readResult.onSuccess { json ->
                    viewModel.importBackupJson(json)
                        .onSuccess { count ->
                            viewModel.showStatusMessage("Данные восстановлены (записей: $count)")
                        }
                        .onFailure { err ->
                            viewModel.showStatusMessage(err.message ?: "Ошибка проверки резервной копии")
                        }
                }.onFailure { err ->
                    viewModel.showStatusMessage("Ошибка чтения файла: ${err.localizedMessage ?: "неизвестно"}")
                }
            }
        }
    }

    TaxiTrackerTheme(darkTheme = darkTheme) {
        val colors = TaxiTheme.colors
        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }
        var showGoalsSheet by remember { mutableStateOf(false) }

        LaunchedEffect(statusMessage) {
            val msg = statusMessage
            if (msg != null) {
                snackbarHostState.showSnackbar(msg)
                viewModel.clearStatusMessage()
            }
        }

        val currentLoaded = loadedSettings
        if (currentLoaded == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
            )
            return@TaxiTrackerTheme
        }

        val needsSetup = !currentLoaded.isOnboardingCompleted || currentLoaded.linkedDbUri.isNullOrBlank()
        if (needsSetup) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = colors.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
            ) { innerPadding ->
                OnboardingFuelScreen(
                    initialSettings = currentLoaded,
                    pendingJsonBackup = pendingJsonBackup,
                    isBusy = isDbBusy,
                    onCreateNewDatabase = { price, consumption ->
                        pendingDbCreateAction = PendingDbCreateAction.WithFuel(price, consumption)
                        createDbLauncher.launch("taxi-tracker.db")
                    },
                    onOpenExistingDatabase = {
                        openDbLauncher.launch(arrayOf("*/*"))
                    },
                    onPickJsonBackup = {
                        onboardingJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onConfirmCreateDbFromJson = {
                        val parsed = pendingJsonBackup
                        if (parsed != null) {
                            pendingDbCreateAction = PendingDbCreateAction.FromJsonBackup(parsed)
                            createDbLauncher.launch("taxi-tracker.db")
                        }
                    },
                    onCancelPendingJson = {
                        pendingJsonBackup = null
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            return@TaxiTrackerTheme
        }

        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val showBottomBar = currentRoute in setOf(Routes.HOME, Routes.ANALYTICS, Routes.HISTORY, Routes.SETTINGS)

        fun navigateToTab(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(
                        containerColor = colors.cardSurface,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        bottomNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.primaryText,
                                    selectedTextColor = colors.primaryText,
                                    unselectedIconColor = colors.secondaryText,
                                    unselectedTextColor = colors.secondaryText,
                                    indicatorColor = Color.Transparent
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(Routes.HOME) {
                        val homeUiState by viewModel.homeUiState.collectAsStateWithLifecycle()
                        HomeScreen(
                            uiState = homeUiState,
                            onOpenAnalytics = { navigateToTab(Routes.ANALYTICS) },
                            onOpenGoals = { showGoalsSheet = true },
                            onAddEntry = { navController.navigate(Routes.editorRoute()) },
                            modifier = Modifier.statusBarsPadding()
                        )
                    }

                    composable(Routes.ANALYTICS) {
                        val analyticsUiState by viewModel.analyticsUiState.collectAsStateWithLifecycle()
                        val dailyRevenueMap by viewModel.dailyRevenueMap.collectAsStateWithLifecycle()
                        val todayDate by viewModel.todayDate.collectAsStateWithLifecycle()
                        AnalyticsScreen(
                            uiState = analyticsUiState,
                            dailyRevenueMap = dailyRevenueMap,
                            today = todayDate,
                            onSelectGranularity = { viewModel.setGranularity(it) },
                            onSelectBucket = { viewModel.selectBucket(it) },
                            onSelectDateRange = { start, end -> viewModel.selectAnalyticsDateRange(start, end) },
                            onClearCustomRange = { viewModel.clearAnalyticsCustomRange() },
                            modifier = Modifier.statusBarsPadding()
                        )
                    }

                    composable(Routes.HISTORY) {
                        val historyGroups by viewModel.historyGroups.collectAsStateWithLifecycle()
                        val dailyRevenueMap by viewModel.dailyRevenueMap.collectAsStateWithLifecycle()
                        val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
                        val todayDate by viewModel.todayDate.collectAsStateWithLifecycle()
                        HistoryScreen(
                            groups = historyGroups,
                            dailyRevenueMap = dailyRevenueMap,
                            filterState = historyFilter,
                            today = todayDate,
                            firstDayOfWeek = settings.firstDayOfWeek,
                            onSelectFilter = { viewModel.setHistoryFilter(it) },
                            onEditEntry = { id -> navController.navigate(Routes.editorRoute(id)) },
                            onDeleteEntry = { id -> viewModel.deleteEntry(id) },
                            onAddEntry = { navController.navigate(Routes.editorRoute()) },
                            modifier = Modifier.statusBarsPadding()
                        )
                    }

                    composable(Routes.SETTINGS) {
                        val fuelHistory by viewModel.fuelHistory.collectAsStateWithLifecycle()
                        val dbSyncError by viewModel.dbSyncError.collectAsStateWithLifecycle()
                        SettingsScreen(
                            settings = settings,
                            fuelHistory = fuelHistory,
                            dbSyncError = dbSyncError,
                            onSaveFuelSettings = { price, cons -> viewModel.updateFuelSettings(price, cons) },
                            onOpenGoals = { showGoalsSheet = true },
                            onSelectThemeMode = { viewModel.updateThemeMode(it) },
                            onUpdateNightSchedule = { start, end -> viewModel.updateNightSchedule(start, end) },
                            onSelectFirstDayOfWeek = { viewModel.updateFirstDayOfWeek(it) },
                            onCreateNewDatabase = {
                                pendingDbCreateAction = PendingDbCreateAction.FromCurrentData
                                createDbLauncher.launch("taxi-tracker.db")
                            },
                            onOpenExistingDatabase = {
                                openDbLauncher.launch(arrayOf("*/*"))
                            },
                            onSyncDatabaseNow = { viewModel.syncLinkedDatabaseNow() },
                            onExportBackup = {
                                val dateStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                                exportLauncher.launch("taxi-tracker-backup-$dateStr.json")
                            },
                            onRequestImportBackup = {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier.statusBarsPadding()
                        )
                    }

                    composable(
                        route = Routes.EDITOR_PATTERN,
                        arguments = listOf(
                            navArgument("entryId") {
                                type = NavType.LongType
                                defaultValue = -1L
                            }
                        )
                    ) { entry ->
                        val recentExpenseTitles by viewModel.recentExpenseTitles.collectAsStateWithLifecycle()
                        val argId = entry.arguments?.getLong("entryId") ?: -1L
                        EntryEditorScreen(
                            editingEntryId = if (argId > 0L) argId else null,
                            settings = settings,
                            recentExpenseTitles = recentExpenseTitles,
                            loadEntry = { id -> viewModel.loadEntry(id) },
                            onSave = { workEntry ->
                                viewModel.saveEntry(workEntry) {
                                    navController.popBackStack()
                                }
                            },
                            onDelete = { id ->
                                viewModel.deleteEntry(id) {
                                    navController.popBackStack()
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }

        if (showGoalsSheet) {
            val homeUiState by viewModel.homeUiState.collectAsStateWithLifecycle()
            GoalsBottomSheet(
                goalProgresses = homeUiState.allGoalProgresses,
                goalRecommendations = homeUiState.goalRecommendations,
                onSaveGoal = { goal -> viewModel.updateGoal(goal) },
                onDismiss = { showGoalsSheet = false }
            )
        }
    }
}
