package com.example.vms.playback

import java.util.Calendar
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object PlaybackEngine {
    const val MAX_TILES = 16

    private val MONTH_NAMES = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )
    private val SHORT_MONTHS = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )
    private val SHORT_WEEKDAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

    fun pad2(n: Int): String = n.toString().padStart(2, '0')

    fun toMinutes(t: VmsTime): Int = t.hour * 60 + t.minute

    fun toSeconds(t: VmsTime): Double = t.hour * 3600.0 + t.minute * 60.0

    fun formatTimeHM(t: VmsTime): String = "${pad2(t.hour)}:${pad2(t.minute)}"

    fun formatSecondsHMS(totalSec: Double): String {
        val clamped = max(0, floor(totalSec).toInt())
        val h = (clamped / 3600) % 24
        val m = (clamped % 3600) / 60
        val s = clamped % 60
        return "${pad2(h)}:${pad2(m)}:${pad2(s)}"
    }

    fun formatDateIso(d: VmsDate): String = "${d.year}-${pad2(d.month + 1)}-${pad2(d.day)}"

    fun formatDateHuman(d: VmsDate): String {
        val cal = Calendar.getInstance().apply {
            set(d.year, d.month, d.day, 12, 0, 0)
        }
        val wd = SHORT_WEEKDAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val mon = SHORT_MONTHS[d.month.coerceIn(0, 11)]
        return "$wd, ${d.day} $mon ${d.year}"
    }

    fun formatMonthYear(year: Int, month: Int): String = "${MONTH_NAMES[month.coerceIn(0, 11)]} $year"

    fun formatDurationHuman(totalMinutes: Int): String {
        if (totalMinutes <= 0) return "0 min"
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "$m min"
        }
    }

    fun isDateAfter(a: VmsDate, b: VmsDate): Boolean {
        if (a.year != b.year) return a.year > b.year
        if (a.month != b.month) return a.month > b.month
        return a.day > b.day
    }

    fun isSameDate(a: VmsDate, b: VmsDate): Boolean {
        return a.year == b.year && a.month == b.month && a.day == b.day
    }

    fun buildCalendarDays(year: Int, month: Int): List<VmsDate?> {
        val cal = Calendar.getInstance().apply {
            set(year, month, 1, 12, 0, 0)
        }
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sun
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<VmsDate?>()
        repeat(firstDayOfWeek) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(VmsDate(year, month, day))
        }
        return cells
    }

    fun computeGridDimensions(tileCount: Int): Pair<Int, Int> {
        if (tileCount <= 1) return 1 to 1
        val cols = ceil(sqrt(tileCount.toDouble())).toInt()
        val rows = ceil(tileCount.toDouble() / cols).toInt()
        return cols to rows
    }

    fun buildTilesForLayout(preset: PlaybackLayoutPreset): List<PlaybackTile> {
        val count = preset.cameraCount.coerceIn(1, MAX_TILES)
        val baseId = 1000 + preset.index * 100
        return List(count) { i ->
            PlaybackTile(
                id = baseId + i + 1,
                name = "${preset.name} · Cam ${i + 1}",
                path = preset.name,
                seed = (preset.index + 1) * 37 + (i + 1) * 19,
            )
        }
    }

    fun computeMotionValue(seed: Int, tSec: Double): Double {
        val v = 30.0 +
            26.0 * sin(tSec * 0.22 + seed * 0.7) +
            18.0 * sin(tSec * 0.51 + seed * 1.9) +
            14.0 * sin(tSec * 1.07 + seed * 0.3)
        return max(4.0, min(98.0, v))
    }

    fun computeMotionSamples(seed: Int, currentSec: Double, sampleCount: Int = 26): List<Double> {
        val windowSec = 60.0
        val start = currentSec - windowSec * 0.72
        return List(sampleCount) { i ->
            val t = start + (i.toDouble() / (sampleCount - 1)) * windowSec
            computeMotionValue(seed, t)
        }
    }

    fun formatRateLabel(rate: Double): String {
        return if (rate == floor(rate)) "${rate.toInt()}×" else "${rate}×"
    }

    fun computeDurationMinutes(from: VmsTime, to: VmsTime): Int = toMinutes(to) - toMinutes(from)

    fun nextRate(current: Double): Double {
        val idx = PlaybackData.PLAYBACK_RATES.indexOfFirst { abs(it - current) < 0.001 }
        val nextIdx = if (idx < 0) 2 else (idx + 1) % PlaybackData.PLAYBACK_RATES.size
        return PlaybackData.PLAYBACK_RATES[nextIdx]
    }

    fun clampPlaybackTime(currentSec: Double, range: TimeRange): Double {
        val minSec = toSeconds(range.from)
        val maxSec = toSeconds(range.to)
        return max(minSec, min(maxSec, currentSec))
    }

    fun motionPercentAt(seed: Int, currentSec: Double): Int {
        return computeMotionValue(seed, currentSec).roundToInt()
    }
}
