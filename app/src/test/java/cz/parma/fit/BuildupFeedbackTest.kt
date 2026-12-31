package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class BuildupFeedbackTest {
    private val today = LocalDate.of(2028,4,10)
    private val log = buildMap {
        for (age in listOf(4L,9L)) {
            val day=today.minusDays(age)
            put("completed.$day","BIKE:40")
            put("mix.$day","30:10:0")
            put("effort.$day","RIGHT")
            put("response.${day.plusDays(1)}.fatigue","MILD")
        }
    }

    private fun next(data:Map<String,String>, mode:CoachMode=CoachMode.BIKE) =
        nextMix(today,"V",10,recentCompletions(today,data::get),null,false,60,data::get,mode)

    @Test fun shorterProgramHoldsInsteadOfAdvancingOnRepeatedMildResponses() {
        val proposal=next(log)
        assertEquals(Mix(30,10,1),proposal)
        val raw=mixedPlan("Dnes",CoachMode.BIKE,proposal,false,"")
        val plan=adaptRoutine(raw,today,log::get)
        assertTrue(EASE_BUILDUP in plan.note)
        assertTrue(plan.easy)
        assertEquals(2400,plan.totalSeconds)
        assertEquals(8,plan.steps.count { it.moveId!=null && it.seconds==20 })
        assertEquals(8,plan.steps.count { it.title.startsWith("Pauza") && it.seconds==40 })
        assertTrue(plan.steps.any { it.description.startsWith("Velmi lehce") })
        assertEquals(plan,adaptRoutine(plan,today){ null })
        val corrected=log-"response.${today.minusDays(8)}.fatigue"
        assertEquals(42,next(corrected).total)
        assertEquals(42,next(log,CoachMode.WALK).total)
        assertEquals(38,next(log+("response.${today.minusDays(3)}.energy" to "LOW")).total)
    }

    @Test fun technicalSegmentsSpeakDifferentFormChecksAndTempoOffersTalkTest() {
        for (mode in listOf(CoachMode.BIKE,CoachMode.WALK)) {
            fun session(interval:Boolean):GuidedSession {
                val p=mixedPlan("Dnes",mode,Mix(40,20,0),!interval,"")
                val steps=hourCardio(mode,interval,!interval)+p.steps.drop(3)
                return GuidedSession.decode(GuidedSession.start(p.copy(steps=steps),today,0).encode())!!
            }
            val run=session(false)
            val cues=(0..3).map { trainingCue(run,300000L+it*480000L)!!.speech }
            assertEquals(4,cues.distinct().size)
            assertTrue(cues.first().contains(if(mode==CoachMode.BIKE) "Povol ramena" else "Dívej se"))
            val tempo=trainingCue(session(true),300000L)!!.speech
            assertTrue("celé věty" in tempo && "bolesti" in tempo)
            assertFalse("tepů" in tempo)
        }
    }
}
