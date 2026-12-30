package com.dailyplannerum.ui.alerts

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailyplannerum.core.AlertChannelSetting
import com.dailyplannerum.core.AlertType
import com.dailyplannerum.core.DailyPlanFacts
import com.dailyplannerum.core.NotificationAlertPreferences
import com.dailyplannerum.core.TimetableValidator
import com.dailyplannerum.core.UserPreferences
import com.dailyplannerum.notifications.LocalAlertScheduler
import com.dailyplannerum.notifications.NotificationSettingsStore
import com.dailyplannerum.ui.theme.BannerBorder
import com.dailyplannerum.ui.theme.BannerFill
import com.dailyplannerum.ui.theme.CardBorder
import com.dailyplannerum.ui.theme.CardSurface
import com.dailyplannerum.ui.theme.CyanFocus
import com.dailyplannerum.ui.theme.HeatRed
import com.dailyplannerum.ui.theme.NavyBg
import com.dailyplannerum.ui.theme.SafeGreen
import com.dailyplannerum.ui.theme.TextPrimary
import com.dailyplannerum.ui.theme.TextSecondary

/**
 * Module 4 notification controls allowing the user to toggle, schedule (HH:mm),
 * preview, or mute each local alert channel (M4-FR1, M4-FR3).
 * Requests POST_NOTIFICATIONS runtime permission only when an alert is enabled.
 */
