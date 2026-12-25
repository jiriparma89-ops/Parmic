package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class PulseZoneTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val start = Instant.parse("2026-12-25T10:00:00Z")
    private val day = start.atZone(zone).toLocalDate()
    private val ride = WorkoutSession(start,start.plusSeconds(600),Session.EXERCISE_TYPE_BIKING_STATIONARY,"watch")
    private val plan = WorkoutPlan(day, SPINNING, 10)

    @Test fun durationToleranceUsesRecordedSecondsAndConflictingOriginsRequireReview() {
        val edge = ride.copy(end=start.plusSeconds(720))
        assertEquals(edge,suggestWorkouts(listOf(plan),listOf(edge,edge),zone)[0])
        assertTrue(suggestWorkouts(listOf(plan),listOf(edge.copy(end=edge.end.plusNanos(1))),zone).isEmpty())
        assertTrue(suggestWorkouts(listOf(plan),listOf(ride.copy(source="")),zone).isEmpty())
        assertTrue(suggestWorkouts(listOf(plan),listOf(ride,ride.copy(source="phone")),zone).isEmpty())
        assertTrue(suggestWorkouts(listOf(plan.copy(minutes=0)),listOf(ride.copy(end=start.plusSeconds(60))),zone).isEmpty())
    }

    @Test fun duplicatePulseDoesNotCountTwiceAndConflictsDoNotProduceZoneEvidence() {
        fun pulse(offset: Long,bpm: Long) = WorkoutPulse(start.plusSeconds(offset),bpm)
        val data = listOf(pulse(0,89),pulse(60,90),pulse(60,90),pulse(120,110),pulse(130,111),
            pulse(140,90),pulse(140,120),pulse(145,0),pulse(600,150))
        assertEquals(PulseZone(1,2,1,90..110),ride.pulseZone(data,90..110))
        assertTrue("2/4 vzorků, nad ním 1, pod ním 1" in ride.pulseText(data,90..110))
        assertFalse("rozmezí" in ride.pulseText(data))
        assertNull(ride.pulseZone(data,120..90))
        assertNull(ride.pulseZone(listOf(pulse(140,90),pulse(140,120)),90..110))
    }

    @Test fun twoOvernightSourcesWithSameTodaysSliceRemainDistinctBeforeConfirmation() {
        val midnight = day.atStartOfDay(zone).toInstant()
        val a = ride.copy(start=midnight.minusSeconds(30),end=midnight.plusSeconds(600))
        val b = a.copy(start=midnight.minusSeconds(600))
        val snapshot = coachWeekSnapshot(start,zone,null,listOf(a,b,a),emptyList())
        val result = reconcileToday(GuidedPlan("Kolo",guidedSteps(CoachMode.BIKE,4,"lehce"),""),day,zone,
            CoachMode.BIKE,snapshot,CoachRecovery()) { null }
        assertEquals(2,result.options.map { it.key }.distinct().size)
        assertEquals(2,result.options.map { it.label }.distinct().size)
        assertEquals(0L,result.credit)
    }
}
