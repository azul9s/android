package com.example.model

import java.util.UUID

enum class AgentProtocol(
    val displayName: String,
    val defaultPort: Int,
    val defaultPath: String,
) {
    AUTO("Otomatik Algıla", 8085, "/data.json"),
    LIBRE_HARDWARE_MONITOR("LibreHardwareMonitor", 8085, "/data.json"),
    GLANCES("Glances API", 61208, "/api/4/all"),
    CUSTOM_JSON("Python / Özel JSON", 8765, "/telemetry"),
}

enum class TemperatureUnit(val symbol: String) {
    CELSIUS("C"),
    FAHRENHEIT("F"),
    ;

    fun format(celsius: Float): Float =
        if (this == CELSIUS) celsius else (celsius * 9f / 5f) + 32f
}

enum class DisplayTheme(val displayName: String) {
    NEON_WHITE("Beyaz Neon (Saf Siyah)"),
    CLASSIC_COCKPIT("Klasik Kokpit (Renkli)"),
}

data class PcProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val host: String,
    val port: Int,
    val path: String,
    val protocol: AgentProtocol,
) {
    fun buildUrl(): String {
        val cleanHost = host.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')
        val normalizedPath = if (path.isBlank()) {
            protocol.defaultPath
        } else if (path.startsWith("/")) {
            path.trim()
        } else {
            "/${path.trim()}"
        }
        return "http://$cleanHost:$port$normalizedPath"
    }
}

data class CoreTempReading(
    val label: String,
    val celsius: Float,
)

data class PcTelemetrySnapshot(
    val hostname: String,
    val cpuName: String,
    val cpuTempCelsius: Float?,
    val cpuUsagePercent: Float?,
    val cpuClockMhz: Float?,
    val ramUsedGb: Float,
    val ramAvailableGb: Float,
    val ramTotalGb: Float,
    val ramUsagePercent: Float,
    val diskLabel: String? = null,
    val diskTotalGb: Float? = null,
    val diskReadMbps: Float = 0f,
    val diskWriteMbps: Float = 0f,
    val gpuName: String? = null,
    val gpuTempCelsius: Float? = null,
    val coreTemps: List<CoreTempReading> = emptyList(),
    val protocolDetected: String,
    val latencyMs: Long,
    val timestampMillis: Long = System.currentTimeMillis(),
)

data class TelemetrySample(
    val timestampMillis: Long,
    val cpuTempCelsius: Float?,
    val ramUsagePercent: Float,
    val ramUsedGb: Float,
    val diskReadMbps: Float = 0f,
    val diskWriteMbps: Float = 0f,
)

sealed interface ConnectionUiState {
    data object Disconnected : ConnectionUiState
    data object Connecting : ConnectionUiState
    data class Connected(val snapshot: PcTelemetrySnapshot) : ConnectionUiState
    data class Error(val message: String, val isNetworkOffline: Boolean = false) : ConnectionUiState
}
