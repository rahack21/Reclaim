package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.ThemeMode
import com.example.ui.blocker.BlockOverlayActivity
import com.example.ui.navigation.PrimaryDestinations
import com.example.ui.navigation.Routes
import com.example.ui.screens.AlertsSheet
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LimitsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.StillnessTheme
import com.example.ui.viewmodel.StillnessViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StillnessRoot()
        }
    }
}

@Composable
private fun StillnessRoot(viewModel: StillnessViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val messageEvent by viewModel.messageEvent.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAlertsSheet by remember { mutableStateOf(false) }
    var pendingPinRoute by remember { mutableStateOf<String?>(null) }
    var unlockedProtectedSession by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> viewModel.onNotificationPermissionResult(granted) }
    )

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(messageEvent) {
        val msg = messageEvent
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndSync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navigateTo: (String) -> Unit = { route ->
        val pinProtected = !uiState.preferences.pinHash.isNullOrBlank() &&
            !unlockedProtectedSession &&
            (route == Routes.SETTINGS || route == Routes.LIMITS)
        if (pinProtected) {
            pendingPinRoute = route
        } else {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val openUsageSettings: () -> Unit = {
        runCatching {
            context.startActivity(viewModel.openUsageAccessSettings())
        }
    }

    val shareReport: () -> Unit = {
        val text = viewModel.buildShareReportText()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Reclaim Weekly Report")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Weekly Report"))
    }

    StillnessTheme(themeMode = uiState.preferences.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            PrimaryDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val label = stringResource(dest.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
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
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            PrimaryDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val label = stringResource(dest.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.HOME
                        ) {
                            composable(Routes.HOME) {
                                HomeScreen(
                                    uiState = uiState,
                                    onOpenUsagePermission = openUsageSettings,
                                    onRefreshUsage = { viewModel.refreshPermissionsAndSync() },
                                    onOpenAlerts = { showAlertsSheet = true },
                                    onToggleTheme = {
                                        val next = if (uiState.preferences.themeMode == ThemeMode.DARK) {
                                            ThemeMode.LIGHT
                                        } else {
                                            ThemeMode.DARK
                                        }
                                        viewModel.setThemeMode(next)
                                    },
                                    onNavigateFocus = { navigateTo(Routes.FOCUS) },
                                    onNavigateLimits = { navigateTo(Routes.LIMITS) },
                                    onNavigateReports = { navigateTo(Routes.REPORTS) },
                                    onShuffleQuote = { viewModel.shuffleQuote() },
                                    onToggleFavoriteQuote = {
                                        uiState.currentQuote?.let { viewModel.toggleFavoriteQuote(it) }
                                    }
                                )
                            }

                            composable(Routes.FOCUS) {
                                FocusScreen(
                                    uiState = uiState,
                                    onSelectPreset = { title, mins -> viewModel.selectFocusDuration(title, mins) },
                                    onStartFocus = { title, mins ->
                                        if (!uiState.hasNotificationPermission) {
                                            requestNotifications()
                                        }
                                        viewModel.startFocusSession(title, mins)
                                    },
                                    onTogglePause = { viewModel.togglePauseFocus() },
                                    onStopFocus = { viewModel.stopFocusSession() },
                                    onPreviewShield = { BlockOverlayActivity.launchPreview(context) }
                                )
                            }

                            composable(Routes.LIMITS) {
                                LimitsScreen(
                                    uiState = uiState,
                                    installedApps = installedApps,
                                    onUpdateCategoryRule = { viewModel.updateCategoryRule(it) },
                                    onUpsertApp = { viewModel.upsertMonitoredApp(it) },
                                    onRemoveApp = { viewModel.removeMonitoredApp(it) },
                                    onRefreshInstalledApps = { viewModel.loadInstalledApps() }
                                )
                            }

                            composable(Routes.REPORTS) {
                                ReportsScreen(
                                    uiState = uiState,
                                    onShareReport = shareReport
                                )
                            }

                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    uiState = uiState,
                                    onSetThemeMode = { viewModel.setThemeMode(it) },
                                    onSetGlobalDailyLimit = { viewModel.setGlobalDailyLimit(it) },
                                    onSetStrictMode = { viewModel.setStrictMode(it) },
                                    onSetNotificationsEnabled = { viewModel.setNotificationsEnabled(it) },
                                    onSetMonitoringEnabled = { viewModel.setMonitoringEnabled(it) },
                                    onOpenUsagePermission = openUsageSettings,
                                    onRequestNotificationPermission = requestNotifications,
                                    onPreviewShield = { BlockOverlayActivity.launchPreview(context) },
                                    onSetPin = { viewModel.setSettingsPin(it) },
                                    onClearPin = {
                                        viewModel.clearSettingsPin()
                                        unlockedProtectedSession = false
                                    },
                                    onVerifyPin = { pin -> viewModel.verifyPin(pin) },
                                    onResetLocalData = { viewModel.resetLocalData() }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showAlertsSheet) {
            AlertsSheet(
                alerts = uiState.alerts,
                onDismiss = { showAlertsSheet = false },
                onMarkAllRead = { viewModel.markAllAlertsRead() },
                onClearAll = { viewModel.clearAlerts() }
            )
        }

        pendingPinRoute?.let { targetRoute ->
            var pinInput by remember { mutableStateOf("") }
            var error by remember { mutableStateOf<String?>(null) }

            AlertDialog(
                onDismissRequest = { pendingPinRoute = null },
                title = { Text("Enter Settings PIN") },
                text = {
                    Column {
                        Text(
                            text = "Enter your 4-digit PIN to edit limits or protection settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                            label = { Text("PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        error?.let {
                            Text(
                                text = it,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            scope.launch {
                                if (viewModel.verifyPin(pinInput)) {
                                    unlockedProtectedSession = true
                                    pendingPinRoute = null
                                    navController.navigate(targetRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                } else {
                                    error = "Incorrect PIN."
                                }
                            }
                        }
                    ) {
                        Text("Unlock")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingPinRoute = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
