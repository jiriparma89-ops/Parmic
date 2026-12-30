package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class RecipePortionDetailTest {
    @Test fun customBatchScalesShoppingWeightsButKeepsNutrientsPerPlate() {
        val batch = DinnerBatch(Dinner.CHICKEN_PASTA, 3, mapOf(
            PantryItem.PASTA to 230, PantryItem.CHICKEN to 120,
            PantryItem.TOMATO to 140, PantryItem.OIL to 10))
        val detail = batch.recipeText()
        assertTrue("Celá dávka • 3 × 500 g = 1500 g surovin" in detail)
        assertTrue("Vařené bezvaječné těstoviny" in detail && "230 g / 690 g" in detail)
        assertTrue("Pečené kuřecí prso bez kůže • 120 g / 360 g" in detail)
        assertTrue("Rajčata (za syrova) • 140 g / 420 g" in detail)
        assertTrue("Na porci ≈ 675 kcal • 2824 kJ" in detail)
        assertTrue("Bílkoviny 52 g • tuky 17 g • sacharidy 77 g" in detail)
        assertTrue("nezahrnuje přidanou vodu" in detail)
        assertTrue("pro jednu porci" in detail)
        assertEquals(batch, DinnerBatch.decode(batch.encode()))
    }

    @Test fun singlePortionHasInstructionsAndNoRedundantBatchColumn() {
        for (dish in Dinner.entries) {
            val text = DinnerBatch(dish).recipeText()
            assertTrue(dish.name, "1 porce • ${dish.grams.values.sum()} g surovin" in text)
            assertFalse(" / na celou dávku" in text)
            assertTrue(dish.name, "\n1. " in text && "${dish.prepMinutes} min" in text)
            assertTrue(dish.name, labelCheck in text && dish.inspiration in text)
        }
    }
}
