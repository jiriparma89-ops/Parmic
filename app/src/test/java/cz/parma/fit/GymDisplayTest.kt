package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class GymDisplayTest {
    private val session = GuidedSession.start(
        GuidedPlan("Pás a ramena",listOf(
            GuidedStep("Kardio",480,"Lehce"),
            GuidedStep("Ramena",30,"Kruž","shoulder-rolls"),
            GuidedStep("Pauza",10,"Uvolni se")
        ),"",CoachMode.WALK,Mix(8,4,0),target=105..129),
        LocalDate.of(2026,12,26),0,3
    )

    @Test fun restoredCardioAndExerciseUseOneClockAndRemoveCardioZone() {
        val copy = GuidedSession.decode(session.encode(),3)!!
        val cardio = copy.gymReading(479500,null,"Chybí signál")!!
        assertEquals("00:01",cardio.left)
        assertEquals("00:41",cardio.totalLeft)
        assertEquals("Ramena",cardio.next)
        assertEquals(105..129,cardio.target)
        assertNull(cardio.pulse.value)
        val work = copy.gymReading(480000,null,"")!!
        assertEquals("shoulder-rolls",work.step.moveId)
        assertEquals("00:30",work.left)
        assertNull(work.target)
        assertNull(copy.gymReading(520000,null,""))
    }

    @Test fun pauseAndResumeDiscardStalePulseAndPreserveTime() {
        val beat = LiveSample(119,4,4000,0)
        val running = session.gymReading(4000,beat,"")!!
        assertEquals(1,running.pulse.zone)
        val paused = session.toggle(4000)
        assertNull(paused.gymReading(4050,beat,"")!!.pulse.value)
        val resumed = GuidedSession.decode(paused.encode(),3)!!.toggle(9000).gymReading(9000,beat,"")!!
        assertEquals(running.left,resumed.left)
        assertNull(resumed.pulse.value)
    }
}
