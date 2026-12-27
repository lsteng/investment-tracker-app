package com.example

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.notification.DcaNotificationScheduler
import com.example.ui.InvestmentViewModel
import com.example.ui.components.AutoSizeText
import com.example.ui.screens.AiSettingsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DcaPlanScreen
import com.example.ui.screens.HoldingsScreen
import com.example.ui.screens.ImportScreen
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldDark
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ResonTengTheme
import com.example.ui.theme.TextMuted
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_HOLDINGS = "holdings"
private const val ROUTE_DCA = "dca"
private const val ROUTE_IMPORT = "import"
private const val ROUTE_AI_SETTINGS = "ai_settings"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelDestinations = listOf(
    NavDestination(ROUTE_DASHBOARD, "總覽", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    NavDestination(ROUTE_HOLDINGS, "持股", Icons.Filled.PieChart, Icons.Outlined.PieChart, "nav_holdings"),
    NavDestination(ROUTE_DCA, "月投入", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_dca"),
    NavDestination(ROUTE_IMPORT, "匯入", Icons.Filled.UploadFile, Icons.Outlined.UploadFile, "nav_import"),
    NavDestination(ROUTE_AI_SETTINGS, "AI／設定", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai_settings")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        DcaNotificationScheduler.ensureChannel(this)
        initFirebaseTelemetry()

        setContent {
            ResonTengTheme {
                ResonTengApp()
            }
        }
    }

    @SuppressLint("HardwareIds")
    private fun initFirebaseTelemetry() {
        runCatching {
            val analytics = FirebaseAnalytics.getInstance(this)
            val crashlytics = FirebaseCrashlytics.getInstance()
            val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
            if (!androidId.isNullOrBlank()) {
                analytics.setUserId(androidId)
                crashlytics.setUserId(androidId)
            }
        }
    }
}

@Composable
private fun ResonTengApp(
    viewModel: InvestmentViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    val appState by viewModel.appState.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val googleSheetsState by viewModel.googleSheetsState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val apiKeyState by viewModel.apiKeyState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MidnightSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    AutoSizeText(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        minFontSize = 9.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ChampagneGold,
                                    selectedTextColor = ChampagneGold,
                                    indicatorColor = ChampagneGoldDark,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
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
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MidnightSurface
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    AutoSizeText(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        minFontSize = 9.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ChampagneGold,
                                    selectedTextColor = ChampagneGold,
                                    indicatorColor = ChampagneGoldDark,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                state = appState,
                                onUpdateManualPrice = viewModel::updateManualPrice,
                                onClearSampleData = viewModel::clearSampleData,
                                onReloadSampleData = viewModel::reloadSampleData,
                                onNavigateToHoldings = { navigateTopLevel(ROUTE_HOLDINGS) },
                                onNavigateToDca = { navigateTopLevel(ROUTE_DCA) }
                            )
                        }
                        composable(ROUTE_HOLDINGS) {
                            HoldingsScreen(
                                state = appState,
                                onSaveHolding = viewModel::saveHolding,
                                onUpdateManualPrice = viewModel::updateManualPrice,
                                onDeleteHolding = viewModel::deleteHolding,
                                onSaveTransaction = viewModel::saveTransaction,
                                onDeleteTransaction = viewModel::deleteTransaction
                            )
                        }
                        composable(ROUTE_DCA) {
                            DcaPlanScreen(
                                state = appState,
                                onSavePlan = viewModel::saveDcaPlan,
                                onExecuteMonthlyDca = viewModel::executeCurrentMonthDca,
                                onDeleteDcaRecord = viewModel::deleteDcaRecord
                            )
                        }
                        composable(ROUTE_IMPORT) {
                            ImportScreen(
                                importState = importState,
                                googleState = googleSheetsState,
                                onStartGoogleSignIn = viewModel::startGoogleSignInAndAuthorize,
                                onGoogleConsentResult = viewModel::handleGoogleConsentResult,
                                onSwitchGoogleAccount = viewModel::switchGoogleAccount,
                                onSignOutGoogle = { viewModel.signOutGoogleAccount(revokeForSwitch = false) },
                                onPrivateSheetInputChange = viewModel::updatePrivateSheetInput,
                                onFetchPrivateMetadata = viewModel::fetchPrivateSpreadsheetMetadata,
                                onSelectWorksheet = viewModel::selectWorksheet,
                                onLoadWorksheetPreview = viewModel::loadSelectedWorksheetToPreview,
                                onSaveOptionalWebClientId = viewModel::saveOptionalWebClientId,
                                onSheetUrlChange = viewModel::updateSheetUrl,
                                onFetchGoogleSheet = viewModel::fetchAndPreviewGoogleSheet,
                                onPickLocalCsv = viewModel::importLocalCsvUri,
                                onPreviewSampleCsv = viewModel::previewTemplateCsvSample,
                                onUpdateMapping = viewModel::updateCsvColumnMapping,
                                onChangeDuplicatePolicy = viewModel::setDuplicatePolicy,
                                onConfirmImport = viewModel::confirmCsvImport,
                                onClearPreview = viewModel::clearImportPreview,
                                onCopyFeedback = viewModel::showMessage
                            )
                        }
                        composable(ROUTE_AI_SETTINGS) {
                            AiSettingsScreen(
                                state = appState,
                                aiState = aiState,
                                apiKeyState = apiKeyState,
                                onSaveApiKey = viewModel::saveGeminiApiKey,
                                onClearApiKey = viewModel::clearGeminiApiKey,
                                onGenerateAiSummary = viewModel::generateAiSummary,
                                onSaveReminder = viewModel::updateReminderSettings,
                                onSendTestNotification = viewModel::sendTestNotification,
                                onClearSampleData = viewModel::clearSampleData,
                                onReloadSampleData = viewModel::reloadSampleData
                            )
                        }
                    }
                }
            }
        }
    }
}
