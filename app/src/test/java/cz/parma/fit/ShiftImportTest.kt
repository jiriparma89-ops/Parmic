package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class ShiftImportTest {
    @Test fun unclearFallbackLinesNeverBecomeShiftsOrFreeDays() {
        val result = parseShiftRows("1.12. D?\n2.12. R/N\n3.12.2026,\n4.12. S D\n5.12. SD?", 2026)
        assertTrue(result.confirmedCodes.isEmpty())
        assertTrue(result.emptyLookingCells.isEmpty())
        assertEquals((1..5).map { "2026-12-0$it" }.toSet(), result.uncertainCells)
    }

    @Test fun dateOnlyRowsRequireReviewAndNeverOverwriteReadableDuplicates() {
        val result = parseShiftRows("1.12.\n2026-12-02\n3.12.2026\n4.12. R\n4.12.\n5.12.\n5.12. SD\n6.12. D\n7.12. SD", 2026)
        assertEquals((1..5).map { "2026-12-0$it" }.toSet(), result.uncertainCells)
        assertTrue(result.emptyLookingCells.isEmpty())
        assertEquals(mapOf("2026-12-06" to "D", "2026-12-07" to "SD"), result.confirmedCodes)
    }

    @Test fun gluedOcrMarksKeepDateUncertainEvenAlongsideReadableRows() {
        val result = parseShiftRows(
            "2026-12-01D\n1.12. R\n2.12.2026SD\n2.12. N\n3.12. 2025V\n3.12.2025 R\n4.12. D\n5.12. SD\n6.12. V", 2026)
        assertEquals(setOf("2026-12-01", "2026-12-02", "2025-12-03"), result.uncertainCells)
        assertEquals(mapOf("2026-12-04" to "D", "2026-12-05" to "SD", "2026-12-06" to "V"),
            result.confirmedCodes)
        assertTrue(result.emptyLookingCells.isEmpty())
        assertEquals(setOf("2026-12-01"), protectedShiftChanges(
            mapOf("2026-12-01" to "N"), mapOf("2026-12-01" to "D"),
            result.uncertainCells, result.emptyLookingCells))
    }

    @Test fun duplicatesNeverWinEvenIfLastCodeIsReadable() {
        val result = parseShiftRows("1.12. N\n2026-12-01 D\n1.12. R\n2.12. ?\n2.12. R", 2026)
        assertEquals(setOf("2026-12-01", "2026-12-02"), result.uncertainCells)
        assertTrue(result.confirmedCodes.isEmpty())
    }

    @Test fun explicitCodesSurviveFallbackAndExistingChangesRequireReview() {
        val result = parseShiftRows("1. 12. 2026 d\n2026-12-02,SD\n3.12.;volno\n4.12. nocní", 2026)
        assertEquals(mapOf("2026-12-01" to "D", "2026-12-02" to "SD",
            "2026-12-03" to "V", "2026-12-04" to "N"), result.confirmedCodes)
        val saved = mapOf("2026-12-01" to "N", "2026-12-02" to "SD", "2026-12-05" to "R")
        assertEquals(mapOf("2026-12-01" to "D"), changedShifts(saved, result.confirmedCodes))
    }
}
