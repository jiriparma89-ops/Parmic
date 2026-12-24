package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class DinnerPlanTest {
    @Test fun portionsScaleShoppingOnly() {
        val batch = DinnerBatch(Dinner.BOWL, 2)
        assertEquals(423, batch.kcal)
        assertEquals(16, batch.protein)
        assertEquals(320, shoppingList(listOf(batch), emptyMap())[PantryItem.RICE])
    }

    @Test fun sharedStockCountsOnceAndIsNotConsumed() {
        val stock = mapOf(PantryItem.CHICKPEAS to 200)
        val missing = shoppingList(suggestDinners(stock), stock)
        assertEquals(180, missing[PantryItem.CHICKPEAS])
        assertEquals(200, stock[PantryItem.CHICKPEAS])
    }

    @Test fun availableDishFirstAndReplacementRecalculates() {
        val stock = Dinner.SALAD.grams
        val plan = suggestDinners(stock)
        assertEquals(Dinner.SALAD, plan.first().dish)
        assertTrue(shoppingList(plan.take(1), stock).isEmpty())
        assertFalse(shoppingList(listOf(DinnerBatch(Dinner.BOWL)), stock).isEmpty())
    }

    @Test fun vegetablePotatoRecipeUsesExistingPantryAndSurvivesReopen() {
        val recipe = Dinner.TOMATO_POTATO_BOWL
        val stock = recipe.grams.toMutableMap()
        val before = stock.toMap()
        val plate = suggestDinners(stock).first { it.dish == recipe }
        assertEquals(351, plate.kcal)
        assertTrue(shoppingList(listOf(plate), stock).isEmpty())
        assertEquals(recipe.grams, shoppingList(listOf(plate.copy(portions = 2)), stock))
        assertEquals(plate, DinnerBatch.decode(plate.encode()))
        assertTrue(PhotoPortion(stock).recipes().any { it.dish == recipe })
        assertEquals(before, stock)
    }

    @Test fun editedWeightsSurviveReopen() {
        val dish = Dinner.BOWL
        val custom = DinnerBatch(dish, 3, dish.grams + (PantryItem.RICE to 260))
        assertEquals(553, custom.kcal)
        assertEquals(custom, DinnerBatch.decode(custom.encode()))
        assertNull(DinnerBatch.decode("BOWL|0|1,2,3"))
        assertNull(DinnerBatch.decode("BOWL|1|1,2"))
        assertNull(DinnerBatch.decode("BOWL|1|1,-2,3"))
    }
}
