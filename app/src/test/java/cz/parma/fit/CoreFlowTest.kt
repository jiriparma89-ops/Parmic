package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.time.LocalDate

class CoreFlowTest {
    private val today=LocalDate.of(2026,12,27)
    private val profile=CoreProfile(95.0,85.0,today.plusDays(200),40,180,true,1,60,setOf(PantryItem.YOGURT))
    private val shifts=JSONObject().apply { for(i in -1L..29L) put(today.plusDays(i).toString(),"V") }
    private val settings=mapOf("profile.$today" to profile.encode(),"shifts" to shifts.toString(),
        "dailyGoal.${today.minusDays(1)}" to "FITNESS:2110")
    private val empty=emptyMap<String,String>()
    private val current=GuidedPlan("Běží",listOf(GuidedStep("Chůze",600,"Lehce")),"")

    @Test fun oneGoalThirtyDaysAndOnlyAllowedMeals(){
        val month=combinedMonth(today,current,settings,empty,empty,null)
        assertEquals((0L..29L).map { today.plusDays(it) },month.map { it.training.day })
        assertEquals(2110,DailyGoal.on(today.minusDays(1),settings)?.kcal)
        assertEquals(85.0,profileOn(today,settings)!!.targetKg,0.01)
        assertTrue(month.any { it.training.plan.totalSeconds==3600 })
        for(row in month){
            assertEquals(energyPlan(row.training.day,settings)?.kcal,row.goal?.kcal)
            assertTrue(row.meals.isNotEmpty())
            assertTrue(row.meals.values.none { PantryItem.YOGURT in it.perPlate })
            assertTrue(row.meals.values.sumOf { it.kcal }<=row.goal!!.kcal!!)
        }
        assertEquals(plannedMeals(today,settings,empty,null),month.first().meals)
    }

    @Test fun changingTomorrowToNightKeepsCurrentSessionAndExistingFood(){
        val revised=settings + ("shifts" to shifts.put(today.plusDays(1).toString(),"N2").toString())
        val month=combinedMonth(today,current,revised,empty,empty,null)
        assertSame(current,month.first().training.plan)
        assertTrue(month[1].training.plan.steps.isEmpty())
        assertTrue(month[2].training.plan.steps.isEmpty())
        assertNotEquals(settings["shifts"],revised["shifts"])
    }

    @Test fun encryptedProfileRoundTripAndLegacyGoal(){
        val stores:DiaryCopy=diaryStores.associateWith { if(it=="parma_fit") settings else empty }
        val pass="synthetic-local-test".toCharArray()
        val restored=openDiary(sealDiary(stores,pass),pass)
        assertEquals(stores,restored)
        assertEquals(profile,profileOn(today,restored.getValue("parma_fit")))
    }
}
