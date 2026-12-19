package com.example.model

import androidx.compose.runtime.Immutable

enum class BlockType { ACADEMIC, HOSTEL }

enum class BlockStatus { NORMAL, LOW_PF, ALERT, GRACE }

enum class LogSeverity { ALERT, WARNING, OK, VERIFIED }

enum class VerificationMode { CATEGORY, BLOCK_OFF, FIX }

enum class VerificationVerdict { EMPTY, OCCUPIED, AUTHORIZED, FAULTY }

enum class CameraViewPreset { OVERVIEW, GROUND, TOP, TRANSFORMER, BLOCK, INSIDE }

enum class PopupKind { WASTE_ALERT, GRACE_STARTED, LOW_PF, OVERLOAD, VERIFIED, INFO }

enum class DeviceKind(val prefix: String, val label: String, val categoryIndex: Int) {
    LIGHT("L", "Light", 0),
    FAN("F", "Fan", 1),
    AC("A", "AC", 2),
    PC("P", "PC", 3),
}

enum class AppDestination(val label: String) {
    CAMPUS("Campus"),
    DASHBOARD("Blocks"),
    CONTROLS("Controls"),
    ALERTS("Alerts"),
}

@Immutable
data class BlockConfig(
    val id: String,
    val name: String,
    val camPrefix: String,
    val rooms: List<String>,
    val roomNumbers: List<String>,
    val counts: List<Int>, // Lights, Fans, ACs, Lab PCs
    val type: BlockType,
    val floors: Int,
    val x: Float,
    val z: Float,
    val facadeHex: Long,
)

@Immutable
data class BlockState(
    val index: Int,
    val config: BlockConfig,
    val forced: List<Int> = listOf(0, 0, 0, 0), // 0=auto, 1=on, -1=off
    val effectiveFractions: List<Double> = listOf(0.0, 0.0, 0.0, 0.0),
    val capacitorBankOn: Boolean = true,
    val actualKw: Double = 0.0,
    val displayKw: Double = 0.0,
    val expectedKw: Double = 0.0,
    val baseKw: Double = 1.0,
    val powerFactor: Double = 0.94,
    val kva: Double = 0.0,
    val lineCurrentAmp: Double = 0.0,
    val status: BlockStatus = BlockStatus.NORMAL,
    val wasteKwh: Double = 0.0,
    val energyKwh: Double = 0.0,
    val occupancyForced: Int = 0, // 0=auto, 1=in, -1=out
    val occupancyCount: Int = 0,
    val graceRemainingSec: Double? = null,
    val alertActive: Boolean = false,
    val authorizedActivity: Boolean = false,
    val faultyEquipment: Boolean = false,
    val snoozeUntilMin: Double = 0.0,
    val selectedRoom: Int = 0,
    val lowPfAlerted: Boolean = false,
    // Animated 3D student walking progress (0 = road, 1 = door, 2 = hallway, 3 = room)
    val studentWalkU: Float = 0f,
    val studentX: Float = 0f,
    val studentZ: Float = 0f,
    val studentY: Float = 0.05f,
    val doorOpen: Float = 0f,
    // Per-device random thresholds (8 lights, 6 fans, <=4 ACs, 6 PCs per floor)
    val lightSeeds: List<List<Float>> = emptyList(),
    val fanSeeds: List<List<Float>> = emptyList(),
    val acSeeds: List<List<Float>> = emptyList(),
    val pcSeeds: List<List<Float>> = emptyList(),
    // Individual fixture manual overrides (key = "L_0_2" etc.) for direct tap-to-toggle
    val deviceOverrides: Map<String, Boolean> = emptyMap(),
) {
    val activeRoomIndex: Int get() = selectedRoom.coerceIn(0, config.floors - 1)
    val activeRoomLabel: String
        get() = "Room ${config.roomNumbers[activeRoomIndex]} (${config.rooms[activeRoomIndex]})"
    val excessKw: Double get() = (actualKw - expectedKw).coerceAtLeast(0.0)

    fun seedsFor(kind: DeviceKind, floor: Int): List<Float> = when (kind) {
        DeviceKind.LIGHT -> lightSeeds.getOrNull(floor).orEmpty()
        DeviceKind.FAN -> fanSeeds.getOrNull(floor).orEmpty()
        DeviceKind.AC -> acSeeds.getOrNull(floor).orEmpty()
        DeviceKind.PC -> pcSeeds.getOrNull(floor).orEmpty()
    }

    fun isDeviceOn(kind: DeviceKind, floor: Int, deviceIndex: Int): Boolean {
        val key = "${kind.prefix}_${floor}_$deviceIndex"
        deviceOverrides[key]?.let { return it }
        val seed = seedsFor(kind, floor).getOrNull(deviceIndex) ?: return false
        return seed < effectiveFractions[kind.categoryIndex]
    }

    fun roomOnCount(kind: DeviceKind, floor: Int): Pair<Int, Int> {
        val total = seedsFor(kind, floor).size
        val on = (0 until total).count { isDeviceOn(kind, floor, it) }
        return on to total
    }

    fun effectiveFixtureFraction(kind: DeviceKind): Double {
        var on = 0
        var total = 0
        for (fl in 0 until config.floors) {
            val (o, t) = roomOnCount(kind, fl)
            on += o
            total += t
        }
        return if (total > 0) on.toDouble() / total else effectiveFractions[kind.categoryIndex]
    }

    fun hasAnyDeviceOnInRoom(floor: Int): Boolean =
        DeviceKind.entries.any { roomOnCount(it, floor).first > 0 }

    companion object {
        fun deviceKey(kind: DeviceKind, floor: Int, deviceIndex: Int): String =
            "${kind.prefix}_${floor}_$deviceIndex"
    }
}

