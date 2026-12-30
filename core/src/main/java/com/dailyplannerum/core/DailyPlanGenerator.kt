package com.dailyplannerum.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class PlanSource {
    GEMINI_AI,
    TEMPLATE_FALLBACK
}

data class RainWindow(
    val hourTime: String,
    val precipitationProbability: Int,
    val precipitationMm: Double
)

data class HighHeatHour(
    val hourTime: String,
    val tempC: Double,
    val heatIndexC: Double,
    val risk: HeatRisk
)

/**
 * Anonymized, pre-computed daily facts passed to the template generator or Gemini model (M4-FR2).
 * Contains zero personal identifiers (no name, email, or student ID).
 */
data class DailyPlanFacts(
    val dayLabel: String,
    val classes: List<ClassEntry>,
    val outdoorWindows: List<ExposureWindow>,
    val hydrationReminders: List<HydrationReminder>,
    val highHeatHours: List<HighHeatHour>,
    val peakTempC: Double?,
    val peakHeatIndexC: Double?,
    val peakRisk: HeatRisk,
    val rainWindows: List<RainWindow>,
    val maxRainProbability: Int,
    val heatSensitivity: HeatSensitivity
)

/**
 * Generated daily plan paired with its underlying [DailyPlanFacts] and verification status (M4-FR2).
 */
data class DailyPlan(
    val text: String,
    val facts: DailyPlanFacts,
    val source: PlanSource,
    val verificationPassed: Boolean = true
)

/**
 * Pure-Kotlin daily plan fact builder, deterministic template generator, prompt builder,
 * and post-generation fact verifier (M4-FR2).
 */
object DailyPlanGenerator {

    const val RAIN_PROBABILITY_THRESHOLD = 50
    const val RAIN_MM_THRESHOLD = 1.0

