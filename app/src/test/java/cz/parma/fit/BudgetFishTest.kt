package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class BudgetFishTest {
    private val date=LocalDate.of(2028,4,10)
    private val fish=setOf(PantryItem.TUNA,PantryItem.POLLOCK)
    private val mains=listOf(Dinner.MAIN_POLLOCK_MASH,Dinner.MAIN_POLLOCK_TOMATO,Dinner.MAIN_TUNA_RICE)

    @Test fun fishGroupsAndAliasesProtectNewAndSavedChoices(){
        for(alias in listOf("ryby","mořské ryby","vegetarian")){
            val limits=restrictions(alias)
            assertTrue(limits.unknown.isEmpty())
            assertTrue(limits.blocked.containsAll(fish))
            val saved=mapOf(MealSlot.LUNCH.key(date) to DinnerBatch(Dinner.MAIN_POLLOCK_MASH).encode(),
                MealSlot.DINNER.key(date) to DinnerBatch(Dinner.MAIN_TUNA_RICE).encode())
            val plan=WeekPlan(date,saved,hasProfile=true,excluded={limits.blocked})
            assertTrue(plan.blocked.containsAll(saved.keys))
            assertTrue(plan.options(MealSlot.LUNCH).none { it.dish in mains })
            assertTrue(plan.missing().keys.none { it in fish })
        }
        assertEquals(setOf(PantryItem.POLLOCK,PantryItem.COD),restrictions("treska").blocked)
        assertEquals(setOf(PantryItem.TUNA),restrictions("tunaka").blocked)
    }

    @Test fun pricesUseCookedOrDrainedPortions(){
        val plan=WeekPlan(date,emptyMap<String,String>(),hasProfile=true)
        assertTrue(plan.options(MealSlot.LUNCH).map { it.dish }.containsAll(mains))
        for(dish in mains) {
            assertTrue(DinnerBatch(dish).kcal in 500..650)
            assertTrue(dish.grams.values.sum()<=MealSlot.LUNCH.massLimit())
            assertTrue(dish.grams.keys.all { it !in extraFoods || it in mixedMenu })
        }
        val tuna=fishOffers.getValue(PantryItem.TUNA).single()
        assertFalse(Dinner.MAIN_TUNA_RICE.canPackTwice())
        assertEquals(130,tuna.usable)
        assertEquals(1,tuna.pack.count(Dinner.MAIN_TUNA_RICE.grams.getValue(PantryItem.TUNA)))
        assertEquals(2,tuna.pack.count(131))
        val pollock=fishOffers.getValue(PantryItem.POLLOCK).single()
        val cooking=LunchPrep(date,DinnerBatch(Dinner.MAIN_POLLOCK_MASH)).cooking
        assertTrue(cooking.dish.canPackTwice())
        val grams=shoppingList(listOf(cooking),emptyMap()).getValue(PantryItem.POLLOCK)
        assertEquals(300,grams)
        assertEquals(91.90,pollock.pack.count(grams)*pollock.czk,0.001)
    }
}
