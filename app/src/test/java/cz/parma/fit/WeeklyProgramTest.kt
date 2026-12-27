package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

class WeeklyProgramTest {
    private val today=LocalDate.of(2026,12,27)
    private val start=today.minusDays(21)
    private val person=CoreProfile(95.0,85.0,start.plusDays(200),40,180,true,1,60,emptySet())
    private val days=(1L..21).map(today::minusDays)
    private val weights=days.associateWith {95.0}
    private val history=PersonalHistory(steps=days.associateWith {8000L},sleep=days.associateWith {470L})
    private val empty=emptyMap<String,String>()
    private fun prefs(kcal:Int=2200,p:CoreProfile=person)=mapOf("profile.$start" to p.encode(),
        "foods" to JSONArray().apply {
            for(day in days) for(slot in MealSlot.entries)
                put(JSONObject().put("day",day.toString()).put("meal",slot.label).put("kcal",kcal/4))
        }.toString())
    private val guided=listOf(2L,5L).flatMap {
        val date=today.minusDays(it)
        listOf("completed.$date" to "BIKE:60","mix.$date" to "40:20:1","effort.$date" to "RIGHT")
    }.toMap()
    private fun review(s:Map<String,String> = prefs(),g:Map<String,String> = empty,
        w:Map<LocalDate,Double> = weights,h:PersonalHistory = history)=programReview(today,s,g,w,h)!!
    private fun previous(phase:TrainingPhase)=prefs()+("program.${today.minusDays(7)}" to
        ProgramWeek(today.minusDays(7),phase,0,"").encode())

    @Test fun repeatedPlateauChangesSevenBudgetsAndMealsOnlyOnce(){
        val s=prefs()
        val decision=review()
        assertEquals(-75,decision.correction)
        val next=s+("program.$today" to decision.encode())
        assertNull(programReview(today,next,empty,weights,history))
        assertNull(programReview(today.plusDays(6),next,empty,weights,history))
        assertEquals(2200,DailyGoal.on(today.minusDays(1),next)?.kcal)
        for(i in 0L..6) assertEquals(2125,DailyGoal.on(today.plusDays(i),next)?.kcal)
        assertEquals(2200,DailyGoal.on(today.plusDays(7),next)?.kcal)
        assertNotEquals(plannedMeals(today,s,empty),plannedMeals(today,next,empty))
        assertTrue(plannedMeals(today,next,empty).values.sumOf { it.kcal }<=2125)
        val revised=next+("profile.$today" to person.copy(manual=2333).encode())
        assertEquals(2333,DailyGoal.on(today,revised)?.kcal)
        assertNull(profileOn(today,revised)?.phase)
    }

    @Test fun incompleteOrAmbiguousPlateauIsNotAReasonToCut(){
        assertEquals(0,review(w=weights.filterKeys { it>=today.minusDays(14) }).correction)
        assertEquals(0,review(s=prefs()-"foods").correction)
        assertEquals(0,review(h=PersonalHistory()).correction)
        assertEquals(0,review(s=prefs(p=person.copy(manual=2200))).correction)
        val higher=review(s=prefs(2400))
        assertEquals(0,higher.correction)
        assertTrue(higher.report.contains("nad cílem"))
        val lower=review(h=history.copy(steps=days.associateWith { if(it>=today.minusDays(7)) 5000L else 8000L }))
        assertEquals(0,lower.correction)
        assertTrue(lower.report.contains("Pohybu ubylo"))
    }

    @Test fun rotationRequiresActualTrainingAndRest(){
        assertEquals(TrainingPhase.BASE,review().phase)
        assertEquals(TrainingPhase.CARDIO,review(g=guided).phase)
        assertEquals(TrainingPhase.STRENGTH,review(previous(TrainingPhase.CARDIO),guided).phase)
        assertEquals(TrainingPhase.RECOVERY,review(previous(TrainingPhase.STRENGTH),guided).phase)
        assertEquals(TrainingPhase.BASE,review(previous(TrainingPhase.RECOVERY),guided).phase)
        assertEquals(TrainingPhase.RECOVERY,review(g=guided,h=history.copy(sleep=days.associateWith {300L})).phase)
        assertEquals(TrainingPhase.RECOVERY,review(prefs()+("response.${days.first()}.knee" to "PAIN"),guided).phase)
        assertEquals(TrainingPhase.BASE,review(g=guided,h=PersonalHistory()).phase)
    }

