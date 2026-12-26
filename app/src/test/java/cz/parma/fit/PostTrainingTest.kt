package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class PostTrainingTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026,12,25)
    private val now = day.atTime(19,0).atZone(zone).toInstant()
    private val start = now.minusSeconds(8*3600)
    private val bike = WorkoutSession(start,start.plusSeconds(2400),
        Session.EXERCISE_TYPE_BIKING_STATIONARY,GARMIN_ORIGIN)
    private fun saved(time: Instant): Map<String,Any> {
        val plan = mixedPlan("Teď",CoachMode.BIKE,Mix(40,12,0),false,"").copy(target=90..115)
        val stamp = time.toEpochMilli()
        val timer = GuidedSession.start(plan,time.atZone(zone).toLocalDate(),0,1,stamp)
        return mapOf("session.$stamp" to timer.encode(),"ended.$stamp" to stamp+3120000)
    }

    private fun report(settings:Map<String,*>, rows:List<WorkoutSession>, pulse:List<Pair<String,WorkoutPulse>> = emptyList()) =
        postTraining(coachWeekSnapshot(now,zone,null,rows,pulse),settings,day,zone)

    @Test fun delayedSyncAndSecondRideAreMatchedByStartAndNeverDuplicated() {
        val evening = bike.copy(start=start.plusSeconds(18000),end=bike.end.plusSeconds(18060))
        val log = saved(start)+saved(evening.start)
        val pending = report(log,emptyList())
        assertFalse(pending.reduce)
        assertFalse(pending.summary.contains("Garmin Connect"))
        val actual = report(log,listOf(evening,bike))
        assertEquals(actual,report(log,listOf(bike,bike,evening,evening)))
        assertEquals(2,Regex("Garmin Connect").findAll(actual.summary).count())
        assertTrue("záznam 41 min" in actual.summary && "záznam 40 min" in actual.summary)
        assertTrue(actual.summary.indexOf("záznam 41 min") < actual.summary.indexOf("záznam 40 min"))
    }

    @Test fun competingTimersAndAmbiguousSourcesCannotProduceDuplicateCredit() {
        val log = saved(start)
        for (result in listOf(
            report(log+saved(start.plusSeconds(15)),listOf(bike)),
            report(log,listOf(bike,bike.copy(end=bike.end.plusSeconds(15)))),
            report(log,listOf(bike.copy(source="other"))),
            report(log,listOf(bike.copy(type=Session.EXERCISE_TYPE_RUNNING))),
            report(log,listOf(bike.copy(start=start.plusSeconds(150)))),
            report(log,listOf(bike.copy(end=now.plusSeconds(30))))
        )) {
            assertFalse(result.reduce)
            assertFalse("Garmin Connect" in result.summary)
        }
    }

    @Test fun onlyRecentMeasuredSameSourceCardioCanTemperTheNextSession() {
        val prior = bike.copy(start=start.minusSeconds(86400),end=bike.end.minusSeconds(86400))
        val log = saved(prior.start)
        val high = GARMIN_ORIGIN to WorkoutPulse(prior.start,130)
        val later = GARMIN_ORIGIN to WorkoutPulse(prior.start.plusSeconds(65),122)
        val result = report(log,listOf(prior),listOf(high,high,later))
        assertTrue(result.reduce)
        assertTrue("0/2 vzorků" in result.summary)
        assertFalse(report(log,listOf(prior),listOf(high,"phone" to later.second)).reduce)
        assertFalse(report(log,listOf(prior),listOf(high,later,GARMIN_ORIGIN to later.second.copy(bpm=91))).reduce)
        val circuit = prior.copy(end=prior.start.plusSeconds(3120))
        assertFalse(report(log,listOf(circuit),listOf(high,GARMIN_ORIGIN to WorkoutPulse(prior.end,125))).reduce)
        val stale = bike.copy(start=start.minusSeconds(3*86400),end=bike.end.minusSeconds(3*86400))
        val old = report(saved(stale.start),listOf(stale),listOf(0L,65L).map {
            GARMIN_ORIGIN to WorkoutPulse(stale.start.plusSeconds(it),135)
        })
        assertTrue("Garmin Connect" in old.summary)
        assertFalse(old.reduce)
    }

    @Test fun corruptOrMissingSessionHistoryIsReadOnly() {
        val log=saved(start).toMutableMap()
        log["session.${start.toEpochMilli()}"]="broken"
        val copy=log.toMap()
        assertEquals("",report(log,listOf(bike)).summary)
        assertEquals(copy,log)
    }
}
