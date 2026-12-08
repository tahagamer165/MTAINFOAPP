package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.MtaDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AppLanguage
import com.example.data.model.MtaServer
import com.example.data.repository.MtaRepository
import com.example.ui.components.SettingsDialog
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.ProToolsScreen
import com.example.ui.screens.ServerBrowserScreen
import com.example.ui.screens.ServerInspectorScreen
import com.example.ui.strings.LocalAppStrings
import com.example.ui.strings.stringsForLanguage
import com.example.ui.theme.MtaRadarTheme
import com.example.ui.viewmodel.MainViewModel

private const val ROUTE_BROWSER = "browser"
private const val ROUTE_FAVORITES = "favorites"
private const val ROUTE_ANALYTICS = "analytics"
private const val ROUTE_TOOLS = "tools"
private const val ROUTE_INSPECTOR = "inspector/{ip}/{port}"

private data class TopDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )

        val database = MtaDatabase.getInstance(applicationContext)
        val prefsRepository = UserPreferencesRepository(applicationContext)
        val repository = MtaRepository(
            serverDao = database.serverDao(),
            preferencesRepository = prefsRepository,
        )

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(repository)
            )
            MtaRadarApp(viewModel = viewModel)
        }
    }
}

@Composable
fun MtaRadarApp(viewModel: MainViewModel) {
    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val inspectorState by viewModel.inspectorState.collectAsStateWithLifecycle()
    val diagnosticState by viewModel.diagnosticState.collectAsStateWithLifecycle()

    val language = browserState.preferences.language
    val strings = remember(language) { stringsForLanguage(language) }
    val layoutDirection = if (language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr

    var showSettings by remember { mutableStateOf(false) }

    MtaRadarTheme(darkTheme = true) {
        CompositionLocalProvider(
            LocalAppStrings provides strings,
            LocalLayoutDirection provides layoutDirection,
        ) {
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route

            val topDestinations = remember(strings) {
                listOf(
                    TopDestination(
                        route = ROUTE_BROWSER,
                        label = strings.navServers,
                        selectedIcon = Icons.Filled.Dns,
                        unselectedIcon = Icons.Outlined.Dns,
                        testTag = "nav_servers",
                    ),
                    TopDestination(
                        route = ROUTE_FAVORITES,
                        label = strings.navFavorites,
                        selectedIcon = Icons.Filled.Star,
                        unselectedIcon = Icons.Outlined.StarBorder,
                        testTag = "nav_favorites",
                    ),
                    TopDestination(
                        route = ROUTE_ANALYTICS,
                        label = strings.navAnalytics,
                        selectedIcon = Icons.Filled.Analytics,
                        unselectedIcon = Icons.Outlined.Analytics,
                        testTag = "nav_analytics",
                    ),
                    TopDestination(
                        route = ROUTE_TOOLS,
                        label = strings.navTools,
                        selectedIcon = Icons.Filled.Build,
                        unselectedIcon = Icons.Outlined.Build,
                        testTag = "nav_tools",
                    ),
                )
            }

            val showBottomOrRail = currentRoute in topDestinations.map { it.route }

            val navigateToInspector: (MtaServer) -> Unit = { server ->
                val encodedIp = Uri.encode(server.ip)
                navController.navigate("inspector/$encodedIp/${server.port}")
            }

            val navigateTopLevel: (String) -> Unit = { route ->
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 680.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (showBottomOrRail && !useNavigationRail) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                topDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label,
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (showBottomOrRail && useNavigationRail) {
                            NavigationRail(
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                            ) {
                                topDestinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label,
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_BROWSER,
                            modifier = Modifier.weight(1f),
                        ) {
                            composable(ROUTE_BROWSER) {
                                ServerBrowserScreen(
                                    state = browserState,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onFilterSelect = viewModel::selectFilter,
                                    onSortSelect = viewModel::selectSort,
                                    onRefresh = viewModel::refreshMasterList,
                                    onPingTop = viewModel::pingTopVisibleServers,
                                    onServerClick = navigateToInspector,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onOpenSettings = { showSettings = true },
                                )
                            }

                            composable(ROUTE_FAVORITES) {
                                FavoritesScreen(
                                    state = browserState,
                                    onServerClick = navigateToInspector,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onRemoveCustomServer = viewModel::removeCustomServer,
                                    onPingAllFavorites = viewModel::pingAllFavorites,
                                    onAddCustomServer = viewModel::addCustomServer,
                                )
                            }

                            composable(ROUTE_ANALYTICS) {
                                AnalyticsScreen(
                                    state = browserState,
                                    onServerClick = navigateToInspector,
                                )
                            }

                            composable(ROUTE_TOOLS) {
                                ProToolsScreen(
                                    state = diagnosticState,
                                    isPersianUi = language == AppLanguage.FA,
                                    onHostChange = viewModel::updateDiagnosticHost,
                                    onGamePortChange = viewModel::updateDiagnosticGamePort,
                                    onHttpPortChange = viewModel::updateDiagnosticHttpPort,
                                    onRunDiagnostics = viewModel::runPortDiagnostics,
                                    onColorPreviewChange = viewModel::updateColorPreview,
                                )
                            }

                            composable(
                                route = ROUTE_INSPECTOR,
                                arguments = listOf(
                                    navArgument("ip") { type = NavType.StringType },
                                    navArgument("port") { type = NavType.IntType },
                                ),
                            ) { backStackEntry ->
                                val rawIp = backStackEntry.arguments?.getString("ip").orEmpty()
                                val decodedIp = Uri.decode(rawIp)
                                val port = backStackEntry.arguments?.getInt("port") ?: 22003

                                LaunchedEffect(decodedIp, port) {
                                    viewModel.openServerInspector(decodedIp, port)
                                }

                                ServerInspectorScreen(
                                    state = inspectorState,
                                    onBack = {
                                        viewModel.stopInspectorMonitor()
                                        navController.popBackStack()
                                    },
                                    onRefreshNow = viewModel::refreshInspectorNow,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onPlayerSearchChange = viewModel::updateInspectorPlayerSearch,
                                    onDisposeCleanup = viewModel::stopInspectorMonitor,
                                )
                            }
                        }
                    }
                }
            }

            if (showSettings) {
                SettingsDialog(
                    language = browserState.preferences.language,
                    hideEmptyServers = browserState.preferences.hideEmptyServers,
                    autoPingMonitor = browserState.preferences.autoPingMonitor,
                    onLanguageChange = viewModel::setLanguage,
                    onHideEmptyChange = viewModel::setHideEmptyServers,
                    onAutoPingChange = viewModel::setAutoPingMonitor,
                    onDismiss = { showSettings = false },
                )
            }
        }
    }
}
