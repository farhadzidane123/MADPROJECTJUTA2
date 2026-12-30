package com.dailyplannerum

import com.dailyplannerum.core.ClassEntry
import com.dailyplannerum.core.DailyPlanGenerator
import com.dailyplannerum.core.HourlyWeather
import com.dailyplannerum.core.PlanSource
import com.dailyplannerum.data.ai.FirebaseGeminiPlanClient
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseGeminiPlanClientTest {

    // MOCK DATA — deterministic fixtures for Gemini client fallback tests
    private val sampleFacts = DailyPlanGenerator.buildFacts(
        dayOfWeek = "Monday",
        classes = listOf(
            ClassEntry("Monday", "09:00", "10:00", "WIA2007", "Mobile App Dev", "FSKTM", isOutdoor = false)
        ),
        hourlyWeather = listOf(
            HourlyWeather("2026-12-21T09:00", tempC = 28.0, humidityPercent = 70.0, precipitationMm = 0.0, precipitationProbability = 15)
        )
    )

    @Test
    fun fallsBackToTemplateWhenFirebaseNotConfigured() = runBlocking {
        val client = FirebaseGeminiPlanClient(
            isFirebaseConfigured = { false },
            aiTextGenerator = { error("Should not call Gemini when Firebase is unconfigured") }
        )

        val result = client.generateDailyPlan(sampleFacts)

        assertEquals(PlanSource.TEMPLATE_FALLBACK, result.plan.source)
        assertTrue(result.plan.verificationPassed)
        assertTrue(result.statusNote.contains("google-services.json", ignoreCase = true))
    }

    @Test
    fun returnsGeminiPlanWhenAiOutputPassesVerification() = runBlocking {
        val hi = sampleFacts.peakHeatIndexC!!
        val client = FirebaseGeminiPlanClient(
            isFirebaseConfigured = { true },
            aiTextGenerator = {
                "- WIA2007 runs 09:00 to 10:00 at FSKTM (1 class).\n" +
                    "- Peak temp is 28.0°C (heat index ${hi}°C) with 15% max rain chance."
            }
        )

        val result = client.generateDailyPlan(sampleFacts)

        assertEquals(PlanSource.GEMINI_AI, result.plan.source)
        assertTrue(result.plan.verificationPassed)
    }

    @Test
    fun fallsBackToTemplateAndFlagsMismatchWhenGeminiInventsNumbers() = runBlocking {
        val client = FirebaseGeminiPlanClient(
            isFirebaseConfigured = { true },
            aiTextGenerator = {
                "- WIA2007 starts at 11:45 with 95% rain probability and 500 mL water."
            }
        )

        val result = client.generateDailyPlan(sampleFacts)

        assertEquals(PlanSource.TEMPLATE_FALLBACK, result.plan.source)
        assertFalse(result.plan.verificationPassed)
        assertTrue(DailyPlanGenerator.verify(result.plan))
    }
}
