package com.example.vms.reports

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.VmsColors
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

data class AiReportEngineDef(
    val id: String,
    val name: String,
    val shortName: String,
    val model: String,
    val color: Color,
    val weight: Int,
)

data class AiReportCameraDef(
    val id: String,
    val name: String,
    val zone: String,
    val online: Boolean,
    val engines: List<String>,
)

data class AiTimeWindow(
    val id: String,
    val label: String,
    val windowLabel: String,
    val minutes: Int,
)

data class AiPlate(
    val n2: String,
    val letter: String,
    val n3: String,
    val region: String,
)

data class AiReportEvent(
    val id: String,
    val seq: Int,
    val engineId: String,
    val cameraId: String,
    val cameraName: String,
    val zone: String,
    val ts: Long,
    val conf: Int,
    val sev: Int, // 1=Low, 2=Medium, 3=High, 4=Critical
    val count: Int,
    val label: String,
    val subject: String?,
    val initials: String,
    val group: String,
    val access: String,
    val plate: AiPlate?,
    val vehicleMake: String,
    val vehicleColor: String,
    val vehicleColorHex: Long,
    val registered: Boolean,
    val itemName: String,
    val itemCategory: String,
    val dur: Int,
    val missing: List<String>,
    val areaName: String,
    val areaEvent: String,
    val ruleName: String,
    val objClass: String,
    val dir: String,
    val fireKind: String,
    val fireArea: Double,
    val fireSpread: String,
)

enum class AiGroupBy(val label: String) {
    Engine("By Engine"),
    Camera("By Camera"),
}

sealed interface AiReportDrilldown {
    data class ByEngine(val engineId: String) : AiReportDrilldown
    data class ByCamera(val cameraId: String) : AiReportDrilldown
}

data class AiOverviewRow(
    val key: String,
    val title: String,
    val subtitle: String,
    val accentColor: Color,
    val engineId: String?,
    val cameraOnline: Boolean?,
    val count: Int,
    val alerts: Int,
    val avgConf: Int,
    val contextLabel: String,
    val lastTs: Long,
    val latestEvent: AiReportEvent?,
)

private data class AiPerson(
    val name: String,
    val initials: String,
    val group: String,
    val access: String,
)

private data class AiVehicleSpec(
    val make: String,
    val colorName: String,
    val colorHex: Long,
)

object AiReportsEngine {
    val ENGINES: List<AiReportEngineDef> = listOf(
        AiReportEngineDef("face", "Face Recognition", "Face", "FaceMatch 4.2", VmsColors.EngineFace, 22),
        AiReportEngineDef("vehicle", "Vehicle & Plate", "Vehicle", "ANPR Pro 3.1", VmsColors.EngineVehicle, 19),
        AiReportEngineDef("object", "Object Detection", "Object", "ObjectSense 5.0", VmsColors.EngineObject, 21),
        AiReportEngineDef("ppe", "PPE Compliance", "PPE", "SafeGear 2.3", VmsColors.EnginePpe, 14),
        AiReportEngineDef("area", "Restricted Area", "Restricted Area", "ZoneGuard 3.4", VmsColors.EngineArea, 10),
        AiReportEngineDef("count", "Object Counting", "Counting", "LineCount 2.1", VmsColors.EngineCount, 10),
        AiReportEngineDef("fire", "Fire & Smoke", "Fire", "FlameWatch 2.7", VmsColors.EngineFire, 4),
    )

    val ENGINE_BY_ID: Map<String, AiReportEngineDef> = ENGINES.associateBy { it.id }

    val CAMERAS: List<AiReportCameraDef> = listOf(
        AiReportCameraDef("dn-94", "Open Space North", "Dide Negar Main", true, listOf("face", "object", "count")),
        AiReportCameraDef("dn-95", "Dev-Hall 2", "Dide Negar Main", true, listOf("face", "object", "fire")),
        AiReportCameraDef("dn-98", "Main Workspace", "Dide Negar Main", true, listOf("face", "object", "ppe", "count")),
        AiReportCameraDef("dn-96", "Modiriat Corridor", "Dide Negar Main", true, listOf("face", "area", "count")),
        AiReportCameraDef("dn-88", "Building Stairwell", "Dide Negar Main", true, listOf("face", "area", "fire")),
        AiReportCameraDef("dn-60", "Exterior · Camera 01", "Dide Negar Main", true, listOf("vehicle", "object", "area", "count")),
        AiReportCameraDef("site-gate3", "Gate 3 · Entry", "Perimeter", true, listOf("vehicle", "face", "area", "count")),
        AiReportCameraDef("site-dock1", "Loading Bay 1", "Warehouse", true, listOf("vehicle", "ppe", "object", "fire", "count")),
    )

