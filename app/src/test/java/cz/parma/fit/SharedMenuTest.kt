package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class SharedMenuTest {
    private val start = LocalDate.of(2027,1,1)
    private val next = start.plusDays(1)
    private val profile = CoreProfile(95.0,85.0,start.plusDays(200),40,180,true,1,60,setOf(PantryItem.EGG),noExtras=true)
    private val diary = """[{"day":"$start","time":"06:35","meal":"Snídaně","kcal":450},{"day":"$next","time":"02:05","meal":"Svačina","kcal":210}]"""
    private val base = mapOf("profile.$start" to profile.encode(),"dailyGoal.$start" to "LOSE:1900",
        "foods" to diary,"shifts" to """{"$start":"R","$next":"SD"}""")
    private val changed = base + ("profile.$start" to profile.copy(targetKg=90.0).encode())
    private val nights = changed + ("shifts" to """{"$start":"N","$next":"N2"}""")
    private val stock = mapOf("RICE" to 2500,"CHICKPEAS" to 1800,"TOMATO" to 1500)

    @Test fun compareSameMonth() {
        val scenarios = listOf(base,changed,nights,nights)
        val results = scenarios.mapIndexed { index, settings ->
            val kitchen = if (index == 3) stock else emptyMap()
            val meals = monthMeals(start,settings,kitchen)
            assertEquals((0L..29L).map(start::plusDays),meals.keys.toList())
            assertFalse(MealSlot.BREAKFAST in meals.getValue(start))
            assertFalse(MealSlot.SNACK in meals.getValue(next))
            val inventory = PantryItem.entries.associateWith { kitchen[it.name] ?: 0 }
            val missing = shoppingList(meals.values.flatMap { it.values },inventory)
            assertFalse(PantryItem.EGG in missing)
            println("SCENARIO $index • nákup ${missing.values.sum()} g")
            for ((day,plates) in meals) {
                val auto = energyPlan(day,settings)!!.kcal
                assertNull(profileOn(day,settings)!!.manual)
                assertEquals(auto,DailyGoal.on(day,settings)!!.kcal)
                assertEquals(if (index == 0) 2200 else 2393,auto)
                val eaten = MealIntake.read(day,diary,true)!!
                assertEquals(4-eaten.recorded.size,plates.size)
                assertTrue(plates.values.all { PantryItem.EGG !in it.perPlate })
                val total = plates.values.sumOf { it.kcal }
                assertTrue(total + eaten.kcal <= auto)
                println("DAY $day | $auto | ${eaten.kcal} | $total | " +
                    plates.entries.joinToString(" • ") { (slot,b) ->
                        "${slot.label} – ${b.dish.label} ${b.perPlate.values.sum()} g (${b.kcal} kcal)"
                    })
                if (day == start) plates.values.forEach { println("PORTION ${it.dish.label} – " +
                    it.perPlate.entries.joinToString { (item,g) -> "${item.label} $g g" }) }
            }
            assertEquals(diary,settings["foods"])
            meals to missing
        }
        assertNotEquals(results[0].first[start],results[1].first[start])
        // A shift needs a portable meal, not a particular recipe identifier.
        val lunch=results[1].first.getValue(start).getValue(MealSlot.LUNCH)
        val night=results[2].first.getValue(start)
        for (box in listOf(lunch,night.getValue(MealSlot.DINNER))) {
            assertTrue(box.dish in extraDishes(MealSlot.LUNCH,true) ||
                box.dish in setOf(Dinner.SHIFT_BOX,Dinner.SALAD,Dinner.LENTIL_RICE_BOX,Dinner.POTATO_BOX))
            assertTrue("chlad" in box.dish.method)
            assertTrue(box.perPlate.values.sum()<=580)
        }
        assertNotEquals(results[1].first,results[2].first)
        assertNotEquals(night.getValue(MealSlot.LUNCH).dish,night.getValue(MealSlot.DINNER).dish)
        val remaining=2393-450-night.values.sumOf { it.kcal }
        val bonus=profileOn(start,nights)!!.optionalSnack(night,2393,450)
        assertTrue(remaining-(bonus?.kcal ?: 0) in 0..150)
        assertTrue(bonus==null || PantryItem.EGG !in bonus.perPlate)
        assertNotEquals(results[2].second,results[3].second)
        assertTrue(results[3].second.values.sum() < results[2].second.values.sum())
    }

    @Test fun swapsCopiesAndShoppingUseDestinationProfile() {
        val settings = nights
        val plan = WeekPlan(start,stock,withSnack=true,horizon=30,
            datedIntake=MealIntake.period((0L..29L).map(start::plusDays),diary),
            excluded={ profileOn(it,settings)?.excluded })
        plan.length=30
        monthMeals(start,settings,stock).forEach { (day,meals) -> plan[day].putAll(meals) }
        val slot = MealSlot.DINNER
        val replacements = plan.replacementOptions(start,slot,DailyGoal.on(start,settings))
        assertTrue(replacements.isNotEmpty())
        for ((batch,_) in replacements) {
            assertFalse(PantryItem.EGG in batch.perPlate)
            assertFalse(PantryItem.EGG in plan.missingAfterSwap(start,slot,batch))
        }
        plan[start][slot]=replacements.first().first
        plan[next][slot]=requireNotNull(plan.nextDayBatch(start,slot))
        assertFalse(PantryItem.EGG in plan[next].getValue(slot).perPlate)
        assertFalse(PantryItem.EGG in plan.missing())
        val bad = DinnerBatch(Dinner.EGG_SALAD)
        assertThrows(IllegalArgumentException::class.java) { plan.missingAfterSwap(start,slot,bad) }
        val later = settings + ("profile.$start" to profile.copy(excluded=emptySet()).encode()) +
            ("profile.$next" to profile.encode())
        val transition = WeekPlan(start,stock,excluded={ profileOn(it,later)?.excluded })
        transition[start][slot]=bad
        assertTrue(transition.permits(start,bad))
        assertNull(transition.nextDayBatch(start,slot))
        assertEquals(diary,settings["foods"])
    }
}
