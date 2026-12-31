package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class VoiceGuidanceTest {
    private val day=LocalDate.of(2028,4,10)

    private fun light(mode: CoachMode): GuidedSession {
        val history=buildMap {
            for(age in listOf(4L,12L)) {
                val date=day.minusDays(age)
                put("completed.$date","${mode.name}:60")
                put("mix.$date","40:20:0")
                put("response.${date.plusDays(1)}.fatigue","MILD")
            }
        }
        val original=mixedPlan(TrainingLoad.TEMPO.label,mode,Mix(40,20,0),false,"")
        val plan=adaptRoutine(original,day,history::get)
        assertTrue(REPEATED_MILD in plan.note)
        return GuidedSession.decode(GuidedSession.start(plan,day,0).encode())!!
    }

    @Test fun easierSessionSpeaksThePrescribedPaceAndKneeWarning() {
        val bike=light(CoachMode.BIKE)
        val start=trainingCue(bike,0)!!.speech
        assertTrue("Při bolesti kolene zastav" in start && "55 až 65 otáček" in start)
        val work=trainingCue(bike,780000)!!.speech
        assertTrue("60 až 70 otáček" in work && "rozhovor" in work)
        assertFalse("tepů" in work)
        val walk=trainingCue(light(CoachMode.WALK),780000)!!.speech
        assertTrue("3 až 4 kilometry za hodinu" in walk)
        assertFalse("otáček" in walk)
    }

    @Test fun frozenTechniqueIsBriefAndNotRepeatedOnLateWakeup() {
        val s=light(CoachMode.BIKE)
        val move=s.plan.current(2460)!!.first
        val technique=move.description.substringAfter(". ").substringBefore(". ")
        val cue=trainingCue(s,2460000)!!.speech
        assertTrue(technique.isNotBlank() && technique in cue && "pomalu" in cue)
        assertFalse("Volitelně" in cue)
        assertFalse(technique in trainingCue(s,2473000)!!.speech)
        assertTrue("Pauza" in trainingCue(s,2480000)!!.speech)
        assertNull(trainingCue(s.toggle(2460000),2465000))
    }
}
