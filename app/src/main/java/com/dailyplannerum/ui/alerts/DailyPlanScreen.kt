package com.dailyplannerum.ui.alerts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailyplannerum.core.ClassEntry
import com.dailyplannerum.core.DailyPlanFacts
import com.dailyplannerum.core.DailyPlanGenerator
import com.dailyplannerum.core.HeatSensitivity
import com.dailyplannerum.core.PlanSource
import com.dailyplannerum.core.RefillPoint
import com.dailyplannerum.core.TimetableValidator
import com.dailyplannerum.core.WeatherSnapshot
import com.dailyplannerum.data.OpenMeteoClient
import com.dailyplannerum.data.ai.DailyPlanResult
import com.dailyplannerum.data.ai.FirebaseGeminiPlanClient
import com.dailyplannerum.data.campus.CampusDataRepository
import com.dailyplannerum.ui.components.LastUpdatedLabel
import com.dailyplannerum.ui.components.MockDataBadge
import com.dailyplannerum.ui.components.RiskBadge
import com.dailyplannerum.ui.heat.DEFAULT_UM_REFILL_POINTS
import com.dailyplannerum.ui.theme.BannerBorder
import com.dailyplannerum.ui.theme.BannerFill
import com.dailyplannerum.ui.theme.CardBorder
import com.dailyplannerum.ui.theme.CardSurface
import com.dailyplannerum.ui.theme.CyanFocus
import com.dailyplannerum.ui.theme.NavyBg
import com.dailyplannerum.ui.theme.SafeGreen
import com.dailyplannerum.ui.theme.SafeGreenBg
import com.dailyplannerum.ui.theme.SafeGreenBorder
import com.dailyplannerum.ui.theme.SegmentedBg
import com.dailyplannerum.ui.theme.TextPrimary
import com.dailyplannerum.ui.theme.TextSecondary
import com.dailyplannerum.ui.theme.WaterBlue
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Module 4 screen: AI Daily Plan paired with underlying numbers, provenance badges,
 * non-medical disclaimer, and navigation to local notification settings (M4-FR2).
 */
