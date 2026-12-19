package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.SimulatorConstants
import com.example.model.SimulatorUiState
import com.example.model.VerificationMode
import com.example.model.VerificationVerdict
import com.example.ui.theme.GridTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SimulatorViewModel

@Composable
fun VerificationModalDialog(
    uiState: SimulatorUiState,
    onVerdict: (VerificationVerdict) -> Unit,
    onCancel: () -> Unit,
) {
    val req = uiState.currentVerification ?: return
    val block = uiState.blocks[req.blockIndex]
    val colors = GridTheme.colors
    val excess = block.excessKw
    val hourlyCost = SimulatorViewModel.formatInr(excess * uiState.assumptions.tariffInr)

    val title = when (req.mode) {
        VerificationMode.CATEGORY -> "Verify before turning OFF ${SimulatorConstants.CATEGORIES[req.categoryIndex]}"
        VerificationMode.BLOCK_OFF -> "Verify before switching Block ${block.config.id} OFF"
        VerificationMode.FIX -> "Verify before Supervisor fix: Block ${block.config.id}"
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.2.dp, colors.accent.copy(alpha = 0.7f)),
            shadowElevation = 16.dp,
            modifier = Modifier.fillMaxWidth().testTag("verification_modal"),
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                }

                if (uiState.verificationQueue.size > 1) {
                    Text(
                        "${uiState.verificationQueue.size} blocks awaiting verification",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.grace,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.panelElevated)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Block ${block.config.id} (${block.config.name}) · ${block.activeRoomLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = if (block.occupancyCount > 0) colors.ok else colors.alert,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            "Camera: Person: ${block.occupancyCount} | ${if (block.occupancyCount > 0) "Occupied" else "ROOM EMPTY"}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (block.occupancyCount > 0) colors.ok else colors.alert,
                        )
                    }
                    Text(
                        "Load ${SimulatorViewModel.format1(block.actualKw)} kW (exp ${SimulatorViewModel.format1(block.expectedKw)} kW) · Excess ${SimulatorViewModel.format1(excess)} kW = $hourlyCost/hr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "Please verify the room. \"No response\" never means empty.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.muted,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onVerdict(VerificationVerdict.EMPTY) },
                        enabled = block.occupancyCount == 0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ok,
                            contentColor = colors.onOk,
                        ),
                        modifier = Modifier.weight(1f).testTag("verify_empty_button"),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Empty", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onVerdict(VerificationVerdict.OCCUPIED) },
                        modifier = Modifier.weight(1f).testTag("verify_occupied_button"),
                    ) {
                        Icon(Icons.Rounded.Groups, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Occupied", maxLines = 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onVerdict(VerificationVerdict.AUTHORIZED) },
                        modifier = Modifier.weight(1f).testTag("verify_authorized_button"),
                    ) {
                        Text("Authorized", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onVerdict(VerificationVerdict.FAULTY) },
                        modifier = Modifier.weight(1f).testTag("verify_faulty_button"),
                    ) {
                        Icon(Icons.Rounded.Build, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Faulty", maxLines = 1)
                    }
                }

                Text(
                    text = if (block.occupancyCount > 0) {
                        "\"Empty\" is locked because the camera currently detects a person in this room."
                    } else {
                        "Only \"Empty\" executes the simulated switch-off. Every decision is recorded in the log."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted,
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel, modifier = Modifier.testTag("verify_cancel_button")) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
