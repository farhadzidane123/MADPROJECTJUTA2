package com.dailyplannerum.core

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Supported commute modes for Module 6 (M6-FR1).
 */
enum class CommuteMode(val displayName: String) {
    BUS("Bus"),
    RAIL("Rail (LRT/MRT)"),
    WALK("Walk"),
    RIDE("Ride (E-hailing / Car)")
}

/**
 * Estimated commute comparison result for a single transport mode (M6-FR1).
 * All time, cost, and CO2 figures are estimates based on mock/assumed UM-area averages.
 */
data class CommuteOption(
    val mode: CommuteMode,
    val estimatedMinutes: Int,
    val estimatedCostRm: Double,
    val estimatedCo2Grams: Int,
    val summary: String,
    val isEstimate: Boolean = true
)

/**
 * Full comparison output for a commute distance (M6-FR1).
 */
data class CommuteComparison(
    val distanceKm: Double,
    val options: List<CommuteOption>,
    val fastestMode: CommuteMode?,
    val cheapestMode: CommuteMode?,
    val lowestCo2Mode: CommuteMode?,
    val assumptionsNote: String
)

/**
 * A frequent commute trip saved by the user (M6-FR2).
 */
data class SavedTrip(
    val id: String,
    val label: String,
    val origin: String,
    val destination: String,
    val distanceKm: Double,
    val preferredMode: CommuteMode = CommuteMode.BUS
)

/**
 * Preset UM-area commute route for quick selection (M6-FR1).
 * // MOCK DATA — approximate distances for demonstration.
 */
data class CommutePreset(
    val label: String,
    val origin: String,
    val destination: String,
    val distanceKm: Double
)

/**
 * Pure-Kotlin commute comparison and saved-trip helper for Module 6 (M6-FR1 & M6-FR2).
 *
 * // MOCK DATA: Speeds, fares (RM), and emission factors (g CO2/km) are approximate
 * Klang Valley / UM-area planning estimates and must be labelled as estimates in the UI.
 */
object CommutePlanner {

    // MOCK DATA: Estimated average speeds (km/h) including typical wait/boarding overhead.
    private const val BUS_SPEED_KMH = 18.0
    private const val BUS_WAIT_MINUTES = 10
    private const val RAIL_SPEED_KMH = 30.0
    private const val RAIL_WAIT_MINUTES = 8
    private const val WALK_SPEED_KMH = 4.5
    private const val RIDE_SPEED_KMH = 26.0
    private const val RIDE_WAIT_MINUTES = 5

    // MOCK DATA: Estimated fares (MYR) for Klang Valley / UM area.
    private const val BUS_FLAT_FARE_RM = 1.00
    private const val RAIL_BASE_FARE_RM = 1.20
    private const val RAIL_PER_KM_RM = 0.25
    private const val RIDE_BASE_FARE_RM = 4.00
    private const val RIDE_PER_KM_RM = 1.40

    // MOCK DATA: Estimated lifecycle/tailpipe emissions (grams CO2 per passenger-km).
    private const val BUS_CO2_G_PER_KM = 82.0
    private const val RAIL_CO2_G_PER_KM = 41.0
    private const val WALK_CO2_G_PER_KM = 0.0
    private const val RIDE_CO2_G_PER_KM = 171.0

    const val ASSUMPTIONS_NOTE: String =
        "Estimates only (mock UM-area averages): Bus RM1.00 flat (~82 g CO2/km), " +
            "Rail RM1.20 + RM0.25/km (~41 g CO2/km), Walk RM0 (0 g CO2/km), " +
            "Ride RM4.00 + RM1.40/km (~171 g CO2/km)."

    // MOCK DATA: Common UM-area commute presets for quick testing and demo.
    val UM_PRESETS: List<CommutePreset> = listOf(
        CommutePreset(
            label = "Universiti LRT -> UM",
            origin = "KL Gateway - Universiti LRT",
            destination = "UM Central (FSKTM)",
            distanceKm = 2.4
        ),
        CommutePreset(
            label = "Phileo Damansara MRT -> UM",
            origin = "Phileo Damansara MRT",
            destination = "UM Central (FSKTM)",
            distanceKm = 3.6
        ),
        CommutePreset(
            label = "Mid Valley -> UM",
            origin = "Mid Valley KTM",
            destination = "UM Central (FSKTM)",
            distanceKm = 4.5
        ),
        CommutePreset(
            label = "KL Sentral -> UM",
            origin = "KL Sentral",
            destination = "UM Central (FSKTM)",
            distanceKm = 6.2
        )
    )

