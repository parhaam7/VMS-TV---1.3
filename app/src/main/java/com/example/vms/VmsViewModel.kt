package com.example.vms

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.vms.auth.AuthEngine
import com.example.vms.live.AiEventCategory
import com.example.vms.live.CameraFilter
import com.example.vms.live.LiveAiEvent
import com.example.vms.live.LiveCamera
import com.example.vms.live.LiveData
import com.example.vms.live.LiveEngine
import com.example.vms.live.LiveLayout
import com.example.vms.live.LivePanelView
import com.example.vms.live.LiveSchedule
import com.example.vms.live.LiveSourceTab
import com.example.vms.live.PtzPreset
import com.example.vms.live.PtzState
import com.example.vms.live.PtzSubTab
import com.example.vms.live.PtzTour
import com.example.vms.live.StreamQuality
import com.example.vms.network.StreamConnectionState
import com.example.vms.network.ZagrosHttpClient
import com.example.vms.playback.CameraTreeNode
import com.example.vms.playback.ExportPhase
import com.example.vms.playback.PlaybackData
import com.example.vms.playback.PlaybackEngine
import com.example.vms.playback.PlaybackLayoutPreset
import com.example.vms.playback.PlaybackPanelTab
import com.example.vms.playback.PlaybackTile
import com.example.vms.playback.TimeRange
import com.example.vms.playback.VmsDate
import com.example.vms.playback.VmsTime
import com.example.vms.reports.AiGroupBy
import com.example.vms.reports.AiReportDrilldown
import com.example.vms.reports.AiReportEvent
import com.example.vms.reports.AiReportsEngine
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class VmsScreen {
    Live,
    Playback,
    Reports,
}

data class LoginUiState(
    val username: String = "demo",
    val password: String = "m1234567",
    val showPassword: Boolean = false,
    val failCount: Int = 0,
    val captchaCode: String = AuthEngine.generateCaptchaCode(),
    val captchaInput: String = "",
    val error: String? = null,
    val shakeCounter: Int = 0,
    val submitting: Boolean = false,
)

data class LiveUiState(
    val cameras: List<LiveCamera> = LiveData.LIVE_CAMERAS,
    val layouts: List<LiveLayout> = LiveData.INITIAL_LIVE_LAYOUTS,
    val schedules: List<LiveSchedule> = LiveData.INITIAL_SCHEDULES,
    val aiEvents: List<LiveAiEvent> = LiveData.INITIAL_AI_EVENTS,
    val ptzPresets: List<PtzPreset> = LiveData.INITIAL_PTZ_PRESETS,
    val ptzTours: List<PtzTour> = LiveData.INITIAL_PTZ_TOURS,
    val activeLayoutId: String? = LiveData.INITIAL_LIVE_LAYOUTS.first().id,
    val formationId: String = LiveData.INITIAL_LIVE_LAYOUTS.first().formationId,
    val slots: List<String?> = LiveEngine.fitSlotsToFormation(
        LiveData.INITIAL_LIVE_LAYOUTS.first().cameraIds,
        LiveEngine.getFormation(LiveData.INITIAL_LIVE_LAYOUTS.first().formationId),
    ),
    val showDetails: Boolean = true,
    val streamQuality: StreamQuality = StreamQuality.Sub,
    val panelOpen: Boolean = true,
    val panelView: LivePanelView = LivePanelView.Sources,
    val sourceTab: LiveSourceTab = LiveSourceTab.Layouts,
    val cameraSearch: String = "",
    val cameraFilter: CameraFilter = CameraFilter.All,
    val aiSearch: String = "",
    val aiCategory: AiEventCategory = AiEventCategory.All,
    val ptzSubTab: PtzSubTab = PtzSubTab.Controller,
    val ptzCameraId: String = LiveData.LIVE_CAMERAS.first { it.ptz }.id,
    val ptzStates: Map<String, PtzState> = emptyMap(),
    val activeTourId: String? = null,
    val activeScheduleId: String? = null,
    val activeScheduleStepIdx: Int = 0,
    val layoutMenuOpen: Boolean = false,
    val soloSlotIdx: Int? = null,
    val soloAudioEnabled: Boolean = false,
    val soloFitMode: Boolean = true,
    val fullscreen: Boolean = false,
    val pingSlotIdx: Int? = null,
    val snapshotFlash: Boolean = false,
    val liveClock: String = LiveEngine.formatLiveClock(),
    val liveSoloDateTime: String = LiveEngine.formatSoloDateTime(),
    val bandwidthTick: Int = 0,
    val liveStreamStates: Map<String, StreamConnectionState> = emptyMap(),
    val toast: String? = null,
    val pendingAssignSlotIdx: Int? = null,
)

data class PlaybackUiState(
    val panelOpen: Boolean = true,
    val panelTab: PlaybackPanelTab = PlaybackPanelTab.Layouts,
    val openDirs: Map<String, Boolean> = PlaybackData.collectDefaultOpenDirIds(),
    val tiles: List<PlaybackTile> = emptyList(),
    val activeLayoutIdx: Int? = null,
    val timeRange: TimeRange? = null,
    val isPlaying: Boolean = false,
    val currentTimeSec: Double = 0.0,
    val playbackRate: Double = 1.0,
    val isReverse: Boolean = false,
    val motionEnabled: Boolean = false,
    val fullscreen: Boolean = false,
    val soloTileId: Int? = null,
    val timeDialogOpen: Boolean = false,
    val speedMenuOpen: Boolean = false,
    val hudVisible: Boolean = true,
    val hudFocused: Boolean = false,
    val focusedControlHint: String? = null,
    val duplicateMessage: String? = null,
    val shakingTileId: Int? = null,
    val actionBubble: String? = null,
    val exportPhase: ExportPhase = ExportPhase.Idle,
    val exportProgress: Int = 0,
    val toast: String? = null,
)

data class ReportsUiState(
    val events: List<AiReportEvent>,
    val seq: Int,
    val lastUpdatedAt: Long,
    val groupBy: AiGroupBy = AiGroupBy.Engine,
    val timeWindowId: String = "24h",
    val isLive: Boolean = true,
    val drilldown: AiReportDrilldown? = null,
    val alertsOnly: Boolean = false,
    val focusedRowKey: String? = null,
    val flashRowKey: String? = null,
    val latestArrivedId: String? = null,
    val nowMs: Long = System.currentTimeMillis(),
)

data class VmsUiState(
    val isAuthenticated: Boolean = false,
    val activeScreen: VmsScreen = VmsScreen.Live,
    val login: LoginUiState = LoginUiState(),
    val live: LiveUiState = LiveUiState(),
    val playback: PlaybackUiState = PlaybackUiState(),
    val reports: ReportsUiState,
    val globalToast: String? = null,
)

