package cz.parma.fit

import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class CoachHistoryTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026, 12, 16)
    private val midnight = day.atStartOfDay(zone).toInstant()
    private val now = midnight.plusSeconds(12 * 3600L)
    private fun session(start: Long, end: Long) =
        WorkoutSession(midnight.plusSeconds(start * 60), midnight.plusSeconds(end * 60), 1, "watch")
    private fun night(end: Long) = SleepEntry(midnight.plusSeconds((end - 480) * 60),
        midnight.plusSeconds(end * 60), "watch", now, awake = Duration.ofMinutes(30))

    @Test fun repeatedImportsAndOverlappingSourcesUseOnlyUniqueTime() {
        val ride = session(-180, -60)
        val phone = session(-150, -30).copy(source="phone")
        val data = listOf(ride,phone,ride,phone,session(-140,-120))
        val history = coachHistory(now,zone,data,null)
        assertEquals(mapOf(day.minusDays(1) to 150L), history.minutes)
        assertEquals(history,coachHistory(now,zone,data.reversed(),null))
    }

    @Test fun midnightBoundaryDoesNotDuplicateTodaysActivity() {
        val previous = session(-60,0)
        val today = session(0,30)
        val data = listOf(previous,today,session(-5,800),session(40,40))
        assertEquals(mapOf(day.minusDays(1) to 60L),coachHistory(now,zone,data,null).minutes)
        assertEquals(listOf(today),coachSnapshot(now,zone,null,data,emptyList())!!.records
            .filter { it.completed }.map { it.session })
    }

    @Test fun overlapsAcrossWakeDatesCountOnce() {
        val sessions = listOf(session(-1500,-1450), session(-1470,-1410))
        assertEquals(90L,coachHistory(now,zone,sessions,null).minutes.values.sum())
    }

    @Test fun differentWindowForCompletedDaysAndNightsAndNoMissingZeroes() {
        val first = -7L * 1440
        val sessions = listOf(session(first - 60,first),session(first,first+30))
        val nights = listOf(night(first+480),night(first+1920),night(480),night(480),night(900))
        val history = coachHistory(now,zone,sessions,nights)
        assertEquals(mapOf(day.minusDays(7) to 30L),history.minutes)
        assertEquals(mapOf(day.minusDays(6) to 450L,day to 450L),history.sleep)
        assertEquals(CoachHistory(emptyMap(),emptyMap()),coachHistory(now,zone,null,null))
    }
}