    /**
     * Compares Bus, Rail, Walk, and Ride for a given [distanceKm] (M6-FR1).
     * Returns an empty option list if [distanceKm] is not positive or not finite.
     */
    fun compareModes(distanceKm: Double): CommuteComparison {
        if (!distanceKm.isFinite() || distanceKm <= 0.0) {
            return CommuteComparison(
                distanceKm = 0.0,
                options = emptyList(),
                fastestMode = null,
                cheapestMode = null,
                lowestCo2Mode = null,
                assumptionsNote = ASSUMPTIONS_NOTE
            )
        }

        val busMinutes = max(1, ((distanceKm / BUS_SPEED_KMH) * 60.0).roundToInt() + BUS_WAIT_MINUTES)
        val railMinutes = max(1, ((distanceKm / RAIL_SPEED_KMH) * 60.0).roundToInt() + RAIL_WAIT_MINUTES)
        val walkMinutes = max(1, ((distanceKm / WALK_SPEED_KMH) * 60.0).roundToInt())
        val rideMinutes = max(1, ((distanceKm / RIDE_SPEED_KMH) * 60.0).roundToInt() + RIDE_WAIT_MINUTES)

        val busCost = roundToTwoDecimals(BUS_FLAT_FARE_RM)
        val railCost = roundToTwoDecimals(RAIL_BASE_FARE_RM + (distanceKm * RAIL_PER_KM_RM))
        val walkCost = 0.0
        val rideCost = roundToTwoDecimals(RIDE_BASE_FARE_RM + (distanceKm * RIDE_PER_KM_RM))

        val busCo2 = (distanceKm * BUS_CO2_G_PER_KM).roundToInt()
        val railCo2 = (distanceKm * RAIL_CO2_G_PER_KM).roundToInt()
        val walkCo2 = (distanceKm * WALK_CO2_G_PER_KM).roundToInt()
        val rideCo2 = (distanceKm * RIDE_CO2_G_PER_KM).roundToInt()

        val options = listOf(
            CommuteOption(
                mode = CommuteMode.BUS,
                estimatedMinutes = busMinutes,
                estimatedCostRm = busCost,
                estimatedCo2Grams = busCo2,
                summary = "Low flat fare; includes ~$BUS_WAIT_MINUTES min estimated wait."
            ),
            CommuteOption(
                mode = CommuteMode.RAIL,
                estimatedMinutes = railMinutes,
                estimatedCostRm = railCost,
                estimatedCo2Grams = railCo2,
                summary = "Low emissions and steady travel time; includes ~$RAIL_WAIT_MINUTES min wait."
            ),
            CommuteOption(
                mode = CommuteMode.WALK,
                estimatedMinutes = walkMinutes,
                estimatedCostRm = walkCost,
                estimatedCo2Grams = walkCo2,
                summary = "Zero cost and zero emissions; best for shorter trips in cool weather."
            ),
            CommuteOption(
                mode = CommuteMode.RIDE,
                estimatedMinutes = rideMinutes,
                estimatedCostRm = rideCost,
                estimatedCo2Grams = rideCo2,
                summary = "Door-to-door convenience, but highest estimated cost and CO2."
            )
        )

        val fastest = options.minByOrNull { it.estimatedMinutes }?.mode
        val cheapest = options.minByOrNull { it.estimatedCostRm }?.mode
        val lowestCo2 = options.minByOrNull { it.estimatedCo2Grams }?.mode

        return CommuteComparison(
            distanceKm = roundToTwoDecimals(distanceKm),
            options = options,
            fastestMode = fastest,
            cheapestMode = cheapest,
            lowestCo2Mode = lowestCo2,
            assumptionsNote = ASSUMPTIONS_NOTE
        )
    }

    /**
     * Validates a candidate frequent trip before saving (M6-FR2).
     * Returns an error message, or null when valid.
     */
    fun validateTrip(
        origin: String,
        destination: String,
        distanceKm: Double
    ): String? {
        if (origin.trim().isEmpty()) {
            return "Origin is required."
        }
        if (destination.trim().isEmpty()) {
            return "Destination is required."
        }
        if (origin.trim().equals(destination.trim(), ignoreCase = true)) {
            return "Origin and destination must be different."
        }
        if (!distanceKm.isFinite() || distanceKm <= 0.0 || distanceKm > 100.0) {
            return "Distance must be between 0.1 and 100 km."
        }
        return null
    }

    /**
     * Inserts or updates a frequent trip in [existing], avoiding duplicate origin/destination pairs (M6-FR2).
     */
    fun upsertSavedTrip(existing: List<SavedTrip>, candidate: SavedTrip): List<SavedTrip> {
        val cleaned = existing.filterNot {
            it.id == candidate.id ||
                (it.origin.equals(candidate.origin, ignoreCase = true) &&
                    it.destination.equals(candidate.destination, ignoreCase = true))
        }
        return listOf(candidate) + cleaned
    }

    private fun roundToTwoDecimals(value: Double): Double {
        return (value * 100.0).roundToInt() / 100.0
    }
}
