package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class ActivityPulseTest {
    private val start = Instant.parse("2028-07-14T09:00:00Z")
    private val session = WorkoutSession(start,start.plusSeconds(240),0,"example")
    private fun sample(sec:Long,rate:Long) = WorkoutPulse(start.plusSeconds(sec),rate)
    private val band = 100..120

    @Test fun splitsOnlyShortCoveredSpansAndUsesInclusiveBand() {
        val rows = listOf(sample(0,90),sample(60,100),sample(100,120),sample(200,130),sample(220,130))
        val report = pulseDetail(session,rows,band)
        assertTrue(report, "Průměr vzorků 114 • maximum 130" in report)
        assertTrue(report, "Pokrytí • 2:00 z 4:00" in report)
        assertTrue(report, "Pod 0:30 • v pásmu 1:10 • nad 0:20" in report)
        assertEquals(report,pulseDetail(session,rows.reversed()+rows+sample(-1,180)+sample(240,190),band))
    }

    @Test fun sparseConflictingOrUnknownSamplesCannotInventTime() {
        val sparse = listOf(sample(1,110),sample(10,110),sample(10,80),sample(62,95))
        val text = pulseDetail(session,sparse,band)
        assertTrue(text,"Čas v zónách nelze určit" in text)
        assertFalse("v pásmu" in text)
        assertTrue("bez dostupného" in pulseDetail(session,emptyList(),band))
        val close = listOf(sample(0,111),sample(25,112))
        for (absent in listOf(null,120..100,10..20)) {
            val unknown = pulseDetail(session,close,absent)
            assertFalse("v pásmu" in unknown)
            assertTrue("není k dispozici" in unknown)
        }
    }
}
