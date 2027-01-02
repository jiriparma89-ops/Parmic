package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CzechPricesTest {
    private val settings=mapOf("grocery.week" to "900")
    private val date=LocalDate.of(2028,4,10)
    @Test fun carryUncookedStockAndBuyChilledPacksEachWeek(){
        val batch=DinnerBatch(Dinner.CHICKEN_PASTA)
        val week=WeekPlan(date,mapOf("CHICKEN" to 120),horizon=14)
        week.length=14
        val meals=listOf(0L,1L,7L).associate { date.plusDays(it) to mapOf(MealSlot.LUNCH to batch) }
        val bills=week.weekBills(settings,meals)
        assertEquals(22.90+54.98+3*8.99+159.90,bills[0],0.001)
        assertEquals(54.98+2*8.99,bills[1],0.001)
        assertEquals((900-bills[1])/6,week.groceryAllowance(date.plusDays(8),meals,settings)!!,0.001)
        assertEquals(120,week.stock[PantryItem.CHICKEN])
    }
    @Test fun personalInputHasPriorityAndDateSurvivesUnrelatedEdit(){
        val own=mapOf("grocery.pack.RICE" to "200","grocery.cost.RICE" to "40")
        val item=PantryItem.RICE
        val stamp=datedPrices(settings,own,date)
        assertEquals("2028-04-10",datedPrices(stamp,own+settings,date.plusDays(1))["grocery.date.RICE"])
        assertNull(item.reference(stamp))
        assertEquals(80.0,basketCost(mapOf(item to 201),stamp),0.001)
        assertEquals(19.90,basketCost(mapOf(item to 201),settings),0.001)
        assertEquals(12.0,basketCost(mapOf(item to 100),mapOf("grocery.RICE" to "120")),0.001)
        assertTrue(shelf.values.all { it.url.startsWith("https://") && it.usable>0 && it.czk>0 })
    }

    @Test fun switchOfferByWholeBasketAndRespectPriorDryStock(){
        val rice=PantryItem.RICE
        val rates=rice.listings(settings).map { it.pack }
        assertEquals(19.90,rates.checkout(1000),0.001)
        assertEquals(29.90,rates.checkout(1001),0.001)
        assertEquals(10.0,rates.added(1,1000),0.001)
        assertEquals(0.0,rates.added(200,-220),0.001)
        val weeks=pricedWeeks(listOf(1200,1100,300).map { mapOf(rice to it) },settings)
        assertEquals(listOf(1200,0,100),weeks.map { it.getValue(rice) })
        assertEquals(49.80,weeks.sumOf { basketCost(it,settings) },0.001)
    }

    @Test fun everyFoodHasTraceableEstimateAndCheckoutAgreesWithPlanner(){
        assertEquals(PantryItem.entries.toSet(),offers.keys)
        for((food,rows) in offers){
            assertTrue(rows.all { it.url.startsWith("https://") && it.usable>0 && it.czk>0 && it.source.isNotBlank() })
            for(g in listOf(0,100,201,800,2500)){
                val expected=rows.minOf { kotlin.math.ceil(g.toDouble()/it.usable)*it.czk }
                assertEquals(expected,basketCost(mapOf(food to g),settings),0.001)
                assertEquals(expected,rows.map { it.pack }.checkout(g),0.001)
            }
        }
        val packs=listOf(Pack(500,75.0),Pack(200,40.0))
        assertEquals(40.0,packs.checkout(100),0.001)
        assertEquals(75.0,packs.checkout(201),0.001)
    }
}
