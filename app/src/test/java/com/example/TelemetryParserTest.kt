package com.example

import com.example.data.remote.TelemetryParser
import com.example.model.AgentProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TelemetryParserTest {

    @Test
    fun parseLibreHardwareMonitor_handlesTurkishDecimalCommas() {
        val sampleJson = """
        {
          "Text": "Sensor",
          "Children": [
            {
              "Text": "DESKTOP-TR99",
              "ImageURL": "images_icon/computer.png",
              "Children": [
                {
                  "Text": "AMD Ryzen 7 7800X3D",
                  "ImageURL": "images_icon/cpu.png",
                  "Children": [
                    {
                      "Text": "Temperatures",
                      "Children": [
                        { "Text": "Core (Tctl/Tdie)", "Value": "62,5 °C" },
                        { "Text": "Core #1", "Value": "59,0 °C" }
                      ]
                    },
                    {
                      "Text": "Load",
                      "Children": [
                        { "Text": "CPU Total", "Value": "28,4 %" }
                      ]
                    }
                  ]
                },
                {
                  "Text": "Generic Memory",
                  "ImageURL": "images_icon/ram.png",
                  "Children": [
                    {
                      "Text": "Load",
                      "Children": [
                        { "Text": "Memory", "Value": "45,0 %" }
                      ]
                    },
                    {
                      "Text": "Data",
                      "Children": [
                        { "Text": "Memory Used", "Value": "14,4 GB" },
                        { "Text": "Memory Available", "Value": "17,6 GB" }
                      ]
                    }
                  ]
                }
              ]
            }
          ]
        }
        """.trimIndent()

        val snapshot = TelemetryParser.parse(
            rawJson = sampleJson,
            protocol = AgentProtocol.AUTO,
            fallbackHostname = "PC",
            latencyMs = 12L,
        )

        assertEquals("DESKTOP-TR99", snapshot.hostname)
        assertEquals("AMD Ryzen 7 7800X3D", snapshot.cpuName)
        assertEquals(62.5f, snapshot.cpuTempCelsius!!, 0.01f)
        assertEquals(28.4f, snapshot.cpuUsagePercent!!, 0.01f)
        assertEquals(14.4f, snapshot.ramUsedGb, 0.01f)
        assertEquals(17.6f, snapshot.ramAvailableGb, 0.01f)
        assertEquals(32.0f, snapshot.ramTotalGb, 0.01f)
        assertEquals(45.0f, snapshot.ramUsagePercent, 0.01f)
        assertEquals("LibreHardwareMonitor", snapshot.protocolDetected)
    }

    @Test
    fun parseGlances_extractsMemoryAndCpuTemp() {
        val sampleJson = """
        {
          "system": { "hostname": "ubuntu-dev" },
          "cpu": { "total": 19.2 },
          "mem": {
            "total": 17179869184,
            "used": 8589934592,
            "available": 8589934592,
            "percent": 50.0
          },
          "sensors": [
            { "label": "Package id 0", "type": "temperature_core", "value": 54.0 },
            { "label": "Core 0", "type": "temperature_core", "value": 51.0 }
          ]
        }
        """.trimIndent()

        val snapshot = TelemetryParser.parse(
            rawJson = sampleJson,
            protocol = AgentProtocol.AUTO,
            fallbackHostname = "PC",
            latencyMs = 8L,
        )

        assertEquals("ubuntu-dev", snapshot.hostname)
        assertEquals(54.0f, snapshot.cpuTempCelsius!!, 0.01f)
        assertEquals(8.0f, snapshot.ramUsedGb, 0.01f)
        assertEquals(16.0f, snapshot.ramTotalGb, 0.01f)
        assertEquals(50.0f, snapshot.ramUsagePercent, 0.01f)
        assertEquals("Glances API", snapshot.protocolDetected)
    }

    @Test
    fun parseCustomJson_extractsAllFields() {
        val sampleJson = """
        {
          "hostname": "Oyun-PC",
          "cpu_name": "Intel Core i5-13600K",
          "cpu_temp_c": 67.3,
          "cpu_usage_percent": 41.2,
          "ram_used_gb": 12.5,
          "ram_available_gb": 19.5,
          "ram_total_gb": 32.0,
          "ram_percent": 39.1,
          "disk_total_gb": 1000.0,
          "disk_read_mbps": 142.5,
          "disk_write_mbps": 38.2
        }
        """.trimIndent()

        val snapshot = TelemetryParser.parse(
            rawJson = sampleJson,
            protocol = AgentProtocol.CUSTOM_JSON,
            fallbackHostname = "PC",
            latencyMs = 5L,
        )

        assertNotNull(snapshot.cpuTempCelsius)
        assertEquals("Oyun-PC", snapshot.hostname)
        assertEquals(67.3f, snapshot.cpuTempCelsius!!, 0.01f)
        assertEquals(12.5f, snapshot.ramUsedGb, 0.01f)
        assertEquals(32.0f, snapshot.ramTotalGb, 0.01f)
        assertEquals("HDD 1TB", snapshot.diskLabel)
        assertEquals(142.5f, snapshot.diskReadMbps, 0.01f)
        assertEquals(38.2f, snapshot.diskWriteMbps, 0.01f)
    }
}
