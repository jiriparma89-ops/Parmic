package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class MealFeedbackTest {
    private val date=LocalDate.of(2028,4,10)
    private val profile=CoreProfile(92.0,84.0,date.plusDays(200),43,175,true,1,60,emptySet())
    private val settings=mapOf("profile.$date" to profile.encode())
    private fun plan(raw:String)=plannedMeals(date,settings+(mealFeedbackKey to raw),emptyMap<String,String>())
    @Test fun noSilentBanAndResetRestoresMenu(){
        val initial=plan("")
        val dish=initial.getValue(MealSlot.BREAKFAST).dish
        val opinion=Opinion(date,dish,MealReason.TASTE)
        val once=recordOpinion("",opinion)
        assertEquals(initial,plan(recordOpinion(once,opinion)))
        val twice=recordOpinion(once,opinion.copy(date=date.minusDays(1)))
        val changed=plan(twice)
        assertEquals(4,changed.size)
        assertNotEquals(dish,changed.getValue(MealSlot.BREAKFAST).dish)
        println("Model • ${dish.label} → ${changed.getValue(MealSlot.BREAKFAST).dish.label}")
        assertEquals(initial,plan(recordOpinion(twice,opinion.copy(reason=MealReason.LIKE))))
        assertTrue(opinionScores(twice,date.plusDays(56)).isEmpty())
        assertTrue(opinionScores(twice,date.minusDays(1)).isEmpty())
        assertEquals(initial,plan(""))
    }
    @Test fun inventoryAndAllergiesAlwaysTakePriority(){
        val dish=plan("").getValue(MealSlot.LUNCH).dish
        fun repeated(reason:MealReason)=(0L..1L).fold("") { raw,n ->
            recordOpinion(raw,Opinion(date.minusDays(n),dish,reason))
        }
        val stock=repeated(MealReason.STOCK)
        val signal=opinionScores(stock,date).getValue(dish)
        assertTrue(signal.mealBonus(DinnerBatch(dish),true)<0)
        assertEquals(0,signal.mealBonus(DinnerBatch(dish),false))
        assertTrue(opinionScores(stock,date.plusDays(7)).isEmpty())
        val banned=dish.grams.keys.first()
        val p=profile.copy(excluded=setOf(banned))
        val data=mapOf("profile.$date" to p.encode(),mealFeedbackKey to repeated(MealReason.LIKE))
        val plates=plannedMeals(date,data,emptyMap<String,String>())
        assertTrue(plates.isNotEmpty())
        assertTrue(plates.values.none { banned in it.perPlate })
    }
}
