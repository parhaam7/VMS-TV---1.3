package com.example.vms.live

import androidx.annotation.DrawableRes

data class FormationCell(
    val colStart: Int,
    val colSpan: Int,
    val rowStart: Int,
    val rowSpan: Int,
)

data class LiveFormation(
    val id: String,
    val label: String,
    val cols: Int,
    val rows: Int,
    val cells: List<FormationCell>,
)

data class LiveCamera(
    val id: String,
    val name: String,
    val zone: String,
    val directory: String,
    @DrawableRes val localDrawableRes: Int? = null,
    val imageUrl: String? = null,
    val streamBase: String? = null,
    val streamId: String? = null,
    val subStreamId: String? = null,
    val mobileStreamId: String? = null,
    val rtspUrl: String? = null,
    val ip: String? = null,
    val isLiveStream: Boolean = false,
    val online: Boolean = true,
    val hasAacAudio: Boolean = false,
    val ptz: Boolean = false,
    val favourite: Boolean = false,
    val recent: Boolean = false,
    val baseMbps: Double = 3.0,
    val resolution: String = "1920×1080",
    val fps: Int = 25,
) {
    /**
     * Resolves the go2rtc stream UUID per Android TV MediaCodec decoder policy:
     * - Grid mode defaults to Sub-Stream UUID (when available) to keep 6 simultaneous tiles within hardware limits.
     * - Solo Fullscreen or explicit MAIN selection upgrades to the Main HD/2K/4K UUID.
     */
    fun resolveUuid(quality: StreamQuality, isSoloFullscreen: Boolean): String? {
        val main = streamId ?: return null
        return if (isSoloFullscreen || quality == StreamQuality.Main || subStreamId == null) {
            main
        } else {
            subStreamId
        }
    }

    /**
     * Tier 1 (Primary): RTSP over TCP via Zagros gateway.
     * Uses ?video=h264 to strip incompatible L16/8000 PCM and PCMA/16000 audio tracks,
     * and requests ?video=h264&audio=aac only when explicitly unmuted in Solo Fullscreen on AAC-capable cameras.
     */
    fun resolveRtspUrl(
        quality: StreamQuality,
        isSoloFullscreen: Boolean,
        withAudio: Boolean = false,
    ): String? {
        val uuid = resolveUuid(quality, isSoloFullscreen) ?: return null
        val query = if (withAudio && isSoloFullscreen && hasAacAudio) {
            "video=h264&audio=aac"
        } else {
            "video=h264"
        }
        return "${LiveData.ZAGROS_RTSP_BASE}/$uuid?$query"
    }

    /**
     * Tier 2 (Fallback 1): fMP4 LL-HLS over HTTPS with mandatory &mp4=h264 parameter.
     */
    fun resolveHlsUrl(quality: StreamQuality, isSoloFullscreen: Boolean): String? {
        val uuid = resolveUuid(quality, isSoloFullscreen) ?: return null
        val base = streamBase ?: LiveData.ZAGROS_SERVER_BASE
        return "$base/api/stream.m3u8?src=$uuid&mp4=h264"
    }

    /**
     * Tier 3 (Fallback 2): Progressive HTTP fMP4 over HTTPS.
     */
    fun resolveMp4Url(quality: StreamQuality, isSoloFullscreen: Boolean): String? {
        val uuid = resolveUuid(quality, isSoloFullscreen) ?: return null
        val base = streamBase ?: LiveData.ZAGROS_SERVER_BASE
        return "$base/api/stream.mp4?src=$uuid"
    }

    /**
     * Tier 4 (Poster / Snapshot Fallback): JPEG frame over HTTPS via Zagros gateway.
     */
    fun resolveSnapshotUrl(
        quality: StreamQuality = StreamQuality.Main,
        isSoloFullscreen: Boolean = true,
    ): String? {
        val uuid = resolveUuid(quality, isSoloFullscreen) ?: return imageUrl
        val base = streamBase ?: LiveData.ZAGROS_SERVER_BASE
        return "$base/api/frame.jpeg?src=$uuid"
    }
}

data class LiveLayout(
    val id: String,
    val name: String,
    val formationId: String,
    val cameraIds: List<String>,
    val pinned: Boolean = false,
    val showDetails: Boolean = true,
    val isRealLive: Boolean = false,
)

data class ScheduleStep(
    val layoutId: String,
    val durationSec: Int,
)

data class LiveSchedule(
    val id: String,
    val name: String,
    val steps: List<ScheduleStep>,
)

enum class AiEventCategory(val key: String, val label: String) {
    All("all", "All"),
    Face("face", "Face"),
    Vehicle("vehicle", "Vehicle"),
    Ppe("ppe", "PPE"),
    Fire("fire", "Fire"),
    Other("other", "Other"),
}

data class LiveAiEvent(
    val id: String,
    val cameraId: String,
    val cameraName: String,
    val category: AiEventCategory,
    val title: String,
    val detail: String,
    val confidence: Int,
    val timestamp: String,
    val read: Boolean,
)

data class PtzState(
    val pan: Double = 0.0,
    val tilt: Double = 0.0,
    val zoom: Double = 1.0,
    val iris: Int = 50,
    val focus: Int = 50,
    val velocity: Int = 5,
)

data class PtzPreset(
    val id: String,
    val name: String,
    val pan: Double,
    val tilt: Double,
    val zoom: Double,
)

data class PtzTour(
    val id: String,
    val name: String,
    val presetIds: List<String>,
    val dwellSec: Int,
)

enum class LivePanelView {
    Sources,
    Schedules,
    Ai,
    Ptz,
}

enum class LiveSourceTab {
    Layouts,
    Cameras,
}

enum class CameraFilter(val label: String) {
    All("All"),
    Favourites("Favourites"),
    Recent("Recent"),
}

enum class PtzSubTab(val label: String) {
    Controller("Controller"),
    Presets("Presets"),
    Tours("Tours"),
}

enum class StreamQuality(val label: String) {
    Main("Main"),
    Sub("Sub"),
}
