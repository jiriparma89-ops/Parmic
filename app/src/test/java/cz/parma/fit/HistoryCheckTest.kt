package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class HistoryCheckTest {
    private val date = "2026-12-15"
    private val row = """[{"day":"$date","name":"test"}]"""
    private val diary = mapOf("foods" to row, "workouts" to row, "shifts" to """{"$date":"SD"}""")
    private val weights = mapOf(date to "85.4")
    private val old = historyCheck(8, diary, weights, setOf("READ_SLEEP","READ_STEPS"))

    @Test fun comparisonReadsWithoutMutatingAndDoesNotExposeContent() {
        val records = diary.toMutableMap()
        val values = weights.toMutableMap()
        val after = historyCheck(9,records,values,old.permissions)
        assertEquals(old.copy(version=9),after)
        val report = after.report(old)
        assertTrue(report.contains("stejný počet"))
        assertFalse(report.contains("85.4"))
        assertFalse(report.contains("test"))
        assertEquals(diary,records)
        assertEquals(weights,values)
    }

    @Test fun missingBaselineIsNotAnEmptyHistory() {
        val empty = historyCheck(9,emptyMap<String,String>(),emptyMap<String,String>(),null)
        assertTrue(empty.readable)
        assertTrue(empty.report(null).contains("Chybí výchozí stav"))
        assertTrue(empty.report(empty).contains("prázdné"))
        assertTrue(empty.report(old).contains("zkontroluj úbytek"))
        assertFalse(empty.report(old).contains("READ_SLEEP"))
    }

    @Test fun partialCorruptionNeverGivesAllClear() {
        for (invalid in listOf("broken","[] garbage","[{}]","[null]","{}",42)) {
            val result = historyCheck(9,diary + ("foods" to invalid),weights,emptySet())
            assertFalse(result.readable)
            assertNull(result.meals)
            assertEquals(1,result.plans)
            assertTrue(result.report(old).contains("Jídla • nelze přečíst"))
        }
        assertFalse(historyCheck(9,diary,mapOf(date to "NaN"),null).readable)
        assertFalse(historyCheck(9,null,null,null).readable)
    }

    @Test fun shiftWritesRequireReadableCalendar() {
        assertNull(checkedShifts("[]"))
        assertNull(checkedShifts("""{"$date":"?"}"""))
        assertNull(checkedShifts("""{"2026-02-30":"D"}"""))
        assertEquals("SD",checkedShifts(diary["shifts"])?.getString(date))
        assertEquals(0,checkedShifts(null)?.length())
    }

    @Test fun permissionsUnknownAndRevokedAreDifferent() {
        val changed = old.copy(version=9,permissions=setOf("READ_STEPS")).report(old)
        assertTrue(changed.contains("READ_SLEEP"))
        assertFalse(changed.contains("READ_STEPS"))
        assertTrue(old.copy(permissions=null).report(old).contains("nelze načíst"))
    }

    @Test fun sameCountsDoNotHideReplacements() {
        val changed = diary.mapValues { it.value.replace("test","other").replace("SD","D") }
        val now = historyCheck(11, changed, mapOf(date to "85.5"), old.permissions)
        assertEquals(4, now.report(old).lines().count { "změna uložených dat" in it })
        assertEquals(4, now.report(now).lines().count { "shodný obsah" in it })
        assertFalse(now.report(old).contains("85.5"))
    }

    @Test fun countsFromOlderPreviewCannotConfirmContent() {
        val report = old.report(old.copy(fingerprints = emptyMap()))
        assertEquals(4, report.lines().count { "obsah nelze porovnat" in it })
        assertFalse("shodný obsah" in report)
    }
}
