package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class LivePulseTest {
    @Test fun staleRepeatedAndBufferedSamplesNeverBecomeLive() {
        val p = LivePulse()
        assertNull(p.sample(0))
        p.accept(112,12,100,true,false)
        p.accept(112,12,4000,true,false)
        assertEquals(112,p.sample(5099)?.bpm)
        assertNull(p.sample(5100))
        p.accept(120,13,6000,true,true)
        assertNull(p.sample(6001))
        p.accept(120,14,6100,false,false)
        assertNull(p.sample(6101))
        p.accept(91,15,7000,true,false)
        assertEquals("v zóně",pulseBand(p.sample(7000)!!.bpm,91..120))
        p.clear()
        assertNull(p.sample(7001))
    }

    @Test fun sustainedDeviationAndSignalLossHaveSeparateCooldowns() {
        val alerts=PulseAlerts()
        fun at(ms:Long,bpm:Int=130) = alerts.poll(ms,LiveSample(bpm,ms,ms),90..120,true)
        assertNull(at(0))
        for (i in 1L..5L) assertNull(at(i*1000))
        assertTrue("Zpomal" in at(6000)!!)
        for (i in 7L..65L) assertNull(at(i*1000))
        assertNotNull(at(66000))
        assertTrue("dostupný" in alerts.poll(71000, LiveSample(130,66,66000),90..120,true)!!)
        assertNull(alerts.poll(72000,null,90..120,true))
        assertNull(at(73000,99))
        assertNull(alerts.poll(80000,null,90..120,true))
    }

    @Test fun noFalseLowWarningDuringWarmupOrWhenRangeUnknown() {
        val alerts=PulseAlerts()
        for (t in 0L..30L) {
            assertNull(alerts.poll(t*1000,LiveSample(77,t,t*1000),90..115,false))
        }
        assertNull(alerts.poll(31000,LiveSample(77,31,31000),null,true))
        assertNull(alerts.poll(32000,LiveSample(77,32,32000),90..115,true))
        for (i in 33L..37L) assertNull(alerts.poll(i*1000,LiveSample(77,i,i*1000),90..115,true))
        assertTrue("pod" in alerts.poll(38000,LiveSample(77,38,38000),90..115,true)!!)
    }

    @Test fun zoneIsBoundToOriginalCardioAndNotAppliedToCalisthenics() {
        val date=LocalDate.of(2026,12,26)
        val state=CoachRecovery(target=80..100,bikeTarget=100..130)
        val zone=personalRange(date,CoachMode.BIKE,state,emptyList())
        val plan=mixedPlan("Teď",CoachMode.BIKE,Mix(40,12,0),false,"").copy(target=zone)
        val saved=GuidedSession.start(plan,date,0,9,1234567).encode()
        val s=GuidedSession.decode(saved,9)!!
        assertEquals(1234567L,s.startedAt)
        assertEquals(100..130,s.cardioTarget(2399999))
        assertNull(s.cardioTarget(2400000))
        assertNull(s.toggle(100).cardioTarget(120))
        assertNull(personalRange(date,CoachMode.BIKE,CoachRecovery(target=80..100),emptyList()))
    }

    @Test fun matchedExcessReducesNextPlanWithoutDefeatingPainGuard() {
        val day=LocalDate.of(2026,12,26)
        fun plan(excess:Boolean,pain:Boolean=false) = coachForToday(day,LocalTime.NOON,ZoneId.of("Europe/Prague"),
            "V","V",GoalKind.FITNESS,CoachActivity(LocalTime.NOON,false,CoachSleep(480,"test"),
            excessiveLoad=excess),false,CoachRecovery(pain=pain),null,emptyList()){null}
        assertTrue(plan(true).plan.totalSeconds < plan(false).plan.totalSeconds)
        assertTrue("Garmin" in plan(true).explanation.orEmpty())
        assertEquals(0,plan(true,true).plan.totalSeconds)
    }
}
