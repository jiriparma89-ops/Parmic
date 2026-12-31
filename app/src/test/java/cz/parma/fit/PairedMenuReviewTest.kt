package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PairedMenuReviewTest {
    private val today=LocalDate.of(2028,4,10)
    private val first=today.plusDays(1)
    private val second=first.plusDays(1)
    private val person=CoreProfile(92.0,84.0,today.plusDays(200),43,175,true,1,60,emptySet())
    private val settings=mapOf("profile.$today" to person.encode())
    private val training=mapOf(first to 60,second to 0)
    private val repeated=mapOf(
        MealSlot.BREAKFAST to DinnerBatch(Dinner.AM_SALMON_BUCKWHEAT),
        MealSlot.SNACK to DinnerBatch(Dinner.SN_SALMON_CUCUMBER),
        MealSlot.LUNCH to DinnerBatch(Dinner.MAIN_SALMON_PASTA),
        MealSlot.DINNER to DinnerBatch(Dinner.SALMON_POTATO)
    )
    private fun draft(saved:Map<String,String> = emptyMap()) =
        WeekPlan(today,saved,withSnack=true,hasProfile=true,excluded={person.blocked})

    @Test fun replaceRepetitivePairButBalanceEachDay() {
        val (left,right)=requireNotNull(draft().refinePair(first,repeated,repeated,settings,training,emptyList(),emptyMap()))
        assertEquals(left[MealSlot.LUNCH],right[MealSlot.LUNCH])
        assertNotEquals(repeated[MealSlot.LUNCH],left[MealSlot.LUNCH])
        assertTrue((left.values+right.values).count { PantryItem.SALMON in it.perPlate }<4)
        for ((date,menu) in listOf(first to left,second to right)) {
            val goal=requireNotNull(energyPlan(date,settings))
            assertTrue(menu.values.sumOf { it.kcal } in goal.kcal*9/10..goal.kcal)
            assertEquals(4,menu.size)
        }
    }

    @Test fun neverRewriteSavedOrAlreadyDisplayedDayToImprovePair() {
        val saved=mapOf(MealSlot.DINNER.key(second) to repeated.getValue(MealSlot.DINNER).encode())
        assertNull(draft(saved).refinePair(first,repeated,repeated,settings,training,emptyList(),emptyMap()))
        assertNull(draft().refinePair(today,repeated,repeated,settings,training,emptyList(),emptyMap()))
    }
}
