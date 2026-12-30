package com.dailyplannerum.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.dailyplannerum.MainActivity
import com.dailyplannerum.R
import com.dailyplannerum.core.AlertAdvisor
import com.dailyplannerum.core.AlertChannelSetting
import com.dailyplannerum.core.AlertPayload
import com.dailyplannerum.core.AlertType
import com.dailyplannerum.core.DailyPlanFacts
import com.dailyplannerum.core.DailyPlanGenerator
import com.dailyplannerum.core.NotificationAlertPreferences
import com.dailyplannerum.core.UserPreferences
import com.dailyplannerum.data.OpenMeteoClient
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Persists per-alert toggle and HH:mm schedule settings in local SharedPreferences (M4-FR3).
 */
class NotificationSettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): NotificationAlertPreferences {
        return NotificationAlertPreferences(
            morningSummary = loadType(AlertType.MORNING_SUMMARY),
            rainLeave = loadType(AlertType.RAIN_LEAVE),
            heatWindow = loadType(AlertType.HEAT_WINDOW),
            hydrationReminder = loadType(AlertType.HYDRATION_REMINDER)
        )
    }

    fun save(settings: NotificationAlertPreferences) {
        prefs.edit().apply {
            AlertType.entries.forEach { type ->
                val s = settings.settingFor(type)
                putBoolean(enabledKey(type), s.enabled)
                putString(timeKey(type), s.scheduledTimeHhMm)
            }
        }.apply()
    }

    private fun loadType(type: AlertType): AlertChannelSetting {
        val enabled = prefs.getBoolean(enabledKey(type), false)
        val time = prefs.getString(timeKey(type), type.defaultTimeHhMm) ?: type.defaultTimeHhMm
        return AlertChannelSetting(enabled = enabled, scheduledTimeHhMm = time)
    }

    private fun enabledKey(type: AlertType): String = "enabled_${type.name}"
    private fun timeKey(type: AlertType): String = "time_${type.name}"

    companion object {
        private const val PREFS_NAME = "um_daily_planner_alert_prefs"
    }
}

/**
 * Creates OS-level notification channels and schedules local WorkManager alerts
 * without requiring exact-alarm permissions or Cloud Functions/FCM (M4-FR1, M4-FR3).
 */
object LocalAlertScheduler {

    const val CHANNEL_MORNING = "um_planner_morning_summary"
    const val CHANNEL_RAIN = "um_planner_rain_leave"
    const val CHANNEL_HEAT = "um_planner_heat_window"
    const val CHANNEL_HYDRATION = "um_planner_hydration_reminder"

    const val EXTRA_TARGET_DESTINATION = "um_planner_target_destination"
    const val TARGET_TODAY_PLAN = "today_plan"
    const val TARGET_TODAY_HEAT = "today_heat"
    const val TARGET_ROUTES = "routes"

