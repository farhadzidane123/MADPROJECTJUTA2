package com.dailyplannerum.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM unit tests for Module 6 Commute Planner (M6-FR1 & M6-FR2).
 */
class CommutePlannerTest {

    @Test
    fun compareModes_returnsAllFourModesWithEstimates() {
        val comparison = CommutePlanner.compareModes(3.0)

        assertEquals(4, comparison.options.size)
        assertEquals(
            setOf(CommuteMode.BUS, CommuteMode.RAIL, CommuteMode.WALK, CommuteMode.RIDE),
            comparison.options.map { it.mode }.toSet()
        )
        assertTrue(comparison.options.all { it.isEstimate })
        assertEquals(CommuteMode.WALK, comparison.cheapestMode)
        assertEquals(CommuteMode.WALK, comparison.lowestCo2Mode)
    }

    @Test
    fun compareModes_walkHasZeroCostAndZeroCo2_rideHasHighestCo2() {
        val comparison = CommutePlanner.compareModes(5.0)
        val byMode = comparison.options.associateBy { it.mode }

        val walk = byMode.getValue(CommuteMode.WALK)
        val rail = byMode.getValue(CommuteMode.RAIL)
        val bus = byMode.getValue(CommuteMode.BUS)
        val ride = byMode.getValue(CommuteMode.RIDE)

        assertEquals(0.0, walk.estimatedCostRm, 0.001)
        assertEquals(0, walk.estimatedCo2Grams)
        assertTrue(rail.estimatedCo2Grams < bus.estimatedCo2Grams)
        assertTrue(bus.estimatedCo2Grams < ride.estimatedCo2Grams)
    }

    @Test
    fun compareModes_longerDistanceIncreasesTimeCostAndCo2() {
        val shortTrip = CommutePlanner.compareModes(2.0).options.associateBy { it.mode }
        val longTrip = CommutePlanner.compareModes(8.0).options.associateBy { it.mode }

        assertTrue(
            longTrip.getValue(CommuteMode.RAIL).estimatedCostRm >
                shortTrip.getValue(CommuteMode.RAIL).estimatedCostRm
        )
        assertTrue(
            longTrip.getValue(CommuteMode.RIDE).estimatedCo2Grams >
                shortTrip.getValue(CommuteMode.RIDE).estimatedCo2Grams
        )
        assertTrue(
            longTrip.getValue(CommuteMode.WALK).estimatedMinutes >
                shortTrip.getValue(CommuteMode.WALK).estimatedMinutes
        )
    }

    @Test
    fun compareModes_nonPositiveDistanceReturnsEmpty() {
        val zero = CommutePlanner.compareModes(0.0)
        val negative = CommutePlanner.compareModes(-2.5)

        assertTrue(zero.options.isEmpty())
        assertNull(zero.fastestMode)
        assertTrue(negative.options.isEmpty())
        assertNull(negative.cheapestMode)
    }

    @Test
    fun validateTrip_rejectsInvalidInputsAndAcceptsValidTrip() {
        assertNotNull(CommutePlanner.validateTrip("", "UM", 2.0))
        assertNotNull(CommutePlanner.validateTrip("KL Sentral", "", 2.0))
        assertNotNull(CommutePlanner.validateTrip("UM", "um", 2.0))
        assertNotNull(CommutePlanner.validateTrip("KL Sentral", "UM", 0.0))
        assertNull(CommutePlanner.validateTrip("KL Sentral", "UM", 6.2))
    }

    @Test
    fun upsertSavedTrip_replacesDuplicateRouteAndPlacesNewestFirst() {
        val first = SavedTrip(
            id = "t1",
            label = "LRT to UM",
            origin = "Universiti LRT",
            destination = "UM Central",
            distanceKm = 2.4,
            preferredMode = CommuteMode.BUS
        )
        val duplicate = SavedTrip(
            id = "t2",
            label = "LRT to UM (Updated)",
            origin = "universiti lrt",
            destination = "UM CENTRAL",
            distanceKm = 2.5,
            preferredMode = CommuteMode.WALK
        )

        val updated = CommutePlanner.upsertSavedTrip(listOf(first), duplicate)
        assertEquals(1, updated.size)
        assertEquals("t2", updated.first().id)
        assertEquals(CommuteMode.WALK, updated.first().preferredMode)
    }
}
