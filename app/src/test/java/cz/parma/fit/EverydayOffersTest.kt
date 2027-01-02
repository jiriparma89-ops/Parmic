package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class EverydayOffersTest {
    private val date=LocalDate.of(2028,4,1)

    @Test fun newIngredientsAreBudgetedInTheirRecipeState() {
        for((item,options) in everydayOffers) {
            assertTrue(item in mixedMenu)
            assertTrue(valueMains.any { item in it.grams })
            assertEquals(setOf(item),restrictions(item.label).blocked)
            val pack=options.single().pack
            assertEquals(1,pack.count(pack.grams))
            assertEquals(2,pack.count(pack.grams+1))
        }
        val meal=DinnerBatch(Dinner.VALUE_QUARK_PASTA)
        val pair=LunchPrep(date,meal).cooking
        assertEquals(555,meal.kcal)
        val shopping=shoppingList(listOf(pair),mapOf(PantryItem.CAULIFLOWER to 100))
        assertEquals(200,shopping.getValue(PantryItem.CAULIFLOWER))
        assertEquals(250,shopping.getValue(PantryItem.QUARK))
        val quark=everydayOffers.getValue(PantryItem.QUARK).single()
        assertEquals(1,quark.pack.count(shopping.getValue(PantryItem.QUARK)))
        assertEquals(19.90,quark.czk,0.001)
    }

    @Test fun restrictionsAlsoProtectReplacementsAndShopping() {
        for((word,dish) in listOf(
            "luštěniny" to Dinner.VALUE_BEAN_CHILLI, "lusteniny" to Dinner.VALUE_PEA_MASH,
            "hrášek" to Dinner.VALUE_TURKEY_BULGUR, "pšenice" to Dinner.VALUE_TURKEY_BULGUR,
            "gluten" to Dinner.VALUE_TURKEY_BULGUR, "květák" to Dinner.VALUE_QUARK_PASTA,
            "laktóza" to Dinner.VALUE_QUARK_PASTA, "mléko" to Dinner.VALUE_QUARK_PASTA
        )) {
            val limits=restrictions(word)
            assertTrue(word,limits.unknown.isEmpty())
            val key=MealSlot.LUNCH.key(date)
            val week=WeekPlan(date,mapOf(key to DinnerBatch(dish).encode()),hasProfile=true,excluded={limits.blocked})
            assertTrue(word,key in week.blocked)
            assertTrue(word,week.options(MealSlot.LUNCH,date).all { it.allowedFor(limits.blocked) })
            assertTrue(word,week.missing().keys.none { it in limits.blocked })
        }
    }
}
