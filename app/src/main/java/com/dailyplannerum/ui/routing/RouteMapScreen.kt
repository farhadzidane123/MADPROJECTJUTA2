package com.dailyplannerum.ui.routing

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dailyplannerum.core.*
import com.dailyplannerum.data.OpenMeteoClient
import com.dailyplannerum.data.campus.CampusDataRepository
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

@Composable
fun RouteMapScreen(preferences: UserPreferences) {
    val context = LocalContext.current.applicationContext
    val campus by CampusDataRepository.data.collectAsState()
    var campusError by remember { mutableStateOf(false) }
    var forecast by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var demo by rememberSaveable { mutableStateOf(false) }
    var scenario by rememberSaveable { mutableStateOf(RouteCondition.CLEAR) }
    var startId by rememberSaveable { mutableStateOf("FSKTM") }
    var endId by rememberSaveable { mutableStateOf("DEWAN_TUNKU_CANSELOR") }

    LaunchedEffect(context) {
        campusError = runCatching { CampusDataRepository.ensureLoaded(context) }.isFailure
    }
    LaunchedEffect(context) {
        try {
            forecast = OpenMeteoClient(context).fetchUmWeather()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Distance-only routing remains available if all forecast sources fail.
        }
        loading = false
    }

    val graph = remember(demo, campus.paths) {
        if (demo) {
            MockCampusGraph.graph
        } else {
            val edges = campus.paths.mapNotNull { path ->
                runCatching {
                    CampusEdge(path.id, path.from, path.to, path.distanceM, path.coveredShare, path.shadeLevel)
                }.getOrNull()
            }.distinctBy { it.id }
            val names = MockCampusGraph.graph.landmarks.associate { it.id to it.name }
            val nodes = edges.flatMap { listOf(it.from, it.to) }.distinct().map { id ->
                CampusLandmark(id, names[id] ?: id.replace('_', ' '))
            }
            CampusGraph(nodes, edges)
        }
    }

    val currentHour = remember(forecast) {
        val hour = campusTime("yyyy-MM-dd'T'HH':00'", System.currentTimeMillis())
        forecast?.hourly?.firstOrNull { it.hourIso == hour }
    }
    // Prototype routing rule. Rain takes priority when both conditions apply.
    val condition = when {
        demo -> scenario
        currentHour == null -> RouteCondition.CLEAR
        currentHour.precipitationProbability >= 50 && currentHour.precipitationMm > 0 -> RouteCondition.RAIN
        HeatCalculator.assess(
            currentHour.tempC,
            currentHour.humidityPercent,
            sensitivity = preferences.heatSensitivity
        ).risk in setOf(HeatRisk.HIGH, HeatRisk.VERY_HIGH) -> RouteCondition.HEAT
        else -> RouteCondition.CLEAR
    }

    val start = graph.landmarks.firstOrNull { it.id == startId } ?: graph.landmarks.firstOrNull()
    val end = graph.landmarks.firstOrNull { it.id == endId } ?: graph.landmarks.firstOrNull { it != start }
    val result = remember(graph, start, end, condition, preferences.walkingTolerance) {
        if (start == null || end == null) null else RouteRecommender.recommend(
            graph, start.id, end.id, condition, preferences.walkingTolerance
        )
    }
    val route = result?.route

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Campus routes", style = MaterialTheme.typography.headlineSmall)
        Text(if (demo) "Mock campus data · Schematic, not to scale" else "Mock walking distances, shade and cover")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!demo, { demo = false }, { Text("Forecast") })
            FilterChip(demo, { demo = true }, { Text("Demo") })
        }
        if (demo) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RouteCondition.entries.forEach { option ->
                    FilterChip(scenario == option, { scenario = option }, { Text(option.label()) })
                }
            }
        } else {
            Text(when {
                loading -> "Loading forecast. Using distance for now."
                currentHour == null -> "No forecast for this hour. Using distance."
                else -> "${forecast?.source?.lowercase()?.replaceFirstChar { it.uppercase() }} forecast · ${condition.label()}"
            })
            forecast?.takeIf { currentHour != null }?.let {
                Text("Last updated ${campusTime("dd MMM, HH:mm", it.fetchedAtEpochMs)} MYT")
            }
        }
        Text("Walking tolerance: ${preferences.walkingTolerance.name.lowercase()}")
        if (start == null || end == null) {
            Text(if (campusError && !demo) "Campus data could not load. Try Demo." else "No campus connections available.")
        } else {
            LandmarkPicker("Start", start, graph.landmarks) { startId = it.id }
            LandmarkPicker("Destination", end, graph.landmarks) { endId = it.id }
            if (demo) {
                RouteDiagram(graph, route?.edges.orEmpty().map { it.id }.toSet())
                Text("Thick: selected route · Dashed: mostly covered · Dotted: mostly shaded with less cover")
            } else {
                CampusLandmarkMap()
            }
            when {
                start == end -> Text("Start and destination are the same landmark.")
                result == null -> Text("No connected route between these landmarks.")
                else -> {
                    val chosen = result.route
                    val names = graph.landmarks.associate { it.id to it.name }
                    Text(chosen.nodeIds.joinToString(" → ") { names.getValue(it) })
                    Text("${chosen.distanceM.roundToInt()} m · ${(chosen.coveredShare * 100).roundToInt()}% covered · ${(chosen.shadeLevel * 100).roundToInt()}% shaded")
                    Text(result.reason)

                    val mapsUri = remember(chosen.nodeIds) { walkingDirectionsUri(chosen.nodeIds) }
                    OutlinedButton(
                        enabled = mapsUri != null,
                        onClick = {
                            mapsUri?.let { openMaps(context, it) }
                        }
                    ) {
                        Text("Open in Google Maps")
                    }
                    Text(
                        if (mapsUri == null) "Google Maps directions are unavailable for this itinerary."
                        else "Google Maps may choose different walkways between these landmarks."
                    )
                }
            }
        }
    }
}

