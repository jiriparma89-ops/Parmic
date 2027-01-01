package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ValueMenuTest {
    private val today=LocalDate.of(2028,2,20)

    @Test fun economicalLunchesAreCookableAndFilteredBeforeSwapping() {
        val plan=WeekPlan(today,emptyMap<String,String>(),hasProfile=true,shifts=mapOf(today to "R"))
        val choices=plan.options(MealSlot.LUNCH).map { it.dish }
        for(dish in valueMains) {
            assertTrue(dish in choices && dish.canPackTwice())
            assertTrue(dish.grams.values.sum() in 350..535)
            assertTrue(DinnerBatch(dish).kcal in 460..700)
            assertTrue("https://" in dish.inspiration)
            val batch=LunchPrep(today,DinnerBatch(dish)).cooking
            assertEquals(2,batch.portions)
            assertEquals(dish.grams.mapValues { it.value*2 },shoppingList(listOf(batch),emptyMap()))
            val blocked=dish.grams.keys.first()
            val restricted=WeekPlan(today,emptyMap<String,String>(),hasProfile=true,excluded={setOf(blocked)})
            assertFalse(restricted.options(MealSlot.DINNER).any { it.dish==dish })
        }
    }

    @Test fun learningFromTasteIsGradualBoundedAndReversible() {
        val dish=Dinner.VALUE_LENTIL_PASTA
        fun feedback(n:Int,reason:MealReason)=(0 until n).fold("") { raw,index ->
            recordOpinion(raw,Opinion(today.minusDays(index.toLong()),dish,reason))
        }
        fun score(n:Int,reason:MealReason)=opinionScores(feedback(n,reason),today)[dish]?.mealBonus(DinnerBatch(dish),true) ?: 0
        for(reason in listOf(MealReason.LIKE,MealReason.TASTE)) {
            assertEquals(0,score(1,reason))
            assertTrue(kotlin.math.abs(score(4,reason))>kotlin.math.abs(score(2,reason)))
            assertEquals(score(5,reason),score(8,reason))
            val revised=recordOpinion(feedback(5,reason),Opinion(today,dish,MealReason.TIME))
            assertNull(opinionScores(revised,today)[dish])
        }
    }
}