    val CAMERA_BY_ID: Map<String, AiReportCameraDef> = CAMERAS.associateBy { it.id }

    val TIME_WINDOWS: List<AiTimeWindow> = listOf(
        AiTimeWindow("1h", "1H", "Last hour", 60),
        AiTimeWindow("24h", "24H", "Last 24 hours", 1440),
        AiTimeWindow("7d", "7D", "Last 7 days", 10080),
    )

    val SEV_LABELS = listOf("", "Low", "Medium", "High", "Critical")

    private val PEOPLE = listOf(
        AiPerson("Nima Rahimi", "NR", "Engineering", "Granted"),
        AiPerson("Sara Karimi", "SK", "Management", "Granted"),
        AiPerson("Amir Hosseini", "AH", "Operations", "Granted"),
        AiPerson("Leila Moradi", "LM", "Engineering", "Granted"),
        AiPerson("Reza Azizi", "RA", "Security", "Granted"),
        AiPerson("Mina Safari", "MS", "Engineering", "Granted"),
        AiPerson("Kaveh Tehrani", "KT", "Contractors", "Denied"),
        AiPerson("Elham Naderi", "EN", "Operations", "Granted"),
        AiPerson("Babak Sadeghi", "BS", "Contractors", "Denied"),
        AiPerson("Parisa Ghasemi", "PG", "Management", "Granted"),
        AiPerson("Omid Farhadi", "OF", "Operations", "Granted"),
        AiPerson("Shirin Alavi", "SA", "Security", "Granted"),
    )

    private val VEHICLES = listOf(
        AiVehicleSpec("Peugeot 206", "White", 0xFFE4E4EC),
        AiVehicleSpec("Samand LX", "Silver", 0xFFA6AAB4),
        AiVehicleSpec("Kia Cerato", "Black", 0xFF555864),
        AiVehicleSpec("Mazda 3", "Grey", 0xFF7D8290),
        AiVehicleSpec("Hyundai Sonata", "Blue", 0xFF4B7BE5),
        AiVehicleSpec("Toyota Hilux", "White", 0xFFE4E4EC),
        AiVehicleSpec("BMW M3", "Red", 0xFFEF5350),
        AiVehicleSpec("Renault Duster", "Grey", 0xFF7D8290),
    )

    private val PLATE_LETTERS = listOf("ب", "ج", "د", "س", "ص", "ل", "م", "ن", "ه", "ی")
    private val PLATE_REGIONS = listOf("11", "22", "33", "53", "63", "77", "88")
    private val PPE_ITEMS = listOf("Hard hat", "Hi-vis vest", "Safety goggles", "Gloves")

    private val AREA_ZONES = mapOf(
        "dn-96" to "Modiriat Restricted Wing",
        "dn-88" to "Roof Access Stairwell",
        "dn-60" to "Exterior Perimeter Line",
        "site-gate3" to "Staff Gate 3 Airlock",
        "site-dock1" to "Hazmat Loading Bay",
    )

    private val COUNT_LINES = mapOf(
        "dn-94" to "Open Space Entry Line",
        "dn-98" to "Main Workspace Flow",
        "dn-96" to "Corridor Foot Traffic",
        "dn-60" to "Exterior Driveway Count",
        "site-gate3" to "Gate 3 Entry Count",
        "site-dock1" to "Loading Bay Arrivals",
    )

    // Exact JS Mulberry32 PRNG
    class Mulberry32(seed: Int) {
        private var a: Int = seed

        fun nextDouble(): Double {
            a = a + 1831565813
            var t = (a xor (a ushr 15)) * (1 or a)
            t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
            val u = (t xor (t ushr 14)).toUInt().toDouble()
            return u / 4294967296.0
        }
    }

    private fun <T> pick(rnd: Mulberry32, list: List<T>): T {
        val idx = floor(rnd.nextDouble() * list.size).toInt().coerceIn(0, list.lastIndex)
        return list[idx]
    }

