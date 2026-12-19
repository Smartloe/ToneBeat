package com.tonebeat.app

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
private fun DestinationIcon(
    destination: Destination,
    selected: Boolean,
) {
    val color = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    Canvas(modifier = Modifier.size(26.dp)) {
        val stroke = 2.2.dp.toPx()
        when (destination) {
            Destination.TRAINING -> {
                drawCircle(
                    color = color,
                    radius = size.minDimension * 0.36f,
                    style = Stroke(width = stroke),
                )
                drawCircle(
                    color = color,
                    radius = size.minDimension * 0.09f,
                )
            }

            Destination.STATS -> {
                val barWidth = size.width * 0.16f
                val gap = size.width * 0.12f
                val startX = size.width * 0.14f
                val heights = listOf(0.32f, 0.56f, 0.44f)
                heights.forEachIndexed { index, fraction ->
                    val height = size.height * fraction
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(
                            x = startX + index * (barWidth + gap),
                            y = size.height * 0.86f - height,
                        ),
                        size = Size(barWidth, height),
                        cornerRadius = CornerRadius(barWidth / 2f),
                    )
                }
            }

            Destination.SETTINGS -> {
                val rows = listOf(0.28f to 0.34f, 0.5f to 0.68f, 0.72f to 0.46f)
                rows.forEach { (yFraction, knobFraction) ->
                    val y = size.height * yFraction
                    drawLine(
                        color = color,
                        start = Offset(size.width * 0.14f, y),
                        end = Offset(size.width * 0.86f, y),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = color,
                        radius = size.minDimension * 0.10f,
                        center = Offset(size.width * knobFraction, y),
                    )
                }
            }
        }
    }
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
        containerColor = Color.Transparent,
        bottomBar = {
            if (!active) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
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
                                DestinationIcon(
                                    destination = destination,
                                    selected = selected,
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(destination.labelRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Medium
                                    },
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        val colors = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colors.primaryContainer.copy(alpha = 0.55f),
                            colors.background,
                            colors.tertiaryContainer.copy(alpha = 0.45f),
                        ),
                    ),
                ),
        ) {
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
