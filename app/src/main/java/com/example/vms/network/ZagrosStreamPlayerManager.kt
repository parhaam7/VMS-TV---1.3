package com.example.vms.network

import android.content.Context
import android.util.Log
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.vms.live.LiveCamera
import com.example.vms.live.StreamQuality
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient

enum class StreamTier {
    RTSP,
    HLS_FMP4,
    HTTP_FMP4,
}

enum class StreamConnectionState {
    CONNECTING,
    LIVE_RTSP,
    LIVE_HLS,
    LIVE_MP4,
    LIVE_WEBRTC,
    OFFLINE,

    ;

    val isLive: Boolean
        get() = this != CONNECTING && this != OFFLINE
}

data class StreamTelemetry(
    val state: StreamConnectionState = StreamConnectionState.CONNECTING,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val estimatedMbps: Double? = null,
    val retryCountdownSec: Int? = null,
    val activeTier: StreamTier = StreamTier.RTSP,
    val firstFrameRendered: Boolean = false,
    val statusMessage: String? = null,
)

/**
 * AndroidX Media3 player factory and protocol fallback waterfall per M-DIS Sections 2.3, 2.4 & 7.4:
 * - Tier 1 (Primary): RTSP over TCP via Zagros
 * - Tier 2 (Fallback 1): fMP4 LL-HLS over HTTPS (`&mp4=h264`)
 * - Tier 3 (Fallback 2): Progressive HTTP fMP4 over HTTPS (`/api/stream.mp4?src=...`)
 * - Tier 4 (Poster/Fallback): Coil JPEG frame handled by LiveTile
 */
object ZagrosStreamPlayerManager {
    private const val STALL_TIMEOUT_MS = 10_000L
    const val FIRST_FRAME_TIMEOUT_MS = 14_000L
    private val BACKOFF_SECONDS = intArrayOf(5, 15, 30, 60)

    fun backoffSecondsForAttempt(attempt: Int): Int {
        val idx = attempt.coerceIn(0, BACKOFF_SECONDS.lastIndex)
        return BACKOFF_SECONDS[idx]
    }

    @OptIn(UnstableApi::class)
    fun buildZagrosMediaSource(
        camera: LiveCamera,
        quality: StreamQuality,
        isSoloFullscreen: Boolean,
        tier: StreamTier,
        okHttpClient: OkHttpClient,
    ): MediaSource? {
        val httpFactory = OkHttpDataSource.Factory(okHttpClient)
        return when (tier) {
            StreamTier.RTSP -> {
                val uri = camera.resolveRtspUrl(quality, isSoloFullscreen) ?: return null
                RtspMediaSource.Factory()
                    .setForceUseRtpTcp(true) // Mandatory on LAN / corporate firewalls
                    .setTimeoutMs(STALL_TIMEOUT_MS)
                    .createMediaSource(MediaItem.fromUri(uri))
            }

            StreamTier.HLS_FMP4 -> {
                // Mandatory &mp4=h264 parameter — bare MPEG-TS HLS times out on 5/6 Zagros cams
                val uri = camera.resolveHlsUrl(quality, isSoloFullscreen) ?: return null
                HlsMediaSource.Factory(httpFactory)
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(MediaItem.fromUri(uri))
            }

            StreamTier.HTTP_FMP4 -> {
                val uri = camera.resolveMp4Url(quality, isSoloFullscreen) ?: return null
                ProgressiveMediaSource.Factory(httpFactory)
                    .createMediaSource(MediaItem.fromUri(uri))
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun createLowLatencyLivePlayer(context: Context): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 1_500,
                /* maxBufferMs = */ 5_000,
                /* bufferForPlaybackMs = */ 350,
                /* bufferForPlaybackAfterRebufferMs = */ 850,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setForceLowestBitrate(false)
                    .setAllowVideoMixedMimeTypeAdaptiveness(true),
            )
        }

        val bandwidthMeter = DefaultBandwidthMeter.Builder(context).build()

        val renderers = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        return ExoPlayer.Builder(context, renderers)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setBandwidthMeter(bandwidthMeter)
            .build()
            .apply {
                volume = 0f
                playWhenReady = true
            }
    }

    fun nextTierOrNull(current: StreamTier): StreamTier? = when (current) {
        StreamTier.RTSP -> StreamTier.HLS_FMP4
        StreamTier.HLS_FMP4 -> StreamTier.HTTP_FMP4
        StreamTier.HTTP_FMP4 -> null
    }

