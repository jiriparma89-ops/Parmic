package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class SwapAmountsTest {
    @Test fun replacementShowsOnePortionAndMissingBatchNotTheWholeCart() {
        val today = LocalDate.of(2028, 2, 1)
        val week = WeekPlan(today, emptyMap<String, String>())
        val slot = MealSlot.LUNCH
        week[today][slot] = week[today].getValue(slot).copy(portions = 3)
        val (batch, shortage) = week.replacementOptions(today, slot).first()
        val grams = batch.perPlate.values.sum()
        assertEquals(grams * 3, shortage)
        assertTrue(week.missingAfterSwap(today, slot, batch).values.sum() > shortage)
        val label = batch.swapAmounts(shortage)
        assertTrue("1 porce • $grams g ≈ ${batch.kcal} kcal" in label)
        assertTrue("chybí $shortage g na celou dávku (3 × $grams g)" in label)
        val single = batch.copy(portions = 1)
        assertTrue("chybí 35 g na tuto porci" in single.swapAmounts(35))
        assertTrue("zásoby stačí na tuto porci" in single.swapAmounts(0))
    }
}
