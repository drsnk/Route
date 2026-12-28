package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.VpnTunnelStatus
import com.example.ui.PulseViewModel
import com.example.ui.screens.GamesHistoryScreen
import com.example.ui.screens.HotspotJioScreen
import com.example.ui.screens.PulseDashboardScreen
import com.example.ui.screens.RoutesNodesScreen
import com.example.ui.theme.PulseRouteTheme
import com.example.ui.theme.SignalEmerald
import kotlinx.coroutines.launch

object PulseRoutes {
    const val PULSE = "pulse"
    const val ROUTES = "routes"
    const val HOTSPOT = "hotspot"
    const val GAMES = "games"
}

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navItems = listOf(
    NavDestinationItem(
        route = PulseRoutes.PULSE,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Rounded.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_pulse"
    ),
    NavDestinationItem(
        route = PulseRoutes.ROUTES,
        labelRes = R.string.nav_nodes,
        selectedIcon = Icons.Rounded.Hub,
        unselectedIcon = Icons.Outlined.Hub,
        testTag = "nav_routes"
    ),
    NavDestinationItem(
        route = PulseRoutes.HOTSPOT,
        labelRes = R.string.nav_hotspot,
        selectedIcon = Icons.Rounded.WifiTethering,
        unselectedIcon = Icons.Outlined.WifiTethering,
        testTag = "nav_hotspot"
    ),
    NavDestinationItem(
        route = PulseRoutes.GAMES,
        labelRes = R.string.nav_games,
        selectedIcon = Icons.Rounded.SportsEsports,
        unselectedIcon = Icons.Outlined.SportsEsports,
        testTag = "nav_games"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PulseViewModel = viewModel()
            val config by viewModel.config.collectAsStateWithLifecycle()

            PulseRouteTheme(darkTheme = config.darkTheme) {
                PulseRouteApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseRouteApp(viewModel: PulseViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setUiForeground(true)
                Lifecycle.Event.ON_STOP -> viewModel.setUiForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: PulseRoutes.PULSE

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val games by viewModel.games.collectAsStateWithLifecycle()
    val selectedGameId by viewModel.selectedGameId.collectAsStateWithLifecycle()
    val selectedNodeId by viewModel.selectedNodeId.collectAsStateWithLifecycle()
    val telemetry by viewModel.nodeTelemetry.collectAsStateWithLifecycle()
    val latencyHistory by viewModel.latencyHistory.collectAsStateWithLifecycle()
    val graphWindow by viewModel.graphWindow.collectAsStateWithLifecycle()
    val networkEnv by viewModel.networkEnv.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    val vpnStatus by viewModel.vpnStatus.collectAsStateWithLifecycle()
    val counters by viewModel.tunnelCounters.collectAsStateWithLifecycle()
    val socks5Stats by viewModel.socks5Stats.collectAsStateWithLifecycle()
    val routeSwitches by viewModel.routeSwitches.collectAsStateWithLifecycle()
    val burstTest by viewModel.burstTest.collectAsStateWithLifecycle()
    val siteCheckResult by viewModel.siteCheckResult.collectAsStateWithLifecycle()
    val isCheckingSite by viewModel.isCheckingSite.collectAsStateWithLifecycle()
    val sessions by viewModel.sessionHistory.collectAsStateWithLifecycle()
    val effectiveCarrier = config.carrierOverride ?: networkEnv.detectedCarrier

    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasVpnPermission by remember {
        mutableStateOf(VpnService.prepare(context) == null)
    }
    var showInitialPermissionDialog by remember { mutableStateOf(false) }

    val vpnSetupOnlyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        hasVpnPermission = result.resultCode == Activity.RESULT_OK || VpnService.prepare(context) == null
        if (!hasVpnPermission) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("VPN permission is required to activate route optimization.")
            }
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        hasVpnPermission = result.resultCode == Activity.RESULT_OK || VpnService.prepare(context) == null
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startVpnOptimization()
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("VPN permission is required to activate route optimization.")
            }
        }
    }

    val notificationOnlyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        val prepIntent = VpnService.prepare(context)
        if (prepIntent != null) {
            vpnSetupOnlyLauncher.launch(prepIntent)
        } else {
            hasVpnPermission = true
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        val prepIntent = VpnService.prepare(context)
        if (prepIntent != null) {
            vpnPermissionLauncher.launch(prepIntent)
        } else {
            hasVpnPermission = true
            viewModel.startVpnOptimization()
        }
    }

    val requestAllPermissions = {
        val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission
        if (needsNotif) {
            notificationOnlyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val prepIntent = VpnService.prepare(context)
            if (prepIntent != null) {
                vpnSetupOnlyLauncher.launch(prepIntent)
            } else {
                hasVpnPermission = true
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasNotificationPermission || !hasVpnPermission) {
            showInitialPermissionDialog = true
        }
    }

    val handleBoostToggle = {
        if (vpnStatus == VpnTunnelStatus.CONNECTED || vpnStatus == VpnTunnelStatus.PROBING) {
            viewModel.stopVpnOptimization()
        } else {
            val needsNotifPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED

            if (needsNotifPermission) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                val prepIntent = VpnService.prepare(context)
                if (prepIntent != null) {
                    vpnPermissionLauncher.launch(prepIntent)
                } else {
                    hasVpnPermission = true
                    viewModel.startVpnOptimization()
                }
            }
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

    if (showInitialPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showInitialPermissionDialog = false },
            title = {
                Text(
                    text = "Allow PulseRoute Permissions",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "To optimize Indian gaming routes and run the Hotspot SOCKS5 bridge reliably, PulseRoute requests foreground notification access and Android VPN tunnel permission.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showInitialPermissionDialog = false
                        requestAllPermissions()
                    }
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInitialPermissionDialog = false }) {
                    Text("Later")
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (vpnStatus == VpnTunnelStatus.CONNECTED) SignalEmerald
                                                else MaterialTheme.colorScheme.primary
                                            )
                                    )
                                    Text(
                                        text = buildString {
                                            append(config.optimizationMode.shortTitle.uppercase())
                                            if (config.ecoPowerMode) append(" · ECO")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag)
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.size(12.dp))
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = PulseRoutes.PULSE,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(PulseRoutes.PULSE) {
                        PulseDashboardScreen(
                            games = games,
                            selectedGameId = selectedGameId,
                            nodes = viewModel.nodes,
                            selectedNodeId = selectedNodeId,
                            telemetry = telemetry,
                            latencyHistory = latencyHistory,
                            graphWindow = graphWindow,
                            networkEnv = networkEnv,
                            effectiveCarrier = effectiveCarrier,
                            config = config,
                            vpnStatus = vpnStatus,
                            counters = counters,
                            socks5Stats = socks5Stats,
                            hasNotificationPermission = hasNotificationPermission,
                            hasVpnPermission = hasVpnPermission,
                            onRequestPermissions = requestAllPermissions,
                            onSelectMode = viewModel::selectOptimizationMode,
                            onSelectGame = viewModel::selectGame,
                            onWindowSelected = viewModel::setGraphWindow,
                            onToggleBoost = handleBoostToggle,
                            onNavigateToRoutes = { navigateTo(PulseRoutes.ROUTES) },
                            onNavigateToHotspot = { navigateTo(PulseRoutes.HOTSPOT) },
                            onUpdateConfig = viewModel::updateConfig
                        )
                    }
                    composable(PulseRoutes.ROUTES) {
                        RoutesNodesScreen(
                            nodes = viewModel.nodes,
                            selectedNodeId = selectedNodeId,
                            telemetry = telemetry,
                            effectiveCarrier = effectiveCarrier,
                            config = config,
                            routeSwitches = routeSwitches,
                            onSelectNode = viewModel::selectNode,
                            onAutoSelectBest = viewModel::autoSelectOptimalIndianNode,
                            onUpdateConfig = viewModel::updateConfig
                        )
                    }
                    composable(PulseRoutes.HOTSPOT) {
                        HotspotJioScreen(
                            networkEnv = networkEnv,
                            effectiveCarrier = effectiveCarrier,
                            config = config,
                            burstTest = burstTest,
                            vpnStatus = vpnStatus,
                            counters = counters,
                            siteCheckResult = siteCheckResult,
                            isCheckingSite = isCheckingSite,
                            socks5Stats = socks5Stats,
                            onRefreshEnvironment = viewModel::refreshEnvironment,
                            onSelectCarrierOverride = viewModel::selectCarrierOverride,
                            onSelectMtuPreset = viewModel::setMtuPreset,
                            onRunBurstTest = viewModel::runBurstStressTest,
                            onToggleEncryptedDoh = { enabled ->
                                viewModel.updateConfig { it.copy(encryptedDohEnabled = enabled) }
                            },
                            onCheckSite = viewModel::checkWebsite,
                            onClearSiteCheck = viewModel::clearSiteCheck,
                            onToggleSocks5Bridge = { enabled ->
                                viewModel.updateConfig { it.copy(hotspotSocks5BridgeEnabled = enabled) }
                            },
                            onToggleBoost = handleBoostToggle
                        )
                    }
                    composable(PulseRoutes.GAMES) {
                        GamesHistoryScreen(
                            games = games,
                            selectedGameId = selectedGameId,
                            sessions = sessions,
                            onSelectGame = { gameId ->
                                viewModel.selectGame(gameId)
                                navigateTo(PulseRoutes.PULSE)
                            },
                            onToggleGameBoost = viewModel::toggleGameBoost,
                            onDeleteSession = viewModel::deleteSession
                        )
                    }
                }
            }
        }
    }
}
