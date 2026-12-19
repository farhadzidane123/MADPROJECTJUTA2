package com.dailyplannerum.core

/**
 * Canonical identifier for a campus landmark/node in the routing graph and timetable.
 */
typealias NodeId = String

/**
 * A single scheduled class or campus activity from the user's timetable (M1, M2, M3, M4).
 */
data class ClassEntry(
    val dayOfWeek: String,
    val startTime: String,
    val endTime: String,
    val courseCode: String,
    val title: String,
    val locationNodeId: NodeId,
    val isOutdoor: Boolean = false
)

/**
 * Hourly weather forecast data point from Open-Meteo or local sample fallback (M2, M3, M4).
 */
data class HourlyWeather(
    val hourIso: String,
    val tempC: Double,
    val humidityPercent: Double,
    val precipitationMm: Double,
    val precipitationProbability: Int = 0
)

/**
 * Cached or live weather snapshot with provenance metadata for Reliability NFR (M3, M4).
 */
data class WeatherSnapshot(
    val hourly: List<HourlyWeather>,
    val fetchedAtEpochMs: Long,
    val source: String,
    val isSampleData: Boolean = false
)