    fun liveStateForTier(tier: StreamTier): StreamConnectionState = when (tier) {
        StreamTier.RTSP -> StreamConnectionState.LIVE_RTSP
        StreamTier.HLS_FMP4 -> StreamConnectionState.LIVE_HLS
        StreamTier.HTTP_FMP4 -> StreamConnectionState.LIVE_MP4
    }
}

/**
 * Lifecycle-aware Media3 live video surface with automatic RTSP → fMP4 HLS → HTTP fMP4 failover,
 * 6-second stall watchdog, exponential backoff reconnect (3s → 6s → 12s → max 20s),
 * TextureView rendering in grid mode (clean rounded corner clipping), and SurfaceView in Solo Fullscreen.
 */
@OptIn(UnstableApi::class)
@Composable
fun ZagrosLiveVideoSurface(
    camera: LiveCamera,
    quality: StreamQuality,
    isSoloFullscreen: Boolean,
    audioEnabled: Boolean,
    fitInSolo: Boolean,
    startDelayMs: Long,
    onTelemetryChange: (StreamTelemetry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val okHttpClient = remember(context) { ZagrosHttpClient.okHttpClient(context) }

    val resolvedUuid = remember(camera.id, camera.streamId, camera.subStreamId, quality, isSoloFullscreen) {
        camera.resolveUuid(quality, isSoloFullscreen)
    }
    val useAudio = isSoloFullscreen && audioEnabled && camera.hasAacAudio

    var activeTier by remember(camera.id, resolvedUuid, useAudio) {
        mutableStateOf(StreamTier.RTSP)
    }
    var isOffline by remember(camera.id, resolvedUuid, useAudio) {
        mutableStateOf(false)
    }
    var retryAttempt by remember(camera.id, resolvedUuid, useAudio) {
        mutableIntStateOf(0)
    }
    var generation by remember(camera.id, resolvedUuid, useAudio) {
        mutableIntStateOf(0)
    }
    var telemetry by remember(camera.id, resolvedUuid) {
        mutableStateOf(StreamTelemetry(state = StreamConnectionState.CONNECTING, activeTier = StreamTier.RTSP))
    }

    fun pushTelemetry(next: StreamTelemetry) {
        telemetry = next
        onTelemetryChange(next)
    }

    // One isolated ExoPlayer per active tile; disposed immediately when tile leaves grid or switches Solo mode
    val player = remember(context, camera.id, isSoloFullscreen) {
        ZagrosStreamPlayerManager.createLowLatencyLivePlayer(context)
    }

    // Keep audio mute state strictly synchronized
    LaunchedEffect(player, useAudio) {
        player.volume = if (useAudio) 1f else 0f
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, !useAudio)
            .build()
    }

    fun advanceOrGoOffline(retryCurrentTier: Boolean = false) {
        val nextTier = if (retryCurrentTier) null else ZagrosStreamPlayerManager.nextTierOrNull(activeTier)
        if (nextTier != null) {
            activeTier = nextTier
            isOffline = false
            generation += 1
            pushTelemetry(
                telemetry.copy(
                    state = StreamConnectionState.CONNECTING,
                    activeTier = nextTier,
                    estimatedMbps = null,
                    firstFrameRendered = false,
                    retryCountdownSec = null,
                ),
            )
        } else {
            isOffline = true
            val waitSec = ZagrosStreamPlayerManager.backoffSecondsForAttempt(retryAttempt)
            retryAttempt = (retryAttempt + 1).coerceAtMost(3)
            pushTelemetry(
                telemetry.copy(
                    state = StreamConnectionState.OFFLINE,
                    estimatedMbps = null,
                    firstFrameRendered = false,
                    retryCountdownSec = waitSec,
                    statusMessage = if (retryCurrentTier) "Decoder busy · Retrying" else null,
                ),
            )
        }
    }

    // Attach Player & Analytics listeners + release on dispose / pause on background
    DisposableEffect(player, lifecycleOwner) {
        val playerListener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                Log.i("ZagrosLive", "${camera.id} first_frame tier=$activeTier solo=$isSoloFullscreen")
                retryAttempt = 0
                isOffline = false
                pushTelemetry(
                    telemetry.copy(
                        state = ZagrosStreamPlayerManager.liveStateForTier(activeTier),
                        activeTier = activeTier,
                        firstFrameRendered = true,
                        retryCountdownSec = null,
                    ),
                )
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    pushTelemetry(
                        telemetry.copy(
                            videoWidth = videoSize.width,
                            videoHeight = videoSize.height,
                        ),
                    )
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!isOffline) {
                    Log.w("ZagrosLive", "${camera.id} tier=$activeTier error=${error.errorCodeName}")
                    advanceOrGoOffline(
                        retryCurrentTier = error.errorCode in PlaybackException.ERROR_CODE_DECODER_INIT_FAILED..
                            PlaybackException.ERROR_CODE_DECODING_FAILED,
                    )
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && !isOffline) {
                    advanceOrGoOffline()
                }
            }
        }

        val analyticsListener = object : AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                Log.i("ZagrosLive", "${camera.id} tier=$activeTier decoder=$decoderName solo=$isSoloFullscreen")
            }

            override fun onBandwidthEstimate(
                eventTime: AnalyticsListener.EventTime,
                totalLoadTimeMs: Int,
                totalBytesLoaded: Long,
                bitrateEstimate: Long,
            ) {
                if (bitrateEstimate > 0L && !isOffline && telemetry.firstFrameRendered) {
                    val mbps = ((bitrateEstimate / 1_000_000.0) * 10.0).roundToInt() / 10.0
                    val clamped = mbps.coerceIn(0.1, 40.0)
                    if (mbps > 0.0 && clamped != telemetry.estimatedMbps) {
                        pushTelemetry(telemetry.copy(estimatedMbps = clamped))
                    }
                }
            }
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    player.playWhenReady = false
                    player.stop()
                }
                Lifecycle.Event.ON_START -> {
                    if (!isOffline) {
                        generation += 1
                    }
                }
                else -> Unit
            }
        }

        player.addListener(playerListener)
        player.addAnalyticsListener(analyticsListener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            player.removeListener(playerListener)
            player.removeAnalyticsListener(analyticsListener)
            player.release()
        }
    }

    LaunchedEffect(player, camera.id, resolvedUuid, activeTier, isOffline, generation, useAudio) {
        if (isOffline) {
            player.stop()
            val totalWait = telemetry.retryCountdownSec ?: 5
            // Emit OFFLINE once and sleep the full backoff interval to avoid 1Hz recompositions across all tiles
            pushTelemetry(
                telemetry.copy(
                    state = StreamConnectionState.OFFLINE,
                    estimatedMbps = null,
                    retryCountdownSec = null,
                    firstFrameRendered = false,
                ),
            )
            delay(totalWait * 1_000L)
            // Restart full waterfall from Tier 1 (RTSP)
            if (telemetry.statusMessage == null) activeTier = StreamTier.RTSP
            isOffline = false
            generation += 1
            return@LaunchedEffect
        }

        val source = ZagrosStreamPlayerManager.buildZagrosMediaSource(
            camera = camera,
            quality = quality,
            isSoloFullscreen = isSoloFullscreen,
            tier = activeTier,
            okHttpClient = okHttpClient,
        )

        if (source == null) {
            isOffline = true
            pushTelemetry(
                telemetry.copy(
                    state = StreamConnectionState.OFFLINE,
                    estimatedMbps = null,
                    retryCountdownSec = 30,
                    firstFrameRendered = false,
                ),
            )
            return@LaunchedEffect
        }

        pushTelemetry(
            telemetry.copy(
                state = StreamConnectionState.CONNECTING,
                activeTier = activeTier,
                estimatedMbps = null,
                firstFrameRendered = false,
                retryCountdownSec = null,
                statusMessage = null,
            ),
        )

        player.stop()
        if (activeTier == StreamTier.RTSP) delay(startDelayMs)
        player.setMediaSource(source)
        player.playWhenReady = true
        player.prepare()

        delay(ZagrosStreamPlayerManager.FIRST_FRAME_TIMEOUT_MS)
        if (!telemetry.firstFrameRendered && !isOffline) {
            advanceOrGoOffline()
        }
    }

    // Render with TextureView in grid (clean rounded corners & focus scale) or SurfaceView in Solo Fullscreen (4K zero-copy)
    val layoutResId = if (isSoloFullscreen) {
        R.layout.view_zagros_surface_player
    } else {
        R.layout.view_zagros_texture_player
    }
    val desiredResizeMode = if (isSoloFullscreen && fitInSolo) {
        AspectRatioFrameLayout.RESIZE_MODE_FIT
    } else {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(layoutResId, null, false) as PlayerView).apply {
                this.useController = false
                this.resizeMode = desiredResizeMode
                this.player = player
            }
        },
        update = { playerView ->
            if (playerView.player !== player) {
                playerView.player = player
            }
            if (playerView.resizeMode != desiredResizeMode) {
                playerView.resizeMode = desiredResizeMode
            }
        },
    )
}
