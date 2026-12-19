package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.EnergySavingsLeaf
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Toys
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BlockState
import com.example.model.BlockStatus
import com.example.model.SimulatorUiState
import com.example.ui.theme.GridTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SimulatorViewModel
import kotlin.math.roundToInt

@Composable
fun PrototypeNoticeBanner(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    Surface(
        onClick = onToggle,
        color = colors.warn.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.warn.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.8f, stiffness = 320f))
            .testTag("prototype_banner"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.warn, modifier = Modifier.size(18.dp))
                Text(
                    "Software-only virtual prototype · All actions simulated",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                )
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.warn,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (expanded) {
                Spacer(Modifier.height(6.dp))
                val notes = listOf(
                    "MVGR does not currently have physical smart meters, cameras, or automated switches. All telemetry here is virtual.",
                    "Switching is simulated. No real electrical power is cut off.",
                    "Wattages, Rs 7.5/unit tariff, and 0.82 kg CO2/kWh are illustrative editable assumptions.",
                    "Future hardware would protect privacy with Edge AI (count only, no video stored) or mmWave presence sensors.",
                    "\"No response\" never means empty. The Electrical Supervisor must verify before any simulated switch-off.",
                )
                notes.forEach { line ->
                    Text(
                        "• $line",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun LiveStatusStrip(
    uiState: SimulatorUiState,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    val bad = uiState.blocks.filter { it.alertActive }
    val checking = uiState.blocks.filter { it.graceRemainingSec != null }
    val lowPf = uiState.blocks.filter { it.status == BlockStatus.LOW_PF }

    val (text, accent, icon) = when {
        uiState.transformer.loadPercent > 100.0 -> Triple(
            "TRANSFORMER OVERLOAD: ${uiState.transformer.loadPercent.roundToInt()}% loaded. Switch off non-essential loads.",
            colors.alert,
            Icons.Rounded.ReportProblem,
        )
        bad.isNotEmpty() -> Triple(
            "WASTE ALERT: ${bad.joinToString { "Block ${it.config.id}" }} using ${SimulatorViewModel.format1(uiState.wasteNowKw)} kW excess. About ${SimulatorViewModel.formatInr(uiState.wasteNowKw * uiState.assumptions.tariffInr * 12 * 30)}/mo if repeated nightly.",
            colors.alert,
            Icons.Rounded.Warning,
        )
        checking.isNotEmpty() -> {
            val soonest = checking.minBy { it.graceRemainingSec ?: Double.MAX_VALUE }
            Triple(
                "Checking Block ${soonest.config.id} (${soonest.activeRoomLabel})… Grace Period: ${SimulatorViewModel.formatMmSs(soonest.graceRemainingSec ?: 0.0)} left.",
                colors.grace,
                Icons.Rounded.Timer,
            )
        }
        lowPf.isNotEmpty() -> Triple(
            "WATCH: ${lowPf.joinToString { "Block ${it.config.id}" }} has power factor below 0.90 (kVA penalty risk).",
            colors.warn,
            Icons.Rounded.ElectricBolt,
        )
        else -> Triple(
            "All six campus blocks are operating normally on schedule.",
            colors.ok,
            Icons.Rounded.CheckCircle,
        )
    }

    val animAccent by animateColorAsState(accent, label = "statusAccent")

    Surface(
        color = animAccent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, animAccent.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth().testTag("live_status_card"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(animAccent),
            )
            Icon(icon, contentDescription = null, tint = animAccent, modifier = Modifier.size(20.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun KpiMetricsStrip(
    uiState: SimulatorUiState,
    compactColumns: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    val moneyLost = uiState.totalWasteKwh * uiState.assumptions.tariffInr
    val co2Lost = uiState.totalWasteKwh * uiState.assumptions.co2KgPerKwh

    val items = listOf(
        Triple(SimulatorViewModel.format1(uiState.transformer.totalKw), "Campus load (kW)", colors.accent to Icons.Rounded.ElectricBolt),
        Triple(SimulatorViewModel.format1(uiState.wasteNowKw), "Waste now (kW)", (if (uiState.wasteNowKw > 0.1) colors.alert else colors.ok) to Icons.Rounded.Warning),
        Triple(SimulatorViewModel.formatInr(moneyLost), "Money lost", colors.warn to Icons.Rounded.Savings),
        Triple(SimulatorViewModel.format1(co2Lost), "kg CO2 wasted", colors.grace to Icons.Rounded.EnergySavingsLeaf),
    )

    if (compactColumns) {
        Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiTile(items[0].first, items[0].second, items[0].third.first, items[0].third.second, Modifier.weight(1f))
                KpiTile(items[1].first, items[1].second, items[1].third.first, items[1].third.second, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiTile(items[2].first, items[2].second, items[2].third.first, items[2].third.second, Modifier.weight(1f))
                KpiTile(items[3].first, items[3].second, items[3].third.first, items[3].third.second, Modifier.weight(1f))
            }
        }
    } else {
        Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { (value, label, style) ->
                KpiTile(value, label, style.first, style.second, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun KpiTile(
    value: String,
    label: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.hairline),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun BlockDashboardCard(
    uiState: SimulatorUiState,
    onSelectBlock: (Int) -> Unit,
    onRoomStudentIn: (Int, Int) -> Unit,
    onRoomStudentOut: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    val block = uiState.selectedBlock
    val activeRoom = block.activeRoomIndex
    val isScheduleOcc = block.occupancyForced == 0

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.hairline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                "Block Dashboard · Room Numbers",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                uiState.blocks.forEachIndexed { idx, b ->
                    val selected = idx == uiState.selectedBlockIndex
                    val stColor = statusColor(b.status)
                    Surface(
                        onClick = { onSelectBlock(idx) },
                        color = if (selected) colors.accent else colors.panelElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) colors.accent else stColor.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("block_tab_${b.config.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) colors.onAccent else stColor),
                            )
                            Text(
                                text = b.config.id,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) colors.onAccent else MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            AnimatedContent(
                targetState = block,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "blockDashSwitch",
            ) { b ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Block ${b.config.id} ${b.config.name} · ${SimulatorViewModel.format1(b.actualKw)} kW · PF ${SimulatorViewModel.format2(b.powerFactor)} · ${
                            when {
                                b.alertActive -> "ALERT"
                                b.graceRemainingSec != null -> "checking, grace ${SimulatorViewModel.formatMmSs(b.graceRemainingSec)}"
                                else -> "normal"
                            }
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )

                    b.config.rooms.forEachIndexed { rIdx, rName ->
                        val ppl = if (b.occupancyCount > 0 && (isScheduleOcc || rIdx == activeRoom)) 1 else 0
                        val lOn = b.lightSeeds.getOrNull(rIdx).orEmpty().count { it < b.effectiveFractions[0] }
                        val lTot = b.lightSeeds.getOrNull(rIdx)?.size ?: 0
                        val fOn = b.fanSeeds.getOrNull(rIdx).orEmpty().count { it < b.effectiveFractions[1] }
                        val fTot = b.fanSeeds.getOrNull(rIdx)?.size ?: 0
                        val aOn = b.acSeeds.getOrNull(rIdx).orEmpty().count { it < b.effectiveFractions[2] }
                        val aTot = b.acSeeds.getOrNull(rIdx)?.size ?: 0
                        val pOn = b.pcSeeds.getOrNull(rIdx).orEmpty().count { it < b.effectiveFractions[3] }
                        val pTot = b.pcSeeds.getOrNull(rIdx)?.size ?: 0
                        val anyOn = lOn + fOn + aOn + pOn > 0

                        val rowBg = when {
                            ppl > 0 -> colors.ok.copy(alpha = 0.14f)
                            anyOn -> colors.alert.copy(alpha = 0.11f)
                            else -> colors.panelElevated
                        }
                        val rowBorder = when {
                            ppl > 0 -> colors.ok.copy(alpha = 0.45f)
                            anyOn -> colors.alert.copy(alpha = 0.4f)
                            else -> colors.hairline
                        }

                        Surface(
                            color = rowBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, rowBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            b.config.roomNumbers[rIdx],
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            "$rName · ${if (ppl > 0) "Occupied" else if (anyOn) "Empty, loads ON" else "Empty"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        RoomActionChip("In", colors.ok, "room_in_${b.config.id}_$rIdx") {
                                            onRoomStudentIn(b.index, rIdx)
                                        }
                                        RoomActionChip("Out", colors.alert, "room_out_${b.config.id}_$rIdx") {
                                            onRoomStudentOut(b.index)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    ApplianceBadge(Icons.Rounded.Lightbulb, "$lOn/$lTot")
                                    ApplianceBadge(Icons.Rounded.Toys, "$fOn/$fTot")
                                    if (aTot > 0) ApplianceBadge(Icons.Rounded.AcUnit, "$aOn/$aTot")
                                    if (pTot > 0) ApplianceBadge(Icons.Rounded.Computer, "$pOn/$pTot")
                                    ApplianceBadge(Icons.Rounded.Person, "$ppl")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomActionChip(label: String, color: Color, tag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag),
    ) {
        Text(
            text = label,
            color = color,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ApplianceBadge(icon: ImageVector, count: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, contentDescription = null, tint = GridTheme.colors.muted, modifier = Modifier.size(13.dp))
        Text(
            count,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun WasteDetectiveCard(
    flaggedBlocks: List<BlockState>,
    explain: (BlockState) -> String,
    onInspectBlock: (Int) -> Unit,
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                Text("Waste Detective · Why was it flagged?", style = MaterialTheme.typography.titleSmall)
            }
            if (flaggedBlocks.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.ok.copy(alpha = 0.1f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.width(3.dp).height(24.dp).background(colors.ok, RoundedCornerShape(2.dp)))
                    Text(
                        "No unexplained load. Timetable, camera count, and smart meters agree across all six blocks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            } else {
                flaggedBlocks.forEach { b ->
                    val accent = if (b.alertActive) colors.alert else colors.grace
                    val label = if (b.alertActive) "ALERT" else "Grace ${SimulatorViewModel.formatMmSs(b.graceRemainingSec ?: 0.0)}"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.11f))
                            .clickable { onInspectBlock(b.index) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.width(4.dp).height(52.dp).background(accent, RoundedCornerShape(2.dp)))
                        Column {
                            Text(label, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            Text(explain(b), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransformerCard(
    uiState: SimulatorUiState,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    val tr = uiState.transformer
    val loadColor = when {
        tr.loadPercent > 100.0 -> colors.alert
        tr.loadPercent > 80.0 -> colors.warn
        else -> colors.ok
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.hairline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Transformer (11 kV / 415 V, 200 kVA)", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${tr.loadPercent.roundToInt()}%",
                    color = loadColor,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                )
            }
            AnimatedLoadBar(percent = tr.loadPercent.toFloat(), color = loadColor)
            HorizontalDivider(color = colors.hairline.copy(alpha = 0.6f))
            MetricRow("Load", "${SimulatorViewModel.format1(tr.totalKva)} kVA of 200", loadColor)
            MetricRow("Winding temp (est.)", "${tr.windingTempC.roundToInt()} °C")
            MetricRow("Campus power factor", SimulatorViewModel.format2(tr.campusPf))
            MetricRow("Max demand", "${SimulatorViewModel.format1(tr.maxDemandKva)} kVA")
            MetricRow("Energy today", "${tr.energyTodayKwh.roundToInt()} kWh")
        }
    }
}

@Composable
fun MetricRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = GridTheme.colors.muted)
        Text(
            value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = valueColor,
        )
    }
}
