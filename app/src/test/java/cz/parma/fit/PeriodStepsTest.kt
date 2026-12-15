package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PeriodStepsTest {
    private val first = LocalDate.of(2026, 3, 23)
    private val last = first.plusDays(6)

    @Test fun missingDaysDoNotReduceAverageButRealZeroDoes() {
        val period = dailyStepSeries(first,last,300,listOf(last to 300L,first to 0L))!!
        assertEquals(7,period.days.size)
        assertEquals(0L,period.days[first])
        assertNull(period.days[first.plusDays(1)])
        assertTrue(period.summary.contains("150 kroků"))
        assertTrue(period.summary.contains("29. 3."))
    }

    @Test fun mismatchesAndDuplicateBucketsAreRejected() {
        assertNull(dailyStepSeries(first,last,50,listOf(first to 30L)))
        assertNull(dailyStepSeries(first,last,50,listOf(first to 30L,first to 20L)))
        assertNull(dailyStepSeries(first,last,0,emptyList()))
        assertNull(dailyStepSeries(first,last,0,listOf(last.plusDays(1) to 0L)))
    }

    @Test fun leapMonthAndSingleRecordedDay() {
        val feb = LocalDate.of(2028,2,1)
        val period = dailyStepSeries(feb,feb.plusDays(28),0,listOf(feb to 0L))!!
        assertEquals(29,period.days.size)
        assertTrue(period.summary.contains("1/29"))
        assertFalse(period.summary.contains("Maximum"))
        assertEquals(1,dailyStepSeries(first,first,1,listOf(first to 1L))!!.days.size)
    }
}
