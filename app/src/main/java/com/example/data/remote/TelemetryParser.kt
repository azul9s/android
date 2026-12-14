package com.example.data.remote

import com.example.model.AgentProtocol
import com.example.model.CoreTempReading
import com.example.model.PcTelemetrySnapshot
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

object TelemetryParser {

    fun parse(
        rawJson: String,
        protocol: AgentProtocol,
        fallbackHostname: String,
        latencyMs: Long,
    ): PcTelemetrySnapshot {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Sunucudan boş yanıt alındı." }

        val root = JSONObject(trimmed)
        return when (protocol) {
            AgentProtocol.LIBRE_HARDWARE_MONITOR -> parseLibreHardwareMonitor(root, fallbackHostname, latencyMs)
            AgentProtocol.GLANCES -> parseGlances(root, fallbackHostname, latencyMs)
            AgentProtocol.CUSTOM_JSON -> parseCustomJson(root, fallbackHostname, latencyMs)
            AgentProtocol.AUTO -> detectAndParse(root, fallbackHostname, latencyMs)
        }
    }

    private fun detectAndParse(
        root: JSONObject,
        fallbackHostname: String,
        latencyMs: Long,
    ): PcTelemetrySnapshot {
        return when {
            root.has("Children") && root.has("Text") ->
                parseLibreHardwareMonitor(root, fallbackHostname, latencyMs)
            root.has("mem") && (root.has("sensors") || root.has("cpu")) ->
                parseGlances(root, fallbackHostname, latencyMs)
            else ->
                parseCustomJson(root, fallbackHostname, latencyMs)
        }
    }

