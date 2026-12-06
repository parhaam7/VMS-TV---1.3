package com.example.vms.ui.playback

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SansFontFamily
import com.example.ui.theme.VmsColors
import com.example.vms.playback.PlaybackEngine
import com.example.vms.playback.PlaybackTile
import com.example.vms.playback.TimeRange
import com.example.vms.ui.common.TvFocusStyle
import com.example.vms.ui.common.tvFocusable
import kotlin.math.sin
import kotlinx.coroutines.flow.StateFlow

private val OsdMonospaceBold: Typeface by lazy {
    Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
}

@Composable
fun VideoTile(
    tile: PlaybackTile,
    timeRange: TimeRange?,
    playbackTimeSecFlow: StateFlow<Double>,
    motionEnabled: Boolean,
    isSolo: Boolean,
    isShaking: Boolean,
    onToggleSolo: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    var isFocused by remember { mutableStateOf(false) }
    val shakeX = remember { Animatable(0f) }

    LaunchedEffect(isShaking) {
        if (isShaking) {
            listOf(-12f, 10f, -7f, 5f, 0f).forEach { target ->
                shakeX.animateTo(target, animationSpec = tween(70))
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { translationX = shakeX.value }
            .tvFocusable(
                cornerRadius = 16.dp,
                style = TvFocusStyle.Tile,
                tag = "playback_tile_${tile.id}",
                onFocusedChange = { isFocused = it },
                onClick = onToggleSolo,
            )
            .clip(shape)
            .background(VmsColors.SurfaceLowest)
            .border(1.dp, VmsColors.OutlineVariant, shape),
    ) {
        if (timeRange == null) {
            // Pending state: waiting for time range
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(VmsColors.SurfaceContainer)
                        .border(1.dp, VmsColors.OutlineVariant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = VmsColors.OnSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = tile.name,
                    color = VmsColors.OnSurface,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Set time range to begin playback",
                    color = VmsColors.OnSurfaceVariant,
                    fontFamily = SansFontFamily,
                    fontSize = 12.sp,
                )
            }
        } else {
            SurveillancePlaybackCanvas(
                tile = tile,
                timeRange = timeRange,
                motionEnabled = motionEnabled,
                playbackTimeSecFlow = playbackTimeSecFlow,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top-right focus badge & Remove button
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isFocused || isSolo) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(99.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (isSolo) "OK · Grid" else "OK · Solo",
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
                        .size(26.dp)
                        .tvFocusable(
                            cornerRadius = 99.dp,
                            style = TvFocusStyle.Subtle,
                            tag = "playback_tile_remove_${tile.id}",
                            onClick = onRemove,
                        )
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove ${tile.name}",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        // Bottom-left camera name pill
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(Color.Black.copy(alpha = 0.68f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(99.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = tile.name,
                color = VmsColors.OnSurface,
                fontFamily = SansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SurveillancePlaybackCanvas(
    tile: PlaybackTile,
    timeRange: TimeRange,
    motionEnabled: Boolean,
    playbackTimeSecFlow: StateFlow<Double>,
    modifier: Modifier = Modifier,
) {
    val currentTimeSec by playbackTimeSecFlow.collectAsStateWithLifecycle()
    val dateIso = remember(timeRange.date) { PlaybackEngine.formatDateIso(timeRange.date) }
    val timestamp = "$dateIso ${PlaybackEngine.formatSecondsHMS(currentTimeSec)}"

    val bgPaint = remember {
        Paint().apply {
            color = android.graphics.Color.argb(145, 9, 9, 12)
            isAntiAlias = true
        }
    }
    val textPaint = remember {
        Paint().apply {
            color = Color.White.copy(alpha = 0.92f).toArgb()
            typeface = OsdMonospaceBold
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
    }
    val hue = remember(tile.seed) { ((tile.seed * 47) % 360).toFloat() }
    val backdropBrush = remember(hue) {
        val topColor = Color.hsl(hue, 0.24f, 0.11f)
        val midColor = Color.hsl((hue + 18f) % 360f, 0.18f, 0.16f)
        val botColor = Color.hsl((hue + 8f) % 360f, 0.22f, 0.08f)
        Brush.verticalGradient(listOf(topColor, midColor, botColor))
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSurveillanceFrame(
                seed = tile.seed,
                hue = hue,
                backdropBrush = backdropBrush,
                bgPaint = bgPaint,
                textPaint = textPaint,
                tSec = currentTimeSec,
                timestamp = timestamp,
            )
        }

        if (motionEnabled) {
            MotionOverlayChart(
                seed = tile.seed,
                currentTimeSec = currentTimeSec,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(84.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

private fun DrawScope.drawSurveillanceFrame(
    seed: Int,
    hue: Float,
    backdropBrush: Brush,
    bgPaint: Paint,
    textPaint: Paint,
    tSec: Double,
    timestamp: String,
) {
    val w = size.width
    val h = size.height

    // Seeded HSL surveillance night-vision backdrop
    drawRect(
        brush = backdropBrush,
        size = size,
    )

    // Perspective horizon & road surface
    val horizonY = h * 0.42f
    drawLine(
        color = Color.White.copy(alpha = 0.08f),
        start = Offset(0f, horizonY),
        end = Offset(w, horizonY),
        strokeWidth = 1.2f,
    )

    // Lane markings
    val laneShift = ((tSec * 28.0 + seed * 13) % 60.0).toFloat() / 60f
    for (i in 0..5) {
        val frac = (i.toFloat() / 6f + laneShift) % 1f
        val y = horizonY + frac * (h - horizonY)
        val halfSpan = w * (0.04f + frac * 0.42f)
        drawLine(
            color = Color.White.copy(alpha = 0.08f + frac * 0.12f),
            start = Offset(w * 0.5f - halfSpan, y),
            end = Offset(w * 0.5f - halfSpan * 0.88f, y),
            strokeWidth = 1.5f + frac * 2f,
        )
        drawLine(
            color = Color.White.copy(alpha = 0.08f + frac * 0.12f),
            start = Offset(w * 0.5f + halfSpan * 0.88f, y),
            end = Offset(w * 0.5f + halfSpan, y),
            strokeWidth = 1.5f + frac * 2f,
        )
    }

    // Two moving surveillance vehicles
    for (v in 0..1) {
        val speed = 0.065 + v * 0.032
        val raw = ((tSec * speed + seed * 0.17 + v * 0.47) % 1.0).toFloat()
        val goingRight = v % 2 == 0
        val vx = if (goingRight) -w * 0.14f + raw * (w * 1.28f) else w * 1.14f - raw * (w * 1.28f)
        val vy = horizonY + h * (0.14f + v * 0.18f) + sin(tSec * 2.0 + v).toFloat() * 1.5f
        val vw = w * (0.13f + v * 0.035f)
        val vh = h * (0.095f + v * 0.025f)

        val bodyHue = (hue + 140f + v * 75f) % 360f
        val bodyBrush = Brush.verticalGradient(
            listOf(
                Color.hsl(bodyHue, 0.35f, 0.44f),
                Color.hsl(bodyHue, 0.32f, 0.24f),
            ),
            startY = vy,
            endY = vy + vh,
        )
        // Shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(vx - 3f, vy + vh * 0.78f),
            size = Size(vw + 6f, vh * 0.32f),
        )
        // Body
        drawRoundRect(
            brush = bodyBrush,
            topLeft = Offset(vx, vy),
            size = Size(vw, vh * 0.82f),
            cornerRadius = CornerRadius(6f, 6f),
        )
        // Cabin / windshield
        drawRoundRect(
            color = Color(0xFF9FB6D4).copy(alpha = 0.48f),
            topLeft = Offset(vx + vw * 0.22f, vy - vh * 0.28f),
            size = Size(vw * 0.54f, vh * 0.36f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        // Wheels
        val wheelR = vh * 0.2f
        drawCircle(Color(0xFF111116), wheelR, Offset(vx + vw * 0.22f, vy + vh * 0.82f))
        drawCircle(Color(0xFF111116), wheelR, Offset(vx + vw * 0.78f, vy + vh * 0.82f))
        // Headlights
        val lightX = if (goingRight) vx + vw else vx
        drawCircle(
            color = Color(0xFFFFF1C2).copy(alpha = 0.75f),
            radius = vh * 0.14f,
            center = Offset(lightX, vy + vh * 0.45f),
        )
    }

    // Subtle CCTV scanlines / sensor grain
    var y = 0f
    val step = 6f
    while (y < h) {
        drawLine(
            color = Color.White.copy(alpha = 0.018f),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1f,
        )
        y += step
    }

    // Centered JetBrains Mono OSD timestamp
    drawIntoCanvas { canvas ->
        val textSizePx = (h * 0.085f).coerceIn(13f, 24f)
        if (textPaint.textSize != textSizePx) {
            textPaint.textSize = textSizePx
        }
        val tw = textPaint.measureText(timestamp)
        val padX = 14f
        val padY = 8f
        val cx = w * 0.5f
        val cy = h * 0.16f
        canvas.nativeCanvas.drawRoundRect(
            cx - tw / 2f - padX,
            cy - textSizePx - padY * 0.4f,
            cx + tw / 2f + padX,
            cy + padY,
            10f,
            10f,
            bgPaint,
        )
        canvas.nativeCanvas.drawText(timestamp, cx, cy, textPaint)
    }
}

@Composable
private fun MotionOverlayChart(
    seed: Int,
    currentTimeSec: Double,
    modifier: Modifier = Modifier,
) {
    val samples = remember(seed, currentTimeSec) {
        PlaybackEngine.computeMotionSamples(seed, currentTimeSec, 26)
    }
    val pct = remember(seed, currentTimeSec) {
        PlaybackEngine.motionPercentAt(seed, currentTimeSec)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.62f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
        ) {
            val w = size.width
            val h = size.height
            if (samples.size < 2 || w <= 4f || h <= 4f) return@Canvas

            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            // 100% and 50% reference lines
            drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, 4f), Offset(w, 4f), 1f, pathEffect = dash)
            drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, h * 0.5f), Offset(w, h * 0.5f), 1f, pathEffect = dash)

            val pts = samples.mapIndexed { idx, v ->
                val x = (idx.toFloat() / (samples.size - 1)) * w
                val y = h - (v.toFloat() / 100f) * (h - 6f) - 3f
                Offset(x, y)
            }

            // Catmull-Rom cubic Bezier curve
            val linePath = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 0 until pts.size - 1) {
                    val p0 = pts[maxOf(0, i - 1)]
                    val p1 = pts[i]
                    val p2 = pts[i + 1]
                    val p3 = pts[minOf(pts.lastIndex, i + 2)]
                    val cp1x = p1.x + (p2.x - p0.x) / 6f
                    val cp1y = p1.y + (p2.y - p0.y) / 6f
                    val cp2x = p2.x - (p3.x - p1.x) / 6f
                    val cp2y = p2.y - (p3.y - p1.y) / 6f
                    cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, h)
                lineTo(pts.first().x, h)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    listOf(VmsColors.Primary.copy(alpha = 0.42f), VmsColors.Primary.copy(alpha = 0.02f)),
                ),
            )
            drawPath(
                path = linePath,
                color = VmsColors.PrimaryBright,
                style = Stroke(width = 2.2f),
            )

            // Playhead at 72%
            val playIdx = ((samples.size - 1) * 0.72f).toInt().coerceIn(0, pts.lastIndex)
            val playPt = pts[playIdx]
            drawLine(
                color = Color.White.copy(alpha = 0.5f),
                start = Offset(playPt.x, 0f),
                end = Offset(playPt.x, h),
                strokeWidth = 1.4f,
            )
            drawCircle(Color.White, 4f, playPt)
            drawCircle(VmsColors.Primary, 2.2f, playPt)
        }

        // Circular Motion % badge on right
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(VmsColors.PrimaryContainer.copy(alpha = 0.72f))
                .border(1.5.dp, VmsColors.PrimaryBright, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$pct%",
                    color = Color.White,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
                Text(
                    text = "MOT",
                    color = VmsColors.OnPrimaryContainer,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                )
            }
        }
    }
}
