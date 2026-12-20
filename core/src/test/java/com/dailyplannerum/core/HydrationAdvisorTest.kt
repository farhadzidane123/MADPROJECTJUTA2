package com.dailyplannerum.core

import com.umdailyplanner.core.HeatCalculator
import com.umdailyplanner.core.HeatRisk
import com.umdailyplanner.core.HourlyHeatResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HydrationAdvisorTest {

    private fun makeHourlyHeat(vararg entries: Triple<String, Double, Double>): List<HourlyHeatResult> {
        val weather = entries.map { (iso, tempC, rh) ->
            HourlyWeather(hourIso = iso, tempC = tempC, humidityPercent = rh, precipitationMm = 0.0)
        }
        return HeatCalculator.assessHourly(weather)
    }

    @Test
    fun noOutdoorClasses_returnsEmptyPlan() {
        val classes = listOf(
            ClassEntry("MON", "09:00", "11:00", "WIA2007", "Mobile App Dev", "FSKTM", isOutdoor = false),
            ClassEntry("MON", "14:00", "16:00", "WIA2001", "Database", "FSKTM", isOutdoor = false)
        )
        val forecast = makeHourlyHeat(
            Triple("2026-04-16T09:00", 30.0, 75.0),
            Triple("2026-04-16T14:00", 34.0, 70.0)
        )

        val plan = HydrationAdvisor.advise(classes, forecast)

        assertTrue(plan.windows.isEmpty())
        assertTrue(plan.reminders.isEmpty())
    }

    @Test
    fun overlappingOutdoorClasses_mergeIntoSingleWindowWithPeakRisk() {
        val classes = listOf(
            ClassEntry("TUE", "10:00", "12:00", "OUT101", "Field Survey A", "PADANG", isOutdoor = true),
            ClassEntry("TUE", "11:30", "13:30", "OUT102", "Field Survey B", "TASIK", isOutdoor = true)
        )
        val forecast = makeHourlyHeat(
            Triple("2026-04-16T10:00", 26.0, 50.0), // LOW
            Triple("2026-04-16T11:00", 31.0, 65.0), // MODERATE
            Triple("2026-04-16T12:00", 33.5, 72.0), // HIGH
            Triple("2026-04-16T13:00", 31.0, 60.0)  // MODERATE
        )
        val refills = listOf(
            RefillPoint("r1", "Tasik Water Cooler", "TASIK")
        )

        val plan = HydrationAdvisor.advise(classes, forecast, refills)

        assertEquals(1, plan.windows.size)
        val window = plan.windows.first()
        assertEquals("10:00", window.startTime)
        assertEquals("13:30", window.endTime)
        assertEquals(listOf("OUT101", "OUT102"), window.courseCodes)
        assertEquals(HeatRisk.HIGH, window.peakRisk)

        assertEquals(1, plan.reminders.size)
        assertEquals("09:45", plan.reminders.first().remindAtTime)
        assertEquals("r1", plan.reminders.first().suggestedRefillPoint?.id)
    }

    @Test
    fun highRiskHourAtClassStart_generatesReminderBeforeStartWithNoMlAmounts() {
        val classes = listOf(
            ClassEntry("WED", "14:00", "15:00", "SPO101", "Outdoor Athletics", "STADIUM", isOutdoor = true)
        )
        val forecast = makeHourlyHeat(
            Triple("2026-04-16T14:00", 34.0, 72.0) // HIGH
        )
        val refills = listOf(
            RefillPoint("r_stad", "Stadium Water Dispenser", "STADIUM")
        )

        val plan = HydrationAdvisor.advise(classes, forecast, refills)

        assertEquals(1, plan.reminders.size)
        val reminder = plan.reminders.first()
        assertEquals("13:45", reminder.remindAtTime)
        assertEquals("14:00", reminder.windowStartTime)
        assertEquals(HeatRisk.HIGH, reminder.peakRisk)
        assertEquals("r_stad", reminder.suggestedRefillPoint?.id)
        assertTrue(!reminder.message.contains("ml", ignoreCase = true))
    }

    @Test
    fun noRefillPoints_stillGeneratesReminderWithNullRefillPoint() {
        val classes = listOf(
            ClassEntry("THU", "13:00", "14:00", "BIO201", "Botany Walk", "RIMBA", isOutdoor = true)
        )
        val forecast = makeHourlyHeat(
            Triple("2026-04-16T13:00", 33.0, 70.0) // HIGH
        )

        val plan = HydrationAdvisor.advise(classes, forecast, refillPoints = emptyList())

        assertEquals(1, plan.reminders.size)
        assertNull(plan.reminders.first().suggestedRefillPoint)
    }

    @Test
    fun classOutsideForecastHours_producesWindowWithNullRiskAndNoReminder() {
        val classes = listOf(
            ClassEntry("FRI", "18:00", "19:30", "EVE101", "Evening Training", "PADANG", isOutdoor = true)
        )
        val forecast = makeHourlyHeat(
            Triple("2026-04-16T08:00", 27.0, 75.0),
            Triple("2026-04-16T12:00", 33.0, 70.0)
        )

        val plan = HydrationAdvisor.advise(classes, forecast)

        assertEquals(1, plan.windows.size)
        assertNull(plan.windows.first().peakRisk)
        assertNull(plan.windows.first().peakHeatIndexC)
        assertTrue(plan.reminders.isEmpty())
    }

    @Test
    fun borderlineWarmHour_triggersReminderOnlyForHighHeatSensitivity() {
        // 28.5C at 70% RH -> Heat Index ~31.1C: LOW under NORMAL (<32C), MODERATE under HIGH (<30C threshold)
        val classes = listOf(
            ClassEntry("MON", "09:00", "10:00", "OUT105", "Morning Drill", "UM_ARENA", isOutdoor = true)
        )
        val forecast = makeHourlyHeat(
            Triple("2026-04-16T09:00", 28.5, 70.0)
        )

        val normalPlan = HydrationAdvisor.advise(
            classes = classes,
            hourlyHeat = forecast,
            heatSensitivity = HeatSensitivity.NORMAL
        )
        val highSensitivityPlan = HydrationAdvisor.advise(
            classes = classes,
            hourlyHeat = forecast,
            heatSensitivity = HeatSensitivity.HIGH
        )
        val lowSensitivityPlan = HydrationAdvisor.advise(
            classes = classes,
            hourlyHeat = forecast,
            heatSensitivity = HeatSensitivity.LOW
        )

        assertEquals(HeatRisk.LOW, normalPlan.windows.first().peakRisk)
        assertTrue(normalPlan.reminders.isEmpty())

        assertEquals(HeatRisk.MODERATE, highSensitivityPlan.windows.first().peakRisk)
        assertEquals(1, highSensitivityPlan.reminders.size)
        assertEquals("08:45", highSensitivityPlan.reminders.first().remindAtTime)
        assertTrue(!highSensitivityPlan.reminders.first().message.contains("ml", ignoreCase = true))

        assertEquals(HeatRisk.LOW, lowSensitivityPlan.windows.first().peakRisk)
        assertTrue(lowSensitivityPlan.reminders.isEmpty())
    }
}
