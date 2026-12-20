package com.umdailyplanner.core

import com.dailyplannerum.core.HeatSensitivity
import com.dailyplannerum.core.HourlyWeather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatCalculatorTest {

    @Test fun coolDay_isLowRisk() {
        assertEquals(HeatRisk.LOW, HeatCalculator.assess(25.0, 50.0).risk)
    }

    @Test fun hotHumidDay_isHighRisk() {
        val r = HeatCalculator.assess(33.0, 70.0)
        assertEquals(HeatRisk.HIGH, r.risk)
        assertTrue(r.heatIndexC > r.tempC) // "feels like" is hotter than the air
    }

    @Test fun moreHumidity_feelsHotter() {
        assertTrue(HeatCalculator.heatIndexC(33.0, 80.0) > HeatCalculator.heatIndexC(33.0, 60.0))
    }

    // Boundary tests: build thresholds around the exact heat index, so the
    // test does not depend on a hand-calculated number.
    @Test fun valueExactlyOnBoundary_movesToNextBand() {
        val hi = HeatCalculator.heatIndexC(33.0, 70.0)
        val th = HeatThresholds(listOf(HeatBand(hi, HeatRisk.LOW)), "test")
        assertEquals(HeatRisk.VERY_HIGH, HeatCalculator.assess(33.0, 70.0, th).risk)
    }

    @Test fun valueJustBelowBoundary_staysInBand() {
        val hi = HeatCalculator.heatIndexC(33.0, 70.0)
        val th = HeatThresholds(listOf(HeatBand(hi + 0.01, HeatRisk.LOW)), "test")
        assertEquals(HeatRisk.LOW, HeatCalculator.assess(33.0, 70.0, th).risk)
    }

    @Test fun negativeHumidity_isClampedToZero() {
        val clamped = HeatCalculator.assess(33.0, -15.0)
        val zero = HeatCalculator.assess(33.0, 0.0)
        assertEquals(0.0, clamped.humidity, 0.0)
        assertEquals(zero.heatIndexC, clamped.heatIndexC, 0.0)
        assertEquals(zero.risk, clamped.risk)
    }

    @Test fun humidityAbove100_isClampedTo100() {
        val clamped = HeatCalculator.assess(33.0, 140.0)
        val hundred = HeatCalculator.assess(33.0, 100.0)
        assertEquals(100.0, clamped.humidity, 0.0)
        assertEquals(hundred.heatIndexC, clamped.heatIndexC, 0.0)
        assertEquals(hundred.risk, clamped.risk)
    }

    @Test fun assessHourly_mapsEachHourInOrder() {
        val hourly = listOf(
            HourlyWeather("2026-04-16T08:00", tempC = 25.0, humidityPercent = 50.0, precipitationMm = 0.0),
            HourlyWeather("2026-04-16T14:00", tempC = 33.0, humidityPercent = 70.0, precipitationMm = 0.2)
        )
        val results = HeatCalculator.assessHourly(hourly)
        assertEquals(2, results.size)
        assertEquals("2026-04-16T08:00", results[0].hourIso)
        assertEquals(HeatRisk.LOW, results[0].heat.risk)
        assertEquals("2026-04-16T14:00", results[1].hourIso)
        assertEquals(HeatRisk.HIGH, results[1].heat.risk)
    }

    @Test fun assessHourly_emptyInputReturnsEmptyList() {
        assertTrue(HeatCalculator.assessHourly(emptyList()).isEmpty())
    }

    @Test fun highSensitivity_escalatesBorderlineLowToModerate() {
        // 28.5C at 70% RH -> Heat Index ~31.1C (between 30.0C and 32.0C)
        val normal = HeatCalculator.assess(28.5, 70.0, sensitivity = HeatSensitivity.NORMAL)
        val high = HeatCalculator.assess(28.5, 70.0, sensitivity = HeatSensitivity.HIGH)
        val low = HeatCalculator.assess(28.5, 70.0, sensitivity = HeatSensitivity.LOW)

        assertEquals(HeatRisk.LOW, normal.risk)
        assertEquals(HeatRisk.MODERATE, high.risk)
        assertEquals(HeatRisk.LOW, low.risk)
    }

    @Test fun lowSensitivity_downgradesBorderlineModerateToLow() {
        // 29.0C at 70% RH -> Heat Index ~32.6C (between 32.0C and 34.0C)
        val normal = HeatCalculator.assess(29.0, 70.0, sensitivity = HeatSensitivity.NORMAL)
        val low = HeatCalculator.assess(29.0, 70.0, sensitivity = HeatSensitivity.LOW)

        assertEquals(HeatRisk.MODERATE, normal.risk)
        assertEquals(HeatRisk.LOW, low.risk)
    }
}