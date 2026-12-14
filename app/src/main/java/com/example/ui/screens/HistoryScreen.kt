package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.PcMonitorUiState
import com.example.ui.components.TelemetryTrendChart
import com.example.ui.components.thermalColorFor
import com.example.ui.theme.LocalTelemetryColors
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    uiState: PcMonitorUiState,
    onThresholdChange: (Int) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = uiState.preferences.temperatureUnit
    val thresholdC = uiState.preferences.alertThresholdCelsius
    val stats = uiState.sessionStats
    val semantic = LocalTelemetryColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (uiState.history.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearHistory,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_history_button"),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete_sweep),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.history_clear))
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_notifications_active),
                                contentDescription = null,
                                tint = semantic.warm,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.alert_threshold_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Surface(
                            color = semantic.warm.copy(alpha = 0.16f),
                            shape = MaterialTheme.shapes.small,
                        ) {
                            val displayThreshold = unit.format(thresholdC.toFloat()).roundToInt()
                            Text(
                                text = "$displayThreshold°${unit.symbol}",
                                style = MaterialTheme.typography.labelLarge,
                                color = semantic.warm,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Slider(
                        value = thresholdC.toFloat(),
                        onValueChange = { onThresholdChange(it.roundToInt()) },
                        valueRange = 60f..100f,
                        steps = 7,
                        modifier = Modifier.testTag("threshold_slider"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${unit.format(60f).roundToInt()}°${unit.symbol}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${unit.format(100f).roundToInt()}°${unit.symbol}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (uiState.history.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_timeline),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.history_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.history_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatSummaryTile(
                            label = "Ortalama Sıcaklık",
                            value = stats.avgTempC?.let {
                                "${String.format("%.1f", unit.format(it))}°${unit.symbol}"
                            } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                        StatSummaryTile(
                            label = "Zirve Sıcaklık",
                            value = stats.maxTempC?.let {
                                "${String.format("%.1f", unit.format(it))}°${unit.symbol}"
                            } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatSummaryTile(
                            label = "Ortalama RAM",
                            value = stats.avgRamPercent?.let {
                                "${String.format("%.1f", it)}%"
                            } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                        StatSummaryTile(
                            label = "Zirve RAM Kullanımı",
                            value = stats.peakRamGb?.let {
                                String.format("%.2f GB", it)
                            } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            val tempSeries = uiState.history.mapNotNull { it.cpuTempCelsius?.let { c -> unit.format(c) } }
            if (tempSeries.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            TelemetryTrendChart(
                                title = "Oturum CPU Sıcaklığı",
                                values = tempSeries,
                                minBound = unit.format(20f),
                                maxBound = unit.format(105f),
                                unitSuffix = "°${unit.symbol}",
                                lineColor = thermalColorFor(stats.maxTempC, thresholdC),
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        TelemetryTrendChart(
                            title = "Oturum RAM Kullanımı (%)",
                            values = uiState.history.map { it.ramUsagePercent },
                            minBound = 0f,
                            maxBound = 100f,
                            unitSuffix = "%",
                            lineColor = semantic.ramAccent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatSummaryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
