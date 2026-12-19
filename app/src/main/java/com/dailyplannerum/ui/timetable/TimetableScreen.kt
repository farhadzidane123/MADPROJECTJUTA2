package com.dailyplannerum.ui.timetable

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.dailyplannerum.core.ClassEntry
import com.dailyplannerum.core.TimetableCsvParser
import com.dailyplannerum.core.TimetableParseError
import com.dailyplannerum.core.TimetableValidator
import com.dailyplannerum.ui.components.InfoCard
import com.dailyplannerum.ui.components.MockDataBadge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TimetableUiState(
    val entries: List<ClassEntry> = emptyList(),
    val dayOfWeek: String = "Monday",
    val startTime: String = "09:00",
    val endTime: String = "11:00",
    val courseCode: String = "",
    val title: String = "",
    val locationNodeId: String = "",
    val isOutdoor: Boolean = false,
    val csvInput: String = "",
    val formErrors: List<String> = emptyList(),
    val parseErrors: List<TimetableParseError> = emptyList(),
    val isUsingMockData: Boolean = false,
    val statusMessage: String? = null
)

/**
 * ViewModel for M1-FR2 timetable management (manual entry + CSV import).
 * Keeps logic out of composables; wire persistence to UserRepository once backend PR lands.
 */
class TimetableViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(TimetableUiState())
    val uiState: StateFlow<TimetableUiState> = _uiState.asStateFlow()

    fun onDayChange(value: String) = _uiState.update { it.copy(dayOfWeek = value, formErrors = emptyList()) }
    fun onStartTimeChange(value: String) = _uiState.update { it.copy(startTime = value, formErrors = emptyList()) }
    fun onEndTimeChange(value: String) = _uiState.update { it.copy(endTime = value, formErrors = emptyList()) }
    fun onCourseCodeChange(value: String) = _uiState.update { it.copy(courseCode = value, formErrors = emptyList()) }
    fun onTitleChange(value: String) = _uiState.update { it.copy(title = value, formErrors = emptyList()) }
    fun onLocationChange(value: String) = _uiState.update { it.copy(locationNodeId = value, formErrors = emptyList()) }
    fun onOutdoorChange(value: Boolean) = _uiState.update { it.copy(isOutdoor = value) }
    fun onCsvInputChange(value: String) = _uiState.update { it.copy(csvInput = value, parseErrors = emptyList()) }

    fun addManualEntry() {
        val state = _uiState.value
        val normalizedDay = TimetableValidator.normalizeDay(state.dayOfWeek) ?: state.dayOfWeek.trim()
        val candidate = ClassEntry(
            dayOfWeek = normalizedDay,
            startTime = state.startTime.trim(),
            endTime = state.endTime.trim(),
            courseCode = state.courseCode.trim(),
            title = state.title.trim(),
            locationNodeId = state.locationNodeId.trim(),
            isOutdoor = state.isOutdoor
        )

        val errors = TimetableValidator.validate(candidate)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(formErrors = errors, statusMessage = null) }
            return
        }

        // TODO: Save to Firestore via UserRepository once backend PR is merged.
        _uiState.update {
            it.copy(
                entries = it.entries + candidate,
                courseCode = "",
                title = "",
                locationNodeId = "",
                isOutdoor = false,
                formErrors = emptyList(),
                statusMessage = "Added ${candidate.courseCode} (${candidate.dayOfWeek} ${candidate.startTime}-${candidate.endTime})."
            )
        }
    }

    fun removeEntry(entry: ClassEntry) {
        _uiState.update {
            it.copy(
                entries = it.entries - entry,
                statusMessage = "Removed ${entry.courseCode}."
            )
        }
    }

    fun importCsvText(csv: String, isMock: Boolean = false) {
        val result = TimetableCsvParser.parseCsv(csv)
        // TODO: Persist imported entries via UserRepository once backend PR is merged.
        _uiState.update {
            it.copy(
                entries = if (result.entries.isNotEmpty()) result.entries else it.entries,
                parseErrors = result.errors,
                isUsingMockData = if (result.entries.isNotEmpty()) isMock else it.isUsingMockData,
                statusMessage = "Imported ${result.entries.size} class(es) with ${result.errors.size} error(s)."
            )
        }
    }

    fun loadSampleCsvFromAssets(context: Context) {
        val csv = runCatching {
            context.assets.open("sample_timetable.csv").bufferedReader().use { it.readText() }
        }.getOrNull()

        if (csv == null) {
            _uiState.update { it.copy(statusMessage = "Could not load sample_timetable.csv from assets.") }
            return
        }
        importCsvText(csv, isMock = true)
    }
}

/**
 * M1-FR2: Timetable setup screen (manual entry, CSV import, and bundled mock sample).
 */
@Composable
fun TimetableScreen(
    modifier: Modifier = Modifier,
    viewModel: TimetableViewModel = remember { TimetableViewModel() }
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "My Timetable",
                style = MaterialTheme.typography.headlineSmall
            )
            if (state.isUsingMockData) {
                MockDataBadge(label = "Mock Timetable")
            }
        }

        state.statusMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        InfoCard(title = "Add Class Manually") {
            OutlinedTextField(
                value = state.dayOfWeek,
                onValueChange = viewModel::onDayChange,
                label = { Text("Day (Monday–Sunday)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.startTime,
                    onValueChange = viewModel::onStartTimeChange,
                    label = { Text("Start (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.endTime,
                    onValueChange = viewModel::onEndTimeChange,
                    label = { Text("End (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = state.courseCode,
                onValueChange = viewModel::onCourseCodeChange,
                label = { Text("Course Code (e.g. WIA2007)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::onTitleChange,
                label = { Text("Class Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.locationNodeId,
                onValueChange = viewModel::onLocationChange,
                label = { Text("Campus Location ID (e.g. FSKTM)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = state.isOutdoor,
                    onCheckedChange = viewModel::onOutdoorChange
                )
                Text(
                    text = "Outdoor class / activity",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            state.formErrors.forEach { err ->
                Text(
                    text = "• $err",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = viewModel::addManualEntry,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Add Class")
            }
        }

        InfoCard(title = "Import CSV") {
            OutlinedTextField(
                value = state.csvInput,
                onValueChange = viewModel::onCsvInputChange,
                label = { Text("Paste CSV rows (with header)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.importCsvText(state.csvInput, isMock = false) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Parse CSV")
                }
                OutlinedButton(
                    onClick = { viewModel.loadSampleCsvFromAssets(context) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Load Mock CSV")
                }
            }

            state.parseErrors.forEach { err ->
                Text(
                    text = "Line ${err.lineNumber}: ${err.message}",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        InfoCard(title = "Scheduled Classes (${state.entries.size})") {
            if (state.entries.isEmpty()) {
                Text(
                    text = "No classes added yet. Add a class above or load the mock sample CSV.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                state.entries.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${entry.courseCode} — ${entry.title}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${entry.dayOfWeek} ${entry.startTime}–${entry.endTime} • ${entry.locationNodeId}" +
                                    if (entry.isOutdoor) " • Outdoor" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { viewModel.removeEntry(entry) }) {
                            Text("Remove")
                        }
                    }
                }
            }
        }
    }
}
