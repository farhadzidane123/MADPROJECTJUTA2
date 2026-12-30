package com.dailyplannerum.ui.routing

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.math.roundToInt
import kotlin.math.sin

// Local palette tokens matching DailyPlannerUM Deep Navy-Slate theme
// (Swap these with your Color.kt tokens if named differently)
private val DeepNavyBg = Color(0xFF0A1624)
private val CardSurface = Color(0xFF112236)
private val CardSurfaceElevated = Color(0xFF162B44)
private val BorderSubtle = Color(0xFF233B57)
private val CyanAccent = Color(0xFF29B6F6)
private val CyanGradientEnd = Color(0xFF0288D1)
private val TextPrimary = Color(0xFFEAF2FA)
private val TextSecondary = Color(0xFF91A7C0)
private val ActiveDemoPurple = Color(0xFF4F4670)
private val GoldPin = Color(0xFFF5C451)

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
        modifier = Modifier
            .fillMaxSize()
            .background(DeepNavyBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Campus routes",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Text(
                text = "Mock campus data · Schematic, not to scale",
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
            )
        }

        // Forecast / Demo Segmented Toggle
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(CardSurface)
                .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SegmentedToggleButton(
                label = "Forecast",
                selected = !demo,
                activeColor = CyanAccent.copy(alpha = 0.2f),
                activeTextColor = CyanAccent,
                onClick = { demo = false }
            )
            SegmentedToggleButton(
                label = "Demo",
                selected = demo,
                activeColor = ActiveDemoPurple,
                activeTextColor = TextPrimary,
                onClick = { demo = true }
            )
        }

        // Scenario Chips (Demo) or Live Forecast Status
        if (demo) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RouteCondition.entries.forEach { option ->
                    val isSelected = scenario == option
                    Surface(
                        modifier = Modifier.clickable { scenario = option },
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) CyanAccent.copy(alpha = 0.16f) else CardSurface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) CyanAccent else BorderSubtle
                        )
                    ) {
                        Text(
                            text = option.label(),
                            color = if (isSelected) CyanAccent else TextSecondary,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = when {
                            loading -> "Loading forecast. Using distance for now."
                            currentHour == null -> "No forecast for this hour. Using distance."
                            else -> "${forecast?.source?.lowercase()?.replaceFirstChar { it.uppercase() }} forecast · ${condition.label()}"
                        },
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    forecast?.takeIf { currentHour != null }?.let {
                        Text(
                            text = "Last updated ${campusTime("dd MMM, HH:mm", it.fetchedAtEpochMs)} MYT",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        if (start == null || end == null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (campusError && !demo) "Campus data could not load. Try Demo." else "No campus connections available.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            // Walking Tolerance + Start/Destination Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsWalk,
                            contentDescription = null,
                            tint = CyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Walking tolerance: ${preferences.walkingTolerance.name.lowercase()}",
                            color = TextPrimary,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    LandmarkPicker(
                        label = "Start",
                        current = start,
                        landmarks = graph.landmarks,
                        icon = Icons.Rounded.MyLocation,
                        highlighted = true
                    ) { startId = it.id }
                    LandmarkPicker(
                        label = "Destination",
                        current = end,
                        landmarks = graph.landmarks,
                        icon = Icons.Rounded.LocationOn,
                        highlighted = false
                    ) { endId = it.id }
                }
            }

            // Styled Map Card with glowing cyan route schematic
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF0E1D2F),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                RouteDiagram(
                    graph = graph,
                    selectedIds = route?.edges.orEmpty().map { it.id }.toSet(),
                    startId = start.id,
                    endId = end.id
                )
            }

            // Route Summary Card
            when {
                start == end -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Start and destination are the same landmark.",
                            color = TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                result == null -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No connected route between these landmarks.",
                            color = TextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                else -> {
                    val chosen = result.route
                    val names = graph.landmarks.associate { it.id to it.name }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = chosen.nodeIds.joinToString(" → ") { names.getValue(it) },
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )

                            // Metric Pill Badges
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MetricChip(
                                    icon = Icons.Rounded.Straighten,
                                    text = "${chosen.distanceM.roundToInt()} m",
                                    accent = false
                                )
                                MetricChip(
                                    icon = Icons.Rounded.Umbrella,
                                    text = "${(chosen.coveredShare * 100).roundToInt()}% covered",
                                    accent = true
                                )
                                MetricChip(
                                    icon = Icons.Rounded.Park,
                                    text = "${(chosen.shadeLevel * 100).roundToInt()}% shaded",
                                    accent = false
                                )
                            }

                            // Reason badge
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CardSurfaceElevated
                            ) {
                                Text(
                                    text = result.reason,
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            // Legend
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 5.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(CyanAccent)
                                )
                                Text(
                                    text = "Thick: selected route · Dashed: mostly covered · Dotted: mostly shaded with less cover",
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }

                    // Primary Gradient Button: Open in Google Maps
                    val mapsUri = remember(chosen.nodeIds) { walkingDirectionsUri(chosen.nodeIds) }
                    val buttonEnabled = mapsUri != null
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                brush = if (buttonEnabled) {
                                    Brush.horizontalGradient(listOf(CyanGradientEnd, CyanAccent))
                                } else {
                                    Brush.horizontalGradient(listOf(CardSurface, CardSurface))
                                }
                            )
                            .clickable(enabled = buttonEnabled) {
                                mapsUri?.let { openMaps(context, it) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = null,
                                tint = if (buttonEnabled) Color.White else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Open in Google Maps",
                                color = if (buttonEnabled) Color.White else TextSecondary,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }

                    // Info Banner
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (mapsUri == null)
                                    "Google Maps directions are unavailable for this itinerary."
                                else
                                    "Google Maps may choose different walkways between these landmarks.",
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedToggleButton(
    label: String,
    selected: Boolean,
    activeColor: Color,
    activeTextColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) activeColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) activeTextColor else TextSecondary,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        )
    }
}

