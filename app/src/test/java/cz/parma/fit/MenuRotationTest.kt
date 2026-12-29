package cz.parma.fit

import java.time.LocalDate
import java.time.LocalTime
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class MenuRotationTest {
    private val start = LocalDate.of(2028,2,1)
    private val profile = CoreProfile(95.0,85.0,start.plusDays(200),40,180,true,1,60,emptySet(),
        enabledExtras=extraFoods, foodRules=FoodRules("mák, lískový ořech","laktóza","jablko","rýže, jablko"))

    @Test fun monthlyVarietyCountsRecipesNotGramChanges() {
        val settings = mapOf("profile.$start" to profile.encode(), "shifts" to JSONObject().apply {
            repeat(30) { put(start.plusDays(it.toLong()).toString(),listOf("V","R","R","SD","V","N","V")[it%7]) }
        }.toString())
        val empty=emptyMap<String,String>()
        val rows=combinedMonth(start,null,settings,empty,empty,null)
        val plates=rows.flatMap { it.meals.values }
        val count=plates.map { it.dish }.distinct().size
        assertEquals(120,plates.size)
        assertTrue("Unique recipes: $count", count>=25)
        assertTrue(plates.all { it.allowedFor(profile.blocked) && it.dish!=Dinner.TRAINING_RICE })
        assertTrue(shoppingList(plates,emptyMap()).keys.none { it in profile.blocked })
    }

    @Test fun newIngredientsAreOptInAndRestrictionsWin() {
        val old=profile.copy(enabledExtras=setOf(PantryItem.CHICKEN,PantryItem.OIL,PantryItem.SEEDS))
        assertTrue(PantryItem.SALMON in old.blocked)
        val allergy=profile.copy(foodRules=FoodRules(allergies="ryby, ovoce",prefer="losos, borůvky"))
        assertTrue(allergy.blocked.containsAll(listOf(PantryItem.SALMON,PantryItem.BLUEBERRY)))
        assertTrue(allergy.preferred.isEmpty())
        assertFalse(DinnerBatch(Dinner.SALMON_RICE).allowedFor(allergy.blocked))
    }

    @Test fun recoveryMealRequiresActualCompletionAndAppliesOnce() {
        val saved=mapOf(MealSlot.DINNER.key(start) to DinnerBatch(Dinner.TRAINING_RICE).encode())
        val rest=WeekPlan(start,saved)
        assertTrue(rest.pending(start).values.none { it.dish==Dinner.TRAINING_RICE })
        assertTrue(rest.replacementOptions(start,MealSlot.DINNER).none { it.first.dish==Dinner.TRAINING_RICE })
        val trained=WeekPlan(start,saved, workout=WorkoutMeal(MealSlot.DINNER,LocalTime.NOON,false))
        assertEquals(Dinner.TRAINING_RICE,trained.existing(start,MealSlot.DINNER)?.dish)
        assertTrue(trained.options(MealSlot.LUNCH,start).none { it.dish==Dinner.TRAINING_RICE })
        assertNull(trained.nextDayBatch(start,MealSlot.DINNER))
    }
}
