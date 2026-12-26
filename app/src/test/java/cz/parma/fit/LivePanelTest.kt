package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class LivePanelTest {
    @Test fun neverShowStaleOrInterruptedHeartRate() {
        val sample = LiveSample(110, 4L, 4000L, 0L)
        fun panel(now: Long, paused: Boolean = false) =
            displayPulse(sample, now, paused, 100..130, "")
        assertEquals(110, panel(6500).value)
        assertNull(panel(6501).value)
        assertNull(panel(4000, true).value)
        assertNull(displayPulse(sample.copy(since=2000), 4000, false, 100..130, "").value)
        assertNull(displayPulse(null, 4000, false, 100..130, "Bez signálu").zone)
    }

    @Test fun useOnlyRealTargetAndIncludeBothBoundaries() {
        fun panel(bpm: Int, range: IntRange? = 100..130) =
            displayPulse(LiveSample(bpm, 4, 4000, 0), 4000, false, range, "")
        assertEquals(listOf(0,1,1,2), listOf(99,100,130,131).map { panel(it).zone })
        assertNull(panel(131, null).zone)
        assertEquals(131, panel(131, null).value)
    }
}
