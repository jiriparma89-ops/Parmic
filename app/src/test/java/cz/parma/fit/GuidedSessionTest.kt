package cz.parma.fit

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class GuidedSessionTest {
    private val day = LocalDate.of(2026, 12, 16)
    private val steps = mutableListOf(
        GuidedStep("Zahřátí", 60, "Pomalu"),
        GuidedStep("Kolo", 120, "Velmi lehce"),
        GuidedStep("Zklidnění", 60, "Zvolni")
    )
    private val session = GuidedSession.start(GuidedPlan("Kolo", steps, "Po směně"), day, 1000L, 3)

    @Test fun changingInputCannotReplaceRunningPlanEvenAfterRecreation() {
        steps.clear()
        val restored = requireNotNull(GuidedSession.decode(session.encode(), 3))
        assertEquals(day, restored.day)
        assertEquals(3, restored.plan.steps.size)
        assertEquals("Velmi lehce", restored.plan.steps[1].description)
        assertEquals(session, restored)
        assertFalse(restored.paused)
        assertEquals(65, restored.elapsed(66000))
    }

    @Test fun pauseResumePreservesFractionalSecondsAndExcludesPause() {
        val paused = requireNotNull(GuidedSession.decode(session.toggle(2250).encode(), 3))
        assertTrue(paused.paused)
        assertEquals(1, paused.elapsed(90000))
        val active = paused.toggle(90000)
        assertEquals(1, active.elapsed(90749))
        assertEquals(2, active.elapsed(90750))
    }

    @Test fun clockDoesNotRunPastPlanOrBeforeStart() {
        assertEquals(0, session.elapsed(500))
        assertEquals(240, session.elapsed(Long.MAX_VALUE))
    }

    @Test fun rebootPausesAtLastKnownProgress() {
        val resumed = session.toggle(6000).toggle(8000)
        val restored = requireNotNull(GuidedSession.decode(resumed.encode(), 4))
        assertTrue(restored.paused)
        assertEquals(5, restored.elapsed(90000))
        assertEquals(6, restored.toggle(90000).elapsed(91000))
    }

    @Test fun invalidStateIsNotInvented() {
        assertNull(GuidedSession.decode("broken"))
        val obj = JSONObject(session.encode())
        assertNull(GuidedSession.decode(obj.put("saved", -1).toString()))
        obj.put("saved", 0).getJSONArray("steps").getJSONObject(0).put("seconds", 0)
        assertNull(GuidedSession.decode(obj.toString()))
    }
}
