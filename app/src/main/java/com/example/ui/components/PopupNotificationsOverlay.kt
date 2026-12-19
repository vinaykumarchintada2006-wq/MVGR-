package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PopupKind
import com.example.model.PopupNotification
import com.example.ui.theme.GridTheme
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun MobilePopupNotificationHost(
    popups: List<PopupNotification>,
    onInspect: (PopupNotification) -> Unit,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topInset + 8.dp, start = 12.dp, end = 12.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            popups.take(2).forEach { popup ->
                AnimatedVisibility(
                    visible = true,
                    enter = slideInVertically(
                        initialOffsetY = { -it - 40 },
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                    ) + fadeIn(tween(180)),
                    exit = slideOutVertically(
                        targetOffsetY = { -it - 40 },
                        animationSpec = tween(220),
                    ) + fadeOut(tween(180)),
                ) {
                    HeadsUpPopupCard(
                        popup = popup,
                        onInspect = { onInspect(popup) },
                        onDismiss = { onDismiss(popup.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HeadsUpPopupCard(
    popup: PopupNotification,
    onInspect: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = GridTheme.colors
    var dragX by remember(popup.id) { mutableFloatStateOf(0f) }
    var progressTarget by remember(popup.id) { mutableFloatStateOf(1f) }
    LaunchedEffect(popup.id) {
        progressTarget = 0f
    }
    val progress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 5900, easing = LinearEasing),
        label = "popupTimer",
    )

    val accent = when (popup.kind) {
        PopupKind.WASTE_ALERT, PopupKind.OVERLOAD -> colors.alert
        PopupKind.GRACE_STARTED -> colors.grace
        PopupKind.LOW_PF -> colors.warn
        PopupKind.VERIFIED -> colors.ok
        PopupKind.INFO -> colors.accent
    }
    val icon = when (popup.kind) {
        PopupKind.WASTE_ALERT -> Icons.Rounded.NotificationsActive
        PopupKind.OVERLOAD -> Icons.Rounded.ElectricBolt
        PopupKind.GRACE_STARTED, PopupKind.LOW_PF -> Icons.Rounded.Warning
        PopupKind.VERIFIED -> Icons.Rounded.CheckCircle
        PopupKind.INFO -> Icons.Rounded.Info
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (colors.isDark) Color(0xF51A2A34) else Color(0xFAFFFFFF),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(dragX.roundToInt(), 0) }
            .pointerInput(popup.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (abs(dragX) > 140f) onDismiss() else dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                    onHorizontalDrag = { _, amt -> dragX += amt },
                )
            }
            .border(1.2.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
            .clickable { onInspect() }
            .testTag("popup_notification_card"),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = popup.channelLabel.uppercase(),
                            color = accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            text = "• now",
                            color = colors.muted,
                            fontSize = 9.5.sp,
                        )
                    }
                    Text(
                        text = popup.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = popup.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (popup.blockIndex != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap to inspect & verify →",
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("popup_dismiss_button"),
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = colors.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            // Countdown dismiss progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(colors.hairline.copy(alpha = 0.4f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .background(accent),
                )
            }
        }
    }
}
