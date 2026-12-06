package com.example.vms.ui.live

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors
import com.example.vms.LiveUiState
import com.example.vms.live.AiEventCategory
import com.example.vms.live.CameraFilter
import com.example.vms.live.LiveAiEvent
import com.example.vms.live.LiveEngine
import com.example.vms.live.LivePanelView
import com.example.vms.live.LiveSourceTab
import com.example.vms.live.PtzPreset
import com.example.vms.live.PtzState
import com.example.vms.live.PtzSubTab
import com.example.vms.network.StreamConnectionState
import com.example.vms.ui.common.TvFocusStyle
import com.example.vms.ui.common.VmsEqualizer
import com.example.vms.ui.common.VmsTvInputBox
import com.example.vms.ui.common.tvFocusable
import java.util.Locale

@Composable
fun LiveActionPanel(
    state: LiveUiState,
    onSetPanelView: (LivePanelView) -> Unit,
    onSetSourceTab: (LiveSourceTab) -> Unit,
    onSelectLayout: (String) -> Unit,
    onCameraSearchChange: (String) -> Unit,
    onCameraFilterChange: (CameraFilter) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onClickCamera: (String) -> Unit,
    onToggleSchedule: (String) -> Unit,
    onAiSearchChange: (String) -> Unit,
    onAiCategoryChange: (AiEventCategory) -> Unit,
    onMarkAllAiRead: () -> Unit,
    onClickAiEvent: (LiveAiEvent) -> Unit,
    onSetPtzSubTab: (PtzSubTab) -> Unit,
    onSelectPtzCamera: (String) -> Unit,
    onPtzPanTilt: (Int, Int) -> Unit,
    onPtzHome: () -> Unit,
    onPtzZoom: (Int) -> Unit,
    onPtzIris: (Int) -> Unit,
    onPtzFocus: (Int) -> Unit,
    onPtzVelocity: (Int) -> Unit,
    onApplyPtzPreset: (PtzPreset) -> Unit,
    onSavePtzPreset: (String) -> Unit,
    onDeletePtzPreset: (String) -> Unit,
    onTogglePtzTour: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(348.dp)
            .fillMaxHeight()
            .focusGroup()
            .background(VmsColors.SurfaceLow)
            .border(width = 1.dp, color = VmsColors.OutlineVariant.copy(alpha = 0.7f)),
    ) {
        when (state.panelView) {
            LivePanelView.Sources -> SourcesView(
                state = state,
                onOpenSchedules = { onSetPanelView(LivePanelView.Schedules) },
                onSetSourceTab = onSetSourceTab,
                onSelectLayout = onSelectLayout,
                onCameraSearchChange = onCameraSearchChange,
                onCameraFilterChange = onCameraFilterChange,
                onToggleFavourite = onToggleFavourite,
                onClickCamera = onClickCamera,
            )

            LivePanelView.Schedules -> SchedulesView(
                state = state,
                onBack = { onSetPanelView(LivePanelView.Sources) },
                onToggleSchedule = onToggleSchedule,
            )

            LivePanelView.Ai -> AiActivityView(
                state = state,
                onBack = { onSetPanelView(LivePanelView.Sources) },
                onAiSearchChange = onAiSearchChange,
                onAiCategoryChange = onAiCategoryChange,
                onMarkAllRead = onMarkAllAiRead,
                onClickEvent = onClickAiEvent,
            )

            LivePanelView.Ptz -> PtzControlView(
                state = state,
                onBack = { onSetPanelView(LivePanelView.Sources) },
                onSetSubTab = onSetPtzSubTab,
                onSelectPtzCamera = onSelectPtzCamera,
                onPanTilt = onPtzPanTilt,
                onHome = onPtzHome,
                onZoom = onPtzZoom,
                onIris = onPtzIris,
                onFocus = onPtzFocus,
                onVelocity = onPtzVelocity,
                onApplyPreset = onApplyPtzPreset,
                onSavePreset = onSavePtzPreset,
                onDeletePreset = onDeletePtzPreset,
                onToggleTour = onTogglePtzTour,
            )
        }
    }
}