    internal const val KEY_ALERT_TYPE = "alert_type"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_MORNING,
                AlertType.MORNING_SUMMARY.displayTitle,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = AlertType.MORNING_SUMMARY.description
            },
            NotificationChannel(
                CHANNEL_RAIN,
                AlertType.RAIN_LEAVE.displayTitle,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = AlertType.RAIN_LEAVE.description
            },
            NotificationChannel(
                CHANNEL_HEAT,
                AlertType.HEAT_WINDOW.displayTitle,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = AlertType.HEAT_WINDOW.description
            },
            NotificationChannel(
                CHANNEL_HYDRATION,
                AlertType.HYDRATION_REMINDER.displayTitle,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = AlertType.HYDRATION_REMINDER.description
            }
        )
        manager.createNotificationChannels(channels)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun syncAllSchedules(context: Context, preferences: NotificationAlertPreferences) {
        ensureChannels(context)
        AlertType.entries.forEach { type ->
            val setting = preferences.settingFor(type)
            if (setting.enabled) {
                scheduleNext(context, type, setting.scheduledTimeHhMm)
            } else {
                cancel(context, type)
            }
        }
    }

    fun scheduleNext(context: Context, type: AlertType, targetTimeHhMm: String) {
        ensureChannels(context)
        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val delayMinutes = AlertAdvisor.computeInitialDelayMinutes(
            nowMinutesOfDay = nowMinutes,
            targetTimeHhMm = targetTimeHhMm
        )

        val request = OneTimeWorkRequestBuilder<LocalAlertWorker>()
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .setInputData(workDataOf(KEY_ALERT_TYPE to type.name))
            .addTag(workNameFor(type))
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            workNameFor(type),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context, type: AlertType) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workNameFor(type))
    }

    /**
     * Posts a local notification immediately if [hasNotificationPermission] is true.
     * Tapping the notification opens the matching in-app screen.
     */
    fun postNotification(context: Context, payload: AlertPayload): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_DESTINATION, targetDestinationFor(payload.type))
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationIdFor(payload.type),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelIdFor(payload.type))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.body))
            .setContentIntent(pendingIntent)
            .setPriority(
                if (payload.type == AlertType.RAIN_LEAVE || payload.type == AlertType.HEAT_WINDOW) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setAutoCancel(true)
            .build()

        return kotlin.runCatching {
            NotificationManagerCompat.from(context).notify(notificationIdFor(payload.type), notification)
            true
        }.getOrDefault(false)
    }

    /**
     * Builds a preview [AlertPayload] for demo/testing even when current skies are mild.
     */
    fun postPreviewForType(
        context: Context,
        type: AlertType,
        facts: DailyPlanFacts,
        preferences: UserPreferences = UserPreferences()
    ): Boolean {
        val payload = AlertAdvisor.buildAlertPayload(type, facts, preferences) ?: AlertPayload(
            type = type,
            title = "${type.displayTitle} (Preview)",
            body = "No active ${type.displayTitle.lowercase()} right now (${facts.dayLabel}: peak heat ${facts.peakRisk.name}, max rain ${facts.maxRainProbability}%)."
        )
        return postNotification(context, payload)
    }

    private fun targetDestinationFor(type: AlertType): String = when (type) {
        AlertType.MORNING_SUMMARY -> TARGET_TODAY_PLAN
        AlertType.RAIN_LEAVE -> TARGET_ROUTES
        AlertType.HEAT_WINDOW,
        AlertType.HYDRATION_REMINDER -> TARGET_TODAY_HEAT
    }

    private fun channelIdFor(type: AlertType): String = when (type) {
        AlertType.MORNING_SUMMARY -> CHANNEL_MORNING
        AlertType.RAIN_LEAVE -> CHANNEL_RAIN
        AlertType.HEAT_WINDOW -> CHANNEL_HEAT
        AlertType.HYDRATION_REMINDER -> CHANNEL_HYDRATION
    }

    private fun notificationIdFor(type: AlertType): Int = when (type) {
        AlertType.MORNING_SUMMARY -> 4101
        AlertType.RAIN_LEAVE -> 4102
        AlertType.HEAT_WINDOW -> 4103
        AlertType.HYDRATION_REMINDER -> 4104
    }

    private fun workNameFor(type: AlertType): String = "um_local_alert_${type.name.lowercase()}"
}

class LocalAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val typeName = inputData.getString(LocalAlertScheduler.KEY_ALERT_TYPE)
            ?: return Result.failure()
        val alertType = AlertType.entries.firstOrNull { it.name == typeName }
            ?: return Result.failure()

        val store = NotificationSettingsStore(applicationContext)
        val currentPrefs = store.load()
        val setting = currentPrefs.settingFor(alertType)
        if (!setting.enabled) {
            return Result.success()
        }

        val snapshotStore = LocalUserSnapshotStore(applicationContext)
        val savedClasses = snapshotStore.loadClasses()
        val savedUserPrefs = snapshotStore.loadPreferences()

        val weatherSnapshot = OpenMeteoClient(applicationContext).fetchUmWeather()
        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = currentDayName(),
            classes = savedClasses,
            hourlyWeather = weatherSnapshot.hourly,
            heatSensitivity = savedUserPrefs.heatSensitivity
        )

        AlertAdvisor.buildAlertPayload(alertType, facts, savedUserPrefs)?.let { payload ->
            LocalAlertScheduler.postNotification(applicationContext, payload)
        }

        val nextTargetTime = AlertAdvisor.computeSmartTriggerTimeHhMm(
            type = alertType,
            configuredTimeHhMm = setting.scheduledTimeHhMm,
            facts = facts
        )
        LocalAlertScheduler.scheduleNext(
            context = applicationContext,
            type = alertType,
            targetTimeHhMm = nextTargetTime
        )
        return Result.success()
    }

    private fun currentDayName(): String {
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
}
