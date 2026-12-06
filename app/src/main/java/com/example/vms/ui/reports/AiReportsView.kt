package com.example.vms.ui.reports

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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors
import com.example.vms.ReportsUiState
import com.example.vms.VmsViewModel
import com.example.vms.reports.AiGroupBy
import com.example.vms.reports.AiOverviewRow
import com.example.vms.reports.AiReportDrilldown
import com.example.vms.reports.AiReportEvent
import com.example.vms.reports.AiReportsEngine
import com.example.vms.ui.common.TvFocusStyle
import com.example.vms.ui.common.tvFocusable
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AiReportsView(
    state: ReportsUiState,
    vm: VmsViewModel,
    modifier: Modifier = Modifier,
) {
    val window = remember(state.timeWindowId) {
        AiReportsEngine.TIME_WINDOWS.firstOrNull { it.id == state.timeWindowId }
            ?: AiReportsEngine.TIME_WINDOWS[1]
    }
    val cutoff = state.nowMs - window.minutes * 60_000L
    val windowEvents = remember(state.events, cutoff) {
        state.events.filter { it.ts >= cutoff }
    }

    var shouldRestoreOverviewFocus by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .focusGroup()
            .background(VmsColors.SurfaceDim),
    ) {
        val dd = state.drilldown
        if (dd == null) {
            OverviewScreen(
                state = state,
                windowEvents = windowEvents,
                windowLabel = window.windowLabel,
                restoreFocusOnEnter = shouldRestoreOverviewFocus,
                onFocusRestored = { shouldRestoreOverviewFocus = false },
                onEnterDrilldown = { target ->
                    shouldRestoreOverviewFocus = true
                    vm.openReportsDrilldown(target)
                },
                vm = vm,
            )
        } else {
            DrilldownScreen(
                state = state,
                drilldown = dd,
                windowEvents = windowEvents,
                windowLabel = window.windowLabel,
                vm = vm,
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ColumnScope.OverviewScreen(
    state: ReportsUiState,
    windowEvents: List<AiReportEvent>,
    windowLabel: String,
    restoreFocusOnEnter: Boolean,
    onFocusRestored: () -> Unit,
    onEnterDrilldown: (AiReportDrilldown) -> Unit,
    vm: VmsViewModel,
) {
    val rows = remember(windowEvents, state.groupBy) {
        AiReportsEngine.buildOverviewRows(windowEvents, state.groupBy)
    }
    val maxCount = remember(rows) { rows.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1 }

    val totalDetections = windowEvents.size
    val highCritical = remember(windowEvents) { windowEvents.count { it.sev >= 3 } }
    val avgConf = remember(windowEvents) {
        if (windowEvents.isEmpty()) 0
        else (windowEvents.sumOf { it.conf }.toDouble() / windowEvents.size).roundToInt()
    }
    val objectsCounted = remember(windowEvents) {
        windowEvents.filter { it.engineId == "count" }.sumOf { it.count }
    }

    val firstRowRequester = remember { FocusRequester() }
    val restoredRowRequester = remember { FocusRequester() }
    val livePillRequester = remember { FocusRequester() }
    val downTarget = if (rows.isNotEmpty()) firstRowRequester else FocusRequester.Default
    val restoreTargetKey = remember(restoreFocusOnEnter) { state.focusedRowKey }
    val hasRestoredRow = restoreTargetKey != null && rows.any { it.key == restoreTargetKey }

    LaunchedEffect(restoreFocusOnEnter) {
        if (restoreFocusOnEnter) {
            kotlinx.coroutines.delay(40)
            val target = when {
                hasRestoredRow -> restoredRowRequester
                rows.isNotEmpty() -> firstRowRequester
                else -> livePillRequester
            }
            runCatching { target.requestFocus() }
            onFocusRestored()
        }
    }

    // Header (68dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .background(VmsColors.SurfaceLow.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "AI Reports",
                color = VmsColors.OnSurface,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
            )
            LiveStatusPill(
                isLive = state.isLive,
                onClick = vm::toggleReportsLive,
                modifier = Modifier
                    .focusRequester(livePillRequester)
                    .focusProperties { down = downTarget },
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // By Engine / By Camera segmented control
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(VmsColors.SurfaceLowest)
                    .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                AiGroupBy.entries.forEach { gb ->
                    val selected = state.groupBy == gb
                    Box(
                        modifier = Modifier
                            .focusProperties { down = downTarget }
                            .tvFocusable(
                                cornerRadius = 9.dp,
                                style = TvFocusStyle.Subtle,
                                tag = "reports_group_${gb.name.lowercase(Locale.US)}",
                                onClick = { vm.setReportsGroupBy(gb) },
                            )
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) VmsColors.SurfaceHigh else Color.Transparent)
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = gb.label,
                            color = if (selected) VmsColors.OnSurface else VmsColors.OnSurfaceVariant,
                            fontFamily = SansFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            // 1H / 24H / 7D selector
            TimeWindowSelector(
                selectedId = state.timeWindowId,
                onSelect = vm::setReportsTimeWindow,
                downTarget = downTarget,
            )
        }
    }

    // 4 KPI Cards
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KpiCard(
            label = "Total Detections",
            value = AiReportsEngine.formatCount(totalDetections),
            sub = "$windowLabel · ${AiReportsEngine.CAMERAS.size} cameras",
            modifier = Modifier.weight(1f),
        )
        KpiCard(
            label = "High & Critical",
            value = AiReportsEngine.formatCount(highCritical),
            sub = if (totalDetections > 0) "${((highCritical * 100.0) / totalDetections).roundToInt()}% alert rate" else "No alerts",
            isAlert = highCritical > 0,
            modifier = Modifier.weight(1f),
        )
        KpiCard(
            label = "Avg Confidence",
            value = if (avgConf > 0) "$avgConf%" else "—",
            sub = "Across ${AiReportsEngine.ENGINES.size} active AI models",
            modifier = Modifier.weight(1f),
        )
        KpiCard(
            label = "Objects Counted",
            value = AiReportsEngine.formatCount(objectsCounted),
            sub = "LineCount 2.1 crossings",
            modifier = Modifier.weight(1f),
        )
    }

    // Main Table Card
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(start = 28.dp, end = 28.dp, top = 2.dp, bottom = 10.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(VmsColors.ReportTableCard)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp)),
    ) {
        // Table Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(Color.White.copy(alpha = 0.02f))
                .border(1.dp, Color.White.copy(alpha = 0.06f))
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TableHeaderCell(if (state.groupBy == AiGroupBy.Engine) "ENGINE" else "CAMERA", Modifier.weight(2.4f))
            TableHeaderCell("DETECTIONS", Modifier.weight(1.6f))
            TableHeaderCell("ALERTS", Modifier.weight(0.9f))
            TableHeaderCell("AVG SCORE", Modifier.weight(0.85f))
            TableHeaderCell(
                if (state.groupBy == AiGroupBy.Engine) "BUSIEST CAMERA" else "PRIMARY ENGINE",
                Modifier.weight(1.6f),
            )
            TableHeaderCell("LAST EVENT", Modifier.weight(1.0f), TextAlign.End)
        }

        // Rows (only keep pinned to top when user is already at top, so browsing is never hijacked)
        val overviewListState = rememberLazyListState()
        LaunchedEffect(state.latestArrivedId) {
            if (state.latestArrivedId != null &&
                overviewListState.firstVisibleItemIndex == 0 &&
                overviewListState.firstVisibleItemScrollOffset == 0
            ) {
                overviewListState.scrollToItem(0)
            }
        }
        LazyColumn(
            state = overviewListState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(rows, key = { _, row -> "${state.groupBy}_${row.key}" }) { index, row ->
                val rowFocusMod = Modifier
                    .then(if (index == 0) Modifier.focusRequester(firstRowRequester) else Modifier)
                    .then(if (row.key == restoreTargetKey) Modifier.focusRequester(restoredRowRequester) else Modifier)
                    .focusProperties {
                        right = FocusRequester.Cancel
                    }
                OverviewTableRow(
                    row = row,
                    maxCount = maxCount,
                    isAlt = index % 2 == 1,
                    isFlashing = state.flashRowKey == row.key,
                    nowMs = state.nowMs,
                    onFocused = { focused -> if (focused) vm.setReportsFocusedRow(row.key) },
                    onClick = {
                        vm.setReportsFocusedRow(row.key)
                        if (state.groupBy == AiGroupBy.Engine) {
                            onEnterDrilldown(AiReportDrilldown.ByEngine(row.key))
                        } else {
                            onEnterDrilldown(AiReportDrilldown.ByCamera(row.key))
                        }
                    },
                    modifier = rowFocusMod,
                )
            }
        }
    }

    // Bottom Ticker Footer (44dp)
    val focusedRow = rows.firstOrNull { it.key == state.focusedRowKey } ?: rows.firstOrNull()
    val latestEv = focusedRow?.latestEvent ?: windowEvents.firstOrNull()
    ReportsFooter(
        tag = if (focusedRow != null) "LATEST · ${focusedRow.title}" else "LATEST EVENT",
        mainText = latestEv?.label ?: "No recent detections",
        metaText = if (latestEv != null) {
            "${latestEv.cameraName} · ${latestEv.conf}% · ${AiReportsEngine.formatAgo(latestEv.ts, state.nowMs)}"
        } else "",
        rightText = "Updated ${AiReportsEngine.formatClock(state.lastUpdatedAt)} · OK to inspect",
    )
}

