package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ConnectionUiState
import com.example.model.PcTelemetrySnapshot
import com.example.model.TemperatureUnit
import com.example.ui.PcMonitorUiState
import com.example.ui.components.CpuThermalArcGauge
import com.example.ui.components.RamSegmentedBar
import com.example.ui.components.TelemetryTrendChart
import com.example.ui.components.thermalColorFor
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.OrbitronFontFamily

@Composable
fun LiveMonitorScreen(
    uiState: PcMonitorUiState,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onTogglePause: () -> Unit,
    onRefreshNow: () -> Unit,
    onNavigateToConnections: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeProfile = uiState.preferences.activeProfile
    val unit = uiState.preferences.temperatureUnit
    val thresholdC = uiState.preferences.alertThresholdCelsius
    val snapshot = (uiState.connectionState as? ConnectionUiState.Connected)?.snapshot

    if (isFullscreen) {
        FullscreenCockpitLayout(
            uiState = uiState,
            snapshot = snapshot,
            unit = unit,
            thresholdC = thresholdC,
            onExitFullscreen = onToggleFullscreen,
            onTogglePause = onTogglePause,
            onRefreshNow = onRefreshNow,
            onNavigateToConnections = onNavigateToConnections,
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ConnectionStatusHeader(
                profileName = activeProfile?.name,
                hostAddress = activeProfile?.let { "${it.host}:${it.port}" },
                connectionState = uiState.connectionState,
                isPaused = uiState.isPollingPaused,
                onTogglePause = onTogglePause,
                onRefreshNow = onRefreshNow,
                onToggleFullscreen = onToggleFullscreen,
            )
        }

        if (uiState.connectionState is ConnectionUiState.Disconnected) {
            item {
                CompactSetupNoticeBanner(
                    title = stringResource(R.string.empty_title),
                    subtitle = stringResource(R.string.empty_subtitle),
                    primaryLabel = stringResource(R.string.action_go_setup),
                    onPrimaryClick = onNavigateToConnections,
                    isError = false,
                )
            }
        } else if (uiState.connectionState is ConnectionUiState.Error) {
            item {
                val err = uiState.connectionState
                CompactSetupNoticeBanner(
                    title = if (err.isNetworkOffline) {
                        stringResource(R.string.status_offline_network)
                    } else {
                        stringResource(R.string.status_error)
                    },
                    subtitle = err.message,
                    primaryLabel = stringResource(R.string.action_retry),
                    onPrimaryClick = onRefreshNow,
                    secondaryLabel = stringResource(R.string.action_go_setup),
                    onSecondaryClick = onNavigateToConnections,
                    isError = true,
                )
            }
        } else if (uiState.connectionState is ConnectionUiState.Connecting) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "${stringResource(R.string.status_connecting)} ${activeProfile?.buildUrl().orEmpty()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        val overThreshold = snapshot?.cpuTempCelsius != null && snapshot.cpuTempCelsius >= thresholdC
        if (overThreshold) {
            item {
                HighTempAlertBanner(
                    thresholdDisplay = unit.format(thresholdC.toFloat()).toInt(),
                    unitSymbol = unit.symbol,
                )
            }
        }

        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 640.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CpuTelemetryCard(
                            snapshot = snapshot,
                            unit = unit,
                            thresholdC = thresholdC,
                            minSessionC = uiState.sessionStats.minTempC,
                            maxSessionC = uiState.sessionStats.maxTempC,
                            modifier = Modifier.weight(1f),
                        )
                        RamTelemetryCard(
                            snapshot = snapshot,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        CpuTelemetryCard(
                            snapshot = snapshot,
                            unit = unit,
                            thresholdC = thresholdC,
                            minSessionC = uiState.sessionStats.minTempC,
                            maxSessionC = uiState.sessionStats.maxTempC,
                        )
                        RamTelemetryCard(snapshot = snapshot)
                    }
                }
            }
        }

        if (uiState.history.isNotEmpty()) {
            item {
                LiveTrendCard(
                    uiState = uiState,
                    unit = unit,
                    thresholdC = thresholdC,
                )
            }
        }

        if (snapshot != null && (snapshot.coreTemps.isNotEmpty() || snapshot.gpuTempCelsius != null)) {
            item {
                CoreAndExtraSensorsCard(
                    snapshot = snapshot,
                    unit = unit,
                    thresholdC = thresholdC,
                )
            }
        }
    }
}

