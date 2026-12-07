package com.example.vms.network

import android.content.Context
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.TextureView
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
import com.example.vms.live.LiveData
import com.example.vms.live.StreamQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONException
import org.json.JSONObject
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.EglBase
import org.webrtc.EglRenderer
import org.webrtc.GlRectDrawer
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RTCStatsCollectorCallback
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.VideoSink
import org.webrtc.VideoTrack

private const val TAG = "ZagrosWebRTC"
private const val FIRST_FRAME_TIMEOUT_MS = 12_000L
private const val STALL_TIMEOUT_MS = 6_000L

@Composable
fun ZagrosWebRtcVideoSurface(
    camera: LiveCamera,
    quality: StreamQuality,
    onTelemetryChange: (StreamTelemetry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val onTelemetry by rememberUpdatedState(onTelemetryChange)
    val streamId = camera.resolveUuid(quality, isSoloFullscreen = false)
    var surface by remember { mutableStateOf<WebRtcTextureView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { WebRtcTextureView(it).also { view -> surface = view } },
    )

    LaunchedEffect(surface, streamId, lifecycle) {
        val view = surface ?: return@LaunchedEffect
        if (streamId == null) {
            onTelemetry(StreamTelemetry(state = StreamConnectionState.OFFLINE, statusMessage = "No stream"))
            return@LaunchedEffect
        }

        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val engine = try {
                WebRtcEngine.acquire(context)
            } catch (error: LinkageError) {
                Log.w(TAG, "${camera.id} native library unavailable", error)
                onTelemetry(StreamTelemetry(state = StreamConnectionState.OFFLINE, statusMessage = "WebRTC unavailable"))
                return@repeatOnLifecycle
            } catch (error: RuntimeException) {
                Log.w(TAG, "${camera.id} engine unavailable", error)
                onTelemetry(StreamTelemetry(state = StreamConnectionState.OFFLINE, statusMessage = "WebRTC unavailable"))
                return@repeatOnLifecycle
            }

            try {
                var failedAttempts = 0
                val client = ZagrosHttpClient.okHttpClient(context)
                while (isActive) {
                    onTelemetry(StreamTelemetry())
                    val session = WebRtcSession(engine, view, client, streamId, camera.id) {
                        failedAttempts = 0
                        onTelemetry(it)
                    }
                    val failure = try {
                        session.start()
                        session.awaitFailure()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: RuntimeException) {
                        Log.w(TAG, "${camera.id} session initialization failed", error)
                        "WebRTC initialization failed"
                    } finally {
                        session.close()
                    }

                    val wait = ZagrosStreamPlayerManager.backoffSecondsForAttempt(failedAttempts++)
                    Log.w(TAG, "${camera.id} offline reason=$failure retrySeconds=$wait")
                    onTelemetry(StreamTelemetry(state = StreamConnectionState.OFFLINE, statusMessage = failure))
                    delay(wait * 1_000L)
                }
            } finally {
                engine.release()
            }
        }
    }
}

/** The active tiles share the native factory, network threads and EGL context. */
private class WebRtcEngine private constructor(context: Context) {
    private val egl = EglBase.create()
    val eglContext: EglBase.Context get() = egl.eglBaseContext
    val factory: PeerConnectionFactory = try {
        PeerConnectionFactory.builder()
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglContext))
            .createPeerConnectionFactory()
    } catch (error: Throwable) {
        egl.release()
        throw error
    }

    private var references = 0

    fun release() {
        references--
        if (references == 0) {
            active = null
            factory.dispose()
            egl.release()
        }
    }

    companion object {
        private var initialized = false
        private var active: WebRtcEngine? = null

        fun acquire(context: Context): WebRtcEngine {
            if (!initialized) {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions(),
                )
                initialized = true
            }
            return (active ?: WebRtcEngine(context).also { active = it }).also { it.references++ }
        }
    }
}

private data class VideoSize(val width: Int, val height: Int)

private class WebRtcTextureView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    private var renderer: EglRenderer? = null
    private var onFramePresented: (() -> Unit)? = null

    init {
        surfaceTextureListener = this
    }

    fun attach(renderer: EglRenderer, onFramePresented: () -> Unit) {
        this.renderer = renderer
        this.onFramePresented = onFramePresented
        surfaceTexture?.let { onSurfaceTextureAvailable(it, width, height) }
    }

    fun detach() {
        onFramePresented = null
        renderer = null
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        onSurfaceTextureSizeChanged(surface, width, height)
        renderer?.createEglSurface(surface)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        if (width > 0 && height > 0) renderer?.setLayoutAspectRatio(width.toFloat() / height)
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        onFramePresented?.invoke()
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        val frameRenderer = renderer ?: return true
        frameRenderer.releaseEglSurface(surface::release)
        return false
    }
}

