package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LogSeverity
import com.example.model.SimulatorConstants
import com.example.model.SimulatorUiState
import com.example.ui.theme.GridTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SimulatorViewModel
import kotlin.math.roundToInt

@Composable
fun GuidedDemoCard(
    uiState: SimulatorUiState,
    onRunNext: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    val done = uiState.demoStep >= SimulatorConstants.DEMO_STEPS.size
    val step = SimulatorConstants.DEMO_STEPS[uiState.demoStep.coerceAtMost(SimulatorConstants.DEMO_STEPS.lastIndex)]
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Guided Demo · SK-EEE-01 Flow", style = MaterialTheme.typography.titleSmall, color = colors.accent)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SimulatorConstants.DEMO_STEPS.indices.forEach { i ->
                        Box(
                            Modifier
                                .size(if (i == uiState.demoStep) 16.dp else 7.dp, 7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        i < uiState.demoStep -> colors.ok
                                        i == uiState.demoStep -> colors.accent
                                        else -> colors.hairline
                                    },
                                ),
                        )
                    }
                }
            }
            Text(
                text = if (done) "Demo complete! Tap Restart to run the 5-step workflow again." else step.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRunNext,
                    enabled = !done,
                    modifier = Modifier.weight(1f).testTag("demo_next_button"),
                ) {
                    Text(
                        if (done) "Demo Complete" else "Run: ${step.stepTitle}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier.testTag("demo_restart_button"),
                ) {
                    Text("Restart")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SimulationControlCard(
    uiState: SimulatorUiState,
    onSetSpeed: (Int) -> Unit,
    onTogglePause: () -> Unit,
    onReset: () -> Unit,
    onToggleFastGrace: () -> Unit,
    onSetTime: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.hairline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Simulation Clock & Speed", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(1, 5, 15, 60).forEach { sp ->
                    FilterChip(
                        selected = uiState.speed == sp,
                        onClick = { onSetSpeed(sp) },
                        label = { Text("${sp}x") },
                        modifier = Modifier.testTag("speed_${sp}x"),
                    )
                }
                OutlinedButton(onClick = onTogglePause, modifier = Modifier.testTag("pause_play_button")) {
                    Icon(
                        if (uiState.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (uiState.paused) "Play" else "Pause")
                }
                OutlinedButton(onClick = onReset, modifier = Modifier.testTag("reset_all_button")) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Fast grace countdown (4x)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Shortens the 10-minute demo grace window", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                }
                Switch(
                    checked = uiState.fastGrace,
                    onCheckedChange = { onToggleFastGrace() },
                    modifier = Modifier.testTag("fast_grace_switch"),
                )
            }
            HorizontalDivider(color = colors.hairline.copy(alpha = 0.6f))
            Text("Jump to schedule", style = MaterialTheme.typography.labelMedium, color = colors.muted)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SimulatorConstants.TIME_PRESETS.forEach { (mins, label) ->
                    val active = kotlin.math.abs((uiState.simTimeMin % 10080.0) - mins) < 15.0
                    FilterChip(
                        selected = active,
                        onClick = { onSetTime(mins) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("time_preset_${label.replace(" ", "_")}"),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockControlsCard(
    uiState: SimulatorUiState,
    onSelectBlock: (Int) -> Unit,
    onCycleCategory: (Int, Int) -> Unit,
    onToggleCapacitor: (Int) -> Unit,
    onAllOn: (Int) -> Unit,
    onAllOff: (Int) -> Unit,
    onAllAuto: (Int) -> Unit,
    onStudentIn: (Int) -> Unit,
    onStudentOut: (Int) -> Unit,
    onStudentAuto: (Int) -> Unit,
    onSelectRoom: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    val b = uiState.selectedBlock
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.hairline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Controls · Block ${b.config.id} ${b.config.name}", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                uiState.blocks.forEachIndexed { idx, blk ->
                    FilterChip(
                        selected = idx == uiState.selectedBlockIndex,
                        onClick = { onSelectBlock(idx) },
                        label = { Text("${blk.config.id}") },
                    )
                }
            }
            Text(
                "Tap a load to cycle Auto → Forced ON → Forced OFF (requires supervisor verification).",
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
            )
            // 2-column grid of category toggles
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in 0..1) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (col in 0..1) {
                            val ci = row * 2 + col
                            val mode = b.forced[ci]
                            val onCount = (b.effectiveFractions[ci] * b.config.counts[ci]).roundToInt()
                            val border = when (mode) {
                                1 -> colors.alert
                                -1 -> colors.accent
                                else -> colors.hairline
                            }
                            val bg = when (mode) {
                                1 -> colors.alert.copy(alpha = 0.14f)
                                -1 -> colors.accent.copy(alpha = 0.14f)
                                else -> colors.panelElevated
                            }
                            Surface(
                                onClick = { onCycleCategory(b.index, ci) },
                                color = bg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, border),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("toggle_cat_$ci"),
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        SimulatorConstants.CATEGORIES[ci],
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        when (mode) {
                                            1 -> "FORCED ON"
                                            -1 -> "FORCED OFF"
                                            else -> "AUTO"
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = when (mode) {
                                            1 -> colors.alert
                                            -1 -> colors.accent
                                            else -> colors.ok
                                        },
                                    )
                                    Text(
                                        "$onCount / ${b.config.counts[ci]} on",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = colors.muted,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Surface(
                onClick = { onToggleCapacitor(b.index) },
                color = if (b.capacitorBankOn) colors.accent.copy(alpha = 0.14f) else colors.alert.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (b.capacitorBankOn) colors.accent else colors.alert),
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("capacitor_bank_button"),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Capacitor Bank (Power Factor Correction)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (b.capacitorBankOn) "ON" else "OFF",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (b.capacitorBankOn) colors.ok else colors.alert,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = { onAllOn(b.index) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.alert),
                    modifier = Modifier.testTag("all_on_button"),
                ) { Text("All ON") }
                OutlinedButton(
                    onClick = { onAllOff(b.index) },
                    border = BorderStroke(1.dp, colors.alert),
                    modifier = Modifier.testTag("all_off_button"),
                ) { Text("All OFF (verify)", color = colors.alert) }
                OutlinedButton(
                    onClick = { onAllAuto(b.index) },
                    border = BorderStroke(1.dp, colors.ok),
                    modifier = Modifier.testTag("all_auto_button"),
                ) { Text("All AUTO", color = colors.ok) }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(onClick = { onStudentIn(b.index) }, modifier = Modifier.testTag("ctrl_student_in")) {
                    Text("Student IN", color = colors.ok)
                }
                OutlinedButton(onClick = { onStudentOut(b.index) }, modifier = Modifier.testTag("ctrl_student_out")) {
                    Text("Student OUT", color = colors.alert)
                }
                OutlinedButton(onClick = { onStudentAuto(b.index) }, modifier = Modifier.testTag("ctrl_student_auto")) {
                    Text("Auto occ")
                }
            }

            Text("Camera room", style = MaterialTheme.typography.labelMedium, color = colors.muted)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                b.config.roomNumbers.forEachIndexed { rIdx, num ->
                    FilterChip(
                        selected = rIdx == b.activeRoomIndex,
                        onClick = { onSelectRoom(b.index, rIdx) },
                        label = { Text(num) },
                    )
                }
            }

            HorizontalDivider(color = colors.hairline.copy(alpha = 0.6f))
            MetricRow("Camera count", "Person: ${b.occupancyCount} (${if (b.occupancyForced != 0) "manual" else "auto"})")
            MetricRow("Meter M-${b.config.id}", "${SimulatorViewModel.format1(b.actualKw)} kW (exp ${SimulatorViewModel.format1(b.expectedKw)})")
            MetricRow("Power factor", SimulatorViewModel.format2(b.powerFactor), if (b.powerFactor < 0.90) colors.alert else MaterialTheme.colorScheme.onSurface)
            MetricRow("Apparent power", "${SimulatorViewModel.format1(b.kva)} kVA")
            MetricRow("Line current (415 V)", "${SimulatorViewModel.format1(b.lineCurrentAmp)} A")
            MetricRow("Meter reading", "${b.energyKwh.roundToInt()} kWh")
            MetricRow("Waste so far", "${SimulatorViewModel.format1(b.wasteKwh)} kWh · ${SimulatorViewModel.formatInr(b.wasteKwh * uiState.assumptions.tariffInr)}")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScenariosCard(
    onNightAcsC: () -> Unit,
    onSundayPcsB: () -> Unit,
    onNightLightsA: () -> Unit,
    onStressTest: () -> Unit,
    onRandom: () -> Unit,
    onFixAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.hairline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Scenarios · Simulated Incidents", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScenarioChip("Night: ACs in Block C", colors.alert, "scenario_c_acs", onNightAcsC)
                ScenarioChip("Sunday: Lab PCs in B", colors.alert, "scenario_b_pcs", onSundayPcsB)
                ScenarioChip("Night: Lights in A", colors.alert, "scenario_a_lights", onNightLightsA)
                ScenarioChip("Stress test: all ON", colors.alert, "scenario_stress", onStressTest)
                ScenarioChip("Random incident", colors.grace, "scenario_random", onRandom)
            }
            Button(
                onClick = onFixAll,
                colors = ButtonDefaults.buttonColors(containerColor = colors.ok, contentColor = colors.onOk),
                modifier = Modifier.fillMaxWidth().testTag("scenario_fix_all"),
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Supervisor fixes everything (verify)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ScenarioChip(label: String, color: Color, tag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = color.copy(alpha = 0.13f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.7f)),
        modifier = Modifier.minimumInteractiveComponentSize().testTag(tag),
    ) {
        Text(
            label,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun AssumptionsCard(
    uiState: SimulatorUiState,
    onUpdate: (Double?, Double?, Int?, Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    var expanded by remember { mutableStateOf(false) }
    var tariffText by remember(uiState.assumptions.tariffInr) { mutableStateOf(uiState.assumptions.tariffInr.toString()) }
    var co2Text by remember(uiState.assumptions.co2KgPerKwh) { mutableStateOf(uiState.assumptions.co2KgPerKwh.toString()) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.hairline),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring()),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
                    Text("Edit assumptions (illustrative values)", style = MaterialTheme.typography.titleSmall)
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.muted,
                )
            }
            if (expanded) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tariffText,
                        onValueChange = {
                            tariffText = it
                            it.toDoubleOrNull()?.let { v -> onUpdate(v, null, null, null) }
                        },
                        label = { Text("Tariff ₹/unit") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = co2Text,
                        onValueChange = {
                            co2Text = it
                            it.toDoubleOrNull()?.let { v -> onUpdate(null, v, null, null) }
                        },
                        label = { Text("kg CO2/kWh") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 1).forEach { i ->
                        var txt by remember(uiState.assumptions.categoryKw[i]) {
                            mutableStateOf(uiState.assumptions.categoryKw[i].toString())
                        }
                        OutlinedTextField(
                            value = txt,
                            onValueChange = {
                                txt = it
                                it.toDoubleOrNull()?.let { v -> onUpdate(null, null, i, v) }
                            },
                            label = { Text("${SimulatorConstants.CATEGORIES[i]} kW") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3).forEach { i ->
                        var txt by remember(uiState.assumptions.categoryKw[i]) {
                            mutableStateOf(uiState.assumptions.categoryKw[i].toString())
                        }
                        OutlinedTextField(
                            value = txt,
                            onValueChange = {
                                txt = it
                                it.toDoubleOrNull()?.let { v -> onUpdate(null, null, i, v) }
                            },
                            label = { Text("${SimulatorConstants.CATEGORIES[i]} kW") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertsAndChannelsPanel(
    uiState: SimulatorUiState,
    onSetChannel: (Boolean?, Boolean?, Boolean?, Boolean?) -> Unit,
    onRequestOsPermission: () -> Unit,
    onTestPopup: () -> Unit,
    onSelectBlock: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Mobile Popup Notification Controls
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.hairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            if (uiState.channels.systemPopupsEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = colors.accent,
                        )
                        Column {
                            Text("Mobile Pop-Up Notifications", style = MaterialTheme.typography.titleSmall)
                            Text("In-app banners + Android heads-up alerts", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                        }
                    }
                    Switch(
                        checked = uiState.channels.systemPopupsEnabled,
                        onCheckedChange = { onSetChannel(null, null, null, it) },
                        modifier = Modifier.testTag("os_popup_switch"),
                    )
                }

                if (!uiState.hasNotificationPermission) {
                    Surface(
                        color = colors.warn.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.warn),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "Enable Android notifications for system heads-up pop-ups.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onRequestOsPermission,
                                modifier = Modifier.testTag("grant_notif_button"),
                            ) { Text("Allow") }
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = uiState.channels.whatsApp,
                        onClick = { onSetChannel(!uiState.channels.whatsApp, null, null, null) },
                        label = { Text("WhatsApp") },
                        leadingIcon = if (uiState.channels.whatsApp) {
                            { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = colors.whatsApp) }
                        } else null,
                    )
                    FilterChip(
                        selected = uiState.channels.telegram,
                        onClick = { onSetChannel(null, !uiState.channels.telegram, null, null) },
                        label = { Text("Telegram") },
                        leadingIcon = if (uiState.channels.telegram) {
                            { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = colors.telegram) }
                        } else null,
                    )
                    FilterChip(
                        selected = uiState.channels.email,
                        onClick = { onSetChannel(null, null, !uiState.channels.email, null) },
                        label = { Text("Email") },
                        leadingIcon = if (uiState.channels.email) {
                            { Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = colors.email) }
                        } else null,
                    )
                }

                Button(
                    onClick = onTestPopup,
                    modifier = Modifier.fillMaxWidth().testTag("test_popup_button"),
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send Test Mobile Pop-Up Alert")
                }
            }
        }

        // Live Blocks List
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.hairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Blocks (Live)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                uiState.blocks.forEach { b ->
                    val sel = b.index == uiState.selectedBlockIndex
                    val stColor = statusColor(b.status)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) colors.accent.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable { onSelectBlock(b.index) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(stColor))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Block ${b.config.id} · ${b.config.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${SimulatorViewModel.format1(b.displayKw)} kW",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = stColor,
                        )
                    }
                }
            }
        }

        // Alert & Action Log
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.hairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Alert & Action Log (${uiState.logs.size})", style = MaterialTheme.typography.titleSmall)
                if (uiState.logs.isEmpty()) {
                    Text(
                        "No alerts yet. Trigger an incident or run the Guided Demo to see pop-ups and verification logs here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                } else {
                    uiState.logs.forEach { entry ->
                        val accent = when (entry.severity) {
                            LogSeverity.ALERT -> colors.alert
                            LogSeverity.WARNING -> colors.warn
                            LogSeverity.OK -> colors.ok
                            LogSeverity.VERIFIED -> colors.accent
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.1f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.width(3.dp).height(34.dp).background(accent, RoundedCornerShape(2.dp)))
                            Text(
                                entry.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}
