package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BlockState
import com.example.model.BlockStatus
import com.example.model.BlockType
import com.example.model.CameraViewPreset
import com.example.model.DeviceKind
import com.example.model.SimulatorUiState
import com.example.ui.theme.CampusPrimaryDark
import com.example.ui.theme.GridAmber
import com.example.ui.theme.GridGreen
import com.example.ui.theme.GridOrange
import com.example.ui.theme.GridRed
import com.example.ui.theme.GridTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SimulatorViewModel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class Proj(val x: Float, val y: Float, val depth: Float, val scale: Float)

private data class TreeDef(val x: Float, val z: Float, val scale: Float, val cone: Boolean, val shade: Int)

private data class LampDef(val x: Float, val z: Float, val armX: Float, val armZ: Float)

private class CamBasis(
    val camPos: Vec3,
    val right: Vec3,
    val up: Vec3,
    val forward: Vec3,
    val focalPx: Float,
    val cx: Float,
    val cy: Float,
) {
    fun project(wx: Float, wy: Float, wz: Float): Proj? {
        val dx = wx - camPos.x
        val dy = wy - camPos.y
        val dz = wz - camPos.z
        val zCam = dx * forward.x + dy * forward.y + dz * forward.z
        if (zCam <= 0.35f) return null
        val xCam = dx * right.x + dy * right.y + dz * right.z
        val yCam = dx * up.x + dy * up.y + dz * up.z
        val s = focalPx / zCam
        return Proj(cx + xCam * s, cy - yCam * s, zCam, s)
    }
}

private fun makeTrees(): List<TreeDef> {
    var seed = 7L
    fun rnd(): Float {
        seed = (seed * 16807L) % 2147483647L
        return seed.toFloat() / 2147483647f
    }
    val blocks = com.example.model.SimulatorConstants.BLOCK_CONFIGS
    val list = mutableListOf<TreeDef>()
    var gx = -14.5f
    while (gx <= 14.5f) {
        var gz = -10.2f
        while (gz <= 10.2f) {
            val px = gx + (rnd() - 0.5f) * 1.1f
            val pz = gz + (rnd() - 0.5f) * 1.1f
            val blocked = blocks.any { abs(px - it.x) < 2.5f && abs(pz - it.z) < 2.15f } ||
                abs(pz) < 1.35f ||
                abs(abs(px) - 2.4f) < 1.15f ||
                (px < -5.2f && px > -11.8f && abs(pz) < 2.6f)
            if (rnd() < 0.42f && !blocked) {
                list.add(TreeDef(px, pz, 0.78f + rnd() * 0.65f, rnd() < 0.55f, (rnd() * 3).toInt().coerceIn(0, 2)))
            }
            gz += 2.1f
        }
        gx += 2.1f
    }
    return list
}

private fun makeLamps(): List<LampDef> {
    val list = mutableListOf<LampDef>()
    for (k in -5..5 step 2) {
        val q = if (k % 2 != 0) 1f else -1f
        list.add(LampDef(k * 2.5f, q * 0.85f, 0f, -q * 0.28f))
    }
    listOf(-1f, 1f).forEach { q ->
        listOf(-7f, -3.5f, 3.5f, 7f).forEach { z ->
            list.add(LampDef(q * 1.85f, z, q * 0.28f, 0f))
        }
    }
    return list
}

