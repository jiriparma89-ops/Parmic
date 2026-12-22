package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ShiftOcrTableTest {
    private val fallback=LocalDate.of(2026,12,1)
    private fun token(day:Int,word:String,y:Float=25f)=ShiftOcrToken(word,day*30f,y,10f)
    private fun table(days:IntRange=1..31)=days.map { token(it,it.toString(),5f) } + listOf(
        token(2,"R2"), token(3,"N2"), token(4,"SD"), token(5,"D"),
        token(7,"?"), token(8,"V"), token(9,"D",40f)
    )

    @Test fun vacationFromTheMainRowIsDistinctFromAnUnrecognizedOrEmptyCell() {
        val result=parseShiftOcrTable(table(),"PROSINEC 2026",fallback)!!
        assertEquals(mapOf("2026-12-02" to "R","2026-12-03" to "N",
            "2026-12-04" to "SD","2026-12-05" to "D","2026-12-08" to "V"),result.confirmedCodes)
        assertTrue("2026-12-06" in result.emptyLookingCells)
        assertFalse("2026-12-07" in result.emptyLookingCells)
        assertFalse("2026-12-09" in result.confirmedCodes) // D on the lower row
    }

    @Test fun proposedFreeDaysNeverReplaceExistingOrEditedDates() {
        val result=parseShiftOcrTable(table(),"PROSINEC 2026",fallback)!!
        val additions=optionalFreeDates(result.emptyLookingCells,
            setOf("2026-12-07","2026-12-09"),setOf("2026-12-10"))
        assertTrue("2026-12-06" in additions)
        assertFalse("2026-12-07" in additions)
        assertFalse("2026-12-09" in additions)
        assertFalse("2026-12-10" in additions)
    }

    @Test fun juneAndJulyMatchWholeWordsEvenWithoutAccents() {
        for((label,expected) in listOf("ČERVENEC" to "07","CERVENEC" to "07","ČERVEN" to "06")) {
            val result=parseShiftOcrTable(table(),"Rozpis: $label 2027",fallback)!!
            assertEquals("D",result.confirmedCodes["2027-$expected-05"])
            assertTrue(result.confirmedCodes.keys.all { it.startsWith("2027-$expected-") })
        }
        assertNull(parseShiftOcrTable(table(),"ČERVEN / ČERVENEC 2027",fallback))
    }

    @Test fun missingColumnsAndConflictingCodesAreNotOffDayCandidates() {
        val marks=table(1..30)+token(5,"N2")
        val result=parseShiftOcrTable(marks,"ČERVENEC 2027",fallback)!!
        assertFalse("2027-07-31" in result.emptyLookingCells)
        assertFalse("2027-07-05" in result.confirmedCodes)
        assertFalse("2027-07-05" in result.emptyLookingCells)
    }

    @Test fun vacationOnlyRowAboveWorkingCodesDoesNotSelectTheLowerRow() {
        assertNull(parseShiftOcrTable(table()+token(5,"D",14f),"PROSINEC 2026",fallback))
    }

    @Test fun splitShortShiftIsNotVacationOrAnAmbiguousDay() {
        val marks=table().filterNot { it.word=="SD" } +
            listOf(token(4,"S").copy(x=115f),token(4,"D").copy(x=125f))
        val result=parseShiftOcrTable(marks,"Prosinec 2026",fallback)!!
        assertEquals("SD",result.confirmedCodes["2026-12-04"])
        assertEquals("D",result.confirmedCodes["2026-12-05"])
        assertEquals(setOf("2026-12-07"),result.uncertainCells)
    }

    @Test fun fragmentsInAdjacentColumnsCannotCreateAShortShift() {
        val marks=table()+token(10,"S").copy(x=310f)+token(11,"D").copy(x=320f)
        val result=parseShiftOcrTable(marks,"Prosinec 2026",fallback)!!
        assertEquals("D",result.confirmedCodes["2026-12-11"])
        assertTrue("2026-12-10" in result.uncertainCells)
        assertFalse("2026-12-10" in result.emptyLookingCells)
    }

    @Test fun conflictingOrUnreadableMarksRequireManualReview() {
        val result=parseShiftOcrTable(table()+token(5,"N2")+token(2,"?"),"Prosinec 2026",fallback)!!
        assertEquals(setOf("2026-12-02","2026-12-05","2026-12-07"),result.uncertainCells)
        assertTrue(result.uncertainCells.intersect(result.emptyLookingCells).isEmpty())
        assertTrue(result.uncertainCells.intersect(result.confirmedCodes.keys).isEmpty())
    }
    @Test fun repeatedIdenticalCellMarksRequireManualReview() {
        val result=parseShiftOcrTable(table()+token(5,"D").copy(y=27f),"Prosinec 2026",fallback)!!
        assertTrue("2026-12-05" in result.uncertainCells)
        assertFalse("2026-12-05" in result.confirmedCodes)
        assertFalse("2026-12-05" in result.emptyLookingCells)
        assertEquals("SD",result.confirmedCodes["2026-12-04"])
    }

    @Test fun duplicateOrReversedHeaderDaysRequireManualReview() {
        val duplicate=table()+token(12,"12",5f).copy(x=365f)
        assertNull(parseShiftOcrTable(duplicate,"Prosinec 2026",fallback))
        val reversed=table().map {
            if(it.y==5f && it.word=="12") it.copy(word="13")
            else if(it.y==5f && it.word=="13") it.copy(word="12")
            else it
        }
        assertNull(parseShiftOcrTable(reversed,"Prosinec 2026",fallback))
    }

    @Test fun missingHeaderDayDoesNotPreventReviewOfOtherDates() {
        val marks=table().filterNot { it.y==5f && it.word=="6" }
        val result=parseShiftOcrTable(marks,"Prosinec 2026",fallback)!!
        assertEquals("SD",result.confirmedCodes["2026-12-04"])
        assertFalse("2026-12-06" in result.emptyLookingCells)
        assertTrue("2026-12-06" in result.uncertainCells)
        assertFalse("2026-12-06" in result.confirmedCodes)
    }

    @Test fun croppedHeaderDoesNotInventDatesOutsideVisibleRange() {
        val result=parseShiftOcrTable(table(2..28),"Prosinec 2026",fallback)!!
        for(day in listOf("2026-12-01","2026-12-29","2026-12-30","2026-12-31")) {
            assertFalse(day in result.uncertainCells)
            assertFalse(day in result.emptyLookingCells)
            assertFalse(day in result.confirmedCodes)
        }
    }
}
