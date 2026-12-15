package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class IntegrationTest {
    @Test fun overlappingSecondPageInvalidatesSuggestion() = runBlocking {
        val zone = ZoneId.of("Europe/Prague")
        val start = Instant.parse("2026-12-13T23:10:00Z")
        val ride = WorkoutSession(start,start.plusSeconds(1800),Session.EXERCISE_TYPE_BIKING_STATIONARY,"a")
        val plan = WorkoutPlan(LocalDate.of(2026,12,14),SPINNING,30)
        val sessions = healthPages { if(it==null) listOf(ride) to "more" else listOf(ride.copy(source="b")) to null }
        assertEquals(ride,suggestWorkouts(listOf(plan),sessions.take(1),zone)[0])
        assertTrue(suggestWorkouts(listOf(plan),sessions,zone).isEmpty())
    }

    @Test fun allPagesFeedPulseSummaryWithinSessionOnly() = runBlocking {
        val start = Instant.parse("2026-12-13T23:10:00Z")
        val ride = WorkoutSession(start,start.plusSeconds(1800),Session.EXERCISE_TYPE_BIKING_STATIONARY,"watch")
        val samples = healthPages { if(it==null) listOf(WorkoutPulse(start,100)) to "more"
            else listOf(WorkoutPulse(start.plusSeconds(60),120),WorkoutPulse(ride.end,160)) to null }
        assertTrue(ride.pulseText(samples).contains("100 / 110 / 120"))
    }
}
