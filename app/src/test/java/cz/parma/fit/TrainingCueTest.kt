package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class TrainingCueTest {
    private val session = GuidedSession.start(GuidedPlan("Trénink",listOf(
        GuidedStep("1 · Lopatky • série 1/2",20,""),
        GuidedStep("Pauza",10,""),
        GuidedStep("2 · Ramena",20,"")
    ),""),LocalDate.of(2026,12,25),1000,7)

    @Test fun exactBoundariesAndNextMoveAreSpoken() {
        assertEquals(TrainingCue(0,20,"Lopatky. 20 s."),trainingCue(session,1000))
        assertEquals(1,trainingCue(session,20999)!!.left)
        val pause = trainingCue(session,21000)!!
        assertEquals(1,pause.index)
        assertTrue("Konec" in pause.speech && "Pauza" in pause.speech && "Ramena" in pause.speech)
        assertEquals(2,trainingCue(session,31000)!!.index)
        assertEquals(0,trainingCue(session,51000)!!.left)
    }

    @Test fun delayedWakeupUsesCurrentStepWithoutReplayingOldIntervals() {
        val restored = GuidedSession.decode(session.encode(),7)!!
        assertEquals(TrainingCue(2,7,"Ramena. 7 s."),trainingCue(restored,44000))
        assertNull(trainingCue(GuidedSession.decode(session.encode(),8)!!,44000))
    }

    @Test fun pausedTimeNeverAnnouncesOrConsumesTheNextInterval() {
        val paused = session.toggle(20000)
        assertNull(trainingCue(paused,80000))
        val continued = paused.toggle(81000)
        assertEquals(0,trainingCue(continued,81999)!!.index)
        assertEquals(1,trainingCue(continued,82000)!!.index)
    }
}
