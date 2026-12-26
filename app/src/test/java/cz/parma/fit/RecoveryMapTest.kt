package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class RecoveryMapTest {
    private val day = LocalDate.of(2026,12,25)
    private val prior = day.minusDays(1)
    private val full = mixedPlan("Teď",CoachMode.WALK,Mix(40,12,0),false,"")
    private val routine = adaptRoutine(full,prior) { null }

    @Test fun delayedSleepAddsUpperBoundAndSymptomsStayIndependent() {
        val diary = mapOf("response.$day" to "TIRED","response.$day.knee" to "PAIN",
            "response.$day.energy" to "LOW")
        val guided = mapOf("completed.$prior" to "WALK:12","focus.$prior" to "0",
            "moves.$prior" to moves.first().id, "completed.${day.minusDays(28)}" to "WALK:12")
        val missing = recoveryMap(day,null,diary,guided)
        assertTrue("chybí měření" in missing && "0 h 0 min" !in missing)
        assertTrue("málo energie, únava, bolest kolene" in missing)
        assertTrue(moves.first().name in missing)
        val later = recoveryMap(day,CoachHistory(mapOf(prior to 12L),mapOf(day to 385L)),diary,guided)
        assertTrue("nejvýše 6 h 25 min" in later)
        assertTrue("28 dní • aktivní dny 1 • 0 h 12 min" in later)
    }

    @Test fun snapshotsDisplaceLegacyTotalAndDoNotDuplicateNextDayResponse() {
        fun snapshot(id: Long) = GuidedSession.start(routine, prior, 0, startedAt=id).encode()
        val guided = mapOf("session.1" to snapshot(1), "session.2" to snapshot(2),
            "session.3" to snapshot(1), "session.4" to "bad", "completed.$prior" to "WALK:12")
        val before = guided.toMap()
        val result = recoveryMap(day, null, mapOf("response.$day.knee" to "PAIN"),guided)
        assertTrue("počet tréninků 2 • společná reakce • 104 min" in result)
        assertTrue("1 h 44 min" in result)
        assertEquals(1, Regex("bolest kolene").findAll(result).count())
        assertEquals(before,guided)
    }

    @Test fun kneeReportAvoidsImplicatedExercisesEvenAfterAnotherTrainingDay() {
        val old = day.minusDays(4)
        val ids = routine.steps.mapNotNull { it.moveId }.toSet()
        val settings = mapOf("focus.$old" to "0","moves.$old" to ids.joinToString(","),
            "response.${old.plusDays(1)}.knee" to "PAIN","focus.$prior" to "3",
            "tabata" to "true","standing" to "true")
        val next = adaptRoutine(full,day,settings::get)
        assertTrue(next.easy)
        assertTrue("bolest kolene" in next.note)
        assertTrue(next.steps.isNotEmpty())
        assertTrue(next.steps.none { it.moveId in ids || "Tabata" in it.title })
        assertTrue(next.steps.mapNotNull { it.moveId }.all { id -> moves.single { it.id==id }.position == "vsedě" })
    }

    @Test fun noHistoryAndIncompleteDaysAreNotFailures() {
        val empty = emptyMap<String,String>()
        assertTrue("bez potvrzení" in recoveryMap(day,null,empty,empty))
        val current = recoveryMap(day,null,empty,mapOf("completed.$day" to "BIKE:10"))
        assertTrue("Čekám na další den." in current)
        assertFalse("chybí měření" in current)
    }
}
