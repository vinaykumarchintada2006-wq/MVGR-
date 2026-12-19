package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LoadPoint
import com.example.ui.theme.GridTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun LoadHistoryChartCard(
    history: List<LoadPoint>,
    modifier: Modifier = Modifier,
) {
    val colors = GridTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Campus Load Curve (kW)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendItem("Actual", colors.alert, dashed = false)
                LegendItem("Expected", colors.accent, dashed = true)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (history.size < 2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.panelElevated),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Collecting live load telemetry…",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
        } else {
            val maxVal = (history.maxOf { max(it.actualKw, it.expectedKw) } * 1.12).coerceAtLeast(1.0)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
            ) {
                val w = size.width
                val h = size.height
                val topPad = 6f
                val botPad = 6f
                val usableH = h - topPad - botPad
                val count = max(history.size - 1, 1)

                // Horizontal grid lines
                for (i in 0..2) {
                    val y = topPad + usableH * (i / 2f)
                    drawLine(colors.hairline.copy(alpha = 0.6f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }

                // Expected dashed path
                val expPath = Path()
                val actPath = Path()
                val actFill = Path()
                history.forEachIndexed { idx, p ->
                    val x = idx.toFloat() / max(count, 59).toFloat() * w * (if (history.size < 60) 60f / history.size else 1f)
                    val clampedX = (idx.toFloat() / (history.size - 1).coerceAtLeast(1)) * w
                    val ye = topPad + usableH - (p.expectedKw / maxVal).toFloat() * usableH
                    val ya = topPad + usableH - (p.actualKw / maxVal).toFloat() * usableH
                    if (idx == 0) {
                        expPath.moveTo(clampedX, ye)
                        actPath.moveTo(clampedX, ya)
                        actFill.moveTo(clampedX, h)
                        actFill.lineTo(clampedX, ya)
                    } else {
                        expPath.lineTo(clampedX, ye)
                        actPath.lineTo(clampedX, ya)
                        actFill.lineTo(clampedX, ya)
                    }
                    if (idx == history.lastIndex) {
                        actFill.lineTo(clampedX, h)
                        actFill.close()
                    }
                }

                drawPath(
                    actFill,
                    Brush.verticalGradient(
                        listOf(colors.alert.copy(alpha = 0.25f), colors.alert.copy(alpha = 0.02f)),
                    ),
                )
                drawPath(
                    expPath,
                    colors.accent,
                    style = Stroke(
                        width = 2.4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                        cap = StrokeCap.Round,
                    ),
                )
                drawPath(
                    actPath,
                    colors.alert,
                    style = Stroke(width = 3f, cap = StrokeCap.Round),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "0 kW",
                    color = colors.muted,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                )
                Text(
                    "Peak ${maxVal.roundToInt()} kW",
                    color = colors.muted,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                )
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (dashed) {
            Box(
                Modifier
                    .width(12.dp)
                    .height(2.dp)
                    .background(color, RoundedCornerShape(1.dp)),
            )
        } else {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = GridTheme.colors.muted)
    }
}

@Composable
fun AnimatedLoadBar(
    percent: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val animPct by animateFloatAsState(
        targetValue = (percent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "loadBar",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(GridTheme.colors.hairline),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animPct)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color),
        )
    }
}
