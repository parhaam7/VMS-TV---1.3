package com.example.vms.ui.live

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors
import com.example.vms.live.LiveCamera
import com.example.vms.live.LiveEngine
import com.example.vms.live.PtzState
import com.example.vms.live.StreamQuality
import com.example.vms.network.StreamConnectionState
import com.example.vms.network.StreamTelemetry
import com.example.vms.network.ZagrosHttpClient
import com.example.vms.network.ZagrosLiveVideoSurface
import com.example.vms.network.ZagrosSoftwareVideoSurface
import com.example.vms.network.ZagrosWebRtcVideoSurface
import com.example.vms.ui.common.TvFocusStyle
import com.example.vms.ui.common.tvFocusable
import java.util.Locale
import kotlinx.coroutines.flow.StateFlow

private val TileBackdropBrush = Brush.radialGradient(
    colors = listOf(Color(0xFF181920), VmsColors.SurfaceLowest),
)

private val TileTopScrimBrush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color(0xD609090C),
        0.55f to Color(0x6B09090C),
        1.0f to Color.Transparent,
    ),
)

private val TileBottomScrimBrush = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color(0xB809090C)),
)

@Composable
fun LiveTile(
    slotIdx: Int,
    camera: LiveCamera?,
    showDetails: Boolean,
    isSolo: Boolean,
    isPinged: Boolean,
    snapshotFlash: Boolean,
    streamQuality: StreamQuality,
    liveClockFlow: StateFlow<String>,
    liveSoloDateTimeFlow: StateFlow<String>,
    bandwidthTickFlow: StateFlow<Int>,
    ptzState: PtzState?,
    soloAudioEnabled: Boolean,
    soloFitMode: Boolean,
    onStreamStateChange: (String, StreamConnectionState) -> Unit,
    onToggleSoloAudio: () -> Unit,
    onToggleSoloFitMode: () -> Unit,
    onClickSlot: () -> Unit,
    onRemoveSlot: () -> Unit,
    modifier: Modifier = Modifier,
    useWebRtc: Boolean = false,
    preferSoftwareDecoder: Boolean = false,
    startDelayMs: Long = 0,
) {
    val shape = RoundedCornerShape(if (isSolo) 0.dp else 16.dp)
    var isTileFocused by remember { mutableStateOf(false) }

    if (camera == null) {
        // Empty slot with dashed border
        Box(
            modifier = modifier
                .fillMaxSize()
                .tvFocusable(
                    cornerRadius = 16.dp,
                    style = TvFocusStyle.Tile,
                    tag = "live_slot_empty_$slotIdx",
                    onFocusedChange = { isTileFocused = it },
                    onClick = onClickSlot,
                )
                .clip(shape)
                .background(VmsColors.SurfaceLowest),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = VmsColors.OutlineVariant,
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                    ),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(VmsColors.SurfaceContainer)
                        .border(1.dp, VmsColors.OutlineVariant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Assign camera to slot ${slotIdx + 1}",
                        tint = VmsColors.OnSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = "Assign Camera · Slot ${slotIdx + 1}",
                    color = VmsColors.OnSurfaceVariant,
                    fontFamily = SansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val effectiveQuality = if (isSolo || camera.subStreamId == null) StreamQuality.Main else streamQuality

    // Media3 live telemetry state (RTSP → fMP4 HLS → HTTP fMP4 → JPEG poster fallback)
    var streamTelemetry by remember(camera.id, isSolo, effectiveQuality, useWebRtc, preferSoftwareDecoder) {
        mutableStateOf(
            StreamTelemetry(
                state = if (camera.isLiveStream) {
                    StreamConnectionState.CONNECTING
                } else if (camera.online) {
                    StreamConnectionState.LIVE_RTSP
                } else {
                    StreamConnectionState.OFFLINE
                },
            ),
        )
    }

    // Report live stream state back to ViewModel so Cameras sidebar stays in sync
    LaunchedEffect(camera.id, camera.isLiveStream, streamTelemetry.state) {
        if (camera.isLiveStream) {
            onStreamStateChange(camera.id, streamTelemetry.state)
        }
    }

    val isEffectivelyOnline = if (camera.isLiveStream) {
        streamTelemetry.state.isLive
    } else {
        camera.online
    }

    val ptzZoom by animateFloatAsState(
        targetValue = (ptzState?.zoom ?: 1.0).toFloat(),
        animationSpec = tween(200),
        label = "ptz_zoom",
    )
    val ptzPanX by animateFloatAsState(
        targetValue = ((ptzState?.pan ?: 0.0) * -1.8).toFloat(),
        animationSpec = tween(200),
        label = "ptz_pan",
    )
    val ptzTiltY by animateFloatAsState(
        targetValue = ((ptzState?.tilt ?: 0.0) * 1.8).toFloat(),
        animationSpec = tween(200),
        label = "ptz_tilt",
    )

    val displayResolution = remember(
        camera.resolution,
        isSolo,
        effectiveQuality,
        streamTelemetry.videoWidth,
        streamTelemetry.videoHeight,
    ) {
        LiveEngine.formatResolutionFromSize(streamTelemetry.videoWidth, streamTelemetry.videoHeight, isSolo)
            ?: if (isSolo) {
                camera.resolution
            } else {
                LiveEngine.formatCompactResolution(camera.resolution)
            }
    }

    val borderColor = when {
        isPinged -> VmsColors.PrimaryBright
        else -> VmsColors.OutlineVariant
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .tvFocusable(
                cornerRadius = if (isSolo) 0.dp else 16.dp,
                style = TvFocusStyle.Tile,
                tag = "live_slot_${slotIdx}_${camera.id}",
                onFocusedChange = { isTileFocused = it },
                onClick = onClickSlot,
            )
            .clip(shape)
            .background(VmsColors.SurfaceLowest)
            .border(
                width = if (isSolo) 0.dp else if (isPinged) 2.5.dp else 1.dp,
                color = if (isSolo) Color.Transparent else borderColor,
                shape = shape,
            ),
    ) {
        // Video / Image Surface
        if (camera.localDrawableRes != null) {
            Image(
                painter = painterResource(id = camera.localDrawableRes),
                contentDescription = camera.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = ptzZoom
                        scaleY = ptzZoom
                        translationX = ptzPanX
                        translationY = ptzTiltY
                        alpha = if (camera.online) 1f else 0.25f
                    },
            )
        } else if (camera.isLiveStream) {
            // Subtle surveillance backdrop beneath poster & video surface
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TileBackdropBrush),
            )

            // Tier 4 Poster / Offline JPEG Snapshot via Coil (remembered request; skipped when OFFLINE to prevent retry storms)
            val posterUrl = remember(camera.id, effectiveQuality, isSolo) {
                camera.resolveSnapshotUrl(effectiveQuality, isSolo)
            }
            if (posterUrl != null && !streamTelemetry.firstFrameRendered && streamTelemetry.state != StreamConnectionState.OFFLINE) {
                val imageLoader = remember(context) { ZagrosHttpClient.imageLoader(context) }
                val posterRequest = remember(context, posterUrl) {
                    ImageRequest.Builder(context)
                        .data(posterUrl)
                        .build()
                }
                AsyncImage(
                    model = posterRequest,
                    imageLoader = imageLoader,
                    contentDescription = camera.name,
                    contentScale = if (isSolo && soloFitMode) ContentScale.Fit else ContentScale.Crop,
                    alpha = 0.72f,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (useWebRtc) {
                ZagrosWebRtcVideoSurface(
                    camera = camera,
                    quality = streamQuality,
                    onTelemetryChange = { streamTelemetry = it },
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (preferSoftwareDecoder) {
                ZagrosSoftwareVideoSurface(
                    camera = camera,
                    quality = streamQuality,
                    startDelayMs = startDelayMs,
                    onTelemetryChange = { streamTelemetry = it },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                ZagrosLiveVideoSurface(
                    camera = camera,
                    quality = streamQuality,
                    isSoloFullscreen = isSolo,
                    audioEnabled = soloAudioEnabled,
                    fitInSolo = soloFitMode,
                    startDelayMs = startDelayMs,
                    onTelemetryChange = { streamTelemetry = it },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Center Connecting / Offline Overlay
        if (!camera.isLiveStream && !camera.online) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = "Camera offline",
                    tint = VmsColors.OnSurfaceVariant,
                    modifier = Modifier.size(30.dp),
                )
                Text(
                    text = "Stream offline · Attempting reconnect",
                    color = VmsColors.OnSurfaceVariant,
                    fontFamily = SansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                )
            }
        } else if (camera.isLiveStream && !streamTelemetry.firstFrameRendered) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (streamTelemetry.state == StreamConnectionState.CONNECTING) {
                    CircularProgressIndicator(
                        color = VmsColors.Primary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = when {
                            useWebRtc -> "Connecting WebRTC…"
                            else -> when (streamTelemetry.activeTier) {
                                com.example.vms.network.StreamTier.RTSP -> "Connecting RTSP…"
                                com.example.vms.network.StreamTier.HLS_FMP4 -> "Switching to fMP4 HLS…"
                                com.example.vms.network.StreamTier.HTTP_FMP4 -> "Switching to HTTP fMP4…"
                            }
                        },
                        color = VmsColors.OnSurface,
                        fontFamily = SansFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                    )
                } else if (streamTelemetry.state == StreamConnectionState.OFFLINE) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = "Stream offline",
                        tint = VmsColors.PrimaryBright,
                        modifier = Modifier.size(26.dp),
                    )
                    val countdown = streamTelemetry.retryCountdownSec
                    Text(
                        text = streamTelemetry.statusMessage ?: if (countdown != null) {
                            "Stream offline · Retrying in ${countdown}s"
                        } else {
                            "Stream offline · Auto-reconnecting"
                        },
                        color = VmsColors.OnPrimaryContainer,
                        fontFamily = SansFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                    )
                    camera.ip?.let { ip ->
                        Text(
                            text = ip,
                            color = VmsColors.OnSurfaceVariant,
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        // Top & Bottom Scrims (M-DIS Section 6.2: 68dp top scrim rgba(9,9,12,0.84) → 0.42 → transparent)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .align(Alignment.TopCenter)
                .background(TileTopScrimBrush),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .align(Alignment.BottomCenter)
                .background(TileBottomScrimBrush),
        )

        // Top HUD Overlay: Row 1 = Name + Status/Close Badges, Row 2 = Full-Width Telemetry (prevents 1080p truncation)
        if (showDetails) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val dotColor = when {
                            !camera.isLiveStream && !camera.online -> VmsColors.Primary
                            camera.isLiveStream && streamTelemetry.state == StreamConnectionState.OFFLINE -> VmsColors.Primary
                            camera.isLiveStream && streamTelemetry.state == StreamConnectionState.CONNECTING -> VmsColors.Warning
                            else -> VmsColors.Emerald400
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = camera.name,
                            color = Color.White,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isSolo) 16.sp else 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (camera.ptz) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(VmsColors.Sky500.copy(alpha = 0.28f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = "PTZ",
                                    color = VmsColors.Sky200,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Exact M-DIS Section 2.4 & 6.2 Status Badge
                        val badgeStyle = resolveStatusBadgeStyle(camera, streamTelemetry.state)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(badgeStyle.bg)
                                .border(1.dp, badgeStyle.border, CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = badgeStyle.label,
                                color = badgeStyle.fg,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                            )
                        }

                        // Solo Fullscreen Controls: AAC Audio Toggle (Dev-Hall 2) + Fit/Fill Aspect Toggle
                        if (isSolo && camera.isLiveStream) {
                            if (camera.hasAacAudio) {
                                Row(
                                    modifier = Modifier
                                        .tvFocusable(
                                            cornerRadius = 99.dp,
                                            style = TvFocusStyle.Subtle,
                                            tag = "live_solo_audio_toggle",
                                            onClick = onToggleSoloAudio,
                                        )
                                        .clip(CircleShape)
                                        .background(
                                            if (soloAudioEnabled) Color(0x3810B981) else Color.Black.copy(alpha = 0.65f),
                                        )
                                        .border(
                                            1.dp,
                                            if (soloAudioEnabled) Color(0x8C34D399) else Color.White.copy(alpha = 0.16f),
                                            CircleShape,
                                        )
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (soloAudioEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                        contentDescription = if (soloAudioEnabled) "Mute AAC audio" else "Unmute AAC audio",
                                        tint = if (soloAudioEnabled) VmsColors.Emerald300 else Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = if (soloAudioEnabled) "AAC" else "MUTE",
                                        color = if (soloAudioEnabled) VmsColors.Emerald300 else Color.White,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .tvFocusable(
                                        cornerRadius = 99.dp,
                                        style = TvFocusStyle.Subtle,
                                        tag = "live_solo_fit_toggle",
                                        onClick = onToggleSoloFitMode,
                                    )
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AspectRatio,
                                    contentDescription = "Toggle Fit or Fill aspect ratio",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (soloFitMode) "FIT" else "FILL",
                                    color = Color.White,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                )
                            }
                        }

                        if (!isSolo) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .tvFocusable(
                                        cornerRadius = 99.dp,
                                        style = TvFocusStyle.Subtle,
                                        tag = "live_slot_remove_$slotIdx",
                                        onClick = onRemoveSlot,
                                    )
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close camera slot",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }

                // Full-width single-line tabular telemetry bar (never truncated on 1080p 2x3 grid with sidebar open)
                LiveTileTelemetryText(
                    camera = camera,
                    isSolo = isSolo,
                    effectiveQuality = effectiveQuality,
                    isEffectivelyOnline = isEffectivelyOnline,
                    estimatedMbps = streamTelemetry.estimatedMbps,
                    displayResolution = displayResolution,
                    liveClockFlow = liveClockFlow,
                    liveSoloDateTimeFlow = liveSoloDateTimeFlow,
                    bandwidthTickFlow = bandwidthTickFlow,
                )
            }
        }

        // Bottom Focus Hint
        if (isTileFocused || isSolo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (isSolo) "OK / Back · Exit Solo (2×3 Grid)" else "OK · Solo Main HD",
                    color = Color.White,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                )
            }
        }

        // Snapshot white camera flash
        if (snapshotFlash) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.72f)),
            )
        }
    }
}

