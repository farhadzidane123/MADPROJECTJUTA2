package com.dailyplannerum.core

import org.json.JSONException
import org.json.JSONObject

/**
 * Parses Open-Meteo hourly forecast JSON responses into [HourlyWeather] entries.
 * Works for both live API responses and the bundled `sample_weather.json` asset.
 */
object OpenMeteoParser {

    /**
     * Parses the `hourly` block of an Open-Meteo JSON payload.
     *
     * @throws IllegalArgumentException if the JSON is malformed or missing required `hourly` arrays.
     */
    fun parseHourly(json: String): List<HourlyWeather> {
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            throw IllegalArgumentException("Invalid Open-Meteo JSON payload", e)
        }

        val hourly = root.optJSONObject("hourly")
            ?: throw IllegalArgumentException("Missing 'hourly' object in Open-Meteo JSON")

        val times = hourly.optJSONArray("time")
            ?: throw IllegalArgumentException("Missing 'hourly.time' array")
        val temps = hourly.optJSONArray("temperature_2m")
            ?: throw IllegalArgumentException("Missing 'hourly.temperature_2m' array")
        val humidities = hourly.optJSONArray("relative_humidity_2m")
            ?: throw IllegalArgumentException("Missing 'hourly.relative_humidity_2m' array")

        val precipMm = hourly.optJSONArray("precipitation")
        val precipProb = hourly.optJSONArray("precipitation_probability")

        val count = minOf(times.length(), temps.length(), humidities.length())
        if (count == 0) return emptyList()

        val result = ArrayList<HourlyWeather>(count)
        for (i in 0 until count) {
            val hourIso = times.optString(i, "")
            if (hourIso.isBlank()) continue
            if (temps.isNull(i) || humidities.isNull(i)) continue

            val tempC = temps.optDouble(i, Double.NaN)
            val humidity = humidities.optDouble(i, Double.NaN)
            if (tempC.isNaN() || humidity.isNaN()) continue

            val rainMm = if (precipMm != null && i < precipMm.length() && !precipMm.isNull(i)) {
                precipMm.optDouble(i, 0.0).coerceAtLeast(0.0)
            } else {
                0.0
            }

            val rainProb = if (precipProb != null && i < precipProb.length() && !precipProb.isNull(i)) {
                precipProb.optInt(i, 0).coerceIn(0, 100)
            } else {
                0
            }

            result.add(
                HourlyWeather(
                    hourIso = hourIso,
                    tempC = tempC,
                    humidityPercent = humidity,
                    precipitationMm = rainMm,
                    precipitationProbability = rainProb
                )
            )
        }
        return result
    }
}
