package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class MixedImportTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026, 12, 25)
    private val now = day.atTime(15, 0).atZone(zone).toInstant()
    private val ride = WorkoutSession(now.minusSeconds(3600), now.minusSeconds(1200),
        Session.EXERCISE_TYPE_BIKING_STATIONARY, "com.garmin.android.apps.connectmobile")
    private val plan = GuidedPlan("Kolo a kalistenika", listOf(
        GuidedStep("Kolo", 2400, ""), GuidedStep("Kalistenika", 720, "")),
        "", CoachMode.BIKE, mix = Mix(40,12,0))

    private fun result(vararg rows: WorkoutSession, selected: String? = null): CoachResult {
        val activity = coachSnapshot(now, zone, CoachSleep(490, "test"), rows.toList(), emptyList())
        return reconcileToday(plan,day,zone,CoachMode.BIKE,activity,CoachRecovery()) { selected }
    }

    @Test fun fortyMinutesMatchesCardioOnlyAndCannotFinishBothBlocks() {
        val single = result(ride)
        assertEquals(40L, single.credit)
        assertEquals(single, result(ride,ride))
        assertTrue(single.plan.steps.isEmpty())
        assertTrue("Jen kardio" in single.plan.note)
        assertFalse("Celý plán" in single.plan.note)
        assertNull(single.plan.mix)
    }

    @Test fun oneConfirmedStrengthActivityCannotCreditCardio() {
        val strength = ride.copy(type = Session.EXERCISE_TYPE_STRENGTH_TRAINING)
        val review = result(strength)
        assertEquals(0L,review.credit)
        val key = review.options.single().key
        val accepted = result(strength,strength,selected=key)
        assertEquals(12L,accepted.credit)
        assertTrue("Jen kalistenika" in accepted.plan.note)
        assertTrue(accepted.plan.steps.isEmpty())
        assertEquals(0L,result(ride,selected=key).credit)
    }

    @Test fun unknownExerciseCannotClaimACombinedPlanOrRestartTheTimer() {
        val other = ride.copy(type = Session.EXERCISE_TYPE_SKIING)
        val result = result(other)
        assertEquals(0L,result.credit)
        assertTrue(result.options.isEmpty())
        assertTrue(result.plan.steps.isEmpty())
    }

    @Test fun conflictingCopiesRequireReviewAndMixedRecordsNeverSum() {
        val strength = ride.copy(type = Session.EXERCISE_TYPE_CALISTHENICS)
        val review = result(ride,strength)
        assertEquals(0L,review.credit)
        val bike = review.options.single { "Jen kardio" in it.label }
        val accepted = result(strength,ride,selected=bike.key)
        assertEquals(40L,accepted.credit)
        assertTrue(accepted.plan.steps.isEmpty())
    }
}
