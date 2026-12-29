package cz.parma.fit

import java.time.Instant
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class AdaptiveCoachTest {
    private val morning = LocalTime.of(8, 0)
    private val fresh = CoachActivity(morning, false, CoachSleep(450, "watch"))
    private val walk = fresh.copy(hasActivity = true, walking = true, singleCompletedMinutes = 7,
        latestLabel = "Chůze", latestPulse = listOf(WorkoutPulse(Instant.EPOCH, 105),
            WorkoutPulse(Instant.EPOCH.plusSeconds(60), 110)))
    private val state = CoachRecovery(target = 90..110)
    private fun text(data: CoachActivity? = fresh, shift: String = "V", recovery: CoachRecovery = state) =
        dailyAdvice(morning, shift, "V", GoalKind.FITNESS, data, false, false, recovery).summary

    @Test fun shiftSelectsOneActivityAndDoesNotReuseWalkingTargetForBike() {
        assertTrue(text().contains("Pás • chůze po rovině 12 min"))
        assertTrue(text(shift = "SD").contains("15:00 • Kolo"))
        assertFalse(text(shift = "SD").contains("90–110"))
        assertTrue(text(shift = "R").contains("19:00 • Posilování vsedě 10 min"))
    }

    @Test fun shorterSleepReducesDurationAndPace() {
        val reduced = text(fresh.copy(sleep = CoachSleep(375, "watch")))
        assertTrue(reduced.contains("10 min"))
        assertTrue(reduced.contains("velmi lehce"))
        assertTrue(text(fresh.copy(sleep = null)).contains("není ověřený"))
    }

    @Test fun onlyOneBriefWalkWithComparableSamplesLeavesReducedSuggestion() {
        assertTrue(text(walk).contains("zkráceno po krátké chůzi"))
        assertTrue(text(walk.copy(singleCompletedMinutes = 10)).startsWith("Regenerační"))
        assertTrue(text(walk.copy(singleCompletedMinutes = null)).startsWith("Regenerační"))
        assertTrue(text(walk.copy(latestPulse = List(3) { walk.latestPulse.first() })).startsWith("Regenerační"))
        assertTrue(text(walk, recovery = CoachRecovery(target = 90..109)).contains("nad vlastní"))
        assertTrue(text(walk, recovery = CoachRecovery()).startsWith("Regenerační"))
    }

    @Test fun overrideCanFillMissingInputsButCannotOverridePainOrNight() {
        val bike = state.copy(mode = CoachMode.BIKE, shorter = true)
        val manual = text(null, "", bike)
        assertTrue(manual.contains("ruční volba"))
        assertTrue(manual.contains("spinning 8 min"))
        assertTrue(manual.contains("směna chybí"))
        assertTrue(text(recovery = bike.copy(pain = true)).startsWith("Regenerační"))
        assertTrue(text(shift = "N", recovery = bike).startsWith("Regenerační"))
    }

    @Test fun savedChoiceVisibleOnDashboard() {
        val saved = dailyAdvice(morning, "V", "R", null, fresh, false, true, state, "Spinning • 16 min").summary
        assertTrue(saved.contains("Spinning • 16 min"))
    }
}
