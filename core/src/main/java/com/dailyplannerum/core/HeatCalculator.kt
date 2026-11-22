package com.umdailyplanner.core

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

// "Anything below upperExclusiveC maps to this risk level."
data class HeatBand(val upperExclusiveC: Double, val risk: HeatRisk)

// Thresholds are data, not hard-coded logic. When the team finds the official
// numbers, only DEFAULT changes. The maths and its tests stay untouched.
data class HeatThresholds(val bands: List<HeatBand>, val source: String) {
    companion object {
        val DEFAULT = HeatThresholds(
            bands = listOf(
                HeatBand(32.0, HeatRisk.LOW),
                HeatBand(39.0, HeatRisk.MODERATE),
                HeatBand(51.0, HeatRisk.HIGH)
            ),
            // TODO: replace with cited MetMalaysia / WHO guidance before the report
            source = "PLACEHOLDER thresholds"
        )
    }
}

object HeatCalculator {

    fun heatIndexC(tempC: Double, rh: Double): Double {
        val t = tempC * 9 / 5 + 32   // the published formula works in Fahrenheit
        val simple = 0.5 * (t + 61.0 + (t - 68.0) * 1.2 + rh * 0.094)

        // The full regression is only valid once conditions are already hot.
        val hiF = if ((simple + t) / 2 < 80) {
            simple
        } else {
            var hi = -42.379 + 2.04901523 * t + 10.14333127 * rh -
                    0.22475541 * t * rh - 0.00683783 * t * t -
                    0.05481717 * rh * rh + 0.00122874 * t * t * rh +
                    0.00085282 * t * rh * rh - 0.00000199 * t * t * rh * rh
            // Published corrections for extreme humidity. The high-humidity one
            // matters here, since Malaysian afternoons can exceed 85% RH.
            if (rh < 13 && t in 80.0..112.0) {
                hi -= ((13 - rh) / 4) * sqrt((17 - abs(t - 95)) / 17)
            } else if (rh > 85 && t in 80.0..87.0) {
                hi += ((rh - 85) / 10) * ((87 - t) / 5)
            }
            hi
        }
        return (hiF - 32) * 5 / 9
    }

    fun assess(
        tempC: Double,
        rh: Double,
        thresholds: HeatThresholds = HeatThresholds.DEFAULT
    ): HeatResult {
        val hi = heatIndexC(tempC, rh)
        val risk = thresholds.bands.firstOrNull { hi < it.upperExclusiveC }?.risk
            ?: HeatRisk.VERY_HIGH
        return HeatResult(tempC, rh, (hi * 10).roundToLong() / 10.0, risk)
    }
}