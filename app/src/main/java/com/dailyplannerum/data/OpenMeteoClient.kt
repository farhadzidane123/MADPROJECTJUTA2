package com.dailyplannerum.data

import android.content.Context
import com.dailyplannerum.core.OpenMeteoParser
import com.dailyplannerum.core.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches hourly weather for Universiti Malaya (UM) campus from Open-Meteo
 * using [HttpURLConnection] on [Dispatchers.IO] with automatic fallback to
 * the bundled `sample_weather.json` asset (M3-FR1).
 */
class OpenMeteoClient(
    private val context: Context,
    private val weatherCache: WeatherCache = WeatherCache(context),
    private val cachedProvider: (() -> WeatherSnapshot?)? = null,
    private val onLiveFetched: ((WeatherSnapshot) -> Unit)? = null
) {

    companion object {
        const val SOURCE_LIVE = "LIVE"
        const val SOURCE_CACHED = "CACHED"
        const val SOURCE_SAMPLE = "SAMPLE"

        private const val UM_LATITUDE = 3.1209
        private const val UM_LONGITUDE = 101.6538
        private const val SAMPLE_ASSET_NAME = "sample_weather.json"
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val READ_TIMEOUT_MS = 5_000

        private val ENDPOINT_URL =
            "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$UM_LATITUDE&longitude=$UM_LONGITUDE" +
                "&hourly=temperature_2m,relative_humidity_2m,precipitation_probability,precipitation" +
                "&timezone=Asia%2FKuala_Lumpur&forecast_days=1"
    }

    /**
     * Attempts to fetch live weather from Open-Meteo.
     * On network or parse failure, falls back to [cachedProvider] / [weatherCache]
     * and finally to `assets/sample_weather.json`.
     */
    suspend fun fetchUmWeather(): WeatherSnapshot = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        try {
            val json = httpGet(ENDPOINT_URL)
            val hourly = OpenMeteoParser.parseHourly(json)
            if (hourly.isNotEmpty()) {
                weatherCache.save(rawJson = json, fetchedAtEpochMs = now)
                val snapshot = WeatherSnapshot(
                    hourly = hourly,
                    fetchedAtEpochMs = now,
                    source = SOURCE_LIVE,
                    isSampleData = false
                )
                onLiveFetched?.invoke(snapshot)
                return@withContext snapshot
            }
        } catch (_: Exception) {
            // Fall through to cached / sample fallback.
        }

        val cached = cachedProvider?.invoke() ?: weatherCache.load()
        if (cached != null && cached.hourly.isNotEmpty()) {
            return@withContext cached.copy(source = SOURCE_CACHED, isSampleData = false)
        }

        loadSampleFallback(now)
    }

    /**
     * Loads and parses the bundled `sample_weather.json` asset.
     */
    fun loadSampleFallback(nowEpochMs: Long = System.currentTimeMillis()): WeatherSnapshot {
        val json = context.assets.open(SAMPLE_ASSET_NAME).bufferedReader().use { it.readText() }
        val hourly = OpenMeteoParser.parseHourly(json)
        return WeatherSnapshot(
            hourly = hourly,
            fetchedAtEpochMs = nowEpochMs,
            source = SOURCE_SAMPLE,
            isSampleData = true
        )
    }

    private fun httpGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from Open-Meteo")
            }
            BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                reader.readText()
            }
        } finally {
            connection.disconnect()
        }
    }
}
