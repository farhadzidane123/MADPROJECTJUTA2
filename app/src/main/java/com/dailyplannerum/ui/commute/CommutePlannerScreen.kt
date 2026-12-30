package com.dailyplannerum.ui.commute

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dailyplannerum.core.CommuteMode
import com.dailyplannerum.core.CommuteOption
import com.dailyplannerum.core.CommutePlanner
import com.dailyplannerum.core.SavedTrip
import com.dailyplannerum.data.commute.SavedTripsRepository
import com.dailyplannerum.ui.components.MockDataBadge
import com.dailyplannerum.ui.theme.CardBorder
import com.dailyplannerum.ui.theme.CardSurface
import com.dailyplannerum.ui.theme.CyanFocus
import com.dailyplannerum.ui.theme.HeatAmber
import com.dailyplannerum.ui.theme.NavyBg
import com.dailyplannerum.ui.theme.SafeGreen
import com.dailyplannerum.ui.theme.SafeGreenBg
import com.dailyplannerum.ui.theme.SafeGreenBorder
import com.dailyplannerum.ui.theme.TextPrimary
import com.dailyplannerum.ui.theme.TextSecondary
import java.util.Locale
import java.util.UUID

/**
 * Module 6 — Commute Planner (M6-FR1: mode comparison, M6-FR2: save frequent trips).
 */
