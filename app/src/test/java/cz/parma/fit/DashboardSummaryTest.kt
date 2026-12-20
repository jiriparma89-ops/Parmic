package cz.parma.fit

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class DashboardSummaryTest {
    @Test fun weekAcrossYearsDoesNotChangeDaySelection() {
        val date = LocalDate.parse("2026-01-01")
        assertEquals(LocalDate.parse("2025-12-29"), dashboardStart(date, 1))
        assertEquals(LocalDate.parse("2026-01-05"), dashboardEnd(date, 1))
        assertEquals(date, dashboardStart(date, 0))
        assertEquals(date.plusDays(1), dashboardEnd(date, 0))
    }

    @Test fun leapMonthIncludesLastDay() {
        val date = LocalDate.parse("2024-02-29")
        assertEquals(date.withDayOfMonth(1), dashboardStart(date, 2))
        assertEquals(LocalDate.parse("2024-03-01"), dashboardEnd(date, 2))
    }

    @Test fun pendingMissingAndEmptyAreDistinct() {
        val now = LocalTime.NOON
        assertTrue(activityLine(now, null, false, null, true).contains("načítám"))
        assertTrue(activityLine(now, now, false, "Kolo", false).contains("nedostupné"))
        assertTrue(activityLine(now, now, true, null, false).contains("bez záznamu"))
    }

    @Test fun ageAndClockChangeAreVisible() {
        val now = LocalTime.NOON
        fun line(minutes: Long) = activityLine(now, now.minusMinutes(minutes), true, "Kolo", false)
        assertTrue(line(59).contains("načteno"))
        assertTrue(line(60).contains("starší"))
        assertTrue(line(-1).contains("nedostupné"))
    }
}
