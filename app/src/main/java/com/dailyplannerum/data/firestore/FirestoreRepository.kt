package com.dailyplannerum.data.firestore

import com.dailyplannerum.core.ClassEntry
import com.dailyplannerum.core.UserPreferences
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

data class TimetableRecord(
    val id: String,
    val entry: ClassEntry
)

class FirestoreRepository(
    private val firestoreProvider: () -> FirebaseFirestore = { FirebaseFirestore.getInstance() }
) {
    constructor(firestore: FirebaseFirestore) : this({ firestore })

    private val firestore: FirebaseFirestore
        get() = firestoreProvider()

    // Save user profile and preferences
    suspend fun saveUserPreferences(
        userId: String,
        email: String,
        preferences: UserPreferences
    ) {
        val userData = mapOf(
            "email" to email,
            "walkingTolerance" to preferences.walkingTolerance.name,
            "usualTransport" to preferences.usualTransport.name,
            "heatSensitivity" to preferences.heatSensitivity.name
        )

        firestore.collection("users")
            .document(userId)
            .set(userData)
            .await()
    }

    // Save a timetable entry
    suspend fun saveTimetableEntry(
        userId: String,
        entryId: String,
        entry: ClassEntry
    ) {
        val timetableData = mapOf(
            "dayOfWeek" to entry.dayOfWeek,
            "startTime" to entry.startTime,
            "endTime" to entry.endTime,
            "courseCode" to entry.courseCode,
            "title" to entry.title,
            "locationNodeId" to entry.locationNodeId,
            "isOutdoor" to entry.isOutdoor
        )

        firestore.collection("users")
            .document(userId)
            .collection("timetable")
            .document(entryId)
            .set(timetableData)
            .await()
    }

    // Retrieve timetable entries with their Firestore document IDs
    suspend fun getTimetableRecords(
        userId: String
    ): List<TimetableRecord> {
        val snapshot = firestore.collection("users")
            .document(userId)
            .collection("timetable")
            .get()
            .await()

        return snapshot.documents.mapNotNull { document ->
            val entry = ClassEntry(
                dayOfWeek = document.getString("dayOfWeek") ?: return@mapNotNull null,
                startTime = document.getString("startTime") ?: return@mapNotNull null,
                endTime = document.getString("endTime") ?: return@mapNotNull null,
                courseCode = document.getString("courseCode") ?: return@mapNotNull null,
                title = document.getString("title") ?: return@mapNotNull null,
                locationNodeId = document.getString("locationNodeId") ?: return@mapNotNull null,
                isOutdoor = document.getBoolean("isOutdoor") ?: false
            )

            TimetableRecord(
                id = document.id,
                entry = entry
            )
        }
    }

    // Retrieve timetable entries
    suspend fun getTimetable(userId: String): List<ClassEntry> {
        return getTimetableRecords(userId).map { it.entry }
    }

    // Delete a timetable entry using its actual document ID
    suspend fun deleteTimetableEntry(
        userId: String,
        entryId: String
    ) {
        firestore.collection("users")
            .document(userId)
            .collection("timetable")
            .document(entryId)
            .delete()
            .await()
    }
}