    private fun rint(rnd: Mulberry32, lo: Int, hi: Int): Int {
        return lo + floor(rnd.nextDouble() * (hi - lo + 1)).toInt()
    }

    fun weightedEngine(rnd: Mulberry32): String {
        val total = ENGINES.sumOf { it.weight }
        var x = rnd.nextDouble() * total
        for (eng in ENGINES) {
            x -= eng.weight
            if (x < 0) return eng.id
        }
        return ENGINES.first().id
    }

    fun buildEvent(
        seq: Int,
        engineId: String,
        ts: Long,
        rnd: Mulberry32,
        forcedCameraId: String? = null,
    ): AiReportEvent {
        val eligibleCams = CAMERAS.filter { engineId in it.engines }
        val forcedCam = forcedCameraId?.let { CAMERA_BY_ID[it] }
        val cam = forcedCam ?: pick(rnd, eligibleCams.ifEmpty { CAMERAS })

        var conf = rint(rnd, 78, 98)
        var sev = 1
        var count = 0
        var label = ""
        var subject: String? = null
        var initials = "?"
        var group = ""
        var access = ""
        var plate: AiPlate? = null
        var vehicleMake = ""
        var vehicleColor = ""
        var vehicleColorHex = 0xFFA6AAB4L
        var registered = false
        var itemName = ""
        var itemCategory = ""
        var dur = 0
        var missing = emptyList<String>()
        var areaName = ""
        var areaEvent = ""
        var ruleName = ""
        var objClass = ""
        var dir = ""
        var fireKind = ""
        var fireArea = 0.0
        var fireSpread = ""

        when (engineId) {
            "face" -> {
                val known = rnd.nextDouble() < 0.74
                if (known) {
                    val person = pick(rnd, PEOPLE)
                    subject = person.name
                    initials = person.initials
                    group = person.group
                    access = person.access
                    conf = rint(rnd, 85, 99)
                    sev = if (access == "Denied") {
                        if (rnd.nextDouble() < 0.35) 4 else 3
                    } else 1
                    label = if (access == "Denied") {
                        "${person.name} · Access denied"
                    } else {
                        "${person.name} · ${person.group}"
                    }
                } else {
                    conf = rint(rnd, 68, 89)
                    sev = 2
                    access = "Unknown"
                    label = "Unknown face detected"
                }
                dur = rint(rnd, 2, 9)
            }

            "vehicle" -> {
                val veh = pick(rnd, VEHICLES)
                vehicleMake = veh.make
                vehicleColor = veh.colorName
                vehicleColorHex = veh.colorHex
                plate = AiPlate(
                    n2 = rint(rnd, 11, 98).toString(),
                    letter = pick(rnd, PLATE_LETTERS),
                    n3 = rint(rnd, 112, 989).toString(),
                    region = pick(rnd, PLATE_REGIONS),
                )
                registered = rnd.nextDouble() < 0.72
                if (registered) {
                    val owner = pick(rnd, PEOPLE)
                    subject = owner.name
                    initials = owner.initials
                    group = owner.group
                    sev = if (owner.access == "Denied") 3 else 1
                } else {
                    sev = if (rnd.nextDouble() < 0.35) 3 else 2
                }
                conf = rint(rnd, 82, 99)
                dur = rint(rnd, 3, 12)
                label = "$vehicleColor $vehicleMake · ${if (registered) subject else "Unregistered"}"
            }

            "fire" -> {
                val flame = rnd.nextDouble() < 0.42
                fireKind = if (flame) "Flame" else "Smoke"
                fireSpread = if (flame) {
                    pick(rnd, listOf("Moderate", "Fast", "Fast"))
                } else {
                    pick(rnd, listOf("Slow", "Slow", "Moderate"))
                }
                fireArea = ((rnd.nextDouble() * 4.2 + 0.5) * 10.0).roundToInt() / 10.0
                conf = rint(rnd, 76, 97)
                sev = if (flame) 4 else if (rnd.nextDouble() < 0.6) 3 else 2
                dur = rint(rnd, 18, 210)
                label = "$fireKind detected · $fireArea m² ($fireSpread)"
            }

            "object" -> {
                val items = listOf(
                    Triple("Unattended bag", "Personal item", 2),
                    Triple("Cardboard package", "Packaging", 1),
                    Triple("Power drill", "Tool", 1),
                    Triple("Angle grinder", "Tool", 2),
                    Triple("Crowbar", "Tool", 3),
                    Triple("Ladder", "Tool", 1),
                    Triple("Drone overhead", "Electronics", 3),
                    Triple("Welding torch", "Tool", 3),
                )
                val chosen = pick(rnd, items)
                itemName = chosen.first
                itemCategory = chosen.second
                sev = chosen.third
                conf = rint(rnd, 76, 98)
                dur = rint(rnd, 14, 340)
                label = "$itemName · $itemCategory"
            }

            "ppe" -> {
                val known = rnd.nextDouble() < 0.75
                if (known) {
                    val person = pick(rnd, PEOPLE)
                    subject = person.name
                    initials = person.initials
                    group = person.group
                }
                val missCount = if (rnd.nextDouble() < 0.64) 1 else if (rnd.nextDouble() < 0.86) 2 else 3
                val shuffled = PPE_ITEMS.sortedBy { rnd.nextDouble() }
                missing = shuffled.take(missCount)
                conf = rint(rnd, 78, 97)
                sev = if (missCount >= 2) 3 else 2
                dur = rint(rnd, 6, 95)
                label = if (missCount == 1) {
                    "No ${missing[0].lowercase(Locale.US)}"
                } else {
                    "$missCount PPE items missing"
                }
            }

            "area" -> {
                val evs = listOf("Intrusion" to 4, "Loitering" to 2, "Tailgating" to 3)
                val chosen = pick(rnd, evs)
                areaEvent = chosen.first
                areaName = AREA_ZONES[cam.id] ?: "Restricted Zone A"
                val known = rnd.nextDouble() < 0.55
                if (known) {
                    val person = pick(rnd, PEOPLE)
                    subject = person.name
                    initials = person.initials
                    group = person.group
                }
                dur = when (areaEvent) {
                    "Loitering" -> rint(rnd, 65, 320)
                    "Tailgating" -> rint(rnd, 3, 9)
                    else -> rint(rnd, 10, 68)
                }
                sev = if (areaEvent == "Intrusion") {
                    if (known) 3 else 4
                } else chosen.second
                conf = rint(rnd, 80, 98)
                label = "$areaEvent · $areaName"
            }

            else -> {
                val clsPool = when (cam.id) {
                    "dn-60", "site-gate3" -> listOf("Vehicles", "Persons")
                    "site-dock1" -> listOf("Trucks", "Persons")
                    else -> listOf("Persons", "Visitors")
                }
                objClass = pick(rnd, clsPool)
                ruleName = COUNT_LINES[cam.id] ?: "Main Counting Line"
                dir = if (rnd.nextDouble() < 0.54) "Entering" else "Leaving"
                count = rint(rnd, 4, 34)
                conf = rint(rnd, 88, 99)
                sev = if (count >= 30) 2 else 1
                label = "$count ${objClass.lowercase(Locale.US)} · $dir ($ruleName)"
            }
        }

        return AiReportEvent(
            id = "ai-$seq",
            seq = seq,
            engineId = engineId,
            cameraId = cam.id,
            cameraName = cam.name,
            zone = cam.zone,
            ts = ts,
            conf = conf,
            sev = sev,
            count = count,
            label = label,
            subject = subject,
            initials = initials,
            group = group,
            access = access,
            plate = plate,
            vehicleMake = vehicleMake,
            vehicleColor = vehicleColor,
            vehicleColorHex = vehicleColorHex,
            registered = registered,
            itemName = itemName,
            itemCategory = itemCategory,
            dur = dur,
            missing = missing,
            areaName = areaName,
            areaEvent = areaEvent,
            ruleName = ruleName,
            objClass = objClass,
            dir = dir,
            fireKind = fireKind,
            fireArea = fireArea,
            fireSpread = fireSpread,
        )
    }

