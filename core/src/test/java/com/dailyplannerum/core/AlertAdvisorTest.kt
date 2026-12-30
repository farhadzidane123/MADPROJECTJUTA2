package com.dailyplannerum.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertAdvisorTest {

    // MOCK DATA — deterministic fixtures for M4-FR1 & M4-FR3 alert tests
    private val sampleClasses = listOf(
        ClassEntry("Monday", "13:00", "15:00", "WIC2003", "Field Survey", "UM_ARENA", isOutdoor = true)
    )

    private val hotRainyWeather = listOf(
        HourlyWeather("2026-12-21T13:00", tempC = 34.5, humidityPercent = 78.0, precipitationMm = 0.0, precipitationProbability = 20),
        HourlyWeather("2026-12-21T15:00", tempC = 28.0, humidityPercent = 88.0, precipitationMm = 5.0, precipitationProbability = 80)
    )

    private val mildDryWeather = listOf(
        HourlyWeather("2026-12-21T09:00", tempC = 26.0, humidityPercent = 65.0, precipitationMm = 0.0, precipitationProbability = 10)
    )

    @Test
    fun computeInitialDelayMinutesWrapsToNextDayWhenTargetTimeAlreadyPassed() {
        // Current 07:00 (420 min), target 07:30 -> 30 minutes
        assertEquals(30L, AlertAdvisor.computeInitialDelayMinutes(nowMinutesOfDay = 7 * 60, targetTimeHhMm = "07:30"))

        // Current 08:00 (480 min), target 07:30 -> wraps to tomorrow (1410 minutes)
        assertEquals(23L * 60L + 30L, AlertAdvisor.computeInitialDelayMinutes(nowMinutesOfDay = 8 * 60, targetTimeHhMm = "07:30"))
    }

    @Test
    fun buildAlertNotificationProducesMorningRainAndHeatAlertsWhenTriggered() {
        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = "Monday",
            classes = sampleClasses,
            hourlyWeather = hotRainyWeather
        )

        val morning = AlertAdvisor.buildAlertPayload(AlertType.MORNING_SUMMARY, facts)
        assertNotNull(morning)
        assertTrue(morning!!.body.contains("1 class", ignoreCase = true))

        val rain = AlertAdvisor.buildAlertPayload(AlertType.RAIN_LEAVE, facts)
        assertNotNull(rain)
        assertTrue(rain!!.body.contains("80%"))

        val heat = AlertAdvisor.buildAlertPayload(AlertType.HEAT_WINDOW, facts)
        assertNotNull(heat)
        assertTrue(heat!!.body.contains("13:00"))
    }

    @Test
    fun rainAndHeatAlertsReturnNullWhenConditionsStayClearAndCool() {
        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = "Monday",
            classes = emptyList(),
            hourlyWeather = mildDryWeather
        )

        assertNotNull(AlertAdvisor.buildAlertPayload(AlertType.MORNING_SUMMARY, facts))
        assertNull(AlertAdvisor.buildAlertPayload(AlertType.RAIN_LEAVE, facts))
        assertNull(AlertAdvisor.buildAlertPayload(AlertType.HEAT_WINDOW, facts))
    }
}
