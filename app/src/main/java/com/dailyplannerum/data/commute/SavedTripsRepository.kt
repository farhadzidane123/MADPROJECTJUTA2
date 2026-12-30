package com.dailyplannerum.data.commute

import android.content.Context
import androidx.core.content.edit
import com.dailyplannerum.core.CommuteMode
import com.dailyplannerum.core.CommutePlanner
import com.dailyplannerum.core.SavedTrip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local SharedPreferences store for frequent commute trips (M6-FR2).
 * Keeps saved trips on-device without requiring extra permissions or Firestore schema changes.
 */
class SavedTripsRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _trips = MutableStateFlow(loadTrips())
    val trips: StateFlow<List<SavedTrip>> = _trips.asStateFlow()

    fun saveTrip(trip: SavedTrip) {
        val updated = CommutePlanner.upsertSavedTrip(_trips.value, trip)
        persist(updated)
        _trips.value = updated
    }

    fun deleteTrip(tripId: String) {
        val updated = _trips.value.filterNot { it.id == tripId }
        persist(updated)
        _trips.value = updated
    }

    private fun loadTrips(): List<SavedTrip> {
        val raw = prefs.getString(KEY_TRIPS_JSON, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()

        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val modeName = obj.optString("preferredMode", CommuteMode.BUS.name)
                    val mode = runCatching { CommuteMode.valueOf(modeName) }
                        .getOrDefault(CommuteMode.BUS)
                    add(
                        SavedTrip(
                            id = obj.getString("id"),
                            label = obj.getString("label"),
                            origin = obj.getString("origin"),
                            destination = obj.getString("destination"),
                            distanceKm = obj.getDouble("distanceKm"),
                            preferredMode = mode
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist(trips: List<SavedTrip>) {
        val array = JSONArray()
        trips.forEach { trip ->
            val obj = JSONObject().apply {
                put("id", trip.id)
                put("label", trip.label)
                put("origin", trip.origin)
                put("destination", trip.destination)
                put("distanceKm", trip.distanceKm)
                put("preferredMode", trip.preferredMode.name)
            }
            array.put(obj)
        }
        prefs.edit {
            putString(KEY_TRIPS_JSON, array.toString())
        }
    }

    companion object {
        private const val PREFS_NAME = "um_commute_saved_trips"
        private const val KEY_TRIPS_JSON = "saved_trips_json"
    }
}
