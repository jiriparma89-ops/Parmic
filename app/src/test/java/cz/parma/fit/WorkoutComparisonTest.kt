package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class WorkoutComparisonTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val start = Instant.parse("2026-12-13T23:10:00Z")
    private val ride = WorkoutSession(start, start.plusSeconds(1800), Session.EXERCISE_TYPE_BIKING_STATIONARY, "watch")
    private val plan = WorkoutPlan(LocalDate.of(2026,12,14), SPINNING, 30)

    @Test fun localStartDateAndDurationLimit() {
        assertEquals(ride, suggestWorkouts(listOf(plan), listOf(ride), zone)[0])
        assertTrue(suggestWorkouts(listOf(plan), listOf(ride), ZoneId.of("UTC")).isEmpty())
        assertTrue(suggestWorkouts(listOf(plan.copy(minutes=60)), listOf(ride), zone).isEmpty())
    }

    @Test fun unrelatedSportOrPartialCombinedSessionCannotSatisfyPlan() {
        val swim = ride.copy(type=Session.EXERCISE_TYPE_SWIMMING_POOL)
        assertTrue(suggestWorkouts(listOf(plan), listOf(swim), zone).isEmpty())
        assertTrue(suggestWorkouts(listOf(plan.copy(kind="Spinning + posilování")), listOf(ride), zone).isEmpty())
    }

    @Test fun oneSessionCanOnlyBeSuggestedOnceAndTiesStayOpen() {
        val plans = listOf(plan.copy(minutes=31), plan)
        assertEquals(mapOf(1 to ride), suggestWorkouts(plans, listOf(ride), zone))
        assertTrue(suggestWorkouts(listOf(plan,plan), listOf(ride), zone).isEmpty())
        val second = ride.copy(start=ride.end, end=ride.end.plusSeconds(1800))
        assertTrue(suggestWorkouts(plans, listOf(ride, second), zone).isEmpty())
    }

    @Test fun overlappingSourcesAreNotMatched() {
        val duplicate = ride.copy(source="phone", start=start.plusSeconds(5))
        assertTrue(suggestWorkouts(listOf(plan), listOf(ride, duplicate), zone).isEmpty())
    }

    @Test fun samplesHaveExclusiveEndAndRepeatedSamplesDoNotBiasMean() {
        val first = WorkoutPulse(start, 90)
        val samples = listOf(first, first, WorkoutPulse(start.plusSeconds(2),110), WorkoutPulse(ride.end,180))
        assertTrue(ride.pulseText(samples).contains("90 / 100 / 110"))
        assertTrue(ride.pulseText(listOf(first)).contains("jediný"))
        assertTrue(ride.pulseText(emptyList()).contains("chybí"))
    }

    @Test fun optionalRangeRejectsMalformedValuesIncludingTwoDecimals() {
        assertTrue(validWorkoutHr("", ""))
        assertTrue(validWorkoutHr("95","105"))
        assertFalse(validWorkoutHr("90.5","110.5"))
        assertFalse(validWorkoutHr("","110"))
        assertFalse(validWorkoutHr("110","110"))
        assertFalse(validWorkoutHr("10","240"))
    }
}