@Composable
fun CommutePlannerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = remember(context) { SavedTripsRepository(context) }
    val savedTrips by repository.trips.collectAsState()

    val defaultPreset = CommutePlanner.UM_PRESETS.first()
    var origin by rememberSaveable { mutableStateOf(defaultPreset.origin) }
    var destination by rememberSaveable { mutableStateOf(defaultPreset.destination) }
    var distanceText by rememberSaveable { mutableStateOf(defaultPreset.distanceKm.toString()) }
    var preferredModeName by rememberSaveable { mutableStateOf(CommuteMode.BUS.name) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isFeedbackError by remember { mutableStateOf(false) }

    val preferredMode = remember(preferredModeName) {
        runCatching { CommuteMode.valueOf(preferredModeName) }.getOrDefault(CommuteMode.BUS)
    }
    val distanceKm = distanceText.toDoubleOrNull() ?: 0.0
    val comparison = remember(distanceKm) { CommutePlanner.compareModes(distanceKm) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with Back navigation
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Routes",
                        tint = TextPrimary
                    )
                }
                Column {
                    Text(
                        text = "Commute Planner",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Compare time, cost & estimated CO2",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            MockDataBadge(label = "Estimates Only")
        }

        // Quick UM-area presets (M6-FR1)
        Text(
            text = "Quick UM Presets (Mock Distances)",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CommutePlanner.UM_PRESETS.forEach { preset ->
                val isSelected = origin == preset.origin && destination == preset.destination
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        origin = preset.origin
                        destination = preset.destination
                        distanceText = preset.distanceKm.toString()
                        feedbackMessage = null
                    },
                    label = { Text(preset.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CardSurface,
                        labelColor = TextPrimary,
                        selectedContainerColor = CyanFocus.copy(alpha = 0.2f),
                        selectedLabelColor = CyanFocus
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = CardBorder,
                        selectedBorderColor = CyanFocus
                    )
                )
            }
        }

        // Trip input card (M6-FR1 & M6-FR2)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Trip Details",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )

                CommuteTextField(
                    value = origin,
                    onValueChange = {
                        origin = it
                        feedbackMessage = null
                    },
                    label = "Origin"
                )

                CommuteTextField(
                    value = destination,
                    onValueChange = {
                        destination = it
                        feedbackMessage = null
                    },
                    label = "Destination"
                )

                CommuteTextField(
                    value = distanceText,
                    onValueChange = {
                        distanceText = it
                        feedbackMessage = null
                    },
                    label = "Distance (km)",
                    keyboardType = KeyboardType.Decimal
                )

                Text(
                    text = "Preferred Mode (for saving)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CommuteMode.entries.forEach { mode ->
                        val selected = preferredMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { preferredModeName = mode.name },
                            label = { Text(mode.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NavyBg,
                                labelColor = TextPrimary,
                                selectedContainerColor = CyanFocus.copy(alpha = 0.2f),
                                selectedLabelColor = CyanFocus
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = CardBorder,
                                selectedBorderColor = CyanFocus
                            )
                        )
                    }
                }

                Button(
                    onClick = {
                        val error = CommutePlanner.validateTrip(origin, destination, distanceKm)
                        if (error != null) {
                            feedbackMessage = error
                            isFeedbackError = true
                        } else {
                            val trimmedOrigin = origin.trim()
                            val trimmedDest = destination.trim()
                            repository.saveTrip(
                                SavedTrip(
                                    id = UUID.randomUUID().toString(),
                                    label = "$trimmedOrigin -> $trimmedDest",
                                    origin = trimmedOrigin,
                                    destination = trimmedDest,
                                    distanceKm = distanceKm,
                                    preferredMode = preferredMode
                                )
                            )
                            feedbackMessage = "Saved to frequent trips."
                            isFeedbackError = false
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanFocus,
                        contentColor = NavyBg
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Save as Frequent Trip",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (feedbackMessage != null) {
                    Text(
                        text = feedbackMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isFeedbackError) HeatAmber else SafeGreen
                    )
                }
            }
        }

        // Mode comparison section (M6-FR1)
        Text(
            text = "Mode Comparison (${String.format(Locale.US, "%.1f", comparison.distanceKm)} km)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )

        if (comparison.options.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Text(
                    text = "Enter a distance greater than 0 km to compare commute modes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            comparison.options.forEach { option ->
                CommuteOptionCard(
                    option = option,
                    isFastest = option.mode == comparison.fastestMode,
                    isCheapest = option.mode == comparison.cheapestMode,
                    isLowestCo2 = option.mode == comparison.lowestCo2Mode
                )
            }
        }

        // Saved frequent trips section (M6-FR2)
        Text(
            text = "Saved Frequent Trips (${savedTrips.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )

        if (savedTrips.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Text(
                    text = "No saved trips yet. Save a frequent route above to reload it with one tap.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            savedTrips.forEach { trip ->
                SavedTripCard(
                    trip = trip,
                    onSelect = {
                        origin = trip.origin
                        destination = trip.destination
                        distanceText = trip.distanceKm.toString()
                        preferredModeName = trip.preferredMode.name
                        feedbackMessage = "Loaded saved trip: ${trip.label}"
                        isFeedbackError = false
                    },
                    onDelete = {
                        repository.deleteTrip(trip.id)
                    }
                )
            }
        }

        // Explicit estimates disclaimer
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Text(
                text = comparison.assumptionsNote,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(14.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun CommuteTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = CyanFocus,
            unfocusedBorderColor = CardBorder,
            focusedLabelColor = CyanFocus,
            unfocusedLabelColor = TextSecondary
        )
    )
}

@Composable
private fun CommuteOptionCard(
    option: CommuteOption,
    isFastest: Boolean,
    isCheapest: Boolean,
    isLowestCo2: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = option.mode.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isFastest) {
                        HighlightPill(text = "Fastest", color = CyanFocus)
                    }
                    if (isCheapest) {
                        HighlightPill(text = "Cheapest", color = SafeGreen)
                    }
                    if (isLowestCo2 && !isCheapest) {
                        HighlightPill(text = "Lowest CO2", color = SafeGreen)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricColumn(label = "Est. Time", value = "${option.estimatedMinutes} min")
                MetricColumn(
                    label = "Est. Cost",
                    value = "RM ${String.format(Locale.US, "%.2f", option.estimatedCostRm)}"
                )
                MetricColumn(label = "Est. CO2", value = "${option.estimatedCo2Grams} g")
            }

            Text(
                text = option.summary,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )
    }
}

@Composable
private fun HighlightPill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (color == SafeGreen) SafeGreenBg else color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, if (color == SafeGreen) SafeGreenBorder else color)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SavedTripCard(
    trip: SavedTrip,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = trip.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", trip.distanceKm)} km • Prefers ${trip.preferredMode.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete saved trip ${trip.label}",
                    tint = TextSecondary
                )
            }
        }
    }
}