class VmsViewModel : ViewModel() {
    private val initialReports = AiReportsEngine.createInitialEvents()
    private val liveRnd = AiReportsEngine.Mulberry32((System.currentTimeMillis() and 0x7FFFFFFF).toInt())

    private val _state = MutableStateFlow(
        VmsUiState(
            reports = ReportsUiState(
                events = initialReports.first,
                seq = initialReports.second,
                lastUpdatedAt = System.currentTimeMillis(),
            ),
        ),
    )
    val state: StateFlow<VmsUiState> = _state.asStateFlow()

    // Dedicated high-frequency flows so leaf UI text/canvas can observe without recomposing root screens
    private val _liveClock = MutableStateFlow(LiveEngine.formatLiveClock())
    val liveClock: StateFlow<String> = _liveClock.asStateFlow()

    private val _liveSoloDateTime = MutableStateFlow(LiveEngine.formatSoloDateTime())
    val liveSoloDateTime: StateFlow<String> = _liveSoloDateTime.asStateFlow()

    private val _bandwidthTick = MutableStateFlow(0)
    val bandwidthTick: StateFlow<Int> = _bandwidthTick.asStateFlow()

    private val _playbackTimeSec = MutableStateFlow(0.0)
    val playbackTimeSec: StateFlow<Double> = _playbackTimeSec.asStateFlow()

    private var liveClockTickerJob: Job? = null
    private var playbackTickerJob: Job? = null
    private var reportsLiveTickerJob: Job? = null

    private var liveToastJob: Job? = null
    private var livePingJob: Job? = null
    private var liveFlashJob: Job? = null
    private var scheduleJob: Job? = null
    private var ptzTourJob: Job? = null
    private var playbackToastJob: Job? = null
    private var playbackBubbleJob: Job? = null
    private var playbackDupJob: Job? = null
    private var playbackExportJob: Job? = null
    private var hudAutoHideJob: Job? = null
    private var globalToastJob: Job? = null
    private var reportFlashJob: Job? = null

    init {
        syncBackgroundTickers()
    }

    private fun syncBackgroundTickers() {
        val st = _state.value

        // 1. Live clock / bandwidth ticker: only active while authenticated on Live screen
        val needLiveClock = st.isAuthenticated && st.activeScreen == VmsScreen.Live
        if (needLiveClock) {
            if (liveClockTickerJob == null || liveClockTickerJob?.isActive != true) {
                startLiveClockTicker()
            }
        } else {
            liveClockTickerJob?.cancel()
            liveClockTickerJob = null
        }

        // 2. Playback 15fps ticker: only active when actively playing on Playback screen with a timeRange
        val needPlayback = st.isAuthenticated &&
            st.activeScreen == VmsScreen.Playback &&
            st.playback.isPlaying &&
            st.playback.timeRange != null
        if (needPlayback) {
            if (playbackTickerJob == null || playbackTickerJob?.isActive != true) {
                startPlaybackTicker()
            }
        } else {
            playbackTickerJob?.cancel()
            playbackTickerJob = null
        }

        // 3. Reports live event generator: only active while authenticated on Reports screen in LIVE mode
        val needReports = st.isAuthenticated &&
            st.activeScreen == VmsScreen.Reports &&
            st.reports.isLive
        if (needReports) {
            if (reportsLiveTickerJob == null || reportsLiveTickerJob?.isActive != true) {
                startReportsLiveTicker()
            }
        } else {
            reportsLiveTickerJob?.cancel()
            reportsLiveTickerJob = null
            reportFlashJob?.cancel()
            reportFlashJob = null
        }
    }

    // ---------- Global Navigation & Auth ----------

    fun updateUsername(value: String) {
        _state.update { it.copy(login = it.login.copy(username = value, error = null)) }
    }

    fun updatePassword(value: String) {
        _state.update { it.copy(login = it.login.copy(password = value, error = null)) }
    }

    fun toggleShowPassword() {
        _state.update { it.copy(login = it.login.copy(showPassword = !it.login.showPassword)) }
    }

    fun updateCaptchaInput(value: String) {
        _state.update { it.copy(login = it.login.copy(captchaInput = value, error = null)) }
    }

    fun refreshCaptcha() {
        _state.update {
            it.copy(
                login = it.login.copy(
                    captchaCode = AuthEngine.generateCaptchaCode(),
                    captchaInput = "",
                    error = null,
                ),
            )
        }
    }

    fun submitLogin() {
        val current = _state.value.login
        if (current.submitting) return
        val captchaRequired = AuthEngine.isCaptchaRequired(current.failCount)
        if (captchaRequired && !AuthEngine.validateCaptcha(current.captchaInput, current.captchaCode)) {
            _state.update {
                it.copy(
                    login = it.login.copy(
                        error = "The captcha you entered is wrong.",
                        captchaCode = AuthEngine.generateCaptchaCode(),
                        captchaInput = "",
                        shakeCounter = it.login.shakeCounter + 1,
                    ),
                )
            }
            return
        }

        _state.update { it.copy(login = it.login.copy(submitting = true, error = null)) }
        viewModelScope.launch {
            delay(320L)
            val loginState = _state.value.login
            if (AuthEngine.verifyCredentials(loginState.username, loginState.password)) {
                _state.update {
                    it.copy(
                        isAuthenticated = true,
                        activeScreen = VmsScreen.Live,
                        login = LoginUiState(),
                    )
                }
                syncBackgroundTickers()
            } else {
                val nextFail = loginState.failCount + 1
                _state.update {
                    it.copy(
                        login = it.login.copy(
                            submitting = false,
                            failCount = nextFail,
                            error = "Username or password is wrong. Try again.",
                            captchaCode = if (AuthEngine.isCaptchaRequired(nextFail)) {
                                AuthEngine.generateCaptchaCode()
                            } else {
                                it.login.captchaCode
                            },
                            captchaInput = "",
                            shakeCounter = it.login.shakeCounter + 1,
                        ),
                    )
                }
            }
        }
    }

    fun signOut() {
        stopScheduleInternal()
        stopPtzTourInternal()
        _state.update {
            it.copy(
                isAuthenticated = false,
                activeScreen = VmsScreen.Live,
                playback = it.playback.copy(isPlaying = false),
            )
        }
        syncBackgroundTickers()
    }

    fun selectScreen(screen: VmsScreen) {
        _state.update { it.copy(activeScreen = screen) }
        syncBackgroundTickers()
    }

