package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Toys
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BlockState
import com.example.model.DeviceKind
import com.example.model.SimulatorUiState
import com.example.ui.theme.GridAmber
import com.example.ui.theme.GridGreen
import com.example.ui.theme.GridRed
import com.example.ui.theme.GridTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SimulatorViewModel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

private data class HitTarget(
    val kind: DeviceKind,
    val index: Int,
    val center: Offset,
    val radiusPx: Float,
    val label: String,
    val isOn: Boolean,
)

private data class RoomVec(val x: Float, val y: Float, val z: Float)

private data class RoomProj(val x: Float, val y: Float, val scale: Float, val depth: Float)

private class RoomCam(
    val pos: RoomVec,
    val yaw: Float,
    val pitch: Float,
    val focal: Float,
    val cx: Float,
    val cy: Float,
) {
    private val sy = sin(yaw)
    private val cyaw = cos(yaw)
    private val sp = sin(pitch)
    private val cp = cos(pitch)

    fun project(wx: Float, wy: Float, wz: Float): RoomProj? {
        val dx = wx - pos.x
        val dy = wy - pos.y
        val dz = wz - pos.z
        // Rotate by -yaw around Y
        val rx = dx * cyaw - dz * sy
        val rz0 = dx * sy + dz * cyaw
        // Rotate by -pitch around X
        val ry = dy * cp - rz0 * sp
        val rz = dy * sp + rz0 * cp
        if (rz <= 0.25f) return null
        val s = focal / rz
        return RoomProj(cx + rx * s, cy - ry * s, s, rz)
    }
}

