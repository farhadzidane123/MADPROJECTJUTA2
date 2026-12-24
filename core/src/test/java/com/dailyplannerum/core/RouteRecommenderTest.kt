package com.dailyplannerum.core

import org.junit.Assert.*
import org.junit.Test

/** M2-FR2/3. MOCK DATA throughout, with no network dependency. */
class RouteRecommenderTest {
    private val graph = MockCampusGraph.graph
    private val start = "FSKTM"
    private val end = "DEWAN_TUNKU_CANSELOR"

    private fun route(condition: RouteCondition, tolerance: WalkingTolerance = WalkingTolerance.MEDIUM) =
        RouteRecommender.recommend(graph, start, end, condition, tolerance)!!

    @Test fun clearChoosesShortest() {
        val result = route(RouteCondition.CLEAR)
        assertEquals(listOf(start, end), result.route.nodeIds)
        assertEquals(400.0, result.route.distanceM, 0.001)
        assertEquals(400.0, result.route.weightedCost, 0.001)
    }

    @Test fun rainChoosesCovered() {
        val result = route(RouteCondition.RAIN)
        assertEquals(listOf(start, "UM_ARENA", end), result.route.nodeIds)
        assertEquals(550.0, result.route.distanceM, 0.001)
        assertEquals(605.0, result.route.weightedCost, 0.001)
        assertTrue(result.reason.contains("90% covered vs 10%"))
        assertTrue(result.reason.contains("150 m extra"))
    }

    @Test fun heatChoosesShaded() {
        val result = route(RouteCondition.HEAT)
        assertEquals(listOf(start, "UM_LIBRARY", end), result.route.nodeIds)
        assertEquals(630.0, result.route.weightedCost, 0.001)
        assertTrue(result.reason.contains("95% shaded vs 10%"))
    }

    @Test fun toleranceChangesHeatChoice() {
        assertEquals(400.0, route(RouteCondition.HEAT, WalkingTolerance.LOW).route.distanceM, 0.001)
        assertEquals(600.0, route(RouteCondition.HEAT, WalkingTolerance.HIGH).route.distanceM, 0.001)
    }

    @Test fun sameStartAndEndIsEmptyWalk() {
        val result = RouteRecommender.recommend(graph, start, start, RouteCondition.RAIN)!!
        assertEquals(listOf(start), result.route.nodeIds)
        assertTrue(result.route.edges.isEmpty())
        assertEquals(0.0, result.route.distanceM, 0.0)
        assertEquals(0.0, result.route.weightedCost, 0.0)
    }

    @Test fun disconnectedDestinationReturnsNull() {
        val disconnected = CampusGraph(graph.landmarks + CampusLandmark("ISOLATED", "Isolated"), graph.edges)
        assertNull(RouteRecommender.recommend(disconnected, start, "ISOLATED", RouteCondition.CLEAR))
    }

    @Test fun unknownEndpointIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            RouteRecommender.recommend(graph, "UNKNOWN", end, RouteCondition.CLEAR)
        }
    }

    @Test fun pathsWorkInReverse() {
        val result = RouteRecommender.recommend(graph, end, start, RouteCondition.RAIN)!!
        assertEquals(listOf(end, "UM_ARENA", start), result.route.nodeIds)
    }

    @Test fun aggregatesSharesByDistance() {
        val unequal = CampusGraph(
            listOf("A", "B", "C").map { CampusLandmark(it, it) },
            listOf(
                CampusEdge("one", "A", "B", 100.0, 1.0, 0.0),
                CampusEdge("two", "B", "C", 300.0, 0.0, 1.0)
            )
        )
        val result = RouteRecommender.recommend(unequal, "A", "C", RouteCondition.CLEAR)!!
        assertEquals(0.25, result.route.coveredShare, 0.001)
        assertEquals(0.75, result.route.shadeLevel, 0.001)
    }

    @Test fun findsImprovementOverFirstDiscoveredRoute() {
        val alternatives = CampusGraph(
            listOf("A", "B", "C", "D").map { CampusLandmark(it, it) },
            listOf(
                CampusEdge("ab", "A", "B", 10.0, 0.0, 0.0),
                CampusEdge("ac", "A", "C", 1.0, 0.0, 0.0),
                CampusEdge("cb", "C", "B", 1.0, 0.0, 0.0),
                CampusEdge("bd", "B", "D", 1.0, 0.0, 0.0)
            )
        )
        val result = RouteRecommender.recommend(alternatives, "A", "D", RouteCondition.CLEAR)!!
        assertEquals(listOf("A", "C", "B", "D"), result.route.nodeIds)
        assertEquals(3.0, result.route.distanceM, 0.001)
    }
}
