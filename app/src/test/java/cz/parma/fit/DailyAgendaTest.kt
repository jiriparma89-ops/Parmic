package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class DailyAgendaTest {
    private val winter = LocalDate.of(2026,12,26)
    private val morning = LocalTime.of(7,0)
    private val zone = ZoneOffset.UTC
    private fun agenda(day: LocalDate = winter, now: LocalTime = morning, shift: String = "V",
        prev: String = "V", busy: Boolean = false, steps: Long? = null, available: Int? = null,
        guided: Map<String,String> = emptyMap(), prefs: Map<String,String> = emptyMap(),
        activity: CoachActivity? = null): DailyAgenda {
        val plan = dailyAdvice(now,shift,prev,GoalKind.FITNESS,activity,false,false,today = day)
        return dailyAgenda(day,now,shift,prev,CoachResult(plan),activity,prefs,guided,busy,steps,available,zone=zone)
    }

    @Test fun freeDayAndGardenNeverClaimWorkByDateOrStepsAlone() {
        val summer = winter.minusMonths(6)
        assertTrue("zimním" in agenda().detail)
        assertTrue("10:00" in agenda(shift="D").headline)
        assertTrue("Pokud" in agenda(summer).detail)
        assertFalse("náročný" in agenda(summer,steps=16000).headline)
        val work = agenda(summer,busy=true,steps=16000)
        assertTrue("náročný" in work.headline)
        assertTrue("Kroky • 16000" in work.detail)
        assertTrue("Aktivity v Health Connect • data nedostupná" in work.detail)
        assertTrue("bez ověřeného údaje" in work.detail)
        assertTrue("nevejde" in agenda(available=4).headline)
    }

    @Test fun shortShiftNightAndRecoveryRespectSleep() {
        assertTrue("15:00" in agenda(shift="SD").headline)
        val night = agenda(shift="N2", now=LocalTime.of(20,0))
        assertTrue("22:00 do práce" in night.detail)
        assertTrue("Po noční bude mít přednost spánek" in night.detail)
        assertTrue("Po probuzení" in agenda(prev="N").detail)
        assertFalse("10:00" in agenda(prev="N").headline)
    }

    @Test fun lateBikeImportAndOverlappingCopyDoNotChangeRunningWorkoutOrFood() {
        val time = LocalTime.of(20,0)
        val start = winter.atTime(18,30).toInstant(zone)
        val ride = WorkoutSession(start,start.plusSeconds(2400),Session.EXERCISE_TYPE_BIKING,GARMIN_ORIGIN)
        val copy = ride.copy(start = start.plusSeconds(600),source = "other")
        val activity = CoachActivity(time,true,records = listOf(ride,ride,copy).map { CoachRecord(it,emptyList(),true) })
        val settings = mapOf("running" to "preserve")
        val before = agenda(now=time,guided=settings)
        val after = agenda(now=time,guided=settings,activity=activity)
        assertEquals(before.headline,after.headline)
        assertTrue("40 min • Kolo" in after.detail)
        assertTrue("Jídlo • bez záznamu" in after.detail)
        assertTrue("ZÍTRA" in after.detail)
    }

    @Test fun goalAndLoggedMealStaySeparateFromSuggestedMeals() {
        val prefs = mapOf("dailyGoal.$winter" to "FITNESS:2100",
            "foods" to """[{"day":"$winter","meal":"Snídaně","kcal":320}]""")
        val report = agenda(prefs=prefs)
        assertTrue("cíl 2100 kcal" in report.detail)
        assertTrue("Snídaně • zapsáno" in report.detail)
        assertTrue("zapsáno 320 kcal" in report.detail)
        assertTrue("deník nelze ověřit" in agenda(prefs = mapOf("foods" to "{")).detail)
        assertTrue("ověř" in agenda(guided = mapOf("observedDay" to winter.toString())).headline)
    }
}
