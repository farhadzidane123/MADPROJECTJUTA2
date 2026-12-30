package com.dailyplannerum.core

import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sqrt

enum class HeatRisk { LOW, MODERATE, HIGH, VERY_HIGH }

data class HeatResult(
    val tempC: Double,
    val humidity: Double,
    val heatIndexC: Double,
    val risk: HeatRisk
)

data class HourlyHeatResult(
    val hourIso: String,
    val weather: HourlyWeather,
    val heat: HeatResult
)

// "Anything below upperExclusiveC maps to this risk level."
data class HeatBand(val upperExclusiveC: Double, val risk: HeatRisk)

// Thresholds are data, not hard-coded logic. When the team finds the official
// numbers, only DEFAULT changes. The maths and its tests stay untouched.
data class HeatThresholds(val bands: List<HeatBand>, val source: String) {

    /**
     * Shifts band thresholds based on the user's [HeatSensitivity] preference (M1-FR3 / M3-FR2).
     * - [HeatSensitivity.NORMAL]: 0.0°C shift (unchanged)
     * - [HeatSensitivity.HIGH] ("I get hot easily"): -2.0°C shift so warnings trigger earlier
     * - [HeatSensitivity.LOW]: +2.0°C shift
     */
    fun adjustedFor(sensitivity: HeatSensitivity): HeatThresholds {
        val deltaC = when (sensitivity) {
            HeatSensitivity.NORMAL -> return this
            HeatSensitivity.HIGH -> -SENSITIVITY_SHIFT_C
            HeatSensitivity.LOW -> SENSITIVITY_SHIFT_C
        }
        return copy(
            bands = bands.map { band ->
                band.copy(upperExclusiveC = band.upperExclusiveC + deltaC)
            }
        )
    }

    companion object {
        const val SENSITIVITY_SHIFT_C = 2.0

        val DEFAULT = HeatThresholds(
            bands = listOf(
                HeatBand(32.0, HeatRisk.LOW),
                HeatBand(39.0, HeatRisk.MODERATE),
                HeatBand(51.0, HeatRisk.HIGH)
            ),
            // Cited NOAA/NWS Heat Index bands (Rothfusz, 1990).
            // Kept separate from MetMalaysia's 3-day daily-max heatwave alert levels.
            source = "NOAA/NWS Heat Index bands (Rothfusz, 1990): <32°C Low, 32–39°C Moderate, 39–51°C High, ≥51°C Very High"
        )
    }
}

object HeatCalculator {

    fun heatIndexC(tempC: Double, rh: Double): Double {
        val clampedRh = rh.coerceIn(0.0, 100.0)
        val t = tempC * 9 / 5 + 32   // the published formula works in Fahrenheit
        val simple = 0.5 * (t + 61.0 + (t - 68.0) * 1.2 + clampedRh * 0.094)

        // The full regression is only valid once conditions are already hot.
        val hiF = if ((simple + t) / 2 < 80) {
            simple
        } else {
            var hi = -42.379 + 2.04901523 * t + 10.14333127 * clampedRh -
                    0.22475541 * t * clampedRh - 0.00683783 * t * t -
                    0.05481717 * clampedRh * clampedRh + 0.00122874 * t * t * clampedRh +
                    0.00085282 * t * clampedRh * clampedRh - 0.00000199 * t * t * clampedRh * clampedRh
            // Published corrections for extreme humidity. The high-humidity one
            // matters here, since Malaysian afternoons can exceed 85% RH.
            if (clampedRh < 13 && t in 80.0..112.0) {
                hi -= ((13 - clampedRh) / 4) * sqrt((17 - abs(t - 95)) / 17)
            } else if (clampedRh > 85 && t in 80.0..87.0) {
                hi += ((clampedRh - 85) / 10) * ((87 - t) / 5)
            }
            hi
        }
        return (hiF - 32) * 5 / 9
    }

    fun assess(
        tempC: Double,
        rh: Double,
        thresholds: HeatThresholds = HeatThresholds.DEFAULT,
        sensitivity: HeatSensitivity = HeatSensitivity.NORMAL
    ): HeatResult {
        val clampedRh = rh.coerceIn(0.0, 100.0)
        val hi = heatIndexC(tempC, clampedRh)
        val effectiveThresholds = thresholds.adjustedFor(sensitivity)
        val risk = effectiveThresholds.bands.firstOrNull { hi < it.upperExclusiveC }?.risk
            ?: HeatRisk.VERY_HIGH
        return HeatResult(tempC, clampedRh, (hi * 10).roundToLong() / 10.0, risk)
    }

    fun assessHourly(
        hourly: List<HourlyWeather>,
        thresholds: HeatThresholds = HeatThresholds.DEFAULT,
        sensitivity: HeatSensitivity = HeatSensitivity.NORMAL
    ): List<HourlyHeatResult> {
        val effectiveThresholds = thresholds.adjustedFor(sensitivity)
        return hourly.map { entry ->
            HourlyHeatResult(
                hourIso = entry.hourIso,
                weather = entry,
                heat = assess(entry.tempC, entry.humidityPercent, effectiveThresholds)
            )
        }
    }
}