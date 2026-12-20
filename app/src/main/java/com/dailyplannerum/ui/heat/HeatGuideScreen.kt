package com.dailyplannerum.ui.heat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dailyplannerum.core.ClassEntry
import com.dailyplannerum.core.HeatCalculator
import com.dailyplannerum.core.HeatRisk
import com.dailyplannerum.core.HeatSensitivity
import com.dailyplannerum.core.HourlyHeatResult
import com.dailyplannerum.core.HydrationAdvisor
import com.dailyplannerum.core.RefillPoint
import com.dailyplannerum.core.WeatherSnapshot
import com.dailyplannerum.data.OpenMeteoClient
import com.dailyplannerum.ui.components.InfoCard
import com.dailyplannerum.ui.components.LastUpdatedLabel
import com.dailyplannerum.ui.components.MockDataBadge
import com.dailyplannerum.ui.components.RiskBadge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MET_MALAYSIA_URL = "https://www.met.gov.my/iklim/status-cuaca-panas/"
private const val WHO_HEAT_HEALTH_URL = "https://www.who.int/news-room/fact-sheets/detail/climate-change-heat-and-health"

/**
 * Default UM campus water refill stations matching sample timetable locations until M2 CampusGraph lands.
 */
val DEFAULT_UM_REFILL_POINTS: List<RefillPoint> = listOf(
    RefillPoint("refill_arena", "UM Arena Pavilion Water Dispenser", "UM_ARENA"),
    RefillPoint("refill_fsktm", "FSKTM Block A Lobby Water Cooler", "FSKTM"),
    RefillPoint("refill_dk1_fsktm", "FSKTM Lecture Hall Water Station", "DK1_FSKTM"),
    RefillPoint("refill_dtc", "Dewan Tunku Canselor Foyer Dispenser", "DEWAN_TUNKU_CANSELOR")
)

/**
 * Module 3 screen: Heat & Hydration Guide + Weather Feed (M3-FR1–3).
 */
