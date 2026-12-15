package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class CoachHealthTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val now = Instant.parse("2026-12-15T00:00:00Z")
    private val walk = WorkoutSession(now.minusSeconds(360), now.minusSeconds(60),
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING, "watch")

    @Test fun missingPermissionPreservesKnownSleepAndDiffersFromNoSessions() {
        val sleep = CoachSleep(240, "watch")
        assertNull(coachSnapshot(now, zone, null, null, emptyList()))
        val partial = coachSnapshot(now, zone, sleep, null, emptyList())!!
        assertFalse(partial.activityKnown)
        assertEquals(sleep, partial.sleep)
        assertTrue(coachSnapshot(now, zone, null, emptyList(), emptyList())!!.activityKnown)
    }

    @Test fun onlyLatestSessionSameSourceInRangeSamplesAreUsed() {
        val first = WorkoutPulse(walk.start, 99)
        val samples = listOf("watch" to first, "phone" to first.copy(bpm = 120),
            "watch" to first.copy(time = walk.end), "watch" to first)
        val yesterday = walk.copy(start = now.minusSeconds(4000), end = now.minusSeconds(3600))
        val data = coachSnapshot(now, zone, null, listOf(yesterday, walk), samples)!!
        assertEquals(listOf(first), data.latestPulse)
        assertEquals(5L, data.singleCompletedMinutes)
        val overnight = yesterday.copy(end = now.minusSeconds(3500))
        assertNull(coachSnapshot(now, zone, null, listOf(overnight, walk), samples)!!.singleCompletedMinutes)
    }

    @Test fun repeatedImportKeepsEachSessionAndItsOwnPulseOnlyOnce() {
        val bike = WorkoutSession(now.minusSeconds(1500), walk.start,
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING, "watch")
        val early = WorkoutPulse(bike.start, 115)
        val later = WorkoutPulse(walk.start, 95)
        val samples = listOf("watch" to later, "watch" to early, "watch" to early,
            "phone" to early.copy(bpm = 145), "watch" to early.copy(bpm = 0))
        val data = coachSnapshot(now, zone, null, listOf(walk, bike, walk, bike), samples)!!
        assertEquals(listOf(CoachRecord(bike, listOf(early), true),
            CoachRecord(walk, listOf(later), true)), data.records)
        assertEquals(data, coachSnapshot(now, zone, null, listOf(bike, walk), samples.reversed()))
        assertEquals(listOf(later), data.latestPulse)
        assertNull(data.singleCompletedMinutes)
    }

    @Test fun partialSessionsStayVisibleButCannotCompleteToday() {
        val overnight = walk.copy(start = now.minusSeconds(4000))
        val ongoing = walk.copy(end = now.plusSeconds(60))
        val data = coachSnapshot(now, zone, null, listOf(overnight, ongoing), emptyList())!!
        assertEquals(2, data.records.size)
        assertTrue(data.records.none { it.completed })
        assertTrue(data.records.all { it.pulse.isEmpty() })
    }
}
