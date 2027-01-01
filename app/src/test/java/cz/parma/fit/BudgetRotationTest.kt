package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class BudgetRotationTest {
    private val first=LocalDate.of(2028,4,10)
    private val second=first.plusDays(1)
    private val person=CoreProfile(92.0,84.0,first.plusDays(200),43,175,true,1,60,emptySet())
    private val settings=mapOf("profile.$first" to person.encode(),"grocery.week" to "900")

    @Test fun previousDaysUseStockOnceAndWeeklyLimitResetsIndependently() {
        // Explicit unit prices keep this regression about loose ingredients.
        val settings=this.settings+mapOf("grocery.CHICKEN" to "205","grocery.TOMATO" to "65","grocery.PASTA" to "31","grocery.OIL" to "290")
        val batch=DinnerBatch(Dinner.CHICKEN_PASTA)
        val amount=batch.perPlate.getValue(PantryItem.CHICKEN)
        val draft=WeekPlan(first,mapOf("CHICKEN" to amount,"expires.CHICKEN" to first.toString()),horizon=14)
        draft.length=14
        val meals=listOf(first,second,first.plusDays(7)).associateWith { mapOf(MealSlot.LUNCH to batch) }
        val whole=costCzk(batch,emptyMap(),settings)
        val part=costCzk(batch,mapOf(PantryItem.CHICKEN to amount),settings)
        assertTrue(part<whole)
        assertEquals((900-part-whole)/5,draft.groceryAllowance(first.plusDays(2),meals,settings)!!,0.001)
        assertEquals(900.0/7,draft.groceryAllowance(first.plusDays(7),meals,settings)!!,0.001)
        assertEquals((900-whole)/6,draft.groceryAllowance(first.plusDays(8),meals,settings)!!,0.001)
        assertNull(draft.groceryAllowance(second,meals,settings-"grocery.week"))
    }

    @Test fun expensiveFishIsOptionalAndRestrictionsAreHardEvenOnTinyBudget() {
        val prices=mapOf("grocery.SALMON" to "3000","grocery.BEEF" to "2500")
        val ordinary=monthMeals(first,settings-"grocery.week",emptyMap<String,Int>(),count=7)
        val lean=monthMeals(first,settings+prices,emptyMap<String,Int>(),count=7)
        fun bill(m:Map<LocalDate,Map<MealSlot,DinnerBatch>>) =
            groceryCost(shoppingList(m.values.flatMap { it.values },emptyMap()),prices)
        println("Model • stejné ceny před a po nastavení rozpočtu a cen • ${bill(ordinary)} → ${bill(lean)} Kč")
        assertTrue(bill(lean)<bill(ordinary))
        assertTrue(lean.values.all { it.size==4 })
        val noFish=person.copy(foodRules=FoodRules("ryby"))
        val strict=settings+mapOf("grocery.week" to "1","profile.$first" to noFish.encode(),"grocery.COD" to "1")
        val plates=plannedMeals(first,strict,emptyMap<String,Int>())
        assertEquals(4,plates.size)
        assertTrue(plates.values.all { it.allowedFor(noFish.blocked) })
        assertTrue(plates.values.sumOf { it.kcal }<=energyPlan(first,strict)!!.kcal)
    }
}
