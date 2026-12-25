package cz.parma.fit

import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ProgressReportTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026,12,24)
    private val now = day.atTime(12,0).atZone(zone).toInstant()
    private val ride = WorkoutSession(now.minusSeconds(7200), now.minusSeconds(3600), 1,
        "com.garmin.android.apps.connectmobile")
    private val night = SleepEntry(now.minusSeconds(11*3600), now.minusSeconds(4*3600),
        "watch", now, awake = Duration.ofMinutes(30))

    @Test fun repeatedSyncAndOtherSourcesNeverAddMinutesOrFakeZeroDays() {
        val once = progressReport(now,zone,listOf(ride),listOf(night),emptyMap<String,String>())
        val repeated = progressReport(now,zone,listOf(ride,ride,ride.copy(source="phone",end=ride.end.minusSeconds(1))),
            listOf(night,night),emptyMap<String,String>())
        assertEquals(once,repeated)
        assertTrue(repeated.contains("1 h 0 min • dny s aktivitou 1/7"))
        assertTrue(repeated.contains("7 h 0 min (1/28 dní)"))
        assertTrue(repeated.contains("pod 7 h v 1/1"))
        assertTrue(repeated.contains("Garmin Connect"))
        assertTrue(repeated.contains("před 1 h"))
    }

    @Test fun staleActivityIsOutsideWeekAndFutureAndRunningSessionsAreIgnored() {
        val previous = ride.copy(start=ride.start.minusSeconds(10*86400), end=ride.end.minusSeconds(10*86400))
        val text = progressReport(now,zone,listOf(previous,ride.copy(end=now.plusSeconds(60))),
            listOf(night.copy(end=now.plusSeconds(60))),emptyMap<String,String>())
        assertTrue(text.substringBefore("28 DNÍ").contains("Trénink • –"))
        assertTrue(text.substringAfter("28 DNÍ").contains("Trénink • 1 h"))
        assertTrue(text.contains("před 241 h"))
        assertTrue(text.contains("Regenerace • –"))
    }

    @Test fun missingHealthLeavesHistoricalGoalRatiosAndDiaryIntact() {
        val settings = mutableMapOf(
            DailyGoal.PREFIX + day.minusDays(40) to "MAINTAIN:2000",
            DailyGoal.PREFIX + day.minusDays(1) to "LOSE:1500",
            "foods" to """[{"day":"2026-12-22","kcal":1000},{"day":"2026-12-23","kcal":"1500"},
                {"day":"2026-12-24","kcal":222},{"day":"2026-12-21","kcal":"?"}]"""
        )
        val before = settings.toMap()
        assertEquals(mapOf(day.minusDays(2) to 50.0,day.minusDays(1) to 100.0),dailyGoalRatios(day, settings))
        val report = progressReport(now,zone,null,null,settings)
        assertTrue(report.contains("75 % (2/7 dní)"))
        assertTrue(report.contains("nedostupné"))
        assertTrue(report.contains("Trénink • –"))
        assertFalse(report.contains("0 h 0 min"))
        assertEquals(before,settings)
    }

    @Test fun malformedDiaryDoesNotInvalidateSleepOrInferGoalProgress() {
        val text = progressReport(now,zone,null,listOf(night),mapOf("foods" to "["))
        assertTrue(text.contains("7 h 0 min (1/7 dní)"))
        assertTrue(text.contains("do včerejška • –"))
    }
}
