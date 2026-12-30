package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class GarminBaselineTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026,12,25)
    private val now = day.atTime(12,0).atZone(zone).toInstant()
    private fun ride(age: Long, minutes: Long = 40): WorkoutSession {
        val start = day.minusDays(age).atTime(10,0).atZone(zone).toInstant()
        return WorkoutSession(start,start.plusSeconds(60 * minutes),Session.EXERCISE_TYPE_BIKING,GARMIN_ORIGIN)
    }
    private fun sleep(age: Long): SleepEntry {
        val end = day.minusDays(age).atTime(8,0).atZone(zone).toInstant()
        return SleepEntry(end.minusSeconds(28800),end,GARMIN_ORIGIN,end)
    }
    private val rides = listOf(ride(5),ride(10))
    private val nights = listOf(sleep(0),sleep(4),sleep(9))
    private fun result(rows: List<WorkoutSession> = rides, shifts: String = "V",
        sleepRows: List<SleepEntry> = nights, state: CoachRecovery = CoachRecovery(),
        log: Map<String,String> = emptyMap()) = coachForToday(day,LocalTime.NOON,zone,shifts,"V",
        GoalKind.LOSE,coachWeekSnapshot(now,zone,sleepRows,rows,emptyList()),false,state,null,
        emptyList(),emptyMap(),log::get)

    @Test fun shorterRepeatedDurationSeedsOnlyCardioOnce() {
        val plan = result()
        assertEquals(plan,result(rides + rides))
        assertEquals(0L,plan.credit)
        assertEquals(CoachMode.BIKE,plan.plan.mode)
        assertEquals(Mix(24,4,0),plan.plan.mix)
        assertTrue(plan.plan.easy)
        assertTrue("Garmin" in plan.explanation.orEmpty())
        assertEquals(Mix(20,4,0),result(shifts="SD").plan.mix)
        assertEquals(Mix(16,4,0),result(listOf(ride(5,24),ride(10))).plan.mix)
        assertEquals(CoachMode.WALK,result(rides.map { it.copy(type=Session.EXERCISE_TYPE_WALKING) }).plan.mode)
    }

    @Test fun todayImportPreservesTheHistoricalProposalAndCreditsOnlyOnce() {
        val today = ride(0,24).copy(type=Session.EXERCISE_TYPE_BIKING_STATIONARY)
        val actual = result(rides + today)
        assertEquals(24L, actual.credit)
        assertEquals(actual,result(rides + today + today))
        assertTrue(actual.plan.steps.isEmpty())
    }

    @Test fun missingOrAmbiguousObservationsNeverBoostThePlan() {
        val original = result(emptyList()).plan.mix
        assertEquals(original,result(listOf(ride(5),ride(5))).plan.mix)
        assertEquals(original,result(rides + ride(5,41)).plan.mix)
        assertEquals(original,result(rides.map { it.copy(source="other") }).plan.mix)
        assertEquals(original,result(sleepRows=nights.take(2)).plan.mix)
        assertEquals(original,result(log=mapOf("response.${day.minusDays(4)}.knee" to "PAIN")).plan.mix)
        assertEquals(original,result(log=mapOf("response.${day.minusDays(4)}.energy" to "LOW")).plan.mix)
    }

    @Test fun painShiftAndActualLocalProgressRemainAuthoritative() {
        assertTrue(result(state=CoachRecovery(pain=true)).plan.steps.isEmpty())
        assertTrue(result(shifts="N").plan.steps.isEmpty())
        assertEquals(600,result(state=CoachRecovery(lowEnergy=true)).plan.totalSeconds)
        assertEquals(600,result(sleepRows=emptyList()).plan.totalSeconds)
        val old = day.minusDays(5)
        val confirmed = mapOf("completed.$old" to "BIKE:28","mix.$old" to "24:4:0")
        assertEquals(Mix(24,4,1),result(log=confirmed).plan.mix)
    }

    @Test fun delayedHighPulseExplainsNextPlanWithoutCountingTwice() {
        val ride = ride(1)
        val stamp = ride.start.toEpochMilli()
        val plan = mixedPlan("Teď",CoachMode.BIKE,Mix(40,12,0),false,"").copy(target=90..115)
        val timer = GuidedSession.start(plan,day.minusDays(1),0,1,stamp)
        val log = mapOf("session.$stamp" to timer.encode(),"ended.$stamp" to stamp+3120000)
        val pulses = listOf(0L,70L).map { GARMIN_ORIGIN to WorkoutPulse(ride.start.plusSeconds(it),125) }
        fun report(records:List<WorkoutSession>) =
            postTraining(coachWeekSnapshot(now,zone,nights,records,pulses),log,day,zone)
        assertNull(report(emptyList()).latest)
        val imported = report(listOf(ride))
        assertTrue(imported.reduce)
        assertTrue("vyššímu tepu" in imported.latest.orEmpty())
        assertEquals(imported,report(listOf(ride,ride)))
    }

    @Test fun pastShortTemplateDoesNotEraseWalkingEndurance(){
        val old=day.minusDays(12)
        val walks=rides.map { it.copy(type=Session.EXERCISE_TYPE_WALKING) }
        val profile=CoreProfile(91.0,83.0,day.plusDays(200),40,180,true,1,0,emptySet())
        val log=mapOf("completed.$old" to "WALK:12","mix.$old" to "8:4:0")
        fun coach(rows:List<WorkoutSession>)=coachForToday(day,LocalTime.NOON,zone,"V","V",GoalKind.LOSE,
            coachWeekSnapshot(now,zone,nights,rows,emptyList()),false,CoachRecovery(),null,
            emptyList(),emptyMap(),profile,log::get)
        val p=coach(walks).plan
        assertEquals(p,coach(walks+walks).plan)
        assertEquals(CoachMode.WALK,p.mode)
        assertTrue(p.easy)
        assertEquals(24,p.mix?.cardio)
        assertEquals(4,p.mix?.strength)
        assertTrue(p.steps.none { it.cardio==CardioPhase.TEMPO })
    }
}