@Composable
fun WalkInsideRoomView(
    uiState: SimulatorUiState,
    onToggleDevice: (Int, DeviceKind, Int, Int) -> Unit,
    onSetRoomDevices: (Int, DeviceKind, Int, Boolean) -> Unit,
    onSelectBlock: (Int) -> Unit,
    onSelectRoom: (Int, Int) -> Unit,
    onStudentIn: () -> Unit,
    onStudentOut: () -> Unit,
    onExitWalk: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val block = uiState.selectedBlock
    val floor = uiState.walkFloor.coerceIn(0, block.config.floors - 1)
    val colors = GridTheme.colors
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current.density

    // Smooth first-person look & step position inside the room
    // Room dimensions: width X in [-3.8, 3.8], height Y in [0, 3.3], depth Z in [0, 9.2]
    var lookYaw by remember { mutableFloatStateOf(0f) }
    var lookPitch by remember { mutableFloatStateOf(0.08f) } // tilted slightly up so lights & fans shine clearly!
    var targetYaw by remember { mutableFloatStateOf(0f) }
    var targetPitch by remember { mutableFloatStateOf(0.08f) }
    var camZ by remember { mutableFloatStateOf(0.6f) }

    // Smooth fan rotation angles & velocities for realistic spin-down inertia!
    val fanAngles = remember(block.index, floor) { mutableStateMapOf<Int, Float>() }
    val fanSpeeds = remember(block.index, floor) { mutableStateMapOf<Int, Float>() }

    var frameSec by remember { mutableFloatStateOf(0f) }
    var lastNanos by remember { mutableLongStateOf(0L) }
    var hitTargets by remember { mutableStateOf<List<HitTarget>>(emptyList()) }
    var lastTappedPulse by remember { mutableStateOf<Pair<String, Float>?>(null) }

    val (_, hr) = SimulatorViewModel.dayAndHour(uiState.simTimeMin)
    val dayFactor = max(0.0, sin((hr - 6.0) / 12.0 * PI)).toFloat()

    val (lightsOn, lightsTotal) = block.roomOnCount(DeviceKind.LIGHT, floor)
    val (fansOn, fansTotal) = block.roomOnCount(DeviceKind.FAN, floor)
    val (acsOn, acsTotal) = block.roomOnCount(DeviceKind.AC, floor)
    val (pcsOn, pcsTotal) = block.roomOnCount(DeviceKind.PC, floor)

    val roomLightRatio = if (lightsTotal > 0) lightsOn.toFloat() / lightsTotal else 0f

    LaunchedEffect(block.index, floor) {
        lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1e9f).coerceIn(0.001f, 0.05f)
                lastNanos = nanos
                frameSec += dt
                lookYaw += (targetYaw - lookYaw) * 0.16f
                lookPitch += (targetPitch - lookPitch) * 0.16f

                // Update individual fan speeds smoothly (spins up fast, coasts smoothly to stop when turned OFF!)
                for (fi in 0 until fansTotal) {
                    val on = block.isDeviceOn(DeviceKind.FAN, floor, fi)
                    val targetSpd = if (on) 9.8f else 0f
                    val curSpd = fanSpeeds[fi] ?: if (on) 9.8f else 0f
                    val nextSpd = curSpd + (targetSpd - curSpd) * min(1f, dt * if (on) 4.2f else 1.55f)
                    val settled = if (!on && nextSpd < 0.08f) 0f else nextSpd
                    fanSpeeds[fi] = settled
                    fanAngles[fi] = ((fanAngles[fi] ?: (fi * 0.9f)) + settled * dt) % (PI.toFloat() * 2f)
                }
            }
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(20.dp)),
    ) {
        // Clean compact Walk Mode header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.panelElevated)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                onClick = onExitWalk,
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.hairline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("exit_walk_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurface)
                    Text("Campus", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Inside ${block.config.roomNumbers[floor]} · ${block.config.rooms[floor]}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = colors.accent, modifier = Modifier.size(13.dp))
                    Text(
                        "Tap any Light, Fan, AC or PC to switch ON/OFF",
                        fontSize = 10.5.sp,
                        color = colors.accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Surface(
                color = if (block.occupancyCount > 0) colors.ok.copy(alpha = 0.16f) else colors.alert.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (block.occupancyCount > 0) colors.ok else colors.alert),
            ) {
                Text(
                    text = "${SimulatorViewModel.format1(block.displayKw)} kW",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.5.sp,
                    color = if (block.occupancyCount > 0) colors.ok else colors.alert,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // Interactive 3D Classroom / Lab / Hostel Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(block.index, floor) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var moved = 0f
                        var last = down.position
                        do {
                            val ev = awaitPointerEvent()
                            val p = ev.changes.firstOrNull { it.pressed }
                            if (p != null) {
                                val delta = p.position - last
                                last = p.position
                                moved += hypot(delta.x, delta.y)
                                targetYaw = (targetYaw - delta.x * 0.0045f).coerceIn(-0.62f, 0.62f)
                                targetPitch = (targetPitch - delta.y * 0.0045f).coerceIn(-0.24f, 0.42f)
                                if (moved > 8f && p.positionChanged()) p.consume()
                            }
                        } while (ev.changes.any { it.pressed })

                        // Generous single-tap hit detection on lights, fans, ACs, PCs!
                        if (moved < 18f) {
                            val best = hitTargets
                                .map { t -> t to hypot(down.position.x - t.center.x, down.position.y - t.center.y) }
                                .filter { (t, dist) -> dist <= t.radiusPx }
                                .minByOrNull { it.second }
                            if (best != null) {
                                val target = best.first
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                lastTappedPulse = "${target.kind.prefix}_${target.index}" to frameSec
                                onToggleDevice(block.index, target.kind, floor, target.index)
                            }
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w < 8f || h < 8f) return@Canvas

                val focal = min(w, h) * 0.86f
                val cam = RoomCam(
                    pos = RoomVec(0f, 1.52f, camZ),
                    yaw = lookYaw,
                    pitch = lookPitch,
                    focal = focal,
                    cx = w * 0.5f,
                    cy = h * 0.54f,
                )

                val hw = 3.8f
                val roomH = 3.35f
                val depth = 9.0f

                // Room brightness smoothly responds to daylight AND how many tube lights are ON!
                val bright = (0.34f + 0.34f * dayFactor + 0.38f * roomLightRatio).coerceIn(0.28f, 1f)
                val facadeTint = Color(block.config.facadeHex)
                val wallBase = lerp(Color(0xFF1F2A3A), lerp(Color(0xFFF6F8FB), facadeTint, 0.25f), bright)
                val wallSideL = lerp(Color(0xFF182230), lerp(Color(0xFFE7EDF4), facadeTint, 0.28f), bright)
                val wallSideR = lerp(Color(0xFF1B2534), lerp(Color(0xFFEDF2F7), facadeTint, 0.22f), bright)
                val ceilingCol = lerp(Color(0xFF202A3A), Color(0xFFFFFFFF), bright)
                val floorCol = lerp(Color(0xFF19222D), Color(0xFFE2E8F0), bright)
                val gridLineCol = lerp(Color(0xFF2B3A4E), Color(0xFFCBD5E1), bright)

                // Draw room shell
                // Back wall
                drawRoomQuad(cam, -hw, 0f, depth, hw, 0f, depth, hw, roomH, depth, -hw, roomH, depth, wallBase)
                // Left wall
                drawRoomQuad(cam, -hw, 0f, 0.1f, -hw, 0f, depth, -hw, roomH, depth, -hw, roomH, 0.1f, wallSideL)
                // Right wall
                drawRoomQuad(cam, hw, 0f, depth, hw, 0f, 0.1f, hw, roomH, 0.1f, hw, roomH, depth, wallSideR)
                // Ceiling
                drawRoomQuad(cam, -hw, roomH, 0.1f, hw, roomH, 0.1f, hw, roomH, depth, -hw, roomH, depth, ceilingCol)
                // Floor
                drawRoomQuad(cam, -hw, 0f, depth, hw, 0f, depth, hw, 0f, 0.1f, -hw, 0f, 0.1f, floorCol)

                // Floor tiles grid
                for (tx in -3..3) {
                    drawRoomLine(cam, tx.toFloat(), 0.01f, 0.2f, tx.toFloat(), 0.01f, depth, gridLineCol, 1.2f)
                }
                for (tz in 1..8) {
                    drawRoomLine(cam, -hw, 0.01f, tz.toFloat(), hw, 0.01f, tz.toFloat(), gridLineCol, 1.2f)
                }

                // Subtle ceiling panel grid
                for (tz in listOf(2.4f, 4.6f, 6.8f)) {
                    drawRoomLine(cam, -hw, roomH - 0.01f, tz, hw, roomH - 0.01f, tz, gridLineCol.copy(alpha = 0.55f), 1.1f)
                }

                // Room corner structural lines
                val edgeCol = lerp(Color(0xFF334155), Color(0xFFBAC6D4), bright)
                drawRoomLine(cam, -hw, 0f, depth, -hw, roomH, depth, edgeCol, 2f)
                drawRoomLine(cam, hw, 0f, depth, hw, roomH, depth, edgeCol, 2f)
                drawRoomLine(cam, -hw, roomH, depth, hw, roomH, depth, edgeCol, 2f)
                drawRoomLine(cam, -hw, 0f, depth, hw, 0f, depth, edgeCol, 2f)

                // Large Campus Windows on Right Wall
                val skyTop = lerp(Color(0xFF0A1628), Color(0xFF38BDF8), dayFactor)
                val skyBot = lerp(Color(0xFF1A2E47), Color(0xFFBAE6FD), dayFactor)
                listOf(2.8f, 6.1f).forEach { wz ->
                    drawRoomQuad(cam, hw - 0.02f, 1.0f, wz - 1.1f, hw - 0.02f, 1.0f, wz + 1.1f, hw - 0.02f, 2.55f, wz + 1.1f, hw - 0.02f, 2.55f, wz - 1.1f, lerp(skyTop, skyBot, 0.55f))
                    // Window frame & divider
                    drawRoomLine(cam, hw - 0.04f, 1.0f, wz - 1.1f, hw - 0.04f, 2.55f, wz - 1.1f, Color(0xFF475569), 3f)
                    drawRoomLine(cam, hw - 0.04f, 1.0f, wz + 1.1f, hw - 0.04f, 2.55f, wz + 1.1f, Color(0xFF475569), 3f)
                    drawRoomLine(cam, hw - 0.04f, 1.0f, wz - 1.1f, hw - 0.04f, 1.0f, wz + 1.1f, Color(0xFF475569), 3f)
                    drawRoomLine(cam, hw - 0.04f, 2.55f, wz - 1.1f, hw - 0.04f, 2.55f, wz + 1.1f, Color(0xFF475569), 3f)
                    drawRoomLine(cam, hw - 0.04f, 1.0f, wz, hw - 0.04f, 2.55f, wz, Color(0xFF64748B), 2f)
                }

                // Front Smartboard / Classroom Board on Back Wall
                drawRoomQuad(cam, -2.25f, 1.0f, depth - 0.04f, 2.25f, 1.0f, depth - 0.04f, 2.25f, 2.38f, depth - 0.04f, -2.25f, 2.38f, depth - 0.04f, Color(0xFF0F2922))
                drawRoomQuad(cam, -2.25f, 1.0f, depth - 0.04f, 2.25f, 1.0f, depth - 0.04f, 2.25f, 2.38f, depth - 0.04f, -2.25f, 2.38f, depth - 0.04f, Color.Transparent, outline = Color(0xFF8B5E3C), strokeWidth = 5f)

                // Student / Teacher Desks
                val deskWood = lerp(Color(0xFF5A402A), Color(0xFFA47551), bright)
                val deskTop = lerp(Color(0xFF6E4E34), Color(0xFFC2956B), bright)
                for (row in 0..1) {
                    val dz = 3.9f + row * 2.55f
                    listOf(-2.0f, 0f, 2.0f).forEach { dx ->
                        drawRoomQuad(cam, dx - 0.65f, 0.72f, dz - 0.35f, dx + 0.65f, 0.72f, dz - 0.35f, dx + 0.65f, 0.72f, dz + 0.35f, dx - 0.65f, 0.72f, dz + 0.35f, deskTop, outline = deskWood, strokeWidth = 1.5f)
                        drawRoomLine(cam, dx - 0.58f, 0f, dz - 0.3f, dx - 0.58f, 0.72f, dz - 0.3f, Color(0xFF475569), 2.5f)
                        drawRoomLine(cam, dx + 0.58f, 0f, dz - 0.3f, dx + 0.58f, 0.72f, dz - 0.3f, Color(0xFF475569), 2.5f)
                    }
                }

                // Animated Student standing in the classroom when occupied
                if (block.occupancyCount > 0) {
                    val sx = sin(frameSec * 0.65f) * 0.9f
                    val sz = 7.45f
                    val head = cam.project(sx, 1.56f, sz)
                    val neck = cam.project(sx, 1.38f, sz)
                    val hip = cam.project(sx, 0.85f, sz)
                    val footL = cam.project(sx - 0.14f, 0.02f, sz)
                    val footR = cam.project(sx + 0.14f, 0.02f, sz)
                    if (head != null && neck != null && hip != null && footL != null && footR != null) {
                        val r = (head.scale * 0.16f).coerceIn(8f, 26f)
                        drawLine(Color(0xFF1E3A5F), Offset(hip.x, hip.y), Offset(footL.x, footL.y), strokeWidth = r * 0.75f, cap = StrokeCap.Round)
                        drawLine(Color(0xFF1E3A5F), Offset(hip.x, hip.y), Offset(footR.x, footR.y), strokeWidth = r * 0.75f, cap = StrokeCap.Round)
                        drawLine(Color(0xFF0284C7), Offset(neck.x, neck.y), Offset(hip.x, hip.y), strokeWidth = r * 1.45f, cap = StrokeCap.Round)
                        drawCircle(Color(0xFFF3CBA5), r * 0.82f, Offset(head.x, head.y))
                        // Green occupancy detection ring around student
                        drawRect(
                            GridGreen.copy(alpha = 0.78f),
                            topLeft = Offset(head.x - r * 1.8f, head.y - r * 1.3f),
                            size = Size(r * 3.6f, (footL.y - head.y) + r * 1.8f),
                            style = Stroke(2f),
                        )
                    }
                }

                val nextTargets = mutableListOf<HitTarget>()

                // === 1. WALL-MOUNTED SPLIT ACs (Left wall, tappable!) ===
                for (ai in 0 until acsTotal) {
                    val az = 3.0f + ai * (4.6f / max(acsTotal, 1).toFloat())
                    val isOn = block.isDeviceOn(DeviceKind.AC, floor, ai)
                    val acCenter = cam.project(-hw + 0.18f, 2.48f, az)
                    if (acCenter != null) {
                        val wBox = (acCenter.scale * 0.56f).coerceIn(28f, 68f)
                        val hBox = (acCenter.scale * 0.24f).coerceIn(14f, 34f)
                        drawRoundRect(
                            if (isOn) Color(0xFFFFFFFF) else Color(0xFFCBD5E1),
                            topLeft = Offset(acCenter.x - wBox * 0.42f, acCenter.y - hBox * 0.5f),
                            size = Size(wBox, hBox),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        drawRoundRect(
                            Color(0xFF334155),
                            topLeft = Offset(acCenter.x - wBox * 0.42f, acCenter.y - hBox * 0.5f),
                            size = Size(wBox, hBox),
                            cornerRadius = CornerRadius(6f, 6f),
                            style = Stroke(2f),
                        )
                        // Louver slit
                        drawLine(
                            Color(0xFF475569),
                            Offset(acCenter.x - wBox * 0.3f, acCenter.y + hBox * 0.25f),
                            Offset(acCenter.x + wBox * 0.45f, acCenter.y + hBox * 0.25f),
                            strokeWidth = 3f,
                        )
                        // Green LED indicator when ON
                        drawCircle(
                            if (isOn) GridGreen else Color(0xFF64748B),
                            radius = 4.5f,
                            center = Offset(acCenter.x + wBox * 0.38f, acCenter.y - hBox * 0.15f),
                        )
                        // Animated cool breeze waves when ON
                        if (isOn) {
                            for (wv in 0..2) {
                                val shift = ((frameSec * 28f) + wv * 14f) % 42f
                                drawLine(
                                    Color(0xFF38BDF8).copy(alpha = (1f - shift / 42f) * 0.72f),
                                    Offset(acCenter.x + wBox * 0.12f + shift, acCenter.y + hBox * 0.55f + shift * 0.32f),
                                    Offset(acCenter.x + wBox * 0.22f + shift, acCenter.y + hBox * 0.85f + shift * 0.32f),
                                    strokeWidth = 2.6f,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                        nextTargets.add(
                            HitTarget(
                                kind = DeviceKind.AC,
                                index = ai,
                                center = Offset(acCenter.x, acCenter.y),
                                radiusPx = max(wBox * 0.75f, 34f * density),
                                label = "AC${ai + 1}",
                                isOn = isOn,
                            ),
                        )
                    }
                }

                // === 2. LAB PCs ON DESKS (tappable!) ===
                for (pi in 0 until pcsTotal) {
                    val row = pi / 3
                    val col = pi % 3
                    val px = -2.0f + col * 2.0f
                    val pz = 3.9f + row * 2.55f
                    val isOn = block.isDeviceOn(DeviceKind.PC, floor, pi)
                    val mp = cam.project(px, 0.96f, pz)
                    if (mp != null) {
                        val mw = (mp.scale * 0.54f).coerceIn(22f, 52f)
                        val mh = mw * 0.64f
                        // Monitor stand
                        drawLine(Color(0xFF475569), Offset(mp.x, mp.y + mh * 0.48f), Offset(mp.x, mp.y + mh * 0.74f), strokeWidth = 4f)
                        drawLine(Color(0xFF475569), Offset(mp.x - mw * 0.22f, mp.y + mh * 0.74f), Offset(mp.x + mw * 0.22f, mp.y + mh * 0.74f), strokeWidth = 3f)
                        // Screen bezel
                        drawRoundRect(
                            Color(0xFF1E293B),
                            topLeft = Offset(mp.x - mw / 2f, mp.y - mh / 2f),
                            size = Size(mw, mh),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                        drawRoundRect(
                            if (isOn) Color(0xFF38BDF8) else Color(0xFF334155),
                            topLeft = Offset(mp.x - mw * 0.42f, mp.y - mh * 0.40f),
                            size = Size(mw * 0.84f, mh * 0.76f),
                            cornerRadius = CornerRadius(2f, 2f),
                        )
                        if (isOn) {
                            drawCircle(Color(0xFFBAE6FD).copy(alpha = 0.5f), mw * 0.52f, Offset(mp.x, mp.y))
                        }
                        nextTargets.add(
                            HitTarget(
                                kind = DeviceKind.PC,
                                index = pi,
                                center = Offset(mp.x, mp.y),
                                radiusPx = max(mw * 0.85f, 32f * density),
                                label = "PC${pi + 1}",
                                isOn = isOn,
                            ),
                        )
                    }
                }

                // === 3. CEILING LED TUBE LIGHTS (8 large fixtures in 2x4 grid, tappable!) ===
                for (li in 0 until lightsTotal) {
                    val row = li / 4
                    val col = li % 4
                    val lx = -2.4f + col * 1.6f
                    val lz = 2.8f + row * 3.1f
                    val isOn = block.isDeviceOn(DeviceKind.LIGHT, floor, li)
                    val pL = cam.project(lx - 0.52f, roomH - 0.09f, lz)
                    val pR = cam.project(lx + 0.52f, roomH - 0.09f, lz)
                    val pMid = cam.project(lx, roomH - 0.09f, lz)
                    if (pL != null && pR != null && pMid != null) {
                        val barThick = (pMid.scale * 0.10f).coerceIn(7f, 16f)

                        // Warm downward light cone when ON
                        if (isOn) {
                            val conePath = Path().apply {
                                moveTo(pL.x, pL.y + barThick * 0.5f)
                                lineTo(pR.x, pR.y + barThick * 0.5f)
                                lineTo(pR.x + barThick * 3.2f, pR.y + barThick * 8.5f)
                                lineTo(pL.x - barThick * 3.2f, pL.y + barThick * 8.5f)
                                close()
                            }
                            drawPath(
                                conePath,
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFFFFF3A0).copy(alpha = 0.42f), Color(0xFFFFF3A0).copy(alpha = 0.0f)),
                                    startY = pMid.y,
                                    endY = pMid.y + barThick * 8.5f,
                                ),
                            )
                            drawCircle(
                                Color(0xFFFFE566).copy(alpha = 0.35f),
                                radius = (pMid.scale * 0.55f).coerceIn(22f, 52f),
                                center = Offset(pMid.x, pMid.y),
                            )
                        }

                        // Fixture housing
                        drawLine(
                            Color(0xFF334155),
                            Offset(pL.x, pL.y - 2f),
                            Offset(pR.x, pR.y - 2f),
                            strokeWidth = barThick + 4f,
                            cap = StrokeCap.Round,
                        )
                        // Glowing LED tube bar
                        drawLine(
                            if (isOn) Color(0xFFFFFDE7) else Color(0xFF64748B),
                            Offset(pL.x, pL.y),
                            Offset(pR.x, pR.y),
                            strokeWidth = barThick,
                            cap = StrokeCap.Round,
                        )

                        nextTargets.add(
                            HitTarget(
                                kind = DeviceKind.LIGHT,
                                index = li,
                                center = Offset(pMid.x, pMid.y),
                                radiusPx = max(hypot(pR.x - pL.x, pR.y - pL.y) * 0.68f, 34f * density),
                                label = "L${li + 1}",
                                isOn = isOn,
                            ),
                        )
                    }
                }

                // === 4. SPINNING 3-BLADE CEILING FANS (6 large fans in 2x3 grid, tappable!) ===
                for (fi in 0 until fansTotal) {
                    val row = fi / 3
                    val col = fi % 3
                    val fx = -2.05f + col * 2.05f
                    val fz = 3.85f + row * 2.75f
                    val isOn = block.isDeviceOn(DeviceKind.FAN, floor, fi)
                    val speed = fanSpeeds[fi] ?: if (isOn) 9.8f else 0f
                    val angle = fanAngles[fi] ?: (fi * 0.9f)
                    val ceilingMount = cam.project(fx, roomH - 0.02f, fz)
                    val hub = cam.project(fx, roomH - 0.56f, fz)
                    if (ceilingMount != null && hub != null) {
                        val radiusPx = (hub.scale * 0.68f).coerceIn(28f, 72f)
                        // Downrod
                        drawLine(
                            Color(0xFF334155),
                            Offset(ceilingMount.x, ceilingMount.y),
                            Offset(hub.x, hub.y),
                            strokeWidth = 3.8f,
                            cap = StrokeCap.Round,
                        )
                        // Motion-blur swirl ring while spinning!
                        if (speed > 0.6f) {
                            val blurAlpha = (speed / 10f).coerceIn(0f, 1f) * 0.36f
                            drawOval(
                                Color(0xFF38BDF8).copy(alpha = blurAlpha),
                                topLeft = Offset(hub.x - radiusPx, hub.y - radiusPx * 0.38f),
                                size = Size(radiusPx * 2f, radiusPx * 0.76f),
                                style = Stroke(width = 3.5f),
                            )
                        }
                        // 3 wide aerodynamic blades
                        val bladeCol = if (speed > 0.3f) Color(0xFF0F172A) else Color(0xFF475569)
                        val bladeEdge = if (isOn) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                        for (bl in 0..2) {
                            val a = angle + bl * (PI.toFloat() * 2f / 3f)
                            val tipX = hub.x + cos(a) * radiusPx
                            val tipY = hub.y + sin(a) * radiusPx * 0.38f
                            drawLine(bladeEdge, Offset(hub.x, hub.y), Offset(tipX, tipY), strokeWidth = (radiusPx * 0.22f).coerceIn(6f, 14f), cap = StrokeCap.Round)
                            drawLine(bladeCol, Offset(hub.x, hub.y), Offset(tipX, tipY), strokeWidth = (radiusPx * 0.16f).coerceIn(4f, 10f), cap = StrokeCap.Round)
                        }
                        // Center motor hub
                        val hubR = (radiusPx * 0.20f).coerceIn(6f, 13f)
                        drawCircle(Color(0xFF0F172A), hubR, Offset(hub.x, hub.y))
                        drawCircle(if (isOn) GridGreen else Color(0xFF94A3B8), hubR * 0.48f, Offset(hub.x, hub.y))

                        nextTargets.add(
                            HitTarget(
                                kind = DeviceKind.FAN,
                                index = fi,
                                center = Offset(hub.x, hub.y),
                                radiusPx = max(radiusPx * 1.05f, 36f * density),
                                label = "F${fi + 1}",
                                isOn = isOn,
                            ),
                        )
                    }
                }

                hitTargets = nextTargets
            }

            // Crisp floating clickable badges over every Light, Fan, AC, and PC for ultra-easy tapping!
            hitTargets.forEach { t ->
                val dx = (t.center.x / density) - 22f
                val dy = (t.center.y / density) + (if (t.kind == DeviceKind.LIGHT) 10f else 18f)
                val badgeBg by animateColorAsState(
                    when {
                        !t.isOn -> Color(0xD6334155)
                        t.kind == DeviceKind.LIGHT -> Color(0xFFF59E0B)
                        t.kind == DeviceKind.FAN -> Color(0xFF0284C7)
                        t.kind == DeviceKind.AC -> Color(0xFF059669)
                        else -> Color(0xFF0EA5E9)
                    },
                    label = "devBadgeBg",
                )
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        lastTappedPulse = "${t.kind.prefix}_${t.index}" to frameSec
                        onToggleDevice(block.index, t.kind, floor, t.index)
                    },
                    color = badgeBg,
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, if (t.isOn) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = dx.coerceAtLeast(4f).dp, top = dy.coerceAtLeast(4f).dp)
                        .testTag("room_device_${t.kind.prefix}_${t.index}"),
                ) {
                    Text(
                        text = "${t.label} ${if (t.isOn) "ON" else "OFF"}",
                        color = Color.White,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }

            // Smartboard room title overlay aligned near top center back wall
            Surface(
                color = Color(0xCC0F2922),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.4f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp),
            ) {
                Text(
                    "Block ${block.config.id} · ${block.config.roomNumbers[floor]}  |  L:$lightsOn/$lightsTotal · F:$fansOn/$fansTotal${if (acsTotal > 0) " · AC:$acsOn/$acsTotal" else ""}",
                    color = Color(0xFFD1FAE5),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            // Compact corner CCTV live indicator inside Walk Mode
            CctvPreviewCard(
                block = block,
                frameSec = frameSec,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
            )

            // Student IN / OUT pills on bottom right
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Surface(
                    onClick = onStudentIn,
                    color = GridGreen,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("walk_student_in"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.PersonAdd, null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Text("In", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Surface(
                    onClick = onStudentOut,
                    color = GridRed,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("walk_student_out"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Text("Out", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // Clean Room Switch Dock below the interior canvas (Block + Room + Quick Toggle Pills!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.panelElevated)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                uiState.blocks.forEachIndexed { idx, b ->
                    val sel = idx == uiState.selectedBlockIndex
                    Surface(
                        onClick = { onSelectBlock(idx) },
                        color = if (sel) colors.accent else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sel) colors.accent else colors.hairline),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            b.config.id,
                            color = if (sel) colors.onAccent else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                block.config.roomNumbers.forEachIndexed { rIdx, num ->
                    val sel = rIdx == floor
                    Surface(
                        onClick = { onSelectRoom(block.index, rIdx) },
                        color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (sel) colors.accent else colors.hairline),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            num,
                            color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else colors.muted,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QuickRoomSwitchChip(
                    label = if (lightsOn > 0) "Lights OFF ($lightsOn)" else "Lights ON",
                    icon = Icons.Rounded.Lightbulb,
                    active = lightsOn > 0,
                    activeColor = GridAmber,
                    tag = "quick_room_lights",
                ) {
                    onSetRoomDevices(block.index, DeviceKind.LIGHT, floor, lightsOn == 0)
                }
                QuickRoomSwitchChip(
                    label = if (fansOn > 0) "Fans OFF ($fansOn)" else "Fans ON",
                    icon = Icons.Rounded.Toys,
                    active = fansOn > 0,
                    activeColor = colors.accent,
                    tag = "quick_room_fans",
                ) {
                    onSetRoomDevices(block.index, DeviceKind.FAN, floor, fansOn == 0)
                }
                if (acsTotal > 0) {
                    QuickRoomSwitchChip(
                        label = if (acsOn > 0) "ACs OFF ($acsOn)" else "ACs ON",
                        icon = Icons.Rounded.AcUnit,
                        active = acsOn > 0,
                        activeColor = GridGreen,
                        tag = "quick_room_acs",
                    ) {
                        onSetRoomDevices(block.index, DeviceKind.AC, floor, acsOn == 0)
                    }
                }
                if (pcsTotal > 0) {
                    QuickRoomSwitchChip(
                        label = if (pcsOn > 0) "PCs OFF ($pcsOn)" else "PCs ON",
                        icon = Icons.Rounded.Computer,
                        active = pcsOn > 0,
                        activeColor = Color(0xFF0EA5E9),
                        tag = "quick_room_pcs",
                    ) {
                        onSetRoomDevices(block.index, DeviceKind.PC, floor, pcsOn == 0)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickRoomSwitchChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    activeColor: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = if (active) activeColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (active) activeColor else GridTheme.colors.hairline),
        modifier = Modifier.minimumInteractiveComponentSize().testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = if (active) activeColor else GridTheme.colors.muted, modifier = Modifier.size(14.dp))
            Text(
                label,
                color = if (active) MaterialTheme.colorScheme.onSurface else GridTheme.colors.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun DrawScope.drawRoomLine(
    cam: RoomCam,
    x1: Float, y1: Float, z1: Float,
    x2: Float, y2: Float, z2: Float,
    color: Color,
    strokeWidth: Float,
) {
    val p1 = cam.project(x1, y1, z1) ?: return
    val p2 = cam.project(x2, y2, z2) ?: return
    drawLine(color, Offset(p1.x, p1.y), Offset(p2.x, p2.y), strokeWidth = strokeWidth, cap = StrokeCap.Round)
}

private fun DrawScope.drawRoomQuad(
    cam: RoomCam,
    x1: Float, y1: Float, z1: Float,
    x2: Float, y2: Float, z2: Float,
    x3: Float, y3: Float, z3: Float,
    x4: Float, y4: Float, z4: Float,
    fill: Color,
    outline: Color? = null,
    strokeWidth: Float = 1f,
) {
    val p1 = cam.project(x1, y1, z1) ?: return
    val p2 = cam.project(x2, y2, z2) ?: return
    val p3 = cam.project(x3, y3, z3) ?: return
    val p4 = cam.project(x4, y4, z4) ?: return
    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        lineTo(p4.x, p4.y)
        close()
    }
    if (fill.alpha > 0f) drawPath(path, fill)
    if (outline != null) drawPath(path, outline, style = Stroke(width = strokeWidth))
}
