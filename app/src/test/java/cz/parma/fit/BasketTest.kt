package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class BasketTest {
    private val a=PantryItem.CHICKEN
    private val b=PantryItem.TURKEY
    private val settings=mapOf("grocery.week" to "900",
        "grocery.pack.CHICKEN" to "500","grocery.cost.CHICKEN" to "75",
        "grocery.pack.TURKEY" to "200","grocery.cost.TURKEY" to "40")
    @Test fun checkoutRatherThanPricePerKilo() {
        val choices=listOf(a,b)
        assertEquals(75.0,basketCost(mapOf(a to 100),settings),0.001)
        assertEquals(40.0,basketCost(mapOf(b to 100),settings),0.001)
        fun pick(grams:Int,prior:Int)=choices.minBy {
            it.pack(settings)!!.extraCost(grams,if(it==a)prior else 0)
        }
        assertEquals(b,pick(100,0))
        assertEquals(a,pick(100,400))
        assertEquals(b,pick(100,401))
        assertEquals(a,pick(300,0))
        assertNull(a.pack(settings-"grocery.cost.CHICKEN"))
    }
    @Test fun batchStockExpiryAndWeeklyBoundary(){
        val start=LocalDate.of(2028,4,10)
        val week=WeekPlan(start,mapOf("CHICKEN" to 100,"expires.CHICKEN" to start.toString()),horizon=8)
        week.length=8
        val batch=DinnerBatch(Dinner.CHICKEN_PASTA).let { it.copy(perPlate=it.perPlate+(a to 100)) }
        val menus=listOf(0L,1L,2L,7L).associate { start.plusDays(it) to mapOf(MealSlot.LUNCH to batch) }
        val baskets=week.baskets(menus)
        assertEquals(listOf(200,100),baskets.map { it[a] })
        assertEquals(150.0,baskets.sumOf { basketCost(mapOf(a to it.getValue(a)),settings) },0.001)
        assertEquals(200,week.baskets(menus-start).first()[a])
        assertEquals(100,week.stock[a])
    }
}