@Immutable
data class TransformerState(
    val totalKw: Double = 0.0,
    val totalKva: Double = 0.0,
    val loadPercent: Double = 0.0,
    val windingTempC: Double = 35.0,
    val campusPf: Double = 0.95,
    val maxDemandKva: Double = 0.0,
    val energyTodayKwh: Double = 0.0,
    val overloaded: Boolean = false,
)

@Immutable
data class LoadPoint(
    val actualKw: Double,
    val expectedKw: Double,
)

@Immutable
data class AlertLogEntry(
    val id: Long,
    val timestamp: String,
    val message: String,
    val severity: LogSeverity,
    val blockId: String? = null,
)

@Immutable
data class PopupNotification(
    val id: Long,
    val title: String,
    val message: String,
    val channelLabel: String,
    val kind: PopupKind,
    val blockIndex: Int? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Immutable
data class VerificationRequest(
    val blockIndex: Int,
    val mode: VerificationMode,
    val categoryIndex: Int = 0,
)

@Immutable
data class SimulatorAssumptions(
    val tariffInr: Double = 7.5,
    val co2KgPerKwh: Double = 0.82,
    val categoryKw: List<Double> = listOf(0.04, 0.075, 1.5, 0.2),
)

@Immutable
data class ChannelSettings(
    val whatsApp: Boolean = true,
    val telegram: Boolean = false,
    val email: Boolean = true,
    val systemPopupsEnabled: Boolean = true,
)

@Immutable
data class GuidedDemoStep(
    val stepTitle: String,
    val description: String,
)

@Immutable
data class SimulatorUiState(
    val blocks: List<BlockState> = emptyList(),
    val selectedBlockIndex: Int = 2,
    val transformer: TransformerState = TransformerState(),
    val simTimeMin: Double = 660.0, // Mon 11:00 — bright daylight with spinning fans & lights ON!
    val speed: Int = 1,
    val paused: Boolean = false,
    val fastGrace: Boolean = false,
    val totalWasteKwh: Double = 0.0,
    val wasteNowKw: Double = 0.0,
    val history: List<LoadPoint> = emptyList(),
    val logs: List<AlertLogEntry> = emptyList(),
    val popups: List<PopupNotification> = emptyList(),
    val verificationQueue: List<VerificationRequest> = emptyList(),
    val assumptions: SimulatorAssumptions = SimulatorAssumptions(),
    val channels: ChannelSettings = ChannelSettings(),
    val cameraPreset: CameraViewPreset = CameraViewPreset.OVERVIEW,
    val roofsOpen: Boolean = false,
    val tourActive: Boolean = false,
    val walkMode: Boolean = false,
    val walkFloor: Int = 0,
    val demoStep: Int = 0,
    val demoBlockIndex: Int = 1,
    val hasNotificationPermission: Boolean = true,
    val darkModeOverride: Boolean = false, // Crisp daylight light template by default!
    val activeDestination: AppDestination = AppDestination.CAMPUS,
    val bannerExpanded: Boolean = false,
    val unreadAlerts: Int = 0,
) {
    val selectedBlock: BlockState get() = blocks[selectedBlockIndex.coerceIn(0, blocks.lastIndex)]
    val currentVerification: VerificationRequest? get() = verificationQueue.firstOrNull()
}

object SimulatorConstants {
    val DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val CATEGORIES = listOf("Lights", "Fans", "ACs", "Lab PCs")
    val CATEGORY_PF = listOf(0.92, 0.85, 0.82, 0.90)
    const val TRANSFORMER_RATING_KVA = 200.0
    const val GRACE_PERIOD_SECONDS = 600.0

    val BLOCK_CONFIGS = listOf(
        BlockConfig(
            id = "A",
            name = "Lecture Hall",
            camPrefix = "LH",
            rooms = listOf("Lecture Hall 101", "Lecture Hall 201", "Lecture Hall 301"),
            roomNumbers = listOf("LH-101", "LH-201", "LH-301"),
            counts = listOf(150, 80, 6, 4),
            type = BlockType.ACADEMIC,
            floors = 3,
            x = -4.8f,
            z = -2.8f,
            facadeHex = 0xFFEDE2CEL,
        ),
        BlockConfig(
            id = "B",
            name = "CSE Lab",
            camPrefix = "CSE",
            rooms = listOf("CSE Lab 1", "CSE Lab 2", "CSE Lab 3"),
            roomNumbers = listOf("CSE-101", "CSE-201", "CSE-301"),
            counts = listOf(100, 40, 10, 120),
            type = BlockType.ACADEMIC,
            floors = 3,
            x = 0.0f,
            z = -2.8f,
            facadeHex = 0xFFDCE6F0L,
        ),
        BlockConfig(
            id = "C",
            name = "Main Block",
            camPrefix = "MAIN",
            rooms = listOf("Class Room 101", "Seminar Hall 201", "Class Room 301", "Class Room 401"),
            roomNumbers = listOf("C-101", "C-201", "C-301", "C-401"),
            counts = listOf(120, 50, 18, 10),
            type = BlockType.ACADEMIC,
            floors = 4,
            x = 4.8f,
            z = -2.8f,
            facadeHex = 0xFFF2D6C4L,
        ),
        BlockConfig(
            id = "D",
            name = "EEE Lab",
            camPrefix = "EEE",
            rooms = listOf("EEE Machines Lab", "EEE Circuits Lab"),
            roomNumbers = listOf("EEE-101", "EEE-201"),
            counts = listOf(100, 40, 4, 40),
            type = BlockType.ACADEMIC,
            floors = 2,
            x = -4.8f,
            z = 2.8f,
            facadeHex = 0xFFD4E8DCL,
        ),
        BlockConfig(
            id = "E",
            name = "Admin",
            camPrefix = "ADMIN",
            rooms = listOf("Admin Office", "Principal Office"),
            roomNumbers = listOf("ADM-101", "ADM-201"),
            counts = listOf(60, 30, 8, 30),
            type = BlockType.ACADEMIC,
            floors = 2,
            x = 0.0f,
            z = 2.8f,
            facadeHex = 0xFFE5DAF0L,
        ),
        BlockConfig(
            id = "F",
            name = "Hostel",
            camPrefix = "HOSTEL",
            rooms = listOf(
                "Hostel Floor 1 (101-110)",
                "Hostel Floor 2 (201-210)",
                "Hostel Floor 3 (301-310)",
                "Hostel Floor 4 (401-410)",
                "Hostel Floor 5 (501-510)",
            ),
            roomNumbers = listOf("101-110", "201-210", "301-310", "401-410", "501-510"),
            counts = listOf(200, 160, 0, 80),
            type = BlockType.HOSTEL,
            floors = 5,
            x = 4.8f,
            z = 2.8f,
            facadeHex = 0xFFEFE6C8L,
        ),
    )

    val DEMO_STEPS = listOf(
        GuidedDemoStep(
            stepTitle = "Step 1: Mon 21:00, student enters",
            description = "Select Mon 21:00 and send a student into a block. The corner camera turns green (Person: 1 | Occupied) and lights, fans and secondary ACs/monitors switch ON.",
        ),
        GuidedDemoStep(
            stepTitle = "Step 2: Student leaves, loads stay ON",
            description = "The camera border turns red (Person: 0 | ROOM EMPTY). Transformer load stays high and waste kW, rupees, and CO2 start counting.",
        ),
        GuidedDemoStep(
            stepTitle = "Step 3: Grace period & Waste Detective",
            description = "Fast 4x grace countdown runs in the status bar. When it expires, a mobile pop-up alert fires and Waste Detective explains the cause.",
        ),
        GuidedDemoStep(
            stepTitle = "Step 4: Supervisor review",
            description = "The Electrical Supervisor reviews the alert across all 6 blocks, room number, camera occupancy count, and live rupee cost.",
        ),
        GuidedDemoStep(
            stepTitle = "Step 5: Verify and act",
            description = "The human verification modal opens. Mark the room Empty to execute the simulated switch-off and save the decision in the log.",
        ),
    )

    val TIME_PRESETS = listOf(
        660.0 to "Mon 11:00",
        1020.0 to "Mon 17:00",
        1260.0 to "Mon 21:00",
        1380.0 to "Mon 23:00",
        1620.0 to "Tue 03:00",
        9480.0 to "Sun 14:00",
    )
}
