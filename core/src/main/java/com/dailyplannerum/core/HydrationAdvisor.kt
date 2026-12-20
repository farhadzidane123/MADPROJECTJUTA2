package com.dailyplannerum.core

import com.umdailyplanner.core.HeatCalculator
import com.umdailyplanner.core.HeatRisk
import com.umdailyplanner.core.HeatThresholds
import com.umdailyplanner.core.HourlyHeatResult

/**
 * A campus water refill station associated with a [NodeId].
 */
data class RefillPoint(
    val id: String,
    val name: String,
    val nodeId: NodeId
)

/**
 * A merged outdoor exposure window derived from one or more outdoor [ClassEntry] items.
 */
data class ExposureWindow(
    val startTime: String,
    val endTime: String,
    val courseCodes: List<String>,
    val locationNodeIds: List<NodeId>,
    val peakRisk: HeatRisk?,
    val peakHeatIndexC: Double?
)

/**
 * A generic hydration reminder scheduled before an outdoor exposure window.
 * Intentionally avoids prescribing specific fluid volumes (non-medical guidance).
 */
data class HydrationReminder(
    val remindAtTime: String,
    val windowStartTime: String,
    val peakRisk: HeatRisk,
    val message: String,
    val suggestedRefillPoint: RefillPoint?
)

data class HydrationPlan(
    val windows: List<ExposureWindow>,
    val reminders: List<HydrationReminder>
)

/**
 * Computes outdoor exposure windows and generic hydration reminders from the user's
 * timetable, hourly heat-risk forecast, and personal [HeatSensitivity] preference (M3-FR2).
 */
object HydrationAdvisor {

    private const val REMINDER_LEAD_MINUTES = 15

    fun advise(
        classes: List<ClassEntry>,
        hourlyHeat: List<HourlyHeatResult>,
        refillPoints: List<RefillPoint> = emptyList(),
        heatSensitivity: HeatSensitivity = HeatSensitivity.NORMAL,
        thresholds: HeatThresholds = HeatThresholds.DEFAULT
    ): HydrationPlan {
        val effectiveHourlyHeat = if (heatSensitivity == HeatSensitivity.NORMAL) {
            hourlyHeat
        } else {
            HeatCalculator.assessHourly(
                hourly = hourlyHeat.map { it.weather },
                thresholds = thresholds,
                sensitivity = heatSensitivity
            )
        }

        val outdoorParsed = classes
            .filter { it.isOutdoor }
            .mapNotNull { entry ->
                val startMin = parseTimeToMinutes(entry.startTime) ?: return@mapNotNull null
                val endMin = parseTimeToMinutes(entry.endTime) ?: return@mapNotNull null
                if (endMin <= startMin) return@mapNotNull null
                ParsedOutdoorClass(entry, startMin, endMin)
            }
            .sortedBy { it.startMin }

        if (outdoorParsed.isEmpty()) {
            return HydrationPlan(windows = emptyList(), reminders = emptyList())
        }

        // Merge overlapping or back-to-back outdoor classes into contiguous exposure windows.
        val merged = mutableListOf<MutableWindow>()
        for (item in outdoorParsed) {
            val last = merged.lastOrNull()
            if (last != null && item.startMin <= last.endMin) {
                if (item.endMin > last.endMin) {
                    last.endMin = item.endMin
                }
                last.courseCodes.add(item.entry.courseCode)
                if (item.entry.locationNodeId !in last.locationNodeIds) {
                    last.locationNodeIds.add(item.entry.locationNodeId)
                }
            } else {
                merged.add(
                    MutableWindow(
                        startMin = item.startMin,
                        endMin = item.endMin,
                        courseCodes = mutableListOf(item.entry.courseCode),
                        locationNodeIds = mutableListOf(item.entry.locationNodeId)
                    )
                )
            }
        }

        val parsedForecast = effectiveHourlyHeat.mapNotNull { hr ->
            val hourMin = parseIsoHourToMinutes(hr.hourIso) ?: return@mapNotNull null
            hourMin to hr
        }

        val windows = mutableListOf<ExposureWindow>()
        val reminders = mutableListOf<HydrationReminder>()

        for (w in merged) {
            val overlappingHours = parsedForecast
                .filter { (hourStartMin, _) ->
                    val hourEndMin = hourStartMin + 60
                    hourStartMin < w.endMin && hourEndMin > w.startMin
                }
                .map { it.second }

            val peakRisk = overlappingHours.maxOfOrNull { it.heat.risk }
            val peakHeatIndexC = overlappingHours.maxOfOrNull { it.heat.heatIndexC }

            val startStr = formatMinutes(w.startMin)
            val endStr = formatMinutes(w.endMin)

            windows.add(
                ExposureWindow(
                    startTime = startStr,
                    endTime = endStr,
                    courseCodes = w.courseCodes.toList(),
                    locationNodeIds = w.locationNodeIds.toList(),
                    peakRisk = peakRisk,
                    peakHeatIndexC = peakHeatIndexC
                )
            )

            if (peakRisk != null && peakRisk >= HeatRisk.MODERATE) {
                val remindMin = (w.startMin - REMINDER_LEAD_MINUTES).coerceAtLeast(0)
                val refill = findRefillPoint(w.locationNodeIds, refillPoints)
                reminders.add(
                    HydrationReminder(
                        remindAtTime = formatMinutes(remindMin),
                        windowStartTime = startStr,
                        peakRisk = peakRisk,
                        message = reminderMessageFor(peakRisk, heatSensitivity),
                        suggestedRefillPoint = refill
                    )
                )
            }
        }

        return HydrationPlan(windows = windows, reminders = reminders)
    }

    /**
     * Simple same-node-or-lookup fallback until CampusGraph distance routing is integrated.
     */
    private fun findRefillPoint(
        windowNodeIds: List<NodeId>,
        refillPoints: List<RefillPoint>
    ): RefillPoint? {
        if (refillPoints.isEmpty()) return null
        return refillPoints.firstOrNull { it.nodeId in windowNodeIds }
            ?: refillPoints.first()
    }

    private fun reminderMessageFor(risk: HeatRisk, sensitivity: HeatSensitivity): String {
        val base = when (risk) {
            HeatRisk.LOW -> "Stay comfortable and keep water handy for your outdoor session."
            HeatRisk.MODERATE -> "Moderate heat expected. Bring a refillable water bottle and take shade breaks."
            HeatRisk.HIGH -> "High heat expected. Take regular water breaks and stay in shaded areas where possible."
            HeatRisk.VERY_HIGH -> "Very high heat expected. Prioritize shade, rest, and frequent water breaks."
        }
        return if (sensitivity == HeatSensitivity.HIGH) {
            "$base (Adjusted earlier for high heat sensitivity.)"
        } else {
            base
        }
    }

    private fun parseTimeToMinutes(hhMm: String): Int? {
        val parts = hhMm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun parseIsoHourToMinutes(hourIso: String): Int? {
        val timePart = hourIso.substringAfter('T', missingDelimiterValue = "")
        if (timePart.isEmpty()) return null
        return parseTimeToMinutes(timePart.take(5))
    }

    private fun formatMinutes(totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return "%02d:%02d".format(h, m)
    }

    private data class ParsedOutdoorClass(
        val entry: ClassEntry,
        val startMin: Int,
        val endMin: Int
    )

    private data class MutableWindow(
        val startMin: Int,
        var endMin: Int,
        val courseCodes: MutableList<String>,
        val locationNodeIds: MutableList<NodeId>
    )
}
