package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PracticalMenuTest {
    private val date=LocalDate.of(2028,4,10)
    private val mixed=CoreProfile(92.0,84.0,date.plusDays(200),43,175,true,1,60,emptySet(),enabledExtras=mixedMenu)

    @Test fun noInflationForLargeBudgets() {
        for(dish in Dinner.entries) {
            val batch=DinnerBatch(dish,3)
            assertEquals(batch,batch.forBudget(4000))
        }
        val example=DinnerBatch(Dinner.CHICKEN_PASTA)
        assertEquals(470,example.perPlate.values.sum())
        assertEquals(628,example.kcal)
        val day=mapOf(MealSlot.LUNCH to example)
        assertNull(mixed.optionalSnack(day,example.kcal+150,0))
        assertNull(mixed.optionalSnack(day,2000,null))
        val snack=requireNotNull(mixed.optionalSnack(day,example.kcal+350,20))
        assertTrue(snack.kcal<=330 && snack.perPlate.values.sum()<=300)
        assertNull(mixed.copy(foodRules=FoodRules("neznámá složka")).optionalSnack(day,2000,0))
    }

    @Test fun mixedMenuStillRespectsMedicalAndTasteRules() {
        for(name in listOf("pšenice","lepek","semolina","celiakie","těstoviny")) {
            val p=mixed.copy(foodRules=FoodRules(name,prefer="těstoviny"))
            assertTrue(PantryItem.PASTA in p.blocked)
            assertFalse(DinnerBatch(Dinner.CHICKEN_PASTA).allowedFor(p.blocked))
        }
        val p=mixed.copy(foodRules=FoodRules("ryby","laktóza","kuřecí"))
        assertTrue(p.blocked.containsAll(listOf(PantryItem.SALMON,PantryItem.CHICKEN,PantryItem.COTTAGE)))
        assertTrue(mixed.copy(foodRules=FoodRules(avoid="vegetarián")).blocked.containsAll(listOf(PantryItem.SALMON,PantryItem.CHICKEN)))
        assertTrue(mixed.copy(enabledExtras=emptySet(),noExtras=true).blocked.containsAll(mixedMenu))
    }

    @Test fun weekOfPracticalMealsAndCart() {
        val key=MealSlot.LUNCH.key(date)
        val old=mapOf(key to DinnerBatch(Dinner.COLD_SOUP).encode())
        val settings=mapOf("profile.$date" to mixed.encode())
        val menu=monthMeals(date,settings,old,count=31).values.take(7)
        val meals=menu.flatMap { it.values }
        assertEquals(28,meals.size)
        assertTrue(meals.none { it.dish==Dinner.COLD_SOUP || it.dish==Dinner.CHICKEN_OATS })
        assertTrue(meals.all { it.perPlate.values.sum()<=580 })
        val cart=shoppingList(meals,emptyMap())
        for(item in listOf(PantryItem.CHICKEN,PantryItem.SALMON,PantryItem.PASTA))
            assertTrue(item.name,item in cart)
        cart.forEach { (item,g) -> assertEquals(meals.sumOf { (it.perPlate[item] ?: 0)*it.portions },g) }
        assertEquals(DinnerBatch(Dinner.COLD_SOUP).encode(),old[key])
    }
}