    private val TIME_TOKEN_REGEX = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)\b""")
    private val NUMBER_TOKEN_REGEX = Regex("""\b\d+(?:\.\d+)?\b""")
    private val PRESCRIPTIVE_VOLUME_REGEX = Regex(
        """\b\d+(?:\.\d+)?\s*(?:ml|milliliters?|millilitres?|liters?|litres?|l)\b""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Aggregates timetable entries, hourly weather, heat risk, and hydration windows into [DailyPlanFacts].
     */
    fun buildFacts(
        dayOfWeek: String?,
        classes: List<ClassEntry>,
        hourlyWeather: List<HourlyWeather>,
        refillPoints: List<RefillPoint> = emptyList(),
        heatSensitivity: HeatSensitivity = HeatSensitivity.NORMAL,
        thresholds: HeatThresholds = HeatThresholds.DEFAULT
    ): DailyPlanFacts {
        val normalizedDay = dayOfWeek?.let { TimetableValidator.normalizeDay(it) ?: it.trim() }
        val filteredClasses = if (normalizedDay.isNullOrBlank()) {
            classes
        } else {
            classes.filter { entry ->
                val entryDay = TimetableValidator.normalizeDay(entry.dayOfWeek) ?: entry.dayOfWeek.trim()
                entryDay.equals(normalizedDay, ignoreCase = true)
            }
        }.sortedBy { TimetableValidator.parseTimeToMinutes(it.startTime) ?: Int.MAX_VALUE }

        val hourlyHeat = HeatCalculator.assessHourly(
            hourly = hourlyWeather,
            thresholds = thresholds,
            sensitivity = heatSensitivity
        )

        val hydrationPlan = HydrationAdvisor.advise(
            classes = filteredClasses,
            hourlyHeat = hourlyHeat,
            refillPoints = refillPoints,
            heatSensitivity = heatSensitivity,
            thresholds = thresholds
        )

        val highHeatHours = hourlyHeat.mapNotNull { item ->
            if (item.heat.risk < HeatRisk.HIGH) return@mapNotNull null
            val hourTime = extractHourTime(item.hourIso) ?: return@mapNotNull null
            HighHeatHour(
                hourTime = hourTime,
                tempC = round1(item.weather.tempC),
                heatIndexC = item.heat.heatIndexC,
                risk = item.heat.risk
            )
        }

        val rainWindows = hourlyWeather.mapNotNull { item ->
            if (
                item.precipitationProbability < RAIN_PROBABILITY_THRESHOLD &&
                item.precipitationMm < RAIN_MM_THRESHOLD
            ) {
                return@mapNotNull null
            }
            val hourTime = extractHourTime(item.hourIso) ?: return@mapNotNull null
            RainWindow(
                hourTime = hourTime,
                precipitationProbability = item.precipitationProbability,
                precipitationMm = round1(item.precipitationMm)
            )
        }

        val peakTempC = hourlyWeather.maxOfOrNull { round1(it.tempC) }
        val peakHeatIndexC = hourlyHeat.maxOfOrNull { it.heat.heatIndexC }
        val peakRisk = hourlyHeat.maxOfOrNull { it.heat.risk } ?: HeatRisk.LOW
        val maxRainProbability = hourlyWeather.maxOfOrNull { it.precipitationProbability } ?: 0

        return DailyPlanFacts(
            dayLabel = normalizedDay?.takeIf { it.isNotBlank() } ?: "Today",
            classes = filteredClasses,
            outdoorWindows = hydrationPlan.windows,
            hydrationReminders = hydrationPlan.reminders,
            highHeatHours = highHeatHours,
            peakTempC = peakTempC,
            peakHeatIndexC = peakHeatIndexC,
            peakRisk = peakRisk,
            rainWindows = rainWindows,
            maxRainProbability = maxRainProbability,
            heatSensitivity = heatSensitivity
        )
    }

    /**
     * Produces a deterministic plain-English daily plan where every number and time comes straight from [facts].
     */
    fun generateTemplate(facts: DailyPlanFacts): DailyPlan {
        val lines = mutableListOf<String>()

        if (facts.classes.isEmpty()) {
            lines.add("- Schedule (${facts.dayLabel}): No classes scheduled today.")
        } else {
            val classSummary = facts.classes.joinToString(", ") { entry ->
                "${entry.courseCode} (${entry.startTime}–${entry.endTime} at ${entry.locationNodeId})"
            }
            lines.add(
                "- Schedule (${facts.dayLabel}): ${facts.classes.size} class(es) scheduled — $classSummary."
            )
        }

        if (facts.classes.isNotEmpty() && facts.outdoorWindows.isEmpty()) {
            lines.add("- Outdoor exposure: All scheduled classes are indoor today (no outdoor exposure windows).")
        } else if (facts.outdoorWindows.isNotEmpty()) {
            val windowSummary = facts.outdoorWindows.joinToString("; ") { window ->
                "${window.startTime}–${window.endTime} (${window.courseCodes.joinToString("/")})"
            }
            if (facts.hydrationReminders.isNotEmpty()) {
                val reminderSummary = facts.hydrationReminders.joinToString("; ") { reminder ->
                    val refillSuffix = reminder.suggestedRefillPoint?.let { " near ${it.name}" } ?: ""
                    "hydrate by ${reminder.remindAtTime}$refillSuffix"
                }
                lines.add("- Outdoor & hydration: Outdoor exposure at $windowSummary; $reminderSummary.")
            } else {
                lines.add("- Outdoor & hydration: Outdoor exposure at $windowSummary under comfortable conditions.")
            }
        }

        if (facts.peakTempC != null && facts.peakHeatIndexC != null) {
            if (facts.highHeatHours.isNotEmpty()) {
                val highTimes = facts.highHeatHours.joinToString(", ") { it.hourTime }
                lines.add(
                    "- Heat advisory: Peak risk is ${facts.peakRisk.name} " +
                        "(peak temp ${formatDecimal(facts.peakTempC)}°C, heat index ${formatDecimal(facts.peakHeatIndexC)}°C) " +
                        "with high-heat hours at $highTimes. Prefer shaded campus walkways."
                )
            } else {
                lines.add(
                    "- Heat advisory: Peak risk is ${facts.peakRisk.name} " +
                        "(peak temp ${formatDecimal(facts.peakTempC)}°C, heat index ${formatDecimal(facts.peakHeatIndexC)}°C)."
                )
            }
        } else {
            lines.add("- Heat advisory: No hourly temperature forecast available.")
        }

        if (facts.rainWindows.isNotEmpty()) {
            val rainRanges = formatRainWindowRanges(facts.rainWindows)
            lines.add(
                "- Rain outlook: Rain expected during $rainRanges (max chance ${facts.maxRainProbability}%). " +
                    "Carry an umbrella and take covered walkways."
            )
        } else {
            lines.add(
                "- Rain outlook: No high-probability rain windows today (max rain chance ${facts.maxRainProbability}%)."
            )
        }

        lines.add("- Disclaimer: General campus planning information only, not medical advice.")

        return DailyPlan(
            text = lines.joinToString("\n"),
            facts = facts,
            source = PlanSource.TEMPLATE_FALLBACK,
            verificationPassed = true
        )
    }

    /**
     * Builds an anonymized structured prompt for Gemini using only [facts].
     */
    fun buildPrompt(facts: DailyPlanFacts): String {
        val sb = StringBuilder()
        sb.appendLine("You are a campus daily planning assistant for Universiti Malaya (UM) students.")
        sb.appendLine("Summarize ONLY the structured facts below into 4 concise bullet points starting with '-'.")
        sb.appendLine("STRICT RULES:")
        sb.appendLine("- Do NOT use numbered lists.")
        sb.appendLine("- NEVER invent or alter any HH:mm time, temperature, heat index, percentage, or rainfall number.")
        sb.appendLine("- NEVER prescribe fluid volumes (do not mention mL or liters) and do not give medical advice.")
        sb.appendLine("- Every number and HH:mm time you write MUST appear verbatim in FACTS below.")
        sb.appendLine()
        sb.appendLine("FACTS:")
        sb.appendLine("Day: ${facts.dayLabel}")
        sb.appendLine("HeatSensitivity: ${facts.heatSensitivity.name}")
        sb.appendLine("ClassCount: ${facts.classes.size}")
        if (facts.classes.isEmpty()) {
            sb.appendLine("Classes: none")
        } else {
            facts.classes.forEach { c ->
                sb.appendLine(
                    "Class: ${c.courseCode} | ${c.title} | ${c.startTime}-${c.endTime} | ${c.locationNodeId} | outdoor=${c.isOutdoor}"
                )
            }
        }
        if (facts.outdoorWindows.isEmpty()) {
            sb.appendLine("OutdoorWindows: none")
        } else {
            facts.outdoorWindows.forEach { w ->
                sb.appendLine(
                    "OutdoorWindow: ${w.startTime}-${w.endTime} | courses=${w.courseCodes.joinToString(",")} | peakRisk=${w.peakRisk} | peakHeatIndexC=${w.peakHeatIndexC}"
                )
            }
        }
        if (facts.hydrationReminders.isNotEmpty()) {
            facts.hydrationReminders.forEach { r ->
                sb.appendLine(
                    "HydrationReminder: remindAt=${r.remindAtTime} | windowStart=${r.windowStartTime} | refill=${r.suggestedRefillPoint?.name ?: "none"}"
                )
            }
        }
        sb.appendLine("PeakRisk: ${facts.peakRisk.name}")
        sb.appendLine("PeakTempC: ${facts.peakTempC?.let { formatDecimal(it) } ?: "N/A"}")
        sb.appendLine("PeakHeatIndexC: ${facts.peakHeatIndexC?.let { formatDecimal(it) } ?: "N/A"}")
        if (facts.highHeatHours.isEmpty()) {
            sb.appendLine("HighHeatHours: none")
        } else {
            facts.highHeatHours.forEach { h ->
                sb.appendLine(
                    "HighHeatHour: ${h.hourTime} | tempC=${formatDecimal(h.tempC)} | heatIndexC=${formatDecimal(h.heatIndexC)} | risk=${h.risk.name}"
                )
            }
        }
        sb.appendLine("MaxRainProbabilityPercent: ${facts.maxRainProbability}")
        if (facts.rainWindows.isEmpty()) {
            sb.appendLine("RainWindows: none")
        } else {
            facts.rainWindows.forEach { r ->
                sb.appendLine(
                    "RainWindow: ${r.hourTime} | probability=${r.precipitationProbability}% | mm=${formatDecimal(r.precipitationMm)}"
                )
            }
        }
        return sb.toString()
    }

    /**
     * Verifies that [plan] contains no prescriptive fluid volumes, no invented HH:mm times,
     * and no numeric claims missing from [plan.facts].
     */
    fun verify(plan: DailyPlan): Boolean = verifyText(plan.text, plan.facts)

    fun verifyText(text: String, facts: DailyPlanFacts): Boolean {
        if (text.isBlank()) return false
        if (PRESCRIPTIVE_VOLUME_REGEX.containsMatchIn(text)) return false

        val allowedTimes = collectAllowedTimes(facts)
        for (match in TIME_TOKEN_REGEX.findAll(text)) {
            val h = match.groupValues[1].toIntOrNull() ?: return false
            val m = match.groupValues[2].toIntOrNull() ?: return false
            val normalized = String.format(Locale.US, "%02d:%02d", h, m)
            if (normalized !in allowedTimes) {
                return false
            }
        }

        // Remove verified HH:mm tokens and known identifier strings (course codes, node IDs, titles)
        // before verifying remaining standalone numbers against facts.
        var sanitized = TIME_TOKEN_REGEX.replace(text, " ")
        for (identifier in collectKnownIdentifiers(facts)) {
            if (identifier.isNotBlank()) {
                sanitized = sanitized.replace(identifier, " ", ignoreCase = true)
            }
        }

        val allowedNumbers = collectAllowedNumbers(facts)
        for (match in NUMBER_TOKEN_REGEX.findAll(sanitized)) {
            val value = match.value.toDoubleOrNull() ?: return false
            val grounded = allowedNumbers.any { allowed -> abs(allowed - value) < 0.05 }
            if (!grounded) {
                return false
            }
        }

        return true
    }

    /**
     * Accepts [candidateAiText] only when [verifyText] passes; otherwise falls back to [generateTemplate].
     */
    fun resolvePlan(facts: DailyPlanFacts, candidateAiText: String?): DailyPlan {
        if (!candidateAiText.isNullOrBlank() && verifyText(candidateAiText, facts)) {
            return DailyPlan(
                text = candidateAiText.trim(),
                facts = facts,
                source = PlanSource.GEMINI_AI,
                verificationPassed = true
            )
        }
        val fallback = generateTemplate(facts)
        return fallback.copy(verificationPassed = candidateAiText.isNullOrBlank())
    }

    private fun collectAllowedTimes(facts: DailyPlanFacts): Set<String> {
        val times = mutableSetOf<String>()
        facts.classes.forEach {
            normalizeTime(it.startTime)?.let(times::add)
            normalizeTime(it.endTime)?.let(times::add)
        }
        facts.outdoorWindows.forEach {
            normalizeTime(it.startTime)?.let(times::add)
            normalizeTime(it.endTime)?.let(times::add)
        }
        facts.hydrationReminders.forEach {
            normalizeTime(it.remindAtTime)?.let(times::add)
            normalizeTime(it.windowStartTime)?.let(times::add)
        }
        facts.highHeatHours.forEach {
            normalizeTime(it.hourTime)?.let(times::add)
        }
        facts.rainWindows.forEach {
            normalizeTime(it.hourTime)?.let(times::add)
        }
        return times
    }

    private fun collectKnownIdentifiers(facts: DailyPlanFacts): List<String> {
        val tokens = mutableSetOf<String>()
        facts.classes.forEach {
            tokens.add(it.courseCode)
            tokens.add(it.title)
            tokens.add(it.locationNodeId)
        }
        facts.outdoorWindows.forEach {
            tokens.addAll(it.courseCodes)
            tokens.addAll(it.locationNodeIds)
        }
        facts.hydrationReminders.forEach { r ->
            r.suggestedRefillPoint?.let {
                tokens.add(it.id)
                tokens.add(it.name)
                tokens.add(it.nodeId)
            }
        }
        return tokens.sortedByDescending { it.length }
    }

    private fun collectAllowedNumbers(facts: DailyPlanFacts): List<Double> {
        val nums = mutableListOf<Double>()
        nums.add(facts.classes.size.toDouble())
        nums.add(facts.classes.count { it.isOutdoor }.toDouble())
        nums.add(facts.classes.count { !it.isOutdoor }.toDouble())
        nums.add(facts.outdoorWindows.size.toDouble())
        nums.add(facts.hydrationReminders.size.toDouble())
        nums.add(facts.highHeatHours.size.toDouble())
        nums.add(facts.rainWindows.size.toDouble())
        facts.peakTempC?.let(nums::add)
        facts.peakHeatIndexC?.let(nums::add)
        facts.outdoorWindows.forEach { w -> w.peakHeatIndexC?.let(nums::add) }
        facts.highHeatHours.forEach { h ->
            nums.add(h.tempC)
            nums.add(h.heatIndexC)
        }
        nums.add(facts.maxRainProbability.toDouble())
        facts.rainWindows.forEach { r ->
            nums.add(r.precipitationProbability.toDouble())
            nums.add(r.precipitationMm)
        }
        return nums
    }

    private fun extractHourTime(hourIso: String): String? {
        val timePart = hourIso.substringAfter('T', missingDelimiterValue = "")
        if (timePart.length < 5) return null
        return normalizeTime(timePart.take(5))
    }

    private fun normalizeTime(raw: String): String? {
        val parts = raw.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    private fun round1(value: Double): Double = (value * 10.0).roundToLong() / 10.0

    private fun formatRainWindowRanges(windows: List<RainWindow>): String {
        val sorted = windows.sortedBy { parseHourOfDay(it.hourTime) ?: Int.MAX_VALUE }
        val ranges = mutableListOf<Pair<String, String>>()
        var start = sorted.first().hourTime
        var prevHour = parseHourOfDay(start)
        var end = start

        for (i in 1 until sorted.size) {
            val current = sorted[i].hourTime
            val currHour = parseHourOfDay(current)
            if (prevHour != null && currHour != null && currHour == prevHour + 1) {
                end = current
                prevHour = currHour
            } else {
                ranges.add(start to end)
                start = current
                end = current
                prevHour = currHour
            }
        }
        ranges.add(start to end)

        val formatted = ranges.map { (s, e) -> if (s == e) s else "$s–$e" }
        return when (formatted.size) {
            1 -> formatted.first()
            2 -> "${formatted[0]} and ${formatted[1]}"
            else -> formatted.dropLast(1).joinToString(", ") + ", and ${formatted.last()}"
        }
    }

    private fun parseHourOfDay(hourTime: String): Int? =
        hourTime.substringBefore(':').toIntOrNull()

    private fun formatDecimal(value: Double): String = String.format(Locale.US, "%.1f", value)
}