@Composable
fun HeatGuideScreen(
    modifier: Modifier = Modifier,
    classes: List<ClassEntry> = emptyList(),
    refillPoints: List<RefillPoint> = DEFAULT_UM_REFILL_POINTS,
    heatSensitivity: HeatSensitivity = HeatSensitivity.NORMAL
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val client = remember(context) { OpenMeteoClient(context) }

    var snapshot by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshTrigger) {
        isLoading = true
        snapshot = client.fetchUmWeather()
        isLoading = false
    }

    val currentSnapshot = snapshot
    val hourlyHeat = remember(currentSnapshot, heatSensitivity) {
        currentSnapshot?.let {
            HeatCalculator.assessHourly(it.hourly, sensitivity = heatSensitivity)
        }.orEmpty()
    }
    val hydrationPlan = remember(classes, hourlyHeat, refillPoints, heatSensitivity) {
        HydrationAdvisor.advise(
            classes = classes,
            hourlyHeat = hourlyHeat,
            refillPoints = refillPoints,
            heatSensitivity = heatSensitivity
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Heat & Hydration Guide",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Universiti Malaya Campus Forecast",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { refreshTrigger++ },
                    enabled = !isLoading
                ) {
                    Text("Refresh")
                }
            }
        }

        if (isLoading && currentSnapshot == null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (currentSnapshot != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LastUpdatedLabel(
                        lastUpdatedText = formatEpochTime(currentSnapshot.fetchedAtEpochMs),
                        source = currentSnapshot.source
                    )
                    if (currentSnapshot.isSampleData) {
                        MockDataBadge(label = "Offline Fallback: Sample UM Weather Data")
                    } else if (currentSnapshot.source == OpenMeteoClient.SOURCE_CACHED) {
                        MockDataBadge(label = "Offline Mode: Using Cached UM Forecast")
                    }
                    val sensitivityText = when (heatSensitivity) {
                        HeatSensitivity.HIGH -> "Personalized: High Heat Sensitivity (-2°C thresholds)"
                        HeatSensitivity.LOW -> "Personalized: Low Heat Sensitivity (+2°C thresholds)"
                        HeatSensitivity.NORMAL -> null
                    }
                    if (sensitivityText != null) {
                        Text(
                            text = sensitivityText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (hourlyHeat.isNotEmpty()) {
                item {
                    BestTimeChartCard(hourlyHeat = hourlyHeat)
                }
            }

            item {
                InfoCard(title = "Hydration Reminders") {
                    if (hydrationPlan.reminders.isEmpty()) {
                        Text(
                            text = "No moderate-to-high heat outdoor windows detected for your current schedule.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        hydrationPlan.reminders.forEach { reminder ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Remind at ${reminder.remindAtTime} (for ${reminder.windowStartTime})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    RiskBadge(risk = reminder.peakRisk)
                                }
                                Text(
                                    text = reminder.message,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                reminder.suggestedRefillPoint?.let { refill ->
                                    Text(
                                        text = "Suggested refill point: ${refill.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Hourly Heat Risk",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(hourlyHeat, key = { it.hourIso }) { item ->
                HourlyHeatRow(item = item)
            }
        }

        item {
            InfoCard(title = "Official Heat & Health Resources") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { uriHandler.openUri(MET_MALAYSIA_URL) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("MetMalaysia")
                    }
                    OutlinedButton(
                        onClick = { uriHandler.openUri(WHO_HEAT_HEALTH_URL) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("WHO Guidance")
                    }
                }
            }
        }

        item {
            InfoCard(title = "Disclaimer") {
                Text(
                    text = "This guide provides general informational weather and hydration reminders only. " +
                        "It is not medical advice and does not prescribe individual fluid intake. " +
                        "Seek medical attention if you experience symptoms of heat exhaustion or heat stroke.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BestTimeChartCard(hourlyHeat: List<HourlyHeatResult>) {
    val bestHour = remember(hourlyHeat) {
        hourlyHeat.minByOrNull { it.heat.heatIndexC }
    }

    InfoCard(title = "Best Time for Outdoor Activity") {
        bestHour?.let { best ->
            Text(
                text = "Coolest forecast hour: ${formatHourLabel(best.hourIso)} " +
                    "(feels like ${best.heat.heatIndexC}°C, ${best.heat.risk.name.replace('_', ' ')})",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            val maxHi = (hourlyHeat.maxOfOrNull { it.heat.heatIndexC } ?: 45.0).coerceAtLeast(40.0)
            val minHi = 20.0
            val range = (maxHi - minHi).coerceAtLeast(1.0)
            val count = hourlyHeat.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.65f).coerceAtLeast(4f)

            hourlyHeat.forEachIndexed { index, entry ->
                val normalized = ((entry.heat.heatIndexC - minHi) / range).toFloat().coerceIn(0.1f, 1f)
                val barHeight = size.height * normalized
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight

                drawRoundRect(
                    color = riskColor(entry.heat.risk),
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatHourLabel(hourlyHeat.first().hourIso),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatHourLabel(hourlyHeat[hourlyHeat.size / 2].hourIso),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatHourLabel(hourlyHeat.last().hourIso),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HourlyHeatRow(item: HourlyHeatResult) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            RiskGlyph(risk = item.heat.risk)
            Column {
                Text(
                    text = formatHourLabel(item.hourIso),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${item.heat.tempC}°C air • Feels ${item.heat.heatIndexC}°C • " +
                        "${item.heat.humidity.toInt()}% RH • Rain ${item.weather.precipitationProbability}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        RiskBadge(risk = item.heat.risk)
    }
    HorizontalDivider()
}

@Composable
private fun RiskGlyph(risk: HeatRisk) {
    val color = riskColor(risk)
    Canvas(
        modifier = Modifier
            .size(18.dp)
            .semantics { contentDescription = "${risk.name} heat risk indicator" }
    ) {
        when (risk) {
            HeatRisk.LOW -> {
                drawCircle(color = color)
            }
            HeatRisk.MODERATE -> {
                val path = Path().apply {
                    moveTo(size.width / 2f, 0f)
                    lineTo(size.width, size.height / 2f)
                    lineTo(size.width / 2f, size.height)
                    lineTo(0f, size.height / 2f)
                    close()
                }
                drawPath(path = path, color = color)
            }
            HeatRisk.HIGH, HeatRisk.VERY_HIGH -> {
                val path = Path().apply {
                    moveTo(size.width / 2f, 0f)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path = path, color = color)
            }
        }
    }
}

private fun riskColor(risk: HeatRisk): Color = when (risk) {
    HeatRisk.LOW -> Color(0xFF2E7D32)
    HeatRisk.MODERATE -> Color(0xFFEF6C00)
    HeatRisk.HIGH -> Color(0xFFC62828)
    HeatRisk.VERY_HIGH -> Color(0xFF6A1B9A)
}

private fun formatHourLabel(hourIso: String): String {
    val timePart = hourIso.substringAfter('T', missingDelimiterValue = hourIso)
    return timePart.take(5)
}

private fun formatEpochTime(epochMs: Long): String {
    val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    return formatter.format(Date(epochMs))
}
