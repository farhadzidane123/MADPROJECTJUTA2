package com.dailyplannerum.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyPlanGeneratorTest {

    // MOCK DATA — controlled weather & timetable fixtures for M4-FR2 unit tests
    private val sampleRefills = listOf(
        RefillPoint("refill_arena", "UM Arena Pavilion Water Dispenser", "UM_ARENA"),
        RefillPoint("refill_fsktm", "FSKTM Block A Lobby Water Cooler", "FSKTM")
    )

    private val hotDayWeather = listOf(
        HourlyWeather("2026-12-21T09:00", tempC = 29.0, humidityPercent = 75.0, precipitationMm = 0.0, precipitationProbability = 10),
        HourlyWeather("2026-12-21T13:00", tempC = 34.0, humidityPercent = 75.0, precipitationMm = 0.0, precipitationProbability = 15),
        HourlyWeather("2026-12-21T14:00", tempC = 35.0, humidityPercent = 78.0, precipitationMm = 0.0, precipitationProbability = 20)
    )

    private val rainyDayWeather = listOf(
        HourlyWeather("2026-12-21T09:00", tempC = 27.0, humidityPercent = 82.0, precipitationMm = 0.2, precipitationProbability = 25),
        HourlyWeather("2026-12-21T15:00", tempC = 26.5, humidityPercent = 90.0, precipitationMm = 6.5, precipitationProbability = 85),
        HourlyWeather("2026-12-21T16:00", tempC = 26.0, humidityPercent = 92.0, precipitationMm = 4.0, precipitationProbability = 75)
    )

    private val mildClearWeather = listOf(
        HourlyWeather("2026-12-21T09:00", tempC = 26.0, humidityPercent = 65.0, precipitationMm = 0.0, precipitationProbability = 5),
        HourlyWeather("2026-12-21T10:00", tempC = 27.0, humidityPercent = 65.0, precipitationMm = 0.0, precipitationProbability = 10)
    )

    @Test
    fun hotDayWithOutdoorClassIncludesHeatWarningAndHydrationLeadTime() {
        val classes = listOf(
            ClassEntry("Monday", "09:00", "10:00", "WIA2007", "Mobile App Dev", "FSKTM", isOutdoor = false),
            ClassEntry("Monday", "13:00", "15:00", "WIC2003", "Field Survey", "UM_ARENA", isOutdoor = true)
        )

        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = "Monday",
            classes = classes,
            hourlyWeather = hotDayWeather,
            refillPoints = sampleRefills
        )
        val plan = DailyPlanGenerator.generateTemplate(facts)

        assertTrue(facts.peakRisk >= HeatRisk.HIGH)
        assertEquals(1, facts.outdoorWindows.size)
        assertEquals(PlanSource.TEMPLATE_FALLBACK, plan.source)
        assertTrue(plan.text.contains("13:00"))
        assertTrue(plan.text.contains("15:00"))
        assertTrue(plan.text.contains("12:45"))
        assertTrue(DailyPlanGenerator.verify(plan))
    }

    @Test
    fun rainyDayHighlightsRainWindowsAndProbabilities() {
        val classes = listOf(
            ClassEntry("Monday", "14:00", "16:00", "WIA2005", "Algorithm Design", "FSKTM", isOutdoor = false)
        )

        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = "Monday",
            classes = classes,
            hourlyWeather = rainyDayWeather,
            refillPoints = sampleRefills
        )
        val plan = DailyPlanGenerator.generateTemplate(facts)

        assertEquals(2, facts.rainWindows.size)
        assertEquals(85, facts.maxRainProbability)
        assertTrue(plan.text.contains("15:00"))
        assertTrue(plan.text.contains("85%"))
        assertTrue(DailyPlanGenerator.verify(plan))
    }

    @Test
    fun noOutdoorClassesSkipsOutdoorExposureReminders() {
        val classes = listOf(
            ClassEntry("Monday", "09:00", "11:00", "WIA2007", "Mobile App Dev", "FSKTM", isOutdoor = false)
        )

        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = "Monday",
            classes = classes,
            hourlyWeather = mildClearWeather,
            refillPoints = sampleRefills
        )
        val plan = DailyPlanGenerator.generateTemplate(facts)

        assertTrue(facts.outdoorWindows.isEmpty())
        assertTrue(facts.hydrationReminders.isEmpty())
        assertTrue(plan.text.contains("indoor", ignoreCase = true) || plan.text.contains("no outdoor", ignoreCase = true))
        assertTrue(DailyPlanGenerator.verify(plan))
    }

    @Test
    fun emptyTimetableProducesSafeWeatherOnlySummary() {
        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = "Monday",
            classes = emptyList(),
            hourlyWeather = mildClearWeather,
            refillPoints = sampleRefills
        )
        val plan = DailyPlanGenerator.generateTemplate(facts)

        assertTrue(facts.classes.isEmpty())
        assertTrue(plan.text.contains("No classes", ignoreCase = true))
        assertTrue(DailyPlanGenerator.verify(plan))
    }

    @Test
    fun verifyRejectsInventedTimesInventedNumbersAndPrescriptiveMlVolumes() {
        val classes = listOf(
            ClassEntry("Monday", "09:00", "10:00", "WIA2007", "Mobile App Dev", "FSKTM", isOutdoor = false)
        )
        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = "Monday",
            classes = classes,
            hourlyWeather = mildClearWeather,
            refillPoints = sampleRefills
        )

        val inventedTimePlan = DailyPlan(
            text = "You have WIA2007 from 09:00 to 10:00, and another activity at 14:30.",
            facts = facts,
            source = PlanSource.GEMINI_AI
        )
        assertFalse(DailyPlanGenerator.verify(inventedTimePlan))

        val inventedTempPlan = DailyPlan(
            text = "You have 1 class (WIA2007) at 09:00. Peak temperature reaches 41.5°C today.",
            facts = facts,
            source = PlanSource.GEMINI_AI
        )
        assertFalse(DailyPlanGenerator.verify(inventedTempPlan))

        val prescriptiveVolumePlan = DailyPlan(
            text = "Before WIA2007 at 09:00, drink 500 mL of water.",
            facts = facts,
            source = PlanSource.GEMINI_AI
        )
        assertFalse(DailyPlanGenerator.verify(prescriptiveVolumePlan))
    }

    @Test
    fun resolvePlanAcceptsGroundedAiTextAndFallsBackWhenAiHallucinates() {
        val classes = listOf(
            ClassEntry("Monday", "09:00", "10:00", "WIA2007", "Mobile App Dev", "FSKTM", isOutdoor = false)
        )
        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = "Monday",
            classes = classes,
            hourlyWeather = mildClearWeather,
            refillPoints = sampleRefills
        )
        val peakTemp = facts.peakTempC!!
        val peakHi = facts.peakHeatIndexC!!

        val groundedAi = "You have 1 class today: WIA2007 from 09:00 to 10:00 at FSKTM. " +
            "Conditions stay LOW risk with peak temperature ${peakTemp}°C (heat index ${peakHi}°C) and max rain chance 10%."
        val accepted = DailyPlanGenerator.resolvePlan(facts, groundedAi)
        assertEquals(PlanSource.GEMINI_AI, accepted.source)
        assertTrue(accepted.verificationPassed)

        val hallucinatedAi = "You have WIA2007 at 11:30 with 99% chance of rain."
        val fallback = DailyPlanGenerator.resolvePlan(facts, hallucinatedAi)
        assertEquals(PlanSource.TEMPLATE_FALLBACK, fallback.source)
        assertFalse(fallback.verificationPassed)
        assertTrue(DailyPlanGenerator.verify(fallback))
    }

    @Test
    fun buildPromptExcludesPersonalIdentifiersAndContainsStructuredFacts() {
        val classes = listOf(
            ClassEntry("Monday", "13:00", "15:00", "WIC2003", "Field Survey", "UM_ARENA", isOutdoor = true)
        )
        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = "Monday",
            classes = classes,
            hourlyWeather = hotDayWeather,
            refillPoints = sampleRefills
        )
        val prompt = DailyPlanGenerator.buildPrompt(facts)

        assertFalse(prompt.contains("@siswa.um.edu.my", ignoreCase = true))
        assertFalse(prompt.contains("@um.edu.my", ignoreCase = true))
        assertTrue(prompt.contains("WIC2003"))
        assertTrue(prompt.contains("13:00"))
    }
}
