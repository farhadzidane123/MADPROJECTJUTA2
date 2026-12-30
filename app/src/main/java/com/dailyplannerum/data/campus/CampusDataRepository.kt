package com.dailyplannerum.data.campus

import android.content.Context
import com.dailyplannerum.core.NodeId
import com.dailyplannerum.core.RefillPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

data class CampusPath(
    val id: String,
    val from: NodeId,
    val to: NodeId,
    val distanceM: Double,
    val coveredShare: Double,
    val shadeLevel: Double,
    val label: String = "",
    val straightLineEstimate: Boolean = false
)

data class SafetyContent(val id: String, val title: String, val body: String)

/** MOCK counts until real feedback is collected (M5-FR3). */
data class FeedbackSummary(val helpful: Int = 0, val notHelpful: Int = 0)

data class CampusData(
    val paths: List<CampusPath> = emptyList(),
    val refillPoints: List<RefillPoint> = emptyList(),
    val safetyContent: List<SafetyContent> = emptyList(),
    val feedback: FeedbackSummary = FeedbackSummary()
)

/**
 * In-memory store shared by the Admin screen (M5), routing (M2) and Heat Guide (M3).
 * Edits are lost when the app process ends.
 */
object CampusDataRepository {

    private val _data = MutableStateFlow(CampusData())
    val data: StateFlow<CampusData> = _data.asStateFlow()

    private var loaded = false

    /** Reads the seed file once, so later calls do not overwrite admin edits. */
    fun ensureLoaded(context: Context) {
        if (loaded) return
        val text = context.assets.open("campus_data_seed.json")
            .bufferedReader()
            .use { it.readText() }
        _data.value = parse(JSONObject(text))
        loaded = true
    }

    /** Adds or replaces a path. Returns an error message, or null on success. */
    fun savePath(path: CampusPath): String? {
        if (path.from.isBlank() || path.to.isBlank()) return "Start and end are required."
        if (path.from == path.to) return "Start and end must be different."
        if (!(path.distanceM > 0)) return "Distance must be above 0."
        if (path.coveredShare !in 0.0..1.0) return "Covered share must be 0 to 1."
        if (path.shadeLevel !in 0.0..1.0) return "Shade level must be 0 to 1."
        _data.update { d -> d.copy(paths = d.paths.filterNot { it.id == path.id } + path) }
        return null
    }

    fun deletePath(id: String) {
        _data.update { d -> d.copy(paths = d.paths.filterNot { it.id == id }) }
    }

    fun saveRefillPoint(point: RefillPoint): String? {
        if (point.name.isBlank() || point.nodeId.isBlank()) return "Name and location are required."
        _data.update { d ->
            d.copy(refillPoints = d.refillPoints.filterNot { it.id == point.id } + point)
        }
        return null
    }

    fun deleteRefillPoint(id: String) {
        _data.update { d -> d.copy(refillPoints = d.refillPoints.filterNot { it.id == id }) }
    }

    fun saveSafetyContent(item: SafetyContent): String? {
        if (item.title.isBlank() || item.body.isBlank()) return "Title and text are required."
        _data.update { d ->
            d.copy(safetyContent = d.safetyContent.filterNot { it.id == item.id } + item)
        }
        return null
    }

    fun deleteSafetyContent(id: String) {
        _data.update { d -> d.copy(safetyContent = d.safetyContent.filterNot { it.id == id }) }
    }

    private fun parse(root: JSONObject): CampusData {
        val feedback = root.getJSONObject("feedback")
        return CampusData(
            paths = root.getJSONArray("paths").mapObjects {
                CampusPath(
                    id = it.getString("id"),
                    from = it.getString("from"),
                    to = it.getString("to"),
                    distanceM = it.getDouble("distanceM"),
                    coveredShare = it.getDouble("coveredShare"),
                    shadeLevel = it.getDouble("shadeLevel"),
                    label = it.optString("label"),
                    straightLineEstimate = it.optBoolean("straightLineEstimate")
                )
            },
            refillPoints = root.getJSONArray("refillPoints").mapObjects {
                RefillPoint(it.getString("id"), it.getString("name"), it.getString("nodeId"))
            },
            safetyContent = root.getJSONArray("safetyContent").mapObjects {
                SafetyContent(it.getString("id"), it.getString("title"), it.getString("body"))
            },
            feedback = FeedbackSummary(feedback.getInt("helpful"), feedback.getInt("notHelpful"))
        )
    }

    private fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> =
        (0 until length()).map { transform(getJSONObject(it)) }
}
