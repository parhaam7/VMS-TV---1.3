package com.example.vms.ui.playback

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors
import com.example.vms.playback.PlaybackData
import com.example.vms.playback.PlaybackEngine
import com.example.vms.playback.TimeRange
import com.example.vms.playback.VmsDate
import com.example.vms.playback.VmsTime
import com.example.vms.ui.common.TvFocusStyle
import com.example.vms.ui.common.tvFocusable

@Composable
fun SetTimeDialog(
    initialRange: TimeRange?,
    cameraCount: Int,
    onDismiss: () -> Unit,
    onApply: (VmsDate, VmsTime, VmsTime) -> Unit,
) {
    var selectedDate by remember {
        mutableStateOf(initialRange?.date ?: PlaybackData.DEFAULT_SELECTED_DATE)
    }
    var viewYear by remember { mutableIntStateOf(selectedDate.year) }
    var viewMonth by remember { mutableIntStateOf(selectedDate.month) }
    var fromTime by remember { mutableStateOf(initialRange?.from ?: PlaybackData.DEFAULT_FROM_TIME) }
    var toTime by remember { mutableStateOf(initialRange?.to ?: PlaybackData.DEFAULT_TO_TIME) }
    var errorShakeCount by remember { mutableIntStateOf(0) }

    val durationMin = PlaybackEngine.computeDurationMinutes(fromTime, toTime)
    val isValid = durationMin > 0
    val shakeX = remember { Animatable(0f) }
    val applyFocusRequester = remember { FocusRequester() }
    var dialogHasFocus by remember { mutableStateOf(false) }
    var pendingBackDismiss by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(50)
        runCatching { applyFocusRequester.requestFocus() }
    }

    LaunchedEffect(errorShakeCount) {
        if (errorShakeCount > 0) {
            listOf(-12f, 10f, -7f, 5f, 0f).forEach { target ->
                shakeX.animateTo(target, animationSpec = tween(65))
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        BackHandler(enabled = true) {
            onDismiss()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.76f))
                .pointerInput(Unit) {
                    detectTapGestures { /* Absorb outside taps without becoming D-Pad focusable */ }
                }
                .onPreviewKeyEvent { event ->
                    when (event.key) {
                        Key.Back, Key.Escape -> {
                            when (event.type) {
                                KeyEventType.KeyDown -> {
                                    if (event.nativeKeyEvent.repeatCount == 0) {
                                        pendingBackDismiss = true
                                    }
                                    true
                                }
                                KeyEventType.KeyUp -> {
                                    if (pendingBackDismiss) {
                                        pendingBackDismiss = false
                                        onDismiss()
                                    }
                                    true
                                }
                                else -> true
                            }
                        }
                        Key.DirectionUp,
                        Key.DirectionDown,
                        Key.DirectionLeft,
                        Key.DirectionRight,
                        Key.DirectionCenter,
                        Key.Enter,
                        Key.NumPadEnter -> {
                            if (!dialogHasFocus && event.type == KeyEventType.KeyDown) {
                                runCatching { applyFocusRequester.requestFocus() }
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                }
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 940.dp)
                    .onFocusChanged { dialogHasFocus = it.hasFocus }
                    .focusGroup()
                    .clip(RoundedCornerShape(24.dp))
                    .background(VmsColors.SurfaceLow)
                    .border(1.dp, VmsColors.Outline, RoundedCornerShape(24.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(VmsColors.PrimaryContainer)
                            .border(1.dp, VmsColors.Primary.copy(alpha = 0.6f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = VmsColors.PrimaryBright,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Set Playback Time",
                            color = VmsColors.OnSurface,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                        )
                        Text(
                            text = "Choose a recording date and time window for synchronized camera playback.",
                            color = VmsColors.OnSurfaceVariant,
                            fontFamily = SansFontFamily,
                            fontSize = 12.sp,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .tvFocusable(
                            cornerRadius = 11.dp,
                            style = TvFocusStyle.Subtle,
                            tag = "time_dialog_close",
                            onClick = onDismiss,
                        )
                        .clip(RoundedCornerShape(11.dp))
                        .background(VmsColors.SurfaceContainer)
                        .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Close dialog", tint = VmsColors.OnSurface, modifier = Modifier.size(18.dp))
                }
            }

            // Quick Ranges Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "QUICK RANGES",
                    color = VmsColors.OnSurfaceVariant,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                )
                PlaybackData.QUICK_RANGE_PRESETS.forEach { preset ->
                    val active = fromTime == preset.from && toTime == preset.to
                    Box(
                        modifier = Modifier
                            .tvFocusable(
                                cornerRadius = 99.dp,
                                style = TvFocusStyle.Subtle,
                                tag = "time_quick_${preset.id}",
                                onClick = {
                                    fromTime = preset.from
                                    toTime = preset.to
                                },
                            )
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (active) VmsColors.Primary else VmsColors.SurfaceContainer)
                            .border(
                                1.dp,
                                if (active) VmsColors.PrimaryBright else VmsColors.OutlineVariant,
                                RoundedCornerShape(99.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = preset.label,
                            color = if (active) Color.White else VmsColors.OnSurface,
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            // 2-Column Body: Left Calendar | Right From & To Steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Left Interactive Calendar
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(VmsColors.SurfaceContainer)
                        .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .tvFocusable(
                                    cornerRadius = 10.dp,
                                    style = TvFocusStyle.Subtle,
                                    tag = "calendar_prev_month",
                                    onClick = {
                                        if (viewMonth == 0) {
                                            viewMonth = 11
                                            viewYear -= 1
                                        } else viewMonth -= 1
                                    },
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .background(VmsColors.SurfaceHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, "Previous month", tint = VmsColors.OnSurface, modifier = Modifier.size(18.dp))
                        }

                        Text(
                            text = PlaybackEngine.formatMonthYear(viewYear, viewMonth),
                            color = VmsColors.OnSurface,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .tvFocusable(
                                    cornerRadius = 10.dp,
                                    style = TvFocusStyle.Subtle,
                                    tag = "calendar_next_month",
                                    onClick = {
                                        if (viewMonth == 11) {
                                            viewMonth = 0
                                            viewYear += 1
                                        } else viewMonth += 1
                                    },
                                )
                                .clip(RoundedCornerShape(10.dp))
                                .background(VmsColors.SurfaceHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ChevronRight, "Next month", tint = VmsColors.OnSurface, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Weekday headers
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { wd ->
                            Text(
                                text = wd,
                                color = VmsColors.OnSurfaceVariant,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    val cells = remember(viewYear, viewMonth) {
                        PlaybackEngine.buildCalendarDays(viewYear, viewMonth)
                    }
                    val weeks = remember(cells) { cells.chunked(7) }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        weeks.forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                for (idx in 0 until 7) {
                                    val cellDate = week.getOrNull(idx)
                                    if (cellDate == null) {
                                        Spacer(modifier = Modifier.weight(1f).height(34.dp))
                                    } else {
                                        val isFuture = PlaybackEngine.isDateAfter(cellDate, PlaybackData.REFERENCE_TODAY)
                                        val isSelected = PlaybackEngine.isSameDate(cellDate, selectedDate)
                                        val isToday = PlaybackEngine.isSameDate(cellDate, PlaybackData.REFERENCE_TODAY)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .tvFocusable(
                                                    cornerRadius = 10.dp,
                                                    style = TvFocusStyle.Subtle,
                                                    enabled = !isFuture,
                                                    tag = "calendar_day_${cellDate.year}_${cellDate.month}_${cellDate.day}",
                                                    onClick = { selectedDate = cellDate },
                                                )
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    when {
                                                        isSelected -> VmsColors.Primary
                                                        isToday -> VmsColors.SurfaceHighest
                                                        else -> Color.Transparent
                                                    },
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isToday && !isSelected) VmsColors.Outline else Color.Transparent,
                                                    RoundedCornerShape(10.dp),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = cellDate.day.toString(),
                                                color = when {
                                                    isFuture -> VmsColors.Outline.copy(alpha = 0.6f)
                                                    isSelected -> Color.White
                                                    else -> VmsColors.OnSurface
                                                },
                                                fontFamily = MonoFontFamily,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 12.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Right Time Steppers
                Column(
                    modifier = Modifier.weight(0.95f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TvTimeStepperCard(
                        title = "From",
                        time = fromTime,
                        tagPrefix = "time_from",
                        onChange = { fromTime = it },
                    )
                    TvTimeStepperCard(
                        title = "To",
                        time = toTime,
                        tagPrefix = "time_to",
                        onChange = { toTime = it },
                    )
                }
            }

            HorizontalDivider(color = VmsColors.OutlineVariant)

            // Footer summary + Cancel / Start Playback
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = shakeX.value },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isValid) {
                        "Playback will load ${PlaybackEngine.formatDurationHuman(durationMin)} of footage from ${cameraCount.coerceAtLeast(1)} ${if (cameraCount == 1) "camera" else "cameras"} on ${PlaybackEngine.formatDateHuman(selectedDate)}."
                    } else {
                        "End time must be after start time."
                    },
                    color = if (isValid) VmsColors.OnSurfaceVariant else VmsColors.PrimaryBright,
                    fontFamily = SansFontFamily,
                    fontWeight = if (isValid) FontWeight.Normal else FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )

                Spacer(modifier = Modifier.width(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .tvFocusable(
                                cornerRadius = 12.dp,
                                style = TvFocusStyle.Standard,
                                tag = "time_dialog_cancel",
                                onClick = onDismiss,
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .background(VmsColors.SurfaceContainer)
                            .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(12.dp))
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Cancel",
                            color = VmsColors.OnSurface,
                            fontFamily = SansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .focusRequester(applyFocusRequester)
                            .tvFocusable(
                                cornerRadius = 12.dp,
                                style = TvFocusStyle.Standard,
                                tag = "time_dialog_apply",
                                onClick = {
                                    if (isValid) {
                                        onApply(selectedDate, fromTime, toTime)
                                    } else {
                                        errorShakeCount += 1
                                    }
                                },
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .background(VmsColors.Primary)
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (initialRange != null) "Update Time" else "Start Playback",
                            color = Color.White,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun TvTimeStepperCard(
    title: String,
    time: VmsTime,
    tagPrefix: String,
    onChange: (VmsTime) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(VmsColors.SurfaceContainer)
            .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title.uppercase(),
            color = VmsColors.OnSurfaceVariant,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            TimeDigitColumn(
                label = "HOUR",
                value = PlaybackEngine.pad2(time.hour),
                tagPrefix = "${tagPrefix}_hour",
                onUp = { onChange(time.copy(hour = (time.hour + 1) % 24)) },
                onDown = { onChange(time.copy(hour = (time.hour + 23) % 24)) },
            )
            Text(
                text = ":",
                color = VmsColors.OnSurfaceVariant,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            TimeDigitColumn(
                label = "MIN",
                value = PlaybackEngine.pad2(time.minute),
                tagPrefix = "${tagPrefix}_min",
                onUp = { onChange(time.copy(minute = (time.minute + 1) % 60)) },
                onDown = { onChange(time.copy(minute = (time.minute + 59) % 60)) },
            )
        }
    }
}

@Composable
private fun TimeDigitColumn(
    label: String,
    value: String,
    tagPrefix: String,
    onUp: () -> Unit,
    onDown: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 66.dp, height = 32.dp)
                .tvFocusable(
                    cornerRadius = 9.dp,
                    style = TvFocusStyle.Subtle,
                    tag = "${tagPrefix}_up",
                    onClick = onUp,
                )
                .clip(RoundedCornerShape(9.dp))
                .background(VmsColors.SurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, "Increase $label", tint = VmsColors.OnSurface, modifier = Modifier.size(20.dp))
        }

        Box(
            modifier = Modifier
                .size(width = 66.dp, height = 44.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(VmsColors.SurfaceLowest)
                .border(1.dp, VmsColors.OutlineVariant, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = value,
                color = VmsColors.OnSurface,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
            )
        }

        Box(
            modifier = Modifier
                .size(width = 66.dp, height = 32.dp)
                .tvFocusable(
                    cornerRadius = 9.dp,
                    style = TvFocusStyle.Subtle,
                    tag = "${tagPrefix}_down",
                    onClick = onDown,
                )
                .clip(RoundedCornerShape(9.dp))
                .background(VmsColors.SurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.KeyboardArrowDown, "Decrease $label", tint = VmsColors.OnSurface, modifier = Modifier.size(20.dp))
        }
    }
}
