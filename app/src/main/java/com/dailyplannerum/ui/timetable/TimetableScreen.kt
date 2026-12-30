package com.dailyplannerum.ui.timetable

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Task
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dailyplannerum.core.ClassEntry
import com.dailyplannerum.core.TimetableCsvParser
import com.dailyplannerum.core.TimetableParseError
import com.dailyplannerum.core.TimetableValidator
import com.dailyplannerum.data.firestore.FirestoreRepository
import com.dailyplannerum.ui.components.MockDataBadge
import com.dailyplannerum.ui.theme.BannerBorder
import com.dailyplannerum.ui.theme.BannerFill
import com.dailyplannerum.ui.theme.BlueGradientStart
import com.dailyplannerum.ui.theme.CardBorder
import com.dailyplannerum.ui.theme.CardSurface
import com.dailyplannerum.ui.theme.CyanFocus
import com.dailyplannerum.ui.theme.CyanGradientEnd
import com.dailyplannerum.ui.theme.HeatAmber
import com.dailyplannerum.ui.theme.HeatRed
import com.dailyplannerum.ui.theme.NavyBg
import com.dailyplannerum.ui.theme.SegmentedBg
import com.dailyplannerum.ui.theme.TextPrimary
import com.dailyplannerum.ui.theme.TextSecondary
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val DAYS_OF_WEEK = listOf(
    "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
)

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
 * ViewModel for M1-FR2 timetable management.
 * Supports manual entry, CSV import, Firestore persistence when signed in,
 * and local in-memory fallback when unauthenticated.
 */
