package com.tonebeat.feature.training.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tonebeat.feature.training.R
import com.tonebeat.feature.training.ToneBeatUiState
import com.tonebeat.data.schema.DaySummary
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun StatsScreen(
    uiState: ToneBeatUiState,
    onRetrySave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stats = uiState.stats
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 28.dp),
    ) {
        Text(
            text = stringResource(R.string.stats_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (uiState.saveFailed || uiState.hasPendingSave) {
            Spacer(Modifier.height(14.dp))
            SaveStatusBanner(uiState = uiState, onRetrySave = onRetrySave)
        }
        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatCard(
                label = stringResource(R.string.stats_today_label),
                value = stats.todaySessions,
                unit = stringResource(R.string.unit_sessions),
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.stats_streak_label),
                value = stats.currentStreak,
                unit = stringResource(R.string.unit_days),
                modifier = Modifier.weight(1f),
                highlight = true,
            )
            StatCard(
                label = stringResource(R.string.stats_reps_label),
                value = stats.todayReps,
                unit = stringResource(R.string.unit_reps),
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(18.dp))
        if (stats.totalSessions == 0) {
            val emptyShape = RoundedCornerShape(28.dp)
            Surface(
                shape = emptyShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .softShadow(emptyShape, 4.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.stats_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.stats_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            WeekChartCard(stats.lastSevenDays)
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: Int,
    unit: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val brush = if (highlight) {
        Brush.linearGradient(listOf(colors.primary, colors.tertiary))
    } else {
        Brush.linearGradient(listOf(colors.surface, colors.primaryContainer.copy(alpha = 0.5f)))
    }
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .softShadow(shape, 3.dp)
            .clip(shape)
            .background(brush),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (highlight) {
                    colors.onPrimary.copy(alpha = 0.85f)
                } else {
                    colors.onSurfaceVariant
                },
                maxLines = 1,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (highlight) colors.onPrimary else colors.onSurface,
                )
                Spacer(Modifier.height(0.dp))
                Text(
                    text = " $unit",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (highlight) {
                        colors.onPrimary.copy(alpha = 0.85f)
                    } else {
                        colors.onSurfaceVariant
                    },
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun WeekChartCard(days: List<DaySummary>) {
    val maxSessions = days.maxOfOrNull { it.sessions }?.coerceAtLeast(1) ?: 1
    val shape = RoundedCornerShape(28.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .softShadow(shape, 4.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Text(
                text = stringResource(R.string.stats_week_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(158.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                days.forEachIndexed { index, day ->
                    val isToday = index == days.lastIndex
                    val barHeight: Dp = if (day.sessions == 0) {
                        6.dp
                    } else {
                        14.dp + (82.dp * (day.sessions.toFloat() / maxSessions.toFloat()))
                    }
                    val parsedDate = runCatching { LocalDate.parse(day.date) }.getOrNull()
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(
                            text = if (day.sessions > 0) day.sessions.toString() else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isToday) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.54f)
                                .height(barHeight)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 10.dp,
                                        topEnd = 10.dp,
                                        bottomStart = 4.dp,
                                        bottomEnd = 4.dp,
                                    ),
                                )
                                .background(
                                    if (isToday) {
                                        Brush.verticalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.secondary,
                                                MaterialTheme.colorScheme.primary,
                                            ),
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
                                            ),
                                        )
                                    },
                                ),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = parsedDate?.let { weekdayLabel(it.dayOfWeek) } ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = parsedDate?.dayOfMonth?.toString() ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun weekdayLabel(dayOfWeek: DayOfWeek): String = stringResource(
    when (dayOfWeek) {
        DayOfWeek.MONDAY -> R.string.weekday_mon
        DayOfWeek.TUESDAY -> R.string.weekday_tue
        DayOfWeek.WEDNESDAY -> R.string.weekday_wed
        DayOfWeek.THURSDAY -> R.string.weekday_thu
        DayOfWeek.FRIDAY -> R.string.weekday_fri
        DayOfWeek.SATURDAY -> R.string.weekday_sat
        DayOfWeek.SUNDAY -> R.string.weekday_sun
    },
)
