package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CoreProfileTest {
    private val today=LocalDate.of(2026,12,26)
    private val profile=CoreProfile(95.0,85.0,today.plusDays(200),40,180,true,1,60,setOf(PantryItem.YOGURT))
    private fun prefs(p:CoreProfile=profile)=mapOf("dailyGoal.${today.minusMonths(1)}" to "FITNESS:2110",
        "profile.$today" to p.encode())

    @Test fun automaticGoalRespectsDeadlineAndKeepsManualHistory() {
        assertEquals(2110,DailyGoal.on(today.minusDays(1),prefs())?.kcal)
        val plan=energyPlan(today,prefs())!!
        assertEquals(2200,plan.kcal)
        assertEquals(today.plusDays(200),plan.projected)
        assertEquals(plan.kcal,DailyGoal.on(today,prefs())?.kcal)
        assertEquals(plan.kcal.toDouble(),(plan.protein*4+plan.fat*9+plan.carbs*4).toDouble(),2.0)
        assertEquals(2110,DailyGoal.on(today,prefs(profile.copy(manual=2110)))?.kcal)
        assertNull(DailyGoal.on(today,prefs(profile.copy(paused=true))))
    }
    @Test fun unrealisticDeadlineIsLimitedAndNeverChased() {
        val p=prefs(profile.copy(deadline=today.plusDays(3)))
        val plan=energyPlan(today,p)!!
        assertTrue(plan.projected!!>today.plusDays(3))
        assertTrue(plan.expenditure-plan.kcal<=500)
        assertEquals(plan.expenditure,energyPlan(today.plusDays(3),p)?.kcal)
    }
    @Test fun exclusionsRoundtripAndInvalidProfilesBlockMealSuggestions() {
        assertEquals(profile,profileOn(today,prefs()))
        assertNull(profileOn(today,prefs()+("profile.$today" to profile.encode().replace("YOGURT","UNKNOWN"))))
        assertNull(profileOn(today,prefs(profile.copy(targetKg=41.0))))
    }
    @Test fun trendOnlyUpdatesFollowingDays() {
        val p=prefs()+("profileTrend.${today.plusDays(1)}" to "95.0|93.0")
        assertEquals(2200,DailyGoal.on(today,p)?.kcal)
        val day=today.plusDays(1)
        assertTrue(profileOn(day,p)!!.rapidChange)
        val adjusted=energyPlan(day,p)!!
        assertEquals(adjusted.expenditure,adjusted.kcal)
    }
}
