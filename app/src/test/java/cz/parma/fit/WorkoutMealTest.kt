package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class WorkoutMealTest {
    private val zone = ZoneOffset.UTC
    private val day = LocalDate.of(2026,12,26)
    private val end = day.atTime(16, 5).toInstant(zone)
    private val now = end.plusSeconds(1800)
    private val eaten = MealIntake(1250,setOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK))
    private fun record(finish: Instant = end) = CoachRecord(
        WorkoutSession(finish.minusSeconds(2400), finish, 1, GARMIN_ORIGIN),emptyList(),true)
    private fun snapshot(vararg rows: CoachRecord) =
        CoachActivity(LocalTime.of(16,35),true,records = rows.toList())

    @Test fun delayedGarminPrioritizesPackedNightDinnerWithinBudgetOnce() {
        val noMatch = workoutMeal(day,now,zone,"N", emptyMap<String,String>(),null,eaten,null)
        assertNull(noMatch)
        val choice = workoutMeal(day,now,zone,"N",emptyMap<String,String>(),
            snapshot(record(),record()),eaten,null)!!
        assertEquals(MealSlot.DINNER,choice.slot)
        assertTrue(choice.packed)
        val week = WeekPlan(day,mapOf("days" to 3),eaten,mapOf(day to "N"),true,choice)
        val before = week.savedMeals()
        val target = DailyGoal(GoalKind.MAINTAIN,1800)
        val meal = week.suggest(day,target)!!.values.single()
        assertTrue(meal.dish in choice.choices)
        assertEquals(meal.dish.grams,meal.perPlate)
        assertTrue(meal.kcal in 400..550)
        assertTrue(meal.protein > 0 && meal.carbs > 0)
        assertNull(week.suggest(day,target.copy(kcal = 1250)))
        assertNull(week.afterWorkout(day.plusDays(1)))
        assertEquals(before,week.savedMeals())
    }

    @Test fun noPostWorkoutProposalForStaleFutureRunningOrAlreadyFed() {
        fun suggestion(row: CoachRecord, foods: String = "[]", sessions: Map<String,String> = emptyMap()) =
            workoutMeal(day,now,zone,"N",sessions,snapshot(row),eaten,foods)
        assertNull(suggestion(record(now.minusSeconds(10801))))
        assertNull(suggestion(record(now.plusSeconds(1))))
        assertNull(suggestion(record().copy(completed=false)))
        assertNull(suggestion(record(), sessions=mapOf("running" to "pending")))
        assertNull(suggestion(record(), """[{"day":"$day","time":"16:20"}]"""))
        assertNull(suggestion(record(), """[{"day":"$day"}]"""))
        assertNotNull(suggestion(record(), """[{"day":"$day","time":"13:15"}]"""))
    }

    @Test fun localTimerAndImportedCopyUseSameSingleSnackOnFreeDay() {
        val id = end.minusSeconds(2400).toEpochMilli()
        val plan = GuidedPlan("Kolo",listOf(GuidedStep("Kolo",2400,"Volně")),"", CoachMode.BIKE)
        val timer = GuidedSession.start(plan,day,0L,startedAt=id)
        val settings = mapOf("session.$id" to timer.encode(),"ended.$id" to end.toEpochMilli())
        fun choice(activity: CoachActivity?) = workoutMeal(day,now,zone,"V",settings,activity,
            MealIntake(700,setOf(MealSlot.BREAKFAST,MealSlot.LUNCH)),null)
        val snack = choice(null)!!
        assertFalse(snack.packed)
        assertEquals(MealSlot.SNACK,snack.slot)
        assertEquals(snack,choice(snapshot(record())))
        assertEquals(snack,choice(snapshot(record(),record())))
    }

    @Test fun workoutRecipesPreservePortionMacrosAndShopping() {
        for ((dish,kcal) in listOf(Dinner.EGG_ROLL to 267,Dinner.BANANA_CUP to 281,
            Dinner.LENTIL_BOX to 491,Dinner.TRAINING_RICE to 505)) {
            val batch = DinnerBatch(dish,2)
            assertEquals(kcal,batch.kcal)
            assertEquals(batch,DinnerBatch.decode(batch.encode()))
            assertEquals(dish.grams,shoppingList(listOf(batch),dish.grams))
        }
    }
}
