package cz.parma.fit

import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RecipeRotationTest {
    private val start = LocalDate.of(2028,4,1)
    private val person = CoreProfile(92.0,84.0,start.plusDays(200),43,175,true,1,60,
        setOf(PantryItem.APPLE))
    private fun month(profile: CoreProfile): List<Dinner> {
        val settings = mapOf("profile.$start" to profile.encode(),
            "shifts" to JSONObject().apply {
                repeat(31) { put(start.plusDays(it.toLong()).toString(), listOf("R","R","V","N","V")[it%5]) }
            }.toString())
        val meals = monthMeals(start,settings,emptyMap<String,String>(),count=31)
        assertEquals(31,meals.size)
        meals.forEach { (day,slots) ->
            assertEquals(day.toString(),4,slots.size)
            assertTrue(slots.values.sumOf { it.kcal } <= requireNotNull(energyPlan(day,settings)).kcal)
            assertTrue(slots.values.all { it.allowedFor(profile.blocked) && it.dish.prepMinutes > 0 })
        }
        return meals.values.flatMap { slots -> slots.values.map { it.dish } }
    }

    @Test fun rotationDoesNotOptIntoNewIngredients() {
        val basic = month(person.copy(noExtras=true))
        assertTrue(basic.distinct().size >= 18)
        assertTrue(basic.any { it in setOf(Dinner.CHICKPEA_CRUMBLE,Dinner.COLD_SOUP,Dinner.OAT_WRAP,
            Dinner.BANANA_DRINK,Dinner.OAT_CRISPS,Dinner.TOMATO_STEW) })
        assertTrue(basic.none { dish -> dish.grams.keys.any { it in extraFoods } })
        val extended = month(person.copy(enabledExtras=extraFoods))
        assertTrue(extended.distinct().size > basic.distinct().size)
        for (food in listOf(PantryItem.SALMON,PantryItem.CHICKEN,PantryItem.COTTAGE))
            assertTrue(extended.any { food in it.grams })
    }

    @Test fun packedMealsAndEarlyBreakfastPreferLessPreparationTime() {
        val week = WeekPlan(start, emptyMap<String,String>(), shifts=mapOf(start to "R"),hasProfile=true)
        assertTrue(week.prepTarget(start,MealSlot.BREAKFAST) < week.prepTarget(start.plusDays(1),MealSlot.BREAKFAST))
        assertTrue(week.options(MealSlot.LUNCH).any { it.dish==Dinner.SALMON_BOX })
        assertTrue(week.options(MealSlot.LUNCH).none { it.dish==Dinner.COLD_SOUP })
    }
}
