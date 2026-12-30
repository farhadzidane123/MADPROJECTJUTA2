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
        description = "Daily class schedule, peak heat risk, rain chance, and commute tip."
    ),
    RAIN_LEAVE(
        defaultTimeHhMm = "08:30",
        displayTitle = "Rain and Commute Alert",
        description = "Warns before campus rain windows (>= 50% or >= 1.0 mm) ahead of your classes."
    ),
    HEAT_WINDOW(
        defaultTimeHhMm = "12:00",
        displayTitle = "Heat Window Alert",
        description = "Warns when HIGH or VERY_HIGH heat hours are forecast on campus."
    ),
    HYDRATION_REMINDER(
        defaultTimeHhMm = "11:45",
        displayTitle = "Hydration Reminder",
        description = "Reminds you before outdoor classes or hot midday windows, with nearest refill point."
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
    ),
    val hydrationReminder: AlertChannelSetting = AlertChannelSetting(
        enabled = false,
        scheduledTimeHhMm = AlertType.HYDRATION_REMINDER.defaultTimeHhMm
    )
) {
    fun settingFor(type: AlertType): AlertChannelSetting = when (type) {
        AlertType.MORNING_SUMMARY -> morningSummary
        AlertType.RAIN_LEAVE -> rainLeave
        AlertType.HEAT_WINDOW -> heatWindow
        AlertType.HYDRATION_REMINDER -> hydrationReminder
    }

    fun update(type: AlertType, setting: AlertChannelSetting): NotificationAlertPreferences = when (type) {
        AlertType.MORNING_SUMMARY -> copy(morningSummary = setting)
        AlertType.RAIN_LEAVE -> copy(rainLeave = setting)
        AlertType.HEAT_WINDOW -> copy(heatWindow = setting)
        AlertType.HYDRATION_REMINDER -> copy(hydrationReminder = setting)
    }

    fun anyEnabled(): Boolean =
        morningSummary.enabled || rainLeave.enabled || heatWindow.enabled || hydrationReminder.enabled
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
    const val DEFAULT_COMMUTE_LEAD_MINUTES = 30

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
     * Computes a schedule-aware trigger time (HH:mm) when class or hydration timing applies,
     * falling back to [configuredTimeHhMm] otherwise.
     */
    fun computeSmartTriggerTimeHhMm(
        type: AlertType,
        configuredTimeHhMm: String,
        facts: DailyPlanFacts,
        commuteLeadMinutes: Int = DEFAULT_COMMUTE_LEAD_MINUTES
    ): String {
        return when (type) {
            AlertType.HYDRATION_REMINDER -> {
                facts.hydrationReminders.firstOrNull()?.remindAtTime ?: configuredTimeHhMm
            }
            AlertType.RAIN_LEAVE -> {
                val firstClass = facts.classes.firstOrNull()
                val firstClassMinutes = firstClass?.let { TimetableValidator.parseTimeToMinutes(it.startTime) }
                if (firstClassMinutes != null && facts.rainWindows.isNotEmpty()) {
                    val triggerMinutes = (firstClassMinutes - commuteLeadMinutes).coerceAtLeast(0)
                    formatMinutesToHhMm(triggerMinutes)
                } else {
                    configuredTimeHhMm
                }
            }
            AlertType.MORNING_SUMMARY,
            AlertType.HEAT_WINDOW -> configuredTimeHhMm
        }
    }

    /**
     * Evaluates [facts] and [preferences] and returns an [AlertPayload] when [type] should fire,
     * or null if no hazard applies.
     */
    fun buildAlertPayload(
        type: AlertType,
        facts: DailyPlanFacts,
        preferences: UserPreferences = UserPreferences()
    ): AlertPayload? {
        return when (type) {
            AlertType.MORNING_SUMMARY -> {
                val peakHi = facts.peakHeatIndexC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "N/A"
                val scheduleText = if (facts.classes.isEmpty()) {
                    "No classes scheduled (${facts.dayLabel})."
                } else {
                    val first = facts.classes.first()
                    "${facts.classes.size} class(es) on ${facts.dayLabel}, starting at ${first.startTime} (${first.locationNodeId})."
                }
                val commuteTip = buildMorningCommuteTip(facts, preferences.usualTransport)
                val bodyParts = listOfNotNull(
                    scheduleText,
                    "Peak heat: ${facts.peakRisk.name} (HI $peakHi), max rain chance ${facts.maxRainProbability}%.",
                    commuteTip
                )
                AlertPayload(
                    type = type,
                    title = "UM Morning Weather & Schedule",
                    body = bodyParts.joinToString(" ")
                )
            }

            AlertType.RAIN_LEAVE -> {
                if (facts.rainWindows.isEmpty()) return null
                val firstRain = facts.rainWindows.first()
                val firstClass = facts.classes.firstOrNull()
                val classContext = if (firstClass != null) {
                    "Before your ${firstClass.startTime} class at ${firstClass.locationNodeId}, "
                } else {
                    ""
                }
                val transportAdvice = when (preferences.usualTransport) {
                    UsualTransport.WALK -> "leave early and use covered walkways."
                    UsualTransport.CAMPUS_BUS -> "allow extra buffer time for campus bus delays."
                    UsualTransport.PUBLIC_TRANSIT -> "allow extra time for wet weather transit and carry an umbrella."
                    UsualTransport.CAR_OR_BIKE -> "expect slower traffic and wet roads around campus."
                }
                AlertPayload(
                    type = type,
                    title = "UM Rain & Commute Advisory",
                    body = "Rain expected from ${firstRain.hourTime} (${firstRain.precipitationProbability}% chance, up to ${facts.maxRainProbability}% today). ${classContext}${transportAdvice.replaceFirstChar { if (classContext.isEmpty()) it.uppercase() else it.lowercase() }}"
                )
            }

            AlertType.HEAT_WINDOW -> {
                val hasHighHeat = facts.highHeatHours.isNotEmpty() || facts.peakRisk >= HeatRisk.HIGH
                val hasHydrationReminder = facts.hydrationReminders.isNotEmpty()
                if (!hasHighHeat && !hasHydrationReminder) return null

                val body = if (facts.hydrationReminders.isNotEmpty()) {
                    val firstReminder = facts.hydrationReminders.first()
                    val refillText = firstReminder.suggestedRefillPoint?.let { " Nearest refill: ${it.name}." } ?: ""
                    "Outdoor session at ${firstReminder.windowStartTime} (${firstReminder.peakRisk.name} heat). Hydrate by ${firstReminder.remindAtTime}.$refillText General info, not medical advice."
                } else {
                    val firstHot = facts.highHeatHours.firstOrNull()?.hourTime ?: "midday"
                    "Peak heat risk reaches ${facts.peakRisk.name} around $firstHot. Prefer shaded routes and regular water breaks (general info, not medical advice)."
                }
                AlertPayload(
                    type = type,
                    title = "UM Heat Window Advisory",
                    body = body
                )
            }

            AlertType.HYDRATION_REMINDER -> {
                val firstReminder = facts.hydrationReminders.firstOrNull()
                if (firstReminder != null) {
                    val refillText = firstReminder.suggestedRefillPoint?.let { " Nearest refill: ${it.name}." } ?: ""
                    AlertPayload(
                        type = type,
                        title = "UM Hydration Reminder",
                        body = "Outdoor class at ${firstReminder.windowStartTime} (${firstReminder.peakRisk.name} heat). Drink water by ${firstReminder.remindAtTime}.$refillText General info, not medical advice."
                    )
                } else if (facts.classes.isNotEmpty() && facts.peakRisk >= HeatRisk.HIGH) {
                    val firstHot = facts.highHeatHours.firstOrNull()?.hourTime ?: "midday"
                    AlertPayload(
                        type = type,
                        title = "UM Hydration Reminder",
                        body = "Heat risk reaches ${facts.peakRisk.name} around $firstHot. Refill your water bottle between classes (general info, not medical advice)."
                    )
                } else {
                    null
                }
            }
        }
    }

    private fun buildMorningCommuteTip(
        facts: DailyPlanFacts,
        transport: UsualTransport
    ): String? {
        return when {
            facts.rainWindows.isNotEmpty() -> when (transport) {
                UsualTransport.WALK -> "Pack an umbrella and use covered walkways."
                UsualTransport.CAMPUS_BUS, UsualTransport.PUBLIC_TRANSIT -> "Allow extra buffer time for wet weather transit."
                UsualTransport.CAR_OR_BIKE -> "Expect slower traffic in the rain."
            }
            facts.peakRisk >= HeatRisk.HIGH -> when (transport) {
                UsualTransport.WALK -> "Prefer shaded walkways and carry water."
                UsualTransport.CAMPUS_BUS, UsualTransport.PUBLIC_TRANSIT -> "Carry water for your walk from the stop."
                UsualTransport.CAR_OR_BIKE -> "Bring water for outdoor walks between buildings."
            }
            else -> null
        }
    }

    private fun formatMinutesToHhMm(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        val hours = clamped / 60
        val minutes = clamped % 60
        return String.format(Locale.US, "%02d:%02d", hours, minutes)
    }
}
