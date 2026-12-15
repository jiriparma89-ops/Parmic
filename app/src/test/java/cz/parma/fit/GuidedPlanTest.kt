package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class GuidedPlanTest {
    private val now = LocalTime.NOON
    private val rested = CoachActivity(now, false, CoachSleep(455, "watch"))
    private fun plan(shift: String = "V", previous: String = "R", data: CoachActivity? = rested,
                     state: CoachRecovery = CoachRecovery()) =
        dailyAdvice(now, shift, previous, GoalKind.FITNESS, data, false, false, state)

    @Test fun freeDayHasCompleteTimedWalkFromFirstTap() {
        val today = plan()
        assertTrue(today.title.contains("Pás"))
        assertEquals(listOf(180,360,180), today.steps.map { it.seconds })
        assertTrue(today.current(0)!!.first.title.contains("Zahřátí"))
        assertEquals(1, today.current(179)!!.second)
        assertTrue(today.current(180)!!.first.title.contains("Hlavní"))
        assertTrue(today.current(540)!!.first.title.contains("Zklidnění"))
        assertNull(today.current(720))
    }

    @Test fun restHasNoStartableStepsEvenWithManualOverride() {
        val bike = CoachRecovery(mode = CoachMode.BIKE)
        assertTrue(plan(previous="N", data=null, state=bike).steps.isEmpty())
        assertTrue(plan(previous="N2").note.contains("Po noční"))
        assertTrue(plan(state=bike.copy(pain=true)).steps.isEmpty())
        assertTrue(plan(state=bike.copy(tired=true)).steps.isEmpty())
        assertTrue(plan(data=rested.copy(hasActivity=true)).steps.isEmpty())
    }

    @Test fun noGarminNoInventedSleepOrPulse() {
        val light = plan(data=null)
        assertEquals(480, light.totalSeconds)
        assertTrue(light.steps[1].description.contains("velmi lehce"))
        assertFalse(light.note.contains("tep/min"))
        assertTrue(light.note.contains("není ověřený"))
        assertEquals(480, plan(data=rested.copy(activityKnown=false)).totalSeconds)
        assertTrue(plan(data=rested.copy(activityKnown=false, sleep=CoachSleep(290,"watch"))).steps.isEmpty())
    }

    @Test fun strengthHasTimedSetsAndPausesAndShortShiftUsesBike() {
        val strength = plan("R")
        assertEquals(480, strength.totalSeconds)
        assertEquals(2, strength.steps.count { "6×" in it.description })
        assertEquals(2, strength.steps.count { it.title == "Pauza" && it.seconds == 30 })
        assertEquals("Pauza", strength.current(210)!!.first.title)
        val bike = plan("SD")
        assertTrue(bike.title.contains("Kolo"))
        assertTrue(bike.steps[1].description.contains("odporem"))
    }

    @Test fun syncAfterStartCannotRewriteRide() {
        val ride = plan("SD")
        val session = GuidedSession.start(ride, LocalDate.of(2026,12,16), 0)
        val afterSync = plan("SD",data=rested.copy(hasActivity=true))
        assertTrue(afterSync.steps.isEmpty())
        val restored = requireNotNull(GuidedSession.decode(session.encode()))
        assertEquals(ride, restored.plan)
        assertEquals(ride.steps[1], restored.plan.current(restored.elapsed(200000))!!.first)
    }
}
