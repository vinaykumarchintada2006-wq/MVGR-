package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppDestination
import com.example.model.SimulatorUiState
import com.example.ui.components.AlertsAndChannelsPanel
import com.example.ui.components.AssumptionsCard
import com.example.ui.components.BlockControlsCard
import com.example.ui.components.BlockDashboardCard
import com.example.ui.components.CampusStageCard
import com.example.ui.components.GuidedDemoCard
import com.example.ui.components.KpiMetricsStrip
import com.example.ui.components.LiveStatusStrip
import com.example.ui.components.LoadHistoryChartCard
import com.example.ui.components.MobilePopupNotificationHost
import com.example.ui.components.PrototypeNoticeBanner
import com.example.ui.components.ScenariosCard
import com.example.ui.components.SimulationControlCard
import com.example.ui.components.TransformerCard
import com.example.ui.components.VerificationModalDialog
import com.example.ui.components.WalkInsideRoomView
import com.example.ui.components.WasteDetectiveCard
import com.example.ui.theme.GridTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.SimulatorViewModel

@Composable
fun MvgrEnergyApp(
    uiState: SimulatorUiState,
    viewModel: SimulatorViewModel,
    onRequestNotificationPermission: () -> Unit,
) {
    // Back button exits Walk Mode first, or returns from secondary tab to Campus
    BackHandler(enabled = uiState.walkMode || uiState.activeDestination != AppDestination.CAMPUS) {
        if (uiState.walkMode) {
            viewModel.toggleWalkMode()
        } else {
            viewModel.setDestination(AppDestination.CAMPUS)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp
        val isMedium = maxWidth in 600.dp..839.dp
        val useRail = isExpanded || isMedium

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = uiState.activeDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.setDestination(dest) },
                                icon = { DestinationIcon(dest, selected, uiState.unreadAlerts) },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        AppDestination.entries.forEach { dest ->
                            val selected = uiState.activeDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.setDestination(dest) },
                                icon = { DestinationIcon(dest, selected, uiState.unreadAlerts) },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${dest.name.lowercase()}"),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    TopSupervisorHeader(
                        uiState = uiState,
                        onToggleDark = viewModel::toggleDarkMode,
                        onWalkClick = {
                            if (uiState.walkMode) viewModel.toggleWalkMode()
                            else viewModel.enterWalkInside(uiState.selectedBlockIndex)
                        },
                        onBellClick = {
                            if (uiState.activeDestination == AppDestination.ALERTS) {
                                viewModel.triggerTestPopup()
                            } else {
                                viewModel.setDestination(AppDestination.ALERTS)
                            }
                        },
                    )

                    if (isExpanded) {
                        // Clean Two-Pane Tablet / Wide Layout
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1.42f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StageSwitcher(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    modifier = Modifier.weight(1f),
                                )
                                KpiMetricsStrip(uiState = uiState, compactColumns = false)
                                LoadHistoryChartCard(history = uiState.history)
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                LiveStatusStrip(uiState = uiState)
                                AnimatedDestinationContent(
                                    destination = uiState.activeDestination,
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onRequestNotificationPermission = onRequestNotificationPermission,
                                    widePane = true,
                                )
                                PrototypeNoticeBanner(
                                    expanded = uiState.bannerExpanded,
                                    onToggle = viewModel::toggleBanner,
                                )
                                Spacer(Modifier.height(16.dp))
                            }
                        }
                    } else {
                        // Clean Mobile / Foldable Layout with Smooth Transitions
                        AnimatedContent(
                            targetState = uiState.activeDestination,
                            transitionSpec = {
                                (fadeIn() + slideInHorizontally { it / 16 }) togetherWith
                                    (fadeOut() + slideOutHorizontally { -it / 16 })
                            },
                            label = "mainTabTransition",
                            modifier = Modifier.fillMaxSize(),
                        ) { dest ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (dest == AppDestination.CAMPUS) {
                                    LiveStatusStrip(uiState = uiState)
                                    StageSwitcher(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        modifier = Modifier.height(if (uiState.walkMode) 480.dp else 400.dp),
                                    )
                                    KpiMetricsStrip(uiState = uiState, compactColumns = !isMedium)
                                    LoadHistoryChartCard(history = uiState.history)
                                    GuidedDemoCard(
                                        uiState = uiState,
                                        onRunNext = viewModel::runNextDemoStep,
                                        onRestart = viewModel::restartDemo,
                                    )
                                    PrototypeNoticeBanner(
                                        expanded = uiState.bannerExpanded,
                                        onToggle = viewModel::toggleBanner,
                                    )
                                } else {
                                    AnimatedDestinationContent(
                                        destination = dest,
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onRequestNotificationPermission = onRequestNotificationPermission,
                                        widePane = false,
                                    )
                                }
                                Spacer(Modifier.height(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Animated Mobile Screen Pop-Up Notifications
        MobilePopupNotificationHost(
            popups = uiState.popups,
            onInspect = { popup ->
                viewModel.dismissPopup(popup.id)
                if (popup.blockIndex != null) {
                    viewModel.selectBlock(popup.blockIndex, focusCamera = true)
                    if (!uiState.walkMode) {
                        viewModel.setDestination(AppDestination.DASHBOARD)
                    }
                } else {
                    viewModel.setDestination(AppDestination.ALERTS)
                }
            },
            onDismiss = viewModel::dismissPopup,
        )

        // Human-in-the-loop Verification Dialog
        if (uiState.currentVerification != null) {
            VerificationModalDialog(
                uiState = uiState,
                onVerdict = viewModel::submitVerification,
                onCancel = viewModel::cancelVerification,
            )
        }
    }
}

@Composable
private fun StageSwitcher(
    uiState: SimulatorUiState,
    viewModel: SimulatorViewModel,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = uiState.walkMode,
        transitionSpec = {
            (fadeIn() + scaleIn(initialScale = 0.94f)) togetherWith
                (fadeOut() + scaleOut(targetScale = 0.96f))
        },
        label = "campusWalkTransition",
        modifier = modifier.fillMaxWidth(),
    ) { inWalkMode ->
        if (inWalkMode) {
            WalkInsideRoomView(
                uiState = uiState,
                onToggleDevice = viewModel::toggleSingleDevice,
                onSetRoomDevices = viewModel::setRoomDevices,
                onSelectBlock = { viewModel.selectBlock(it) },
                onSelectRoom = viewModel::selectRoom,
                onStudentIn = { viewModel.studentIn(uiState.selectedBlockIndex, uiState.walkFloor) },
                onStudentOut = { viewModel.studentOut(uiState.selectedBlockIndex) },
                onExitWalk = viewModel::toggleWalkMode,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            CampusStageCard(
                uiState = uiState,
                onSelectPreset = viewModel::setCameraPreset,
                onToggleRoofs = viewModel::toggleRoofs,
                onToggleTour = viewModel::toggleTour,
                onToggleWalk = { viewModel.enterWalkInside(uiState.selectedBlockIndex) },
                onStepWalkFloor = viewModel::stepWalkFloor,
                onStudentIn = { viewModel.studentIn(uiState.selectedBlockIndex) },
                onStudentOut = { viewModel.studentOut(uiState.selectedBlockIndex) },
                onSelectBlock = viewModel::selectBlock,
                onStepVisuals = viewModel::stepVisuals,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun AnimatedDestinationContent(
    destination: AppDestination,
    uiState: SimulatorUiState,
    viewModel: SimulatorViewModel,
    onRequestNotificationPermission: () -> Unit,
    widePane: Boolean,
) {
    when (destination) {
        AppDestination.CAMPUS -> {
            if (widePane) {
                GuidedDemoCard(
                    uiState = uiState,
                    onRunNext = viewModel::runNextDemoStep,
                    onRestart = viewModel::restartDemo,
                )
                BlockDashboardCard(
                    uiState = uiState,
                    onSelectBlock = { viewModel.selectBlock(it, focusCamera = false) },
                    onRoomStudentIn = { bIdx, rIdx -> viewModel.studentIn(bIdx, rIdx) },
                    onRoomStudentOut = viewModel::studentOut,
                    onWalkRoom = { bIdx, rIdx -> viewModel.enterWalkInside(bIdx, rIdx) },
                )
                WasteDetectiveCard(
                    flaggedBlocks = uiState.blocks.filter { it.alertActive || it.graceRemainingSec != null },
                    explain = viewModel::wasteExplanationFor,
                    onInspectBlock = { viewModel.enterWalkInside(it) },
                )
                TransformerCard(uiState = uiState)
            }
        }
        AppDestination.DASHBOARD -> {
            BlockDashboardCard(
                uiState = uiState,
                onSelectBlock = { viewModel.selectBlock(it, focusCamera = widePane) },
                onRoomStudentIn = { bIdx, rIdx -> viewModel.studentIn(bIdx, rIdx) },
                onRoomStudentOut = viewModel::studentOut,
                onWalkRoom = { bIdx, rIdx -> viewModel.enterWalkInside(bIdx, rIdx) },
            )
            WasteDetectiveCard(
                flaggedBlocks = uiState.blocks.filter { it.alertActive || it.graceRemainingSec != null },
                explain = viewModel::wasteExplanationFor,
                onInspectBlock = { viewModel.enterWalkInside(it) },
            )
            TransformerCard(uiState = uiState)
        }
        AppDestination.CONTROLS -> {
            GuidedDemoCard(
                uiState = uiState,
                onRunNext = viewModel::runNextDemoStep,
                onRestart = viewModel::restartDemo,
            )
            SimulationControlCard(
                uiState = uiState,
                onSetSpeed = viewModel::setSpeed,
                onTogglePause = viewModel::togglePaused,
                onReset = viewModel::resetAll,
                onToggleFastGrace = viewModel::toggleFastGrace,
                onSetTime = viewModel::setTime,
            )
            BlockControlsCard(
                uiState = uiState,
                onSelectBlock = { viewModel.selectBlock(it) },
                onCycleCategory = viewModel::cycleCategory,
                onToggleCapacitor = viewModel::toggleCapacitorBank,
                onAllOn = viewModel::setAllOn,
                onAllOff = viewModel::requestAllOff,
                onAllAuto = viewModel::requestAllAuto,
                onStudentIn = { viewModel.studentIn(it) },
                onStudentOut = viewModel::studentOut,
                onStudentAuto = viewModel::studentAuto,
                onSelectRoom = viewModel::selectRoom,
            )
            ScenariosCard(
                onNightAcsC = viewModel::scenarioNightAcsBlockC,
                onSundayPcsB = viewModel::scenarioSundayPcsBlockB,
                onNightLightsA = viewModel::scenarioNightLightsBlockA,
                onStressTest = viewModel::scenarioStressTestAllOn,
                onRandom = viewModel::scenarioRandomIncident,
                onFixAll = viewModel::scenarioSupervisorFixAll,
            )
            AssumptionsCard(
                uiState = uiState,
                onUpdate = viewModel::updateAssumptions,
            )
        }
        AppDestination.ALERTS -> {
            AlertsAndChannelsPanel(
                uiState = uiState,
                onSetChannel = viewModel::setChannel,
                onRequestOsPermission = onRequestNotificationPermission,
                onTestPopup = viewModel::triggerTestPopup,
                onSelectBlock = {
                    viewModel.selectBlock(it, focusCamera = true)
                    if (!widePane) viewModel.setDestination(AppDestination.CAMPUS)
                },
            )
        }
    }
}

@Composable
private fun TopSupervisorHeader(
    uiState: SimulatorUiState,
    onToggleDark: () -> Unit,
    onWalkClick: () -> Unit,
    onBellClick: () -> Unit,
) {
    val colors = GridTheme.colors

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "MVGR Energy",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    SimulatorViewModel.formatTime(uiState.simTimeMin) + " · Supervisor",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Prominent 1-tap Walk Mode pill directly in the top header!
            Surface(
                onClick = onWalkClick,
                color = if (uiState.walkMode) colors.accent else colors.accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.accent),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("header_walk_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.DirectionsWalk,
                        contentDescription = null,
                        tint = if (uiState.walkMode) colors.onAccent else colors.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        if (uiState.walkMode) "Exit" else "Walk",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (uiState.walkMode) colors.onAccent else colors.accent,
                    )
                }
            }

            IconButton(
                onClick = onToggleDark,
                modifier = Modifier.testTag("theme_toggle_button"),
            ) {
                Icon(
                    if (colors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Toggle theme",
                    tint = colors.muted,
                    modifier = Modifier.size(20.dp),
                )
            }

            IconButton(
                onClick = onBellClick,
                modifier = Modifier.testTag("header_notifications_button"),
            ) {
                BadgedBox(
                    badge = {
                        if (uiState.unreadAlerts > 0) {
                            Badge(containerColor = colors.alert, contentColor = Color.White) {
                                Text(uiState.unreadAlerts.coerceAtMost(9).toString(), fontSize = 9.sp)
                            }
                        }
                    },
                ) {
                    Icon(
                        if (uiState.unreadAlerts > 0) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                        contentDescription = stringResource(R.string.cd_notifications),
                        tint = if (uiState.unreadAlerts > 0) colors.alert else colors.accent,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DestinationIcon(dest: AppDestination, selected: Boolean, unreadAlerts: Int) {
    val icon = when (dest) {
        AppDestination.CAMPUS -> if (selected) Icons.Rounded.Public else Icons.Outlined.Public
        AppDestination.DASHBOARD -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
        AppDestination.CONTROLS -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
        AppDestination.ALERTS -> if (selected) Icons.Rounded.Notifications else Icons.Outlined.Notifications
    }
    if (dest == AppDestination.ALERTS && unreadAlerts > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = GridTheme.colors.alert, contentColor = Color.White) {
                    Text(unreadAlerts.coerceAtMost(9).toString(), fontSize = 9.sp)
                }
            },
        ) {
            Icon(icon, contentDescription = dest.label)
        }
    } else {
        Icon(icon, contentDescription = dest.label)
    }
}