    fun createInitialEvents(nowMs: Long = System.currentTimeMillis()): Pair<List<AiReportEvent>, Int> {
        val rnd = Mulberry32(20261205)
        val events = mutableListOf<AiReportEvent>()
        var seq = 1000
        for (i in 0 until 42) {
            val offsetMs = floor(rnd.nextDouble() * 58 * 60_000L).toLong() + 3_000L
            val engineId = if (i < ENGINES.size) ENGINES[i].id else weightedEngine(rnd)
            events.add(buildEvent(++seq, engineId, nowMs - offsetMs, rnd))
        }
        for (i in 0 until 168) {
            val offsetMs = (60 + floor(rnd.nextDouble().pow(1.35) * 1380).toLong()) * 60_000L
            events.add(buildEvent(++seq, weightedEngine(rnd), nowMs - offsetMs, rnd))
        }
        for (i in 0 until 240) {
            val offsetMs = (1440 + floor(rnd.nextDouble().pow(1.4) * 8640).toLong()) * 60_000L
            events.add(buildEvent(++seq, weightedEngine(rnd), nowMs - offsetMs, rnd))
        }
        events.sortByDescending { it.ts }
        return events to seq
    }

    private val clockFormat = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm:ss", Locale.US)
    }

    private val integerFormat = ThreadLocal.withInitial {
        NumberFormat.getIntegerInstance(Locale.US)
    }

    fun formatClock(ts: Long): String {
        if (ts <= 0L) return "—"
        return clockFormat.get()!!.format(Date(ts))
    }

    fun formatDur(sec: Int): String {
        if (sec <= 0) return "—"
        if (sec < 60) return "${sec}s"
        val m = sec / 60
        val s = sec % 60
        return if (s > 0) "${m}m ${s}s" else "${m}m"
    }

    fun formatAgo(ts: Long, nowMs: Long): String {
        if (ts <= 0L) return "—"
        val diffSec = max(0L, (nowMs - ts) / 1000L)
        if (diffSec < 4L) return "Just now"
        if (diffSec < 60L) return "${diffSec}s ago"
        val diffMin = diffSec / 60L
        if (diffMin < 60L) return "${diffMin}m ago"
        val diffHr = diffMin / 60L
        if (diffHr < 24L) return "${diffHr}h ago"
        return "${diffHr / 24L}d ago"
    }

    fun formatCount(n: Int): String = integerFormat.get()!!.format(n)

    fun topKey(map: Map<String, Int>): String {
        return map.entries.maxByOrNull { it.value }?.key ?: "—"
    }

    fun buildOverviewRows(
        windowEvents: List<AiReportEvent>,
        groupBy: AiGroupBy,
    ): List<AiOverviewRow> {
        return if (groupBy == AiGroupBy.Engine) {
            ENGINES.map { eng ->
                val list = windowEvents.filter { it.engineId == eng.id }
                val alerts = list.count { it.sev >= 3 }
                val avgConf = if (list.isNotEmpty()) {
                    (list.sumOf { it.conf }.toDouble() / list.size).roundToInt()
                } else 0
                val camCounts = list.groupingBy { it.cameraName }.eachCount()
                val latest = list.firstOrNull()
                AiOverviewRow(
                    key = eng.id,
                    title = eng.name,
                    subtitle = eng.model,
                    accentColor = eng.color,
                    engineId = eng.id,
                    cameraOnline = null,
                    count = list.size,
                    alerts = alerts,
                    avgConf = avgConf,
                    contextLabel = topKey(camCounts),
                    lastTs = latest?.ts ?: 0L,
                    latestEvent = latest,
                )
            }.sortedWith(compareByDescending<AiOverviewRow> { it.count }.thenBy { it.key })
        } else {
            CAMERAS.map { cam ->
                val list = windowEvents.filter { it.cameraId == cam.id }
                val alerts = list.count { it.sev >= 3 }
                val avgConf = if (list.isNotEmpty()) {
                    (list.sumOf { it.conf }.toDouble() / list.size).roundToInt()
                } else 0
                val engCounts = list.groupingBy { it.engineId }.eachCount()
                val topEngId = engCounts.entries.maxByOrNull { it.value }?.key
                val topEng = topEngId?.let { ENGINE_BY_ID[it] }
                val latest = list.firstOrNull()
                AiOverviewRow(
                    key = cam.id,
                    title = cam.name,
                    subtitle = cam.zone,
                    accentColor = topEng?.color ?: VmsColors.PrimaryBright,
                    engineId = null,
                    cameraOnline = cam.online,
                    count = list.size,
                    alerts = alerts,
                    avgConf = avgConf,
                    contextLabel = topEng?.shortName ?: "—",
                    lastTs = latest?.ts ?: 0L,
                    latestEvent = latest,
                )
            }.sortedWith(compareByDescending<AiOverviewRow> { it.count }.thenBy { it.key })
        }
    }
}
