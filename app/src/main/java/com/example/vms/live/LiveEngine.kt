package com.example.vms.live

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin

object LiveEngine {
    fun getFormation(id: String): LiveFormation {
        return LiveData.LIVE_FORMATIONS.firstOrNull { it.id == id }
            ?: LiveData.LIVE_FORMATIONS.first { it.id == "2x2" }
    }

    fun fitSlotsToFormation(slots: List<String?>, formation: LiveFormation): List<String?> {
        val capacity = formation.cells.size
        val next = slots.take(capacity).toMutableList()
        while (next.size < capacity) {
            next.add(null)
        }
        return next
    }

    fun assignCameraToSlots(
        slots: List<String?>,
        cameraId: String,
        targetSlotIdx: Int? = null,
    ): Pair<List<String?>, Int> {
        val next = slots.toMutableList()
        val existingIdx = next.indexOf(cameraId)
        if (existingIdx >= 0 && targetSlotIdx == null) {
            return next to existingIdx
        }
        if (targetSlotIdx != null && targetSlotIdx in next.indices) {
            if (existingIdx >= 0 && existingIdx != targetSlotIdx) {
                next[existingIdx] = null
            }
            next[targetSlotIdx] = cameraId
            return next to targetSlotIdx
        }
        val emptyIdx = next.indexOfFirst { it == null }
        val idx = if (emptyIdx >= 0) emptyIdx else max(0, next.lastIndex)
        if (next.isNotEmpty()) {
            next[idx] = cameraId
        }
        return next to idx
    }

    fun isLayoutDirty(
        activeLayout: LiveLayout?,
        currentFormationId: String,
        currentSlots: List<String?>,
    ): Boolean {
        if (activeLayout == null) return currentSlots.any { it != null }
        if (activeLayout.formationId != currentFormationId) return true
        val expected = fitSlotsToFormation(activeLayout.cameraIds, getFormation(activeLayout.formationId))
        if (expected.size != currentSlots.size) return true
        return expected.indices.any { expected[it] != currentSlots[it] }
    }

    fun applyPtzPanTilt(state: PtzState, dx: Int, dy: Int): PtzState {
        val step = 4.0 + state.velocity * 1.4
        return state.copy(
            pan = clamp(round((state.pan + dx * step) * 10.0) / 10.0, -180.0, 180.0),
            tilt = clamp(round((state.tilt + dy * step * 0.65) * 10.0) / 10.0, -45.0, 45.0),
        )
    }

    fun applyPtzZoom(state: PtzState, dz: Int): PtzState {
        val step = 0.2 + state.velocity * 0.04
        return state.copy(
            zoom = clamp(round((state.zoom + dz * step) * 100.0) / 100.0, 1.0, 8.0),
        )
    }

    fun applyPtzIris(state: PtzState, delta: Int): PtzState {
        return state.copy(iris = (state.iris + delta * 5).coerceIn(0, 100))
    }

    fun applyPtzFocus(state: PtzState, delta: Int): PtzState {
        return state.copy(focus = (state.focus + delta * 5).coerceIn(0, 100))
    }

    fun computeCameraMbps(camera: LiveCamera, tick: Int, quality: StreamQuality): Double {
        if (!camera.online) return 0.0
        val seed = camera.id.fold(0) { acc, c -> acc * 31 + c.code }
        val wave = sin(tick * 0.45 + seed * 0.37) * 0.22 + sin(tick * 0.19 + seed) * 0.12
        val base = if (quality == StreamQuality.Sub) camera.baseMbps * 0.35 else camera.baseMbps
        return max(0.2, round((base * (1.0 + wave)) * 10.0) / 10.0)
    }

    fun formatCompactResolution(resolution: String): String {
        return when {
            resolution.startsWith("3840") -> "4K"
            resolution.startsWith("2560") || resolution.startsWith("2688") -> "2K"
            resolution.startsWith("1920") -> "1080p"
            resolution.startsWith("1280") -> "720p"
            else -> resolution
        }
    }

    fun formatResolutionFromSize(width: Int, height: Int, isSolo: Boolean): String? {
        if (width <= 0 || height <= 0) return null
        if (isSolo) return "${width}×${height}"
        return when {
            width >= 3840 -> "4K"
            width >= 2560 -> "2K"
            width >= 1920 -> "1080p"
            width >= 1280 -> "720p"
            else -> "SD"
        }
    }

    private val liveClockFormat = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm:ss", Locale.US)
    }

    private val soloDateTimeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    }

    fun formatLiveClock(nowMs: Long = System.currentTimeMillis()): String {
        return liveClockFormat.get()!!.format(Date(nowMs))
    }

    fun formatSoloDateTime(nowMs: Long = System.currentTimeMillis()): String {
        return soloDateTimeFormat.get()!!.format(Date(nowMs))
    }

    private fun clamp(v: Double, lo: Double, hi: Double): Double = max(lo, min(hi, v))
}
