package com.umdailyplanner.core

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
}