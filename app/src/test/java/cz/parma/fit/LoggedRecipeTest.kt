package cz.parma.fit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LoggedRecipeTest {
    private val date=LocalDate.of(2028,4,10)
    private val dish=Dinner.VALUE_SPINACH_BAKE
    private fun row(daysAgo:Long) = JSONObject()
        .put("day",date.minusDays(daysAgo).toString())
        .put("meal",MealSlot.LUNCH.label)
        .put("name",dish.label+" (1 porce, odhad)")
        .put("kcal",DinnerBatch(dish).kcal).put("photo","")

    @Test fun countOnlyUniqueRecordedDaysAndExpireOldRows() {
        val diary=JSONArray().put(row(1)).put(row(1)).put(row(2)).put(row(56)).put(row(-1))
            .put(row(8).put("photo","content://example"))
            .put(row(9).put("portionGrams",140)).put(row(10).put("kcal",0))
            .put(row(11).put("name",dish.label)).put(row(12).put("day","invalid"))
            .put(row(13).put("meal","")).put(row(14).put("kcal","NaN"))
        val plan=WeekPlan(date,emptyMap<String,String>())
        val two=plan.knownUses(diary.toString()).getValue(dish)
        assertEquals(setOf(date.minusDays(1),date.minusDays(2)),two)
        assertEquals(0,repeatedUse(two,date))
        val three=plan.knownUses(diary.put(row(8)).toString()).getValue(dish)
        assertEquals(3,repeatedUse(three,date))
        assertEquals(0,repeatedUse(three,date.plusDays(48)))
        assertTrue(plan.knownUses("broken").isEmpty())
        assertTrue(plan.knownUses("[]").isEmpty())
    }

    @Test fun repeatedMealsCanOnlyReinforceExplicitLikes(){
        val batch=DinnerBatch(dish)
        val like=MealReason.LIKE to 2
        val dislike=MealReason.TASTE to 2
        assertEquals(24,like.mealBonus(batch,true,3)-like.mealBonus(batch,true))
        assertEquals(like.mealBonus(batch,true,5),like.mealBonus(batch,true,40))
        assertEquals(dislike.mealBonus(batch,true),dislike.mealBonus(batch,true,5))
        val prefs=CoreProfile(92.0,84.0,date.plusDays(200),43,175,true,1,60,setOf(PantryItem.SPINACH))
        val log=JSONArray().put(row(1)).put(row(2)).put(row(8)).toString()
        val data=mapOf("foods" to log,"profile.$date" to prefs.encode())
        val plain=plannedMeals(date,data-"foods",emptyMap<String,Int>())
        assertEquals(plain,plannedMeals(date,data,emptyMap<String,Int>()))
        val rated=(1L..2L).fold("") { raw,i -> recordOpinion(raw,Opinion(date.minusDays(i),dish,MealReason.LIKE)) }
        val allowed=plannedMeals(date,data+(mealFeedbackKey to rated),emptyMap<String,Int>())
        assertTrue(allowed.isNotEmpty())
        assertTrue(allowed.values.none { PantryItem.SPINACH in it.perPlate })
    }
}