@Composable
private fun MetricChip(
    icon: ImageVector,
    text: String,
    accent: Boolean
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (accent) CyanAccent.copy(alpha = 0.16f) else CardSurfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (accent) CyanAccent.copy(alpha = 0.45f) else BorderSubtle
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accent) CyanAccent else TextSecondary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                color = if (accent) CyanAccent else TextPrimary,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
    icon: ImageVector,
    highlighted: Boolean,
    onSelect: (CampusLandmark) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true },
            shape = RoundedCornerShape(12.dp),
            color = CardSurfaceElevated,
            border = BorderStroke(
                width = 1.dp,
                color = if (highlighted) CyanAccent else BorderSubtle
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) CyanAccent else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "$label: ${current.name}",
                    color = TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = CardSurfaceElevated
        ) {
            landmarks.forEach { landmark ->
                DropdownMenuItem(
                    text = { Text(landmark.name, color = TextPrimary) },
                    onClick = {
                        expanded = false
                        onSelect(landmark)
                    }
                )
            }
        }
    }
}

@Composable
private fun RouteDiagram(
    graph: CampusGraph,
    selectedIds: Set<String>,
    startId: String,
    endId: String
) {
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(210.dp)
            .padding(12.dp)
            .semantics {
                contentDescription = "Campus schematic. The selected itinerary is listed below."
            }
    ) {
        val points = graph.landmarks.mapIndexed { index, landmark ->
            val angle = 2 * PI * index / graph.landmarks.size - PI / 2
            landmark.id to Offset(
                size.width * (0.5f + 0.37f * cos(angle).toFloat()),
                size.height * (0.5f + 0.37f * sin(angle).toFloat())
            )
        }.toMap()

        // Draw edges with glow for selected path
        graph.edges.sortedBy { it.id in selectedIds }.forEach { edge ->
            val selected = edge.id in selectedIds
            val start = points.getValue(edge.from)
            val end = points.getValue(edge.to)
            val pattern = when {
                edge.coveredShare >= 0.5 -> floatArrayOf(12.dp.toPx(), 6.dp.toPx())
                edge.shadeLevel >= 0.5 -> floatArrayOf(3.dp.toPx(), 6.dp.toPx())
                else -> null
            }

            if (selected) {
                drawLine(
                    color = CyanAccent.copy(alpha = 0.28f),
                    start = start,
                    end = end,
                    strokeWidth = 10.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawLine(
                color = if (selected) CyanAccent else BorderSubtle.copy(alpha = 0.9f),
                start = start,
                end = end,
                strokeWidth = (if (selected) 4.dp else 2.dp).toPx(),
                pathEffect = pattern?.let { PathEffect.dashPathEffect(it) },
                cap = StrokeCap.Round
            )
        }

        // Draw nodes with start (cyan) / end (gold) emphasis
        points.forEach { (id, center) ->
            when (id) {
                startId -> {
                    drawCircle(CyanAccent.copy(alpha = 0.28f), radius = 12.dp.toPx(), center = center)
                    drawCircle(CyanAccent, radius = 7.dp.toPx(), center = center)
                    drawCircle(Color.White, radius = 3.dp.toPx(), center = center)
                }
                endId -> {
                    drawCircle(GoldPin.copy(alpha = 0.28f), radius = 12.dp.toPx(), center = center)
                    drawCircle(GoldPin, radius = 7.dp.toPx(), center = center)
                    drawCircle(Color.White, radius = 3.dp.toPx(), center = center)
                }
                else -> {
                    drawCircle(CardSurfaceElevated, radius = 6.dp.toPx(), center = center)
                    drawCircle(TextPrimary, radius = 4.dp.toPx(), center = center)
                }
            }
        }
    }
}