package com.example

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.PcMonitorViewModel
import com.example.ui.screens.ConnectionsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveMonitorScreen
import com.example.ui.theme.PcMonitorTheme
import kotlinx.coroutines.launch

private const val ROUTE_MONITOR = "monitor"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_CONNECTIONS = "connections"

private data class NavTabItem(
    val route: String,
    val labelRes: Int,
    val iconRes: Int,
    val testTag: String,
)

private val navTabs = listOf(
    NavTabItem(
        route = ROUTE_MONITOR,
        labelRes = R.string.nav_monitor,
        iconRes = R.drawable.ic_speed,
        testTag = "nav_tab_monitor",
    ),
    NavTabItem(
        route = ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        iconRes = R.drawable.ic_timeline,
        testTag = "nav_tab_history",
    ),
    NavTabItem(
        route = ROUTE_CONNECTIONS,
        labelRes = R.string.nav_connections,
        iconRes = R.drawable.ic_settings_ethernet,
        testTag = "nav_tab_connections",
    ),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            PcMonitorApp()
        }
    }
}

@Composable
fun PcMonitorApp(viewModel: PcMonitorViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    PcMonitorTheme(displayTheme = uiState.preferences.displayTheme, darkTheme = true) {
        PcMonitorAppContent(uiState = uiState, viewModel = viewModel)
    }
}

@Composable
private fun PcMonitorAppContent(
    uiState: com.example.ui.PcMonitorUiState,
    viewModel: PcMonitorViewModel,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_MONITOR
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var isFullscreen by rememberSaveable { mutableStateOf(true) }

    val view = LocalView.current
    DisposableEffect(isFullscreen, currentRoute) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val activeImmersive = isFullscreen && currentRoute == ROUTE_MONITOR
        if (window != null) {
            if (activeImmersive) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        if (controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (activeImmersive) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler(enabled = isFullscreen && currentRoute == ROUTE_MONITOR) {
        isFullscreen = false
    }

    fun navigateToTab(route: String) {
        if (route != ROUTE_MONITOR) {
            isFullscreen = false
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val showChrome = !(isFullscreen && currentRoute == ROUTE_MONITOR)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = if (useNavigationRail && showChrome) {
                WindowInsets.safeDrawing
            } else {
                WindowInsets(0)
            },
            bottomBar = {
                if (!useNavigationRail && showChrome) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        painter = painterResource(id = tab.iconRes),
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
                    .then(if (!useNavigationRail && showChrome) Modifier.statusBarsPadding() else Modifier),
            ) {
                if (useNavigationRail && showChrome) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        painter = painterResource(id = tab.iconRes),
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_MONITOR,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (showChrome) Modifier.widthIn(max = 960.dp) else Modifier),
                    ) {
                        composable(ROUTE_MONITOR) {
                            LiveMonitorScreen(
                                uiState = uiState,
                                isFullscreen = isFullscreen,
                                onToggleFullscreen = { isFullscreen = !isFullscreen },
                                onTogglePause = viewModel::togglePollingPaused,
                                onRefreshNow = viewModel::refreshNow,
                                onNavigateToConnections = { navigateToTab(ROUTE_CONNECTIONS) },
                            )
                        }
                        composable(ROUTE_HISTORY) {
                            HistoryScreen(
                                uiState = uiState,
                                onThresholdChange = viewModel::setAlertThresholdCelsius,
                                onClearHistory = viewModel::clearHistory,
                            )
                        }
                        composable(ROUTE_CONNECTIONS) {
                            ConnectionsScreen(
                                uiState = uiState,
                                onSaveAndConnect = viewModel::saveAndConnectProfile,
                                onTestConnection = viewModel::testConnection,
                                onSelectProfile = viewModel::selectProfile,
                                onDeleteProfile = viewModel::deleteProfile,
                                onIntervalChange = viewModel::setPollingInterval,
                                onUnitChange = viewModel::setTemperatureUnit,
                                onThemeChange = viewModel::setDisplayTheme,
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onConnectedNavigateHome = { navigateToTab(ROUTE_MONITOR) },
                            )
                        }
                    }
                }
            }
        }
    }
}
