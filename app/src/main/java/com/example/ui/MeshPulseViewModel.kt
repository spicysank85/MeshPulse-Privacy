package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MeshDatabase
import com.example.data.MeshNodeRole
import com.example.data.MeshPointEntity
import com.example.data.MeshRepository
import com.example.data.RoomIconKey
import com.example.data.SpeedTestResultEntity
import com.example.network.DetectedMeshNode
import com.example.network.DetectedRadio
import com.example.network.MeshDistanceEstimator
import com.example.network.MeshNodeScanner
import com.example.network.MeshPointDistanceLink
import com.example.network.MeshScanResult
import com.example.network.ObservedRadioReading
import com.example.network.RadioClusterMode
import com.example.network.SpeedTestEngine
import com.example.network.SpeedTestPhase
import com.example.network.SpeedTestProgress
import com.example.network.TestMode
import com.example.network.WifiTelemetry
import com.example.network.WifiTelemetryMonitor
import com.example.ui.model.MeshPointSummary
import com.example.ui.model.MeshTestItemStatus
import com.example.ui.model.MeshTestPointItem
import com.example.ui.model.MeshTestSessionState
import com.example.ui.model.MeshTestStage
import com.example.ui.model.classifyCoverageTier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val route: String) {
    TEST("test"),
    MAP("map"),
    COMPARE("compare"),
    HISTORY("history")
}

data class ScannerUiState(
    val isScanning: Boolean = false,
    val targetSsid: String? = null,
    val availableSsids: List<String> = emptyList(),
    val clusterMode: RadioClusterMode = RadioClusterMode.SMART,
    val bandBreakdown: String = "",
    val rawRadios: List<DetectedRadio> = emptyList(),
    val detectedNodes: List<DetectedMeshNode> = emptyList(),
    val wasThrottled: Boolean = false,
    val isFreshScan: Boolean = false,
    val permissionMissing: Boolean = false,
    val locationServicesOff: Boolean = false,
    val errorMessage: String? = null,
    val lastScannedAtMs: Long? = null
)

class MeshPulseViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MeshDatabase.getInstance(application)
    private val repository = MeshRepository(database.meshDao())
    private val telemetryMonitor = WifiTelemetryMonitor(application)
    private val meshScanner = MeshNodeScanner(application)
    private val speedTestEngine = SpeedTestEngine()

    private val _selectedTab = MutableStateFlow(AppTab.TEST)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _selectedPointId = MutableStateFlow<Long?>(null)
    val selectedPointId: StateFlow<Long?> = _selectedPointId.asStateFlow()

    private val _testMode = MutableStateFlow(TestMode.STANDARD)
    val testMode: StateFlow<TestMode> = _testMode.asStateFlow()

    private val _testProgress = MutableStateFlow(SpeedTestProgress())
    val testProgress: StateFlow<SpeedTestProgress> = _testProgress.asStateFlow()

    private val _bandFilter = MutableStateFlow("All")
    val bandFilter: StateFlow<String> = _bandFilter.asStateFlow()

    private val _historyPointFilterId = MutableStateFlow<Long?>(null)
    val historyPointFilterId: StateFlow<Long?> = _historyPointFilterId.asStateFlow()

    private val _scannerState = MutableStateFlow(ScannerUiState())
    val scannerState: StateFlow<ScannerUiState> = _scannerState.asStateFlow()

    private val _meshTestSession = MutableStateFlow<MeshTestSessionState?>(null)
    val meshTestSession: StateFlow<MeshTestSessionState?> = _meshTestSession.asStateFlow()

    private val _neighborReadingsByPointId = MutableStateFlow<Map<Long, List<ObservedRadioReading>>>(emptyMap())
    private val _liveScanReadings = MutableStateFlow<List<ObservedRadioReading>>(emptyList())

    private var scanJob: Job? = null
    private var autoStartRoamJob: Job? = null
    private var lastObservedRoamBssid: String? = null
    private var lastRawScanRadios: List<DetectedRadio> = emptyList()
    private var activeTestJob: Job? = null
    private var lastDeletedResult: SpeedTestResultEntity? = null

    val telemetry: StateFlow<WifiTelemetry> = telemetryMonitor.observeTelemetry()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WifiTelemetry()
        )

    val meshPoints: StateFlow<List<MeshPointEntity>> = repository.meshPoints
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val allResults: StateFlow<List<SpeedTestResultEntity>> = repository.speedTestResults
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val meshSummaries: StateFlow<List<MeshPointSummary>> = combine(
        meshPoints,
        allResults,
        telemetry
    ) { points, results, wifi ->
        val resultsByPoint = results.groupBy { it.meshPointId }
        val currentBssid = wifi.displayBssid
        points.map { point ->
            val pointResults = resultsByPoint[point.id].orEmpty()
            val latest = pointResults.maxByOrNull { it.timestampMs }
            val rssiValues = pointResults.mapNotNull { it.rssiDbm }
            val bssidMatches = currentBssid != null && point.matchesBssid(currentBssid)
            MeshPointSummary(
                point = point,
                latestResult = latest,
                avgDownloadMbps = pointResults.takeIf { it.isNotEmpty() }?.map { it.downloadMbps }?.average(),
                avgUploadMbps = pointResults.takeIf { it.isNotEmpty() }?.map { it.uploadMbps }?.average(),
                avgPingMs = pointResults.takeIf { it.isNotEmpty() }?.map { it.pingMs }?.average(),
                avgRssiDbm = rssiValues.takeIf { it.isNotEmpty() }?.average()?.toInt(),
                testCount = pointResults.size,
                tier = classifyCoverageTier(latest),
                isCurrentlyConnectedBssid = bssidMatches
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val filteredHistory: StateFlow<List<SpeedTestResultEntity>> = combine(
        allResults,
        _historyPointFilterId
    ) { results, filterId ->
        if (filterId == null) results else results.filter { it.meshPointId == filterId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val hubDistanceLinks: StateFlow<Map<Long, MeshPointDistanceLink>> = combine(
        meshPoints,
        telemetry,
        _neighborReadingsByPointId,
        _liveScanReadings
    ) { points, wifi, storedReadings, liveReadings ->
        val hub = points.firstOrNull { it.nodeRole == MeshNodeRole.PRIMARY } ?: points.firstOrNull()
        if (hub == null || points.size < 2) {
            emptyMap()
        } else {
            val connectedPoint = wifi.displayBssid?.let { bssid ->
                points.firstOrNull { it.matchesBssid(bssid) }
            }
            MeshDistanceEstimator.computeHubDistanceLinks(
                hub = hub,
                points = points,
                readingsByStandingPoint = storedReadings,
                liveScanReadings = liveReadings,
                connectedPointId = connectedPoint?.id
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyMap()
    )

    init {
        viewModelScope.launch {
            telemetry.collect { wifi ->
                handleTelemetryForMeshWalk(wifi)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun selectMeshPoint(id: Long?) {
        _selectedPointId.value = id
    }

    fun selectTestMode(mode: TestMode) {
        if (!isTestRunning()) {
            _testMode.value = mode
        }
    }

    fun setBandFilter(band: String) {
        _bandFilter.value = band
    }

    fun setHistoryPointFilter(pointId: Long?) {
        _historyPointFilterId.value = pointId
    }

    fun refreshTelemetry() {
        telemetryMonitor.refreshNow()
    }

    fun isTestRunning(): Boolean {
        val phase = _testProgress.value.phase
        return phase == SpeedTestPhase.PING ||
            phase == SpeedTestPhase.DOWNLOAD ||
            phase == SpeedTestPhase.UPLOAD
    }

    fun startOrStopSpeedTest() {
        if (isTestRunning()) {
            cancelSpeedTest()
            return
        }
        runSpeedTestForPoint(_selectedPointId.value)
    }

    fun runSpeedTestForPoint(pointId: Long?) {
        cancelSpeedTest()
        _selectedPointId.value = pointId
        _selectedTab.value = AppTab.TEST

        activeTestJob = viewModelScope.launch {
            val startTelemetry = telemetry.value
            if (!startTelemetry.isConnected) {
                _testProgress.value = SpeedTestProgress(
                    phase = SpeedTestPhase.ERROR,
                    errorMessage = "Device appears offline. Connect to Wi-Fi and try again."
                )
                return@launch
            }

            val targetPoint = meshPoints.value.firstOrNull { it.id == pointId }
            val result = try {
                speedTestEngine.runSpeedTest(_testMode.value) { progress ->
                    _testProgress.value = progress
                }
            } catch (_: CancellationException) {
                _testProgress.value = SpeedTestProgress(phase = SpeedTestPhase.CANCELLED)
                return@launch
            }

            val endTelemetry = telemetry.value
            result.onSuccess { measured ->
                val entity = SpeedTestResultEntity(
                    meshPointId = targetPoint?.id,
                    meshPointNameSnapshot = targetPoint?.name,
                    downloadMbps = measured.downloadMbps,
                    uploadMbps = measured.uploadMbps,
                    pingMs = measured.pingMs,
                    jitterMs = measured.jitterMs,
                    packetLossPct = measured.packetLossPct,
                    rssiDbm = endTelemetry.rssiDbm ?: startTelemetry.rssiDbm,
                    frequencyMhz = endTelemetry.frequencyMhz ?: startTelemetry.frequencyMhz,
                    linkSpeedMbps = endTelemetry.bestLinkSpeedMbps ?: startTelemetry.bestLinkSpeedMbps,
                    wifiStandard = endTelemetry.wifiStandardLabel ?: startTelemetry.wifiStandardLabel,
                    ssid = endTelemetry.displaySsid ?: startTelemetry.displaySsid,
                    bssid = endTelemetry.displayBssid ?: startTelemetry.displayBssid,
                    localIp = endTelemetry.localIp ?: startTelemetry.localIp,
                    gatewayIp = endTelemetry.gatewayIp ?: startTelemetry.gatewayIp,
                    networkType = endTelemetry.networkType.label,
                    testMode = _testMode.value.label,
                    timestampMs = System.currentTimeMillis()
                )
                repository.saveResult(entity)
            }.onFailure { err ->
                _testProgress.value = SpeedTestProgress(
                    phase = SpeedTestPhase.ERROR,
                    errorMessage = err.message ?: "Speed test failed."
                )
            }
        }
    }

    fun cancelSpeedTest() {
        speedTestEngine.cancelActiveCall()
        activeTestJob?.cancel()
        activeTestJob = null
        if (isTestRunning()) {
            _testProgress.value = SpeedTestProgress(phase = SpeedTestPhase.CANCELLED)
        }
    }

    fun saveMeshPoint(
        existing: MeshPointEntity?,
        name: String,
        floorLabel: String,
        role: MeshNodeRole,
        iconKey: RoomIconKey,
        bindCurrentBssid: Boolean
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        val currentBssid = telemetry.value.displayBssid

        viewModelScope.launch {
            if (existing == null) {
                val count = meshPoints.value.size
                // Arrange new nodes neatly across the coverage map canvas without overlap
                val defaultX = when (count % 5) {
                    0 -> 0.50f
                    1 -> 0.24f
                    2 -> 0.76f
                    3 -> 0.30f
                    else -> 0.70f
                }
                val defaultY = when {
                    role == MeshNodeRole.PRIMARY -> 0.26f
                    count == 0 -> 0.30f
                    count <= 2 -> 0.52f
                    else -> (0.72f - (count / 5) * 0.14f).coerceIn(0.22f, 0.80f)
                }
                val newId = repository.addMeshPoint(
                    MeshPointEntity(
                        name = trimmedName,
                        floorLabel = floorLabel.trim().ifBlank { "Main Floor" },
                        role = role.name,
                        iconKey = iconKey.name,
                        bssidHint = if (bindCurrentBssid) currentBssid else null,
                        positionX = defaultX,
                        positionY = defaultY
                    )
                )
                _selectedPointId.value = newId
            } else {
                repository.updateMeshPoint(
                    existing.copy(
                        name = trimmedName,
                        floorLabel = floorLabel.trim().ifBlank { "Main Floor" },
                        role = role.name,
                        iconKey = iconKey.name,
                        bssidHint = if (bindCurrentBssid) (currentBssid ?: existing.bssidHint) else existing.bssidHint
                    )
                )
            }
        }
    }

    fun moveMeshPoint(id: Long, normalizedX: Float, normalizedY: Float) {
        viewModelScope.launch {
            repository.updateMeshPointPosition(id, normalizedX, normalizedY)
        }
    }

    fun deleteMeshPoint(point: MeshPointEntity) {
        viewModelScope.launch {
            if (_selectedPointId.value == point.id) {
                _selectedPointId.value = null
            }
            if (_historyPointFilterId.value == point.id) {
                _historyPointFilterId.value = null
            }
            repository.deleteMeshPoint(point)
        }
    }

    fun deleteResult(result: SpeedTestResultEntity) {
        lastDeletedResult = result
        viewModelScope.launch {
            repository.deleteResult(result.id)
        }
    }

    fun undoDeleteResult() {
        val toRestore = lastDeletedResult ?: return
        lastDeletedResult = null
        viewModelScope.launch {
            repository.restoreResult(toRestore)
        }
    }

    fun startMeshScan(explicitSsid: String? = null) {
        scanJob?.cancel()
        val preferredSsid = explicitSsid
            ?: _scannerState.value.targetSsid
            ?: telemetry.value.displaySsid

        _scannerState.value = _scannerState.value.copy(
            isScanning = true,
            targetSsid = preferredSsid,
            permissionMissing = false,
            locationServicesOff = false,
            errorMessage = null
        )

        scanJob = viewModelScope.launch {
            telemetryMonitor.refreshNow()
            val result = meshScanner.scanForMeshNodes(
                preferredSsid = preferredSsid,
                connectedBssid = telemetry.value.displayBssid
            )
            when (result) {
                is MeshScanResult.PermissionMissing -> {
                    _scannerState.value = _scannerState.value.copy(
                        isScanning = false,
                        permissionMissing = true,
                        detectedNodes = emptyList(),
                        rawRadios = emptyList()
                    )
                }
                is MeshScanResult.LocationServicesOff -> {
                    _scannerState.value = _scannerState.value.copy(
                        isScanning = false,
                        locationServicesOff = true,
                        detectedNodes = emptyList(),
                        rawRadios = emptyList()
                    )
                }
                is MeshScanResult.Error -> {
                    _scannerState.value = _scannerState.value.copy(
                        isScanning = false,
                        errorMessage = result.message,
                        detectedNodes = emptyList(),
                        rawRadios = emptyList()
                    )
                }
                is MeshScanResult.Success -> {
                    lastRawScanRadios = result.radiosForTargetSsid
                    val observedNow = result.radiosForTargetSsid.map { r ->
                        ObservedRadioReading(
                            bssid = r.bssid,
                            rssiDbm = r.rssiDbm,
                            frequencyMhz = r.frequencyMhz,
                            bandLabel = r.bandLabel,
                            timestampMs = result.scannedAtMs
                        )
                    }
                    _liveScanReadings.value = observedNow
                    val connectedBssid = telemetry.value.displayBssid
                    if (connectedBssid != null) {
                        val matchedPoint = meshPoints.value.firstOrNull { it.matchesBssid(connectedBssid) }
                        if (matchedPoint != null) {
                            recordNeighborSnapshot(matchedPoint.id, observedNow)
                        }
                    }
                    val nodes = buildMatchedNodes(
                        radios = result.radiosForTargetSsid,
                        clusterMode = _scannerState.value.clusterMode
                    )
                    _scannerState.value = _scannerState.value.copy(
                        isScanning = false,
                        targetSsid = result.targetSsid,
                        availableSsids = result.availableSsids,
                        bandBreakdown = MeshNodeScanner.summarizeBands(result.radiosForTargetSsid),
                        rawRadios = result.radiosForTargetSsid,
                        detectedNodes = nodes,
                        isFreshScan = result.isFreshScan,
                        wasThrottled = result.wasThrottled,
                        permissionMissing = false,
                        locationServicesOff = false,
                        errorMessage = null,
                        lastScannedAtMs = result.scannedAtMs
                    )
                }
            }
        }
    }

    fun selectScannerSsid(ssid: String) {
        if (ssid == _scannerState.value.targetSsid) return
        startMeshScan(explicitSsid = ssid)
    }

    fun setScannerClusterMode(mode: RadioClusterMode) {
        val nodes = buildMatchedNodes(
            radios = lastRawScanRadios,
            clusterMode = mode
        )
        _scannerState.value = _scannerState.value.copy(
            clusterMode = mode,
            detectedNodes = nodes
        )
    }

    private fun buildMatchedNodes(
        radios: List<DetectedRadio>,
        clusterMode: RadioClusterMode
    ): List<DetectedMeshNode> {
        val existingPoints = meshPoints.value
        val clustered = MeshNodeScanner.clusterRadiosIntoNodes(
            radios = radios,
            clusterMode = clusterMode
        )
        return clustered.map { node ->
            val matched = existingPoints.firstOrNull { pt ->
                node.allBssids.any { bssid -> pt.matchesBssid(bssid) }
            }
            if (matched != null) {
                node.copy(
                    suggestedName = matched.name,
                    matchedExistingPointId = matched.id,
                    matchedExistingPointName = matched.name
                )
            } else {
                node
            }
        }
    }

    fun importDetectedNodes(
        selectedNodes: List<DetectedMeshNode>,
        customNames: Map<String, String>,
        replaceExisting: Boolean,
        onComplete: (addedCount: Int, updatedCount: Int, replaced: Boolean) -> Unit
    ) {
        if (selectedNodes.isEmpty()) return
        viewModelScope.launch {
            var addedCount = 0
            var updatedCount = 0

            if (replaceExisting) {
                // Keep snapshot of existing test results to re-link by BSSID after replacing points
                val existingResults = allResults.value
                repository.deleteAllMeshPoints()
                val createdPoints = mutableListOf<MeshPointEntity>()

                selectedNodes.forEachIndexed { idx, node ->
                    val cleanName = customNames[node.clusterKey]?.trim().takeUnless { it.isNullOrBlank() }
                        ?: node.suggestedName
                    val isFirstPrimary = node.isConnectedNode || idx == 0
                    val role = if (isFirstPrimary) MeshNodeRole.PRIMARY else MeshNodeRole.NODE
                    val icon = if (isFirstPrimary) RoomIconKey.ROUTER else when (idx % 4) {
                        1 -> RoomIconKey.LIVING
                        2 -> RoomIconKey.OFFICE
                        3 -> RoomIconKey.BEDROOM
                        else -> RoomIconKey.HALLWAY
                    }
                    val (posX, posY) = when (idx % 6) {
                        0 -> 0.50f to 0.24f
                        1 -> 0.24f to 0.52f
                        2 -> 0.76f to 0.52f
                        3 -> 0.50f to 0.78f
                        4 -> 0.26f to 0.78f
                        else -> 0.74f to 0.78f
                    }
                    val newPoint = MeshPointEntity(
                        name = cleanName,
                        floorLabel = if (isFirstPrimary) "Primary Location" else "Auto-detected",
                        role = role.name,
                        iconKey = icon.name,
                        bssidHint = node.primaryBssid,
                        allBssids = node.allBssids.joinToString(","),
                        knownBands = node.bandLabels.joinToString(","),
                        positionX = posX,
                        positionY = posY
                    )
                    val newId = repository.addMeshPoint(newPoint)
                    val savedPoint = newPoint.copy(id = newId)
                    createdPoints.add(savedPoint)
                    if (node.isConnectedNode || idx == 0) {
                        _selectedPointId.value = newId
                    }
                    addedCount++
                }

                // Re-attach previous test results matching any BSSID on the new grouped points
                existingResults.forEach { res ->
                    val matchingPoint = createdPoints.firstOrNull { pt -> pt.matchesBssid(res.bssid) }
                    if (matchingPoint != null) {
                        repository.saveResult(
                            res.copy(
                                meshPointId = matchingPoint.id,
                                meshPointNameSnapshot = matchingPoint.name
                            )
                        )
                    }
                }
            } else {
                val existingPoints = meshPoints.value.toMutableList()
                val hasPrimaryAlready = existingPoints.any { it.nodeRole == MeshNodeRole.PRIMARY }

                selectedNodes.forEachIndexed { idx, node ->
                    val cleanName = customNames[node.clusterKey]?.trim().takeUnless { it.isNullOrBlank() }
                        ?: node.suggestedName
                    val bssidCsv = node.allBssids.joinToString(",")
                    val bandsCsv = node.bandLabels.joinToString(",")
                    val existingMatch = existingPoints.firstOrNull { pt ->
                        node.allBssids.any { b -> pt.matchesBssid(b) }
                    }

                    if (existingMatch != null) {
                        val mergedBssids = (existingMatch.knownBssids + node.allBssids)
                            .distinct()
                            .joinToString(",")
                        val mergedBands = (existingMatch.knownBandList + node.bandLabels)
                            .distinct()
                            .joinToString(",")
                        val updated = existingMatch.copy(
                            bssidHint = existingMatch.bssidHint ?: node.primaryBssid,
                            allBssids = mergedBssids,
                            knownBands = mergedBands
                        )
                        repository.updateMeshPoint(updated)
                        val listIdx = existingPoints.indexOfFirst { it.id == existingMatch.id }
                        if (listIdx >= 0) existingPoints[listIdx] = updated
                        updatedCount++
                    } else {
                        val slot = existingPoints.size
                        val isFirstPrimary = !hasPrimaryAlready && (node.isConnectedNode || idx == 0)
                        val role = if (isFirstPrimary) MeshNodeRole.PRIMARY else MeshNodeRole.NODE
                        val icon = if (isFirstPrimary) RoomIconKey.ROUTER else when (slot % 4) {
                            1 -> RoomIconKey.LIVING
                            2 -> RoomIconKey.OFFICE
                            3 -> RoomIconKey.BEDROOM
                            else -> RoomIconKey.HALLWAY
                        }
                        val (posX, posY) = when (slot % 6) {
                            0 -> 0.50f to 0.24f
                            1 -> 0.24f to 0.52f
                            2 -> 0.76f to 0.52f
                            3 -> 0.50f to 0.78f
                            4 -> 0.26f to 0.78f
                            else -> 0.74f to 0.78f
                        }
                        val newPoint = MeshPointEntity(
                            name = cleanName,
                            floorLabel = if (isFirstPrimary) "Primary Location" else "Auto-detected",
                            role = role.name,
                            iconKey = icon.name,
                            bssidHint = node.primaryBssid,
                            allBssids = bssidCsv,
                            knownBands = bandsCsv,
                            positionX = posX,
                            positionY = posY
                        )
                        val newId = repository.addMeshPoint(newPoint)
                        existingPoints.add(newPoint.copy(id = newId))
                        if (node.isConnectedNode || _selectedPointId.value == null) {
                            _selectedPointId.value = newId
                        }
                        addedCount++
                    }
                }
            }

            _scannerState.value = _scannerState.value.copy(
                detectedNodes = buildMatchedNodes(
                    radios = lastRawScanRadios,
                    clusterMode = _scannerState.value.clusterMode
                )
            )
            onComplete(addedCount, updatedCount, replaceExisting)
        }
    }

    fun mergeMeshPoints(source: MeshPointEntity, target: MeshPointEntity) {
        if (source.id == target.id) return
        viewModelScope.launch {
            val mergedBssids = (target.knownBssids + source.knownBssids).distinct().joinToString(",")
            val mergedBands = (target.knownBandList + source.knownBandList).distinct().joinToString(",")
            repository.updateMeshPoint(
                target.copy(
                    bssidHint = target.bssidHint ?: source.bssidHint,
                    allBssids = mergedBssids.ifBlank { null },
                    knownBands = mergedBands.ifBlank { null }
                )
            )
            repository.reassignResults(source.id, target.id, target.name)
            repository.deleteMeshPoint(source)
            if (_selectedPointId.value == source.id) {
                _selectedPointId.value = target.id
            }
            if (_historyPointFilterId.value == source.id) {
                _historyPointFilterId.value = target.id
            }
        }
    }

    // ---------------- Guided Whole-Home Mesh Test ----------------

    fun openMeshTestSetup() {
        val currentPoints = meshPoints.value
        val cached = meshScanner.readCachedRadioReadings(telemetry.value.displaySsid)
        if (cached.isNotEmpty()) _liveScanReadings.value = cached
        _meshTestSession.value = MeshTestSessionState(
            stage = MeshTestStage.SETUP,
            mode = TestMode.QUICK,
            autoStartOnRoam = true,
            selectedPointIds = currentPoints.map { it.id }.toSet(),
            neighborReadingsByPointId = _neighborReadingsByPointId.value,
            liveReadings = cached
        )
    }

    fun closeMeshTest() {
        autoStartRoamJob?.cancel()
        autoStartRoamJob = null
        if (_meshTestSession.value?.stage == MeshTestStage.WALKING && isTestRunning()) {
            cancelSpeedTest()
        }
        _meshTestSession.value = null
    }

    fun toggleMeshTestPointSelection(pointId: Long) {
        val s = _meshTestSession.value ?: return
        val next = s.selectedPointIds.toMutableSet()
        if (!next.add(pointId)) next.remove(pointId)
        _meshTestSession.value = s.copy(selectedPointIds = next)
    }

    fun setMeshTestMode(mode: TestMode) {
        val s = _meshTestSession.value ?: return
        _meshTestSession.value = s.copy(mode = mode)
    }

    fun toggleMeshTestAutoStartOnRoam() {
        val s = _meshTestSession.value ?: return
        val next = !s.autoStartOnRoam
        if (!next) {
            autoStartRoamJob?.cancel()
            autoStartRoamJob = null
        }
        _meshTestSession.value = s.copy(autoStartOnRoam = next, autoStartCountdownSec = null)
    }

    fun startMeshTestSession() {
        val s = _meshTestSession.value ?: return
        val liveBssid = telemetry.value.displayBssid
        val selected = meshPoints.value
            .filter { it.id in s.selectedPointIds }
            // Put currently connected point first so user can start testing right where they stand
            .sortedByDescending { liveBssid != null && it.matchesBssid(liveBssid) }
        if (selected.isEmpty()) return

        val cached = meshScanner.readCachedRadioReadings(telemetry.value.displaySsid)
        if (cached.isNotEmpty()) _liveScanReadings.value = cached

        lastObservedRoamBssid = liveBssid
        _testProgress.value = SpeedTestProgress()
        _meshTestSession.value = s.copy(
            stage = MeshTestStage.WALKING,
            items = selected.map { MeshTestPointItem(point = it) },
            currentIndex = 0,
            autoStartCountdownSec = null,
            startedAtMs = System.currentTimeMillis(),
            neighborReadingsByPointId = _neighborReadingsByPointId.value,
            liveReadings = cached
        )
    }

    fun runCurrentMeshTestPoint() {
        autoStartRoamJob?.cancel()
        autoStartRoamJob = null
        val session = _meshTestSession.value ?: return
        if (session.stage != MeshTestStage.WALKING) return
        val idx = session.currentIndex
        val item = session.items.getOrNull(idx) ?: return

        if (isTestRunning()) {
            cancelSpeedTest()
            updateMeshTestItem(idx) { it.copy(status = MeshTestItemStatus.PENDING, errorMessage = null) }
            return
        }

        val startReadings = meshScanner.readCachedRadioReadings(telemetry.value.displaySsid)
        if (startReadings.isNotEmpty()) {
            _liveScanReadings.value = startReadings
            recordNeighborSnapshot(item.point.id, startReadings)
        }

        _meshTestSession.value = session.copy(
            autoStartCountdownSec = null,
            neighborReadingsByPointId = _neighborReadingsByPointId.value,
            liveReadings = if (startReadings.isNotEmpty()) startReadings else session.liveReadings
        )
        updateMeshTestItem(idx) { it.copy(status = MeshTestItemStatus.TESTING, errorMessage = null) }

        activeTestJob = viewModelScope.launch {
            val startTelemetry = telemetry.value
            if (!startTelemetry.isConnected) {
                val msg = "Device appears offline. Connect to Wi-Fi and retry."
                _testProgress.value = SpeedTestProgress(phase = SpeedTestPhase.ERROR, errorMessage = msg)
                updateMeshTestItem(idx) { it.copy(status = MeshTestItemStatus.ERROR, errorMessage = msg) }
                return@launch
            }

            val result = try {
                speedTestEngine.runSpeedTest(session.mode) { progress ->
                    _testProgress.value = progress
                }
            } catch (_: CancellationException) {
                _testProgress.value = SpeedTestProgress(phase = SpeedTestPhase.CANCELLED)
                updateMeshTestItem(idx) { it.copy(status = MeshTestItemStatus.PENDING, errorMessage = null) }
                return@launch
            }

            val endTelemetry = telemetry.value
            val endReadings = meshScanner.readCachedRadioReadings(endTelemetry.displaySsid)
            if (endReadings.isNotEmpty()) {
                _liveScanReadings.value = endReadings
                recordNeighborSnapshot(item.point.id, endReadings)
            }
            _meshTestSession.value = _meshTestSession.value?.copy(
                neighborReadingsByPointId = _neighborReadingsByPointId.value,
                liveReadings = if (endReadings.isNotEmpty()) endReadings else _liveScanReadings.value
            )

            result.onSuccess { measured ->
                val entity = SpeedTestResultEntity(
                    meshPointId = item.point.id,
                    meshPointNameSnapshot = item.point.name,
                    downloadMbps = measured.downloadMbps,
                    uploadMbps = measured.uploadMbps,
                    pingMs = measured.pingMs,
                    jitterMs = measured.jitterMs,
                    packetLossPct = measured.packetLossPct,
                    rssiDbm = endTelemetry.rssiDbm ?: startTelemetry.rssiDbm,
                    frequencyMhz = endTelemetry.frequencyMhz ?: startTelemetry.frequencyMhz,
                    linkSpeedMbps = endTelemetry.bestLinkSpeedMbps ?: startTelemetry.bestLinkSpeedMbps,
                    wifiStandard = endTelemetry.wifiStandardLabel ?: startTelemetry.wifiStandardLabel,
                    ssid = endTelemetry.displaySsid ?: startTelemetry.displaySsid,
                    bssid = endTelemetry.displayBssid ?: startTelemetry.displayBssid,
                    localIp = endTelemetry.localIp ?: startTelemetry.localIp,
                    gatewayIp = endTelemetry.gatewayIp ?: startTelemetry.gatewayIp,
                    networkType = endTelemetry.networkType.label,
                    testMode = "${session.mode.label} · Mesh",
                    timestampMs = System.currentTimeMillis()
                )
                val savedId = repository.saveResult(entity)
                updateMeshTestItem(idx) {
                    it.copy(
                        status = MeshTestItemStatus.COMPLETED,
                        result = entity.copy(id = savedId),
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                val msg = err.message ?: "Speed test failed."
                _testProgress.value = SpeedTestProgress(phase = SpeedTestPhase.ERROR, errorMessage = msg)
                updateMeshTestItem(idx) { it.copy(status = MeshTestItemStatus.ERROR, errorMessage = msg) }
            }
        }
    }

    fun advanceToNextMeshTestPoint() {
        autoStartRoamJob?.cancel()
        autoStartRoamJob = null
        val s = _meshTestSession.value ?: return
        if (s.stage != MeshTestStage.WALKING) return
        val nextPending = (s.currentIndex + 1 until s.items.size)
            .firstOrNull { s.items[it].status == MeshTestItemStatus.PENDING }
            ?: s.items.indices.firstOrNull { s.items[it].status == MeshTestItemStatus.PENDING }

        lastObservedRoamBssid = telemetry.value.displayBssid
        if (nextPending != null) {
            _testProgress.value = SpeedTestProgress()
            _meshTestSession.value = s.copy(currentIndex = nextPending, autoStartCountdownSec = null)
        } else {
            _meshTestSession.value = s.copy(stage = MeshTestStage.SUMMARY, autoStartCountdownSec = null)
        }
    }

    fun skipCurrentMeshTestPoint() {
        autoStartRoamJob?.cancel()
        autoStartRoamJob = null
        if (isTestRunning()) cancelSpeedTest()
        val s = _meshTestSession.value ?: return
        if (s.stage != MeshTestStage.WALKING) return
        updateMeshTestItem(s.currentIndex) { it.copy(status = MeshTestItemStatus.SKIPPED, errorMessage = null) }
        advanceToNextMeshTestPoint()
    }

    fun jumpToMeshTestPoint(index: Int) {
        autoStartRoamJob?.cancel()
        autoStartRoamJob = null
        if (isTestRunning()) cancelSpeedTest()
        val s = _meshTestSession.value ?: return
        if (index !in s.items.indices) return
        lastObservedRoamBssid = telemetry.value.displayBssid
        val existing = s.items[index]
        _testProgress.value = existing.result?.let { r ->
            SpeedTestProgress(
                phase = SpeedTestPhase.COMPLETED,
                progress = 1f,
                pingMs = r.pingMs,
                jitterMs = r.jitterMs,
                packetLossPct = r.packetLossPct,
                downloadMbps = r.downloadMbps,
                uploadMbps = r.uploadMbps
            )
        } ?: SpeedTestProgress()
        _meshTestSession.value = s.copy(currentIndex = index, autoStartCountdownSec = null)
    }

    fun finishMeshTestEarly() {
        autoStartRoamJob?.cancel()
        autoStartRoamJob = null
        if (isTestRunning()) cancelSpeedTest()
        val s = _meshTestSession.value ?: return
        _meshTestSession.value = s.copy(stage = MeshTestStage.SUMMARY, autoStartCountdownSec = null)
    }

    private fun updateMeshTestItem(index: Int, transform: (MeshTestPointItem) -> MeshTestPointItem) {
        val s = _meshTestSession.value ?: return
        if (index !in s.items.indices) return
        val updated = s.items.toMutableList()
        updated[index] = transform(updated[index])
        _meshTestSession.value = s.copy(items = updated)
    }

    private fun recordNeighborSnapshot(pointId: Long, readings: List<ObservedRadioReading>) {
        if (readings.isEmpty()) return
        val current = _neighborReadingsByPointId.value.toMutableMap()
        current[pointId] = readings
        _neighborReadingsByPointId.value = current
    }

    private fun handleTelemetryForMeshWalk(wifi: WifiTelemetry) {
        // Keep passive scan cache readings fresh for live distance estimates on Map & Walk Test
        val cachedReadings = meshScanner.readCachedRadioReadings(wifi.displaySsid)
        if (cachedReadings.isNotEmpty()) {
            _liveScanReadings.value = cachedReadings
            val connectedPoint = wifi.displayBssid?.let { liveBssid ->
                meshPoints.value.firstOrNull { it.matchesBssid(liveBssid) }
            }
            if (connectedPoint != null && !_neighborReadingsByPointId.value.containsKey(connectedPoint.id)) {
                recordNeighborSnapshot(connectedPoint.id, cachedReadings)
            }
        }

        val session = _meshTestSession.value ?: return
        if (cachedReadings.isNotEmpty()) {
            _meshTestSession.value = session.copy(
                liveReadings = cachedReadings,
                neighborReadingsByPointId = _neighborReadingsByPointId.value
            )
        }
        val activeSession = _meshTestSession.value ?: return
        if (activeSession.stage != MeshTestStage.WALKING) return
        if (!activeSession.autoStartOnRoam || isTestRunning()) return
        val item = activeSession.currentItem ?: return
        if (item.status != MeshTestItemStatus.PENDING) return

        val liveBssid = wifi.displayBssid ?: return
        val previous = lastObservedRoamBssid
        lastObservedRoamBssid = liveBssid

        // Trigger auto-start ONLY when the phone genuinely switches onto the target node's BSSID
        if (previous != null && previous != liveBssid && item.point.matchesBssid(liveBssid)) {
            autoStartRoamJob?.cancel()
            autoStartRoamJob = viewModelScope.launch {
                _meshTestSession.value = _meshTestSession.value?.copy(autoStartCountdownSec = 2)
                delay(1_000L)
                _meshTestSession.value = _meshTestSession.value?.copy(autoStartCountdownSec = 1)
                delay(1_000L)
                val stillValid = _meshTestSession.value
                if (stillValid != null &&
                    stillValid.stage == MeshTestStage.WALKING &&
                    stillValid.currentItem?.status == MeshTestItemStatus.PENDING &&
                    stillValid.autoStartOnRoam &&
                    !isTestRunning()
                ) {
                    runCurrentMeshTestPoint()
                }
            }
        }
    }

    override fun onCleared() {
        autoStartRoamJob?.cancel()
        scanJob?.cancel()
        speedTestEngine.cancelActiveCall()
        super.onCleared()
    }
}
