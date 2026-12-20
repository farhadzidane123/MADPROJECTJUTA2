package com.dailyplannerum.core

/**
 * Walking tolerance preference for routing and daily plans (M1-FR3).
 */
enum class WalkingTolerance {
    LOW,
    MEDIUM,
    HIGH
}

/**
 * Usual campus transport mode preference (M1-FR3).
 */
enum class UsualTransport {
    WALK,
    CAMPUS_BUS,
    CAR_OR_BIKE,
    PUBLIC_TRANSIT
}

/**
 * Heat sensitivity preference (M1-FR3). HIGH corresponds to "I get hot easily".
 */
enum class HeatSensitivity {
    LOW,
    NORMAL,
    HIGH
}

/**
 * Minimal user preferences stored for the app only (M1-FR3, PDPA-compliant).
 * No name, faculty, year, or health fields.
 */
data class UserPreferences(
    val walkingTolerance: WalkingTolerance = WalkingTolerance.MEDIUM,
    val usualTransport: UsualTransport = UsualTransport.WALK,
    val heatSensitivity: HeatSensitivity = HeatSensitivity.NORMAL
)

/**
 * A single per-line validation or parsing error from CSV import (M1-FR2).
 */
data class TimetableParseError(
    val lineNumber: Int,
    val message: String
)

/**
 * Result of parsing a timetable CSV: valid entries plus any per-line errors (M1-FR2).
 */
data class TimetableParseResult(
    val entries: List<ClassEntry>,
    val errors: List<TimetableParseError>
)

/**
 * Validation helpers for M1 timetable entries and UM email addresses.
 * Uses plain Int minutes to stay compatible with minSdk 24 without java.time desugaring.
 */
object TimetableValidator {

    val VALID_DAYS: List<String> = listOf(
        "Monday",
        "Tuesday",
        "Wednesday",
        "Thursday",
        "Friday",
        "Saturday",
        "Sunday"
    )

    private val DAY_LOOKUP: Map<String, String> = VALID_DAYS.associateBy { it.lowercase() }
    private val TIME_REGEX = Regex("""^([01]\d|2[0-3]):([0-5]\d)$""")
    private val UM_EMAIL_DOMAINS = setOf("siswa.um.edu.my", "um.edu.my")

    /**
     * Normalizes a day string (e.g. "monday" -> "Monday") or returns null if invalid.
     */
    fun normalizeDay(day: String): String? = DAY_LOOKUP[day.trim().lowercase()]

    /**
     * Parses an "HH:mm" 24-hour time string into minutes since midnight, or null if invalid.
     */
    fun parseTimeToMinutes(time: String): Int? {
        val match = TIME_REGEX.matchEntire(time.trim()) ?: return null
        val hours = match.groupValues[1].toInt()
        val minutes = match.groupValues[2].toInt()
        return hours * 60 + minutes
    }

    /**
     * Validates a single [ClassEntry] and returns a list of human-readable error messages.
     */
    fun validate(entry: ClassEntry): List<String> {
        val errors = mutableListOf<String>()

        if (normalizeDay(entry.dayOfWeek) == null) {
            errors.add("Invalid dayOfWeek '${entry.dayOfWeek}'. Expected Monday–Sunday.")
        }

        val startMin = parseTimeToMinutes(entry.startTime)
        if (startMin == null) {
            errors.add("Invalid startTime '${entry.startTime}'. Expected HH:mm (24-hour).")
        }

        val endMin = parseTimeToMinutes(entry.endTime)
        if (endMin == null) {
            errors.add("Invalid endTime '${entry.endTime}'. Expected HH:mm (24-hour).")
        }

        if (startMin != null && endMin != null && startMin >= endMin) {
            errors.add("startTime (${entry.startTime}) must be before endTime (${entry.endTime}).")
        }

        if (entry.courseCode.isBlank()) {
            errors.add("courseCode must not be blank.")
        }

        if (entry.title.isBlank()) {
            errors.add("title must not be blank.")
        }

        if (entry.locationNodeId.isBlank()) {
            errors.add("locationNodeId must not be blank.")
        }

        return errors
    }

    /**
     * Client-side check for accepted UM email domains (M1-FR1).
     */
    fun isValidUmEmail(email: String): Boolean {
        val trimmed = email.trim().lowercase()
        val parts = trimmed.split("@")
        if (parts.size != 2) return false
        val localPart = parts[0]
        val domain = parts[1]
        if (localPart.isBlank() || localPart.contains(" ")) return false
        return domain in UM_EMAIL_DOMAINS
    }
}

