package com.dailyplannerum.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import com.dailyplannerum.core.HeatSensitivity
import com.dailyplannerum.core.UserPreferences
import com.dailyplannerum.core.UsualTransport
import com.dailyplannerum.core.WalkingTolerance
import com.dailyplannerum.ui.theme.BannerBorder
import com.dailyplannerum.ui.theme.BannerFill
import com.dailyplannerum.ui.theme.BlueGradientStart
import com.dailyplannerum.ui.theme.CardBorder
import com.dailyplannerum.ui.theme.CardSurface
import com.dailyplannerum.ui.theme.CyanFocus
import com.dailyplannerum.ui.theme.CyanGradientEnd
import com.dailyplannerum.ui.theme.HeatAmber
import com.dailyplannerum.ui.theme.NavyBg
import com.dailyplannerum.ui.theme.SegmentedBg
import com.dailyplannerum.ui.theme.TextPrimary
import com.dailyplannerum.ui.theme.TextSecondary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PreferencesUiState(
    val preferences: UserPreferences = UserPreferences(),
    val savedMessage: String? = null
)

/**
 * ViewModel for M1-FR3 user preferences.
 * Strictly stores only the 3 allowed enums (no name, faculty, year, or health data).
 */
class PreferencesViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(PreferencesUiState())
    val uiState: StateFlow<PreferencesUiState> = _uiState.asStateFlow()

    fun setWalkingTolerance(value: WalkingTolerance) {
        _uiState.update {
            it.copy(preferences = it.preferences.copy(walkingTolerance = value), savedMessage = null)
        }
    }

    fun setUsualTransport(value: UsualTransport) {
        _uiState.update {
            it.copy(preferences = it.preferences.copy(usualTransport = value), savedMessage = null)
        }
    }

    fun setHeatSensitivity(value: HeatSensitivity) {
        _uiState.update {
            it.copy(preferences = it.preferences.copy(heatSensitivity = value), savedMessage = null)
        }
    }

    fun savePreferences(onSaved: (UserPreferences) -> Unit = {}) {
        val current = _uiState.value.preferences
        // TODO: Persist to Firestore users/{uid} via UserRepository once backend PR is merged.
        _uiState.update {
            it.copy(savedMessage = "Preferences saved locally (awaiting UserRepository).")
        }
        onSaved(current)
    }
}

/**
 * M1-FR3: Minimal preferences screen + PDPA privacy notice.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreferencesScreen(
    modifier: Modifier = Modifier,
    viewModel: PreferencesViewModel = remember { PreferencesViewModel() },
    onSaved: (UserPreferences) -> Unit = {},
    onOpenAdmin: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val prefs = state.preferences

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = CyanFocus,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = "Preferences",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Customize heat alerts, transport, and walking tolerances",
                color = TextSecondary,
                fontSize = 13.sp
            )
        }

        // Walking Tolerance Card
        NavyPreferenceCard(
            icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
            title = "Walking Tolerance"
        ) {
            GradientSegmentedSelector(
                options = WalkingTolerance.entries.map { option ->
                    option to option.name.lowercase().replaceFirstChar { it.uppercase() }
                },
                selected = prefs.walkingTolerance,
                onSelect = viewModel::setWalkingTolerance
            )
        }

        // Usual Transport Card
        NavyPreferenceCard(
            icon = Icons.Outlined.DirectionsBus,
            title = "Usual Transport"
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UsualTransport.entries.forEach { option ->
                    val (label, icon) = when (option) {
                        UsualTransport.WALK -> "Walk" to Icons.AutoMirrored.Rounded.DirectionsWalk
                        UsualTransport.CAMPUS_BUS -> "Campus Bus" to Icons.Outlined.DirectionsBus
                        UsualTransport.CAR_OR_BIKE -> "Car / Bike" to Icons.Outlined.DirectionsCar
                        UsualTransport.PUBLIC_TRANSIT -> "Public Transit" to Icons.Outlined.Train
                    }
                    val isSelected = prefs.usualTransport == option
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .then(
                                if (isSelected) {
                                    Modifier.background(
                                        Brush.horizontalGradient(listOf(BlueGradientStart, CyanGradientEnd))
                                    )
                                } else {
                                    Modifier
                                        .background(SegmentedBg)
                                        .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
                                }
                            )
                            .clickable { viewModel.setUsualTransport(option) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) Color.White else CyanFocus,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = label,
                            color = if (isSelected) Color.White else TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // Heat Sensitivity Card
        NavyPreferenceCard(
            icon = Icons.Outlined.Thermostat,
            title = "Heat Sensitivity"
        ) {
            GradientSegmentedSelector(
                options = HeatSensitivity.entries.map { option ->
                    val label = when (option) {
                        HeatSensitivity.LOW -> "Low"
                        HeatSensitivity.NORMAL -> "Normal"
                        HeatSensitivity.HIGH -> "I get hot easily"
                    }
                    option to label
                },
                selected = prefs.heatSensitivity,
                onSelect = viewModel::setHeatSensitivity,
                leadingIconFor = { value, isSelected ->
                    if (value == HeatSensitivity.HIGH) {
                        Icon(
                            imageVector = Icons.Rounded.Air,
                            contentDescription = null,
                            tint = if (isSelected) Color.White else HeatAmber,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            )
        }

        // Privacy Notice (PDPA) Card
        NavyPreferenceCard(
            icon = Icons.Outlined.Lock,
            title = "Privacy Notice (PDPA)"
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BannerFill)
                    .border(1.dp, BannerBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = CyanFocus,
                    modifier = Modifier
                        .size(18.dp)
                        .padding(top = 1.dp)
                )
                Text(
                    text = "Your email, timetable, and preferences are stored for this app and sign-in only. " +
                            "We do not collect your name, faculty, year, health conditions, or GPS location trails.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }

        // Saved Confirmation Banner
        state.savedMessage?.let { msg ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BannerFill)
                    .border(1.dp, BannerBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = CyanFocus,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = msg,
                    color = TextPrimary,
                    fontSize = 12.sp
                )
            }
        }

        // Primary Save Preferences Gradient Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.horizontalGradient(listOf(BlueGradientStart, CyanGradientEnd)))
                .clickable { viewModel.savePreferences(onSaved) },
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Save Preferences",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Campus Data Admin (M5) Entry Point
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CardSurface)
                .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                .clickable { onOpenAdmin() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Campus Data Admin (M5)",
                color = CyanFocus,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun NavyPreferenceCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardSurface)
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CyanFocus,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        content()
    }
}

@Composable
private fun <T> GradientSegmentedSelector(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    leadingIconFor: (@Composable (T, Boolean) -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SegmentedBg)
            .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(if (label.length > 10) 1.35f else 1f)
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (isSelected) {
                            Modifier.background(
                                Brush.horizontalGradient(listOf(BlueGradientStart, CyanGradientEnd))
                            )
                        } else {
                            Modifier.background(Color.Transparent)
                        }
                    )
                    .clickable { onSelect(value) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (leadingIconFor != null) {
                        leadingIconFor(value, isSelected)
                    }
                    Text(
                        text = label,
                        color = if (isSelected) Color.White else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}