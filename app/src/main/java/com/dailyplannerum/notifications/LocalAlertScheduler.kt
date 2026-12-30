package com.dailyplannerum.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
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
import com.dailyplannerum.R
import com.dailyplannerum.core.AlertAdvisor
import com.dailyplannerum.core.AlertChannelSetting
import com.dailyplannerum.core.AlertPayload
import com.dailyplannerum.core.AlertType
import com.dailyplannerum.core.DailyPlanFacts
import com.dailyplannerum.core.DailyPlanGenerator
import com.dailyplannerum.core.NotificationAlertPreferences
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
            heatWindow = loadType(AlertType.HEAT_WINDOW)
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
 * Creates three OS-level notification channels and schedules local WorkManager alerts
 * without requiring exact-alarm permissions or Cloud Functions/FCM (M4-FR1, M4-FR3).
 */
object LocalAlertScheduler {

    const val CHANNEL_MORNING = "um_planner_morning_summary"
    const val CHANNEL_RAIN = "um_planner_rain_leave"
    const val CHANNEL_HEAT = "um_planner_heat_window"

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
     * Used both by [LocalAlertWorker] and the in-app "Send Preview" button for NFR/FR demos.
     */
    fun postNotification(context: Context, payload: AlertPayload): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val notification = NotificationCompat.Builder(context, channelIdFor(payload.type))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.body))
            .setPriority(
                if (payload.type == AlertType.MORNING_SUMMARY) {
                    NotificationCompat.PRIORITY_DEFAULT
                } else {
                    NotificationCompat.PRIORITY_HIGH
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
    fun postPreviewForType(context: Context, type: AlertType, facts: DailyPlanFacts): Boolean {
        val payload = AlertAdvisor.buildAlertPayload(type, facts) ?: AlertPayload(
            type = type,
            title = "${type.displayTitle} (Preview)",
            body = "No active ${type.displayTitle.lowercase()} hazard right now (${facts.dayLabel}: peak risk ${facts.peakRisk.name}, max rain ${facts.maxRainProbability}%)."
        )
        return postNotification(context, payload)
    }

    private fun channelIdFor(type: AlertType): String = when (type) {
        AlertType.MORNING_SUMMARY -> CHANNEL_MORNING
        AlertType.RAIN_LEAVE -> CHANNEL_RAIN
        AlertType.HEAT_WINDOW -> CHANNEL_HEAT
    }

    private fun notificationIdFor(type: AlertType): Int = when (type) {
        AlertType.MORNING_SUMMARY -> 4101
        AlertType.RAIN_LEAVE -> 4102
        AlertType.HEAT_WINDOW -> 4103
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

        val weatherSnapshot = OpenMeteoClient(applicationContext).fetchUmWeather()
        val facts = DailyPlanGenerator.buildFacts(
            dayOfWeek = currentDayName(),
            classes = emptyList(),
            hourlyWeather = weatherSnapshot.hourly
        )

        AlertAdvisor.buildAlertPayload(alertType, facts)?.let { payload ->
            LocalAlertScheduler.postNotification(applicationContext, payload)
        }

        // Chain the next daily evaluation at the user's configured HH:mm time.
        LocalAlertScheduler.scheduleNext(
            context = applicationContext,
            type = alertType,
            targetTimeHhMm = setting.scheduledTimeHhMm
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
