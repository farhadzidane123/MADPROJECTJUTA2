package com.dailyplannerum.notifications

import android.content.Context
import com.dailyplannerum.core.ClassEntry
import com.dailyplannerum.core.HeatSensitivity
import com.dailyplannerum.core.UserPreferences
import com.dailyplannerum.core.UsualTransport
import com.dailyplannerum.core.WalkingTolerance
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local SharedPreferences snapshot of the user's timetable entries and 3 PDPA-safe preference enums
 * so background WorkManager alerts can evaluate real classes, commute mode, and heat sensitivity
 * without requiring active UI state or background Firestore queries.
 */
class LocalUserSnapshotStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveClasses(classes: List<ClassEntry>) {
        val array = JSONArray()
        classes.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("dayOfWeek", entry.dayOfWeek)
                    put("startTime", entry.startTime)
                    put("endTime", entry.endTime)
                    put("courseCode", entry.courseCode)
                    put("title", entry.title)
                    put("locationNodeId", entry.locationNodeId)
                    put("isOutdoor", entry.isOutdoor)
                }
            )
        }
        prefs.edit().putString(KEY_CLASSES_JSON, array.toString()).apply()
    }

    fun loadClasses(): List<ClassEntry> {
        val raw = prefs.getString(KEY_CLASSES_JSON, null) ?: return emptyList()
        return kotlin.runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        ClassEntry(
                            dayOfWeek = obj.optString("dayOfWeek", "Monday"),
                            startTime = obj.optString("startTime", "09:00"),
                            endTime = obj.optString("endTime", "10:00"),
                            courseCode = obj.optString("courseCode", ""),
                            title = obj.optString("title", ""),
                            locationNodeId = obj.optString("locationNodeId", ""),
                            isOutdoor = obj.optBoolean("isOutdoor", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun savePreferences(preferences: UserPreferences) {
        prefs.edit()
            .putString(KEY_WALKING_TOLERANCE, preferences.walkingTolerance.name)
            .putString(KEY_USUAL_TRANSPORT, preferences.usualTransport.name)
            .putString(KEY_HEAT_SENSITIVITY, preferences.heatSensitivity.name)
            .apply()
    }

    fun loadPreferences(): UserPreferences {
        val walking = prefs.getString(KEY_WALKING_TOLERANCE, null)
            ?.let { name -> WalkingTolerance.entries.firstOrNull { it.name == name } }
            ?: WalkingTolerance.MEDIUM
        val transport = prefs.getString(KEY_USUAL_TRANSPORT, null)
            ?.let { name -> UsualTransport.entries.firstOrNull { it.name == name } }
            ?: UsualTransport.WALK
        val sensitivity = prefs.getString(KEY_HEAT_SENSITIVITY, null)
            ?.let { name -> HeatSensitivity.entries.firstOrNull { it.name == name } }
            ?: HeatSensitivity.NORMAL
        return UserPreferences(
            walkingTolerance = walking,
            usualTransport = transport,
            heatSensitivity = sensitivity
        )
    }

    companion object {
        private const val PREFS_NAME = "um_daily_planner_user_snapshot"
        private const val KEY_CLASSES_JSON = "classes_json"
        private const val KEY_WALKING_TOLERANCE = "walking_tolerance"
        private const val KEY_USUAL_TRANSPORT = "usual_transport"
        private const val KEY_HEAT_SENSITIVITY = "heat_sensitivity"
    }
}
