package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DinnerShiftTest {
    private val day = LocalDate.of(2026,12,31)
    private val next = day.plusDays(1)
    private val target = DailyGoal(GoalKind.MAINTAIN,1800)
    private fun plan(shift: String) = WeekPlan(day, mapOf("days" to 2),
        shifts = mapOf(day to shift), withSnack = true)

    @Test fun packedLunchOrDinnerAndHomeMealsFollowConfirmedShift() {
        val packed = setOf(Dinner.SALAD,Dinner.SHIFT_BOX,Dinner.EGG_SALAD)
        for ((shift,slot) in listOf("R" to MealSlot.LUNCH,"N" to MealSlot.DINNER)) {
            val p = plan(shift)
            val suggested = p.suggest(day,target)!!
            assertEquals(listOf(0,1,2,3),suggested.keys.map { it.diaryIndex })
            assertTrue(suggested.getValue(slot).dish in packed)
            assertTrue(suggested.values.sumOf { it.kcal } <= 1800)
            assertEquals(packed,p.options(slot,day).map { it.dish }.toSet())
        }
        assertTrue(plan("SD").schedule(day).contains("14"))
        assertEquals(plan("D").options(MealSlot.LUNCH),plan("V").options(MealSlot.LUNCH))
        assertTrue(plan("").schedule(day).contains("nezadaná"))
    }

    @Test fun loggedSnackIsNotSuggestedAgainAndGoalChangeResizesMeals() {
        val eaten = MealIntake.read(day,"""[{"day":"$day","meal":"Svačina","kcal":300}]""",withSnack=true)
        val p = WeekPlan(day,mapOf("days" to 2),eaten,withSnack=true)
        val a = p.suggest(day,target)!!
        assertFalse(MealSlot.SNACK in a)
        assertTrue(a.values.sumOf { it.kcal } in 1..1500)
        val b = p.suggest(day,target.copy(kcal=2100))!!
        assertTrue(b.values.sumOf { it.kcal } in 1..1800)
        assertTrue(b.values.all { it.perPlate==it.dish.grams })
        val reduced=p.suggest(day,target.copy(kcal=1260))!!
        assertTrue(reduced.values.sumOf { it.kcal } < b.values.sumOf { it.kcal })
        assertFalse(MealSlot.SNACK in reduced)
        assertTrue(MealSlot.SNACK in p.pending(next))
    }

    @Test fun twoDayDraftPreservesPortionsAndDoesNotDeductStockTwice() {
        val p = plan("V")
        val slot = MealSlot.LUNCH
        p[day][slot] = DinnerBatch(Dinner.LENTIL_EGG,2)
        p[next][slot] = DinnerBatch(Dinner.SALAD,3)
        p.stock[PantryItem.LENTILS] = 100
        val before = p.savedMeals()
        val second = p.nextDayBatch(day,slot)!!
        val shopping = p.missingAfterSwap(next,slot,second)
        assertEquals(before,p.savedMeals())
        assertEquals(3,second.portions)
        assertEquals(1000,shopping[PantryItem.LENTILS])
        p[next][slot] = second
        assertEquals(shopping,p.missing())
        assertEquals(second,DinnerBatch.decode(p.savedMeals().getValue(slot.key(next))))
        assertNull(p.nextDayBatch(next,slot))
        assertEquals(100,p.stock[PantryItem.LENTILS])
    }
}
