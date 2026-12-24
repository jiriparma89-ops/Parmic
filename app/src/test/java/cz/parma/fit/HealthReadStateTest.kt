package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class HealthReadStateTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val now = Instant.parse("2026-12-17T15:00:00Z")

    @Test fun revokedPermissionAndRestorationInvalidateOldReplies() {
        val gate = StepReadOrder()
        var seen: Long? = 300
        fun reply(token: Long, allowed: Boolean, total: Long) {
            gate.accept(token, allowed) { grant -> seen = total.takeIf { grant } }
        }
        val pending = gate.begin()
        val denied = gate.begin()
        reply(denied,false,0)
        assertNull(seen)
        reply(pending,true,500)
        reply(denied,true,500)
        assertNull(seen)
        val restored = gate.begin()
        reply(restored,true,470)
        reply(pending,true,500)
        reply(denied,false,0)
        assertEquals(470L,seen)
    }

    @Test fun newerRequestCanCorrectStepsDownwardsEvenWhenOlderOneFinishesLast() {
        val gate = StepReadOrder()
        val old = gate.begin()
        val fresh = gate.begin()
        var seen = 0
        gate.accept(fresh, true) { seen = 10 }
        gate.accept(old, true) { seen = 40 }
        assertEquals(10,seen)
    }

    @Test fun staleValueAndMissingTimeAreDifferentFromFreshZero() {
        assertTrue("Starší" in stepRecency(now.minusSeconds(3600), now))
        assertTrue("poslední hodiny" in stepRecency(now.minusSeconds(3599), now))
        assertEquals(stepRecency(null, now), stepRecency(now.plusSeconds(5), now))
        val old = widgetSummary(now,zone,"D",0,now.minusSeconds(3600),zone.id)
        assertEquals("0 kroků",old.steps)
        assertTrue("Starší" in old.time)
    }

    @Test fun contradictoryDuplicateTimestampDoesNotInflateWorkoutPulse() {
        val session = WorkoutSession(now.minusSeconds(600), now, 1, "watch")
        val first = WorkoutPulse(session.start, 98)
        val conflict = WorkoutPulse(session.start.plusSeconds(60), 105)
        val conflicting = conflict.copy(bpm = 190)
        val last = WorkoutPulse(session.start.plusSeconds(120), 110)
        val samples = listOf(last, conflict, first, conflicting, first)
        assertEquals(listOf(first, last), session.uniquePulse(listOf(session), samples))
        val snapshot = coachSnapshot(now, zone, null, listOf(session),
            samples.map { "watch" to it })!!
        assertEquals(listOf(first, last), snapshot.latestPulse)
    }

    @Test fun ambiguousPulseIsNotAssignedToTwoSessionsFromSameSource() {
        val walk = WorkoutSession(now.minusSeconds(600), now, 1, "watch")
        val ride = walk.copy(start = now.minusSeconds(300), type = 2)
        val first = WorkoutPulse(walk.start, 98)
        val overlap = WorkoutPulse(ride.start,105)
        val input = listOf("watch" to first, "watch" to first, "watch" to overlap, "phone" to first)
        val records = coachSnapshot(now,zone,null,listOf(walk,ride,walk),input)!!.records
        assertEquals(2,records.size)
        assertEquals(listOf(first),records.single { it.session == walk }.pulse)
        assertTrue(records.single { it.session == ride }.pulse.isEmpty())
        val phone = ride.copy(source = "phone")
        assertEquals(listOf(first,overlap),walk.uniquePulse(listOf(walk,phone),listOf(first,overlap)))
    }
}
