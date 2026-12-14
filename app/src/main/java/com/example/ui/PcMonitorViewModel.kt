package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.NetworkMonitor
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPreferencesState
import com.example.data.remote.PcTelemetryClient
import com.example.model.AgentProtocol
import com.example.model.ConnectionUiState
import com.example.model.DisplayTheme
import com.example.model.PcProfile
import com.example.model.TelemetrySample
import com.example.model.TemperatureUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SessionStats(
    val minTempC: Float? = null,
    val maxTempC: Float? = null,
    val avgTempC: Float? = null,
    val avgRamPercent: Float? = null,
    val peakRamGb: Float? = null,
    val sampleCount: Int = 0,
)

data class PcMonitorUiState(
    val connectionState: ConnectionUiState = ConnectionUiState.Disconnected,
    val preferences: UserPreferencesState = UserPreferencesState(),
    val isPollingPaused: Boolean = false,
    val isNetworkOnline: Boolean = true,
    val history: List<TelemetrySample> = emptyList(),
    val sessionStats: SessionStats = SessionStats(),
    val isTestingConnection: Boolean = false,
    val testConnectionResult: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class PcMonitorViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepo = UserPreferencesRepository(application)
    private val telemetryClient = PcTelemetryClient()
    private val networkMonitor = NetworkMonitor(application)

    private val isPausedFlow = MutableStateFlow(false)
    private val historyFlow = MutableStateFlow<List<TelemetrySample>>(emptyList())
    private val connectionStateFlow = MutableStateFlow<ConnectionUiState>(ConnectionUiState.Disconnected)
    private val manualTriggerFlow = MutableStateFlow(0L)
    private val testStatusFlow = MutableStateFlow<Pair<Boolean, String?>>(false to null)

    private val isOnlineFlow: StateFlow<Boolean> = networkMonitor.isOnline.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = true,
    )

    private val preferencesStateFlow: StateFlow<UserPreferencesState> =
        preferencesRepo.preferencesFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferencesState(),
        )

    val uiState: StateFlow<PcMonitorUiState> = combine(
        connectionStateFlow,
        preferencesStateFlow,
        isPausedFlow,
        isOnlineFlow,
        historyFlow,
        testStatusFlow,
    ) { values ->
        val connState = values[0] as ConnectionUiState
        val prefs = values[1] as UserPreferencesState
        val paused = values[2] as Boolean
        val online = values[3] as Boolean
        @Suppress("UNCHECKED_CAST")
        val history = values[4] as List<TelemetrySample>
        @Suppress("UNCHECKED_CAST")
        val testStatus = values[5] as Pair<Boolean, String?>

        PcMonitorUiState(
            connectionState = connState,
            preferences = prefs,
            isPollingPaused = paused,
            isNetworkOnline = online,
            history = history,
            sessionStats = computeSessionStats(history),
            isTestingConnection = testStatus.first,
            testConnectionResult = testStatus.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PcMonitorUiState(),
    )

    init {
        startPollingLoop()
    }

    private fun startPollingLoop() {
        viewModelScope.launch {
            combine(
                preferencesStateFlow,
                isPausedFlow,
                isOnlineFlow,
                manualTriggerFlow,
            ) { prefs, paused, online, _ ->
                PollingConfig(prefs.activeProfile, prefs.pollingIntervalSeconds, paused, online)
            }.flatMapLatest { config ->
                flow {
                    val profile = config.profile
                    if (profile == null) {
                        connectionStateFlow.value = ConnectionUiState.Disconnected
                        return@flow
                    }
                    if (!config.online) {
                        connectionStateFlow.value = ConnectionUiState.Error(
                            message = "Cihazın Wi-Fi veya ağ bağlantısı kapalı görünüyor.",
                            isNetworkOffline = true,
                        )
                        return@flow
                    }
                    if (config.paused) {
                        return@flow
                    }

                    if (connectionStateFlow.value !is ConnectionUiState.Connected) {
                        connectionStateFlow.value = ConnectionUiState.Connecting
                    }

                    while (true) {
                        val result = telemetryClient.fetchTelemetry(profile)
                        result.onSuccess { snapshot ->
                            connectionStateFlow.value = ConnectionUiState.Connected(snapshot)
                            appendSample(
                                TelemetrySample(
                                    timestampMillis = snapshot.timestampMillis,
                                    cpuTempCelsius = snapshot.cpuTempCelsius,
                                    ramUsagePercent = snapshot.ramUsagePercent,
                                    ramUsedGb = snapshot.ramUsedGb,
                                    diskReadMbps = snapshot.diskReadMbps,
                                    diskWriteMbps = snapshot.diskWriteMbps,
                                )
                            )
                        }.onFailure { err ->
                            connectionStateFlow.value = ConnectionUiState.Error(
                                message = err.message ?: "Bilgisayardan veri alınamadı.",
                                isNetworkOffline = false,
                            )
                        }
                        emit(Unit)
                        delay(config.intervalSeconds * 1000L)
                    }
                }
            }.collect {}
        }
    }

    private fun appendSample(sample: TelemetrySample) {
        historyFlow.update { current ->
            (current + sample).takeLast(120)
        }
    }

    fun togglePollingPaused() {
        isPausedFlow.update { !it }
    }

    fun refreshNow() {
        isPausedFlow.value = false
        manualTriggerFlow.update { it + 1 }
    }

    fun clearHistory() {
        historyFlow.value = emptyList()
    }

    fun selectProfile(profileId: String) {
        viewModelScope.launch {
            historyFlow.value = emptyList()
            connectionStateFlow.value = ConnectionUiState.Connecting
            isPausedFlow.value = false
            preferencesRepo.setActiveProfile(profileId)
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            preferencesRepo.deleteProfile(profileId)
        }
    }

    fun saveAndConnectProfile(
        editingId: String?,
        name: String,
        host: String,
        portText: String,
        path: String,
        protocol: AgentProtocol,
    ): String? {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            return "Lütfen geçerli bir IP adresi veya ana bilgisayar adı girin."
        }
        val port = portText.trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            return "Port numarası 1 ile 65535 arasında olmalıdır."
        }

        val profile = PcProfile(
            id = editingId ?: java.util.UUID.randomUUID().toString(),
            name = name.trim().ifBlank { cleanHost },
            host = cleanHost,
            port = port,
            path = path.trim().ifBlank { protocol.defaultPath },
            protocol = protocol,
        )

        viewModelScope.launch {
            historyFlow.value = emptyList()
            isPausedFlow.value = false
            connectionStateFlow.value = ConnectionUiState.Connecting
            preferencesRepo.saveProfile(profile, setAsActive = true)
            testStatusFlow.value = false to null
        }
        return null
    }

    fun testConnection(
        host: String,
        portText: String,
        path: String,
        protocol: AgentProtocol,
    ) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            testStatusFlow.value = false to "Hata: IP veya sunucu adresi boş olamaz."
            return
        }
        val port = portText.trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            testStatusFlow.value = false to "Hata: Port 1-65535 aralığında olmalıdır."
            return
        }

        val probeProfile = PcProfile(
            name = cleanHost,
            host = cleanHost,
            port = port,
            path = path.trim().ifBlank { protocol.defaultPath },
            protocol = protocol,
        )

        viewModelScope.launch {
            testStatusFlow.value = true to null
            val result = telemetryClient.fetchTelemetry(probeProfile)
            result.onSuccess { snap ->
                val tempText = snap.cpuTempCelsius?.let { String.format("%.1f°C", it) } ?: "—"
                testStatusFlow.value = false to
                    "Bağlantı başarılı (${snap.latencyMs} ms) • ${snap.protocolDetected} • CPU: $tempText • RAM: ${String.format("%.1f", snap.ramUsedGb)}/${String.format("%.1f", snap.ramTotalGb)} GB"
            }.onFailure { err ->
                testStatusFlow.value = false to "Başarısız: ${err.message}"
            }
        }
    }

    fun clearTestStatus() {
        testStatusFlow.value = false to null
    }

    fun setPollingInterval(seconds: Int) {
        viewModelScope.launch {
            preferencesRepo.setPollingInterval(seconds)
        }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        viewModelScope.launch {
            preferencesRepo.setTemperatureUnit(unit)
        }
    }

    fun setAlertThresholdCelsius(thresholdC: Int) {
        viewModelScope.launch {
            preferencesRepo.setAlertThresholdCelsius(thresholdC)
        }
    }

    fun setDisplayTheme(theme: DisplayTheme) {
        viewModelScope.launch {
            preferencesRepo.setDisplayTheme(theme)
        }
    }

    private fun computeSessionStats(samples: List<TelemetrySample>): SessionStats {
        if (samples.isEmpty()) return SessionStats()
        val temps = samples.mapNotNull { it.cpuTempCelsius }
        return SessionStats(
            minTempC = temps.minOrNull(),
            maxTempC = temps.maxOrNull(),
            avgTempC = if (temps.isNotEmpty()) temps.average().toFloat() else null,
            avgRamPercent = samples.map { it.ramUsagePercent }.average().toFloat(),
            peakRamGb = samples.maxOfOrNull { it.ramUsedGb },
            sampleCount = samples.size,
        )
    }

    private data class PollingConfig(
        val profile: PcProfile?,
        val intervalSeconds: Int,
        val paused: Boolean,
        val online: Boolean,
    )
}
