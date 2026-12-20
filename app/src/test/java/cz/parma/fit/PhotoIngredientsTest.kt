package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class PhotoIngredientsTest {
    @Test fun recognizesWholeWordsWithoutInferringGrams() {
        val hints = ingredientHints("RÝŽE 150 g, cizrna, rajčatový protlak", emptyList())
        assertEquals(setOf(PantryItem.RICE, PantryItem.CHICKPEAS), hints.keys)
    }

    @Test fun rejectsWeakAndGenericLabels() {
        val hints = ingredientHints("", listOf("Food" to .99f, "Rice" to .3f, "Tomato" to .82f))
        assertEquals(setOf(PantryItem.TOMATO), hints.keys)
        assertTrue(hints.getValue(PantryItem.TOMATO).contains("82 %"))
    }

    @Test fun estimatesOnlyEnteredIngredientsAndSuggestsRelevantRecipes() {
        val portion = PhotoPortion(mapOf(PantryItem.RICE to 200, PantryItem.TOMATO to 50))
        assertEquals(269, portion.kcal)
        assertEquals(6, portion.protein)
        val candidates = portion.recipes()
        assertEquals(2, candidates.size)
        assertTrue(candidates.all { batch -> batch.perPlate.keys.any { it in portion.amounts } })
        val missing = candidates.map { shoppingList(listOf(it), portion.amounts).values.sum() }
        val expected = Dinner.entries.filter { recipe -> recipe.grams.keys.any { it in portion.amounts } }
            .map { shoppingList(listOf(DinnerBatch(it)), portion.amounts).values.sum() }.sorted().take(2)
        assertEquals(expected, missing)
    }

    @Test fun breakfastIngredientsProduceAvailableRecipeFirst() {
        val stock = Dinner.OAT_BOWL.grams
        val portion = PhotoPortion(stock)
        val recipes = portion.recipes()
        assertEquals(Dinner.OAT_BOWL, recipes.first().dish)
        assertTrue(shoppingList(recipes.take(1), stock).isEmpty())
        assertTrue(recipes.all { batch -> batch.perPlate.keys.any { it in stock } })
        assertEquals(Dinner.OAT_BOWL.grams, stock)
    }

    @Test(expected = IllegalArgumentException::class)
    fun noImplicitServing() { PhotoPortion(emptyMap()) }

    @Test(expected = IllegalArgumentException::class)
    fun refusesInvalidAmount() { PhotoPortion(mapOf(PantryItem.RICE to -1)) }
}

class PhotoMealTest {
    @Test fun requiresExplicitPositiveWeight() {
        for (invalid in listOf("", " ", "0", "-1", "NaN", "1e2", "0.0001", "100 g", "1,2.3"))
            assertNull(photoGrams(invalid))
        assertEquals(125.5, photoGrams("125,5")!!, 0.001)
        assertEquals(250.0, photoGrams("250")!!, 0.001)
    }

    @Test fun reviewShowsFoodAndTotalWeightAndCannotBeReusedAfterChanges() {
        val draft = PhotoMeal("photo", "Rýže", "Oběd", 260.0, 5.0, 200.0)
        assertTrue(draft.summary().contains("Rýže"))
        assertTrue(draft.summary().contains("200.0 g"))
        assertNotEquals(draft, draft.copy(name = "Jogurt"))
        assertNotEquals(draft, draft.copy(portionGrams = 300.0))
        assertNotEquals(draft, draft.copy(uri = "other"))
    }
}
