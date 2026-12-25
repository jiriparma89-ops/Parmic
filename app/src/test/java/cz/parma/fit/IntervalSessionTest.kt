package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class IntervalSessionTest {
    private val date = LocalDate.of(2026,12,25)
    private val plan = adaptRoutine(mixedPlan("Teď",CoachMode.BIKE,Mix(40,12,0),false,""),date) { null }
    private val session = GuidedSession.start(plan,date,0,9)
    private val firstWork = 2460000L

    @Test fun wholeWorkoutEverySecondMatchesTheAnnouncedIntervalEvenAfterReturning() {
        var index = 0
        var limit = plan.steps.first().seconds
        val restored = GuidedSession.decode(session.encode(),9)!!
        assertEquals(plan, restored.plan)
        for (elapsed in 0 until 3120) {
            if (elapsed == limit) limit += plan.steps[++index].seconds
            val cue = trainingCue(restored,elapsed*1000L)!!
            assertEquals(index,cue.index)
            assertEquals(index,plan.intervalIndex(elapsed))
            assertEquals(limit-elapsed,cue.left)
            assertEquals(plan.steps[index] to cue.left,plan.current(elapsed))
        }
        assertEquals(plan.steps.size,trainingCue(restored,3120000)!!.index)
        assertNull(plan.current(3120))
    }

    @Test fun skipIsExplicitPreservedAndDoesNotSkipWarmupOrRest() {
        assertSame(session,session.skipMove(0))
        val skipped=session.skipMove(firstWork+1000)
        val restored=GuidedSession.decode(skipped.encode(),9)!!
        assertEquals(setOf(4),restored.skippedIndices)
        assertEquals(5,trainingCue(restored,firstWork+1000)!!.index)
        assertSame(restored,restored.skipMove(firstWork+1000))
        val frozen=session.toggle(firstWork).skipMove(firstWork)
        assertTrue(frozen.paused)
        assertEquals(2490,frozen.elapsed(6000000))
    }

    @Test fun substitutionRequiresPauseAndCannotChangePostureOrDuration() {
        val old = plan.steps[4]
        val replacement=allowedMoves { null }.first { it.id != old.moveId }
        assertSame(session,session.replaceMove(firstWork,replacement))
        val paused=session.toggle(firstWork)
        val changed=paused.replaceMove(firstWork,replacement)
        assertEquals(replacement.id,changed.plan.steps[4].moveId)
        assertEquals(plan.totalSeconds,changed.plan.totalSeconds)
        assertEquals(changed,GuidedSession.decode(changed.encode(),9))
        assertSame(paused,paused.replaceMove(firstWork,replacement.copy(safe=false)))
        assertSame(paused,paused.replaceMove(firstWork,replacement.copy(position="vleže")))
        assertEquals(4,trainingCue(changed.toggle(4000000),4000000)!!.index)
    }
}
