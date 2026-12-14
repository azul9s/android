package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AgentScriptProvider
import com.example.model.AgentProtocol
import com.example.model.DisplayTheme
import com.example.model.PcProfile
import com.example.model.TemperatureUnit
import com.example.ui.PcMonitorUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectionsScreen(
    uiState: PcMonitorUiState,
    onSaveAndConnect: (String?, String, String, String, String, AgentProtocol) -> String?,
    onTestConnection: (String, String, String, AgentProtocol) -> Unit,
    onSelectProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onUnitChange: (TemperatureUnit) -> Unit,
    onThemeChange: (DisplayTheme) -> Unit,
    onShowMessage: (String) -> Unit,
    onConnectedNavigateHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeProfile = uiState.preferences.activeProfile
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var nameInput by rememberSaveable { mutableStateOf(activeProfile?.name ?: "Masaüstü PC") }
    var hostInput by rememberSaveable { mutableStateOf(activeProfile?.host ?: "") }
    var portInput by rememberSaveable { mutableStateOf((activeProfile?.port ?: 8085).toString()) }
    var pathInput by rememberSaveable { mutableStateOf(activeProfile?.path ?: "/data.json") }
    var selectedProtocol by rememberSaveable { mutableStateOf(activeProfile?.protocol ?: AgentProtocol.AUTO) }
    var formError by remember { mutableStateOf<String?>(null) }
    var guideExpanded by rememberSaveable { mutableStateOf(false) }

    val clipboardManager = LocalClipboardManager.current
    val copiedToast = stringResource(R.string.script_copied)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.connections_title),
                style = MaterialTheme.typography.headlineMedium,
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (editingId != null) "Bilgisayarı Düzenle" else stringResource(R.string.add_profile_title),
                        style = MaterialTheme.typography.titleLarge,
                    )

                    Text(
                        text = "Veri Kaynağı / Ajan Türü",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AgentProtocol.entries.forEach { protocol ->
                            FilterChip(
                                selected = selectedProtocol == protocol,
                                onClick = {
                                    selectedProtocol = protocol
                                    portInput = protocol.defaultPort.toString()
                                    pathInput = protocol.defaultPath
                                },
                                label = { Text(protocol.displayName) },
                                modifier = Modifier.testTag("protocol_chip_${protocol.name.lowercase()}"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Bilgisayar Adı (ör. Oyun PC)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pc_name_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = {
                                hostInput = it
                                formError = null
                            },
                            label = { Text("Yerel IP / Host") },
                            placeholder = { Text("192.168.1.45") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(2f)
                                .testTag("pc_host_input"),
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = {
                                portInput = it.filter { ch -> ch.isDigit() }
                                formError = null
                            },
                            label = { Text("Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pc_port_input"),
                        )
                    }

                    OutlinedTextField(
                        value = pathInput,
                        onValueChange = { pathInput = it },
                        label = { Text("Uç Nokta Yolu (Endpoint)") },
                        placeholder = { Text("/data.json") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pc_path_input"),
                    )

                    if (formError != null) {
                        Text(
                            text = formError!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    uiState.testConnectionResult?.let { resultMsg ->
                        Surface(
                            color = if (resultMsg.startsWith("Bağlantı başarılı")) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = resultMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (resultMsg.startsWith("Bağlantı başarılı")) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                onTestConnection(hostInput, portInput, pathInput, selectedProtocol)
                            },
                            enabled = !uiState.isTestingConnection,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("test_connection_button"),
                        ) {
                            if (uiState.isTestingConnection) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_network_check),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test Et")
                        }

                        Button(
                            onClick = {
                                val err = onSaveAndConnect(
                                    editingId,
                                    nameInput,
                                    hostInput,
                                    portInput,
                                    pathInput,
                                    selectedProtocol,
                                )
                                if (err != null) {
                                    formError = err
                                } else {
                                    editingId = null
                                    onConnectedNavigateHome()
                                }
                            },
                            modifier = Modifier
                                .weight(1.2f)
                                .minimumInteractiveComponentSize()
                                .testTag("save_connect_button"),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_save),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kaydet & Bağlan")
                        }
                    }
                }
            }
        }

        if (uiState.preferences.profiles.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.saved_profiles_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(uiState.preferences.profiles, key = { it.id }) { profile ->
                val isSelected = profile.id == uiState.preferences.activeProfile?.id
                SavedProfileCard(
                    profile = profile,
                    isSelected = isSelected,
                    onSelect = {
                        onSelectProfile(profile.id)
                        onConnectedNavigateHome()
                    },
                    onEdit = {
                        editingId = profile.id
                        nameInput = profile.name
                        hostInput = profile.host
                        portInput = profile.port.toString()
                        pathInput = profile.path
                        selectedProtocol = profile.protocol
                    },
                    onDelete = { onDeleteProfile(profile.id) },
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.preferences_title),
                        style = MaterialTheme.typography.titleLarge,
                    )

                    Text(
                        text = "Yenileme Sıklığı",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 5, 10).forEach { sec ->
                            FilterChip(
                                selected = uiState.preferences.pollingIntervalSeconds == sec,
                                onClick = { onIntervalChange(sec) },
                                label = { Text("$sec sn") },
                                modifier = Modifier.testTag("interval_chip_$sec"),
                            )
                        }
                    }

                    Text(
                        text = "Sıcaklık Birimi",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TemperatureUnit.entries.forEach { unitOption ->
                            FilterChip(
                                selected = uiState.preferences.temperatureUnit == unitOption,
                                onClick = { onUnitChange(unitOption) },
                                label = {
                                    Text(if (unitOption == TemperatureUnit.CELSIUS) "Santigrat (°C)" else "Fahrenhayt (°F)")
                                },
                                modifier = Modifier.testTag("unit_chip_${unitOption.name.lowercase()}"),
                            )
                        }
                    }

                    Text(
                        text = "Görünüm Teması",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DisplayTheme.entries.forEach { themeOption ->
                            FilterChip(
                                selected = uiState.preferences.displayTheme == themeOption,
                                onClick = { onThemeChange(themeOption) },
                                label = { Text(themeOption.displayName) },
                                modifier = Modifier.testTag("theme_chip_${themeOption.name.lowercase()}"),
                            )
                        }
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
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { guideExpanded = !guideExpanded }
                            .padding(20.dp)
                            .testTag("toggle_guide_row"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_terminal),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.agent_guide_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Icon(
                            painter = painterResource(
                                id = if (guideExpanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more,
                            ),
                            contentDescription = "Rehberi aç veya kapat",
                        )
                    }

                    AnimatedVisibility(visible = guideExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "1. Seçenek (Windows): Bilgisayarınızda LibreHardwareMonitor açın -> Options -> Remote Web Server -> Run seçeneğini etkinleştirin (Port 8085).",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "2. Seçenek (Windows / Linux / macOS): Aşağıdaki hafif Python ajanını bilgisayarınızda çalıştırın:",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = AgentScriptProvider.pythonAgentScript,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp),
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(AgentScriptProvider.pythonAgentScript))
                                    onShowMessage(copiedToast)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("copy_script_button"),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_content_copy),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.copy_script))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedProfileCard(
    profile: PcProfile,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("profile_card_${profile.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_computer),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = profile.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${profile.buildUrl()} • ${profile.protocol.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Profili düzenle",
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Profili sil",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
