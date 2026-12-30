package com.dailyplannerum.ui.routing

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dailyplannerum.core.*
import com.dailyplannerum.data.OpenMeteoClient
import com.dailyplannerum.data.campus.CampusDataRepository
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

@Composable
fun RouteMapScreen(preferences: UserPreferences) {
    val context = LocalContext.current.applicationContext
    val campus by CampusDataRepository.data.collectAsState()
    var campusError by remember { mutableStateOf(false) }
    var forecast by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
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

    val graph = remember(campus.paths) {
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

    val currentHour = remember(forecast) {
        val hour = campusTime("yyyy-MM-dd'T'HH':00'", System.currentTimeMillis())
        forecast?.hourly?.firstOrNull { it.hourIso == hour }
    }
    // Prototype routing rule. Rain takes priority when both conditions apply.
    val condition = when {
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

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Campus walking routes", style = MaterialTheme.typography.headlineSmall)
        Text("Walking distance, rain cover and shade are estimates.")
        RoutingForecast(loading, forecast?.takeIf { currentHour != null }, condition)
        Text("Walking tolerance: ${preferences.walkingTolerance.name.lowercase()}")
        if (start == null || end == null) {
            Text(if (campusError) "Campus data could not load." else "No campus connections available.")
        } else {
            LandmarkPicker("Start", start, graph.landmarks) { startId = it.id }
            LandmarkPicker("Destination", end, graph.landmarks) { endId = it.id }
            CampusLandmarkMap()
            when {
                start == end -> Text("Start and destination are the same landmark.")
                result == null -> Text("No connected route between these landmarks.")
                else -> {
                    val chosen = result.route
                    val names = graph.landmarks.associate { it.id to it.name }
                    Text(chosen.nodeIds.joinToString(" → ") { names.getValue(it) })
                    Text("${chosen.distanceM.roundToInt()} m · ${(chosen.coveredShare * 100).roundToInt()}% covered · ${(chosen.shadeLevel * 100).roundToInt()}% shaded")
                    Text(result.reason)
                    val pathsById = campus.paths.associateBy { it.id }
                    val selectedPaths = chosen.edges.mapNotNull { pathsById[it.id] }
                    val labels = selectedPaths.map { it.label }.filter { it.isNotBlank() }
                    if (labels.isNotEmpty()) {
                        Text("Paths in order: ${labels.joinToString(" → ")}")
                    }
                    if (selectedPaths.any { it.straightLineEstimate }) {
                        Text("This route includes a straight-line estimate for the Perdanasiswa shortcut. The walk may be longer.")
                    }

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

@Composable
private fun RoutingForecast(
    loading: Boolean,
    forecast: WeatherSnapshot?,
    condition: RouteCondition
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Campus forecast", style = MaterialTheme.typography.titleSmall)
            val routingBasis = when {
                loading -> "Forecast loading. Showing the shortest route for now."
                forecast == null -> "Forecast unavailable for this hour. Showing the shortest route."
                condition == RouteCondition.RAIN -> "Rain expected. Favouring paths with more rain cover."
                condition == RouteCondition.HEAT -> "High heat risk. Favouring paths with more shade."
                else -> "Showing the shortest route."
            }
            Text(routingBasis)
            if (forecast != null) {
                val source = when (forecast.source) {
                    OpenMeteoClient.SOURCE_LIVE -> "Live Open-Meteo forecast"
                    OpenMeteoClient.SOURCE_CACHED -> "Cached Open-Meteo forecast"
                    OpenMeteoClient.SOURCE_SAMPLE -> "Sample weather"
                    else -> forecast.source
                }
                Text(
                    "$source · Updated ${campusTime("dd MMM, HH:mm", forecast.fetchedAtEpochMs)} MYT",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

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
