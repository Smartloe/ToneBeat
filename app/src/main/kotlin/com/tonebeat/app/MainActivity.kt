package com.tonebeat.app

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tonebeat.app.ui.ToneBeatTheme
import com.tonebeat.feature.training.ToneBeatUiState
import com.tonebeat.feature.training.ToneBeatViewModel
import com.tonebeat.feature.training.ui.SettingsScreen
import com.tonebeat.feature.training.ui.StatsScreen
import com.tonebeat.feature.training.ui.TrainingScreen
import com.tonebeat.feature.training.ui.UpdatePrompt
import com.tonebeat.rhythm.time.MonotonicClock

class MainActivity : ComponentActivity() {
    private val viewModel: ToneBeatViewModel by viewModels { ToneBeatViewModelFactory(application) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ToneBeatTheme {
                ToneBeatApp(viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForeground()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.onHostStop()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Notification shade, incoming call overlays and app switches take
        // focus before (or without) onStop. Cancel an active session so it can
        // never keep ticking unseen with a stale pointer state.
        if (!hasFocus && !isChangingConfigurations) {
            viewModel.onHostStop()
        }
    }
}

private enum class Destination(val route: String, val labelRes: Int) {
    TRAINING("training", R.string.nav_training),
    STATS("stats", R.string.nav_stats),
    SETTINGS("settings", R.string.nav_settings),
}

@Composable
fun ToneBeatApp(viewModel: ToneBeatViewModel) {
    val uiState: ToneBeatUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val clock = remember { MonotonicClock { SystemClock.elapsedRealtime() } }
    val active = uiState.training.phase.isActive

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!active) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp,
                ) {
                    Destination.entries.forEach { destination ->
                        val selected = currentRoute == destination.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 22.dp else 8.dp)
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                            },
                                        ),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(destination.labelRes),
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) {
                                        FontWeight.SemiBold
                                    } else {
                                        FontWeight.Normal
                                    },
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.TRAINING.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Destination.TRAINING.route) {
                TrainingScreen(
                    uiState = uiState,
                    clock = clock,
                    onSelectPreset = viewModel::selectPreset,
                    onStart = viewModel::startTraining,
                    onPointerDown = viewModel::onPointerDown,
                    onPointerUp = viewModel::onPointerUp,
                    onPointerCancel = viewModel::onPointerCancel,
                    onCancel = viewModel::cancelTraining,
                    onRetrySave = viewModel::retrySave,
                )
            }
            composable(Destination.STATS.route) {
                StatsScreen(
                    uiState = uiState,
                    onRetrySave = viewModel::retrySave,
                )
            }
            composable(Destination.SETTINGS.route) {
                SettingsScreen(
                    uiState = uiState,
                    onHapticsEnabledChange = viewModel::setHapticsEnabled,
                    onSoundEnabledChange = viewModel::setSoundEnabled,
                    onReminderEnabledChange = viewModel::setReminderEnabled,
                    onReminderTimeChange = viewModel::setReminderTime,
                    onCheckForUpdate = viewModel::checkForUpdate,
                    onShowUpdatePrompt = viewModel::showUpdatePrompt,
                )
            }
        }
    }

    // Never let an update dialog steal window focus during an active session;
    // focus loss intentionally cancels training.
    if (!uiState.training.phase.isActive) {
        UpdatePrompt(
            update = uiState.update,
            appVersionName = uiState.appVersionName,
            onDownload = viewModel::downloadUpdate,
            onDismiss = viewModel::dismissUpdatePrompt,
        )
    }
}