@Composable
private fun OverviewTableRow(
    row: AiOverviewRow,
    maxCount: Int,
    isAlt: Boolean,
    isFlashing: Boolean,
    nowMs: Long,
    onFocused: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val barFrac = (row.count.toFloat() / maxCount.toFloat()).coerceIn(0.03f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .tvFocusable(
                cornerRadius = 14.dp,
                style = TvFocusStyle.ReportRow,
                tag = "reports_row_${row.key}",
                onFocusedChange = onFocused,
                onClick = onClick,
            )
            .clip(RoundedCornerShape(14.dp))
            .background(if (isAlt) Color.White.copy(alpha = 0.018f) else Color.Transparent),
    ) {
        if (isFlashing) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                VmsColors.Emerald400.copy(alpha = 0.16f),
                                VmsColors.Emerald400.copy(alpha = 0.04f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Engine or Camera Identity
            Row(
                modifier = Modifier.weight(2.4f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (row.engineId != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(row.accentColor.copy(alpha = 0.14f))
                            .border(1.dp, row.accentColor.copy(alpha = 0.34f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AiEngineGlyph(engineId = row.engineId, tint = row.accentColor, size = 18.dp)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (row.cameraOnline == true) VmsColors.Emerald400 else VmsColors.Outline),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.title,
                        color = VmsColors.OnSurface,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = row.subtitle,
                        color = VmsColors.ReportMutedSub,
                        fontFamily = SansFontFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Detections + Proportional Color Bar
            Row(
                modifier = Modifier.weight(1.6f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = AiReportsEngine.formatCount(row.count),
                    color = VmsColors.OnSurface,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.width(42.dp),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.06f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(barFrac)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(99.dp))
                            .background(row.accentColor),
                    )
                }
            }

            // Alerts Pill
            Box(modifier = Modifier.weight(0.9f)) {
                if (row.alerts > 0) {
                    AiStatusPill(
                        text = "${row.alerts} alerts",
                        tone = if (row.alerts >= 8) AiPillTone.Danger else AiPillTone.Warn,
                    )
                } else {
                    AiStatusPill(text = "0", tone = AiPillTone.Neutral)
                }
            }

            // Avg Score
            Text(
                text = if (row.avgConf > 0) "${row.avgConf}%" else "—",
                color = VmsColors.OnSurface,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.weight(0.85f),
            )

            // Context (Busiest Camera / Primary Engine)
            Text(
                text = row.contextLabel,
                color = VmsColors.OnSurfaceVariant,
                fontFamily = SansFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.6f),
            )

            // Last Event + Chevron
            Row(
                modifier = Modifier.weight(1.0f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = AiReportsEngine.formatAgo(row.lastTs, nowMs),
                    color = VmsColors.ReportMutedLabel,
                    fontFamily = MonoFontFamily,
                    fontSize = 12.sp,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Inspect",
                    tint = VmsColors.ReportChevron,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ColumnScope.DrilldownScreen(
    state: ReportsUiState,
    drilldown: AiReportDrilldown,
    windowEvents: List<AiReportEvent>,
    windowLabel: String,
    vm: VmsViewModel,
) {
    val engineDef = (drilldown as? AiReportDrilldown.ByEngine)?.let { AiReportsEngine.ENGINE_BY_ID[it.engineId] }
    val cameraDef = (drilldown as? AiReportDrilldown.ByCamera)?.let { AiReportsEngine.CAMERA_BY_ID[it.cameraId] }

    val scopedEvents = remember(windowEvents, drilldown) {
        when (drilldown) {
            is AiReportDrilldown.ByEngine -> windowEvents.filter { it.engineId == drilldown.engineId }
            is AiReportDrilldown.ByCamera -> windowEvents.filter { it.cameraId == drilldown.cameraId }
        }
    }
    val alertCount = remember(scopedEvents) { scopedEvents.count { it.sev >= 3 } }
    val visibleEvents = remember(scopedEvents, state.alertsOnly) {
        if (state.alertsOnly) scopedEvents.filter { it.sev >= 3 } else scopedEvents
    }
    val avgConf = remember(scopedEvents) {
        if (scopedEvents.isEmpty()) 0
        else (scopedEvents.sumOf { it.conf }.toDouble() / scopedEvents.size).roundToInt()
    }
    val topContext = remember(scopedEvents, drilldown) {
        when (drilldown) {
            is AiReportDrilldown.ByEngine -> AiReportsEngine.topKey(scopedEvents.groupingBy { it.cameraName }.eachCount())
            is AiReportDrilldown.ByCamera -> {
                val topEngId = AiReportsEngine.topKey(scopedEvents.groupingBy { it.engineId }.eachCount())
                AiReportsEngine.ENGINE_BY_ID[topEngId]?.name ?: "—"
            }
        }
    }

    val backButtonRequester = remember { FocusRequester() }
    val firstEventRowRequester = remember { FocusRequester() }
    val downTarget = if (visibleEvents.isNotEmpty()) firstEventRowRequester else FocusRequester.Default

    LaunchedEffect(drilldown) {
        kotlinx.coroutines.delay(40)
        runCatching { backButtonRequester.requestFocus() }
    }

    // Drill-down Header
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .background(VmsColors.SurfaceLow.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .focusRequester(backButtonRequester)
                    .focusProperties { down = downTarget }
                    .tvFocusable(
                        cornerRadius = 11.dp,
                        style = TvFocusStyle.Standard,
                        tag = "reports_drilldown_back",
                        onClick = vm::closeReportsDrilldown,
                    )
                    .clip(RoundedCornerShape(11.dp))
                    .background(VmsColors.SurfaceContainer)
                    .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to AI Reports overview",
                    tint = VmsColors.OnSurface,
                    modifier = Modifier.size(19.dp),
                )
            }

            if (engineDef != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(engineDef.color.copy(alpha = 0.16f))
                        .border(1.dp, engineDef.color.copy(alpha = 0.36f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    AiEngineGlyph(engineDef.id, engineDef.color, 18.dp)
                }
            } else if (cameraDef != null) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (cameraDef.online) VmsColors.Emerald400 else VmsColors.Outline),
                )
            }

            Column {
                Text(
                    text = engineDef?.name ?: cameraDef?.name ?: "Report Details",
                    color = VmsColors.OnSurface,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                )
                Text(
                    text = engineDef?.model ?: cameraDef?.zone ?: "",
                    color = VmsColors.ReportMutedSub,
                    fontFamily = SansFontFamily,
                    fontSize = 12.sp,
                )
            }

            LiveStatusPill(
                isLive = state.isLive,
                onClick = vm::toggleReportsLive,
                modifier = Modifier.focusProperties { down = downTarget },
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // All / Alerts filter
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(VmsColors.SurfaceLowest)
                    .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                FilterChipButton(
                    label = "All",
                    selected = !state.alertsOnly,
                    tag = "reports_filter_all",
                    onClick = { vm.setReportsAlertsOnly(false) },
                    modifier = Modifier.focusProperties { down = downTarget },
                )
                FilterChipButton(
                    label = "Alerts · $alertCount",
                    selected = state.alertsOnly,
                    tag = "reports_filter_alerts",
                    onClick = { vm.setReportsAlertsOnly(true) },
                    modifier = Modifier.focusProperties { down = downTarget },
                )
            }

            TimeWindowSelector(
                selectedId = state.timeWindowId,
                onSelect = vm::setReportsTimeWindow,
                downTarget = downTarget,
            )
        }
    }

    // 4 Specific KPI Cards
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KpiCard(
            label = "Events ($windowLabel)",
            value = AiReportsEngine.formatCount(scopedEvents.size),
            sub = if (state.alertsOnly) "Showing $alertCount alerts" else "Full detection log",
            modifier = Modifier.weight(1f),
        )
        KpiCard(
            label = "High & Critical",
            value = AiReportsEngine.formatCount(alertCount),
            sub = "Severity 3–4 triggers",
            isAlert = alertCount > 0,
            modifier = Modifier.weight(1f),
        )
        KpiCard(
            label = "Avg Confidence",
            value = if (avgConf > 0) "$avgConf%" else "—",
            sub = engineDef?.model ?: "Multi-model average",
            modifier = Modifier.weight(1f),
        )
        KpiCard(
            label = if (drilldown is AiReportDrilldown.ByEngine) "Top Camera" else "Primary Engine",
            value = topContext,
            sub = "Highest event volume",
            isTextValue = true,
            modifier = Modifier.weight(1f),
        )
    }

    // 5-Column Event Feed Table
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(start = 28.dp, end = 28.dp, top = 2.dp, bottom = 10.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(VmsColors.ReportTableCard)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(Color.White.copy(alpha = 0.02f))
                .border(1.dp, Color.White.copy(alpha = 0.06f))
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TableHeaderCell("DETECTION", Modifier.weight(2.4f))
            TableHeaderCell(
                if (drilldown is AiReportDrilldown.ByEngine) "CAMERA" else "ENGINE",
                Modifier.weight(1.6f),
            )
            TableHeaderCell("STATUS / DETAIL", Modifier.weight(1.4f))
            TableHeaderCell("CONFIDENCE", Modifier.weight(1.0f))
            TableHeaderCell("TIME", Modifier.weight(1.0f), TextAlign.End)
        }

        if (visibleEvents.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No matching AI events in this time window.",
                    color = VmsColors.ReportMutedSub,
                    fontFamily = SansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                )
            }
        } else {
            val feedListState = rememberLazyListState()
            val topEventId = visibleEvents.firstOrNull()?.id
            LaunchedEffect(topEventId) {
                if (topEventId != null &&
                    feedListState.firstVisibleItemIndex == 0 &&
                    feedListState.firstVisibleItemScrollOffset == 0
                ) {
                    feedListState.scrollToItem(0)
                }
            }
            LazyColumn(
                state = feedListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(visibleEvents.take(80), key = { _, ev -> ev.id }) { idx, ev ->
                    val eventRowMod = Modifier
                        .then(if (idx == 0) Modifier.focusRequester(firstEventRowRequester) else Modifier)
                        .focusProperties {
                            right = FocusRequester.Cancel
                        }
                    DrilldownEventRow(
                        event = ev,
                        isCameraScope = drilldown is AiReportDrilldown.ByCamera,
                        isAlt = idx % 2 == 1,
                        isFresh = ev.id == state.latestArrivedId,
                        nowMs = state.nowMs,
                        modifier = eventRowMod,
                    )
                }
            }
        }
    }

    val topEv = visibleEvents.firstOrNull()
    ReportsFooter(
        tag = "LIVE STREAM",
        mainText = topEv?.label ?: "Monitoring active feeds",
        metaText = if (topEv != null) "${topEv.cameraName} · ${topEv.conf}%" else "",
        rightText = "Press Back to return to overview",
    )
}

