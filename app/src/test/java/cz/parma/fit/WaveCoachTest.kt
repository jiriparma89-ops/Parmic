package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WaveCoachTest {
    private val today=LocalDate.of(2028,4,10)
    private fun routine(mode:CoachMode,light:Boolean=false):GuidedPlan {
        val history=mapOf("focus.${today.minusDays(3)}" to "1","completed.${today.minusDays(3)}" to "${mode.name}:60",
            "cardioStyle.${today.minusDays(3)}" to "steady")
        return adaptRoutine(mixedPlan("Dnes",mode,Mix(40,20,1),light,"").copy(target=102..122),today,history::get)
    }
    @Test fun variableTempoNeverExtendsTheHourOrOverridesRecovery() {
        for(mode in listOf(CoachMode.WALK,CoachMode.BIKE)){
            val plan=routine(mode)
            assertTrue(WAVE_NOTE in plan.note)
            assertEquals(3600,plan.totalSeconds)
            assertEquals(listOf(180,240,300,240),plan.steps.filter { it.cardio==CardioPhase.TEMPO }.map { it.seconds })
            assertEquals(2400,plan.steps.filter { it.cardio!=null }.sumOf { it.seconds })
            val run=GuidedSession.decode(GuidedSession.start(plan,today,0).encode())!!
            assertTrue("102 až 122" in trainingCue(run,300000)!!.speech)
            assertTrue("Nejvýše 122" in trainingCue(run,480000)!!.speech)
            for(easy in listOf(routine(mode,true),requireNotNull(plan.easyHour()))) {
                assertTrue(easy.steps.none { it.cardio==CardioPhase.TEMPO })
                assertFalse(WAVE_NOTE in easy.note)
            }
        }
    }

    @Test fun voiceCountsUpcomingExerciseEvenAfterSkipAndStaysQuietWhenLate() {
        val p=routine(CoachMode.WALK)
        val session=GuidedSession.start(p,today,0)
        val index=p.steps.indices.filter { p.steps[it].moveId!=null }[5]
        val elapsed=p.steps.take(index).sumOf { it.seconds }*1000L
        val after=session.skipMove(elapsed)
        val cue=trainingCue(after,elapsed)!!
        assertTrue("cvik 7 z 18" in cue.speech)
        assertFalse("cvik 7 z 18" in trainingCue(after,elapsed+(cue.left-8)*1000L)!!.speech)
        assertNull(trainingCue(after.toggle(elapsed),elapsed+8000))
        assertTrue(moves.any { it.id=="seated-external-rotation" && it.safe })
        assertFalse(allowedMoves { null }.any { it.id=="seated-neck-side" })
    }
}
