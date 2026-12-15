package cz.parma.fit

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class StepSummaryTest {
    @Test fun missingSleepAndEnergyAreNotMeasuredZeros() {
        assertTrue(activeEnergyLabel(null).endsWith("bez údajů"))
        assertTrue(activeEnergyLabel(0).endsWith("0 kcal"))
        assertTrue(sleepLabel(null).endsWith("bez údajů"))
        assertTrue(sleepLabel(0).endsWith("0 h 0 min"))
        assertTrue(sleepLabel(425).endsWith("7 h 5 min"))
    }
    private val zone = ZoneId.of("Europe/Prague")
    private val midnight = Instant.parse("2026-12-13T23:00:00Z")

    @Test fun missingIsNotZero() {
        assertTrue(stepHeading(null).contains("bez údajů"))
        assertTrue(stepHeading(0).endsWith("0"))
        assertNull(hourlySteps(listOf(midnight to null), zone, 0))
        assertArrayEquals(IntArray(24), hourlySteps(listOf(midnight to 0L), zone, 0))
    }

    @Test fun neverInventGarminAndListEachProviderOnce() {
        assertFalse(stepOrigins(emptyList()).contains("Garmin"))
        assertEquals("Zdroje kroků: Garmin Connect, phone", stepOrigins(listOf(
            "phone", "com.garmin.android.apps.connectmobile", "phone")))
    }

    @Test fun localMidnightAndSparseMeasurements() {
        val hours = hourlySteps(listOf(midnight to 5L, midnight.plusSeconds(7200) to 8L), zone, 13)!!
        assertEquals(5, hours[0])
        assertEquals(8, hours[2])
        assertEquals("14. 12. 2026 00:00 +01:00", stepTime(midnight, zone))
    }

    @Test fun inconsistentOrOverlappingTotalsDoNotProduceMisleadingChart() {
        assertNull(hourlySteps(listOf(midnight to 500L, midnight to 500L), zone, 500))
        assertNull(hourlySteps(listOf(midnight to 499L), zone, 500))
    }

    @Test fun duplicateBucketWithMatchingTotalIsRejected() {
        // Two readings of the same interval must not be added as independent hours.
        assertNull(hourlySteps(listOf(midnight to 5L, midnight to 5L), zone, 10))
    }

    @Test fun clockChangesDoNotLoseOrDuplicateSteps() {
        val autumn = Instant.parse("2026-10-25T00:00:00Z")
        val spring = Instant.parse("2026-03-29T00:00:00Z")
        fun around(time: Instant) = hourlySteps(listOf(time to 7L, time.plusSeconds(3600) to 9L), zone, 16)!!
        assertEquals(16, around(autumn)[2])
        assertEquals(0, around(spring)[2])
        assertEquals(9, around(spring)[3])
    }

    @Test fun repeatedSyncRebuildsTheChartAndAcceptsCorrections() {
        val buckets = listOf(midnight to 350L, midnight.plusSeconds(3600) to 500L)
        val before = hourlySteps(buckets, zone, 850)!!
        repeat(3) { assertArrayEquals(before, hourlySteps(buckets, zone, 850)) }
        assertEquals(850, before.sum())
        assertEquals(800, hourlySteps(listOf(midnight to 800L), zone, 800)!!.sum())
    }

    @Test fun rejectOverlappingOrWrongDayBucketsEvenIfSumMatches() {
        assertNull(hourlySteps(listOf(midnight to null, midnight to 100L), zone, 100))
        assertNull(hourlySteps(listOf(midnight to 30L, midnight.plusSeconds(1200) to 70L), zone, 100))
        val requested = midnight.atZone(zone).toLocalDate()
        assertNull(hourlySteps(listOf(midnight.plusSeconds(86400) to 100L), zone, 100, requested))
    }
}
