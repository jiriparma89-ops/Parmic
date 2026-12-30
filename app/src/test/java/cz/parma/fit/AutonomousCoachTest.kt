package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class AutonomousCoachTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026,12,25)
    private val now = day.atTime(12,0).atZone(zone).toInstant()
    private fun night(age: Long, hours: Long = 8, wake: Int = 7, awake: Long = 0): SleepEntry {
        val end = day.minusDays(age).atTime(wake,0).atZone(zone).toInstant()
        val stages = mutableMapOf("Lehký" to Duration.ofMinutes(hours*60-awake))
        if (awake > 0) stages["Bdění"] = Duration.ofMinutes(awake)
        return SleepEntry(end.minusSeconds(hours*3600),end,"watch",end,stages,Duration.ofMinutes(awake))
    }
    private fun sync(last: SleepEntry = night(0), activity: List<WorkoutSession> = emptyList()) =
        coachWeekSnapshot(now,zone,listOf(last,night(1),night(2),night(3)),activity,emptyList())
    private fun plan(data: CoachActivity? = sync(), shift: String = "V", previous: String = "V",
        state: CoachRecovery = CoachRecovery(), goal: GoalKind = GoalKind.FITNESS,
        targets: List<Pair<WorkoutPlan, IntRange>> = emptyList(), log: Map<String,String> = emptyMap()) =
        coachForToday(day,LocalTime.NOON,zone,shift,previous,goal,data,false,state,null,targets,
            mapOf(day.minusDays(1) to previous),log::get)

    @Test fun sleepContinuityAndLocalRhythmChangeOnePlan() {
        val ready = plan()
        assertTrue("dobrá" in ready.readiness && "Parmicu" in ready.readiness)
        assertEquals(listOf(180,360,180),ready.plan.steps.take(3).map { it.seconds })
        assertEquals(600,plan(sync(night(0,wake=10))).plan.totalSeconds)
        assertEquals(600,plan(sync(night(0,awake=60))).plan.totalSeconds)
        assertEquals(0,plan(sync(night(0,awake=60,wake=10))).plan.totalSeconds)
        assertEquals(720,plan(sync(night(0,hours=5))).plan.totalSeconds)
    }

    @Test fun fatigueEnergyPainSleepAndNightsOverridePreference() {
        val bike = CoachRecovery(mode=CoachMode.BIKE)
        assertEquals(600,plan(state=bike.copy(lowEnergy=true)).plan.totalSeconds)
        assertEquals(0,plan(state=bike.copy(tired=true)).plan.totalSeconds)
        assertEquals(0,plan(state=bike.copy(pain=true)).plan.totalSeconds)
        assertEquals(0,plan(state=bike.copy(bedtime=day.atTime(12,20))).plan.totalSeconds)
        assertEquals(0,plan(shift="N").plan.totalSeconds)
        assertEquals(0,plan(previous="N2").plan.totalSeconds)
        val missing = plan(data=null)
        assertEquals(600,missing.plan.totalSeconds)
        assertTrue("neúplná" in missing.readiness)
        assertFalse("tep/min" in missing.plan.note)
    }

    @Test fun newLoadReplacesOnlyTheProposalAndRepeatedImportIsIdempotent() {
        val initial = plan().plan
        val saved = GuidedSession.start(initial,day,1000,3).encode()
        val end = now.minusSeconds(86400)
        val ride = WorkoutSession(end.minusSeconds(5400),end,1,"watch")
        val revised = plan(sync(activity=listOf(ride)))
        assertEquals(600,revised.plan.totalSeconds)
        assertEquals(revised,plan(sync(activity=listOf(ride,ride))))
        assertEquals(0,plan(sync(activity=listOf(ride)),state=CoachRecovery(lowEnergy=true)).plan.totalSeconds)
        assertEquals(initial,GuidedSession.decode(saved,3)!!.plan)
    }

    @Test fun goalAndRecentComfortableWalksChangeSportWithoutCrossingPulseTargets() {
        val strength = plan(goal=GoalKind.GAIN).plan
        assertEquals(Mix(10,4,0),strength.mix)
        assertTrue(strength.steps.any { "4×" in it.description })
        assertTrue(strength.steps.any { "Pauza" in it.title })
        val log = (1L..2L).flatMap {
            listOf("completed.${day.minusDays(it)}" to "WALK:10","effort.${day.minusDays(it)}" to "RIGHT")
        }.toMap()
        val bike = plan(log=log,state=CoachRecovery(target=80..100),
            targets=listOf(WorkoutPlan(day,SPINNING,12) to 105..125)).plan
        assertEquals(CoachMode.BIKE,bike.mode)
        assertTrue("105–125" in bike.note)
        assertFalse("80–100" in bike.note)
        assertEquals(CoachMode.WALK,plan().plan.mode)
        assertNull(personalRange(day,CoachMode.BIKE,CoachRecovery(),listOf(
            WorkoutPlan(day,SPINNING,12) to 100..120, WorkoutPlan(day,SPINNING,10) to 90..110)))
    }
}
