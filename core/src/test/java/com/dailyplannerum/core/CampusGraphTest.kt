package com.dailyplannerum.core

import org.junit.Assert.*
import org.junit.Test

/** M2-FR1. All fixtures are MOCK DATA. */
class CampusGraphTest {
    private fun edge(distance: Double = 10.0, cover: Double = 0.5, shade: Double = 0.5) =
        CampusEdge("p", "A", "B", distance, cover, shade)

    @Test fun rejectsInvalidDistances() {
        listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY).forEach {
            assertThrows(IllegalArgumentException::class.java) { edge(distance = it) }
        }
    }

    @Test fun rejectsInvalidShares() {
        listOf(-0.1, 1.1, Double.NaN, Double.POSITIVE_INFINITY).forEach {
            assertThrows(IllegalArgumentException::class.java) { edge(cover = it) }
            assertThrows(IllegalArgumentException::class.java) { edge(shade = it) }
        }
    }

    @Test fun acceptsShareBoundariesAndBothDirections() {
        val path = edge(cover = 0.0, shade = 1.0)
        val graph = CampusGraph(listOf(CampusLandmark("A", "A"), CampusLandmark("B", "B")), listOf(path))
        assertEquals(listOf(path), graph.connections("A"))
        assertEquals(listOf(path), graph.connections("B"))
        assertEquals("A", path.otherEnd("B"))
    }

    @Test fun rejectsUnknownEndpoints() {
        assertThrows(IllegalArgumentException::class.java) {
            CampusGraph(listOf(CampusLandmark("A", "A")), listOf(edge()))
        }
    }

    @Test fun rejectsDuplicateIds() {
        val nodes = listOf(CampusLandmark("A", "A"), CampusLandmark("B", "B"))
        assertThrows(IllegalArgumentException::class.java) { CampusGraph(nodes + nodes.first(), emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { CampusGraph(nodes, listOf(edge(), edge())) }
    }

    @Test fun rejectsBlankLandmarksAndSelfLoops() {
        assertThrows(IllegalArgumentException::class.java) { CampusLandmark("", "A") }
        assertThrows(IllegalArgumentException::class.java) { CampusEdge("p", "A", "A", 10.0, 0.0, 0.0) }
    }

    @Test fun mockGraphContainsExistingTimetableLandmarks() {
        assertTrue(MockCampusGraph.graph.contains("DK1_FSKTM"))
        assertEquals(5, MockCampusGraph.graph.landmarks.size)
    }
}
