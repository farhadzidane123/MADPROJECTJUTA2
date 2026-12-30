package com.dailyplannerum.ui.admin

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailyplannerum.core.RefillPoint
import com.dailyplannerum.data.campus.CampusDataRepository
import com.dailyplannerum.data.campus.CampusPath
import com.dailyplannerum.data.campus.FeedbackSummary
import com.dailyplannerum.data.campus.SafetyContent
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
import com.dailyplannerum.ui.theme.SafeGreen
import com.dailyplannerum.ui.theme.SegmentedBg
import com.dailyplannerum.ui.theme.TextPrimary
import com.dailyplannerum.ui.theme.TextSecondary
import java.util.UUID

private enum class AdminSection(val label: String) {
    PATHS("Paths"),
    REFILL_AND_SAFETY("Refill & Safety"),
    FEEDBACK("Summary")
}

/**
 * Module 5 (M5-FR1 to M5-FR3): Campus Data Administration screen.
 * Edits are stored in-memory via [CampusDataRepository] and immediately reflected in M2 & M3.
 */
@Composable
fun AdminScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        CampusDataRepository.ensureLoaded(context)
    }

    val campusData by CampusDataRepository.data.collectAsState()

    // Simple demo admin gate per ROLE_EXPLANATION.md (no backend role system in MVP)
    var isAdminEnabled by remember { mutableStateOf(false) }
    var selectedSection by remember { mutableStateOf(AdminSection.PATHS) }

    // Dialog states for CRUD
    var editingPath by remember { mutableStateOf<CampusPath?>(null) }
    var showPathDialog by remember { mutableStateOf(false) }

    var editingRefill by remember { mutableStateOf<RefillPoint?>(null) }
    var showRefillDialog by remember { mutableStateOf(false) }

    var editingSafety by remember { mutableStateOf<SafetyContent?>(null) }
    var showSafetyDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NavyBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header with Back button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Preferences",
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AdminPanelSettings,
                        contentDescription = null,
                        tint = CyanFocus,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Campus Data Admin",
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Manage UM paths, refill points & safety tips (in-memory)",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // Admin Mode Gate Card
        AdminCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Admin Edit Mode (Demo Gate)",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isAdminEnabled) {
                            "Unlocked: edits apply live to Routes (M2) and Heat Guide (M3)."
                        } else {
                            "Enable to add, edit, or delete campus data."
                        },
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = isAdminEnabled,
                    onCheckedChange = { isAdminEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = CyanFocus,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = SegmentedBg
                    )
                )
            }
        }

        if (!isAdminEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BannerFill)
                    .border(1.dp, BannerBorder, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "Admin tools are locked. Turn on Admin Edit Mode above to manage campus paths (M5-FR1), refill points & safety content (M5-FR2), and view feedback summaries (M5-FR3).",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
            return@Column
        }

        // Section Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SegmentedBg)
                .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AdminSection.entries.forEach { section ->
                val selected = section == selectedSection
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (selected) {
                                Modifier.background(
                                    Brush.horizontalGradient(listOf(BlueGradientStart, CyanGradientEnd))
                                )
                            } else {
                                Modifier.background(Color.Transparent)
                            }
                        )
                        .clickable { selectedSection = section }
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = section.label,
                        color = if (selected) Color.White else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }

        when (selectedSection) {
            AdminSection.PATHS -> {
                PathsSection(
                    paths = campusData.paths,
                    onAdd = {
                        editingPath = null
                        showPathDialog = true
                    },
                    onEdit = { path ->
                        editingPath = path
                        showPathDialog = true
                    },
                    onDelete = { id -> CampusDataRepository.deletePath(id) }
                )
            }

            AdminSection.REFILL_AND_SAFETY -> {
                RefillAndSafetySection(
                    refillPoints = campusData.refillPoints,
                    safetyContent = campusData.safetyContent,
                    onAddRefill = {
                        editingRefill = null
                        showRefillDialog = true
                    },
                    onEditRefill = { point ->
                        editingRefill = point
                        showRefillDialog = true
                    },
                    onDeleteRefill = { id -> CampusDataRepository.deleteRefillPoint(id) },
                    onAddSafety = {
                        editingSafety = null
                        showSafetyDialog = true
                    },
                    onEditSafety = { item ->
                        editingSafety = item
                        showSafetyDialog = true
                    },
                    onDeleteSafety = { id -> CampusDataRepository.deleteSafetyContent(id) }
                )
            }

            AdminSection.FEEDBACK -> {
                FeedbackSummarySection(
                    pathCount = campusData.paths.size,
                    refillCount = campusData.refillPoints.size,
                    safetyCount = campusData.safetyContent.size,
                    feedback = campusData.feedback
                )
            }
        }
    }

    if (showPathDialog) {
        PathEditDialog(
            initial = editingPath,
            onDismiss = { showPathDialog = false },
            onSave = { path ->
                val error = CampusDataRepository.savePath(path)
                if (error == null) showPathDialog = false
                error
            }
        )
    }

    if (showRefillDialog) {
        RefillEditDialog(
            initial = editingRefill,
            onDismiss = { showRefillDialog = false },
            onSave = { point ->
                val error = CampusDataRepository.saveRefillPoint(point)
                if (error == null) showRefillDialog = false
                error
            }
        )
    }

    if (showSafetyDialog) {
        SafetyEditDialog(
            initial = editingSafety,
            onDismiss = { showSafetyDialog = false },
            onSave = { item ->
                val error = CampusDataRepository.saveSafetyContent(item)
                if (error == null) showSafetyDialog = false
                error
            }
        )
    }
}

