package com.example.vms.network

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.view.TextureView
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.vms.live.LiveCamera
import com.example.vms.live.StreamQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

private const val TAG = "ZagrosSoftwareRTSP"
private const val FRAME_POLL_MS = 1_000L
private const val FRAME_STALL_MS = 12_000L
private const val HEALTHY_PLAYBACK_MS = 30_000L

@Composable
fun ZagrosSoftwareVideoSurface(
    camera: LiveCamera,
    quality: StreamQuality,
    startDelayMs: Long,
    onTelemetryChange: (StreamTelemetry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val onTelemetry by rememberUpdatedState(onTelemetryChange)
    val rtspUrl = camera.resolveRtspUrl(quality, isSoloFullscreen = false)
    var surface by remember { mutableStateOf<TextureView?>(null) }

    AndroidView(
        factory = { viewContext -> TextureView(viewContext).also { surface = it } },
        modifier = modifier,
    )

    LaunchedEffect(surface, rtspUrl, startDelayMs, lifecycle) {
        val view = surface ?: return@LaunchedEffect
        if (rtspUrl == null) {
            onTelemetry(StreamTelemetry(state = StreamConnectionState.OFFLINE, statusMessage = "No stream"))
            return@LaunchedEffect
        }

        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            onTelemetry(StreamTelemetry())
            delay(startDelayMs)

            val engine = try {
                SoftwareVlcEngine.acquire(context)
            } catch (error: LinkageError) {
                Log.w(TAG, "${camera.id} software library unavailable", error)
                onTelemetry(StreamTelemetry(state = StreamConnectionState.OFFLINE, statusMessage = "Software player unavailable"))
                return@repeatOnLifecycle
            } catch (error: RuntimeException) {
                Log.w(TAG, "${camera.id} software engine unavailable", error)
                onTelemetry(StreamTelemetry(state = StreamConnectionState.OFFLINE, statusMessage = "Software player unavailable"))
                return@repeatOnLifecycle
            }

            try {
                var failedAttempts = 0
                while (isActive) {
                    onTelemetry(StreamTelemetry())
                    val failure = try {
                        playUntilFailure(engine.vlc, view, rtspUrl, camera.id, onTelemetry) {
                            failedAttempts = 0
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: RuntimeException) {
                        Log.w(TAG, "${camera.id} software player failed", error)
                        "RTSP software playback failed"
                    }

                    val retrySeconds = ZagrosStreamPlayerManager.backoffSecondsForAttempt(failedAttempts++)
                    Log.w(TAG, "${camera.id} offline reason=$failure retrySeconds=$retrySeconds")
                    onTelemetry(StreamTelemetry(state = StreamConnectionState.OFFLINE, statusMessage = failure))
                    delay(retrySeconds * 1_000L)
                }
            } finally {
                engine.release()
            }
        }
    }
}

private suspend fun playUntilFailure(
    vlc: LibVLC,
    view: TextureView,
    rtspUrl: String,
    cameraId: String,
    onTelemetry: (StreamTelemetry) -> Unit,
    onHealthy: () -> Unit,
): String {
    val player = MediaPlayer(vlc)
    var media: Media? = null
    val videoOutput = player.vlcVout
    val resize = View.OnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
        videoOutput.setWindowSize(right - left, bottom - top)
    }
    val stopped = CompletableDeferred<String>()

    try {
        val stream = Media(vlc, Uri.parse(rtspUrl)).also { media = it }
        stream.addOption(":codec=avcodec")
        stream.addOption(":avcodec-threads=2")
        stream.addOption(":rtsp-tcp")
        stream.addOption(":network-caching=1000")
        stream.addOption(":no-audio")
        stream.addOption(":no-spu")
        player.media = stream
        player.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.EncounteredError -> stopped.complete("RTSP source unavailable")
                MediaPlayer.Event.EndReached -> stopped.complete("RTSP stream ended")
                else -> Unit
            }
        }

        videoOutput.setVideoView(view)
        videoOutput.attachViews()
        view.addOnLayoutChangeListener(resize)
        if (view.width > 0 && view.height > 0) videoOutput.setWindowSize(view.width, view.height)
        player.play()

        var lastProgressAt = SystemClock.elapsedRealtime()
        var lastFrameCount = 0
        var firstFrameAt = 0L
        var lastHealthLogAt = 0L
        while (currentCoroutineContext().isActive) {
            delay(FRAME_POLL_MS)
            if (stopped.isCompleted) return stopped.await()

            val now = SystemClock.elapsedRealtime()
            val displayedFrames = stream.stats?.displayedPictures ?: 0
            if (displayedFrames > lastFrameCount) {
                lastFrameCount = displayedFrames
                lastProgressAt = now
                if (firstFrameAt == 0L) {
                    firstFrameAt = now
                    lastHealthLogAt = now
                    val track = player.currentVideoTrack
                    val width = track?.width ?: 0
                    val height = track?.height ?: 0
                    Log.i(TAG, "$cameraId rendered first frame ${width}x$height")
                    onTelemetry(StreamTelemetry(
                        state = StreamConnectionState.LIVE_RTSP,
                        videoWidth = width,
                        videoHeight = height,
                        firstFrameRendered = true,
                    ))
                } else if (now - lastHealthLogAt >= HEALTHY_PLAYBACK_MS) {
                    lastHealthLogAt = now
                    Log.i(TAG, "$cameraId rendering frames=$displayedFrames elapsedMs=${now - firstFrameAt}")
                    onHealthy()
                }
            }

            val timeout = if (firstFrameAt == 0L) ZagrosStreamPlayerManager.FIRST_FRAME_TIMEOUT_MS else FRAME_STALL_MS
            if (now - lastProgressAt >= timeout) return "RTSP picture stalled"
        }
        throw CancellationException()
    } finally {
        player.setEventListener(null)
        view.removeOnLayoutChangeListener(resize)
        videoOutput.detachViews()
        withContext(NonCancellable + Dispatchers.IO) {
            player.release()
            media?.release()
        }
    }
}

// The active software tiles share the native engine while their player sessions remain independent.
private class SoftwareVlcEngine private constructor(context: Context) {
    val vlc: LibVLC

    init {
        // LibVLC exits the process if JNI loading fails. Load first so the tile can report failure.
        System.loadLibrary("c++_shared")
        System.loadLibrary("vlc")
        System.loadLibrary("vlcjni")
        vlc = LibVLC(context, arrayListOf("--no-video-title-show"))
    }

    private var references = 0

    fun release() {
        references--
        if (references == 0) {
            active = null
            vlc.release()
        }
    }

    companion object {
        private var active: SoftwareVlcEngine? = null

        fun acquire(context: Context): SoftwareVlcEngine {
            val engine = active ?: SoftwareVlcEngine(context).also { active = it }
            engine.references++
            return engine
        }
    }
}