@Composable
fun CampusStageCard(
    uiState: SimulatorUiState,
    onSelectPreset: (CameraViewPreset) -> Unit,
    onToggleRoofs: () -> Unit,
    onToggleTour: () -> Unit,
    onToggleWalk: () -> Unit,
    onStepWalkFloor: (Int) -> Unit,
    onStudentIn: () -> Unit,
    onStudentOut: () -> Unit,
    onSelectBlock: (Int, Boolean) -> Unit,
    onStepVisuals: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    val trees = remember { makeTrees() }
    val lamps = remember { makeLamps() }

    // Camera orbit states
    var theta by remember { mutableFloatStateOf(0.62f) }
    var phi by remember { mutableFloatStateOf(0.95f) }
    var radius by remember { mutableFloatStateOf(20.5f) }
    var targetTheta by remember { mutableFloatStateOf(0.62f) }
    var targetPhi by remember { mutableFloatStateOf(0.95f) }
    var targetRadius by remember { mutableFloatStateOf(20.5f) }
    var lookX by remember { mutableFloatStateOf(-0.6f) }
    var lookY by remember { mutableFloatStateOf(0.9f) }
    var lookZ by remember { mutableFloatStateOf(0.0f) }
    var targetLookX by remember { mutableFloatStateOf(-0.6f) }
    var targetLookY by remember { mutableFloatStateOf(0.9f) }
    var targetLookZ by remember { mutableFloatStateOf(0.0f) }

    // Walk mode states
    var walkX by remember { mutableFloatStateOf(0f) }
    var walkZ by remember { mutableFloatStateOf(0f) }
    var walkYaw by remember { mutableFloatStateOf(0f) }
    var walkPitch by remember { mutableFloatStateOf(-0.08f) }
    var walkMoveFwd by remember { mutableFloatStateOf(0f) }
    var walkMoveTurn by remember { mutableFloatStateOf(0f) }
    var walkY by remember { mutableFloatStateOf(0.55f) }

    // Animation ticker (~60fps)
    var frameSec by remember { mutableFloatStateOf(0f) }
    var lastFrameNanos by remember { mutableLongStateOf(0L) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var isDragging by remember { mutableStateOf(false) }

    val selected = uiState.selectedBlock
    val aspectPortrait = canvasSize.width < canvasSize.height

    // Smooth camera presets reaction
    LaunchedEffect(uiState.cameraPreset, uiState.selectedBlockIndex, aspectPortrait) {
        val portraitBoost = if (aspectPortrait) 1.38f else 1.0f
        when (uiState.cameraPreset) {
            CameraViewPreset.OVERVIEW -> {
                targetLookX = -0.6f; targetLookY = 0.8f; targetLookZ = 0f
                targetPhi = 0.94f; targetTheta = 0.62f; targetRadius = 21.5f * portraitBoost
            }
            CameraViewPreset.GROUND -> {
                targetLookX = 0f; targetLookY = 0.9f; targetLookZ = 0f
                targetPhi = 1.36f; targetTheta = 0.42f; targetRadius = 11.5f * portraitBoost
            }
            CameraViewPreset.TOP -> {
                targetLookX = -0.4f; targetLookY = 0.5f; targetLookZ = 0f
                targetPhi = 0.16f; targetTheta = 0.02f; targetRadius = 24.5f * portraitBoost
            }
            CameraViewPreset.TRANSFORMER -> {
                targetLookX = -8.2f; targetLookY = 0.9f; targetLookZ = 0f
                targetPhi = 1.08f; targetTheta = 0.86f; targetRadius = 7.8f * portraitBoost
            }
            CameraViewPreset.BLOCK -> {
                targetLookX = selected.config.x
                targetLookY = selected.config.floors * 0.42f
                targetLookZ = selected.config.z
                targetPhi = 1.12f
                targetTheta = if (selected.config.z < 0f) 0.35f else PI.toFloat() - 0.35f
                targetRadius = 8.4f * portraitBoost
            }
            CameraViewPreset.INSIDE -> {
                targetLookX = selected.config.x
                targetLookY = selected.config.floors * 0.35f
                targetLookZ = selected.config.z
                targetPhi = 0.55f
                targetTheta = 0.08f
                targetRadius = 6.8f * portraitBoost
            }
        }
    }

    LaunchedEffect(uiState.walkMode) {
        if (uiState.walkMode) {
            walkX = selected.config.x
            walkZ = 0f
            walkYaw = if (selected.config.z < 0f) PI.toFloat() else 0f
            walkPitch = -0.05f
            walkY = 0.55f
        }
    }

    LaunchedEffect(uiState.tourActive, uiState.walkMode) {
        lastFrameNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastFrameNanos == 0L) 0.016f else ((nanos - lastFrameNanos) / 1e9f).coerceIn(0.001f, 0.05f)
                lastFrameNanos = nanos
                frameSec += dt
                onStepVisuals(dt, frameSec)

                if (uiState.tourActive && !isDragging && !uiState.walkMode) {
                    targetTheta += 0.42f * dt
                }
                if (uiState.walkMode) {
                    walkYaw += walkMoveTurn * 1.6f * dt
                    val speed = 3.0f * dt
                    walkX = (walkX + sin(walkYaw) * walkMoveFwd * speed).coerceIn(-14.5f, 14.5f)
                    walkZ = (walkZ + cos(walkYaw) * walkMoveFwd * speed).coerceIn(-10.5f, 10.5f)
                    val targetY = 0.55f + uiState.walkFloor * 0.85f
                    walkY += (targetY - walkY) * min(1f, dt * 5f)
                } else {
                    theta += (targetTheta - theta) * 0.12f
                    phi += (targetPhi - phi) * 0.12f
                    radius += (targetRadius - radius) * 0.12f
                    lookX += (targetLookX - lookX) * 0.10f
                    lookY += (targetLookY - lookY) * 0.10f
                    lookZ += (targetLookZ - lookZ) * 0.10f
                }
            }
        }
    }

    val (_, hr) = SimulatorViewModel.dayAndHour(uiState.simTimeMin)
    val dayFactor = max(0.0, sin((hr - 6.0) / 12.0 * PI)).toFloat()

    // Precompute screen-space hit-test positions on last render
    var blockScreenCenters by remember { mutableStateOf<List<Pair<Int, Offset>>>(emptyList()) }
    var transformerScreenCenter by remember { mutableStateOf<Offset?>(null) }

    val stageCd = stringResource(R.string.cd_campus_canvas)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(18.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onSizeChanged { canvasSize = it }
                .semantics { contentDescription = stageCd }
                .pointerInput(uiState.walkMode) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        isDragging = true
                        var movedDist = 0f
                        var lastPos = down.position
                        var multiTouch = false
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                multiTouch = true
                                val zoom = event.calculateZoom()
                                if (zoom != 1f && !uiState.walkMode) {
                                    targetRadius = (targetRadius / zoom).coerceIn(5.2f, 44f)
                                }
                                pressed.forEach { if (it.positionChanged()) it.consume() }
                            } else if (pressed.size == 1) {
                                val change = pressed.first()
                                val delta = change.position - lastPos
                                lastPos = change.position
                                movedDist += hypot(delta.x, delta.y)
                                if (uiState.walkMode) {
                                    walkYaw -= delta.x * 0.006f
                                    walkPitch = (walkPitch - delta.y * 0.005f).coerceIn(-0.9f, 0.9f)
                                } else {
                                    targetTheta -= delta.x * 0.007f
                                    targetPhi = (targetPhi - delta.y * 0.005f).coerceIn(0.14f, 1.48f)
                                }
                                if (movedDist > 8f) change.consume()
                            }
                        } while (event.changes.any { it.pressed })

                        isDragging = false
                        if (!multiTouch && movedDist < 12f) {
                            // Hit test transformer then buildings
                            val tr = transformerScreenCenter
                            if (tr != null && hypot(down.position.x - tr.x, down.position.y - tr.y) < 70f) {
                                onSelectPreset(CameraViewPreset.TRANSFORMER)
                            } else {
                                val hit = blockScreenCenters.minByOrNull { (_, pos) ->
                                    hypot(down.position.x - pos.x, down.position.y - pos.y)
                                }
                                if (hit != null && hypot(down.position.x - hit.second.x, down.position.y - hit.second.y) < 92f) {
                                    onSelectBlock(hit.first, false)
                                }
                            }
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w < 4f || h < 4f) return@Canvas

                // Dynamic Day / Dusk / Night sky gradient
                val skyTop = lerp(Color(0xFF07101C), Color(0xFF428EC7), dayFactor)
                val skyHorizon = lerp(Color(0xFF132535), Color(0xFFA9D6EE), dayFactor)
                drawRect(Brush.verticalGradient(listOf(skyTop, skyHorizon)))

                // Stars at night
                if (dayFactor < 0.35f) {
                    val alpha = (1f - dayFactor / 0.35f) * 0.55f
                    for (i in 0 until 26) {
                        val sx = ((i * 73) % 100) / 100f * w
                        val sy = ((i * 41) % 45) / 100f * h
                        drawCircle(Color.White.copy(alpha = alpha * (0.4f + 0.6f * sin(frameSec * 1.4f + i).coerceAtLeast(0f))), 1.4f, Offset(sx, sy))
                    }
                }

                // Compute camera basis
                val fov = if (uiState.walkMode) 68f else 46f
                val focalPx = (h * 0.5f) / tan((fov * 0.5f) * PI / 180.0).toFloat()
                val camPos: Vec3
                val look: Vec3
                if (uiState.walkMode) {
                    camPos = Vec3(walkX, walkY, walkZ)
                    look = Vec3(
                        walkX + sin(walkYaw) * cos(walkPitch),
                        walkY + sin(walkPitch),
                        walkZ + cos(walkYaw) * cos(walkPitch),
                    )
                } else {
                    camPos = Vec3(
                        lookX + radius * sin(phi) * sin(theta),
                        lookY + radius * cos(phi),
                        lookZ + radius * sin(phi) * cos(theta),
                    )
                    look = Vec3(lookX, lookY, lookZ)
                }
                val basis = buildBasis(camPos, look, focalPx, w * 0.5f, h * 0.52f)

                // Ground plane
                val grassColor = lerp(Color(0xFF1B3A26), Color(0xFF3E7849), dayFactor)
                drawQuad3D(basis, -17f, 0f, -12f, 17f, 0f, -12f, 17f, 0f, 12f, -17f, 0f, 12f, grassColor)

                // Campus boundary walls
                val wallColor = lerp(Color(0xFF5D574C), Color(0xFFB8AA94), dayFactor)
                drawLine3D(basis, -16.9f, 0.35f, -11.9f, 16.9f, 0.35f, -11.9f, wallColor, 3f)
                drawLine3D(basis, -16.9f, 0.35f, 11.9f, 16.9f, 0.35f, 11.9f, wallColor, 3f)
                drawLine3D(basis, -16.9f, 0.35f, -11.9f, -16.9f, 0.35f, 11.9f, wallColor, 3f)
                drawLine3D(basis, 16.9f, 0.35f, -11.9f, 16.9f, 0.35f, 11.9f, wallColor, 3f)

                // Asphalt Roads
                val roadColor = lerp(Color(0xFF1A1F26), Color(0xFF333B44), dayFactor)
                drawQuad3D(basis, -17f, 0.01f, -0.6f, 17f, 0.01f, -0.6f, 17f, 0.01f, 0.6f, -17f, 0.01f, 0.6f, roadColor)
                drawQuad3D(basis, -2.95f, 0.01f, -12f, -1.85f, 0.01f, -12f, -1.85f, 0.01f, 12f, -2.95f, 0.01f, 12f, roadColor)
                drawQuad3D(basis, 1.85f, 0.01f, -12f, 2.95f, 0.01f, -12f, 2.95f, 0.01f, 12f, 1.85f, 0.01f, 12f, roadColor)

                // Road Center Dashes
                val dashColor = Color(0xFFD8D8D8).copy(alpha = 0.65f + 0.3f * dayFactor)
                for (i in -6..6) {
                    val dx = i * 2.2f
                    drawLine3D(basis, dx - 0.35f, 0.02f, 0f, dx + 0.35f, 0.02f, 0f, dashColor, 1.8f)
                }

                // Walkways to blocks
                val walkColor = lerp(Color(0xFF5D5950), Color(0xFFB9B2A4), dayFactor)
                uiState.blocks.forEach { b ->
                    val dir = if (b.config.z < 0f) 1f else -1f
                    val zw = b.config.z + dir * 1.2f
                    drawQuad3D(
                        basis,
                        b.config.x - 1.2f, 0.02f, 0f,
                        b.config.x - 0.6f, 0.02f, 0f,
                        b.config.x - 0.6f, 0.02f, zw,
                        b.config.x - 1.2f, 0.02f, zw,
                        walkColor,
                    )
                }

                // Street lamp ground glow at dusk/night
                val lampGlow = (1f - dayFactor * 1.4f).coerceIn(0f, 1f)
                if (lampGlow > 0.04f) {
                    lamps.forEach { l ->
                        val p = basis.project(l.x + l.armX, 0.03f, l.z + l.armZ)
                        if (p != null) {
                            drawCircle(
                                Color(0xFFFFD080).copy(alpha = lampGlow * 0.28f),
                                radius = (p.scale * 1.1f).coerceIn(4f, 40f),
                                center = Offset(p.x, p.y),
                            )
                        }
                    }
                }

                // Underground Cables + Animated Current Dots
                drawLine3D(basis, -8.4f, 0.06f, 0.55f, -6.2f, 0.06f, 0.55f, Color(0xFF15120F), 3.2f)
                drawLine3D(basis, -6.2f, 0.06f, 0.55f, -6.2f, 0.06f, 0f, Color(0xFF15120F), 3.2f)
                val trSpeed = 0.25f + 0.9f * min(1f, (uiState.transformer.loadPercent / 100.0).toFloat())
                for (k in 0..3) {
                    val u = ((frameSec * trSpeed * 0.45f) + k * 0.25f) % 1f
                    val dist = u * 2.75f
                    val px = if (dist < 2.2f) -8.4f + dist else -6.2f
                    val pz = if (dist < 2.2f) 0.55f else 0.55f - (dist - 2.2f)
                    val dp = basis.project(px, 0.14f, pz)
                    if (dp != null) {
                        val trDotCol = if (uiState.transformer.overloaded) GridRed else Color(0xFFFFD24A)
                        drawCircle(trDotCol, (dp.scale * 0.11f).coerceIn(2.5f, 6f), Offset(dp.x, dp.y))
                    }
                }

                uiState.blocks.forEachIndexed { idx, b ->
                    val z0 = -0.3f + idx * 0.12f
                    val ze = if (b.config.z < 0f) -1.6f else 1.6f
                    val stCol = statusColor(b.status)
                    drawLine3D(basis, -6.2f, 0.05f, z0, b.config.x, 0.05f, z0, Color(0xFF15120F), 2.5f)
                    drawLine3D(basis, b.config.x, 0.05f, z0, b.config.x, 0.05f, ze, Color(0xFF15120F), 2.5f)

                    val lenX = abs(b.config.x - (-6.2f))
                    val lenZ = abs(ze - z0)
                    val totalLen = (lenX + lenZ).coerceAtLeast(1f)
                    val flowRate = 0.15f + 0.55f * min(1f, (b.displayKw / max(0.5, b.baseKw)).toFloat())
                    for (k in 0..2) {
                        val u = ((frameSec * flowRate * 0.35f) + k / 3f + idx * 0.11f) % 1f
                        val d = u * totalLen
                        val cx = if (d < lenX) -6.2f + (if (b.config.x >= -6.2f) d else -d) else b.config.x
                        val cz = if (d < lenX) z0 else z0 + (if (ze >= z0) d - lenX else -(d - lenX))
                        val cp = basis.project(cx, 0.1f, cz)
                        if (cp != null) {
                            drawCircle(lerp(stCol, Color(0xFFFFD24A), 0.45f), (cp.scale * 0.095f).coerceIn(2f, 5f), Offset(cp.x, cp.y))
                        }
                    }
                }

                // Depth-sorted render items (trees, transformer, blocks, lamps)
                val renderables = mutableListOf<Pair<Float, DrawScope.() -> Unit>>()
                val hitCenters = mutableListOf<Pair<Int, Offset>>()

                // Trees
                trees.forEach { t ->
                    val tp = basis.project(t.x, 0.6f * t.scale, t.z) ?: return@forEach
                    renderables.add(tp.depth to {
                        val trunkColor = lerp(Color(0xFF3E2918), Color(0xFF6B4628), dayFactor)
                        drawLine3D(basis, t.x, 0f, t.z, t.x, 0.55f * t.scale, t.z, trunkColor, (tp.scale * 0.13f * t.scale).coerceIn(1.5f, 8f))
                        val foliage = when (t.shade) {
                            0 -> lerp(Color(0xFF174528), Color(0xFF2C7A46), dayFactor)
                            1 -> lerp(Color(0xFF1E522E), Color(0xFF3A8F4F), dayFactor)
                            else -> lerp(Color(0xFF123820), Color(0xFF1F6B3A), dayFactor)
                        }
                        val crown = basis.project(t.x, 1.05f * t.scale, t.z)
                        if (crown != null) {
                            val r = (crown.scale * 0.44f * t.scale).coerceIn(3f, 34f)
                            if (t.cone) {
                                val tip = basis.project(t.x, 1.65f * t.scale, t.z)
                                if (tip != null) {
                                    val path = Path().apply {
                                        moveTo(tip.x, tip.y)
                                        lineTo(crown.x - r, crown.y + r * 0.6f)
                                        lineTo(crown.x + r, crown.y + r * 0.6f)
                                        close()
                                    }
                                    drawPath(path, foliage)
                                }
                            } else {
                                drawCircle(foliage, r, Offset(crown.x, crown.y))
                                drawCircle(lerp(foliage, Color.White, 0.12f), r * 0.55f, Offset(crown.x - r * 0.2f, crown.y - r * 0.2f))
                            }
                        }
                    })
                }

                // Street lamps
                lamps.forEach { l ->
                    val lp = basis.project(l.x, 1.0f, l.z) ?: return@forEach
                    renderables.add(lp.depth to {
                        drawLine3D(basis, l.x, 0f, l.z, l.x, 1.9f, l.z, Color(0xFF475059), (lp.scale * 0.05f).coerceIn(1f, 3.5f))
                        val bulb = basis.project(l.x + l.armX, 1.85f, l.z + l.armZ)
                        if (bulb != null) {
                            val col = if (lampGlow > 0.15f) Color(0xFFFFD98A) else Color(0xFF6B7780)
                            drawCircle(col, (bulb.scale * 0.09f).coerceIn(2f, 6f), Offset(bulb.x, bulb.y))
                        }
                    })
                }

                // 11 kV / 415 V Transformer Yard
                val trCenter = basis.project(-8.4f, 0.8f, 0f)
                transformerScreenCenter = trCenter?.let { Offset(it.x, it.y) }
                if (trCenter != null) {
                    renderables.add(trCenter.depth to {
                        // Concrete pad
                        drawQuad3D(basis, -9.9f, 0.06f, -1.2f, -6.9f, 0.06f, -1.2f, -6.9f, 0.06f, 1.2f, -9.9f, 0.06f, 1.2f, Color(0xFF7D858B))
                        // Fence outline
                        val fenceCol = Color(0xFFB5BEC4).copy(alpha = 0.7f)
                        drawLine3D(basis, -9.9f, 0.8f, 1.2f, -6.9f, 0.8f, 1.2f, fenceCol, 1.3f)
                        drawLine3D(basis, -9.9f, 0.8f, -1.2f, -6.9f, 0.8f, -1.2f, fenceCol, 1.3f)
                        drawLine3D(basis, -9.9f, 0.8f, -1.2f, -9.9f, 0.8f, 1.2f, fenceCol, 1.3f)
                        drawLine3D(basis, -6.9f, 0.8f, -1.2f, -6.9f, 0.8f, 1.2f, fenceCol, 1.3f)

                        // Transformer tank
                        val pulse = if (uiState.transformer.overloaded) (0.5f + 0.5f * sin(frameSec * 7f)) else 0f
                        val tankCol = lerp(Color(0xFF4F7A96), GridRed, pulse * 0.75f)
                        drawBox3D(basis, -8.4f, 0.1f, 0f, 1.3f, 1.0f, 0.9f, tankCol, dayFactor)
                        // Conservator drum
                        drawBox3D(basis, -8.4f, 1.22f, -0.3f, 1.05f, 0.28f, 0.3f, Color(0xFF5F8AA6), dayFactor)
                        // 3 HV Bushings
                        listOf(-0.35f, 0f, 0.35f).forEach { bx ->
                            drawLine3D(basis, -8.4f + bx, 1.15f, 0.15f, -8.4f + bx, 1.85f, 0.15f, Color(0xFFA8561F), 3.2f)
                            drawLine3D(basis, -10.2f, 3.1f, -1.0f + bx, -8.4f + bx, 1.85f, 0.15f, Color(0xFF1A1F26), 1.4f)
                        }
                        // Utility pole
                        drawLine3D(basis, -10.2f, 0f, -1.0f, -10.2f, 3.2f, -1.0f, Color(0xFF6B5036), 3.5f)
                        drawLine3D(basis, -10.9f, 3.1f, -1.0f, -9.5f, 3.1f, -1.0f, Color(0xFF6B5036), 2.5f)
                        // Main LT Switchgear panel
                        drawBox3D(basis, -6.2f, 0f, 0f, 0.75f, 1.1f, 0.45f, Color(0xFF3B7A4A), dayFactor)
                    })
                }

                // Six Blocks (A–F)
                uiState.blocks.forEachIndexed { idx, b ->
                    val hTotal = b.config.floors * 0.85f
                    val center = basis.project(b.config.x, hTotal * 0.5f, b.config.z) ?: return@forEachIndexed
                    hitCenters.add(idx to Offset(center.x, center.y))

                    renderables.add(center.depth to {
                        val isSel = idx == uiState.selectedBlockIndex
                        val stCol = statusColor(b.status)
                        val pulse = if (b.status == BlockStatus.ALERT) (0.5f + 0.5f * sin(frameSec * 6.5f)) else 0f

                        // Glowing status perimeter ring on ground
                        val ringAlpha = if (isSel) 0.78f else if (b.status == BlockStatus.ALERT) 0.35f + 0.35f * pulse else 0.34f
                        drawQuad3D(
                            basis,
                            b.config.x - 2.05f, 0.03f, b.config.z - 1.55f,
                            b.config.x + 2.05f, 0.03f, b.config.z - 1.55f,
                            b.config.x + 2.05f, 0.03f, b.config.z + 1.55f,
                            b.config.x - 2.05f, 0.03f, b.config.z + 1.55f,
                            stCol.copy(alpha = ringAlpha),
                        )

                        // Plinth
                        drawBox3D(basis, b.config.x, 0f, b.config.z, 3.5f, 0.12f, 2.5f, Color(0xFF5D6369), dayFactor)

                        // Interior appliances clearly visible through clean glass facade or open roofs
                        val facadeBase = Color(b.config.facadeHex)
                        val wallAlpha = if (uiState.roofsOpen) 0.18f else 0.44f

                        // Draw floor slabs & appliances bottom-to-top
                        for (fl in 0 until b.config.floors) {
                            val y0 = fl * 0.85f + 0.1f
                            if (!uiState.roofsOpen || fl == 0 || fl == b.activeRoomIndex) {
                                drawQuad3D(
                                    basis,
                                    b.config.x - 1.62f, y0, b.config.z - 1.12f,
                                    b.config.x + 1.62f, y0, b.config.z - 1.12f,
                                    b.config.x + 1.62f, y0, b.config.z + 1.12f,
                                    b.config.x - 1.62f, y0, b.config.z + 1.12f,
                                    lerp(Color(0xFF334155), Color(0xFFF1F5F9), dayFactor).copy(alpha = if (uiState.roofsOpen) 0.72f else 0.34f),
                                )
                            }
                            // Tube lights glow (large & crisp!)
                            val lSeeds = b.lightSeeds.getOrNull(fl).orEmpty()
                            lSeeds.forEachIndexed { li, _ ->
                                val lx = b.config.x - 1.1f + (li % 4) * 0.74f
                                val lz = b.config.z - 0.45f + (li / 4) * 0.9f
                                val lp = basis.project(lx, y0 + 0.68f, lz)
                                val isOn = b.isDeviceOn(DeviceKind.LIGHT, fl, li)
                                if (lp != null) {
                                    if (isOn) {
                                        drawCircle(
                                            Color(0xFFFFD54F).copy(alpha = 0.42f),
                                            (lp.scale * 0.24f).coerceIn(3.5f, 12f),
                                            Offset(lp.x, lp.y),
                                        )
                                        drawCircle(
                                            Color(0xFFFFFDE7),
                                            (lp.scale * 0.11f).coerceIn(2f, 5.5f),
                                            Offset(lp.x, lp.y),
                                        )
                                    } else if (uiState.roofsOpen) {
                                        drawCircle(
                                            Color(0xFF64748B).copy(alpha = 0.6f),
                                            (lp.scale * 0.08f).coerceIn(1.5f, 4f),
                                            Offset(lp.x, lp.y),
                                        )
                                    }
                                }
                            }
                            // Spinning ceiling fans (large & bold 3-blade silhouette!)
                            val fSeeds = b.fanSeeds.getOrNull(fl).orEmpty()
                            fSeeds.forEachIndexed { fi, _ ->
                                val fx = b.config.x - 0.95f + (fi % 3) * 0.95f
                                val fz = b.config.z - 0.42f + (fi / 3) * 0.84f
                                val fp = basis.project(fx, y0 + 0.62f, fz)
                                val isOn = b.isDeviceOn(DeviceKind.FAN, fl, fi)
                                if (fp != null) {
                                    val r = (fp.scale * 0.29f).coerceIn(3.5f, 15f)
                                    val angleBase = if (isOn) frameSec * 11f + fi else fi * 0.4f
                                    if (isOn) {
                                        drawCircle(
                                            Color(0xFF38BDF8).copy(alpha = 0.20f),
                                            r * 0.95f,
                                            Offset(fp.x, fp.y),
                                        )
                                    }
                                    for (blade in 0..2) {
                                        val a = angleBase + blade * 2.094f
                                        drawLine(
                                            if (isOn) Color(0xFF0F172A) else Color(0xFF64748B),
                                            Offset(fp.x, fp.y),
                                            Offset(fp.x + cos(a) * r, fp.y + sin(a) * r * 0.62f),
                                            strokeWidth = if (uiState.roofsOpen) 2.8f else 2.0f,
                                            cap = StrokeCap.Round,
                                        )
                                    }
                                    drawCircle(if (isOn) GridGreen else Color(0xFF64748B), (r * 0.18f).coerceIn(1.5f, 3.2f), Offset(fp.x, fp.y))
                                }
                            }
                            // Lab PC monitors
                            val pSeeds = b.pcSeeds.getOrNull(fl).orEmpty()
                            pSeeds.forEachIndexed { pi, _ ->
                                val px = b.config.x - 0.95f + (pi % 3) * 0.95f
                                val pz = b.config.z + if (pi < 3) 0.78f else -0.78f
                                val pp = basis.project(px, y0 + 0.28f, pz)
                                val isOn = b.isDeviceOn(DeviceKind.PC, fl, pi)
                                if (pp != null && isOn) {
                                    drawCircle(
                                        Color(0xFF38BDF8).copy(alpha = 0.92f),
                                        (pp.scale * 0.10f).coerceIn(2f, 5.5f),
                                        Offset(pp.x, pp.y),
                                    )
                                }
                            }
                        }

                        // Building outer shell with crisp translucent window effect
                        drawBox3D(
                            basis,
                            b.config.x, 0.12f, b.config.z,
                            3.4f, hTotal - 0.12f, 2.4f,
                            facadeBase.copy(alpha = wallAlpha),
                            dayFactor,
                            drawTop = !uiState.roofsOpen,
                            topOverrideColor = lerp(stCol, Color(0xFF94A3B8), if (b.status == BlockStatus.ALERT) 0.18f else 0.52f).copy(alpha = 0.85f),
                            outlineColor = if (isSel) CampusPrimaryDark else stCol.copy(alpha = 0.72f),
                            outlineWidth = if (isSel) 2.6f else 1.2f,
                        )

                        // Window grid bands on front face
                        val frontDir = if (b.config.z < 0f) 1f else -1f
                        val faceZ = b.config.z + frontDir * 1.21f
                        val litRatio = b.effectiveFractions[0].toFloat()
                        for (fl in 0 until b.config.floors) {
                            val wy = fl * 0.85f + 0.48f
                            for (wc in -2..2) {
                                val wx = b.config.x + wc * 0.58f
                                val isWinLit = litRatio > ((wc + 3) / 6f) * 0.75f
                                val wp = basis.project(wx, wy, faceZ)
                                if (wp != null && !uiState.roofsOpen) {
                                    val ww = (wp.scale * 0.34f).coerceIn(3f, 16f)
                                    val wh = (wp.scale * 0.38f).coerceIn(3f, 18f)
                                    drawRect(
                                        if (isWinLit) Color(0xFFFFEE9C).copy(alpha = 0.72f) else Color(0xFF1A2834).copy(alpha = 0.6f),
                                        topLeft = Offset(wp.x - ww / 2f, wp.y - wh / 2f),
                                        size = Size(ww, wh),
                                    )
                                }
                            }
                        }

                        // Door swinging animation
                        val doorX = b.config.x - 0.9f
                        val doorZ = b.config.z + frontDir * 1.24f
                        val openSwing = b.doorOpen * 0.45f
                        drawLine3D(
                            basis,
                            doorX - 0.25f, 0.48f, doorZ,
                            doorX + 0.25f - openSwing, 0.48f, doorZ + frontDir * openSwing * 0.7f,
                            Color(0xFF3A2C20),
                            4f,
                        )

                        // Smart meter box on exterior wall
                        val meterP = basis.project(b.config.x + 1.1f, 0.95f, b.config.z + frontDir * 1.28f)
                        if (meterP != null) {
                            val mw = (meterP.scale * 0.32f).coerceIn(5f, 14f)
                            val mh = (meterP.scale * 0.40f).coerceIn(6f, 18f)
                            drawRoundRect(Color(0xFF0D2417), Offset(meterP.x - mw / 2, meterP.y - mh / 2), Size(mw, mh), CornerRadius(2f, 2f))
                            drawCircle(stCol, (mw * 0.16f).coerceIn(1.5f, 3f), Offset(meterP.x + mw * 0.25f, meterP.y - mh * 0.25f))
                        }

                        // Rooftop AC units or Hostel water tanks
                        if (!uiState.roofsOpen) {
                            if (b.config.type == BlockType.HOSTEL) {
                                drawBox3D(basis, b.config.x + 0.8f, hTotal, b.config.z + 0.3f, 0.55f, 0.55f, 0.55f, Color(0xFF5B7A8C), dayFactor)
                                drawBox3D(basis, b.config.x + 0.8f, hTotal, b.config.z - 0.45f, 0.55f, 0.55f, 0.55f, Color(0xFF5B7A8C), dayFactor)
                            } else if (b.config.counts[2] > 0) {
                                val acGlow = (b.actualKw / max(0.5, b.baseKw)).toFloat().coerceIn(0f, 1f)
                                val acCol = lerp(Color(0xFF8C979E), Color(0xFF2FE08A), acGlow * 0.55f)
                                drawBox3D(basis, b.config.x - 0.8f, hTotal, b.config.z - 0.35f, 0.5f, 0.28f, 0.42f, acCol, dayFactor)
                                drawBox3D(basis, b.config.x - 0.1f, hTotal, b.config.z - 0.35f, 0.5f, 0.28f, 0.42f, acCol, dayFactor)
                            }
                        }

                        // Animated 3D Student walking in/out
                        if (b.studentWalkU > 0.03f || b.occupancyCount > 0) {
                            val sp = basis.project(b.studentX, b.studentY + 0.42f, b.studentZ)
                            val feet = basis.project(b.studentX, b.studentY, b.studentZ)
                            if (sp != null && feet != null) {
                                val bob = abs(sin(frameSec * 7f)) * (if (b.studentWalkU in 0.05f..2.95f) 2.5f else 0.5f)
                                val sScale = (sp.scale * 0.16f).coerceIn(3f, 12f)
                                // Backpack
                                drawCircle(Color(0xFFFF9A3C), sScale * 0.72f, Offset(sp.x - sScale * 0.3f, sp.y - bob))
                                // Torso (bright blue shirt)
                                drawLine(Color(0xFF2D7FF9), Offset(sp.x, sp.y - bob), Offset(feet.x, feet.y - sScale * 0.8f), strokeWidth = sScale * 1.1f, cap = StrokeCap.Round)
                                // Legs swinging
                                val swing = sin(frameSec * 9f) * sScale * 0.55f
                                drawLine(Color(0xFF25304F), Offset(feet.x, feet.y - sScale * 0.8f), Offset(feet.x - swing, feet.y), strokeWidth = sScale * 0.42f, cap = StrokeCap.Round)
                                drawLine(Color(0xFF25304F), Offset(feet.x, feet.y - sScale * 0.8f), Offset(feet.x + swing, feet.y), strokeWidth = sScale * 0.42f, cap = StrokeCap.Round)
                                // Head
                                drawCircle(Color(0xFFF1C9A5), sScale * 0.62f, Offset(sp.x, sp.y - sScale * 1.15f - bob))
                            }
                        }
                    })
                }

                // Draw depth-sorted objects back-to-front
                renderables.sortByDescending { it.first }
                renderables.forEach { it.second.invoke(this) }

                blockScreenCenters = hitCenters
            }

            // Floating projected badge pills for Blocks & Transformer (clickable via Compose)
            val density = androidx.compose.ui.platform.LocalDensity.current.density
            Box(modifier = Modifier.fillMaxSize()) {
                val badgePos = remember(blockScreenCenters, canvasSize) { blockScreenCenters }
                badgePos.forEach { (idx, offset) ->
                    val b = uiState.blocks.getOrNull(idx) ?: return@forEach
                    val stCol = statusColor(b.status)
                    val isSel = idx == uiState.selectedBlockIndex
                    val dx = ((offset.x / density) - 38f).coerceIn(4f, ((canvasSize.width / density) - 96f).coerceAtLeast(4f))
                    val dy = ((offset.y / density) - 54f).coerceIn(48f, ((canvasSize.height / density) - 140f).coerceAtLeast(48f))
                    Surface(
                        onClick = { onSelectBlock(idx, false) },
                        color = Color(0xD80A141C),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (isSel) 2.dp else 1.5.dp,
                            color = if (isSel) CampusPrimaryDark else stCol,
                        ),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = dx.dp, top = dy.dp)
                            .testTag("badge_block_${b.config.id}"),
                    ) {
                        Text(
                            text = buildString {
                                append(b.config.id)
                                append(' ')
                                append(SimulatorViewModel.format1(b.displayKw))
                                append(" kW")
                                if (b.alertActive) append(" !")
                                else if (b.graceRemainingSec != null) append(" •")
                            },
                            color = Color.White,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                // Transformer floating label
                transformerScreenCenter?.let { trOff ->
                    val trCol = when {
                        uiState.transformer.loadPercent > 100.0 -> GridRed
                        uiState.transformer.loadPercent > 80.0 -> GridAmber
                        else -> GridGreen
                    }
                    val dx = ((trOff.x / density) - 40f).coerceIn(4f, ((canvasSize.width / density) - 110f).coerceAtLeast(4f))
                    val dy = ((trOff.y / density) - 52f).coerceIn(48f, ((canvasSize.height / density) - 130f).coerceAtLeast(48f))
                    Surface(
                        onClick = { onSelectPreset(CameraViewPreset.TRANSFORMER) },
                        color = Color(0xD80A141C),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, trCol),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = dx.dp, top = dy.dp)
                            .testTag("badge_transformer"),
                    ) {
                        Text(
                            text = "TR ${uiState.transformer.loadPercent.roundToInt()}% · ${uiState.transformer.windingTempC.roundToInt()}°C",
                            color = Color.White,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // Top floating camera toolbar (horizontally scrollable for phones!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .horizontalScroll(rememberScrollState())
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OverlayChip("Walk Inside", Icons.AutoMirrored.Rounded.DirectionsWalk, true, "toggle_walk") {
                    onToggleWalk()
                }
                OverlayChip("Open roofs", Icons.Rounded.LayersClear, uiState.roofsOpen, "toggle_roofs") {
                    onToggleRoofs()
                }
                OverlayChip("Overview", Icons.Rounded.Public, uiState.cameraPreset == CameraViewPreset.OVERVIEW && !uiState.walkMode, "cam_overview") {
                    onSelectPreset(CameraViewPreset.OVERVIEW)
                }
                OverlayChip("Block ${selected.config.id}", Icons.Rounded.Apartment, uiState.cameraPreset == CameraViewPreset.BLOCK && !uiState.walkMode, "cam_block") {
                    onSelectPreset(CameraViewPreset.BLOCK)
                }
                OverlayChip("Inside", Icons.Rounded.CenterFocusStrong, uiState.cameraPreset == CameraViewPreset.INSIDE && !uiState.walkMode, "cam_inside") {
                    onSelectPreset(CameraViewPreset.INSIDE)
                }
                OverlayChip("Ground", Icons.Rounded.Visibility, uiState.cameraPreset == CameraViewPreset.GROUND && !uiState.walkMode, "cam_ground") {
                    onSelectPreset(CameraViewPreset.GROUND)
                }
                OverlayChip("Top", Icons.Rounded.ViewInAr, uiState.cameraPreset == CameraViewPreset.TOP && !uiState.walkMode, "cam_top") {
                    onSelectPreset(CameraViewPreset.TOP)
                }
                OverlayChip("Transformer", Icons.Rounded.ElectricBolt, uiState.cameraPreset == CameraViewPreset.TRANSFORMER && !uiState.walkMode, "cam_transformer") {
                    onSelectPreset(CameraViewPreset.TRANSFORMER)
                }
                OverlayChip("360° tour", Icons.Rounded.Loop, uiState.tourActive, "toggle_tour") {
                    onToggleTour()
                }
            }

            // Corner Simulated CCTV PiP Preview
            CctvPreviewCard(
                block = selected,
                frameSec = frameSec,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            )

            // Quick Student IN / OUT pills (bottom right when not in walk mode)
            androidx.compose.animation.AnimatedVisibility(
                visible = !uiState.walkMode,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Surface(
                        onClick = onStudentIn,
                        color = GridGreen.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stage_student_in"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = Color(0xFF06210F), modifier = Modifier.size(16.dp))
                            Text("Student IN", color = Color(0xFF06210F), fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Surface(
                        onClick = onStudentOut,
                        color = Color(0xEE2B1111),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, GridRed),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stage_student_out"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = GridRed, modifier = Modifier.size(16.dp))
                            Text("Student OUT", color = Color(0xFFFFD8D8), fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            // Walk Mode D-Pad + Floor Switcher
            androidx.compose.animation.AnimatedVisibility(
                visible = uiState.walkMode,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
            ) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Floor ${uiState.walkFloor + 1}/${selected.config.floors}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC0A141C))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PadButton("▲", "walk_fwd", onPress = { walkMoveFwd = 1f }, onRelease = { walkMoveFwd = 0f })
                        PadButton("F+", "walk_up", onPress = { onStepWalkFloor(1) }, onRelease = {})
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PadButton("◀", "walk_left", onPress = { walkMoveTurn = 1f }, onRelease = { walkMoveTurn = 0f })
                        PadButton("▼", "walk_back", onPress = { walkMoveFwd = -1f }, onRelease = { walkMoveFwd = 0f })
                        PadButton("▶", "walk_right", onPress = { walkMoveTurn = -1f }, onRelease = { walkMoveTurn = 0f })
                        PadButton("F-", "walk_dn", onPress = { onStepWalkFloor(-1) }, onRelease = {})
                    }
                }
            }
        }

        // Subtle interactive hint bar below the 3D stage
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.panelElevated)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (uiState.walkMode) {
                    "Walk mode · Drag to look · Use pad to move/change floor"
                } else {
                    "Drag to orbit · Pinch to zoom · Tap a block or transformer"
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Block ${selected.config.id} · ${selected.activeRoomLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OverlayChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        if (selected) CampusPrimaryDark else Color(0xCC0F172A),
        label = "chipBg",
    )
    val fg by animateColorAsState(
        if (selected) Color(0xFF04202B) else Color.White,
        label = "chipFg",
    )
    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) CampusPrimaryDark else Color.White.copy(alpha = 0.25f),
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Text(label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun PadButton(
    text: String,
    tag: String,
    onPress: () -> Unit,
    onRelease: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xD90A141C))
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .testTag(tag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    onPress()
                    do {
                        val event = awaitPointerEvent()
                    } while (event.changes.any { it.pressed })
                    onRelease()
                }
            },
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
    }
}