private class WebRtcSession(
    private val engine: WebRtcEngine,
    private val surface: WebRtcTextureView,
    private val client: OkHttpClient,
    private val streamId: String,
    private val cameraId: String,
    private val onPlayback: (StreamTelemetry) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val failure = CompletableDeferred<String>()
    private val startedAt = SystemClock.elapsedRealtime()
    private val localCandidates = mutableListOf<String>()
    private val remoteCandidates = mutableListOf<IceCandidate>()
    @Volatile private var renderer: EglRenderer? = null
    private var peer: PeerConnection? = null
    private var socket: WebSocket? = null
    private var track: VideoTrack? = null
    private var offerSent = false
    private var answerReceived = false
    private var answerInstalled = false
    private var closed = false
    private var lastPresentedAt = 0L
    private var lastPresentedSize: VideoSize? = null
    private var firstPresentedAt = 0L
    private var presentedFrames = 0
    private var loggedStats = false
    @Volatile private var videoSize: VideoSize? = null

    private val sink = VideoSink { frame ->
        val width = frame.rotatedWidth
        val height = frame.rotatedHeight
        val size = videoSize
        if (size == null || size.width != width || size.height != height) videoSize = VideoSize(width, height)
        renderer?.onFrame(frame)
    }

    fun start() {
        val frameRenderer = EglRenderer("WebRTC-$cameraId").also { renderer = it }
        frameRenderer.init(engine.eglContext, EglBase.CONFIG_PLAIN, GlRectDrawer())
        frameRenderer.setErrorCallback { dispatch { fail("WebRTC rendering failed") } }
        surface.attach(frameRenderer, ::onFramePresented)

        val config = PeerConnection.RTCConfiguration(emptyList()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
        }
        val connection = checkNotNull(engine.factory.createPeerConnection(config, peerObserver))
        peer = connection
        connection.addTransceiver(
            MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
            RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY),
        )

        val url = LiveData.ZAGROS_SERVER_BASE.toHttpUrl().newBuilder()
            .addPathSegments("api/ws")
            .addQueryParameter("src", streamId)
            .build()
        socket = client.newWebSocket(Request.Builder().url(url).build(), socketListener)
    }

    suspend fun awaitFailure(): String {
        while (true) {
            withTimeoutOrNull(1_000L) { failure.await() }?.let { return it }
            val now = SystemClock.elapsedRealtime()
            if (lastPresentedAt == 0L && now - startedAt >= FIRST_FRAME_TIMEOUT_MS) {
                return if (answerInstalled) "No video frame" else "WebRTC connection timed out"
            }
            if (lastPresentedAt > 0L && now - lastPresentedAt >= STALL_TIMEOUT_MS) return "Video stalled"
            if (!loggedStats && firstPresentedAt > 0L && now - firstPresentedAt >= 5_000L) {
                loggedStats = true
                logPlaybackStats()
            }
        }
    }

    fun close() {
        closed = true
        main.removeCallbacksAndMessages(null)
        socket?.cancel()
        surface.detach()
        try {
            track?.removeSink(sink)
            peer?.dispose()
        } finally {
            renderer?.release()
            renderer = null
        }
    }

    private fun onFramePresented() {
        val size = videoSize ?: return
        lastPresentedAt = SystemClock.elapsedRealtime()
        presentedFrames++
        if (size == lastPresentedSize) return
        if (lastPresentedSize == null) {
            firstPresentedAt = lastPresentedAt
            Log.i(TAG, "$cameraId first_frame=${size.width}x${size.height} elapsedMs=${lastPresentedAt - startedAt}")
        }
        lastPresentedSize = size
        onPlayback(
            StreamTelemetry(
                state = StreamConnectionState.LIVE_WEBRTC,
                videoWidth = size.width,
                videoHeight = size.height,
                firstFrameRendered = true,
            ),
        )
    }

    private fun logPlaybackStats() {
        val presented = presentedFrames
        peer?.getStats(RTCStatsCollectorCallback { report ->
            val inbound = report.statsMap.values.firstOrNull {
                it.type == "inbound-rtp" && it.members["kind"] == "video"
            }?.members
            val codecId = inbound?.get("codecId") as? String
            val codec = codecId?.let { report.statsMap[it]?.members?.get("mimeType") }
            Log.i(
                TAG,
                "$cameraId presented=$presented decoded=${inbound?.get("framesDecoded")} " +
                    "codec=$codec decoder=${inbound?.get("decoderImplementation")}",
            )
        })
    }

    // Serialize native and WebSocket callbacks with lifecycle teardown on the UI thread.
    private fun dispatch(block: () -> Unit) {
        main.post { if (!closed && !failure.isCompleted) block() }
    }

    private fun fail(reason: String) {
        failure.complete(reason)
    }

    private fun send(type: String, value: String) {
        val payload = JSONObject().put("type", type).put("value", value)
        if (socket?.send(payload.toString()) != true && lastPresentedAt == 0L) {
            fail("WebRTC signaling closed")
        }
    }

    private fun createOffer() {
        val connection = peer ?: return
        connection.createOffer(object : WebRtcSdpObserver("WebRTC offer failed") {
            override fun onCreateSuccess(description: SessionDescription) = dispatch {
                connection.setLocalDescription(object : WebRtcSdpObserver("WebRTC local SDP failed") {
                    override fun onSetSuccess() = dispatch {
                        send("webrtc/offer", description.description)
                        offerSent = true
                        localCandidates.forEach { send("webrtc/candidate", it) }
                        localCandidates.clear()
                    }
                }, description)
            }
        }, MediaConstraints())
    }

    private fun handleSignal(text: String) {
        val message = try {
            JSONObject(text)
        } catch (_: JSONException) {
            fail("Invalid WebRTC signaling")
            return
        }
        val connection = peer ?: return
        val value = message.optString("value")
        when (message.optString("type")) {
            "webrtc/answer" -> if (!answerReceived && value.isNotBlank()) {
                answerReceived = true
                connection.setRemoteDescription(object : WebRtcSdpObserver("WebRTC remote SDP failed") {
                    override fun onSetSuccess() = dispatch {
                        answerInstalled = true
                        remoteCandidates.forEach { connection.addIceCandidate(it) }
                        remoteCandidates.clear()
                    }
                }, SessionDescription(SessionDescription.Type.ANSWER, value))
            }
            // The video-only offer has one media section, with mid "0".
            "webrtc/candidate" -> if (value.isNotBlank()) {
                val candidate = IceCandidate("0", 0, value)
                if (answerInstalled) connection.addIceCandidate(candidate) else remoteCandidates.add(candidate)
            }
            "error" -> fail(if ("404" in value) "Stream unavailable on Zagros" else "Zagros refused WebRTC")
        }
    }

    private val socketListener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) = dispatch { createOffer() }

        override fun onMessage(webSocket: WebSocket, text: String) = dispatch { handleSignal(text) }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
            dispatch { if (lastPresentedAt == 0L) fail("WebRTC signaling closed") }
        }

        override fun onFailure(webSocket: WebSocket, error: Throwable, response: Response?) = dispatch {
            if (lastPresentedAt == 0L) {
                Log.w(TAG, "$cameraId signaling error=${error.javaClass.simpleName} http=${response?.code}")
                fail(if (response?.code == 404) "Stream unavailable on Zagros" else "WebRTC signaling failed")
            }
        }
    }

    private val peerObserver = object : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate) = dispatch {
            if (offerSent) send("webrtc/candidate", candidate.sdp) else localCandidates.add(candidate.sdp)
        }

        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) = dispatch {
            if (state == PeerConnection.IceConnectionState.FAILED) fail("WebRTC media connection failed")
        }

        override fun onTrack(transceiver: RtpTransceiver) = dispatch {
            if (track == null) {
                // Own the track through the peer's retained receiver until disposing the peer.
                track = peer?.receivers?.firstNotNullOfOrNull { it.track() as? VideoTrack }
                track?.addSink(sink)
            }
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit
        override fun onAddStream(stream: MediaStream) = Unit
        override fun onRemoveStream(stream: MediaStream) = Unit
        override fun onDataChannel(channel: DataChannel) = Unit
        override fun onRenegotiationNeeded() = Unit
    }

    private open inner class WebRtcSdpObserver(private val failureMessage: String) : SdpObserver {
        override fun onCreateSuccess(description: SessionDescription) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String) = dispatch { fail(failureMessage) }
        override fun onSetFailure(error: String) = dispatch { fail(failureMessage) }
    }
}
