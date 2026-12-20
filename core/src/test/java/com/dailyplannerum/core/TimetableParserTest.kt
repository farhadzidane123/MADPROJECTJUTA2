package com.dailyplannerum.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM unit tests for M1-FR2 timetable CSV parsing and validation, plus M1-FR1 UM email validation.
 */
class TimetableParserTest {

    private val validHeader =
        "dayOfWeek,startTime,endTime,courseCode,title,locationNodeId,isOutdoor"

    @Test
    fun parseCsv_validFile_returnsAllEntriesWithNoErrors() {
        val csv = """
            $validHeader
            Monday,09:00,11:00,WIA2007,Mobile Application Development,FSKTM,false
            Wednesday,16:00,18:00,UM_SPORT,Outdoor Track Training,UM_ARENA,true
        """.trimIndent()

        val result = TimetableCsvParser.parseCsv(csv)

        assertTrue(result.errors.isEmpty())
        assertEquals(2, result.entries.size)
        assertEquals("Monday", result.entries[0].dayOfWeek)
        assertEquals("WIA2007", result.entries[0].courseCode)
        assertFalse(result.entries[0].isOutdoor)
        assertTrue(result.entries[1].isOutdoor)
    }

    @Test
    fun parseCsv_withBomAndBlankLines_parsesCleanly() {
        val csv = "\uFEFF$validHeader\n\nTuesday,10:00,12:00,GIG1013,Ethics,DTC,false\n   \n"

        val result = TimetableCsvParser.parseCsv(csv)

        assertTrue(result.errors.isEmpty())
        assertEquals(1, result.entries.size)
        assertEquals("GIG1013", result.entries[0].courseCode)
    }

    @Test
    fun parseCsv_badHeader_returnsHeaderError() {
        val csv = """
            day,start,end,code,name,room,outdoor
            Monday,09:00,11:00,WIA2007,Mobile App Dev,FSKTM,false
        """.trimIndent()

        val result = TimetableCsvParser.parseCsv(csv)

        assertTrue(result.entries.isEmpty())
        assertEquals(1, result.errors.size)
        assertEquals(1, result.errors[0].lineNumber)
        assertTrue(result.errors[0].message.contains("Invalid header"))
    }

    @Test
    fun parseCsv_wrongColumnCount_recordsPerLineErrorAndKeepsValidRows() {
        val csv = """
            $validHeader
            Monday,09:00,11:00,WIA2007,Missing Columns
            Tuesday,10:00,12:00,WIA2001,Database Systems,FSKTM,false
        """.trimIndent()

        val result = TimetableCsvParser.parseCsv(csv)

        assertEquals(1, result.entries.size)
        assertEquals("WIA2001", result.entries[0].courseCode)
        assertEquals(1, result.errors.size)
        assertEquals(2, result.errors[0].lineNumber)
        assertTrue(result.errors[0].message.contains("Expected 7 columns"))
    }

    @Test
    fun parseCsv_quotedComma_parsesFieldIntact() {
        val csv = """
            $validHeader
            Monday,14:00,16:00,WIA2001,"Database Systems, Lecture",DK1_FSKTM,false
        """.trimIndent()

        val result = TimetableCsvParser.parseCsv(csv)

        assertTrue(result.errors.isEmpty())
        assertEquals(1, result.entries.size)
        assertEquals("Database Systems, Lecture", result.entries[0].title)
    }

    @Test
    fun parseCsv_endBeforeStart_recordsError() {
        val csv = """
            $validHeader
            Monday,14:00,12:00,WIA2007,Mobile App Dev,FSKTM,false
        """.trimIndent()

        val result = TimetableCsvParser.parseCsv(csv)

        assertTrue(result.entries.isEmpty())
        assertEquals(1, result.errors.size)
        assertEquals(2, result.errors[0].lineNumber)
        assertTrue(result.errors[0].message.contains("must be before"))
    }

    @Test
    fun parseCsv_duplicateRow_recordsErrorAndSkipsDuplicate() {
        val csv = """
            $validHeader
            Monday,09:00,11:00,WIA2007,Mobile App Dev,FSKTM,false
            monday,09:00,11:00,wia2007,Mobile App Dev,FSKTM,false
        """.trimIndent()

        val result = TimetableCsvParser.parseCsv(csv)

        assertEquals(1, result.entries.size)
        assertEquals(1, result.errors.size)
        assertEquals(3, result.errors[0].lineNumber)
        assertTrue(result.errors[0].message.contains("Duplicate"))
    }

    @Test
    fun validate_invalidDayAndTime_returnsErrors() {
        val invalid = ClassEntry(
            dayOfWeek = "Funday",
            startTime = "25:99",
            endTime = "10:00",
            courseCode = "",
            title = "Test",
            locationNodeId = "FSKTM",
            isOutdoor = false
        )

        val errors = TimetableValidator.validate(invalid)

        assertTrue(errors.any { it.contains("Invalid dayOfWeek") })
        assertTrue(errors.any { it.contains("Invalid startTime") })
        assertTrue(errors.any { it.contains("courseCode") })
    }

    @Test
    fun isValidUmEmail_acceptsUmDomainsAndRejectsOthers() {
        assertTrue(TimetableValidator.isValidUmEmail("student@siswa.um.edu.my"))
        assertTrue(TimetableValidator.isValidUmEmail("staff@um.edu.my"))
        assertFalse(TimetableValidator.isValidUmEmail("student@gmail.com"))
        assertFalse(TimetableValidator.isValidUmEmail("not-an-email"))
        assertFalse(TimetableValidator.isValidUmEmail("@siswa.um.edu.my"))
    }
}