@Composable
fun CctvPreviewCard(
    block: BlockState,
    frameSec: Float,
    modifier: Modifier = Modifier,
) {
    val r = block.activeRoomIndex
    val lSeeds = block.lightSeeds.getOrNull(r).orEmpty()
    val fSeeds = block.fanSeeds.getOrNull(r).orEmpty()
    val (lightsOn, _) = block.roomOnCount(DeviceKind.LIGHT, r)
    val (fansOn, _) = block.roomOnCount(DeviceKind.FAN, r)
    val anyOn = lightsOn + fansOn > 0
    val occ = block.occupancyCount > 0
    val borderColor by animateColorAsState(
        when {
            occ -> GridGreen
            anyOn -> GridRed
            else -> Color(0xFF6B7F8A)
        },
        label = "cctvBorder",
    )
    val cctvCd = stringResource(R.string.cd_cctv_feed)

    Surface(
        color = Color(0xFF0C1A16),
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(2.5.dp, borderColor),
        shadowElevation = 8.dp,
        modifier = modifier
            .width(158.dp)
            .height(104.dp)
            .semantics { contentDescription = cctvCd }
            .testTag("cctv_preview"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val rx = w * 0.08f
            val ry = h * 0.18f
            val rw = w * 0.84f
            val rh = h * 0.64f

            // Room floor box
            drawRect(Color(0xFF16291F), Offset(rx, ry), Size(rw, rh))
            drawRect(Color(0xFF3D6A55), Offset(rx, ry), Size(rw, rh), style = Stroke(1.5f))

            // Ceiling tube lights (exact per-device state!)
            lSeeds.forEachIndexed { k, _ ->
                val on = block.isDeviceOn(DeviceKind.LIGHT, r, k)
                val lx = rx + (k % 4) * (rw / 4f) + 6f
                val ly = ry + (k / 4) * (rh * 0.72f) + 6f
                drawRect(
                    if (on) Color(0xFFFFF3B0) else Color(0xFF33433B),
                    Offset(lx, ly),
                    Size(rw * 0.15f, 4.5f),
                )
            }

            // Spinning ceiling fans (exact per-device state!)
            fSeeds.forEachIndexed { k, _ ->
                val on = block.isDeviceOn(DeviceKind.FAN, r, k)
                val fx = rx + (k % 3) * (rw / 3f) + rw * 0.17f
                val fy = ry + (k / 3) * (rh * 0.42f) + rh * 0.31f
                val col = if (on) Color(0xFF8FE3B0) else Color(0xFF3A4B43)
                for (j in 0..2) {
                    val a = (if (on) frameSec * 6.5f else 0f) + j * 2.094f
                    drawLine(
                        col,
                        Offset(fx, fy),
                        Offset(fx + cos(a) * 8.5f, fy + sin(a) * 8.5f),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Walking student silhouette + bounding box
            if (block.studentWalkU > 1.55f) {
                val sx = (rx + rw * 0.5f + (block.studentX - block.config.x) * rw * 0.38f).coerceIn(rx + 10f, rx + rw - 10f)
                val sy = (ry + rh * 0.5f + (block.studentZ - block.config.z) * rh * 0.45f).coerceIn(ry + 12f, ry + rh - 10f)
                drawCircle(Color(0xFF7FD0FF), 4f, Offset(sx, sy - 6f))
                drawRect(Color(0xFF7FD0FF), Offset(sx - 4f, sy - 2f), Size(8f, 11f))
                drawRect(GridGreen, Offset(sx - 11f, sy - 13f), Size(22f, 27f), style = Stroke(1.8f))
            }

            // Live REC dot
            val recOn = floor(frameSec * 2f).toInt() % 2 == 0
            drawCircle(if (recOn) GridRed else Color(0xFF552222), 4f, Offset(w - 30f, 10f))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "CAM-${block.config.camPrefix}-${r + 1}",
                    color = Color(0xFF9FD8BF),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "SIM",
                    color = Color(0xFF9FD8BF),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column {
                Text(
                    when {
                        occ -> "Person: 1 | Occupied"
                        anyOn -> "Person: 0 | ROOM EMPTY"
                        else -> "Person: 0 | Loads OFF"
                    },
                    color = borderColor,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
                Text(
                    when {
                        block.alertActive -> "WASTE ALERT RAISED"
                        block.graceRemainingSec != null -> "GRACE ${SimulatorViewModel.formatMmSs(block.graceRemainingSec)}"
                        else -> "count only · no video saved"
                    },
                    color = when {
                        block.alertActive -> GridRed
                        block.graceRemainingSec != null -> GridOrange
                        else -> Color(0xFF7FA392)
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 7.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun resourcesDensity(): Float = androidx.compose.ui.platform.LocalDensity.current.density

private fun buildBasis(camPos: Vec3, lookAt: Vec3, focalPx: Float, cx: Float, cy: Float): CamBasis {
    val fwd = normalize(Vec3(lookAt.x - camPos.x, lookAt.y - camPos.y, lookAt.z - camPos.z))
    val worldUp = Vec3(0f, 1f, 0f)
    var right = cross(fwd, worldUp)
    val rl = length(right)
    right = if (rl < 0.001f) Vec3(1f, 0f, 0f) else Vec3(right.x / rl, right.y / rl, right.z / rl)
    val up = normalize(cross(right, fwd))
    return CamBasis(camPos, right, up, fwd, focalPx, cx, cy)
}

private fun cross(a: Vec3, b: Vec3): Vec3 = Vec3(
    a.y * b.z - a.z * b.y,
    a.z * b.x - a.x * b.z,
    a.x * b.y - a.y * b.x,
)

private fun length(v: Vec3): Float = hypot(hypot(v.x.toDouble(), v.y.toDouble()), v.z.toDouble()).toFloat()

private fun normalize(v: Vec3): Vec3 {
    val l = length(v).coerceAtLeast(1e-5f)
    return Vec3(v.x / l, v.y / l, v.z / l)
}

private fun DrawScope.drawLine3D(
    basis: CamBasis,
    x1: Float, y1: Float, z1: Float,
    x2: Float, y2: Float, z2: Float,
    color: Color,
    strokeWidth: Float,
) {
    val p1 = basis.project(x1, y1, z1) ?: return
    val p2 = basis.project(x2, y2, z2) ?: return
    drawLine(color, Offset(p1.x, p1.y), Offset(p2.x, p2.y), strokeWidth = strokeWidth, cap = StrokeCap.Round)
}

private fun DrawScope.drawQuad3D(
    basis: CamBasis,
    x1: Float, y1: Float, z1: Float,
    x2: Float, y2: Float, z2: Float,
    x3: Float, y3: Float, z3: Float,
    x4: Float, y4: Float, z4: Float,
    fillColor: Color,
    outlineColor: Color? = null,
    outlineWidth: Float = 1f,
) {
    val p1 = basis.project(x1, y1, z1) ?: return
    val p2 = basis.project(x2, y2, z2) ?: return
    val p3 = basis.project(x3, y3, z3) ?: return
    val p4 = basis.project(x4, y4, z4) ?: return
    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        lineTo(p4.x, p4.y)
        close()
    }
    drawPath(path, fillColor)
    if (outlineColor != null) {
        drawPath(path, outlineColor, style = Stroke(width = outlineWidth))
    }
}

private fun DrawScope.drawBox3D(
    basis: CamBasis,
    cx: Float, yBase: Float, cz: Float,
    w: Float, h: Float, d: Float,
    baseColor: Color,
    dayFactor: Float,
    drawTop: Boolean = true,
    topOverrideColor: Color? = null,
    outlineColor: Color? = null,
    outlineWidth: Float = 1f,
) {
    val hw = w * 0.5f
    val hd = d * 0.5f
    val yTop = yBase + h
    val x0 = cx - hw
    val x1 = cx + hw
    val z0 = cz - hd
    val z1 = cz + hd

    val lightMix = 0.55f + 0.45f * dayFactor
    val colFront = lerp(Color.Black, baseColor, lightMix * 0.96f)
    val colBack = lerp(Color.Black, baseColor, lightMix * 0.78f)
    val colLeft = lerp(Color.Black, baseColor, lightMix * 0.85f)
    val colRight = lerp(Color.Black, baseColor, lightMix * 0.72f)
    val colTop = topOverrideColor ?: lerp(Color.Black, lerp(baseColor, Color.White, 0.14f), lightMix)

    val faces = listOf(
        Triple(Vec3(cx, yBase + h * 0.5f, z1), colFront) {
            drawQuad3D(basis, x0, yBase, z1, x1, yBase, z1, x1, yTop, z1, x0, yTop, z1, colFront, outlineColor, outlineWidth)
        },
        Triple(Vec3(cx, yBase + h * 0.5f, z0), colBack) {
            drawQuad3D(basis, x1, yBase, z0, x0, yBase, z0, x0, yTop, z0, x1, yTop, z0, colBack, outlineColor, outlineWidth)
        },
        Triple(Vec3(x0, yBase + h * 0.5f, cz), colLeft) {
            drawQuad3D(basis, x0, yBase, z0, x0, yBase, z1, x0, yTop, z1, x0, yTop, z0, colLeft, outlineColor, outlineWidth)
        },
        Triple(Vec3(x1, yBase + h * 0.5f, cz), colRight) {
            drawQuad3D(basis, x1, yBase, z1, x1, yBase, z0, x1, yTop, z0, x1, yTop, z1, colRight, outlineColor, outlineWidth)
        },
    ).toMutableList()

    if (drawTop) {
        faces.add(
            Triple(Vec3(cx, yTop, cz), colTop) {
                drawQuad3D(basis, x0, yTop, z0, x1, yTop, z0, x1, yTop, z1, x0, yTop, z1, colTop, outlineColor, outlineWidth)
            },
        )
    }

    faces.sortedByDescending { (mid, _, _) ->
        val dx = mid.x - basis.camPos.x
        val dy = mid.y - basis.camPos.y
        val dz = mid.z - basis.camPos.z
        dx * dx + dy * dy + dz * dz
    }.forEach { it.third.invoke() }
}

fun statusColor(status: BlockStatus): Color = when (status) {
    BlockStatus.NORMAL -> GridGreen
    BlockStatus.LOW_PF -> GridAmber
    BlockStatus.GRACE -> GridOrange
    BlockStatus.ALERT -> GridRed
}
