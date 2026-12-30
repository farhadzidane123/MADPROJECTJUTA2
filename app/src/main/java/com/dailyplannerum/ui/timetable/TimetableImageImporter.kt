package com.dailyplannerum.ui.timetable

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.dailyplannerum.core.ClassEntry
import com.dailyplannerum.core.TimetableValidator
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class ImageOcrImportResult(
    val entries: List<ClassEntry>,
    val skippedLines: List<String>,
    val rawText: String,
    val errorMessage: String? = null
)

/**
 * On-device PNG/image timetable importer using Google ML Kit Text Recognition.
 *
 * Safety features:
 * - 100% on-device OCR (no image upload, no server/API key, PDPA-safe).
 * - Safe MIME/decode handling and downsampling (max 2048px) to prevent OOM crashes.
 * - Every parsed row is validated with [TimetableValidator] before being offered for preview.
 */
object TimetableImageImporter {

    private const val MAX_IMAGE_DIMENSION = 2048

    private val dayMap = mapOf(
        "monday" to "Monday", "mon" to "Monday",
        "tuesday" to "Tuesday", "tue" to "Tuesday", "tues" to "Tuesday",
        "wednesday" to "Wednesday", "wed" to "Wednesday",
        "thursday" to "Thursday", "thu" to "Thursday", "thur" to "Thursday", "thurs" to "Thursday",
        "friday" to "Friday", "fri" to "Friday",
        "saturday" to "Saturday", "sat" to "Saturday",
        "sunday" to "Sunday", "sun" to "Sunday"
    )

    private val timeRangeRegex = Regex("""(\d{1,2}[:.]\d{2})\s*[-–—to]+\s*(\d{1,2}[:.]\d{2})""", RegexOption.IGNORE_CASE)
    private val courseCodeRegex = Regex("""\b[A-Z]{2,4}\s?\d{4}\b""")

    suspend fun extractFromUri(context: Context, uri: Uri): ImageOcrImportResult = withContext(Dispatchers.IO) {
        try {
            val mime = context.contentResolver.getType(uri)
            if (mime != null && !mime.startsWith("image/")) {
                return@withContext ImageOcrImportResult(
                    entries = emptyList(),
                    skippedLines = emptyList(),
                    rawText = "",
                    errorMessage = "Selected file is not an image ($mime). Please choose a PNG screenshot."
                )
            }

            val bitmap = decodeSafelyDownsampled(context, uri)
                ?: return@withContext ImageOcrImportResult(
                    entries = emptyList(),
                    skippedLines = emptyList(),
                    rawText = "",
                    errorMessage = "Could not read image file. Please try another PNG screenshot."
                )

            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val ocrText = try {
                val inputImage = InputImage.fromBitmap(bitmap, 0)
                recognizer.process(inputImage).await().text
            } finally {
                bitmap.recycle()
                recognizer.close()
            }

            if (ocrText.isBlank()) {
                return@withContext ImageOcrImportResult(
                    entries = emptyList(),
                    skippedLines = emptyList(),
                    rawText = "",
                    errorMessage = "No readable text found in the image. Try a clearer timetable screenshot."
                )
            }

            parseOcrText(ocrText)
        } catch (e: Exception) {
            ImageOcrImportResult(
                entries = emptyList(),
                skippedLines = emptyList(),
                rawText = "",
                errorMessage = "Failed to scan image: ${e.message ?: "unexpected error"}"
            )
        }
    }

    /**
     * Parses raw OCR text into validated [ClassEntry] items.
     * Tracks the most recently seen day heading so multi-line timetables under a day header work.
     */
    internal fun parseOcrText(rawText: String): ImageOcrImportResult {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val entries = mutableListOf<ClassEntry>()
        val skipped = mutableListOf<String>()

        var currentDay: String? = null

        for (line in lines) {
            val detectedDay = findDayInLine(line)
            if (detectedDay != null) {
                currentDay = detectedDay
            }

            val timeMatch = timeRangeRegex.find(line)
            if (timeMatch == null) {
                continue
            }

            val day = detectedDay ?: currentDay
            if (day == null) {
                skipped.add("No day found for: $line")
                continue
            }

            val startTime = normalizeTime(timeMatch.groupValues[1])
            val endTime = normalizeTime(timeMatch.groupValues[2])
            val courseCode = courseCodeRegex.find(line)?.value?.replace(" ", "") ?: "CLASS"

            // Remove day, time range, and course code to get a readable title/location hint
            val remainder = line
                .replace(timeMatch.value, " ")
                .replace(courseCode, " ")
                .replace(Regex("""\b(Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday|Mon|Tue|Tues|Wed|Thu|Thur|Thurs|Fri|Sat|Sun)\b""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""\s+"""), " ")
                .trim(' ', '-', ',', '|', ':')

            val title = remainder.ifBlank { courseCode }
            val locationNodeId = guessLocationNodeId(line)
            val isOutdoor = line.contains("outdoor", ignoreCase = true) ||
                line.contains("field", ignoreCase = true) ||
                line.contains("arena", ignoreCase = true)

            val candidate = ClassEntry(
                dayOfWeek = day,
                startTime = startTime,
                endTime = endTime,
                courseCode = courseCode,
                title = title,
                locationNodeId = locationNodeId,
                isOutdoor = isOutdoor
            )

            val validationErrors = TimetableValidator.validate(candidate)
            if (validationErrors.isEmpty()) {
                if (entries.none { it == candidate }) {
                    entries.add(candidate)
                }
            } else {
                skipped.add("$line (${validationErrors.joinToString("; ")})")
            }
        }

        return ImageOcrImportResult(
            entries = entries,
            skippedLines = skipped,
            rawText = rawText,
            errorMessage = if (entries.isEmpty()) {
                "No valid classes detected. Ensure the PNG shows day names (e.g. Monday) and 24h times (e.g. 09:00-11:00)."
            } else {
                null
            }
        )
    }

    private fun decodeSafelyDownsampled(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION ||
            bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    private fun findDayInLine(line: String): String? {
        val words = line.lowercase().split(Regex("""[^a-z]+"""))
        for (word in words) {
            dayMap[word]?.let { return it }
        }
        return null
    }

    private fun normalizeTime(raw: String): String {
        val parts = raw.replace('.', ':').split(':')
        if (parts.size != 2) return raw
        val hh = parts[0].padStart(2, '0')
        val mm = parts[1].padStart(2, '0')
        return "$hh:$mm"
    }

    private fun guessLocationNodeId(line: String): String {
        val upper = line.uppercase()
        return when {
            upper.contains("FSKTM") || upper.contains("FCSIT") -> "FSKTM"
            upper.contains("LIBRARY") || upper.contains("PERPUSTAKAAN") -> "UM_LIBRARY"
            upper.contains("ARENA") || upper.contains("STADIUM") -> "UM_ARENA"
            upper.contains("DTC") || upper.contains("CANSELOR") -> "DEWAN_TUNKU_CANSELOR"
            upper.contains("PERDANASISWA") || upper.contains("KPS") -> "KOMPLEKS_PERDANASISWA"
            else -> "FSKTM"
        }
    }
}
