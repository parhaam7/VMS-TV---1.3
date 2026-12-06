package com.example.vms.ui.playback

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors
import com.example.vms.PlaybackUiState
import com.example.vms.playback.CameraTreeNode
import com.example.vms.playback.PlaybackData
import com.example.vms.playback.PlaybackEngine
import com.example.vms.playback.PlaybackLayoutPreset
import com.example.vms.playback.PlaybackPanelTab
import com.example.vms.ui.common.TvFocusStyle
import com.example.vms.ui.common.VmsEqualizer
import com.example.vms.ui.common.tvFocusable

private data class FlatTreeRow(
    val node: CameraTreeNode,
    val depth: Int,
    val cameraCount: Int,
)

@Composable
fun CameraPanel(
    state: PlaybackUiState,
    onSetTab: (PlaybackPanelTab) -> Unit,
    onOpenTimeDialog: () -> Unit,
    onClearAll: () -> Unit,
    onSelectLayout: (PlaybackLayoutPreset) -> Unit,
    onToggleDir: (String, Boolean?) -> Unit,
    onAddCamera: (CameraTreeNode.CameraNode) -> Unit,
    setTimeFocusRequester: FocusRequester = remember { FocusRequester() },
    stageEntryFocusRequester: FocusRequester = FocusRequester.Default,
    modifier: Modifier = Modifier,
) {
    val needsTime = state.tiles.isNotEmpty() && state.timeRange == null
    val rightTarget = if (state.tiles.isNotEmpty()) stageEntryFocusRequester else FocusRequester.Default

    Column(
        modifier = modifier
            .width(356.dp)
            .fillMaxHeight()
            .focusGroup()
            .background(VmsColors.SurfaceLow)
            .border(1.dp, VmsColors.OutlineVariant.copy(alpha = 0.7f)),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Playback",
                    color = VmsColors.OnSurface,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                )
                Text(
                    text = if (state.panelTab == PlaybackPanelTab.Layouts) {
                        "Layout presets"
                    } else {
                        "Camera directory · ${PlaybackData.TOTAL_CAMERA_COUNT}"
                    },
                    color = VmsColors.OnSurfaceVariant,
                    fontFamily = SansFontFamily,
                    fontSize = 12.sp,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(VmsColors.SurfaceContainer)
                    .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(99.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "${state.tiles.size} / ${PlaybackEngine.MAX_TILES} in view",
                    color = VmsColors.OnSurfaceVariant,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                )
            }
        }

        // Action Row: Set time + Clear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val timeRange = state.timeRange
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .focusRequester(setTimeFocusRequester)
                    .tvFocusable(
                        cornerRadius = 12.dp,
                        style = TvFocusStyle.Subtle,
                        tag = "playback_panel_set_time",
                        onClick = onOpenTimeDialog,
                    )
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (needsTime) VmsColors.Primary
                        else if (timeRange != null) VmsColors.PrimaryContainer.copy(alpha = 0.55f)
                        else VmsColors.SurfaceContainer,
                    ),
            ) {
                SetTimeButtonBorderOverlay(
                    needsTime = needsTime,
                    hasTimeRange = timeRange != null,
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessTime,
                        contentDescription = "Set time",
                        tint = if (needsTime) Color.White else VmsColors.PrimaryBright,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = if (timeRange != null) {
                            "${PlaybackEngine.formatTimeHM(timeRange.from)}–${PlaybackEngine.formatTimeHM(timeRange.to)}"
                        } else {
                            "Set time"
                        },
                        color = if (needsTime) Color.White else VmsColors.OnSurface,
                        fontFamily = if (timeRange != null) MonoFontFamily else SansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }
            }

            if (state.tiles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .height(42.dp)
                        .focusProperties { right = rightTarget }
                        .tvFocusable(
                            cornerRadius = 12.dp,
                            style = TvFocusStyle.Subtle,
                            tag = "playback_panel_clear",
                            onClick = onClearAll,
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(VmsColors.SurfaceContainer)
                        .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Clear cameras",
                        tint = VmsColors.OnSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Clear",
                        color = VmsColors.OnSurface,
                        fontFamily = SansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Segmented Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(VmsColors.SurfaceLowest)
                .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(13.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PanelTabChip(
                label = "Layouts",
                selected = state.panelTab == PlaybackPanelTab.Layouts,
                tag = "playback_tab_layouts",
                onClick = { onSetTab(PlaybackPanelTab.Layouts) },
                modifier = Modifier.weight(1f),
            )
            PanelTabChip(
                label = "Cameras",
                selected = state.panelTab == PlaybackPanelTab.Cameras,
                tag = "playback_tab_cameras",
                onClick = { onSetTab(PlaybackPanelTab.Cameras) },
                modifier = Modifier
                    .weight(1f)
                    .focusProperties { right = rightTarget },
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (state.panelTab == PlaybackPanelTab.Layouts) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                items(PlaybackData.LAYOUT_PRESETS, key = { "pb_layout_${it.index}" }) { preset ->
                    val isActive = state.activeLayoutIdx == preset.index
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusProperties { right = rightTarget }
                            .tvFocusable(
                                cornerRadius = 13.dp,
                                style = TvFocusStyle.Subtle,
                                tag = "playback_layout_${preset.index}",
                                onClick = { onSelectLayout(preset) },
                            )
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                if (isActive) VmsColors.PrimaryContainer.copy(alpha = 0.52f)
                                else VmsColors.SurfaceContainer,
                            )
                            .border(
                                1.dp,
                                if (isActive) VmsColors.Primary.copy(alpha = 0.65f) else VmsColors.OutlineVariant,
                                RoundedCornerShape(13.dp),
                            )
                            .padding(horizontal = 13.dp, vertical = 11.dp),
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${preset.cameraCount} cameras",
                                color = VmsColors.OnSurfaceVariant,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                            )
                        }
                        if (isActive) {
                            if (state.isPlaying && state.timeRange != null) {
                                VmsEqualizer(color = VmsColors.PrimaryBright, height = 14.dp)
                            } else {
                                Text(
                                    text = "Loaded",
                                    color = VmsColors.OnPrimaryContainer,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val flatRows = remember(state.openDirs) {
                buildList {
                    fun walk(nodes: List<CameraTreeNode>, depth: Int) {
                        for (n in nodes) {
                            when (n) {
                                is CameraTreeNode.DirectoryNode -> {
                                    add(FlatTreeRow(n, depth, PlaybackData.countCamerasInNode(n)))
                                    if (state.openDirs[n.id] == true) {
                                        walk(n.children, depth + 1)
                                    }
                                }
                                is CameraTreeNode.CameraNode -> {
                                    add(FlatTreeRow(n, depth, 0))
                                }
                            }
                        }
                    }
                    walk(PlaybackData.CAMERA_TREE, 0)
                }
            }
            val activeIds = remember(state.tiles) { state.tiles.map { it.id }.toSet() }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(
                    items = flatRows,
                    key = { row ->
                        when (val n = row.node) {
                            is CameraTreeNode.DirectoryNode -> n.id
                            is CameraTreeNode.CameraNode -> "cam_${n.id}"
                        }
                    },
                ) { row ->
                    val indent = (row.depth * 14).dp
                    when (val n = row.node) {
                        is CameraTreeNode.DirectoryNode -> {
                            val isOpen = state.openDirs[n.id] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = indent)
                                    .focusProperties {
                                        if (isOpen) right = rightTarget
                                    }
                                    .tvFocusable(
                                        cornerRadius = 10.dp,
                                        style = TvFocusStyle.Subtle,
                                        tag = "playback_dir_${n.id}",
                                        onKeyEvent = { ev ->
                                            if (ev.type == KeyEventType.KeyDown) {
                                                when (ev.key) {
                                                    Key.DirectionRight -> if (!isOpen) {
                                                        onToggleDir(n.id, true)
                                                        true
                                                    } else false
                                                    Key.DirectionLeft -> if (isOpen) {
                                                        onToggleDir(n.id, false)
                                                        true
                                                    } else false
                                                    else -> false
                                                }
                                            } else false
                                        },
                                        onClick = { onToggleDir(n.id, null) },
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (n.isRoot) VmsColors.SurfaceContainer else Color.Transparent)
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (isOpen) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowRight,
                                    contentDescription = if (isOpen) "Collapse folder" else "Expand folder",
                                    tint = VmsColors.OnSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Icon(
                                    imageVector = if (isOpen) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (n.isRoot) VmsColors.PrimaryBright else VmsColors.Warning,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = n.name,
                                    color = VmsColors.OnSurface,
                                    fontFamily = SansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = row.cameraCount.toString(),
                                    color = VmsColors.OnSurfaceVariant,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                )
                            }
                        }

                        is CameraTreeNode.CameraNode -> {
                            val isActive = n.id in activeIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = indent)
                                    .focusProperties { right = rightTarget }
                                    .tvFocusable(
                                        cornerRadius = 10.dp,
                                        style = TvFocusStyle.Subtle,
                                        tag = "playback_cam_${n.id}",
                                        onClick = { onAddCamera(n) },
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isActive) VmsColors.PrimaryContainer.copy(alpha = 0.42f)
                                        else VmsColors.SurfaceContainer.copy(alpha = 0.65f),
                                    )
                                    .border(
                                        1.dp,
                                        if (isActive) VmsColors.Primary.copy(alpha = 0.5f) else Color.Transparent,
                                        RoundedCornerShape(10.dp),
                                    )
                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = if (isActive) VmsColors.PrimaryBright else VmsColors.OnSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = n.name,
                                    color = VmsColors.OnSurface,
                                    fontFamily = SansFontFamily,
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isActive) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Active",
                                            tint = VmsColors.Emerald400,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = "Active",
                                            color = VmsColors.Emerald400,
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Add",
                                        color = VmsColors.OnSurfaceVariant,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetTimeButtonBorderOverlay(
    needsTime: Boolean,
    hasTimeRange: Boolean,
) {
    if (!needsTime) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 1.dp,
                    color = if (hasTimeRange) VmsColors.Primary.copy(alpha = 0.65f) else VmsColors.OutlineVariant,
                    shape = RoundedCornerShape(12.dp),
                ),
        )
        return
    }
    val pulseTransition = rememberInfiniteTransition(label = "time_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_alpha",
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = pulseAlpha }
            .border(
                width = 2.dp,
                color = VmsColors.PrimaryBright,
                shape = RoundedCornerShape(12.dp),
            ),
    )
}

@Composable
private fun PanelTabChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(35.dp)
            .tvFocusable(
                cornerRadius = 9.dp,
                style = TvFocusStyle.Subtle,
                tag = tag,
                onClick = onClick,
            )
            .clip(RoundedCornerShape(9.dp))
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
