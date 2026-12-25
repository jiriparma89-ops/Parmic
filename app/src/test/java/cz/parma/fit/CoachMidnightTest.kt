package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class CoachMidnightTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026, 10, 25)
    private val midnight = day.atStartOfDay(zone).toInstant()
    private val now = day.atTime(12, 0).atZone(zone).toInstant()
    private val ride = WorkoutSession(midnight.minusSeconds(1800), midnight.plusSeconds(480),
        Session.EXERCISE_TYPE_BIKING_STATIONARY, "watch")

    private fun advice(data: CoachActivity, shift: String = "SD", previous: String = "V",
                       state: CoachRecovery = CoachRecovery(), choice: String? = null) =
        coachForToday(day, LocalTime.NOON, zone, shift, previous, null, data, false, state,
            null, emptyList()) { choice }

    @Test fun yesterdayAndTodayUseDisjointMinutesAndPulseWithConfirmation() {
        val first = WorkoutPulse(midnight.minusSeconds(1),130)
        val later = WorkoutPulse(midnight,93)
        val data = coachWeekSnapshot(now,zone,null,listOf(ride,ride),
            listOf("watch" to first, "watch" to later))!!
        assertEquals(30L, data.history!!.minutes[day.minusDays(1)])
        assertEquals(8L, data.records.single().session.minutes)
        assertEquals(listOf(later),data.records.single().pulse)
        assertNull(data.sleep)
        val result = advice(data)
        assertEquals(0L,result.credit)
        assertTrue("Aktivita začala včera" in result.plan.note)
        assertEquals(8L,advice(data,choice=result.options.single().key).credit)
    }

    @Test fun fallClockChangeAndNextDayReimportKeepActualDuration() {
        val end = day.atTime(3,30).atZone(zone).toInstant()
        val bike = ride.copy(end=end)
        val data = coachWeekSnapshot(now,zone,null,listOf(bike),emptyList())!!
        assertEquals(270L,data.records.single().session.minutes)
        val next = coachHistory(now.plusSeconds(86400),zone,listOf(bike,bike),null)
        assertEquals(mapOf(day.minusDays(1) to 30L, day to 270L),next.minutes)
        val unfinished = bike.copy(end=now.plusSeconds(5))
        val active = coachWeekSnapshot(now,zone,null,listOf(unfinished),emptyList())!!
        assertTrue(active.history!!.minutes.isEmpty())
        assertTrue(advice(active).options.isEmpty())
    }

    @Test fun safetyOverridesManualChoiceAndPriorActivityWithoutChangingTimer() {
        val empty = coachWeekSnapshot(now,zone,null,emptyList(),emptyList())!!
        val automatic = advice(empty,shift="R")
        assertEquals(480,automatic.plan.totalSeconds)
        val saved = GuidedSession.start(automatic.plan,day,1000L).encode()
        val short = SleepEntry(midnight,midnight.plusSeconds(5*3600), "watch",now)
        val data = coachWeekSnapshot(now,zone,listOf(short),listOf(ride),emptyList())!!
        val bike = CoachRecovery(mode=CoachMode.BIKE)
        assertTrue("pod 6 h" in advice(data,"R",state=bike).plan.note)
        assertTrue("Po noční" in advice(data,"R","N2",bike).plan.note)
        assertTrue("noční" in advice(data,"N",state=bike).plan.note)
        assertTrue("únavu" in advice(data,"R",state=bike.copy(tired=true)).plan.note)
        assertTrue("kolene" in advice(data,"R",state=bike.copy(pain=true)).plan.note)
        assertEquals(automatic.plan, GuidedSession.decode(saved)!!.plan)
    }
}
