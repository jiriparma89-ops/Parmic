package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WeightHistoryTest {
    private val today = LocalDate.of(2027, 1, 4)

    @Test fun decimalCommaAndInvalidInput() {
        assertEquals(82.25, parseWeightKg(" 82,25 ")!!, 0.001)
        assertEquals(82.5, parseWeightKg("82.5")!!, 0.001)
        for (invalid in listOf("", "0", "-75", "80.001", "NaN", "1e2", "1000", "7,5.1")) {
            assertNull(parseWeightKg(invalid))
        }
    }

    @Test fun correctingOneDayRetainsOlderEntriesAndSortsByDate() {
        val yesterday = today.minusDays(1)
        val saved = mutableMapOf(yesterday.toString() to "75", today.toString() to "80",
            "bad" to "70", today.plusDays(1).toString() to "70", today.minusDays(2).toString() to "NaN")
        saved[today.toString()] = "76.5"
        val history = weightHistory(saved, today)
        assertEquals(listOf(today, yesterday), history.keys.toList())
        assertEquals(listOf(76.5, 75.0), history.values.toList())
    }

    @Test fun averagesOnlyRecordedDaysAcrossYearBoundary() {
        val data = mapOf(today to 72.0, today.minusDays(1) to 74.0, today.minusDays(6) to 73.0,
            today.minusDays(7) to 76.0, today.minusDays(9) to 74.0, today.minusDays(13) to 75.0,
            today.minusDays(14) to 90.0, today.plusDays(1) to 90.0)
        assertEquals(WeightTrend(75.0, 73.0), weightTrend(data, today))
        assertNull(weightTrend(data - today, today))
        assertNull(weightTrend(data - today.minusDays(7), today))
        assertNull(weightTrend(emptyMap(), today))
    }
}
