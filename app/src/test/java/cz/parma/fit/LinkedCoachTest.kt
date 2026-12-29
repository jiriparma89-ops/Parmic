package cz.parma.fit

import java.io.File
import java.time.*
import org.json.*
import org.junit.Assert.*
import org.junit.Test

class LinkedCoachTest {
    private val today=LocalDate.of(2028,4,1)
    private val days=(1L..21).map(today::minusDays)
    private val empty=emptyMap<String,String>()
    private val start=days.last()
    private val original=CoreProfile(95.0,85.0,start.plusDays(200),40,180,true,1,60,emptySet(),enabledExtras=extraFoods)
    private val settings=mapOf("profile.$start" to original.encode(),
        "coachLow" to "107","coachHigh" to "128","coachBikeLow" to "101","coachBikeHigh" to "123",
        "shifts" to JSONObject().apply {
            for(i in -21..29) put(today.plusDays(i.toLong()).toString(),
                if(i<0) "V" else listOf("V","SD","R","R","N","V","V","V","V","D")[i%10])
        }.toString(),
        "foods" to JSONArray().apply {
            for(day in days) for(slot in MealSlot.entries)
                put(JSONObject().put("day",day.toString()).put("meal",slot.label).put("kcal",550))
        }.toString())
    private val guided=mapOf("completed.${days[4]}" to "WALK:12","mix.${days[4]}" to "8:4:0")
    private val weights=days.associateWith {95.0}
    private val health=PersonalHistory(steps=days.associateWith {7800L},sleep=days.associateWith {460L})
    private fun review(h:PersonalHistory=health,w:Map<LocalDate,Double> = weights)=
        programReview(today,settings,guided,w,h)!!

    @Test fun compareLoadWithoutStackingAndOfferTrendDate(){
        val recent=listOf(1,3,5,8,10,12).associate { days[it] to if(it<7) 60L else 30L }
        val high=review(health.copy(minutes=recent))
        assertEquals(TrainingPhase.RECOVERY,high.phase)
        assertTrue(high.report.contains("alespoň 192 min"))
        assertEquals(0,high.correction)
        val duplicate=review(health.copy(minutes=recent+(days[4] to 12L)))
        assertTrue(duplicate.report.contains("alespoň 192 min"))
        val reduced=review(health.copy(minutes=recent.mapValues { if(it.key>=today.minusDays(7)) 15L else 60L }))
        assertTrue(reduced.report.contains("Ověř synchronizaci"))
        assertEquals(0,reduced.correction)
        val slow=review(w=days.associateWith { 94.8 + (days.indexOf(it)/7)*0.1 })
        assertTrue(slow.report.contains("Zvaž posunutí termínu"))
        assertFalse(review(w=emptyMap()).report.contains("Zvaž posunutí termínu"))
    }

    @Test fun updatedProfileFullMonth(){
        val week=review()
        val updated=settings+("program.$today" to week.encode())
        assertEquals(-75,week.correction)
        assertEquals(2200,energyPlan(days.first(),updated)?.kcal)
        assertEquals(2125,energyPlan(today,updated)?.kcal)
        assertEquals(2200,energyPlan(today.plusDays(7),updated)?.kcal)
        val time=LocalTime.of(10,0)
        val activity=CoachActivity(time,false,CoachSleep(460,"model"),history=CoachHistory(emptyMap(),health.sleep))
        val current=coachForToday(today,time,ZoneId.of("Europe/Prague"),"V","V",GoalKind.LOSE,
            activity,false,CoachRecovery(target=107..128,bikeTarget=101..123),null,emptyList(),
            profile=trainingProfile(today,updated),decision=guided::get).plan
        val rows=combinedMonth(today,current,updated,guided,empty,null)
        File("build/reports").mkdirs()
        File("build/reports/Coach88.md").writeText("# Modelový profil • 30 dní\n\n"+week.report+"\n\n"+
            rows.joinToString("\n\n") { "## ${it.training.day} • ${it.training.shift}\n\n"+it.detail().replace("\n","  \n") })
        assertEquals(3600,current.totalSeconds)
        assertEquals(30,rows.size)
        for(row in rows){
            val plan=row.training.plan
            if(!plan.activeRecovery && plan.steps.isNotEmpty()){
                assertEquals(row.training.day.toString(),3600,plan.totalSeconds)
                assertEquals(40,plan.mix?.cardio)
                assertEquals(20,plan.mix?.strength)
                assertTrue(plan.steps.any { it.moveId!=null })
            } else assertFalse(row.menu().contains("po tréninku",true))
            assertEquals(4,row.meals.size)
            assertTrue(row.meals.values.sumOf { it.kcal }<=requireNotNull(row.goal?.kcal))
        }
        val variety=rows.flatMap { it.meals.values }.distinctBy { it.dish }.size
        assertTrue("Variety $variety",variety>=25)
    }
}
