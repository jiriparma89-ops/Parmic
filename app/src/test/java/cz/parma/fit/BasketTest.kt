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

    @Test fun wholeWeekDoesNotChangeTodayOrBreakLunchPrep(){
        val first=LocalDate.of(2028,4,10)
        val person=CoreProfile(92.0,84.0,first.plusDays(200),43,175,true,1,60,emptySet())
        val prefs=settings+("profile.$first" to person.encode())
        val days=(0L..6L).map(first::plusDays)
        val empty=emptyMap<String,Int>()
        val week=monthMeals(first,prefs,empty,count=7)
        assertEquals(plannedMeals(first,prefs,empty),week[first])
        assertTrue(lunchPreps(days){week.getValue(it)[MealSlot.LUNCH]}.isNotEmpty())
        val planner=WeekPlan(first,empty,withSnack=true,hasProfile=true)
        planner.length=7
        for((date,menu) in week){
            assertEquals(4,menu.size)
            assertTrue(menu.values.sumOf { it.kcal }<=energyPlan(date,prefs)!!.kcal)
            planner[date].putAll(menu)
        }
        val bill=planner.weeklyCosts(prefs).single()
        val proposals=planner.cheaperMeals(prefs)
        for(change in proposals){
            val changed=week+(change.date to (week.getValue(change.date)+(change.slot to change.next)))
            val newCost=basketCost(planner.baskets(changed).single(),prefs)
            assertEquals(newCost,change.after,0.001)
            assertTrue(newCost<bill)
            assertNotEquals(MealSlot.LUNCH,change.slot)
        }
        assertEquals(bill,planner.weeklyCosts(prefs).single(),0.001)
    }
}
