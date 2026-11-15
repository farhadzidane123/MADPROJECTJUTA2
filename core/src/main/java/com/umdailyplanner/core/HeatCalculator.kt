package com.umdailyplanner.core

import kotlin.math.roundToLong

enum class HeatRisk { LOW, MODERATE, HIGH, VERY_HIGH }

data class HeatResult(
    val tempC: Double,
    val humidity: Double,
    val heatIndexC: Double,
    val risk: HeatRisk
)

object HeatCalculator {

    // Upper limit of each band, in °C heat index.
    // PLACEHOLDER numbers: replace with thresholds from the official
    // guidance you cite (MetMalaysia / WHO).
    private val bands = listOf(
        32.0 to HeatRisk.LOW,
        39.0 to HeatRisk.MODERATE,
        51.0 to HeatRisk.HIGH
    )

    fun heatIndexC(tempC: Double, rh: Double): Double {
        // The published formula works in Fahrenheit, so convert in, then back out.
        val t = tempC * 9 / 5 + 32
        val simple = 0.5 * (t + 61.0 + (t - 68.0) * 1.2 + rh * 0.094)

        // The full regression is only valid when it is already hot.
        val hiF = if ((simple + t) / 2 < 80) {
            simple
        } else {
            -42.379 + 2.04901523 * t + 10.14333127 * rh -
                    0.22475541 * t * rh - 0.00683783 * t * t -
                    0.05481717 * rh * rh + 0.00122874 * t * t * rh +
                    0.00085282 * t * rh * rh - 0.00000199 * t * t * rh * rh
        }
        return (hiF - 32) * 5 / 9
    }

    fun assess(tempC: Double, rh: Double): HeatResult {
        val hi = heatIndexC(tempC, rh)
        val risk = bands.firstOrNull { hi < it.first }?.second ?: HeatRisk.VERY_HIGH
        return HeatResult(tempC, rh, (hi * 10).roundToLong() / 10.0, risk)
    }
}