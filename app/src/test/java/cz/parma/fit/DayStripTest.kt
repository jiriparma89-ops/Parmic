package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DayStripTest {
    private val first = LocalDate.of(2026,12,29)

    @Test fun graphIncludesBothEndsButNotToday() {
        for(n in listOf(7,28,90)) {
            assertEquals(first,tappedDay(first,n,351,0f))
            assertEquals(first.plusDays(n-1L),tappedDay(first,n,351,351f))
            assertNull(progressIndex(first,n,first.minusDays(1)))
            assertNull(progressIndex(first,n,first.plusDays(n.toLong())))
        }
    }

    @Test fun sameGraphDayEvenAcrossNewYearAndMissingSamples() {
        val date = tappedDay(first,7,700,390f)
        assertEquals(LocalDate.of(2027,1,1),date)
        assertEquals(3,progressIndex(first,7,date))
        assertEquals(24,progressIndex(first.minusDays(21),28,date))
        assertNull(tappedDay(first,7,0,20f))
        assertNull(tappedDay(first,7,40,Float.NaN))
    }
}
