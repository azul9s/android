package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AgentProtocol
import com.example.model.DisplayTheme
import com.example.model.PcProfile
import com.example.model.TemperatureUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pc_monitor_prefs")

data class UserPreferencesState(
    val profiles: List<PcProfile> = emptyList(),
    val activeProfileId: String? = null,
    val pollingIntervalSeconds: Int = 2,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val alertThresholdCelsius: Int = 80,
    val displayTheme: DisplayTheme = DisplayTheme.NEON_WHITE,
) {
    val activeProfile: PcProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val PROFILES_JSON = stringPreferencesKey("profiles_json")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val POLLING_INTERVAL_SEC = intPreferencesKey("polling_interval_sec")
        val TEMP_UNIT = stringPreferencesKey("temp_unit")
        val ALERT_THRESHOLD_C = intPreferencesKey("alert_threshold_c")
        val DISPLAY_THEME = stringPreferencesKey("display_theme")
    }

    val preferencesFlow: Flow<UserPreferencesState> = context.dataStore.data.map { prefs ->
        val profiles = parseProfiles(prefs[Keys.PROFILES_JSON])
        val activeId = prefs[Keys.ACTIVE_PROFILE_ID]
        val interval = (prefs[Keys.POLLING_INTERVAL_SEC] ?: 2).coerceIn(1, 30)
        val unit = runCatching {
            TemperatureUnit.valueOf(prefs[Keys.TEMP_UNIT] ?: TemperatureUnit.CELSIUS.name)
        }.getOrDefault(TemperatureUnit.CELSIUS)
        val threshold = (prefs[Keys.ALERT_THRESHOLD_C] ?: 80).coerceIn(60, 100)
        val theme = runCatching {
            DisplayTheme.valueOf(prefs[Keys.DISPLAY_THEME] ?: DisplayTheme.NEON_WHITE.name)
        }.getOrDefault(DisplayTheme.NEON_WHITE)

        UserPreferencesState(
            profiles = profiles,
            activeProfileId = activeId,
            pollingIntervalSeconds = interval,
            temperatureUnit = unit,
            alertThresholdCelsius = threshold,
            displayTheme = theme,
        )
    }

    suspend fun saveProfile(profile: PcProfile, setAsActive: Boolean = true) {
        context.dataStore.edit { prefs ->
            val current = parseProfiles(prefs[Keys.PROFILES_JSON]).toMutableList()
            val existingIndex = current.indexOfFirst { it.id == profile.id }
            if (existingIndex >= 0) {
                current[existingIndex] = profile
            } else {
                current.add(0, profile)
            }
            prefs[Keys.PROFILES_JSON] = encodeProfiles(current)
            if (setAsActive) {
                prefs[Keys.ACTIVE_PROFILE_ID] = profile.id
            }
        }
    }

    suspend fun deleteProfile(profileId: String) {
        context.dataStore.edit { prefs ->
            val current = parseProfiles(prefs[Keys.PROFILES_JSON]).filterNot { it.id == profileId }
            prefs[Keys.PROFILES_JSON] = encodeProfiles(current)
            if (prefs[Keys.ACTIVE_PROFILE_ID] == profileId) {
                val nextId = current.firstOrNull()?.id
                if (nextId != null) {
                    prefs[Keys.ACTIVE_PROFILE_ID] = nextId
                } else {
                    prefs.remove(Keys.ACTIVE_PROFILE_ID)
                }
            }
        }
    }

    suspend fun setActiveProfile(profileId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE_ID] = profileId
        }
    }

    suspend fun setPollingInterval(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.POLLING_INTERVAL_SEC] = seconds.coerceIn(1, 30)
        }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TEMP_UNIT] = unit.name
        }
    }

    suspend fun setAlertThresholdCelsius(thresholdC: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALERT_THRESHOLD_C] = thresholdC.coerceIn(60, 100)
        }
    }

    suspend fun setDisplayTheme(theme: DisplayTheme) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DISPLAY_THEME] = theme.name
        }
    }

    private fun parseProfiles(json: String?): List<PcProfile> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val protocol = runCatching {
                        AgentProtocol.valueOf(obj.optString("protocol", AgentProtocol.AUTO.name))
                    }.getOrDefault(AgentProtocol.AUTO)
                    add(
                        PcProfile(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            host = obj.optString("host"),
                            port = obj.optInt("port", protocol.defaultPort),
                            path = obj.optString("path", protocol.defaultPath),
                            protocol = protocol,
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeProfiles(profiles: List<PcProfile>): String {
        val array = JSONArray()
        profiles.forEach { profile ->
            array.put(
                JSONObject().apply {
                    put("id", profile.id)
                    put("name", profile.name)
                    put("host", profile.host)
                    put("port", profile.port)
                    put("path", profile.path)
                    put("protocol", profile.protocol.name)
                }
            )
        }
        return array.toString()
    }
}
