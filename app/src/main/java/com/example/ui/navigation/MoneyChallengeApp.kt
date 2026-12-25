package com.example.ui.navigation

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.SavingEntryEntity
import com.example.ui.components.CelebrationDialog
import com.example.ui.components.CompletedEntryDialog
import com.example.ui.components.ResetChallengeDialog
import com.example.ui.components.SaveAmountDialog
import com.example.ui.components.UndoConfirmationDialog
import com.example.ui.screens.ChallengeGridScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalNav
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldVibrant
import com.example.ui.theme.ObsidianBlack
import com.example.ui.viewmodel.ChallengeViewModel
import com.example.ui.viewmodel.UiEvent
import com.example.util.CsvExporter
import kotlinx.coroutines.launch

enum class ChallengeDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(
        route = "home",
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    CHALLENGE(
        route = "challenge",
        labelRes = R.string.nav_challenge,
        selectedIcon = Icons.Rounded.GridView,
        unselectedIcon = Icons.Outlined.GridView,
        testTag = "nav_challenge"
    ),
    HISTORY(
        route = "history",
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
}

@Composable
fun MoneyChallengeApp(viewModel: ChallengeViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ChallengeDestination.HOME.route

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingSaveAmount by remember { mutableStateOf<Int?>(null) }
    var inspectedEntry by remember { mutableStateOf<SavingEntryEntity?>(null) }
    var pendingUndoEntry by remember { mutableStateOf<SavingEntryEntity?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsvToUri(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is UiEvent.LaunchShareIntent -> {
                    try {
                        context.startActivity(event.intent)
                    } catch (_: ActivityNotFoundException) {
                        snackbarHostState.showSnackbar("No app available to share CSV")
                    }
                }
            }
        }
    }

    fun navigateTo(destination: ChallengeDestination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun performHaptic() {
        if (uiState.preferences.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun handleNumberTap(amount: Int) {
        performHaptic()
        viewModel.selectNumber(amount)
        val existing = uiState.entriesByAmount[amount]
        if (existing != null) {
            inspectedEntry = existing
        } else {
            pendingSaveAmount = amount
        }
    }

    fun handleRandomPick() {
        performHaptic()
        val picked = viewModel.pickRandomAvailableNumber()
        if (picked != null) {
            pendingSaveAmount = picked
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = CharcoalElevated,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        actionColor = EmeraldVibrant
                    )
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = CharcoalNav,
                        tonalElevation = 0.dp
                    ) {
                        ChallengeDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    performHaptic()
                                    navigateTo(dest)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldVibrant,
                                    selectedTextColor = EmeraldVibrant,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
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
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = CharcoalNav,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        ChallengeDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    performHaptic()
                                    navigateTo(dest)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldVibrant,
                                    selectedTextColor = EmeraldVibrant,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ChallengeDestination.HOME.route
                    ) {
                        composable(ChallengeDestination.HOME.route) {
                            HomeScreen(
                                uiState = uiState,
                                onNavigateToGrid = { navigateTo(ChallengeDestination.CHALLENGE) },
                                onNavigateToHistory = { navigateTo(ChallengeDestination.HISTORY) },
                                onPickAmount = ::handleNumberTap,
                                onRandomPick = ::handleRandomPick,
                                onOpenCelebration = viewModel::openCelebrationPreview
                            )
                        }

                        composable(ChallengeDestination.CHALLENGE.route) {
                            ChallengeGridScreen(
                                uiState = uiState,
                                onTileClick = ::handleNumberTap,
                                onRandomPick = ::handleRandomPick
                            )
                        }

                        composable(ChallengeDestination.HISTORY.route) {
                            HistoryScreen(
                                uiState = uiState,
                                onRequestUndo = { entry ->
                                    performHaptic()
                                    pendingUndoEntry = entry
                                },
                                onNavigateToGrid = { navigateTo(ChallengeDestination.CHALLENGE) }
                            )
                        }

                        composable(ChallengeDestination.SETTINGS.route) {
                            SettingsScreen(
                                uiState = uiState,
                                onToggleReminder = viewModel::setReminderEnabled,
                                onUpdateReminderTime = viewModel::setReminderTime,
                                onSendTestNotification = viewModel::sendTestNotification,
                                onToggleHaptics = viewModel::setHapticsEnabled,
                                onExportCsv = {
                                    if (uiState.entries.isEmpty()) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Save at least one number before exporting")
                                        }
                                    } else {
                                        createCsvLauncher.launch(CsvExporter.defaultFileName())
                                    }
                                },
                                onShareCsv = viewModel::shareCsv,
                                onRequestReset = { showResetDialog = true },
                                onShowPermissionMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onOpenCelebration = viewModel::openCelebrationPreview
                            )
                        }
                    }
                }
            }
        }
    }

    // Save Confirmation Dialog
    pendingSaveAmount?.let { amount ->
        SaveAmountDialog(
            amount = amount,
            currentTotalSaved = uiState.totalSaved,
            currentCompletedCount = uiState.completedCount,
            onDismiss = { pendingSaveAmount = null },
            onConfirmSave = { savedAmount, savedAtMillis, note ->
                performHaptic()
                viewModel.saveAmount(savedAmount, savedAtMillis, note)
                pendingSaveAmount = null
            }
        )
    }

    // Completed Entry Details Dialog
    inspectedEntry?.let { entry ->
        CompletedEntryDialog(
            entry = entry,
            onDismiss = { inspectedEntry = null },
            onRequestUndo = {
                inspectedEntry = null
                pendingUndoEntry = entry
            }
        )
    }

    // Second-Step Undo Confirmation Dialog
    pendingUndoEntry?.let { entry ->
        UndoConfirmationDialog(
            entry = entry,
            onDismiss = { pendingUndoEntry = null },
            onConfirmUndo = {
                performHaptic()
                viewModel.undoAmount(entry.amount)
                pendingUndoEntry = null
            }
        )
    }

    // Two-Step Reset Challenge Dialog
    if (showResetDialog) {
        ResetChallengeDialog(
            totalSaved = uiState.totalSaved,
            completedCount = uiState.completedCount,
            onDismiss = { showResetDialog = false },
            onConfirmReset = {
                performHaptic()
                viewModel.resetChallenge()
                showResetDialog = false
            }
        )
    }

    // 365-Day Completion Celebration Modal
    if (uiState.showCelebrationDialog) {
        CelebrationDialog(
            totalSaved = uiState.totalSaved,
            completedCount = uiState.completedCount,
            onExportCsv = {
                viewModel.dismissCelebration()
                createCsvLauncher.launch(CsvExporter.defaultFileName())
            },
            onDismiss = viewModel::dismissCelebration
        )
    }
}
