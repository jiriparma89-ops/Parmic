package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class TrainingResponseTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026,12,24)
    private val now = day.atTime(12,0).atZone(zone).toInstant()
    private fun history(vararg offsets: Int) = CoachHistory(emptyMap(),
        offsets.associate { day.minusDays(it.toLong()) to 405L })

    @Test fun singleNightIsNotChronicAndMissingDaysAreNotZeros() {
        assertNull(sleepDebt(day,null))
        assertNull(sleepDebt(day,history(0,7,10,28)))
        assertEquals(WeekAdjustment.LIGHT,sleepDebt(day,history(0,1,2,4))?.adjustment)
        assertEquals(WeekAdjustment.LIGHT,sleepDebt(day,history(*(7..20).toList().toIntArray()))?.adjustment)
    }

    private fun walk(offset: Long): WorkoutSession {
        val start = now.minusSeconds(offset*86400)
        return WorkoutSession(start,start.plusSeconds(1800),Session.EXERCISE_TYPE_RUNNING_TREADMILL,"test")
    }

    @Test fun duplicatesAndCompetingSourcesCannotEstablishAPattern() {
        val w = walk(1)
        val rows = observedResponses(now,zone,listOf(w,w),emptyList())
        assertNull(rows.single().shortSleep)
        assertFalse(sensitiveSport(day,CoachMode.WALK,rows+rows,emptyList()) { "TIRED" })
        assertTrue(observedResponses(now,zone,listOf(w,w.copy(source="other")),emptyList()).isEmpty())
    }

    @Test fun nextMorningOnlyAndRepeatedLowEnergyChangeAdvice() {
        val sessions = listOf(walk(1),walk(4))
        val end = now.minusSeconds(14400)
        val night = SleepEntry(end.minusSeconds(21600),end,"test",end)
        val rows = observedResponses(now,zone,sessions,listOf(night,night))
        assertEquals(listOf(true,null),rows.map { it.shortSleep })
        assertFalse(sensitiveSport(day,CoachMode.WALK,rows,emptyList()) { null })
        assertTrue(sensitiveSport(day,CoachMode.WALK,rows,emptyList()) { if(it==day.minusDays(3)) "LOW" else null })
        assertFalse(sensitiveSport(day,CoachMode.BIKE,rows,emptyList()) { "LOW" })
    }

    @Test fun chronicDeficitLimitsIntensityWithoutBlamingOneSport(){
        val rows=listOf(2L,4L).map { AfterTraining(day.minusDays(it),CoachMode.BIKE,true) }
        val trend=history(*(0..20).toList().toIntArray())
        assertFalse(sensitiveSport(day,CoachMode.BIKE,rows,emptyList(),trend){ null })
        assertTrue(sensitiveSport(day,CoachMode.BIKE,rows,emptyList(),trend){ "TIRED" })
        assertEquals(WeekAdjustment.LIGHT,sleepDebt(day,trend)?.adjustment)
    }

    @Test fun repeatedPatternChangesActualTrainingButNotTheRunningSnapshot() {
        val rows = observedResponses(now,zone,listOf(walk(2),walk(4)),emptyList())
        val end = now.minusSeconds(14400)
        val data = coachWeekSnapshot(now,zone,listOf(SleepEntry(end.minusSeconds(28800),end,"test",end)),
            emptyList(),emptyList())!!
        fun plan(activity: CoachActivity) = coachForToday(day,LocalTime.NOON,zone,"V","V",GoalKind.FITNESS,
            activity,false,CoachRecovery(),null,emptyList(),mapOf(day.minusDays(1) to "V")) {
                if(it.startsWith("response.")) "TIRED" else null
            }.plan
        val before = plan(data)
        val saved = GuidedSession.start(before,day,1000L,3).encode()
        val after = plan(data.copy(responses=rows))
        assertNotEquals(before.steps,after.steps)
        assertTrue(after.totalSeconds <= before.totalSeconds)
        assertEquals(before,GuidedSession.decode(saved,3)?.plan)
    }
}
