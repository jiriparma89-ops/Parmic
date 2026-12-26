package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PulseQualityTest {
    private fun session(mode: CoachMode = CoachMode.BIKE): GuidedSession {
        val plan = mixedPlan("Dnes",mode,Mix(40,12,0),false,"").copy(target=90..115)
        return GuidedSession.start(plan,LocalDate.of(2026,12,27),0)
    }

    @Test fun onlyDistinctFreshBeatsBuildContinuity() {
        val p = LivePulse()
        for (i in 0L..3L) {
            p.accept(121,i,i*1000,true,false)
            assertEquals(i == 3L,p.sample(i*1000)!!.continuous(i*1000))
        }
        p.accept(121,3,5000,true,false)
        assertTrue(p.sample(5500)!!.continuous(5500))
        assertEquals("mezera v přenosu",p.sample(5501)!!.quality(5501))
        p.accept(118,4,6000,true,false)
        assertFalse(p.sample(6000)!!.continuous(6000))
        p.accept(118,5,7000,true,true)
        p.accept(121,4,7500,true,false)
        assertNull(p.sample(7500))
    }

    @Test fun intermittentTransportNeverPromptsIntensityChanges() {
        val p = LivePulse()
        val alerts = PulseAlerts()
        val workout = session()
        for (now in 0L..30000L step 500L) {
            if (now % 3000L == 0L) p.accept(130,now,now,true,false)
            assertNull(alerts.during(now,p,workout,false))
        }
        assertTrue("dostupný" in alerts.during(35000,p,workout,false)!!)
        assertNull(alerts.during(36000,p,workout,false))
    }

    @Test fun sustainedHighSuggestsSportSpecificReliefThenManualPauseOnly() {
        for (mode in listOf(CoachMode.BIKE,CoachMode.WALK)) {
            val p = LivePulse()
            val alerts = PulseAlerts()
            val workout = session(mode)
            val snapshot = workout.encode()
            val messages = (0L..80L).mapNotNull { i ->
                p.accept(125,i,i*1000,true,false)
                alerts.during(i*1000,p,workout,false)
            }
            assertEquals(2,messages.size)
            val equipment = if (mode == CoachMode.BIKE) "odpor" else "sklon"
            assertTrue(equipment in messages.first())
            assertTrue("pauzu" in messages.last())
            assertEquals(snapshot,workout.encode())
            assertFalse(workout.paused)
            assertTrue(workout.toggle(80000).paused)
        }
    }

    @Test fun silenceAtThresholdNeedsANewBeat() {
        val p = LivePulse()
        val alerts = PulseAlerts()
        val workout = session()
        for (i in 0L..8L) {
            p.accept(125,i,i*1000,true,false)
            assertNull(alerts.during(i*1000,p,workout,false))
        }
        assertNull(alerts.during(9000,p,workout,false))
        p.accept(125,9,9500,true,false)
        assertNotNull(alerts.during(9500,p,workout,false))
    }

    @Test fun interruptedHighDoesNotBorrowPreviousExposure() {
        val p = LivePulse()
        val alerts = PulseAlerts()
        val workout = session()
        for (i in 0L..18L) {
            if (i !in 8L..10L) p.accept(125,i,i*1000,true,false)
            assertNull(alerts.during(i*1000,p,workout,false))
        }
    }
}