    @Test fun enduranceAndStrengthDoNotIncreaseTogether(){
        val raw=mixedPlan("Dnes",CoachMode.WALK,Mix(40,20,0),false,"")
        val live=GuidedSession.start(raw,today,100)
        for(stage in TrainingPhase.entries){
            val plan=adaptRoutine(raw,today,{null},stage)
            assertEquals(3600,plan.totalSeconds)
            assertEquals(if(stage==TrainingPhase.CARDIO)4 else 0,plan.steps.count { it.title.startsWith("Tempo") })
            assertEquals(if(stage==TrainingPhase.STRENGTH)25 else 20,plan.steps.first { it.moveId!=null }.seconds)
            assertEquals(plan,GuidedSession.decode(GuidedSession.start(plan,today,0,1).encode(),1)?.plan)
        }
        assertEquals(raw,live.plan)
    }

    @Test fun rapidLossNeverIncreasesDeficit(){
        val rapid=review(w=weights.mapValues { if(it.key>=today.minusDays(7)) 93.0 else 95.0 })
        assertEquals(0,rapid.correction)
        assertEquals(TrainingPhase.RECOVERY,rapid.phase)
        val faster=review(w=weights.mapValues { if(it.key>=today.minusDays(7)) 94.2 else 95.0 })
        assertEquals(100,faster.correction)
    }

    @Test fun projectedPhasesAreConditionalAndTodaysSessionIsPreserved(){
        val program=review(g=guided)
        val shifts=JSONObject().apply { for(i in -1L..29L) put(today.plusDays(i).toString(),"V") }
        val s=prefs()+("program.$today" to program.encode())+("shifts" to shifts.toString())
        val running=mixedPlan("Rozjetý",CoachMode.WALK,Mix(40,20,1),true,"")
        val rows=combinedMonth(today,running,s,guided,empty,null)
        assertSame(running,rows.first().training.plan)
        assertTrue(rows.take(7).any { it.training.plan.steps.any { step-> step.title.startsWith("Tempo") } })
        assertTrue(rows.drop(7).take(7).any { it.training.plan.steps.any { step-> step.moveId!=null && step.seconds==25 } })
        assertTrue(rows.drop(14).take(7).all { it.training.plan.easy })
        assertNull(profileOn(today.plusDays(7),s)?.phase)
        assertTrue(rows.drop(7).any { it.training.plan.note.contains("Pouze pokud") })
    }

    @Test fun earlyReviewAndHeavyWorkAndRapidLoss(){
        assertNull(programReview(start.plusDays(6),prefs(),guided,weights,history))
        val burden=prefs()+days.take(3).associate { "heavy.$it" to true }
        val week=programReview(today,burden,guided,weights,history)!!
        assertEquals(TrainingPhase.RECOVERY,week.phase)
        assertEquals(0,week.correction)
        val rapid=review(w=weights.mapValues { if(it.key>=today.minusDays(7)) 93.0 else 95.0 })
        val plan=energyPlan(today,prefs()+("program.$today" to rapid.encode()))!!
        assertEquals(plan.expenditure,plan.kcal)
        val protected=review(s=prefs(p=person.copy(manual=2200)),w=weights.mapValues { if(it.key>=today.minusDays(7)) 93.0 else 95.0 })
        assertEquals(2200,energyPlan(today,prefs(p=person.copy(manual=2200))+("program.$today" to protected.encode()))?.kcal)
    }

    @Test fun activeRecoveryIsNotProofOfReadinessForIntervals() {
        val date=today.minusDays(2)
        val restored=guided + mapOf("activeRecovery.$date" to "true","completed.$date" to "BIKE:20","mix.$date" to "16:4:0")
        val week=review(g=restored)
        assertEquals(TrainingPhase.BASE,week.phase)
        assertTrue(week.report.contains("Aktivní regenerace • 1×, 20 min"))
    }
}
