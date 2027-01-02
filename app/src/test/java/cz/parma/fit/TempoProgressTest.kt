package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class TempoProgressTest {
    private val today=LocalDate.of(2028,4,8)
    private fun history(vararg ages:Int) = buildMap {
        for(age in intArrayOf(2,*ages)) {
            val d=today.minusDays(age.toLong())
            put("completed.$d","BIKE:60")
            put("mix.$d","40:20:0")
            put("effort.$d","RIGHT")
            put("cardioStyle.$d",if(age==2) "steady" else "interval")
        }
    }
    private fun plan(log:Map<String,String>,mode:CoachMode=CoachMode.BIKE,easy:Boolean=false) =
        adaptRoutine(mixedPlan("Dnes",mode,Mix(40,20,0),easy,"").copy(target=102..122),today,log::get)
    private fun tempo(p:GuidedPlan)=p.steps.filter { it.cardio==CardioPhase.TEMPO }.map { it.seconds }

    @Test fun sameHourProgressesByEvidenceNotByCalendar() {
        for((log,n) in listOf(history() to 2,history(4) to 3,history(4,11) to 4,history(4,11,18) to 5)) {
            val p=plan(log)
            assertEquals(List(4) { n*60 },tempo(p))
            assertEquals(List(4) { (8-n)*60 },p.steps.filter { it.cardio==CardioPhase.FLOAT }.map { it.seconds })
            assertEquals(2400,p.steps.filter { it.cardio!=null }.sumOf { it.seconds })
            assertEquals(3600,p.totalSeconds)
            assertEquals(102..122,p.target)
            assertTrue("Čtyřikrát $n min" in p.note)
            assertEquals(List(4) { 120 },tempo(plan(log,CoachMode.WALK)))
            val session=GuidedSession.start(p,today,0)
            assertTrue("Nejvýše 122" in trainingCue(session,(300L+60*n)*1000)!!.speech)
            assertEquals(p,adaptRoutine(session.plan,today,history()::get))
        }
    }

    @Test fun missingRatingsSymptomsAndRecoveryDaysDoNotBuyMoreTempo() {
        val d=today.minusDays(4)
        val rows=history(4)
        for(log in listOf(rows-"effort.$d",rows-"completed.$d",rows+("activeRecovery.$d" to "true"),
            rows+("mix.$d" to "48:12:0"),history(15,22),history(29),
            history(4,11,18)+("effort.$d" to "HARD"),
            history(4,11,18)+("response.${d.plusDays(1)}.knee" to "PAIN"))) {
            assertEquals(List(4) { 120 },tempo(plan(log)))
        }
        assertEquals(List(4) { 180 },tempo(plan(history(4,5,6))))
        assertTrue(tempo(plan(rows,easy=true)).isEmpty())
        assertTrue(tempo(plan(rows+("cardioStyle.${today.minusDays(2)}" to "interval"))).isEmpty())
        val eased=requireNotNull(plan(rows).easyHour())
        assertTrue(tempo(eased).isEmpty())
        assertFalse(TEMPO_PROGRESS in eased.note)
    }
}