    internal fun parseLibreHardwareMonitor(
        root: JSONObject,
        fallbackHostname: String,
        latencyMs: Long,
    ): PcTelemetrySnapshot {
        var hostname = fallbackHostname
        var cpuName = "İşlemci"
        var cpuPackageTemp: Float? = null
        val coreTemps = mutableListOf<CoreTempReading>()
        var cpuLoad: Float? = null
        var cpuClockMhz: Float? = null
        var ramUsedGb: Float? = null
        var ramAvailableGb: Float? = null
        var ramLoadPercent: Float? = null
        var gpuName: String? = null
        var gpuTemp: Float? = null
        var diskReadMbps = 0f
        var diskWriteMbps = 0f
        var diskLabel: String? = null

        fun traverse(node: JSONObject, parentCategory: String, hardwareTitle: String) {
            val text = node.optString("Text", "")
            val imageUrl = node.optString("ImageURL", "").lowercase()
            val valueStr = node.optString("Value", "")
            val children = node.optJSONArray("Children")

            var nextHardware = hardwareTitle
            var nextCategory = parentCategory

            if (imageUrl.contains("computer") && text.isNotBlank()) {
                hostname = text
            } else if (imageUrl.contains("cpu") && text.isNotBlank() && !isSensorGroup(text)) {
                cpuName = text
                nextHardware = "CPU"
            } else if ((imageUrl.contains("nvidia") || imageUrl.contains("ati") || imageUrl.contains("amd") || imageUrl.contains("intel")) &&
                text.isNotBlank() && !isSensorGroup(text) && nextHardware != "CPU"
            ) {
                if (gpuName == null) gpuName = text
                nextHardware = "GPU"
            } else if (imageUrl.contains("ram") && text.isNotBlank() && !isSensorGroup(text)) {
                nextHardware = "RAM"
            } else if ((imageUrl.contains("hdd") || imageUrl.contains("ssd") || imageUrl.contains("nvme")) &&
                text.isNotBlank() && !isSensorGroup(text)
            ) {
                if (diskLabel == null) diskLabel = text
                nextHardware = "DISK"
            }

            if (isSensorGroup(text)) {
                nextCategory = text.lowercase()
            }

            if (children == null || children.length() == 0) {
                val numeric = parseLocalizedNumber(valueStr)
                if (numeric != null) {
                    val lowerText = text.lowercase()
                    when (nextHardware) {
                        "CPU" -> {
                            when {
                                nextCategory.contains("temperature") || valueStr.contains("°") -> {
                                    if (lowerText.contains("package") || lowerText.contains("tctl") || lowerText.contains("tdie")) {
                                        cpuPackageTemp = numeric
                                    } else if (lowerText.contains("core average") || lowerText.contains("cpu")) {
                                        if (cpuPackageTemp == null) cpuPackageTemp = numeric
                                    } else if (lowerText.contains("core") || lowerText.contains("ccd")) {
                                        coreTemps.add(CoreTempReading(label = text, celsius = numeric))
                                    }
                                }
                                nextCategory.contains("load") -> {
                                    if (lowerText.contains("cpu total") || lowerText == "total") {
                                        cpuLoad = numeric
                                    }
                                }
                                nextCategory.contains("clock") -> {
                                    if ((lowerText.contains("core #1") || lowerText.contains("cores")) && cpuClockMhz == null) {
                                        cpuClockMhz = numeric
                                    }
                                }
                            }
                        }
                        "RAM" -> {
                            when {
                                nextCategory.contains("data") || valueStr.contains("gb", ignoreCase = true) || valueStr.contains("mb", ignoreCase = true) -> {
                                    val inGb = if (valueStr.contains("mb", ignoreCase = true)) numeric / 1024f else numeric
                                    if (lowerText.contains("memory used") || lowerText == "used") {
                                        ramUsedGb = inGb
                                    } else if (lowerText.contains("memory available") || lowerText == "available") {
                                        ramAvailableGb = inGb
                                    }
                                }
                                nextCategory.contains("load") -> {
                                    if (lowerText == "memory" || lowerText.contains("memory")) {
                                        ramLoadPercent = numeric
                                    }
                                }
                            }
                        }
                        "DISK" -> {
                            if (nextCategory.contains("throughput") || valueStr.contains("/s", ignoreCase = true)) {
                                val mbPerSec = when {
                                    valueStr.contains("kb/s", ignoreCase = true) -> numeric / 1024f
                                    valueStr.contains("gb/s", ignoreCase = true) -> numeric * 1024f
                                    valueStr.contains("mb/s", ignoreCase = true) -> numeric
                                    else -> numeric / (1024f * 1024f)
                                }
                                if (lowerText.contains("read")) {
                                    diskReadMbps += mbPerSec.coerceAtLeast(0f)
                                } else if (lowerText.contains("write")) {
                                    diskWriteMbps += mbPerSec.coerceAtLeast(0f)
                                }
                            }
                        }
                        "GPU" -> {
                            if ((nextCategory.contains("temperature") || valueStr.contains("°")) &&
                                (lowerText.contains("core") || lowerText.contains("hot spot") || gpuTemp == null)
                            ) {
                                if (lowerText.contains("core") || gpuTemp == null) {
                                    gpuTemp = numeric
                                }
                            }
                        }
                    }
                }
            } else {
                for (i in 0 until children.length()) {
                    val child = children.optJSONObject(i) ?: continue
                    traverse(child, nextCategory, nextHardware)
                }
            }
        }

        traverse(root, "", "")

        val resolvedTemp = cpuPackageTemp ?: if (coreTemps.isNotEmpty()) {
            coreTemps.map { it.celsius }.average().toFloat()
        } else null

        val used = ramUsedGb ?: 0f
        val avail = ramAvailableGb ?: 0f
        val total = when {
            used > 0f && avail >= 0f && (used + avail) > 0f -> used + avail
            used > 0f && (ramLoadPercent ?: 0f) > 0f -> used / ((ramLoadPercent ?: 1f) / 100f)
            else -> 0f
        }
        val percent = ramLoadPercent ?: if (total > 0f) (used / total) * 100f else 0f

        require(resolvedTemp != null || total > 0f) {
            "LibreHardwareMonitor verisinde CPU sıcaklığı veya RAM sensörü bulunamadı."
        }

        return PcTelemetrySnapshot(
            hostname = hostname,
            cpuName = cpuName,
            cpuTempCelsius = resolvedTemp,
            cpuUsagePercent = cpuLoad,
            cpuClockMhz = cpuClockMhz,
            ramUsedGb = used,
            ramAvailableGb = avail.coerceAtLeast(0f),
            ramTotalGb = total,
            ramUsagePercent = percent.coerceIn(0f, 100f),
            diskLabel = diskLabel,
            diskReadMbps = diskReadMbps,
            diskWriteMbps = diskWriteMbps,
            gpuName = gpuName,
            gpuTempCelsius = gpuTemp,
            coreTemps = coreTemps.take(12),
            protocolDetected = "LibreHardwareMonitor",
            latencyMs = latencyMs,
        )
    }

