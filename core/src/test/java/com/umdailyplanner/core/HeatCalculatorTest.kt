package com.umdailyplanner.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeatCalculatorTest {

    @Test
    fun coolDay_isLowRisk() {
        assertEquals(HeatRisk.LOW, HeatCalculator.assess(25.0, 50.0).risk)
    }

    @Test
    fun hotHumidDay_isHighRisk() {
        val r = HeatCalculator.assess(33.0, 70.0)
        println(r)
        assertEquals(HeatRisk.HIGH, r.risk)
        // Heat index should feel hotter than the air temperature.
        assertTrue(r.heatIndexC > r.tempC)
    }
}