    fun exportStandaloneHtmlSnapshot(context: Context) {
        viewModelScope.launch {
            val fileName = withContext(Dispatchers.IO) {
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                val dir = context.getExternalFilesDir(null) ?: context.filesDir
                val outFile = File(dir, "vms-tv-snapshot-$stamp.html")
                val st = _state.value
                val html = buildString {
                    append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"UTF-8\">")
                    append("<title>VMS TV Snapshot $stamp</title></head>")
                    append("<body style=\"background:#0b0b0e;color:#f4f4f7;font-family:sans-serif;padding:24px\">")
                    append("<h1>VMS TV — Operational Snapshot</h1>")
                    append("<p>Generated: $stamp | Active Screen: ${st.activeScreen}</p>")
                    append("<h2>Active Live Cameras (${st.live.slots.count { it != null }})</h2><ul>")
                    st.live.slots.filterNotNull().forEach { id ->
                        val cam = st.live.cameras.firstOrNull { it.id == id }
                        if (cam != null) append("<li>${cam.name} (${cam.zone}) — ${cam.resolution}</li>")
                    }
                    append("</ul><h2>Recent AI Report Detections (${st.reports.events.size})</h2><ul>")
                    st.reports.events.take(15).forEach { ev ->
                        append("<li>[${AiReportsEngine.formatClock(ev.ts)}] ${ev.cameraName}: ${ev.label} (${ev.conf}%)</li>")
                    }
                    append("</ul></body></html>")
                }
                outFile.writeText(html)
                outFile.name
            }
            showGlobalToast("Exported $fileName")
        }
    }

    fun showGlobalToast(message: String) {
        globalToastJob?.cancel()
        _state.update { it.copy(globalToast = message) }
        globalToastJob = viewModelScope.launch {
            delay(2600L)
            _state.update { it.copy(globalToast = null) }
        }
    }

    // ---------- Live View Actions ----------

    private fun startLiveClockTicker() {
        liveClockTickerJob?.cancel()
        liveClockTickerJob = viewModelScope.launch {
            while (true) {
                val nowMs = System.currentTimeMillis()
                _liveClock.value = LiveEngine.formatLiveClock(nowMs)
                _liveSoloDateTime.value = LiveEngine.formatSoloDateTime(nowMs)
                val live = _state.value.live
                val hasOnlineWallCam = live.slots.any { slotId ->
                    if (slotId == null) false
                    else {
                        val cam = live.cameras.firstOrNull { it.id == slotId }
                        if (cam == null) false
                        else if (cam.isLiveStream) {
                            val ss = live.liveStreamStates[cam.id]
                            ss == StreamConnectionState.LIVE_RTSP ||
                                ss == StreamConnectionState.LIVE_HLS ||
                                ss == StreamConnectionState.LIVE_MP4
                        } else {
                            cam.online
                        }
                    }
                }
                if (hasOnlineWallCam) {
                    _bandwidthTick.value += 1
                }
                delay(1000L)
            }
        }
    }

    /**
     * Synchronizes actual Media3 stream connection state from LiveTile into shared LiveUiState
     * so the Cameras sidebar list and bitrate readouts accurately reflect OFFLINE / CONNECTING / LIVE.
     */
    fun reportLiveStreamState(cameraId: String, streamState: StreamConnectionState) {
        val currentLive = _state.value.live
        val prevState = currentLive.liveStreamStates[cameraId]
        val isOnlineState = streamState == StreamConnectionState.LIVE_RTSP ||
            streamState == StreamConnectionState.LIVE_HLS ||
            streamState == StreamConnectionState.LIVE_MP4
        val isOfflineState = streamState == StreamConnectionState.OFFLINE
        val existingCam = currentLive.cameras.firstOrNull { it.id == cameraId }
        val camNeedsUpdate = existingCam != null && existingCam.isLiveStream && (
            (isOnlineState && !existingCam.online) || (isOfflineState && existingCam.online)
        )
        if (prevState == streamState && !camNeedsUpdate) return

        _state.update { st ->
            val nextStates = st.live.liveStreamStates + (cameraId to streamState)
            val nextCameras = if (!camNeedsUpdate) {
                st.live.cameras
            } else {
                st.live.cameras.map { cam ->
                    if (cam.id == cameraId && cam.isLiveStream) {
                        cam.copy(
                            online = isOnlineState,
                            baseMbps = if (isOnlineState && cam.baseMbps <= 0.0) 3.1 else if (isOfflineState) 0.0 else cam.baseMbps,
                            fps = if (isOnlineState && cam.fps == 0) 25 else if (isOfflineState) 0 else cam.fps,
                        )
                    } else {
                        cam
                    }
                }
            }
            st.copy(live = st.live.copy(liveStreamStates = nextStates, cameras = nextCameras))
        }
    }

    /**
     * Runtime Online Status Sync (M-DIS Section 3.2):
     * Polls `GET https://zagros.prod.didenegar.local/api/streams` so cameras such as dn-93, dn-97,
     * and recovered upstream feeds dynamically update their online status on the Live page.
     * When the Zagros server is unreachable (`null`), live-stream cameras that are not actively
     * streaming are marked offline so sidebar badges never falsely report LIVE/RTSP.
     */
    fun syncZagrosStreamsStatus(context: Context) {
        viewModelScope.launch {
            val onlineUuids = ZagrosHttpClient.fetchOnlineStreamUuids(context)
            _state.update { st ->
                var changed = false
                val updatedCameras = st.live.cameras.map { cam ->
                    if (!cam.isLiveStream) {
                        cam
                    } else {
                        val nowOnline = if (onlineUuids != null) {
                            val mainOnline = cam.streamId != null && cam.streamId in onlineUuids
                            val subOnline = cam.subStreamId != null && cam.subStreamId in onlineUuids
                            mainOnline || subOnline
                        } else {
                            val playerState = st.live.liveStreamStates[cam.id]
                            playerState == StreamConnectionState.LIVE_RTSP ||
                                playerState == StreamConnectionState.LIVE_HLS ||
                                playerState == StreamConnectionState.LIVE_MP4
                        }
                        if (cam.online == nowOnline) {
                            cam
                        } else {
                            changed = true
                            cam.copy(
                                online = nowOnline,
                                baseMbps = if (nowOnline && cam.baseMbps <= 0.0) 3.1 else if (!nowOnline) 0.0 else cam.baseMbps,
                                fps = if (nowOnline && cam.fps == 0) 25 else if (!nowOnline) 0 else cam.fps,
                            )
                        }
                    }
                }
                if (changed) st.copy(live = st.live.copy(cameras = updatedCameras)) else st
            }
        }
    }

    fun showLiveToast(message: String) {
        liveToastJob?.cancel()
        _state.update { it.copy(live = it.live.copy(toast = message)) }
        liveToastJob = viewModelScope.launch {
            delay(2400L)
            _state.update { it.copy(live = it.live.copy(toast = null)) }
        }
    }

    fun toggleLivePanel() {
        _state.update { it.copy(live = it.live.copy(panelOpen = !it.live.panelOpen, layoutMenuOpen = false)) }
    }

    fun setLivePanelView(view: LivePanelView) {
        _state.update {
            it.copy(
                live = it.live.copy(
                    panelOpen = true,
                    panelView = view,
                    fullscreen = false,
                    soloSlotIdx = null,
                    layoutMenuOpen = false,
                ),
            )
        }
    }

    fun setLiveSourceTab(tab: LiveSourceTab) {
        _state.update { it.copy(live = it.live.copy(sourceTab = tab)) }
    }

    fun updateLiveCameraSearch(query: String) {
        _state.update { it.copy(live = it.live.copy(cameraSearch = query)) }
    }

    fun setLiveCameraFilter(filter: CameraFilter) {
        _state.update { it.copy(live = it.live.copy(cameraFilter = filter)) }
    }

    fun toggleCameraFavourite(cameraId: String) {
        _state.update { st ->
            st.copy(
                live = st.live.copy(
                    cameras = st.live.cameras.map { cam ->
                        if (cam.id == cameraId) cam.copy(favourite = !cam.favourite) else cam
                    },
                ),
            )
        }
    }

    fun selectLiveLayout(layoutId: String, stopSchedule: Boolean = true) {
        if (stopSchedule) stopScheduleInternal()
        _state.update { st ->
            val layout = st.live.layouts.firstOrNull { it.id == layoutId } ?: return@update st
            val formation = LiveEngine.getFormation(layout.formationId)
            val slots = LiveEngine.fitSlotsToFormation(layout.cameraIds, formation)
            st.copy(
                live = st.live.copy(
                    activeLayoutId = layout.id,
                    formationId = layout.formationId,
                    slots = slots,
                    showDetails = layout.showDetails,
                    soloSlotIdx = null,
                    layoutMenuOpen = false,
                    pendingAssignSlotIdx = null,
                ),
            )
        }
    }

    fun changeLiveFormation(formationId: String) {
        stopScheduleInternal()
        val formation = LiveEngine.getFormation(formationId)
        _state.update { st ->
            st.copy(
                live = st.live.copy(
                    formationId = formation.id,
                    slots = LiveEngine.fitSlotsToFormation(st.live.slots, formation),
                    soloSlotIdx = null,
                    layoutMenuOpen = false,
                ),
            )
        }
        showLiveToast("Wall formation set to ${formation.label}")
    }

    fun toggleLiveShowDetails() {
        _state.update { st ->
            st.copy(live = st.live.copy(showDetails = !st.live.showDetails))
        }
    }

    fun toggleLiveStreamQuality() {
        _state.update { st ->
            val next = if (st.live.streamQuality == StreamQuality.Main) StreamQuality.Sub else StreamQuality.Main
            st.copy(live = st.live.copy(streamQuality = next))
        }
        val q = _state.value.live.streamQuality
        showLiveToast("Stream quality switched to ${q.label}")
    }

    fun toggleLiveLayoutMenu(open: Boolean? = null) {
        _state.update { st ->
            st.copy(live = st.live.copy(layoutMenuOpen = open ?: !st.live.layoutMenuOpen))
        }
    }

    fun saveChangesToActiveLayout() {
        val live = _state.value.live
        val activeId = live.activeLayoutId ?: return
        val name = live.layouts.firstOrNull { it.id == activeId }?.name ?: return
        _state.update { st ->
            st.copy(
                live = st.live.copy(
                    layouts = st.live.layouts.map { l ->
                        if (l.id == activeId) {
                            l.copy(
                                formationId = st.live.formationId,
                                cameraIds = st.live.slots.filterNotNull(),
                                showDetails = st.live.showDetails,
                            )
                        } else l
                    },
                    layoutMenuOpen = false,
                ),
            )
        }
        showLiveToast("Saved changes to \"$name\"")
    }

    fun saveAsNewLiveLayout() {
        val live = _state.value.live
        val nextNum = live.layouts.size + 1
        val newId = "l-custom-${System.currentTimeMillis()}"
        val newName = "Custom Wall $nextNum"
        val newLayout = LiveLayout(
            id = newId,
            name = newName,
            formationId = live.formationId,
            cameraIds = live.slots.filterNotNull(),
            pinned = false,
            showDetails = live.showDetails,
        )
        _state.update { st ->
            st.copy(
                live = st.live.copy(
                    layouts = st.live.layouts + newLayout,
                    activeLayoutId = newId,
                    layoutMenuOpen = false,
                ),
            )
        }
        showLiveToast("Saved \"$newName\"")
    }

    fun revertActiveLayout() {
        val activeId = _state.value.live.activeLayoutId ?: return
        selectLiveLayout(activeId)
        showLiveToast("Reverted layout modifications")
    }

    fun closeAllLiveCameras() {
        stopScheduleInternal()
        _state.update { st ->
            st.copy(
                live = st.live.copy(
                    slots = List(st.live.slots.size) { null },
                    soloSlotIdx = null,
                    layoutMenuOpen = false,
                ),
            )
        }
        showLiveToast("Closed all cameras")
    }

    fun assignOrFocusLiveCamera(cameraId: String) {
        val live = _state.value.live
        val targetSlot = live.pendingAssignSlotIdx
        val (nextSlots, idx) = LiveEngine.assignCameraToSlots(live.slots, cameraId, targetSlot)
        val camName = live.cameras.firstOrNull { it.id == cameraId }?.name ?: cameraId
        _state.update { st ->
            st.copy(
                live = st.live.copy(
                    slots = nextSlots,
                    pendingAssignSlotIdx = null,
                    cameras = st.live.cameras.map { c ->
                        if (c.id == cameraId) c.copy(recent = true) else c
                    },
                ),
            )
        }
        pingLiveSlot(idx)
        showLiveToast("$camName · Slot ${idx + 1}")
    }

    fun clickEmptyLiveSlot(slotIdx: Int) {
        _state.update { st ->
            st.copy(
                live = st.live.copy(
                    panelOpen = true,
                    panelView = LivePanelView.Sources,
                    sourceTab = LiveSourceTab.Cameras,
                    pendingAssignSlotIdx = slotIdx,
                ),
            )
        }
        showLiveToast("Select a camera to assign to Slot ${slotIdx + 1}")
    }

    fun removeLiveSlot(slotIdx: Int) {
        _state.update { st ->
            val next = st.live.slots.toMutableList()
            if (slotIdx in next.indices) next[slotIdx] = null
            val solo = if (st.live.soloSlotIdx == slotIdx) null else st.live.soloSlotIdx
            st.copy(live = st.live.copy(slots = next, soloSlotIdx = solo))
        }
    }

    fun toggleLiveSolo(slotIdx: Int) {
        _state.update { st ->
            val entering = st.live.soloSlotIdx != slotIdx
            st.copy(
                live = st.live.copy(
                    soloSlotIdx = if (entering) slotIdx else null,
                    soloAudioEnabled = false,
                    fullscreen = entering,
                    layoutMenuOpen = false,
                ),
            )
        }
    }

    fun toggleSoloAudio() {
        _state.update { st ->
            st.copy(live = st.live.copy(soloAudioEnabled = !st.live.soloAudioEnabled))
        }
        val enabled = _state.value.live.soloAudioEnabled
        showLiveToast(if (enabled) "Solo AAC audio unmuted" else "Solo audio muted")
    }

    fun toggleSoloFitMode() {
        _state.update { st ->
            st.copy(live = st.live.copy(soloFitMode = !st.live.soloFitMode))
        }
    }

    fun toggleLiveFullscreen() {
        _state.update { st ->
            val next = !st.live.fullscreen
            st.copy(
                live = st.live.copy(
                    fullscreen = next,
                    soloSlotIdx = if (!next) null else st.live.soloSlotIdx,
                    soloAudioEnabled = if (!next) false else st.live.soloAudioEnabled,
                    layoutMenuOpen = false,
                ),
            )
        }
    }

    fun triggerLiveSnapshot() {
        val activeCount = _state.value.live.slots.count { it != null }
        if (activeCount == 0) {
            showLiveToast("No active cameras to capture")
            return
        }
        liveFlashJob?.cancel()
        _state.update { st -> st.copy(live = st.live.copy(snapshotFlash = true)) }
        liveFlashJob = viewModelScope.launch {
            delay(220L)
            _state.update { st -> st.copy(live = st.live.copy(snapshotFlash = false)) }
        }
        showLiveToast("Snapshot captured ($activeCount ${if (activeCount == 1) "camera" else "cameras"})")
    }

    private fun pingLiveSlot(idx: Int) {
        livePingJob?.cancel()
        _state.update { st -> st.copy(live = st.live.copy(pingSlotIdx = idx)) }
        livePingJob = viewModelScope.launch {
            delay(2200L)
            _state.update { st -> st.copy(live = st.live.copy(pingSlotIdx = null)) }
        }
    }

    // Schedules
    fun toggleSchedule(scheduleId: String) {
        val current = _state.value.live.activeScheduleId
        if (current == scheduleId) {
            stopScheduleInternal()
            showLiveToast("Schedule stopped")
            return
        }
        val schedule = _state.value.live.schedules.firstOrNull { it.id == scheduleId } ?: return
        if (schedule.steps.isEmpty()) return
        stopScheduleInternal()
        _state.update { st ->
            st.copy(
                live = st.live.copy(
                    activeScheduleId = schedule.id,
                    activeScheduleStepIdx = 0,
                ),
            )
        }
        selectLiveLayout(schedule.steps[0].layoutId, stopSchedule = false)
        showLiveToast("Running schedule: ${schedule.name}")
        scheduleJob = viewModelScope.launch {
            var stepIdx = 0
            while (true) {
                val dur = schedule.steps[stepIdx].durationSec.coerceAtLeast(3)
                delay(dur * 1000L)
                stepIdx = (stepIdx + 1) % schedule.steps.size
                _state.update { st -> st.copy(live = st.live.copy(activeScheduleStepIdx = stepIdx)) }
                selectLiveLayout(schedule.steps[stepIdx].layoutId, stopSchedule = false)
            }
        }
    }

    fun stopSchedule() {
        stopScheduleInternal()
        showLiveToast("Schedule stopped")
    }

    private fun stopScheduleInternal() {
        scheduleJob?.cancel()
        scheduleJob = null
        _state.update { st ->
            st.copy(live = st.live.copy(activeScheduleId = null, activeScheduleStepIdx = 0))
        }
    }

    // Live AI Events
    fun updateLiveAiSearch(query: String) {
        _state.update { st -> st.copy(live = st.live.copy(aiSearch = query)) }
    }

    fun setLiveAiCategory(category: AiEventCategory) {
        _state.update { st -> st.copy(live = st.live.copy(aiCategory = category)) }
    }

    fun markAllLiveAiRead() {
        _state.update { st ->
            st.copy(live = st.live.copy(aiEvents = st.live.aiEvents.map { it.copy(read = true) }))
        }
    }

    fun clickLiveAiEvent(event: LiveAiEvent) {
        _state.update { st ->
            st.copy(
                live = st.live.copy(
                    aiEvents = st.live.aiEvents.map { e ->
                        if (e.id == event.id) e.copy(read = true) else e
                    },
                ),
            )
        }
        assignOrFocusLiveCamera(event.cameraId)
    }

    // PTZ
    fun setPtzSubTab(tab: PtzSubTab) {
        _state.update { st -> st.copy(live = st.live.copy(ptzSubTab = tab)) }
    }

    fun selectPtzCamera(cameraId: String) {
        _state.update { st -> st.copy(live = st.live.copy(ptzCameraId = cameraId)) }
        assignOrFocusLiveCamera(cameraId)
    }

    fun nudgePtzPanTilt(dx: Int, dy: Int) {
        stopPtzTourInternal()
        val camId = _state.value.live.ptzCameraId
        _state.update { st ->
            val prev = st.live.ptzStates[camId] ?: PtzState()
            val next = LiveEngine.applyPtzPanTilt(prev, dx, dy)
            st.copy(live = st.live.copy(ptzStates = st.live.ptzStates + (camId to next)))
        }
    }

    fun resetPtzHome() {
        stopPtzTourInternal()
        val camId = _state.value.live.ptzCameraId
        _state.update { st ->
            val prev = st.live.ptzStates[camId] ?: PtzState()
            val next = prev.copy(pan = 0.0, tilt = 0.0, zoom = 1.0)
            st.copy(live = st.live.copy(ptzStates = st.live.ptzStates + (camId to next)))
        }
        showLiveToast("PTZ returned to Home position")
    }

    fun nudgePtzZoom(dz: Int) {
        stopPtzTourInternal()
        val camId = _state.value.live.ptzCameraId
        _state.update { st ->
            val prev = st.live.ptzStates[camId] ?: PtzState()
            val next = LiveEngine.applyPtzZoom(prev, dz)
            st.copy(live = st.live.copy(ptzStates = st.live.ptzStates + (camId to next)))
        }
    }

    fun nudgePtzIris(delta: Int) {
        val camId = _state.value.live.ptzCameraId
        _state.update { st ->
            val prev = st.live.ptzStates[camId] ?: PtzState()
            val next = LiveEngine.applyPtzIris(prev, delta)
            st.copy(live = st.live.copy(ptzStates = st.live.ptzStates + (camId to next)))
        }
    }

    fun nudgePtzFocus(delta: Int) {
        val camId = _state.value.live.ptzCameraId
        _state.update { st ->
            val prev = st.live.ptzStates[camId] ?: PtzState()
            val next = LiveEngine.applyPtzFocus(prev, delta)
            st.copy(live = st.live.copy(ptzStates = st.live.ptzStates + (camId to next)))
        }
    }

    fun setPtzVelocity(velocity: Int) {
        val camId = _state.value.live.ptzCameraId
        _state.update { st ->
            val prev = st.live.ptzStates[camId] ?: PtzState()
            st.copy(
                live = st.live.copy(
                    ptzStates = st.live.ptzStates + (camId to prev.copy(velocity = velocity.coerceIn(1, 10))),
                ),
            )
        }
    }

    fun applyPtzPreset(preset: PtzPreset) {
        val camId = _state.value.live.ptzCameraId
        _state.update { st ->
            val prev = st.live.ptzStates[camId] ?: PtzState()
            val next = prev.copy(pan = preset.pan, tilt = preset.tilt, zoom = preset.zoom)
            st.copy(live = st.live.copy(ptzStates = st.live.ptzStates + (camId to next)))
        }
        showLiveToast("Preset applied: ${preset.name}")
    }

    fun savePtzPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val camId = _state.value.live.ptzCameraId
        val cur = _state.value.live.ptzStates[camId] ?: PtzState()
        val preset = PtzPreset(
            id = "pr-${System.currentTimeMillis()}",
            name = trimmed,
            pan = cur.pan,
            tilt = cur.tilt,
            zoom = cur.zoom,
        )
        _state.update { st ->
            st.copy(live = st.live.copy(ptzPresets = st.live.ptzPresets + preset))
        }
        showLiveToast("Saved preset \"$trimmed\"")
    }

    fun deletePtzPreset(presetId: String) {
        _state.update { st ->
            st.copy(live = st.live.copy(ptzPresets = st.live.ptzPresets.filterNot { it.id == presetId }))
        }
    }

    fun togglePtzTour(tourId: String) {
        if (_state.value.live.activeTourId == tourId) {
            stopPtzTourInternal()
            showLiveToast("PTZ tour stopped")
            return
        }
        val tour = _state.value.live.ptzTours.firstOrNull { it.id == tourId } ?: return
        stopPtzTourInternal()
        _state.update { st -> st.copy(live = st.live.copy(activeTourId = tourId)) }
        showLiveToast("Started PTZ tour: ${tour.name}")
        ptzTourJob = viewModelScope.launch {
            var idx = 0
            while (true) {
                val presetId = tour.presetIds.getOrNull(idx)
                val preset = _state.value.live.ptzPresets.firstOrNull { it.id == presetId }
                if (preset != null) {
                    val camId = _state.value.live.ptzCameraId
                    _state.update { st ->
                        val prev = st.live.ptzStates[camId] ?: PtzState()
                        st.copy(
                            live = st.live.copy(
                                ptzStates = st.live.ptzStates + (camId to prev.copy(
                                    pan = preset.pan,
                                    tilt = preset.tilt,
                                    zoom = preset.zoom,
                                )),
                            ),
                        )
                    }
                }
                delay(tour.dwellSec * 1000L)
                idx = (idx + 1) % tour.presetIds.size.coerceAtLeast(1)
            }
        }
    }

    private fun stopPtzTourInternal() {
        ptzTourJob?.cancel()
        ptzTourJob = null
        _state.update { st -> st.copy(live = st.live.copy(activeTourId = null)) }
    }

    // ---------- Playback Actions ----------

    private fun startPlaybackTicker() {
        playbackTickerJob?.cancel()
        playbackTickerJob = viewModelScope.launch {
            var lastMs = System.currentTimeMillis()
            while (true) {
                delay(66L)
                val now = System.currentTimeMillis()
                val dtSec = ((now - lastMs).coerceIn(10L, 250L)) / 1000.0
                lastMs = now
                val st = _state.value
                val pb = st.playback
                val range = pb.timeRange
                if (!st.isAuthenticated || st.activeScreen != VmsScreen.Playback || !pb.isPlaying || range == null) {
                    break
                }
                val minSec = PlaybackEngine.toSeconds(range.from)
                val maxSec = PlaybackEngine.toSeconds(range.to)
                val dir = if (pb.isReverse) -1.0 else 1.0
                var next = _playbackTimeSec.value + dir * dtSec * pb.playbackRate
                if (next > maxSec) next = minSec
                if (next < minSec) next = maxSec
                _playbackTimeSec.value = next
            }
        }
    }

    fun pokePlaybackHud() {
        _state.update { st -> st.copy(playback = st.playback.copy(hudVisible = true)) }
        scheduleHudAutoHide()
    }

    fun setPlaybackHudFocused(focused: Boolean, hint: String? = null) {
        _state.update { st ->
            st.copy(
                playback = st.playback.copy(
                    hudFocused = focused,
                    hudVisible = if (focused) true else st.playback.hudVisible,
                    focusedControlHint = if (focused) hint else null,
                ),
            )
        }
        scheduleHudAutoHide()
    }

    private fun scheduleHudAutoHide() {
        hudAutoHideJob?.cancel()
        val pb = _state.value.playback
        if (!pb.isPlaying || pb.hudFocused || pb.speedMenuOpen || pb.timeDialogOpen || pb.timeRange == null) {
            return
        }
        hudAutoHideJob = viewModelScope.launch {
            delay(5000L)
            val latest = _state.value.playback
            if (latest.isPlaying && !latest.hudFocused && !latest.speedMenuOpen && !latest.timeDialogOpen) {
                _state.update { st -> st.copy(playback = st.playback.copy(hudVisible = false)) }
            }
        }
    }

    fun showPlaybackToast(msg: String) {
        playbackToastJob?.cancel()
        _state.update { st -> st.copy(playback = st.playback.copy(toast = msg)) }
        playbackToastJob = viewModelScope.launch {
            delay(2400L)
            _state.update { st -> st.copy(playback = st.playback.copy(toast = null)) }
        }
    }

    fun showPlaybackBubble(msg: String) {
        playbackBubbleJob?.cancel()
        _state.update { st -> st.copy(playback = st.playback.copy(actionBubble = msg)) }
        playbackBubbleJob = viewModelScope.launch {
            delay(1100L)
            _state.update { st -> st.copy(playback = st.playback.copy(actionBubble = null)) }
        }
    }

    fun togglePlaybackPanel() {
        _state.update { st -> st.copy(playback = st.playback.copy(panelOpen = !st.playback.panelOpen)) }
    }

    fun setPlaybackPanelTab(tab: PlaybackPanelTab) {
        _state.update { st -> st.copy(playback = st.playback.copy(panelTab = tab)) }
    }

    fun togglePlaybackDir(dirId: String, forceOpen: Boolean? = null) {
        _state.update { st ->
            val current = st.playback.openDirs[dirId] ?: false
            val next = forceOpen ?: !current
            st.copy(playback = st.playback.copy(openDirs = st.playback.openDirs + (dirId to next)))
        }
    }

    fun selectPlaybackLayout(preset: PlaybackLayoutPreset) {
        val tiles = PlaybackEngine.buildTilesForLayout(preset)
        _state.update { st ->
            st.copy(
                playback = st.playback.copy(
                    tiles = tiles,
                    activeLayoutIdx = preset.index,
                    soloTileId = null,
                    isPlaying = st.playback.timeRange != null,
                    hudVisible = true,
                ),
            )
        }
        showPlaybackToast("Loaded \"${preset.name}\" (${preset.cameraCount} cameras)")
        syncBackgroundTickers()
        scheduleHudAutoHide()
    }

    fun addPlaybackCamera(cam: CameraTreeNode.CameraNode) {
        val pb = _state.value.playback
        if (pb.tiles.any { it.id == cam.id }) {
            playbackDupJob?.cancel()
            _state.update { st ->
                st.copy(
                    playback = st.playback.copy(
                        duplicateMessage = "\"${cam.name}\" is already on the playback wall",
                        shakingTileId = cam.id,
                    ),
                )
            }
            playbackDupJob = viewModelScope.launch {
                delay(2200L)
                _state.update { st ->
                    st.copy(playback = st.playback.copy(duplicateMessage = null, shakingTileId = null))
                }
            }
            return
        }
        if (pb.tiles.size >= PlaybackEngine.MAX_TILES) {
            showPlaybackToast("Maximum ${PlaybackEngine.MAX_TILES} cameras in playback view")
            return
        }
        val newTile = PlaybackTile(
            id = cam.id,
            name = cam.name,
            path = cam.path,
            seed = cam.id * 41 + 17,
        )
        _state.update { st ->
            st.copy(
                playback = st.playback.copy(
                    tiles = st.playback.tiles + newTile,
                    activeLayoutIdx = null,
                    hudVisible = true,
                ),
            )
        }
    }

    fun removePlaybackTile(tileId: Int) {
        _state.update { st ->
            val next = st.playback.tiles.filterNot { it.id == tileId }
            val solo = if (st.playback.soloTileId == tileId) null else st.playback.soloTileId
            st.copy(
                playback = st.playback.copy(
                    tiles = next,
                    soloTileId = solo,
                    isPlaying = if (next.isEmpty()) false else st.playback.isPlaying,
                    activeLayoutIdx = if (next.isEmpty()) null else st.playback.activeLayoutIdx,
                ),
            )
        }
        syncBackgroundTickers()
    }

    fun clearAllPlaybackTiles() {
        _state.update { st ->
            st.copy(
                playback = st.playback.copy(
                    tiles = emptyList(),
                    activeLayoutIdx = null,
                    soloTileId = null,
                    isPlaying = false,
                    fullscreen = false,
                    speedMenuOpen = false,
                    hudVisible = true,
                ),
            )
        }
        syncBackgroundTickers()
        showPlaybackToast("Cleared playback stage")
    }

    fun openTimeDialog() {
        _state.update { st ->
            st.copy(playback = st.playback.copy(timeDialogOpen = true, speedMenuOpen = false, hudVisible = true))
        }
    }

    fun closeTimeDialog() {
        _state.update { st -> st.copy(playback = st.playback.copy(timeDialogOpen = false)) }
        scheduleHudAutoHide()
    }

    fun applyTimeRange(date: VmsDate, from: VmsTime, to: VmsTime) {
        val range = TimeRange(date, from, to)
        val startSec = PlaybackEngine.toSeconds(from)
        _playbackTimeSec.value = startSec
        _state.update { st ->
            st.copy(
                playback = st.playback.copy(
                    timeRange = range,
                    currentTimeSec = startSec,
                    isPlaying = st.playback.tiles.isNotEmpty(),
                    timeDialogOpen = false,
                    hudVisible = true,
                ),
            )
        }
        showPlaybackToast(
            "Loaded ${PlaybackEngine.formatDateHuman(date)} · ${PlaybackEngine.formatTimeHM(from)}–${PlaybackEngine.formatTimeHM(to)}",
        )
        syncBackgroundTickers()
        scheduleHudAutoHide()
    }

    fun togglePlaybackPlayPause() {
        val pb = _state.value.playback
        if (pb.timeRange == null) {
            openTimeDialog()
            return
        }
        val next = !pb.isPlaying
        _state.update { st ->
            st.copy(playback = st.playback.copy(isPlaying = next, currentTimeSec = _playbackTimeSec.value, hudVisible = true))
        }
        showPlaybackBubble(if (next) "Playing" else "Paused")
        syncBackgroundTickers()
        scheduleHudAutoHide()
    }

    fun seekPlaybackBy(deltaSec: Double) {
        val range = _state.value.playback.timeRange ?: return
        val next = PlaybackEngine.clampPlaybackTime(_playbackTimeSec.value + deltaSec, range)
        _playbackTimeSec.value = next
        _state.update { st ->
            st.copy(playback = st.playback.copy(currentTimeSec = next, hudVisible = true))
        }
        val label = if (deltaSec < 0) "−${(-deltaSec).toInt()} s" else "+${deltaSec.toInt()} s"
        showPlaybackBubble(label)
        scheduleHudAutoHide()
    }

    fun seekPlaybackTo(sec: Double) {
        val range = _state.value.playback.timeRange ?: return
        val clamped = PlaybackEngine.clampPlaybackTime(sec, range)
        _playbackTimeSec.value = clamped
        _state.update { st ->
            st.copy(
                playback = st.playback.copy(
                    currentTimeSec = clamped,
                    hudVisible = true,
                ),
            )
        }
        scheduleHudAutoHide()
    }

    fun setPlaybackRate(rate: Double) {
        _state.update { st ->
            st.copy(playback = st.playback.copy(playbackRate = rate, speedMenuOpen = false, hudVisible = true))
        }
        showPlaybackBubble(PlaybackEngine.formatRateLabel(rate))
        scheduleHudAutoHide()
    }

    fun togglePlaybackSpeedMenu(open: Boolean? = null) {
        _state.update { st ->
            st.copy(playback = st.playback.copy(speedMenuOpen = open ?: !st.playback.speedMenuOpen, hudVisible = true))
        }
    }

    fun togglePlaybackReverse() {
        val next = !_state.value.playback.isReverse
        _state.update { st -> st.copy(playback = st.playback.copy(isReverse = next, hudVisible = true)) }
        showPlaybackBubble(if (next) "Reverse" else "Forward")
        scheduleHudAutoHide()
    }

    fun togglePlaybackMotion() {
        val next = !_state.value.playback.motionEnabled
        _state.update { st -> st.copy(playback = st.playback.copy(motionEnabled = next, hudVisible = true)) }
        showPlaybackBubble(if (next) "Motion On" else "Motion Off")
        scheduleHudAutoHide()
    }

    fun togglePlaybackSolo(tileId: Int) {
        _state.update { st ->
            val next = if (st.playback.soloTileId == tileId) null else tileId
            st.copy(playback = st.playback.copy(soloTileId = next))
        }
    }

    fun togglePlaybackFullscreen() {
        _state.update { st ->
            st.copy(playback = st.playback.copy(fullscreen = !st.playback.fullscreen, hudVisible = true))
        }
        scheduleHudAutoHide()
    }

    fun startPlaybackExport() {
        if (_state.value.playback.exportPhase == ExportPhase.Exporting) return
        playbackExportJob?.cancel()
        _state.update { st ->
            st.copy(playback = st.playback.copy(exportPhase = ExportPhase.Exporting, exportProgress = 0))
        }
        playbackExportJob = viewModelScope.launch {
            for (p in 5..100 step 5) {
                delay(90L)
                _state.update { st -> st.copy(playback = st.playback.copy(exportProgress = p)) }
            }
            _state.update { st -> st.copy(playback = st.playback.copy(exportPhase = ExportPhase.Done)) }
            delay(2200L)
            _state.update { st ->
                st.copy(playback = st.playback.copy(exportPhase = ExportPhase.Idle, exportProgress = 0))
            }
        }
    }

    // ---------- AI Reports Actions ----------

    private fun startReportsLiveTicker() {
        reportsLiveTickerJob?.cancel()
        reportsLiveTickerJob = viewModelScope.launch {
            while (true) {
                val st = _state.value
                val interval = if (st.reports.drilldown != null) 2800L else 3400L
                delay(interval)
                val latest = _state.value
                if (!latest.isAuthenticated || latest.activeScreen != VmsScreen.Reports || !latest.reports.isLive) {
                    break
                }
                val now = System.currentTimeMillis()
                val nextSeq = latest.reports.seq + 1
                val dd = latest.reports.drilldown
                val newEvent = when (dd) {
                    is AiReportDrilldown.ByEngine -> {
                        val engId = if (liveRnd.nextDouble() < 0.72) dd.engineId else AiReportsEngine.weightedEngine(liveRnd)
                        AiReportsEngine.buildEvent(nextSeq, engId, now, liveRnd)
                    }
                    is AiReportDrilldown.ByCamera -> {
                        val cam = AiReportsEngine.CAMERA_BY_ID[dd.cameraId]
                        val engId = if (cam != null && cam.engines.isNotEmpty()) {
                            cam.engines[(liveRnd.nextDouble() * cam.engines.size).toInt().coerceIn(0, cam.engines.lastIndex)]
                        } else {
                            AiReportsEngine.weightedEngine(liveRnd)
                        }
                        AiReportsEngine.buildEvent(nextSeq, engId, now, liveRnd, forcedCameraId = dd.cameraId)
                    }
                    null -> AiReportsEngine.buildEvent(nextSeq, AiReportsEngine.weightedEngine(liveRnd), now, liveRnd)
                }
                val flashKey = if (latest.reports.groupBy == AiGroupBy.Engine) newEvent.engineId else newEvent.cameraId
                _state.update { cur ->
                    cur.copy(
                        reports = cur.reports.copy(
                            events = (listOf(newEvent) + cur.reports.events).take(600),
                            seq = nextSeq,
                            lastUpdatedAt = now,
                            nowMs = now,
                            flashRowKey = flashKey,
                            latestArrivedId = newEvent.id,
                        ),
                    )
                }
                reportFlashJob?.cancel()
                reportFlashJob = viewModelScope.launch {
                    delay(1350L)
                    _state.update { cur ->
                        cur.copy(reports = cur.reports.copy(flashRowKey = null, nowMs = System.currentTimeMillis()))
                    }
                }
            }
        }
    }

    fun toggleReportsLive() {
        _state.update { st ->
            st.copy(reports = st.reports.copy(isLive = !st.reports.isLive, nowMs = System.currentTimeMillis()))
        }
        syncBackgroundTickers()
    }

    fun setReportsGroupBy(groupBy: AiGroupBy) {
        _state.update { st ->
            st.copy(reports = st.reports.copy(groupBy = groupBy, focusedRowKey = null, nowMs = System.currentTimeMillis()))
        }
    }

    fun setReportsTimeWindow(windowId: String) {
        _state.update { st ->
            st.copy(reports = st.reports.copy(timeWindowId = windowId, nowMs = System.currentTimeMillis()))
        }
    }

    fun openReportsDrilldown(drilldown: AiReportDrilldown) {
        _state.update { st ->
            st.copy(reports = st.reports.copy(drilldown = drilldown, alertsOnly = false, nowMs = System.currentTimeMillis()))
        }
    }

    fun closeReportsDrilldown() {
        _state.update { st ->
            st.copy(reports = st.reports.copy(drilldown = null, alertsOnly = false, nowMs = System.currentTimeMillis()))
        }
    }

    fun setReportsAlertsOnly(alertsOnly: Boolean) {
        _state.update { st ->
            st.copy(reports = st.reports.copy(alertsOnly = alertsOnly))
        }
    }

    fun setReportsFocusedRow(key: String?) {
        _state.update { st ->
            st.copy(reports = st.reports.copy(focusedRowKey = key))
        }
    }

    // ---------- Back Button Hierarchy ----------

    /**
     * Handles Android TV Back button following the exact HTML escape hierarchy.
     * Returns true if consumed, false if system should handle back.
     */
    fun handleBack(): Boolean {
        val st = _state.value
        if (!st.isAuthenticated) return false

        return when (st.activeScreen) {
            VmsScreen.Live -> {
                val l = st.live
                when {
                    l.layoutMenuOpen -> {
                        toggleLiveLayoutMenu(false)
                        true
                    }
                    l.soloSlotIdx != null -> {
                        _state.update { cur -> cur.copy(live = cur.live.copy(soloSlotIdx = null, fullscreen = false)) }
                        true
                    }
                    l.fullscreen -> {
                        _state.update { cur -> cur.copy(live = cur.live.copy(fullscreen = false)) }
                        true
                    }
                    !l.panelOpen -> {
                        _state.update { cur -> cur.copy(live = cur.live.copy(panelOpen = true)) }
                        true
                    }
                    l.panelView != LivePanelView.Sources -> {
                        setLivePanelView(LivePanelView.Sources)
                        true
                    }
                    else -> false
                }
            }

            VmsScreen.Playback -> {
                val p = st.playback
                when {
                    p.speedMenuOpen -> {
                        togglePlaybackSpeedMenu(false)
                        true
                    }
                    p.timeDialogOpen -> {
                        closeTimeDialog()
                        true
                    }
                    p.soloTileId != null -> {
                        _state.update { cur -> cur.copy(playback = cur.playback.copy(soloTileId = null)) }
                        true
                    }
                    p.fullscreen -> {
                        _state.update { cur -> cur.copy(playback = cur.playback.copy(fullscreen = false)) }
                        true
                    }
                    !p.panelOpen -> {
                        _state.update { cur -> cur.copy(playback = cur.playback.copy(panelOpen = true)) }
                        true
                    }
                    else -> false
                }
            }

            VmsScreen.Reports -> {
                if (st.reports.drilldown != null) {
                    closeReportsDrilldown()
                    true
                } else {
                    false
                }
            }
        }
    }
}