@Composable
private fun LiveTileTelemetryText(
    camera: LiveCamera,
    isSolo: Boolean,
    effectiveQuality: StreamQuality,
    isEffectivelyOnline: Boolean,
    estimatedMbps: Double?,
    displayResolution: String,
    liveClockFlow: StateFlow<String>,
    liveSoloDateTimeFlow: StateFlow<String>,
    bandwidthTickFlow: StateFlow<Int>,
) {
    val timeText by (if (isSolo) liveSoloDateTimeFlow else liveClockFlow).collectAsStateWithLifecycle()
    val displayMbps = if (!isEffectivelyOnline) {
        0.0
    } else if (estimatedMbps != null) {
        estimatedMbps
    } else {
        val tick by bandwidthTickFlow.collectAsStateWithLifecycle()
        remember(camera.id, tick, effectiveQuality) {
            LiveEngine.computeCameraMbps(camera, tick, effectiveQuality)
        }
    }
    val telemetryLine = if (isSolo) {
        "$timeText · ${String.format(Locale.US, "%.1f", displayMbps)} Mbps · $displayResolution · MAIN"
    } else {
        "$timeText · ${String.format(Locale.US, "%.1f", displayMbps)} Mbps · $displayResolution"
    }
    Text(
        text = telemetryLine,
        color = Color(0xFFD4D4DF),
        fontFamily = MonoFontFamily,
        fontSize = if (isSolo) 12.sp else 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private data class StatusBadgeStyle(
    val label: String,
    val bg: Color,
    val border: Color,
    val fg: Color,
)

private fun resolveStatusBadgeStyle(
    camera: LiveCamera,
    streamState: StreamConnectionState,
): StatusBadgeStyle {
    if (!camera.isLiveStream) {
        return if (!camera.online) {
            StatusBadgeStyle(
                label = "OFFLINE",
                bg = Color(0x3DEF3A47),
                border = Color(0x8CEF3A47),
                fg = VmsColors.OnPrimaryContainer,
            )
        } else {
            StatusBadgeStyle(
                label = "LIVE · RTSP",
                bg = Color(0x3810B981),
                border = Color(0x8C34D399),
                fg = VmsColors.Emerald300,
            )
        }
    }

    return when (streamState) {
        StreamConnectionState.LIVE_RTSP -> StatusBadgeStyle(
            label = "LIVE · RTSP",
            bg = Color(0x3810B981),
            border = Color(0x8C34D399),
            fg = VmsColors.Emerald300,
        )

        StreamConnectionState.LIVE_HLS -> StatusBadgeStyle(
            label = "LIVE · HLS",
            bg = Color(0x380EA5E9),
            border = Color(0x8C38BDF8),
            fg = VmsColors.Sky300,
        )

        StreamConnectionState.LIVE_MP4 -> StatusBadgeStyle(
            label = "LIVE · MP4",
            bg = Color(0x380EA5E9),
            border = Color(0x8C38BDF8),
            fg = VmsColors.Sky300,
        )

        StreamConnectionState.LIVE_WEBRTC -> StatusBadgeStyle(
            label = "LIVE · WebRTC",
            bg = Color(0x3810B981),
            border = Color(0x8C34D399),
            fg = VmsColors.Emerald300,
        )

        StreamConnectionState.CONNECTING -> StatusBadgeStyle(
            label = "CONNECTING",
            bg = Color(0x33F5A623),
            border = Color(0x8CF5A623),
            fg = Color(0xFFFDE68A),
        )

        StreamConnectionState.OFFLINE -> StatusBadgeStyle(
            label = "OFFLINE",
            bg = Color(0x3DEF3A47),
            border = Color(0x8CEF3A47),
            fg = VmsColors.OnPrimaryContainer,
        )
    }
}
