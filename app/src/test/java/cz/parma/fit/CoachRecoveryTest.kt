package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class CoachRecoveryTest {
    private val now = Instant.parse("2026-12-15T10:00:00Z")
    private val morning = LocalTime.of(10, 0)
    private fun advice(state: CoachRecovery, activity: CoachActivity = CoachActivity(morning, false)) =
        dailyAdvice(morning, "V", "R", GoalKind.FITNESS, activity, false, false, state).summary

    @Test fun onlyMainSleepEndingTodayDiscountsAwakeIntervals() {
        val record = SleepEntry(now.minusSeconds(36000), now.minusSeconds(10800), "watch", now,
            awake = Duration.ofHours(2))
        val nap = SleepEntry(now.minusSeconds(3600), now, "phone", now)
        val old = SleepEntry(now.minusSeconds(100000), now.minusSeconds(50000), "other", now)
        val sleep = mainSleep(listOf(record, record, nap, old), now, ZoneOffset.UTC)
        assertEquals(CoachSleep(300, "watch"), sleep)
        assertNull(mainSleep(listOf(old), now, ZoneOffset.UTC))
        assertTrue(advice(CoachRecovery(), CoachActivity(morning,false,sleep)).contains("pod 6 h"))
    }

    @Test fun selfReportOverridesLongRecordedSleep() {
        val data = CoachActivity(morning,false,CoachSleep(540,"watch"))
        assertTrue(advice(CoachRecovery(pain=true),data).contains("bolesti kolene"))
        assertTrue(advice(CoachRecovery(tired=true),data).startsWith("Regenerační"))
    }

    @Test fun rangeIsOptionalAndNotInferred() {
        assertNull(coachRange("120","90"))
        assertNull(coachRange("",""))
        assertTrue(advice(CoachRecovery()).contains("celé věty"))
        assertTrue(advice(CoachRecovery(target=coachRange("90","110"))).contains("90–110"))
    }

    @Test fun sampleCountIsNotTimeInZoneOrAnOutdoorCyclingTarget() {
        val sample = WorkoutPulse(now, 90)
        val data = CoachActivity(morning,true,latestPulse=listOf(sample,sample,WorkoutPulse(now.minusSeconds(30),130)),
            latestLabel="Chůze",walking=true)
        val state = CoachRecovery(target=90..110)
        assertTrue(advice(state,data).contains("1/2 vzorků"))
        assertFalse(advice(state,data.copy(walking=false)).contains("1/2"))
        assertTrue(advice(state,data.copy(latestPulse=emptyList())).contains("chybí"))
    }
}