@Composable
private fun PathsSection(
    paths: List<CampusPath>,
    onAdd: () -> Unit,
    onEdit: (CampusPath) -> Unit,
    onDelete: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeaderRow(
            title = "Campus Paths (${paths.size})",
            addLabel = "Add Path",
            onAdd = onAdd
        )
        paths.forEach { path ->
            AdminCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${path.from} → ${path.to}",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (path.label.isNotBlank()) {
                            Text(
                                text = path.label,
                                color = CyanFocus,
                                fontSize = 12.sp
                            )
                        }
                        Text(
                            text = "Distance: ${path.distanceM.toInt()} m  •  Covered: ${(path.coveredShare * 100).toInt()}%  •  Shade: ${(path.shadeLevel * 100).toInt()}%",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Row {
                        IconButton(onClick = { onEdit(path) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit path", tint = CyanFocus)
                        }
                        IconButton(onClick = { onDelete(path.id) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete path", tint = HeatRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RefillAndSafetySection(
    refillPoints: List<RefillPoint>,
    safetyContent: List<SafetyContent>,
    onAddRefill: () -> Unit,
    onEditRefill: (RefillPoint) -> Unit,
    onDeleteRefill: (String) -> Unit,
    onAddSafety: () -> Unit,
    onEditSafety: (SafetyContent) -> Unit,
    onDeleteSafety: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionHeaderRow(
            title = "Water Refill Points (${refillPoints.size})",
            addLabel = "Add Refill",
            onAdd = onAddRefill
        )
        refillPoints.forEach { point ->
            AdminCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = point.name,
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Landmark ID: ${point.nodeId}",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Row {
                        IconButton(onClick = { onEditRefill(point) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit refill point", tint = CyanFocus)
                        }
                        IconButton(onClick = { onDeleteRefill(point.id) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete refill point", tint = HeatRed)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        SectionHeaderRow(
            title = "Safety Content (${safetyContent.size})",
            addLabel = "Add Tip",
            onAdd = onAddSafety
        )
        safetyContent.forEach { item ->
            AdminCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = item.title,
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = item.body,
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Row {
                        IconButton(onClick = { onEditSafety(item) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit safety tip", tint = CyanFocus)
                        }
                        IconButton(onClick = { onDeleteSafety(item.id) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete safety tip", tint = HeatRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackSummarySection(
    pathCount: Int,
    refillCount: Int,
    safetyCount: Int,
    feedback: FeedbackSummary
) {
    val total = feedback.helpful + feedback.notHelpful
    val helpfulPct = if (total > 0) (feedback.helpful * 100) / total else 0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AdminCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Feedback Summary (M5-FR3)",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                MockDataBadge(label = "Mock Feedback")
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatPill(
                    label = "Helpful",
                    value = "${feedback.helpful}",
                    accent = SafeGreen,
                    modifier = Modifier.weight(1f)
                )
                StatPill(
                    label = "Not Helpful",
                    value = "${feedback.notHelpful}",
                    accent = HeatAmber,
                    modifier = Modifier.weight(1f)
                )
                StatPill(
                    label = "Positive",
                    value = "$helpfulPct%",
                    accent = CyanFocus,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        AdminCard {
            Text(
                text = "Active Campus Dataset",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Paths: $pathCount  •  Refill Points: $refillCount  •  Safety Tips: $safetyCount",
                color = TextSecondary,
                fontSize = 13.sp
            )
            Text(
                text = "Changes are held in memory for this session and reset when the app restarts.",
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SegmentedBg)
            .border(1.dp, CardBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = value, color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(text = label, color = TextSecondary, fontSize = 11.sp)
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    addLabel: String,
    onAdd: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Button(
            onClick = onAdd,
            colors = ButtonDefaults.buttonColors(containerColor = BlueGradientStart),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = " $addLabel", fontSize = 13.sp)
        }
    }
}

@Composable
private fun AdminCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurface)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        content()
    }
}

@Composable
private fun PathEditDialog(
    initial: CampusPath?,
    onDismiss: () -> Unit,
    onSave: (CampusPath) -> String?
) {
    var from by remember { mutableStateOf(initial?.from ?: "") }
    var to by remember { mutableStateOf(initial?.to ?: "") }
    var distance by remember { mutableStateOf(initial?.distanceM?.toString() ?: "") }
    var covered by remember { mutableStateOf(initial?.coveredShare?.toString() ?: "0.5") }
    var shade by remember { mutableStateOf(initial?.shadeLevel?.toString() ?: "0.5") }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextPrimary,
        title = { Text(if (initial == null) "Add Campus Path" else "Edit Campus Path") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminField(value = from, onValueChange = { from = it }, label = "From Node ID (e.g. FSKTM)")
                AdminField(value = to, onValueChange = { to = it }, label = "To Node ID (e.g. UM_LIBRARY)")
                AdminField(
                    value = distance,
                    onValueChange = { distance = it },
                    label = "Distance (meters, > 0)",
                    keyboardType = KeyboardType.Decimal
                )
                AdminField(
                    value = covered,
                    onValueChange = { covered = it },
                    label = "Covered Share (0.0 to 1.0)",
                    keyboardType = KeyboardType.Decimal
                )
                AdminField(
                    value = shade,
                    onValueChange = { shade = it },
                    label = "Shade Level (0.0 to 1.0)",
                    keyboardType = KeyboardType.Decimal
                )
                AdminField(value = label, onValueChange = { label = it }, label = "Walkway Label (optional)")
                error?.let { Text(text = it, color = HeatRed, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val distVal = distance.toDoubleOrNull()
                val covVal = covered.toDoubleOrNull()
                val shadeVal = shade.toDoubleOrNull()
                if (distVal == null || covVal == null || shadeVal == null) {
                    error = "Distance, covered share, and shade level must be valid numbers."
                } else {
                    error = onSave(
                        CampusPath(
                            id = initial?.id ?: "p_${UUID.randomUUID().toString().take(6)}",
                            from = from.trim(),
                            to = to.trim(),
                            distanceM = distVal,
                            coveredShare = covVal,
                            shadeLevel = shadeVal,
                            label = label.trim()
                        )
                    )
                }
            }) {
                Text("Save", color = CyanFocus)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun RefillEditDialog(
    initial: RefillPoint?,
    onDismiss: () -> Unit,
    onSave: (RefillPoint) -> String?
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var nodeId by remember { mutableStateOf(initial?.nodeId ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextPrimary,
        title = { Text(if (initial == null) "Add Refill Point" else "Edit Refill Point") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminField(value = name, onValueChange = { name = it }, label = "Station Name")
                AdminField(value = nodeId, onValueChange = { nodeId = it }, label = "Landmark Node ID (e.g. FSKTM)")
                error?.let { Text(text = it, color = HeatRed, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                error = onSave(
                    RefillPoint(
                        id = initial?.id ?: "r_${UUID.randomUUID().toString().take(6)}",
                        name = name.trim(),
                        nodeId = nodeId.trim()
                    )
                )
            }) {
                Text("Save", color = CyanFocus)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun SafetyEditDialog(
    initial: SafetyContent?,
    onDismiss: () -> Unit,
    onSave: (SafetyContent) -> String?
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextPrimary,
        title = { Text(if (initial == null) "Add Safety Tip" else "Edit Safety Tip") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminField(value = title, onValueChange = { title = it }, label = "Title")
                AdminField(value = body, onValueChange = { body = it }, label = "Guidance Text", singleLine = false)
                error?.let { Text(text = it, color = HeatRed, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                error = onSave(
                    SafetyContent(
                        id = initial?.id ?: "s_${UUID.randomUUID().toString().take(6)}",
                        title = title.trim(),
                        body = body.trim()
                    )
                )
            }) {
                Text("Save", color = CyanFocus)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun AdminField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = CyanFocus,
            unfocusedBorderColor = CardBorder,
            focusedLabelColor = CyanFocus,
            unfocusedLabelColor = TextSecondary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
