package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Sport
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class GarminEffortTest {
    private val date=LocalDate.of(2028,4,8)
    private val zone=ZoneOffset.UTC
    private val start=date.minusDays(1).atTime(12,0).toInstant(zone)
    private val walk=WorkoutSession(start,start.plusSeconds(1200),Sport.EXERCISE_TYPE_WALKING,GARMIN_ORIGIN)
    private fun slice(value:Double)=ActivitySlice(GARMIN_ORIGIN,walk.start,walk.end,value)
    private fun evidence(meters:Double,climb:Double):CoachActivity {
        val now=date.atTime(12,0).toInstant(zone)
        val rows=listOf(walk,walk)
        val metrics=matchActivityMetrics(rows,listOf(slice(meters)),emptyList(),now,
            listOf(slice(climb),slice(climb),slice(700.0).copy(source="other")))
        return coachWeekSnapshot(now,zone,null,rows,emptyList())!!.copy(
            activityMetrics=metrics,sleep=CoachSleep(480,"model"))
    }

    @Test fun steepRouteChangesOnlyUnstartedPlanAndPreservesDurationAtKnownCapacity() {
        val profile=CoreProfile(92.0,83.0,date.plusDays(200),43,175,true,1,60,emptySet())
        val history=listOf(7L,12L).flatMap {
            val day=date.minusDays(it)
            listOf("completed.$day" to "BIKE:60","mix.$day" to "40:20:1","effort.$day" to "RIGHT")
        }.toMap()
        fun propose(data:CoachActivity,pain:Boolean=false)=coachForToday(date,LocalTime.NOON,zone,
            "V","V",profile.kind,data,false,CoachRecovery(pain=pain),null,emptyList(),
            profile=profile,decision=history::get)
        val regular=propose(evidence(1400.0,0.0))
        val running=GuidedSession.start(regular.plan,date,0)
        val steep=evidence(1400.0,145.0)
        assertEquals(20L,steep.history!!.minutes[date.minusDays(1)])
        assertEquals(145.0,steep.activityMetrics.getValue(walk).ascent!!.total,0.0)
        val lighter=propose(steep)
        assertFalse(regular.plan.easy)
        assertTrue(lighter.plan.easy)
        assertEquals(3600,lighter.plan.totalSeconds)
        assertTrue(lighter.plan.steps.none { it.cardio==CardioPhase.TEMPO })
        assertTrue("145 m" in lighter.explanation.orEmpty())
        assertEquals(regular.plan,running.plan)
        assertTrue(propose(steep,true).plan.steps.isEmpty())
        val brisk=walk.copy(end=start.plusSeconds(1800))
        val meters=ActivityMetrics(ActivityValue(3100.0,false),null)
        assertTrue("km/h" in garminEffort(brisk,meters,emptyList(),null)!!.reason.orEmpty())
    }

    @Test fun sparseMixedOrMissingEvidenceCannotBecomeSustainedIntensity(){
        val pulses=listOf(0L,60L,120L).map { WorkoutPulse(start.plusSeconds(it),138) }
        val incomplete=ActivityMetrics(ActivityValue(4500.0,true),null,ActivityValue(160.0,true))
        fun load(p:List<WorkoutPulse>,band:IntRange?=105..125)=garminEffort(walk,incomplete,p,band)!!
        assertNull(load(emptyList()).reason)
        assertNull(load(pulses+pulses,null).reason)
        assertNull(load(listOf(pulses.first(),pulses.last())).reason)
        assertNull(load(pulses+pulses[1].copy(bpm=112)).reason)
        assertTrue("125" in load(pulses+pulses).reason.orEmpty())
        assertNull(garminEffort(walk.copy(source="other"),null,pulses,105..125))
        assertNull(evidence(1400.0,145.0).previousEffort(date.plusDays(1),zone,CoachRecovery()))
    }
}
