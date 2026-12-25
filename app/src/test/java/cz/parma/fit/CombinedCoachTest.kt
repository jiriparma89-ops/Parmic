package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class CombinedCoachTest {
    private val date = LocalDate.of(2026,12,25)
    private val data = CoachActivity(LocalTime.NOON,false,CoachSleep(480,"test"))
    private fun plan(shift: String="V", state: CoachRecovery=CoachRecovery(),
        log: Map<String,String> = emptyMap(), activity: CoachActivity?=data, previous:String="V") =
        coachForToday(date,LocalTime.NOON,ZoneId.of("Europe/Prague"),shift,previous,
            GoalKind.FITNESS,activity,false,state,null,emptyList(),emptyMap(),log::get).plan

    @Test fun freeDayAndDayShiftHaveOneTimedPlanWithDifferentLoads() {
        assertEquals(Mix(12,4,0),plan().mix)
        assertEquals(Mix(8,4,0),plan("R").mix)
        assertEquals(CoachMode.BIKE,plan("SD").mode)
        assertTrue("Velmi lehce" in plan("R").steps[1].description)
        assertTrue(plan("N").steps.isEmpty())
        assertTrue(plan(previous="N2").steps.isEmpty())
        assertTrue(plan(state=CoachRecovery(tired=true)).steps.isEmpty())
        assertTrue(plan(state=CoachRecovery(pain=true)).steps.isEmpty())
        assertEquals(480,plan(state=CoachRecovery(lowEnergy=true)).totalSeconds)
        assertEquals(480,plan(activity=null).totalSeconds)
        assertEquals(480,plan("R",CoachRecovery(bedtime=date.atTime(20,0))).totalSeconds)
    }

    private fun record(age: Long, mix: Mix, rating: Effort) = date.minusDays(age).let {
        mapOf("completed.$it" to "WALK:${mix.total}","mix.$it" to mix.encode(),"effort.$it" to rating.name)
    }

    @Test fun reachesGoalWithRepeatedSuccessAndRestDaysWithoutJumping() {
        var mix = plan().mix!!
        var log = emptyMap<String,String>()
        repeat(42) {
            log = log.mapKeys { (key,_) ->
                key.substringBefore('.')+"."+LocalDate.parse(key.substringAfter('.')).minusDays(5)
            }.filterKeys { LocalDate.parse(it.substringAfter('.')) >= date.minusDays(28) } +
                record(5,mix,Effort.RIGHT)
            val next = plan(log=log).mix!!
            assertTrue(next.total in mix.total..mix.total+2)
            assertNotEquals(mix.variant,next.variant)
            mix = next
        }
        assertEquals(40,mix.cardio)
        assertEquals(12,mix.strength)
        val ready = plan(log=log)
        val active = GuidedSession.start(ready,date,0,1)
        assertEquals(3120,ready.totalSeconds)
        assertEquals(ready,GuidedSession.decode(active.encode(),1)?.plan)
        assertTrue(ready.current(2400)!!.first.title.contains("kalistenice"))
        assertNull(ready.current(3120))
    }

    @Test fun feedbackAndNextNightCanOverrideApparentProgress() {
        val mix=Mix(20,6,0)
        val good=record(3,mix,Effort.EASY)+record(7,mix.copy(variant=1),Effort.RIGHT)
        assertEquals(28,plan(log=good).mix?.total)
        assertEquals(24,plan(log=good+("response.${date.minusDays(2)}" to "LOW")).mix?.total)
        val short = CoachHistory(emptyMap(),mapOf(date.minusDays(2) to 400L))
        assertEquals(24,plan(log=good,activity=data.copy(history=short)).mix?.total)
        assertEquals(480,plan(log=record(3,mix,Effort.HARD)).totalSeconds)
        assertNull(Mix.parse("40:200:0"))
        assertTrue(recentCompletions(date,(good+("completed.${date.minusDays(3)}" to "WALK:52"))::get).size==1)
    }
}
