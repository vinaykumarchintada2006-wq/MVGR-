package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AlertLogEntry
import com.example.model.AppDestination
import com.example.model.BlockConfig
import com.example.model.BlockState
import com.example.model.BlockStatus
import com.example.model.BlockType
import com.example.model.CameraViewPreset
import com.example.model.DeviceKind
import com.example.model.LoadPoint
import com.example.model.LogSeverity
import com.example.model.PopupKind
import com.example.model.PopupNotification
import com.example.model.SimulatorAssumptions
import com.example.model.SimulatorConstants
import com.example.model.SimulatorUiState
import com.example.model.TransformerState
import com.example.model.VerificationMode
import com.example.model.VerificationRequest
import com.example.model.VerificationVerdict
import com.example.notifications.GridNotificationManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class SimulatorViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<SimulatorUiState> = _uiState.asStateFlow()

    private var tickCount = 0
    private var nextLogId = 1L
    private var nextPopupId = 1L
    private val random = Random(2026)

    init {
        GridNotificationManager.createChannels(application)
        updateNotificationPermission(GridNotificationManager.hasPermission(application))
        recalculate(advance = false)
        _uiState.update { state ->
            state.copy(blocks = state.blocks.map { it.copy(displayKw = it.actualKw) })
        }
        startSimulationLoop()
    }

    private fun createInitialState(): SimulatorUiState {
        val seedRng = Random(42)
        val blocks = SimulatorConstants.BLOCK_CONFIGS.mapIndexed { idx, cfg ->
            val nAc = if (cfg.counts[2] > 0) min(4, ceil(cfg.counts[2].toDouble() / cfg.floors).toInt()) else 0
            BlockState(
                index = idx,
                config = cfg,
                baseKw = computeBaseKw(cfg, SimulatorAssumptions().categoryKw),
                studentX = cfg.x - 0.9f,
                studentZ = 0f,
                studentY = 0.05f,
                studentWalkU = if (cfg.type == BlockType.ACADEMIC) 3f else 0f,
                lightSeeds = List(cfg.floors) { List(8) { seedRng.nextFloat() } },
                fanSeeds = List(cfg.floors) { List(6) { seedRng.nextFloat() } },
                acSeeds = List(cfg.floors) { List(nAc) { seedRng.nextFloat() } },
                pcSeeds = List(cfg.floors) { List(if (cfg.counts[3] >= 10) 6 else 0) { seedRng.nextFloat() } },
            )
        }
        return SimulatorUiState(
            blocks = blocks,
            selectedBlockIndex = 2,
            simTimeMin = 660.0, // Mon 11:00 — daytime with lights & fans clearly ON!
        )
    }

    private fun startSimulationLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(250L)
                if (!_uiState.value.paused) {
                    recalculate(advance = true)
                }
            }
        }
    }

    fun stepVisuals(dt: Float, timeSec: Float) {
        _uiState.update { state ->
            val updated = state.blocks.mapIndexed { i, b ->
                val want = b.occupancyCount > 0
                val rr = b.activeRoomIndex
                val dir = if (b.config.z < 0f) 1f else -1f
                val zw = b.config.z + dir * 1.2f
                val doorX = b.config.x - 0.9f
                val targetU = (b.studentWalkU + (if (want) 1f else -1f) * dt * 0.55f).coerceIn(0f, 3f)
                val wd = (targetU - 2f).coerceAtLeast(0f)
                val ez = b.config.z + dir * 0.5f
                var tx: Float
                var tz: Float
                when {
                    targetU <= 1f -> {
                        tx = doorX
                        tz = zw * targetU
                    }
                    targetU <= 2f -> {
                        tx = doorX
                        tz = zw + (ez - zw) * (targetU - 1f)
                    }
                    else -> {
                        tx = doorX + (b.config.x - doorX) * wd
                        tz = ez + (b.config.z - ez) * wd
                    }
                }
                tx += sin(timeSec * 0.6f + i) * 0.55f * wd
                tz += cos(timeSec * 0.77f + i) * 0.28f * wd
                val targetY = if (targetU < 2f) 0.05f else rr * 0.85f + 0.05f
                val ny = b.studentY + (targetY - b.studentY) * min(1f, dt * 3f)
                val nearDoor = if (targetU > 0.55f && targetU < 1.95f) 1f else 0f
                val nd = b.doorOpen + (nearDoor - b.doorOpen) * min(1f, dt * 6f)
                b.copy(
                    displayKw = b.displayKw + (b.actualKw - b.displayKw) * 0.14,
                    studentWalkU = targetU,
                    studentX = tx,
                    studentZ = tz,
                    studentY = ny,
                    doorOpen = nd,
                )
            }
            state.copy(blocks = updated)
        }
    }

    // Direct single-fixture toggle (tap a light, fan, AC, or PC inside Walk Mode / Cutaway!)
    fun toggleSingleDevice(blockIndex: Int, kind: DeviceKind, floor: Int, deviceIndex: Int) {
        val state = _uiState.value
        val block = state.blocks.getOrNull(blockIndex) ?: return
        val currentOn = block.isDeviceOn(kind, floor, deviceIndex)
        val nextOn = !currentOn
        val key = BlockState.deviceKey(kind, floor, deviceIndex)

        _uiState.update { st ->
            val blocks = st.blocks.toMutableList()
            val updated = blocks[blockIndex].deviceOverrides.toMutableMap()
            updated[key] = nextOn
            blocks[blockIndex] = blocks[blockIndex].copy(
                deviceOverrides = updated,
                selectedRoom = floor.coerceIn(0, block.config.floors - 1),
            )
            st.copy(blocks = blocks, selectedBlockIndex = blockIndex, walkFloor = floor.coerceIn(0, block.config.floors - 1))
        }
        recalculate(advance = false)

        val roomNo = block.config.roomNumbers.getOrElse(floor) { "F${floor + 1}" }
        val unitKw = state.assumptions.categoryKw[kind.categoryIndex]
        val actionWord = if (nextOn) "turned ON" else "turned OFF"
        val delta = if (nextOn) "+${format2(unitKw)} kW" else "-${format2(unitKw)} kW"
        val label = "${kind.label} #${deviceIndex + 1}"

        appendLog(
            "${formatTime(state.simTimeMin)} | $roomNo · $label $actionWord ($delta) via direct tap.",
            if (nextOn) LogSeverity.WARNING else LogSeverity.VERIFIED,
            block.config.id,
        )
        emitPopup(
            title = "$roomNo · $label $actionWord",
            message = "Direct switch in Block ${block.config.id} ($delta). Live meter updated.",
            kind = if (nextOn) PopupKind.INFO else PopupKind.VERIFIED,
            blockIndex = blockIndex,
            sendOsNotification = false,
            autoDismissMs = 2600L,
        )
    }

    // Quick toggle all lights / fans / ACs / PCs in the current room
    fun setRoomDevices(blockIndex: Int, kind: DeviceKind, floor: Int, turnOn: Boolean) {
        val block = _uiState.value.blocks.getOrNull(blockIndex) ?: return
        val total = block.seedsFor(kind, floor).size
        if (total == 0) return

        _uiState.update { st ->
            val blocks = st.blocks.toMutableList()
            val map = blocks[blockIndex].deviceOverrides.toMutableMap()
            for (i in 0 until total) {
                map[BlockState.deviceKey(kind, floor, i)] = turnOn
            }
            blocks[blockIndex] = blocks[blockIndex].copy(deviceOverrides = map)
            st.copy(blocks = blocks)
        }
        recalculate(advance = false)

        val roomNo = block.config.roomNumbers.getOrElse(floor) { "F${floor + 1}" }
        emitPopup(
            title = "$roomNo · All ${kind.label}s ${if (turnOn) "ON" else "OFF"}",
            message = "$total ${kind.label.lowercase()}(s) updated inside Block ${block.config.id}.",
            kind = if (turnOn) PopupKind.INFO else PopupKind.VERIFIED,
            blockIndex = blockIndex,
            sendOsNotification = false,
            autoDismissMs = 2400L,
        )
    }

    fun updateNotificationPermission(granted: Boolean) {
        _uiState.update { it.copy(hasNotificationPermission = granted) }
    }

    fun setDestination(dest: AppDestination) {
        _uiState.update {
            it.copy(
                activeDestination = dest,
                unreadAlerts = if (dest == AppDestination.ALERTS) 0 else it.unreadAlerts,
            )
        }
    }

    fun selectBlock(index: Int, focusCamera: Boolean = false) {
        val clamped = index.coerceIn(0, SimulatorConstants.BLOCK_CONFIGS.lastIndex)
        _uiState.update {
            val blk = it.blocks[clamped]
            it.copy(
                selectedBlockIndex = clamped,
                walkFloor = blk.activeRoomIndex,
                cameraPreset = if (focusCamera) CameraViewPreset.BLOCK else it.cameraPreset,
            )
        }
    }

    fun setCameraPreset(preset: CameraViewPreset) {
        _uiState.update { state ->
            state.copy(
                cameraPreset = preset,
                roofsOpen = if (preset == CameraViewPreset.INSIDE) true else state.roofsOpen,
                walkMode = false,
            )
        }
    }

    fun toggleRoofs() {
        _uiState.update { it.copy(roofsOpen = !it.roofsOpen) }
    }

    fun toggleTour() {
        _uiState.update { it.copy(tourActive = !it.tourActive, walkMode = false) }
    }

    fun toggleWalkMode() {
        _uiState.update {
            val next = !it.walkMode
            it.copy(
                walkMode = next,
                tourActive = if (next) false else it.tourActive,
                walkFloor = it.selectedBlock.activeRoomIndex,
                activeDestination = AppDestination.CAMPUS,
            )
        }
    }

    fun enterWalkInside(blockIndex: Int, roomIndex: Int? = null) {
        val clampedBlock = blockIndex.coerceIn(0, SimulatorConstants.BLOCK_CONFIGS.lastIndex)
        _uiState.update { state ->
            val blk = state.blocks[clampedBlock]
            val targetRoom = (roomIndex ?: blk.activeRoomIndex).coerceIn(0, blk.config.floors - 1)
            val blocks = state.blocks.toMutableList()
            blocks[clampedBlock] = blk.copy(selectedRoom = targetRoom)
            state.copy(
                blocks = blocks,
                selectedBlockIndex = clampedBlock,
                walkFloor = targetRoom,
                walkMode = true,
                tourActive = false,
                activeDestination = AppDestination.CAMPUS,
            )
        }
    }

    fun stepWalkFloor(delta: Int) {
        _uiState.update { state ->
            val b = state.selectedBlock
            val maxFloor = (b.config.floors - 1).coerceAtLeast(0)
            val next = (state.walkFloor + delta).coerceIn(0, maxFloor)
            val blocks = state.blocks.toMutableList()
            blocks[state.selectedBlockIndex] = b.copy(selectedRoom = next)
            state.copy(walkFloor = next, blocks = blocks)
        }
    }

    fun toggleBanner() {
        _uiState.update { it.copy(bannerExpanded = !it.bannerExpanded) }
    }

    fun toggleDarkMode() {
        _uiState.update { it.copy(darkModeOverride = !it.darkModeOverride) }
    }

    fun setSpeed(speed: Int) {
        _uiState.update { it.copy(speed = speed) }
    }

    fun togglePaused() {
        _uiState.update { it.copy(paused = !it.paused) }
    }

    fun toggleFastGrace() {
        _uiState.update { it.copy(fastGrace = !it.fastGrace) }
        recalculate(advance = false)
    }

    fun setTime(minutes: Double) {
        _uiState.update { state ->
            state.copy(
                simTimeMin = minutes,
                history = emptyList(),
                blocks = state.blocks.map {
                    it.copy(
                        alertActive = false,
                        graceRemainingSec = null,
                        authorizedActivity = false,
                        faultyEquipment = false,
                        snoozeUntilMin = 0.0,
                        occupancyForced = 0,
                        lowPfAlerted = false,
                        deviceOverrides = emptyMap(),
                    )
                },
            )
        }
        recalculate(advance = false)
    }

    fun resetAll() {
        _uiState.update { state ->
            createInitialState().copy(
                hasNotificationPermission = state.hasNotificationPermission,
                darkModeOverride = state.darkModeOverride,
                channels = state.channels,
                assumptions = state.assumptions,
                activeDestination = state.activeDestination,
            )
        }
        recalculate(advance = false)
        _uiState.update { it.copy(blocks = it.blocks.map { b -> b.copy(displayKw = b.actualKw) }) }
    }

    fun cycleCategory(blockIndex: Int, categoryIndex: Int) {
        val block = _uiState.value.blocks.getOrNull(blockIndex) ?: return
        val current = block.forced[categoryIndex]
        selectBlock(blockIndex)
        if (current == 1) {
            enqueueVerification(listOf(VerificationRequest(blockIndex, VerificationMode.CATEGORY, categoryIndex)))
            return
        }
        val next = if (current == 0) 1 else 0
        val prefix = DeviceKind.entries[categoryIndex].prefix
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            val f = blocks[blockIndex].forced.toMutableList()
            f[categoryIndex] = next
            val overrides = blocks[blockIndex].deviceOverrides.filterKeys { !it.startsWith("${prefix}_") }
            blocks[blockIndex] = blocks[blockIndex].copy(forced = f, deviceOverrides = overrides)
            state.copy(blocks = blocks)
        }
        recalculate(advance = false)
    }

    fun toggleCapacitorBank(blockIndex: Int) {
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            val b = blocks[blockIndex]
            blocks[blockIndex] = b.copy(capacitorBankOn = !b.capacitorBankOn)
            state.copy(blocks = blocks)
        }
        recalculate(advance = false)
    }

    fun setAllOn(blockIndex: Int) {
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            blocks[blockIndex] = blocks[blockIndex].copy(
                forced = listOf(1, 1, 1, 1),
                deviceOverrides = emptyMap(),
            )
            state.copy(blocks = blocks)
        }
        recalculate(advance = false)
    }

    fun requestAllOff(blockIndex: Int) {
        selectBlock(blockIndex)
        enqueueVerification(listOf(VerificationRequest(blockIndex, VerificationMode.BLOCK_OFF)))
    }

    fun requestAllAuto(blockIndex: Int) {
        val block = _uiState.value.blocks.getOrNull(blockIndex) ?: return
        selectBlock(blockIndex)
        if (block.forced.any { it == 1 }) {
            enqueueVerification(listOf(VerificationRequest(blockIndex, VerificationMode.FIX)))
        } else {
            _uiState.update { state ->
                val blocks = state.blocks.toMutableList()
                blocks[blockIndex] = blocks[blockIndex].copy(
                    forced = listOf(0, 0, 0, 0),
                    capacitorBankOn = true,
                    deviceOverrides = emptyMap(),
                )
                state.copy(blocks = blocks)
            }
            recalculate(advance = false)
        }
    }

    fun studentIn(blockIndex: Int, roomIndex: Int? = null) {
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            val b = blocks[blockIndex]
            val targetRoom = roomIndex ?: b.selectedRoom
            blocks[blockIndex] = b.copy(
                forced = listOf(1, 1, 1, 1),
                occupancyForced = 1,
                selectedRoom = targetRoom,
                deviceOverrides = emptyMap(),
            )
            state.copy(blocks = blocks, selectedBlockIndex = blockIndex, walkFloor = targetRoom)
        }
        recalculate(advance = false)
    }

    fun studentOut(blockIndex: Int) {
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            blocks[blockIndex] = blocks[blockIndex].copy(occupancyForced = -1)
            state.copy(blocks = blocks)
        }
        recalculate(advance = false)
    }

    fun studentAuto(blockIndex: Int) {
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            blocks[blockIndex] = blocks[blockIndex].copy(occupancyForced = 0)
            state.copy(blocks = blocks)
        }
        recalculate(advance = false)
    }

    fun selectRoom(blockIndex: Int, roomIndex: Int) {
        _uiState.update { state ->
            val blocks = state.blocks.toMutableList()
            val b = blocks[blockIndex]
            val clamped = roomIndex.coerceIn(0, b.config.floors - 1)
            blocks[blockIndex] = b.copy(selectedRoom = clamped)
            state.copy(blocks = blocks, walkFloor = clamped)
        }
    }

    // Scenarios
    fun scenarioNightAcsBlockC() {
        setTime(1260.0)
        forceBlockCategory("C", listOf(2))
        recalculate(advance = false)
    }

    fun scenarioSundayPcsBlockB() {
        setTime(9480.0)
        forceBlockCategory("B", listOf(3))
        recalculate(advance = false)
    }

    fun scenarioNightLightsBlockA() {
        setTime(1260.0)
        forceBlockCategory("A", listOf(0))
        recalculate(advance = false)
    }

    fun scenarioStressTestAllOn() {
        setTime(660.0)
        _uiState.update { state ->
            state.copy(blocks = state.blocks.map { it.copy(forced = listOf(1, 1, 1, 1), deviceOverrides = emptyMap()) })
        }
        recalculate(advance = false)
    }

    fun scenarioRandomIncident() {
        val state = _uiState.value
        val (d, hr) = dayAndHour(state.simTimeMin)
        if (isWorking(d, hr) || (hr >= 6 && hr < 18)) {
            setTime(1260.0)
        }
        val academic = _uiState.value.blocks.filter { it.config.type == BlockType.ACADEMIC }
        val target = academic.random(random)
        val combos = listOf(listOf(0), listOf(2), listOf(3), listOf(1, 2))
        forceBlockCategory(target.config.id, combos.random(random))
        recalculate(advance = false)
    }

    fun scenarioSupervisorFixAll() {
        val queue = _uiState.value.blocks
            .filter {
                it.alertActive || it.graceRemainingSec != null ||
                    it.forced.any { v -> v != 0 } || !it.capacitorBankOn
            }
            .map { VerificationRequest(it.index, VerificationMode.FIX) }
        if (queue.isEmpty()) {
            emitPopup(
                title = "Nothing to fix",
                message = "All six blocks are currently following their timetable.",
                kind = PopupKind.INFO,
                blockIndex = null,
                sendOsNotification = false,
            )
            return
        }
        enqueueVerification(queue)
    }

    private fun forceBlockCategory(id: String, cats: List<Int>) {
        _uiState.update { state ->
            val idx = state.blocks.indexOfFirst { it.config.id == id }
            if (idx < 0) return@update state
            val blocks = state.blocks.toMutableList()
            val f = blocks[idx].forced.toMutableList()
            cats.forEach { f[it] = 1 }
            blocks[idx] = blocks[idx].copy(forced = f, deviceOverrides = emptyMap())
            state.copy(blocks = blocks, selectedBlockIndex = idx)
        }
    }

    // Channels & assumptions
    fun setChannel(whatsApp: Boolean? = null, telegram: Boolean? = null, email: Boolean? = null, popups: Boolean? = null) {
        _uiState.update { state ->
            state.copy(
                channels = state.channels.copy(
                    whatsApp = whatsApp ?: state.channels.whatsApp,
                    telegram = telegram ?: state.channels.telegram,
                    email = email ?: state.channels.email,
                    systemPopupsEnabled = popups ?: state.channels.systemPopupsEnabled,
                ),
            )
        }
    }

    fun updateAssumptions(tariff: Double? = null, co2: Double? = null, catIndex: Int? = null, catKw: Double? = null) {
        _uiState.update { state ->
            val nextCat = if (catIndex != null && catKw != null) {
                state.assumptions.categoryKw.toMutableList().apply { this[catIndex] = max(0.0, catKw) }
            } else state.assumptions.categoryKw
            val nextAssumptions = state.assumptions.copy(
                tariffInr = (tariff ?: state.assumptions.tariffInr).coerceAtLeast(1.0),
                co2KgPerKwh = (co2 ?: state.assumptions.co2KgPerKwh).coerceAtLeast(0.0),
                categoryKw = nextCat,
            )
            val blocks = state.blocks.map { it.copy(baseKw = computeBaseKw(it.config, nextCat)) }
            state.copy(assumptions = nextAssumptions, blocks = blocks)
        }
        recalculate(advance = false)
    }

    // Guided demo
    fun runNextDemoStep() {
        val state = _uiState.value
        val step = state.demoStep
        if (step >= SimulatorConstants.DEMO_STEPS.size) return
        when (step) {
            0 -> {
                val targetIdx = if (state.selectedBlock.config.type == BlockType.ACADEMIC) state.selectedBlockIndex else 1
                _uiState.update { it.copy(demoBlockIndex = targetIdx, selectedBlockIndex = targetIdx) }
                setTime(1260.0)
                studentIn(targetIdx)
                setCameraPreset(CameraViewPreset.BLOCK)
            }
            1 -> {
                studentOut(state.demoBlockIndex)
                emitPopup(
                    title = "Student exited Block ${state.blocks[state.demoBlockIndex].config.id}",
                    message = "Camera counts 0 people while loads stay ON. Grace countdown starts.",
                    kind = PopupKind.GRACE_STARTED,
                    blockIndex = state.demoBlockIndex,
                )
            }
            2 -> {
                _uiState.update { it.copy(fastGrace = true, paused = false, speed = 1) }
            }
            3 -> {
                selectBlock(state.demoBlockIndex, focusCamera = true)
            }
            4 -> {
                enqueueVerification(listOf(VerificationRequest(state.demoBlockIndex, VerificationMode.FIX)))
            }
        }
        _uiState.update { it.copy(demoStep = (step + 1).coerceAtMost(SimulatorConstants.DEMO_STEPS.size)) }
        recalculate(advance = false)
    }

    fun restartDemo() {
        _uiState.update { state ->
            state.copy(
                demoStep = 0,
                blocks = state.blocks.map {
                    it.copy(forced = listOf(0, 0, 0, 0), capacitorBankOn = true, deviceOverrides = emptyMap())
                },
            )
        }
        setTime(1260.0)
    }

    // Human Verification Modal
    private fun enqueueVerification(items: List<VerificationRequest>) {
        if (items.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                verificationQueue = items,
                selectedBlockIndex = items.first().blockIndex,
            )
        }
    }

    fun submitVerification(verdict: VerificationVerdict) {
        val state = _uiState.value
        val req = state.currentVerification ?: return
        val block = state.blocks[req.blockIndex]
        val tm = formatTime(state.simTimeMin)
        val wastedCost = formatInr(block.wasteKwh * state.assumptions.tariffInr)
        val prefix = "$tm | Supervisor verification, Block ${block.config.id} / ${block.activeRoomLabel}: "

        val updatedBlock = when (verdict) {
            VerificationVerdict.EMPTY -> {
                val newForced = when (req.mode) {
                    VerificationMode.BLOCK_OFF -> listOf(-1, -1, -1, -1)
                    VerificationMode.CATEGORY -> block.forced.toMutableList().apply { this[req.categoryIndex] = -1 }
                    VerificationMode.FIX -> listOf(0, 0, 0, 0)
                }
                val clearedOverrides = when (req.mode) {
                    VerificationMode.CATEGORY -> block.deviceOverrides.filterKeys {
                        !it.startsWith("${DeviceKind.entries[req.categoryIndex].prefix}_")
                    }
                    else -> emptyMap()
                }
                val detail = when (req.mode) {
                    VerificationMode.BLOCK_OFF -> "all loads forced OFF"
                    VerificationMode.CATEGORY -> "${SimulatorConstants.CATEGORIES[req.categoryIndex]} OFF"
                    VerificationMode.FIX -> "loads released to timetable"
                }
                appendLog(
                    prefix + "marked EMPTY. Simulated switch-off executed ($detail). $wastedCost wasted so far.",
                    LogSeverity.VERIFIED,
                    block.config.id,
                )
                emitPopup(
                    title = "Verified switch-off: Block ${block.config.id}",
                    message = "Marked EMPTY — simulated switch-off executed ($detail).",
                    kind = PopupKind.VERIFIED,
                    blockIndex = block.index,
                )
                block.copy(
                    forced = newForced,
                    deviceOverrides = clearedOverrides,
                    capacitorBankOn = if (req.mode == VerificationMode.FIX) true else block.capacitorBankOn,
                    occupancyForced = if (block.occupancyForced == 1) -1 else block.occupancyForced,
                )
            }
            VerificationVerdict.OCCUPIED -> {
                appendLog(
                    prefix + "marked OCCUPIED. No switch-off. Alert snoozed for 30 minutes.",
                    LogSeverity.VERIFIED,
                    block.config.id,
                )
                block.copy(snoozeUntilMin = state.simTimeMin + 30.0)
            }
            VerificationVerdict.AUTHORIZED -> {
                appendLog(
                    prefix + "marked AUTHORIZED ACTIVITY. No switch-off, alert cleared.",
                    LogSeverity.VERIFIED,
                    block.config.id,
                )
                block.copy(authorizedActivity = true)
            }
            VerificationVerdict.FAULTY -> {
                appendLog(
                    prefix + "marked FAULTY EQUIPMENT. No switch-off, maintenance ticket raised (simulated).",
                    LogSeverity.VERIFIED,
                    block.config.id,
                )
                block.copy(faultyEquipment = true)
            }
        }

        _uiState.update { st ->
            val blocks = st.blocks.toMutableList()
            blocks[req.blockIndex] = updatedBlock
            val remaining = st.verificationQueue.drop(1)
            st.copy(
                blocks = blocks,
                verificationQueue = remaining,
                selectedBlockIndex = remaining.firstOrNull()?.blockIndex ?: st.selectedBlockIndex,
            )
        }
        recalculate(advance = false)
    }

    fun cancelVerification() {
        val state = _uiState.value
        val req = state.currentVerification
        if (req != null) {
            val block = state.blocks[req.blockIndex]
            appendLog(
                "${formatTime(state.simTimeMin)} | Supervisor cancelled the switch-off for Block ${block.config.id}. Nothing was changed.",
                LogSeverity.VERIFIED,
                block.config.id,
            )
        }
        _uiState.update { it.copy(verificationQueue = emptyList()) }
        recalculate(advance = false)
    }

    fun dismissPopup(id: Long) {
        _uiState.update { state ->
            state.copy(popups = state.popups.filterNot { it.id == id })
        }
    }

    fun triggerTestPopup() {
        val b = _uiState.value.selectedBlock
        val ex = max(2.4, b.excessKw)
        val cost = formatInr(ex * _uiState.value.assumptions.tariffInr)
        emitPopup(
            title = "Test Alert: Block ${b.config.id} (${b.config.name})",
            message = "${format1(ex)} kW excess in ${b.activeRoomLabel} (~$cost/hr). Tap to inspect & verify.",
            kind = PopupKind.WASTE_ALERT,
            blockIndex = b.index,
            sendOsNotification = true,
        )
        appendLog(
            "${formatTime(_uiState.value.simTimeMin)} | ${activeChannelLabel()} (simulated) test popup delivered for Block ${b.config.id}.",
            LogSeverity.WARNING,
            b.config.id,
        )
    }

    // Core simulation step
    private fun recalculate(advance: Boolean) {
        val pendingLogs = mutableListOf<Triple<String, LogSeverity, String?>>()
        val pendingPopups = mutableListOf<PopupIntent>()

        _uiState.update { state ->
            val (d, hr) = dayAndHour(state.simTimeMin)
            val dm = state.speed / 4.0
            val dtH = dm / 60.0
            val mult = if (state.fastGrace) 4.0 else 1.0
            val tariff = state.assumptions.tariffInr
            val co2Factor = state.assumptions.co2KgPerKwh
            val catKw = state.assumptions.categoryKw
            val chLabel = activeChannelLabel(state.channels)

            var totalKw = 0.0
            var totalExp = 0.0
            var totalKva = 0.0
            var wasteNow = 0.0
            var totalWasteKwh = state.totalWasteKwh

            val nextBlocks = state.blocks.map { old ->
                val f = scheduleFraction(old.config, d, hr)
                val baseFracs = List(4) { i ->
                    when (old.forced[i]) {
                        1 -> 1.0
                        -1 -> 0.0
                        else -> f[i]
                    }
                }
                val tempForOverrides = old.copy(effectiveFractions = baseFracs)
                var exp = 0.0
                var act = 0.0
                var kv = 0.0
                for (i in 0..3) {
                    val maxK = old.config.counts[i] * catKw[i]
                    val kind = DeviceKind.entries[i]
                    val r = if (old.deviceOverrides.keys.any { it.startsWith("${kind.prefix}_") }) {
                        tempForOverrides.effectiveFixtureFraction(kind)
                    } else {
                        baseFracs[i]
                    }
                    exp += maxK * f[i]
                    act += maxK * r
                    kv += (maxK * r) / SimulatorConstants.CATEGORY_PF[i]
                }
                var pf = if (act > 0) act / kv else 0.95
                if (old.capacitorBankOn) pf = min(0.97, pf + 0.08)
                val noisyAct = act * (0.97 + random.nextDouble() * 0.06)
                val blockKva = noisyAct / pf
                val lineCurrent = if (pf > 0.01) noisyAct * 1000.0 / (1.732 * 415.0 * pf) else 0.0
                totalKw += noisyAct
                totalExp += exp
                totalKva += blockKva

                val occ = when (old.occupancyForced) {
                    1 -> 1
                    -1 -> 0
                    else -> if (old.config.type == BlockType.HOSTEL) {
                        if (hr < 9 || hr >= 17) 1 else 0
                    } else {
                        if (isWorking(d, hr)) 1 else 0
                    }
                }
                val offHours = if (old.config.type == BlockType.ACADEMIC) !isWorking(d, hr) else (hr >= 9 && hr < 17)
                val excess = noisyAct - exp
                val rawWaste = offHours && occ == 0 && excess > 0.15 * old.baseKw

                var auth = old.authorizedActivity
                var flt = old.faultyEquipment
                var snz = old.snoozeUntilMin
                if (!rawWaste) {
                    auth = false
                    flt = false
                    snz = 0.0
                }
                val cond = rawWaste && !auth && !flt && state.simTimeMin >= snz
                var gr = old.graceRemainingSec
                var al = old.alertActive
                var wasteKwh = old.wasteKwh
                val tm = formatTime(state.simTimeMin)

                if (cond) {
                    wasteNow += max(0.0, excess)
                    if (!al) {
                        if (gr == null) {
                            gr = SimulatorConstants.GRACE_PERIOD_SECONDS
                            pendingLogs.add(
                                Triple(
                                    "$tm | Checking Block ${old.config.id} / ${old.activeRoomLabel}: camera Person: 0 but load is ${format1(max(0.0, excess))} kW above schedule. Grace period ${formatMmSs(gr)} started.",
                                    LogSeverity.WARNING,
                                    old.config.id,
                                )
                            )
                            pendingPopups.add(
                                PopupIntent(
                                    title = "Grace Started: Block ${old.config.id}",
                                    message = "Person: 0 in ${old.activeRoomLabel} with ${format1(max(0.0, excess))} kW excess load. 10:00 countdown started.",
                                    kind = PopupKind.GRACE_STARTED,
                                    blockIndex = old.index,
                                    sendOs = true,
                                )
                            )
                        }
                        if (advance && gr != null) {
                            gr -= dm * 60.0 * mult
                            if (gr <= 0.0) {
                                gr = null
                                al = true
                                val tempBlock = old.copy(
                                    actualKw = noisyAct,
                                    expectedKw = exp,
                                    effectiveFractions = baseFracs,
                                    occupancyCount = occ,
                                )
                                val reason = buildWasteReason(tempBlock, d, tariff, co2Factor)
                                pendingLogs.add(
                                    Triple(
                                        "$tm | $chLabel (simulated) to Electrical Supervisor. $reason Verify, then switch off.",
                                        LogSeverity.ALERT,
                                        old.config.id,
                                    )
                                )
                                pendingPopups.add(
                                    PopupIntent(
                                        title = "Waste Alert: Block ${old.config.id}",
                                        message = "${format1(max(0.0, excess))} kW wasted in ${old.activeRoomLabel} (${formatInr(max(0.0, excess) * tariff)}/hr).",
                                        kind = PopupKind.WASTE_ALERT,
                                        blockIndex = old.index,
                                        sendOs = true,
                                    )
                                )
                            }
                        }
                    }
                    if (advance) {
                        val added = max(0.0, excess) * dtH
                        wasteKwh += added
                        totalWasteKwh += added
                    }
                } else {
                    if (al) {
                        pendingLogs.add(Triple("$tm | Block ${old.config.id} is back to normal.", LogSeverity.OK, old.config.id))
                    }
                    al = false
                    gr = null
                }

                val lowPf = pf < 0.90 && noisyAct > 2.0
                if (!al && gr == null && lowPf && !old.lowPfAlerted) {
                    pendingLogs.add(
                        Triple(
                            "$tm | Block ${old.config.id}: power factor ${String.format(Locale.US, "%.2f", pf)} is below 0.90. Check the capacitor bank.",
                            LogSeverity.WARNING,
                            old.config.id,
                        )
                    )
                    pendingPopups.add(
                        PopupIntent(
                            title = "Low Power Factor: Block ${old.config.id}",
                            message = "cos phi = ${String.format(Locale.US, "%.2f", pf)} (below 0.90). Check capacitor bank.",
                            kind = PopupKind.LOW_PF,
                            blockIndex = old.index,
                            sendOs = true,
                        )
                    )
                }

                val status = when {
                    al -> BlockStatus.ALERT
                    gr != null -> BlockStatus.GRACE
                    lowPf -> BlockStatus.LOW_PF
                    else -> BlockStatus.NORMAL
                }

                old.copy(
                    effectiveFractions = baseFracs,
                    actualKw = noisyAct,
                    expectedKw = exp,
                    powerFactor = pf,
                    kva = blockKva,
                    lineCurrentAmp = lineCurrent,
                    occupancyCount = occ,
                    authorizedActivity = auth,
                    faultyEquipment = flt,
                    snoozeUntilMin = snz,
                    graceRemainingSec = gr,
                    alertActive = al,
                    wasteKwh = wasteKwh,
                    energyKwh = if (advance) old.energyKwh + noisyAct * dtH else old.energyKwh,
                    lowPfAlerted = lowPf,
                    status = status,
                )
            }

            val ld = totalKva / SimulatorConstants.TRANSFORMER_RATING_KVA
            var overloaded = state.transformer.overloaded
            if (ld > 1.0 && !overloaded) {
                overloaded = true
                pendingPopups.add(
                    PopupIntent(
                        title = "Transformer Overload!",
                        message = "${format1(totalKva)} kVA on 200 kVA transformer (${(ld * 100).roundToInt()}%). Switch off non-essential loads.",
                        kind = PopupKind.OVERLOAD,
                        blockIndex = null,
                        sendOs = true,
                    )
                )
                pendingLogs.add(
                    Triple(
                        "${formatTime(state.simTimeMin)} | TRANSFORMER OVERLOAD: ${format1(totalKva)} kVA (${(ld * 100).roundToInt()}%).",
                        LogSeverity.ALERT,
                        null,
                    )
                )
            } else if (ld < 0.95) {
                overloaded = false
            }

            val tr = TransformerState(
                totalKw = totalKw,
                totalKva = totalKva,
                loadPercent = ld * 100.0,
                windingTempC = 35.0 + 55.0 * min(ld, 1.5).pow(2),
                campusPf = totalKw / max(totalKva, 0.1),
                maxDemandKva = max(state.transformer.maxDemandKva, totalKva),
                energyTodayKwh = if (advance) state.transformer.energyTodayKwh + totalKw * dtH else state.transformer.energyTodayKwh,
                overloaded = overloaded,
            )

            var nextHist = state.history
            var nextTime = state.simTimeMin
            if (advance) {
                tickCount++
                if (tickCount % 4 == 0) {
                    nextHist = (state.history + LoadPoint(totalKw, totalExp)).takeLast(60)
                }
                nextTime += dm
            }

            state.copy(
                blocks = nextBlocks,
                transformer = tr,
                wasteNowKw = wasteNow,
                totalWasteKwh = totalWasteKwh,
                history = nextHist,
                simTimeMin = nextTime,
            )
        }

        pendingLogs.forEach { (msg, sev, bid) -> appendLog(msg, sev, bid) }
        pendingPopups.forEach { p ->
            emitPopup(
                title = p.title,
                message = p.message,
                kind = p.kind,
                blockIndex = p.blockIndex,
                sendOsNotification = p.sendOs,
            )
        }
    }

    private fun appendLog(message: String, severity: LogSeverity, blockId: String?) {
        _uiState.update { state ->
            val entry = AlertLogEntry(
                id = nextLogId++,
                timestamp = formatTime(state.simTimeMin),
                message = message,
                severity = severity,
                blockId = blockId,
            )
            val unread = if (state.activeDestination != AppDestination.ALERTS &&
                (severity == LogSeverity.ALERT || severity == LogSeverity.WARNING)
            ) state.unreadAlerts + 1 else state.unreadAlerts
            state.copy(
                logs = (listOf(entry) + state.logs).take(40),
                unreadAlerts = unread,
            )
        }
    }

    private fun emitPopup(
        title: String,
        message: String,
        kind: PopupKind,
        blockIndex: Int?,
        sendOsNotification: Boolean = true,
        autoDismissMs: Long = 5500L,
    ) {
        val state = _uiState.value
        val chLabel = when (kind) {
            PopupKind.OVERLOAD -> "Grid Protection"
            PopupKind.VERIFIED -> "Supervisor Log"
            PopupKind.INFO -> "Room Switch"
            else -> activeChannelLabel(state.channels)
        }
        val id = nextPopupId++
        val popup = PopupNotification(
            id = id,
            title = title,
            message = message,
            channelLabel = chLabel,
            kind = kind,
            blockIndex = blockIndex,
        )
        _uiState.update { st ->
            st.copy(popups = (listOf(popup) + st.popups).take(2))
        }
        viewModelScope.launch {
            delay(autoDismissMs)
            dismissPopup(id)
        }
        if (sendOsNotification && state.channels.systemPopupsEnabled) {
            GridNotificationManager.showHeadsUpNotification(
                context = getApplication(),
                id = (id % 9000 + 1000).toInt(),
                title = title,
                body = message,
                channelTag = chLabel,
                kind = kind,
                blockIndex = blockIndex,
            )
        }
    }

    fun wasteExplanationFor(block: BlockState): String {
        val state = _uiState.value
        val (d, _) = dayAndHour(state.simTimeMin)
        return buildWasteReason(block, d, state.assumptions.tariffInr, state.assumptions.co2KgPerKwh)
    }

    private fun buildWasteReason(block: BlockState, day: Int, tariff: Double, co2: Double): String {
        fun countOn(i: Int) = (block.effectiveFixtureFraction(DeviceKind.entries[i]) * block.config.counts[i]).roundToInt()
        val ex = max(0.0, block.actualKw - block.expectedKw)
        val endReason = when {
            block.config.type == BlockType.HOSTEL -> "Daytime quiet hours (09:00-17:00) and rooms are empty"
            day >= 5 -> "No classes are scheduled today"
            else -> "Timetable ended at 17:00"
        }
        val primary = buildList {
            if (countOn(0) > 0) add("Lights (${countOn(0)}/${block.config.counts[0]})")
            if (countOn(1) > 0) add("Fans (${countOn(1)}/${block.config.counts[1]})")
        }
        val secondary = buildList {
            if (countOn(2) > 0) add("ACs (${countOn(2)}/${block.config.counts[2]})")
            if (countOn(3) > 0) add("monitors/PCs (${countOn(3)}/${block.config.counts[3]})")
        }
        val pText = if (primary.isNotEmpty()) "${primary.joinToString(" & ")} left ON" else "No lights or fans on"
        val sText = if (secondary.isNotEmpty()) " (secondary: ${secondary.joinToString(", ")} also active)" else ""
        return "Block ${block.config.id} (${block.config.name}) / ${block.activeRoomLabel}: $endReason. Camera counts ${block.occupancyCount} people. $pText$sText. Excess load ${format1(ex)} kW = ${formatInr(ex * tariff)}/hour and ${format1(ex * co2)} kg CO2/hour."
    }

    private fun activeChannelLabel(ch: com.example.model.ChannelSettings = _uiState.value.channels): String {
        val list = buildList {
            if (ch.whatsApp) add("WhatsApp")
            if (ch.telegram) add("Telegram")
            if (ch.email) add("Email")
        }
        return if (list.isEmpty()) "No channel" else list.joinToString(" + ")
    }

    private fun computeBaseKw(cfg: BlockConfig, catKw: List<Double>): Double {
        val f = if (cfg.type == BlockType.HOSTEL) listOf(1.0, 0.8, 0.0, 0.6) else listOf(0.9, 0.8, 0.8, 0.8)
        val sum = cfg.counts.indices.sumOf { i -> cfg.counts[i] * catKw[i] * f[i] }
        return max(0.5, sum)
    }

    private fun scheduleFraction(cfg: BlockConfig, d: Int, hr: Double): List<Double> {
        return if (cfg.type == BlockType.HOSTEL) {
            when {
                hr >= 6 && hr < 18 -> listOf(0.2, 0.1, 0.0, 0.1)
                hr >= 18 && hr < 23 -> listOf(1.0, 0.8, 0.0, 0.6)
                else -> listOf(0.4, 0.7, 0.0, 0.05)
            }
        } else {
            when {
                isWorking(d, hr) -> listOf(0.9, 0.8, 0.8, 0.8)
                d < 5 && hr >= 17 && hr < 17.1667 -> listOf(0.3, 0.2, 0.2, 0.1)
                else -> listOf(0.03, 0.0, 0.0, 0.02)
            }
        }
    }

    private data class PopupIntent(
        val title: String,
        val message: String,
        val kind: PopupKind,
        val blockIndex: Int?,
        val sendOs: Boolean,
    )

    companion object {
        private val inrFormatter = NumberFormat.getIntegerInstance(Locale("en", "IN"))

        fun dayAndHour(simMin: Double): Pair<Int, Double> {
            val d = (floor(simMin / 1440.0).toInt() % 7 + 7) % 7
            val hr = ((simMin % 1440.0) + 1440.0) % 1440.0 / 60.0
            return d to hr
        }

        fun isWorking(day: Int, hr: Double): Boolean = day < 5 && hr >= 9.0 && hr < 17.0

        fun formatTime(simMin: Double): String {
            val (d, _) = dayAndHour(simMin)
            val m = floor(((simMin % 1440.0) + 1440.0) % 1440.0).toInt()
            return "${SimulatorConstants.DAYS[d]} ${String.format(Locale.US, "%02d:%02d", m / 60, m % 60)}"
        }

        fun format1(n: Double): String = String.format(Locale.US, "%.1f", n)

        fun format2(n: Double): String = String.format(Locale.US, "%.2f", n)

        fun formatInr(n: Double): String = "₹${inrFormatter.format(n.roundToInt())}"

        fun formatMmSs(sec: Double): String {
            val s = max(0, ceil(sec).toInt())
            return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
        }
    }
}