@Composable
private fun DrilldownEventRow(
    event: AiReportEvent,
    isCameraScope: Boolean,
    isAlt: Boolean,
    isFresh: Boolean,
    nowMs: Long,
    modifier: Modifier = Modifier,
) {
    val eng = AiReportsEngine.ENGINE_BY_ID[event.engineId]
    val accent = eng?.color ?: VmsColors.PrimaryBright

    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvFocusable(
                cornerRadius = 14.dp,
                style = TvFocusStyle.ReportRow,
                tag = "reports_event_${event.id}",
                onClick = { },
            )
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    isFresh -> VmsColors.Emerald400.copy(alpha = 0.08f)
                    isAlt -> Color.White.copy(alpha = 0.018f)
                    else -> Color.Transparent
                },
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Column 1: Rich Engine-Specific Detection Cell
        Row(
            modifier = Modifier.weight(2.4f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (event.engineId) {
                "vehicle" -> {
                    event.plate?.let { AiIranPlatePill(it) }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${event.vehicleColor} ${event.vehicleMake}",
                            color = VmsColors.OnSurface,
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (event.registered) (event.subject ?: "Registered") else "Unregistered vehicle",
                            color = VmsColors.ReportMutedSub,
                            fontFamily = SansFontFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }

                "face", "ppe" -> {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f))
                            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = event.initials,
                            color = VmsColors.OnSurface,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event.subject ?: if (event.engineId == "face") "Unknown face" else "Unidentified worker",
                            color = VmsColors.OnSurface,
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = event.label,
                            color = VmsColors.ReportMutedSub,
                            fontFamily = SansFontFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                else -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event.label,
                            color = VmsColors.OnSurface,
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when (event.engineId) {
                                "count" -> "${event.ruleName} · ${event.objClass}"
                                "area" -> "${event.areaName} · ${AiReportsEngine.formatDur(event.dur)}"
                                "fire" -> "Spread: ${event.fireSpread} · ${AiReportsEngine.formatDur(event.dur)}"
                                else -> "Duration ${AiReportsEngine.formatDur(event.dur)}"
                            },
                            color = VmsColors.ReportMutedSub,
                            fontFamily = SansFontFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Column 2: Camera or Engine
        Row(
            modifier = Modifier.weight(1.6f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isCameraScope) {
                AiEngineGlyph(event.engineId, accent, 16.dp)
                Text(
                    text = eng?.name ?: event.engineId,
                    color = VmsColors.OnSurface,
                    fontFamily = SansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Column {
                    Text(
                        text = event.cameraName,
                        color = VmsColors.OnSurface,
                        fontFamily = SansFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = event.zone,
                        color = VmsColors.ReportMutedSub,
                        fontFamily = SansFontFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }

        // Column 3: Status / PPE / Direction / Severity Pill
        Box(modifier = Modifier.weight(1.4f)) {
            when (event.engineId) {
                "ppe" -> AiPpeMeter(missingCount = event.missing.size)
                "count" -> AiStatusPill(
                    text = "${event.dir} · ${event.count}",
                    tone = if (event.dir == "Entering") AiPillTone.Ok else AiPillTone.Neutral,
                )
                "face" -> AiStatusPill(
                    text = event.access.ifEmpty { "Verified" },
                    tone = when (event.access) {
                        "Granted" -> AiPillTone.Ok
                        "Denied" -> AiPillTone.Danger
                        else -> AiPillTone.Warn
                    },
                )
                else -> {
                    val sevText = AiReportsEngine.SEV_LABELS.getOrElse(event.sev) { "Low" }
                    AiStatusPill(
                        text = sevText,
                        tone = when {
                            event.sev >= 4 -> AiPillTone.Danger
                            event.sev == 3 -> AiPillTone.Warn
                            event.sev == 2 -> AiPillTone.Neutral
                            else -> AiPillTone.Ok
                        },
                    )
                }
            }
        }

        // Column 4: Confidence + Mini Bar
        Row(
            modifier = Modifier.weight(1.0f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "${event.conf}%",
                color = VmsColors.OnSurface,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
            )
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((event.conf / 100f).coerceIn(0.05f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(99.dp))
                        .background(accent),
                )
            }
        }

        // Column 5: Time + Ago
        Column(
            modifier = Modifier.weight(1.0f),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = AiReportsEngine.formatClock(event.ts),
                color = VmsColors.OnSurface,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
            )
            Text(
                text = AiReportsEngine.formatAgo(event.ts, nowMs),
                color = VmsColors.ReportMutedSub,
                fontFamily = MonoFontFamily,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun LivePulsingDot(isLive: Boolean) {
    if (!isLive) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(VmsColors.Outline),
        )
        return
    }
    val livePulse = rememberInfiniteTransition(label = "ai_live_dot")
    val dotAlpha by livePulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "ai_dot_alpha",
    )
    Box(
        modifier = Modifier
            .size(7.dp)
            .graphicsLayer { alpha = dotAlpha }
            .clip(CircleShape)
            .background(VmsColors.Emerald400),
    )
}

@Composable
private fun LiveStatusPill(
    isLive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .tvFocusable(
                cornerRadius = 99.dp,
                style = TvFocusStyle.Subtle,
                tag = "reports_toggle_live",
                onClick = onClick,
            )
            .clip(RoundedCornerShape(99.dp))
            .background(if (isLive) Color(0x2610B981) else VmsColors.SurfaceContainer)
            .border(
                1.dp,
                if (isLive) Color(0x5C34D399) else VmsColors.OutlineVariant,
                RoundedCornerShape(99.dp),
            )
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LivePulsingDot(isLive = isLive)
        Text(
            text = if (isLive) "LIVE" else "PAUSED",
            color = if (isLive) VmsColors.Emerald300 else VmsColors.OnSurfaceVariant,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun TimeWindowSelector(
    selectedId: String,
    onSelect: (String) -> Unit,
    downTarget: FocusRequester = FocusRequester.Default,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(VmsColors.SurfaceLowest)
            .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        AiReportsEngine.TIME_WINDOWS.forEach { win ->
            val selected = win.id == selectedId
            Box(
                modifier = Modifier
                    .focusProperties { down = downTarget }
                    .tvFocusable(
                        cornerRadius = 9.dp,
                        style = TvFocusStyle.Subtle,
                        tag = "reports_window_${win.id}",
                        onClick = { onSelect(win.id) },
                    )
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) VmsColors.Primary else Color.Transparent)
                    .padding(horizontal = 11.dp, vertical = 7.dp),
            ) {
                Text(
                    text = win.label,
                    color = if (selected) Color.White else VmsColors.OnSurfaceVariant,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun FilterChipButton(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .tvFocusable(
                cornerRadius = 9.dp,
                style = TvFocusStyle.Subtle,
                tag = tag,
                onClick = onClick,
            )
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) VmsColors.SurfaceHigh else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 7.dp),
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
private fun KpiCard(
    label: String,
    value: String,
    sub: String,
    isAlert: Boolean = false,
    isTextValue: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(VmsColors.ReportKpiCard)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label.uppercase(Locale.US),
            color = VmsColors.ReportMutedLabel,
            fontFamily = SansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 0.7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = if (isAlert) VmsColors.ReportAlertText else VmsColors.OnSurface,
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (isTextValue) 20.sp else 28.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = sub,
            color = VmsColors.ReportMutedSub,
            fontFamily = SansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TableHeaderCell(
    text: String,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        color = VmsColors.ReportMutedLabel,
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        letterSpacing = 0.8.sp,
        textAlign = align,
        modifier = modifier,
    )
}

@Composable
private fun ReportsFooter(
    tag: String,
    mainText: String,
    metaText: String,
    rightText: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(VmsColors.SurfaceLow.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.055f))
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = tag.uppercase(Locale.US),
                color = VmsColors.ReportMutedSub,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
            )
            Text(
                text = mainText,
                color = VmsColors.OnSurface,
                fontFamily = SansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (metaText.isNotEmpty()) {
                Text(
                    text = metaText,
                    color = VmsColors.ReportMutedLabel,
                    fontFamily = MonoFontFamily,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = rightText,
            color = VmsColors.ReportMutedSub,
            fontFamily = MonoFontFamily,
            fontSize = 12.sp,
        )
    }
}
