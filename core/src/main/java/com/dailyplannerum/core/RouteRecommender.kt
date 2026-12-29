package com.dailyplannerum.core

import java.util.Locale
import kotlin.math.roundToInt

enum class RouteCondition { CLEAR, HEAT, RAIN }

data class RouteSummary(
    val nodeIds: List<NodeId>,
    val edges: List<CampusEdge>,
    val distanceM: Double,
    val coveredShare: Double,
    val shadeLevel: Double,
    val weightedCost: Double
)

data class RouteRecommendation(
    val route: RouteSummary,
    val shortestRoute: RouteSummary,
    val reason: String
)

/** M2-FR2/3. Dijkstra uses non-negative costs. Weather penalties are prototype tuning values. */
object RouteRecommender {
    fun recommend(
        graph: CampusGraph,
        start: NodeId,
        end: NodeId,
        condition: RouteCondition,
        walkingTolerance: WalkingTolerance = WalkingTolerance.MEDIUM
    ): RouteRecommendation? {
        require(graph.contains(start) && graph.contains(end)) { "Unknown start or destination" }
        val selected = findRoute(graph, start, end, condition, walkingTolerance) ?: return null
        val shortest = findRoute(graph, start, end, RouteCondition.CLEAR, walkingTolerance)!!
        val extra = selected.distanceM - shortest.distanceM
        val reason = when (condition) {
            RouteCondition.CLEAR -> "Shortest route: ${meters(selected.distanceM)} m."
            RouteCondition.RAIN -> "${meters(selected.distanceM)} m, ${percent(selected.coveredShare)}% covered " +
                "vs ${percent(shortest.coveredShare)}% on the shortest route; ${meters(extra)} m extra."
            RouteCondition.HEAT -> "${meters(selected.distanceM)} m, ${percent(selected.shadeLevel)}% shaded " +
                "vs ${percent(shortest.shadeLevel)}% on the shortest route; ${meters(extra)} m extra."
        }
        return RouteRecommendation(selected, shortest, reason)
    }

    private fun findRoute(
        graph: CampusGraph,
        start: NodeId,
        end: NodeId,
        condition: RouteCondition,
        tolerance: WalkingTolerance
    ): RouteSummary? {
        // Higher tolerance allows a larger detour to avoid exposure.
        val penalty = when (tolerance) {
            WalkingTolerance.LOW -> 0.5
            WalkingTolerance.MEDIUM -> 1.0
            WalkingTolerance.HIGH -> 2.0
        }
        val costs = mutableMapOf(start to 0.0)
        val previous = mutableMapOf<NodeId, CampusEdge>()
        val unsettled = mutableSetOf(start)
        val settled = mutableSetOf<NodeId>()
        while (unsettled.isNotEmpty()) {
            val current = unsettled.minBy { costs.getValue(it) }
            unsettled.remove(current)
            if (current == end) break
            settled.add(current)
            for (edge in graph.connections(current)) {
                val next = edge.otherEnd(current)
                if (next in settled) continue
                val exposure = when (condition) {
                    RouteCondition.CLEAR -> 0.0
                    RouteCondition.HEAT -> 1.0 - edge.shadeLevel
                    RouteCondition.RAIN -> 1.0 - edge.coveredShare
                }
                val candidate = costs.getValue(current) + edge.distanceM * (1.0 + penalty * exposure)
                if (candidate < (costs[next] ?: Double.POSITIVE_INFINITY)) {
                    costs[next] = candidate
                    previous[next] = edge
                    unsettled.add(next)
                }
            }
        }
        val totalCost = costs[end] ?: return null
        val edges = mutableListOf<CampusEdge>()
        val nodes = mutableListOf(end)
        var node = end
        while (node != start) {
            val edge = previous.getValue(node)
            edges.add(edge)
            node = edge.otherEnd(node)
            nodes.add(node)
        }
        edges.reverse()
        nodes.reverse()
        val distance = edges.sumOf { it.distanceM }
        val cover = if (distance == 0.0) 0.0 else edges.sumOf { it.distanceM * it.coveredShare } / distance
        val shade = if (distance == 0.0) 0.0 else edges.sumOf { it.distanceM * it.shadeLevel } / distance
        return RouteSummary(nodes, edges, distance, cover, shade, totalCost)
    }

    private fun meters(value: Double): String = String.format(Locale.ROOT, "%.0f", value)
    private fun percent(value: Double): Int = (value * 100).roundToInt()
}
