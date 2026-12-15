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
        assertEquals(listOf(Dinner.BOWL, Dinner.SALAD), portion.recipes().map { it.dish })
    }

    @Test(expected = IllegalArgumentException::class)
    fun noImplicitServing() { PhotoPortion(emptyMap()) }

    @Test(expected = IllegalArgumentException::class)
    fun refusesInvalidAmount() { PhotoPortion(mapOf(PantryItem.RICE to -1)) }
}