@Composable
fun DailyPlanScreen(
    modifier: Modifier = Modifier,
    classes: List<ClassEntry> = emptyList(),
    heatSensitivity: HeatSensitivity = HeatSensitivity.NORMAL,
    fallbackRefillPoints: List<RefillPoint> = DEFAULT_UM_REFILL_POINTS,
    onOpenAlertSettings: ((DailyPlanFacts?) -> Unit)? = null
) {
    val context = LocalContext.current
    val weatherClient = remember(context) { OpenMeteoClient(context) }
    val geminiClient = remember(context) { FirebaseGeminiPlanClient(context) }

    LaunchedEffect(context) {
        kotlin.runCatching { CampusDataRepository.ensureLoaded(context) }
    }
    val campusData by CampusDataRepository.data.collectAsState()
    val effectiveRefills = campusData.refillPoints.ifEmpty { fallbackRefillPoints }

    var selectedDay by remember { mutableStateOf<String?>(todayDayName()) }
    var snapshot by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var planResult by remember { mutableStateOf<DailyPlanResult?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var refreshCount by remember { mutableIntStateOf(0) }
    var showInlineAlertSettings by remember { mutableStateOf(false) }

    LaunchedEffect(refreshCount, selectedDay, classes, heatSensitivity, effectiveRefills) {
        isLoading = true
        val fetched = snapshot?.takeIf { refreshCount == 0 } ?: weatherClient.fetchUmWeather().also {
            snapshot = it
        }
        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = selectedDay,
            classes = classes,
            hourlyWeather = fetched.hourly,
            refillPoints = effectiveRefills,
            heatSensitivity = heatSensitivity
        )
        planResult = geminiClient.generateDailyPlan(facts)
        isLoading = false
    }

    if (showInlineAlertSettings && onOpenAlertSettings == null) {
        NotificationSettingsScreen(
            modifier = modifier,
            currentFacts = planResult?.plan?.facts,
            onBackToPlan = { showInlineAlertSettings = false }
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Daily Plan",
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Plain-English schedule, heat & rain guidance grounded in verified numbers.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (onOpenAlertSettings != null) {
                                onOpenAlertSettings(planResult?.plan?.facts)
                            } else {
                                showInlineAlertSettings = true
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Alert Settings",
                            tint = CyanFocus,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Alerts", color = CyanFocus, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            snapshot = null
                            refreshCount += 1
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh plan",
                            tint = CyanFocus,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Day-of-week filter strip
        item {
            val dayOptions: List<Pair<String?, String>> = listOf(null to "All Days") +
                TimetableValidator.VALID_DAYS.map { it to it.take(3) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dayOptions.forEach { (dayKey, chipLabel) ->
                    val isSelected = selectedDay == dayKey
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CyanFocus else SegmentedBg)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) CyanFocus else CardBorder,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedDay = dayKey }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = chipLabel,
                            color = if (isSelected) NavyBg else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Provenance & Reliability NFR header
        snapshot?.let { snap ->
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardSurface, RoundedCornerShape(12.dp))
                        .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LastUpdatedLabel(
                        lastUpdatedText = formatTimestamp(snap.fetchedAtEpochMs),
                        source = snap.source
                    )
                    if (snap.isSampleData || snap.source != OpenMeteoClient.SOURCE_LIVE) {
                        MockDataBadge(
                            label = if (snap.isSampleData) {
                                "Sample Fallback Weather (sample_weather.json)"
                            } else {
                                "Cached Offline Weather Snapshot"
                            }
                        )
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = CyanFocus)
                        Text(
                            text = "Preparing verified daily plan...",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            val currentResult = planResult
            if (currentResult != null) {
                val plan = currentResult.plan
                val facts = plan.facts

                // AI Summary Card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardSurface, RoundedCornerShape(14.dp))
                            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Daily Plan (${facts.dayLabel})",
                                color = TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            SourceProvenancePill(source = plan.source)
                        }

                        Text(
                            text = currentResult.statusNote,
                            color = TextSecondary,
                            fontSize = 12.sp
                        )

                        Text(
                            text = "Weather updates are currently limited to today's forecast and may not match the day selected above.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )

                        HorizontalDivider(color = CardBorder)

                        PlanCardSections(planText = plan.text, facts = facts)
                    }
                }

                // Underlying Numbers & Verified Facts Panel (mandatory AI guardrail)
                item {
                    UnderlyingFactsCard(facts = facts)
                }

                // Non-medical disclaimer
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BannerFill, RoundedCornerShape(12.dp))
                            .border(1.dp, BannerBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Safety & Privacy Notice",
                            color = CyanFocus,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Heat and hydration guidance is general campus planning information, not medical advice. " +
                                "No personal identifiers (name, email, student ID, or GPS trail) are sent to Gemini.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceProvenancePill(source: PlanSource) {
    val isGemini = source == PlanSource.GEMINI_AI
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isGemini) SafeGreenBg else SegmentedBg,
        modifier = Modifier.border(
            1.dp,
            if (isGemini) SafeGreenBorder else CardBorder,
            RoundedCornerShape(8.dp)
        )
    ) {
        Text(
            text = if (isGemini) "Gemini AI (Verified)" else "Template Fallback",
            color = if (isGemini) SafeGreen else CyanFocus,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun UnderlyingFactsCard(facts: DailyPlanFacts) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CardSurface, RoundedCornerShape(14.dp))
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Underlying Verified Numbers",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            RiskBadge(risk = facts.peakRisk)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FactMetricItem(
                label = "Peak Temp",
                value = facts.peakTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "N/A"
            )
            FactMetricItem(
                label = "Peak Heat Index",
                value = facts.peakHeatIndexC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "N/A"
            )
            FactMetricItem(
                label = "Max Rain",
                value = "${facts.maxRainProbability}%"
            )
            FactMetricItem(
                label = "Classes",
                value = "${facts.classes.size}"
            )
        }

        HorizontalDivider(color = CardBorder)

        FactDetailRow(
            title = "Heat Sensitivity",
            detail = facts.heatSensitivity.name
        )
        FactDetailRow(
            title = "Scheduled Classes",
            detail = if (facts.classes.isEmpty()) {
                "None"
            } else {
                facts.classes.joinToString("; ") {
                    "${it.courseCode} ${it.startTime}–${it.endTime} (${it.locationNodeId}${if (it.isOutdoor) ", outdoor" else ""})"
                }
            }
        )
        FactDetailRow(
            title = "Outdoor Exposure Windows",
            detail = if (facts.outdoorWindows.isEmpty()) {
                "None"
            } else {
                facts.outdoorWindows.joinToString("; ") {
                    "${it.startTime}–${it.endTime} (peak HI ${it.peakHeatIndexC ?: "N/A"}°C)"
                }
            }
        )
        FactDetailRow(
            title = "Hydration Reminders",
            detail = if (facts.hydrationReminders.isEmpty()) {
                "None triggered"
            } else {
                facts.hydrationReminders.joinToString("; ") {
                    "By ${it.remindAtTime}${it.suggestedRefillPoint?.let { rp -> " @ ${rp.name}" } ?: ""}"
                }
            }
        )
        FactDetailRow(
            title = "High-Heat Hours",
            detail = if (facts.highHeatHours.isEmpty()) {
                "None"
            } else {
                facts.highHeatHours.joinToString(", ") {
                    "${it.hourTime} (${String.format(Locale.US, "%.1f°C", it.heatIndexC)})"
                }
            }
        )
        RainWindowsSection(rainWindows = facts.rainWindows)
    }
}

