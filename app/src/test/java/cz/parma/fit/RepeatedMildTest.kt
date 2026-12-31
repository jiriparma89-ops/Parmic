package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class RepeatedMildTest {
    private val day=LocalDate.of(2028,4,10)
    private fun history(vararg ages:Int) = buildMap {
        for(age in ages) {
            val date=day.minusDays(age.toLong())
            put("completed.$date","BIKE:60")
            put("mix.$date","40:20:0")
            put("response.${date.plusDays(1)}.fatigue","MILD")
        }
    }
    private fun plan(log:Map<String,String>,mode:CoachMode=CoachMode.BIKE) =
        adaptRoutine(mixedPlan(TrainingLoad.TEMPO.label,mode,Mix(40,20,0),false,""),day,log::get)

    @Test fun repeatedNextDayFatigueSoftensOnlyComparableHours() {
        val log=history(4,12)
        val easy=plan(log)
        assertTrue(easy.easy)
        assertTrue(REPEATED_MILD in easy.note)
        assertEquals(3600,easy.totalSeconds)
        assertEquals(2400,easy.steps.filter { it.cardio!=null }.sumOf { it.seconds })
        assertEquals(18,easy.steps.count { it.moveId!=null && it.seconds==20 })
        assertEquals(18,easy.steps.count { it.title.startsWith("Pauza") && it.seconds==40 })
        assertTrue(easy.steps.none { it.cardio==CardioPhase.TEMPO })
        assertNull(easy.target)
        assertFalse(plan(log,CoachMode.WALK).easy)
        val started=GuidedSession.start(plan(emptyMap()),day,0)
        assertEquals(started.plan,adaptRoutine(started.plan,day,log::get))
    }

    @Test fun isolatedStaleIncompleteAndRecoveryRecordsDoNotTriggerRule() {
        val prior=day.minusDays(12)
        for(log in listOf(history(4),history(4,29),history(4,12)-"completed.$prior",
            history(4,12)+("activeRecovery.$prior" to "true"),
            history(4,12)+("mix.$prior" to "48:12:0"),
            history(4,12)-"response.${prior.plusDays(1)}.fatigue")){
            assertTrue(plan(log).steps.any { it.cardio==CardioPhase.TEMPO })
        }
    }
}
