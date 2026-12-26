package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class SpokenFoodTest {
    @Test fun combinesOnlyFullyMatchedIngredients() {
        val meal = spokenFood("Banán a 60 gramů ovesných vloček.")!!
        assertEquals(mapOf(PantryItem.BANANA to 100, PantryItem.OATS to 60),meal.amounts)
        assertEquals(setOf(PantryItem.BANANA),meal.suggested)
        assertEquals(316,meal.review().kcal)
        assertEquals(9,meal.review().protein)
    }
    @Test fun correctionsRecalculateFromReferenceInsteadOfKeepingOldValues() {
        val item = spokenFood("VARENE BRAMBORY 250g")!!
        assertEquals(218,item.review().kcal)
        assertEquals(87,spokenFood("100 g vařených brambor")!!.review().kcal)
        assertTrue(item.suggested.isEmpty())
    }
    @Test fun neverInventsNutrientsOrConvertsUnknownAmounts() {
        for (text in listOf("","jogurt","banán a dort","banán a banán","2 jablka",
            "jablko 150 ml","1,5 g okurky","-5 g rajčat","0 g jablka","5001 g jablka",
            "200 g banánu 20 g","rýže","vejce natvrdo s olejem","jablko a"))
            assertNull(text,spokenFood(text))
    }
}