@Composable
private fun PanelHeader(
    title: String,
    subtitle: String? = null,
    compact: Boolean = false,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = if (compact) 11.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .tvFocusable(
                            cornerRadius = 10.dp,
                            style = TvFocusStyle.Subtle,
                            tag = "live_panel_back",
                            onClick = onBack,
                        )
                        .clip(RoundedCornerShape(10.dp))
                        .background(VmsColors.SurfaceContainer)
                        .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Live Sources",
                        tint = VmsColors.OnSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column {
                Text(
                    text = title,
                    color = VmsColors.OnSurface,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = VmsColors.OnSurfaceVariant,
                        fontFamily = SansFontFamily,
                        fontSize = 12.sp,
                    )
                }
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
private fun ColumnScope.SourcesView(
    state: LiveUiState,
    onOpenSchedules: () -> Unit,
    onSetSourceTab: (LiveSourceTab) -> Unit,
    onSelectLayout: (String) -> Unit,
    onCameraSearchChange: (String) -> Unit,
    onCameraFilterChange: (CameraFilter) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onClickCamera: (String) -> Unit,
) {
    PanelHeader(
        title = "Live Sources",
        trailing = {
            Row(
                modifier = Modifier
                    .tvFocusable(
                        cornerRadius = 999.dp,
                        style = TvFocusStyle.Subtle,
                        tag = "live_open_schedule",
                        onClick = onOpenSchedules,
                    )
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (state.activeScheduleId != null) {
                            VmsColors.PrimaryContainer
                        } else {
                            VmsColors.SurfaceContainer
                        },
                    )
                    .border(
                        1.dp,
                        if (state.activeScheduleId != null) VmsColors.Primary else VmsColors.OutlineVariant,
                        RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = if (state.activeScheduleId != null) VmsColors.PrimaryBright else VmsColors.OnSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Schedule",
                    color = if (state.activeScheduleId != null) VmsColors.OnPrimaryContainer else VmsColors.OnSurface,
                    fontFamily = SansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                )
            }
        },
    )

    // Segmented Layouts / Cameras Tabs
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(VmsColors.SurfaceLowest)
            .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SegmentedTabButton(
            label = "Layouts",
            selected = state.sourceTab == LiveSourceTab.Layouts,
            tag = "live_tab_layouts",
            onClick = { onSetSourceTab(LiveSourceTab.Layouts) },
            modifier = Modifier.weight(1f),
        )
        SegmentedTabButton(
            label = "Cameras",
            selected = state.sourceTab == LiveSourceTab.Cameras,
            tag = "live_tab_cameras",
            onClick = { onSetSourceTab(LiveSourceTab.Cameras) },
            modifier = Modifier.weight(1f),
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    if (state.sourceTab == LiveSourceTab.Layouts) {
        val sortedLayouts = remember(state.layouts) {
            state.layouts.sortedByDescending { it.pinned }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(sortedLayouts, key = { it.id }) { layout ->
                val isActive = state.activeLayoutId == layout.id
                val formation = LiveEngine.getFormation(layout.formationId)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(
                            cornerRadius = 14.dp,
                            style = TvFocusStyle.Subtle,
                            tag = "live_layout_${layout.id}",
                            onClick = { onSelectLayout(layout.id) },
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isActive) VmsColors.PrimaryContainer.copy(alpha = 0.52f)
                            else VmsColors.SurfaceContainer,
                        )
                        .border(
                            1.dp,
                            if (isActive) VmsColors.Primary.copy(alpha = 0.65f) else VmsColors.OutlineVariant,
                            RoundedCornerShape(14.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = layout.name,
                            color = VmsColors.OnSurface,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${formation.label} · ${layout.cameraIds.size} cams",
                                color = VmsColors.OnSurfaceVariant,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                            )
                            if (layout.isRealLive) {
                                Text(
                                    text = "Live feeds",
                                    color = VmsColors.Emerald400,
                                    fontFamily = SansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                )
                            } else if (layout.pinned) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = VmsColors.OnSurfaceVariant,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Text(
                                        text = "Pinned",
                                        color = VmsColors.OnSurfaceVariant,
                                        fontFamily = SansFontFamily,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                    }
                    if (isActive) {
                        VmsEqualizer(color = VmsColors.PrimaryBright, height = 14.dp)
                    }
                }
            }
        }
    } else {
        // Cameras list
        if (state.pendingAssignSlotIdx != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(VmsColors.PrimaryContainer.copy(alpha = 0.55f))
                    .border(1.dp, VmsColors.Primary.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Text(
                    text = "Assigning to Slot ${state.pendingAssignSlotIdx + 1} · Pick a camera",
                    color = VmsColors.OnPrimaryContainer,
                    fontFamily = SansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        val filteredCameras = state.cameras

        val activeIds = remember(state.slots) { state.slots.filterNotNull().toSet() }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            items(filteredCameras, key = { it.id }) { cam ->
                val onWall = cam.id in activeIds
                val streamState = state.liveStreamStates[cam.id]
                val isConnecting = cam.isLiveStream && streamState == StreamConnectionState.CONNECTING
                val isEffectivelyOnline = if (cam.isLiveStream) {
                    when (streamState) {
                        StreamConnectionState.LIVE_RTSP,
                        StreamConnectionState.LIVE_HLS,
                        StreamConnectionState.LIVE_MP4 -> true
                        StreamConnectionState.OFFLINE,
                        StreamConnectionState.CONNECTING -> false
                        null -> cam.online
                    }
                } else {
                    cam.online
                }
                val dotColor = when {
                    isEffectivelyOnline -> VmsColors.Emerald400
                    isConnecting -> VmsColors.Warning
                    onWall -> VmsColors.Primary
                    else -> VmsColors.Outline
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(
                            cornerRadius = 13.dp,
                            style = TvFocusStyle.Subtle,
                            tag = "live_cam_item_${cam.id}",
                            onClick = { onClickCamera(cam.id) },
                        )
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (onWall) VmsColors.SurfaceHigh else VmsColors.SurfaceContainer)
                        .border(
                            1.dp,
                            if (onWall) VmsColors.Primary.copy(alpha = 0.45f) else VmsColors.OutlineVariant,
                            RoundedCornerShape(13.dp),
                        )
                        .padding(horizontal = 11.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cam.name,
                            color = VmsColors.OnSurface,
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = cam.zone,
                            color = VmsColors.OnSurfaceVariant,
                            fontFamily = SansFontFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (cam.ptz) {
                        MiniBadge(text = "PTZ", bg = VmsColors.Sky500.copy(alpha = 0.2f), fg = VmsColors.Sky300)
                    }
                    if (cam.isLiveStream) {
                        val (protoLabel, protoBg, protoFg) = when {
                            streamState == StreamConnectionState.LIVE_HLS -> Triple(
                                "HLS",
                                VmsColors.Sky500.copy(alpha = 0.2f),
                                VmsColors.Sky300,
                            )
                            streamState == StreamConnectionState.LIVE_MP4 -> Triple(
                                "MP4",
                                VmsColors.Sky500.copy(alpha = 0.2f),
                                VmsColors.Sky300,
                            )
                            isEffectivelyOnline -> Triple(
                                "RTSP",
                                VmsColors.Emerald500.copy(alpha = 0.18f),
                                VmsColors.Emerald300,
                            )
                            isConnecting -> Triple(
                                "CONN",
                                Color(0x33F5A623),
                                Color(0xFFFDE68A),
                            )
                            else -> Triple(
                                "OFF",
                                VmsColors.SurfaceHighest,
                                VmsColors.OnSurfaceVariant,
                            )
                        }
                        MiniBadge(text = protoLabel, bg = protoBg, fg = protoFg)
                    }
                    val (wallLabel, wallBg, wallFg) = when {
                        !onWall -> Triple("+ ADD", VmsColors.SurfaceHighest, VmsColors.OnSurface)
                        isEffectivelyOnline -> Triple(
                            "LIVE",
                            VmsColors.Emerald500.copy(alpha = 0.2f),
                            VmsColors.Emerald300,
                        )
                        isConnecting -> Triple(
                            "CONN",
                            Color(0x33F5A623),
                            Color(0xFFFDE68A),
                        )
                        else -> Triple(
                            "OFFLINE",
                            Color(0x3DEF3A47),
                            VmsColors.OnPrimaryContainer,
                        )
                    }
                    MiniBadge(text = wallLabel, bg = wallBg, fg = wallFg)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .tvFocusable(
                                cornerRadius = 8.dp,
                                style = TvFocusStyle.Subtle,
                                tag = "live_cam_fav_${cam.id}",
                                onClick = { onToggleFavourite(cam.id) },
                            )
                            .clip(RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (cam.favourite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Toggle favourite",
                            tint = if (cam.favourite) VmsColors.Warning else VmsColors.OnSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.SchedulesView(
    state: LiveUiState,
    onBack: () -> Unit,
    onToggleSchedule: (String) -> Unit,
) {
    PanelHeader(
        title = "Schedule",
        subtitle = "Automated layout rotation",
        onBack = onBack,
    )
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(state.schedules, key = { it.id }) { sch ->
            val running = state.activeScheduleId == sch.id
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(VmsColors.SurfaceContainer)
                    .border(
                        1.dp,
                        if (running) VmsColors.Primary else VmsColors.OutlineVariant,
                        RoundedCornerShape(16.dp),
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = sch.name,
                        color = VmsColors.OnSurface,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        modifier = Modifier
                            .tvFocusable(
                                cornerRadius = 99.dp,
                                style = TvFocusStyle.Subtle,
                                tag = "live_schedule_toggle_${sch.id}",
                                onClick = { onToggleSchedule(sch.id) },
                            )
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (running) VmsColors.Primary else VmsColors.SurfaceHigh)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = if (running) "Stop schedule" else "Run schedule",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (running) "Stop" else "Run",
                            color = Color.White,
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    sch.steps.forEachIndexed { idx, step ->
                        val layoutName = state.layouts.firstOrNull { it.id == step.layoutId }?.name ?: step.layoutId
                        val isStepActive = running && state.activeScheduleStepIdx == idx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (isStepActive) VmsColors.PrimaryContainer.copy(alpha = 0.55f)
                                    else VmsColors.SurfaceLowest,
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${idx + 1}. $layoutName",
                                color = if (isStepActive) VmsColors.OnPrimaryContainer else VmsColors.OnSurface,
                                fontFamily = SansFontFamily,
                                fontWeight = if (isStepActive) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${step.durationSec}s",
                                color = VmsColors.OnSurfaceVariant,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.AiActivityView(
    state: LiveUiState,
    onBack: () -> Unit,
    onAiSearchChange: (String) -> Unit,
    onAiCategoryChange: (AiEventCategory) -> Unit,
    onMarkAllRead: () -> Unit,
    onClickEvent: (LiveAiEvent) -> Unit,
) {
    PanelHeader(
        title = "AI Activity",
        subtitle = "Real-time analytics alerts",
        onBack = onBack,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VmsTvInputBox(
            value = state.aiSearch,
            onValueChange = onAiSearchChange,
            placeholder = "Search AI events…",
            tag = "live_ai_search",
            height = 40.dp,
            cornerRadius = 11.dp,
            leading = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = VmsColors.OnSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AiEventCategory.entries.forEach { cat ->
                val selected = state.aiCategory == cat
                Box(
                    modifier = Modifier
                        .tvFocusable(
                            cornerRadius = 99.dp,
                            style = TvFocusStyle.Subtle,
                            tag = "live_ai_cat_${cat.key}",
                            onClick = { onAiCategoryChange(cat) },
                        )
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (selected) VmsColors.Primary else VmsColors.SurfaceContainer)
                        .border(
                            1.dp,
                            if (selected) VmsColors.PrimaryBright else VmsColors.OutlineVariant,
                            RoundedCornerShape(99.dp),
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = cat.label,
                        color = if (selected) Color.White else VmsColors.OnSurfaceVariant,
                        fontFamily = SansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                    )
                }
            }
        }

        val filtered = remember(state.aiEvents, state.aiSearch, state.aiCategory) {
            val q = state.aiSearch.trim().lowercase(Locale.US)
            state.aiEvents.filter { ev ->
                val catOk = state.aiCategory == AiEventCategory.All || ev.category == state.aiCategory
                val qOk = q.isEmpty() ||
                    ev.title.lowercase(Locale.US).contains(q) ||
                    ev.detail.lowercase(Locale.US).contains(q) ||
                    ev.cameraName.lowercase(Locale.US).contains(q)
                catOk && qOk
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${filtered.size} events",
                color = VmsColors.OnSurfaceVariant,
                fontFamily = MonoFontFamily,
                fontSize = 11.sp,
            )
            Box(
                modifier = Modifier
                    .tvFocusable(
                        cornerRadius = 8.dp,
                        style = TvFocusStyle.Subtle,
                        tag = "live_ai_mark_read",
                        onClick = onMarkAllRead,
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Mark all read",
                    color = VmsColors.PrimaryBright,
                    fontFamily = SansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtered, key = { it.id }) { ev ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(
                            cornerRadius = 13.dp,
                            style = TvFocusStyle.Subtle,
                            tag = "live_ai_event_${ev.id}",
                            onClick = { onClickEvent(ev) },
                        )
                        .clip(RoundedCornerShape(13.dp))
                        .background(VmsColors.SurfaceContainer)
                        .border(
                            1.dp,
                            if (!ev.read) VmsColors.Primary.copy(alpha = 0.45f) else VmsColors.OutlineVariant,
                            RoundedCornerShape(13.dp),
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (!ev.read) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(VmsColors.PrimaryBright),
                                )
                            }
                            Text(
                                text = ev.title,
                                color = VmsColors.OnSurface,
                                fontFamily = SansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${ev.confidence}%",
                            color = VmsColors.Emerald400,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                        )
                    }
                    Text(
                        text = ev.detail,
                        color = VmsColors.OnSurfaceVariant,
                        fontFamily = SansFontFamily,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = ev.cameraName,
                            color = VmsColors.OnSurface.copy(alpha = 0.8f),
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                        )
                        Text(
                            text = ev.timestamp,
                            color = VmsColors.OnSurfaceVariant,
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PtzControlView(
    state: LiveUiState,
    onBack: () -> Unit,
    onSetSubTab: (PtzSubTab) -> Unit,
    onSelectPtzCamera: (String) -> Unit,
    onPanTilt: (Int, Int) -> Unit,
    onHome: () -> Unit,
    onZoom: (Int) -> Unit,
    onIris: (Int) -> Unit,
    onFocus: (Int) -> Unit,
    onVelocity: (Int) -> Unit,
    onApplyPreset: (PtzPreset) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onToggleTour: (String) -> Unit,
) {
    val ptzCameras = remember(state.cameras) { state.cameras.filter { it.ptz } }
    val ptzState = state.ptzStates[state.ptzCameraId] ?: PtzState()
    var newPresetName by remember { mutableStateOf("") }

    PanelHeader(
        title = "PTZ Control",
        subtitle = "Pan · Tilt · Zoom optics",
        compact = true,
        onBack = onBack,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Compact 2-column Target PTZ Camera selector so all optical controls fit cleanly at 1080p
        Text(
            text = "TARGET PTZ CAMERA",
            color = VmsColors.OnSurfaceVariant,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
        )
        val ptzRows = remember(ptzCameras) { ptzCameras.chunked(2) }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            ptzRows.forEach { rowCams ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowCams.forEach { cam ->
                        val selected = cam.id == state.ptzCameraId
                        val ss = state.liveStreamStates[cam.id]
                        val camOnline = if (cam.isLiveStream) {
                            when (ss) {
                                StreamConnectionState.LIVE_RTSP,
                                StreamConnectionState.LIVE_HLS,
                                StreamConnectionState.LIVE_MP4 -> true
                                StreamConnectionState.OFFLINE,
                                StreamConnectionState.CONNECTING -> false
                                null -> cam.online
                            }
                        } else {
                            cam.online
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusable(
                                    cornerRadius = 10.dp,
                                    style = TvFocusStyle.Subtle,
                                    tag = "live_ptz_cam_${cam.id}",
                                    onClick = { onSelectPtzCamera(cam.id) },
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) VmsColors.Sky500.copy(alpha = 0.2f) else VmsColors.SurfaceContainer)
                                .border(
                                    1.dp,
                                    if (selected) VmsColors.Sky400 else VmsColors.OutlineVariant,
                                    RoundedCornerShape(10.dp),
                                )
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (camOnline) VmsColors.Emerald400 else VmsColors.Outline),
                            )
                            Text(
                                text = cam.name,
                                color = if (selected) VmsColors.Sky200 else VmsColors.OnSurface,
                                fontFamily = SansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (rowCams.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Sub-tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VmsColors.SurfaceLowest)
                .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            PtzSubTab.entries.forEach { tab ->
                SegmentedTabButton(
                    label = tab.label,
                    selected = state.ptzSubTab == tab,
                    tag = "live_ptz_tab_${tab.name.lowercase(Locale.US)}",
                    onClick = { onSetSubTab(tab) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        when (state.ptzSubTab) {
            PtzSubTab.Controller -> {
                // Telemetry readout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VmsColors.SurfaceLowest)
                        .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp))
                        .padding(vertical = 7.dp, horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    PtzMetric("PAN", String.format(Locale.US, "%.1f°", ptzState.pan))
                    PtzMetric("TILT", String.format(Locale.US, "%.1f°", ptzState.tilt))
                    PtzMetric("ZOOM", String.format(Locale.US, "%.1f×", ptzState.zoom))
                }

                // 3x3 D-pad
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    PtzPadButton(Icons.Rounded.KeyboardArrowUp, "Tilt Up", "ptz_up") { onPanTilt(0, 1) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PtzPadButton(Icons.Rounded.KeyboardArrowLeft, "Pan Left", "ptz_left") { onPanTilt(-1, 0) }
                        PtzPadButton(Icons.Rounded.Home, "PTZ Home", "ptz_home", highlight = true) { onHome() }
                        PtzPadButton(Icons.Rounded.KeyboardArrowRight, "Pan Right", "ptz_right") { onPanTilt(1, 0) }
                    }
                    PtzPadButton(Icons.Rounded.KeyboardArrowDown, "Tilt Down", "ptz_down") { onPanTilt(0, -1) }
                }

                HorizontalDivider(color = VmsColors.OutlineVariant)

                PtzStepperRow(
                    label = "Zoom",
                    valueText = String.format(Locale.US, "%.1f×", ptzState.zoom),
                    tagPrefix = "ptz_zoom",
                    onMinus = { onZoom(-1) },
                    onPlus = { onZoom(1) },
                )
                PtzStepperRow(
                    label = "Iris",
                    valueText = "${ptzState.iris}%",
                    tagPrefix = "ptz_iris",
                    onMinus = { onIris(-1) },
                    onPlus = { onIris(1) },
                )
                PtzStepperRow(
                    label = "Focus",
                    valueText = "${ptzState.focus}%",
                    tagPrefix = "ptz_focus",
                    onMinus = { onFocus(-1) },
                    onPlus = { onFocus(1) },
                )
                PtzStepperRow(
                    label = "Velocity",
                    valueText = "${ptzState.velocity}/10",
                    tagPrefix = "ptz_velocity",
                    onMinus = { onVelocity((ptzState.velocity - 1).coerceAtLeast(1)) },
                    onPlus = { onVelocity((ptzState.velocity + 1).coerceAtMost(10)) },
                )
            }

            PtzSubTab.Presets -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VmsTvInputBox(
                        value = newPresetName,
                        onValueChange = { newPresetName = it },
                        placeholder = "New preset name…",
                        tag = "ptz_preset_input",
                        height = 42.dp,
                        cornerRadius = 11.dp,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .height(42.dp)
                            .tvFocusable(
                                cornerRadius = 11.dp,
                                style = TvFocusStyle.Subtle,
                                tag = "ptz_preset_save",
                                onClick = {
                                    if (newPresetName.isNotBlank()) {
                                        onSavePreset(newPresetName)
                                        newPresetName = ""
                                    }
                                },
                            )
                            .clip(RoundedCornerShape(11.dp))
                            .background(VmsColors.Primary)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Save",
                            color = Color.White,
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    state.ptzPresets.forEach { preset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusable(
                                    cornerRadius = 12.dp,
                                    style = TvFocusStyle.Subtle,
                                    tag = "ptz_preset_${preset.id}",
                                    onClick = { onApplyPreset(preset) },
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .background(VmsColors.SurfaceContainer)
                                .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.name,
                                    color = VmsColors.OnSurface,
                                    fontFamily = SansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "P %.0f° · T %.0f° · %.1f×",
                                        preset.pan,
                                        preset.tilt,
                                        preset.zoom,
                                    ),
                                    color = VmsColors.OnSurfaceVariant,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .tvFocusable(
                                        cornerRadius = 8.dp,
                                        style = TvFocusStyle.Subtle,
                                        tag = "ptz_preset_del_${preset.id}",
                                        onClick = { onDeletePreset(preset.id) },
                                    )
                                    .clip(RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete preset",
                                    tint = VmsColors.OnSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            PtzSubTab.Tours -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.ptzTours.forEach { tour ->
                        val running = state.activeTourId == tour.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusable(
                                    cornerRadius = 13.dp,
                                    style = TvFocusStyle.Subtle,
                                    tag = "ptz_tour_${tour.id}",
                                    onClick = { onToggleTour(tour.id) },
                                )
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (running) VmsColors.Sky500.copy(alpha = 0.2f)
                                    else VmsColors.SurfaceContainer,
                                )
                                .border(
                                    1.dp,
                                    if (running) VmsColors.Sky400 else VmsColors.OutlineVariant,
                                    RoundedCornerShape(13.dp),
                                )
                                .padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tour.name,
                                    color = VmsColors.OnSurface,
                                    fontFamily = SansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                )
                                Text(
                                    text = "${tour.presetIds.size} stops · ${tour.dwellSec}s dwell",
                                    color = VmsColors.OnSurfaceVariant,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                )
                            }
                            Text(
                                text = if (running) "Stop" else "Start",
                                color = if (running) VmsColors.Sky200 else VmsColors.PrimaryBright,
                                fontFamily = SansFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun PtzMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = VmsColors.OnSurfaceVariant,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
        )
        Text(
            text = value,
            color = VmsColors.OnSurface,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun PtzPadButton(
    icon: ImageVector,
    contentDesc: String,
    tag: String,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .tvFocusable(
                cornerRadius = 12.dp,
                style = TvFocusStyle.Standard,
                tag = tag,
                onClick = onClick,
            )
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlight) VmsColors.Primary else VmsColors.SurfaceContainer)
            .border(
                1.dp,
                if (highlight) VmsColors.PrimaryBright else VmsColors.OutlineVariant,
                RoundedCornerShape(12.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun PtzStepperRow(
    label: String,
    valueText: String,
    tagPrefix: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = VmsColors.OnSurfaceVariant,
            fontFamily = SansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .tvFocusable(
                        cornerRadius = 9.dp,
                        style = TvFocusStyle.Subtle,
                        tag = "${tagPrefix}_minus",
                        onClick = onMinus,
                    )
                    .clip(RoundedCornerShape(9.dp))
                    .background(VmsColors.SurfaceContainer)
                    .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Remove, "$label decrease", tint = VmsColors.OnSurface, modifier = Modifier.size(15.dp))
            }
            Text(
                text = valueText,
                color = VmsColors.OnSurface,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.width(46.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .tvFocusable(
                        cornerRadius = 9.dp,
                        style = TvFocusStyle.Subtle,
                        tag = "${tagPrefix}_plus",
                        onClick = onPlus,
                    )
                    .clip(RoundedCornerShape(9.dp))
                    .background(VmsColors.SurfaceContainer)
                    .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Add, "$label increase", tint = VmsColors.OnSurface, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun SegmentedTabButton(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .tvFocusable(
                cornerRadius = 10.dp,
                style = TvFocusStyle.Subtle,
                tag = tag,
                onClick = onClick,
            )
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) VmsColors.SurfaceHigh else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) VmsColors.OnSurface else VmsColors.OnSurfaceVariant,
            fontFamily = SansFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun MiniBadge(
    text: String,
    bg: Color,
    fg: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            color = fg,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
        )
    }
}
