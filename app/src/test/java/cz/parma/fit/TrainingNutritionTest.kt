package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class TrainingNutritionTest {
    @Test fun calendarReschedulesWithoutAddingExerciseCalories() {
        val today = LocalDate.of(2027,1,6)
        val profile = CoreProfile(95.0,85.0,today.plusDays(200),40,180,true,1,60,
            emptySet(),customRestrictions="laktóza",enabledExtras=extraFoods)
        val settings = mapOf("profile.$today" to profile.encode(),
            "shifts" to """{"$today":"V","${today.minusDays(1)}":"V"}""")
        val empty = emptyMap<String,String>()
        fun schedule(minutes:Int): PlanDate {
            val steps = if (minutes==0) emptyList() else listOf(GuidedStep("Chůze",minutes*60,""))
            return combinedMonth(today,GuidedPlan("Test",steps,""),settings,empty,empty,null).first()
        }
        val rest = schedule(0)
        val walk = schedule(45)
        assertEquals(rest.goal,walk.goal)
        assertEquals(energyPlan(today,settings)!!.kcal,walk.goal!!.kcal)
        assertNotEquals(rest.meals,walk.meals)
        for (row in listOf(rest,walk)) {
            assertEquals(4,row.meals.size)
            assertTrue(row.meals.values.all { PantryItem.COTTAGE !in it.perPlate && PantryItem.YOGURT !in it.perPlate })
        }
    }
}