@Composable
private fun PlanCardSections(
    planText: String,
    facts: DailyPlanFacts
) {
    val lines = planText.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val bulletLines = lines.filter { it.startsWith("- ") || it.startsWith("• ") }
        .map { it.drop(2).trimStart() }

    // If Gemini returned custom non-bullet prose, fall back to clean formatted text.
    if (bulletLines.isEmpty()) {
        FormattedPlanText(text = planText)
        return
    }

    var scheduleBody: String? = null
    var heatBody: String? = null
    var rainBody: String? = null
    var umbrellaBody: String? = null
    var disclaimerBody: String? = null
    val extraItems = mutableListOf<Pair<String, String>>()

    bulletLines.forEach { item ->
        val colonIdx = item.indexOf(':')
        val label = if (colonIdx > 0) item.substring(0, colonIdx).trim() else ""
        val body = if (colonIdx > 0) item.substring(colonIdx + 1).trim() else item

        when {
            label.startsWith("Schedule", ignoreCase = true) -> scheduleBody = body
            label.startsWith("Heat", ignoreCase = true) -> heatBody = body
            label.startsWith("Rain", ignoreCase = true) -> {
                val umbrellaPhrase = "Carry an umbrella and take covered walkways."
                if (body.contains(umbrellaPhrase)) {
                    rainBody = body.replace(umbrellaPhrase, "").trim()
                    umbrellaBody = umbrellaPhrase
                } else {
                    rainBody = body
                }
            }
            label.startsWith("Disclaimer", ignoreCase = true) -> disclaimerBody = body
            else -> extraItems.add((label.ifBlank { "Note" }) to body)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        scheduleBody?.let { body ->
            PlanSubCard(
                icon = Icons.Outlined.CalendarToday,
                title = "Schedule",
                body = body
            )
        }

        heatBody?.let { body ->
            val cleanedBody = body
                .replace(Regex("^Peak risk is [A-Z_ ]+\\s*\\("), "")
                .removeSuffix(").")
                .replaceFirstChar { it.uppercase() }
                .let { if (it.endsWith(".")) it else "$it." }

            PlanSubCard(
                icon = Icons.Outlined.Thermostat,
                title = "Heat Advisory",
                body = cleanedBody,
                trailingBadge = {
                    HeatRiskChip(risk = facts.peakRisk)
                }
            )
        }

        rainBody?.let { body ->
            PlanSubCard(
                icon = Icons.Outlined.Cloud,
                title = "Rain Outlook",
                body = body
            )
        }

        umbrellaBody?.let { body ->
            PlanSubCard(
                icon = Icons.Outlined.Umbrella,
                title = "Umbrella Advice",
                body = body
            )
        }

        extraItems.forEach { (title, body) ->
            PlanSubCard(
                icon = Icons.Outlined.WaterDrop,
                title = title,
                body = body
            )
        }

        disclaimerBody?.let { body ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SegmentedBg, RoundedCornerShape(10.dp))
                    .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Disclaimer: $body",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
private fun PlanSubCard(
    icon: ImageVector,
    title: String,
    body: String,
    trailingBadge: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SegmentedBg, RoundedCornerShape(12.dp))
            .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(BannerFill)
                .border(1.dp, BannerBorder, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CyanFocus,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (trailingBadge != null) {
                    trailingBadge()
                }
            }
            Text(
                text = body,
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun HeatRiskChip(risk: com.dailyplannerum.core.HeatRisk) {
    val (label, bg, fg) = when (risk) {
        com.dailyplannerum.core.HeatRisk.LOW -> Triple("Peak risk is LOW", Color(0xFFE8F5E9), Color(0xFF1B5E20))
        com.dailyplannerum.core.HeatRisk.MODERATE -> Triple("Peak risk is MODERATE", Color(0xFFFFD580), Color(0xFF1F2937))
        com.dailyplannerum.core.HeatRisk.HIGH -> Triple("Peak risk is HIGH", Color(0xFFFFCDD2), Color(0xFFB71C1C))
        com.dailyplannerum.core.HeatRisk.VERY_HIGH -> Triple("Peak risk is VERY HIGH", Color(0xFF6A1B9A), Color.White)
    }
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun FormattedPlanText(text: String) {
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lines.forEach { line ->
            val isBullet = line.startsWith("- ") || line.startsWith("• ")
            val cleanLine = if (isBullet) line.drop(2).trimStart() else line
            val colonIdx = cleanLine.indexOf(':')
            val hasLabel = colonIdx in 1..30

            val styledText = if (hasLabel) {
                val label = cleanLine.substring(0, colonIdx + 1)
                val body = cleanLine.substring(colonIdx + 1).trimStart()
                val isDisclaimer = label.startsWith("Disclaimer", ignoreCase = true)
                buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = if (isDisclaimer) TextSecondary else CyanFocus,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append(label)
                    }
                    if (body.isNotEmpty()) {
                        append(" ")
                        withStyle(
                            SpanStyle(
                                color = if (isDisclaimer) TextSecondary else TextPrimary
                            )
                        ) {
                            append(body)
                        }
                    }
                }
            } else {
                buildAnnotatedString {
                    withStyle(SpanStyle(color = TextPrimary)) {
                        append(cleanLine)
                    }
                }
            }

            if (isBullet) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "•",
                        color = CyanFocus,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = styledText,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Text(
                    text = styledText,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RainWindowsSection(rainWindows: List<com.dailyplannerum.core.RainWindow>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Rain Windows",
            color = TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        if (rainWindows.isEmpty()) {
            Text(
                text = "None (>= ${DailyPlanGenerator.RAIN_PROBABILITY_THRESHOLD}% or >= ${DailyPlanGenerator.RAIN_MM_THRESHOLD} mm)",
                color = TextPrimary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rainWindows.forEach { rw ->
                    Text(
                        text = "${rw.hourTime} · ${rw.precipitationProbability}% · ${String.format(Locale.US, "%.1f", rw.precipitationMm)}mm",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(SegmentedBg, RoundedCornerShape(8.dp))
                            .border(1.dp, CardBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FactMetricItem(
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(text = label, color = TextSecondary, fontSize = 11.sp)
        Text(text = value, color = WaterBlue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FactDetailRow(
    title: String,
    detail: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = title, color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(text = detail, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

private fun todayDayName(): String {
    return when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "Monday"
        Calendar.TUESDAY -> "Tuesday"
        Calendar.WEDNESDAY -> "Wednesday"
        Calendar.THURSDAY -> "Thursday"
        Calendar.FRIDAY -> "Friday"
        Calendar.SATURDAY -> "Saturday"
        else -> "Sunday"
    }
}

private fun formatTimestamp(epochMs: Long): String {
    val formatter = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
    return formatter.format(Date(epochMs))
}