@Composable
fun NotificationSettingsScreen(
    modifier: Modifier = Modifier,
    currentFacts: DailyPlanFacts? = null,
    userPreferences: UserPreferences = UserPreferences(),
    onBackToPlan: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val store = remember(context) { NotificationSettingsStore(context) }

    var alertPrefs by remember { mutableStateOf(store.load()) }
    var pendingEnableType by remember { mutableStateOf<AlertType?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    val timeInputs = remember {
        mutableStateMapOf(
            AlertType.MORNING_SUMMARY to alertPrefs.morningSummary.scheduledTimeHhMm,
            AlertType.RAIN_LEAVE to alertPrefs.rainLeave.scheduledTimeHhMm,
            AlertType.HEAT_WINDOW to alertPrefs.heatWindow.scheduledTimeHhMm,
            AlertType.HYDRATION_REMINDER to alertPrefs.hydrationReminder.scheduledTimeHhMm
        )
    }
    val timeErrors = remember { mutableStateMapOf<AlertType, String?>() }

    fun persistAndSync(updated: NotificationAlertPreferences, statusMessage: String) {
        alertPrefs = updated
        store.save(updated)
        LocalAlertScheduler.syncAllSchedules(context, updated)
        feedbackBanner = statusMessage
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val targetType = pendingEnableType
        pendingEnableType = null
        if (granted && targetType != null) {
            val current = alertPrefs.settingFor(targetType)
            val updated = alertPrefs.update(targetType, current.copy(enabled = true))
            persistAndSync(updated, "${targetType.displayTitle} enabled at ${current.scheduledTimeHhMm}.")
        } else if (!granted) {
            feedbackBanner = "Notification permission was denied. Enable notifications in Android Settings to receive alerts."
        }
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
                        text = "Alert & Notification Settings",
                        color = TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Local WorkManager alerts (no background location tracking).",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
                if (onBackToPlan != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(onClick = onBackToPlan) {
                        Text("Back to Plan", color = CyanFocus)
                    }
                }
            }
        }

        if (feedbackBanner != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BannerFill, RoundedCornerShape(12.dp))
                        .border(1.dp, BannerBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = feedbackBanner!!,
                        color = TextPrimary,
                        fontSize = 13.sp
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = {
                        val muted = NotificationAlertPreferences(
                            morningSummary = alertPrefs.morningSummary.copy(enabled = false),
                            rainLeave = alertPrefs.rainLeave.copy(enabled = false),
                            heatWindow = alertPrefs.heatWindow.copy(enabled = false),
                            hydrationReminder = alertPrefs.hydrationReminder.copy(enabled = false)
                        )
                        persistAndSync(muted, "All local alert channels muted.")
                    }
                ) {
                    Text("Mute All Alerts", color = TextSecondary)
                }
            }
        }

        items(AlertType.entries) { type ->
            val setting = alertPrefs.settingFor(type)
            val draftTime = timeInputs[type] ?: setting.scheduledTimeHhMm
            val errorText = timeErrors[type]

            AlertChannelCard(
                type = type,
                setting = setting,
                draftTime = draftTime,
                errorText = errorText,
                canSendPreview = currentFacts != null,
                onToggleChanged = { wantEnabled ->
                    if (wantEnabled &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !LocalAlertScheduler.hasNotificationPermission(context)
                    ) {
                        pendingEnableType = type
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        val updated = alertPrefs.update(type, setting.copy(enabled = wantEnabled))
                        val msg = if (wantEnabled) {
                            "${type.displayTitle} scheduled daily at ${setting.scheduledTimeHhMm}."
                        } else {
                            "${type.displayTitle} muted."
                        }
                        persistAndSync(updated, msg)
                    }
                },
                onDraftTimeChanged = { newText ->
                    timeInputs[type] = newText
                    timeErrors[type] = null
                },
                onSaveTime = {
                    val trimmed = draftTime.trim()
                    if (TimetableValidator.parseTimeToMinutes(trimmed) == null) {
                        timeErrors[type] = "Enter valid 24-hour HH:mm time (e.g. ${type.defaultTimeHhMm})."
                    } else {
                        timeErrors[type] = null
                        val updated = alertPrefs.update(
                            type,
                            setting.copy(scheduledTimeHhMm = trimmed)
                        )
                        persistAndSync(
                            updated,
                            "${type.displayTitle} schedule updated to $trimmed."
                        )
                    }
                },
                onSendPreview = {
                    val facts = currentFacts ?: return@AlertChannelCard
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !LocalAlertScheduler.hasNotificationPermission(context)
                    ) {
                        pendingEnableType = type
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        val posted = LocalAlertScheduler.postPreviewForType(
                            context = context,
                            type = type,
                            facts = facts,
                            preferences = userPreferences
                        )
                        feedbackBanner = if (posted) {
                            "Sent preview notification for ${type.displayTitle}."
                        } else {
                            "Unable to post notification (check OS notification settings)."
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun AlertChannelCard(
    type: AlertType,
    setting: AlertChannelSetting,
    draftTime: String,
    errorText: String?,
    canSendPreview: Boolean,
    onToggleChanged: (Boolean) -> Unit,
    onDraftTimeChanged: (String) -> Unit,
    onSaveTime: () -> Unit,
    onSendPreview: () -> Unit
) {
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = type.displayTitle,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = type.description,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = setting.enabled,
                onCheckedChange = onToggleChanged,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = NavyBg,
                    checkedTrackColor = SafeGreen
                )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draftTime,
                onValueChange = onDraftTimeChanged,
                label = { Text("Daily check (HH:mm)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = CyanFocus,
                    unfocusedBorderColor = CardBorder,
                    focusedLabelColor = CyanFocus,
                    unfocusedLabelColor = TextSecondary
                )
            )
            Button(
                onClick = onSaveTime,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanFocus,
                    contentColor = NavyBg
                )
            ) {
                Text("Save Time", fontWeight = FontWeight.SemiBold)
            }
        }

        if (errorText != null) {
            Text(
                text = errorText,
                color = HeatRed,
                fontSize = 12.sp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (setting.enabled) {
                    "Active daily at ${setting.scheduledTimeHhMm}"
                } else {
                    "Muted (saved time: ${setting.scheduledTimeHhMm})"
                },
                color = if (setting.enabled) SafeGreen else TextSecondary,
                fontSize = 12.sp
            )
            if (canSendPreview) {
                OutlinedButton(onClick = onSendPreview) {
                    Text("Preview Alert", color = CyanFocus, fontSize = 12.sp)
                }
            }
        }
    }
}
