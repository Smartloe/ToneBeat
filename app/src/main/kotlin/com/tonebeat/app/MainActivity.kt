package com.tonebeat.app

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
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

private enum class Destination(
    val route: String,
    val labelRes: Int,
    val iconRes: Int,
) {
    TRAINING("training", R.string.nav_training, R.drawable.ic_nav_training),
    STATS("stats", R.string.nav_stats, R.drawable.ic_nav_stats),
    SETTINGS("settings", R.string.nav_settings, R.drawable.ic_nav_settings),
}

@Composable
private fun DestinationIcon(
    destination: Destination,
    selected: Boolean,
) {
    Icon(
        painter = painterResource(destination.iconRes),
        contentDescription = null,
        tint = if (selected) {
            MaterialTheme.colorScheme.onBackground
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
        },
        modifier = Modifier.size(24.dp),
    )
}

@Composable
fun ToneBeatApp(viewModel: ToneBeatViewModel) {
    val uiState: ToneBeatUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val clock = remember { MonotonicClock { SystemClock.elapsedRealtime() } }
    val immersive = uiState.training.phase.isActive || uiState.countdown > 0

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!immersive) {
                val hairline = MaterialTheme.colorScheme.outlineVariant
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    modifier = Modifier.drawBehind {
                        drawLine(
                            color = hairline,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1.dp.toPx(),
                        )
                    },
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
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = Color.Transparent,
                                selectedIconColor = MaterialTheme.colorScheme.onBackground,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Destination.TRAINING.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Destination.TRAINING.route) {
                TrainingScreen(
                    uiState = uiState,
                    clock = clock,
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
    if (!uiState.training.phase.isActive && uiState.countdown == 0) {
        UpdatePrompt(
            update = uiState.update,
            appVersionName = uiState.appVersionName,
            onDownload = viewModel::downloadUpdate,
            onDismiss = viewModel::dismissUpdatePrompt,
        )
    }
}
