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
        assertEquals(22.90+114.90+79.90+169.90,bills[0],0.001)
        assertEquals(114.90+79.90,bills[1],0.001)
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
        assertEquals(29.90,basketCost(mapOf(item to 201),settings),0.001)
        assertEquals(12.0,basketCost(mapOf(item to 100),mapOf("grocery.RICE" to "120")),0.001)
        assertTrue(shelf.values.all { it.url.startsWith("https://") && it.usable>0 && it.czk>0 })
    }
}
