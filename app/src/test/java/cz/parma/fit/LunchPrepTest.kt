package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class LunchPrepTest {
    private val first=LocalDate.of(2028,4,10)
    private val dates=(0L..6L).map(first::plusDays)
    private val lunch=MealSlot.LUNCH
    private val person=CoreProfile(92.0,84.0,first.plusDays(200),43,175,true,1,60,emptySet())
    private val settings=mapOf("profile.$first" to person.encode(),
        "shifts" to org.json.JSONObject(dates.zip(listOf("V","R","R","SD","V","N","V")).associate { it.first.toString() to it.second }).toString())

    @Test fun cookOnceAndBalanceEachDay() {
        val stock=mapOf("CHICKEN" to 100,"POTATO" to 260)
        val week=monthMeals(first,settings,stock,training=mapOf(first to 60, dates[4] to 40),count=7)
        val pairs=lunchPreps(dates) { week.getValue(it)[lunch] }
        val menus=week.map { (day,slots) ->
            assertEquals(4,slots.size)
            val plates=slots.values
            val kcal=plates.sumOf { it.kcal }
            val target=energyPlan(day,settings)!!
            println("$day $kcal kcal B${plates.sumOf { it.protein }} S${plates.sumOf { it.carbs }} T${plates.sumOf { it.fat }} "+plates.joinToString { it.dish.label })
            assertTrue("$day $kcal",kcal in target.kcal*9/10..target.kcal)
            assertTrue(plates.all { it.portions==1 && it.perPlate.values.sum()<=580 })
            assertTrue(plates.sumOf { it.protein }>=target.protein*3/4)
            // This complete fixture used to return a 331 g carbohydrate day.
            // These are regression bounds on this menu, not dietary limits.
            assertTrue(plates.sumOf { it.carbs }<=target.carbs*115/100)
            assertTrue(plates.sumOf { it.fat }>=target.fat*3/4)
            slots.mapValues { it.value.dish }
        }
        assertEquals(7,menus.distinct().size)
        assertEquals(6,pairs.size)
        val cooked=week.flatMap { (day,slots) ->
            slots.filterKeys { it!=lunch || day !in pairs }.values + listOfNotNull(pairs[day]?.takeIf { it.first==day }?.cooking)
        }
        val inventory=stock.mapKeys { PantryItem.valueOf(it.key) }
        assertEquals(shoppingList(cooked,inventory),datedShopping(week.mapValues { it.value.values.toList() },inventory,emptyMap()))
        for(prep in pairs.values.distinct()) {
            assertFalse(PantryItem.RICE in prep.portion.perPlate)
            assertTrue(prep.detail(prep.first).contains("Celá dávka • 2 ×"))
            assertTrue(prep.detail(prep.first.plusDays(1)).contains("48 hodin"))
        }
    }

    @Test fun dontOverrideRecordedLunchOrNewRestriction() {
        val tomorrow=dates[1]
        val diary=mapOf(first to MealIntake(0,emptySet()),tomorrow to MealIntake(600,setOf(lunch)))
        val week=monthMeals(first,settings,emptyMap<String,String>(),intake=diary,count=2)
        assertFalse(lunch in week.getValue(tomorrow))
        val old=week.getValue(first).getValue(lunch)
        val changed=settings+("profile.$tomorrow" to person.copy(excluded=old.perPlate.keys).encode())
        val next=monthMeals(first,changed,emptyMap<String,String>(),count=2)
        assertTrue(next.getValue(tomorrow).values.none { b -> b.perPlate.keys.any { it in old.perPlate } })
        assertTrue(lunchPreps(next.keys.toList()){next.getValue(it)[lunch]}.isEmpty())
    }

    @Test fun savedLunchAndSmallerBudgetWinOverRepeating() {
        val tomorrow=dates[1]
        val saved=DinnerBatch(Dinner.CHICKEN_PASTA)
        val old=mapOf(lunch.key(tomorrow) to saved.encode())
        val menu=monthMeals(first,settings,old,count=2)
        assertEquals(saved,menu.getValue(tomorrow)[lunch])
        assertEquals(saved.encode(),old.values.single())
        val recorded=MealIntake(2000,setOf(MealSlot.BREAKFAST,MealSlot.SNACK,MealSlot.DINNER))
        val smaller=monthMeals(first,settings,emptyMap<String,String>(),
            intake=mapOf(first to MealIntake(0,emptySet()),tomorrow to recorded),count=2)
        assertTrue(smaller.getValue(tomorrow).values.sumOf { it.kcal }<=178)
        assertTrue(lunchPreps(dates.take(2)){smaller.getValue(it)[lunch]}.isEmpty())
    }

    @Test fun partialDayNeverClaimsCompleteMacros() {
        val row=combinedMonth(first,null,settings,emptyMap<String,String>(),emptyMap<String,String>(),null).first()
        assertTrue("Denní odhad cíle • bílkoviny 118 g" in row.menuFooter())
        val partial=row.copy(recordedKcal=450,meals=row.meals-MealSlot.BREAKFAST)
        assertTrue("jen navržené porce" in partial.menuFooter())
        assertFalse("jen navržené porce" in row.menuFooter())
    }

    @Test fun singleAndSwappedPortionsDoNotCreateAnotherBatch() {
        val plate=DinnerBatch(Dinner.CHICKEN_PASTA)
        assertEquals(6,lunchPreps(dates){plate}.size)
        assertTrue(lunchPreps(dates.take(2)){if(it==first) plate else plate.copy(portions=2)}.isEmpty())
        assertTrue(lunchPreps(dates.take(2)){if(it==first) plate else DinnerBatch(Dinner.BROCCOLI_PASTA)}.isEmpty())
        assertTrue(lunchPreps(dates){DinnerBatch(Dinner.CHICKEN_RICE)}.isEmpty())
    }
}
