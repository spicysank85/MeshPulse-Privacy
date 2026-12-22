package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MeshPointEntity
import com.example.data.SpeedTestResultEntity
import com.example.ui.components.AboutPrivacySheet
import com.example.ui.components.AddEditMeshPointSheet
import com.example.ui.components.MeshScannerSheet
import com.example.ui.components.PointDetailSheet
import com.example.ui.components.ResultDetailSheet
import com.example.ui.model.MeshPointSummary
import com.example.ui.model.MeshTestStage
import com.example.ui.model.buildMeshWalkReport
import com.example.ui.model.buildShareReport
import com.example.ui.screens.CompareScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.MeshTestScreen
import com.example.ui.screens.TestScreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseCyanContainer
import com.example.ui.theme.SlateSurface
import kotlinx.coroutines.launch

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val destinations = listOf(
    NavDestination(AppTab.TEST, R.string.nav_test, Icons.Rounded.Speed, Icons.Outlined.Speed),
    NavDestination(AppTab.MAP, R.string.nav_map, Icons.Rounded.Hub, Icons.Outlined.Hub),
    NavDestination(AppTab.COMPARE, R.string.nav_compare, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    NavDestination(AppTab.HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History)
)

@Composable
fun MeshPulseApp(viewModel: MeshPulseViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val meshPoints by viewModel.meshPoints.collectAsStateWithLifecycle()
    val summaries by viewModel.meshSummaries.collectAsStateWithLifecycle()
    val allResults by viewModel.allResults.collectAsStateWithLifecycle()
    val filteredHistory by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val selectedPointId by viewModel.selectedPointId.collectAsStateWithLifecycle()
    val testMode by viewModel.testMode.collectAsStateWithLifecycle()
    val testProgress by viewModel.testProgress.collectAsStateWithLifecycle()
    val selectedBand by viewModel.bandFilter.collectAsStateWithLifecycle()
    val historyFilterId by viewModel.historyPointFilterId.collectAsStateWithLifecycle()
    val scannerState by viewModel.scannerState.collectAsStateWithLifecycle()
    val meshTestSession by viewModel.meshTestSession.collectAsStateWithLifecycle()
    val hubDistanceLinks by viewModel.hubDistanceLinks.collectAsStateWithLifecycle()

    var showAddEditSheet by remember { mutableStateOf(false) }
    var showScannerSheet by remember { mutableStateOf(false) }
    var showAboutSheet by remember { mutableStateOf(false) }
    var editingPoint by remember { mutableStateOf<MeshPointEntity?>(null) }
    var inspectingSummary by remember { mutableStateOf<MeshPointSummary?>(null) }
    var inspectingResult by remember { mutableStateOf<SpeedTestResultEntity?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.refreshTelemetry()
        if (showScannerSheet) {
            viewModel.startMeshScan()
        }
    }

    val openScanner: () -> Unit = {
        showScannerSheet = true
        viewModel.startMeshScan()
    }

    val openLocationSettings: () -> Unit = {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }
    }

    val requestLocationPermission: () -> Unit = {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    val copyBssid: (String) -> Unit = { bssid ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("BSSID", bssid))
        scope.launch {
            snackbarHostState.showSnackbar(
                message = context.getString(R.string.copied_bssid),
                duration = SnackbarDuration.Short
            )
        }
    }

    val shareReport: () -> Unit = {
        val text = buildShareReport(summaries, allResults)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "MeshPulse Wi-Fi Survey Report")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.compare_share_report)))
    }

    val handleDeleteResult: (SpeedTestResultEntity) -> Unit = { item ->
        viewModel.deleteResult(item)
        scope.launch {
            val res = snackbarHostState.showSnackbar(
                message = context.getString(R.string.history_deleted),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                viewModel.undoDeleteResult()
            }
        }
    }

    // Navigate back to Test tab when pressing system Back on secondary tabs
    BackHandler(enabled = selectedTab != AppTab.TEST) {
        viewModel.selectTab(AppTab.TEST)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SlateSurface,
                        tonalElevation = 0.dp
                    ) {
                        destinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PulseCyan,
                                    selectedTextColor = PulseCyan,
                                    indicatorColor = PulseCyanContainer,
                                    unselectedIconColor = InkSecondary,
                                    unselectedTextColor = InkSecondary
                                ),
                                modifier = Modifier.testTag("nav_${dest.tab.route}")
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
                        containerColor = SlateSurface,
                        contentColor = InkPrimary,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        destinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PulseCyan,
                                    selectedTextColor = PulseCyan,
                                    indicatorColor = PulseCyanContainer,
                                    unselectedIconColor = InkSecondary,
                                    unselectedTextColor = InkSecondary
                                ),
                                modifier = Modifier.testTag("nav_rail_${dest.tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(targetState = selectedTab, label = "tab_crossfade") { tab ->
                        when (tab) {
                            AppTab.TEST -> TestScreen(
                                telemetry = telemetry,
                                summaries = summaries,
                                selectedPointId = selectedPointId,
                                testMode = testMode,
                                progress = testProgress,
                                onSelectPoint = viewModel::selectMeshPoint,
                                onAddPointClick = {
                                    editingPoint = null
                                    showAddEditSheet = true
                                },
                                onAutoDetectClick = openScanner,
                                onStartMeshTestClick = viewModel::openMeshTestSetup,
                                onSelectMode = viewModel::selectTestMode,
                                onStartOrStop = viewModel::startOrStopSpeedTest,
                                onRequestLocationPermission = requestLocationPermission,
                                onCopyBssid = copyBssid,
                                onAboutClick = { showAboutSheet = true }
                            )
                            AppTab.MAP -> MapScreen(
                                summaries = summaries,
                                distanceLinks = hubDistanceLinks,
                                onAddPointClick = {
                                    editingPoint = null
                                    showAddEditSheet = true
                                },
                                onAutoDetectClick = openScanner,
                                onStartMeshTestClick = viewModel::openMeshTestSetup,
                                onNodeTap = { summary -> inspectingSummary = summary },
                                onNodeMoved = viewModel::moveMeshPoint
                            )
                            AppTab.COMPARE -> CompareScreen(
                                summaries = summaries,
                                allResults = allResults,
                                selectedBand = selectedBand,
                                onSelectBand = viewModel::setBandFilter,
                                onShareReport = shareReport,
                                onStartMeshTestClick = viewModel::openMeshTestSetup,
                                onPointClick = { summary -> inspectingSummary = summary }
                            )
                            AppTab.HISTORY -> HistoryScreen(
                                results = filteredHistory,
                                meshPoints = meshPoints,
                                selectedPointFilterId = historyFilterId,
                                onSelectPointFilter = viewModel::setHistoryPointFilter,
                                onResultClick = { item -> inspectingResult = item },
                                onDeleteResult = handleDeleteResult
                            )
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Mesh Point Bottom Sheet
    if (showAddEditSheet) {
        AddEditMeshPointSheet(
            existing = editingPoint,
            currentBssid = telemetry.displayBssid,
            onDismiss = {
                showAddEditSheet = false
                editingPoint = null
            },
            onSave = { name, floor, role, icon, bindBssid ->
                viewModel.saveMeshPoint(
                    existing = editingPoint,
                    name = name,
                    floorLabel = floor,
                    role = role,
                    iconKey = icon,
                    bindCurrentBssid = bindBssid
                )
                showAddEditSheet = false
                editingPoint = null
            }
        )
    }

    // Point Detail Bottom Sheet (keeps live summary synced from Flow)
    inspectingSummary?.let { staleSummary ->
        val freshSummary = summaries.firstOrNull { it.point.id == staleSummary.point.id } ?: staleSummary
        val pointHistory = allResults.filter { it.meshPointId == freshSummary.point.id }
        PointDetailSheet(
            summary = freshSummary,
            pointResults = pointHistory,
            otherPoints = meshPoints.filter { it.id != freshSummary.point.id },
            onDismiss = { inspectingSummary = null },
            onTestHere = {
                inspectingSummary = null
                viewModel.runSpeedTestForPoint(freshSummary.point.id)
            },
            onEdit = {
                inspectingSummary = null
                editingPoint = freshSummary.point
                showAddEditSheet = true
            },
            onMergeInto = { target ->
                inspectingSummary = null
                viewModel.mergeMeshPoints(freshSummary.point, target)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.merged_toast, freshSummary.point.name, target.name),
                        duration = SnackbarDuration.Short
                    )
                }
            },
            onDelete = {
                inspectingSummary = null
                viewModel.deleteMeshPoint(freshSummary.point)
            },
            onCopyBssid = copyBssid
        )
    }

    // Guided Whole-Home Mesh Test full-screen overlay
    meshTestSession?.let { activeSession ->
        MeshTestScreen(
            session = activeSession,
            allMeshPoints = meshPoints,
            telemetry = telemetry,
            progress = testProgress,
            onClose = viewModel::closeMeshTest,
            onOpenAutoDetect = openScanner,
            onTogglePointSelection = viewModel::toggleMeshTestPointSelection,
            onSelectMode = viewModel::setMeshTestMode,
            onToggleAutoStartOnRoam = viewModel::toggleMeshTestAutoStartOnRoam,
            onStartSession = viewModel::startMeshTestSession,
            onRunCurrentPoint = viewModel::runCurrentMeshTestPoint,
            onNextPoint = viewModel::advanceToNextMeshTestPoint,
            onSkipPoint = viewModel::skipCurrentMeshTestPoint,
            onJumpToPoint = viewModel::jumpToMeshTestPoint,
            onFinishEarly = viewModel::finishMeshTestEarly,
            onShareReport = { summary, items ->
                val text = buildMeshWalkReport(summary, items)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "MeshPulse Guided Mesh Test Report")
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                context.startActivity(Intent.createChooser(intent, context.getString(R.string.compare_share_report)))
            },
            onDoneToCompare = {
                viewModel.closeMeshTest()
                viewModel.selectTab(AppTab.COMPARE)
            }
        )
    }

    // Auto-Detect Mesh Points by SSID Sheet (kept after overlay so it layers above Mesh Test Setup)
    if (showScannerSheet) {
        MeshScannerSheet(
            state = scannerState,
            existingPointCount = meshPoints.size,
            onDismiss = { showScannerSheet = false },
            onRescan = { viewModel.startMeshScan() },
            onSelectSsid = viewModel::selectScannerSsid,
            onSelectClusterMode = viewModel::setScannerClusterMode,
            onRequestPermission = requestLocationPermission,
            onOpenLocationSettings = openLocationSettings,
            onImportSelected = { selectedNodes, customNames, replaceExisting ->
                viewModel.importDetectedNodes(selectedNodes, customNames, replaceExisting) { added, updated, replaced ->
                    showScannerSheet = false
                    if (meshTestSession?.stage == MeshTestStage.SETUP) {
                        viewModel.openMeshTestSetup()
                    }
                    val msg = when {
                        replaced -> context.getString(R.string.scanner_replaced_toast, added)
                        updated > 0 -> context.getString(R.string.scanner_updated_toast, added, updated)
                        else -> context.getString(R.string.scanner_imported_toast, added)
                    }
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = msg,
                            duration = SnackbarDuration.Short
                        )
                    }
                }
            }
        )
    }

    // Individual Test Result Diagnostics Sheet
    inspectingResult?.let { item ->
        ResultDetailSheet(
            result = item,
            onDismiss = { inspectingResult = null },
            onCopyBssid = copyBssid,
            onDelete = {
                inspectingResult = null
                handleDeleteResult(item)
            }
        )
    }

    // About, Privacy Policy Summary, Disclaimer & FAQ Sheet
    if (showAboutSheet) {
        AboutPrivacySheet(
            onDismiss = { showAboutSheet = false },
            onOpenPrivacyPolicy = { url ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            },
            onCopyPrivacySummary = { text ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("MeshPulse Privacy Summary", text))
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = context.getString(R.string.about_privacy_copied),
                        duration = SnackbarDuration.Short
                    )
                }
            }
        )
    }
}