@Composable
private fun FullscreenCockpitLayout(
    uiState: PcMonitorUiState,
    snapshot: PcTelemetrySnapshot?,
    unit: TemperatureUnit,
    thresholdC: Int,
    onExitFullscreen: () -> Unit,
    onTogglePause: () -> Unit,
    onRefreshNow: () -> Unit,
    onNavigateToConnections: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTelemetryColors.current
    val activeProfile = uiState.preferences.activeProfile

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .padding(16.dp),
    ) {
        val isLandscapeOrWide = maxWidth > maxHeight

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Minimal HUD Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    val dotColor = when {
                        uiState.isPollingPaused -> semantic.warm
                        snapshot != null -> semantic.cool
                        uiState.connectionState is ConnectionUiState.Error -> semantic.critical
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = snapshot?.hostname ?: activeProfile?.name ?: "PC MONİTÖR",
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = semantic.digitPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = snapshot?.let { "${it.cpuName} • ${it.latencyMs} ms" }
                                ?: activeProfile?.let { "${it.host}:${it.port}" }
                                ?: "Bağlantı bekleniyor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (activeProfile != null) {
                        FilledTonalIconButton(
                            onClick = onTogglePause,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("fullscreen_pause_button"),
                        ) {
                            if (uiState.isPollingPaused) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.action_resume),
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_pause),
                                    contentDescription = stringResource(R.string.action_pause),
                                )
                            }
                        }
                        FilledTonalIconButton(
                            onClick = onRefreshNow,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("fullscreen_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.action_refresh),
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                onExitFullscreen()
                                onNavigateToConnections()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("fullscreen_connect_button"),
                        ) {
                            Text("Bağlan", color = Color.White)
                        }
                    }

                    FilledTonalIconButton(
                        onClick = onExitFullscreen,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("exit_fullscreen_button"),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_fullscreen_exit),
                            contentDescription = stringResource(R.string.action_exit_fullscreen),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Full-screen Gauges & White Digital Counters
            if (isLandscapeOrWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FullscreenCpuPanel(
                        snapshot = snapshot,
                        unit = unit,
                        thresholdC = thresholdC,
                        minSessionC = uiState.sessionStats.minTempC,
                        maxSessionC = uiState.sessionStats.maxTempC,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    FullscreenRamPanel(
                        snapshot = snapshot,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    FullscreenCpuPanel(
                        snapshot = snapshot,
                        unit = unit,
                        thresholdC = thresholdC,
                        minSessionC = uiState.sessionStats.minTempC,
                        maxSessionC = uiState.sessionStats.maxTempC,
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxWidth(),
                    )
                    FullscreenRamPanel(
                        snapshot = snapshot,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenCpuPanel(
    snapshot: PcTelemetrySnapshot?,
    unit: TemperatureUnit,
    thresholdC: Int,
    minSessionC: Float?,
    maxSessionC: Float?,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTelemetryColors.current
    Card(
        modifier = modifier.testTag("fullscreen_cpu_panel"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_thermostat),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "İŞLEMCİ SICAKLIĞI",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = snapshot?.cpuUsagePercent?.let { "CPU %${String.format("%.0f", it)}" } ?: "CPU --%",
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = semantic.digitPrimary,
                )
            }

            CpuThermalArcGauge(
                tempCelsius = snapshot?.cpuTempCelsius,
                thresholdCelsius = thresholdC,
                unit = unit,
                gaugeSize = 256.dp,
                digitFontSize = 48.sp,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricMiniPill(
                    label = "MİN",
                    value = minSessionC?.let { "${String.format("%.1f", unit.format(it))}°${unit.symbol}" } ?: "--.-",
                    modifier = Modifier.weight(1f),
                )
                MetricMiniPill(
                    label = "MAKS",
                    value = maxSessionC?.let { "${String.format("%.1f", unit.format(it))}°${unit.symbol}" } ?: "--.-",
                    modifier = Modifier.weight(1f),
                )
                MetricMiniPill(
                    label = "SAAT",
                    value = snapshot?.cpuClockMhz?.let { "${String.format("%.0f", it)} MHz" } ?: "---",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FullscreenRamPanel(
    snapshot: PcTelemetrySnapshot?,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTelemetryColors.current
    Card(
        modifier = modifier.testTag("fullscreen_ram_panel"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_memory),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "RAM MİKTARI",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = if (snapshot != null) "${String.format("%.1f", snapshot.ramUsagePercent)}%" else "--%",
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = semantic.digitPrimary,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (snapshot != null) String.format("%.2f", snapshot.ramUsedGb) else "--.--",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 48.sp,
                        letterSpacing = 1.sp,
                        color = semantic.digitPrimary,
                    )
                    Text(
                        text = if (snapshot != null) " / ${String.format("%.1f", snapshot.ramTotalGb)} GB" else " / -- GB",
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 20.sp,
                        color = semantic.digitPrimary.copy(alpha = 0.72f),
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                RamSegmentedBar(usagePercent = snapshot?.ramUsagePercent ?: 0f)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricMiniPill(
                    label = "KULLANILAN",
                    value = if (snapshot != null) String.format("%.2f GB", snapshot.ramUsedGb) else "--.-- GB",
                    modifier = Modifier.weight(1f),
                )
                MetricMiniPill(
                    label = "BOŞTA",
                    value = if (snapshot != null) String.format("%.2f GB", snapshot.ramAvailableGb) else "--.-- GB",
                    modifier = Modifier.weight(1f),
                )
                MetricMiniPill(
                    label = "TOPLAM",
                    value = if (snapshot != null) String.format("%.1f GB", snapshot.ramTotalGb) else "--.- GB",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusHeader(
    profileName: String?,
    hostAddress: String?,
    connectionState: ConnectionUiState,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    onRefreshNow: () -> Unit,
    onToggleFullscreen: () -> Unit,
) {
    val semantic = LocalTelemetryColors.current
    val (dotColor, statusText) = when {
        isPaused && profileName != null -> semantic.warm to stringResource(R.string.status_paused)
        connectionState is ConnectionUiState.Connected ->
            semantic.cool to "${stringResource(R.string.status_connected)} • ${connectionState.snapshot.latencyMs} ms"
        connectionState is ConnectionUiState.Connecting ->
            MaterialTheme.colorScheme.primary to stringResource(R.string.status_connecting)
        connectionState is ConnectionUiState.Error ->
            semantic.critical to stringResource(R.string.status_error)
        else -> MaterialTheme.colorScheme.onSurfaceVariant to stringResource(R.string.status_disconnected)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_computer),
                            contentDescription = "Bilgisayar durumu",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = (connectionState as? ConnectionUiState.Connected)?.snapshot?.hostname
                            ?: profileName
                            ?: "PC Monitör",
                        style = MaterialTheme.typography.titleMedium,
                        color = semantic.digitPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hostAddress != null) "$statusText • $hostAddress" else statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (profileName != null) {
                    FilledTonalIconButton(
                        onClick = onTogglePause,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_pause_button"),
                    ) {
                        if (isPaused) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.action_resume),
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_pause),
                                contentDescription = stringResource(R.string.action_pause),
                            )
                        }
                    }
                    FilledTonalIconButton(
                        onClick = onRefreshNow,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_now_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                        )
                    }
                }
                FilledTonalIconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("enter_fullscreen_button"),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_fullscreen),
                        contentDescription = stringResource(R.string.action_fullscreen),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactSetupNoticeBanner(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    isError: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isError) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isError) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_settings_ethernet),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPrimaryClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("empty_primary_action"),
                ) {
                    Text(primaryLabel)
                }
                if (secondaryLabel != null && onSecondaryClick != null) {
                    OutlinedButton(
                        onClick = onSecondaryClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("empty_secondary_action"),
                    ) {
                        Text(secondaryLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun HighTempAlertBanner(thresholdDisplay: Int, unitSymbol: String) {
    val critical = LocalTelemetryColors.current.critical
    Surface(
        color = critical.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, critical.copy(alpha = 0.6f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = "Yüksek sıcaklık uyarısı",
                tint = critical,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.alert_high_temp, thresholdDisplay, unitSymbol),
                style = MaterialTheme.typography.labelLarge,
                color = critical,
            )
        }
    }
}

@Composable
private fun CpuTelemetryCard(
    snapshot: PcTelemetrySnapshot?,
    unit: TemperatureUnit,
    thresholdC: Int,
    minSessionC: Float?,
    maxSessionC: Float?,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cpu_telemetry_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_thermostat),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.cpu_temp_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = snapshot?.protocolDetected ?: "Hazır",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = snapshot?.cpuName ?: "İşlemci sensörü bekleniyor",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Start),
            )

            Spacer(modifier = Modifier.height(14.dp))

            CpuThermalArcGauge(
                tempCelsius = snapshot?.cpuTempCelsius,
                thresholdCelsius = thresholdC,
                unit = unit,
                gaugeSize = 232.dp,
                digitFontSize = 42.sp,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricMiniPill(
                    label = "CPU Yükü",
                    value = snapshot?.cpuUsagePercent?.let { "${String.format("%.0f", it)}%" } ?: "--%",
                    modifier = Modifier.weight(1f),
                )
                MetricMiniPill(
                    label = "Min",
                    value = minSessionC?.let { "${String.format("%.1f", unit.format(it))}°${unit.symbol}" } ?: "--.-",
                    modifier = Modifier.weight(1f),
                )
                MetricMiniPill(
                    label = "Maks",
                    value = maxSessionC?.let { "${String.format("%.1f", unit.format(it))}°${unit.symbol}" } ?: "--.-",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RamTelemetryCard(
    snapshot: PcTelemetrySnapshot?,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTelemetryColors.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ram_telemetry_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_memory),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ram_usage_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                }
                Text(
                    text = if (snapshot != null) "${String.format("%.1f", snapshot.ramUsagePercent)}%" else "--.-%",
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = semantic.digitPrimary,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (snapshot != null) String.format("%.2f", snapshot.ramUsedGb) else "--.--",
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 38.sp,
                    color = semantic.digitPrimary,
                )
                Text(
                    text = if (snapshot != null) "GB / ${String.format("%.1f", snapshot.ramTotalGb)} GB" else "GB / --.- GB",
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = semantic.digitPrimary.copy(alpha = 0.72f),
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            RamSegmentedBar(usagePercent = snapshot?.ramUsagePercent ?: 0f)

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricMiniPill(
                    label = "Kullanılan",
                    value = if (snapshot != null) String.format("%.2f GB", snapshot.ramUsedGb) else "--.-- GB",
                    modifier = Modifier.weight(1f),
                )
                MetricMiniPill(
                    label = "Boşta",
                    value = if (snapshot != null) String.format("%.2f GB", snapshot.ramAvailableGb) else "--.-- GB",
                    modifier = Modifier.weight(1f),
                )
                MetricMiniPill(
                    label = "Toplam",
                    value = if (snapshot != null) String.format("%.1f GB", snapshot.ramTotalGb) else "--.- GB",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LiveTrendCard(
    uiState: PcMonitorUiState,
    unit: TemperatureUnit,
    thresholdC: Int,
) {
    val semantic = LocalTelemetryColors.current
    val recent = uiState.history.takeLast(30)
    val tempSeries = recent.mapNotNull { it.cpuTempCelsius?.let { c -> unit.format(c) } }
    val ramSeries = recent.map { it.ramUsagePercent }
    val minTempBound = unit.format(20f)
    val maxTempBound = unit.format(105f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_speed),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.live_trend_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
            }

            if (tempSeries.isNotEmpty()) {
                val latestCelsius = recent.lastOrNull { it.cpuTempCelsius != null }?.cpuTempCelsius
                TelemetryTrendChart(
                    title = "CPU Sıcaklık Akışı",
                    values = tempSeries,
                    minBound = minTempBound,
                    maxBound = maxTempBound,
                    unitSuffix = "°${unit.symbol}",
                    lineColor = thermalColorFor(latestCelsius, thresholdC),
                )
            }

            TelemetryTrendChart(
                title = "RAM Doluluk Akışı",
                values = ramSeries,
                minBound = 0f,
                maxBound = 100f,
                unitSuffix = "%",
                lineColor = semantic.ramAccent,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoreAndExtraSensorsCard(
    snapshot: PcTelemetrySnapshot,
    unit: TemperatureUnit,
    thresholdC: Int,
) {
    val semantic = LocalTelemetryColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.core_sensors_title),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                snapshot.gpuTempCelsius?.let { gpuTemp ->
                    val gpuColor = thermalColorFor(gpuTemp, thresholdC)
                    Surface(
                        color = gpuColor.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, gpuColor.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = "${snapshot.gpuName ?: "GPU"}: ${String.format("%.1f", unit.format(gpuTemp))}°${unit.symbol}",
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = semantic.digitPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                snapshot.cpuClockMhz?.let { clock ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = "Saat: ${String.format("%.0f", clock)} MHz",
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = semantic.digitPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                snapshot.coreTemps.forEach { core ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = "${core.label}: ${String.format("%.0f", unit.format(core.celsius))}°${unit.symbol}",
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = semantic.digitPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalTelemetryColors.current
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                fontFamily = OrbitronFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = semantic.digitPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