/**
 * Pure-Kotlin CSV parser for student timetables (M1-FR2).
 * Handles UTF-8 BOM, blank lines, quoted fields containing commas, and per-line errors.
 */
object TimetableCsvParser {

    val EXPECTED_HEADERS: List<String> = listOf(
        "dayofweek",
        "starttime",
        "endtime",
        "coursecode",
        "title",
        "locationnodeid",
        "isoutdoor"
    )

    fun parseCsv(csvContent: String): TimetableParseResult {
        val cleaned = csvContent.removePrefix("\uFEFF")
        val rawLines = cleaned.split(Regex("""\r?\n"""))

        val entries = mutableListOf<ClassEntry>()
        val errors = mutableListOf<TimetableParseError>()
        val seenKeys = mutableSetOf<String>()

        var headerChecked = false

        for (index in rawLines.indices) {
            val lineNumber = index + 1
            val rawLine = rawLines[index]
            if (rawLine.isBlank()) {
                continue
            }

            val fields = parseCsvLine(rawLine)
            if (fields == null) {
                errors.add(TimetableParseError(lineNumber, "Malformed CSV quotes."))
                continue
            }

            if (!headerChecked) {
                headerChecked = true
                val normalizedHeader = fields.map { it.trim().lowercase() }
                if (normalizedHeader != EXPECTED_HEADERS) {
                    errors.add(
                        TimetableParseError(
                            lineNumber,
                            "Invalid header. Expected: dayOfWeek,startTime,endTime,courseCode,title,locationNodeId,isOutdoor"
                        )
                    )
                    return TimetableParseResult(entries = emptyList(), errors = errors)
                }
                continue
            }

            if (fields.size != EXPECTED_HEADERS.size) {
                errors.add(
                    TimetableParseError(
                        lineNumber,
                        "Expected ${EXPECTED_HEADERS.size} columns, found ${fields.size}."
                    )
                )
                continue
            }

            val rawDay = fields[0].trim()
            val startTime = fields[1].trim()
            val endTime = fields[2].trim()
            val courseCode = fields[3].trim()
            val title = fields[4].trim()
            val locationNodeId = fields[5].trim()
            val rawOutdoor = fields[6].trim().lowercase()

            val isOutdoor = when (rawOutdoor) {
                "true" -> true
                "false" -> false
                else -> {
                    errors.add(
                        TimetableParseError(
                            lineNumber,
                            "Invalid isOutdoor value '${fields[6].trim()}'. Expected true or false."
                        )
                    )
                    continue
                }
            }

            val normalizedDay = TimetableValidator.normalizeDay(rawDay) ?: rawDay
            val entry = ClassEntry(
                dayOfWeek = normalizedDay,
                startTime = startTime,
                endTime = endTime,
                courseCode = courseCode,
                title = title,
                locationNodeId = locationNodeId,
                isOutdoor = isOutdoor
            )

            val validationErrors = TimetableValidator.validate(entry)
            if (validationErrors.isNotEmpty()) {
                errors.add(TimetableParseError(lineNumber, validationErrors.joinToString(" ")))
                continue
            }

            val dedupeKey = "${normalizedDay.lowercase()}|$startTime|$endTime|${courseCode.lowercase()}"
            if (!seenKeys.add(dedupeKey)) {
                errors.add(
                    TimetableParseError(
                        lineNumber,
                        "Duplicate class entry for $courseCode on $normalizedDay ($startTime-$endTime)."
                    )
                )
                continue
            }

            entries.add(entry)
        }

        if (!headerChecked) {
            errors.add(TimetableParseError(1, "CSV file is empty."))
        }

        return TimetableParseResult(entries = entries, errors = errors)
    }

    /**
     * Parses a single RFC-4180 CSV line supporting quoted fields with commas and escaped quotes.
     * Returns null if a quoted field is not closed.
     */
    internal fun parseCsvLine(line: String): List<String>? {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < line.length) {
            val ch = line[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    current.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        result.add(current.toString())
                        current.clear()
                    }
                    else -> current.append(ch)
                }
            }
            i++
        }

        if (inQuotes) return null
        result.add(current.toString())
        return result
    }
}
