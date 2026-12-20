package com.dailyplannerum.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoParserTest {

    @Test
    fun parseHourly_validPayload_parsesAllFields() {
        val json = """
            {
              "latitude": 3.1209,
              "longitude": 101.6538,
              "timezone": "Asia/Kuala_Lumpur",
              "hourly": {
                "time": ["2026-04-16T08:00", "2026-04-16T14:00"],
                "temperature_2m": [27.5, 34.2],
                "relative_humidity_2m": [80.0, 68.0],
                "precipitation_probability": [15, 65],
                "precipitation": [0.0, 3.4]
              }
            }
        """.trimIndent()

        val result = OpenMeteoParser.parseHourly(json)

        assertEquals(2, result.size)
        assertEquals(
            HourlyWeather("2026-04-16T08:00", 27.5, 80.0, 0.0, 15),
            result[0]
        )
        assertEquals(
            HourlyWeather("2026-04-16T14:00", 34.2, 68.0, 3.4, 65),
            result[1]
        )
    }

    @Test
    fun parseHourly_missingOptionalPrecipitationFields_defaultsToZero() {
        val json = """
            {
              "hourly": {
                "time": ["2026-04-16T09:00"],
                "temperature_2m": [29.0],
                "relative_humidity_2m": [75.0]
              }
            }
        """.trimIndent()

        val result = OpenMeteoParser.parseHourly(json)

        assertEquals(1, result.size)
        assertEquals(0.0, result[0].precipitationMm, 0.0)
        assertEquals(0, result[0].precipitationProbability)
    }

    @Test
    fun parseHourly_emptyArrays_returnsEmptyList() {
        val json = """
            {
              "hourly": {
                "time": [],
                "temperature_2m": [],
                "relative_humidity_2m": []
              }
            }
        """.trimIndent()

        assertTrue(OpenMeteoParser.parseHourly(json).isEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseHourly_missingHourlyObject_throwsIllegalArgumentException() {
        OpenMeteoParser.parseHourly("""{"latitude": 3.1209}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseHourly_malformedJson_throwsIllegalArgumentException() {
        OpenMeteoParser.parseHourly("not json")
    }
}