    internal fun parseGlances(
        root: JSONObject,
        fallbackHostname: String,
        latencyMs: Long,
    ): PcTelemetrySnapshot {
        val systemObj = root.optJSONObject("system")
        val hostname = systemObj?.optString("hostname")?.takeIf { it.isNotBlank() } ?: fallbackHostname

        val memObj = root.optJSONObject("mem")
            ?: throw IllegalArgumentException("Glances yanıtında 'mem' alanı bulunamadı.")
        val totalBytes = memObj.optDouble("total", 0.0)
        val usedBytes = memObj.optDouble("used", 0.0)
        val availBytes = memObj.optDouble("available", memObj.optDouble("free", 0.0))
        val gbDivisor = 1024.0 * 1024.0 * 1024.0

        val totalGb = (totalBytes / gbDivisor).toFloat()
        val usedGb = (usedBytes / gbDivisor).toFloat()
        val availGb = (availBytes / gbDivisor).toFloat()
        val ramPercent = memObj.optDouble("percent", if (totalGb > 0f) (usedGb / totalGb * 100.0) else 0.0).toFloat()

        val cpuObj = root.optJSONObject("cpu")
        val cpuUsage = cpuObj?.optDouble("total")?.takeIf { !it.isNaN() }?.toFloat()

        val sensors = root.optJSONArray("sensors") ?: JSONArray()
        var cpuPackageTemp: Float? = null
        val coreTemps = mutableListOf<CoreTempReading>()

        for (i in 0 until sensors.length()) {
            val sensor = sensors.optJSONObject(i) ?: continue
            val type = sensor.optString("type", "").lowercase()
            if (!type.contains("temperature")) continue
            val label = sensor.optString("label", "Sensör")
            val value = sensor.optDouble("value", Double.NaN)
            if (value.isNaN()) continue
            val tempC = value.toFloat()
            val lowerLabel = label.lowercase()
            when {
                lowerLabel.contains("package") || lowerLabel.contains("tctl") || lowerLabel.contains("cpu") -> {
                    cpuPackageTemp = tempC
                }
                lowerLabel.contains("core") -> {
                    coreTemps.add(CoreTempReading(label = label, celsius = tempC))
                }
                cpuPackageTemp == null -> {
                    coreTemps.add(CoreTempReading(label = label, celsius = tempC))
                }
            }
        }

        val resolvedTemp = cpuPackageTemp ?: if (coreTemps.isNotEmpty()) {
            coreTemps.map { it.celsius }.average().toFloat()
        } else null

        // Parse disk I/O throughput (MB/s)
        var diskReadMbps = 0f
        var diskWriteMbps = 0f
        val diskIo = root.optJSONArray("diskio")
        if (diskIo != null) {
            val mbDivisor = 1024.0 * 1024.0
            for (i in 0 until diskIo.length()) {
                val item = diskIo.optJSONObject(i) ?: continue
                val interval = item.optDouble("time_since_update", 1.0).coerceAtLeast(0.1)
                val rBytes = item.optDouble("read_bytes", 0.0)
                val wBytes = item.optDouble("write_bytes", 0.0)
                diskReadMbps += ((rBytes / interval) / mbDivisor).toFloat().coerceAtLeast(0f)
                diskWriteMbps += ((wBytes / interval) / mbDivisor).toFloat().coerceAtLeast(0f)
            }
        }

        // Parse total filesystem size
        var diskTotalGb: Float? = null
        val fsArr = root.optJSONArray("fs")
        if (fsArr != null && fsArr.length() > 0) {
            var maxSizeBytes = 0.0
            for (i in 0 until fsArr.length()) {
                val fsObj = fsArr.optJSONObject(i) ?: continue
                val size = fsObj.optDouble("size", 0.0)
                if (size > maxSizeBytes) maxSizeBytes = size
            }
            if (maxSizeBytes > 0.0) {
                diskTotalGb = (maxSizeBytes / gbDivisor).toFloat()
            }
        }

        val quicklook = root.optJSONObject("quicklook")
        val cpuName = quicklook?.optString("cpu_name")?.takeIf { it.isNotBlank() } ?: "Sistem İşlemcisi"

        return PcTelemetrySnapshot(
            hostname = hostname,
            cpuName = cpuName,
            cpuTempCelsius = resolvedTemp,
            cpuUsagePercent = cpuUsage,
            cpuClockMhz = null,
            ramUsedGb = usedGb,
            ramAvailableGb = availGb,
            ramTotalGb = totalGb,
            ramUsagePercent = ramPercent.coerceIn(0f, 100f),
            diskLabel = diskTotalGb?.let { formatDiskLabel(it) },
            diskTotalGb = diskTotalGb,
            diskReadMbps = diskReadMbps,
            diskWriteMbps = diskWriteMbps,
            coreTemps = coreTemps.take(12),
            protocolDetected = "Glances API",
            latencyMs = latencyMs,
        )
    }

