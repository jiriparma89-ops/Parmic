package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class LifeLoadTest {
    private val day = LocalDate.of(2026,6,6)
    private val now = day.atTime(20,0).toInstant(ZoneOffset.UTC)
    private val base = CoachResult(mixedPlan("Teď",CoachMode.BIKE,Mix(40,12,0),true,""))
    @Test fun freeDayGardenAndRecoveryDoNotManufactureCredit() {
        assertEquals(base,lifePlan(base,Movement(),null,false,false,null))
        val garden = lifePlan(base,Movement(9000),null,true,false,null)
        assertTrue(garden.plan.steps.isEmpty())
        assertEquals(0L,garden.credit)
        val later = lifePlan(base,Movement(),null,false,true,null)
        assertEquals(480,later.plan.totalSeconds)
        assertEquals(0L,lifePlan(base,Movement(15000),null,false,false,null).credit)
    }
    @Test fun timeRunsOutBeforeSleepOrAfterShift() {
        assertEquals(10,availableMinutes(day,LocalTime.NOON,"SD",day.atTime(15,40),null))
        assertEquals(0,availableMinutes(day,LocalTime.NOON,"R",null,18*60))
        assertEquals(600,lifePlan(base,Movement(),null,false,false,11).plan.totalSeconds)
        assertTrue(lifePlan(base,Movement(),null,false,false,7).plan.steps.isEmpty())
    }
    @Test fun elevatedPulseNeedsRecentDistinctMinutes() {
        val samples = (0L..50L).map { WorkoutPulse(now.minusSeconds(it*60),if (it<9) 115 else 80) }
        assertTrue(sustainedRise(samples,now))
        assertFalse(sustainedRise(samples.drop(5),now))
        assertFalse(sustainedRise(samples.drop(10)+List(30){samples.first()},now))
        assertTrue(lifePlan(base,Movement(null,true),null,false,false,null).plan.steps.isEmpty())
    }
    @Test fun familyRideAndRunningOverlapCountOnceAndDoNotAlterTimer() {
        val row = WorkoutSession(now.minusSeconds(2400),now,Session.EXERCISE_TYPE_BIKING,GARMIN_ORIGIN)
        val run = row.copy(start=now.minusSeconds(600),type=Session.EXERCISE_TYPE_RUNNING)
        val imported = coachSnapshot(now,ZoneOffset.UTC,null,listOf(row,run,row),emptyList())
        val minutes = garminMovement(imported,day,ZoneOffset.UTC,now)
        assertEquals(40L,minutes)
        val started = GuidedSession.start(base.plan,day,0L,1,now.toEpochMilli())
        val result = reconcileToday(base.plan,day,ZoneOffset.UTC,CoachMode.BIKE,imported,CoachRecovery()) { null }
        assertTrue(lifePlan(result,Movement(),minutes,false,false,null).plan.steps.isEmpty())
        assertEquals(3120,started.plan.totalSeconds)
        assertNull(garminMovement(imported,day,ZoneOffset.UTC,now.minusSeconds(1)))
    }
}
