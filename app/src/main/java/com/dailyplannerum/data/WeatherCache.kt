package com.dailyplannerum.data

import android.content.Context
import androidx.core.content.edit
import com.dailyplannerum.core.OpenMeteoParser
import com.dailyplannerum.core.WeatherSnapshot

/**
 * Lightweight SharedPreferences cache storing the most recently fetched live Open-Meteo
 * JSON payload and timestamp to support the LIVE -> CACHED -> SAMPLE fallback chain (M3-FR1).
 */
class WeatherCache(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(rawJson: String, fetchedAtEpochMs: Long) {
        prefs.edit {
            putString(KEY_RAW_JSON, rawJson)
            putLong(KEY_FETCHED_AT_MS, fetchedAtEpochMs)
        }
    }

    fun load(): WeatherSnapshot? {
        val rawJson = prefs.getString(KEY_RAW_JSON, null) ?: return null
        val fetchedAt = prefs.getLong(KEY_FETCHED_AT_MS, 0L)
        if (rawJson.isBlank() || fetchedAt <= 0L) return null

        return try {
            val hourly = OpenMeteoParser.parseHourly(rawJson)
            if (hourly.isEmpty()) {
                null
            } else {
                WeatherSnapshot(
                    hourly = hourly,
                    fetchedAtEpochMs = fetchedAt,
                    source = OpenMeteoClient.SOURCE_CACHED,
                    isSampleData = false
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "um_weather_cache"
        private const val KEY_RAW_JSON = "raw_open_meteo_json"
        private const val KEY_FETCHED_AT_MS = "fetched_at_epoch_ms"
    }
}
