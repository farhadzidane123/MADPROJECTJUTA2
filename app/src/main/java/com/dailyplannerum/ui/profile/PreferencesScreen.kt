package com.dailyplannerum.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.dailyplannerum.core.HeatSensitivity
import com.dailyplannerum.core.UserPreferences
import com.dailyplannerum.core.UsualTransport
import com.dailyplannerum.core.WalkingTolerance
import com.dailyplannerum.ui.components.InfoCard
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
    onSaved: (UserPreferences) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val prefs = state.preferences

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Preferences",
            style = MaterialTheme.typography.headlineSmall
        )

        InfoCard(title = "Walking Tolerance") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WalkingTolerance.entries.forEach { option ->
                    FilterChip(
                        selected = prefs.walkingTolerance == option,
                        onClick = { viewModel.setWalkingTolerance(option) },
                        label = { Text(option.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }
        }

        InfoCard(title = "Usual Transport") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UsualTransport.entries.forEach { option ->
                    val label = when (option) {
                        UsualTransport.WALK -> "Walk"
                        UsualTransport.CAMPUS_BUS -> "Campus Bus"
                        UsualTransport.CAR_OR_BIKE -> "Car / Bike"
                        UsualTransport.PUBLIC_TRANSIT -> "Public Transit"
                    }
                    FilterChip(
                        selected = prefs.usualTransport == option,
                        onClick = { viewModel.setUsualTransport(option) },
                        label = { Text(label) }
                    )
                }
            }
        }

        InfoCard(title = "Heat Sensitivity") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeatSensitivity.entries.forEach { option ->
                    val label = when (option) {
                        HeatSensitivity.LOW -> "Low"
                        HeatSensitivity.NORMAL -> "Normal"
                        HeatSensitivity.HIGH -> "I get hot easily"
                    }
                    FilterChip(
                        selected = prefs.heatSensitivity == option,
                        onClick = { viewModel.setHeatSensitivity(option) },
                        label = { Text(label) }
                    )
                }
            }
        }

        InfoCard(title = "Privacy Notice (PDPA)") {
            Text(
                text = "Your email, timetable, and preferences are stored for this app and sign-in only. " +
                    "We do not collect your name, faculty, year, health conditions, or GPS location trails.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        state.savedMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Button(
            onClick = { viewModel.savePreferences(onSaved) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Save Preferences")
        }
    }
}