    internal fun parseCustomJson(
        root: JSONObject,
        fallbackHostname: String,
        latencyMs: Long,
    ): PcTelemetrySnapshot {
        val hostname = root.optString("hostname").takeIf { it.isNotBlank() } ?: fallbackHostname
        val cpuName = root.optString("cpu_name", root.optString("cpuName", "İşlemci"))
            .ifBlank { "İşlemci" }

        val cpuTemp = readNullableFloat(root, "cpu_temp_c", "cpuTempCelsius", "cpu_temp", "temperature")
        val cpuUsage = readNullableFloat(root, "cpu_usage_percent", "cpuUsagePercent", "cpu_usage", "cpu_percent")
        val cpuClock = readNullableFloat(root, "cpu_clock_mhz", "cpuClockMhz")

        val ramTotal = readNullableFloat(root, "ram_total_gb", "ramTotalGb") ?: 0f
        val ramUsed = readNullableFloat(root, "ram_used_gb", "ramUsedGb") ?: 0f
        val ramAvail = readNullableFloat(root, "ram_available_gb", "ramAvailableGb")
            ?: (ramTotal - ramUsed).coerceAtLeast(0f)
        val ramPercent = readNullableFloat(root, "ram_percent", "ramUsagePercent", "ram_usage_percent")
            ?: if (ramTotal > 0f) (ramUsed / ramTotal) * 100f else 0f

        val diskTotalGb = readNullableFloat(root, "disk_total_gb", "diskTotalGb")
        val diskLabel = root.optString("disk_label").takeIf { it.isNotBlank() }
            ?: diskTotalGb?.let { formatDiskLabel(it) }
        val diskReadMbps = (readNullableFloat(root, "disk_read_mbps", "diskReadMbps") ?: 0f).coerceAtLeast(0f)
        val diskWriteMbps = (readNullableFloat(root, "disk_write_mbps", "diskWriteMbps") ?: 0f).coerceAtLeast(0f)

        val gpuName = root.optString("gpu_name").takeIf { it.isNotBlank() }
        val gpuTemp = readNullableFloat(root, "gpu_temp_c", "gpuTempCelsius")

        val cores = mutableListOf<CoreTempReading>()
        val coresArr = root.optJSONArray("core_temps")
        if (coresArr != null) {
            for (i in 0 until coresArr.length()) {
                val item = coresArr.optJSONObject(i)
                if (item != null) {
                    val label = item.optString("label", "Çekirdek ${i + 1}")
                    val temp = item.optDouble("celsius", Double.NaN)
                    if (!temp.isNaN()) cores.add(CoreTempReading(label, temp.toFloat()))
                } else {
                    val temp = coresArr.optDouble(i, Double.NaN)
                    if (!temp.isNaN()) cores.add(CoreTempReading("Çekirdek ${i + 1}", temp.toFloat()))
                }
            }
        }

        require(cpuTemp != null || ramTotal > 0f) {
            "Geçerli JSON telemetri alanları (cpu_temp_c / ram_total_gb) bulunamadı."
        }

        return PcTelemetrySnapshot(
            hostname = hostname,
            cpuName = cpuName,
            cpuTempCelsius = cpuTemp,
            cpuUsagePercent = cpuUsage,
            cpuClockMhz = cpuClock,
            ramUsedGb = ramUsed,
            ramAvailableGb = ramAvail,
            ramTotalGb = ramTotal,
            ramUsagePercent = ramPercent.coerceIn(0f, 100f),
            diskLabel = diskLabel,
            diskTotalGb = diskTotalGb,
            diskReadMbps = diskReadMbps,
            diskWriteMbps = diskWriteMbps,
            gpuName = gpuName,
            gpuTempCelsius = gpuTemp,
            coreTemps = cores.take(12),
            protocolDetected = "Özel JSON Ajanı",
            latencyMs = latencyMs,
        )
    }

    fun formatDiskLabel(totalGb: Float): String {
        return if (totalGb >= 900f) {
            val tb = (totalGb / 1000f).roundToInt().coerceAtLeast(1)
            "HDD ${tb}TB"
        } else {
            "HDD ${totalGb.roundToInt()}GB"
        }
    }

    private fun isSensorGroup(text: String): Boolean {
        val lower = text.lowercase()
        return lower in setOf(
            "temperatures", "temperature", "loads", "load", "data",
            "clocks", "clock", "powers", "power", "fans", "voltages", "throughput"
        )
    }

    private fun parseLocalizedNumber(raw: String): Float? {
        if (raw.isBlank()) return null
        val cleaned = raw
            .replace(",", ".")
            .replace(Regex("[^0-9.\\-]"), "")
        return cleaned.toFloatOrNull()
    }

    private fun readNullableFloat(obj: JSONObject, vararg keys: String): Float? {
        for (key in keys) {
            if (obj.has(key) && !obj.isNull(key)) {
                val value = obj.optDouble(key, Double.NaN)
                if (!value.isNaN()) return value.toFloat()
            }
        }
        return null
    }
}