class TimetableViewModel(
    private val firestoreRepository: FirestoreRepository = FirestoreRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimetableUiState())
    val uiState: StateFlow<TimetableUiState> = _uiState.asStateFlow()

    private var userId: String? = null

    fun setUserId(uid: String) {
        if (uid.isBlank() || userId == uid) return
        userId = uid
        loadTimetable()
    }

    private fun loadTimetable() {
        val uid = userId ?: return

        viewModelScope.launch {
            try {
                val records = firestoreRepository.getTimetableRecords(uid)
                _uiState.update {
                    it.copy(
                        entries = records.map { record -> record.entry },
                        isUsingMockData = false,
                        statusMessage = "Timetable loaded from cloud."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        statusMessage = "Unable to load timetable: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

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

        val uid = userId
        if (uid == null) {
            _uiState.update {
                it.copy(
                    entries = it.entries + candidate,
                    courseCode = "",
                    title = "",
                    locationNodeId = "",
                    isOutdoor = false,
                    formErrors = emptyList(),
                    statusMessage = "Added ${candidate.courseCode} locally (sign in to sync to cloud)."
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                val entryId = UUID.randomUUID().toString()
                firestoreRepository.saveTimetableEntry(
                    userId = uid,
                    entryId = entryId,
                    entry = candidate
                )

                _uiState.update {
                    it.copy(
                        entries = it.entries + candidate,
                        courseCode = "",
                        title = "",
                        locationNodeId = "",
                        isOutdoor = false,
                        formErrors = emptyList(),
                        statusMessage = "Added ${candidate.courseCode} successfully."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        statusMessage = "Unable to save class: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun removeEntry(entry: ClassEntry) {
        val uid = userId
        if (uid == null) {
            _uiState.update {
                it.copy(
                    entries = it.entries.filterNot { existing -> existing == entry },
                    statusMessage = "Removed ${entry.courseCode} locally."
                )
            }
            return
        }

        viewModelScope.launch {
            try {
                val records = firestoreRepository.getTimetableRecords(uid)
                val matchingRecord = records.firstOrNull { it.entry == entry }

                if (matchingRecord != null) {
                    firestoreRepository.deleteTimetableEntry(
                        userId = uid,
                        entryId = matchingRecord.id
                    )
                }

                _uiState.update {
                    it.copy(
                        entries = it.entries.filterNot { existing -> existing == entry },
                        statusMessage = if (matchingRecord != null) {
                            "Removed ${entry.courseCode}."
                        } else {
                            "Removed ${entry.courseCode} (local entry)."
                        }
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        statusMessage = "Unable to delete class: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    // Import CSV (currently local only)
    fun importCsvText(csv: String, isMock: Boolean = false) {
        val result = TimetableCsvParser.parseCsv(csv)
        _uiState.update {
            it.copy(
                entries = if (result.entries.isNotEmpty()) result.entries else it.entries,
                parseErrors = result.errors,
                isUsingMockData = if (result.entries.isNotEmpty()) isMock else it.isUsingMockData,
                statusMessage = "Imported ${result.entries.size} class(es) with ${result.errors.size} error(s). CSV entries are currently local only."
            )
        }
    }

    // Import validated entries from PNG OCR preview (merges without duplicates)
    fun importOcrEntries(newEntries: List<ClassEntry>) {
        if (newEntries.isEmpty()) return
        _uiState.update { current ->
            val merged = (current.entries + newEntries).distinct()
            current.copy(
                entries = merged,
                isUsingMockData = false,
                statusMessage = "Imported ${newEntries.size} class(es) from PNG image."
            )
        }
    }

    // Load bundled sample CSV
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
    var dayDropdownExpanded by remember { mutableStateOf(false) }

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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = CyanFocus,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "My Timetable",
                        color = TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (state.isUsingMockData) {
                    MockDataBadge(label = "Mock Timetable")
                }
            }
            Text(
                text = "Manage your campus schedule and outdoor activities",
                color = TextSecondary,
                fontSize = 13.sp
            )
        }

        // Status Message Banner
        state.statusMessage?.let { msg ->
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

        // Add Class Manually Card (with subtle cyan edge highlight)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardSurface)
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        listOf(CyanFocus.copy(alpha = 0.5f), CardBorder, CyanFocus.copy(alpha = 0.5f))
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = CyanFocus,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Add Class Manually",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Day Dropdown Selector
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = state.dayOfWeek,
                    onValueChange = viewModel::onDayChange,
                    readOnly = true,
                    label = { Text("Day (Monday–Sunday)") },
                    leadingIcon = {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = TextSecondary)
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Select day",
                            tint = TextSecondary,
                            modifier = Modifier.clickable { dayDropdownExpanded = true }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = timetableFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { dayDropdownExpanded = true }
                )
                DropdownMenu(
                    expanded = dayDropdownExpanded,
                    onDismissRequest = { dayDropdownExpanded = false },
                    modifier = Modifier.background(CardSurface)
                ) {
                    DAYS_OF_WEEK.forEach { day ->
                        DropdownMenuItem(
                            text = { Text(day, color = TextPrimary) },
                            onClick = {
                                viewModel.onDayChange(day)
                                dayDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            // Start & End Time Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.startTime,
                    onValueChange = viewModel::onStartTimeChange,
                    label = { Text("Start (HH:mm)") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = TextSecondary)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = timetableFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.endTime,
                    onValueChange = viewModel::onEndTimeChange,
                    label = { Text("End (HH:mm)") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = TextSecondary)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = timetableFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            // Course Code
            OutlinedTextField(
                value = state.courseCode,
                onValueChange = viewModel::onCourseCodeChange,
                label = { Text("Course Code (e.g. WIA2007)") },
                leadingIcon = {
                    Icon(Icons.Outlined.Code, contentDescription = null, tint = TextSecondary)
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = timetableFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // Class Title
            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::onTitleChange,
                label = { Text("Class Title") },
                leadingIcon = {
                    Icon(Icons.Outlined.EditNote, contentDescription = null, tint = TextSecondary)
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = timetableFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // Campus Location ID
            OutlinedTextField(
                value = state.locationNodeId,
                onValueChange = viewModel::onLocationChange,
                label = { Text("Campus Location ID (e.g. FSKTM)") },
                leadingIcon = {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = TextSecondary)
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = timetableFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // Outdoor Toggle Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.onOutdoorChange(!state.isOutdoor) }
            ) {
                Checkbox(
                    checked = state.isOutdoor,
                    onCheckedChange = viewModel::onOutdoorChange,
                    colors = CheckboxDefaults.colors(
                        checkedColor = CyanFocus,
                        uncheckedColor = TextSecondary,
                        checkmarkColor = Color.White
                    )
                )
                Icon(
                    imageVector = Icons.Outlined.WbSunny,
                    contentDescription = null,
                    tint = HeatAmber,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Outdoor class / activity",
                    color = TextPrimary,
                    fontSize = 14.sp
                )
            }

            state.formErrors.forEach { err ->
                Text(
                    text = "• $err",
                    color = HeatRed,
                    fontSize = 12.sp
                )
            }

            // Primary Gradient + Add Class Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(BlueGradientStart, CyanGradientEnd)))
                    .clickable { viewModel.addManualEntry() },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Add Class",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Import Timetable Card (CSV or PNG Image OCR)
        var selectedImportFormat by remember { mutableStateOf("CSV") }
        var isScanningPng by remember { mutableStateOf(false) }
        var ocrPreview by remember { mutableStateOf<ImageOcrImportResult?>(null) }
        val coroutineScope = rememberCoroutineScope()

        val pngPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri: Uri? ->
            if (uri != null) {
                isScanningPng = true
                ocrPreview = null
                coroutineScope.launch {
                    ocrPreview = TimetableImageImporter.extractFromUri(context, uri)
                    isScanningPng = false
                }
            }
        }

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
                    imageVector = Icons.Outlined.UploadFile,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Import Timetable",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Format Selector (CSV vs PNG OCR)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SegmentedBg)
                    .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("CSV" to "CSV", "PNG" to "PNG Image (OCR)").forEach { (key, label) ->
                    val isSelected = selectedImportFormat == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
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
                            .clickable { selectedImportFormat = key }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.White else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            if (selectedImportFormat == "CSV") {
                OutlinedTextField(
                    value = state.csvInput,
                    onValueChange = viewModel::onCsvInputChange,
                    placeholder = {
                        Column {
                            Text("Paste CSV rows (with header)", color = TextSecondary, fontSize = 13.sp)
                            Text(
                                "Drag & drop or paste your schedule data",
                                color = TextSecondary.copy(alpha = 0.7f),
                                fontSize = 11.sp
                            )
                        }
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = TextSecondary)
                    },
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = SegmentedBg,
                        unfocusedContainerColor = SegmentedBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 84.dp)
                        .drawBehind {
                            drawRoundRect(
                                color = CardBorder,
                                cornerRadius = CornerRadius(12.dp.toPx()),
                                style = Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                )
                            )
                        }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.horizontalGradient(listOf(BlueGradientStart, CyanGradientEnd)))
                            .clickable { viewModel.importCsvText(state.csvInput, isMock = false) },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Task,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Parse CSV",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SegmentedBg)
                            .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                            .clickable { viewModel.loadSampleCsvFromAssets(context) },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Load Mock CSV",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            } else {
                // PNG Image (On-Device OCR) Option
                Text(
                    text = "Select a PNG timetable screenshot. Processed 100% on-device—no image is uploaded or stored.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(BlueGradientStart, CyanGradientEnd)))
                        .clickable(enabled = !isScanningPng) {
                            pngPickerLauncher.launch("image/png")
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isScanningPng) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Text(
                                text = "Scanning PNG on-device...",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Choose PNG Timetable",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Preview & Confirmation Gate (no blind auto-save)
                ocrPreview?.let { result ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SegmentedBg)
                            .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        result.errorMessage?.let { err ->
                            Text(text = err, color = HeatRed, fontSize = 12.sp)
                        }

                        if (result.entries.isNotEmpty()) {
                            Text(
                                text = "Detected ${result.entries.size} class(es) — review before importing:",
                                color = CyanFocus,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            result.entries.forEach { entry ->
                                Text(
                                    text = "• ${entry.dayOfWeek} ${entry.startTime}–${entry.endTime} · ${entry.courseCode} (${entry.locationNodeId})",
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Brush.horizontalGradient(listOf(BlueGradientStart, CyanGradientEnd)))
                                        .clickable {
                                            viewModel.importOcrEntries(result.entries)
                                            ocrPreview = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Confirm Import",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(CardSurface)
                                        .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
                                        .clickable { ocrPreview = null },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Discard",
                                        color = TextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }

                        if (result.skippedLines.isNotEmpty()) {
                            Text(
                                text = "Skipped ${result.skippedLines.size} unrecognized line(s).",
                                color = HeatAmber,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            state.parseErrors.forEach { err ->
                Text(
                    text = "Line ${err.lineNumber}: ${err.message}",
                    color = HeatRed,
                    fontSize = 12.sp
                )
            }
        }

        // Scheduled Classes Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardSurface)
                .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Scheduled Classes (${state.entries.size})",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )

            if (state.entries.isEmpty()) {
                Text(
                    text = "No classes added yet. Add a class above or load the mock sample CSV.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            } else {
                state.entries.forEachIndexed { index, entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${entry.courseCode} — ${entry.title}",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${entry.dayOfWeek} ${entry.startTime}–${entry.endTime} • ${entry.locationNodeId}" +
                                    if (entry.isOutdoor) " • Outdoor" else "",
                                color = if (entry.isOutdoor) HeatAmber else TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remove ${entry.courseCode}",
                            tint = TextSecondary,
                            modifier = Modifier
                                .size(22.dp)
                                .clickable { viewModel.removeEntry(entry) }
                        )
                    }
                    if (index < state.entries.lastIndex) {
                        HorizontalDivider(color = CardBorder.copy(alpha = 0.5f), thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun timetableFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CyanFocus,
    unfocusedBorderColor = CardBorder,
    focusedLabelColor = CyanFocus,
    unfocusedLabelColor = TextSecondary,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedContainerColor = SegmentedBg,
    unfocusedContainerColor = SegmentedBg
)
