package com.dailyplannerum.ui.heat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailyplannerum.core.ClassEntry
import com.dailyplannerum.core.HeatCalculator
import com.dailyplannerum.core.HeatRisk
import com.dailyplannerum.core.HeatSensitivity
import com.dailyplannerum.core.HourlyHeatResult
import com.dailyplannerum.core.HydrationAdvisor
import com.dailyplannerum.core.RefillPoint
import com.dailyplannerum.core.WeatherSnapshot
import com.dailyplannerum.data.OpenMeteoClient
import com.dailyplannerum.ui.components.MockDataBadge
import com.dailyplannerum.ui.theme.CardBorder
import com.dailyplannerum.ui.theme.CardSurface
import com.dailyplannerum.ui.theme.CyanFocus
import com.dailyplannerum.ui.theme.HeatAmber
import com.dailyplannerum.ui.theme.HeatOrange
import com.dailyplannerum.ui.theme.HeatRed
import com.dailyplannerum.ui.theme.NavyBg
import com.dailyplannerum.ui.theme.SafeGreen
import com.dailyplannerum.ui.theme.SafeGreenBg
import com.dailyplannerum.ui.theme.SafeGreenBorder
import com.dailyplannerum.ui.theme.SafePillDarkText
import com.dailyplannerum.ui.theme.SafePillLightBg
import com.dailyplannerum.ui.theme.SegmentedActive
import com.dailyplannerum.ui.theme.TextPrimary
import com.dailyplannerum.ui.theme.TextSecondary
import com.dailyplannerum.ui.theme.WaterBlue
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
        modifier = modifier
            .fillMaxSize()
            .background(NavyBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with Sun Icon Badge + Refresh Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardSurface)
                            .border(1.dp, CardBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WbSunny,
                            contentDescription = null,
                            tint = HeatAmber,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Heat & Hydration Guide",
                            color = TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Universiti Malaya Campus Forecast",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(CardSurface)
                        .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
                        .clickable(enabled = !isLoading) { refreshTrigger++ }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = CyanFocus,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Refresh",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (isLoading && currentSnapshot == null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = CyanFocus)
                }
            }
        } else if (currentSnapshot != null) {
            // Updated Metadata Line + Offline/Sensitivity Badges
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Updated: ${formatEpochTime(currentSnapshot.fetchedAtEpochMs)} · Source: ${currentSnapshot.source}",
                        color = TextSecondary,
                        fontSize = 12.sp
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
                            color = CyanFocus
                        )
                    }
                }
            }

            // Best Time for Outdoor Activity Card + Bar Chart
            if (hourlyHeat.isNotEmpty()) {
                item {
                    BestTimeChartCard(hourlyHeat = hourlyHeat)
                }
            }

            // Hydration Reminders Card
            item {
                NavyCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WaterDrop,
                            contentDescription = null,
                            tint = WaterBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Hydration Reminders",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (hydrationPlan.reminders.isEmpty()) {
                        Text(
                            text = "No moderate-to-high heat outdoor windows detected for your current schedule.",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                        HorizontalDivider(color = CardBorder.copy(alpha = 0.6f), thickness = 1.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = CyanFocus,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Safe outdoor conditions · Stay hydrated with 2.5L daily",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        hydrationPlan.reminders.forEachIndexed { index, reminder ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Remind at ${reminder.remindAtTime} (for ${reminder.windowStartTime})",
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    RiskPill(risk = reminder.peakRisk)
                                }
                                Text(
                                    text = reminder.message,
                                    color = TextSecondary,
                                    fontSize = 13.sp
                                )
                                reminder.suggestedRefillPoint?.let { refill ->
                                    Text(
                                        text = "Suggested refill point: ${refill.name}",
                                        color = CyanFocus,
                                        fontSize = 12.sp
                                    )
                                }
                                if (index < hydrationPlan.reminders.lastIndex) {
                                    HorizontalDivider(
                                        color = CardBorder.copy(alpha = 0.6f),
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Hourly Heat Risk Header
            item {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Hourly Heat Risk",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Hourly Heat Rows
            items(hourlyHeat, key = { it.hourIso }) { item ->
                HourlyHeatRow(item = item)
            }
        }

        // Official Resources
        item {
            Spacer(modifier = Modifier.height(4.dp))
            NavyCard {
                Text(
                    text = "Official Heat & Health Resources",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { uriHandler.openUri(MET_MALAYSIA_URL) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("MetMalaysia", color = CyanFocus)
                    }
                    OutlinedButton(
                        onClick = { uriHandler.openUri(WHO_HEAT_HEALTH_URL) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("WHO Guidance", color = CyanFocus)
                    }
                }
            }
        }

        // Disclaimer
        item {
            NavyCard {
                Text(
                    text = "Disclaimer",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "This guide provides general informational weather and hydration reminders only. " +
                            "It is not medical advice and does not prescribe individual fluid intake. " +
                            "Seek medical attention if you experience symptoms of heat exhaustion or heat stroke.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
private fun NavyCard(
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardSurface)
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        content()
    }
}

@Composable
private fun BestTimeChartCard(hourlyHeat: List<HourlyHeatResult>) {
    val bestHour = remember(hourlyHeat) {
        hourlyHeat.minByOrNull { it.heat.heatIndexC }
    }
    val bestIndex = remember(hourlyHeat, bestHour) {
        bestHour?.let { hourlyHeat.indexOf(it) }?.coerceAtLeast(0) ?: 0
    }

    NavyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Best Time for Outdoor Activity",
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(SafeGreenBg)
                    .border(1.dp, SafeGreenBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "RECOMMENDED",
                    color = SafeGreen,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        bestHour?.let { best ->
            Text(
                text = "Coolest forecast hour: ${formatHourLabel(best.hourIso)} " +
                        "(feels like ${best.heat.heatIndexC}°C, ${best.heat.risk.name.replace('_', ' ')})",
                color = TextSecondary,
                fontSize = 13.sp
            )

            // Callout pill for coolest hour
            Row(modifier = Modifier.fillMaxWidth()) {
                val spacerWeight = (bestIndex.toFloat() / hourlyHeat.size.coerceAtLeast(1)).coerceIn(0f, 0.78f)
                if (spacerWeight > 0f) {
                    Spacer(modifier = Modifier.weight(spacerWeight))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SegmentedActive)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = formatHourLabel(best.hourIso),
                        color = TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                val trailingWeight = (1f - spacerWeight).coerceAtLeast(0.01f)
                Spacer(modifier = Modifier.weight(trailingWeight))
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val maxHi = (hourlyHeat.maxOfOrNull { it.heat.heatIndexC } ?: 45.0).coerceAtLeast(40.0)
            val minHi = 20.0
            val range = (maxHi - minHi).coerceAtLeast(1.0)
            val count = hourlyHeat.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.65f).coerceAtLeast(4f)

            // Dashed vertical marker line at coolest hour
            val markerX = bestIndex * slotWidth + slotWidth / 2f
            drawLine(
                color = CyanFocus.copy(alpha = 0.65f),
                start = Offset(markerX, 0f),
                end = Offset(markerX, size.height),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )

            hourlyHeat.forEachIndexed { index, entry ->
                val normalized = ((entry.heat.heatIndexC - minHi) / range).toFloat().coerceIn(0.18f, 1f)
                val barHeight = size.height * normalized
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight

                val barBrush = when (entry.heat.risk) {
                    HeatRisk.LOW -> if (index == bestIndex) {
                        Brush.verticalGradient(listOf(CyanFocus, SafeGreen))
                    } else {
                        Brush.verticalGradient(listOf(SafeGreen, SafeGreen.copy(alpha = 0.72f)))
                    }
                    HeatRisk.MODERATE -> Brush.verticalGradient(listOf(HeatOrange, HeatAmber))
                    HeatRisk.HIGH, HeatRisk.VERY_HIGH -> Brush.verticalGradient(listOf(HeatRed, HeatOrange))
                }

                drawRoundRect(
                    brush = barBrush,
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
                color = TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = formatHourLabel(hourlyHeat[hourlyHeat.size / 4].hourIso),
                color = TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = formatHourLabel(hourlyHeat[hourlyHeat.size / 2].hourIso),
                color = TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = formatHourLabel(hourlyHeat[(hourlyHeat.size * 3) / 4].hourIso),
                color = TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = formatHourLabel(hourlyHeat.last().hourIso),
                color = TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun HourlyHeatRow(item: HourlyHeatResult) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            RiskGlyph(risk = item.heat.risk)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = formatHourLabel(item.hourIso),
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${item.heat.tempC}°C · Feels ${item.heat.heatIndexC}°C · " +
                            "${item.heat.humidity.toInt()}% RH · Rain ${item.weather.precipitationProbability}%",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
        RiskPill(risk = item.heat.risk)
    }
    HorizontalDivider(color = CardBorder.copy(alpha = 0.5f), thickness = 1.dp)
}

@Composable
private fun RiskPill(risk: HeatRisk) {
    val bgColor = when (risk) {
        HeatRisk.LOW -> SafePillLightBg
        HeatRisk.MODERATE -> HeatAmber.copy(alpha = 0.2f)
        HeatRisk.HIGH, HeatRisk.VERY_HIGH -> HeatRed.copy(alpha = 0.2f)
    }
    val textColor = when (risk) {
        HeatRisk.LOW -> SafePillDarkText
        HeatRisk.MODERATE -> HeatAmber
        HeatRisk.HIGH, HeatRisk.VERY_HIGH -> HeatRed
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Text(
            text = risk.name.replace('_', ' '),
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RiskGlyph(risk: HeatRisk) {
    val color = riskColor(risk)
    Canvas(
        modifier = Modifier
            .size(14.dp)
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
    HeatRisk.LOW -> SafeGreen
    HeatRisk.MODERATE -> HeatOrange
    HeatRisk.HIGH -> HeatRed
    HeatRisk.VERY_HIGH -> Color(0xFFA855F7)
}

private fun formatHourLabel(hourIso: String): String {
    val timePart = hourIso.substringAfter('T', missingDelimiterValue = hourIso)
    return timePart.take(5)
}

private fun formatEpochTime(epochMs: Long): String {
    val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    return formatter.format(Date(epochMs))
}