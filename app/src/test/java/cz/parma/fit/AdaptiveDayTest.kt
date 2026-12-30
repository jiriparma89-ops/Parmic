package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class AdaptiveDayTest {
    private val today = LocalDate.of(2026,12,31)
    private val tomorrow = today.plusDays(1)
    private val zone = ZoneId.of("Europe/Prague")
    private val goal = DailyGoal(GoalKind.MAINTAIN,2800)

    @Test fun backupPromptRequiresConsentRealChangesAndCooldown() {
        assertFalse(reminderDue(false,15,today,null))
        assertFalse(reminderDue(true,2,today,null))
        assertTrue(reminderDue(true,3,today,null))
        assertFalse(reminderDue(true,20,today,today.minusDays(6).toEpochDay()))
        assertTrue(reminderDue(true,3,today,today.minusDays(7).toEpochDay()))
    }

    @Test fun packingOverNewYearRespectsBothBudgetsAndDoesNotMutateDraft() {
        for ((codes,slot) in listOf(("R" to "R2") to MealSlot.LUNCH, ("N" to "N2") to MealSlot.DINNER,
            ("SD" to "SD") to MealSlot.SNACK)) {
            val shifts = mapOf(today to codes.first,tomorrow to codes.second)
            val plan = WeekPlan(today,mapOf("days" to 2),shifts=shifts,withSnack=true)
            plan[tomorrow][slot] = plan[tomorrow].getValue(slot).copy(portions=2)
            val before = plan.savedMeals()
            val prep = requireNotNull(plan.shiftPrep(shifts) { goal })
            assertEquals(slot,prep.slot)
            assertEquals(3,prep.portions)
            assertEquals(before,plan.savedMeals())
            assertEquals(1,prep.boxes.values.map { it.dish }.distinct().size)
            assertNull(plan.shiftPrep(shifts) { if (it == today) goal else goal.copy(kcal=1) })
            prep.boxes.forEach { (day,box) ->
                assertTrue(box.kcal <= requireNotNull(plan.replacementBudget(day,slot,goal)))
                plan[day][slot] = box
            }
            assertEquals(prep.missing,plan.missing())
        }
    }

    @Test fun noPrepOverLoggedMealsOrOnDifferentShifts() {
        val shifts = mapOf(today to "R", tomorrow to "R")
        val plan = WeekPlan(today,mapOf("days" to 2),MealIntake(200,setOf(MealSlot.LUNCH)),shifts,true)
        assertNull(plan.shiftPrep(shifts) { goal })
        val other = shifts + (tomorrow to "N")
        assertNull(WeekPlan(today,mapOf("days" to 2),shifts=other).shiftPrep(other) { goal })
    }

    @Test fun repeatedStrainOnMatchingRoutinesLightensOnlyUnstartedPlan() {
        val history = CoachHistory(emptyMap(),mapOf(today.minusDays(9) to 400L))
        val data = CoachActivity(LocalTime.NOON,false,CoachSleep(480,"test"),history=history)
        fun recommend(windows: List<TrainingWindow>) =
            coachForToday(today,LocalTime.NOON,zone,"V","V",GoalKind.FITNESS,
                data.copy(confirmedWindows=windows),false,CoachRecovery(),null,emptyList()) {
                if (it == "response.${today.minusDays(17)}.energy") "LOW" else null
            }
        val original = recommend(emptyList()).plan
        val started = GuidedSession.start(original,today,0)
        fun timer(age: Long, plan: GuidedPlan = original, hour: Int = 10): TrainingWindow {
            val day = today.minusDays(age)
            val start = day.atTime(hour,0).atZone(zone).toInstant()
            return TrainingWindow(GuidedSession.start(plan,day,0,startedAt=start.toEpochMilli()),
                start,start.plusSeconds(plan.totalSeconds.toLong()))
        }
        val first = timer(10)
        val second = timer(18)
        assertEquals(original,recommend(listOf(first)).plan)
        assertEquals(original,recommend(listOf(first,second,timer(18,hour=15))).plan)
        assertEquals(original,recommend(listOf(first,timer(18,original.copy(focus=null)))).plan)
        val adjusted = recommend(listOf(first,second))
        assertEquals(720,adjusted.plan.totalSeconds)
        assertTrue(adjusted.plan.activeRecovery)
        assertTrue(adjusted.explanation.orEmpty().contains("podobné sestavě"))
        assertEquals(original,started.plan)
    }
}
