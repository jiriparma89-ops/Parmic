package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class RecipeReferenceTest {
    @Test fun preparedPortionsUseReferenceValuesOnce() {
        val batch = DinnerBatch(Dinner.MAIN_BEEF_RAGU, 2)
        assertEquals(639, batch.kcal)
        assertEquals(65, requireNotNull(batch.fiberTenths))
        assertTrue("Vláknina ≈ 6,5 g" in batch.recipeText())
        assertEquals(220, shoppingList(listOf(batch),emptyMap()).getValue(PantryItem.BEEF))
        assertEquals(170, shoppingList(listOf(batch),mapOf(PantryItem.BEEF to 50)).getValue(PantryItem.BEEF))
        for (dish in Dinner.entries) assertNotNull(dish.name,DinnerBatch(dish).fiberTenths)
        for (dish in newMains + newBreakfasts + newSnacks) {
            assertTrue(dish.grams.values.sum() in 200..550)
            assertTrue(dish.prepMinutes in 5..35)
            assertEquals(DinnerBatch(dish), DinnerBatch.decode(DinnerBatch(dish).encode()))
        }
    }

    @Test fun meatGroupsAndSpecificExclusionsAreSeparate() {
        for (name in listOf("vegetarian","maso","červené maso")) {
            val limits=restrictions(name)
            assertTrue(limits.unknown.isEmpty())
            assertFalse(DinnerBatch(Dinner.MAIN_PORK_CARROT).allowedFor(limits.blocked))
            assertFalse(DinnerBatch(Dinner.MAIN_BEEF_PIE).allowedFor(limits.blocked))
        }
        assertEquals(setOf(PantryItem.BEEF),restrictions("hovezi").blocked)
        assertEquals(setOf(PantryItem.PORK),restrictions("veprove").blocked)
        assertTrue(DinnerBatch(Dinner.MAIN_PORK_CARROT).allowedFor(restrictions("drůbež").blocked))
        assertTrue(DinnerBatch(Dinner.MAIN_COD_PASTA).allowedFor(restrictions("červené maso").blocked))
    }
}
