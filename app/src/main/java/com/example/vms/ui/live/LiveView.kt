package com.example.vms.ui.live

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ControlCamera
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuOpen
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors
import com.example.vms.LiveUiState
import com.example.vms.VmsViewModel
import com.example.vms.live.LiveEngine
import com.example.vms.live.LiveData
import com.example.vms.live.LiveFormation
import com.example.vms.live.LivePanelView
import com.example.vms.live.StreamQuality
import com.example.vms.ui.common.TvFocusStyle
import com.example.vms.ui.common.VmsToastPill
import com.example.vms.ui.common.tvFocusable
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

@Composable
fun LiveView(
    state: LiveUiState,
    vm: VmsViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val liveView = LocalView.current
    DisposableEffect(liveView) {
        val previousKeepScreenOn = liveView.keepScreenOn
        liveView.keepScreenOn = true
        onDispose { liveView.keepScreenOn = previousKeepScreenOn }
    }
    val formation = remember(state.formationId) { LiveEngine.getFormation(state.formationId) }
    val supportsWebRtcGrid = state.activeLayoutId == LiveData.DIDE_NEGAR_MAIN_LAYOUT_ID &&
        formation.id == LiveData.DIDE_NEGAR_MAIN_FORMATION_ID
    val unreadAiCount = remember(state.aiEvents) { state.aiEvents.count { !it.read } }
    val camerasById = remember(state.cameras) { state.cameras.associateBy { it.id } }
    val liveSlotIndices = remember(state.slots, camerasById) {
        state.slots.indices.filter { index -> camerasById[state.slots[index]]?.isLiveStream == true }
    }
    val hardwareSlot = remember(liveSlotIndices, state.slots, camerasById) {
        // This TV can reclaim an existing codec when a second hardware decoder starts.
        liveSlotIndices.firstOrNull { camerasById[state.slots[it]]?.subStreamId == null }
            ?: liveSlotIndices.firstOrNull()
    }

    // Runtime Online Status Sync (M-DIS Section 3.2): poll /api/streams on entry and every 15s
    LaunchedEffect(Unit) {
        while (true) {
            vm.syncZagrosStreamsStatus(context)
            delay(15_000L)
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(VmsColors.SurfaceDim),
    ) {
        // Collapsible Left Action Panel
        if (state.panelOpen && !state.fullscreen && state.soloSlotIdx == null) {
            LiveActionPanel(
                state = state,
                onSetPanelView = vm::setLivePanelView,
                onSetSourceTab = vm::setLiveSourceTab,
                onSelectLayout = { vm.selectLiveLayout(it) },
                onCameraSearchChange = vm::updateLiveCameraSearch,
                onCameraFilterChange = vm::setLiveCameraFilter,
                onToggleFavourite = vm::toggleCameraFavourite,
                onClickCamera = vm::assignOrFocusLiveCamera,
                onToggleSchedule = vm::toggleSchedule,
                onAiSearchChange = vm::updateLiveAiSearch,
                onAiCategoryChange = vm::setLiveAiCategory,
                onMarkAllAiRead = vm::markAllLiveAiRead,
                onClickAiEvent = vm::clickLiveAiEvent,
                onSetPtzSubTab = vm::setPtzSubTab,
                onSelectPtzCamera = vm::selectPtzCamera,
                onPtzPanTilt = vm::nudgePtzPanTilt,
                onPtzHome = vm::resetPtzHome,
                onPtzZoom = vm::nudgePtzZoom,
                onPtzIris = vm::nudgePtzIris,
                onPtzFocus = vm::nudgePtzFocus,
                onPtzVelocity = vm::setPtzVelocity,
                onApplyPtzPreset = vm::applyPtzPreset,
                onSavePtzPreset = vm::savePtzPreset,
                onDeletePtzPreset = vm::deletePtzPreset,
                onTogglePtzTour = vm::togglePtzTour,
            )
        }

        // Main Video Wall Stage
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .focusGroup(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header (hidden in solo mode)
                if (state.soloSlotIdx == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .background(VmsColors.SurfaceLow.copy(alpha = 0.84f))
                            .border(width = 1.dp, color = VmsColors.OutlineVariant.copy(alpha = 0.55f))
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Left: Panel Collapse/Expand Button + Live Clock
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (!state.fullscreen) {
                                HeaderIconButton(
                                    icon = if (state.panelOpen) Icons.Rounded.MenuOpen else Icons.Rounded.Menu,
                                    contentDesc = if (state.panelOpen) "Collapse side panel" else "Open side panel",
                                    tag = "live_toggle_panel",
                                    onClick = vm::toggleLivePanel,
                                )
                            }
                            LiveHeaderClockText(liveClockFlow = vm.liveClock)
                        }

                        // Center: Schedule Stop Pill (when a schedule is running)
                        val runningSchedule = state.schedules.firstOrNull { it.id == state.activeScheduleId }
                        if (runningSchedule != null) {
                            Row(
                                modifier = Modifier
                                    .tvFocusable(
                                        cornerRadius = 999.dp,
                                        style = TvFocusStyle.Standard,
                                        tag = "live_stop_schedule_pill",
                                        onClick = vm::stopSchedule,
                                    )
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(VmsColors.PrimaryContainer)
                                    .border(1.dp, VmsColors.Primary, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop Schedule",
                                    tint = VmsColors.PrimaryBright,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${runningSchedule.name} · Stop Schedule",
                                    color = VmsColors.OnPrimaryContainer,
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                )
                            }
                        }

                        // Right: Stream Quality (SUB/MAIN), AI, PTZ, Snapshot, Fullscreen
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (supportsWebRtcGrid) {
                                Row(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .tvFocusable(
                                            cornerRadius = 12.dp,
                                            style = TvFocusStyle.Subtle,
                                            tag = "live_header_webrtc",
                                            onClick = vm::toggleWebRtcGrid,
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (state.webRtcGridEnabled) VmsColors.PrimaryContainer
                                            else VmsColors.SurfaceContainer,
                                        )
                                        .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (state.webRtcGridEnabled) "WebRTC ON" else "WebRTC OFF",
                                        color = if (state.webRtcGridEnabled) VmsColors.OnPrimaryContainer
                                        else VmsColors.OnSurfaceVariant,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            // Grid Stream Quality Toggle (SUB default for MediaCodec safety; MAIN for Shield/flagship TV)
                            val isMainQuality = state.streamQuality == StreamQuality.Main
                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .tvFocusable(
                                        cornerRadius = 12.dp,
                                        style = TvFocusStyle.Subtle,
                                        tag = "live_header_stream_quality",
                                        onClick = vm::toggleLiveStreamQuality,
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isMainQuality) VmsColors.PrimaryContainer else VmsColors.SurfaceContainer,
                                    )
                                    .border(
                                        1.dp,
                                        if (isMainQuality) VmsColors.Primary else VmsColors.OutlineVariant,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "GRID",
                                    color = VmsColors.OnSurfaceVariant,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                )
                                Text(
                                    text = if (isMainQuality) "MAIN" else "SUB",
                                    color = if (isMainQuality) VmsColors.OnPrimaryContainer else VmsColors.Emerald300,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                )
                            }

                            // AI Button with unread count badge (highlight only when AI panel is actually visible)
                            val aiPanelActive = !state.fullscreen && state.panelOpen && state.panelView == LivePanelView.Ai
                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .tvFocusable(
                                        cornerRadius = 12.dp,
                                        style = TvFocusStyle.Subtle,
                                        tag = "live_header_ai",
                                        onClick = { vm.setLivePanelView(LivePanelView.Ai) },
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (aiPanelActive) {
                                            VmsColors.PrimaryContainer
                                        } else {
                                            VmsColors.SurfaceContainer
                                        },
                                    )
                                    .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "AI Activity",
                                    tint = VmsColors.PrimaryBright,
                                    modifier = Modifier.size(17.dp),
                                )
                                Text(
                                    text = "AI",
                                    color = VmsColors.OnSurface,
                                    fontFamily = SansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                )
                                if (unreadAiCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(VmsColors.Primary)
                                            .padding(horizontal = 6.dp, vertical = 1.dp),
                                    ) {
                                        Text(
                                            text = unreadAiCount.toString(),
                                            color = Color.White,
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                        )
                                    }
                                }
                            }

                            // PTZ Button (highlight only when PTZ panel is actually visible or a tour is running)
                            val ptzActive = (!state.fullscreen && state.panelOpen && state.panelView == LivePanelView.Ptz) ||
                                state.activeTourId != null
                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .tvFocusable(
                                        cornerRadius = 12.dp,
                                        style = TvFocusStyle.Subtle,
                                        tag = "live_header_ptz",
                                        onClick = { vm.setLivePanelView(LivePanelView.Ptz) },
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (ptzActive) VmsColors.Sky500.copy(alpha = 0.22f)
                                        else VmsColors.SurfaceContainer,
                                    )
                                    .border(
                                        1.dp,
                                        if (state.activeTourId != null) VmsColors.Sky400 else VmsColors.OutlineVariant,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ControlCamera,
                                    contentDescription = "PTZ Control",
                                    tint = if (ptzActive) VmsColors.Sky300 else VmsColors.OnSurfaceVariant,
                                    modifier = Modifier.size(17.dp),
                                )
                                Text(
                                    text = "PTZ",
                                    color = if (ptzActive) VmsColors.Sky200 else VmsColors.OnSurface,
                                    fontFamily = SansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                )
                            }

                            // Snapshot
                            HeaderIconButton(
                                icon = Icons.Rounded.CameraAlt,
                                contentDesc = "Capture snapshot",
                                tag = "live_header_snapshot",
                                onClick = vm::triggerLiveSnapshot,
                            )

                            // Fullscreen
                            HeaderIconButton(
                                icon = if (state.fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDesc = if (state.fullscreen) "Exit fullscreen" else "Enter fullscreen",
                                tag = "live_header_fullscreen",
                                onClick = vm::toggleLiveFullscreen,
                            )
                        }
                    }
                }

                // Video Wall Grid (8dp padding & 8dp gap per M-DIS 6.2) or Solo Fullscreen Camera (0dp padding, auto-upgrades to Main & disposes other 5 players)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(if (state.soloSlotIdx != null) 0.dp else 8.dp),
                ) {
                    val soloIdx = state.soloSlotIdx
                    if (soloIdx != null) {
                        val camId = state.slots.getOrNull(soloIdx)
                        val cam = camId?.let { camerasById[it] }
                        LiveTile(
                            slotIdx = soloIdx,
                            camera = cam,
                            showDetails = state.showDetails,
                            isSolo = true,
                            isPinged = state.pingSlotIdx == soloIdx,
                            snapshotFlash = state.snapshotFlash,
                            streamQuality = state.streamQuality,
                            liveClockFlow = vm.liveClock,
                            liveSoloDateTimeFlow = vm.liveSoloDateTime,
                            bandwidthTickFlow = vm.bandwidthTick,
                            ptzState = cam?.id?.let { state.ptzStates[it] },
                            soloAudioEnabled = state.soloAudioEnabled,
                            soloFitMode = state.soloFitMode,
                            onStreamStateChange = vm::reportLiveStreamState,
                            onToggleSoloAudio = vm::toggleSoloAudio,
                            onToggleSoloFitMode = vm::toggleSoloFitMode,
                            onClickSlot = { vm.toggleLiveSolo(soloIdx) },
                            onRemoveSlot = { vm.removeLiveSlot(soloIdx) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        LiveFormationGrid(
                            formation = formation,
                            gap = 8.dp,
                            modifier = Modifier.fillMaxSize(),
                        ) { cellIdx ->
                            val camId = state.slots.getOrNull(cellIdx)
                            val cam = camId?.let { camerasById[it] }
                            LiveTile(
                                slotIdx = cellIdx,
                                camera = cam,
                                showDetails = state.showDetails,
                                isSolo = false,
                                useWebRtc = supportsWebRtcGrid && state.webRtcGridEnabled,
                                preferSoftwareDecoder = Build.HARDWARE == "m7332" && cellIdx != hardwareSlot,
                                startDelayMs = (liveSlotIndices.indexOf(cellIdx).coerceAtLeast(0) * 300L)
                                    .coerceAtMost(1_500L),
                                isPinged = state.pingSlotIdx == cellIdx,
                                snapshotFlash = state.snapshotFlash,
                                streamQuality = state.streamQuality,
                                liveClockFlow = vm.liveClock,
                                liveSoloDateTimeFlow = vm.liveSoloDateTime,
                                bandwidthTickFlow = vm.bandwidthTick,
                                ptzState = cam?.id?.let { state.ptzStates[it] },
                                soloAudioEnabled = false,
                                soloFitMode = false,
                                onStreamStateChange = vm::reportLiveStreamState,
                                onToggleSoloAudio = {},
                                onToggleSoloFitMode = {},
                                onClickSlot = {
                                    if (cam == null) vm.clickEmptyLiveSlot(cellIdx)
                                    else vm.toggleLiveSolo(cellIdx)
                                },
                                onRemoveSlot = { vm.removeLiveSlot(cellIdx) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            // Toast Pill
            if (state.toast != null) {
                VmsToastPill(
                    message = state.toast,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 22.dp)
                        .zIndex(45f),
                )
            }
        }
    }
}

/**
 * Exact CSS-Grid-equivalent custom Compose Layout supporting arbitrary colStart/colSpan/rowStart/rowSpan
 * for all 9 VMS formations (1x1, 1x2, 2x2, 1+2, 1+3, 2x3, 1+5, 3x3, 4x4).
 */
@Composable
private fun LiveFormationGrid(
    formation: LiveFormation,
    gap: Dp,
    modifier: Modifier = Modifier,
    cellContent: @Composable (Int) -> Unit,
) {
    Layout(
        content = {
            formation.cells.indices.forEach { idx ->
                cellContent(idx)
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val totalW = constraints.maxWidth
        val totalH = constraints.maxHeight
        val cols = formation.cols.coerceAtLeast(1)
        val rows = formation.rows.coerceAtLeast(1)

        val cellW = (totalW - gapPx * (cols - 1)).toFloat() / cols
        val cellH = (totalH - gapPx * (rows - 1)).toFloat() / rows

        val placeables = measurables.mapIndexed { idx, measurable ->
            val spec = formation.cells[idx]
            val w = (cellW * spec.colSpan + gapPx * (spec.colSpan - 1)).roundToInt().coerceAtLeast(0)
            val h = (cellH * spec.rowSpan + gapPx * (spec.rowSpan - 1)).roundToInt().coerceAtLeast(0)
            measurable.measure(Constraints.fixed(w, h))
        }

        layout(totalW, totalH) {
            placeables.forEachIndexed { idx, placeable ->
                val spec = formation.cells[idx]
                val x = ((spec.colStart - 1) * (cellW + gapPx)).roundToInt()
                val y = ((spec.rowStart - 1) * (cellH + gapPx)).roundToInt()
                placeable.placeRelative(x, y)
            }
        }
    }
}

@Composable
private fun LiveHeaderClockText(liveClockFlow: StateFlow<String>) {
    val clockText by liveClockFlow.collectAsStateWithLifecycle()
    Text(
        text = clockText,
        color = VmsColors.OnSurfaceVariant,
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
    )
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    contentDesc: String,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .tvFocusable(
                cornerRadius = 12.dp,
                style = TvFocusStyle.Subtle,
                tag = tag,
                onClick = onClick,
            )
            .clip(RoundedCornerShape(12.dp))
            .background(VmsColors.SurfaceContainer)
            .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = VmsColors.OnSurface,
            modifier = Modifier.size(19.dp),
        )
    }
}