// Place-name queries until pedestrian entrances have been surveyed.
private val mapsPlaces = mapOf(
    "FSKTM" to "Faculty of Computer Science and Information Technology, Universiti Malaya",
    "UM_ARENA" to "UM Arena, Universiti Malaya",
    "DEWAN_TUNKU_CANSELOR" to "Dewan Tunku Canselor, Universiti Malaya",
    "UM_LIBRARY" to "Main Library, Universiti Malaya"
)

private fun walkingDirectionsUri(nodeIds: List<NodeId>): Uri? {
    // Keep within the three-waypoint limit of the mobile browser fallback.
    if (nodeIds.size !in 2..5) return null
    val places = nodeIds.map { mapsPlaces[it] ?: return null }
    return mapsDirectionsBuilder(places.last())
        .appendQueryParameter("origin", places.first())
        .apply {
            val waypoints = places.drop(1).dropLast(1)
            if (waypoints.isNotEmpty()) appendQueryParameter("waypoints", waypoints.joinToString("|"))
        }
        .build()
}

private fun mapsDirectionsBuilder(destination: String): Uri.Builder =
    Uri.Builder()
        .scheme("https")
        .authority("www.google.com")
        .path("/maps/dir/")
        .appendQueryParameter("api", "1")
        .appendQueryParameter("destination", destination)
        .appendQueryParameter("travelmode", "walking")

private fun openMaps(context: android.content.Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(Intent(intent).setPackage("com.google.android.apps.maps"))
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app can open Google Maps.", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun campusTime(pattern: String, epochMs: Long): String =
    SimpleDateFormat(pattern, Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("Asia/Kuala_Lumpur")
    }.format(Date(epochMs))

private fun RouteCondition.label(): String = name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
private fun LandmarkPicker(
    label: String,
    current: CampusLandmark,
    landmarks: List<CampusLandmark>,
    onSelect: (CampusLandmark) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$label: ${current.name}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            landmarks.forEach { landmark ->
                DropdownMenuItem(text = { Text(landmark.name) }, onClick = {
                    expanded = false
                    onSelect(landmark)
                })
            }
        }
    }
}

@Composable
private fun RouteDiagram(graph: CampusGraph, selectedIds: Set<String>) {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(200.dp).semantics {
        contentDescription = "Campus schematic. The selected itinerary is listed below."
    }) {
        val points = graph.landmarks.mapIndexed { index, landmark ->
            val angle = 2 * PI * index / graph.landmarks.size - PI / 2
            landmark.id to Offset(
                size.width * (0.5f + 0.39f * cos(angle).toFloat()),
                size.height * (0.5f + 0.39f * sin(angle).toFloat())
            )
        }.toMap()
        graph.edges.sortedBy { it.id in selectedIds }.forEach { edge ->
            val selected = edge.id in selectedIds
            val pattern = when {
                edge.coveredShare >= 0.5 -> floatArrayOf(12.dp.toPx(), 5.dp.toPx())
                edge.shadeLevel >= 0.5 -> floatArrayOf(3.dp.toPx(), 5.dp.toPx())
                else -> null
            }
            drawLine(
                color = if (selected) colors.primary else colors.outline,
                start = points.getValue(edge.from),
                end = points.getValue(edge.to),
                strokeWidth = (if (selected) 5.dp else 2.dp).toPx(),
                pathEffect = pattern?.let { PathEffect.dashPathEffect(it) }
            )
        }
        points.values.forEach { drawCircle(colors.onSurface, radius = 6.dp.toPx(), center = it) }
    }
}
