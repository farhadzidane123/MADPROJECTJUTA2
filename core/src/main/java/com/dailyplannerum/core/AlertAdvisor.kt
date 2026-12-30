package com.dailyplannerum.core

import java.util.Locale

enum class AlertType(
    val defaultTimeHhMm: String,
    val displayTitle: String,
    val description: String
) {
    MORNING_SUMMARY(
        defaultTimeHhMm = "07:30",
        displayTitle = "Morning Daily Summary",
        description = "Daily class count, peak heat risk, and max rain chance."
    ),
    RAIN_LEAVE(
        defaultTimeHhMm = "08:30",
        displayTitle = "Rain-Leave Alert",
        description = "Warns before high-probability campus rain windows (>= 50% or >= 1.0 mm)."
    ),
    HEAT_WINDOW(
        defaultTimeHhMm = "12:00",
        displayTitle = "Heat-Window & Hydration Alert",
        description = "Warns when HIGH/VERY_HIGH heat hours or outdoor exposure reminders occur."
    )
}

data class AlertChannelSetting(
    val enabled: Boolean = false,
    val scheduledTimeHhMm: String
)

data class NotificationAlertPreferences(
    val morningSummary: AlertChannelSetting = AlertChannelSetting(
        enabled = false,
        scheduledTimeHhMm = AlertType.MORNING_SUMMARY.defaultTimeHhMm
    ),
    val rainLeave: AlertChannelSetting = AlertChannelSetting(
        enabled = false,
        scheduledTimeHhMm = AlertType.RAIN_LEAVE.defaultTimeHhMm
    ),
    val heatWindow: AlertChannelSetting = AlertChannelSetting(
        enabled = false,
        scheduledTimeHhMm = AlertType.HEAT_WINDOW.defaultTimeHhMm
    )
) {
    fun settingFor(type: AlertType): AlertChannelSetting = when (type) {
        AlertType.MORNING_SUMMARY -> morningSummary
        AlertType.RAIN_LEAVE -> rainLeave
        AlertType.HEAT_WINDOW -> heatWindow
    }

    fun update(type: AlertType, setting: AlertChannelSetting): NotificationAlertPreferences = when (type) {
        AlertType.MORNING_SUMMARY -> copy(morningSummary = setting)
        AlertType.RAIN_LEAVE -> copy(rainLeave = setting)
        AlertType.HEAT_WINDOW -> copy(heatWindow = setting)
    }

    fun anyEnabled(): Boolean =
        morningSummary.enabled || rainLeave.enabled || heatWindow.enabled
}

data class AlertPayload(
    val type: AlertType,
    val title: String,
    val body: String
)

/**
 * Pure-Kotlin scheduling delay math and alert payload builder for M4-FR1 and M4-FR3.
 */
object AlertAdvisor {

    private const val MINUTES_PER_DAY = 24 * 60

    /**
     * Computes initial delay in minutes until the next occurrence of [targetTimeHhMm].
     * Wraps to the following day if [targetTimeHhMm] is at or before [nowMinutesOfDay].
     */
    fun computeInitialDelayMinutes(
        nowMinutesOfDay: Int,
        targetTimeHhMm: String
    ): Long {
        val targetMinutes = TimetableValidator.parseTimeToMinutes(targetTimeHhMm)
            ?: (7 * 60 + 30)
        val clampedNow = nowMinutesOfDay.coerceIn(0, MINUTES_PER_DAY - 1)
        val diff = targetMinutes - clampedNow
        return if (diff > 0) diff.toLong() else (MINUTES_PER_DAY + diff).toLong()
    }

    /**
     * Evaluates [facts] and returns an [AlertPayload] when [type] should fire, or null if no hazard applies.
     */
    fun buildAlertPayload(
        type: AlertType,
        facts: DailyPlanFacts
    ): AlertPayload? {
        return when (type) {
            AlertType.MORNING_SUMMARY -> {
                val peakHi = facts.peakHeatIndexC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "N/A"
                val classText = if (facts.classes.isEmpty()) {
                    "No classes scheduled"
                } else {
                    "${facts.classes.size} class(es) scheduled"
                }
                AlertPayload(
                    type = type,
                    title = "UM Morning Weather & Schedule",
                    body = "$classText (${facts.dayLabel}). Peak heat risk: ${facts.peakRisk.name} (HI $peakHi), max rain chance ${facts.maxRainProbability}%."
                )
            }

            AlertType.RAIN_LEAVE -> {
                if (facts.rainWindows.isEmpty()) return null
                val firstRain = facts.rainWindows.first()
                AlertPayload(
                    type = type,
                    title = "UM Rain-Leave Advisory",
                    body = "Rain expected from ${firstRain.hourTime} (${firstRain.precipitationProbability}% chance, up to ${facts.maxRainProbability}% today). Leave early via covered walkways."
                )
            }

            AlertType.HEAT_WINDOW -> {
                val hasHighHeat = facts.highHeatHours.isNotEmpty() || facts.peakRisk >= HeatRisk.HIGH
                val hasHydrationReminder = facts.hydrationReminders.isNotEmpty()
                if (!hasHighHeat && !hasHydrationReminder) return null

                val body = if (facts.hydrationReminders.isNotEmpty()) {
                    val firstReminder = facts.hydrationReminders.first()
                    "Outdoor session at ${firstReminder.windowStartTime} (${firstReminder.peakRisk.name} heat). Hydrate by ${firstReminder.remindAtTime} (general info, not medical advice)."
                } else {
                    val firstHot = facts.highHeatHours.firstOrNull()?.hourTime ?: "midday"
                    "Peak heat risk reaches ${facts.peakRisk.name} around $firstHot. Prefer shaded routes and regular water breaks (not medical advice)."
                }
                AlertPayload(
                    type = type,
                    title = "UM Heat-Window Advisory",
                    body = body
                )
            }
        }
    }
}
