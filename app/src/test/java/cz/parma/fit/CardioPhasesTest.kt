package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CardioPhasesTest {
    private val day=LocalDate.of(2030,5,12)
    private fun plan(mode:CoachMode, previous:String?=null, easy:Boolean=false):GuidedPlan {
        val raw=mixedPlan("Dnes",mode,Mix(40,20,0),easy,"").copy(target=103..129)
        val log=mapOf("completed.${day.minusDays(2)}" to "${mode.name}:60",
            "cardioStyle.${day.minusDays(2)}" to previous)
        return adaptRoutine(raw,day,log::get)
    }
    @Test fun eachDeviceAlternatesOnlyAfterCompletion(){
        for(mode in listOf(CoachMode.BIKE,CoachMode.WALK)){
            val first=plan(mode)
            val steady=plan(mode,first.lastStyle())
            assertEquals("interval",first.lastStyle())
            assertEquals("steady",steady.lastStyle())
            assertEquals(first,plan(mode,steady.lastStyle()))
            assertEquals("steady",plan(mode,"steady",true).lastStyle())
            for(p in listOf(first,steady)){
                assertEquals(2400,p.steps.filter { it.cardio!=null }.sumOf { it.seconds })
                assertEquals(3600,p.totalSeconds)
                assertTrue(p.current(2400)!!.first.title.contains("Přechod"))
                assertEquals(18,p.steps.count { it.moveId!=null })
                assertTrue(p.steps.filter { it.cardio!=null }.all { it.cardio!!.reason in p.instructions })
            }
        }
        assertNull(previousStyle(day,CoachMode.BIKE) { if(it.startsWith("completed")) "WALK:60" else "interval" })
    }
    @Test fun frozenCueAndDisplayUseSamePhaseAndIgnoreStaleSignal(){
        val p=plan(CoachMode.BIKE)
        val s=GuidedSession.decode(GuidedSession.start(p,day,0).encode())!!
        assertEquals(p,s.plan)
        assertTrue("Nejvýše 129" in trainingCue(s,0)!!.speech)
        assertTrue("103 až 129" in trainingCue(s,300000)!!.speech)
        assertTrue("Zpomal" in trainingCue(s,600000)!!.speech)
        assertNull(s.gymReading(600000,LiveSample(96,1,600000,595000),"")!!.pulse.zone)
        assertEquals(2,s.gymReading(600000,LiveSample(140,2,600000,595000),"")!!.pulse.zone)
        assertNull(s.gymReading(610000,LiveSample(140,2,600000,595000),"")!!.pulse.value)
        assertNull(s.cardioTarget(2400000))
        assertTrue("pomalu" in trainingCue(s,2460000)!!.speech)
        assertNull(trainingCue(s.toggle(300000),400000))
        assertEquals(0,trainingCue(s,3600000)!!.left)
    }
    @Test fun noProfileNoFabricatedZoneAndOldTimersRemainReadable(){
        val p=plan(CoachMode.WALK).copy(target=null)
        val s=GuidedSession.start(p,day,0)
        assertTrue("Bez osobního rozmezí" in p.instructions)
        assertFalse("tepů" in trainingCue(s,300000)!!.speech)
        val old=org.json.JSONObject(s.encode())
        val steps=old.getJSONArray("steps")
        repeat(steps.length()) { steps.getJSONObject(it).remove("cardioPhase") }
        val restored=GuidedSession.decode(old.toString())!!
        assertEquals(p.steps.map { it.seconds },restored.plan.steps.map { it.seconds })
        assertNull(restored.plan.steps.first().cardio)
        assertEquals(300,restored.elapsed(300000))
    }
}
