package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppDestination
import com.example.notifications.GridNotificationManager
import com.example.ui.MvgrEnergyApp
import com.example.ui.theme.MvgrEnergyTheme
import com.example.viewmodel.SimulatorViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: SimulatorViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.updateNotificationPermission(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        GridNotificationManager.createChannels(this)
        handleNotificationIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = uiState.darkModeOverride ?: isSystemInDarkTheme()

            LaunchedEffect(Unit) {
                val hasPerm = GridNotificationManager.hasPermission(this@MainActivity)
                viewModel.updateNotificationPermission(hasPerm)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPerm) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            MvgrEnergyTheme(darkTheme = darkTheme) {
                MvgrEnergyApp(
                    uiState = uiState,
                    viewModel = viewModel,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.updateNotificationPermission(GridNotificationManager.hasPermission(this))
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        val blockIdx = intent.getIntExtra(GridNotificationManager.EXTRA_BLOCK_INDEX, -1)
        if (blockIdx >= 0) {
            viewModel.selectBlock(blockIdx, focusCamera = true)
            viewModel.setDestination(AppDestination.DASHBOARD)
        } else if (intent.getBooleanExtra(GridNotificationManager.EXTRA_OPEN_ALERTS, false)) {
            viewModel.setDestination(AppDestination.ALERTS)
        }
    }
}
