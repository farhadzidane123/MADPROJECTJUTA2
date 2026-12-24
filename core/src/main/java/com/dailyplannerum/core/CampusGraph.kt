package com.dailyplannerum.core

data class CampusLandmark(val id: NodeId, val name: String) {
    init {
        require(id.isNotBlank() && name.isNotBlank()) { "Landmark ID and name are required" }
    }
}

/** An undirected walking connection. Shares are fractions from 0 to 1. */
data class CampusEdge(
    val id: String,
    val from: NodeId,
    val to: NodeId,
    val distanceM: Double,
    val coveredShare: Double,
    val shadeLevel: Double
) {
    init {
        require(id.isNotBlank()) { "Path ID is required" }
        require(from.isNotBlank() && to.isNotBlank() && from != to) { "Distinct endpoints are required" }
        require(distanceM.isFinite() && distanceM > 0) { "Distance must be finite and positive" }
        require(coveredShare in 0.0..1.0) { "Covered share must be between 0 and 1" }
        require(shadeLevel in 0.0..1.0) { "Shade level must be between 0 and 1" }
    }

    fun otherEnd(nodeId: NodeId): NodeId {
        require(nodeId == from || nodeId == to) { "Node is not on this path" }
        return if (nodeId == from) to else from
    }
}

/** Graph snapshot. Isolated landmarks are allowed. */
class CampusGraph(landmarks: List<CampusLandmark>, edges: List<CampusEdge>) {
    val landmarks = landmarks.toList()
    val edges = edges.toList()
    private val nodeIds = this.landmarks.map { it.id }.toSet()
    private val adjacency: Map<NodeId, List<CampusEdge>>

    init {
        require(nodeIds.size == this.landmarks.size) { "Landmark IDs must be unique" }
        require(this.edges.map { it.id }.toSet().size == this.edges.size) { "Path IDs must be unique" }
        require(this.edges.all { it.from in nodeIds && it.to in nodeIds }) { "Unknown path endpoint" }
        adjacency = nodeIds.associateWith { node -> this.edges.filter { it.from == node || it.to == node } }
    }

    fun contains(nodeId: NodeId): Boolean = nodeId in nodeIds

    fun connections(nodeId: NodeId): List<CampusEdge> = adjacency[nodeId].orEmpty()
}

/** MOCK DATA: all connections, distances, shade and cover are invented, not surveyed. */
object MockCampusGraph {
    val graph = CampusGraph(
        landmarks = listOf(
            CampusLandmark("FSKTM", "FSKTM"),
            CampusLandmark("DK1_FSKTM", "FSKTM Lecture Hall"),
            CampusLandmark("UM_ARENA", "UM Arena"),
            CampusLandmark("DEWAN_TUNKU_CANSELOR", "Dewan Tunku Canselor"),
            CampusLandmark("UM_LIBRARY", "UM Library")
        ),
        edges = listOf(
            CampusEdge("direct", "FSKTM", "DEWAN_TUNKU_CANSELOR", 400.0, 0.1, 0.1),
            CampusEdge("covered_1", "FSKTM", "UM_ARENA", 275.0, 0.9, 0.3),
            CampusEdge("covered_2", "UM_ARENA", "DEWAN_TUNKU_CANSELOR", 275.0, 0.9, 0.3),
            CampusEdge("shaded_1", "FSKTM", "UM_LIBRARY", 300.0, 0.2, 0.95),
            CampusEdge("shaded_2", "UM_LIBRARY", "DEWAN_TUNKU_CANSELOR", 300.0, 0.2, 0.95),
            CampusEdge("lecture_hall", "FSKTM", "DK1_FSKTM", 80.0, 0.8, 0.8)
        )
    )
}
