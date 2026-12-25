package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class CoachMatchTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026,12,16)
    private val now = day.atTime(17,0).atZone(zone).toInstant()
    private val start = now.minusSeconds(3600)
    private val source = "com.garmin.android.apps.connectmobile"
    private val ride = WorkoutSession(start,start.plusSeconds(600),Session.EXERCISE_TYPE_BIKING_STATIONARY,source)
    private val short = ride.copy(end=start.plusSeconds(480))
    private fun result(vararg records: WorkoutSession, selected: String? = null, shift: String = "SD",
                       pulse: List<Long> = listOf(96,110), recovery: CoachRecovery = CoachRecovery(),
                       targets: List<Pair<WorkoutPlan, IntRange>> = emptyList()): CoachResult {
        val samples = pulse.mapIndexed { i,bpm -> source to WorkoutPulse(start.plusSeconds(i*60L),bpm) }
        val activity = coachSnapshot(now,zone,CoachSleep(460,"Garmin Connect"),records.toList(),samples)
        return coachForToday(day,LocalTime.of(17,0),zone,shift,"V",null,activity,false,recovery,null,targets) { selected }
    }

    @Test fun exactRideAndTreadmillExplainWhyNoRepeat() {
        val match = result(ride)
        assertEquals(10L,match.credit)
        assertTrue(match.plan.steps.isEmpty())
        assertTrue("Započteno 10 z 10 min" in match.plan.note)
        assertTrue("Garmin Connect" in match.plan.note)
        assertTrue("96 / 103 / 110" in match.plan.note)
        assertTrue("Shoda dne" in match.plan.note)
        val treadmill = ride.copy(type=Session.EXERCISE_TYPE_RUNNING_TREADMILL)
        assertEquals(10L,result(treadmill,shift="V").credit)
    }

    @Test fun repeatedImportAndLaterWalkCannotDoubleOrEraseTheRide() {
        val later = ride.copy(start=now.minusSeconds(180),end=now,type=Session.EXERCISE_TYPE_WALKING)
        assertEquals(result(ride),result(ride,ride,ride))
        assertEquals(10L,result(later,ride,ride).credit)
        assertTrue("96 / 103 / 110" in result(later,ride).plan.note)
        assertEquals(0L,result().credit)
        assertEquals(Mix(10,4,0),result().plan.mix)
    }

    @Test fun outdoorBikeNeedsConfirmationAndReimportReusesOnlyThatDecision() {
        val outdoor = ride.copy(type=Session.EXERCISE_TYPE_BIKING)
        val review = result(outdoor)
        assertEquals(0L,review.credit)
        assertTrue(review.plan.steps.isEmpty())
        val key = review.options.single().key
        val accepted = result(outdoor,selected=key)
        assertEquals(10L, accepted.credit)
        assertEquals(accepted,result(outdoor,outdoor,selected=key))
        assertEquals(0L,result(outdoor.copy(end=outdoor.end.plusSeconds(1)),selected=key).credit)
        assertEquals(0L,result(outdoor,selected=review.options.declineKey()).credit)
    }

    @Test fun overlappingOriginsRequireOneChoiceAndNeverCombine() {
        val other = ride.copy(source="phone")
        val review = result(ride,other)
        assertEquals(0L,review.credit)
        val chosen = review.options.first { "phone" in it.label }
        val paired = result(other,ride,selected=chosen.key)
        assertEquals(10L,paired.credit)
        assertTrue("chybí" in paired.plan.note)
        assertFalse("96 / 103" in paired.plan.note)
    }

    @Test fun eightOfTenMinutesLeavesOnlyCooldownUnlessPulseOrRecoveryRequiresRest() {
        val matched = result(short)
        assertEquals(8L,matched.credit)
        assertEquals(120,matched.plan.totalSeconds)
        assertEquals("Zklidnění vsedě",matched.plan.steps.single().title)
        assertTrue(result(short,pulse=emptyList()).plan.steps.isEmpty())
        val target = WorkoutPlan(day,SPINNING,10) to (80..105)
        val high = result(short,targets=listOf(target))
        assertTrue(high.plan.steps.isEmpty())
        assertTrue("105 tep/min" in high.plan.note)
        assertTrue(result(short,recovery=CoachRecovery(pain=true)).plan.steps.isEmpty())
        assertTrue(result(short,recovery=CoachRecovery(tired=true)).plan.steps.isEmpty())
    }

    @Test fun sparseMeasurementsCannotEstablishLoadWithinPersonalTarget() {
        val target = WorkoutPlan(day,SPINNING,10) to (80..110)
        val sparse = result(short,targets=listOf(target))
        assertEquals(8L, sparse.credit)
        assertTrue(sparse.plan.steps.isEmpty())
        assertTrue("2/8 minutových" in sparse.plan.note)
        assertTrue("více než polovině" in sparse.plan.note)
        val measured = result(short,short,targets=listOf(target),pulse=listOf(78,80,110,95,96,98,99,100))
        assertEquals(120, measured.plan.totalSeconds)
        assertTrue("7/8 vzorků, nad ním 0" in measured.plan.note)
        assertTrue("8/8 minutových" in measured.plan.note)
        val noZone = result(short,recovery = CoachRecovery(target = 80..90))
        assertFalse("80–90" in noZone.plan.note)
    }

    @Test fun activeOrOvernightSessionCannotBeMarkedComplete() {
        assertTrue(result(ride.copy(end=now.plusSeconds(1))).options.isEmpty())
        assertTrue(result(ride.copy(start=start.minusSeconds(86400))).options.isEmpty())
    }

    @Test fun syncPreservesTheRunningWorkout() {
        val running = GuidedSession.start(result().plan,day,1000L)
        val imported = result(ride)
        assertTrue(imported.plan.steps.isEmpty())
        val restored = requireNotNull(GuidedSession.decode(running.encode()))
        assertEquals(result().plan,restored.plan)
        assertEquals(840,restored.plan.totalSeconds)
    }

    @Test fun previousDecisionDoesNotTransferToChangedRecordOrUnrelatedTarget() {
        val choice = result(ride).options.single().key
        val changed = result(short,selected=choice)
        assertEquals(0L,changed.credit)
        assertTrue("změnily" in changed.plan.note)
        val unrelated = WorkoutPlan(day,SPINNING,60) to (80..105)
        assertEquals(120,result(short,targets=listOf(unrelated)).plan.totalSeconds)
    }
}
