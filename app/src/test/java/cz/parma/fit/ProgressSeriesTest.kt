package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ProgressSeriesTest {
    private val day = LocalDate.of(2026,12,26)

    @Test fun noPartialDaysOrOverlappingWindows() {
        for (n in listOf(7,28,90)) {
            val series = ProgressSeries(day,n,(0L..2*n+1L).associate { day.minusDays(it) to it })
            assertEquals(n.toLong().toDouble(),series.values.first())
            assertEquals(1.0,series.values.last())
            assertEquals(n,series.previous.size)
            assertEquals(-n.toDouble(),series.change)
        }
    }

    @Test fun sparseMeasurementsNeverBecomeZeroOrATrend() {
        val series = ProgressSeries(day,7,mapOf(day.minusDays(2) to 8, day.minusDays(1) to Double.NaN))
        assertEquals(8.0,series.mean)
        assertNull(series.values.last())
        assertNull(series.change)
        assertNull(ProgressSeries(day,90,emptyMap()).mean)
    }

    @Test fun oldMealsAreIncludedOnlyInLongerReports() {
        val date = day.minusDays(180)
        val diary = mapOf("foods" to """[{"day":"$date","kcal":"113.3"},{"day":"$date","kcal":"100.3"}]""")
        assertTrue(dailyIntakes(day,diary).isEmpty())
        assertEquals(214,dailyIntakes(day,diary,180)[date])
    }
}
